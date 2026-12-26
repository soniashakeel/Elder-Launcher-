package com.elderlauncher.data.model

import androidx.compose.ui.graphics.Color

sealed interface LauncherScreen {
    data object Splash : LauncherScreen
    data object FirstTimeSetup : LauncherScreen
    data object Home : LauncherScreen
    data object JavaManager : LauncherScreen
    data object JavaAdvanced : LauncherScreen
    data object JavaContent : LauncherScreen
    data object BedrockManager : LauncherScreen
    data object BedrockAdvanced : LauncherScreen
    data object BedrockBrowser : LauncherScreen
    data object BedrockStorage : LauncherScreen
    data object Accounts : LauncherScreen
    data object AccountSignIn : LauncherScreen
    data object Profile : LauncherScreen
}

enum class ManagerCategory(
    val title: String,
    val subtitle: String,
    val description: String,
    val folderName: String,
    val useMinecraftRoot: Boolean,
    val isDirectoryContent: Boolean,
    val allowedExtensions: Set<String>,
    val mimeType: String,
    val importButtonLabel: String
) {
    MODS(
        title = "Mods & Modpacks",
        subtitle = "Install .jar & .zip",
        description = "Import .jar mods or .zip modpacks into the default Java mods folder.",
        folderName = "mods",
        useMinecraftRoot = true,
        isDirectoryContent = false,
        allowedExtensions = setOf("jar", "zip"),
        mimeType = "*/*",
        importButtonLabel = "Import Mod / Modpack"
    ),
    WORLDS(
        title = "Worlds / Maps",
        subtitle = "Extract & manage",
        description = "Safely unpack .zip or .mcworld archives into Java saves with Zip-Slip & size protection.",
        folderName = "saves",
        useMinecraftRoot = true,
        isDirectoryContent = true,
        allowedExtensions = setOf("zip", "mcworld"),
        mimeType = "*/*",
        importButtonLabel = "Import World / Map"
    ),
    SKINS(
        title = "Dressing Room",
        subtitle = "Local preview library",
        description = "Save skin images locally and preview them on the rotatable character stage.",
        folderName = "skins",
        useMinecraftRoot = false,
        isDirectoryContent = false,
        allowedExtensions = setOf("png", "jpg", "jpeg", "webp"),
        mimeType = "image/*",
        importButtonLabel = "Import Skin Image"
    ),
    CAPES(
        title = "Capes Library",
        subtitle = "Custom cape textures",
        description = "Save custom .png cape textures locally and preview them on your character.",
        folderName = "capes",
        useMinecraftRoot = false,
        isDirectoryContent = false,
        allowedExtensions = setOf("png", "jpg", "jpeg", "webp"),
        mimeType = "image/*",
        importButtonLabel = "Import Cape PNG"
    ),
    AVATARS(
        title = "Account Avatars",
        subtitle = "Profile head portraits",
        description = "Save custom avatar images locally for your launcher accounts.",
        folderName = "avatars",
        useMinecraftRoot = false,
        isDirectoryContent = false,
        allowedExtensions = setOf("png", "jpg", "jpeg", "webp"),
        mimeType = "image/*",
        importButtonLabel = "Import Avatar PNG"
    ),
    SHADERS(
        title = "Shaders",
        subtitle = "Lighting packs",
        description = "Import a .zip shader pack into the default Java shaderpacks folder.",
        folderName = "shaderpacks",
        useMinecraftRoot = true,
        isDirectoryContent = false,
        allowedExtensions = setOf("zip"),
        mimeType = "*/*",
        importButtonLabel = "Import Shader Pack"
    ),
    RESOURCE_PACKS(
        title = "Resource Packs",
        subtitle = "Textures & sounds",
        description = "Import a .zip resource pack into the default Java resourcepacks folder.",
        folderName = "resourcepacks",
        useMinecraftRoot = true,
        isDirectoryContent = false,
        allowedExtensions = setOf("zip"),
        mimeType = "*/*",
        importButtonLabel = "Import Resource Pack"
    )
}

enum class ModLoader(val label: String) {
    VANILLA("Vanilla"),
    FORGE("Forge"),
    FABRIC("Fabric"),
    QUILT("Quilt"),
    NEOFORGE("NeoForge")
}

enum class MouseMode(val keyValue: String, val label: String) {
    AUTO("auto", "Auto"),
    MANUAL("manual", "Manual")
}

enum class GcAlgorithm(val label: String, val flag: String) {
    G1GC("G1GC (Balanced)", "-XX:+UseG1GC"),
    ZGC("ZGC (Low Latency)", "-XX:+UseZGC"),
    SHENANDOAH("Shenandoah GC", "-XX:+UseShenandoahGC"),
    PARALLEL("ParallelGC (High FPS)", "-XX:+UseParallelGC")
}

enum class RenderEngine(val label: String) {
    RENDER_DRAGON("RenderDragon"),
    GLES3("OpenGL ES 3"),
    VULKAN("Vulkan"),
    ZINK("Angle / Zink")
}

enum class UpscalingMode(val label: String) {
    OFF("Off"),
    FSR("FSR Quality"),
    PERFORMANCE("Performance")
}

enum class ProfileTab(val label: String) {
    PROFILE("PROFILE"),
    SKINS("DRESSING ROOM"),
    CAPES("CAPES")
}

enum class BedrockStorageTab(val label: String) {
    MODS("ADD-ONS / MODS / SHADERS"),
    WORLDS("WORLDS")
}

enum class JavaContentTab(
    val label: String,
    val shortTitle: String,
    val folderName: String,
    val allowedExt: String,
    val modrinthProjectType: String
) {
    MODS("MODS (.JAR)", "Mods", "mods", "jar", "mod"),
    SHADERS("SHADERS (.ZIP)", "Shaders", "shaderpacks", "zip", "shader"),
    RESOURCE_PACKS("RESOURCE PACKS", "Resource Packs", "resourcepacks", "zip", "resourcepack"),
    MODPACKS("MODPACKS", "Modpacks", "modpacks", "mrpack", "modpack"),
    WORLDS("WORLDS", "Worlds", "saves", "zip", "world")
}

enum class JavaContentMode(val label: String) {
    INSTALLED("INSTALLED"),
    BROWSE("BROWSE MODS")
}

data class JavaContentItem(
    val id: String,
    val fileName: String,
    val displayName: String,
    val version: String = "",
    val author: String = "",
    val description: String = "",
    val loaderHint: String = "",
    val absolutePath: String,
    val sizeBytes: Long,
    val lastModifiedMs: Long,
    val enabled: Boolean,
    val isShader: Boolean,
    val iconBytes: ByteArray? = null
)

data class ModrinthProject(
    val projectId: String,
    val slug: String,
    val title: String,
    val description: String,
    val author: String,
    val downloads: Long,
    val projectType: String,
    val iconUrl: String? = null,
    val categories: List<String> = emptyList(),
    val websiteUrl: String? = null
)

data class ModrinthDownloadFile(
    val versionId: String,
    val versionNumber: String,
    val fileName: String,
    val downloadUrl: String,
    val sizeBytes: Long,
    val sha1: String? = null,
    val sha512: String? = null,
    val gameVersions: List<String> = emptyList(),
    val loaders: List<String> = emptyList()
)

enum class BedrockPackageType(val label: String, val targetFolderName: String, val devFolderName: String) {
    BEHAVIOR_PACK("Behavior Pack", "behavior_packs", "development_behavior_packs"),
    RESOURCE_PACK("Resource Pack", "resource_packs", "development_resource_packs"),
    SHADER_PACK("Shader Pack", "resource_packs", "development_resource_packs"),
    ADDON_BUNDLE("Add-on Bundle", "behavior_packs", "development_behavior_packs"),
    WORLD("World", "minecraftWorlds", "minecraftWorlds"),
    WORLD_TEMPLATE("World Template", "world_templates", "world_templates"),
    UNKNOWN("Archive", "resource_packs", "development_resource_packs")
}

enum class BedrockBrowserCategory(val label: String, val url: String) {
    ADDONS("Add-ons", "https://www.curseforge.com/minecraft-bedrock/addons"),
    SCRIPTS("Mods / Scripts", "https://www.curseforge.com/minecraft-bedrock/scripts"),
    SHADERS("Shaders / Packs", "https://www.curseforge.com/minecraft-bedrock/texture-packs"),
    WORLDS("Worlds", "https://www.curseforge.com/minecraft-bedrock/maps")
}

data class BedrockStorageItem(
    val id: String,
    val fileName: String,
    val displayName: String,
    val description: String = "",
    val absolutePath: String,
    val type: BedrockPackageType,
    val sizeBytes: Long,
    val lastModifiedMs: Long,
    val iconBytes: ByteArray? = null,
    val lastExportStatus: String? = null
)

data class BedrockWorldItem(
    val id: String,
    val folderName: String,
    val worldName: String,
    val absolutePath: String,
    val sizeBytes: Long,
    val lastModifiedMs: Long,
    val sourceLabel: String,
    val iconBytes: ByteArray? = null,
    val lastExportStatus: String? = null
)

data class BedrockExportResult(
    val success: Boolean,
    val summary: String,
    val installedFolders: List<String> = emptyList(),
    val exportedFilePath: String? = null
)

enum class AccountType(val id: String, val label: String, val userType: String) {
    OFFLINE("OFFLINE", "Offline", "legacy"),
    ONLINE("ONLINE", "Online (MSA)", "msa");

    companion object {
        fun fromId(raw: String?): AccountType =
            entries.firstOrNull { it.id.equals(raw, ignoreCase = true) || it.name.equals(raw, ignoreCase = true) }
                ?: OFFLINE
    }
}

enum class SkinModel(val id: String, val label: String) {
    CLASSIC("classic", "Classic (Steve)"),
    SLIM("slim", "Slim (Alex)");

    companion object {
        fun fromId(raw: String?): SkinModel =
            entries.firstOrNull { it.id.equals(raw, ignoreCase = true) || it.name.equals(raw, ignoreCase = true) }
                ?: CLASSIC
    }
}

data class AvatarPreset(
    val id: String,
    val name: String,
    val isMob: Boolean = false
)

data class LauncherAccount(
    val id: String,
    val username: String,
    val uuid: String,
    val type: AccountType,
    val accessToken: String = "",
    val avatarPresetId: String = "avatar_steve",
    val customAvatarPath: String? = null,
    val skinPresetId: String = "preset_steve",
    val skinModel: SkinModel = SkinModel.CLASSIC,
    val customSkinPath: String? = null,
    val capePresetId: String = "cape_crimson",
    val customCapePath: String? = null,
    val isActiveSession: Boolean = true,
    val needsReauth: Boolean = false,
    val lastUsedMs: Long = 0L
) {
    val isOffline: Boolean get() = type == AccountType.OFFLINE
    val hasValidOnlineToken: Boolean
        get() = type == AccountType.ONLINE && !needsReauth && accessToken.isNotBlank()

    override fun toString(): String =
        "LauncherAccount(id=$id, username=$username, type=$type, " +
            "hasToken=${accessToken.isNotBlank()}, needsReauth=$needsReauth, " +
            "skinModel=$skinModel, capePresetId=$capePresetId)"
}

data class StagedCosmetics(
    val stagedSkinPath: String? = null,
    val stagedCapePath: String? = null,
    val profileJsonPath: String? = null
)

data class JavaInstallation(
    val id: String,
    val name: String,
    val version: String,
    val modLoader: ModLoader,
    val isCustom: Boolean = false,
    val iconId: String = "block_grass"
)

data class BedrockInstallation(
    val id: String,
    val name: String,
    val version: String,
    val channel: String,
    val isCustom: Boolean = false,
    val iconId: String = "item_bedrock"
)

data class JavaAdvancedConfig(
    val maxRamMib: Int = 2048,
    val minRamMib: Int = 512,
    val jvmArgs: String = "-XX:+UnlockExperimentalVMOptions -XX:+UseG1GC -XX:G1NewSizePercent=20 -XX:MaxGCPauseMillis=50",
    val javaExecPath: String = "Auto-detect (Dynamic)",
    val gameDirPath: String = "",
    val gcAlgorithm: GcAlgorithm = GcAlgorithm.G1GC,
    val resolution: String = "1280x720",
    val modLoader: ModLoader = ModLoader.VANILLA,
    val offlineMode: Boolean = false,
    val playerName: String = "",
    val rendererName: String = "GL4ES",
    val jreMirrorBaseUrl: String = "",
    val micPermissionEnabled: Boolean = false,
    val resolutionScalePercent: Int = 100,
    val showConsoleOnLaunch: Boolean = false,
    val verboseLogging: Boolean = false,
    val keepScreenOn: Boolean = true,
    val fullscreenMode: Boolean = true,
    val verifyFilesOnLaunch: Boolean = true,
    val customEnvVars: String = "",
    val glDriverHint: String = "Auto",
    val isolateGameDirPerInstance: Boolean = false,
    val ignoreNotchCutout: Boolean = true,
    val screenOrientation: String = "sensorLandscape"
)

data class BedrockAdvancedConfig(
    val maxRamMib: Int = 2048,
    val renderDistanceChunks: Int = 16,
    val targetFps: Int = 60,
    val renderEngine: RenderEngine = RenderEngine.RENDER_DRAGON,
    val rayTracing: Boolean = false,
    val upscalingMode: UpscalingMode = UpscalingMode.OFF,
    val vsyncEnabled: Boolean = true,
    val multiplayerPort: String = "19132",
    val proxyServer: String = "",
    val autoUpdateBackups: Boolean = true,
    val resolution: String = "1080p",
    val addonsEnabled: Boolean = true,
    val offlineMode: Boolean = false
)

data class SkinPreset(
    val id: String,
    val name: String,
    val tag: String,
    val skinTone: Color,
    val shirtColor: Color,
    val pantsColor: Color,
    val hairColor: Color,
    val accentColor: Color,
    val model: SkinModel = SkinModel.CLASSIC
)

data class CapePreset(
    val id: String,
    val name: String,
    val primaryColor: Color,
    val accentColor: Color,
    val isNone: Boolean = false
)

object LauncherCatalog {
    val defaultJavaInstallations = listOf(
        JavaInstallation("java_1_19", "Minecraft 1.19", "1.19", ModLoader.VANILLA)
    )

    /** No hard-coded placeholder Bedrock installs; dynamically detected from device only. */
    val defaultBedrockInstallations: List<BedrockInstallation> = emptyList()

    fun detectInstalledBedrockInstallations(info: BedrockInfo): List<BedrockInstallation> = buildList {
        if (info.releaseInstalled) {
            add(
                BedrockInstallation(
                    id = "br_detected_release",
                    name = "Minecraft Bedrock",
                    version = info.releaseVersion ?: "Installed",
                    channel = "Release",
                    isCustom = false
                )
            )
        }
        if (info.betaInstalled) {
            add(
                BedrockInstallation(
                    id = "br_detected_beta",
                    name = "Minecraft Beta / Preview",
                    version = info.betaVersion ?: "Installed",
                    channel = "Preview",
                    isCustom = false
                )
            )
        }
    }

    val resolutions = listOf("720p", "1080p", "1280x720", "1920x1080", "Native")
    val glDriverHints = listOf("Auto", "Turnip/Zink", "System GLES", "ANGLE/Vulkan")
    val screenOrientations = listOf("sensorLandscape", "landscape", "portrait")

    val skinPresets = listOf(
        SkinPreset(
            id = "preset_steve",
            name = "Steve",
            tag = "Classic",
            skinTone = Color(0xFFC08660),
            shirtColor = Color(0xFF0A8F99),
            pantsColor = Color(0xFF28358C),
            hairColor = Color(0xFF3E2618),
            accentColor = Color(0xFF27E87A),
            model = SkinModel.CLASSIC
        ),
        SkinPreset(
            id = "preset_alex",
            name = "Alex",
            tag = "Slim",
            skinTone = Color(0xFFD6A077),
            shirtColor = Color(0xFF4F8E3A),
            pantsColor = Color(0xFF4A4236),
            hairColor = Color(0xFFC06024),
            accentColor = Color(0xFF8C6239),
            model = SkinModel.SLIM
        ),
        SkinPreset(
            id = "preset_emerald",
            name = "Elder Adventurer",
            tag = "Elder",
            skinTone = Color(0xFFC08660),
            shirtColor = Color(0xFF0E6E52),
            pantsColor = Color(0xFF2B2880),
            hairColor = Color(0xFF3E2618),
            accentColor = Color(0xFFF0C23E),
            model = SkinModel.CLASSIC
        ),
        SkinPreset(
            id = "preset_noor",
            name = "Noor",
            tag = "Classic",
            skinTone = Color(0xFF9C6644),
            shirtColor = Color(0xFF9E3232),
            pantsColor = Color(0xFF6B654B),
            hairColor = Color(0xFF1F1915),
            accentColor = Color(0xFFD06A3E),
            model = SkinModel.CLASSIC
        ),
        SkinPreset(
            id = "preset_ari",
            name = "Ari",
            tag = "Classic",
            skinTone = Color(0xFFD09068),
            shirtColor = Color(0xFFD07A30),
            pantsColor = Color(0xFF2A4A7C),
            hairColor = Color(0xFF35241A),
            accentColor = Color(0xFFE09E44),
            model = SkinModel.CLASSIC
        ),
        SkinPreset(
            id = "preset_sunny",
            name = "Sunny",
            tag = "Classic",
            skinTone = Color(0xFFC89068),
            shirtColor = Color(0xFF347848),
            pantsColor = Color(0xFF282E3A),
            hairColor = Color(0xFF221E1B),
            accentColor = Color(0xFF56A868),
            model = SkinModel.CLASSIC
        ),
        SkinPreset(
            id = "preset_efe",
            name = "Efe",
            tag = "Classic",
            skinTone = Color(0xFFB4805E),
            shirtColor = Color(0xFF6B468A),
            pantsColor = Color(0xFF282630),
            hairColor = Color(0xFF2A201E),
            accentColor = Color(0xFFB8A2D4),
            model = SkinModel.CLASSIC
        ),
        SkinPreset(
            id = "preset_kai",
            name = "Kai",
            tag = "Classic",
            skinTone = Color(0xFFC4926B),
            shirtColor = Color(0xFFCEB036),
            pantsColor = Color(0xFF2A4E86),
            hairColor = Color(0xFF422C1D),
            accentColor = Color(0xFFE8CA4A),
            model = SkinModel.CLASSIC
        ),
        SkinPreset(
            id = "preset_makena",
            name = "Makena",
            tag = "Classic",
            skinTone = Color(0xFF9E6A4A),
            shirtColor = Color(0xFFAA4C76),
            pantsColor = Color(0xFF2A4A80),
            hairColor = Color(0xFF1F1918),
            accentColor = Color(0xFFD4769E),
            model = SkinModel.CLASSIC
        ),
        SkinPreset(
            id = "preset_zuri",
            name = "Zuri",
            tag = "Classic",
            skinTone = Color(0xFF9C6644),
            shirtColor = Color(0xFF363C44),
            pantsColor = Color(0xFF262C34),
            hairColor = Color(0xFF1C1A19),
            accentColor = Color(0xFF58606B),
            model = SkinModel.CLASSIC
        ),
        SkinPreset(
            id = "preset_cyber",
            name = "Cyber Miner",
            tag = "Neon",
            skinTone = Color(0xFFD5A57E),
            shirtColor = Color(0xFF1E3246),
            pantsColor = Color(0xFF111924),
            hairColor = Color(0xFF2B6BA8),
            accentColor = Color(0xFF3AD8FF)
        ),
        SkinPreset(
            id = "preset_nether",
            name = "Nether Explorer",
            tag = "Rare",
            skinTone = Color(0xFFC28E68),
            shirtColor = Color(0xFF4A1B24),
            pantsColor = Color(0xFF221417),
            hairColor = Color(0xFF1B1B1B),
            accentColor = Color(0xFFFF8833)
        )
    )

    val capePresets = listOf(
        CapePreset("cape_emerald", "Elder Cape", Color(0xFF0A6046), Color(0xFFF0C63E)),
        CapePreset("cape_crimson", "Migrator", Color(0xFFA02424), Color(0xFFE8B838)),
        CapePreset("cape_gold", "15th Anniv.", Color(0xFF2E6E46), Color(0xFFEAF2FA)),
        CapePreset("cape_cherry", "Cherry", Color(0xFFD987A8), Color(0xFFF7D6E4)),
        CapePreset("cape_vanilla", "Vanilla", Color(0xFF4A8E38), Color(0xFF6B584C)),
        CapePreset("cape_sapphire", "Minecon 2011", Color(0xFF9E2626), Color(0xFFE6CF4A)),
        CapePreset("cape_minecon_2012", "Minecon 2012", Color(0xFF2D5CA8), Color(0xFFE6CF4A)),
        CapePreset("cape_minecon_2013", "Minecon 2013", Color(0xFF2F8A47), Color(0xFF1A3A24)),
        CapePreset("cape_minecon_2015", "Minecon 2015", Color(0xFF1E7E78), Color(0xFF53E5CE)),
        CapePreset("cape_minecon_2016", "Minecon 2016", Color(0xFF3E345A), Color(0xFFD6A42A)),
        CapePreset("cape_none", "None", Color.Transparent, Color.Transparent, isNone = true)
    )

    val avatarPresets = listOf(
        AvatarPreset("avatar_steve", "Steve", isMob = false),
        AvatarPreset("avatar_alex", "Alex", isMob = false),
        AvatarPreset("avatar_ari", "Ari", isMob = false),
        AvatarPreset("avatar_efe", "Efe", isMob = false),
        AvatarPreset("avatar_kai", "Kai", isMob = false),
        AvatarPreset("avatar_makena", "Makena", isMob = false),
        AvatarPreset("avatar_noor", "Noor", isMob = false),
        AvatarPreset("avatar_sunny", "Sunny", isMob = false),
        AvatarPreset("avatar_zuri", "Zuri", isMob = false),
        AvatarPreset("avatar_elder_adventurer", "Elder", isMob = false),
        AvatarPreset("avatar_creeper", "Creeper", isMob = true),
        AvatarPreset("avatar_zombie", "Zombie", isMob = true),
        AvatarPreset("avatar_skeleton", "Skeleton", isMob = true),
        AvatarPreset("avatar_enderman", "Enderman", isMob = true),
        AvatarPreset("avatar_slime", "Slime", isMob = true),
        AvatarPreset("avatar_piglin", "Piglin", isMob = true),
        AvatarPreset("avatar_villager", "Villager", isMob = true),
        AvatarPreset("avatar_wither_skeleton", "Wither", isMob = true)
    )
}

data class SmartControlPrefs(
    val touchHidden: Boolean = false,
    val touchMode: Boolean = true,
    val mouseMode: MouseMode = MouseMode.AUTO,
    val autoTrimCache: Boolean = true
)

data class DeviceSpecs(
    val totalRamMib: Int = 0,
    val availableRamMib: Int = 0,
    val isLowRamDevice: Boolean = false,
    val recommendedRamMib: Int = 1536,
    val maxSafeRamMib: Int = 4096,
    val freeStorageBytes: Long = 0L,
    val androidVersionLabel: String = ""
)

data class JavaReadiness(
    val gameDirectoryPath: String = "",
    val installedVersions: List<String> = emptyList(),
    val installedRuntimes: List<String> = emptyList(),
    val folderAccessible: Boolean = false
) {
    val gameInstalled: Boolean get() = installedVersions.isNotEmpty()
    val runtimeInstalled: Boolean get() = installedRuntimes.isNotEmpty()
}

data class BedrockInfo(
    val isInstalled: Boolean = false,
    val versionName: String? = null,
    val releaseInstalled: Boolean = false,
    val releaseVersion: String? = null,
    val betaInstalled: Boolean = false,
    val betaVersion: String? = null
)

data class InitProgressState(
    val progress: Float = 0.08f,
    val statusText: String = "Starting launcher...",
    val detailText: String = "Initializing Elder Launcher",
    val completed: Boolean = false
)

data class ManagedFileItem(
    val name: String,
    val absolutePath: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val lastModifiedMs: Long
)

data class ManagerFolderState(
    val category: ManagerCategory,
    val folderPath: String = "",
    val items: List<ManagedFileItem> = emptyList(),
    val totalSizeBytes: Long = 0L,
    val isLoading: Boolean = false,
    val isBusy: Boolean = false,
    val errorMessage: String? = null
)

data class NoticeDialog(
    val title: String,
    val message: String,
    val primaryActionLabel: String = "OK",
    val secondaryActionLabel: String? = null,
    val copyablePath: String? = null,
    val onConfirmNavigate: LauncherScreen? = null
)

sealed interface LaunchActionResult {
    data object Launched : LaunchActionResult
    data class Failed(val title: String, val message: String) : LaunchActionResult
}
