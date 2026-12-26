package com.elderlauncher.core.runtime

import android.content.Context
import android.content.Intent
import android.os.Build
import com.elderlauncher.core.engine.CubiqRenderer
import com.elderlauncher.core.engine.JavaLaunchSpec
import com.elderlauncher.data.LauncherRepository

/**
 * Typed launch configuration parsed from [CubiqGameLaunchActivity]'s Intent extras.
 * Sensitive account tokens are deliberately omitted from outgoing Intent extras; the
 * launch activity resolves online tokens directly from [LauncherRepository] using [accountId].
 */
data class CubiqLaunchConfig(
    val profileName: String,
    val version: String,
    val loader: String,
    val minRam: Int,
    val maxRam: Int,
    val gcFlag: String,
    val jvmArgs: String,
    val resolution: String,
    val offline: Boolean,
    val gameDirOverride: String,
    val runtimeName: String,
    val playerName: String,
    val accountId: String,
    val accountType: String,
    val accountUuid: String,
    val avatarPresetId: String,
    val renderer: CubiqRenderer,
    val skinPath: String?,
    val skinModel: String,
    val capeId: String,
    val capePath: String?,
    val jreMirrorBaseUrl: String,
    val resolutionScalePercent: Int,
    val micPermissionEnabled: Boolean,
    val showConsoleOnLaunch: Boolean,
    val verboseLogging: Boolean,
    val keepScreenOn: Boolean,
    val fullscreenMode: Boolean,
    val verifyFilesOnLaunch: Boolean,
    val customEnvVars: String,
    val glDriverHint: String = "Auto",
    val isolateGameDirPerInstance: Boolean = false,
    val ignoreNotchCutout: Boolean = true,
    val screenOrientation: String = "sensorLandscape"
) {
    /**
     * Legacy optional token extra read only when an external caller explicitly supplies it
     * and repository storage does not contain a token for [accountId].
     */
    fun resolveEffectiveGameDir(defaultRootPath: String): String =
        gameDirOverride.takeIf { it.isNotBlank() && !it.startsWith("content://") }
            ?: defaultRootPath

    fun toLaunchSpec(
        gameDirPath: String,
        runtimesRootPath: String,
        requiredJavaMajor: Int,
        resolvedAccessToken: String,
        extraSearchPaths: List<String> = emptyList(),
        resolvedSkinPath: String? = skinPath,
        resolvedCapePath: String? = capePath,
        yggdrasilBaseUrl: String = "",
        yggdrasilPrefetchedMeta: String = "",
        authlibInjectorJarPath: String? = null
    ): JavaLaunchSpec = JavaLaunchSpec(
        profileName = profileName,
        version = version,
        modLoader = loader,
        gameDirPath = gameDirPath,
        runtimesRootPath = runtimesRootPath,
        selectedRuntimeName = runtimeName,
        minRamMib = minRam,
        maxRamMib = maxRam,
        gcFlag = gcFlag,
        customJvmArgs = jvmArgs,
        resolution = resolution,
        offlineMode = offline,
        playerName = playerName,
        accountId = accountId,
        accountType = accountType,
        accountUuid = accountUuid,
        accessToken = if (offline || accountType.equals("OFFLINE", ignoreCase = true)) "" else resolvedAccessToken,
        avatarPresetId = avatarPresetId,
        equippedSkinPath = resolvedSkinPath,
        skinModel = skinModel,
        equippedCapeId = capeId,
        equippedCapePath = resolvedCapePath,
        renderer = renderer,
        osVersionLabel = "Android-${Build.VERSION.RELEASE}",
        requiredJavaMajor = requiredJavaMajor,
        extraRuntimeSearchPaths = extraSearchPaths,
        yggdrasilBaseUrl = yggdrasilBaseUrl,
        yggdrasilPrefetchedMeta = yggdrasilPrefetchedMeta,
        authlibInjectorJarPath = authlibInjectorJarPath,
        resolutionScalePercent = resolutionScalePercent,
        customEnvVars = customEnvVars,
        micPermissionEnabled = micPermissionEnabled,
        fullscreenMode = fullscreenMode,
        verboseLogging = verboseLogging,
        glDriverHint = glDriverHint,
        isolateGameDirPerInstance = isolateGameDirPerInstance,
        ignoreNotchCutout = ignoreNotchCutout,
        screenOrientation = screenOrientation
    )

    fun toDownloadRequest(
        gameDirPath: String,
        runtimesRootPath: String
    ): VersionDownloadRequest = VersionDownloadRequest(
        profileName = profileName,
        version = version,
        loader = loader,
        minRam = minRam,
        maxRam = maxRam,
        gcFlag = gcFlag,
        jvmArgs = jvmArgs,
        resolution = resolution,
        offline = offline,
        gameDirPath = gameDirPath,
        runtimesRootPath = runtimesRootPath,
        runtimeName = runtimeName,
        playerName = playerName,
        rendererName = renderer.name,
        skinPath = skinPath,
        skinModel = skinModel,
        capeId = capeId,
        capePath = capePath,
        accountId = accountId,
        accountType = accountType,
        accountUuid = accountUuid,
        accessToken = "",
        avatarPresetId = avatarPresetId,
        jreMirrorBaseUrl = jreMirrorBaseUrl,
        resolutionScalePercent = resolutionScalePercent,
        micPermissionEnabled = micPermissionEnabled,
        showConsoleOnLaunch = showConsoleOnLaunch,
        verboseLogging = verboseLogging,
        keepScreenOn = keepScreenOn,
        fullscreenMode = fullscreenMode,
        verifyFilesOnLaunch = verifyFilesOnLaunch,
        customEnvVars = customEnvVars,
        glDriverHint = glDriverHint,
        isolateGameDirPerInstance = isolateGameDirPerInstance,
        ignoreNotchCutout = ignoreNotchCutout,
        screenOrientation = screenOrientation
    )

    companion object {
        fun fromIntent(intent: Intent): CubiqLaunchConfig? {
            val accountId = intent.getStringExtra(CubiqGameLaunchActivity.EXTRA_ACCOUNT_ID)
            if (accountId.isNullOrBlank()) return null

            val offline = intent.getBooleanExtra(CubiqGameLaunchActivity.EXTRA_OFFLINE, false)
            val rendererName = intent.getStringExtra(CubiqGameLaunchActivity.EXTRA_RENDERER_NAME)
                ?: CubiqRenderer.GL4ES.name

            return CubiqLaunchConfig(
                profileName = intent.getStringExtra(CubiqGameLaunchActivity.EXTRA_PROFILE_NAME) ?: "Java Edition",
                version = intent.getStringExtra(CubiqGameLaunchActivity.EXTRA_VERSION) ?: "1.19",
                loader = intent.getStringExtra(CubiqGameLaunchActivity.EXTRA_LOADER) ?: "Vanilla",
                minRam = intent.getIntExtra(CubiqGameLaunchActivity.EXTRA_MIN_RAM, 512),
                maxRam = intent.getIntExtra(CubiqGameLaunchActivity.EXTRA_MAX_RAM, 2048),
                gcFlag = intent.getStringExtra(CubiqGameLaunchActivity.EXTRA_GC_FLAG) ?: "-XX:+UseG1GC",
                jvmArgs = intent.getStringExtra(CubiqGameLaunchActivity.EXTRA_JVM_ARGS)
                    ?: LauncherRepository.DEFAULT_JVM_ARGS,
                resolution = intent.getStringExtra(CubiqGameLaunchActivity.EXTRA_RESOLUTION) ?: "1280x720",
                offline = offline,
                gameDirOverride = intent.getStringExtra(CubiqGameLaunchActivity.EXTRA_GAME_DIR).orEmpty(),
                runtimeName = intent.getStringExtra(CubiqGameLaunchActivity.EXTRA_RUNTIME_NAME)
                    ?: "Auto-detect (Dynamic)",
                playerName = intent.getStringExtra(CubiqGameLaunchActivity.EXTRA_PLAYER_NAME) ?: "Player",
                accountId = accountId,
                accountType = intent.getStringExtra(CubiqGameLaunchActivity.EXTRA_ACCOUNT_TYPE)
                    ?: if (offline) "OFFLINE" else "ONLINE",
                accountUuid = intent.getStringExtra(CubiqGameLaunchActivity.EXTRA_ACCOUNT_UUID).orEmpty(),
                avatarPresetId = intent.getStringExtra(CubiqGameLaunchActivity.EXTRA_AVATAR_PRESET_ID)
                    ?: "avatar_steve",
                renderer = CubiqRenderer.entries.firstOrNull { it.name == rendererName }
                    ?: CubiqRenderer.GL4ES,
                skinPath = intent.getStringExtra(CubiqGameLaunchActivity.EXTRA_SKIN_PATH),
                skinModel = intent.getStringExtra(CubiqGameLaunchActivity.EXTRA_SKIN_MODEL) ?: "classic",
                capeId = intent.getStringExtra(CubiqGameLaunchActivity.EXTRA_CAPE_ID) ?: "cape_none",
                capePath = intent.getStringExtra(CubiqGameLaunchActivity.EXTRA_CAPE_PATH),
                jreMirrorBaseUrl = intent.getStringExtra(CubiqGameLaunchActivity.EXTRA_JRE_MIRROR_URL).orEmpty(),
                resolutionScalePercent = intent.getIntExtra(CubiqGameLaunchActivity.EXTRA_RESOLUTION_SCALE, 100)
                    .coerceIn(25, 100),
                micPermissionEnabled = intent.getBooleanExtra(CubiqGameLaunchActivity.EXTRA_MIC_ENABLED, false),
                showConsoleOnLaunch = intent.getBooleanExtra(CubiqGameLaunchActivity.EXTRA_SHOW_CONSOLE, false),
                verboseLogging = intent.getBooleanExtra(CubiqGameLaunchActivity.EXTRA_VERBOSE_LOG, false),
                keepScreenOn = intent.getBooleanExtra(CubiqGameLaunchActivity.EXTRA_KEEP_SCREEN_ON, true),
                fullscreenMode = intent.getBooleanExtra(CubiqGameLaunchActivity.EXTRA_FULLSCREEN, true),
                verifyFilesOnLaunch = intent.getBooleanExtra(CubiqGameLaunchActivity.EXTRA_VERIFY_FILES, true),
                customEnvVars = intent.getStringExtra(CubiqGameLaunchActivity.EXTRA_CUSTOM_ENV).orEmpty(),
                glDriverHint = intent.getStringExtra(CubiqGameLaunchActivity.EXTRA_GL_DRIVER_HINT) ?: "Auto",
                isolateGameDirPerInstance = intent.getBooleanExtra(CubiqGameLaunchActivity.EXTRA_ISOLATE_INSTANCE, false),
                ignoreNotchCutout = intent.getBooleanExtra(CubiqGameLaunchActivity.EXTRA_IGNORE_NOTCH, true),
                screenOrientation = intent.getStringExtra(CubiqGameLaunchActivity.EXTRA_SCREEN_ORIENTATION) ?: "sensorLandscape"
            )
        }

        /**
         * Resolves the online access token strictly from local repository storage by [accountId],
         * avoiding passing raw session tokens through Android IPC Intent extras.
         */
        suspend fun resolveAccessToken(
            repository: LauncherRepository,
            config: CubiqLaunchConfig,
            fallbackTokenExtra: String = ""
        ): String {
            if (config.offline || config.accountType.equals("OFFLINE", ignoreCase = true)) {
                return ""
            }
            val stored = repository.findAccountById(config.accountId)?.accessToken.orEmpty()
            return stored.ifBlank { fallbackTokenExtra }
        }

        fun shouldShowManualImportFallback(progress: DownloadProgress): Boolean {
            val title = progress.statusTitle.orEmpty()
            val msg = progress.errorMessage.orEmpty()
            return title.contains("Offline", ignoreCase = true) ||
                title.contains("Runtime Install", ignoreCase = true) ||
                title.contains("Runtime Repair", ignoreCase = true) ||
                msg.contains("Manual Import", ignoreCase = true) ||
                msg.contains("libjli", ignoreCase = true) ||
                msg.contains("libjvm", ignoreCase = true) ||
                msg.contains("glibc", ignoreCase = true)
        }

        fun createLaunchIntent(
            context: Context,
            profileName: String,
            version: String,
            loader: String,
            minRam: Int,
            maxRam: Int,
            gcFlag: String,
            jvmArgs: String,
            resolution: String,
            offline: Boolean,
            gameDirPath: String,
            runtimeName: String,
            playerName: String,
            rendererName: String,
            skinPath: String?,
            skinModel: String,
            capeId: String,
            capePath: String?,
            accountId: String,
            accountType: String,
            accountUuid: String,
            avatarPresetId: String,
            jreMirrorBaseUrl: String,
            resolutionScalePercent: Int,
            micPermissionEnabled: Boolean,
            showConsoleOnLaunch: Boolean,
            verboseLogging: Boolean,
            keepScreenOn: Boolean,
            fullscreenMode: Boolean,
            verifyFilesOnLaunch: Boolean,
            customEnvVars: String,
            glDriverHint: String = "Auto",
            isolateGameDirPerInstance: Boolean = false,
            ignoreNotchCutout: Boolean = true,
            screenOrientation: String = "sensorLandscape"
        ): Intent = Intent(context, CubiqGameLaunchActivity::class.java).apply {
            putExtra(CubiqGameLaunchActivity.EXTRA_PROFILE_NAME, profileName)
            putExtra(CubiqGameLaunchActivity.EXTRA_VERSION, version)
            putExtra(CubiqGameLaunchActivity.EXTRA_LOADER, loader)
            putExtra(CubiqGameLaunchActivity.EXTRA_MIN_RAM, minRam)
            putExtra(CubiqGameLaunchActivity.EXTRA_MAX_RAM, maxRam)
            putExtra(CubiqGameLaunchActivity.EXTRA_GC_FLAG, gcFlag)
            putExtra(CubiqGameLaunchActivity.EXTRA_JVM_ARGS, jvmArgs)
            putExtra(CubiqGameLaunchActivity.EXTRA_RESOLUTION, resolution)
            putExtra(CubiqGameLaunchActivity.EXTRA_OFFLINE, offline)
            putExtra(CubiqGameLaunchActivity.EXTRA_GAME_DIR, gameDirPath)
            putExtra(CubiqGameLaunchActivity.EXTRA_RUNTIME_NAME, runtimeName)
            putExtra(CubiqGameLaunchActivity.EXTRA_PLAYER_NAME, playerName)
            putExtra(CubiqGameLaunchActivity.EXTRA_RENDERER_NAME, rendererName)
            putExtra(CubiqGameLaunchActivity.EXTRA_SKIN_PATH, skinPath)
            putExtra(CubiqGameLaunchActivity.EXTRA_SKIN_MODEL, skinModel)
            putExtra(CubiqGameLaunchActivity.EXTRA_CAPE_ID, capeId)
            putExtra(CubiqGameLaunchActivity.EXTRA_CAPE_PATH, capePath)
            putExtra(CubiqGameLaunchActivity.EXTRA_ACCOUNT_ID, accountId)
            putExtra(CubiqGameLaunchActivity.EXTRA_ACCOUNT_TYPE, accountType)
            putExtra(CubiqGameLaunchActivity.EXTRA_ACCOUNT_UUID, accountUuid)
            // Intentionally do not place raw access tokens into Intent extras;
            // CubiqGameLaunchActivity resolves them from LauncherRepository by accountId.
            putExtra(CubiqGameLaunchActivity.EXTRA_AVATAR_PRESET_ID, avatarPresetId)
            putExtra(CubiqGameLaunchActivity.EXTRA_JRE_MIRROR_URL, jreMirrorBaseUrl)
            putExtra(CubiqGameLaunchActivity.EXTRA_RESOLUTION_SCALE, resolutionScalePercent)
            putExtra(CubiqGameLaunchActivity.EXTRA_MIC_ENABLED, micPermissionEnabled)
            putExtra(CubiqGameLaunchActivity.EXTRA_SHOW_CONSOLE, showConsoleOnLaunch)
            putExtra(CubiqGameLaunchActivity.EXTRA_VERBOSE_LOG, verboseLogging)
            putExtra(CubiqGameLaunchActivity.EXTRA_KEEP_SCREEN_ON, keepScreenOn)
            putExtra(CubiqGameLaunchActivity.EXTRA_FULLSCREEN, fullscreenMode)
            putExtra(CubiqGameLaunchActivity.EXTRA_VERIFY_FILES, verifyFilesOnLaunch)
            putExtra(CubiqGameLaunchActivity.EXTRA_CUSTOM_ENV, customEnvVars)
            putExtra(CubiqGameLaunchActivity.EXTRA_GL_DRIVER_HINT, glDriverHint)
            putExtra(CubiqGameLaunchActivity.EXTRA_ISOLATE_INSTANCE, isolateGameDirPerInstance)
            putExtra(CubiqGameLaunchActivity.EXTRA_IGNORE_NOTCH, ignoreNotchCutout)
            putExtra(CubiqGameLaunchActivity.EXTRA_SCREEN_ORIENTATION, screenOrientation)
        }
    }
}
