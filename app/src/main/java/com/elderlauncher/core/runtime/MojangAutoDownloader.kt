package com.elderlauncher.core.runtime

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.elderlauncher.core.engine.CubiqJvmCommandBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

enum class DownloadPhase(val title: String) {
    CHECKING("Checking game files…"),
    MANIFEST("Fetching version manifest…"),
    VERSION_JSON("Downloading version metadata…"),
    JRE("Downloading OpenJDK runtime…"),
    EXTRACTING_JRE("Extracting OpenJDK runtime…"),
    CLIENT_JAR("Downloading Minecraft client…"),
    LIBRARIES("Downloading libraries…"),
    ASSETS("Downloading game assets…"),
    FINALIZING("Verifying & finalizing…"),
    LAUNCHING("Starting Cubiq JVM Engine…"),
    READY("Ready to play"),
    FAILED("Download paused")
}

data class DownloadProgress(
    val phase: DownloadPhase = DownloadPhase.CHECKING,
    val currentFile: String = "",
    val filesDone: Int = 0,
    val filesTotal: Int = 0,
    val bytesDownloaded: Long = 0L,
    val totalBytes: Long = 0L,
    val speedBytesPerSec: Long = 0L,
    val fraction: Float = 0f,
    val activeWorkers: Int = 0,
    val etaSeconds: Long = -1L,
    val errorMessage: String? = null,
    val statusTitle: String? = null
)

data class MojangVersionEntry(
    val id: String,
    val type: String,
    val url: String,
    val releaseTime: String = ""
)

data class DownloadTask(
    val url: String,
    val targetFile: File,
    val expectedSha1: String? = null,
    val sizeBytes: Long = 0L,
    val displayName: String = targetFile.name
)

data class VersionDownloadPlan(
    val versionId: String,
    val javaMajorVersion: Int,
    val mainClass: String,
    val assetIndexId: String,
    val assetIndexUrl: String?,
    val assetIndexSha1: String?,
    val assetIndexSize: Long,
    val clientJarTask: DownloadTask?,
    val libraryTasks: List<DownloadTask>
)

/**
 * Automatic Mojang manifest + parallel SHA-1 verified downloader for Minecraft Java Edition.
 * Uses only standard JDK HTTPS networking (zero external library bloat).
 */
object MojangAutoDownloader {

    const val VERSION_MANIFEST_URL = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json"
    const val RESOURCES_BASE_URL = "https://resources.download.minecraft.net/"
    private const val CACHED_MANIFEST_FILE = "elder_version_manifest_v2.json"
    private const val CONNECT_TIMEOUT_MS = 15_000
    private const val READ_TIMEOUT_MS = 30_000
    private const val MAX_RETRIES = 3
    const val PARALLEL_DOWNLOADS = 12
    private const val MAX_CONCURRENCY = 16
    private const val IO_BUFFER_BYTES = 64 * 1024
    private const val PROGRESS_EMIT_INTERVAL_MS = 140L

    // Fingerprints already verified via SHA-1 in this process so re-checks are near-instant
    private val verifiedFileCache = ConcurrentHashMap<String, String>()

    init {
        runCatching {
            System.setProperty("http.keepAlive", "true")
            System.setProperty("http.maxConnections", MAX_CONCURRENCY.toString())
        }
    }

    fun isNetworkAvailable(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) ||
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET))
    }

    /**
     * Fetches the official Mojang version manifest and caches it locally.
     * Falls back cleanly to the cached copy if offline.
     */
    suspend fun fetchVersionManifest(
        gameDir: File,
        allowCachedFallback: Boolean = true
    ): Result<List<MojangVersionEntry>> = withContext(Dispatchers.IO) {
        runCatching {
            gameDir.mkdirs()
            val cacheFile = File(gameDir, CACHED_MANIFEST_FILE)
            val rawJson = try {
                val downloaded = downloadTextWithRetry(VERSION_MANIFEST_URL)
                runCatching { cacheFile.writeText(downloaded) }
                downloaded
            } catch (err: Exception) {
                if (allowCachedFallback && cacheFile.isFile) {
                    cacheFile.readText()
                } else {
                    throw err
                }
            }
            val parsed = parseVersionManifest(rawJson)
            if (parsed.isEmpty()) throw IOException("Mojang version manifest returned no versions.")
            parsed
        }
    }

    fun parseVersionManifest(json: String): List<MojangVersionEntry> {
        val root = JSONObject(json)
        val arr = root.optJSONArray("versions") ?: return emptyList()
        return buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                val url = obj.optString("url").takeIf { it.startsWith("https://") } ?: continue
                add(
                    MojangVersionEntry(
                        id = id,
                        type = obj.optString("type", "release"),
                        url = url,
                        releaseTime = obj.optString("releaseTime", "")
                    )
                )
            }
        }
    }

    fun resolveVersionEntry(entries: List<MojangVersionEntry>, requestedVersion: String): MojangVersionEntry? {
        val trimmed = requestedVersion.trim()
        entries.firstOrNull { it.id.equals(trimmed, ignoreCase = true) }?.let { return it }
        // Fuzzy fallback for custom names containing a version id (e.g., "Fabric 1.21.4")
        entries.firstOrNull { trimmed.contains(it.id) }?.let { return it }
        return null
    }

    fun parseVersionDownloadPlan(
        versionId: String,
        versionJson: String,
        gameDir: File
    ): VersionDownloadPlan {
        val root = JSONObject(versionJson)
        val declaredJava = root.optJSONObject("javaVersion")?.optInt("majorVersion", 0)?.takeIf { it > 0 }
        val javaMajor = JreRuntimeInstaller.recommendedJavaMajor(versionId, declaredJava)
        val mainClass = root.optString("mainClass").takeIf { it.isNotBlank() }
            ?: CubiqJvmCommandBuilder.DEFAULT_MAIN_CLASS

        val assetIndexObj = root.optJSONObject("assetIndex")
        val assetIndexId = assetIndexObj?.optString("id")?.takeIf { it.isNotBlank() }
            ?: root.optString("assets").takeIf { it.isNotBlank() }
            ?: "legacy"
        val assetIndexUrl = assetIndexObj?.optString("url")?.takeIf { it.startsWith("https://") }
        val assetIndexSha1 = assetIndexObj?.optString("sha1")?.takeIf { it.isNotBlank() }
        val assetIndexSize = assetIndexObj?.optLong("size", 0L) ?: 0L

        val clientObj = root.optJSONObject("downloads")?.optJSONObject("client")
        val clientTask = clientObj?.optString("url")?.takeIf { it.startsWith("https://") }?.let { url ->
            val target = File(File(File(gameDir, "versions"), versionId), "$versionId.jar")
            DownloadTask(
                url = url,
                targetFile = target,
                expectedSha1 = clientObj.optString("sha1").takeIf { it.isNotBlank() },
                sizeBytes = clientObj.optLong("size", 0L),
                displayName = "$versionId.jar"
            )
        }

        val librariesRoot = File(gameDir, "libraries")
        val libTasks = linkedMapOf<String, DownloadTask>()
        val libsArray = root.optJSONArray("libraries")
        if (libsArray != null) {
            for (i in 0 until libsArray.length()) {
                val lib = libsArray.optJSONObject(i) ?: continue
                if (!isLibraryAllowedOnLinuxAndroid(lib)) continue
                val artifact = lib.optJSONObject("downloads")?.optJSONObject("artifact") ?: continue
                val url = artifact.optString("url").takeIf { it.startsWith("https://") } ?: continue
                val relPath = artifact.optString("path").takeIf { it.isNotBlank() } ?: continue
                if (relPath.contains("..") || relPath.startsWith("/")) continue
                val target = File(librariesRoot, relPath)
                libTasks.putIfAbsent(
                    relPath,
                    DownloadTask(
                        url = url,
                        targetFile = target,
                        expectedSha1 = artifact.optString("sha1").takeIf { it.isNotBlank() },
                        sizeBytes = artifact.optLong("size", 0L),
                        displayName = target.name
                    )
                )
            }
        }

        return VersionDownloadPlan(
            versionId = versionId,
            javaMajorVersion = javaMajor,
            mainClass = mainClass,
            assetIndexId = assetIndexId,
            assetIndexUrl = assetIndexUrl,
            assetIndexSha1 = assetIndexSha1,
            assetIndexSize = assetIndexSize,
            clientJarTask = clientTask,
            libraryTasks = libTasks.values.toList()
        )
    }

    /**
     * Evaluates Mojang `rules[]` for Linux/Android runtime compatibility (excludes Windows/macOS-only libs).
     */
    fun isLibraryAllowedOnLinuxAndroid(libObj: JSONObject): Boolean {
        val rules = libObj.optJSONArray("rules") ?: return true
        if (rules.length() == 0) return true
        var allowed = false
        for (i in 0 until rules.length()) {
            val rule = rules.optJSONObject(i) ?: continue
            val action = rule.optString("action")
            val osName = rule.optJSONObject("os")?.optString("name")?.lowercase(Locale.ROOT)
            val matches = osName.isNullOrBlank() || osName == "linux"
            if (matches) {
                allowed = action == "allow"
            }
        }
        return allowed
    }

    fun parseAssetObjectTasks(assetIndexJson: String, gameDir: File): List<DownloadTask> {
        val root = JSONObject(assetIndexJson)
        val objects = root.optJSONObject("objects") ?: return emptyList()
        val objectsRoot = File(File(gameDir, "assets"), "objects")
        val tasks = linkedMapOf<String, DownloadTask>()
        val keys = objects.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val obj = objects.optJSONObject(key) ?: continue
            val hash = obj.optString("hash").lowercase(Locale.ROOT)
            if (hash.length < 40 || !hash.all { it in '0'..'9' || it in 'a'..'f' }) continue
            if (tasks.containsKey(hash)) continue
            val prefix = hash.substring(0, 2)
            val size = obj.optLong("size", 0L)
            tasks[hash] = DownloadTask(
                url = "$RESOURCES_BASE_URL$prefix/$hash",
                targetFile = File(File(objectsRoot, prefix), hash),
                expectedSha1 = hash,
                sizeBytes = size,
                displayName = key.substringAfterLast('/')
            )
        }
        return tasks.values.toList()
    }

    /**
     * Ensures `<version>.json`, `<version>.jar`, required `libraries/`, `assets/indexes/<id>.json`,
     * and `assets/objects/` exist and pass SHA-1 verification. Downloads only missing/corrupt files.
     *
     * @return the resolved [VersionDownloadPlan] (containing `javaMajorVersion` for JRE auto-install).
     */
    suspend fun ensureVersionMetadata(
        versionId: String,
        gameDir: File,
        onProgress: (DownloadProgress) -> Unit
    ): Result<VersionDownloadPlan> = withContext(Dispatchers.IO) {
        runCatching {
            val versionDir = File(File(gameDir, "versions"), versionId).apply { mkdirs() }
            val versionJsonFile = File(versionDir, "$versionId.json")

            val jsonText = if (versionJsonFile.isFile && versionJsonFile.length() > 64) {
                versionJsonFile.readText()
            } else {
                onProgress(
                    DownloadProgress(
                        phase = DownloadPhase.MANIFEST,
                        currentFile = "version_manifest_v2.json",
                        fraction = 0.05f
                    )
                )
                val entries = fetchVersionManifest(gameDir).getOrThrow()
                val entry = resolveVersionEntry(entries, versionId)
                    ?: throw IOException("Version '$versionId' was not found in Mojang's official manifest.")

                onProgress(
                    DownloadProgress(
                        phase = DownloadPhase.VERSION_JSON,
                        currentFile = "$versionId.json",
                        fraction = 0.10f
                    )
                )
                val downloaded = downloadTextWithRetry(entry.url)
                versionJsonFile.writeText(downloaded)
                downloaded
            }

            parseVersionDownloadPlan(versionId, jsonText, gameDir)
        }
    }

    suspend fun downloadMissingGameFiles(
        plan: VersionDownloadPlan,
        gameDir: File,
        onProgress: (DownloadProgress) -> Unit,
        verifyFiles: Boolean = true
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            fun isComplete(task: DownloadTask): Boolean =
                if (verifyFiles) isTaskComplete(task) else isTaskPresent(task)

            // 1. Client JAR (overall range 0.30..0.45)
            plan.clientJarTask?.let { clientTask ->
                if (!isComplete(clientTask)) {
                    downloadBatchParallel(
                        phase = DownloadPhase.CLIENT_JAR,
                        tasks = listOf(clientTask),
                        concurrency = 1,
                        progressRangeStart = 0.30f,
                        progressRangeEnd = 0.45f,
                        onProgress = onProgress
                    )
                }
            }

            // 2. Libraries (overall range 0.45..0.72)
            val missingLibs = plan.libraryTasks.filterNot(::isComplete)
            if (missingLibs.isNotEmpty()) {
                downloadBatchParallel(
                    phase = DownloadPhase.LIBRARIES,
                    tasks = missingLibs,
                    concurrency = PARALLEL_DOWNLOADS,
                    progressRangeStart = 0.45f,
                    progressRangeEnd = 0.72f,
                    onProgress = onProgress
                )
            }

            // 3. Asset index + objects (overall range 0.72..0.96)
            val indexFile = File(File(File(gameDir, "assets"), "indexes"), "${plan.assetIndexId}.json")
            val assetIndexUrl = plan.assetIndexUrl
            if (assetIndexUrl != null) {
                val indexTask = DownloadTask(
                    url = assetIndexUrl,
                    targetFile = indexFile,
                    expectedSha1 = plan.assetIndexSha1,
                    sizeBytes = plan.assetIndexSize,
                    displayName = "${plan.assetIndexId}.json"
                )
                if (!isComplete(indexTask)) {
                    downloadBatchParallel(
                        phase = DownloadPhase.ASSETS,
                        tasks = listOf(indexTask),
                        concurrency = 1,
                        progressRangeStart = 0.72f,
                        progressRangeEnd = 0.75f,
                        onProgress = onProgress
                    )
                }
            }

            if (indexFile.isFile) {
                val rawIndex = indexFile.readText()
                val assetTasks = runCatching {
                    parseAssetObjectTasks(rawIndex, gameDir)
                }.getOrElse { err ->
                    throw IOException("Asset index ${plan.assetIndexId}.json is invalid: ${err.localizedMessage ?: "parse error"}")
                }
                val missingAssets = assetTasks.filterNot(::isComplete)
                if (missingAssets.isNotEmpty()) {
                    downloadBatchParallel(
                        phase = DownloadPhase.ASSETS,
                        tasks = missingAssets,
                        concurrency = PARALLEL_DOWNLOADS,
                        progressRangeStart = 0.75f,
                        progressRangeEnd = 0.96f,
                        onProgress = onProgress
                    )
                }
            } else if (assetIndexUrl != null) {
                throw IOException("Asset index ${plan.assetIndexId}.json is missing after download.")
            }

            onProgress(
                DownloadProgress(
                    phase = DownloadPhase.FINALIZING,
                    currentFile = "Verifying ${plan.versionId} files…",
                    fraction = 0.97f,
                    statusTitle = "Verifying & finalizing…"
                )
            )
        }
    }

    private suspend fun downloadBatchParallel(
        phase: DownloadPhase,
        tasks: List<DownloadTask>,
        concurrency: Int,
        progressRangeStart: Float,
        progressRangeEnd: Float,
        onProgress: (DownloadProgress) -> Unit
    ) = coroutineScope {
        val uniqueTasks = tasks.distinctBy { it.targetFile.absolutePath }
        val effectiveWorkers = concurrency.coerceIn(1, MAX_CONCURRENCY).coerceAtMost(uniqueTasks.size.coerceAtLeast(1))
        val semaphore = Semaphore(effectiveWorkers)
        val activeWorkers = AtomicInteger(0)
        val doneFiles = AtomicInteger(0)
        val totalFiles = uniqueTasks.size
        val downloadedBytes = AtomicLong(0L)
        val totalBytes = uniqueTasks.sumOf { it.sizeBytes.coerceAtLeast(0L) }
        val startMs = System.currentTimeMillis().coerceAtLeast(1L)
        val lastEmitMs = AtomicLong(0L)
        val span = (progressRangeEnd - progressRangeStart).coerceAtLeast(0.001f)

        fun scaleFraction(localFrac: Float): Float =
            (progressRangeStart + localFrac.coerceIn(0f, 0.99f) * span).coerceIn(0f, 0.99f)

        uniqueTasks.map { task ->
            async(Dispatchers.IO) {
                semaphore.withPermit {
                    val running = activeWorkers.incrementAndGet()
                    try {
                        downloadFileWithRetry(task) { delta ->
                            val cur = downloadedBytes.addAndGet(delta)
                            val now = System.currentTimeMillis()
                            val prev = lastEmitMs.get()
                            if (now - prev >= PROGRESS_EMIT_INTERVAL_MS && lastEmitMs.compareAndSet(prev, now)) {
                                val elapsedSec = ((now - startMs) / 1000.0).coerceAtLeast(0.1)
                                val speed = (cur / elapsedSec).toLong()
                                val localFrac = if (totalBytes > 0L) {
                                    (cur.toDouble() / totalBytes.toDouble()).toFloat().coerceIn(0f, 0.99f)
                                } else {
                                    doneFiles.get().toFloat() / totalFiles.coerceAtLeast(1).toFloat()
                                }
                                val eta = computeEtaSeconds(cur, totalBytes, speed)
                                onProgress(
                                    DownloadProgress(
                                        phase = phase,
                                        currentFile = task.displayName,
                                        filesDone = doneFiles.get(),
                                        filesTotal = totalFiles,
                                        bytesDownloaded = cur,
                                        totalBytes = totalBytes,
                                        speedBytesPerSec = speed,
                                        fraction = scaleFraction(localFrac),
                                        activeWorkers = activeWorkers.get().coerceAtLeast(running),
                                        etaSeconds = eta
                                    )
                                )
                            }
                        }
                        rememberVerifiedFile(task.targetFile, task.expectedSha1)
                        val done = doneFiles.incrementAndGet()
                        val cur = downloadedBytes.get()
                        val elapsedSec = ((System.currentTimeMillis() - startMs) / 1000.0).coerceAtLeast(0.1)
                        val speed = (cur / elapsedSec).toLong()
                        val localFrac = if (totalBytes > 0L && done < totalFiles) {
                            (cur.toDouble() / totalBytes.toDouble()).toFloat().coerceIn(0f, 0.99f)
                        } else {
                            done.toFloat() / totalFiles.coerceAtLeast(1).toFloat()
                        }
                        onProgress(
                            DownloadProgress(
                                phase = phase,
                                currentFile = task.displayName,
                                filesDone = done,
                                filesTotal = totalFiles,
                                bytesDownloaded = cur,
                                totalBytes = totalBytes,
                                speedBytesPerSec = speed,
                                fraction = scaleFraction(localFrac),
                                activeWorkers = (activeWorkers.get() - 1).coerceAtLeast(0),
                                etaSeconds = computeEtaSeconds(cur, totalBytes, speed)
                            )
                        )
                    } finally {
                        activeWorkers.decrementAndGet()
                    }
                }
            }
        }.awaitAll()
    }

    fun computeEtaSeconds(bytesDownloaded: Long, totalBytes: Long, speedBytesPerSec: Long): Long {
        if (totalBytes <= 0L || speedBytesPerSec <= 0L) return -1L
        val remaining = (totalBytes - bytesDownloaded).coerceAtLeast(0L)
        if (remaining == 0L) return 0L
        return (remaining / speedBytesPerSec).coerceAtLeast(1L)
    }

    fun isTaskComplete(task: DownloadTask): Boolean {
        val file = task.targetFile
        if (!file.isFile || file.length() <= 0L) return false
        if (task.sizeBytes > 0L && file.length() != task.sizeBytes) return false
        val expected = task.expectedSha1?.trim()?.lowercase(Locale.ROOT)
        if (!expected.isNullOrBlank()) {
            val fingerprint = fileFingerprint(file, expected)
            if (verifiedFileCache[file.absolutePath] == fingerprint) return true
        }
        val ok = verifySha1(file, task.expectedSha1)
        if (ok) rememberVerifiedFile(file, task.expectedSha1)
        return ok
    }

    fun isTaskPresent(task: DownloadTask): Boolean {
        val file = task.targetFile
        if (!file.isFile || file.length() <= 0L) return false
        return task.sizeBytes <= 0L || file.length() == task.sizeBytes
    }

    private fun rememberVerifiedFile(file: File, expectedSha1: String?) {
        val expected = expectedSha1?.trim()?.lowercase(Locale.ROOT) ?: return
        if (expected.isNotEmpty() && file.isFile) {
            verifiedFileCache[file.absolutePath] = fileFingerprint(file, expected)
        }
    }

    private fun fileFingerprint(file: File, normalizedSha1: String): String =
        "${file.length()}:${file.lastModified()}:$normalizedSha1"

    fun verifySha1(file: File, expectedSha1: String?): Boolean {
        if (expectedSha1.isNullOrBlank()) return file.isFile && file.length() > 0L
        if (!file.isFile) return false
        return runCatching { sha1Hex(file).equals(expectedSha1.trim(), ignoreCase = true) }
            .getOrDefault(false)
    }

    fun sha1Hex(file: File): String {
        val digest = MessageDigest.getInstance("SHA-1")
        val buf = ByteArray(IO_BUFFER_BYTES)
        BufferedInputStream(file.inputStream(), IO_BUFFER_BYTES).use { input ->
            while (true) {
                val read = input.read(buf)
                if (read < 0) break
                digest.update(buf, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    internal fun promoteDownloadedPartFile(
        partFile: File,
        targetFile: File,
        expectedSizeBytes: Long,
        expectedSha1: String?,
        displayName: String
    ) {
        if (!partFile.isFile || partFile.length() <= 0L) {
            runCatching { partFile.delete() }
            throw IOException("Downloaded file $displayName is empty.")
        }
        if (expectedSizeBytes > 0L && partFile.length() != expectedSizeBytes) {
            val actual = partFile.length()
            runCatching { partFile.delete() }
            throw IOException("Size mismatch for $displayName (expected $expectedSizeBytes, got $actual bytes).")
        }
        if (!verifySha1(partFile, expectedSha1)) {
            runCatching { partFile.delete() }
            throw IOException("SHA-1 verification failed for $displayName.")
        }
        val expectedLen = partFile.length()
        if (targetFile.exists() && !targetFile.delete()) {
            // Leave existing file for overwrite fallback below
        }
        if (!partFile.renameTo(targetFile)) {
            partFile.copyTo(targetFile, overwrite = true)
            if (!targetFile.isFile || targetFile.length() != expectedLen) {
                runCatching { partFile.delete() }
                throw IOException("Failed to finalize $displayName on disk.")
            }
            runCatching { partFile.delete() }
        }
    }

    suspend fun downloadFileWithRetry(
        task: DownloadTask,
        onBytes: ((Long) -> Unit)? = null
    ) = withContext(Dispatchers.IO) {
        if (!task.url.startsWith("https://")) {
            throw SecurityException("Refusing non-HTTPS download URL: ${task.url}")
        }
        var lastError: Exception? = null
        repeat(MAX_RETRIES) { attempt ->
            val partFile = File(task.targetFile.parentFile, ".${task.targetFile.name}.part")
            try {
                val parent = task.targetFile.parentFile
                if (parent != null && !parent.exists() && !parent.mkdirs()) {
                    throw IOException("Cannot create directory ${parent.name}")
                }
                if (partFile.exists()) runCatching { partFile.delete() }

                var currentUrl = task.url
                var conn: HttpURLConnection? = null
                var redirects = 0
                while (redirects < 8) {
                    if (!currentUrl.startsWith("https://", ignoreCase = true)) {
                        throw SecurityException("Refusing non-HTTPS redirect: $currentUrl")
                    }
                    val c = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                        instanceFollowRedirects = false
                        connectTimeout = CONNECT_TIMEOUT_MS
                        readTimeout = READ_TIMEOUT_MS
                        setRequestProperty("User-Agent", "ElderLauncher/1.0 (Android)")
                        setRequestProperty("Connection", "keep-alive")
                        setRequestProperty("Accept-Encoding", "identity")
                    }
                    val code = c.responseCode
                    if (code in listOf(301, 302, 303, 307, 308)) {
                        val next = c.getHeaderField("Location") ?: run {
                            c.disconnect()
                            throw IOException("Redirect missing Location header for ${task.displayName}")
                        }
                        currentUrl = URL(URL(currentUrl), next).toString()
                        c.disconnect()
                        redirects++
                        continue
                    }
                    if (code !in 200..299) {
                        c.disconnect()
                        throw IOException("HTTP $code while downloading ${task.displayName}")
                    }
                    conn = c
                    break
                }
                val activeConn = conn ?: throw IOException("Too many redirects while downloading ${task.displayName}")
                try {
                    val buf = ByteArray(IO_BUFFER_BYTES)
                    BufferedInputStream(activeConn.inputStream, IO_BUFFER_BYTES).use { input ->
                        partFile.outputStream().use { fos ->
                            BufferedOutputStream(fos, IO_BUFFER_BYTES).use { output ->
                                while (true) {
                                    val read = input.read(buf)
                                    if (read < 0) break
                                    output.write(buf, 0, read)
                                    onBytes?.invoke(read.toLong())
                                }
                                output.flush()
                            }
                            runCatching { fos.fd.sync() }
                        }
                    }
                } finally {
                    activeConn.disconnect()
                }
                promoteDownloadedPartFile(
                    partFile = partFile,
                    targetFile = task.targetFile,
                    expectedSizeBytes = task.sizeBytes,
                    expectedSha1 = task.expectedSha1,
                    displayName = task.displayName
                )
                return@withContext
            } catch (err: Exception) {
                runCatching { if (partFile.exists()) partFile.delete() }
                lastError = err
                if (attempt < MAX_RETRIES - 1) delay(450L * (attempt + 1))
            }
        }
        throw lastError ?: IOException("Failed to download ${task.displayName}")
    }

    private suspend fun downloadTextWithRetry(url: String): String {
        if (!url.startsWith("https://")) {
            throw SecurityException("Refusing non-HTTPS URL: $url")
        }
        var lastError: Exception? = null
        repeat(MAX_RETRIES) { attempt ->
            try {
                val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = true
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = READ_TIMEOUT_MS
                    setRequestProperty("User-Agent", "ElderLauncher/1.0 (Android)")
                }
                try {
                    val code = conn.responseCode
                    if (code !in 200..299) throw IOException("HTTP $code from $url")
                    return conn.inputStream.bufferedReader().use { it.readText() }
                } finally {
                    conn.disconnect()
                }
            } catch (err: Exception) {
                lastError = err
                if (attempt < MAX_RETRIES - 1) delay(450L * (attempt + 1))
            }
        }
        throw lastError ?: IOException("Failed to fetch $url")
    }
}
