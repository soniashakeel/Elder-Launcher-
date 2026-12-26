package com.elderlauncher.core.runtime

import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

enum class BackgroundDownloadStatus {
    IDLE,
    RUNNING,
    PAUSED,
    READY,
    FAILED,
    CANCELLED
}

data class VersionDownloadRequest(
    val profileName: String,
    val version: String,
    val loader: String,
    val minRam: Int,
    val maxRam: Int,
    val gcFlag: String,
    val jvmArgs: String,
    val resolution: String,
    val offline: Boolean,
    val gameDirPath: String,
    val runtimesRootPath: String,
    val runtimeName: String,
    val playerName: String,
    val rendererName: String,
    val skinPath: String?,
    val skinModel: String,
    val capeId: String,
    val capePath: String?,
    val accountId: String,
    val accountType: String,
    val accountUuid: String,
    val accessToken: String,
    val avatarPresetId: String,
    val jreMirrorBaseUrl: String,
    val resolutionScalePercent: Int = 100,
    val micPermissionEnabled: Boolean = false,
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
) {
    override fun toString(): String =
        "VersionDownloadRequest(profileName=$profileName, version=$version, loader=$loader, " +
            "accountId=$accountId, accountType=$accountType, offline=$offline, " +
            "accessToken=${LaunchLogSanitizer.maskSecretValue(accessToken)})"

    fun toLaunchIntent(context: Context): Intent = CubiqGameLaunchActivity.createIntent(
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
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
}

data class BackgroundDownloadState(
    val status: BackgroundDownloadStatus = BackgroundDownloadStatus.IDLE,
    val isBannerVisible: Boolean = false,
    val request: VersionDownloadRequest? = null,
    val javaMajorVersion: Int = 21,
    val mainClass: String = "net.minecraft.client.main.Main",
    val activeRuntimeDirPath: String? = null,
    val progress: DownloadProgress = DownloadProgress(phase = DownloadPhase.CHECKING),
    val logs: List<String> = emptyList(),
    val errorMessage: String? = null,
    val lastValidFraction: Float = 0f
) {
    val isRunning: Boolean get() = status == BackgroundDownloadStatus.RUNNING
    val isPaused: Boolean get() = status == BackgroundDownloadStatus.PAUSED
    val isReady: Boolean get() = status == BackgroundDownloadStatus.READY
    val isFailed: Boolean get() = status == BackgroundDownloadStatus.FAILED
    val versionLabel: String get() = request?.version.orEmpty()
    val displayFraction: Float
        get() = when (status) {
            BackgroundDownloadStatus.READY -> 1f
            BackgroundDownloadStatus.PAUSED -> lastValidFraction.coerceIn(0f, BackgroundDownloadManager.MAX_IN_FLIGHT_FRACTION)
            else -> progress.fraction
                .coerceIn(0f, BackgroundDownloadManager.MAX_IN_FLIGHT_FRACTION)
                .coerceAtLeast(
                    if (isRunning) lastValidFraction.coerceIn(0f, BackgroundDownloadManager.MAX_IN_FLIGHT_FRACTION) else 0f
                )
        }
}

/**
 * Application-scoped download coordinator that persists across screen navigation and
 * pressing Back from [CubiqGameLaunchActivity]. Version metadata, OpenJDK JRE, client JAR,
 * libraries, and assets download here cleanly without blocking the UI or resetting progress.
 */
object BackgroundDownloadManager {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var activeJob: Job? = null

    private val _state = MutableStateFlow(BackgroundDownloadState())
    val state: StateFlow<BackgroundDownloadState> = _state.asStateFlow()

    private const val MAX_LOG_LINES = 350
    internal const val MAX_IN_FLIGHT_FRACTION = 0.99f

    fun appendLog(line: String) {
        val safeLine = LaunchLogSanitizer.redactSensitiveLine(line)
        _state.update { cur ->
            val updated = if (cur.logs.size >= MAX_LOG_LINES) {
                cur.logs.drop(cur.logs.size - MAX_LOG_LINES + 1) + safeLine
            } else {
                cur.logs + safeLine
            }
            cur.copy(logs = updated)
        }
    }

    fun clearLogs() {
        _state.update { it.copy(logs = emptyList()) }
    }

    suspend fun isVersionLocallyReady(
        context: Context,
        gameDir: File,
        runtimesRoot: File,
        version: String,
        runtimeName: String,
        verifyFiles: Boolean = true
    ): Boolean = withContext(Dispatchers.IO) {
        val versionDir = File(File(gameDir, "versions"), version)
        val versionJson = File(versionDir, "$version.json")
        val versionJar = File(versionDir, "$version.jar")
        if (!versionJson.isFile || !versionJar.isFile || versionJar.length() <= 0L) {
            return@withContext false
        }

        val parsed = runCatching {
            MojangAutoDownloader.parseVersionDownloadPlan(version, versionJson.readText(), gameDir)
        }.getOrNull() ?: return@withContext false

        val searchDirs = JreRuntimeInstaller.cubiqRuntimeSearchDirs(
            filesDir = context.filesDir,
            externalFilesDir = context.getExternalFilesDir(null),
            gameDir = gameDir,
            nativeLibraryDir = context.applicationInfo.nativeLibraryDir.orEmpty(),
            extraPaths = listOf(runtimesRoot.absolutePath)
        )
        val existingRuntime = JreRuntimeInstaller.findLocalCubiqRuntime(
            searchDirs,
            parsed.javaMajorVersion,
            runtimeName
        )
        if (existingRuntime == null ||
            JreRuntimeInstaller.isRuntimeDirCorruptOrPartial(existingRuntime, JreRuntimeInstaller.deviceAbi()) != null
        ) {
            return@withContext false
        }

        areGameFilesReady(parsed, gameDir, verifyFiles)
    }

    fun startOrAttachDownload(
        context: Context,
        request: VersionDownloadRequest,
        forceRestart: Boolean = false
    ) {
        val appContext = context.applicationContext
        val current = _state.value
        val sameVersion = current.request?.version == request.version &&
            current.request?.gameDirPath == request.gameDirPath

        // If the same download is already actively running, attach without resetting progress.
        if (!forceRestart && sameVersion && current.status == BackgroundDownloadStatus.RUNNING && activeJob?.isActive == true) {
            _state.update { it.copy(isBannerVisible = true, request = request) }
            return
        }

        // If already completed for this version and not forced, just reveal ready pill.
        if (!forceRestart && sameVersion && current.status == BackgroundDownloadStatus.READY) {
            _state.update { it.copy(isBannerVisible = true, request = request) }
            return
        }

        activeJob?.cancel()
        val initialFraction = if (sameVersion && current.status == BackgroundDownloadStatus.PAUSED) {
            current.lastValidFraction
        } else {
            0.03f
        }
        val initialMajor = if (sameVersion) {
            current.javaMajorVersion
        } else {
            JreRuntimeInstaller.recommendedJavaMajor(request.version, null)
        }

        _state.update {
            BackgroundDownloadState(
                status = BackgroundDownloadStatus.RUNNING,
                isBannerVisible = true,
                request = request,
                javaMajorVersion = initialMajor,
                progress = DownloadProgress(
                    phase = DownloadPhase.CHECKING,
                    currentFile = "${request.version} (${request.loader})",
                    fraction = initialFraction
                ),
                logs = if (sameVersion) it.logs + "[Download] Resuming ${request.version} (${request.loader})…"
                else listOf("[Download] Background sync started for ${request.profileName} (${request.version} • ${request.loader})"),
                lastValidFraction = initialFraction
            )
        }

        lateinit var launchedJob: Job
        launchedJob = scope.launch(Dispatchers.IO, start = CoroutineStart.LAZY) {
            try {
                runDownloadPipeline(appContext, request)
            } catch (_: CancellationException) {
                // Pause or explicit cancel handles final state cleanly.
            } catch (err: Throwable) {
                val msg = err.localizedMessage ?: err.javaClass.simpleName ?: "Download interrupted."
                failDownload(msg)
            } finally {
                if (activeJob === launchedJob) {
                    activeJob = null
                }
                if (_state.value.status == BackgroundDownloadStatus.RUNNING && _state.value.request == request) {
                    failDownload("Download did not finish cleanly during finalization. Please tap Retry.")
                }
            }
        }
        activeJob = launchedJob
        launchedJob.start()
    }

    fun pauseDownload() {
        val current = _state.value
        if (current.status != BackgroundDownloadStatus.RUNNING) return
        val savedFrac = current.displayFraction
        activeJob?.cancel()
        activeJob = null
        _state.update {
            it.copy(
                status = BackgroundDownloadStatus.PAUSED,
                isBannerVisible = true,
                lastValidFraction = savedFrac,
                progress = it.progress.copy(
                    statusTitle = "Paused (${(savedFrac * 100f).toInt()}%)",
                    speedBytesPerSec = 0L,
                    etaSeconds = -1L,
                    activeWorkers = 0
                ),
                logs = it.logs + "[Download] Paused at ${(savedFrac * 100f).toInt()}% — downloaded files are kept."
            )
        }
    }

    fun resumeDownload(context: Context) {
        val req = _state.value.request ?: return
        startOrAttachDownload(context, req, forceRestart = false)
    }

    fun cancelDownload() {
        activeJob?.cancel()
        activeJob = null
        _state.update {
            BackgroundDownloadState(
                status = BackgroundDownloadStatus.CANCELLED,
                isBannerVisible = false,
                lastValidFraction = 0f
            )
        }
    }

    fun dismissBanner() {
        _state.update { it.copy(isBannerVisible = false) }
    }

    fun revealBanner() {
        val s = _state.value
        if (s.status != BackgroundDownloadStatus.IDLE && s.status != BackgroundDownloadStatus.CANCELLED) {
            _state.update { it.copy(isBannerVisible = true) }
        }
    }

    /** Used by unit tests to ensure deterministic clean state. */
    fun resetForTesting() {
        activeJob?.cancel()
        activeJob = null
        _state.value = BackgroundDownloadState()
    }

    /** Exposed transition helper for deterministic unit tests. */
    internal fun setStateForTesting(newState: BackgroundDownloadState) {
        _state.value = newState
    }

    private fun emitProgress(next: DownloadProgress) {
        _state.update { cur ->
            if (cur.status == BackgroundDownloadStatus.PAUSED || cur.status == BackgroundDownloadStatus.CANCELLED) {
                cur
            } else {
                val cappedNext = if (next.phase == DownloadPhase.READY) {
                    next.fraction.coerceIn(0f, 1f)
                } else {
                    next.fraction.coerceIn(0f, MAX_IN_FLIGHT_FRACTION)
                }
                val safeFrac = when {
                    next.phase == DownloadPhase.FAILED -> cur.lastValidFraction.coerceIn(0f, MAX_IN_FLIGHT_FRACTION)
                    next.phase == DownloadPhase.CHECKING -> cappedNext
                    else -> maxOf(cappedNext, cur.lastValidFraction.coerceIn(0f, MAX_IN_FLIGHT_FRACTION))
                }
                cur.copy(
                    progress = next.copy(fraction = safeFrac),
                    lastValidFraction = safeFrac
                )
            }
        }
    }

    private fun failDownload(message: String) {
        appendLog("[Error] $message")
        _state.update {
            it.copy(
                status = BackgroundDownloadStatus.FAILED,
                isBannerVisible = true,
                errorMessage = message,
                progress = it.progress.copy(
                    phase = DownloadPhase.FAILED,
                    statusTitle = "Download Failed",
                    errorMessage = message
                )
            )
        }
    }

    private fun areGameFilesReady(
        plan: VersionDownloadPlan,
        gameDir: File,
        verifyFiles: Boolean
    ): Boolean {
        fun isComplete(task: DownloadTask): Boolean =
            if (verifyFiles) MojangAutoDownloader.isTaskComplete(task)
            else MojangAutoDownloader.isTaskPresent(task)

        val versionJar = File(File(File(gameDir, "versions"), plan.versionId), "${plan.versionId}.jar")
        val clientReady = plan.clientJarTask?.let(::isComplete)
            ?: (versionJar.isFile && versionJar.length() > 0L)
        val librariesReady = plan.libraryTasks.all(::isComplete)
        val indexFile = File(File(File(gameDir, "assets"), "indexes"), "${plan.assetIndexId}.json")
        if (!indexFile.isFile) return false
        if (plan.assetIndexUrl != null) {
            val indexTask = DownloadTask(
                url = plan.assetIndexUrl,
                targetFile = indexFile,
                expectedSha1 = plan.assetIndexSha1,
                sizeBytes = plan.assetIndexSize,
                displayName = "${plan.assetIndexId}.json"
            )
            if (!isComplete(indexTask)) return false
        }
        val assetTasks = runCatching {
            MojangAutoDownloader.parseAssetObjectTasks(indexFile.readText(), gameDir)
        }.getOrNull() ?: return false
        return clientReady && librariesReady && assetTasks.all(::isComplete)
    }

    private suspend fun runDownloadPipeline(appContext: Context, request: VersionDownloadRequest) {
        val gameDir = File(request.gameDirPath).apply { mkdirs() }
        val runtimesRoot = File(request.runtimesRootPath).apply { mkdirs() }
        val nativeLibDir = appContext.applicationInfo.nativeLibraryDir.orEmpty()
        val online = MojangAutoDownloader.isNetworkAvailable(appContext)

        val searchDirs = JreRuntimeInstaller.cubiqRuntimeSearchDirs(
            filesDir = appContext.filesDir,
            externalFilesDir = appContext.getExternalFilesDir(null),
            gameDir = gameDir,
            nativeLibraryDir = nativeLibDir
        )

        // Step 1: Version metadata & dynamic Java major version resolution
        val versionJsonFile = File(File(File(gameDir, "versions"), request.version), "${request.version}.json")
        val localPlan = if (versionJsonFile.isFile) {
            runCatching {
                MojangAutoDownloader.parseVersionDownloadPlan(request.version, versionJsonFile.readText(), gameDir)
            }.getOrNull()
        } else {
            null
        }
        val activePlan = localPlan ?: if (online) {
            MojangAutoDownloader.ensureVersionMetadata(
                versionId = request.version,
                gameDir = gameDir,
                onProgress = { emitProgress(it) }
            ).getOrElse { err ->
                if (err is CancellationException) throw err
                failDownload("Could not load ${request.version} version metadata: ${err.localizedMessage ?: "unknown error"}")
                return
            }
        } else {
            failDownload("Offline and no valid ${request.version} version metadata is installed.")
            return
        }
        val requiredJavaMajor = activePlan.javaMajorVersion
        val mainClass = activePlan.mainClass
        appendLog("[Manifest] ${if (localPlan == null) "Fetched" else "Loaded local"} ${request.version} metadata (Java $requiredJavaMajor • $mainClass)")

        _state.update { it.copy(javaMajorVersion = requiredJavaMajor, mainClass = mainClass) }
        appendLog("[Runtime] Selected OpenJDK $requiredJavaMajor for Minecraft ${request.version}.")

        // Step 2: Automatic OpenJDK JRE install/repair
        val abi = JreRuntimeInstaller.deviceAbi()
        val existingRuntime = JreRuntimeInstaller.findLocalCubiqRuntime(searchDirs, requiredJavaMajor, request.runtimeName)
        val existingHealthy = existingRuntime != null &&
            JreRuntimeInstaller.isRuntimeDirCorruptOrPartial(existingRuntime, abi) == null
        val hasBundledAssets = listOf(
            "${JreRuntimeInstaller.RUNTIME_ASSETS_BASE_DIR}/jre-$requiredJavaMajor",
            "${JreRuntimeInstaller.RUNTIME_ASSETS_BASE_DIR}/${JreRuntimeInstaller.cubiqRuntimeDirName(requiredJavaMajor)}",
            "${JreRuntimeInstaller.RUNTIME_ASSETS_BASE_DIR}/$requiredJavaMajor"
        ).any { dir ->
            runCatching { !appContext.assets.list(dir).isNullOrEmpty() }.getOrDefault(false)
        }

        if (!existingHealthy && !hasBundledAssets && !online) {
            val msg = "Device is offline and no OpenJDK $requiredJavaMajor ($abi) runtime is installed yet."
            appendLog("[Error] $msg")
            _state.update {
                it.copy(
                    status = BackgroundDownloadStatus.FAILED,
                    errorMessage = msg,
                    progress = DownloadProgress(
                        phase = DownloadPhase.FAILED,
                        statusTitle = "Offline — Runtime Needed",
                        errorMessage = msg
                    )
                )
            }
            return
        }

        val runtimeRes = JreRuntimeInstaller.ensureOrRepairRuntime(
            runtimesRoot = runtimesRoot,
            cacheDir = appContext.cacheDir,
            requiredMajor = requiredJavaMajor,
            customMirrorBaseUrl = request.jreMirrorBaseUrl,
            additionalSearchDirs = searchDirs,
            selectedRuntimeName = request.runtimeName,
            assetManager = appContext.assets,
            onProgress = { raw ->
                val scaled = (0.10f + raw.fraction.coerceIn(0f, 0.99f) * 0.20f).coerceIn(0.10f, 0.30f)
                emitProgress(raw.copy(fraction = scaled))
            },
            onLog = { appendLog(it) }
        )

        val activeRuntimeDir = runtimeRes.getOrElse { err ->
            if (err is CancellationException) throw err
            val msg = err.localizedMessage ?: "All online JRE mirrors failed for OpenJDK $requiredJavaMajor ($abi)."
            appendLog("[Error] $msg")
            _state.update {
                it.copy(
                    status = BackgroundDownloadStatus.FAILED,
                    errorMessage = msg,
                    progress = DownloadProgress(
                        phase = DownloadPhase.FAILED,
                        statusTitle = "Runtime Install Failed",
                        errorMessage = msg
                    )
                )
            }
            return
        }
        appendLog("[JRE] Ready: ${activeRuntimeDir.absolutePath} (Java $requiredJavaMajor)")

        // Step 3: Ensure client JAR, libraries and assets are complete before enabling Play.
        if (!areGameFilesReady(activePlan, gameDir, request.verifyFilesOnLaunch)) {
            if (!online) {
                failDownload("Offline and Minecraft ${request.version} still has missing or invalid game files.")
                return
            }
            MojangAutoDownloader.downloadMissingGameFiles(
                plan = activePlan,
                gameDir = gameDir,
                onProgress = { emitProgress(it) },
                verifyFiles = request.verifyFilesOnLaunch
            ).getOrElse { err ->
                if (err is CancellationException) throw err
                failDownload("Could not complete Minecraft ${request.version} files: ${err.localizedMessage ?: "unknown error"}")
                return
            }
            emitProgress(
                DownloadProgress(
                    phase = DownloadPhase.FINALIZING,
                    currentFile = "Verifying ${request.version} files…",
                    statusTitle = "Verifying & finalizing…",
                    fraction = 0.97f
                )
            )
            val verifiedAfterDownload = runCatching {
                areGameFilesReady(activePlan, gameDir, request.verifyFilesOnLaunch)
            }.getOrElse { err ->
                failDownload("Post-download verification failed for ${request.version}: ${err.localizedMessage ?: "unknown error"}")
                return
            }
            if (!verifiedAfterDownload) {
                failDownload("Minecraft ${request.version} is still missing required files after verification.")
                return
            }
        } else {
            appendLog("[Download] Minecraft ${request.version} client, libraries and assets are ready.")
        }

        _state.update {
            it.copy(
                status = BackgroundDownloadStatus.READY,
                isBannerVisible = true,
                activeRuntimeDirPath = activeRuntimeDir.absolutePath,
                errorMessage = null,
                lastValidFraction = 1f,
                progress = DownloadProgress(
                    phase = DownloadPhase.READY,
                    statusTitle = "Ready to Play",
                    currentFile = "Minecraft ${request.version} • Java $requiredJavaMajor",
                    fraction = 1f
                )
            )
        }
        appendLog("[READY] Minecraft ${request.version} (Java $requiredJavaMajor) is ready to launch.")
    }
}
