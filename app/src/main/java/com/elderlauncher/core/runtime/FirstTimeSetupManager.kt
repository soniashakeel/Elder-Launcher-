package com.elderlauncher.core.runtime

import android.content.Context
import com.elderlauncher.core.engine.CubiqEngineRuntime
import com.elderlauncher.data.LauncherRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

enum class SetupTaskStatus(val label: String) {
    PENDING("PENDING"),
    EXTRACTING("PREPARING"),
    DONE("READY"),
    ERROR("ERROR")
}

data class SetupComponentItem(
    val id: String,
    val title: String,
    val detail: String,
    val targetPath: String,
    val status: SetupTaskStatus = SetupTaskStatus.PENDING,
    val statusNote: String? = null
)

data class FirstTimeSetupResult(
    val allSucceeded: Boolean,
    val failedCount: Int,
    val completedCount: Int,
    val items: List<SetupComponentItem>
)

/**
 * Executes real, idempotent first-time setup and repair tasks for Elder Launcher:
 * - Prepares `.minecraft/` runtime and content directories.
 * - Prepares `runtimes/` directory and extracts any bundled `assets/runtimes/` entries safely.
 * - Pre-stages bundled `assets/skins/` and `assets/capes/` presets into app-private storage.
 * - Copies GPL-3.0 Cubiq engine license attribution into `files/licenses/`.
 * - Probes Cubiq native engine bridges honestly.
 * - Refreshes/caches Mojang version manifest summary when online (non-fatal when offline).
 */
object FirstTimeSetupManager {

    const val GPL_LICENSE_ASSET = "licenses/Elder-Java-Engine-GPL-3.0.txt"

    fun buildChecklist(context: Context, gameRoot: File): List<SetupComponentItem> {
        val runtimesDir = File(context.filesDir, "games/runtimes")
        val presetsDir = File(context.filesDir, "elder_presets")
        val licensesDir = File(context.filesDir, "licenses")
        return listOf(
            SetupComponentItem(
                id = "mc_dirs",
                title = "Minecraft Core Directories",
                detail = "Creates versions, libraries, assets, mods, shaderpacks, saves, and logs folders.",
                targetPath = gameRoot.absolutePath
            ),
            SetupComponentItem(
                id = "runtimes_dir",
                title = "Java Runtime Workspace",
                detail = "Prepares Internal-8/17/21 workspace and unpacks any bundled APK runtime archives.",
                targetPath = runtimesDir.absolutePath
            ),
            SetupComponentItem(
                id = "cosmetics_assets",
                title = "Bundled Skins & Capes Assets",
                detail = "Extracts included Steve, Alex, mob-safe skin & cape PNG presets for fast offline access.",
                targetPath = presetsDir.absolutePath
            ),
            SetupComponentItem(
                id = "gpl_license",
                title = "Cubiq Engine GPL-3.0 Attribution",
                detail = "Stages Elder-Java-Engine-GPL-3.0.txt locally for open-source compliance.",
                targetPath = File(licensesDir, "Elder-Java-Engine-GPL-3.0.txt").absolutePath
            ),
            SetupComponentItem(
                id = "cubiq_probe",
                title = "Cubiq Native Engine Probe",
                detail = "Checks libpojavexec, exit hook, driver helper, AWT bridge, and Vulkan capability.",
                targetPath = "CubiqEngineRuntime / ZLBridge"
            ),
            SetupComponentItem(
                id = "mojang_manifest",
                title = "Version Manifest Cache",
                detail = "Pre-caches Mojang release metadata when online (safe offline fallback).",
                targetPath = File(gameRoot, "versions/version_manifest_v2.json").absolutePath
            ),
            SetupComponentItem(
                id = "engine_components",
                title = "Cubiq Engine Components",
                detail = "Extracts bundled authlib-injector, Caciocavallo, launcher agents, log4j configs, and default mobile options.txt.",
                targetPath = File(context.filesDir, "components").absolutePath
            )
        )
    }

    suspend fun runSetup(
        context: Context,
        repository: LauncherRepository,
        gameRoot: File = repository.minecraftRootDir(),
        onItemUpdate: (List<SetupComponentItem>) -> Unit = {},
        onProgress: (Float, String) -> Unit = { _, _ -> }
    ): FirstTimeSetupResult = withContext(Dispatchers.IO) {
        val mutable = buildChecklist(context, gameRoot).toMutableList()
        onItemUpdate(mutable.toList())
        val total = mutable.size.coerceAtLeast(1)
        var failedCount = 0

        fun updateItem(index: Int, status: SetupTaskStatus, note: String? = null) {
            val current = mutable[index]
            mutable[index] = current.copy(status = status, statusNote = note)
            onItemUpdate(mutable.toList())
        }

        // 1. Minecraft core directory layout
        onProgress(0f, "Creating Minecraft directory structure…")
        updateItem(0, SetupTaskStatus.EXTRACTING, "Creating subfolders…")
        runCatching {
            val subdirs = listOf(
                "versions",
                "libraries",
                "assets/indexes",
                "assets/objects",
                "mods",
                "shaderpacks",
                "resourcepacks",
                "saves",
                "logs",
                "elder_cosmetics"
            )
            gameRoot.mkdirs()
            subdirs.forEach { rel ->
                val dir = File(gameRoot, rel)
                if (!dir.exists() && !dir.mkdirs()) {
                    throw IllegalStateException("Could not create ${dir.name}/")
                }
            }
            "Verified ${subdirs.size} directories"
        }.onSuccess { note ->
            updateItem(0, SetupTaskStatus.DONE, note)
        }.onFailure { err ->
            failedCount++
            updateItem(0, SetupTaskStatus.ERROR, err.localizedMessage ?: "Failed to create folders")
        }
        onProgress(1f / total, "Prepared Minecraft directories")

        // 2. Runtime workspace + optional bundled assets/runtimes extraction
        updateItem(1, SetupTaskStatus.EXTRACTING, "Checking runtime workspace…")
        runCatching {
            val runtimesDir = File(context.filesDir, "games/runtimes").apply { mkdirs() }
            val bundledEntries = runCatching {
                context.assets.list(JreRuntimeInstaller.RUNTIME_ASSETS_BASE_DIR).orEmpty()
            }.getOrDefault(emptyArray())
            if (bundledEntries.isEmpty()) {
                "Workspace ready (JRE auto-downloads on first PLAY)"
            } else {
                var copied = 0
                bundledEntries.forEach { entry ->
                    copied += copyAssetTreeSafely(
                        context = context,
                        assetPath = "${JreRuntimeInstaller.RUNTIME_ASSETS_BASE_DIR}/$entry",
                        destRoot = File(runtimesDir, entry),
                        allowedBase = runtimesDir
                    )
                }
                "Extracted $copied bundled runtime file(s)"
            }
        }.onSuccess { note ->
            updateItem(1, SetupTaskStatus.DONE, note)
        }.onFailure { err ->
            failedCount++
            updateItem(1, SetupTaskStatus.ERROR, err.localizedMessage ?: "Runtime prep failed")
        }
        onProgress(2f / total, "Runtime workspace ready")

        // 3. Extract bundled skins & capes presets
        updateItem(2, SetupTaskStatus.EXTRACTING, "Extracting skins & capes…")
        runCatching {
            val presetsRoot = File(context.filesDir, "elder_presets").apply { mkdirs() }
            val skinCount = copyAssetTreeSafely(
                context = context,
                assetPath = "skins",
                destRoot = File(presetsRoot, "skins"),
                allowedBase = presetsRoot
            )
            val capeCount = copyAssetTreeSafely(
                context = context,
                assetPath = "capes",
                destRoot = File(presetsRoot, "capes"),
                allowedBase = presetsRoot
            )
            "Extracted $skinCount skin & $capeCount cape preset(s)"
        }.onSuccess { note ->
            updateItem(2, SetupTaskStatus.DONE, note)
        }.onFailure { err ->
            failedCount++
            updateItem(2, SetupTaskStatus.ERROR, err.localizedMessage ?: "Asset extraction failed")
        }
        onProgress(3f / total, "Extracted bundled cosmetics")

        // 4. Copy GPL-3.0 Cubiq license attribution
        updateItem(3, SetupTaskStatus.EXTRACTING, "Staging GPL-3.0 license…")
        runCatching {
            val licensesDir = File(context.filesDir, "licenses").apply { mkdirs() }
            val outFile = File(licensesDir, "Elder-Java-Engine-GPL-3.0.txt")
            context.assets.open(GPL_LICENSE_ASSET).use { input ->
                outFile.outputStream().use { output -> input.copyTo(output) }
            }
            "Verified (${outFile.length()} bytes)"
        }.onSuccess { note ->
            updateItem(3, SetupTaskStatus.DONE, note)
        }.onFailure { err ->
            failedCount++
            updateItem(3, SetupTaskStatus.ERROR, err.localizedMessage ?: "License copy failed")
        }
        onProgress(4f / total, "Staged GPL-3.0 attribution")

        // 5. Probe Cubiq native bridges honestly
        updateItem(4, SetupTaskStatus.EXTRACTING, "Probing native libraries…")
        runCatching {
            val status = CubiqEngineRuntime().probeEngine(context)
            if (status.pojavBridgeLoaded) {
                "Loaded (${status.primaryAbi}, Vulkan=${status.vulkanCapabilities?.versionString ?: "fallback"})"
            } else {
                "Checked: native .so libs unavailable in this build (NDK build required for live JVM)"
            }
        }.onSuccess { note ->
            updateItem(4, SetupTaskStatus.DONE, note)
        }.onFailure { err ->
            updateItem(4, SetupTaskStatus.DONE, "Probe complete (limited): ${err.localizedMessage.orEmpty().take(48)}")
        }
        onProgress(5f / total, "Verified Cubiq engine status")

        // 6. Optional Mojang manifest cache (non-fatal offline fallback)
        updateItem(5, SetupTaskStatus.EXTRACTING, "Checking Mojang manifest…")
        val manifestResult = MojangAutoDownloader.fetchVersionManifest(gameRoot, allowCachedFallback = true)
        manifestResult.onSuccess { entries ->
            updateItem(5, SetupTaskStatus.DONE, "Cached ${entries.size} version entry/entries")
        }.onFailure {
            updateItem(5, SetupTaskStatus.DONE, "Offline mode — manifest will refresh when online")
        }
        onProgress(5.5f / total, "Checked Mojang version manifest")

        // 7. Extract bundled upstream Cubiq-Launcher components & default mobile options.txt
        updateItem(6, SetupTaskStatus.EXTRACTING, "Extracting engine components…")
        runCatching {
            val componentsDir = File(context.filesDir, "components").apply { mkdirs() }
            val copiedComponents = copyAssetTreeSafely(
                context = context,
                assetPath = "components",
                destRoot = componentsDir,
                allowedBase = componentsDir
            )
            val optionsFile = File(gameRoot, "options.txt")
            val stagedOptions = if (!optionsFile.exists()) {
                runCatching {
                    optionsFile.parentFile?.mkdirs()
                    context.assets.open("game/options.txt").use { input ->
                        optionsFile.outputStream().use { output -> input.copyTo(output) }
                    }
                    true
                }.getOrDefault(false)
            } else {
                false
            }
            val optionsNote = if (stagedOptions) " + default options.txt" else ""
            "Extracted $copiedComponents component file(s)$optionsNote"
        }.onSuccess { note ->
            updateItem(6, SetupTaskStatus.DONE, note)
        }.onFailure { err ->
            failedCount++
            updateItem(6, SetupTaskStatus.ERROR, err.localizedMessage ?: "Component extraction failed")
        }
        onProgress(1f, if (failedCount == 0) "Setup complete!" else "Setup finished with $failedCount issue(s)")

        val allOk = failedCount == 0
        if (allOk) {
            repository.setSetupCompleted(true)
        }
        FirstTimeSetupResult(
            allSucceeded = allOk,
            failedCount = failedCount,
            completedCount = mutable.count { it.status == SetupTaskStatus.DONE },
            items = mutable.toList()
        )
    }

    private fun copyAssetTreeSafely(
        context: Context,
        assetPath: String,
        destRoot: File,
        allowedBase: File
    ): Int {
        val allowedCanonical = allowedBase.canonicalPath
        val destCanonical = destRoot.canonicalPath
        if (destCanonical != allowedCanonical && !destCanonical.startsWith(allowedCanonical + File.separator)) {
            throw SecurityException("Refusing asset extraction outside target directory.")
        }
        val children = runCatching { context.assets.list(assetPath).orEmpty() }.getOrDefault(emptyArray())
        if (children.isEmpty()) {
            // Leaf file
            destRoot.parentFile?.mkdirs()
            val copied = runCatching {
                context.assets.open(assetPath).use { input ->
                    destRoot.outputStream().use { output -> input.copyTo(output) }
                }
                true
            }.getOrDefault(false)
            return if (copied) 1 else 0
        }
        destRoot.mkdirs()
        var count = 0
        children.forEach { child ->
            val safeSegments = child
                .replace('\\', '/')
                .split('/')
                .filter { it.isNotBlank() && it != "." }
                .map { it.replace("..", "_") }
            if (safeSegments.isNotEmpty()) {
                val safeRelative = safeSegments.joinToString(File.separator)
                val nextAsset = "$assetPath/${safeSegments.joinToString("/")}"
                count += copyAssetTreeSafely(
                    context = context,
                    assetPath = nextAsset,
                    destRoot = File(destRoot, safeRelative),
                    allowedBase = allowedBase
                )
            }
        }
        return count
    }
}
