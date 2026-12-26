package com.elderlauncher.core.runtime

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.os.Build
import android.os.Bundle
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.elderlauncher.MainActivity
import com.elderlauncher.R
import com.elderlauncher.core.engine.CubiqEngineRuntime
import com.elderlauncher.core.engine.CubiqJvmCommandBuilder
import com.elderlauncher.core.engine.CubiqRenderer
import com.elderlauncher.core.engine.JavaEngineRuntime
import com.elderlauncher.core.engine.JavaLaunchResult
import com.elderlauncher.data.LauncherRepository
import com.elderlauncher.data.model.AccountType
import com.elderlauncher.data.model.LauncherAccount
import com.elderlauncher.data.model.SkinModel
import com.elderlauncher.ui.components.GoldBlockTitle
import com.elderlauncher.ui.components.StatusPill
import com.elderlauncher.ui.components.StoneBorderStrip
import com.elderlauncher.ui.screens.game.CompactKeyButton
import com.elderlauncher.ui.screens.game.DownloadProgressOverlayCard
import com.elderlauncher.ui.screens.game.LaunchConsoleDrawer
import com.elderlauncher.ui.theme.AmberGold
import com.elderlauncher.ui.theme.ElderLauncherTheme
import com.elderlauncher.ui.theme.ForestBgDeep
import com.elderlauncher.ui.theme.ForestSurface
import com.elderlauncher.ui.theme.NeonEmerald
import com.elderlauncher.ui.theme.OnEmerald
import com.elderlauncher.ui.theme.StoneLight
import com.movtery.inputmap.keycodes.LwjglGlfwKeycode
import com.movtery.zalithlauncher.bridge.ZLNativeInvoker
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

/**
 * Seamless one-tap Cubiq native launch host:
 * 1. Checking local files & native bridge
 * 2. Auto-downloading missing Mojang metadata, required OpenJDK JRE, client JAR, libraries & assets
 * 3. Starting Cubiq JVM Engine (`VMLauncher.launchJVM()` / `ProcessBuilder`)
 * 4. Full live `SurfaceView` game view with compact GLFW quick keys & sanitized log drawer
 */
class CubiqGameLaunchActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val darkBar = SystemBarStyle.dark(ForestBgDeep.toArgb())
        enableEdgeToEdge(statusBarStyle = darkBar, navigationBarStyle = darkBar)

        ZLNativeInvoker.attachActivity(this) { exitCode, isSignal ->
            runOnUiThread {
                if (exitCode == 0 && !isSignal) {
                    finish()
                }
            }
        }

        val config = CubiqLaunchConfig.fromIntent(intent)
        if (config == null) {
            finish()
            return
        }
        @Suppress("DEPRECATION")
        val legacyTokenExtra = intent.getStringExtra(EXTRA_ACCESS_TOKEN).orEmpty()

        if (config.keepScreenOn) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        requestedOrientation = when (config.screenOrientation) {
            "landscape" -> ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            "portrait" -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            else -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode = if (config.ignoreNotchCutout) {
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                } else {
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_NEVER
                }
            }
        }

        setContent {
            ElderLauncherTheme {
                CubiqAutoLaunchScreen(
                    config = config,
                    legacyTokenExtra = legacyTokenExtra,
                    onClose = { finish() },
                    onOpenManualImport = {
                        val intent = Intent(this, MainActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                            putExtra(MainActivity.EXTRA_OPEN_JAVA_ADVANCED_IMPORT, true)
                        }
                        startActivity(intent)
                        finish()
                    }
                )
            }
        }
    }

    override fun onDestroy() {
        ZLNativeInvoker.detachActivity(this)
        super.onDestroy()
    }

    @SuppressLint("ClickableViewAccessibility")
    @Composable
    private fun CubiqAutoLaunchScreen(
        config: CubiqLaunchConfig,
        legacyTokenExtra: String,
        onClose: () -> Unit,
        onOpenManualImport: () -> Unit
    ) {
        val repository = remember { LauncherRepository(applicationContext) }
        val engineRuntime: JavaEngineRuntime = remember { CubiqEngineRuntime() }
        val scope = rememberCoroutineScope()
        val bgState by BackgroundDownloadManager.state.collectAsStateWithLifecycle()
        val logs = remember { mutableStateListOf<String>() }
        val listState = rememberLazyListState()

        val gameDirPath = remember(config.gameDirOverride) {
            config.resolveEffectiveGameDir(repository.minecraftRootDir().absolutePath)
        }
        var progress by remember { mutableStateOf(DownloadProgress(phase = DownloadPhase.CHECKING)) }
        var showOverlay by remember { mutableStateOf(true) }
        var isRunning by remember { mutableStateOf(false) }
        var showLogs by remember { mutableStateOf(config.showConsoleOnLaunch) }
        var exitSummary by remember { mutableStateOf<String?>(null) }
        var pipelineJob by remember { mutableStateOf<Job?>(null) }
        var activeJavaMajor by remember(config.version) {
            mutableIntStateOf(JreRuntimeInstaller.recommendedJavaMajor(config.version, null))
        }
        var launchAttempted by remember { mutableStateOf(false) }
        var yggdrasilServer by remember { mutableStateOf<OfflineYggdrasilServer?>(null) }

        fun appendLog(line: String) {
            val safeLine = LaunchLogSanitizer.redactSensitiveLine(line)
            if (logs.size > 350) logs.removeAt(0)
            logs.add(safeLine)
        }

        fun loadSkinPngBytes(resolvedSkinPath: String?): ByteArray? {
            resolvedSkinPath?.let(::File)?.takeIf(File::isFile)?.let { f ->
                runCatching { return f.readBytes() }
            }
            val assetName = if (config.skinModel.equals("slim", ignoreCase = true)) "skins/alex.png" else "skins/steve.png"
            return runCatching { applicationContext.assets.open(assetName).use { it.readBytes() } }.getOrNull()
        }

        fun loadCapePngBytes(resolvedCapePath: String?): ByteArray? {
            resolvedCapePath?.let(::File)?.takeIf(File::isFile)?.let { f ->
                runCatching { return f.readBytes() }
            }
            val assetPath = when (config.capeId) {
                "cape_emerald", "cape_obsidian" -> "capes/elder_beta.png"
                "cape_crimson" -> "capes/migrator.png"
                "cape_gold" -> "capes/15th_anniversary.png"
                "cape_cherry" -> "capes/cherry.png"
                "cape_vanilla" -> "capes/vanilla.png"
                "cape_sapphire", "cape_minecon_2011" -> "capes/minecon_2011.png"
                "cape_minecon_2012" -> "capes/minecon_2012.png"
                "cape_minecon_2013" -> "capes/minecon_2013.png"
                "cape_minecon_2015" -> "capes/minecon_2015.png"
                "cape_minecon_2016" -> "capes/minecon_2016.png"
                else -> null
            }
            if (assetPath != null) {
                runCatching { return applicationContext.assets.open(assetPath).use { it.readBytes() } }
            }
            if (config.capeId == "cape_emerald" || config.capeId == "cape_obsidian") {
                return runCatching {
                    val bmp = android.graphics.BitmapFactory.decodeResource(
                        applicationContext.resources,
                        R.drawable.cape_elder_beta,
                        android.graphics.BitmapFactory.Options().apply { inScaled = false }
                    ) ?: return@runCatching null
                    val out = java.io.ByteArrayOutputStream()
                    bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out)
                    bmp.recycle()
                    out.toByteArray()
                }.getOrNull()
            }
            return null
        }

        fun updateProgress(next: DownloadProgress) {
            runOnUiThread { progress = next }
        }

        fun startAutoPlayPipeline() {
            pipelineJob?.cancel()
            exitSummary = null
            isRunning = false
            showOverlay = true
            progress = DownloadProgress(
                phase = DownloadPhase.CHECKING,
                currentFile = "${config.version} (${config.loader})",
                fraction = 0.04f
            )
            appendLog("[Cubiq] Direct launch pipeline started for ${config.profileName} (${config.version} • ${config.loader})")

            pipelineJob = scope.launch {
                val gameDir = File(gameDirPath).apply { mkdirs() }
                val runtimesRoot = repository.runtimesRootDir().apply { mkdirs() }
                val nativeLibDir = applicationInfo.nativeLibraryDir.orEmpty()
                val online = MojangAutoDownloader.isNetworkAvailable(applicationContext)

                // Step 0: Initialize Cubiq native engine hooks immediately
                val status = engineRuntime.probeEngine(applicationContext)
                appendLog("[Cubiq] ABI: ${status.primaryAbi} • LoggerBridge=${status.loggerBridgeLoaded} • ZLBridge=${status.pojavBridgeLoaded}")
                val hooksPrepared = engineRuntime.prepareNativeProcess(
                    context = applicationContext,
                    nativeLibraryDir = nativeLibDir,
                    gameDirectoryPath = gameDir.absolutePath
                )
                appendLog("[Cubiq] Native hooks prepared=$hooksPrepared (nativeLibraryDir=$nativeLibDir)")

                val searchDirs = JreRuntimeInstaller.cubiqRuntimeSearchDirs(
                    filesDir = applicationContext.filesDir,
                    externalFilesDir = applicationContext.getExternalFilesDir(null),
                    gameDir = gameDir,
                    nativeLibraryDir = nativeLibDir
                )
                val extraPaths = searchDirs.map { it.absolutePath }

                // Step 1: Resolve version metadata (local JSON first, else Mojang manifest if online)
                val versionJsonFile = File(File(File(gameDir, "versions"), config.version), "${config.version}.json")
                var requiredJavaMajor = JreRuntimeInstaller.recommendedJavaMajor(config.version, null)
                var mainClass = "net.minecraft.client.main.Main"
                var plan: VersionDownloadPlan? = null

                if (versionJsonFile.isFile) {
                    val parsed = runCatching {
                        MojangAutoDownloader.parseVersionDownloadPlan(config.version, versionJsonFile.readText(), gameDir)
                    }.getOrNull()
                    if (parsed != null) {
                        plan = parsed
                        requiredJavaMajor = parsed.javaMajorVersion
                        mainClass = parsed.mainClass
                        runOnUiThread { activeJavaMajor = requiredJavaMajor }
                        appendLog("[Cubiq] Using local version JSON: ${versionJsonFile.absolutePath} (Java $requiredJavaMajor • $mainClass)")
                    }
                } else if (online) {
                    MojangAutoDownloader.ensureVersionMetadata(
                        versionId = config.version,
                        gameDir = gameDir,
                        onProgress = { p -> updateProgress(p) }
                    ).onSuccess { fetched ->
                        plan = fetched
                        requiredJavaMajor = fetched.javaMajorVersion
                        mainClass = fetched.mainClass
                        runOnUiThread { activeJavaMajor = requiredJavaMajor }
                        appendLog("[Manifest] Fetched ${config.version} metadata (Java $requiredJavaMajor • $mainClass)")
                    }.onFailure { err ->
                        appendLog("[Note] Version metadata lookup failed (${err.localizedMessage ?: "unreachable"}). Continuing runtime check.")
                    }
                }

                // Step 2: Built-in Automatic Runtime Install & Repair
                runOnUiThread { activeJavaMajor = requiredJavaMajor }
                appendLog("[Runtime] Selected OpenJDK $requiredJavaMajor for Minecraft ${config.version}.")
                val abi = JreRuntimeInstaller.deviceAbi()
                val existingRuntime = JreRuntimeInstaller.findLocalCubiqRuntime(searchDirs, requiredJavaMajor, config.runtimeName)
                val existingHealthy = existingRuntime != null && JreRuntimeInstaller.isRuntimeDirCorruptOrPartial(existingRuntime, abi) == null

                val hasBundledAssets = listOf(
                    "${JreRuntimeInstaller.RUNTIME_ASSETS_BASE_DIR}/jre-$requiredJavaMajor",
                    "${JreRuntimeInstaller.RUNTIME_ASSETS_BASE_DIR}/${JreRuntimeInstaller.cubiqRuntimeDirName(requiredJavaMajor)}",
                    "${JreRuntimeInstaller.RUNTIME_ASSETS_BASE_DIR}/$requiredJavaMajor"
                ).any { dir ->
                    runCatching { !applicationContext.assets.list(dir).isNullOrEmpty() }.getOrDefault(false)
                }

                if (!existingHealthy && !hasBundledAssets && !online) {
                    val msg = "Device is offline and no healthy OpenJDK $requiredJavaMajor ($abi) runtime exists yet. " +
                        "Connect to the internet and tap Retry for automatic install, or use Java Advanced → Manual Import."
                    appendLog("[Error] $msg")
                    showOverlay = true
                    showLogs = true
                    progress = DownloadProgress(
                        phase = DownloadPhase.FAILED,
                        statusTitle = "Offline — Runtime Install Paused",
                        errorMessage = msg
                    )
                    return@launch
                }

                val runtimeResult = JreRuntimeInstaller.ensureOrRepairRuntime(
                    runtimesRoot = runtimesRoot,
                    cacheDir = applicationContext.cacheDir,
                    requiredMajor = requiredJavaMajor,
                    customMirrorBaseUrl = config.jreMirrorBaseUrl,
                    additionalSearchDirs = searchDirs,
                    selectedRuntimeName = config.runtimeName,
                    assetManager = applicationContext.assets,
                    onProgress = { p -> updateProgress(p) },
                    onLog = { line -> runOnUiThread { appendLog(line) } }
                )

                val activeRuntimeDir = runtimeResult.getOrElse { err ->
                    val msg = err.localizedMessage ?: "All online JRE mirrors failed for OpenJDK $requiredJavaMajor ($abi)."
                    appendLog("[Error] $msg")
                    showOverlay = true
                    showLogs = true
                    progress = DownloadProgress(
                        phase = DownloadPhase.FAILED,
                        statusTitle = "Runtime Install Failed",
                        errorMessage = "$msg\n\nTap Retry or import a runtime .zip in Java Advanced → Manual Import."
                    )
                    return@launch
                }
                appendLog("[JRE] Ready: ${activeRuntimeDir.absolutePath} (Java $requiredJavaMajor)")

                // Step 3: Download only missing game files when online & metadata plan exists
                if (plan != null && online) {
                    val activePlan = plan!!
                    val clientMissing = activePlan.clientJarTask?.let { !MojangAutoDownloader.isTaskComplete(it) } == true
                    val libsMissing = activePlan.libraryTasks.any { !MojangAutoDownloader.isTaskComplete(it) }
                    val indexFile = File(File(File(gameDir, "assets"), "indexes"), "${activePlan.assetIndexId}.json")
                    if (clientMissing || libsMissing || !indexFile.isFile) {
                        MojangAutoDownloader.downloadMissingGameFiles(
                            plan = activePlan,
                            gameDir = gameDir,
                            onProgress = { p -> updateProgress(p) },
                            verifyFiles = config.verifyFilesOnLaunch
                        ).onFailure { err ->
                            appendLog("[Note] Game file sync incomplete (${err.localizedMessage ?: "skipped"}). Attempting Cubiq launch.")
                        }
                    } else {
                        appendLog("[Cubiq] All local Minecraft ${config.version} JAR, library, and asset files verified.")
                    }
                }

                // Resolve online access token directly from local repository storage by accountId
                val resolvedAccessToken = CubiqLaunchConfig.resolveAccessToken(
                    repository = repository,
                    config = config,
                    fallbackTokenExtra = legacyTokenExtra
                )

                // Stage active account skin/cape textures into `.minecraft/elder_cosmetics/`
                val accountForStaging = LauncherAccount(
                    id = config.accountId.ifBlank { "acct_default" },
                    username = config.playerName,
                    uuid = config.accountUuid.ifBlank { CubiqJvmCommandBuilder.offlineUuidFor(config.playerName) },
                    type = AccountType.fromId(config.accountType),
                    accessToken = "",
                    avatarPresetId = config.avatarPresetId,
                    skinModel = SkinModel.fromId(config.skinModel),
                    customSkinPath = config.skinPath,
                    capePresetId = config.capeId,
                    customCapePath = config.capePath
                )
                val cosmeticsRoot = File(gameDir, "elder_cosmetics").canonicalPath
                val alreadyStaged = (config.skinPath == null || runCatching { File(config.skinPath).canonicalPath.startsWith(cosmeticsRoot) }.getOrDefault(false)) &&
                    (config.capePath == null || runCatching { File(config.capePath).canonicalPath.startsWith(cosmeticsRoot) }.getOrDefault(false))
                val resolvedSkinPath: String?
                val resolvedCapePath: String?
                if (alreadyStaged && File(gameDir, "elder_profile.json").isFile) {
                    resolvedSkinPath = config.skinPath
                    resolvedCapePath = config.capePath
                } else {
                    val staged = repository.stageCosmeticsForLaunch(accountForStaging, gameDir)
                    resolvedSkinPath = staged.stagedSkinPath ?: config.skinPath
                    resolvedCapePath = staged.stagedCapePath ?: config.capePath
                }

                // Start embedded loopback Yggdrasil server
                runCatching { yggdrasilServer?.close() }
                val skinPngBytes = loadSkinPngBytes(resolvedSkinPath)
                val capePngBytes = loadCapePngBytes(resolvedCapePath)
                val newYggServer = OfflineYggdrasilServer(
                    playerName = config.playerName,
                    playerUuid = accountForStaging.uuid,
                    skinBytes = skinPngBytes,
                    isSlimModel = config.skinModel.equals("slim", ignoreCase = true),
                    capeBytes = capePngBytes
                )
                val yggUrl = runCatching { newYggServer.start() }.getOrDefault("")
                yggdrasilServer = if (yggUrl.isNotEmpty()) newYggServer else null
                val authlibJar = OfflineYggdrasilServer.findAuthlibInjectorJar(
                    listOfNotNull(
                        gameDir,
                        applicationContext.filesDir,
                        applicationContext.getExternalFilesDir(null)
                    )
                )
                if (yggUrl.isNotEmpty()) {
                    val agentLabel = authlibJar?.name ?: "none (custom API properties only)"
                    appendLog("[Yggdrasil] Loopback skin/cape server active at $yggUrl • skinBytes=${skinPngBytes?.size ?: 0} • capeBytes=${capePngBytes?.size ?: 0} • authlib-injector=$agentLabel")
                }
                appendLog("[Account] ${config.playerName} • mode=${config.accountType} • model=${config.skinModel} • cape=${config.capeId} • token=${if (resolvedAccessToken.isNotBlank()) "resolved" else "none"}")

                if (config.customEnvVars.isNotBlank() && config.verboseLogging) {
                    val safeEnv = LaunchLogSanitizer.sanitizeEnvForLog(config.customEnvVars)
                    if (safeEnv.isNotEmpty()) {
                        appendLog("[Env] ${safeEnv.joinToString(", ")}")
                    }
                }

                // Step 4: Launch via CubiqEngineRuntime with automatic one-shot repair & retry on broken runtime
                var didAttemptRepairRetry = false
                var runtimeForRepair: File? = activeRuntimeDir
                while (true) {
                    progress = DownloadProgress(
                        phase = DownloadPhase.LAUNCHING,
                        currentFile = "mainClass: $mainClass",
                        fraction = 1f
                    )
                    isRunning = true
                    showOverlay = false

                    val launchResult = engineRuntime.launchJavaVm(
                        context = applicationContext,
                        spec = config.toLaunchSpec(
                            gameDirPath = gameDirPath,
                            runtimesRootPath = runtimesRoot.absolutePath,
                            requiredJavaMajor = requiredJavaMajor,
                            resolvedAccessToken = resolvedAccessToken,
                            extraSearchPaths = extraPaths,
                            resolvedSkinPath = resolvedSkinPath,
                            resolvedCapePath = resolvedCapePath,
                            yggdrasilBaseUrl = yggUrl,
                            yggdrasilPrefetchedMeta = if (yggUrl.isNotEmpty()) newYggServer.prefetchedMetaBase64() else "",
                            authlibInjectorJarPath = authlibJar?.absolutePath
                        ),
                        nativeLibraryDir = nativeLibDir,
                        onLog = { line -> runOnUiThread { appendLog(line) } }
                    )
                    isRunning = false

                    val runtimeFailureLooksRepairable = when (launchResult) {
                        is JavaLaunchResult.PreflightFailed -> !launchResult.report.runtimeReady
                        is JavaLaunchResult.Failed -> {
                            val m = launchResult.message.lowercase(Locale.ROOT)
                            m.contains("libjli") || m.contains("libjvm") || m.contains("glibc") ||
                                m.contains("elf") || m.contains("abi mismatch") || m.contains("corrupt") ||
                                m.contains("bin/java")
                        }
                        is JavaLaunchResult.Exited -> false
                    }

                    if (runtimeFailureLooksRepairable && !didAttemptRepairRetry && online) {
                        didAttemptRepairRetry = true
                        showOverlay = true
                        appendLog("[Repair] Runtime issue detected during launch; wiping broken entry and re-installing once…")
                        updateProgress(
                            DownloadProgress(
                                phase = DownloadPhase.JRE,
                                currentFile = "Repairing OpenJDK $requiredJavaMajor runtime…",
                                fraction = 0.06f
                            )
                        )
                        val repairRes = JreRuntimeInstaller.ensureOrRepairRuntime(
                            runtimesRoot = runtimesRoot,
                            cacheDir = applicationContext.cacheDir,
                            requiredMajor = requiredJavaMajor,
                            customMirrorBaseUrl = config.jreMirrorBaseUrl,
                            additionalSearchDirs = searchDirs,
                            selectedRuntimeName = config.runtimeName,
                            forceRepairRuntimeDir = runtimeForRepair,
                            assetManager = applicationContext.assets,
                            onProgress = { p -> updateProgress(p) },
                            onLog = { line -> runOnUiThread { appendLog(line) } }
                        )
                        val repairedDir = repairRes.getOrNull()
                        if (repairedDir != null) {
                            runtimeForRepair = repairedDir
                            appendLog("[Repair] Re-installed runtime successfully (${repairedDir.absolutePath}); retrying launch…")
                            continue
                        } else {
                            val msg = repairRes.exceptionOrNull()?.localizedMessage
                                ?: "Automatic runtime repair failed across all online mirrors."
                            appendLog("[Error] $msg")
                            showOverlay = true
                            showLogs = true
                            progress = DownloadProgress(
                                phase = DownloadPhase.FAILED,
                                statusTitle = "Runtime Repair Failed",
                                errorMessage = "$msg\n\nTap Retry or use Java Advanced → Manual Import."
                            )
                            break
                        }
                    }

                    when (launchResult) {
                        is JavaLaunchResult.Exited -> {
                            appendLog("[Cubiq] Exited (${launchResult.mode}) with code ${launchResult.exitCode}.")
                            if (launchResult.exitCode != 0) {
                                val recentNativeErr = logs.lastOrNull { line ->
                                    line.contains("[ERROR]", ignoreCase = true) ||
                                        line.contains("[Error]", ignoreCase = true) ||
                                        line.contains("dlopen", ignoreCase = true) ||
                                        line.contains("libc.so.6", ignoreCase = true)
                                }
                                val realReason = launchResult.detailMessage?.takeIf { it.isNotBlank() }
                                    ?: recentNativeErr?.takeIf { it.isNotBlank() }
                                exitSummary = if (realReason != null) {
                                    "Exit code ${launchResult.exitCode}: ${LaunchLogSanitizer.redactSensitiveLine(realReason)}"
                                } else {
                                    "Game exited with code ${launchResult.exitCode}. Open Console for details or tap Retry."
                                }
                                showOverlay = true
                                showLogs = true
                                progress = DownloadProgress(
                                    phase = DownloadPhase.FAILED,
                                    statusTitle = "Cubiq Engine Exited (${launchResult.exitCode})",
                                    errorMessage = exitSummary
                                )
                            }
                        }
                        is JavaLaunchResult.PreflightFailed -> {
                            val missingList = launchResult.report.missingItems
                            appendLog("[Error] Missing required launch files:")
                            missingList.forEach { item -> appendLog("  • $item") }
                            val summary = if (missingList.isEmpty()) {
                                "Launch check could not verify required files."
                            } else {
                                "Still needed to launch Minecraft ${config.version}:\n• " + missingList.joinToString("\n• ")
                            }
                            showOverlay = true
                            showLogs = true
                            progress = DownloadProgress(
                                phase = DownloadPhase.FAILED,
                                statusTitle = if (!online) "Offline — Missing Files" else "Launch Check Failed",
                                errorMessage = summary
                            )
                        }
                        is JavaLaunchResult.Failed -> {
                            val safeMessage = LaunchLogSanitizer.redactSensitiveLine(launchResult.message)
                            appendLog("[Error] $safeMessage")
                            showOverlay = true
                            showLogs = true
                            progress = DownloadProgress(
                                phase = DownloadPhase.FAILED,
                                statusTitle = "Cubiq Launch Error",
                                errorMessage = safeMessage
                            )
                        }
                    }
                    break
                }
            }
        }

        // Mirror live BackgroundDownloadManager progress & logs while downloading in background
        LaunchedEffect(bgState.status, bgState.progress, bgState.javaMajorVersion, bgState.logs.size) {
            val matchesThis = bgState.request?.version == config.version && bgState.request?.gameDirPath == gameDirPath
            if (matchesThis) {
                activeJavaMajor = bgState.javaMajorVersion
                if (bgState.isRunning || bgState.isPaused) {
                    progress = bgState.progress
                    showOverlay = true
                } else if (bgState.isFailed) {
                    progress = bgState.progress
                    showOverlay = true
                    showLogs = true
                }
                if (bgState.logs.size > logs.size) {
                    bgState.logs.drop(logs.size).forEach { appendLog(it) }
                }
                if (bgState.isReady && !launchAttempted && !isRunning) {
                    launchAttempted = true
                    startAutoPlayPipeline()
                }
            }
        }

        DisposableEffect(engineRuntime) {
            engineRuntime.setLogListener { text ->
                runOnUiThread { appendLog(text) }
            }
            onDispose {
                pipelineJob?.cancel()
                runCatching { yggdrasilServer?.close() }
                yggdrasilServer = null
                engineRuntime.setLogListener(null)
            }
        }

        LaunchedEffect(Unit) {
            val req = config.toDownloadRequest(
                gameDirPath = gameDirPath,
                runtimesRootPath = repository.runtimesRootDir().absolutePath
            )
            val readyLocally = BackgroundDownloadManager.isVersionLocallyReady(
                context = applicationContext,
                gameDir = File(gameDirPath),
                runtimesRoot = repository.runtimesRootDir(),
                version = config.version,
                runtimeName = config.runtimeName,
                verifyFiles = config.verifyFilesOnLaunch
            )
            val cur = BackgroundDownloadManager.state.value
            val sameReady = cur.isReady && cur.request?.version == config.version && cur.request?.gameDirPath == gameDirPath
            if (readyLocally || sameReady) {
                launchAttempted = true
                startAutoPlayPipeline()
            } else {
                BackgroundDownloadManager.startOrAttachDownload(applicationContext, req)
            }
        }

        LaunchedEffect(logs.size) {
            if (logs.isNotEmpty() && showLogs) listState.animateScrollToItem(logs.lastIndex)
        }

        val safeInsets = WindowInsets.statusBars
            .union(WindowInsets.navigationBars)
            .union(WindowInsets.displayCutout)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ForestBgDeep)
                .windowInsetsPadding(safeInsets)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("cubiq_launch_screen")
            ) {
                // Compact Top Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ForestSurface)
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onClose, modifier = Modifier.testTag("launch_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = StoneLight)
                    }
                    Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        GoldBlockTitle(text = "ELDER LAUNCHER", fontSize = 15.sp)
                        Text(
                            text = "${config.version} • ${config.loader} • Java $activeJavaMajor • ${config.maxRam} MiB • ${config.renderer.label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    StatusPill(
                        text = when {
                            isRunning -> "LIVE"
                            progress.phase == DownloadPhase.FAILED &&
                                progress.statusTitle?.contains("Runtime Needed") == true -> "INFO"
                            progress.phase == DownloadPhase.FAILED -> "RETRY"
                            else -> "SYNC"
                        },
                        containerColor = when {
                            isRunning -> NeonEmerald
                            progress.phase == DownloadPhase.FAILED &&
                                progress.statusTitle?.contains("Runtime Needed") == true -> AmberGold
                            progress.phase == DownloadPhase.FAILED -> Color(0xFFFF7070)
                            else -> AmberGold
                        },
                        contentColor = OnEmerald
                    )
                }
                StoneBorderStrip()

                // Live Game SurfaceView
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(Color(0xFF040D09))
                ) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            SurfaceView(ctx).apply {
                                holder.addCallback(object : SurfaceHolder.Callback {
                                    override fun surfaceCreated(holder: SurfaceHolder) {
                                        engineRuntime.attachBridgeSurface(holder.surface)
                                    }

                                    override fun surfaceChanged(
                                        holder: SurfaceHolder,
                                        format: Int,
                                        width: Int,
                                        height: Int
                                    ) {
                                        engineRuntime.attachBridgeSurface(holder.surface)
                                        engineRuntime.sendScreenSize(width, height)
                                    }

                                    override fun surfaceDestroyed(holder: SurfaceHolder) {
                                        engineRuntime.releaseBridgeSurface()
                                    }
                                })
                                setOnTouchListener { _, event ->
                                    when (event.actionMasked) {
                                        MotionEvent.ACTION_DOWN -> {
                                            engineRuntime.sendCursorPos(event.x, event.y)
                                            engineRuntime.sendMouseButton(0, true)
                                        }
                                        MotionEvent.ACTION_MOVE -> {
                                            engineRuntime.sendCursorPos(event.x, event.y)
                                        }
                                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                                            engineRuntime.sendCursorPos(event.x, event.y)
                                            engineRuntime.sendMouseButton(0, false)
                                        }
                                    }
                                    true
                                }
                            }
                        }
                    )

                    androidx.compose.animation.AnimatedVisibility(
                        visible = showOverlay,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color(0xE604110C)),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.bg_minecraft_waterfall),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                alpha = 0.28f,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color(0xAA04110C))
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(16.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                DownloadProgressOverlayCard(
                                    version = config.version,
                                    profileName = config.profileName,
                                    javaMajorVersion = activeJavaMajor,
                                    progress = progress,
                                    onRetry = { startAutoPlayPipeline() },
                                    onOpenManualImport = onOpenManualImport,
                                    onToggleLogs = { showLogs = !showLogs },
                                    onClose = onClose
                                )
                            }
                        }
                    }
                }

                LaunchConsoleDrawer(
                    visible = showLogs,
                    logs = logs,
                    listState = listState
                )

                StoneBorderStrip()

                // Compact GLFW Quick Keys + Console Toggle Toolbar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ForestSurface)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CompactKeyButton("ESC") {
                        engineRuntime.sendKey(LwjglGlfwKeycode.GLFW_KEY_ESCAPE.toInt(), true)
                        engineRuntime.sendKey(LwjglGlfwKeycode.GLFW_KEY_ESCAPE.toInt(), false)
                    }
                    CompactKeyButton("SPACE") {
                        engineRuntime.sendKey(LwjglGlfwKeycode.GLFW_KEY_SPACE.toInt(), true)
                        engineRuntime.sendKey(LwjglGlfwKeycode.GLFW_KEY_SPACE.toInt(), false)
                    }
                    CompactKeyButton("ENTER") {
                        engineRuntime.sendKey(LwjglGlfwKeycode.GLFW_KEY_ENTER.toInt(), true)
                        engineRuntime.sendKey(LwjglGlfwKeycode.GLFW_KEY_ENTER.toInt(), false)
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    IconButton(
                        onClick = { showLogs = !showLogs },
                        modifier = Modifier.testTag("toggle_console_button")
                    ) {
                        Icon(
                            Icons.Filled.Terminal,
                            contentDescription = "Toggle console logs",
                            tint = if (showLogs) NeonEmerald else StoneLight
                        )
                    }
                    IconButton(
                        onClick = {
                            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            val safeClip = logs.joinToString("\n") { LaunchLogSanitizer.redactSensitiveLine(it) }
                            cm?.setPrimaryClip(ClipData.newPlainText("cubiq_logs", safeClip))
                            appendLog("[Info] Copied sanitized logs to clipboard.")
                        }
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = "Copy logs", tint = StoneLight)
                    }
                    IconButton(onClick = { logs.clear() }) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Clear logs", tint = StoneLight)
                    }
                }
            }
        }
    }

    companion object {
        const val EXTRA_PROFILE_NAME = "profile_name"
        const val EXTRA_VERSION = "version"
        const val EXTRA_LOADER = "loader"
        const val EXTRA_MIN_RAM = "min_ram"
        const val EXTRA_MAX_RAM = "max_ram"
        const val EXTRA_GC_FLAG = "gc_flag"
        const val EXTRA_JVM_ARGS = "jvm_args"
        const val EXTRA_RESOLUTION = "resolution"
        const val EXTRA_OFFLINE = "offline"
        const val EXTRA_GAME_DIR = "game_dir"
        const val EXTRA_RUNTIME_NAME = "runtime_name"
        const val EXTRA_PLAYER_NAME = "player_name"
        const val EXTRA_RENDERER_NAME = "renderer_name"
        const val EXTRA_SKIN_PATH = "skin_path"
        const val EXTRA_SKIN_MODEL = "skin_model"
        const val EXTRA_CAPE_ID = "cape_id"
        const val EXTRA_CAPE_PATH = "cape_path"
        const val EXTRA_ACCOUNT_ID = "account_id"
        const val EXTRA_ACCOUNT_TYPE = "account_type"
        const val EXTRA_ACCOUNT_UUID = "account_uuid"
        @Deprecated("Tokens are resolved from LauncherRepository by accountId instead of Intent extras.")
        const val EXTRA_ACCESS_TOKEN = "access_token"
        const val EXTRA_AVATAR_PRESET_ID = "avatar_preset_id"
        const val EXTRA_JRE_MIRROR_URL = "jre_mirror_url"
        const val EXTRA_RESOLUTION_SCALE = "resolution_scale_pct"
        const val EXTRA_MIC_ENABLED = "mic_permission_enabled"
        const val EXTRA_SHOW_CONSOLE = "show_console_on_launch"
        const val EXTRA_VERBOSE_LOG = "verbose_logging"
        const val EXTRA_KEEP_SCREEN_ON = "keep_screen_on"
        const val EXTRA_FULLSCREEN = "fullscreen_mode"
        const val EXTRA_VERIFY_FILES = "verify_files_on_launch"
        const val EXTRA_CUSTOM_ENV = "custom_env_vars"
        const val EXTRA_GL_DRIVER_HINT = "gl_driver_hint"
        const val EXTRA_ISOLATE_INSTANCE = "isolate_instance_dir"
        const val EXTRA_IGNORE_NOTCH = "ignore_notch_cutout"
        const val EXTRA_SCREEN_ORIENTATION = "screen_orientation"

        fun createIntent(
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
            gameDirPath: String = "",
            runtimeName: String = "Auto-detect (Dynamic)",
            playerName: String = "Player",
            rendererName: String = CubiqRenderer.GL4ES.name,
            skinPath: String? = null,
            skinModel: String = "classic",
            capeId: String = "cape_none",
            capePath: String? = null,
            accountId: String = "",
            accountType: String = if (offline) "OFFLINE" else "ONLINE",
            accountUuid: String = "",
            @Suppress("UNUSED_PARAMETER") accessToken: String = "",
            avatarPresetId: String = "avatar_steve",
            jreMirrorBaseUrl: String = "",
            resolutionScalePercent: Int = 100,
            micPermissionEnabled: Boolean = false,
            showConsoleOnLaunch: Boolean = false,
            verboseLogging: Boolean = false,
            keepScreenOn: Boolean = true,
            fullscreenMode: Boolean = true,
            verifyFilesOnLaunch: Boolean = true,
            customEnvVars: String = "",
            glDriverHint: String = "Auto",
            isolateGameDirPerInstance: Boolean = false,
            ignoreNotchCutout: Boolean = true,
            screenOrientation: String = "sensorLandscape"
        ): Intent = CubiqLaunchConfig.createLaunchIntent(
            context = context,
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
            runtimeName = runtimeName,
            playerName = playerName,
            rendererName = rendererName,
            skinPath = skinPath,
            skinModel = skinModel,
            capeId = capeId,
            capePath = capePath,
            accountId = accountId,
            accountType = accountType,
            accountUuid = accountUuid,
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
    }
}
