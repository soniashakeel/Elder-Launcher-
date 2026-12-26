package com.elderlauncher

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.elderlauncher.core.engine.CubiqRenderer
import com.elderlauncher.core.engine.JavaLaunchSpec
import com.elderlauncher.core.engine.JavaPreflightReport
import com.elderlauncher.core.runtime.BackgroundDownloadManager
import com.elderlauncher.core.runtime.BackgroundDownloadState
import com.elderlauncher.core.runtime.BackgroundDownloadStatus
import com.elderlauncher.core.runtime.CubiqGameLaunchActivity
import com.elderlauncher.core.runtime.CubiqLaunchConfig
import com.elderlauncher.core.runtime.DownloadPhase
import com.elderlauncher.core.runtime.DownloadProgress
import com.elderlauncher.core.runtime.LaunchLogSanitizer
import com.elderlauncher.core.runtime.MojangAutoDownloader
import com.elderlauncher.core.runtime.VersionDownloadRequest
import com.elderlauncher.data.LauncherRepository
import com.elderlauncher.data.model.AccountType
import com.elderlauncher.data.model.LauncherAccount
import com.elderlauncher.data.model.LauncherScreen
import com.elderlauncher.data.storage.BedrockStorageManager
import com.elderlauncher.ui.LauncherViewModel
import com.elderlauncher.utils.DirectoryOpenResult
import com.elderlauncher.utils.DirectoryOpener
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.BufferedOutputStream
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
class AuditHardeningTest {

    @Test
    fun sanitizerRedactsSensitiveTokensAndPreservesOfflineZero() {
        val rawLine = "--accessToken eyJ.secret.value --refreshToken rt_12345 Authorization: Bearer abc.def-ghi API_KEY=my-secret-key"
        val clean = LaunchLogSanitizer.redactSensitiveLine(rawLine)
        assertFalse(clean.contains("eyJ.secret.value"))
        assertFalse(clean.contains("rt_12345"))
        assertFalse(clean.contains("abc.def-ghi"))
        assertFalse(clean.contains("my-secret-key"))
        assertTrue(clean.contains(LaunchLogSanitizer.REDACTED_PLACEHOLDER))

        val offlineArgs = arrayOf("--username", "Steve", "--accessToken", "0")
        val redactedOffline = LaunchLogSanitizer.redactArgs(offlineArgs)
        assertEquals("0", redactedOffline[redactedOffline.indexOf("--accessToken") + 1])

        val onlineJson = """{"accessToken":"super-secret-json-token","player":"Alex"}"""
        val cleanJson = LaunchLogSanitizer.redactSensitiveLine(onlineJson)
        assertFalse(cleanJson.contains("super-secret-json-token"))
        assertTrue(cleanJson.contains("Alex"))
    }

    @Test
    fun dataModelToStringNeverLeaksAccessToken() {
        val secret = "very-private-msa-token-999"
        val account = LauncherAccount(
            id = "acct_1",
            username = "Hamid",
            uuid = "00000000-0000-0000-0000-000000000001",
            type = AccountType.ONLINE,
            accessToken = secret
        )
        val spec = JavaLaunchSpec(
            profileName = "Main",
            version = "1.21.4",
            modLoader = "Fabric",
            gameDirPath = "/tmp/mc",
            runtimesRootPath = "/tmp/jre",
            selectedRuntimeName = "Auto",
            minRamMib = 512,
            maxRamMib = 2048,
            gcFlag = "-XX:+UseG1GC",
            customJvmArgs = "",
            resolution = "1280x720",
            offlineMode = false,
            playerName = "Hamid",
            accountId = "acct_1",
            accountType = "ONLINE",
            accessToken = secret
        )
        val req = VersionDownloadRequest(
            profileName = "Main",
            version = "1.21.4",
            loader = "Fabric",
            minRam = 512,
            maxRam = 2048,
            gcFlag = "-XX:+UseG1GC",
            jvmArgs = "",
            resolution = "1280x720",
            offline = false,
            gameDirPath = "/tmp/mc",
            runtimesRootPath = "/tmp/jre",
            runtimeName = "Auto",
            playerName = "Hamid",
            rendererName = CubiqRenderer.GL4ES.name,
            skinPath = null,
            skinModel = "classic",
            capeId = "cape_none",
            capePath = null,
            accountId = "acct_1",
            accountType = "ONLINE",
            accountUuid = "00000000-0000-0000-0000-000000000001",
            accessToken = secret,
            avatarPresetId = "avatar_steve",
            jreMirrorBaseUrl = ""
        )
        assertFalse(account.toString().contains(secret))
        assertFalse(spec.toString().contains(secret))
        assertFalse(req.toString().contains(secret))
    }

    @Test
    fun launchIntentOmitsRawTokenAndResolvesFromRepository() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = LauncherRepository(context)
        val secret = "repo-stored-online-token-42"
        val account = LauncherAccount(
            id = "acct_online_test",
            username = "Builder",
            uuid = "11111111-1111-1111-1111-111111111111",
            type = AccountType.ONLINE,
            accessToken = secret
        )
        repo.saveAccounts(listOf(account))

        val intent = CubiqGameLaunchActivity.createIntent(
            context = context,
            profileName = "Test",
            version = "1.20.4",
            loader = "Vanilla",
            minRam = 512,
            maxRam = 2048,
            gcFlag = "-XX:+UseG1GC",
            jvmArgs = "",
            resolution = "1280x720",
            offline = false,
            accountId = account.id,
            accountType = "ONLINE",
            accountUuid = account.uuid,
            accessToken = secret
        )
        @Suppress("DEPRECATION")
        assertFalse(intent.hasExtra(CubiqGameLaunchActivity.EXTRA_ACCESS_TOKEN))

        val parsed = CubiqLaunchConfig.fromIntent(intent)
        assertNotNull(parsed)
        val resolved = CubiqLaunchConfig.resolveAccessToken(repo, parsed!!)
        assertEquals(secret, resolved)

        val offlineConfig = parsed.copy(offline = true, accountType = "OFFLINE")
        assertEquals("", CubiqLaunchConfig.resolveAccessToken(repo, offlineConfig))
    }

    @Test
    fun accountTokensEncryptedAtRestAndLegacyPlaintextMigrates() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("elder_beta", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        val repo = LauncherRepository(context)
        val secret = "msa-encrypted-at-rest-secret-777"

        val account = LauncherAccount(
            id = "acct_enc_1",
            username = "SecurePlayer",
            uuid = "22222222-2222-2222-2222-222222222222",
            type = AccountType.ONLINE,
            accessToken = secret
        )
        repo.saveAccounts(listOf(account))

        val storedJson = prefs.getString("launcher_accounts_json", "").orEmpty()
        assertFalse("Plaintext token must not be written to SharedPreferences", storedJson.contains(secret))
        assertTrue(storedJson.contains(LauncherRepository.ENCRYPTED_TOKEN_PREFIX))

        val reloaded = repo.findAccountById(account.id)
        assertNotNull(reloaded)
        assertEquals(secret, reloaded!!.accessToken)

        // Simulate a legacy plaintext stored entry and confirm loadAccounts() migrates it in place.
        val legacyJson = """[{"id":"acct_legacy","username":"LegacyUser","uuid":"33333333-3333-3333-3333-333333333333","type":"ONLINE","accessToken":"legacy-plain-token-555"}]"""
        prefs.edit().putString("launcher_accounts_json", legacyJson).commit()
        val migrated = repo.loadAccounts()
        assertEquals("legacy-plain-token-555", migrated.single().accessToken)
        val migratedJson = prefs.getString("launcher_accounts_json", "").orEmpty()
        assertFalse("Migrated token must no longer be plaintext", migratedJson.contains("legacy-plain-token-555"))
        assertTrue(migratedJson.contains(LauncherRepository.ENCRYPTED_TOKEN_PREFIX))
    }

    @Test
    fun decryptionFailureMarksAccountNeedsReauthAndClearsOnResave() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("elder_beta", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        val repo = LauncherRepository(context)

        val badMalformed = LauncherRepository.decryptTokenFromStorage("${LauncherRepository.ENCRYPTED_TOKEN_PREFIX}no-colon-payload")
        assertTrue(badMalformed.decryptionFailed)
        assertEquals("", badMalformed.plainToken)

        val corruptJson = """[{"id":"acct_corrupt","username":"CorruptUser","uuid":"55555555-5555-5555-5555-555555555555","type":"ONLINE","accessToken":"${LauncherRepository.ENCRYPTED_TOKEN_PREFIX}AAAA:BBBB","isActiveSession":true}]"""
        prefs.edit().putString("launcher_accounts_json", corruptJson).commit()

        val loaded = repo.loadAccounts().single()
        assertTrue("Corrupt encrypted token must flag needsReauth", loaded.needsReauth)
        assertFalse(loaded.hasValidOnlineToken)
        assertFalse(loaded.isActiveSession)
        assertEquals("", loaded.accessToken)
        assertTrue(loaded.toString().contains("needsReauth=true"))

        val persistedAfterLoad = prefs.getString("launcher_accounts_json", "").orEmpty()
        assertTrue(persistedAfterLoad.contains("\"needsReauth\":true"))
        assertFalse(persistedAfterLoad.contains("AAAA:BBBB"))

        // Re-authenticating with a fresh token clears needsReauth and restores valid session.
        val recovered = loaded.copy(
            accessToken = "fresh-recovered-token-888",
            isActiveSession = true,
            needsReauth = false
        )
        repo.saveAccounts(listOf(recovered))
        val reloaded = repo.loadAccounts().single()
        assertFalse(reloaded.needsReauth)
        assertTrue(reloaded.hasValidOnlineToken)
        assertEquals("fresh-recovered-token-888", reloaded.accessToken)
    }

    @Test
    fun javaPreflightEnforcesLibrariesAssetsAndLibJliWithLibJvm() {
        val dummy = File("/tmp/dummy")
        val base = JavaPreflightReport(
            nativeBridgeLoaded = true,
            runtimeDir = dummy,
            runtimeReleaseFile = dummy,
            libJvmFile = dummy,
            libJliFile = dummy,
            javaBinFile = null,
            versionDir = dummy,
            versionJarFile = dummy,
            versionJsonFile = dummy,
            parsedMainClass = "net.minecraft.client.main.Main",
            parsedAssetIndex = "1.21",
            librariesDir = dummy,
            libraryJarCount = 12,
            assetsDir = dummy,
            assetsReady = true,
            missingItems = emptyList()
        )
        assertTrue(base.isReadyToLaunch)
        assertFalse(base.copy(libraryJarCount = 0).isReadyToLaunch)
        assertFalse(base.copy(assetsReady = false).isReadyToLaunch)
        assertFalse(base.copy(libJliFile = null, javaBinFile = null).isReadyToLaunch)
        assertTrue(base.copy(libJliFile = null, javaBinFile = dummy).isReadyToLaunch)
    }

    @Test
    fun bedrockHttpsDownloadsAndDirectoryZipEntryLimitEnforced() {
        val tempDir = Files.createTempDirectory("elder_bedrock_sec_test").toFile()
        try {
            val httpResult = BedrockStorageManager.downloadUrlToStorage(
                url = "http://example.com/addon.mcpack",
                modsDir = tempDir
            )
            assertTrue("HTTP download URL must be rejected", httpResult.isFailure)

            val badScheme = runCatching {
                BedrockStorageManager.validateHttpsUrl("ftp://example.com/addon.mcpack")
            }
            assertTrue("Non-HTTPS scheme must be rejected", badScheme.isFailure)

            val okHttps = BedrockStorageManager.validateHttpsUrl("https://cdn.modrinth.com/data/test.jar")
            assertEquals("https", okHttps.protocol)

            // Build an archive with more directory entries than MAX_ARCHIVE_ENTRIES (12_000)
            val bombZip = File(tempDir, "dirs_bomb.zip")
            ZipOutputStream(BufferedOutputStream(bombZip.outputStream())).use { zos ->
                for (i in 0..12_005) {
                    zos.putNextEntry(ZipEntry("d$i/"))
                    zos.closeEntry()
                }
            }
            val dest = File(tempDir, "out").apply { mkdirs() }
            var threwLimitError = false
            try {
                BedrockStorageManager.extractZipSafely(bombZip, dest)
            } catch (e: IOException) {
                threwLimitError = e.message?.contains("safe entry limit") == true
            }
            assertTrue("Directory-only archive exceeding entry limit must fail", threwLimitError)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun directoryOpenerReturnsFallbackForAppPrivatePathsWithoutThrowing() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertTrue(DirectoryOpener.isAppPrivatePath("/storage/emulated/0/Android/data/com.elderlauncher/files/.minecraft"))
        assertTrue(DirectoryOpener.isAppPrivatePath("/data/user/0/com.elderlauncher/files/.minecraft"))
        assertFalse(DirectoryOpener.isAppPrivatePath("/storage/emulated/0/Download/ElderLauncher"))

        val internalDir = File(context.filesDir, ".minecraft/mods").apply { mkdirs() }
        val result = DirectoryOpener.openDirectory(context, internalDir)
        assertTrue("Expected FallbackNeeded in Robolectric without file manager handler", result is DirectoryOpenResult.FallbackNeeded)
        val fallback = result as DirectoryOpenResult.FallbackNeeded
        assertEquals(internalDir.canonicalPath, fallback.path)
        assertTrue(fallback.reason.isNotBlank())
    }

    @Test
    fun downloadProgressCapsBelow100UntilReadyAndPartPromotionVerifiesFiles() {
        val runningAtOne = BackgroundDownloadState(
            status = BackgroundDownloadStatus.RUNNING,
            progress = DownloadProgress(phase = DownloadPhase.ASSETS, fraction = 1.0f),
            lastValidFraction = 1.0f
        )
        assertTrue(runningAtOne.displayFraction <= BackgroundDownloadManager.MAX_IN_FLIGHT_FRACTION)
        val readyState = runningAtOne.copy(
            status = BackgroundDownloadStatus.READY,
            progress = DownloadProgress(phase = DownloadPhase.READY, fraction = 1.0f)
        )
        assertEquals(1.0f, readyState.displayFraction, 0.0001f)

        val tempDir = Files.createTempDirectory("elder_dl_promote_test").toFile()
        try {
            val part = File(tempDir, ".test.jar.part").apply { writeBytes("hello-world".toByteArray()) }
            val target = File(tempDir, "test.jar")
            val expectedSha1 = MojangAutoDownloader.sha1Hex(part)
            // Bad SHA-1 must fail and delete .part
            val badShaResult = runCatching {
                MojangAutoDownloader.promoteDownloadedPartFile(
                    partFile = part,
                    targetFile = target,
                    expectedSizeBytes = part.length(),
                    expectedSha1 = "0000000000000000000000000000000000000000",
                    displayName = "test.jar"
                )
            }
            assertTrue(badShaResult.isFailure)
            assertFalse(part.exists())
            assertFalse(target.exists())

            // Valid file promotes atomically and removes .part
            part.writeBytes("hello-world".toByteArray())
            MojangAutoDownloader.promoteDownloadedPartFile(
                partFile = part,
                targetFile = target,
                expectedSizeBytes = part.length(),
                expectedSha1 = expectedSha1,
                displayName = "test.jar"
            )
            assertFalse(part.exists())
            assertTrue(target.isFile)
            assertEquals("hello-world", target.readText())
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun openAccountsScreenLoadsPersistedAccountsBeforeRouting() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val prefs = app.getSharedPreferences("elder_beta", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        val repo = LauncherRepository(app)
        val saved = LauncherAccount(
            id = "acct_cold_start",
            username = "ColdStartHero",
            uuid = "44444444-4444-4444-4444-444444444444",
            type = AccountType.OFFLINE
        )
        repo.saveAccounts(listOf(saved))
        repo.saveActiveAccountId(saved.id)

        val vm = LauncherViewModel(app)
        // Call immediately before async startup finishes populating UI state
        vm.openAccountsScreen()
        var attempts = 0
        while (!vm.uiState.value.accountsLoaded && attempts < 60) {
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            delay(25L)
            attempts++
        }
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        assertTrue(vm.uiState.value.accountsLoaded)
        assertEquals(LauncherScreen.Accounts, vm.uiState.value.currentScreen)
        assertEquals(1, vm.uiState.value.accounts.size)
        assertEquals("acct_cold_start", vm.uiState.value.activeAccountId)
    }
}
