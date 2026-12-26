package com.elderlauncher

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.elderlauncher.core.runtime.BackgroundDownloadManager
import com.elderlauncher.core.runtime.BackgroundDownloadStatus
import com.elderlauncher.data.model.JavaContentTab
import com.elderlauncher.data.model.LauncherScreen
import com.elderlauncher.data.model.ProfileTab
import com.elderlauncher.ui.LauncherViewModel
import com.elderlauncher.ui.components.AccountManagerDialog
import com.elderlauncher.ui.components.BackgroundDownloadMiniBar
import com.movtery.zalithlauncher.bridge.ZLNativeInvoker
import com.elderlauncher.ui.screens.AccountSignInScreen
import com.elderlauncher.ui.screens.AccountsScreen
import com.elderlauncher.ui.screens.BedrockAdvancedScreen
import com.elderlauncher.ui.screens.BedrockBrowserScreen
import com.elderlauncher.ui.screens.BedrockManagerScreen
import com.elderlauncher.ui.screens.BedrockStorageScreen
import com.elderlauncher.ui.screens.FirstTimeSetupScreen
import com.elderlauncher.ui.screens.HomeScreen
import com.elderlauncher.ui.screens.JavaAdvancedScreen
import com.elderlauncher.ui.screens.JavaContentScreen
import com.elderlauncher.ui.screens.JavaManagerScreen
import com.elderlauncher.ui.screens.ProfileScreen
import com.elderlauncher.ui.screens.SplashScreen
import com.elderlauncher.ui.theme.ElderLauncherTheme
import com.elderlauncher.ui.theme.ForestBgDeep
import com.elderlauncher.ui.theme.NeonEmerald

class MainActivity : ComponentActivity() {

    private var openManualImportTrigger by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val darkBar = SystemBarStyle.dark(ForestBgDeep.toArgb())
        enableEdgeToEdge(statusBarStyle = darkBar, navigationBarStyle = darkBar)
        handleManualImportIntent(intent)

        setContent {
            ElderLauncherTheme {
                ElderLauncherApp(openManualImportTrigger = openManualImportTrigger)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleManualImportIntent(intent)
    }

    private fun handleManualImportIntent(incoming: Intent?) {
        if (incoming?.getBooleanExtra(EXTRA_OPEN_JAVA_ADVANCED_IMPORT, false) == true) {
            incoming.removeExtra(EXTRA_OPEN_JAVA_ADVANCED_IMPORT)
            openManualImportTrigger++
        }
    }

    companion object {
        const val EXTRA_OPEN_JAVA_ADVANCED_IMPORT = "open_java_advanced_import"
    }
}

@Composable
private fun ElderLauncherApp(
    openManualImportTrigger: Int = 0,
    viewModel: LauncherViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val downloadState by BackgroundDownloadManager.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val lifecycleOwner = LocalLifecycleOwner.current

    val activity = lifecycleOwner as? android.app.Activity
    DisposableEffect(lifecycleOwner) {
        if (activity != null) {
            ZLNativeInvoker.attachActivity(activity)
        }
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshBedrockStatus()
                viewModel.refreshJavaReadiness()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            if (activity != null) {
                ZLNativeInvoker.detachActivity(activity)
            }
        }
    }

    LaunchedEffect(openManualImportTrigger) {
        if (openManualImportTrigger > 0) {
            viewModel.openJavaAdvancedManualImport()
        }
    }

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    BackHandler(enabled = state.canNavigateBack) {
        viewModel.navigateBack()
    }

    // Real Compose Splash Screen driven by actual startup initialization steps
    if (state.currentScreen == LauncherScreen.Splash) {
        SplashScreen(
            initState = state.initState,
            onFinished = { viewModel.finishSplash() }
        )
        return
    }

    if (state.currentScreen == LauncherScreen.FirstTimeSetup) {
        FirstTimeSetupScreen(
            items = state.setupItems,
            progress = state.setupProgress,
            statusLabel = state.setupStatusLabel,
            isRunning = state.setupRunning,
            isRepairMode = state.setupRepairMode,
            hasErrors = state.setupHasErrors,
            allDone = state.setupAllDone,
            onStartSetup = { viewModel.runFirstTimeSetup() },
            onContinue = { viewModel.completeSetupNavigation() },
            onBack = if (state.setupRepairMode) ({ viewModel.navigateBack() }) else null
        )
        return
    }

    val safeInsets = WindowInsets.statusBars
        .union(WindowInsets.navigationBars)
        .union(WindowInsets.displayCutout)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ForestBgDeep)
            .windowInsetsPadding(safeInsets)
            .imePadding(),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .padding(horizontal = 4.dp, vertical = 2.dp)
        ) {
            Crossfade(
                targetState = state.currentScreen,
                animationSpec = tween(durationMillis = 150),
                label = "screen_crossfade"
            ) { screen ->
                when (screen) {
                    LauncherScreen.Splash, LauncherScreen.FirstTimeSetup -> Unit
                    LauncherScreen.Home -> HomeScreen(
                        onOpenJavaManager = { viewModel.navigateTo(LauncherScreen.JavaManager) },
                        onOpenBedrockManager = { viewModel.navigateTo(LauncherScreen.BedrockManager) }
                    )
                    LauncherScreen.JavaManager -> JavaManagerScreen(
                        state = state,
                        onBack = { viewModel.navigateBack() },
                        onOpenAccounts = { viewModel.openAccountsScreen() },
                        onOpenSkins = { viewModel.openProfile(ProfileTab.SKINS) },
                        onPlayJava = { viewModel.playJavaEdition() },
                        onSelectInstallation = { viewModel.selectJavaInstallation(it) },
                        onAddInstallation = { name, ver, loader, iconId ->
                            viewModel.addJavaInstallation(name, ver, loader, iconId)
                        },
                        onEditInstallation = { existing, name, ver, loader, iconId ->
                            viewModel.editJavaInstallation(existing, name, ver, loader, iconId)
                        },
                        onDeleteInstallation = { viewModel.deleteJavaInstallation(it) },
                        onUpdateConfig = { viewModel.updateJavaConfig(it) },
                        onToggleOfflineMode = { viewModel.syncOfflineModeToggle(it) },
                        onSaveConfig = { viewModel.saveJavaConfig() },
                        onOpenAdvanced = { viewModel.navigateTo(LauncherScreen.JavaAdvanced) },
                        onOpenContent = { viewModel.openJavaContent(JavaContentTab.MODS) },
                        onOpenInstanceDirectory = { viewModel.openJavaInstanceDirectory() },
                        downloadState = downloadState,
                        onOpenDownloadConsole = { viewModel.openActiveDownloadConsole() },
                        onPauseDownload = { viewModel.pauseBackgroundDownload() },
                        onResumeDownload = { viewModel.resumeBackgroundDownload() },
                        onPlayReadyDownload = { viewModel.launchReadyBackgroundDownload() },
                        onRetryDownload = { viewModel.resumeBackgroundDownload() },
                        onCancelOrDismissDownload = { viewModel.cancelOrDismissBackgroundDownload() }
                    )
                    LauncherScreen.JavaAdvanced -> JavaAdvancedScreen(
                        state = state,
                        autoExpandManualImportToken = state.manualImportExpandToken,
                        onBack = { viewModel.navigateBack() },
                        onOpenAccounts = { viewModel.openAccountsScreen() },
                        onUpdateConfig = { viewModel.updateJavaConfig(it) },
                        onSaveConfig = { viewModel.saveJavaConfig() },
                        onResetConfig = { viewModel.resetJavaConfig() },
                        onReprobeEngine = { viewModel.reprobeCubiqEngine() },
                        onOpenSetupRepair = { viewModel.openSetupForRepair() },
                        onImportManualJre = { uri -> viewModel.importManualJre(uri) },
                        onImportManualVersionFiles = { uris -> viewModel.importManualVersionFiles(uris) },
                        onOpenGameRootDirectory = { viewModel.openJavaGameRootDirectory() },
                        onExportCrashLog = { viewModel.exportLatestCrashLog() }
                    )
                    LauncherScreen.JavaContent -> JavaContentScreen(
                        state = state,
                        initialTab = state.javaContentTab,
                        onBack = { viewModel.navigateBack() },
                        onSelectTab = { tab -> viewModel.setJavaContentTab(tab) },
                        onRefresh = { viewModel.refreshJavaContent() },
                        onImportUris = { tab, uris -> viewModel.importJavaContentUris(tab, uris) },
                        onToggleEnabled = { item -> viewModel.toggleJavaContentItem(item) },
                        onDeleteItem = { item -> viewModel.deleteJavaContentItem(item) },
                        onOpenFolder = { tab -> viewModel.openJavaContentFolder(tab) },
                        onOpenGameRoot = { viewModel.openJavaGameRootDirectory() },
                        onSearchCatalog = { q, tab, filter ->
                            viewModel.searchJavaCatalog(q, tab, filter)
                        },
                        onDownloadProject = { proj, tab, filter -> viewModel.downloadModrinthProject(proj, tab, filter) },
                        onPickerError = { title, msg -> viewModel.reportUiError(title, msg) }
                    )
                    LauncherScreen.BedrockManager -> BedrockManagerScreen(
                        state = state,
                        onBack = { viewModel.navigateBack() },
                        onPlayOrInstall = { viewModel.launchOrInstallBedrock() },
                        onSelectInstallation = { viewModel.selectBedrockInstallation(it) },
                        onAddInstallation = { name, ver, ch, iconId ->
                            viewModel.addBedrockInstallation(name, ver, ch, iconId)
                        },
                        onUpdateInstallationIcon = { inst, iconId ->
                            viewModel.updateBedrockInstallationIcon(inst, iconId)
                        },
                        onDeleteInstallation = { viewModel.deleteBedrockInstallation(it) },
                        onUpdateConfig = { viewModel.updateBedrockConfig(it) },
                        onSaveConfig = { viewModel.saveBedrockConfig() },
                        onOpenAdvanced = { viewModel.navigateTo(LauncherScreen.BedrockAdvanced) },
                        onOpenStorage = { viewModel.openBedrockStorage(com.elderlauncher.data.model.BedrockStorageTab.MODS) }
                    )
                    LauncherScreen.BedrockAdvanced -> BedrockAdvancedScreen(
                        state = state,
                        onBack = { viewModel.navigateBack() },
                        onUpdateConfig = { viewModel.updateBedrockConfig(it) },
                        onSaveConfig = { viewModel.saveBedrockConfig() },
                        onResetConfig = { viewModel.resetBedrockConfig() }
                    )
                    LauncherScreen.BedrockBrowser -> BedrockBrowserScreen(
                        downloadedCount = state.bedrockStorageItems.size,
                        activeDownloadLabel = state.bedrockDownloadLabel,
                        activeDownloadFraction = state.bedrockDownloadFraction,
                        onBack = { viewModel.navigateBack() },
                        onOpenStorageMods = { viewModel.openBedrockStorage(com.elderlauncher.data.model.BedrockStorageTab.MODS) },
                        onInterceptDownload = { url, disp, cookie, ua ->
                            viewModel.interceptBedrockDownload(url, disp, cookie, ua)
                        },
                        onBrowserNotice = { msg -> viewModel.reportUiError("Browser", msg) }
                    )
                    LauncherScreen.BedrockStorage -> BedrockStorageScreen(
                        state = state,
                        initialTab = state.bedrockStorageTab,
                        onBack = { viewModel.navigateBack() },
                        onOpenBrowser = { viewModel.navigateTo(LauncherScreen.BedrockBrowser) },
                        onRefresh = { viewModel.refreshBedrockStorage() },
                        onPickBedrockFolder = { uri -> viewModel.persistBedrockSafTree(uri) },
                        onImportPackageUri = { uri -> viewModel.importBedrockPackageUri(uri) },
                        onToggleDevFolders = { enabled -> viewModel.toggleBedrockDevFolders(enabled) },
                        onExportPackageToGame = { item -> viewModel.exportBedrockPackageToGame(item) },
                        onOpenPackageInMinecraft = { item -> viewModel.openBedrockPackageInMinecraft(item) },
                        onDeletePackage = { item -> viewModel.deleteBedrockPackage(item) },
                        onExportWorldToDownloads = { world -> viewModel.exportBedrockWorldToDownloads(world) },
                        onExportWorldToSafUri = { world, destUri -> viewModel.exportBedrockWorldToSafUri(world, destUri) },
                        onPickerError = { title, msg -> viewModel.reportUiError(title, msg) }
                    )
                    LauncherScreen.Accounts -> AccountsScreen(
                        state = state,
                        onBack = { viewModel.navigateBack() },
                        onOpenSettings = { viewModel.openProfile(ProfileTab.PROFILE) },
                        onAddAccount = { viewModel.navigateTo(LauncherScreen.AccountSignIn) },
                        onSelectAccount = { viewModel.selectAccount(it) },
                        onSaveEditedAccount = { accountId, username, avatarPresetId, customAvatarPath, skinPresetId, skinModel, capePresetId ->
                            viewModel.saveEditedAccount(
                                accountId,
                                username,
                                avatarPresetId,
                                customAvatarPath,
                                skinPresetId,
                                skinModel,
                                capePresetId
                            )
                        },
                        onDeleteAccount = { viewModel.deleteAccount(it) },
                        onImportAvatarUri = { uri, onImported -> viewModel.importAvatarImage(uri, onImported) },
                        onPickerError = { title, msg -> viewModel.reportUiError(title, msg) }
                    )
                    LauncherScreen.AccountSignIn -> AccountSignInScreen(
                        state = state,
                        onBack = { viewModel.navigateBack() },
                        onOpenDressingRoom = { tab -> viewModel.openProfile(tab) },
                        onOpenSavedProfiles = { viewModel.openAccountDialog() },
                        onSaveOfflineAccount = { existingId, username, presetId, customPath ->
                            viewModel.saveOfflineAccount(existingId, username, presetId, customPath)
                        },
                        onSaveOnlineAccount = { existingId, username, uuid, token, presetId, customPath ->
                            viewModel.saveOnlineAccount(existingId, username, uuid, token, presetId, customPath)
                        },
                        onImportAvatarUri = { uri, onImported -> viewModel.importAvatarImage(uri, onImported) },
                        onPickerError = { title, msg -> viewModel.reportUiError(title, msg) }
                    )
                    LauncherScreen.Profile -> ProfileScreen(
                        state = state,
                        initialTab = state.profileTab,
                        onBack = { viewModel.navigateBack() },
                        onOpenAccounts = { viewModel.openAccountDialog() },
                        onSelectTab = { viewModel.setProfileTab(it) },
                        onSelectAccount = { viewModel.selectAccount(it) },
                        onSaveOfflineAccount = { existingId, username, presetId, customPath ->
                            viewModel.saveOfflineAccount(existingId, username, presetId, customPath)
                        },
                        onSaveOnlineAccount = { existingId, username, uuid, token, presetId, customPath ->
                            viewModel.saveOnlineAccount(existingId, username, uuid, token, presetId, customPath)
                        },
                        onDeleteAccount = { viewModel.deleteAccount(it) },
                        onToggleOfflineMode = { viewModel.syncOfflineModeToggle(it) },
                        onSelectAvatarPreset = { viewModel.selectActiveAccountAvatarPreset(it) },
                        onImportActiveAvatarUri = { viewModel.importActiveAccountAvatar(it) },
                        onImportAvatarUri = { uri, onImported -> viewModel.importAvatarImage(uri, onImported) },
                        onSelectPreset = { viewModel.selectSkinPreset(it) },
                        onSetSkinModel = { viewModel.setSkinModel(it) },
                        onResetSkin = { viewModel.resetSkinToDefault(it) },
                        onSelectCustomSkin = { viewModel.selectCustomSkin(it) },
                        onImportSkinUri = { viewModel.importSkinImage(it) },
                        onDeleteCustomSkin = { viewModel.deleteCustomSkin(it) },
                        onSelectCape = { viewModel.selectCape(it) },
                        onSelectCustomCape = { viewModel.selectCustomCape(it) },
                        onImportCapeUri = { viewModel.importCapeImage(it) },
                        onDeleteCustomCape = { viewModel.deleteCustomCape(it) },
                        onPickerError = { title, msg -> viewModel.reportUiError(title, msg) }
                    )
                }
            }
        }

        val hasActiveDownload = downloadState.isBannerVisible &&
            downloadState.status != BackgroundDownloadStatus.IDLE &&
            downloadState.status != BackgroundDownloadStatus.CANCELLED
        val playSlotShowsDownload = state.currentScreen == LauncherScreen.JavaManager &&
            hasActiveDownload &&
            (downloadState.request == null || downloadState.request?.version == state.activeJava.version)
        val showFloatingMiniBar = hasActiveDownload && !playSlotShowsDownload

        BackgroundDownloadMiniBar(
            downloadState = if (showFloatingMiniBar) downloadState else downloadState.copy(isBannerVisible = false),
            onOpenConsole = { viewModel.openActiveDownloadConsole() },
            onPause = { viewModel.pauseBackgroundDownload() },
            onResume = { viewModel.resumeBackgroundDownload() },
            onPlayReady = { viewModel.launchReadyBackgroundDownload() },
            onRetry = { viewModel.resumeBackgroundDownload() },
            onCancelOrDismiss = { viewModel.cancelOrDismissBackgroundDownload() },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = 720.dp)
                .padding(bottom = 2.dp)
        )

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = if (showFloatingMiniBar) 92.dp else 12.dp)
        )
    }

    if (state.showAccountDialog) {
        AccountManagerDialog(
            accounts = state.accounts,
            activeAccountId = state.activeAccountId,
            avatarBitmaps = state.avatarBitmaps,
            onDismiss = { viewModel.closeAccountDialog() },
            onSelectAccount = { viewModel.selectAccount(it) },
            onSaveOfflineAccount = { existingId, username, presetId, customPath ->
                viewModel.saveOfflineAccount(existingId, username, presetId, customPath)
            },
            onSaveOnlineAccount = { existingId, username, uuid, token, presetId, customPath ->
                viewModel.saveOnlineAccount(existingId, username, uuid, token, presetId, customPath)
            },
            onDeleteAccount = { viewModel.deleteAccount(it) },
            onImportAvatarUri = { uri, onImported -> viewModel.importAvatarImage(uri, onImported) },
            onPickerError = { title, msg -> viewModel.reportUiError(title, msg) }
        )
    }

    val context = LocalContext.current
    state.activeDialog?.let { dialog ->
        AlertDialog(
            onDismissRequest = { viewModel.dismissDialog(false) },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text(dialog.title, style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        dialog.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    dialog.copyablePath?.let { path ->
                        Surface(
                            color = ForestBgDeep,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, NeonEmerald.copy(alpha = 0.55f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            SelectionContainer {
                                Text(
                                    text = path,
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                    color = NeonEmerald,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val path = dialog.copyablePath
                        if (path != null) {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText("elder_directory_path", path))
                            viewModel.notifyPathCopied()
                            viewModel.dismissDialog(confirmAction = false)
                        } else {
                            viewModel.dismissDialog(confirmAction = true)
                        }
                    },
                    modifier = Modifier.testTag("dialog_primary_button")
                ) {
                    Text(dialog.primaryActionLabel, color = NeonEmerald)
                }
            },
            dismissButton = dialog.secondaryActionLabel?.let { label ->
                {
                    TextButton(onClick = { viewModel.dismissDialog(false) }) {
                        Text(label)
                    }
                }
            }
        )
    }
}
