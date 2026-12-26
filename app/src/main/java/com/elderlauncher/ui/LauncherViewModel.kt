package com.elderlauncher.ui

import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.util.LruCache
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.elderlauncher.core.runtime.BackgroundDownloadManager
import com.elderlauncher.core.runtime.CubiqGameLaunchActivity
import com.elderlauncher.core.runtime.FirstTimeSetupManager
import com.elderlauncher.core.runtime.SetupComponentItem
import com.elderlauncher.core.runtime.SetupTaskStatus
import com.elderlauncher.core.runtime.VersionDownloadRequest
import com.elderlauncher.data.LauncherRepository
import com.elderlauncher.data.formatBytes
import com.elderlauncher.data.storage.BedrockStorageManager
import com.elderlauncher.core.engine.CubiqEngineRuntime
import com.elderlauncher.core.engine.CubiqEngineStatus
import com.elderlauncher.utils.DirectoryOpenResult
import com.elderlauncher.utils.DirectoryOpener
import com.elderlauncher.data.storage.JavaContentManager
import com.elderlauncher.core.engine.JavaEngineRuntime
import com.elderlauncher.core.runtime.MojangAutoDownloader
import com.elderlauncher.core.runtime.MojangVersionEntry
import com.elderlauncher.core.engine.CubiqJvmCommandBuilder
import com.elderlauncher.data.model.AccountType
import com.elderlauncher.data.model.BedrockAdvancedConfig
import com.elderlauncher.data.model.BedrockInfo
import com.elderlauncher.data.model.BedrockInstallation
import com.elderlauncher.data.model.BedrockStorageItem
import com.elderlauncher.data.model.BedrockStorageTab
import com.elderlauncher.data.model.BedrockWorldItem
import com.elderlauncher.data.model.DeviceSpecs
import com.elderlauncher.data.model.InitProgressState
import com.elderlauncher.data.model.JavaAdvancedConfig
import com.elderlauncher.data.model.JavaContentItem
import com.elderlauncher.data.model.JavaContentTab
import com.elderlauncher.data.model.JavaInstallation
import com.elderlauncher.data.model.JavaReadiness
import com.elderlauncher.data.model.LaunchActionResult
import com.elderlauncher.data.model.LauncherAccount
import com.elderlauncher.data.model.LauncherCatalog
import com.elderlauncher.data.model.LauncherScreen
import com.elderlauncher.data.model.ManagedFileItem
import com.elderlauncher.data.model.ManagerCategory
import com.elderlauncher.data.model.ModLoader
import com.elderlauncher.data.model.ModrinthProject
import com.elderlauncher.data.model.NoticeDialog
import com.elderlauncher.data.model.ProfileTab
import com.elderlauncher.data.model.SkinModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

data class LauncherUiState(
    val currentScreen: LauncherScreen = LauncherScreen.Splash,
    val backStack: List<LauncherScreen> = emptyList(),
    val initState: InitProgressState = InitProgressState(),
    val deviceSpecs: DeviceSpecs = DeviceSpecs(),
    val javaReadiness: JavaReadiness = JavaReadiness(),
    val cubiqStatus: CubiqEngineStatus = CubiqEngineStatus(),
    val bedrockInfo: BedrockInfo = BedrockInfo(),
    val javaConfig: JavaAdvancedConfig = JavaAdvancedConfig(),
    val bedrockConfig: BedrockAdvancedConfig = BedrockAdvancedConfig(),
    val javaInstallations: List<JavaInstallation> = LauncherCatalog.defaultJavaInstallations,
    val activeJavaId: String = LauncherCatalog.defaultJavaInstallations.first().id,
    val bedrockInstallations: List<BedrockInstallation> = emptyList(),
    val activeBedrockId: String = "",
    val accounts: List<LauncherAccount> = emptyList(),
    val accountsLoaded: Boolean = false,
    val activeAccountId: String = "",
    val avatarBitmaps: Map<String, Bitmap> = emptyMap(),
    val showAccountDialog: Boolean = false,
    val profileTab: ProfileTab = ProfileTab.PROFILE,
    val skinItems: List<ManagedFileItem> = emptyList(),
    val capeItems: List<ManagedFileItem> = emptyList(),
    val selectedSkinPresetId: String = LauncherCatalog.skinPresets.first().id,
    val selectedSkinModel: SkinModel = SkinModel.CLASSIC,
    val customSkinPath: String? = null,
    val customSkinBitmap: Bitmap? = null,
    val selectedCapeId: String = "cape_crimson",
    val customCapePath: String? = null,
    val customCapeBitmap: Bitmap? = null,
    val availableMojangVersions: List<MojangVersionEntry> = emptyList(),
    val manualImportActive: Boolean = false,
    val manualImportStatus: String? = null,
    val manualImportExpandToken: Int = 0,
    val bedrockStorageItems: List<BedrockStorageItem> = emptyList(),
    val bedrockWorldItems: List<BedrockWorldItem> = emptyList(),
    val bedrockStorageTab: BedrockStorageTab = BedrockStorageTab.MODS,
    val bedrockStorageTargetLabel: String = "Elder Sandbox",
    val bedrockSafTreeUri: String? = null,
    val bedrockUseDevFolders: Boolean = false,
    val bedrockDownloadLabel: String? = null,
    val bedrockDownloadFraction: Float? = null,
    val bedrockBusyItemId: String? = null,
    val javaModItems: List<JavaContentItem> = emptyList(),
    val javaShaderItems: List<JavaContentItem> = emptyList(),
    val javaResourcePackItems: List<JavaContentItem> = emptyList(),
    val javaModpackItems: List<JavaContentItem> = emptyList(),
    val javaWorldItems: List<JavaContentItem> = emptyList(),
    val javaContentTab: JavaContentTab = JavaContentTab.MODS,
    val modrinthResults: List<ModrinthProject> = emptyList(),
    val modrinthLoading: Boolean = false,
    val modrinthError: String? = null,
    val setupCompleted: Boolean = true,
    val setupItems: List<SetupComponentItem> = emptyList(),
    val setupProgress: Float = 0f,
    val setupStatusLabel: String = "Ready to prepare Elder Launcher",
    val setupRunning: Boolean = false,
    val setupRepairMode: Boolean = false,
    val setupHasErrors: Boolean = false,
    val setupAllDone: Boolean = false,
    val javaDownloadLabel: String? = null,
    val javaDownloadFraction: Float? = null,
    val javaDownloadingProjectId: String? = null,
    val activeDialog: NoticeDialog? = null
) {
    val activeJava: JavaInstallation
        get() = javaInstallations.firstOrNull { it.id == activeJavaId } ?: javaInstallations.first()

    val activeBedrock: BedrockInstallation?
        get() = bedrockInstallations.firstOrNull { it.id == activeBedrockId } ?: bedrockInstallations.firstOrNull()

    val activeAccount: LauncherAccount?
        get() = accounts.firstOrNull { it.id == activeAccountId } ?: accounts.firstOrNull()

    val bedrockInstalled: Boolean get() = bedrockInfo.isInstalled
    val canNavigateBack: Boolean get() = backStack.isNotEmpty()
}

class LauncherViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = LauncherRepository(application.applicationContext)
    private val engineRuntime: JavaEngineRuntime = CubiqEngineRuntime()
    private val skinCache = object : LruCache<String, Bitmap>(MAX_CACHED_SKINS) {}

    private val _uiState = MutableStateFlow(LauncherUiState())
    val uiState: StateFlow<LauncherUiState> = _uiState.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 6)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    init {
        loadInitialData()
    }

    private fun loadInitialData() {
        viewModelScope.launch {
            _uiState.update {
                it.copy(initState = InitProgressState(0.15f, "Loading hardware specs...", "Checking device RAM & storage"))
            }
            val specs = repository.loadDeviceSpecs()

            _uiState.update {
                it.copy(initState = InitProgressState(0.35f, "Loading profiles & config...", "Restoring Java & Bedrock settings"))
            }
            val javaCfg = repository.loadJavaConfig(specs.recommendedRamMib, specs.maxSafeRamMib)
            val brCfg = repository.loadBedrockConfig(specs.recommendedRamMib, specs.maxSafeRamMib)
            val javaList = repository.loadJavaInstallations()
            val activeJava = repository.loadActiveJavaId()
            val bedrockInfo = repository.inspectBedrockApp()
            val brList = repository.loadBedrockInstallations(bedrockInfo)
            val activeBr = repository.loadActiveBedrockId()

            _uiState.update {
                it.copy(initState = InitProgressState(0.58f, "Probing Cubiq native engine...", "Loading libpojavexec & GPU capabilities"))
            }
            val cubiqStatus = engineRuntime.probeEngine(getApplication())

            _uiState.update {
                it.copy(initState = InitProgressState(0.76f, "Detecting Minecraft installs...", "Checking JRE, versions & Bedrock packages"))
            }
            val readiness = repository.inspectJavaReadiness(javaCfg.gameDirPath)

            _uiState.update {
                it.copy(initState = InitProgressState(0.92f, "Loading accounts & skins...", "Syncing character locker & clearing temp cache"))
            }
            val loadedAccounts = repository.loadAccounts()
            val storedAccountId = repository.loadActiveAccountId()
            val activeAccount = loadedAccounts.firstOrNull { it.id == storedAccountId } ?: loadedAccounts.firstOrNull()
            val syncedJavaCfg = activeAccount?.let {
                javaCfg.copy(playerName = it.username, offlineMode = it.isOffline)
            } ?: javaCfg
            val skinFiles = repository.listManagedFiles(ManagerCategory.SKINS).getOrDefault(emptyList())
            val capeFiles = repository.listManagedFiles(ManagerCategory.CAPES).getOrDefault(emptyList())
            repository.clearTempCache()

            var setupDone = repository.isSetupCompleted()
            var setupItems = FirstTimeSetupManager.buildChecklist(getApplication(), repository.minecraftRootDir())
            var setupHasErrors = false
            var setupAllDone = setupDone
            var setupLabel = if (setupDone) "Launcher files verified" else "Preparing required launcher files…"
            if (!setupDone) {
                _uiState.update {
                    it.copy(
                        initState = InitProgressState(
                            progress = 0.80f,
                            statusText = "Preparing launcher files…",
                            detailText = "Setting up directories, bundled assets & licenses"
                        )
                    )
                }
                val activeGameRoot = syncedJavaCfg.gameDirPath
                    .takeIf { it.isNotBlank() && !it.startsWith("content://") }
                    ?.let { File(it) }
                    ?: repository.minecraftRootDir()
                val setupResult = FirstTimeSetupManager.runSetup(
                    context = getApplication(),
                    repository = repository,
                    gameRoot = activeGameRoot,
                    onItemUpdate = { updated -> setupItems = updated },
                    onProgress = { frac, label ->
                        setupLabel = label
                        val splashFrac = (0.78f + frac * 0.18f).coerceIn(0.78f, 0.96f)
                        _uiState.update {
                            it.copy(
                                setupItems = setupItems,
                                setupProgress = frac,
                                setupStatusLabel = label,
                                initState = InitProgressState(
                                    progress = splashFrac,
                                    statusText = label,
                                    detailText = "One-time background setup — no action needed"
                                )
                            )
                        }
                    }
                )
                setupDone = setupResult.allSucceeded
                setupAllDone = setupResult.allSucceeded
                setupHasErrors = !setupResult.allSucceeded
                setupItems = setupResult.items
            }
            _uiState.update {
                it.copy(
                    deviceSpecs = specs,
                    javaConfig = syncedJavaCfg,
                    bedrockConfig = brCfg,
                    javaInstallations = javaList,
                    activeJavaId = if (javaList.any { p -> p.id == activeJava }) activeJava else javaList.first().id,
                    bedrockInstallations = brList,
                    activeBedrockId = if (brList.any { p -> p.id == activeBr }) activeBr else brList.firstOrNull()?.id.orEmpty(),
                    accounts = loadedAccounts,
                    accountsLoaded = true,
                    activeAccountId = activeAccount?.id.orEmpty(),
                    javaReadiness = readiness,
                    cubiqStatus = cubiqStatus,
                    bedrockInfo = bedrockInfo,
                    skinItems = skinFiles,
                    capeItems = capeFiles,
                    selectedSkinPresetId = activeAccount?.skinPresetId ?: LauncherCatalog.skinPresets.first().id,
                    selectedSkinModel = activeAccount?.skinModel ?: SkinModel.CLASSIC,
                    customSkinPath = activeAccount?.customSkinPath,
                    selectedCapeId = activeAccount?.capePresetId ?: "cape_crimson",
                    customCapePath = activeAccount?.customCapePath,
                    setupCompleted = setupDone,
                    setupItems = setupItems,
                    setupProgress = if (setupAllDone) 1f else it.setupProgress,
                    setupStatusLabel = setupLabel,
                    setupHasErrors = setupHasErrors,
                    setupAllDone = setupAllDone,
                    initState = InitProgressState(
                        progress = 1.0f,
                        statusText = if (setupHasErrors) "Setup needs attention" else "Ready!",
                        detailText = if (setupHasErrors) "Opening repair view…" else "Starting launcher...",
                        completed = true
                    )
                )
            }
            loadAllAvatarBitmaps(loadedAccounts)
            activeAccount?.customSkinPath?.let { loadSkinBitmap(it) }
            activeAccount?.customCapePath?.let { loadCapeBitmap(it) }
            // Fetch Mojang version manifest, Bedrock storage & Java mods/shaders snapshot in background
            refreshMojangVersions(syncedJavaCfg.gameDirPath)
            refreshBedrockStorage()
            refreshJavaContent(syncedJavaCfg.gameDirPath)
        }
    }

    fun refreshMojangVersions(gameDirPath: String = _uiState.value.javaConfig.gameDirPath) {
        viewModelScope.launch {
            val dir = gameDirPath.takeIf { it.isNotBlank() && !it.startsWith("content://") }
                ?.let { java.io.File(it) }
                ?: repository.minecraftRootDir()
            MojangAutoDownloader.fetchVersionManifest(dir, allowCachedFallback = true)
                .onSuccess { entries ->
                    val releases = entries.filter { it.type == "release" }.take(24)
                    _uiState.update { it.copy(availableMojangVersions = releases.ifEmpty { entries.take(24) }) }
                }
        }
    }

    fun reprobeCubiqEngine() {
        viewModelScope.launch {
            val status = engineRuntime.probeEngine(getApplication())
            val readiness = repository.inspectJavaReadiness(_uiState.value.javaConfig.gameDirPath)
            _uiState.update { it.copy(cubiqStatus = status, javaReadiness = readiness) }
            _snackbarEvents.tryEmit(
                if (status.pojavBridgeLoaded) "Cubiq engine verified (${status.primaryAbi})"
                else "Cubiq native probe unavailable"
            )
        }
    }

    fun refreshJavaReadiness() {
        viewModelScope.launch {
            val readiness = repository.inspectJavaReadiness(_uiState.value.javaConfig.gameDirPath)
            _uiState.update { it.copy(javaReadiness = readiness) }
        }
    }

    fun finishSplash() {
        if (_uiState.value.currentScreen == LauncherScreen.Splash) {
            val state = _uiState.value
            if (state.setupHasErrors) {
                _uiState.update {
                    it.copy(
                        setupRepairMode = false,
                        currentScreen = LauncherScreen.FirstTimeSetup,
                        backStack = emptyList()
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        setupCompleted = true,
                        currentScreen = LauncherScreen.Home,
                        backStack = emptyList()
                    )
                }
            }
        }
    }

    fun openSetupForRepair() {
        val checklist = FirstTimeSetupManager.buildChecklist(getApplication(), repository.minecraftRootDir())
        _uiState.update { state ->
            state.copy(
                setupRepairMode = true,
                setupItems = checklist,
                setupProgress = 0f,
                setupStatusLabel = "Ready to verify & repair launcher files",
                setupRunning = false,
                setupHasErrors = false,
                setupAllDone = false,
                backStack = state.backStack + state.currentScreen,
                currentScreen = LauncherScreen.FirstTimeSetup
            )
        }
    }

    fun runFirstTimeSetup() {
        if (_uiState.value.setupRunning) return
        _uiState.update {
            it.copy(
                setupRunning = true,
                setupHasErrors = false,
                setupAllDone = false,
                setupProgress = 0.02f,
                setupStatusLabel = "Starting setup…"
            )
        }
        viewModelScope.launch {
            val result = FirstTimeSetupManager.runSetup(
                context = getApplication(),
                repository = repository,
                gameRoot = resolveActiveJavaGameRoot(),
                onItemUpdate = { updated ->
                    _uiState.update { it.copy(setupItems = updated) }
                },
                onProgress = { frac, label ->
                    _uiState.update { it.copy(setupProgress = frac, setupStatusLabel = label) }
                }
            )
            val readiness = repository.inspectJavaReadiness(_uiState.value.javaConfig.gameDirPath)
            val cubiqStatus = engineRuntime.probeEngine(getApplication())
            val wasRepair = _uiState.value.setupRepairMode
            _uiState.update {
                it.copy(
                    setupRunning = false,
                    setupCompleted = result.allSucceeded || it.setupCompleted,
                    setupHasErrors = !result.allSucceeded,
                    setupAllDone = result.allSucceeded,
                    setupItems = result.items,
                    javaReadiness = readiness,
                    cubiqStatus = cubiqStatus
                )
            }
            if (result.allSucceeded && !wasRepair) {
                delay(650L)
                if (_uiState.value.currentScreen == LauncherScreen.FirstTimeSetup) {
                    completeSetupNavigation()
                }
            } else if (result.allSucceeded) {
                _snackbarEvents.tryEmit("Setup & repair completed!")
            }
        }
    }

    fun completeSetupNavigation() {
        if (_uiState.value.setupRepairMode && _uiState.value.backStack.isNotEmpty()) {
            navigateBack()
        } else {
            _uiState.update { it.copy(currentScreen = LauncherScreen.Home, backStack = emptyList()) }
        }
    }

    fun refreshBedrockStatus() {
        val info = repository.inspectBedrockApp()
        val detected = LauncherCatalog.detectInstalledBedrockInstallations(info)
        _uiState.update { state ->
            val customOnly = state.bedrockInstallations.filter { it.isCustom }
            val merged = detected + customOnly
            val nextActive = if (merged.any { it.id == state.activeBedrockId }) {
                state.activeBedrockId
            } else {
                merged.firstOrNull()?.id.orEmpty()
            }
            if (state.bedrockInfo == info && state.bedrockInstallations == merged && state.activeBedrockId == nextActive) {
                state
            } else {
                state.copy(
                    bedrockInfo = info,
                    bedrockInstallations = merged,
                    activeBedrockId = nextActive
                )
            }
        }
    }

    fun openAccountsScreen() {
        val current = _uiState.value
        if (current.accountsLoaded) {
            val target = if (current.accounts.isNotEmpty()) LauncherScreen.Accounts else LauncherScreen.AccountSignIn
            navigateTo(target)
            return
        }
        viewModelScope.launch {
            val loadedAccounts = repository.loadAccounts()
            val storedId = repository.loadActiveAccountId()
            val activeAccount = loadedAccounts.firstOrNull { it.id == storedId } ?: loadedAccounts.firstOrNull()
            _uiState.update { state ->
                state.copy(
                    accounts = loadedAccounts,
                    accountsLoaded = true,
                    activeAccountId = activeAccount?.id.orEmpty()
                )
            }
            loadAllAvatarBitmaps(loadedAccounts)
            val target = if (loadedAccounts.isNotEmpty()) LauncherScreen.Accounts else LauncherScreen.AccountSignIn
            navigateTo(target)
        }
    }

    fun openProfile(tab: ProfileTab = ProfileTab.PROFILE) {
        _uiState.update { it.copy(profileTab = tab, showAccountDialog = false) }
        if (_uiState.value.currentScreen != LauncherScreen.Profile) {
            navigateTo(LauncherScreen.Profile)
        } else {
            loadSkinsLibrary()
        }
    }

    fun setProfileTab(tab: ProfileTab) {
        _uiState.update { it.copy(profileTab = tab) }
    }

    fun navigateTo(screen: LauncherScreen) {
        val current = _uiState.value.currentScreen
        if (current == screen) return
        _uiState.update { it.copy(currentScreen = screen, backStack = it.backStack + current) }
        when (screen) {
            LauncherScreen.Profile -> loadSkinsLibrary()
            LauncherScreen.JavaManager, LauncherScreen.JavaAdvanced, LauncherScreen.JavaContent -> {
                refreshJavaContent()
            }
            LauncherScreen.BedrockManager, LauncherScreen.BedrockAdvanced -> {
                refreshBedrockStatus()
                refreshBedrockStorage()
            }
            LauncherScreen.BedrockBrowser, LauncherScreen.BedrockStorage -> refreshBedrockStorage()
            else -> Unit
        }
    }

    fun navigateBack(): Boolean {
        val stack = _uiState.value.backStack
        if (stack.isEmpty()) return false
        val previous = stack.last()
        _uiState.update { it.copy(currentScreen = previous, backStack = stack.dropLast(1)) }
        if (previous == LauncherScreen.Profile) loadSkinsLibrary()
        if (previous == LauncherScreen.JavaManager) refreshJavaContent()
        if (previous == LauncherScreen.BedrockManager) {
            refreshBedrockStatus()
            refreshBedrockStorage()
        }
        return true
    }

    fun openJavaAdvancedManualImport() {
        _uiState.update { state ->
            state.copy(
                currentScreen = LauncherScreen.JavaAdvanced,
                backStack = listOf(LauncherScreen.Home, LauncherScreen.JavaManager),
                manualImportExpandToken = state.manualImportExpandToken + 1
            )
        }
    }

    // --- Java Edition Profiles & Play ---
    fun selectJavaInstallation(inst: JavaInstallation) {
        _uiState.update {
            it.copy(
                activeJavaId = inst.id,
                javaConfig = it.javaConfig.copy(modLoader = inst.modLoader)
            )
        }
        viewModelScope.launch {
            repository.saveActiveJavaId(inst.id)
            repository.saveJavaConfig(_uiState.value.javaConfig)
        }
        _snackbarEvents.tryEmit("Selected ${inst.name} (${inst.version})")
    }

    fun addJavaInstallation(name: String, version: String, loader: ModLoader, iconId: String = "block_grass") {
        val cleanName = name.trim().ifBlank { "Custom ${loader.label}" }
        val cleanVer = version.trim().ifBlank { "1.21.4" }
        val newInst = JavaInstallation(
            id = "java_${UUID.randomUUID().toString().take(8)}",
            name = cleanName,
            version = cleanVer,
            modLoader = loader,
            isCustom = true,
            iconId = iconId.ifBlank { "block_grass" }
        )
        val updated = _uiState.value.javaInstallations + newInst
        _uiState.update { it.copy(javaInstallations = updated, activeJavaId = newInst.id) }
        viewModelScope.launch {
            repository.saveCustomJavaInstallations(updated)
            repository.saveActiveJavaId(newInst.id)
        }
        _snackbarEvents.tryEmit("Added profile: $cleanName")
    }

    fun editJavaInstallation(
        existing: JavaInstallation,
        name: String,
        version: String,
        loader: ModLoader,
        iconId: String = existing.iconId
    ) {
        val cleanName = name.trim().ifBlank { existing.name }
        val cleanVer = version.trim().ifBlank { existing.version }
        val cleanIcon = iconId.ifBlank { existing.iconId }
        val updated = if (existing.isCustom) {
            _uiState.value.javaInstallations.map {
                if (it.id == existing.id) {
                    it.copy(name = cleanName, version = cleanVer, modLoader = loader, iconId = cleanIcon)
                } else {
                    it
                }
            }
        } else if (cleanName == existing.name && cleanVer == existing.version && loader == existing.modLoader) {
            // Only icon changed on a built-in profile: persist override without duplicating it
            _uiState.value.javaInstallations.map {
                if (it.id == existing.id) it.copy(iconId = cleanIcon) else it
            }
        } else {
            val clone = JavaInstallation(
                id = "java_${UUID.randomUUID().toString().take(8)}",
                name = cleanName,
                version = cleanVer,
                modLoader = loader,
                isCustom = true,
                iconId = cleanIcon
            )
            _uiState.value.javaInstallations + clone
        }
        val activeId = if (updated.size == _uiState.value.javaInstallations.size) existing.id else updated.last().id
        _uiState.update {
            it.copy(
                javaInstallations = updated,
                activeJavaId = activeId,
                javaConfig = it.javaConfig.copy(modLoader = loader)
            )
        }
        viewModelScope.launch {
            if (!existing.isCustom && updated.size == _uiState.value.javaInstallations.size) {
                repository.saveInstanceIconOverride(existing.id, cleanIcon)
            } else {
                repository.saveCustomJavaInstallations(updated)
            }
            repository.saveActiveJavaId(activeId)
            repository.saveJavaConfig(_uiState.value.javaConfig)
        }
        _snackbarEvents.tryEmit(
            when {
                !existing.isCustom && updated.size == _uiState.value.javaInstallations.size -> "Updated icon for $cleanName"
                existing.isCustom -> "Updated $cleanName"
                else -> "Saved copy: $cleanName"
            }
        )
    }

    fun deleteJavaInstallation(inst: JavaInstallation) {
        if (!inst.isCustom) return
        val updated = _uiState.value.javaInstallations.filterNot { it.id == inst.id }
        val newActive = if (_uiState.value.activeJavaId == inst.id) updated.first().id else _uiState.value.activeJavaId
        _uiState.update { it.copy(javaInstallations = updated, activeJavaId = newActive) }
        viewModelScope.launch {
            repository.saveCustomJavaInstallations(updated)
            repository.saveActiveJavaId(newActive)
        }
        _snackbarEvents.tryEmit("Removed ${inst.name}")
    }

    fun playJavaEdition() {
        val state = _uiState.value
        val acct = state.accounts.firstOrNull { it.id == state.activeAccountId }
        if (acct == null) {
            _uiState.update {
                it.copy(
                    activeDialog = NoticeDialog(
                        title = "Account Required",
                        message = "Add or select an account before launching Minecraft Java.",
                        primaryActionLabel = "Add Account",
                        secondaryActionLabel = "Close",
                        onConfirmNavigate = LauncherScreen.Profile
                    )
                )
            }
            return
        }
        if (!acct.isOffline && acct.needsReauth) {
            _uiState.update {
                it.copy(
                    activeDialog = NoticeDialog(
                        title = "Sign-In Required",
                        message = "Your saved session for ${acct.username} could not be restored from secure storage. Please sign in again before launching online.",
                        primaryActionLabel = "Open Accounts",
                        secondaryActionLabel = "Close",
                        onConfirmNavigate = LauncherScreen.Accounts
                    )
                )
            }
            return
        }
        if (state.deviceSpecs.isLowRamDevice) {
            _uiState.update {
                it.copy(
                    activeDialog = NoticeDialog(
                        title = "Low RAM Mode",
                        message = "Java Edition recommends at least 3 GB RAM (${state.deviceSpecs.totalRamMib} MiB detected). Bedrock Edition works smoothly on this device.",
                        primaryActionLabel = "Open Bedrock",
                        secondaryActionLabel = "Close",
                        onConfirmNavigate = LauncherScreen.BedrockManager
                    )
                )
            }
            return
        }
        val active = state.activeJava
        val cfg = state.javaConfig
        val app = getApplication<Application>()
        viewModelScope.launch {
            val gameDir = resolveActiveJavaGameRoot()
            val staged = repository.stageCosmeticsForLaunch(acct, gameDir)
            val request = VersionDownloadRequest(
                profileName = active.name,
                version = active.version,
                loader = active.modLoader.label,
                minRam = cfg.minRamMib,
                maxRam = cfg.maxRamMib,
                gcFlag = cfg.gcAlgorithm.flag,
                jvmArgs = cfg.jvmArgs,
                resolution = cfg.resolution,
                offline = acct.isOffline,
                gameDirPath = gameDir.absolutePath,
                runtimesRootPath = repository.runtimesRootDir().absolutePath,
                runtimeName = cfg.javaExecPath,
                playerName = acct.username,
                rendererName = cfg.rendererName,
                skinPath = staged.stagedSkinPath ?: acct.customSkinPath,
                skinModel = acct.skinModel.id,
                capeId = acct.capePresetId,
                capePath = staged.stagedCapePath ?: acct.customCapePath,
                accountId = acct.id,
                accountType = acct.type.id,
                accountUuid = acct.uuid,
                accessToken = "",
                avatarPresetId = acct.avatarPresetId,
                jreMirrorBaseUrl = cfg.jreMirrorBaseUrl,
                resolutionScalePercent = cfg.resolutionScalePercent,
                micPermissionEnabled = cfg.micPermissionEnabled,
                showConsoleOnLaunch = cfg.showConsoleOnLaunch,
                verboseLogging = cfg.verboseLogging,
                keepScreenOn = cfg.keepScreenOn,
                fullscreenMode = cfg.fullscreenMode,
                verifyFilesOnLaunch = cfg.verifyFilesOnLaunch,
                customEnvVars = cfg.customEnvVars,
                glDriverHint = cfg.glDriverHint,
                isolateGameDirPerInstance = cfg.isolateGameDirPerInstance,
                ignoreNotchCutout = cfg.ignoreNotchCutout,
                screenOrientation = cfg.screenOrientation
            )

            val readyLocally = BackgroundDownloadManager.isVersionLocallyReady(
                context = app,
                gameDir = gameDir,
                runtimesRoot = repository.runtimesRootDir(),
                version = active.version,
                runtimeName = cfg.javaExecPath,
                verifyFiles = cfg.verifyFilesOnLaunch
            )
            val currentDownload = BackgroundDownloadManager.state.value
            val sameReady = currentDownload.isReady &&
                currentDownload.request?.version == active.version &&
                currentDownload.request?.gameDirPath == gameDir.absolutePath

            if (readyLocally || sameReady) {
                runCatching {
                    app.startActivity(request.toLaunchIntent(app))
                }.onFailure { err ->
                    reportUiError("Launch Failed", err.localizedMessage ?: "Unable to start Cubiq engine screen.")
                }
            } else {
                val alreadyRunningSame = currentDownload.isRunning &&
                    currentDownload.request?.version == active.version
                BackgroundDownloadManager.startOrAttachDownload(app, request)
                _snackbarEvents.tryEmit(
                    if (alreadyRunningSame) {
                        "Downloading ${active.version} in background — tap mini-bar for console."
                    } else {
                        "Downloading ${active.version} in background — keep browsing freely!"
                    }
                )
            }
        }
    }

    fun openActiveDownloadConsole() {
        val app = getApplication<Application>()
        val req = BackgroundDownloadManager.state.value.request ?: return
        runCatching {
            app.startActivity(req.toLaunchIntent(app))
        }.onFailure { err ->
            reportUiError("Launch Failed", err.localizedMessage ?: "Unable to open launch console.")
        }
    }

    fun pauseBackgroundDownload() {
        BackgroundDownloadManager.pauseDownload()
    }

    fun resumeBackgroundDownload() {
        BackgroundDownloadManager.resumeDownload(getApplication())
    }

    fun cancelOrDismissBackgroundDownload() {
        val status = BackgroundDownloadManager.state.value.status
        if (status == com.elderlauncher.core.runtime.BackgroundDownloadStatus.RUNNING ||
            status == com.elderlauncher.core.runtime.BackgroundDownloadStatus.PAUSED
        ) {
            BackgroundDownloadManager.cancelDownload()
            _snackbarEvents.tryEmit("Download cancelled")
        } else {
            BackgroundDownloadManager.dismissBanner()
        }
    }

    fun launchReadyBackgroundDownload() {
        val app = getApplication<Application>()
        val req = BackgroundDownloadManager.state.value.request ?: return
        BackgroundDownloadManager.dismissBanner()
        runCatching {
            app.startActivity(req.toLaunchIntent(app))
        }.onFailure { err ->
            reportUiError("Launch Failed", err.localizedMessage ?: "Unable to start Cubiq engine screen.")
        }
    }

    fun updateJavaConfig(transform: (JavaAdvancedConfig) -> JavaAdvancedConfig) {
        _uiState.update { state ->
            val maxSafe = state.deviceSpecs.maxSafeRamMib.coerceAtLeast(LauncherRepository.MIN_RAM_MIB * 2)
            val raw = transform(state.javaConfig)
            val clampedMax = raw.maxRamMib.coerceIn(LauncherRepository.MIN_RAM_MIB, maxSafe)
            val clampedMin = raw.minRamMib.coerceIn(LauncherRepository.MIN_RAM_MIB, clampedMax)
            state.copy(javaConfig = raw.copy(maxRamMib = clampedMax, minRamMib = clampedMin))
        }
    }

    fun saveJavaConfig(announce: Boolean = true) {
        val cfg = _uiState.value.javaConfig
        viewModelScope.launch {
            repository.saveJavaConfig(cfg)
            val readiness = repository.inspectJavaReadiness(cfg.gameDirPath)
            _uiState.update { it.copy(javaReadiness = readiness) }
            if (announce) _snackbarEvents.tryEmit("Java settings saved & applied")
        }
    }

    fun resetJavaConfig() {
        val specs = _uiState.value.deviceSpecs
        val reset = JavaAdvancedConfig(
            maxRamMib = specs.recommendedRamMib,
            minRamMib = LauncherRepository.MIN_RAM_MIB,
            gameDirPath = repository.minecraftRootDir().absolutePath
        )
        _uiState.update { it.copy(javaConfig = reset) }
        viewModelScope.launch {
            repository.saveJavaConfig(reset)
            _snackbarEvents.tryEmit("Java settings reset to default")
        }
    }

    fun importManualJre(uri: Uri) {
        if (_uiState.value.manualImportActive) return
        _uiState.update { it.copy(manualImportActive = true, manualImportStatus = "Opening JRE archive…") }
        viewModelScope.launch {
            repository.importJavaRuntimeZip(uri) { files, bytes, entry ->
                _uiState.update {
                    it.copy(manualImportStatus = "Extracted $files files (${formatBytes(bytes)}) • $entry")
                }
            }.onSuccess { name ->
                val readiness = repository.inspectJavaReadiness(_uiState.value.javaConfig.gameDirPath)
                _uiState.update {
                    it.copy(manualImportActive = false, manualImportStatus = null, javaReadiness = readiness)
                }
                _snackbarEvents.tryEmit("Imported JRE runtime: $name")
            }.onFailure { err ->
                _uiState.update { it.copy(manualImportActive = false, manualImportStatus = null) }
                reportUiError("JRE Import Failed", err.localizedMessage ?: "Invalid JRE .zip archive.")
            }
        }
    }

    fun importManualVersionFiles(uris: List<Uri>) {
        if (uris.isEmpty() || _uiState.value.manualImportActive) return
        val version = _uiState.value.activeJava.version
        val gameDir = _uiState.value.javaConfig.gameDirPath
        _uiState.update { it.copy(manualImportActive = true, manualImportStatus = "Copying ${uris.size} file(s)…") }
        viewModelScope.launch {
            repository.importJavaVersionFiles(
                version = version,
                uris = uris,
                customGameDirPath = gameDir
            ) { idx, total, fileName ->
                _uiState.update { it.copy(manualImportStatus = "Copying $idx/$total: $fileName") }
            }.onSuccess { names ->
                val readiness = repository.inspectJavaReadiness(gameDir)
                _uiState.update {
                    it.copy(manualImportActive = false, manualImportStatus = null, javaReadiness = readiness)
                }
                _snackbarEvents.tryEmit("Imported to versions/$version: ${names.joinToString()}")
            }.onFailure { err ->
                _uiState.update { it.copy(manualImportActive = false, manualImportStatus = null) }
                reportUiError("File Import Failed", err.localizedMessage ?: "Could not import version files.")
            }
        }
    }

    // --- Java Mods, Shaders & Open Directory (Cubiq / Zalith Style) ---
    private fun resolveActiveJavaGameRoot(overridePath: String? = null): File {
        val state = _uiState.value
        val raw = (overridePath ?: state.javaConfig.gameDirPath)
            .takeIf { it.isNotBlank() && !it.startsWith("content://") }
        val base = raw?.let(::File) ?: repository.minecraftRootDir()
        return if (state.javaConfig.isolateGameDirPerInstance) {
            val safeId = state.activeJava.id.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "default" }
            File(File(base, "instances"), safeId)
        } else {
            base
        }
    }

    fun openJavaContent(tab: JavaContentTab = JavaContentTab.MODS) {
        _uiState.update { it.copy(javaContentTab = tab) }
        navigateTo(LauncherScreen.JavaContent)
    }

    fun setJavaContentTab(tab: JavaContentTab) {
        _uiState.update { it.copy(javaContentTab = tab) }
    }

    fun refreshJavaContent(overrideGameDir: String? = null) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val root = resolveActiveJavaGameRoot(overrideGameDir)
            val mods = JavaContentManager.listContentItems(root, JavaContentTab.MODS)
            val shaders = JavaContentManager.listContentItems(root, JavaContentTab.SHADERS)
            val resourcePacks = JavaContentManager.listContentItems(root, JavaContentTab.RESOURCE_PACKS)
            val modpacks = JavaContentManager.listContentItems(root, JavaContentTab.MODPACKS)
            val worlds = JavaContentManager.listContentItems(root, JavaContentTab.WORLDS)
            _uiState.update {
                it.copy(
                    javaModItems = mods,
                    javaShaderItems = shaders,
                    javaResourcePackItems = resourcePacks,
                    javaModpackItems = modpacks,
                    javaWorldItems = worlds
                )
            }
        }
    }

    fun importJavaContentUris(tab: JavaContentTab, uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val root = resolveActiveJavaGameRoot()
            repository.importJavaContentUris(root, tab, uris)
                .onSuccess { imported ->
                    refreshJavaContent(root.absolutePath)
                    _snackbarEvents.tryEmit("Imported ${imported.size} file(s) to ${tab.folderName}/")
                }
                .onFailure { err ->
                    reportUiError("Import Failed", err.localizedMessage ?: "Could not import into ${tab.folderName}/.")
                }
        }
    }

    fun toggleJavaContentItem(item: JavaContentItem) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            JavaContentManager.toggleContentEnabled(File(item.absolutePath))
                .onSuccess { renamed ->
                    val enabledNow = JavaContentManager.isEnabledFileName(renamed.name)
                    refreshJavaContent()
                    _snackbarEvents.tryEmit("${item.displayName}: ${if (enabledNow) "Enabled" else "Disabled"}")
                }
                .onFailure { err ->
                    reportUiError("Toggle Failed", err.localizedMessage ?: "Could not toggle ${item.fileName}.")
                }
        }
    }

    fun deleteJavaContentItem(item: JavaContentItem) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val target = File(item.absolutePath)
            val deleted = runCatching {
                if (target.isDirectory) target.deleteRecursively() else target.delete()
            }.getOrDefault(false)
            if (deleted) {
                refreshJavaContent()
                _snackbarEvents.tryEmit("Deleted ${item.fileName}")
            } else {
                reportUiError("Delete Failed", "Could not delete ${item.fileName}.")
            }
        }
    }

    fun searchJavaCatalog(
        query: String,
        tab: JavaContentTab,
        filterByInstance: Boolean
    ) {
        searchModrinth(query, tab, filterByInstance)
    }

    fun searchModrinth(query: String, tab: JavaContentTab, filterByInstance: Boolean) {
        if (tab == JavaContentTab.WORLDS) {
            // Modrinth API does not expose classic Java worlds as a project_type
            _uiState.update { it.copy(modrinthLoading = false, modrinthResults = emptyList(), modrinthError = null) }
            return
        }
        val active = _uiState.value.activeJava
        val gameVer = if (filterByInstance) active.version else null
        val loader = if (filterByInstance && (tab == JavaContentTab.MODS || tab == JavaContentTab.MODPACKS)) {
            active.modLoader.label
        } else null
        _uiState.update { it.copy(modrinthLoading = true, modrinthError = null) }
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            JavaContentManager.searchModrinth(query, tab, gameVer, loader)
                .onSuccess { hits ->
                    _uiState.update { it.copy(modrinthLoading = false, modrinthResults = hits, modrinthError = null) }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            modrinthLoading = false,
                            modrinthError = err.localizedMessage ?: "Check your internet connection and retry."
                        )
                    }
                }
        }
    }

    fun exportLatestCrashLog() {
        val app = getApplication<Application>()
        val state = _uiState.value
        viewModelScope.launch {
            val gameDir = resolveActiveJavaGameRoot()
            val cubiq = state.cubiqStatus
            val summary = if (cubiq.pojavBridgeLoaded) "LOADED (${cubiq.primaryAbi})" else "Unavailable"
            val report = repository.buildSanitizedCrashLogReport(
                gameDir = gameDir,
                config = state.javaConfig,
                activeVersion = state.activeJava.version,
                cubiqSummary = summary
            )
            val shared = runCatching {
                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, "Elder Launcher Diagnostics (${state.activeJava.version})")
                    putExtra(Intent.EXTRA_TEXT, report)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                val chooser = Intent.createChooser(sendIntent, "Export Crash / Launch Log").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                app.startActivity(chooser)
            }.isSuccess
            if (!shared) {
                val cb = app.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                cb?.setPrimaryClip(android.content.ClipData.newPlainText("Elder Launcher Log", report))
                _snackbarEvents.tryEmit("Diagnostics copied to clipboard.")
            }
        }
    }

    fun downloadModrinthProject(project: ModrinthProject, tab: JavaContentTab, filterByInstance: Boolean) {
        if (_uiState.value.javaDownloadingProjectId != null) {
            _snackbarEvents.tryEmit("Another download is already running…")
            return
        }
        val active = _uiState.value.activeJava
        val gameVer = if (filterByInstance) active.version else null
        val loader = if (filterByInstance && (tab == JavaContentTab.MODS || tab == JavaContentTab.MODPACKS)) {
            active.modLoader.label
        } else null
        _uiState.update {
            it.copy(
                javaDownloadingProjectId = project.projectId,
                javaDownloadLabel = "Resolving ${project.title}…",
                javaDownloadFraction = -1f
            )
        }
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val root = resolveActiveJavaGameRoot()
            val targetDir = JavaContentManager.contentDirFor(root, tab)
            val resolved = JavaContentManager.resolveModrinthDownload(project.projectId, tab, gameVer, loader)
            val downloadFile = resolved.getOrElse { err ->
                _uiState.update { it.copy(javaDownloadingProjectId = null, javaDownloadLabel = null, javaDownloadFraction = null) }
                reportUiError(
                    "Download Unavailable",
                    err.localizedMessage ?: "No compatible file found on Modrinth."
                )
                return@launch
            }
            _uiState.update {
                it.copy(javaDownloadLabel = "Downloading ${downloadFile.fileName}…", javaDownloadFraction = 0f)
            }
            val result = JavaContentManager.downloadContentToFolder(downloadFile, targetDir) { done, total ->
                val frac = if (total > 0L) (done.toFloat() / total.toFloat()).coerceIn(0f, 1f) else -1f
                _uiState.update {
                    it.copy(
                        javaDownloadLabel = "Downloading ${downloadFile.fileName} (${formatBytes(done)})",
                        javaDownloadFraction = frac
                    )
                }
            }
            _uiState.update { it.copy(javaDownloadingProjectId = null, javaDownloadLabel = null, javaDownloadFraction = null) }
            result.onSuccess { saved ->
                refreshJavaContent(root.absolutePath)
                _snackbarEvents.tryEmit("Installed to ${tab.folderName}/: ${saved.name}")
            }.onFailure { err ->
                reportUiError("Download Failed", err.localizedMessage ?: "Failed to download ${project.title}.")
            }
        }
    }

    fun openJavaInstanceDirectory() {
        val root = resolveActiveJavaGameRoot()
        val versionDir = JavaContentManager.instanceVersionDirFor(root, _uiState.value.activeJava.version)
        val target = if (versionDir.isDirectory) versionDir else root
        openDirectoryWithFallback("Java Instance Directory", target)
    }

    fun openJavaGameRootDirectory() {
        openDirectoryWithFallback("Java Game Root", resolveActiveJavaGameRoot())
    }

    fun openJavaContentFolder(tab: JavaContentTab) {
        val dir = JavaContentManager.contentDirFor(resolveActiveJavaGameRoot(), tab)
        openDirectoryWithFallback("${tab.folderName}/ Directory", dir)
    }

    private fun openDirectoryWithFallback(title: String, directory: File) {
        val app = getApplication<Application>()
        when (val result = DirectoryOpener.openDirectory(app, directory)) {
            is DirectoryOpenResult.Opened -> {
                _snackbarEvents.tryEmit("Opened ${directory.name}/")
            }
            is DirectoryOpenResult.FallbackNeeded -> {
                _uiState.update {
                    it.copy(
                        activeDialog = NoticeDialog(
                            title = title,
                            message = result.reason,
                            primaryActionLabel = "Copy Path",
                            secondaryActionLabel = "Close",
                            copyablePath = result.path
                        )
                    )
                }
            }
        }
    }

    fun notifyPathCopied() {
        _snackbarEvents.tryEmit("Path copied to clipboard")
    }

    // --- Bedrock Edition Profiles & Play ---
    fun selectBedrockInstallation(inst: BedrockInstallation) {
        _uiState.update { it.copy(activeBedrockId = inst.id) }
        viewModelScope.launch { repository.saveActiveBedrockId(inst.id) }
        _snackbarEvents.tryEmit("Selected ${inst.name} (${inst.version})")
    }

    fun addBedrockInstallation(name: String, version: String, channel: String, iconId: String = "item_bedrock") {
        val cleanName = name.trim().ifBlank { "Custom Bedrock" }
        val cleanVer = version.trim().ifBlank { "1.21.51" }
        val newInst = BedrockInstallation(
            id = "br_${UUID.randomUUID().toString().take(8)}",
            name = cleanName,
            version = cleanVer,
            channel = channel.trim().ifBlank { "Custom" },
            isCustom = true,
            iconId = iconId.ifBlank { "item_bedrock" }
        )
        val updated = _uiState.value.bedrockInstallations + newInst
        _uiState.update { it.copy(bedrockInstallations = updated, activeBedrockId = newInst.id) }
        viewModelScope.launch {
            repository.saveCustomBedrockInstallations(updated)
            repository.saveActiveBedrockId(newInst.id)
        }
        _snackbarEvents.tryEmit("Added Bedrock profile: $cleanName")
    }

    fun updateBedrockInstallationIcon(inst: BedrockInstallation, iconId: String) {
        val cleanIcon = iconId.ifBlank { "item_bedrock" }
        val updated = _uiState.value.bedrockInstallations.map {
            if (it.id == inst.id) it.copy(iconId = cleanIcon) else it
        }
        _uiState.update { it.copy(bedrockInstallations = updated) }
        viewModelScope.launch {
            if (inst.isCustom) {
                repository.saveCustomBedrockInstallations(updated)
            } else {
                repository.saveInstanceIconOverride(inst.id, cleanIcon)
            }
        }
        _snackbarEvents.tryEmit("Updated icon for ${inst.name}")
    }

    fun deleteBedrockInstallation(inst: BedrockInstallation) {
        if (!inst.isCustom) return
        val updated = _uiState.value.bedrockInstallations.filterNot { it.id == inst.id }
        val newActive = if (_uiState.value.activeBedrockId == inst.id) updated.firstOrNull()?.id.orEmpty() else _uiState.value.activeBedrockId
        _uiState.update { it.copy(bedrockInstallations = updated, activeBedrockId = newActive) }
        viewModelScope.launch {
            repository.saveCustomBedrockInstallations(updated)
            repository.saveActiveBedrockId(newActive)
        }
        _snackbarEvents.tryEmit("Removed ${inst.name}")
    }

    fun launchOrInstallBedrock() {
        refreshBedrockStatus()
        val info = _uiState.value.bedrockInfo
        val activeChannel = _uiState.value.activeBedrock?.channel?.lowercase().orEmpty()
        val preferBeta = activeChannel.contains("beta") || activeChannel.contains("preview")
        val result = if (info.isInstalled) {
            repository.launchMinecraftBedrock(preferBeta = preferBeta)
        } else {
            repository.openMinecraftPlayListing()
        }
        if (result is LaunchActionResult.Failed) {
            _uiState.update { it.copy(activeDialog = NoticeDialog(title = result.title, message = result.message)) }
        }
    }

    fun updateBedrockConfig(transform: (BedrockAdvancedConfig) -> BedrockAdvancedConfig) {
        _uiState.update { state ->
            val maxSafe = state.deviceSpecs.maxSafeRamMib.coerceAtLeast(LauncherRepository.MIN_RAM_MIB * 2)
            val raw = transform(state.bedrockConfig)
            state.copy(
                bedrockConfig = raw.copy(
                    maxRamMib = raw.maxRamMib.coerceIn(LauncherRepository.MIN_RAM_MIB, maxSafe),
                    renderDistanceChunks = raw.renderDistanceChunks.coerceIn(4, 32)
                )
            )
        }
    }

    fun saveBedrockConfig(announce: Boolean = true) {
        val cfg = _uiState.value.bedrockConfig
        viewModelScope.launch {
            repository.saveBedrockConfig(cfg)
            if (announce) _snackbarEvents.tryEmit("Bedrock launcher preferences saved")
        }
    }

    fun resetBedrockConfig() {
        val reset = BedrockAdvancedConfig(maxRamMib = _uiState.value.deviceSpecs.recommendedRamMib)
        _uiState.update { it.copy(bedrockConfig = reset) }
        viewModelScope.launch {
            repository.saveBedrockConfig(reset)
            _snackbarEvents.tryEmit("Bedrock settings reset to default")
        }
    }

    // --- Bedrock Mods, Add-ons, Shaders Browser & Storage Manager ---
    fun openBedrockStorage(tab: BedrockStorageTab = BedrockStorageTab.MODS) {
        _uiState.update { it.copy(bedrockStorageTab = tab) }
        navigateTo(LauncherScreen.BedrockStorage)
    }

    fun refreshBedrockStorage() {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val app = getApplication<Application>()
            val savedSaf = repository.loadBedrockSafTreeUri()
            val useDev = repository.loadBedrockUseDevFolders()
            val modsDir = BedrockStorageManager.modsStagingDir(app.filesDir)
            val prevStatusMap = _uiState.value.bedrockStorageItems.associate { it.id to it.lastExportStatus }
            val prevWorldMap = _uiState.value.bedrockWorldItems.associate { it.id to it.lastExportStatus }
            val items = BedrockStorageManager.listDownloadedPackages(modsDir).map { item ->
                item.copy(lastExportStatus = prevStatusMap[item.id])
            }
            val candidateRoots = buildBedrockSearchRoots(app, savedSaf)
            val worlds = BedrockStorageManager.scanBedrockWorlds(candidateRoots).map { w ->
                w.copy(lastExportStatus = prevWorldMap[w.id])
            }
            val activeLabel = resolveBedrockTargetLabel(app, savedSaf)
            _uiState.update {
                it.copy(
                    bedrockStorageItems = items,
                    bedrockWorldItems = worlds,
                    bedrockSafTreeUri = savedSaf,
                    bedrockUseDevFolders = useDev,
                    bedrockStorageTargetLabel = activeLabel
                )
            }
        }
    }

    private fun buildBedrockSearchRoots(app: Application, savedSaf: String?): List<Pair<String, File>> {
        val list = mutableListOf<Pair<String, File>>()
        savedSaf?.let { raw ->
            safTreeToFilePath(raw)?.let { path ->
                list.add("SAF Folder" to File(path))
            }
        }
        list.addAll(BedrockStorageManager.candidateComMojangDirs(app))
        return list
    }

    private fun resolveBedrockTargetLabel(app: Application, savedSaf: String?): String {
        if (!savedSaf.isNullOrBlank()) {
            safTreeToFilePath(savedSaf)?.let { path ->
                val f = File(path)
                if (runCatching { f.isDirectory && f.canWrite() }.getOrDefault(false)) return "SAF Folder"
            }
            return "SAF Selected"
        }
        val direct = BedrockStorageManager.candidateComMojangDirs(app)
            .firstOrNull { (label, dir) ->
                label != "Elder Sandbox" && runCatching { dir.isDirectory && dir.canWrite() }.getOrDefault(false)
            }
        return direct?.first ?: "Elder Sandbox"
    }

    private fun resolveWritableBedrockRoot(app: Application, savedSaf: String?): Pair<String, File> {
        savedSaf?.let { raw ->
            safTreeToFilePath(raw)?.let { path ->
                val f = File(path)
                if (runCatching { f.isDirectory && f.canWrite() }.getOrDefault(false)) {
                    return "SAF Folder" to f
                }
            }
        }
        val direct = BedrockStorageManager.candidateComMojangDirs(app)
            .firstOrNull { (label, dir) ->
                label != "Elder Sandbox" && runCatching { (dir.isDirectory || dir.mkdirs()) && dir.canWrite() }.getOrDefault(false)
            }
        if (direct != null) return direct
        return "Elder Sandbox" to BedrockStorageManager.sandboxComMojangDir(app.filesDir)
    }

    private fun safTreeToFilePath(rawUri: String): String? {
        return runCatching {
            val uri = Uri.parse(rawUri)
            val docId = android.provider.DocumentsContract.getTreeDocumentId(uri)
            when {
                docId.startsWith("primary:") -> "/storage/emulated/0/" + docId.removePrefix("primary:")
                else -> null
            }
        }.getOrNull()
    }

    fun persistBedrockSafTree(treeUri: Uri) {
        viewModelScope.launch {
            val app = getApplication<Application>()
            runCatching {
                val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                app.contentResolver.takePersistableUriPermission(treeUri, flags)
            }
            repository.saveBedrockSafTreeUri(treeUri.toString())
            refreshBedrockStorage()
            _snackbarEvents.tryEmit("Bedrock storage folder linked")
        }
    }

    fun toggleBedrockDevFolders(enabled: Boolean) {
        _uiState.update { it.copy(bedrockUseDevFolders = enabled) }
        viewModelScope.launch { repository.saveBedrockUseDevFolders(enabled) }
    }

    fun interceptBedrockDownload(
        url: String,
        contentDisposition: String?,
        cookie: String?,
        userAgent: String?
    ) {
        if (_uiState.value.bedrockDownloadLabel != null) {
            _snackbarEvents.tryEmit("A download is already in progress…")
            return
        }
        val previewName = BedrockStorageManager.resolveDownloadFileName(url, contentDisposition)
        _uiState.update { it.copy(bedrockDownloadLabel = "Downloading $previewName…", bedrockDownloadFraction = -1f) }
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val app = getApplication<Application>()
            val modsDir = BedrockStorageManager.modsStagingDir(app.filesDir)
            val result = BedrockStorageManager.downloadUrlToStorage(
                url = url,
                modsDir = modsDir,
                contentDisposition = contentDisposition,
                cookie = cookie,
                userAgent = userAgent
            ) { done, total ->
                val frac = if (total > 0L) (done.toFloat() / total.toFloat()).coerceIn(0f, 1f) else -1f
                _uiState.update {
                    it.copy(
                        bedrockDownloadLabel = "Downloading $previewName (${formatBytes(done)})",
                        bedrockDownloadFraction = frac
                    )
                }
            }
            _uiState.update { it.copy(bedrockDownloadLabel = null, bedrockDownloadFraction = null) }
            result.onSuccess { savedFile ->
                refreshBedrockStorage()
                _snackbarEvents.tryEmit("Saved to Storage → Mods: ${savedFile.name}")
            }.onFailure { err ->
                reportUiError(
                    "Download Failed",
                    err.localizedMessage ?: "Could not download file from CurseForge. Try opening externally or importing manually."
                )
            }
        }
    }

    fun importBedrockPackageUri(uri: Uri) {
        viewModelScope.launch {
            repository.importBedrockPackageUri(uri)
                .onSuccess { saved ->
                    refreshBedrockStorage()
                    _snackbarEvents.tryEmit("Imported into Storage: ${saved.name}")
                }
                .onFailure { err ->
                    reportUiError("Import Failed", err.localizedMessage ?: "Could not import Bedrock package.")
                }
        }
    }

    fun exportBedrockPackageToGame(item: BedrockStorageItem) {
        if (_uiState.value.bedrockBusyItemId != null) return
        _uiState.update { it.copy(bedrockBusyItemId = item.id) }
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val app = getApplication<Application>()
            val useDev = _uiState.value.bedrockUseDevFolders
            val (targetLabel, targetRoot) = resolveWritableBedrockRoot(app, _uiState.value.bedrockSafTreeUri)
            val result = BedrockStorageManager.exportPackageToGame(
                packageFile = File(item.absolutePath),
                comMojangDir = targetRoot,
                useDevFolders = useDev
            )
            val statusMsg = if (result.success) {
                val hint = if (targetLabel == "Elder Sandbox") " (sandbox — tap Open MC to import into Bedrock)" else ""
                "${result.summary}$hint"
            } else {
                result.summary
            }
            _uiState.update { state ->
                state.copy(
                    bedrockBusyItemId = null,
                    bedrockStorageItems = state.bedrockStorageItems.map { row ->
                        if (row.id == item.id) row.copy(lastExportStatus = statusMsg) else row
                    }
                )
            }
            if (result.success) {
                refreshBedrockStorage()
                _snackbarEvents.tryEmit("Exported ${item.displayName} → $targetLabel")
            } else {
                reportUiError("Export Failed", statusMsg)
            }
        }
    }

    fun openBedrockPackageInMinecraft(item: BedrockStorageItem) {
        val app = getApplication<Application>()
        BedrockStorageManager.openPackageWithMinecraft(app, File(item.absolutePath))
            .onFailure { err ->
                reportUiError(
                    "Open in Minecraft Failed",
                    err.localizedMessage ?: "Install Minecraft Bedrock or pick a Bedrock folder in Storage."
                )
            }
    }

    fun deleteBedrockPackage(item: BedrockStorageItem) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val deleted = runCatching { File(item.absolutePath).delete() }.getOrDefault(false)
            if (deleted) {
                refreshBedrockStorage()
                _snackbarEvents.tryEmit("Deleted ${item.fileName}")
            } else {
                reportUiError("Delete Failed", "Could not delete ${item.fileName}.")
            }
        }
    }

    fun exportBedrockWorldToDownloads(world: BedrockWorldItem) {
        if (_uiState.value.bedrockBusyItemId != null) return
        _uiState.update { it.copy(bedrockBusyItemId = world.id) }
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val app = getApplication<Application>()
            val result = BedrockStorageManager.exportWorldToPublicDownloads(app, File(world.absolutePath), world.worldName)
            _uiState.update { state ->
                state.copy(
                    bedrockBusyItemId = null,
                    bedrockWorldItems = state.bedrockWorldItems.map { row ->
                        if (row.id == world.id) row.copy(lastExportStatus = result.summary) else row
                    }
                )
            }
            if (result.success) _snackbarEvents.tryEmit(result.summary)
            else reportUiError("World Export Failed", result.summary)
        }
    }

    fun exportBedrockWorldToSafUri(world: BedrockWorldItem, destUri: Uri) {
        if (_uiState.value.bedrockBusyItemId != null) return
        _uiState.update { it.copy(bedrockBusyItemId = world.id) }
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val app = getApplication<Application>()
            val result = BedrockStorageManager.exportWorldToSafUri(app, File(world.absolutePath), destUri)
            _uiState.update { state ->
                state.copy(
                    bedrockBusyItemId = null,
                    bedrockWorldItems = state.bedrockWorldItems.map { row ->
                        if (row.id == world.id) row.copy(lastExportStatus = result.summary) else row
                    }
                )
            }
            if (result.success) _snackbarEvents.tryEmit(result.summary)
            else reportUiError("World Export Failed", result.summary)
        }
    }

    // --- Accounts (Offline + Online MSA) ---
    fun openAccountDialog() {
        _uiState.update { it.copy(showAccountDialog = true) }
    }

    fun closeAccountDialog() {
        _uiState.update { it.copy(showAccountDialog = false) }
    }

    fun selectAccount(account: LauncherAccount) {
        if (_uiState.value.accounts.none { it.id == account.id }) return
        val now = System.currentTimeMillis()
        val updatedList = _uiState.value.accounts.map {
            if (it.id == account.id) it.copy(lastUsedMs = now) else it
        }
        val chosen = updatedList.first { it.id == account.id }
        _uiState.update { state ->
            state.copy(
                accounts = updatedList,
                activeAccountId = chosen.id,
                javaConfig = state.javaConfig.copy(
                    playerName = chosen.username,
                    offlineMode = chosen.isOffline
                ),
                selectedSkinPresetId = chosen.skinPresetId,
                selectedSkinModel = chosen.skinModel,
                customSkinPath = chosen.customSkinPath,
                customSkinBitmap = chosen.customSkinPath?.let { skinCache.get(it) },
                selectedCapeId = chosen.capePresetId,
                customCapePath = chosen.customCapePath,
                customCapeBitmap = chosen.customCapePath?.let { skinCache.get(it) }
            )
        }
        chosen.customSkinPath?.let { loadSkinBitmap(it) }
        chosen.customCapePath?.let { loadCapeBitmap(it) }
        viewModelScope.launch {
            repository.saveAccounts(updatedList)
            repository.saveActiveAccountId(chosen.id)
            repository.saveJavaConfig(_uiState.value.javaConfig)
            repository.stageCosmeticsForLaunch(chosen)
        }
        _snackbarEvents.tryEmit("Switched to ${chosen.username} (${chosen.type.label})")
    }

    fun saveOfflineAccount(
        existingId: String?,
        username: String,
        avatarPresetId: String,
        customAvatarPath: String?
    ) {
        val cleanName = username.trim().ifBlank { "Player" }
        val newUuid = CubiqJvmCommandBuilder.offlineUuidFor(cleanName)
        upsertAccount(
            existingId = existingId,
            newOrUpdated = { existing ->
                val base = existing ?: LauncherAccount(
                    id = "acct_${UUID.randomUUID().toString().take(8)}",
                    username = cleanName,
                    uuid = newUuid,
                    type = AccountType.OFFLINE
                )
                base.copy(
                    username = cleanName,
                    uuid = newUuid,
                    type = AccountType.OFFLINE,
                    accessToken = "",
                    needsReauth = false,
                    avatarPresetId = avatarPresetId,
                    customAvatarPath = customAvatarPath,
                    lastUsedMs = System.currentTimeMillis()
                )
            }
        )
    }

    fun saveOnlineAccount(
        existingId: String?,
        username: String,
        uuid: String,
        accessToken: String,
        avatarPresetId: String,
        customAvatarPath: String?
    ) {
        val cleanName = username.trim().ifBlank { "Player" }
        val resolvedUuid = uuid.trim().ifBlank { CubiqJvmCommandBuilder.offlineUuidFor(cleanName) }
        upsertAccount(
            existingId = existingId,
            newOrUpdated = { existing ->
                val base = existing ?: LauncherAccount(
                    id = "acct_${UUID.randomUUID().toString().take(8)}",
                    username = cleanName,
                    uuid = resolvedUuid,
                    type = AccountType.ONLINE
                )
                base.copy(
                    username = cleanName,
                    uuid = resolvedUuid,
                    type = AccountType.ONLINE,
                    accessToken = accessToken.trim(),
                    needsReauth = false,
                    avatarPresetId = avatarPresetId,
                    customAvatarPath = customAvatarPath,
                    isActiveSession = accessToken.isNotBlank(),
                    lastUsedMs = System.currentTimeMillis()
                )
            }
        )
    }

    fun saveEditedAccount(
        accountId: String,
        username: String,
        avatarPresetId: String,
        customAvatarPath: String?,
        skinPresetId: String,
        skinModel: SkinModel,
        capePresetId: String
    ) {
        val cleanName = username.trim().ifBlank { "Player" }
        upsertAccount(
            existingId = accountId,
            newOrUpdated = { existing ->
                val base = existing ?: LauncherAccount(
                    id = accountId,
                    username = cleanName,
                    uuid = CubiqJvmCommandBuilder.offlineUuidFor(cleanName),
                    type = AccountType.OFFLINE
                )
                val updatedUuid = if (base.isOffline) CubiqJvmCommandBuilder.offlineUuidFor(cleanName) else base.uuid
                base.copy(
                    username = cleanName,
                    uuid = updatedUuid,
                    avatarPresetId = avatarPresetId,
                    customAvatarPath = customAvatarPath,
                    skinPresetId = skinPresetId,
                    skinModel = skinModel,
                    customSkinPath = if (skinPresetId != base.skinPresetId) null else base.customSkinPath,
                    capePresetId = capePresetId,
                    customCapePath = if (capePresetId != base.capePresetId) null else base.customCapePath,
                    lastUsedMs = System.currentTimeMillis()
                )
            }
        )
    }

    private fun upsertAccount(
        existingId: String?,
        newOrUpdated: (LauncherAccount?) -> LauncherAccount
    ) {
        val currentList = _uiState.value.accounts
        val existing = existingId?.let { id -> currentList.firstOrNull { it.id == id } }
        val saved = newOrUpdated(existing)
        val updatedList = if (existing != null) {
            currentList.map { if (it.id == existing.id) saved else it }
        } else {
            currentList + saved
        }
        _uiState.update { state ->
            state.copy(
                accounts = updatedList,
                activeAccountId = saved.id,
                javaConfig = state.javaConfig.copy(
                    playerName = saved.username,
                    offlineMode = saved.isOffline
                ),
                selectedSkinPresetId = saved.skinPresetId,
                selectedSkinModel = saved.skinModel,
                customSkinPath = saved.customSkinPath,
                selectedCapeId = saved.capePresetId,
                customCapePath = saved.customCapePath
            )
        }
        loadAllAvatarBitmaps(updatedList)
        saved.customSkinPath?.let { loadSkinBitmap(it) }
        saved.customCapePath?.let { loadCapeBitmap(it) }
        viewModelScope.launch {
            repository.saveAccounts(updatedList)
            repository.saveActiveAccountId(saved.id)
            repository.saveJavaConfig(_uiState.value.javaConfig)
            repository.stageCosmeticsForLaunch(saved)
        }
        _snackbarEvents.tryEmit(if (existing == null) "Added ${saved.username}" else "Updated ${saved.username}")
    }

    fun deleteAccount(account: LauncherAccount) {
        val currentList = _uiState.value.accounts
        val updatedList = currentList.filterNot { it.id == account.id }
        if (updatedList.size == currentList.size) return
        val nextActive = if (_uiState.value.activeAccountId == account.id) updatedList.firstOrNull() else _uiState.value.activeAccount
        _uiState.update { state ->
            state.copy(
                accounts = updatedList,
                activeAccountId = nextActive?.id.orEmpty(),
                avatarBitmaps = state.avatarBitmaps - account.id,
                javaConfig = state.javaConfig.copy(
                    playerName = nextActive?.username.orEmpty(),
                    offlineMode = nextActive?.isOffline ?: false
                ),
                selectedSkinPresetId = nextActive?.skinPresetId ?: LauncherCatalog.skinPresets.first().id,
                selectedSkinModel = nextActive?.skinModel ?: SkinModel.CLASSIC,
                customSkinPath = nextActive?.customSkinPath,
                customSkinBitmap = nextActive?.customSkinPath?.let { skinCache.get(it) },
                selectedCapeId = nextActive?.capePresetId ?: "cape_crimson",
                customCapePath = nextActive?.customCapePath,
                customCapeBitmap = nextActive?.customCapePath?.let { skinCache.get(it) }
            )
        }
        viewModelScope.launch {
            repository.saveAccounts(updatedList)
            repository.saveActiveAccountId(nextActive?.id.orEmpty())
            repository.saveJavaConfig(_uiState.value.javaConfig)
        }
        _snackbarEvents.tryEmit("Removed ${account.username}")
    }

    fun importAvatarImage(uri: Uri, onImported: (String) -> Unit) {
        viewModelScope.launch {
            repository.importFile(uri, ManagerCategory.AVATARS).onSuccess { importedName ->
                val savedFile = File(repository.folderFor(ManagerCategory.AVATARS), importedName)
                if (savedFile.isFile) {
                    val bmp = repository.decodeSkinBitmap(savedFile.absolutePath, maxDimensionPx = 256)
                    if (bmp != null) {
                        skinCache.put(savedFile.absolutePath, bmp)
                    }
                    onImported(savedFile.absolutePath)
                    _snackbarEvents.tryEmit("Imported avatar: $importedName")
                }
            }.onFailure { err ->
                reportUiError("Avatar Import Failed", err.localizedMessage ?: "Invalid image file.")
            }
        }
    }

    fun syncOfflineModeToggle(isOffline: Boolean) {
        val desiredType = if (isOffline) AccountType.OFFLINE else AccountType.ONLINE
        updateActiveAccount { it.copy(type = desiredType) }
    }

    fun selectActiveAccountAvatarPreset(presetId: String) {
        val updated = updateActiveAccount { it.copy(avatarPresetId = presetId, customAvatarPath = null) } ?: return
        _uiState.update { it.copy(avatarBitmaps = it.avatarBitmaps - updated.id) }
        val presetName = LauncherCatalog.avatarPresets.firstOrNull { it.id == presetId }?.name ?: "Avatar"
        _snackbarEvents.tryEmit("Avatar set to $presetName")
    }

    fun importActiveAccountAvatar(uri: Uri) {
        if (_uiState.value.activeAccount == null) return
        importAvatarImage(uri) { savedPath ->
            val updated = updateActiveAccount { it.copy(customAvatarPath = savedPath) } ?: return@importAvatarImage
            val cached = skinCache.get(savedPath)?.takeIf { !it.isRecycled }
            if (cached != null) {
                _uiState.update { it.copy(avatarBitmaps = it.avatarBitmaps + (updated.id to cached)) }
            } else {
                loadAllAvatarBitmaps(_uiState.value.accounts)
            }
        }
    }

    private fun updateActiveAccount(transform: (LauncherAccount) -> LauncherAccount): LauncherAccount? {
        val current = _uiState.value.activeAccount ?: return null
        val activeId = current.id
        var updatedAccount = current
        val updatedList = _uiState.value.accounts.map { acct ->
            if (acct.id == activeId) {
                updatedAccount = transform(acct)
                updatedAccount
            } else acct
        }
        _uiState.update { state ->
            state.copy(
                accounts = updatedList,
                javaConfig = state.javaConfig.copy(
                    playerName = updatedAccount.username,
                    offlineMode = updatedAccount.isOffline
                ),
                selectedSkinPresetId = updatedAccount.skinPresetId,
                selectedSkinModel = updatedAccount.skinModel,
                customSkinPath = updatedAccount.customSkinPath,
                selectedCapeId = updatedAccount.capePresetId,
                customCapePath = updatedAccount.customCapePath
            )
        }
        viewModelScope.launch {
            repository.saveAccounts(updatedList)
            repository.saveJavaConfig(_uiState.value.javaConfig)
            repository.stageCosmeticsForLaunch(updatedAccount)
        }
        return updatedAccount
    }

    // --- Skins & Capes Studio (Persisted Per Active Account) ---
    fun loadSkinsLibrary() {
        viewModelScope.launch {
            val skinFiles = repository.listManagedFiles(ManagerCategory.SKINS).getOrDefault(emptyList())
            val capeFiles = repository.listManagedFiles(ManagerCategory.CAPES).getOrDefault(emptyList())
            _uiState.update { it.copy(skinItems = skinFiles, capeItems = capeFiles) }
            _uiState.value.customSkinPath?.let { path ->
                if (skinFiles.any { f -> f.absolutePath == path }) loadSkinBitmap(path)
            }
            _uiState.value.customCapePath?.let { path ->
                if (capeFiles.any { f -> f.absolutePath == path }) loadCapeBitmap(path)
            }
        }
    }

    fun selectSkinPreset(presetId: String) {
        if (_uiState.value.activeAccount == null) return
        val presetModel = LauncherCatalog.skinPresets.firstOrNull { it.id == presetId }?.model ?: SkinModel.CLASSIC
        _uiState.update { it.copy(customSkinBitmap = null) }
        updateActiveAccount {
            it.copy(
                skinPresetId = presetId,
                skinModel = presetModel,
                customSkinPath = null
            )
        }
        _snackbarEvents.tryEmit("Equipped preset skin for ${_uiState.value.activeAccount?.username}")
    }

    fun setSkinModel(model: SkinModel) {
        if (_uiState.value.activeAccount == null) return
        updateActiveAccount { it.copy(skinModel = model) }
        _snackbarEvents.tryEmit("Model set to ${model.label}")
    }

    fun resetSkinToDefault(presetId: String = "preset_steve") {
        if (_uiState.value.activeAccount == null) return
        val model = LauncherCatalog.skinPresets.firstOrNull { it.id == presetId }?.model ?: SkinModel.CLASSIC
        _uiState.update { it.copy(customSkinBitmap = null) }
        updateActiveAccount {
            it.copy(
                skinPresetId = presetId,
                skinModel = model,
                customSkinPath = null
            )
        }
        _snackbarEvents.tryEmit("Skin reset to ${if (model == SkinModel.SLIM) "Alex" else "Steve"}")
    }

    fun selectCustomSkin(item: ManagedFileItem) {
        val account = updateActiveAccount { it.copy(customSkinPath = item.absolutePath) } ?: return
        loadSkinBitmap(item.absolutePath)
        _snackbarEvents.tryEmit("Equipped ${item.name} for ${account.username}")
    }

    fun importSkinImage(uri: Uri) {
        if (_uiState.value.activeAccount == null) return
        viewModelScope.launch {
            repository.importFile(uri, ManagerCategory.SKINS).onSuccess { importedName ->
                val files = repository.listManagedFiles(ManagerCategory.SKINS).getOrDefault(emptyList())
                val matched = files.firstOrNull { it.name == importedName }
                _uiState.update { it.copy(skinItems = files) }
                if (matched != null) {
                    updateActiveAccount { it.copy(customSkinPath = matched.absolutePath) }
                    loadSkinBitmap(matched.absolutePath)
                }
                _snackbarEvents.tryEmit("Imported skin: $importedName")
            }.onFailure { err ->
                reportUiError("Skin Import Failed", err.localizedMessage ?: "Invalid skin image.")
            }
        }
    }

    fun deleteCustomSkin(item: ManagedFileItem) {
        viewModelScope.launch {
            repository.deleteManagedItem(item).onSuccess {
                skinCache.remove(item.absolutePath)
                val updatedList = _uiState.value.accounts.map { acct ->
                    if (acct.customSkinPath == item.absolutePath) {
                        acct.copy(customSkinPath = null, skinPresetId = LauncherCatalog.skinPresets.first().id)
                    } else acct
                }
                val activeCleared = _uiState.value.customSkinPath == item.absolutePath
                _uiState.update {
                    it.copy(
                        accounts = updatedList,
                        customSkinPath = if (activeCleared) null else it.customSkinPath,
                        customSkinBitmap = if (activeCleared) null else it.customSkinBitmap
                    )
                }
                repository.saveAccounts(updatedList)
                loadSkinsLibrary()
                _snackbarEvents.tryEmit("Deleted ${item.name}")
            }.onFailure { err ->
                reportUiError("Delete Failed", err.localizedMessage ?: "Could not delete skin.")
            }
        }
    }

    fun selectCape(capeId: String) {
        if (_uiState.value.activeAccount == null) return
        _uiState.update { it.copy(customCapeBitmap = null) }
        updateActiveAccount { it.copy(capePresetId = capeId, customCapePath = null) }
        _snackbarEvents.tryEmit(if (capeId == "cape_none") "Cape cleared" else "Equipped cape for ${_uiState.value.activeAccount?.username}")
    }

    fun selectCustomCape(item: ManagedFileItem) {
        if (_uiState.value.activeAccount == null) return
        updateActiveAccount { it.copy(capePresetId = "cape_custom", customCapePath = item.absolutePath) }
        loadCapeBitmap(item.absolutePath)
        _snackbarEvents.tryEmit("Equipped custom cape: ${item.name}")
    }

    fun importCapeImage(uri: Uri) {
        viewModelScope.launch {
            repository.importFile(uri, ManagerCategory.CAPES).onSuccess { importedName ->
                val files = repository.listManagedFiles(ManagerCategory.CAPES).getOrDefault(emptyList())
                val matched = files.firstOrNull { it.name == importedName }
                _uiState.update { it.copy(capeItems = files) }
                if (matched != null) {
                    updateActiveAccount { it.copy(capePresetId = "cape_custom", customCapePath = matched.absolutePath) }
                    loadCapeBitmap(matched.absolutePath)
                }
                _snackbarEvents.tryEmit("Imported cape: $importedName")
            }.onFailure { err ->
                reportUiError("Cape Import Failed", err.localizedMessage ?: "Invalid cape image.")
            }
        }
    }

    fun deleteCustomCape(item: ManagedFileItem) {
        viewModelScope.launch {
            repository.deleteManagedItem(item).onSuccess {
                skinCache.remove(item.absolutePath)
                val updatedList = _uiState.value.accounts.map { acct ->
                    if (acct.customCapePath == item.absolutePath) {
                        acct.copy(customCapePath = null, capePresetId = "cape_none")
                    } else acct
                }
                val activeCleared = _uiState.value.customCapePath == item.absolutePath
                _uiState.update {
                    it.copy(
                        accounts = updatedList,
                        customCapePath = if (activeCleared) null else it.customCapePath,
                        customCapeBitmap = if (activeCleared) null else it.customCapeBitmap,
                        selectedCapeId = if (activeCleared) "cape_none" else it.selectedCapeId
                    )
                }
                repository.saveAccounts(updatedList)
                loadSkinsLibrary()
                _snackbarEvents.tryEmit("Deleted ${item.name}")
            }.onFailure { err ->
                reportUiError("Delete Failed", err.localizedMessage ?: "Could not delete cape.")
            }
        }
    }

    private fun loadAllAvatarBitmaps(accounts: List<LauncherAccount>) {
        viewModelScope.launch {
            val loaded = mutableMapOf<String, Bitmap>()
            accounts.forEach { acct ->
                val path = acct.customAvatarPath ?: return@forEach
                val cached = skinCache.get(path)?.takeIf { !it.isRecycled }
                val bmp = cached ?: repository.decodeSkinBitmap(path, maxDimensionPx = 256)?.also {
                    skinCache.put(path, it)
                }
                if (bmp != null) loaded[acct.id] = bmp
            }
            _uiState.update { it.copy(avatarBitmaps = loaded) }
        }
    }

    private fun loadSkinBitmap(path: String) {
        skinCache.get(path)?.let { cached ->
            if (!cached.isRecycled) {
                _uiState.update { it.copy(customSkinBitmap = cached) }
                return
            }
        }
        viewModelScope.launch {
            val bitmap = repository.decodeSkinBitmap(path, maxDimensionPx = 512)
            if (bitmap != null) skinCache.put(path, bitmap)
            if (_uiState.value.customSkinPath == path) {
                _uiState.update { it.copy(customSkinBitmap = bitmap) }
            }
        }
    }

    private fun loadCapeBitmap(path: String) {
        skinCache.get(path)?.let { cached ->
            if (!cached.isRecycled) {
                _uiState.update { it.copy(customCapeBitmap = cached) }
                return
            }
        }
        viewModelScope.launch {
            val bitmap = repository.decodeSkinBitmap(path, maxDimensionPx = 512)
            if (bitmap != null) skinCache.put(path, bitmap)
            if (_uiState.value.customCapePath == path) {
                _uiState.update { it.copy(customCapeBitmap = bitmap) }
            }
        }
    }

    fun reportUiError(title: String, message: String) {
        _uiState.update { it.copy(activeDialog = NoticeDialog(title = title, message = message)) }
    }

    fun dismissDialog(confirmAction: Boolean = false) {
        val current = _uiState.value.activeDialog
        _uiState.update { it.copy(activeDialog = null) }
        if (confirmAction && current?.onConfirmNavigate != null) {
            navigateTo(current.onConfirmNavigate)
            if (current.onConfirmNavigate == LauncherScreen.Profile && _uiState.value.accounts.isEmpty()) {
                _uiState.update { it.copy(showAccountDialog = true) }
            }
        }
    }

    override fun onCleared() {
        skinCache.evictAll()
        super.onCleared()
    }

    private companion object {
        const val MAX_CACHED_SKINS = 8
    }
}
