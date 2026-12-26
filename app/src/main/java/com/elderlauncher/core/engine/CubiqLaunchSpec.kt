package com.elderlauncher.core.engine

import com.elderlauncher.core.runtime.LaunchLogSanitizer
import org.json.JSONObject
import java.io.File
import java.nio.charset.StandardCharsets
import java.util.TimeZone
import java.util.UUID

/**
 * Renderer backend choices supported by Cubiq's native EGL/GL4ES/OSMesa/Zink bridge.
 */
enum class CubiqRenderer(val envValue: String, val glLibName: String, val label: String) {
    GL4ES("opengles2", "libgl4es_114.so", "GL4ES (GLES 2/3)"),
    ANGLE("opengles3", "libEGL_angle.so", "ANGLE (Vulkan/GLES)"),
    ZINK("vulkan_zink", "libOSMesa_zink.so", "Zink (Vulkan)"),
    OSMESA("mesa", "libOSMesa_8.so", "OSMesa (Software)")
}

/**
 * Full launch configuration handed to [JavaEngineRuntime.launchJavaVm].
 */
data class JavaLaunchSpec(
    val profileName: String,
    val version: String,
    val modLoader: String,
    val gameDirPath: String,
    val runtimesRootPath: String,
    val selectedRuntimeName: String,
    val minRamMib: Int,
    val maxRamMib: Int,
    val gcFlag: String,
    val customJvmArgs: String,
    val resolution: String,
    val offlineMode: Boolean,
    val playerName: String,
    val accountId: String = "",
    val accountType: String = if (offlineMode) "OFFLINE" else "ONLINE",
    val accountUuid: String = "",
    val accessToken: String = "",
    val avatarPresetId: String = "avatar_steve",
    val equippedSkinPath: String? = null,
    val skinModel: String = "classic",
    val equippedCapeId: String = "cape_none",
    val equippedCapePath: String? = null,
    val renderer: CubiqRenderer = CubiqRenderer.GL4ES,
    val osVersionLabel: String = "Android",
    val requiredJavaMajor: Int = 0,
    val extraRuntimeSearchPaths: List<String> = emptyList(),
    val yggdrasilBaseUrl: String = "",
    val yggdrasilPrefetchedMeta: String = "",
    val authlibInjectorJarPath: String? = null,
    val resolutionScalePercent: Int = 100,
    val customEnvVars: String = "",
    val micPermissionEnabled: Boolean = false,
    val fullscreenMode: Boolean = true,
    val verboseLogging: Boolean = false,
    val glDriverHint: String = "Auto",
    val isolateGameDirPerInstance: Boolean = false,
    val ignoreNotchCutout: Boolean = true,
    val screenOrientation: String = "sensorLandscape"
) {
    override fun toString(): String =
        "JavaLaunchSpec(profileName=$profileName, version=$version, modLoader=$modLoader, " +
            "accountId=$accountId, accountType=$accountType, offlineMode=$offlineMode, " +
            "playerName=$playerName, accessToken=${LaunchLogSanitizer.maskSecretValue(accessToken)})"
}

/**
 * Detailed pre-flight inspection report verified before invoking the JVM.
 */
data class JavaPreflightReport(
    val nativeBridgeLoaded: Boolean,
    val runtimeDir: File?,
    val runtimeReleaseFile: File?,
    val libJvmFile: File?,
    val libJliFile: File?,
    val javaBinFile: File?,
    val versionDir: File,
    val versionJarFile: File?,
    val versionJsonFile: File?,
    val parsedMainClass: String,
    val parsedAssetIndex: String,
    val librariesDir: File,
    val libraryJarCount: Int,
    val assetsDir: File,
    val assetsReady: Boolean,
    val missingItems: List<String>
) {
    val nativeRuntimeReady: Boolean
        get() = libJliFile != null

    val runtimeReady: Boolean
        get() = nativeRuntimeReady || javaBinFile != null

    val gameFilesReady: Boolean
        get() = versionJarFile != null && versionJsonFile != null

    val isReadyToLaunch: Boolean
        get() = runtimeReady &&
            gameFilesReady &&
            libraryJarCount > 0 &&
            assetsReady &&
            ((nativeBridgeLoaded && nativeRuntimeReady) || javaBinFile != null)
}

/**
 * Result returned by [JavaEngineRuntime.launchJavaVm].
 */
sealed interface JavaLaunchResult {
    data class Exited(
        val exitCode: Int,
        val mode: String,
        val detailMessage: String? = null
    ) : JavaLaunchResult
    data class PreflightFailed(val report: JavaPreflightReport) : JavaLaunchResult
    data class Failed(val message: String, val cause: Throwable? = null) : JavaLaunchResult
}

/**
 * Pure JVM command-line, classpath, manifest JSON, and environment builder.
 * Kept Android-free so unit tests verify every launch argument directly on the host JVM.
 */
object CubiqJvmCommandBuilder {

    const val DEFAULT_MAIN_CLASS = "net.minecraft.client.main.Main"

    data class ParsedVersionMeta(
        val mainClass: String = DEFAULT_MAIN_CLASS,
        val assetIndex: String = "legacy",
        val inheritsFrom: String? = null,
        val libraryPaths: List<String> = emptyList(),
        val javaMajorVersion: Int? = null
    )

    fun parseVersionJson(jsonContent: String): ParsedVersionMeta {
        return runCatching {
            val root = JSONObject(jsonContent)
            val mainClass = root.optString("mainClass").takeIf { it.isNotBlank() } ?: DEFAULT_MAIN_CLASS
            val assetIndex = root.optJSONObject("assetIndex")?.optString("id")?.takeIf { it.isNotBlank() }
                ?: root.optString("assets").takeIf { it.isNotBlank() }
                ?: "legacy"
            val inheritsFrom = root.optString("inheritsFrom").takeIf { it.isNotBlank() }
            val javaMajor = root.optJSONObject("javaVersion")
                ?.optInt("majorVersion", 0)
                ?.takeIf { it > 0 }
            val libs = mutableListOf<String>()
            val arr = root.optJSONArray("libraries")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val artifactPath = obj.optJSONObject("downloads")
                        ?.optJSONObject("artifact")
                        ?.optString("path")
                        ?.takeIf { it.isNotBlank() }
                    if (artifactPath != null) {
                        libs.add(artifactPath)
                    } else {
                        val name = obj.optString("name")
                        mavenCoordToPath(name)?.let { libs.add(it) }
                    }
                }
            }
            ParsedVersionMeta(
                mainClass = mainClass,
                assetIndex = assetIndex,
                inheritsFrom = inheritsFrom,
                libraryPaths = libs.distinct(),
                javaMajorVersion = javaMajor
            )
        }.getOrElse { ParsedVersionMeta() }
    }

    fun mavenCoordToPath(coord: String): String? {
        val parts = coord.split(":")
        if (parts.size < 3) return null
        val group = parts[0].replace('.', '/')
        val artifact = parts[1]
        val version = parts[2]
        val classifier = if (parts.size >= 4) "-${parts[3]}" else ""
        return "$group/$artifact/$version/$artifact-$version$classifier.jar"
    }

    fun resolveResolution(resolution: String): Pair<Int, Int> {
        return when (resolution.trim().lowercase()) {
            "720p" -> 1280 to 720
            "1080p" -> 1920 to 1080
            "native" -> 1280 to 720
            else -> {
                val parts = resolution.lowercase().split("x")
                if (parts.size == 2) {
                    val w = parts[0].trim().toIntOrNull()?.coerceIn(320, 4096) ?: 1280
                    val h = parts[1].trim().toIntOrNull()?.coerceIn(240, 2160) ?: 720
                    w to h
                } else {
                    1280 to 720
                }
            }
        }
    }

    fun offlineUuidFor(username: String): String {
        val clean = username.trim().ifBlank { "Player" }
        return UUID.nameUUIDFromBytes("OfflinePlayer:$clean".toByteArray(StandardCharsets.UTF_8)).toString()
    }

    /**
     * Splits a custom JVM arguments string while preserving quoted values and rejecting blank tokens.
     */
    fun tokenizeArgs(raw: String): List<String> {
        val tokens = mutableListOf<String>()
        val current = StringBuilder()
        var quote: Char? = null
        var escaped = false
        for (ch in raw) {
            when {
                escaped -> {
                    current.append(ch)
                    escaped = false
                }
                ch == '\\' -> escaped = true
                quote != null && ch == quote -> quote = null
                quote == null && (ch == '"' || ch == '\'') -> quote = ch
                quote == null && ch.isWhitespace() -> {
                    if (current.isNotEmpty()) {
                        tokens.add(current.toString())
                        current.clear()
                    }
                }
                else -> current.append(ch)
            }
        }
        if (current.isNotEmpty()) tokens.add(current.toString())
        return tokens
    }

    fun buildClasspath(
        gameDir: File,
        versionJar: File?,
        meta: ParsedVersionMeta,
        discoveredLibraryJars: List<File> = emptyList()
    ): String {
        val entries = linkedSetOf<String>()
        val librariesRoot = File(gameDir, "libraries")
        meta.libraryPaths.forEach { rel ->
            val candidate = File(librariesRoot, rel)
            if (candidate.isFile) entries.add(candidate.absolutePath)
        }
        discoveredLibraryJars.forEach { jar ->
            if (jar.isFile) entries.add(jar.absolutePath)
        }
        meta.inheritsFrom?.let { parentVer ->
            val parentJar = File(File(gameDir, "versions/$parentVer"), "$parentVer.jar")
            if (parentJar.isFile) entries.add(parentJar.absolutePath)
        }
        if (versionJar != null && versionJar.isFile) {
            entries.add(versionJar.absolutePath)
        }
        return entries.joinToString(File.pathSeparator)
    }

    fun buildEnvMap(
        spec: JavaLaunchSpec,
        runtimeDir: File?,
        nativeLibraryDir: String,
        tempDirPath: String,
        libJliFile: File? = null,
        libJvmFile: File? = null
    ): Map<String, String> {
        val ldParts = mutableListOf<String>()
        libJliFile?.parentFile?.takeIf(File::isDirectory)?.let { ldParts.add(it.absolutePath) }
        libJvmFile?.parentFile?.takeIf(File::isDirectory)?.let { ldParts.add(it.absolutePath) }
        if (runtimeDir != null) {
            listOf(
                "lib/jli",
                "lib/server",
                "lib",
                "lib/aarch64/jli",
                "lib/aarch64/server",
                "lib/aarch64",
                "lib/aarch32/jli",
                "lib/aarch32/server",
                "lib/aarch32",
                "lib/arm/jli",
                "lib/arm/server",
                "lib/arm",
                "lib/x86_64/jli",
                "lib/x86_64/server",
                "lib/x86_64",
                "lib/amd64/jli",
                "lib/amd64/server",
                "lib/amd64",
                "lib/i386/jli",
                "lib/i386/server",
                "lib/i386",
                "jre/lib/jli",
                "jre/lib/server",
                "jre/lib",
                "jre/lib/aarch64/jli",
                "jre/lib/aarch64/server",
                "jre/lib/aarch64"
            ).forEach { sub ->
                val f = File(runtimeDir, sub)
                if (f.isDirectory) ldParts.add(f.absolutePath)
            }
        }
        if (nativeLibraryDir.isNotBlank()) ldParts.add(nativeLibraryDir)
        val ldPath = ldParts.distinct().joinToString(":")
        val env = linkedMapOf(
            "HOME" to spec.gameDirPath,
            "TMPDIR" to tempDirPath,
            "JAVA_HOME" to (runtimeDir?.absolutePath ?: ""),
            "LD_LIBRARY_PATH" to ldPath,
            "POJAV_RENDERER" to spec.renderer.envValue,
            "LIBGL_ES" to if (spec.renderer == CubiqRenderer.GL4ES) "2" else "3",
            "LIBGL_MIPMAP" to "3",
            "LIBGL_NOERROR" to "1",
            "MESA_GL_VERSION_OVERRIDE" to "4.1",
            "ALLOW_HIGHER_OPENGL_VERSION" to "true",
            "ELD_PROFILE" to spec.profileName,
            "ELD_ACCOUNT_ID" to spec.accountId,
            "ELD_ACCOUNT_TYPE" to if (spec.offlineMode) "OFFLINE" else spec.accountType.ifBlank { "ONLINE" },
            "ELD_ACCOUNT_UUID" to (spec.accountUuid.takeIf { it.isNotBlank() } ?: offlineUuidFor(spec.playerName)),
            "ELD_SKIN_PATH" to (spec.equippedSkinPath ?: ""),
            "ELD_SKIN_MODEL" to spec.skinModel.ifBlank { "classic" },
            "ELD_CAPE_ID" to spec.equippedCapeId,
            "ELD_CAPE_PATH" to (spec.equippedCapePath ?: ""),
            "ELD_YGGDRASIL_URL" to spec.yggdrasilBaseUrl,
            "ELD_RES_SCALE" to spec.resolutionScalePercent.coerceIn(25, 100).toString(),
            "ELD_MIC_ENABLED" to if (spec.micPermissionEnabled) "1" else "0",
            "ELD_VERBOSE_LOG" to if (spec.verboseLogging) "1" else "0",
            "ELD_GL_DRIVER_HINT" to spec.glDriverHint.ifBlank { "Auto" },
            "ELD_ISOLATED_INSTANCE" to if (spec.isolateGameDirPerInstance) "1" else "0",
            "ELD_IGNORE_NOTCH" to if (spec.ignoreNotchCutout) "1" else "0",
            "ELD_ORIENTATION" to spec.screenOrientation.ifBlank { "sensorLandscape" }
        )
        when (spec.glDriverHint) {
            "Turnip/Zink" -> {
                env["MESA_LOADER_DRIVER_OVERRIDE"] = "zink"
                env["GALLIUM_DRIVER"] = "zink"
            }
            "ANGLE/Vulkan" -> {
                env["LIBGL_USE_ANGLE"] = "1"
            }
            "System GLES" -> {
                env["LIBGL_ES"] = "3"
            }
        }
        // Parse safe user-supplied KEY=VALUE pairs without allowing override of critical system paths
        val blockedKeys = setOf("HOME", "TMPDIR", "LD_LIBRARY_PATH", "JAVA_HOME")
        spec.customEnvVars.lineSequence().forEach { rawLine ->
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("#")) return@forEach
            val eqIdx = line.indexOf('=')
            if (eqIdx <= 0) return@forEach
            val key = line.substring(0, eqIdx).trim()
            val value = line.substring(eqIdx + 1).trim()
            if (key.matches(Regex("^[A-Za-z_][A-Za-z0-9_]*$")) && key !in blockedKeys) {
                env[key] = value
            }
        }
        return env
    }

    fun buildJvmArgs(
        spec: JavaLaunchSpec,
        meta: ParsedVersionMeta,
        classpath: String,
        nativeLibraryDir: String,
        tempDirPath: String,
        includeProgramName: Boolean = true
    ): Array<String> {
        val args = mutableListOf<String>()
        if (includeProgramName) args.add("java")

        val safeMin = spec.minRamMib.coerceIn(256, spec.maxRamMib.coerceAtLeast(256))
        val safeMax = spec.maxRamMib.coerceAtLeast(safeMin)
        args.add("-Xms${safeMin}m")
        args.add("-Xmx${safeMax}m")

        if (spec.gcFlag.isNotBlank()) args.add(spec.gcFlag)
        tokenizeArgs(spec.customJvmArgs).forEach { token ->
            if (!token.startsWith("-Xms") && !token.startsWith("-Xmx") && token != spec.gcFlag) {
                args.add(token)
            }
        }

        // ZalithLauncher2 / Java 24–25+ compatibility flag for LWJGL / Minecraft 26.x
        if (spec.requiredJavaMajor >= 24) {
            args.add("--sun-misc-unsafe-memory-access=allow")
        }

        // Core Android/Pojav/LWJGL properties
        args.add("-Djava.io.tmpdir=$tempDirPath")
        args.add("-Duser.home=${spec.gameDirPath}")
        args.add("-Duser.timezone=${TimeZone.getDefault().id}")
        args.add("-Dos.name=Linux")
        args.add("-Dos.version=${spec.osVersionLabel}")
        args.add("-Dorg.lwjgl.opengl.libname=${spec.renderer.glLibName}")
        args.add("-Djava.library.path=$nativeLibraryDir")
        args.add("-Dorg.lwjgl.system.SharedLibraryExtractPath=$tempDirPath")
        args.add("-Dnet.minecraft.clientmodname=ElderLauncher-Cubiq")
        args.add("-Dglfwstub.initEgl=false")

        val isOffline = spec.offlineMode || spec.accountType.equals("OFFLINE", ignoreCase = true)
        args.add("-Delder.account.type=${if (isOffline) "OFFLINE" else "ONLINE"}")
        args.add("-Delder.skin.model=${spec.skinModel.ifBlank { "classic" }}")
        if (!spec.equippedSkinPath.isNullOrBlank()) {
            args.add("-Delder.skin.path=${spec.equippedSkinPath}")
        }
        args.add("-Delder.cape.id=${spec.equippedCapeId}")
        if (!spec.equippedCapePath.isNullOrBlank()) {
            args.add("-Delder.cape.path=${spec.equippedCapePath}")
        }

        // Loopback Yggdrasil skin/cape server (mirrors ZalithLauncher2 / Cubiq-Launcher)
        val yggBase = spec.yggdrasilBaseUrl.trim().trimEnd('/')
        if (yggBase.isNotEmpty()) {
            val agentJar = spec.authlibInjectorJarPath?.takeIf { it.isNotBlank() }
            if (agentJar != null) {
                args.add("-javaagent:$agentJar=$yggBase")
                args.add("-Dauthlibinjector.side=client")
                if (spec.yggdrasilPrefetchedMeta.isNotBlank()) {
                    args.add("-Dauthlibinjector.yggdrasil.prefetched=${spec.yggdrasilPrefetchedMeta}")
                }
            }
            args.add("-Dminecraft.api.env=custom")
            args.add("-Dminecraft.api.auth.host=$yggBase/authserver")
            args.add("-Dminecraft.api.account.host=$yggBase/api")
            args.add("-Dminecraft.api.session.host=$yggBase/sessionserver")
            args.add("-Dminecraft.api.services.host=$yggBase/minecraftservices")
        }

        args.add("-cp")
        args.add(classpath)
        args.add(meta.mainClass)

        val player = spec.playerName.trim().ifBlank { "Player" }
        val uuid = if (isOffline) {
            spec.accountUuid.takeIf { it.isNotBlank() } ?: offlineUuidFor(player)
        } else {
            spec.accountUuid.takeIf { it.isNotBlank() } ?: offlineUuidFor(player)
        }
        val token = if (isOffline) "0" else spec.accessToken.takeIf { it.isNotBlank() } ?: "0"
        val userType = if (isOffline) "legacy" else "msa"
        val (rawWidth, rawHeight) = resolveResolution(spec.resolution)
        val scaleFactor = spec.resolutionScalePercent.coerceIn(25, 100) / 100f
        val width = (rawWidth * scaleFactor).toInt().coerceAtLeast(320)
        val height = (rawHeight * scaleFactor).toInt().coerceAtLeast(240)
        val assetsDir = File(spec.gameDirPath, "assets").absolutePath

        if (spec.verboseLogging) {
            args.add("-Delder.verbose=true")
        }

        args.addAll(
            buildList {
                addAll(
                    listOf(
                        "--username", player,
                        "--version", spec.version,
                        "--gameDir", spec.gameDirPath,
                        "--assetsDir", assetsDir,
                        "--assetIndex", meta.assetIndex,
                        "--uuid", uuid,
                        "--accessToken", token,
                        "--userType", userType,
                        "--versionType", "ElderLauncher/${spec.modLoader}",
                        "--width", width.toString(),
                        "--height", height.toString()
                    )
                )
                if (spec.fullscreenMode) {
                    add("--fullscreen")
                }
            }
        )
        return args.toTypedArray()
    }

    /**
     * Returns a copy of [args] safe for console/file logging with `--accessToken` redacted.
     */
    fun redactArgsForLog(args: Array<String>): List<String> = LaunchLogSanitizer.redactArgs(args)
}
