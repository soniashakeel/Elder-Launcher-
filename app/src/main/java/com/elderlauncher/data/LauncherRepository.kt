package com.elderlauncher.data

import android.app.ActivityManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.StatFs
import android.provider.OpenableColumns
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.elderlauncher.core.runtime.LaunchLogSanitizer
import com.elderlauncher.data.model.AccountType
import com.elderlauncher.data.model.BedrockAdvancedConfig
import com.elderlauncher.data.model.BedrockInfo
import com.elderlauncher.data.model.BedrockInstallation
import com.elderlauncher.data.model.DeviceSpecs
import com.elderlauncher.data.model.GcAlgorithm
import com.elderlauncher.data.model.JavaAdvancedConfig
import com.elderlauncher.data.model.JavaInstallation
import com.elderlauncher.data.model.JavaReadiness
import com.elderlauncher.data.model.LaunchActionResult
import com.elderlauncher.data.model.LauncherAccount
import com.elderlauncher.data.model.LauncherCatalog
import com.elderlauncher.data.model.ManagedFileItem
import com.elderlauncher.data.model.ManagerCategory
import com.elderlauncher.data.model.ModLoader
import com.elderlauncher.data.model.MouseMode
import com.elderlauncher.data.model.RenderEngine
import com.elderlauncher.data.model.SkinModel
import com.elderlauncher.data.model.SmartControlPrefs
import com.elderlauncher.data.model.StagedCosmetics
import com.elderlauncher.data.model.UpscalingMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.IOException
import java.security.KeyStore
import java.util.Locale
import java.util.zip.ZipInputStream
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class LauncherRepository(private val context: Context) {

    private val prefs by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    private val baseFilesDir: File
        get() = context.getExternalFilesDir(null) ?: context.filesDir

    fun folderFor(category: ManagerCategory): File {
        val root = if (category.useMinecraftRoot) File(baseFilesDir, MINECRAFT_DIR) else baseFilesDir
        return File(root, category.folderName)
    }

    fun minecraftRootDir(): File = File(baseFilesDir, MINECRAFT_DIR)

    suspend fun loadDeviceSpecs(): DeviceSpecs = withContext(Dispatchers.IO) {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memoryInfo = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(memoryInfo)
        val totalMib = (memoryInfo.totalMem / BYTES_PER_MIB).toInt().coerceAtLeast(0)
        val availableMib = (memoryInfo.availMem / BYTES_PER_MIB).toInt().coerceAtLeast(0)
        val isLowRam = memoryInfo.totalMem in 1 until LOW_RAM_THRESHOLD_BYTES

        val recommended = when {
            totalMib >= 8192 -> 4096
            totalMib >= 6144 -> 3072
            totalMib >= 4096 -> 2048
            totalMib >= 3072 -> 1536
            else -> 1024
        }
        val rawCap = ((totalMib * 0.65).toInt() / RAM_STEP_MIB) * RAM_STEP_MIB
        val maxSafe = if (totalMib > 0) rawCap.coerceIn(MIN_RAM_MIB * 2, MAX_RAM_MIB) else 4096

        val freeStorage = try {
            StatFs(baseFilesDir.absolutePath).availableBytes
        } catch (_: IllegalArgumentException) {
            0L
        }

        DeviceSpecs(
            totalRamMib = totalMib,
            availableRamMib = availableMib,
            isLowRamDevice = isLowRam,
            recommendedRamMib = recommended.coerceAtMost(maxSafe),
            maxSafeRamMib = maxSafe,
            freeStorageBytes = freeStorage,
            androidVersionLabel = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"
        )
    }

    suspend fun loadControlPrefs(): SmartControlPrefs = withContext(Dispatchers.IO) {
        val touchHidden = prefs.getBoolean(KEY_TOUCH_HIDDEN, false)
        val touchMode = prefs.getBoolean(KEY_TOUCH_MODE, true)
        val storedMouse = prefs.getString(KEY_MOUSE_MODE, null)
        val mouseMode = when (storedMouse) {
            MouseMode.MANUAL.keyValue -> MouseMode.MANUAL
            MouseMode.AUTO.keyValue -> MouseMode.AUTO
            else -> if (prefs.getBoolean(KEY_MOUSE_AUTO, true)) MouseMode.AUTO else MouseMode.MANUAL
        }
        SmartControlPrefs(
            touchHidden = touchHidden,
            touchMode = touchMode,
            mouseMode = mouseMode,
            autoTrimCache = prefs.getBoolean(KEY_AUTO_TRIM_CACHE, true)
        )
    }

    suspend fun saveControlPrefs(updated: SmartControlPrefs) = withContext(Dispatchers.IO) {
        val isAuto = updated.mouseMode == MouseMode.AUTO
        prefs.edit()
            .putBoolean(KEY_TOUCH_HIDDEN, updated.touchHidden)
            .putBoolean(KEY_TOUCH_MODE, updated.touchMode)
            .putString(KEY_MOUSE_MODE, updated.mouseMode.keyValue)
            .putBoolean(KEY_MOUSE_AUTO, isAuto)
            .putBoolean(KEY_MOUSE_MANUAL, !isAuto)
            .putBoolean(KEY_AUTO_TRIM_CACHE, updated.autoTrimCache)
            .apply()
    }

    suspend fun loadJavaConfig(defaultRamMib: Int, maxSafeRamMib: Int): JavaAdvancedConfig =
        withContext(Dispatchers.IO) {
            val defaultDir = minecraftRootDir().absolutePath
            val maxRam = prefs.getInt(KEY_JAVA_MAX_RAM, defaultRamMib)
                .coerceIn(MIN_RAM_MIB, maxSafeRamMib.coerceAtLeast(MIN_RAM_MIB * 2))
            val minRam = prefs.getInt(KEY_JAVA_MIN_RAM, MIN_RAM_MIB)
                .coerceIn(MIN_RAM_MIB, maxRam)
            val gc = GcAlgorithm.entries.firstOrNull { it.name == prefs.getString(KEY_JAVA_GC, null) }
                ?: GcAlgorithm.G1GC
            val loader = ModLoader.entries.firstOrNull { it.name == prefs.getString(KEY_JAVA_LOADER, null) }
                ?: ModLoader.VANILLA
            val storedExec = prefs.getString(KEY_JAVA_EXEC_PATH, null)
            val resolvedExec = when {
                storedExec.isNullOrBlank() || storedExec == "Auto-detect (JRE 21)" -> "Auto-detect (Dynamic)"
                else -> storedExec
            }
            JavaAdvancedConfig(
                maxRamMib = maxRam,
                minRamMib = minRam,
                jvmArgs = prefs.getString(KEY_JAVA_JVM_ARGS, DEFAULT_JVM_ARGS) ?: DEFAULT_JVM_ARGS,
                javaExecPath = resolvedExec,
                gameDirPath = prefs.getString(KEY_JAVA_GAME_DIR, defaultDir) ?: defaultDir,
                gcAlgorithm = gc,
                resolution = prefs.getString(KEY_JAVA_RES, "1280x720") ?: "1280x720",
                modLoader = loader,
                offlineMode = prefs.getBoolean(KEY_JAVA_OFFLINE, false),
                playerName = prefs.getString(KEY_JAVA_PLAYER_NAME, "") ?: "",
                rendererName = prefs.getString(KEY_JAVA_RENDERER, "GL4ES") ?: "GL4ES",
                jreMirrorBaseUrl = prefs.getString(KEY_JAVA_JRE_MIRROR, "") ?: "",
                micPermissionEnabled = prefs.getBoolean(KEY_JAVA_MIC_ENABLED, false),
                resolutionScalePercent = prefs.getInt(KEY_JAVA_RES_SCALE, 100).coerceIn(25, 100),
                showConsoleOnLaunch = prefs.getBoolean(KEY_JAVA_SHOW_CONSOLE, false),
                verboseLogging = prefs.getBoolean(KEY_JAVA_VERBOSE_LOG, false),
                keepScreenOn = prefs.getBoolean(KEY_JAVA_KEEP_SCREEN_ON, true),
                fullscreenMode = prefs.getBoolean(KEY_JAVA_FULLSCREEN, true),
                verifyFilesOnLaunch = prefs.getBoolean(KEY_JAVA_VERIFY_FILES, true),
                customEnvVars = prefs.getString(KEY_JAVA_CUSTOM_ENV, "") ?: "",
                glDriverHint = prefs.getString(KEY_JAVA_GL_DRIVER_HINT, "Auto") ?: "Auto",
                isolateGameDirPerInstance = prefs.getBoolean(KEY_JAVA_ISOLATE_INSTANCE, false),
                ignoreNotchCutout = prefs.getBoolean(KEY_JAVA_IGNORE_NOTCH, true),
                screenOrientation = prefs.getString(KEY_JAVA_SCREEN_ORIENTATION, "sensorLandscape") ?: "sensorLandscape"
            )
        }

    suspend fun saveJavaConfig(config: JavaAdvancedConfig) = withContext(Dispatchers.IO) {
        prefs.edit()
            .putInt(KEY_JAVA_MAX_RAM, config.maxRamMib)
            .putInt(KEY_JAVA_MIN_RAM, config.minRamMib.coerceAtMost(config.maxRamMib))
            .putString(KEY_JAVA_JVM_ARGS, config.jvmArgs)
            .putString(KEY_JAVA_EXEC_PATH, config.javaExecPath)
            .putString(KEY_JAVA_GAME_DIR, config.gameDirPath)
            .putString(KEY_JAVA_GC, config.gcAlgorithm.name)
            .putString(KEY_JAVA_RES, config.resolution)
            .putString(KEY_JAVA_LOADER, config.modLoader.name)
            .putBoolean(KEY_JAVA_OFFLINE, config.offlineMode)
            .putString(KEY_JAVA_PLAYER_NAME, config.playerName.trim())
            .putString(KEY_JAVA_RENDERER, config.rendererName)
            .putString(KEY_JAVA_JRE_MIRROR, config.jreMirrorBaseUrl.trim())
            .putBoolean(KEY_JAVA_MIC_ENABLED, config.micPermissionEnabled)
            .putInt(KEY_JAVA_RES_SCALE, config.resolutionScalePercent.coerceIn(25, 100))
            .putBoolean(KEY_JAVA_SHOW_CONSOLE, config.showConsoleOnLaunch)
            .putBoolean(KEY_JAVA_VERBOSE_LOG, config.verboseLogging)
            .putBoolean(KEY_JAVA_KEEP_SCREEN_ON, config.keepScreenOn)
            .putBoolean(KEY_JAVA_FULLSCREEN, config.fullscreenMode)
            .putBoolean(KEY_JAVA_VERIFY_FILES, config.verifyFilesOnLaunch)
            .putString(KEY_JAVA_CUSTOM_ENV, config.customEnvVars.trim())
            .putString(KEY_JAVA_GL_DRIVER_HINT, config.glDriverHint)
            .putBoolean(KEY_JAVA_ISOLATE_INSTANCE, config.isolateGameDirPerInstance)
            .putBoolean(KEY_JAVA_IGNORE_NOTCH, config.ignoreNotchCutout)
            .putString(KEY_JAVA_SCREEN_ORIENTATION, config.screenOrientation)
            .apply()
    }

    suspend fun loadBedrockConfig(defaultRamMib: Int, maxSafeRamMib: Int): BedrockAdvancedConfig =
        withContext(Dispatchers.IO) {
            val engine = RenderEngine.entries.firstOrNull { it.name == prefs.getString(KEY_BR_ENGINE, null) }
                ?: RenderEngine.RENDER_DRAGON
            val upscaling = UpscalingMode.entries.firstOrNull { it.name == prefs.getString(KEY_BR_UPSCALING, null) }
                ?: UpscalingMode.OFF
            BedrockAdvancedConfig(
                maxRamMib = prefs.getInt(KEY_BR_MAX_RAM, defaultRamMib)
                    .coerceIn(MIN_RAM_MIB, maxSafeRamMib.coerceAtLeast(MIN_RAM_MIB * 2)),
                renderDistanceChunks = prefs.getInt(KEY_BR_RENDER_DIST, 16).coerceIn(4, 32),
                targetFps = prefs.getInt(KEY_BR_FPS, 60).coerceIn(30, 120),
                renderEngine = engine,
                rayTracing = prefs.getBoolean(KEY_BR_RTX, false),
                upscalingMode = upscaling,
                vsyncEnabled = prefs.getBoolean(KEY_BR_VSYNC, true),
                multiplayerPort = prefs.getString(KEY_BR_PORT, "19132") ?: "19132",
                proxyServer = prefs.getString(KEY_BR_PROXY, "") ?: "",
                autoUpdateBackups = prefs.getBoolean(KEY_BR_BACKUPS, true),
                resolution = prefs.getString(KEY_BR_RES, "1080p") ?: "1080p",
                addonsEnabled = prefs.getBoolean(KEY_BR_ADDONS, true),
                offlineMode = prefs.getBoolean(KEY_BR_OFFLINE, false)
            )
        }

    suspend fun saveBedrockConfig(config: BedrockAdvancedConfig) = withContext(Dispatchers.IO) {
        prefs.edit()
            .putInt(KEY_BR_MAX_RAM, config.maxRamMib)
            .putInt(KEY_BR_RENDER_DIST, config.renderDistanceChunks)
            .putInt(KEY_BR_FPS, config.targetFps)
            .putString(KEY_BR_ENGINE, config.renderEngine.name)
            .putBoolean(KEY_BR_RTX, config.rayTracing)
            .putString(KEY_BR_UPSCALING, config.upscalingMode.name)
            .putBoolean(KEY_BR_VSYNC, config.vsyncEnabled)
            .putString(KEY_BR_PORT, config.multiplayerPort)
            .putString(KEY_BR_PROXY, config.proxyServer)
            .putBoolean(KEY_BR_BACKUPS, config.autoUpdateBackups)
            .putString(KEY_BR_RES, config.resolution)
            .putBoolean(KEY_BR_ADDONS, config.addonsEnabled)
            .putBoolean(KEY_BR_OFFLINE, config.offlineMode)
            .apply()
    }

    suspend fun loadBedrockSafTreeUri(): String? = withContext(Dispatchers.IO) {
        prefs.getString(KEY_BR_SAF_TREE_URI, null)?.takeIf { it.isNotBlank() }
    }

    suspend fun saveBedrockSafTreeUri(uriString: String?) = withContext(Dispatchers.IO) {
        prefs.edit().putString(KEY_BR_SAF_TREE_URI, uriString?.trim()).apply()
    }

    suspend fun loadBedrockUseDevFolders(): Boolean = withContext(Dispatchers.IO) {
        prefs.getBoolean(KEY_BR_USE_DEV_FOLDERS, false)
    }

    suspend fun saveBedrockUseDevFolders(enabled: Boolean) = withContext(Dispatchers.IO) {
        prefs.edit().putBoolean(KEY_BR_USE_DEV_FOLDERS, enabled).apply()
    }

    suspend fun importBedrockPackageUri(uri: Uri): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val rawName = resolveSafeFileName(uri)
            val cleanName = com.elderlauncher.data.storage.BedrockStorageManager.sanitizeFileName(rawName)
            val ext = cleanName.substringAfterLast('.', "").lowercase(Locale.ROOT)
            if (ext !in com.elderlauncher.data.storage.BedrockStorageManager.SUPPORTED_EXTENSIONS) {
                throw IllegalArgumentException(
                    "Unsupported file type. Choose .mcpack, .mcaddon, .mcworld, .mctemplate, or .zip."
                )
            }
            val modsDir = com.elderlauncher.data.storage.BedrockStorageManager.modsStagingDir(context.filesDir)
            val savedName = copySelectedFileBuffered(uri, cleanName, modsDir)
            File(modsDir, savedName)
        }
    }

    suspend fun importJavaContentUris(
        gameRoot: File,
        tab: com.elderlauncher.data.model.JavaContentTab,
        uris: List<Uri>
    ): Result<List<String>> = withContext(Dispatchers.IO) {
        runCatching {
            val targetDir = com.elderlauncher.data.storage.JavaContentManager.contentDirFor(gameRoot, tab)
            if (!targetDir.exists() && !targetDir.mkdirs()) {
                throw IOException("Could not create ${tab.folderName}/ directory.")
            }
            val allowed = com.elderlauncher.data.storage.JavaContentManager.acceptedExtensionsFor(tab)
            uris.map { uri ->
                val rawName = resolveSafeFileName(uri)
                val cleanName = com.elderlauncher.data.storage.BedrockStorageManager.sanitizeFileName(rawName)
                val ext = cleanName.substringAfterLast('.', "").lowercase(Locale.ROOT)
                if (ext !in allowed) {
                    throw IllegalArgumentException("Expected .${allowed.joinToString("/.")} file, got: $cleanName")
                }
                if (tab == com.elderlauncher.data.model.JavaContentTab.WORLDS) {
                    extractWorldSafely(uri, cleanName, targetDir)
                } else {
                    copySelectedFileBuffered(uri, cleanName, targetDir)
                }
            }
        }
    }

    suspend fun loadJavaInstallations(): List<JavaInstallation> = withContext(Dispatchers.IO) {
        val raw = prefs.getString(KEY_JAVA_PROFILES, null)
        val custom = if (raw.isNullOrBlank()) {
            emptyList()
        } else {
            runCatching {
                val arr = JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        add(
                            JavaInstallation(
                                id = o.getString("id"),
                                name = o.getString("name"),
                                version = o.getString("version"),
                                modLoader = ModLoader.entries.firstOrNull { it.name == o.optString("loader") }
                                    ?: ModLoader.VANILLA,
                                isCustom = true,
                                iconId = o.optString("iconId", "block_grass").ifBlank { "block_grass" }
                            )
                        )
                    }
                }
            }.getOrDefault(emptyList())
        }
        val overrides = loadInstanceIconOverridesSync()
        (LauncherCatalog.defaultJavaInstallations + custom).map { inst ->
            overrides[inst.id]?.let { inst.copy(iconId = it) } ?: inst
        }
    }

    suspend fun saveCustomJavaInstallations(all: List<JavaInstallation>) = withContext(Dispatchers.IO) {
        val arr = JSONArray()
        all.filter { it.isCustom }.forEach { inst ->
            arr.put(
                JSONObject()
                    .put("id", inst.id)
                    .put("name", inst.name)
                    .put("version", inst.version)
                    .put("loader", inst.modLoader.name)
                    .put("iconId", inst.iconId)
            )
        }
        prefs.edit().putString(KEY_JAVA_PROFILES, arr.toString()).apply()
    }

    suspend fun loadActiveJavaId(): String = withContext(Dispatchers.IO) {
        prefs.getString(KEY_ACTIVE_JAVA_ID, LauncherCatalog.defaultJavaInstallations.first().id)
            ?: LauncherCatalog.defaultJavaInstallations.first().id
    }

    suspend fun saveActiveJavaId(id: String) = withContext(Dispatchers.IO) {
        prefs.edit().putString(KEY_ACTIVE_JAVA_ID, id).apply()
    }

    suspend fun loadBedrockInstallations(
        bedrockInfo: BedrockInfo = inspectBedrockApp()
    ): List<BedrockInstallation> = withContext(Dispatchers.IO) {
        val raw = prefs.getString(KEY_BR_PROFILES, null)
        val custom = if (raw.isNullOrBlank()) {
            emptyList()
        } else {
            runCatching {
                val arr = JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        add(
                            BedrockInstallation(
                                id = o.getString("id"),
                                name = o.getString("name"),
                                version = o.getString("version"),
                                channel = o.optString("channel", "Custom"),
                                isCustom = true,
                                iconId = o.optString("iconId", "item_bedrock").ifBlank { "item_bedrock" }
                            )
                        )
                    }
                }
            }.getOrDefault(emptyList())
        }
        val overrides = loadInstanceIconOverridesSync()
        (LauncherCatalog.detectInstalledBedrockInstallations(bedrockInfo) + custom).map { inst ->
            overrides[inst.id]?.let { inst.copy(iconId = it) } ?: inst
        }
    }

    suspend fun saveCustomBedrockInstallations(all: List<BedrockInstallation>) = withContext(Dispatchers.IO) {
        val arr = JSONArray()
        all.filter { it.isCustom }.forEach { inst ->
            arr.put(
                JSONObject()
                    .put("id", inst.id)
                    .put("name", inst.name)
                    .put("version", inst.version)
                    .put("channel", inst.channel)
                    .put("iconId", inst.iconId)
            )
        }
        prefs.edit().putString(KEY_BR_PROFILES, arr.toString()).apply()
    }

    suspend fun saveInstanceIconOverride(instanceId: String, iconId: String) = withContext(Dispatchers.IO) {
        val map = loadInstanceIconOverridesSync().toMutableMap()
        map[instanceId] = iconId
        val obj = JSONObject()
        map.forEach { (k, v) -> obj.put(k, v) }
        prefs.edit().putString(KEY_INSTANCE_ICON_OVERRIDES, obj.toString()).apply()
    }

    fun loadInstanceIconOverridesSync(): Map<String, String> {
        val raw = prefs.getString(KEY_INSTANCE_ICON_OVERRIDES, null) ?: return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            buildMap {
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    obj.optString(k).takeIf { it.isNotBlank() }?.let { put(k, it) }
                }
            }
        }.getOrDefault(emptyMap())
    }

    fun isSetupCompleted(): Boolean = prefs.getBoolean(KEY_SETUP_COMPLETED, false)

    fun setSetupCompleted(completed: Boolean) {
        prefs.edit()
            .putBoolean(KEY_SETUP_COMPLETED, completed)
            .putLong(KEY_SETUP_COMPLETED_AT_MS, if (completed) System.currentTimeMillis() else 0L)
            .apply()
    }

    suspend fun loadActiveBedrockId(): String = withContext(Dispatchers.IO) {
        prefs.getString(KEY_ACTIVE_BR_ID, "").orEmpty()
    }

    suspend fun saveActiveBedrockId(id: String) = withContext(Dispatchers.IO) {
        prefs.edit().putString(KEY_ACTIVE_BR_ID, id).apply()
    }

    suspend fun loadSelectedSkinPresetId(): String = withContext(Dispatchers.IO) {
        prefs.getString(KEY_SKIN_PRESET, LauncherCatalog.skinPresets.first().id)
            ?: LauncherCatalog.skinPresets.first().id
    }

    suspend fun saveSelectedSkinPresetId(id: String) = withContext(Dispatchers.IO) {
        prefs.edit().putString(KEY_SKIN_PRESET, id).remove(KEY_CUSTOM_SKIN_PATH).apply()
    }

    suspend fun loadCustomSkinPath(): String? = withContext(Dispatchers.IO) {
        prefs.getString(KEY_CUSTOM_SKIN_PATH, null)?.takeIf { File(it).isFile }
    }

    suspend fun saveCustomSkinPath(path: String) = withContext(Dispatchers.IO) {
        prefs.edit().putString(KEY_CUSTOM_SKIN_PATH, path).apply()
    }

    suspend fun loadSelectedCapeId(): String = withContext(Dispatchers.IO) {
        prefs.getString(KEY_CAPE_ID, "cape_crimson") ?: "cape_crimson"
    }

    suspend fun saveSelectedCapeId(id: String) = withContext(Dispatchers.IO) {
        prefs.edit().putString(KEY_CAPE_ID, id).apply()
    }

    fun runtimesRootDir(): File = File(context.filesDir, "games/runtimes")

    suspend fun loadAccounts(): List<LauncherAccount> = withContext(Dispatchers.IO) {
        val raw = prefs.getString(KEY_ACCOUNTS_JSON, null)
        val (parsed, hadPlaintextToken) = deserializeAccountsWithMigration(raw)
        if (raw != null) {
            val nonSeededAccounts = parsed.filterNot(::isSeededDefaultAccount)
            if (nonSeededAccounts.size != parsed.size || hadPlaintextToken) {
                saveAccounts(nonSeededAccounts)
                if (nonSeededAccounts.size != parsed.size) {
                    saveActiveAccountId(nonSeededAccounts.firstOrNull()?.id.orEmpty())
                }
            }
            return@withContext nonSeededAccounts.map { acct ->
                acct.copy(
                    customAvatarPath = acct.customAvatarPath?.takeIf { File(it).isFile },
                    customSkinPath = acct.customSkinPath?.takeIf { File(it).isFile },
                    customCapePath = acct.customCapePath?.takeIf { File(it).isFile }
                )
            }
        }
        val legacyPlayerRaw = prefs.getString(KEY_JAVA_PLAYER_NAME, null)
        val legacySkinPathRaw = prefs.getString(KEY_CUSTOM_SKIN_PATH, null)
        val legacySkinPreset = prefs.getString(KEY_SKIN_PRESET, LauncherCatalog.skinPresets.first().id)
        val legacyCapeId = prefs.getString(KEY_CAPE_ID, "cape_crimson")
        val isOnlySeededLegacyProfile =
            legacyPlayerRaw == "ElderPlayer" &&
                legacySkinPathRaw.isNullOrBlank() &&
                legacySkinPreset == LauncherCatalog.skinPresets.first().id &&
                legacyCapeId == "cape_crimson" &&
                prefs.getBoolean(KEY_JAVA_OFFLINE, true)
        if ((legacyPlayerRaw.isNullOrBlank() && legacySkinPathRaw.isNullOrBlank()) || isOnlySeededLegacyProfile) {
            return@withContext emptyList()
        }
        // Migrate an explicitly configured legacy profile, but don't invent one on fresh installs.
        val legacyPlayer = legacyPlayerRaw?.trim()?.ifBlank { "Player" } ?: "Player"
        val legacyOffline = prefs.getBoolean(KEY_JAVA_OFFLINE, true)
        val resolvedLegacySkinPreset = legacySkinPreset ?: LauncherCatalog.skinPresets.first().id
        val legacySkinPath = prefs.getString(KEY_CUSTOM_SKIN_PATH, null)?.takeIf { File(it).isFile }
        val resolvedLegacyCapeId = legacyCapeId ?: "cape_crimson"
        val initialModel = LauncherCatalog.skinPresets.firstOrNull { it.id == resolvedLegacySkinPreset }?.model
            ?: SkinModel.CLASSIC
        val defaultAccount = LauncherAccount(
            id = "acct_default",
            username = legacyPlayer,
            uuid = com.elderlauncher.core.engine.CubiqJvmCommandBuilder.offlineUuidFor(legacyPlayer),
            type = if (legacyOffline) AccountType.OFFLINE else AccountType.ONLINE,
            accessToken = "",
            avatarPresetId = if (initialModel == SkinModel.SLIM) "avatar_alex" else "avatar_steve",
            skinPresetId = resolvedLegacySkinPreset,
            skinModel = initialModel,
            customSkinPath = legacySkinPath,
            capePresetId = resolvedLegacyCapeId,
            lastUsedMs = System.currentTimeMillis()
        )
        val initialList = listOf(defaultAccount)
        saveAccounts(initialList)
        saveActiveAccountId(defaultAccount.id)
        initialList
    }

    private fun isSeededDefaultAccount(account: LauncherAccount): Boolean =
        account.id == "acct_default" &&
            account.username == "ElderPlayer" &&
            account.uuid == com.elderlauncher.core.engine.CubiqJvmCommandBuilder.offlineUuidFor("ElderPlayer") &&
            account.type == AccountType.OFFLINE &&
            account.avatarPresetId == "avatar_steve" &&
            account.customAvatarPath == null &&
            account.skinPresetId == LauncherCatalog.skinPresets.first().id &&
            account.skinModel == SkinModel.CLASSIC &&
            account.customSkinPath == null &&
            account.capePresetId == "cape_crimson" &&
            account.customCapePath == null

    suspend fun saveAccounts(accounts: List<LauncherAccount>) = withContext(Dispatchers.IO) {
        prefs.edit().putString(KEY_ACCOUNTS_JSON, serializeAccounts(accounts)).apply()
    }

    suspend fun findAccountById(accountId: String): LauncherAccount? = withContext(Dispatchers.IO) {
        if (accountId.isBlank()) return@withContext null
        loadAccounts().firstOrNull { it.id == accountId }
    }

    suspend fun loadActiveAccountId(): String? = withContext(Dispatchers.IO) {
        prefs.getString(KEY_ACTIVE_ACCOUNT_ID, null)
    }

    suspend fun saveActiveAccountId(id: String) = withContext(Dispatchers.IO) {
        prefs.edit().putString(KEY_ACTIVE_ACCOUNT_ID, id).apply()
    }

    suspend fun stageCosmeticsForLaunch(
        account: LauncherAccount,
        gameDir: File = minecraftRootDir()
    ): StagedCosmetics = withContext(Dispatchers.IO) {
        stageCosmeticsIntoGameDir(account, gameDir)
    }

    suspend fun saveEquippedCosmeticsMeta(
        skinPresetId: String,
        customSkinPath: String?,
        capeId: String,
        account: LauncherAccount? = null
    ) = withContext(Dispatchers.IO) {
        if (account != null) {
            stageCosmeticsIntoGameDir(account, minecraftRootDir())
        } else {
            runCatching {
                val root = minecraftRootDir().apply { mkdirs() }
                val json = JSONObject()
                    .put("skinPresetId", skinPresetId)
                    .put("customSkinPath", customSkinPath ?: JSONObject.NULL)
                    .put("capeId", capeId)
                    .put("updatedAtMs", System.currentTimeMillis())
                File(root, "elder_profile.json").writeText(json.toString(2))
            }
        }
    }

    suspend fun buildSanitizedCrashLogReport(
        gameDir: File,
        config: JavaAdvancedConfig,
        activeVersion: String,
        cubiqSummary: String
    ): String = withContext(Dispatchers.IO) {
        val sb = StringBuilder()
        sb.appendLine("=== Elder Launcher Diagnostics ===")
        sb.appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE} / API ${Build.VERSION.SDK_INT})")
        sb.appendLine("Active Java: $activeVersion (${config.modLoader.label})")
        sb.appendLine("Renderer: ${config.rendererName} | GL Hint: ${config.glDriverHint}")
        sb.appendLine("RAM: ${config.minRamMib}-${config.maxRamMib} MiB | Scale: ${config.resolutionScalePercent}% | Orientation: ${config.screenOrientation}")
        sb.appendLine("Notch Cutout: ${config.ignoreNotchCutout} | Isolated Dir: ${config.isolateGameDirPerInstance}")
        sb.appendLine("Engine: $cubiqSummary")
        if (config.customEnvVars.isNotBlank()) {
            val safeEnv = LaunchLogSanitizer.sanitizeEnvForLog(config.customEnvVars)
            if (safeEnv.isNotEmpty()) sb.appendLine("Custom Env: ${safeEnv.joinToString(", ")}")
        }
        sb.appendLine()
        val crashDir = File(gameDir, "crash-reports")
        val latestCrash = crashDir.listFiles().orEmpty()
            .filter { it.isFile && (it.name.endsWith(".txt") || it.name.endsWith(".log")) }
            .maxByOrNull { it.lastModified() }
        val logsDir = File(gameDir, "logs")
        val latestLog = listOfNotNull(
            File(logsDir, "latest.log").takeIf { it.isFile },
            logsDir.listFiles().orEmpty()
                .filter { it.isFile && it.name.endsWith(".log") }
                .maxByOrNull { it.lastModified() }
        ).firstOrNull()
        val chosen = latestCrash ?: latestLog
        if (chosen != null) {
            sb.appendLine("--- ${chosen.parentFile?.name}/${chosen.name} (tail) ---")
            val tail = runCatching {
                val lines = chosen.readLines()
                lines.takeLast(120)
            }.getOrDefault(emptyList())
            tail.forEach { line -> sb.appendLine(LaunchLogSanitizer.redactSensitiveLine(line)) }
        } else {
            sb.appendLine("No crash report or latest.log found yet in ${gameDir.absolutePath}.")
        }
        sb.toString()
    }

    suspend fun inspectJavaReadiness(customGameDirPath: String? = null): JavaReadiness = withContext(Dispatchers.IO) {
        val requested = customGameDirPath?.takeIf { it.isNotBlank() && !it.startsWith("content://") }
        val gameDir = if (requested != null) File(requested) else minecraftRootDir()
        val accessible = gameDir.exists() || gameDir.mkdirs()
        if (!accessible) {
            return@withContext JavaReadiness(gameDirectoryPath = gameDir.absolutePath, folderAccessible = false)
        }
        val versions = File(gameDir, "versions")
            .listFiles()
            .orEmpty()
            .filter { dir ->
                dir.isDirectory &&
                    File(dir, "${dir.name}.json").isFile &&
                    File(dir, "${dir.name}.jar").isFile
            }
            .map { it.name }
            .sortedBy { it.lowercase(Locale.ROOT) }

        val runtimeSearchDirs = com.elderlauncher.core.runtime.JreRuntimeInstaller.cubiqRuntimeSearchDirs(
            filesDir = context.filesDir,
            externalFilesDir = context.getExternalFilesDir(null),
            gameDir = gameDir,
            nativeLibraryDir = context.applicationInfo.nativeLibraryDir.orEmpty()
        )
        val runtimes = runtimeSearchDirs
            .flatMap { root ->
                root.listFiles().orEmpty().filter { dir ->
                    dir.isDirectory && (
                        File(dir, "release").isFile ||
                            com.elderlauncher.core.runtime.JreRuntimeInstaller.hasUsableRuntimeBinary(dir)
                        )
                }
            }
            .map { it.name }
            .distinct()
            .sortedBy { it.lowercase(Locale.ROOT) }

        JavaReadiness(
            gameDirectoryPath = gameDir.absolutePath,
            installedVersions = versions,
            installedRuntimes = runtimes,
            folderAccessible = true
        )
    }

    suspend fun countAllCategoryItems(): Map<ManagerCategory, Int> = withContext(Dispatchers.IO) {
        ManagerCategory.entries.associateWith { category ->
            val folder = folderFor(category)
            if (!folder.exists()) {
                0
            } else {
                folder.listFiles().orEmpty().count { file ->
                    if (category.isDirectoryContent) file.isDirectory
                    else file.isFile && file.extension.lowercase(Locale.ROOT) in category.allowedExtensions
                }
            }
        }
    }

    suspend fun listManagedFiles(category: ManagerCategory): Result<List<ManagedFileItem>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val folder = folderFor(category)
                if (!folder.exists() && !folder.mkdirs()) {
                    throw IOException("Could not create ${folder.name} folder.")
                }
                val entries = folder.listFiles() ?: throw IOException("Could not read ${folder.name} folder.")
                entries.filter { file ->
                    if (category.isDirectoryContent) file.isDirectory
                    else file.isFile && file.extension.lowercase(Locale.ROOT) in category.allowedExtensions
                }.map { file ->
                    ManagedFileItem(
                        name = file.name,
                        absolutePath = file.absolutePath,
                        isDirectory = file.isDirectory,
                        sizeBytes = if (file.isDirectory) safeDirectorySize(file) else file.length(),
                        lastModifiedMs = file.lastModified()
                    )
                }.sortedBy { it.name.lowercase(Locale.ROOT) }
            }
        }

    suspend fun importFile(uri: Uri, category: ManagerCategory): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val name = resolveSafeFileName(uri)
                val extension = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
                if (extension !in category.allowedExtensions) {
                    val allowed = category.allowedExtensions.joinToString(", ") { ".$it" }
                    throw IllegalArgumentException("Unsupported file type. Choose: $allowed")
                }
                val folder = folderFor(category)
                if (!folder.exists() && !folder.mkdirs()) {
                    throw IOException("Could not create ${folder.absolutePath}.")
                }
                if (category == ManagerCategory.WORLDS) {
                    extractWorldSafely(uri, name, folder)
                } else {
                    val isImageCategory = category == ManagerCategory.SKINS ||
                        category == ManagerCategory.CAPES ||
                        category == ManagerCategory.AVATARS
                    val maxBytes = if (isImageCategory) MAX_IMAGE_IMPORT_BYTES else Long.MAX_VALUE
                    copySelectedFileBuffered(uri, name, folder, maxBytes = maxBytes)
                }
            }
        }

    suspend fun deleteManagedItem(item: ManagedFileItem): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val target = File(item.absolutePath)
                if (!target.exists()) return@runCatching
                val deleted = if (target.isDirectory) target.deleteRecursively() else target.delete()
                if (!deleted) throw IOException("Unable to delete ${item.name}.")
            }
        }

    suspend fun decodeSkinBitmap(path: String, maxDimensionPx: Int = 512): Bitmap? =
        withContext(Dispatchers.IO) {
            runCatching {
                val file = File(path)
                if (!file.isFile) return@runCatching null
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.absolutePath, bounds)
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
                var sampleSize = 1
                while (
                    bounds.outWidth / sampleSize > maxDimensionPx ||
                    bounds.outHeight / sampleSize > maxDimensionPx
                ) {
                    sampleSize *= 2
                }
                BitmapFactory.decodeFile(
                    file.absolutePath,
                    BitmapFactory.Options().apply {
                        inSampleSize = sampleSize
                        inPreferredConfig = Bitmap.Config.ARGB_8888
                    }
                )
            }.getOrNull()
        }

    suspend fun clearTempCache(): Long = withContext(Dispatchers.IO) {
        var reclaimed = 0L
        ManagerCategory.entries.forEach { category ->
            folderFor(category).listFiles { f -> f.isFile && f.name.startsWith(TEMP_PREFIX) }
                ?.forEach { temp ->
                    reclaimed += temp.length()
                    temp.delete()
                }
        }
        context.cacheDir.listFiles()?.forEach { child ->
            reclaimed += if (child.isDirectory) safeDirectorySize(child) else child.length()
            child.deleteRecursively()
        }
        reclaimed
    }

    suspend fun importJavaRuntimeZip(
        uri: Uri,
        onProgress: ((extractedFiles: Int, extractedBytes: Long, entryName: String) -> Unit)? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val name = resolveSafeFileName(uri)
            if (!name.lowercase(Locale.ROOT).endsWith(".zip")) {
                throw IllegalArgumentException("Please select a .zip OpenJDK JRE archive.")
            }
            val runtimesRoot = runtimesRootDir()
            if (!runtimesRoot.exists() && !runtimesRoot.mkdirs()) {
                throw IOException("Could not create runtimes folder.")
            }
            extractWorldSafely(uri, name, runtimesRoot, onProgress)
        }
    }

    suspend fun importJavaVersionFiles(
        version: String,
        uris: List<Uri>,
        customGameDirPath: String? = null,
        onProgress: ((index: Int, total: Int, fileName: String) -> Unit)? = null
    ): Result<List<String>> = withContext(Dispatchers.IO) {
        runCatching {
            val safeVersion = version.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "1.21.4" }
            val rootDir = customGameDirPath
                ?.takeIf { it.isNotBlank() && !it.startsWith("content://") }
                ?.let { File(it) }
                ?: minecraftRootDir()
            val versionDir = File(File(rootDir, "versions"), safeVersion)
            if (!versionDir.exists() && !versionDir.mkdirs()) {
                throw IOException("Could not create versions/$safeVersion folder.")
            }
            uris.mapIndexed { idx, uri ->
                val name = resolveSafeFileName(uri)
                onProgress?.invoke(idx + 1, uris.size, name)
                val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
                if (ext != "jar" && ext != "json") {
                    throw IllegalArgumentException("Only .jar and .json files are supported ($name).")
                }
                val targetName = if (ext == "jar") "$safeVersion.jar" else "$safeVersion.json"
                val destination = File(versionDir, targetName)
                val temporary = File.createTempFile(TEMP_PREFIX, ".tmp", versionDir)
                val buffer = ByteArray(IO_BUFFER_BYTES)
                try {
                    val rawInput = context.contentResolver.openInputStream(uri)
                        ?: throw IOException("Could not open $name.")
                    BufferedInputStream(rawInput, IO_BUFFER_BYTES).use { source ->
                        BufferedOutputStream(temporary.outputStream(), IO_BUFFER_BYTES).use { output ->
                            while (true) {
                                val read = source.read(buffer)
                                if (read < 0) break
                                output.write(buffer, 0, read)
                            }
                            output.flush()
                        }
                    }
                    if (destination.exists()) destination.delete()
                    if (!temporary.renameTo(destination)) {
                        temporary.copyTo(destination, overwrite = true)
                        temporary.delete()
                    }
                } finally {
                    if (temporary.exists()) temporary.delete()
                }
                destination.name
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun installedPackageVersion(pkg: String): String? = try {
        val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageInfo(
                pkg,
                PackageManager.PackageInfoFlags.of(0)
            )
        } else {
            context.packageManager.getPackageInfo(pkg, 0)
        }
        pkgInfo.versionName ?: "Installed"
    } catch (_: PackageManager.NameNotFoundException) {
        null
    } catch (_: SecurityException) {
        null
    }

    fun inspectBedrockApp(): BedrockInfo {
        val releaseVer = installedPackageVersion(MINECRAFT_BEDROCK_PACKAGE)
        val betaVer = installedPackageVersion(MINECRAFT_BEDROCK_BETA_PACKAGE)
        val anyInstalled = releaseVer != null || betaVer != null
        val displayVersion = when {
            releaseVer != null -> releaseVer
            betaVer != null -> "$betaVer (Beta)"
            else -> null
        }
        return BedrockInfo(
            isInstalled = anyInstalled,
            versionName = displayVersion,
            releaseInstalled = releaseVer != null,
            releaseVersion = releaseVer,
            betaInstalled = betaVer != null,
            betaVersion = betaVer
        )
    }

    fun launchMinecraftBedrock(preferBeta: Boolean = false): LaunchActionResult {
        val candidates = if (preferBeta) {
            listOf(MINECRAFT_BEDROCK_BETA_PACKAGE, MINECRAFT_BEDROCK_PACKAGE)
        } else {
            listOf(MINECRAFT_BEDROCK_PACKAGE, MINECRAFT_BEDROCK_BETA_PACKAGE)
        }
        val launchIntent = candidates.firstNotNullOfOrNull { pkg ->
            try {
                context.packageManager.getLaunchIntentForPackage(pkg)
            } catch (_: SecurityException) {
                null
            }
        }
        if (launchIntent == null) {
            return if (inspectBedrockApp().isInstalled) {
                LaunchActionResult.Failed(
                    title = "Launch activity missing",
                    message = "Minecraft is installed, but Android could not find its launch activity."
                )
            } else {
                openMinecraftPlayListing()
            }
        }
        return try {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launchIntent)
            LaunchActionResult.Launched
        } catch (error: ActivityNotFoundException) {
            LaunchActionResult.Failed("Unable to open Minecraft", error.localizedMessage ?: "App could not start.")
        } catch (error: SecurityException) {
            LaunchActionResult.Failed("Unable to open Minecraft", error.localizedMessage ?: "Android blocked launch.")
        }
    }

    fun openMinecraftPlayListing(): LaunchActionResult {
        val storeIntent = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$MINECRAFT_BEDROCK_PACKAGE"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(storeIntent)
            LaunchActionResult.Launched
        } catch (_: Exception) {
            val webIntent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://play.google.com/store/apps/details?id=$MINECRAFT_BEDROCK_PACKAGE")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try {
                context.startActivity(webIntent)
                LaunchActionResult.Launched
            } catch (webError: Exception) {
                LaunchActionResult.Failed(
                    "Store unavailable",
                    webError.localizedMessage ?: "No app is available to open Google Play."
                )
            }
        }
    }

    private fun resolveSafeFileName(uri: Uri): String {
        var displayName: String? = null
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) displayName = cursor.getString(0)
            }
        val safeName = (displayName ?: uri.lastPathSegment ?: "")
            .replace('\\', '/')
            .substringAfterLast('/')
            .trim()
        if (safeName.isBlank() || safeName == "." || safeName == "..") {
            throw IllegalArgumentException("The selected file has no usable name.")
        }
        return safeName
    }

    private fun copySelectedFileBuffered(
        uri: Uri,
        name: String,
        folder: File,
        maxBytes: Long = Long.MAX_VALUE
    ): String {
        val destination = uniqueFile(folder, name)
        val temporary = File.createTempFile(TEMP_PREFIX, ".tmp", folder)
        val buffer = ByteArray(IO_BUFFER_BYTES)
        var totalRead = 0L
        try {
            val rawInput = context.contentResolver.openInputStream(uri)
                ?: throw IOException("Could not open the selected file.")
            BufferedInputStream(rawInput, IO_BUFFER_BYTES).use { source ->
                BufferedOutputStream(temporary.outputStream(), IO_BUFFER_BYTES).use { output ->
                    while (true) {
                        val read = source.read(buffer)
                        if (read < 0) break
                        totalRead += read
                        if (totalRead > maxBytes) {
                            throw IllegalArgumentException("Image exceeds ${formatBytes(maxBytes)} limit.")
                        }
                        output.write(buffer, 0, read)
                    }
                    output.flush()
                }
            }
            if (!temporary.renameTo(destination)) {
                temporary.copyTo(destination, overwrite = true)
                temporary.delete()
            }
            return destination.name
        } finally {
            if (temporary.exists()) temporary.delete()
        }
    }

    private fun extractWorldSafely(
        uri: Uri,
        name: String,
        folder: File,
        onProgress: ((extractedFiles: Int, extractedBytes: Long, entryName: String) -> Unit)? = null
    ): String {
        val worldName = name.substringBeforeLast('.').ifBlank { "Imported World" }
        val destination = uniqueDirectory(folder, worldName)
        if (!destination.mkdirs()) throw IOException("Could not create ${destination.name}.")
        val canonicalRoot = destination.canonicalFile
        val buffer = ByteArray(IO_BUFFER_BYTES)
        var extractedFiles = 0
        var totalEntries = 0
        var totalBytes = 0L

        try {
            val rawInput = context.contentResolver.openInputStream(uri)
                ?: throw IOException("Could not open the selected archive.")
            ZipInputStream(BufferedInputStream(rawInput, IO_BUFFER_BYTES)).use { archive ->
                var entry = archive.nextEntry
                while (entry != null) {
                    totalEntries++
                    if (totalEntries > MAX_ZIP_ENTRIES) {
                        throw IOException("Archive exceeds safe entry limit ($MAX_ZIP_ENTRIES entries).")
                    }
                    val relativePath = entry.name.replace('\\', '/')
                    if (relativePath.startsWith('/') || DRIVE_PREFIX_REGEX.containsMatchIn(relativePath)) {
                        throw IOException("Archive contains an unsafe path.")
                    }
                    val output = File(destination, relativePath).canonicalFile
                    if (output.path != canonicalRoot.path && !output.path.startsWith(canonicalRoot.path + File.separator)) {
                        throw IOException("Archive contains a path traversal entry.")
                    }
                    if (entry.isDirectory) {
                        if (!output.exists() && !output.mkdirs()) throw IOException("Could not create ${output.name}.")
                    } else {
                        output.parentFile?.let { parent ->
                            if (!parent.exists() && !parent.mkdirs()) throw IOException("Could not create ${parent.name}.")
                        }
                        var fileBytes = 0L
                        BufferedOutputStream(output.outputStream(), IO_BUFFER_BYTES).use { target ->
                            while (true) {
                                val read = archive.read(buffer)
                                if (read < 0) break
                                fileBytes += read
                                totalBytes += read
                                if (fileBytes > MAX_SINGLE_ZIP_FILE_BYTES) {
                                    throw IOException("File inside archive exceeds 200 MB limit.")
                                }
                                if (totalBytes > MAX_TOTAL_ZIP_BYTES) {
                                    throw IOException("Archive exceeds 500 MB extracted safety limit.")
                                }
                                target.write(buffer, 0, read)
                            }
                            target.flush()
                        }
                        extractedFiles++
                        if (onProgress != null && (extractedFiles <= 3 || extractedFiles % 12 == 0)) {
                            onProgress(extractedFiles, totalBytes, relativePath.substringAfterLast('/'))
                        }
                    }
                    archive.closeEntry()
                    entry = archive.nextEntry
                }
            }
            onProgress?.invoke(extractedFiles, totalBytes, "Finalizing…")
            if (extractedFiles == 0) throw IOException("The archive contains no world files.")
            val topLevel = destination.listFiles()
            if (topLevel?.size == 1 && topLevel[0].isDirectory) {
                val wrapped = topLevel[0]
                wrapped.listFiles().orEmpty().forEach { child ->
                    val target = File(destination, child.name)
                    if (!child.renameTo(target)) {
                        if (child.isDirectory) {
                            child.copyRecursively(target, overwrite = true)
                            child.deleteRecursively()
                        } else {
                            child.copyTo(target, overwrite = true)
                            child.delete()
                        }
                    }
                }
                wrapped.delete()
            }
            return destination.name
        } catch (error: Exception) {
            destination.deleteRecursively()
            throw error
        }
    }

    private fun uniqueFile(folder: File, name: String): File {
        val ext = name.substringAfterLast('.', "").takeIf { it.isNotEmpty() }?.let { ".$it" }.orEmpty()
        val base = if (ext.isEmpty()) name else name.dropLast(ext.length)
        var candidate = File(folder, name)
        var suffix = 2
        while (candidate.exists()) {
            candidate = File(folder, "$base ($suffix)$ext")
            suffix++
        }
        return candidate
    }

    private fun uniqueDirectory(folder: File, name: String): File {
        var candidate = File(folder, name)
        var suffix = 2
        while (candidate.exists()) {
            candidate = File(folder, "$name ($suffix)")
            suffix++
        }
        return candidate
    }

    private fun safeDirectorySize(dir: File, maxDepth: Int = 6): Long {
        if (maxDepth < 0) return 0L
        var total = 0L
        dir.listFiles()?.forEach { file ->
            total += if (file.isDirectory) safeDirectorySize(file, maxDepth - 1) else file.length()
        }
        return total
    }

    companion object {
        private const val PREFS_NAME = "elder_beta"
        private const val MINECRAFT_DIR = ".minecraft"
        private const val TEMP_PREFIX = ".import-"
        const val MINECRAFT_BEDROCK_PACKAGE = "com.mojang.minecraftpe"
        const val MINECRAFT_BEDROCK_BETA_PACKAGE = "com.mojang.minecraftbeta"

        const val DEFAULT_JVM_ARGS =
            "-XX:+UnlockExperimentalVMOptions -XX:+UseG1GC -XX:G1NewSizePercent=20 -XX:MaxGCPauseMillis=50"

        private const val KEY_TOUCH_HIDDEN = "touch_hidden"
        private const val KEY_TOUCH_MODE = "touch_mode"
        private const val KEY_MOUSE_MODE = "mouse_mode"
        private const val KEY_MOUSE_AUTO = "mouse_auto"
        private const val KEY_MOUSE_MANUAL = "mouse_manual"
        private const val KEY_AUTO_TRIM_CACHE = "auto_trim_cache"

        private const val KEY_JAVA_MAX_RAM = "java_ram_mib"
        private const val KEY_JAVA_MIN_RAM = "java_min_ram_mib"
        private const val KEY_JAVA_JVM_ARGS = "java_jvm_args"
        private const val KEY_JAVA_EXEC_PATH = "java_exec_path"
        private const val KEY_JAVA_GAME_DIR = "java_game_dir"
        private const val KEY_JAVA_GC = "java_gc"
        private const val KEY_JAVA_RES = "java_res"
        private const val KEY_JAVA_LOADER = "java_loader"
        private const val KEY_JAVA_OFFLINE = "java_offline"
        private const val KEY_JAVA_PLAYER_NAME = "java_player_name"
        private const val KEY_JAVA_RENDERER = "java_renderer"
        private const val KEY_JAVA_JRE_MIRROR = "java_jre_mirror_url"
        private const val KEY_JAVA_MIC_ENABLED = "java_mic_enabled"
        private const val KEY_JAVA_RES_SCALE = "java_res_scale_pct"
        private const val KEY_JAVA_SHOW_CONSOLE = "java_show_console"
        private const val KEY_JAVA_VERBOSE_LOG = "java_verbose_log"
        private const val KEY_JAVA_KEEP_SCREEN_ON = "java_keep_screen_on"
        private const val KEY_JAVA_FULLSCREEN = "java_fullscreen"
        private const val KEY_JAVA_VERIFY_FILES = "java_verify_files"
        private const val KEY_JAVA_CUSTOM_ENV = "java_custom_env"
        private const val KEY_JAVA_GL_DRIVER_HINT = "java_gl_driver_hint"
        private const val KEY_JAVA_ISOLATE_INSTANCE = "java_isolate_instance_dir"
        private const val KEY_JAVA_IGNORE_NOTCH = "java_ignore_notch_cutout"
        private const val KEY_JAVA_SCREEN_ORIENTATION = "java_screen_orientation"
        private const val KEY_JAVA_PROFILES = "java_custom_profiles"
        private const val KEY_ACTIVE_JAVA_ID = "java_active_id"

        private const val KEY_BR_MAX_RAM = "br_max_ram_mib"
        private const val KEY_BR_RENDER_DIST = "br_render_dist"
        private const val KEY_BR_FPS = "br_target_fps"
        private const val KEY_BR_ENGINE = "br_render_engine"
        private const val KEY_BR_RTX = "br_rtx"
        private const val KEY_BR_UPSCALING = "br_upscaling"
        private const val KEY_BR_VSYNC = "br_vsync"
        private const val KEY_BR_PORT = "br_port"
        private const val KEY_BR_PROXY = "br_proxy"
        private const val KEY_BR_BACKUPS = "br_backups"
        private const val KEY_BR_RES = "br_res"
        private const val KEY_BR_ADDONS = "br_addons"
        private const val KEY_BR_OFFLINE = "br_offline"
        private const val KEY_BR_SAF_TREE_URI = "br_saf_tree_uri"
        private const val KEY_BR_USE_DEV_FOLDERS = "br_use_dev_folders"
        private const val KEY_BR_PROFILES = "br_custom_profiles"
        private const val KEY_ACTIVE_BR_ID = "br_active_id"

        private const val KEY_SKIN_PRESET = "skin_preset_id"
        private const val KEY_CUSTOM_SKIN_PATH = "skin_custom_path"
        private const val KEY_CAPE_ID = "equipped_cape_id"
        private const val KEY_ACCOUNTS_JSON = "launcher_accounts_json"
        private const val KEY_ACTIVE_ACCOUNT_ID = "launcher_active_account_id"
        private const val KEY_SETUP_COMPLETED = "elder_setup_completed"
        private const val KEY_SETUP_COMPLETED_AT_MS = "elder_setup_completed_at_ms"
        private const val KEY_INSTANCE_ICON_OVERRIDES = "instance_icon_overrides_json"

        private const val BYTES_PER_MIB = 1024L * 1024L
        private const val LOW_RAM_THRESHOLD_BYTES = 3L * 1024 * 1024 * 1024
        const val MIN_RAM_MIB = 512
        const val MAX_RAM_MIB = 8192
        const val RAM_STEP_MIB = 256

        private const val IO_BUFFER_BYTES = 64 * 1024
        private const val MAX_IMAGE_IMPORT_BYTES = 4L * 1024 * 1024
        private const val MAX_ZIP_ENTRIES = 10_000
        private const val MAX_SINGLE_ZIP_FILE_BYTES = 200L * 1024 * 1024
        private const val MAX_TOTAL_ZIP_BYTES = 500L * 1024 * 1024
        private val DRIVE_PREFIX_REGEX = Regex("^[A-Za-z]:")

        const val ENCRYPTED_TOKEN_PREFIX = "enc:v1:"
        private const val TOKEN_KEY_ALIAS = "elder_launcher_account_token_v1"
        private const val ANDROID_KEYSTORE_PROVIDER = "AndroidKeyStore"
        private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS = 128

        @Volatile
        private var testOnlyCipherKey: SecretKey? = null

        private fun getOrCreateTokenKey(): SecretKey {
            if ("robolectric".equals(Build.FINGERPRINT, ignoreCase = true)) {
                return testOnlyCipherKey ?: synchronized(this) {
                    testOnlyCipherKey ?: KeyGenerator.getInstance("AES").apply {
                        init(256)
                    }.generateKey().also { testOnlyCipherKey = it }
                }
            }
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE_PROVIDER).apply { load(null) }
            val existing = keyStore.getKey(TOKEN_KEY_ALIAS, null) as? SecretKey
            if (existing != null) return existing
            val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE_PROVIDER)
            val spec = KeyGenParameterSpec.Builder(
                TOKEN_KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .build()
            generator.init(spec)
            return generator.generateKey()
        }

        internal fun encryptTokenForStorage(plainToken: String): String {
            if (plainToken.isBlank()) return ""
            if (plainToken.startsWith(ENCRYPTED_TOKEN_PREFIX)) return plainToken
            return try {
                val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
                cipher.init(Cipher.ENCRYPT_MODE, getOrCreateTokenKey())
                val iv = cipher.iv
                val encrypted = cipher.doFinal(plainToken.toByteArray(Charsets.UTF_8))
                val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
                val ctB64 = Base64.encodeToString(encrypted, Base64.NO_WRAP)
                "$ENCRYPTED_TOKEN_PREFIX$ivB64:$ctB64"
            } catch (e: Exception) {
                throw SecurityException("Unable to encrypt account token with Android Keystore.", e)
            }
        }

        internal data class TokenDecryptResult(
            val plainToken: String,
            val wasLegacyPlaintext: Boolean = false,
            val decryptionFailed: Boolean = false
        )

        internal fun decryptTokenFromStorage(storedToken: String): TokenDecryptResult {
            if (storedToken.isBlank()) return TokenDecryptResult("")
            if (!storedToken.startsWith(ENCRYPTED_TOKEN_PREFIX)) {
                // Legacy plaintext token: return decrypted value and signal migration to re-encrypt at rest.
                return TokenDecryptResult(plainToken = storedToken, wasLegacyPlaintext = true)
            }
            return try {
                val payload = storedToken.removePrefix(ENCRYPTED_TOKEN_PREFIX)
                val sep = payload.indexOf(':')
                if (sep <= 0 || sep >= payload.lastIndex) {
                    TokenDecryptResult(plainToken = "", decryptionFailed = true)
                } else {
                    val iv = Base64.decode(payload.substring(0, sep), Base64.NO_WRAP)
                    val ciphertext = Base64.decode(payload.substring(sep + 1), Base64.NO_WRAP)
                    val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
                    cipher.init(Cipher.DECRYPT_MODE, getOrCreateTokenKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
                    TokenDecryptResult(plainToken = String(cipher.doFinal(ciphertext), Charsets.UTF_8))
                }
            } catch (_: Exception) {
                TokenDecryptResult(plainToken = "", decryptionFailed = true)
            }
        }

        fun serializeAccounts(accounts: List<LauncherAccount>): String {
            val arr = JSONArray()
            accounts.forEach { a ->
                arr.put(
                    JSONObject()
                        .put("id", a.id)
                        .put("username", a.username)
                        .put("uuid", a.uuid)
                        .put("type", a.type.id)
                        .put("accessToken", encryptTokenForStorage(a.accessToken))
                        .put("avatarPresetId", a.avatarPresetId)
                        .put("customAvatarPath", a.customAvatarPath ?: JSONObject.NULL)
                        .put("skinPresetId", a.skinPresetId)
                        .put("skinModel", a.skinModel.id)
                        .put("customSkinPath", a.customSkinPath ?: JSONObject.NULL)
                        .put("capePresetId", a.capePresetId)
                        .put("customCapePath", a.customCapePath ?: JSONObject.NULL)
                        .put("isActiveSession", a.isActiveSession)
                        .put("needsReauth", a.needsReauth)
                        .put("lastUsedMs", a.lastUsedMs)
                )
            }
            return arr.toString()
        }

        fun deserializeAccounts(raw: String?): List<LauncherAccount> =
            deserializeAccountsWithMigration(raw).first

        internal fun deserializeAccountsWithMigration(raw: String?): Pair<List<LauncherAccount>, Boolean> {
            if (raw.isNullOrBlank()) return emptyList<LauncherAccount>() to false
            var needsMigration = false
            val accounts = runCatching {
                val arr = JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        val username = o.optString("username").trim().ifBlank { "Player" }
                        val id = o.optString("id").trim().ifBlank { "acct_$i" }
                        val type = AccountType.fromId(o.optString("type"))
                        val uuid = o.optString("uuid").trim().ifBlank {
                            com.elderlauncher.core.engine.CubiqJvmCommandBuilder.offlineUuidFor(username)
                        }
                        val storedNeedsReauth = o.optBoolean("needsReauth", false)
                        val tokenResult = decryptTokenFromStorage(o.optString("accessToken", ""))
                        val accountNeedsReauth = type == AccountType.ONLINE &&
                            (storedNeedsReauth || tokenResult.decryptionFailed)
                        if (tokenResult.wasLegacyPlaintext ||
                            (tokenResult.decryptionFailed && !(type == AccountType.ONLINE && storedNeedsReauth))
                        ) {
                            needsMigration = true
                        }
                        add(
                            LauncherAccount(
                                id = id,
                                username = username,
                                uuid = uuid,
                                type = type,
                                accessToken = if (accountNeedsReauth) "" else tokenResult.plainToken,
                                avatarPresetId = o.optString("avatarPresetId", "avatar_steve")
                                    .ifBlank { "avatar_steve" },
                                customAvatarPath = o.optString("customAvatarPath").takeIf {
                                    it.isNotBlank() && it != "null"
                                },
                                skinPresetId = o.optString("skinPresetId", "preset_steve")
                                    .ifBlank { "preset_steve" },
                                skinModel = SkinModel.fromId(o.optString("skinModel")),
                                customSkinPath = o.optString("customSkinPath").takeIf {
                                    it.isNotBlank() && it != "null"
                                },
                                capePresetId = o.optString("capePresetId", "cape_crimson")
                                    .ifBlank { "cape_crimson" },
                                customCapePath = o.optString("customCapePath").takeIf {
                                    it.isNotBlank() && it != "null"
                                },
                                isActiveSession = if (accountNeedsReauth) false else o.optBoolean("isActiveSession", true),
                                needsReauth = accountNeedsReauth,
                                lastUsedMs = o.optLong("lastUsedMs", 0L)
                            )
                        )
                    }
                }
            }.getOrDefault(emptyList())
            return accounts to needsMigration
        }

        /**
         * Copies active custom skin/cape textures into `.minecraft/elder_cosmetics/<safeId>/`
         * and writes `elder_profile.json` WITHOUT any raw access token.
         */
        fun stageCosmeticsIntoGameDir(account: LauncherAccount, gameDir: File): StagedCosmetics {
            return runCatching {
                val root = gameDir.apply { mkdirs() }
                val safeId = account.id.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "default" }
                val acctDir = File(File(root, "elder_cosmetics"), safeId).apply { mkdirs() }

                val stagedSkinFile = account.customSkinPath
                    ?.let(::File)
                    ?.takeIf(File::isFile)
                    ?.let { src ->
                        val ext = src.extension.lowercase(Locale.ROOT).ifBlank { "png" }
                        val dst = File(acctDir, "skin.$ext")
                        copyIfChanged(src, dst)
                        dst
                    }

                val stagedCapeFile = account.customCapePath
                    ?.let(::File)
                    ?.takeIf(File::isFile)
                    ?.let { src ->
                        val ext = src.extension.lowercase(Locale.ROOT).ifBlank { "png" }
                        val dst = File(acctDir, "cape.$ext")
                        copyIfChanged(src, dst)
                        dst
                    }

                val profileJsonFile = File(root, "elder_profile.json")
                val payload = JSONObject()
                    .put("accountId", account.id)
                    .put("username", account.username)
                    .put("uuid", account.uuid)
                    .put("accountType", account.type.id)
                    .put("avatarPresetId", account.avatarPresetId)
                    .put("skinPresetId", account.skinPresetId)
                    .put("skinModel", account.skinModel.id)
                    .put("customSkinPath", stagedSkinFile?.absolutePath ?: JSONObject.NULL)
                    .put("capeId", account.capePresetId)
                    .put("customCapePath", stagedCapeFile?.absolutePath ?: JSONObject.NULL)
                val coreText = payload.toString()
                val existingMatches = runCatching {
                    if (!profileJsonFile.isFile) false
                    else {
                        val existing = JSONObject(profileJsonFile.readText())
                        existing.remove("updatedAtMs")
                        existing.toString() == coreText
                    }
                }.getOrDefault(false)
                if (!existingMatches) {
                    payload.put("updatedAtMs", System.currentTimeMillis())
                    profileJsonFile.writeText(payload.toString(2))
                }

                StagedCosmetics(
                    stagedSkinPath = stagedSkinFile?.absolutePath,
                    stagedCapePath = stagedCapeFile?.absolutePath,
                    profileJsonPath = profileJsonFile.absolutePath
                )
            }.getOrDefault(StagedCosmetics())
        }

        private fun copyIfChanged(src: File, dst: File) {
            val samePath = runCatching { src.canonicalPath == dst.canonicalPath }.getOrDefault(false)
            if (samePath) return
            if (dst.isFile && dst.length() == src.length() && dst.lastModified() >= src.lastModified()) {
                return
            }
            src.copyTo(dst, overwrite = true)
        }
    }
}

fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    var value = bytes.toDouble()
    var idx = 0
    while (value >= 1024.0 && idx < units.lastIndex) {
        value /= 1024.0
        idx++
    }
    return if (idx == 0) "${value.toInt()} ${units[idx]}"
    else String.format(Locale.ROOT, "%.1f %s", value, units[idx])
}
