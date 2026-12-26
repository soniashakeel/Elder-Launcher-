package com.elderlauncher.core.runtime

import android.content.res.AssetManager
import android.os.Build
import com.movtery.zalithlauncher.bridge.LoggerBridge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.tukaani.xz.XZInputStream
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.EOFException
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Locale
import java.util.zip.GZIPInputStream
import java.util.zip.ZipInputStream

/**
 * Cubiq-Launcher / ZalithLauncher2-aligned Android Bionic OpenJDK runtime installer.
 *
 * Cubiq-Launcher (a GPL-3.0 fork of ZalithLauncher 2 / PojavLauncher) does NOT use Adoptium glibc
 * mirrors. Instead it installs `Internal-8`, `Internal-17`, and `Internal-21` runtimes from:
 * 1. Existing local/Cubiq runtime directories (`filesDir/games/runtimes/Internal-<major>`, etc.).
 * 2. Bundled APK assets matching `UnpackJreTask` (`assets/runtimes/jre-<major>/universal.tar.xz`
 *    + `bin-<arch>.tar.xz`), when packaged into the app.
 * 3. Optional user-configured custom HTTPS mirror in Java Advanced Settings (single archive or
 *    Cubiq split pair `jre-<major>/universal.tar.xz` + `bin-<arch>.tar.xz`).
 * 4. Official `PojavLauncherTeam/android-openjdk-build-multiarch` GitHub Releases API (`.tar.xz`,
 *    `.tar.gz`, `.tgz`, `.zip`, including split `universal` + `bin-<arch>` release pairs).
 *
 * Desktop Linux glibc archives (`libc.so.6`, `ld-linux*`, GNU `libstdc++.so.6` / `GLIBCXX_`) are
 * rejected before promoting any runtime into `filesDir/games/runtimes/`.
 */
object JreRuntimeInstaller {

    const val GITHUB_RELEASES_API =
        "https://api.github.com/repos/PojavLauncherTeam/android-openjdk-build-multiarch/releases?per_page=100"
    const val POJAV_RELEASES_PAGE_URL =
        "https://github.com/PojavLauncherTeam/android-openjdk-build-multiarch/releases"
    const val CUBIQ_RUNTIME_REPO_URL =
        "https://github.com/VivxKumar07/Cubiq-Launcher"
    const val ZALITH_RUNTIME_REPO_URL =
        "https://github.com/ZalithLauncher/ZalithLauncher2"
    const val RUNTIME_ASSETS_BASE_DIR = "runtimes"

    private const val USER_AGENT = "ElderLauncher/1.0 (Android; Cubiq-OpenJDK-Installer)"
    private const val CONNECT_TIMEOUT_MS = 20_000
    private const val READ_TIMEOUT_MS = 60_000
    private const val MAX_REDIRECTS = 8
    private const val IO_BUFFER_BYTES = 64 * 1024
    private const val MAX_ARCHIVE_ENTRIES = 12_000
    private const val MAX_TOTAL_BYTES = 750L * 1024 * 1024

    data class JreCandidate(
        val sourceLabel: String,
        val url: String,
        val fileName: String,
        val priority: Int = 0,
        val expectedSha1: String? = null,
        val expectedSha256: String? = null,
        val companionUrl: String? = null,
        val companionFileName: String? = null,
        val companionExpectedSha256: String? = null
    ) {
        val isSplitPair: Boolean
            get() = !companionUrl.isNullOrBlank() && !companionFileName.isNullOrBlank()
    }

    private data class HttpSession(
        val connection: HttpURLConnection,
        val finalUrl: String,
        val statusCode: Int
    )

    data class ElfBinaryInfo(
        val isElf: Boolean,
        val bitness: Int = 0,
        val abi: String = "unknown",
        val machineCode: Int = 0,
        val isGlibcLinux: Boolean = false
    )

    fun inspectElfBinary(file: File): ElfBinaryInfo {
        if (!file.isFile || file.length() < 20L) return ElfBinaryInfo(isElf = false)
        return runCatching {
            val header = ByteArray(20)
            val bytesToScan = file.length().coerceAtMost(256L * 1024L).toInt()
            val scanBuf = ByteArray(bytesToScan)
            file.inputStream().use { input ->
                val n = input.read(scanBuf)
                if (n < 20) return@runCatching ElfBinaryInfo(isElf = false)
                System.arraycopy(scanBuf, 0, header, 0, 20)
            }
            if (header[0] != 0x7F.toByte() || header[1] != 'E'.code.toByte() ||
                header[2] != 'L'.code.toByte() || header[3] != 'F'.code.toByte()
            ) {
                return@runCatching ElfBinaryInfo(isElf = false)
            }
            val bitness = when (header[4].toInt()) {
                1 -> 32
                2 -> 64
                else -> 0
            }
            val littleEndian = header[5].toInt() == 1
            val b18 = header[18].toInt() and 0xFF
            val b19 = header[19].toInt() and 0xFF
            val machine = if (littleEndian) (b18 or (b19 shl 8)) else ((b18 shl 8) or b19)
            val abi = when (machine) {
                183 -> "arm64-v8a"
                40 -> "armeabi-v7a"
                62 -> "x86_64"
                3 -> "x86"
                else -> "machine-$machine"
            }
            val ascii = String(scanBuf, Charsets.ISO_8859_1)
            val isGlibc = ascii.contains("libc.so.6\u0000") ||
                ascii.contains("ld-linux-aarch64.so") ||
                ascii.contains("ld-linux-x86-64.so") ||
                ascii.contains("ld-linux-armhf.so") ||
                ascii.contains("ld-linux.so.") ||
                ascii.contains("libstdc++.so.6\u0000") ||
                ascii.contains("GLIBCXX_")
            ElfBinaryInfo(
                isElf = true,
                bitness = bitness,
                abi = abi,
                machineCode = machine,
                isGlibcLinux = isGlibc
            )
        }.getOrDefault(ElfBinaryInfo(isElf = false))
    }

    data class ArchiveValidationResult(
        val isValid: Boolean,
        val errorMessage: String? = null
    )

    fun hasZipMagic(file: File): Boolean = runCatching {
        if (!file.isFile || file.length() < 4L) return@runCatching false
        file.inputStream().use { input ->
            val b0 = input.read()
            val b1 = input.read()
            val b2 = input.read()
            val b3 = input.read()
            b0 == 0x50 && b1 == 0x4B &&
                ((b2 == 0x03 && b3 == 0x04) || (b2 == 0x05 && b3 == 0x06) || (b2 == 0x07 && b3 == 0x08))
        }
    }.getOrDefault(false)

    /**
     * Validates a `.zip` JRE archive's header and entry list BEFORE extracting into `runtimes/`.
     * Fails fast on corrupt ZIPs, missing `release`/JVM binaries, or desktop glibc/GNU libraries.
     */
    fun validateZipArchive(zipFile: File): ArchiveValidationResult {
        if (!hasZipMagic(zipFile)) {
            return ArchiveValidationResult(false, "Downloaded file is not a valid .zip archive (bad header).")
        }
        var hasRelease = false
        var hasJliOrJvm = false
        var entryCount = 0
        val rejectedMarkers = mutableListOf<String>()

        return runCatching {
            ZipInputStream(BufferedInputStream(zipFile.inputStream(), IO_BUFFER_BYTES)).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    entryCount++
                    if (entryCount > MAX_ARCHIVE_ENTRIES) {
                        return@runCatching ArchiveValidationResult(false, "JRE .zip archive exceeded safe entry limit.")
                    }
                    val norm = entry.name.replace('\\', '/').lowercase(Locale.ROOT)
                    if (norm.contains("../") || norm.startsWith('/')) {
                        return@runCatching ArchiveValidationResult(false, "JRE .zip archive contains unsafe path: ${entry.name}")
                    }
                    if (!entry.isDirectory) {
                        val fileName = norm.substringAfterLast('/')
                        if (fileName == "release") hasRelease = true
                        if (fileName == "libjli.so" || fileName == "libjvm.so") hasJliOrJvm = true
                        if (fileName == "libc.so.6" || fileName.startsWith("ld-linux") || fileName == "libstdc++.so.6") {
                            rejectedMarkers.add(fileName)
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
            when {
                entryCount == 0 -> ArchiveValidationResult(false, "Downloaded JRE .zip archive is empty.")
                rejectedMarkers.isNotEmpty() -> ArchiveValidationResult(
                    false,
                    "Incompatible JRE build: contains desktop glibc binaries (${rejectedMarkers.distinct().joinToString()}). " +
                        "Please import an Android-compiled OpenJDK runtime .zip in Java Advanced Settings."
                )
                !hasRelease -> ArchiveValidationResult(false, "Archive is missing OpenJDK 'release' file.")
                !hasJliOrJvm -> ArchiveValidationResult(false, "Archive is missing Android libjli.so / libjvm.so.")
                else -> ArchiveValidationResult(true)
            }
        }.getOrElse { err ->
            ArchiveValidationResult(false, "Corrupt .zip archive: ${err.localizedMessage ?: err::class.java.simpleName}")
        }
    }

    /**
     * Validates an extracted staging JRE directory for real Android Bionic ELF compatibility before
     * moving it into `filesDir/games/runtimes/`.
     */
    fun validateExtractedRuntime(runtimeDir: File, abi: String = deviceAbi()): ArchiveValidationResult {
        if (!File(runtimeDir, "release").isFile) {
            return ArchiveValidationResult(false, "Extracted JRE is missing its 'release' metadata file.")
        }
        val jliFile = findRuntimeSo(runtimeDir, "libjli.so")
        val jvmFile = findRuntimeSo(runtimeDir, "libjvm.so")
        if (jliFile == null && jvmFile == null) {
            return ArchiveValidationResult(false, "Extracted JRE is missing Android libjli.so and libjvm.so.")
        }
        listOf("libjli.so" to jliFile, "libjvm.so" to jvmFile).forEach { (name, file) ->
            if (file != null) {
                val info = inspectElfBinary(file)
                if (!info.isElf) {
                    return ArchiveValidationResult(false, "Invalid $name binary (not a valid ELF shared library).")
                }
                if (info.isGlibcLinux) {
                    return ArchiveValidationResult(
                        false,
                        "Incompatible JRE build: contains desktop glibc binaries ($name requires libc.so.6/GLIBCXX_). " +
                            "Import an Android-compiled OpenJDK runtime .zip (Bionic) in Java Advanced Settings."
                    )
                }
                if (!isAbiCompatible(info.abi, arrayOf(abi))) {
                    return ArchiveValidationResult(
                        false,
                        "ABI mismatch: $name is compiled for ${info.abi}, but this device requires $abi."
                    )
                }
            }
        }
        return ArchiveValidationResult(true)
    }

    fun findRuntimeSo(dir: File, targetName: String, maxDepth: Int = 6): File? {
        if (!dir.isDirectory || maxDepth < 0) return null
        val children = dir.listFiles() ?: return null
        children.firstOrNull { it.isFile && it.name == targetName }?.let { return it }
        children.filter(File::isDirectory).forEach { sub ->
            findRuntimeSo(sub, targetName, maxDepth - 1)?.let { return it }
        }
        return null
    }

    fun sha256Hex(file: File): String? = runCatching {
        val md = MessageDigest.getInstance("SHA-256")
        val buf = ByteArray(IO_BUFFER_BYTES)
        file.inputStream().use { input ->
            while (true) {
                val read = input.read(buf)
                if (read < 0) break
                md.update(buf, 0, read)
            }
        }
        md.digest().joinToString("") { "%02x".format(it) }
    }.getOrNull()

    /**
     * Verifies downloaded archive digest when the upstream mirror supplied SHA-1 or SHA-256.
     */
    fun verifyArchiveDigest(
        file: File,
        expectedSha1: String? = null,
        expectedSha256: String? = null
    ): Boolean {
        val cleanSha1 = expectedSha1?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.length == 40 }
        if (cleanSha1 != null) {
            val actual = MojangAutoDownloader.sha1Hex(file)?.lowercase(Locale.ROOT) ?: return false
            if (actual != cleanSha1) return false
        }
        val cleanSha256 = expectedSha256?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.length == 64 }
        if (cleanSha256 != null) {
            val actual = sha256Hex(file)?.lowercase(Locale.ROOT) ?: return false
            if (actual != cleanSha256) return false
        }
        return true
    }

    /**
     * Returns a non-null reason if [runtimeDir] is partial, corrupt, missing `libjli.so`/`libjvm.so`/`bin/java`,
     * or compiled for an incompatible ABI / desktop glibc. Returns `null` when healthy.
     */
    fun isRuntimeDirCorruptOrPartial(
        runtimeDir: File,
        abi: String = deviceAbi()
    ): String? {
        if (!runtimeDir.isDirectory) return "Runtime folder does not exist."
        val jliFile = findRuntimeSo(runtimeDir, "libjli.so", maxDepth = 6)
        val jvmFile = findRuntimeSo(runtimeDir, "libjvm.so", maxDepth = 6)
        val javaBin = File(runtimeDir, "bin/java").takeIf(File::isFile)
            ?: File(runtimeDir, "jre/bin/java").takeIf(File::isFile)
        if (jliFile == null && jvmFile == null && javaBin == null) {
            return "Missing runtime binaries (libjli.so, libjvm.so, and bin/java)."
        }
        listOf("libjli.so" to jliFile, "libjvm.so" to jvmFile).forEach { (name, file) ->
            if (file != null) {
                if (file.length() < 20L) return "$name is truncated/corrupt (${file.length()} bytes)."
                val info = inspectElfBinary(file)
                if (!info.isElf) return "$name is not a valid ELF shared library."
                if (info.isGlibcLinux) return "$name requires desktop Linux glibc (not Android Bionic)."
                if (!isAbiCompatible(info.abi, arrayOf(abi))) {
                    return "$name ABI mismatch (${info.abi} vs device $abi)."
                }
            }
        }
        return null
    }

    /**
     * Safely deletes ONLY a single broken runtime folder inside [allowedRootDirs].
     * Never deletes root folders themselves or anything outside app-managed runtime directories.
     */
    fun wipeBrokenRuntime(
        runtimeDir: File,
        allowedRootDirs: List<File>
    ): Boolean {
        val targetCanonical = runCatching { runtimeDir.canonicalFile }.getOrNull() ?: return false
        val isInsideAllowedChild = allowedRootDirs.any { root ->
            val rootCanonical = runCatching { root.canonicalFile }.getOrNull() ?: return@any false
            targetCanonical.path != rootCanonical.path &&
                targetCanonical.path.startsWith(rootCanonical.path + File.separator)
        }
        if (!isInsideAllowedChild) return false
        return runCatching { targetCanonical.deleteRecursively() }.getOrDefault(false)
    }

    /**
     * Finds broken/partial runtime subfolders directly under [runtimesRoot] for automatic cleanup.
     */
    fun findBrokenRuntimeEntries(
        runtimesRoot: File,
        abi: String = deviceAbi()
    ): List<Pair<File, String>> {
        if (!runtimesRoot.isDirectory) return emptyList()
        return runtimesRoot.listFiles()
            .orEmpty()
            .filter { it.isDirectory }
            .mapNotNull { dir ->
                val reason = isRuntimeDirCorruptOrPartial(dir, abi)
                if (reason != null) dir to reason else null
            }
    }

    fun isAbiCompatible(binaryAbi: String, supportedAbis: Array<String>): Boolean {
        if (binaryAbi == "unknown" || binaryAbi.startsWith("machine-")) return true
        val normalized = supportedAbis.map { it.lowercase(Locale.ROOT) }
        return when (binaryAbi.lowercase(Locale.ROOT)) {
            "arm64-v8a" -> normalized.any { it.contains("arm64") || it.contains("aarch64") }
            "armeabi-v7a" -> normalized.any { it.contains("armeabi") || it == "arm" || it == "armv7" }
            "x86_64" -> normalized.any { it == "x86_64" || it == "x64" || it == "amd64" }
            "x86" -> normalized.any { it == "x86" || it == "i386" || it == "i686" }
            else -> true
        }
    }

    /**
     * Ensures readable/executable permissions on extracted OpenJDK directories, `.so` files, and `bin/` tools.
     */
    fun ensureRuntimePermissions(runtimeDir: File) {
        if (!runtimeDir.isDirectory) return
        runCatching { runtimeDir.setReadable(true, false) }
        runCatching { runtimeDir.setExecutable(true, false) }
        runtimeDir.walkTopDown().maxDepth(6).forEach { entry ->
            if (entry.isDirectory) {
                runCatching { entry.setReadable(true, false) }
                runCatching { entry.setExecutable(true, false) }
            } else if (entry.isFile) {
                runCatching { entry.setReadable(true, false) }
                maybeMarkExecutable(entry)
            }
        }
    }

    /**
     * Dynamically determines the required Java major version with NO hard cap at Java 21.
     * Supports any manifest-declared major (`8`, `17`, `21`, `25`, `26`, `27`, ...),
     * year-based Minecraft versions (`26.1`, `26.x`, `27.x` -> Java 25+), and classic `1.x` releases.
     */
    fun recommendedJavaMajor(versionId: String, manifestJavaVersion: Int?): Int {
        if (manifestJavaVersion != null && manifestJavaVersion >= 8) {
            return manifestJavaVersion
        }
        val clean = versionId.trim()
        val yearMatch = Regex("^(\\d{2})\\.(\\d+)").find(clean)
        if (yearMatch != null) {
            val year = yearMatch.groupValues[1].toIntOrNull() ?: 0
            if (year >= 26) return 25
        }
        val match = Regex("^1\\.(\\d+)(?:\\.(\\d+))?").find(clean)
        if (match != null) {
            val minor = match.groupValues[1].toIntOrNull() ?: return 21
            val patch = match.groupValues[2].toIntOrNull() ?: 0
            return when {
                minor <= 16 -> 8
                minor <= 19 -> 17
                minor == 20 && patch <= 4 -> 17
                else -> 21
            }
        }
        return 21
    }

    /**
     * Extracts all Android OpenJDK major versions advertised in a GitHub Releases JSON array
     * (sorted ascending), supporting Java 8, 17, 21, 25, 26, and future releases dynamically.
     */
    fun discoverAvailableJavaMajors(jsonArrayText: String): List<Int> {
        val releases = runCatching { JSONArray(jsonArrayText) }.getOrNull() ?: return emptyList()
        val majors = sortedSetOf<Int>()
        val majorRegex = Regex("""(?:^|[^0-9])(?:jre|jdk|java|openjdk)[-_.]?(\d+)(?:[^0-9]|$)""")
        for (i in 0 until releases.length()) {
            val release = releases.optJSONObject(i) ?: continue
            if (release.optBoolean("draft", false)) continue
            val tag = release.optString("tag_name", "").lowercase(Locale.ROOT)
            val name = release.optString("name", "").lowercase(Locale.ROOT)
            val assets = release.optJSONArray("assets") ?: continue
            for (j in 0 until assets.length()) {
                val asset = assets.optJSONObject(j) ?: continue
                val fileName = asset.optString("name", "").lowercase(Locale.ROOT)
                if (!isExtractableArchiveName(fileName)) continue
                if (fileName.contains("ios") || fileName.contains("win") || fileName.contains("mac") ||
                    fileName.contains("darwin") || fileName.contains("osx") ||
                    fileName.contains("glibc") || fileName.contains("linux-gnu") ||
                    fileName.contains("musl") || fileName.contains("adoptium") ||
                    fileName.contains("temurin") || fileName.contains("desktop")
                ) continue
                val fromFile = majorRegex.find(fileName)?.groupValues?.getOrNull(1)?.toIntOrNull()
                val fromMeta = majorRegex.find("$tag $name")?.groupValues?.getOrNull(1)?.toIntOrNull()
                val candidate = fromFile ?: fromMeta
                if (candidate != null && candidate >= 8) {
                    majors.add(candidate)
                }
            }
        }
        return majors.toList()
    }

    /**
     * Dynamically scans [searchDirs] for installed OpenJDK runtimes of any major version
     * (`Internal-<major>`, `jre-<major>`, or `release` metadata).
     */
    fun discoverInstalledRuntimes(searchDirs: List<File>): List<Pair<File, Int?>> {
        val seen = linkedMapOf<String, Pair<File, Int?>>()
        val dirMajorRegex = Regex("""(?:internal|jre|java|jdk)[-_.]?(\d+)""", RegexOption.IGNORE_CASE)
        searchDirs.forEach { root ->
            if (!root.isDirectory) return@forEach
            root.listFiles().orEmpty().filter { it.isDirectory }.forEach { dir ->
                val releaseFile = File(dir, "release")
                if (!releaseFile.isFile && !hasUsableRuntimeBinary(dir)) return@forEach
                val key = runCatching { dir.canonicalPath }.getOrDefault(dir.absolutePath)
                if (seen.containsKey(key)) return@forEach
                val fromRelease = if (releaseFile.isFile) {
                    runCatching { parseJavaMajorFromRelease(releaseFile.readText()) }.getOrNull()
                } else null
                val fromName = dirMajorRegex.find(dir.name)?.groupValues?.getOrNull(1)?.toIntOrNull()
                seen[key] = dir to (fromRelease ?: fromName)
            }
        }
        return seen.values.sortedWith(compareBy({ it.second ?: Int.MAX_VALUE }, { it.first.name.lowercase(Locale.ROOT) }))
    }

    fun deviceAbi(supportedAbis: Array<String> = Build.SUPPORTED_ABIS ?: emptyArray()): String =
        supportedAbis.firstOrNull { it.isNotBlank() } ?: "arm64-v8a"

    /**
     * Maps Android ABI strings to Cubiq-Launcher / ZalithLauncher2 / PojavLauncherTeam archive arch names.
     */
    fun cubiqArchFor(abi: String): String = when (abi.lowercase(Locale.ROOT)) {
        "arm64-v8a", "arm64", "aarch64" -> "arm64"
        "armeabi-v7a", "armeabi", "arm", "arm32", "armv7" -> "arm"
        "x86_64", "x64", "amd64" -> "x86_64"
        "x86", "i386", "i686" -> "x86"
        else -> "arm64"
    }

    /**
     * Matches ZalithLauncher2 / Cubiq-Launcher internal runtime folder naming (`Internal-8`, `Internal-17`, `Internal-21`).
     */
    fun cubiqRuntimeDirName(javaMajor: Int): String = "Internal-$javaMajor"

    /**
     * Returns the primary runtime endpoint (custom HTTPS mirror if configured and valid,
     * otherwise the official PojavLauncherTeam Android Bionic GitHub Releases API used by Cubiq/Zalith).
     */
    fun runtimeUrlFor(
        javaMajor: Int,
        customMirrorBaseUrl: String = "",
        abi: String = deviceAbi()
    ): String {
        val base = customMirrorBaseUrl.trim().trimEnd('/')
        if (base.startsWith("https://")) {
            return "$base/jre$javaMajor-${cubiqArchFor(abi)}.tar.xz"
        }
        return GITHUB_RELEASES_API
    }

    /**
     * Parses `JAVA_VERSION="21.0.5"` or `JAVA_VERSION="1.8.0_402"` from an OpenJDK `release` file.
     */
    fun parseJavaMajorFromRelease(releaseContent: String): Int? {
        val match = Regex("""JAVA_VERSION\s*=\s*"([^"]+)"""").find(releaseContent) ?: return null
        val ver = match.groupValues[1]
        return if (ver.startsWith("1.")) {
            ver.removePrefix("1.").substringBefore('.').toIntOrNull()
        } else {
            ver.substringBefore('.').substringBefore('-').toIntOrNull()
        }
    }

    fun findInstalledRuntime(runtimesRoot: File, requiredMajor: Int): File? {
        if (!runtimesRoot.isDirectory) return null
        val candidates = runtimesRoot.listFiles()
            .orEmpty()
            .filter { it.isDirectory }
            .onEach { dir ->
                if (!File(dir, "release").isFile) {
                    flattenSingleRootDir(dir)
                }
            }
            .filter { File(it, "release").isFile }
            .filter { dir ->
                // Skip previously cached glibc desktop Linux runtimes so auto-downloader/user can replace them
                val jli = findRuntimeSo(dir, "libjli.so")
                val jvm = findRuntimeSo(dir, "libjvm.so")
                val jliGlibc = jli != null && inspectElfBinary(jli).isGlibcLinux
                val jvmGlibc = jvm != null && inspectElfBinary(jvm).isGlibcLinux
                !jliGlibc && !jvmGlibc
            }
        // Exact major match first
        candidates.firstOrNull { dir ->
            val major = runCatching { parseJavaMajorFromRelease(File(dir, "release").readText()) }.getOrNull()
            major == requiredMajor
        }?.let { return it }
        // Allow compatible folder naming fallback
        candidates.firstOrNull { dir ->
            val lower = dir.name.lowercase(Locale.ROOT)
            lower.contains("internal-$requiredMajor") ||
                lower.contains("internal$requiredMajor") ||
                lower.contains("jre$requiredMajor") ||
                lower.contains("jre-$requiredMajor") ||
                lower.contains("java-$requiredMajor") ||
                lower.contains("java$requiredMajor")
        }?.let { return it }
        return null
    }

    /**
     * Returns all local and Cubiq-expected runtime directories in priority order (deduplicated).
     */
    fun cubiqRuntimeSearchDirs(
        filesDir: File,
        externalFilesDir: File? = null,
        gameDir: File? = null,
        nativeLibraryDir: String = "",
        extraPaths: List<String> = emptyList()
    ): List<File> {
        val dirs = linkedMapOf<String, File>()
        fun add(dir: File?) {
            if (dir == null) return
            val key = runCatching { dir.canonicalPath }.getOrDefault(dir.absolutePath)
            dirs.putIfAbsent(key, dir)
        }
        add(File(filesDir, "games/runtimes"))
        add(File(filesDir, "runtimes"))
        add(File(filesDir, "jre"))
        externalFilesDir?.let {
            add(File(it, "games/runtimes"))
            add(File(it, "runtimes"))
            add(File(it, "jre"))
        }
        gameDir?.let {
            add(File(it, "runtimes"))
            add(File(it, "jre"))
        }
        extraPaths.forEach { raw ->
            if (raw.isNotBlank() && !raw.startsWith("content://")) {
                add(File(raw))
            }
        }
        if (nativeLibraryDir.isNotBlank()) {
            add(File(nativeLibraryDir))
        }
        return dirs.values.toList()
    }

    /**
     * Returns true when [dir] contains a usable JVM runtime binary (`libjli.so`, `libjvm.so`, or `bin/java`).
     * Does NOT require a `bionic` filename or even a `release` metadata file for local Cubiq runtimes.
     */
    fun hasUsableRuntimeBinary(dir: File): Boolean {
        if (!dir.isDirectory) return false
        return findRuntimeSo(dir, "libjli.so", maxDepth = 5) != null ||
            findRuntimeSo(dir, "libjvm.so", maxDepth = 5) != null ||
            File(dir, "bin/java").isFile ||
            File(dir, "jre/bin/java").isFile
    }

    /**
     * Cubiq-first local runtime lookup across all expected app/Cubiq/bundled runtime directories.
     * Supports an explicit user directory path or folder name via [selectedRuntimeName],
     * exact Java major matching, and bundled `nativeLibraryDir` (`jniLibs` / `app/libs`).
     */
    fun findLocalCubiqRuntime(
        searchDirs: List<File>,
        requiredMajor: Int,
        selectedRuntimeName: String = ""
    ): File? {
        val cleanSelected = selectedRuntimeName.trim()
        if (cleanSelected.isNotBlank() && !cleanSelected.startsWith("Auto-detect")) {
            val direct = File(cleanSelected)
            if (direct.isDirectory && (File(direct, "release").isFile || hasUsableRuntimeBinary(direct))) {
                return direct
            }
            searchDirs.forEach { root ->
                val byName = File(root, cleanSelected)
                if (byName.isDirectory && (File(byName, "release").isFile || hasUsableRuntimeBinary(byName))) {
                    return byName
                }
            }
        }

        // First check standard runtime root subdirectories matching requiredMajor (no bionic filename gate)
        searchDirs.forEach { root ->
            if (!root.isDirectory) return@forEach
            if (File(root, "release").isFile && hasUsableRuntimeBinary(root)) {
                val major = runCatching { parseJavaMajorFromRelease(File(root, "release").readText()) }.getOrNull()
                if (major == requiredMajor) return root
            }
            findInstalledRuntime(root, requiredMajor)?.let { found ->
                if (hasUsableRuntimeBinary(found) || File(found, "release").isFile) {
                    return found
                }
            }
        }

        // Next accept any local Cubiq runtime dir that has libjli.so, libjvm.so, or bin/java
        searchDirs.forEach { root ->
            if (!root.isDirectory) return@forEach
            val childCandidates = root.listFiles()
                .orEmpty()
                .filter { it.isDirectory }
                .sortedBy { it.name.lowercase(Locale.ROOT) }
            // Prefer subdirectories whose name matches major, otherwise any usable runtime dir
            childCandidates.firstOrNull { dir ->
                val lower = dir.name.lowercase(Locale.ROOT)
                (lower.contains("internal-$requiredMajor") || lower.contains("internal$requiredMajor") ||
                    lower.contains("jre$requiredMajor") || lower.contains("jre-$requiredMajor") ||
                    lower.contains("java$requiredMajor") || lower.contains("java-$requiredMajor")) &&
                    hasUsableRuntimeBinary(dir)
            }?.let { return it }
            childCandidates.firstOrNull { dir -> hasUsableRuntimeBinary(dir) }?.let { return it }
        }

        // Finally check if any searchDir itself holds bundled libjli.so / libjvm.so / bin/java (e.g. jniLibs / nativeLibraryDir)
        return searchDirs.firstOrNull { dir -> hasUsableRuntimeBinary(dir) }
    }

    /**
     * Produces a clear, non-blocking console/status explanation when no local JVM binary is on disk.
     */
    fun describeMissingRuntimeNote(
        requiredMajor: Int,
        abi: String,
        searchDirs: List<File>
    ): String {
        val checked = searchDirs.take(4).joinToString(", ") { it.absolutePath }
        return "No local OpenJDK $requiredMajor ($abi) runtime binary (libjli.so, libjvm.so, or bin/java) " +
            "was found yet. Checked: $checked. Connect to the internet and tap Retry for automatic install, " +
            "or use Java Advanced → Manual Import."
    }

    /**
     * Filters GitHub Releases API JSON for Android OpenJDK assets matching [requiredMajor] and [abi].
     * Mirrors Cubiq-Launcher / ZalithLauncher2 / PojavLauncherTeam conventions:
     * - Supports `.tar.xz`, `.tar.gz`, `.tgz`, and `.zip` archives natively (pure Java `org.tukaani:xz`).
     * - Automatically pairs split `universal.tar.xz` + `bin-<arch>.tar.xz` assets inside the same release.
     * - Strictly rejects desktop glibc / GNU / Adoptium / Temurin builds.
     */
    fun parseGitHubReleaseAssets(
        jsonArrayText: String,
        requiredMajor: Int,
        abi: String = deviceAbi()
    ): List<JreCandidate> {
        val releases = runCatching { JSONArray(jsonArrayText) }.getOrNull() ?: return emptyList()
        val matches = mutableListOf<JreCandidate>()
        val cubiqArch = cubiqArchFor(abi)

        for (i in 0 until releases.length()) {
            val release = releases.optJSONObject(i) ?: continue
            if (release.optBoolean("draft", false)) continue
            val tag = release.optString("tag_name", "")
            val releaseName = release.optString("name", "")
            val assets = release.optJSONArray("assets") ?: continue

            var universalName: String? = null
            var universalUrl: String? = null
            var universalSha256: String? = null
            var splitBinName: String? = null
            var splitBinUrl: String? = null
            var splitBinSha256: String? = null

            val releaseMeta = "${tag.lowercase(Locale.ROOT)} ${releaseName.lowercase(Locale.ROOT)}"

            for (j in 0 until assets.length()) {
                val asset = assets.optJSONObject(j) ?: continue
                val fileName = asset.optString("name", "")
                val url = asset.optString("browser_download_url", "")
                if (!url.startsWith("https://") || fileName.isBlank()) continue

                val lower = fileName.lowercase(Locale.ROOT)
                if (!isExtractableArchiveName(lower)) continue

                // Strictly skip desktop glibc / GNU / non-Android builds
                if (lower.contains("ios") || lower.contains("win") || lower.contains("mac") ||
                    lower.contains("darwin") || lower.contains("osx") ||
                    lower.contains("glibc") || lower.contains("linux-gnu") ||
                    lower.contains("musl") || lower.contains("adoptium") ||
                    lower.contains("temurin") || lower.contains("desktop")
                ) continue

                val rawDigest = asset.optString("digest", "").trim()
                val sha256 = rawDigest.removePrefix("sha256:").takeIf {
                    rawDigest.startsWith("sha256:", ignoreCase = true) && it.length == 64
                }

                // Detect Cubiq / Zalith split archives inside this release
                val isSplitUniversal = lower.matches(Regex("""^universal\.(tar\.xz|tar\.gz|tgz|zip)$"""))
                val isSplitBin = lower.matches(Regex("""^bin-${Regex.escape(cubiqArch)}\.(tar\.xz|tar\.gz|tgz|zip)$"""))
                val isAnySplitBin = lower.startsWith("bin-") &&
                    (lower.endsWith(".tar.xz") || lower.endsWith(".tar.gz") || lower.endsWith(".tgz") || lower.endsWith(".zip"))

                if (isSplitUniversal) {
                    if (matchesJavaMajor("$lower $releaseMeta", requiredMajor)) {
                        if (universalUrl == null || lower.endsWith(".tar.xz")) {
                            universalName = fileName
                            universalUrl = url
                            universalSha256 = sha256
                        }
                    }
                    continue
                }
                if (isSplitBin) {
                    if (matchesJavaMajor("$lower $releaseMeta", requiredMajor)) {
                        if (splitBinUrl == null || lower.endsWith(".tar.xz")) {
                            splitBinName = fileName
                            splitBinUrl = url
                            splitBinSha256 = sha256
                        }
                    }
                    continue
                }
                if (isAnySplitBin) continue

                val fileMentionsAnyMajor = Regex("""(?:^|[^0-9])(jre|jdk|java|openjdk)[-_.]?\d+(?:[^0-9]|$)""").containsMatchIn(lower)
                val majorOk = if (fileMentionsAnyMajor) {
                    matchesJavaMajor(lower, requiredMajor)
                } else {
                    matchesJavaMajor("$lower $releaseMeta", requiredMajor)
                }
                if (!majorOk) continue
                if (!matchesAbiOrUniversal(lower, abi)) continue

                var score = 0
                if (matchesExactAbi(lower, abi)) score += 100
                if (lower.contains("android")) score += 40
                if (lower.contains("bionic")) score += 30
                if (lower.contains("jre")) score += 25
                if (lower.contains("release")) score += 10
                if (lower.endsWith(".zip")) score += 20
                else if (lower.endsWith(".tar.xz")) score += 18
                else if (lower.endsWith(".tar.gz") || lower.endsWith(".tgz")) score += 15

                matches.add(
                    JreCandidate(
                        sourceLabel = "Pojav/Cubiq Releases ($tag)",
                        url = url,
                        fileName = fileName,
                        priority = score,
                        expectedSha256 = sha256
                    )
                )
            }

            // Pair complete Cubiq/Zalith split release (`universal.*` + `bin-<arch>.*`)
            if (universalUrl != null && universalName != null && splitBinUrl != null && splitBinName != null) {
                matches.add(
                    JreCandidate(
                        sourceLabel = "Cubiq/Zalith Split ($tag)",
                        url = universalUrl,
                        fileName = universalName,
                        priority = 220,
                        expectedSha256 = universalSha256,
                        companionUrl = splitBinUrl,
                        companionFileName = splitBinName,
                        companionExpectedSha256 = splitBinSha256
                    )
                )
            }
        }
        return matches.distinctBy { "${it.url}|${it.companionUrl.orEmpty()}" }.sortedByDescending { it.priority }
    }

    fun isExtractableArchiveName(lowerName: String): Boolean =
        lowerName.endsWith(".zip") ||
            lowerName.endsWith(".tar.gz") ||
            lowerName.endsWith(".tgz") ||
            lowerName.endsWith(".tar.xz")

    private fun matchesJavaMajor(text: String, major: Int): Boolean {
        val patterns = when (major) {
            8 -> listOf(
                Regex("""(?:^|[^0-9])(jre|jdk|java|openjdk)[-_.]?8(?:[^0-9]|$)"""),
                Regex("""(?:^|[^0-9])1\.8(?:[^0-9]|$)""")
            )
            else -> listOf(
                Regex("""(?:^|[^0-9])(jre|jdk|java|openjdk)[-_.]?$major(?:[^0-9]|$)"""),
                Regex("""(?:^|[^0-9])v?$major(?:\.\d+)+(?:[^0-9]|$)""")
            )
        }
        return patterns.any { it.containsMatchIn(text) }
    }

    private fun matchesExactAbi(lowerName: String, abi: String): Boolean {
        return when (abi.lowercase(Locale.ROOT)) {
            "arm64-v8a", "arm64", "aarch64" ->
                lowerName.contains("arm64") || lowerName.contains("aarch64")
            "armeabi-v7a", "arm", "arm32", "armv7" ->
                (lowerName.contains("armeabi") || lowerName.contains("arm32") || lowerName.contains("armv7") ||
                    Regex("""(?:^|[^a-z0-9])arm(?:[^a-z0-96]|$)""").containsMatchIn(lowerName)) &&
                    !lowerName.contains("arm64") && !lowerName.contains("aarch64")
            "x86_64", "x64", "amd64" ->
                lowerName.contains("x86_64") || lowerName.contains("x64") || lowerName.contains("amd64")
            "x86", "i386", "i686" ->
                (lowerName.contains("i386") || lowerName.contains("i686") ||
                    Regex("""(?:^|[^a-z0-9])x86(?:[^_0-9]|$)""").containsMatchIn(lowerName)) &&
                    !lowerName.contains("x86_64")
            else -> false
        }
    }

    private fun matchesAbiOrUniversal(lowerName: String, abi: String): Boolean {
        if (matchesExactAbi(lowerName, abi)) return true
        val mentionsOtherArch = lowerName.contains("arm64") || lowerName.contains("aarch64") ||
            lowerName.contains("armeabi") || lowerName.contains("arm32") || lowerName.contains("armv7") ||
            lowerName.contains("x86_64") || lowerName.contains("x64") || lowerName.contains("amd64") ||
            lowerName.contains("i386") || lowerName.contains("i686") ||
            Regex("""(?:^|[^a-z0-9])(arm|x86)(?:[^a-z0-9]|$)""").containsMatchIn(lowerName)
        return !mentionsOtherArch || lowerName.contains("universal") || lowerName.contains("all")
    }

    /**
     * Builds ordered HTTPS runtime candidates using Cubiq/Zalith/PojavLauncherTeam endpoints ONLY.
     * No Adoptium/Temurin desktop glibc fallback is used.
     */
    fun resolveCandidates(
        requiredMajor: Int,
        abi: String = deviceAbi(),
        customMirrorBaseUrl: String = "",
        log: (String) -> Unit = ::emitLog
    ): List<JreCandidate> {
        val candidates = mutableListOf<JreCandidate>()
        val arch = cubiqArchFor(abi)

        // 1. Optional custom HTTPS mirror (supports Cubiq split `.tar.xz` pair and single archive layouts)
        val base = customMirrorBaseUrl.trim().trimEnd('/')
        if (base.startsWith("https://")) {
            candidates.add(
                JreCandidate(
                    sourceLabel = "Custom Mirror (Split)",
                    url = "$base/jre-$requiredMajor/universal.tar.xz",
                    fileName = "universal.tar.xz",
                    priority = 520,
                    companionUrl = "$base/jre-$requiredMajor/bin-$arch.tar.xz",
                    companionFileName = "bin-$arch.tar.xz"
                )
            )
            candidates.add(JreCandidate("Custom Mirror", "$base/jre$requiredMajor-$arch.tar.xz", "jre$requiredMajor-$arch.tar.xz", 510))
            candidates.add(JreCandidate("Custom Mirror", "$base/jre$requiredMajor-$abi.zip", "jre$requiredMajor-$abi.zip", 500))
            candidates.add(JreCandidate("Custom Mirror", "$base/jre$requiredMajor-$arch.tar.gz", "jre$requiredMajor-$arch.tar.gz", 490))
            candidates.add(JreCandidate("Custom Mirror", "$base/jre$requiredMajor-$abi.tar.gz", "jre$requiredMajor-$abi.tar.gz", 480))
        }

        // 2. Official PojavLauncherTeam/android-openjdk-build-multiarch GitHub Releases API
        //    (upstream Android OpenJDK source used by Cubiq-Launcher & ZalithLauncher2)
        log("[JRE] Querying PojavLauncherTeam/Cubiq Android OpenJDK Releases API: $GITHUB_RELEASES_API")
        fetchApiJson(GITHUB_RELEASES_API, "application/vnd.github+json", log)?.let { json ->
            val ghAssets = parseGitHubReleaseAssets(json, requiredMajor, abi)
            if (ghAssets.isNotEmpty()) {
                log("[JRE] Found ${ghAssets.size} Android OpenJDK asset(s) for Java $requiredMajor ($abi / $arch)")
                candidates.addAll(ghAssets)
            } else {
                log("[JRE] No matching Android OpenJDK $requiredMajor ($abi / $arch) release asset found on $POJAV_RELEASES_PAGE_URL")
            }
        }

        return candidates.distinctBy { "${it.url}|${it.companionUrl.orEmpty()}" }
    }

    /**
     * Automatically repairs any broken/partial runtime entries in [runtimesRoot], then returns a
     * verified healthy local runtime, unpacks bundled Cubiq/Zalith APK assets if present, or
     * downloads & installs one via [resolveCandidates] into `Internal-<major>`.
     */
    suspend fun ensureOrRepairRuntime(
        runtimesRoot: File,
        cacheDir: File,
        requiredMajor: Int,
        customMirrorBaseUrl: String = "",
        additionalSearchDirs: List<File> = emptyList(),
        selectedRuntimeName: String = "",
        forceRepairRuntimeDir: File? = null,
        assetManager: AssetManager? = null,
        onProgress: (DownloadProgress) -> Unit,
        onLog: ((String) -> Unit)? = null
    ): Result<File> = withContext(Dispatchers.IO) {
        val log: (String) -> Unit = { line ->
            emitLog(line)
            onLog?.invoke(line)
        }
        val abi = deviceAbi()
        runtimesRoot.mkdirs()
        val managedRoots = (listOf(runtimesRoot) + additionalSearchDirs.filter {
            !it.path.startsWith("/data/app") && !it.path.startsWith("/system")
        }).distinctBy { runCatching { it.canonicalPath }.getOrDefault(it.absolutePath) }

        if (forceRepairRuntimeDir != null) {
            val wiped = wipeBrokenRuntime(forceRepairRuntimeDir, managedRoots)
            log("[Repair] Force-repaired broken runtime '${forceRepairRuntimeDir.name}' (deleted=$wiped)")
        }

        // Automatically detect and wipe ONLY broken/partial runtime folders under runtimesRoot
        val brokenEntries = findBrokenRuntimeEntries(runtimesRoot, abi)
        brokenEntries.forEach { (dir, reason) ->
            val wiped = wipeBrokenRuntime(dir, listOf(runtimesRoot))
            log("[Repair] Removing broken runtime '${dir.name}': $reason (deleted=$wiped)")
        }

        val allSearchDirs = (listOf(runtimesRoot) + additionalSearchDirs).distinctBy {
            runCatching { it.canonicalPath }.getOrDefault(it.absolutePath)
        }

        // Check for an existing healthy runtime across local/Cubiq directories (`Internal-<major>`, `jre-<major>`, etc.)
        val existingHealthy = findLocalCubiqRuntime(allSearchDirs, requiredMajor, selectedRuntimeName)
            ?.takeIf { dir ->
                val isBundledNative = additionalSearchDirs.any { it.absolutePath == dir.absolutePath }
                val issue = isRuntimeDirCorruptOrPartial(dir, abi)
                if (issue != null && !isBundledNative) {
                    val wiped = wipeBrokenRuntime(dir, managedRoots)
                    log("[Repair] Detected corrupt runtime '${dir.name}': $issue (deleted=$wiped)")
                    false
                } else {
                    issue == null
                }
            }
        if (existingHealthy != null) {
            log("[JRE] Verified healthy runtime: ${existingHealthy.absolutePath}")
            return@withContext Result.success(existingHealthy)
        }

        ensureRuntimeInstalled(
            runtimesRoot = runtimesRoot,
            cacheDir = cacheDir,
            requiredMajor = requiredMajor,
            customMirrorBaseUrl = customMirrorBaseUrl,
            additionalSearchDirs = additionalSearchDirs,
            assetManager = assetManager,
            onProgress = onProgress,
            onLog = onLog
        )
    }

    /**
     * Unpacks bundled Cubiq/Zalith runtime archives from APK assets (`assets/runtimes/jre-<major>/`,
     * `assets/runtimes/Internal-<major>/`, or `assets/runtimes/<major>/`) into `runtimesRoot/Internal-<major>/`.
     * Supports both Cubiq split pairs (`universal.tar.xz` + `bin-<arch>.tar.xz`) and single archives.
     */
    fun unpackBundledAssetRuntime(
        assetManager: AssetManager,
        runtimesRoot: File,
        cacheDir: File,
        requiredMajor: Int,
        abi: String = deviceAbi(),
        onProgress: (DownloadProgress) -> Unit = {},
        log: (String) -> Unit = ::emitLog
    ): File? {
        val arch = cubiqArchFor(abi)
        val folderCandidates = listOf(
            "$RUNTIME_ASSETS_BASE_DIR/jre-$requiredMajor",
            "$RUNTIME_ASSETS_BASE_DIR/${cubiqRuntimeDirName(requiredMajor)}",
            "$RUNTIME_ASSETS_BASE_DIR/$requiredMajor"
        )
        val stagingDir = File(cacheDir, "elder_asset_stage_$requiredMajor")
        val targetDir = File(runtimesRoot, cubiqRuntimeDirName(requiredMajor))

        for (assetDir in folderCandidates) {
            val entries = runCatching { assetManager.list(assetDir)?.toList().orEmpty() }.getOrDefault(emptyList())
            if (entries.isEmpty()) continue

            val universalName = entries.firstOrNull {
                it.lowercase(Locale.ROOT).matches(Regex("""^universal\.(tar\.xz|tar\.gz|tgz|zip)$"""))
            }
            val binName = entries.firstOrNull {
                it.lowercase(Locale.ROOT).matches(Regex("""^bin-${Regex.escape(arch)}\.(tar\.xz|tar\.gz|tgz|zip)$"""))
            }
            val singleName = entries.firstOrNull {
                val lower = it.lowercase(Locale.ROOT)
                isExtractableArchiveName(lower) && !lower.startsWith("universal.") && !lower.startsWith("bin-")
            }

            if (universalName == null && singleName == null) continue
            if (universalName != null && binName == null) {
                log("[JRE] Bundled asset $assetDir has $universalName but is missing bin-$arch.*; skipping.")
                continue
            }

            val tempPrimary = File(cacheDir, "elder_asset_primary_${requiredMajor}_${universalName ?: singleName}")
            val tempCompanion = binName?.let { File(cacheDir, "elder_asset_bin_${requiredMajor}_$it") }
            try {
                if (stagingDir.exists()) stagingDir.deleteRecursively()
                stagingDir.mkdirs()

                val primaryName = universalName ?: singleName!!
                onProgress(
                    DownloadProgress(
                        phase = DownloadPhase.EXTRACTING_JRE,
                        currentFile = "Unpacking bundled $primaryName…",
                        fraction = 0.25f
                    )
                )
                assetManager.open("$assetDir/$primaryName").use { input ->
                    BufferedOutputStream(tempPrimary.outputStream(), IO_BUFFER_BYTES).use { output ->
                        input.copyTo(output, IO_BUFFER_BYTES)
                    }
                }
                extractRuntimeArchive(tempPrimary, stagingDir, primaryName) { count, entry ->
                    if (count <= 3 || count % 50 == 0) {
                        onProgress(
                            DownloadProgress(
                                phase = DownloadPhase.EXTRACTING_JRE,
                                currentFile = entry,
                                filesDone = count,
                                fraction = (0.25f + (count.coerceAtMost(400) / 400f) * 0.40f).coerceAtMost(0.65f)
                            )
                        )
                    }
                }

                if (binName != null && tempCompanion != null) {
                    onProgress(
                        DownloadProgress(
                            phase = DownloadPhase.EXTRACTING_JRE,
                            currentFile = "Unpacking bundled $binName…",
                            fraction = 0.68f
                        )
                    )
                    assetManager.open("$assetDir/$binName").use { input ->
                        BufferedOutputStream(tempCompanion.outputStream(), IO_BUFFER_BYTES).use { output ->
                            input.copyTo(output, IO_BUFFER_BYTES)
                        }
                    }
                    extractRuntimeArchive(tempCompanion, stagingDir, binName) { count, entry ->
                        if (count <= 3 || count % 50 == 0) {
                            onProgress(
                                DownloadProgress(
                                    phase = DownloadPhase.EXTRACTING_JRE,
                                    currentFile = entry,
                                    filesDone = count,
                                    fraction = (0.68f + (count.coerceAtMost(300) / 300f) * 0.27f).coerceAtMost(0.95f)
                                )
                            )
                        }
                    }
                }

                val check = validateExtractedRuntime(stagingDir, abi)
                if (!check.isValid) {
                    log("[JRE] Bundled asset validation failed ($assetDir): ${check.errorMessage}")
                    continue
                }
                if (targetDir.exists()) targetDir.deleteRecursively()
                if (!stagingDir.renameTo(targetDir)) {
                    stagingDir.copyRecursively(targetDir, overwrite = true)
                    stagingDir.deleteRecursively()
                }
                ensureRuntimePermissions(targetDir)
                log("[JRE] Unpacked bundled Cubiq runtime into ${targetDir.absolutePath} from assets/$assetDir")
                return targetDir
            } catch (err: Exception) {
                log("[Error] Failed unpacking bundled runtime from assets/$assetDir: ${err.localizedMessage ?: err::class.java.simpleName}")
            } finally {
                stagingDir.deleteRecursively()
                if (tempPrimary.exists()) tempPrimary.delete()
                tempCompanion?.let { if (it.exists()) it.delete() }
            }
        }
        return null
    }

    private fun archiveExtensionFor(fileName: String): String {
        val lower = fileName.lowercase(Locale.ROOT)
        return when {
            lower.endsWith(".tar.xz") -> "tar.xz"
            lower.endsWith(".tar.gz") -> "tar.gz"
            lower.endsWith(".tgz") -> "tgz"
            else -> "zip"
        }
    }

    private fun downloadArchiveFile(
        url: String,
        displayFileName: String,
        sourceLabel: String,
        archiveFile: File,
        expectedSha1: String?,
        expectedSha256: String?,
        progressStart: Float,
        progressEnd: Float,
        onProgress: (DownloadProgress) -> Unit,
        log: (String) -> Unit
    ): String {
        var keepArchiveForResume = false
        try {
            val existingBytes = if (archiveFile.isFile) archiveFile.length() else 0L
            var session = openFollowingRedirects(url, "*/*", log, rangeStartBytes = existingBytes)
            if (session.statusCode == 416 && existingBytes > 0L) {
                session.connection.disconnect()
                archiveFile.delete()
                log("[JRE] Server returned HTTP 416; restarting full download for $displayFileName")
                session = openFollowingRedirects(url, "*/*", log, rangeStartBytes = 0L)
            }
            try {
                if (session.statusCode !in 200..299) {
                    val detail = readErrorSnippet(session.connection)
                    throw IOException("$sourceLabel returned HTTP ${session.statusCode} for ${session.finalUrl}$detail")
                }

                val isResumed = session.statusCode == 206 && existingBytes > 0L
                val startOffset = if (isResumed) existingBytes else 0L
                if (isResumed) {
                    log("[JRE] Resuming $displayFileName from ${existingBytes / (1024 * 1024)} MB (HTTP 206)")
                }

                val contentType = session.connection.contentType.orEmpty().lowercase(Locale.ROOT)
                val totalBytes = parseTotalBytesFromResponse(session.connection, startOffset)
                val startMs = System.currentTimeMillis().coerceAtLeast(1L)
                var downloaded = startOffset
                var sessionBytes = 0L
                var lastEmit = 0L
                val buf = ByteArray(IO_BUFFER_BYTES)

                keepArchiveForResume = true
                BufferedInputStream(session.connection.inputStream, IO_BUFFER_BYTES).use { input ->
                    BufferedOutputStream(FileOutputStream(archiveFile, isResumed), IO_BUFFER_BYTES).use { output ->
                        while (true) {
                            val read = input.read(buf)
                            if (read < 0) break
                            output.write(buf, 0, read)
                            downloaded += read
                            sessionBytes += read
                            val now = System.currentTimeMillis()
                            if (now - lastEmit >= 140L) {
                                lastEmit = now
                                val elapsedSec = ((now - startMs) / 1000.0).coerceAtLeast(0.1)
                                val speed = (sessionBytes / elapsedSec).toLong()
                                val frac = if (totalBytes > 0L) {
                                    val ratio = (downloaded.toDouble() / totalBytes.toDouble()).toFloat().coerceIn(0f, 1f)
                                    progressStart + ratio * (progressEnd - progressStart)
                                } else {
                                    (progressStart + progressEnd) / 2f
                                }
                                onProgress(
                                    DownloadProgress(
                                        phase = DownloadPhase.JRE,
                                        currentFile = displayFileName,
                                        bytesDownloaded = downloaded,
                                        totalBytes = totalBytes,
                                        speedBytesPerSec = speed,
                                        fraction = frac,
                                        activeWorkers = 1,
                                        etaSeconds = MojangAutoDownloader.computeEtaSeconds(downloaded, totalBytes, speed)
                                    )
                                )
                            }
                        }
                        output.flush()
                    }
                }

                keepArchiveForResume = false
                if (contentType.contains("text/html") || archiveFile.length() < 4_096L) {
                    throw IOException("Server returned non-archive response (${archiveFile.length()} bytes) from ${session.finalUrl}")
                }

                if (expectedSha1 != null || expectedSha256 != null) {
                    onProgress(
                        DownloadProgress(
                            phase = DownloadPhase.EXTRACTING_JRE,
                            currentFile = "Verifying checksum for $displayFileName…",
                            fraction = progressEnd
                        )
                    )
                    if (!verifyArchiveDigest(archiveFile, expectedSha1, expectedSha256)) {
                        throw IOException("Checksum mismatch for $displayFileName; archive discarded.")
                    }
                    log("[JRE] Checksum verified for $displayFileName")
                }

                return session.finalUrl
            } finally {
                session.connection.disconnect()
            }
        } catch (err: Exception) {
            if (!keepArchiveForResume && archiveFile.exists()) archiveFile.delete()
            throw err
        }
    }

    /**
     * Ensures a compatible OpenJDK runtime is installed for [requiredMajor] into `Internal-<major>`.
     * Checks local Cubiq dirs -> bundled APK assets -> custom HTTPS mirror -> PojavLauncherTeam
     * GitHub Releases API (`.tar.xz`, `.tar.gz`, `.tgz`, `.zip`, and split `universal` + `bin-<arch>` pairs).
     * Never falls back to Adoptium desktop glibc builds.
     */
    suspend fun ensureRuntimeInstalled(
        runtimesRoot: File,
        cacheDir: File,
        requiredMajor: Int,
        customMirrorBaseUrl: String = "",
        additionalSearchDirs: List<File> = emptyList(),
        assetManager: AssetManager? = null,
        onProgress: (DownloadProgress) -> Unit,
        onLog: ((String) -> Unit)? = null
    ): Result<File> = withContext(Dispatchers.IO) {
        val log: (String) -> Unit = { line ->
            emitLog(line)
            onLog?.invoke(line)
        }

        runCatching {
            runtimesRoot.mkdirs()
            cacheDir.mkdirs()
            val abi = deviceAbi()
            val allSearchDirs = (listOf(runtimesRoot) + additionalSearchDirs).distinctBy {
                runCatching { it.canonicalPath }.getOrDefault(it.absolutePath)
            }
            findLocalCubiqRuntime(allSearchDirs, requiredMajor)?.let { existing ->
                log("[JRE] Using local/Cubiq runtime: ${existing.absolutePath}")
                return@runCatching existing
            }

            // Mirror Cubiq/Zalith UnpackJreTask: unpack bundled assets/runtimes/ if packaged in APK
            if (assetManager != null) {
                unpackBundledAssetRuntime(
                    assetManager = assetManager,
                    runtimesRoot = runtimesRoot,
                    cacheDir = cacheDir,
                    requiredMajor = requiredMajor,
                    abi = abi,
                    onProgress = onProgress,
                    log = log
                )?.let { unpacked ->
                    return@runCatching unpacked
                }
            }

            onProgress(
                DownloadProgress(
                    phase = DownloadPhase.JRE,
                    currentFile = "Resolving Pojav/Cubiq OpenJDK $requiredMajor ($abi)…",
                    fraction = 0.02f
                )
            )

            val candidates = resolveCandidates(requiredMajor, abi, customMirrorBaseUrl, log)
            val errors = mutableListOf<String>()

            if (candidates.isEmpty()) {
                throw IOException(describeMissingRuntimeNote(requiredMajor, abi, allSearchDirs))
            }

            val targetDir = File(runtimesRoot, cubiqRuntimeDirName(requiredMajor))

            for ((index, candidate) in candidates.withIndex()) {
                val primaryExt = archiveExtensionFor(candidate.fileName)
                val primaryHash = Integer.toHexString(candidate.url.hashCode())
                val primaryFile = File(cacheDir, "elder_jre_${requiredMajor}_${primaryHash}.$primaryExt")
                val companionFile = candidate.companionUrl?.let { cUrl ->
                    val cExt = archiveExtensionFor(candidate.companionFileName ?: "bin.tar.xz")
                    File(cacheDir, "elder_jre_bin_${requiredMajor}_${Integer.toHexString(cUrl.hashCode())}.$cExt")
                }
                val stagingDir = File(cacheDir, "elder_jre_stage_${requiredMajor}")

                log("[JRE] Attempting (${index + 1}/${candidates.size}) ${candidate.sourceLabel}: ${candidate.url}")
                onProgress(
                    DownloadProgress(
                        phase = DownloadPhase.JRE,
                        currentFile = "${candidate.sourceLabel} • ${candidate.fileName}",
                        fraction = 0.04f,
                        activeWorkers = 1
                    )
                )

                var succeeded = false
                var downloadsComplete = false
                try {
                    val primaryEnd = if (candidate.isSplitPair) 0.50f else 0.84f
                    val primaryFinalUrl = downloadArchiveFile(
                        url = candidate.url,
                        displayFileName = candidate.fileName,
                        sourceLabel = candidate.sourceLabel,
                        archiveFile = primaryFile,
                        expectedSha1 = candidate.expectedSha1,
                        expectedSha256 = candidate.expectedSha256,
                        progressStart = 0.04f,
                        progressEnd = primaryEnd,
                        onProgress = onProgress,
                        log = log
                    )

                    val companionFinalUrl = if (candidate.isSplitPair && companionFile != null) {
                        val cUrl = candidate.companionUrl!!
                        val cName = candidate.companionFileName!!
                        log("[JRE] Downloading split companion binary archive: $cUrl")
                        downloadArchiveFile(
                            url = cUrl,
                            displayFileName = cName,
                            sourceLabel = candidate.sourceLabel,
                            archiveFile = companionFile,
                            expectedSha1 = null,
                            expectedSha256 = candidate.companionExpectedSha256,
                            progressStart = 0.50f,
                            progressEnd = 0.84f,
                            onProgress = onProgress,
                            log = log
                        )
                    } else null
                    downloadsComplete = true

                    // Pre-validate .zip header & entries BEFORE extracting (skip for .tar.gz / .tar.xz)
                    if (!candidate.isSplitPair && !detectGzipMagic(primaryFile) && !detectXzMagic(primaryFile)) {
                        val zipCheck = validateZipArchive(primaryFile)
                        if (!zipCheck.isValid) {
                            throw IOException(zipCheck.errorMessage ?: "Invalid .zip archive: ${candidate.fileName}")
                        }
                    }

                    onProgress(
                        DownloadProgress(
                            phase = DownloadPhase.EXTRACTING_JRE,
                            currentFile = "Unpacking & verifying ${candidate.fileName}…",
                            fraction = 0.85f
                        )
                    )

                    if (stagingDir.exists()) stagingDir.deleteRecursively()
                    stagingDir.mkdirs()

                    extractRuntimeArchive(primaryFile, stagingDir, primaryFinalUrl) { count, entry ->
                        if (count <= 3 || count % 50 == 0) {
                            onProgress(
                                DownloadProgress(
                                    phase = DownloadPhase.EXTRACTING_JRE,
                                    currentFile = entry,
                                    filesDone = count,
                                    fraction = (0.85f + (count.coerceAtMost(500) / 500f) * 0.07f).coerceAtMost(0.92f)
                                )
                            )
                        }
                    }

                    if (companionFile != null && companionFinalUrl != null) {
                        onProgress(
                            DownloadProgress(
                                phase = DownloadPhase.EXTRACTING_JRE,
                                currentFile = "Unpacking ${candidate.companionFileName}…",
                                fraction = 0.92f
                            )
                        )
                        extractRuntimeArchive(companionFile, stagingDir, companionFinalUrl) { count, entry ->
                            if (count <= 3 || count % 50 == 0) {
                                onProgress(
                                    DownloadProgress(
                                        phase = DownloadPhase.EXTRACTING_JRE,
                                        currentFile = entry,
                                        filesDone = count,
                                        fraction = (0.92f + (count.coerceAtMost(300) / 300f) * 0.05f).coerceAtMost(0.97f)
                                    )
                                )
                            }
                        }
                    }

                    val stageValidation = validateExtractedRuntime(stagingDir, abi)
                    if (!stageValidation.isValid) {
                        throw IOException(stageValidation.errorMessage ?: "Incompatible JRE archive: ${candidate.fileName}")
                    }

                    // Promote validated Android Bionic runtime into runtimes/Internal-<major>
                    if (targetDir.exists()) targetDir.deleteRecursively()
                    if (!stagingDir.renameTo(targetDir)) {
                        stagingDir.copyRecursively(targetDir, overwrite = true)
                        stagingDir.deleteRecursively()
                    }
                    ensureRuntimePermissions(targetDir)

                    succeeded = true
                    log("[JRE] Verified & installed ${targetDir.name} (OpenJDK $requiredMajor) from ${candidate.sourceLabel}")
                    return@runCatching targetDir
                } catch (err: Exception) {
                    stagingDir.deleteRecursively()
                    val msg = err.localizedMessage ?: err::class.java.simpleName
                    log("[Error] Mirror failed (${candidate.sourceLabel}) [${candidate.url}]: $msg")
                    errors.add("${candidate.sourceLabel}: $msg")
                } finally {
                    stagingDir.deleteRecursively()
                    if (succeeded || downloadsComplete) {
                        if (primaryFile.exists()) primaryFile.delete()
                        companionFile?.let { if (it.exists()) it.delete() }
                    }
                }
            }

            val summary = if (errors.isEmpty()) "No compatible Pojav/Cubiq Android OpenJDK assets found" else errors.take(3).joinToString(" • ")
            throw IOException(
                "Could not install Android OpenJDK $requiredMajor ($abi) from PojavLauncherTeam/Cubiq releases. $summary. " +
                    "Configure an HTTPS mirror or import an Android OpenJDK runtime archive in Java Advanced Settings → Optional Offline / Manual Import."
            )
        }
    }

    private fun fetchApiJson(url: String, accept: String, log: (String) -> Unit): String? {
        return try {
            val session = openFollowingRedirects(url, accept, log)
            try {
                if (session.statusCode !in 200..299) {
                    val detail = readErrorSnippet(session.connection)
                    log("[JRE] API lookup returned HTTP ${session.statusCode} for ${session.finalUrl}$detail")
                    null
                } else {
                    session.connection.inputStream.bufferedReader().use { it.readText() }
                }
            } finally {
                session.connection.disconnect()
            }
        } catch (err: Exception) {
            log("[JRE] API lookup failed for $url: ${err.localizedMessage ?: err::class.java.simpleName}")
            null
        }
    }

    /**
     * Opens an HTTPS connection and follows HTTP 301/302/303/307/308 redirects explicitly.
     * Refuses any non-HTTPS URL or redirect target.
     */
    private fun openFollowingRedirects(
        initialUrl: String,
        accept: String,
        log: (String) -> Unit,
        rangeStartBytes: Long = 0L
    ): HttpSession {
        var currentUrl = initialUrl
        repeat(MAX_REDIRECTS) { hop ->
            if (!currentUrl.startsWith("https://")) {
                throw SecurityException("Refusing non-HTTPS URL: $currentUrl")
            }
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                requestMethod = "GET"
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Accept", accept)
                setRequestProperty("Connection", "keep-alive")
                setRequestProperty("Accept-Encoding", "identity")
                if (rangeStartBytes > 0L) {
                    setRequestProperty("Range", "bytes=$rangeStartBytes-")
                }
            }
            val code = conn.responseCode
            if (code == HttpURLConnection.HTTP_MOVED_PERM ||
                code == HttpURLConnection.HTTP_MOVED_TEMP ||
                code == HttpURLConnection.HTTP_SEE_OTHER ||
                code == 307 ||
                code == 308
            ) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank()) {
                    throw IOException("HTTP $code redirect missing Location header from $currentUrl")
                }
                val resolved = URL(URL(currentUrl), location).toString()
                if (!resolved.startsWith("https://")) {
                    throw SecurityException("Refusing non-HTTPS redirect target: $resolved")
                }
                log("[JRE] Redirect ($code, hop ${hop + 1}) -> $resolved")
                currentUrl = resolved
            } else {
                return HttpSession(conn, currentUrl, code)
            }
        }
        throw IOException("Too many redirects (>$MAX_REDIRECTS) starting from $initialUrl")
    }

    private fun parseTotalBytesFromResponse(conn: HttpURLConnection, startOffset: Long): Long {
        val contentRange = conn.getHeaderField("Content-Range")
        if (!contentRange.isNullOrBlank()) {
            val slashIdx = contentRange.lastIndexOf('/')
            if (slashIdx >= 0) {
                contentRange.substring(slashIdx + 1).trim().toLongOrNull()?.let { if (it > 0L) return it }
            }
        }
        val len = conn.contentLengthLong
        return if (len > 0L) startOffset + len else 0L
    }

    private fun readErrorSnippet(conn: HttpURLConnection): String {
        val stream = conn.errorStream ?: return ""
        return runCatching {
            val text = stream.bufferedReader().use { it.readText() }
                .replace(Regex("\\s+"), " ")
                .trim()
                .take(160)
            if (text.isNotEmpty()) " — $text" else ""
        }.getOrDefault("")
    }

    private fun extractRuntimeArchive(
        archiveFile: File,
        targetDir: File,
        sourceUrl: String,
        onEntry: (count: Int, name: String) -> Unit
    ) {
        val lowerSource = sourceUrl.lowercase(Locale.ROOT)
        val isXz = detectXzMagic(archiveFile) ||
            archiveFile.name.endsWith(".tar.xz", true) ||
            lowerSource.contains(".tar.xz")
        val isGzip = !isXz && (detectGzipMagic(archiveFile) ||
            archiveFile.name.endsWith(".tar.gz", true) ||
            archiveFile.name.endsWith(".tgz", true) ||
            lowerSource.contains(".tar.gz") ||
            lowerSource.contains(".tgz"))

        when {
            isXz -> extractTarXzSafely(archiveFile, targetDir, onEntry)
            isGzip -> extractTarGzSafely(archiveFile, targetDir, onEntry)
            else -> extractZipSafely(archiveFile, targetDir, onEntry)
        }
        flattenSingleRootDir(targetDir)

        if (!File(targetDir, "release").isFile) {
            val nestedZip = targetDir.listFiles()?.firstOrNull { it.isFile && it.extension.equals("zip", true) }
            val nestedTarXz = targetDir.listFiles()?.firstOrNull { it.isFile && it.name.endsWith(".tar.xz", true) }
            val nestedTarGz = targetDir.listFiles()?.firstOrNull {
                it.isFile && (it.name.endsWith(".tar.gz", true) || it.name.endsWith(".tgz", true))
            }
            when {
                nestedTarXz != null -> {
                    extractTarXzSafely(nestedTarXz, targetDir, onEntry)
                    nestedTarXz.delete()
                    flattenSingleRootDir(targetDir)
                }
                nestedZip != null -> {
                    extractZipSafely(nestedZip, targetDir, onEntry)
                    nestedZip.delete()
                    flattenSingleRootDir(targetDir)
                }
                nestedTarGz != null -> {
                    extractTarGzSafely(nestedTarGz, targetDir, onEntry)
                    nestedTarGz.delete()
                    flattenSingleRootDir(targetDir)
                }
            }
        }
    }

    fun detectXzMagic(file: File): Boolean = runCatching {
        file.inputStream().use { input ->
            val header = ByteArray(6)
            if (input.read(header) < 6) return@runCatching false
            header[0] == 0xFD.toByte() &&
                header[1] == 0x37.toByte() &&
                header[2] == 0x7A.toByte() &&
                header[3] == 0x58.toByte() &&
                header[4] == 0x5A.toByte() &&
                header[5] == 0x00.toByte()
        }
    }.getOrDefault(false)

    private fun detectGzipMagic(file: File): Boolean = runCatching {
        file.inputStream().use { input ->
            val b0 = input.read()
            val b1 = input.read()
            b0 == 0x1F && b1 == 0x8B
        }
    }.getOrDefault(false)

    private fun extractZipSafely(
        zipFile: File,
        destination: File,
        onEntry: (count: Int, name: String) -> Unit
    ) {
        val canonicalRoot = destination.canonicalFile
        val buffer = ByteArray(IO_BUFFER_BYTES)
        var entries = 0
        var totalBytes = 0L

        ZipInputStream(BufferedInputStream(zipFile.inputStream(), IO_BUFFER_BYTES)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (entries >= MAX_ARCHIVE_ENTRIES) {
                    throw IOException("JRE archive exceeded safe entry limit.")
                }
                val out = resolveSafeTarget(canonicalRoot, entry.name)
                if (entry.isDirectory) {
                    out.mkdirs()
                } else {
                    out.parentFile?.mkdirs()
                    BufferedOutputStream(out.outputStream(), IO_BUFFER_BYTES).use { output ->
                        while (true) {
                            val read = zis.read(buffer)
                            if (read < 0) break
                            totalBytes += read
                            if (totalBytes > MAX_TOTAL_BYTES) {
                                throw IOException("JRE archive exceeded safe extracted size limit.")
                            }
                            output.write(buffer, 0, read)
                        }
                        output.flush()
                    }
                    maybeMarkExecutable(out)
                    entries++
                    onEntry(entries, out.name)
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        if (entries == 0) throw IOException("Downloaded JRE .zip archive was empty.")
    }

    /**
     * Minimal, Zip-Slip-safe POSIX/USTAR `.tar.xz` extractor using pure-Java [XZInputStream].
     * Mirrors Cubiq-Launcher / ZalithLauncher2 / PojavLauncherTeam `.tar.xz` runtime packaging.
     */
    fun extractTarXzSafely(
        tarXzFile: File,
        destination: File,
        onEntry: (count: Int, name: String) -> Unit = { _, _ -> }
    ) {
        XZInputStream(BufferedInputStream(tarXzFile.inputStream(), IO_BUFFER_BYTES)).use { xz ->
            extractTarStreamSafely(xz, ".tar.xz", destination, onEntry)
        }
    }

    /**
     * Minimal, Zip-Slip-safe POSIX/USTAR `.tar.gz` extractor using standard JDK [GZIPInputStream].
     */
    private fun extractTarGzSafely(
        tarGzFile: File,
        destination: File,
        onEntry: (count: Int, name: String) -> Unit
    ) {
        GZIPInputStream(BufferedInputStream(tarGzFile.inputStream(), IO_BUFFER_BYTES)).use { gz ->
            extractTarStreamSafely(gz, ".tar.gz", destination, onEntry)
        }
    }

    private fun extractTarStreamSafely(
        input: InputStream,
        formatLabel: String,
        destination: File,
        onEntry: (count: Int, name: String) -> Unit
    ) {
        val canonicalRoot = destination.canonicalFile
        val header = ByteArray(512)
        val buffer = ByteArray(IO_BUFFER_BYTES)
        var entries = 0
        var totalBytes = 0L
        var pendingLongName: String? = null

        run {
            while (true) {
                val readHeader = readFully(input, header, 0, 512)
                if (readHeader == 0 || header.all { it == 0.toByte() }) break
                if (readHeader < 512) throw EOFException("Truncated tar header in JRE archive.")

                if (entries >= MAX_ARCHIVE_ENTRIES) {
                    throw IOException("JRE archive exceeded safe entry limit.")
                }

                val namePart = readNullTerminatedAscii(header, 0, 100)
                val prefixPart = readNullTerminatedAscii(header, 345, 155)
                val size = parseTarOctal(header, 124, 12)
                val typeFlag = header[156].toInt().toChar()
                val padding = ((512L - (size % 512L)) % 512L)

                if (typeFlag == 'L') {
                    val nameBytes = ByteArray(size.toInt().coerceAtMost(4096))
                    readFully(input, nameBytes, 0, nameBytes.size)
                    val remaining = size - nameBytes.size
                    if (remaining > 0) skipFully(input, remaining)
                    skipFully(input, padding)
                    pendingLongName = String(nameBytes, Charsets.UTF_8).trimEnd('\u0000')
                    continue
                }

                val rawEntryName = pendingLongName ?: if (prefixPart.isNotEmpty()) "$prefixPart/$namePart" else namePart
                pendingLongName = null

                when (typeFlag) {
                    '5' -> {
                        if (rawEntryName.isNotBlank() && rawEntryName != "./") {
                            resolveSafeTarget(canonicalRoot, rawEntryName).mkdirs()
                        }
                        if (size > 0) skipFully(input, size)
                        if (padding > 0) skipFully(input, padding)
                    }
                    '0', '\u0000' -> {
                        val out = resolveSafeTarget(canonicalRoot, rawEntryName)
                        out.parentFile?.mkdirs()
                        var remaining = size
                        BufferedOutputStream(out.outputStream(), IO_BUFFER_BYTES).use { output ->
                            while (remaining > 0) {
                                val toRead = remaining.coerceAtMost(buffer.size.toLong()).toInt()
                                val n = input.read(buffer, 0, toRead)
                                if (n < 0) throw EOFException("Truncated tar file entry: $rawEntryName")
                                output.write(buffer, 0, n)
                                remaining -= n
                                totalBytes += n
                                if (totalBytes > MAX_TOTAL_BYTES) {
                                    throw IOException("JRE archive exceeded safe extracted size limit.")
                                }
                            }
                            output.flush()
                        }
                        if (padding > 0) skipFully(input, padding)
                        maybeMarkExecutable(out)
                        entries++
                        onEntry(entries, out.name)
                    }
                    else -> {
                        // Safely skip PAX headers ('x', 'g'), symlinks ('2'), hardlinks ('1'), etc.
                        if (size > 0) skipFully(input, size)
                        if (padding > 0) skipFully(input, padding)
                    }
                }
            }
        }
        if (entries == 0) throw IOException("Downloaded JRE $formatLabel archive was empty.")
    }

    private fun resolveSafeTarget(canonicalRoot: File, entryName: String): File {
        var rel = entryName.replace('\\', '/')
        while (rel.startsWith("./")) rel = rel.removePrefix("./")
        if (rel.startsWith('/') || Regex("^[A-Za-z]:").containsMatchIn(rel)) {
            throw IOException("JRE archive contains unsafe absolute path: $entryName")
        }
        val out = File(canonicalRoot, rel).canonicalFile
        if (out.path != canonicalRoot.path && !out.path.startsWith(canonicalRoot.path + File.separator)) {
            throw IOException("JRE archive contains path traversal entry: $entryName")
        }
        return out
    }

    private fun maybeMarkExecutable(file: File) {
        val parentName = file.parentFile?.name?.lowercase(Locale.ROOT).orEmpty()
        val nameLower = file.name.lowercase(Locale.ROOT)
        if (parentName == "bin" || nameLower.endsWith(".so") || nameLower.contains(".so.") || nameLower.endsWith(".sh")) {
            runCatching { file.setReadable(true, false) }
            runCatching { file.setExecutable(true, false) }
        }
    }

    private fun readNullTerminatedAscii(buf: ByteArray, offset: Int, length: Int): String {
        var end = offset
        val limit = (offset + length).coerceAtMost(buf.size)
        while (end < limit && buf[end] != 0.toByte()) end++
        return String(buf, offset, end - offset, Charsets.UTF_8).trim()
    }

    private fun parseTarOctal(buf: ByteArray, offset: Int, length: Int): Long {
        val raw = readNullTerminatedAscii(buf, offset, length)
        if (raw.isEmpty()) return 0L
        return raw.toLongOrNull(8) ?: 0L
    }

    private fun readFully(input: InputStream, dest: ByteArray, offset: Int, length: Int): Int {
        var total = 0
        while (total < length) {
            val n = input.read(dest, offset + total, length - total)
            if (n < 0) break
            total += n
        }
        return total
    }

    private fun skipFully(input: InputStream, bytes: Long) {
        var remaining = bytes
        val scratch = ByteArray(minOf(IO_BUFFER_BYTES.toLong(), bytes.coerceAtLeast(1L)).toInt())
        while (remaining > 0L) {
            val skipped = input.skip(remaining)
            if (skipped > 0L) {
                remaining -= skipped
            } else {
                val n = input.read(scratch, 0, remaining.coerceAtMost(scratch.size.toLong()).toInt())
                if (n < 0) throw EOFException("Unexpected EOF while skipping tar padding.")
                remaining -= n
            }
        }
    }

    private fun flattenSingleRootDir(dir: File) {
        repeat(4) {
            if (File(dir, "release").isFile) return
            val children = dir.listFiles() ?: return
            if (children.size != 1 || !children[0].isDirectory) return
            val wrapped = children[0]
            wrapped.listFiles().orEmpty().forEach { item ->
                val dest = File(dir, item.name)
                if (!item.renameTo(dest)) {
                    if (item.isDirectory) {
                        item.copyRecursively(dest, overwrite = true)
                        item.deleteRecursively()
                    } else {
                        item.copyTo(dest, overwrite = true)
                        item.delete()
                    }
                }
            }
            wrapped.delete()
        }
    }

    private fun emitLog(line: String) {
        if (LoggerBridge.isLoaded()) {
            runCatching { LoggerBridge.append(line) }
        }
    }
}
