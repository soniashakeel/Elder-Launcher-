package com.elderlauncher

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.elderlauncher.core.engine.CubiqEngineStatus
import com.elderlauncher.core.engine.CubiqJvmCommandBuilder
import com.elderlauncher.core.engine.CubiqRenderer
import com.elderlauncher.core.engine.JavaLaunchSpec
import com.elderlauncher.core.runtime.JreRuntimeInstaller
import com.elderlauncher.core.runtime.MojangAutoDownloader
import com.elderlauncher.data.model.BedrockAdvancedConfig
import com.elderlauncher.data.model.AccountType
import com.elderlauncher.data.model.GcAlgorithm
import com.elderlauncher.data.model.InitProgressState
import com.elderlauncher.data.model.JavaAdvancedConfig
import com.elderlauncher.data.model.LauncherCatalog
import com.elderlauncher.data.model.LauncherAccount
import com.elderlauncher.data.model.ModLoader
import com.elderlauncher.data.LauncherRepository
import com.elderlauncher.ui.LauncherUiState
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.nio.file.Files

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ElderLauncherUnitTest {

    @Test
    fun stubJavaEngineRuntime_recordsInputAndLogs() {
        val status = CubiqEngineStatus(
            pojavBridgeLoaded = false,
            loggerBridgeLoaded = false,
            vulkanLibLoaded = false,
            primaryAbi = "arm64-v8a"
        )
        val runtime = StubJavaEngineRuntime(status)
        runtime.sendScreenSize(1280, 720)
        runtime.sendCursorPos(120f, 240f)
        runtime.sendKey(256, true)

        assertEquals(1280 to 720, runtime.lastScreenSize)
        assertEquals(120f to 240f, runtime.lastCursor)
        assertEquals(256 to true, runtime.lastKeyEvent)
        runtime.releaseBridgeSurface()
        assertFalse(runtime.surfaceAttached)

        val formatted = runtime.formatStatusLines(status)
        assertTrue(formatted.contains("arm64-v8a"))
        assertTrue(formatted.contains("Unavailable"))
    }

    @Test
    fun commandBuilder_parsesVersionJsonAndMavenCoords() {
        val json = """
            {
              "mainClass": "net.fabricmc.loader.impl.launch.knot.KnotClient",
              "javaVersion": { "majorVersion": 21 },
              "assetIndex": { "id": "19" },
              "inheritsFrom": "1.21.4",
              "libraries": [
                { "downloads": { "artifact": { "path": "org/lwjgl/lwjgl/3.3.3/lwjgl-3.3.3.jar" } } },
                { "name": "net.fabricmc:fabric-loader:0.16.9" }
              ]
            }
        """.trimIndent()
        val meta = CubiqJvmCommandBuilder.parseVersionJson(json)
        assertEquals("net.fabricmc.loader.impl.launch.knot.KnotClient", meta.mainClass)
        assertEquals(21, meta.javaMajorVersion)
        assertEquals("19", meta.assetIndex)
        assertEquals("1.21.4", meta.inheritsFrom)
        assertTrue(meta.libraryPaths.contains("org/lwjgl/lwjgl/3.3.3/lwjgl-3.3.3.jar"))
        assertTrue(meta.libraryPaths.contains("net/fabricmc/fabric-loader/0.16.9/fabric-loader-0.16.9.jar"))
    }

    @Test
    fun commandBuilder_buildsCompleteJvmArgsAndEnv() {
        val spec = JavaLaunchSpec(
            profileName = "Fabric 1.21.4",
            version = "1.21.4",
            modLoader = "Fabric",
            gameDirPath = "/data/user/0/app/files/.minecraft",
            runtimesRootPath = "/data/user/0/app/files/games/runtimes",
            selectedRuntimeName = "jre21",
            minRamMib = 512,
            maxRamMib = 2048,
            gcFlag = GcAlgorithm.G1GC.flag,
            customJvmArgs = "-XX:+UnlockExperimentalVMOptions -Dfoo=\"bar baz\"",
            resolution = "1280x720",
            offlineMode = true,
            playerName = "Hamid",
            equippedSkinPath = "/data/skins/hamid.png",
            equippedCapeId = "cape_emerald",
            renderer = CubiqRenderer.GL4ES
        )
        val meta = CubiqJvmCommandBuilder.ParsedVersionMeta(
            mainClass = "net.minecraft.client.main.Main",
            assetIndex = "19"
        )
        val args = CubiqJvmCommandBuilder.buildJvmArgs(
            spec = spec,
            meta = meta,
            classpath = "/lib/a.jar:/versions/1.21.4/1.21.4.jar",
            nativeLibraryDir = "/data/app/lib/arm64",
            tempDirPath = "/data/cache/tmp"
        ).toList()

        assertEquals("java", args.first())
        assertTrue(args.contains("-Xms512m"))
        assertTrue(args.contains("-Xmx2048m"))
        assertTrue(args.contains("-XX:+UseG1GC"))
        assertTrue(args.contains("-Dfoo=bar baz"))
        assertTrue(args.contains("-Delder.skin.path=/data/skins/hamid.png"))
        assertTrue(args.contains("-Delder.cape.id=cape_emerald"))
        assertTrue(args.contains("Hamid"))
        assertTrue(args.contains("1280"))
        assertTrue(args.contains("720"))

        val env = CubiqJvmCommandBuilder.buildEnvMap(
            spec = spec,
            runtimeDir = File("/nonexistent"),
            nativeLibraryDir = "/data/app/lib/arm64",
            tempDirPath = "/data/cache/tmp"
        )
        assertEquals("opengles2", env["POJAV_RENDERER"])
        assertEquals("2", env["LIBGL_ES"])
        assertEquals("cape_emerald", env["ELD_CAPE_ID"])
    }

    @Test
    fun offlineUuid_isDeterministicPerPlayer() {
        val u1 = CubiqJvmCommandBuilder.offlineUuidFor("Hamid")
        val u2 = CubiqJvmCommandBuilder.offlineUuidFor("Hamid")
        val u3 = CubiqJvmCommandBuilder.offlineUuidFor("Steve")
        assertEquals(u1, u2)
        assertFalse(u1 == u3)
    }

    @Test
    fun catalogAndDefaults_includeQuiltAndSafeConfigs() {
        assertTrue(ModLoader.entries.contains(ModLoader.QUILT))
        val javaCfg = JavaAdvancedConfig()
        assertTrue(javaCfg.minRamMib in 512..javaCfg.maxRamMib)
        assertTrue(javaCfg.jvmArgs.contains("-XX:+UseG1GC"))
        assertTrue(javaCfg.playerName.isEmpty())
        assertTrue(LauncherUiState().accounts.isEmpty())
        assertNull(LauncherUiState().activeAccount)

        val bedrockCfg = BedrockAdvancedConfig()
        assertTrue(bedrockCfg.renderDistanceChunks in 4..32)
        assertEquals("19132", bedrockCfg.multiplayerPort)

        val init = InitProgressState()
        assertTrue(init.progress in 0f..1f)
        assertFalse(init.completed)
        assertTrue(LauncherCatalog.defaultBedrockInstallations.isEmpty())
    }

    @Test
    fun repository_freshInstallHasNoDefaultAccount() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("elder_beta", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        val repository = LauncherRepository(context)

        assertTrue(repository.loadAccounts().isEmpty())

        val seededAccount = LauncherAccount(
            id = "acct_default",
            username = "ElderPlayer",
            uuid = CubiqJvmCommandBuilder.offlineUuidFor("ElderPlayer"),
            type = AccountType.OFFLINE
        )
        prefs.edit()
            .putString("launcher_accounts_json", LauncherRepository.serializeAccounts(listOf(seededAccount)))
            .commit()
        assertTrue(repository.loadAccounts().isEmpty())
    }

    @Test
    fun mojangDownloader_parsesManifestAndResolvesVersions() {
        val manifest = """
            {
              "latest": { "release": "1.21.4" },
              "versions": [
                { "id": "1.21.4", "type": "release", "url": "https://piston-meta.mojang.com/1.21.4.json" },
                { "id": "insecure", "type": "release", "url": "http://example.com/bad.json" },
                { "id": "1.20.4", "type": "release", "url": "https://piston-meta.mojang.com/1.20.4.json" },
                { "id": "1.8.9", "type": "old_release", "url": "https://piston-meta.mojang.com/1.8.9.json" }
              ]
            }
        """.trimIndent()
        val entries = MojangAutoDownloader.parseVersionManifest(manifest)
        assertEquals(3, entries.size)
        assertEquals("1.21.4", MojangAutoDownloader.resolveVersionEntry(entries, "1.21.4")?.id)
        assertEquals("1.20.4", MojangAutoDownloader.resolveVersionEntry(entries, "Fabric 1.20.4")?.id)
        assertNull(MojangAutoDownloader.resolveVersionEntry(entries, "9.9.9"))
    }

    @Test
    fun runtimeSelection_usesMinecraftVersionMetadataAndVersionFallbacks() {
        assertEquals(17, JreRuntimeInstaller.recommendedJavaMajor("1.19.4", null))
        assertEquals(17, JreRuntimeInstaller.recommendedJavaMajor("1.20.4", null))
        assertEquals(21, JreRuntimeInstaller.recommendedJavaMajor("1.20.5", null))
        assertEquals(21, JreRuntimeInstaller.recommendedJavaMajor("1.21.4", null))
        assertEquals(25, JreRuntimeInstaller.recommendedJavaMajor("26.1", null))
        assertEquals(26, JreRuntimeInstaller.recommendedJavaMajor("1.99", 26))
    }

    @Test
    fun mojangDownloader_buildsPlanAndFiltersOsRules() {
        val gameDir = Files.createTempDirectory("elder_plan_test").toFile()
        try {
            val versionJson = """
                {
                  "id": "1.21.4",
                  "mainClass": "net.minecraft.client.main.Main",
                  "javaVersion": { "majorVersion": 21 },
                  "assetIndex": {
                    "id": "19",
                    "url": "https://piston-meta.mojang.com/v1/packages/abc/19.json",
                    "sha1": "0123456789abcdef0123456789abcdef01234567",
                    "size": 1234
                  },
                  "downloads": {
                    "client": {
                      "url": "https://piston-data.mojang.com/client.jar",
                      "sha1": "abcdef0123456789abcdef0123456789abcdef01",
                      "size": 50000
                    }
                  },
                  "libraries": [
                    {
                      "downloads": {
                        "artifact": {
                          "path": "com/mojang/brigadier/1.0/brigadier-1.0.jar",
                          "url": "https://libraries.minecraft.net/com/mojang/brigadier/1.0/brigadier-1.0.jar",
                          "sha1": "1111111111111111111111111111111111111111",
                          "size": 200
                        }
                      }
                    },
                    {
                      "rules": [{ "action": "allow", "os": { "name": "windows" } }],
                      "downloads": {
                        "artifact": {
                          "path": "org/lwjgl/lwjgl-windows.jar",
                          "url": "https://libraries.minecraft.net/org/lwjgl/lwjgl-windows.jar",
                          "size": 100
                        }
                      }
                    },
                    {
                      "rules": [{ "action": "allow", "os": { "name": "linux" } }],
                      "downloads": {
                        "artifact": {
                          "path": "org/lwjgl/lwjgl-linux.jar",
                          "url": "https://libraries.minecraft.net/org/lwjgl/lwjgl-linux.jar",
                          "size": 300
                        }
                      }
                    },
                    {
                      "downloads": {
                        "artifact": {
                          "path": "../evil/traversal.jar",
                          "url": "https://libraries.minecraft.net/evil.jar",
                          "size": 50
                        }
                      }
                    }
                  ]
                }
            """.trimIndent()
            val plan = MojangAutoDownloader.parseVersionDownloadPlan("1.21.4", versionJson, gameDir)
            assertEquals(21, plan.javaMajorVersion)
            assertEquals("19", plan.assetIndexId)
            assertNotNull(plan.clientJarTask)
            assertEquals(2, plan.libraryTasks.size)
            assertTrue(plan.libraryTasks.any { it.displayName == "brigadier-1.0.jar" })
            assertTrue(plan.libraryTasks.any { it.displayName == "lwjgl-linux.jar" })
            assertFalse(plan.libraryTasks.any { it.displayName == "lwjgl-windows.jar" })
        } finally {
            gameDir.deleteRecursively()
        }
    }

    @Test
    fun mojangDownloader_parsesAssetObjectsAndVerifiesSha1() {
        val gameDir = Files.createTempDirectory("elder_assets_test").toFile()
        try {
            val hash = "aaf4c61ddcc5e8a2dabede0f3b482cd9aea9434d" // sha1("hello")
            val assetsJson = """
                {
                  "objects": {
                    "minecraft/sounds/a.ogg": { "hash": "$hash", "size": 5 },
                    "minecraft/sounds/dup.ogg": { "hash": "$hash", "size": 5 },
                    "bad": { "hash": "not-a-hash", "size": 1 }
                  }
                }
            """.trimIndent()
            val tasks = MojangAutoDownloader.parseAssetObjectTasks(assetsJson, gameDir)
            assertEquals(1, tasks.size)
            assertEquals("https://resources.download.minecraft.net/aa/$hash", tasks.first().url)

            val tempFile = File(gameDir, "hello.txt").apply { writeText("hello") }
            assertEquals(hash, MojangAutoDownloader.sha1Hex(tempFile))
            assertTrue(MojangAutoDownloader.verifySha1(tempFile, hash))
            assertFalse(MojangAutoDownloader.verifySha1(tempFile, "0000000000000000000000000000000000000000"))
        } finally {
            gameDir.deleteRecursively()
        }
    }

    @Test
    fun jreInstaller_detectsRequiredJavaAndMirrorUrl() {
        assertEquals(8, JreRuntimeInstaller.recommendedJavaMajor("1.8.9", null))
        assertEquals(8, JreRuntimeInstaller.recommendedJavaMajor("1.16.5", null))
        assertEquals(17, JreRuntimeInstaller.recommendedJavaMajor("1.17.1", null))
        assertEquals(17, JreRuntimeInstaller.recommendedJavaMajor("1.20.4", null))
        assertEquals(21, JreRuntimeInstaller.recommendedJavaMajor("1.20.6", null))
        assertEquals(21, JreRuntimeInstaller.recommendedJavaMajor("1.21.4", null))
        assertEquals(17, JreRuntimeInstaller.recommendedJavaMajor("custom-pack", 17))

        assertEquals(8, JreRuntimeInstaller.parseJavaMajorFromRelease("""JAVA_VERSION="1.8.0_402""""))
        assertEquals(17, JreRuntimeInstaller.parseJavaMajorFromRelease("""JAVA_VERSION="17.0.10""""))
        assertEquals(21, JreRuntimeInstaller.parseJavaMajorFromRelease("""JAVA_VERSION="21.0.5""""))

        assertTrue(JreRuntimeInstaller.runtimeUrlFor(8).startsWith("https://"))
        assertTrue(JreRuntimeInstaller.runtimeUrlFor(17).startsWith("https://"))
        assertTrue(JreRuntimeInstaller.runtimeUrlFor(21).startsWith("https://"))
        assertTrue(
            JreRuntimeInstaller.runtimeUrlFor(21, "https://mirror.example.com/jre/")
                .startsWith("https://mirror.example.com/jre/jre21-")
        )
        // Non-HTTPS override is ignored safely and falls back to Android Bionic GitHub Releases API
        assertTrue(
            JreRuntimeInstaller.runtimeUrlFor(21, "http://insecure.example.com")
                .startsWith("https://api.github.com/repos/PojavLauncherTeam/android-openjdk-build-multiarch/releases")
        )

        assertEquals("arm64", JreRuntimeInstaller.cubiqArchFor("arm64-v8a"))
        assertEquals("arm", JreRuntimeInstaller.cubiqArchFor("armeabi-v7a"))
        assertEquals("x86_64", JreRuntimeInstaller.cubiqArchFor("x86_64"))
        assertEquals("x86", JreRuntimeInstaller.cubiqArchFor("x86"))
        assertEquals("Internal-8", JreRuntimeInstaller.cubiqRuntimeDirName(8))
        assertEquals("Internal-17", JreRuntimeInstaller.cubiqRuntimeDirName(17))
        assertEquals("Internal-21", JreRuntimeInstaller.cubiqRuntimeDirName(21))

        val ghJson = """
            [
              {
                "tag_name": "jre21-2025",
                "draft": false,
                "assets": [
                  { "name": "jre21-arm64-android.tar.gz", "browser_download_url": "https://github.com/PojavLauncherTeam/android-openjdk-build-multiarch/releases/download/jre21-2025/jre21-arm64-android.tar.gz" },
                  { "name": "jre21-arm64-android.tar.xz", "browser_download_url": "https://github.com/PojavLauncherTeam/android-openjdk-build-multiarch/releases/download/jre21-2025/jre21-arm64-android.tar.xz" },
                  { "name": "jre21-arm64-android.zip", "browser_download_url": "https://github.com/PojavLauncherTeam/android-openjdk-build-multiarch/releases/download/jre21-2025/jre21-arm64-android.zip" },
                  { "name": "jre21-ios-arm64.zip", "browser_download_url": "https://github.com/PojavLauncherTeam/android-openjdk-build-multiarch/releases/download/jre21-2025/jre21-ios-arm64.zip" },
                  { "name": "jre21-x86_64-android.zip", "browser_download_url": "https://github.com/PojavLauncherTeam/android-openjdk-build-multiarch/releases/download/jre21-2025/jre21-x86_64-android.zip" },
                  { "name": "jre17-arm64-android.zip", "browser_download_url": "https://github.com/PojavLauncherTeam/android-openjdk-build-multiarch/releases/download/jre21-2025/jre17-arm64-android.zip" },
                  { "name": "jre21-arm-android.zip", "browser_download_url": "https://github.com/PojavLauncherTeam/android-openjdk-build-multiarch/releases/download/jre21-2025/jre21-arm-android.zip" }
                ]
              }
            ]
        """.trimIndent()
        val arm64Matches = JreRuntimeInstaller.parseGitHubReleaseAssets(ghJson, 21, "arm64-v8a")
        assertEquals(3, arm64Matches.size)
        assertEquals("jre21-arm64-android.zip", arm64Matches.first().fileName)
        assertEquals("jre21-arm64-android.tar.xz", arm64Matches[1].fileName)

        val arm32Matches = JreRuntimeInstaller.parseGitHubReleaseAssets(ghJson, 21, "armeabi-v7a")
        assertEquals(1, arm32Matches.size)
        assertEquals("jre21-arm-android.zip", arm32Matches.first().fileName)

        val x64Matches = JreRuntimeInstaller.parseGitHubReleaseAssets(ghJson, 21, "x86_64")
        assertEquals(1, x64Matches.size)
        assertEquals("jre21-x86_64-android.zip", x64Matches.first().fileName)

        // Verify Cubiq/Zalith split archive pairing (`universal.tar.xz` + `bin-<arch>.tar.xz`)
        val splitJson = """
            [
              {
                "tag_name": "jre21-pojav",
                "draft": false,
                "assets": [
                  { "name": "universal.tar.xz", "browser_download_url": "https://github.com/PojavLauncherTeam/android-openjdk-build-multiarch/releases/download/jre21-pojav/universal.tar.xz" },
                  { "name": "bin-arm64.tar.xz", "browser_download_url": "https://github.com/PojavLauncherTeam/android-openjdk-build-multiarch/releases/download/jre21-pojav/bin-arm64.tar.xz" },
                  { "name": "bin-x86_64.tar.xz", "browser_download_url": "https://github.com/PojavLauncherTeam/android-openjdk-build-multiarch/releases/download/jre21-pojav/bin-x86_64.tar.xz" }
                ]
              }
            ]
        """.trimIndent()
        val splitMatches = JreRuntimeInstaller.parseGitHubReleaseAssets(splitJson, 21, "arm64-v8a")
        assertEquals(1, splitMatches.size)
        assertTrue(splitMatches.first().isSplitPair)
        assertEquals("universal.tar.xz", splitMatches.first().fileName)
        assertEquals("bin-arm64.tar.xz", splitMatches.first().companionFileName)

        // Lone universal.tar.xz without matching bin-<arch> must NOT be offered as incomplete runtime
        val loneSplitJson = """
            [
              {
                "tag_name": "jre21-incomplete",
                "draft": false,
                "assets": [
                  { "name": "universal.tar.xz", "browser_download_url": "https://example.com/universal.tar.xz" }
                ]
              }
            ]
        """.trimIndent()
        assertTrue(JreRuntimeInstaller.parseGitHubReleaseAssets(loneSplitJson, 21, "arm64-v8a").isEmpty())

        val runtimes = Files.createTempDirectory("elder_jre_test").toFile()
        try {
            val jre8 = File(runtimes, "Internal-8").apply { mkdirs() }
            File(jre8, "release").writeText("""JAVA_VERSION="1.8.0_402"""")
            val jre21 = File(runtimes, "Internal-21").apply { mkdirs() }
            File(jre21, "release").writeText("""JAVA_VERSION="21.0.5"""")

            assertEquals(jre8.name, JreRuntimeInstaller.findInstalledRuntime(runtimes, 8)?.name)
            assertEquals(jre21.name, JreRuntimeInstaller.findInstalledRuntime(runtimes, 21)?.name)
            assertNull(JreRuntimeInstaller.findInstalledRuntime(runtimes, 17))
        } finally {
            runtimes.deleteRecursively()
        }
    }

    @Test
    fun mojangDownloader_parallelPoolAndEtaAndCache() {
        assertTrue(MojangAutoDownloader.PARALLEL_DOWNLOADS in 8..16)
        assertEquals(-1L, MojangAutoDownloader.computeEtaSeconds(100L, 0L, 500L))
        assertEquals(-1L, MojangAutoDownloader.computeEtaSeconds(100L, 1000L, 0L))
        assertEquals(0L, MojangAutoDownloader.computeEtaSeconds(1000L, 1000L, 500L))
        assertEquals(10L, MojangAutoDownloader.computeEtaSeconds(500L, 1500L, 100L))
        assertEquals(1L, MojangAutoDownloader.computeEtaSeconds(950L, 1000L, 100L))

        val dir = Files.createTempDirectory("elder_cache_test").toFile()
        try {
            val file = File(dir, "cached.jar").apply { writeText("hello") }
            val hash = "aaf4c61ddcc5e8a2dabede0f3b482cd9aea9434d"
            val task = com.elderlauncher.core.runtime.DownloadTask(
                url = "https://libraries.minecraft.net/cached.jar",
                targetFile = file,
                expectedSha1 = hash,
                sizeBytes = file.length()
            )
            // First check computes SHA-1 and populates cache; second check hits cache
            assertTrue(MojangAutoDownloader.isTaskComplete(task))
            assertTrue(MojangAutoDownloader.isTaskComplete(task))

            val wrongSizeTask = task.copy(sizeBytes = file.length() + 10L)
            assertFalse(MojangAutoDownloader.isTaskComplete(wrongSizeTask))
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun jreDiagnostics_inspectsElfAbiGlibcAndLdLibraryPath() {
        val root = Files.createTempDirectory("elder_elf_test").toFile()
        try {
            // Minimal ELF64 little-endian aarch64 header (e_machine = 183 = 0xB7)
            val arm64Elf = File(root, "libjli_arm64.so")
            val arm64Header = ByteArray(64)
            arm64Header[0] = 0x7F; arm64Header[1] = 'E'.code.toByte()
            arm64Header[2] = 'L'.code.toByte(); arm64Header[3] = 'F'.code.toByte()
            arm64Header[4] = 2 // 64-bit
            arm64Header[5] = 1 // little-endian
            arm64Header[18] = 0xB7.toByte(); arm64Header[19] = 0x00
            arm64Elf.writeBytes(arm64Header)

            val arm64Info = JreRuntimeInstaller.inspectElfBinary(arm64Elf)
            assertTrue(arm64Info.isElf)
            assertEquals(64, arm64Info.bitness)
            assertEquals("arm64-v8a", arm64Info.abi)
            assertFalse(arm64Info.isGlibcLinux)
            assertTrue(JreRuntimeInstaller.isAbiCompatible(arm64Info.abi, arrayOf("arm64-v8a")))
            assertFalse(JreRuntimeInstaller.isAbiCompatible(arm64Info.abi, arrayOf("x86_64")))

            // Minimal ELF64 x86_64 header (e_machine = 62 = 0x3E) referencing libc.so.6 (glibc)
            val glibcElf = File(root, "libjvm_glibc.so")
            val glibcBytes = ByteArray(128)
            glibcBytes[0] = 0x7F; glibcBytes[1] = 'E'.code.toByte()
            glibcBytes[2] = 'L'.code.toByte(); glibcBytes[3] = 'F'.code.toByte()
            glibcBytes[4] = 2; glibcBytes[5] = 1
            glibcBytes[18] = 0x3E.toByte(); glibcBytes[19] = 0x00
            val marker = "libc.so.6\u0000".toByteArray(Charsets.ISO_8859_1)
            System.arraycopy(marker, 0, glibcBytes, 64, marker.size)
            glibcElf.writeBytes(glibcBytes)

            val glibcInfo = JreRuntimeInstaller.inspectElfBinary(glibcElf)
            assertTrue(glibcInfo.isElf)
            assertEquals("x86_64", glibcInfo.abi)
            assertTrue(glibcInfo.isGlibcLinux)

            // Verify LD_LIBRARY_PATH includes exact parent directories of libjli.so, libjvm.so, and nativeLibraryDir
            val customRuntime = File(root, "jre-nested")
            val jliDir = File(customRuntime, "lib/aarch64/jli").apply { mkdirs() }
            val jvmDir = File(customRuntime, "lib/aarch64/server").apply { mkdirs() }
            val jliFile = File(jliDir, "libjli.so").apply { writeBytes(arm64Header) }
            val jvmFile = File(jvmDir, "libjvm.so").apply { writeBytes(arm64Header) }
            val spec = JavaLaunchSpec(
                profileName = "Test",
                version = "1.21.4",
                modLoader = "Vanilla",
                gameDirPath = root.absolutePath,
                runtimesRootPath = root.absolutePath,
                selectedRuntimeName = "jre-nested",
                minRamMib = 512,
                maxRamMib = 1024,
                gcFlag = "-XX:+UseG1GC",
                customJvmArgs = "",
                resolution = "1280x720",
                offlineMode = true,
                playerName = "Tester"
            )
            val env = CubiqJvmCommandBuilder.buildEnvMap(
                spec = spec,
                runtimeDir = customRuntime,
                nativeLibraryDir = "/data/app/lib/arm64",
                tempDirPath = root.absolutePath,
                libJliFile = jliFile,
                libJvmFile = jvmFile
            )
            val ldParts = env["LD_LIBRARY_PATH"]!!.split(":")
            assertTrue(ldParts.contains(jliDir.absolutePath))
            assertTrue(ldParts.contains(jvmDir.absolutePath))
            assertTrue(ldParts.contains("/data/app/lib/arm64"))

            // Verify multi-level nested wrapper folder gets flattened by findInstalledRuntime
            val runtimesRoot = File(root, "runtimes").apply { mkdirs() }
            val nested = File(runtimesRoot, "jre-21/jdk-21.0.5/jre-inner").apply { mkdirs() }
            File(nested, "release").writeText("""JAVA_VERSION="21.0.5"""")
            val found = JreRuntimeInstaller.findInstalledRuntime(runtimesRoot, 21)
            assertNotNull(found)
            assertTrue(File(found!!, "release").isFile)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun jreInstaller_strictlyFiltersBionicAssetsAndRejectsGlibcArchives() {
        val root = Files.createTempDirectory("elder_bionic_filter_test").toFile()
        try {
            // 1. GitHub Releases filtering rejects glibc, linux-gnu, temurin, adoptium, musl, desktop
            val ghJson = """
                [
                  {
                    "tag_name": "jre21-bionic",
                    "draft": false,
                    "assets": [
                      { "name": "jre21-arm64-linux-gnu.zip", "browser_download_url": "https://example.com/jre21-arm64-linux-gnu.zip" },
                      { "name": "jre21-arm64-glibc.zip", "browser_download_url": "https://example.com/jre21-arm64-glibc.zip" },
                      { "name": "OpenJDK21-temurin-aarch64.tar.gz", "browser_download_url": "https://example.com/temurin.tar.gz" },
                      { "name": "adoptium-jre21-arm64.zip", "browser_download_url": "https://example.com/adoptium.zip" },
                      { "name": "jre21-arm64-musl.zip", "browser_download_url": "https://example.com/musl.zip" },
                      { "name": "jre21-arm64-desktop.zip", "browser_download_url": "https://example.com/desktop.zip" },
                      { "name": "jre21-arm64-android.tar.gz", "browser_download_url": "https://example.com/jre21-arm64-android.tar.gz" },
                      { "name": "jre21-arm64-bionic-android.zip", "browser_download_url": "https://example.com/jre21-arm64-bionic-android.zip" }
                    ]
                  }
                ]
            """.trimIndent()
            val matches = JreRuntimeInstaller.parseGitHubReleaseAssets(ghJson, 21, "arm64-v8a")
            assertEquals(2, matches.size)
            assertEquals("jre21-arm64-bionic-android.zip", matches.first().fileName)

            // 2. Helper to build minimal ELF64 header
            fun makeElf(machine: Int, marker: String = ""): ByteArray {
                val bytes = ByteArray(128)
                bytes[0] = 0x7F; bytes[1] = 'E'.code.toByte()
                bytes[2] = 'L'.code.toByte(); bytes[3] = 'F'.code.toByte()
                bytes[4] = 2; bytes[5] = 1
                bytes[18] = (machine and 0xFF).toByte()
                bytes[19] = ((machine shr 8) and 0xFF).toByte()
                if (marker.isNotEmpty()) {
                    val raw = marker.toByteArray(Charsets.ISO_8859_1)
                    System.arraycopy(raw, 0, bytes, 64, raw.size.coerceAtMost(bytes.size - 64))
                }
                return bytes
            }

            // 3. Helper to build zip files
            fun writeZip(target: File, entries: Map<String, ByteArray>) {
                java.util.zip.ZipOutputStream(target.outputStream()).use { zos ->
                    entries.forEach { (name, data) ->
                        zos.putNextEntry(java.util.zip.ZipEntry(name))
                        zos.write(data)
                        zos.closeEntry()
                    }
                }
            }

            // Bad header
            val badHeaderZip = File(root, "bad.zip").apply { writeText("<html>404</html>") }
            assertFalse(JreRuntimeInstaller.validateZipArchive(badHeaderZip).isValid)

            // Empty zip
            val emptyZip = File(root, "empty.zip")
            writeZip(emptyZip, emptyMap())
            assertFalse(JreRuntimeInstaller.validateZipArchive(emptyZip).isValid)

            // Missing release file
            val noReleaseZip = File(root, "no_release.zip")
            writeZip(noReleaseZip, mapOf("lib/jli/libjli.so" to makeElf(183)))
            assertFalse(JreRuntimeInstaller.validateZipArchive(noReleaseZip).isValid)

            // Missing libjli.so / libjvm.so
            val noSoZip = File(root, "no_so.zip")
            writeZip(noSoZip, mapOf("release" to """JAVA_VERSION="21.0.5"""".toByteArray()))
            assertFalse(JreRuntimeInstaller.validateZipArchive(noSoZip).isValid)

            // Desktop glibc zip
            val glibcZip = File(root, "glibc.zip")
            writeZip(
                glibcZip,
                mapOf(
                    "release" to """JAVA_VERSION="21.0.5"""".toByteArray(),
                    "lib/jli/libjli.so" to makeElf(183),
                    "lib/ld-linux-aarch64.so.1" to ByteArray(8),
                    "lib/libc.so.6" to ByteArray(8),
                    "lib/libstdc++.so.6" to ByteArray(8)
                )
            )
            val glibcZipRes = JreRuntimeInstaller.validateZipArchive(glibcZip)
            assertFalse(glibcZipRes.isValid)
            assertTrue(glibcZipRes.errorMessage!!.contains("glibc"))

            // Valid Android zip
            val validZip = File(root, "valid.zip")
            writeZip(
                validZip,
                mapOf(
                    "release" to """JAVA_VERSION="21.0.5"""".toByteArray(),
                    "lib/jli/libjli.so" to makeElf(183)
                )
            )
            assertTrue(JreRuntimeInstaller.validateZipArchive(validZip).isValid)

            // 4. Extracted runtime validation: reject GLIBCXX_, reject ABI mismatch, accept matching Bionic
            val gnuDir = File(root, "rt_gnu").apply {
                mkdirs()
                File(this, "release").writeText("""JAVA_VERSION="21.0.5"""")
                File(this, "lib/server").mkdirs()
                File(this, "lib/server/libjvm.so").writeBytes(makeElf(183, "GLIBCXX_3.4.29"))
            }
            val gnuRes = JreRuntimeInstaller.validateExtractedRuntime(gnuDir, "arm64-v8a")
            assertFalse(gnuRes.isValid)
            assertTrue(gnuRes.errorMessage!!.contains("glibc"))

            val wrongAbiDir = File(root, "rt_x64").apply {
                mkdirs()
                File(this, "release").writeText("""JAVA_VERSION="21.0.5"""")
                File(this, "lib/jli").mkdirs()
                File(this, "lib/jli/libjli.so").writeBytes(makeElf(62))
            }
            val abiRes = JreRuntimeInstaller.validateExtractedRuntime(wrongAbiDir, "arm64-v8a")
            assertFalse(abiRes.isValid)
            assertTrue(abiRes.errorMessage!!.contains("ABI mismatch"))

            val bionicDir = File(root, "rt_bionic").apply {
                mkdirs()
                File(this, "release").writeText("""JAVA_VERSION="21.0.5"""")
                File(this, "lib/jli").mkdirs()
                File(this, "lib/jli/libjli.so").writeBytes(makeElf(183))
            }
            assertTrue(JreRuntimeInstaller.validateExtractedRuntime(bionicDir, "arm64-v8a").isValid)

            // 5. findInstalledRuntime skips cached runtime containing glibc libjli.so
            val runtimesRoot = File(root, "cached_runtimes").apply { mkdirs() }
            val cachedGlibc = File(runtimesRoot, "jre-21").apply {
                mkdirs()
                File(this, "release").writeText("""JAVA_VERSION="21.0.5"""")
                File(this, "lib/jli").mkdirs()
                File(this, "lib/jli/libjli.so").writeBytes(makeElf(183, "libstdc++.so.6\u0000"))
            }
            assertNull(JreRuntimeInstaller.findInstalledRuntime(runtimesRoot, 21))
            assertTrue(cachedGlibc.isDirectory)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun cubiqFirstRuntime_resolvesLocalAndBundledPathsWithoutGitHubApi() {
        val root = Files.createTempDirectory("elder_cubiq_first_test").toFile()
        try {
            val filesDir = File(root, "files").apply { mkdirs() }
            val extDir = File(root, "ext").apply { mkdirs() }
            val gameDir = File(root, "mc").apply { mkdirs() }
            val nativeDir = File(root, "nativeLib").apply { mkdirs() }

            val searchDirs = JreRuntimeInstaller.cubiqRuntimeSearchDirs(
                filesDir = filesDir,
                externalFilesDir = extDir,
                gameDir = gameDir,
                nativeLibraryDir = nativeDir.absolutePath
            )
            assertTrue(searchDirs.any { it.absolutePath.endsWith("files/games/runtimes") })
            assertTrue(searchDirs.any { it.absolutePath.endsWith("files/runtimes") })
            assertTrue(searchDirs.any { it.absolutePath.endsWith("files/jre") })
            assertTrue(searchDirs.any { it.absolutePath.endsWith("mc/runtimes") })
            assertTrue(searchDirs.any { it.absolutePath == nativeDir.absolutePath })

            // Empty dirs return null and clear non-blocking note (no Bionic .zip error wording)
            assertNull(JreRuntimeInstaller.findLocalCubiqRuntime(searchDirs, 21))
            val note = JreRuntimeInstaller.describeMissingRuntimeNote(21, "arm64-v8a", searchDirs)
            assertTrue(note.contains("libjli.so"))
            assertTrue(note.contains("libjvm.so"))
            assertTrue(note.contains("bin/java"))
            assertFalse(note.contains("no compatible Android Bionic .zip", ignoreCase = true))

            // Local Cubiq runtime with libjli.so and NO release file & NO "bionic" filename is accepted
            val cubiqLocal = File(filesDir, "runtimes/cubiq-custom-jvm").apply {
                mkdirs()
                File(this, "lib/jli").mkdirs()
                File(this, "lib/jli/libjli.so").writeBytes(ByteArray(32))
            }
            val foundLocal = JreRuntimeInstaller.findLocalCubiqRuntime(searchDirs, 21)
            assertEquals(cubiqLocal.absolutePath, foundLocal?.absolutePath)

            // Explicit absolute path selection works directly
            val explicitDir = File(root, "custom_path_jre").apply {
                mkdirs()
                File(this, "bin").mkdirs()
                File(this, "bin/java").writeBytes(ByteArray(16))
            }
            val foundExplicit = JreRuntimeInstaller.findLocalCubiqRuntime(
                searchDirs = searchDirs,
                requiredMajor = 21,
                selectedRuntimeName = explicitDir.absolutePath
            )
            assertEquals(explicitDir.absolutePath, foundExplicit?.absolutePath)

            // Bundled nativeLibraryDir containing libjvm.so is picked up as fallback
            val bundledOnlyDirs = JreRuntimeInstaller.cubiqRuntimeSearchDirs(
                filesDir = File(root, "empty_files"),
                nativeLibraryDir = nativeDir.absolutePath
            )
            File(nativeDir, "libjvm.so").writeBytes(ByteArray(32))
            val foundBundled = JreRuntimeInstaller.findLocalCubiqRuntime(bundledOnlyDirs, 21)
            assertEquals(nativeDir.absolutePath, foundBundled?.absolutePath)

            // JavaPreflightReport.runtimeReady is true when libjli.so exists without a release file
            val report = com.elderlauncher.core.engine.JavaPreflightReport(
                nativeBridgeLoaded = true,
                runtimeDir = cubiqLocal,
                runtimeReleaseFile = null,
                libJvmFile = null,
                libJliFile = File(cubiqLocal, "lib/jli/libjli.so"),
                javaBinFile = null,
                versionDir = File(gameDir, "versions/1.21.4"),
                versionJarFile = File(gameDir, "versions/1.21.4/1.21.4.jar"),
                versionJsonFile = File(gameDir, "versions/1.21.4/1.21.4.json"),
                parsedMainClass = "net.minecraft.client.main.Main",
                parsedAssetIndex = "19",
                librariesDir = File(gameDir, "libraries"),
                libraryJarCount = 0,
                assetsDir = File(gameDir, "assets"),
                assetsReady = false,
                missingItems = emptyList()
            )
            assertTrue(report.runtimeReady)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun jreInstaller_digestVerificationAndAutoRepairWipesOnlyBrokenEntry() {
        val root = Files.createTempDirectory("elder_repair_test").toFile()
        try {
            // 1. SHA-1 and SHA-256 verification
            val sample = File(root, "runtime.zip").apply { writeText("hello") }
            val sha1 = "aaf4c61ddcc5e8a2dabede0f3b482cd9aea9434d"
            val sha256 = "2cf24dba5fb0a30e26e83b2ac5b9e29e1b161e5c1fa7425e73043362938b9824"
            assertEquals(sha256, JreRuntimeInstaller.sha256Hex(sample))
            assertTrue(JreRuntimeInstaller.verifyArchiveDigest(sample, expectedSha1 = sha1))
            assertTrue(JreRuntimeInstaller.verifyArchiveDigest(sample, expectedSha256 = sha256))
            assertFalse(JreRuntimeInstaller.verifyArchiveDigest(sample, expectedSha1 = "0".repeat(40)))
            assertFalse(JreRuntimeInstaller.verifyArchiveDigest(sample, expectedSha256 = "0".repeat(64)))

            // 2. Upstream digest / checksum parsing
            val ghJson = """
                [
                  {
                    "tag_name": "jre21-2025",
                    "draft": false,
                    "assets": [
                      {
                        "name": "jre21-arm64-android.zip",
                        "digest": "sha256:$sha256",
                        "browser_download_url": "https://example.com/jre21-arm64-android.zip"
                      }
                    ]
                  }
                ]
            """.trimIndent()
            val gh = JreRuntimeInstaller.parseGitHubReleaseAssets(ghJson, 21, "arm64-v8a")
            assertEquals(sha256, gh.first().expectedSha256)

            // Split-archive companion SHA-256 digest parsing
            val splitDigestJson = """
                [
                  {
                    "tag_name": "jre21-pojav",
                    "draft": false,
                    "assets": [
                      {
                        "name": "universal.tar.xz",
                        "digest": "sha256:$sha256",
                        "browser_download_url": "https://example.com/universal.tar.xz"
                      },
                      {
                        "name": "bin-arm64.tar.xz",
                        "digest": "sha256:$sha256",
                        "browser_download_url": "https://example.com/bin-arm64.tar.xz"
                      }
                    ]
                  }
                ]
            """.trimIndent()
            val splitCandidate = JreRuntimeInstaller.parseGitHubReleaseAssets(splitDigestJson, 21, "arm64-v8a").first()
            assertEquals(sha256, splitCandidate.expectedSha256)
            assertEquals(sha256, splitCandidate.companionExpectedSha256)

            // 3. Auto-repair detects broken/partial runtime and wipes ONLY that broken folder
            val runtimesRoot = File(root, "runtimes").apply { mkdirs() }
            val healthyDir = File(runtimesRoot, "jre-17").apply {
                mkdirs()
                File(this, "lib/jli").mkdirs()
                val elf = ByteArray(64)
                elf[0] = 0x7F; elf[1] = 'E'.code.toByte(); elf[2] = 'L'.code.toByte(); elf[3] = 'F'.code.toByte()
                elf[4] = 2; elf[5] = 1
                elf[18] = 0xB7.toByte(); elf[19] = 0x00 // arm64-v8a
                File(this, "lib/jli/libjli.so").writeBytes(elf)
            }
            val brokenPartialDir = File(runtimesRoot, "jre-21").apply {
                mkdirs()
                File(this, "release").writeText("""JAVA_VERSION="21.0.5"""")
                // Missing libjli.so, libjvm.so, and bin/java
            }
            val corruptElfDir = File(runtimesRoot, "jre-8").apply {
                mkdirs()
                File(this, "lib/jli").mkdirs()
                File(this, "lib/jli/libjli.so").writeText("corrupt-not-elf")
            }
            val unrelatedDir = File(root, "saves").apply { mkdirs() }

            assertNull(JreRuntimeInstaller.isRuntimeDirCorruptOrPartial(healthyDir, "arm64-v8a"))
            assertNotNull(JreRuntimeInstaller.isRuntimeDirCorruptOrPartial(brokenPartialDir, "arm64-v8a"))
            assertNotNull(JreRuntimeInstaller.isRuntimeDirCorruptOrPartial(corruptElfDir, "arm64-v8a"))

            val broken = JreRuntimeInstaller.findBrokenRuntimeEntries(runtimesRoot, "arm64-v8a").map { it.first.name }.toSet()
            assertEquals(setOf("jre-21", "jre-8"), broken)

            assertTrue(JreRuntimeInstaller.wipeBrokenRuntime(brokenPartialDir, listOf(runtimesRoot)))
            assertFalse(brokenPartialDir.exists())
            assertTrue(healthyDir.exists())
            // Safety guard: refuses to wipe outside allowedRootDirs or root itself
            assertFalse(JreRuntimeInstaller.wipeBrokenRuntime(unrelatedDir, listOf(runtimesRoot)))
            assertFalse(JreRuntimeInstaller.wipeBrokenRuntime(runtimesRoot, listOf(runtimesRoot)))
            assertTrue(unrelatedDir.exists())
            assertTrue(runtimesRoot.exists())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun jreInstaller_extractsRealTarXzArchiveSafely() {
        val root = Files.createTempDirectory("elder_xz_test").toFile()
        try {
            val tarXzFile = File(root, "universal.tar.xz")
            val content = "JAVA_VERSION=\"21.0.6\"\n".toByteArray(Charsets.UTF_8)
            org.tukaani.xz.XZOutputStream(
                tarXzFile.outputStream().buffered(),
                org.tukaani.xz.LZMA2Options(org.tukaani.xz.LZMA2Options.PRESET_DEFAULT)
            ).use { xz ->
                val header = ByteArray(512)
                val nameBytes = "release".toByteArray(Charsets.US_ASCII)
                System.arraycopy(nameBytes, 0, header, 0, nameBytes.size)
                val sizeOctal = content.size.toString(8).padStart(11, '0')
                System.arraycopy(sizeOctal.toByteArray(Charsets.US_ASCII), 0, header, 124, 11)
                header[156] = '0'.code.toByte()
                xz.write(header)
                xz.write(content)
                val pad = (512 - (content.size % 512)) % 512
                if (pad > 0) xz.write(ByteArray(pad))
                xz.write(ByteArray(1024))
            }

            assertTrue(JreRuntimeInstaller.detectXzMagic(tarXzFile))
            val outDir = File(root, "Internal-21").apply { mkdirs() }
            val extractedNames = mutableListOf<String>()
            JreRuntimeInstaller.extractTarXzSafely(tarXzFile, outDir) { _, name ->
                extractedNames.add(name)
            }
            assertEquals(listOf("release"), extractedNames)
            assertEquals("JAVA_VERSION=\"21.0.6\"\n", File(outDir, "release").readText())
            assertEquals(21, JreRuntimeInstaller.parseJavaMajorFromRelease(File(outDir, "release").readText()))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun accounts_serializePerAccountCosmeticsAndBuiltInMobAvatars() {
        val presets = com.elderlauncher.data.model.LauncherCatalog.avatarPresets
        assertTrue(presets.any { it.id == "avatar_steve" && !it.isMob })
        assertTrue(presets.any { it.id == "avatar_alex" && !it.isMob })
        assertTrue(presets.any { it.id == "avatar_creeper" && it.isMob })
        assertTrue(presets.any { it.id == "avatar_zombie" && it.isMob })
        assertTrue(presets.any { it.id == "avatar_enderman" && it.isMob })
        assertTrue(presets.size >= 8)

        val offlineAcct = com.elderlauncher.data.model.LauncherAccount(
            id = "acct_off",
            username = "SteveOffline",
            uuid = CubiqJvmCommandBuilder.offlineUuidFor("SteveOffline"),
            type = com.elderlauncher.data.model.AccountType.OFFLINE,
            avatarPresetId = "avatar_creeper",
            skinPresetId = "preset_emerald",
            skinModel = com.elderlauncher.data.model.SkinModel.CLASSIC,
            customSkinPath = "/tmp/steve_custom.png",
            capePresetId = "cape_emerald",
            customCapePath = null,
            lastUsedMs = 100L
        )
        val onlineAcct = com.elderlauncher.data.model.LauncherAccount(
            id = "acct_msa",
            username = "AlexOnline",
            uuid = "11111111-2222-3333-4444-555555555555",
            type = com.elderlauncher.data.model.AccountType.ONLINE,
            accessToken = "super-secret-msa-token-12345",
            avatarPresetId = "avatar_alex",
            skinPresetId = "preset_alex",
            skinModel = com.elderlauncher.data.model.SkinModel.SLIM,
            customSkinPath = null,
            capePresetId = "cape_custom",
            customCapePath = "/tmp/custom_cape.png",
            isActiveSession = true,
            lastUsedMs = 200L
        )

        val serialized = com.elderlauncher.data.LauncherRepository.serializeAccounts(listOf(offlineAcct, onlineAcct))
        val restored = com.elderlauncher.data.LauncherRepository.deserializeAccounts(serialized)
        assertEquals(2, restored.size)
        assertEquals(offlineAcct, restored[0])
        assertEquals(onlineAcct, restored[1])
        assertTrue(restored[0].isOffline)
        assertFalse(restored[1].isOffline)
        assertTrue(restored[1].hasValidOnlineToken)
    }

    @Test
    fun launchArgs_handlesOfflineAndOnlineModesAndRedactsTokensAndStaging() {
        val root = Files.createTempDirectory("elder_account_launch_test").toFile()
        try {
            val fakeSkin = File(root, "my_skin.png").apply { writeBytes(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47)) }
            val fakeCape = File(root, "my_cape.png").apply { writeBytes(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47)) }

            val onlineAccount = com.elderlauncher.data.model.LauncherAccount(
                id = "msa/user:1",
                username = "HamidMSA",
                uuid = "aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee",
                type = com.elderlauncher.data.model.AccountType.ONLINE,
                accessToken = "eyJ.secret.msa.token",
                avatarPresetId = "avatar_enderman",
                skinPresetId = "preset_alex",
                skinModel = com.elderlauncher.data.model.SkinModel.SLIM,
                customSkinPath = fakeSkin.absolutePath,
                capePresetId = "cape_custom",
                customCapePath = fakeCape.absolutePath
            )

            // 1. Stage cosmetics into .minecraft/elder_cosmetics/<safeId>/ without leaking accessToken
            val staged = com.elderlauncher.data.LauncherRepository.stageCosmeticsIntoGameDir(onlineAccount, root)
            assertNotNull(staged.stagedSkinPath)
            assertNotNull(staged.stagedCapePath)
            assertTrue(File(staged.stagedSkinPath!!).isFile)
            assertTrue(File(staged.stagedCapePath!!).isFile)
            val profileJson = File(staged.profileJsonPath!!).readText()
            assertTrue(profileJson.contains("HamidMSA"))
            assertTrue(profileJson.contains("slim"))
            assertFalse(profileJson.contains("eyJ.secret.msa.token"))

            // 2. Online launch args include MSA UUID, token, userType=msa, skin/cape properties
            val onlineSpec = JavaLaunchSpec(
                profileName = "Fabric 1.21.4",
                version = "1.21.4",
                modLoader = "Fabric",
                gameDirPath = root.absolutePath,
                runtimesRootPath = root.absolutePath,
                selectedRuntimeName = "Internal-21",
                minRamMib = 512,
                maxRamMib = 2048,
                gcFlag = "-XX:+UseG1GC",
                customJvmArgs = "",
                resolution = "1280x720",
                offlineMode = false,
                playerName = onlineAccount.username,
                accountId = onlineAccount.id,
                accountType = onlineAccount.type.id,
                accountUuid = onlineAccount.uuid,
                accessToken = onlineAccount.accessToken,
                equippedSkinPath = staged.stagedSkinPath,
                skinModel = onlineAccount.skinModel.id,
                equippedCapeId = onlineAccount.capePresetId,
                equippedCapePath = staged.stagedCapePath
            )
            val meta = CubiqJvmCommandBuilder.ParsedVersionMeta(assetIndex = "19")
            val onlineArgs = CubiqJvmCommandBuilder.buildJvmArgs(onlineSpec, meta, "/cp.jar", "/libs", root.absolutePath)
            val onlineList = onlineArgs.toList()
            assertEquals("aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee", onlineList[onlineList.indexOf("--uuid") + 1])
            assertEquals("eyJ.secret.msa.token", onlineList[onlineList.indexOf("--accessToken") + 1])
            assertEquals("msa", onlineList[onlineList.indexOf("--userType") + 1])
            assertTrue(onlineList.contains("-Delder.skin.model=slim"))
            assertTrue(onlineList.contains("-Delder.cape.path=${staged.stagedCapePath}"))

            // Log redaction hides real token
            val redacted = CubiqJvmCommandBuilder.redactArgsForLog(onlineArgs)
            assertEquals("***REDACTED***", redacted[redacted.indexOf("--accessToken") + 1])
            assertFalse(redacted.contains("eyJ.secret.msa.token"))

            // 3. Offline launch args use legacy userType and token=0
            val offlineSpec = onlineSpec.copy(
                offlineMode = true,
                accountType = "OFFLINE",
                accountUuid = "",
                accessToken = "should-be-ignored"
            )
            val offlineArgs = CubiqJvmCommandBuilder.buildJvmArgs(offlineSpec, meta, "/cp.jar", "/libs", root.absolutePath).toList()
            assertEquals("0", offlineArgs[offlineArgs.indexOf("--accessToken") + 1])
            assertEquals("legacy", offlineArgs[offlineArgs.indexOf("--userType") + 1])
            assertEquals(CubiqJvmCommandBuilder.offlineUuidFor("HamidMSA"), offlineArgs[offlineArgs.indexOf("--uuid") + 1])

            // 4. Env map exports account and cosmetic variables
            val env = CubiqJvmCommandBuilder.buildEnvMap(onlineSpec, null, "/libs", root.absolutePath)
            assertEquals("ONLINE", env["ELD_ACCOUNT_TYPE"])
            assertEquals("slim", env["ELD_SKIN_MODEL"])
            assertEquals(staged.stagedCapePath, env["ELD_CAPE_PATH"])
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun defaultJavaInstallations_onlyContainsMinecraft119() {
        val defaults = com.elderlauncher.data.model.LauncherCatalog.defaultJavaInstallations
        assertEquals(1, defaults.size)
        assertEquals("java_1_19", defaults.first().id)
        assertEquals("1.19", defaults.first().version)
        assertEquals(com.elderlauncher.data.model.ModLoader.VANILLA, defaults.first().modLoader)
    }

    @Test
    fun dynamicJavaRuntime_noHardCapAtJava21() {
        assertEquals(8, JreRuntimeInstaller.recommendedJavaMajor("1.8.9", null))
        assertEquals(17, JreRuntimeInstaller.recommendedJavaMajor("1.19", null))
        assertEquals(21, JreRuntimeInstaller.recommendedJavaMajor("1.21.4", null))
        assertEquals(25, JreRuntimeInstaller.recommendedJavaMajor("26.1", null))
        assertEquals(25, JreRuntimeInstaller.recommendedJavaMajor("26.2", null))
        assertEquals(25, JreRuntimeInstaller.recommendedJavaMajor("27.0", null))
        assertEquals(25, JreRuntimeInstaller.recommendedJavaMajor("custom-pack", 25))
        assertEquals(26, JreRuntimeInstaller.recommendedJavaMajor("custom-pack", 26))
        assertEquals(27, JreRuntimeInstaller.recommendedJavaMajor("future-mc", 27))

        val releasesJson = """
            [
              {
                "tag_name": "jre26-early",
                "draft": false,
                "assets": [
                  { "name": "jre26-arm64-android.tar.xz", "browser_download_url": "https://example.com/jre26.tar.xz" },
                  { "name": "jre26-linux-gnu.tar.gz", "browser_download_url": "https://example.com/bad.tar.gz" }
                ]
              },
              {
                "tag_name": "jre25-release",
                "draft": false,
                "assets": [
                  { "name": "jre25-arm64-android.tar.xz", "browser_download_url": "https://example.com/jre25.tar.xz" }
                ]
              },
              {
                "tag_name": "jre21-release",
                "draft": false,
                "assets": [
                  { "name": "jre21-arm64-android.zip", "browser_download_url": "https://example.com/jre21.zip" }
                ]
              },
              {
                "tag_name": "jre17-release",
                "draft": false,
                "assets": [
                  { "name": "jre17-arm64-android.zip", "browser_download_url": "https://example.com/jre17.zip" }
                ]
              },
              {
                "tag_name": "jre8-release",
                "draft": false,
                "assets": [
                  { "name": "jre8-arm64-android.zip", "browser_download_url": "https://example.com/jre8.zip" }
                ]
              }
            ]
        """.trimIndent()
        assertEquals(listOf(8, 17, 21, 25, 26), JreRuntimeInstaller.discoverAvailableJavaMajors(releasesJson))
        assertTrue(JreRuntimeInstaller.GITHUB_RELEASES_API.contains("per_page=100"))
    }

    @Test
    fun offlineYggdrasilServer_servesProfileTexturesAndWiresJvmArgs() {
        val skinPng = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 1, 2, 3, 4)
        val capePng = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 9, 8, 7, 6)
        val server = com.elderlauncher.core.runtime.OfflineYggdrasilServer(
            playerName = "AlexTester",
            playerUuid = "11111111-2222-3333-4444-555555555555",
            skinBytes = skinPng,
            isSlimModel = true,
            capeBytes = capePng
        )
        try {
            val baseUrl = server.start()
            assertTrue(baseUrl.startsWith("http://127.0.0.1:"))

            fun httpGet(url: String): Pair<Int, ByteArray> {
                val conn = java.net.URL(url).openConnection() as java.net.HttpURLConnection
                conn.connectTimeout = 3000
                conn.readTimeout = 3000
                conn.requestMethod = "GET"
                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val bytes = stream?.use { it.readBytes() } ?: ByteArray(0)
                conn.disconnect()
                return code to bytes
            }

            // 1. Metadata endpoint
            val (metaCode, metaBody) = httpGet("$baseUrl/")
            assertEquals(200, metaCode)
            val metaStr = String(metaBody, Charsets.UTF_8)
            assertTrue(metaStr.contains("OfflineYggdrasilServer"))
            assertTrue(metaStr.contains("127.0.0.1"))

            // 2. Profile endpoint with base64 textures containing slim model, skin URL, and cape URL
            val (profCode, profBody) = httpGet("$baseUrl/sessionserver/session/minecraft/profile/11111111222233334444555555555555")
            assertEquals(200, profCode)
            val profJson = org.json.JSONObject(String(profBody, Charsets.UTF_8))
            val b64Value = profJson.getJSONArray("properties").getJSONObject(0).getString("value")
            val decoded = org.json.JSONObject(String(java.util.Base64.getDecoder().decode(b64Value), Charsets.UTF_8))
            val textures = decoded.getJSONObject("textures")
            val skinUrl = textures.getJSONObject("SKIN").getString("url")
            assertEquals("slim", textures.getJSONObject("SKIN").getJSONObject("metadata").getString("model"))
            val capeUrl = textures.getJSONObject("CAPE").getString("url")

            // 3. Texture bytes match exactly
            val (skinCode, returnedSkin) = httpGet(skinUrl)
            assertEquals(200, skinCode)
            org.junit.Assert.assertArrayEquals(skinPng, returnedSkin)

            val (capeCode, returnedCape) = httpGet(capeUrl)
            assertEquals(200, capeCode)
            org.junit.Assert.assertArrayEquals(capePng, returnedCape)

            // 4. Reject invalid hash cleanly
            val (badCode, _) = httpGet("$baseUrl/textures/skin/../../etc/passwd.png")
            assertEquals(404, badCode)

            // 5. JVM args wire Java 25+ unsafe flag, custom API hosts, and authlib-injector javaagent
            val spec = JavaLaunchSpec(
                profileName = "MC 26.1",
                version = "26.1",
                modLoader = "Vanilla",
                gameDirPath = "/tmp/mc",
                runtimesRootPath = "/tmp/rt",
                selectedRuntimeName = "Auto-detect (Dynamic)",
                minRamMib = 512,
                maxRamMib = 2048,
                gcFlag = "-XX:+UseG1GC",
                customJvmArgs = "",
                resolution = "1280x720",
                offlineMode = true,
                playerName = "AlexTester",
                requiredJavaMajor = 25,
                yggdrasilBaseUrl = baseUrl,
                yggdrasilPrefetchedMeta = server.prefetchedMetaBase64(),
                authlibInjectorJarPath = "/tmp/mc/authlib-injector.jar"
            )
            val args = CubiqJvmCommandBuilder.buildJvmArgs(
                spec,
                CubiqJvmCommandBuilder.ParsedVersionMeta(assetIndex = "26"),
                "/cp.jar",
                "/libs",
                "/tmp/tmp"
            ).toList()
            assertTrue(args.contains("--sun-misc-unsafe-memory-access=allow"))
            assertTrue(args.contains("-javaagent:/tmp/mc/authlib-injector.jar=$baseUrl"))
            assertTrue(args.contains("-Dauthlibinjector.side=client"))
            assertTrue(args.any { it.startsWith("-Dauthlibinjector.yggdrasil.prefetched=") })
            assertTrue(args.contains("-Dminecraft.api.env=custom"))
            assertTrue(args.contains("-Dminecraft.api.session.host=$baseUrl/sessionserver"))
        } finally {
            server.close()
        }
    }

    @Test
    fun bundledSkinAssets_existAndAreValidPng() {
        val pngMagic = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
        listOf("src/main/assets/skins/steve.png", "src/main/assets/skins/alex.png").forEach { rel ->
            val file = File(rel).takeIf(File::isFile) ?: File("app/$rel")
            assertTrue("Expected skin asset at ${file.absolutePath}", file.isFile)
            val header = file.inputStream().use { s -> ByteArray(8).also { assertEquals(8, s.read(it)) } }
            org.junit.Assert.assertArrayEquals("Invalid PNG header for $rel", pngMagic, header)
        }
    }

    @Test
    fun bedrockStorage_filtersAndResolvesDownloads() {
        val mgr = com.elderlauncher.data.storage.BedrockStorageManager

        assertTrue(mgr.isSupportedBedrockDownload("https://example.com/files/cool_mod.mcpack"))
        assertTrue(mgr.isSupportedBedrockDownload("https://example.com/files/mega_addon.mcaddon"))
        assertTrue(mgr.isSupportedBedrockDownload("https://example.com/files/survival.mcworld"))
        assertTrue(mgr.isSupportedBedrockDownload("https://example.com/files/skyblock.mctemplate"))
        assertTrue(mgr.isSupportedBedrockDownload("https://example.com/files/textures.zip"))
        assertTrue(
            mgr.isSupportedBedrockDownload(
                url = "https://www.curseforge.com/minecraft-bedrock/addons/test/download",
                contentDisposition = "attachment; filename=\"EmeraldPack.mcaddon\""
            )
        )
        assertTrue(
            mgr.isSupportedBedrockDownload(
                url = "https://mediafilez.forgecdn.net/files/123/456/blob",
                mimeType = "application/octet-stream"
            )
        )
        assertFalse(mgr.isSupportedBedrockDownload("https://example.com/app.apk", mimeType = "application/vnd.android.package-archive"))
        assertFalse(mgr.isSupportedBedrockDownload("https://example.com/installer.exe", mimeType = "application/x-msdownload"))

        assertEquals(
            "Emerald_Pack.mcaddon",
            mgr.resolveDownloadFileName(
                url = "https://www.curseforge.com/download/999",
                contentDisposition = "attachment; filename=\"Emerald_Pack.mcaddon\""
            )
        )
        assertEquals(
            "Fancy Shader.mcpack",
            mgr.resolveDownloadFileName(
                url = "https://cdn.example.com/dl",
                contentDisposition = "attachment; filename*=UTF-8''Fancy%20Shader.mcpack"
            )
        )
        assertEquals(
            "cool_world.mcworld",
            mgr.resolveDownloadFileName(url = "https://example.com/files/cool_world.mcworld?token=abc")
        )
        assertEquals("evil.mcpack", mgr.resolveDownloadFileName(url = "https://example.com/../../evil.mcpack"))
    }

    @Test
    fun bedrockStorage_inspectsAndClassifiesAllPackageTypes() {
        val root = Files.createTempDirectory("elder_br_inspect").toFile()
        val mgr = com.elderlauncher.data.storage.BedrockStorageManager
        fun zipBytes(entries: Map<String, ByteArray>): ByteArray {
            val bos = java.io.ByteArrayOutputStream()
            java.util.zip.ZipOutputStream(bos).use { zos ->
                entries.forEach { (name, data) ->
                    zos.putNextEntry(java.util.zip.ZipEntry(name))
                    zos.write(data)
                    zos.closeEntry()
                }
            }
            return bos.toByteArray()
        }
        fun writeZipFile(file: File, entries: Map<String, ByteArray>) {
            file.writeBytes(zipBytes(entries))
        }
        val fakeIcon = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 1, 2, 3, 4)

        try {
            val bpFile = File(root, "dragon_bp.mcpack")
            writeZipFile(
                bpFile,
                mapOf(
                    "manifest.json" to """{"header":{"name":"Dragon Behavior","description":"Adds dragons"},"modules":[{"type":"data"}]}""".toByteArray(),
                    "pack_icon.png" to fakeIcon
                )
            )
            val bpMeta = mgr.inspectPackageArchive(bpFile)
            assertEquals(com.elderlauncher.data.model.BedrockPackageType.BEHAVIOR_PACK, bpMeta.type)
            assertEquals("Dragon Behavior", bpMeta.displayName)
            assertEquals("Adds dragons", bpMeta.description)
            org.junit.Assert.assertArrayEquals(fakeIcon, bpMeta.iconBytes)

            val rpFile = File(root, "emerald_ui.mcpack")
            writeZipFile(
                rpFile,
                mapOf("manifest.json" to """{"header":{"name":"Emerald UI"},"modules":[{"type":"resources"}]}""".toByteArray())
            )
            assertEquals(com.elderlauncher.data.model.BedrockPackageType.RESOURCE_PACK, mgr.inspectPackageArchive(rpFile).type)

            val shaderFile = File(root, "water_glow.mcpack")
            writeZipFile(
                shaderFile,
                mapOf(
                    "manifest.json" to """{"header":{"name":"Water Glow"},"modules":[{"type":"resources"}]}""".toByteArray(),
                    "shaders/glsl/water.fsh" to "void main(){}".toByteArray()
                )
            )
            assertEquals(com.elderlauncher.data.model.BedrockPackageType.SHADER_PACK, mgr.inspectPackageArchive(shaderFile).type)

            val worldFile = File(root, "castle.mcworld")
            writeZipFile(
                worldFile,
                mapOf(
                    "level.dat" to byteArrayOf(1, 2, 3),
                    "levelname.txt" to "Emerald Castle".toByteArray()
                )
            )
            val worldMeta = mgr.inspectPackageArchive(worldFile)
            assertEquals(com.elderlauncher.data.model.BedrockPackageType.WORLD, worldMeta.type)
            assertEquals("Emerald Castle", worldMeta.displayName)

            val templateFile = File(root, "skyblock.mctemplate")
            writeZipFile(
                templateFile,
                mapOf("level.dat" to byteArrayOf(4, 5, 6), "levelname.txt" to "Skyblock Base".toByteArray())
            )
            assertEquals(com.elderlauncher.data.model.BedrockPackageType.WORLD_TEMPLATE, mgr.inspectPackageArchive(templateFile).type)

            val addonFile = File(root, "complete_pack.mcaddon")
            writeZipFile(
                addonFile,
                mapOf(
                    "pack_bp.mcpack" to zipBytes(mapOf("manifest.json" to """{"header":{"name":"My BP"},"modules":[{"type":"script"}]}""".toByteArray())),
                    "pack_rp.mcpack" to zipBytes(mapOf("manifest.json" to """{"header":{"name":"My RP"},"modules":[{"type":"resources"}]}""".toByteArray()))
                )
            )
            val addonMeta = mgr.inspectPackageArchive(addonFile)
            assertEquals(com.elderlauncher.data.model.BedrockPackageType.ADDON_BUNDLE, addonMeta.type)
            assertEquals(2, addonMeta.nestedMcpacks.size)

            val listed = mgr.listDownloadedPackages(root)
            assertEquals(6, listed.size)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun bedrockStorage_exportsToExpectedFoldersSplitsAddonsAndBlocksZipSlip() {
        val root = Files.createTempDirectory("elder_br_export").toFile()
        val mgr = com.elderlauncher.data.storage.BedrockStorageManager
        fun zipBytes(entries: Map<String, ByteArray>): ByteArray {
            val bos = java.io.ByteArrayOutputStream()
            java.util.zip.ZipOutputStream(bos).use { zos ->
                entries.forEach { (name, data) ->
                    zos.putNextEntry(java.util.zip.ZipEntry(name))
                    zos.write(data)
                    zos.closeEntry()
                }
            }
            return bos.toByteArray()
        }

        try {
            val comMojang = File(root, "games/com.mojang").apply { mkdirs() }
            val modsDir = File(root, "mods").apply { mkdirs() }

            // 1. Behavior pack (wrapped in a single parent dir) -> behavior_packs/ (or development_behavior_packs/)
            val bpFile = File(modsDir, "bp.mcpack").apply {
                writeBytes(
                    zipBytes(
                        mapOf(
                            "wrapper/manifest.json" to """{"header":{"name":"Mob AI"},"modules":[{"type":"data"}]}""".toByteArray(),
                            "wrapper/entities/mob.json" to "{}".toByteArray()
                        )
                    )
                )
            }
            val bpRes = mgr.exportPackageToGame(bpFile, comMojang, useDevFolders = false)
            assertTrue(bpRes.success)
            assertTrue(bpRes.installedFolders.any { it.startsWith("behavior_packs/") })
            assertTrue(File(comMojang, "behavior_packs/Mob AI/manifest.json").isFile)

            val bpDevRes = mgr.exportPackageToGame(bpFile, comMojang, useDevFolders = true)
            assertTrue(bpDevRes.success)
            assertTrue(bpDevRes.installedFolders.any { it.startsWith("development_behavior_packs/") })
            assertTrue(File(comMojang, "development_behavior_packs/Mob AI/manifest.json").isFile)

            // 2. Shader pack -> resource_packs/
            val shaderFile = File(modsDir, "glow_shader.mcpack").apply {
                writeBytes(
                    zipBytes(
                        mapOf(
                            "manifest.json" to """{"header":{"name":"Glow Shader"},"modules":[{"type":"resources"}]}""".toByteArray(),
                            "shaders/main.fsh" to "void main(){}".toByteArray()
                        )
                    )
                )
            }
            val shaderRes = mgr.exportPackageToGame(shaderFile, comMojang, useDevFolders = false)
            assertTrue(shaderRes.success)
            assertTrue(File(comMojang, "resource_packs/Glow Shader/shaders/main.fsh").isFile)

            // 3. .mcaddon bundle splits nested BP + RP into respective folders
            val addonFile = File(modsDir, "combo.mcaddon").apply {
                writeBytes(
                    zipBytes(
                        mapOf(
                            "combo_bp.mcpack" to zipBytes(mapOf("manifest.json" to """{"header":{"name":"Combo BP"},"modules":[{"type":"data"}]}""".toByteArray())),
                            "combo_rp.mcpack" to zipBytes(mapOf("manifest.json" to """{"header":{"name":"Combo RP"},"modules":[{"type":"resources"}]}""".toByteArray()))
                        )
                    )
                )
            }
            val addonRes = mgr.exportPackageToGame(addonFile, comMojang, useDevFolders = false)
            assertTrue(addonRes.success)
            assertEquals(2, addonRes.installedFolders.size)
            assertTrue(File(comMojang, "behavior_packs/Combo BP/manifest.json").isFile)
            assertTrue(File(comMojang, "resource_packs/Combo RP/manifest.json").isFile)

            // 4. World template -> world_templates/
            val tplFile = File(modsDir, "template.mctemplate").apply {
                writeBytes(zipBytes(mapOf("level.dat" to byteArrayOf(1), "levelname.txt" to "Desert Base".toByteArray())))
            }
            val tplRes = mgr.exportPackageToGame(tplFile, comMojang)
            assertTrue(tplRes.success)
            assertTrue(File(comMojang, "world_templates/Desert Base/level.dat").isFile)

            // 5. Zip-Slip path traversal archive must be rejected safely
            val evilFile = File(modsDir, "evil.mcpack").apply {
                writeBytes(zipBytes(mapOf("../../escaped.txt" to "pwned".toByteArray())))
            }
            val evilRes = mgr.exportPackageToGame(evilFile, comMojang)
            assertFalse(evilRes.success)
            assertFalse(File(root, "escaped.txt").exists())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun bedrockStorage_scansWorldsExportsMcworldAndReimports() {
        val root = Files.createTempDirectory("elder_br_worlds").toFile()
        val mgr = com.elderlauncher.data.storage.BedrockStorageManager
        try {
            val missingDir = File(root, "does_not_exist")
            assertTrue(mgr.scanBedrockWorlds(listOf("Missing" to missingDir)).isEmpty())

            val sourceMojang = File(root, "source/com.mojang")
            val worldDir = File(sourceMojang, "minecraftWorlds/abc123").apply { mkdirs() }
            File(worldDir, "levelname.txt").writeText("Hamid Survival")
            File(worldDir, "level.dat").writeBytes(byteArrayOf(0x01, 0x02, 0x03, 0x04))
            File(worldDir, "db").mkdirs()
            File(worldDir, "db/00001.ldb").writeBytes(ByteArray(128))
            File(worldDir, "db/LOCK.lock").writeText("temp lock")

            val scanned = mgr.scanBedrockWorlds(listOf("Elder Sandbox" to sourceMojang, "Missing" to missingDir))
            assertEquals(1, scanned.size)
            assertEquals("Hamid Survival", scanned.first().worldName)
            assertEquals("Elder Sandbox", scanned.first().sourceLabel)
            assertTrue(scanned.first().sizeBytes > 0L)

            val exportFile = File(root, "exports/Hamid Survival.mcworld")
            val exported = mgr.exportWorldToMcworld(worldDir, exportFile)
            assertTrue(exported.success)
            assertTrue(exportFile.isFile && exportFile.length() > 0L)

            // Verify .lock file was excluded from exported .mcworld
            val entryNames = mutableSetOf<String>()
            java.util.zip.ZipInputStream(exportFile.inputStream()).use { zis ->
                var e = zis.nextEntry
                while (e != null) {
                    entryNames.add(e.name)
                    e = zis.nextEntry
                }
            }
            assertTrue(entryNames.contains("level.dat"))
            assertTrue(entryNames.contains("levelname.txt"))
            assertTrue(entryNames.contains("db/00001.ldb"))
            assertFalse(entryNames.any { it.endsWith(".lock") })

            // Round-trip re-import into a fresh com.mojang folder
            val destMojang = File(root, "dest/com.mojang").apply { mkdirs() }
            val reimport = mgr.exportPackageToGame(exportFile, destMojang)
            assertTrue(reimport.success)
            assertTrue(reimport.installedFolders.any { it.startsWith("minecraftWorlds/") })
            assertTrue(File(destMojang, "minecraftWorlds/Hamid Survival/levelname.txt").isFile)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun javaContent_inspectsModsAndShadersAndTogglesDisabled() {
        val root = Files.createTempDirectory("elder_java_content_test").toFile()
        val mgr = com.elderlauncher.data.storage.JavaContentManager
        fun writeZip(target: File, entries: Map<String, ByteArray>) {
            java.util.zip.ZipOutputStream(target.outputStream()).use { zos ->
                entries.forEach { (name, data) ->
                    zos.putNextEntry(java.util.zip.ZipEntry(name))
                    zos.write(data)
                    zos.closeEntry()
                }
            }
        }
        val fakeIcon = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 1, 2, 3, 4)
        try {
            val modsDir = mgr.modsDirFor(root).apply { mkdirs() }
            val shadersDir = mgr.shaderpacksDirFor(root).apply { mkdirs() }

            // Fabric mod JAR with icon
            val fabricJar = File(modsDir, "sodium-0.5.jar")
            writeZip(
                fabricJar,
                mapOf(
                    "fabric.mod.json" to """{"id":"sodium","name":"Sodium","version":"0.5.8","description":"Fast renderer","authors":["jellysquid3"],"icon":"assets/sodium/icon.png"}""".toByteArray(),
                    "assets/sodium/icon.png" to fakeIcon
                )
            )
            // Forge mod JAR
            val forgeJar = File(modsDir, "jei-1.19.jar.disabled")
            writeZip(
                forgeJar,
                mapOf(
                    "META-INF/mods.toml" to """
                        modId = "jei"
                        displayName = "Just Enough Items"
                        version = "11.6.0"
                        authors = "mezz"
                        description = "Item viewer"
                    """.trimIndent().toByteArray()
                )
            )
            // Shader pack ZIP
            val shaderZip = File(shadersDir, "complementary.zip")
            writeZip(
                shaderZip,
                mapOf(
                    "pack.mcmeta" to """{"pack":{"description":"§aVibrant lighting"}}""".toByteArray(),
                    "shaders/shaders.properties" to "profile.LOW=1\nprofile.HIGH=2\n".toByteArray(),
                    "shaders/gbuffers_terrain.fsh" to "void main(){}".toByteArray(),
                    "pack.png" to fakeIcon
                )
            )

            val mods = mgr.listContentItems(root, com.elderlauncher.data.model.JavaContentTab.MODS)
            assertEquals(2, mods.size)
            assertTrue(mods[0].enabled)
            assertEquals("Sodium", mods[0].displayName)
            assertEquals("0.5.8", mods[0].version)
            assertEquals("Fabric", mods[0].loaderHint)
            assertEquals("jellysquid3", mods[0].author)
            org.junit.Assert.assertArrayEquals(fakeIcon, mods[0].iconBytes)

            assertFalse(mods[1].enabled)
            assertEquals("Just Enough Items", mods[1].displayName)
            assertEquals("Forge", mods[1].loaderHint)

            // Toggle Sodium enabled -> .disabled, then back -> enabled
            val disabledRes = mgr.toggleContentEnabled(fabricJar)
            assertTrue(disabledRes.isSuccess)
            assertTrue(disabledRes.getOrThrow().name.endsWith(".jar.disabled"))
            assertFalse(mgr.isEnabledFileName(disabledRes.getOrThrow().name))

            val reEnabledRes = mgr.toggleContentEnabled(disabledRes.getOrThrow())
            assertTrue(reEnabledRes.isSuccess)
            assertEquals("sodium-0.5.jar", reEnabledRes.getOrThrow().name)
            assertTrue(mgr.isEnabledFileName(reEnabledRes.getOrThrow().name))

            val shaders = mgr.listContentItems(root, com.elderlauncher.data.model.JavaContentTab.SHADERS)
            assertEquals(1, shaders.size)
            assertTrue(shaders.first().isShader)
            assertEquals("Vibrant lighting", shaders.first().description)
            assertTrue(shaders.first().loaderHint.contains("1 pass"))
            assertTrue(shaders.first().loaderHint.contains("2 profiles"))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun javaContent_buildsAndParsesModrinthApiResponses() {
        val mgr = com.elderlauncher.data.storage.JavaContentManager

        val searchUrl = mgr.buildModrinthSearchUrl("sodium", com.elderlauncher.data.model.JavaContentTab.MODS, "1.19", "Fabric")
        assertTrue(searchUrl.startsWith("https://api.modrinth.com/v2/search?"))
        assertTrue(searchUrl.contains("query=sodium"))
        assertTrue(searchUrl.contains("project_type%3Amod"))
        assertTrue(searchUrl.contains("versions%3A1.19"))
        assertTrue(searchUrl.contains("categories%3Afabric"))

        val shaderUrl = mgr.buildModrinthSearchUrl("bsl", com.elderlauncher.data.model.JavaContentTab.SHADERS, "1.19", "Vanilla")
        assertTrue(shaderUrl.contains("project_type%3Ashader"))
        assertFalse(shaderUrl.contains("categories%3Avanilla"))

        val searchJson = """
            {
              "hits": [
                {
                  "project_id": "AANobbMI",
                  "slug": "sodium",
                  "title": "Sodium",
                  "description": "Rendering optimization mod",
                  "author": "jellysquid3",
                  "downloads": 12500000,
                  "project_type": "mod",
                  "icon_url": "https://cdn.modrinth.com/data/AANobbMI/icon.png",
                  "categories": ["fabric", "optimization"]
                },
                {
                  "project_id": "bad",
                  "title": ""
                }
              ]
            }
        """.trimIndent()
        val hits = mgr.parseModrinthSearchJson(searchJson)
        assertEquals(1, hits.size)
        assertEquals("AANobbMI", hits.first().projectId)
        assertEquals("https://cdn.modrinth.com/data/AANobbMI/icon.png", hits.first().iconUrl)
        assertEquals("12.5M", mgr.formatCompactDownloads(hits.first().downloads))

        val versionsJson = """
            [
              {
                "id": "v_old",
                "version_number": "0.4.0",
                "version_type": "release",
                "game_versions": ["1.18.2"],
                "loaders": ["fabric"],
                "files": [{ "filename": "sodium-1.18.2.jar", "url": "https://cdn.modrinth.com/sodium-1.18.2.jar", "primary": true, "size": 100 }]
              },
              {
                "id": "v_match",
                "version_number": "0.4.4",
                "version_type": "release",
                "game_versions": ["1.19"],
                "loaders": ["fabric"],
                "files": [{
                  "filename": "sodium-fabric-1.19.jar",
                  "url": "https://cdn.modrinth.com/sodium-fabric-1.19.jar",
                  "primary": true,
                  "size": 250,
                  "hashes": { "sha1": "aaf4c61ddcc5e8a2dabede0f3b482cd9aea9434d" }
                }]
              }
            ]
        """.trimIndent()
        val picked = mgr.parseModrinthVersionsJson(versionsJson, "jar", "1.19", "Fabric")
        assertNotNull(picked)
        assertEquals("v_match", picked!!.versionId)
        assertEquals("sodium-fabric-1.19.jar", picked.fileName)
        assertEquals("aaf4c61ddcc5e8a2dabede0f3b482cd9aea9434d", picked.sha1)
    }

    @Test
    fun directoryOpener_convertsExternalPathsToPrimaryDocumentIds() {
        val opener = com.elderlauncher.utils.DirectoryOpener
        assertEquals("primary:", opener.toPrimaryDocumentId("/storage/emulated/0"))
        assertEquals("primary:Games/Minecraft", opener.toPrimaryDocumentId("/storage/emulated/0/Games/Minecraft"))
        assertEquals("primary:Android/data/com.elderlauncher/files", opener.toPrimaryDocumentId("/storage/emulated/0/Android/data/com.elderlauncher/files"))
        assertNull(opener.toPrimaryDocumentId("/data/user/0/com.elderlauncher/files/.minecraft"))
    }

    @Test
    fun bedrockDetection_returnsOnlyDeviceInstalledVersions() {
        val noneInstalled = com.elderlauncher.data.model.BedrockInfo()
        assertTrue(LauncherCatalog.detectInstalledBedrockInstallations(noneInstalled).isEmpty())

        val releaseOnly = com.elderlauncher.data.model.BedrockInfo(
            isInstalled = true,
            versionName = "1.21.51",
            releaseInstalled = true,
            releaseVersion = "1.21.51"
        )
        val relList = LauncherCatalog.detectInstalledBedrockInstallations(releaseOnly)
        assertEquals(1, relList.size)
        assertEquals("1.21.51", relList.first().version)
        assertEquals("Release", relList.first().channel)
        assertFalse(relList.first().isCustom)

        val betaOnly = com.elderlauncher.data.model.BedrockInfo(
            isInstalled = true,
            versionName = "1.21.60.23 (Beta)",
            betaInstalled = true,
            betaVersion = "1.21.60.23"
        )
        val betaList = LauncherCatalog.detectInstalledBedrockInstallations(betaOnly)
        assertEquals(1, betaList.size)
        assertEquals("Preview", betaList.first().channel)

        val bothInstalled = com.elderlauncher.data.model.BedrockInfo(
            isInstalled = true,
            versionName = "1.21.51",
            releaseInstalled = true,
            releaseVersion = "1.21.51",
            betaInstalled = true,
            betaVersion = "1.21.60.23"
        )
        val bothList = LauncherCatalog.detectInstalledBedrockInstallations(bothInstalled)
        assertEquals(2, bothList.size)
        assertEquals(listOf("Release", "Preview"), bothList.map { it.channel })
    }

    @Test
    fun profileTabs_mergeProfileSettingsSkinsAndCapes() {
        val tabs = com.elderlauncher.data.model.ProfileTab.entries
        assertEquals(
            listOf(
                com.elderlauncher.data.model.ProfileTab.PROFILE,
                com.elderlauncher.data.model.ProfileTab.SKINS,
                com.elderlauncher.data.model.ProfileTab.CAPES
            ),
            tabs
        )
    }
}


