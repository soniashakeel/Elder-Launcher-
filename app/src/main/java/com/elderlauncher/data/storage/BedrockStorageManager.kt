package com.elderlauncher.data.storage

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.elderlauncher.data.model.BedrockExportResult
import com.elderlauncher.data.model.BedrockPackageType
import com.elderlauncher.data.model.BedrockStorageItem
import com.elderlauncher.data.model.BedrockWorldItem
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.URL
import java.net.URLDecoder
import javax.net.ssl.HttpsURLConnection
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Handles CurseForge download interception, package inspection/classification,
 * safe Zip-Slip-protected extraction into Bedrock's expected folders (`behavior_packs`,
 * `resource_packs`, `development_behavior_packs`, `development_resource_packs`,
 * `minecraftWorlds`, `world_templates`), world discovery, and `.mcworld` export.
 *
 * Pure filesystem helpers are kept Android-free so host JVM unit tests verify every path directly.
 */
object BedrockStorageManager {

    const val BEDROCK_ROOT_REL = "bedrock_storage"
    const val MODS_FOLDER_REL = "bedrock_storage/mods"
    const val EXPORTS_WORLDS_REL = "bedrock_storage/exports/worlds"
    const val SANDBOX_COM_MOJANG_REL = "bedrock_storage/games/com.mojang"
    const val PUBLIC_EXPORT_SUBDIR = "ElderLauncher/Exports/Worlds"

    val SUPPORTED_EXTENSIONS = setOf("mcpack", "mcaddon", "mcworld", "mctemplate", "zip")

    private const val IO_BUFFER_BYTES = 64 * 1024
    private const val MAX_ARCHIVE_ENTRIES = 12_000
    private const val MAX_SINGLE_ENTRY_BYTES = 200L * 1024 * 1024
    private const val MAX_TOTAL_ARCHIVE_BYTES = 600L * 1024 * 1024
    private const val MAX_ICON_BYTES = 1024 * 1024
    private const val MAX_MANIFEST_BYTES = 256 * 1024
    private const val MAX_DOWNLOAD_BYTES = 350L * 1024 * 1024
    private val DRIVE_PREFIX_REGEX = Regex("^[A-Za-z]:")
    private val UNSAFE_FILENAME_REGEX = Regex("[^A-Za-z0-9._\\- ()]")

    data class InspectedPackageMeta(
        val type: BedrockPackageType,
        val displayName: String,
        val description: String = "",
        val iconBytes: ByteArray? = null,
        val hasBehaviorModule: Boolean = false,
        val hasResourceModule: Boolean = false,
        val hasShaders: Boolean = false,
        val hasLevelDat: Boolean = false,
        val nestedMcpacks: List<String> = emptyList()
    )

    fun modsStagingDir(filesDir: File): File =
        File(filesDir, MODS_FOLDER_REL).apply { mkdirs() }

    fun exportsWorldsDir(filesDir: File): File =
        File(filesDir, EXPORTS_WORLDS_REL).apply { mkdirs() }

    fun sandboxComMojangDir(filesDir: File): File =
        File(filesDir, SANDBOX_COM_MOJANG_REL).apply { mkdirs() }

    /**
     * Checks whether an intercepted browser download URL / filename / Content-Disposition
     * corresponds to a supported Bedrock package format.
     */
    fun isSupportedBedrockDownload(
        url: String,
        contentDisposition: String? = null,
        mimeType: String? = null
    ): Boolean {
        val candidateName = resolveDownloadFileName(url, contentDisposition)
        val ext = candidateName.substringAfterLast('.', "").lowercase(Locale.ROOT)
        if (ext in SUPPORTED_EXTENSIONS) return true
        val lowerMime = mimeType.orEmpty().lowercase(Locale.ROOT)
        if (lowerMime.contains("mcpack") || lowerMime.contains("mcaddon") ||
            lowerMime.contains("mcworld") || lowerMime.contains("mctemplate")
        ) return true
        val lowerUrl = url.lowercase(Locale.ROOT)
        if (lowerUrl.contains("curseforge.com") || lowerUrl.contains("forgecdn.net")) {
            return lowerMime == "application/zip" ||
                lowerMime == "application/octet-stream" ||
                lowerUrl.contains("/download")
        }
        return false
    }

    /**
     * Extracts and sanitizes a download filename from `Content-Disposition` or URL path.
     */
    fun resolveDownloadFileName(
        url: String,
        contentDisposition: String? = null,
        fallbackName: String = "bedrock_pack.mcaddon"
    ): String {
        val fromDisposition = contentDisposition?.let { disp ->
            Regex("""filename\*=(?:UTF-8'')?([^;\r\n]+)""", RegexOption.IGNORE_CASE)
                .find(disp)?.groupValues?.getOrNull(1)
                ?.let { raw -> runCatching { URLDecoder.decode(raw.trim().trim('"'), "UTF-8") }.getOrDefault(raw) }
                ?: Regex("""filename\s*=\s*"?([^";\r\n]+)"?""", RegexOption.IGNORE_CASE)
                    .find(disp)?.groupValues?.getOrNull(1)
        }
        val fromUrl = runCatching {
            val cleanPath = URL(url).path
            URLDecoder.decode(cleanPath.substringAfterLast('/'), "UTF-8")
        }.getOrNull()

        val raw = listOfNotNull(fromDisposition, fromUrl)
            .map { it.replace('\\', '/').substringAfterLast('/').trim() }
            .firstOrNull { it.isNotBlank() && it != "." && it != ".." }
            ?: fallbackName

        return sanitizeFileName(raw)
    }

    fun sanitizeFileName(raw: String): String {
        val stripped = raw.replace('\\', '/').substringAfterLast('/').trim()
        val cleaned = UNSAFE_FILENAME_REGEX.replace(stripped, "_")
            .replace(Regex("_+"), "_")
            .trim(' ', '.', '_')
        return if (cleaned.isBlank()) "bedrock_pack.zip" else cleaned.take(120)
    }

    fun sanitizeFolderName(raw: String): String {
        val stripped = raw.replace('\\', '/').substringAfterLast('/').trim()
        val base = UNSAFE_FILENAME_REGEX.replace(stripped, "_")
            .replace(Regex("\\.+"), "_")
            .replace(Regex("\\s+"), " ")
            .trim(' ', '_', '-')
        return if (base.isBlank()) "bedrock_item" else base.take(64)
    }

    /**
     * Classifies a package purely from extension + inspected archive signals.
     */
    fun classifyPackage(
        fileName: String,
        hasBehaviorModule: Boolean,
        hasResourceModule: Boolean,
        hasShaders: Boolean,
        hasLevelDat: Boolean,
        nestedMcpackCount: Int
    ): BedrockPackageType {
        val ext = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
        val lowerName = fileName.lowercase(Locale.ROOT)
        return when {
            ext == "mctemplate" -> BedrockPackageType.WORLD_TEMPLATE
            ext == "mcworld" || hasLevelDat -> BedrockPackageType.WORLD
            ext == "mcaddon" || nestedMcpackCount >= 1 || (hasBehaviorModule && hasResourceModule) ->
                BedrockPackageType.ADDON_BUNDLE
            hasShaders || (hasResourceModule && lowerName.contains("shader")) || lowerName.contains("shader") ->
                BedrockPackageType.SHADER_PACK
            hasBehaviorModule -> BedrockPackageType.BEHAVIOR_PACK
            hasResourceModule -> BedrockPackageType.RESOURCE_PACK
            ext == "mcpack" -> BedrockPackageType.RESOURCE_PACK
            ext == "zip" -> BedrockPackageType.UNKNOWN
            else -> BedrockPackageType.UNKNOWN
        }
    }

    /**
     * Inspects a `.mcpack`, `.mcaddon`, `.mcworld`, `.mctemplate`, or `.zip` archive without
     * modifying disk: reads `manifest.json`, `levelname.txt`, `pack_icon.png` / `world_icon.*`,
     * and shader/level/module markers.
     */
    fun inspectPackageArchive(file: File): InspectedPackageMeta {
        val defaultName = file.nameWithoutExtension
            .replace('_', ' ')
            .replace('-', ' ')
            .trim()
            .ifBlank { file.name }
        if (!file.isFile || file.length() == 0L) {
            return InspectedPackageMeta(
                type = classifyPackage(file.name, false, false, false, false, 0),
                displayName = defaultName
            )
        }
        var hasBehavior = false
        var hasResource = false
        var hasShaders = false
        var hasLevelDat = false
        val nestedMcpacks = mutableListOf<String>()
        var manifestText: String? = null
        var levelNameText: String? = null
        var iconBytes: ByteArray? = null
        var entriesSeen = 0

        runCatching {
            ZipInputStream(BufferedInputStream(file.inputStream(), IO_BUFFER_BYTES)).use { zis ->
                var entry = zis.nextEntry
                while (entry != null && entriesSeen < MAX_ARCHIVE_ENTRIES) {
                    entriesSeen++
                    val norm = entry.name.replace('\\', '/').trimStart('/')
                    val lower = norm.lowercase(Locale.ROOT)
                    if (!entry.isDirectory && !norm.contains("../")) {
                        val depth = norm.count { it == '/' }
                        val base = lower.substringAfterLast('/')
                        when {
                            base == "level.dat" && depth <= 2 -> hasLevelDat = true
                            base == "levelname.txt" && depth <= 2 && levelNameText == null -> {
                                levelNameText = readBoundedBytes(zis, 1024)?.toString(Charsets.UTF_8)?.trim()
                            }
                            (base == "pack_icon.png" || base == "world_icon.jpeg" || base == "world_icon.png") &&
                                depth <= 2 && iconBytes == null -> {
                                iconBytes = readBoundedBytes(zis, MAX_ICON_BYTES)
                            }
                            base == "manifest.json" && depth <= 2 && manifestText == null -> {
                                manifestText = readBoundedBytes(zis, MAX_MANIFEST_BYTES)?.toString(Charsets.UTF_8)
                            }
                            lower.endsWith(".mcpack") && depth <= 1 -> {
                                nestedMcpacks.add(norm)
                            }
                            lower.contains("/shaders/") || lower.startsWith("shaders/") ||
                                lower.endsWith(".fsh") || lower.endsWith(".vsh") ||
                                lower.endsWith(".material.bin") -> {
                                hasShaders = true
                            }
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
        }

        var parsedName: String? = null
        var parsedDesc = ""
        manifestText?.let { raw ->
            runCatching {
                val root = JSONObject(raw)
                val header = root.optJSONObject("header")
                parsedName = header?.optString("name")?.takeIf { it.isNotBlank() && !it.startsWith("pack.") }
                parsedDesc = header?.optString("description")?.takeIf { it.isNotBlank() && !it.startsWith("pack.") }.orEmpty()
                val modules = root.optJSONArray("modules")
                if (modules != null) {
                    for (i in 0 until modules.length()) {
                        val mType = modules.optJSONObject(i)?.optString("type").orEmpty().lowercase(Locale.ROOT)
                        when (mType) {
                            "data", "script" -> hasBehavior = true
                            "resources" -> hasResource = true
                            "world_template" -> hasLevelDat = true
                        }
                    }
                }
            }
        }

        val type = classifyPackage(
            fileName = file.name,
            hasBehaviorModule = hasBehavior,
            hasResourceModule = hasResource,
            hasShaders = hasShaders,
            hasLevelDat = hasLevelDat,
            nestedMcpackCount = nestedMcpacks.size
        )
        val finalName = levelNameText?.takeIf { it.isNotBlank() }
            ?: parsedName
            ?: defaultName
        return InspectedPackageMeta(
            type = type,
            displayName = finalName,
            description = parsedDesc,
            iconBytes = iconBytes,
            hasBehaviorModule = hasBehavior,
            hasResourceModule = hasResource,
            hasShaders = hasShaders,
            hasLevelDat = hasLevelDat,
            nestedMcpacks = nestedMcpacks
        )
    }

    /**
     * Lists all downloaded/imported Bedrock packages inside [modsDir] with inspected metadata.
     */
    fun listDownloadedPackages(modsDir: File): List<BedrockStorageItem> {
        if (!modsDir.isDirectory) return emptyList()
        return modsDir.listFiles()
            .orEmpty()
            .filter { f -> f.isFile && f.extension.lowercase(Locale.ROOT) in SUPPORTED_EXTENSIONS }
            .sortedByDescending { it.lastModified() }
            .map { file ->
                val meta = inspectPackageArchive(file)
                BedrockStorageItem(
                    id = file.absolutePath,
                    fileName = file.name,
                    displayName = meta.displayName,
                    description = meta.description,
                    absolutePath = file.absolutePath,
                    type = meta.type,
                    sizeBytes = file.length(),
                    lastModifiedMs = file.lastModified(),
                    iconBytes = meta.iconBytes
                )
            }
    }

    /**
     * Exports/installs a downloaded package into Bedrock's expected directory structure under
     * [comMojangDir] (`behavior_packs`, `resource_packs`, `development_*`, `minecraftWorlds`,
     * or `world_templates`). Automatically splits `.mcaddon` bundles containing multiple packs.
     */
    fun exportPackageToGame(
        packageFile: File,
        comMojangDir: File,
        useDevFolders: Boolean = false
    ): BedrockExportResult {
        if (!packageFile.isFile) {
            return BedrockExportResult(false, "Package file no longer exists on disk.")
        }
        return runCatching {
            val meta = inspectPackageArchive(packageFile)
            val installed = mutableListOf<String>()

            if (meta.type == BedrockPackageType.ADDON_BUNDLE && meta.nestedMcpacks.isNotEmpty()) {
                val tempDir = File(comMojangDir.parentFile ?: packageFile.parentFile, ".addon_stage_${System.nanoTime()}")
                try {
                    tempDir.mkdirs()
                    extractZipSafely(packageFile, tempDir)
                    val innerPacks = tempDir.walkTopDown().maxDepth(3)
                        .filter { it.isFile && it.extension.lowercase(Locale.ROOT) == "mcpack" }
                        .toList()
                    innerPacks.forEach { inner ->
                        val innerRes = installSingleArchive(inner, inspectPackageArchive(inner), comMojangDir, useDevFolders)
                        installed.addAll(innerRes)
                    }
                    // Also install any top-level non-nested pack folders containing manifest.json
                    tempDir.listFiles().orEmpty().filter { it.isDirectory && File(it, "manifest.json").isFile }.forEach { subDir ->
                        val subType = classifyManifestFile(File(subDir, "manifest.json"), subDir.name)
                        val folderName = if (useDevFolders) subType.devFolderName else subType.targetFolderName
                        val targetDir = uniqueDir(File(comMojangDir, folderName), sanitizeFolderName(subDir.name))
                        subDir.copyRecursively(targetDir, overwrite = true)
                        installed.add("$folderName/${targetDir.name}")
                    }
                } finally {
                    tempDir.deleteRecursively()
                }
            } else {
                installed.addAll(installSingleArchive(packageFile, meta, comMojangDir, useDevFolders))
            }

            if (installed.isEmpty()) {
                BedrockExportResult(false, "Archive did not contain any valid Bedrock pack or world files.")
            } else {
                val summary = "Exported to ${installed.joinToString(", ")}"
                BedrockExportResult(true, summary, installedFolders = installed)
            }
        }.getOrElse { err ->
            BedrockExportResult(false, err.localizedMessage ?: "Failed to export package to game.")
        }
    }

    private fun installSingleArchive(
        archive: File,
        meta: InspectedPackageMeta,
        comMojangDir: File,
        useDevFolders: Boolean
    ): List<String> {
        val targetBucket = if (useDevFolders) meta.type.devFolderName else meta.type.targetFolderName
        val bucketDir = File(comMojangDir, targetBucket).apply { mkdirs() }
        val baseName = sanitizeFolderName(meta.displayName.ifBlank { archive.nameWithoutExtension })
        val destination = uniqueDir(bucketDir, baseName)
        destination.mkdirs()
        try {
            extractZipSafely(archive, destination)
            flattenSingleWrapperDir(destination)
            return listOf("$targetBucket/${destination.name}")
        } catch (err: Exception) {
            destination.deleteRecursively()
            throw err
        }
    }

    private fun classifyManifestFile(manifestFile: File, fallbackName: String): BedrockPackageType {
        var hasBehavior = false
        var hasResource = false
        var hasLevel = false
        runCatching {
            val root = JSONObject(manifestFile.readText())
            val modules = root.optJSONArray("modules")
            if (modules != null) {
                for (i in 0 until modules.length()) {
                    when (modules.optJSONObject(i)?.optString("type").orEmpty().lowercase(Locale.ROOT)) {
                        "data", "script" -> hasBehavior = true
                        "resources" -> hasResource = true
                        "world_template" -> hasLevel = true
                    }
                }
            }
        }
        return classifyPackage(fallbackName, hasBehavior, hasResource, false, hasLevel, 0)
    }

    /**
     * Safely scans candidate `com.mojang` directories for Bedrock worlds without throwing
     * when Android restricts `/Android/data/com.mojang.minecraftpe`.
     */
    fun scanBedrockWorlds(searchRoots: List<Pair<String, File>>): List<BedrockWorldItem> {
        val seen = linkedSetOf<String>()
        val results = mutableListOf<BedrockWorldItem>()
        searchRoots.forEach { (label, comMojang) ->
            val worldsDir = runCatching { File(comMojang, "minecraftWorlds") }.getOrNull() ?: return@forEach
            val readable = runCatching { worldsDir.isDirectory && worldsDir.canRead() }.getOrDefault(false)
            if (!readable) return@forEach
            val entries = runCatching { worldsDir.listFiles().orEmpty() }.getOrDefault(emptyArray())
            entries.filter { it.isDirectory }.forEach { dir ->
                val key = runCatching { dir.canonicalPath }.getOrDefault(dir.absolutePath)
                if (!seen.add(key)) return@forEach
                val levelName = runCatching {
                    File(dir, "levelname.txt").takeIf(File::isFile)?.readText()?.trim()
                }.getOrNull()?.takeIf { it.isNotBlank() } ?: dir.name
                val iconBytes = runCatching {
                    (File(dir, "world_icon.jpeg").takeIf(File::isFile)
                        ?: File(dir, "world_icon.png").takeIf(File::isFile))
                        ?.takeIf { it.length() in 1L..MAX_ICON_BYTES }
                        ?.readBytes()
                }.getOrNull()
                results.add(
                    BedrockWorldItem(
                        id = key,
                        folderName = dir.name,
                        worldName = levelName,
                        absolutePath = dir.absolutePath,
                        sizeBytes = safeDirSize(dir),
                        lastModifiedMs = dir.lastModified(),
                        sourceLabel = label,
                        iconBytes = iconBytes
                    )
                )
            }
        }
        return results.sortedByDescending { it.lastModifiedMs }
    }

    /**
     * Packages a Bedrock world folder into a valid `.mcworld` ZIP archive at [outputFile],
     * skipping temporary `.lock` files and verifying non-empty output.
     */
    fun exportWorldToMcworld(worldDir: File, outputFile: File): BedrockExportResult {
        if (!worldDir.isDirectory) {
            return BedrockExportResult(false, "World folder not found: ${worldDir.name}")
        }
        return runCatching {
            outputFile.parentFile?.mkdirs()
            val temp = File.createTempFile(".export-", ".tmp", outputFile.parentFile)
            var fileCount = 0
            try {
                ZipOutputStream(BufferedOutputStream(temp.outputStream(), IO_BUFFER_BYTES)).use { zos ->
                    val rootCanonical = worldDir.canonicalFile
                    worldDir.walkTopDown().forEach { entry ->
                        if (entry.isDirectory || entry.name.endsWith(".lock", ignoreCase = true)) return@forEach
                        val rel = entry.canonicalFile.relativeTo(rootCanonical).path.replace('\\', '/')
                        if (rel.startsWith('/') || rel.contains("../")) return@forEach
                        zos.putNextEntry(ZipEntry(rel))
                        BufferedInputStream(entry.inputStream(), IO_BUFFER_BYTES).use { src ->
                            src.copyTo(zos, IO_BUFFER_BYTES)
                        }
                        zos.closeEntry()
                        fileCount++
                    }
                    zos.flush()
                }
                if (fileCount == 0) {
                    throw IOException("World folder contains no exportable files.")
                }
                if (outputFile.exists()) outputFile.delete()
                if (!temp.renameTo(outputFile)) {
                    temp.copyTo(outputFile, overwrite = true)
                    temp.delete()
                }
                BedrockExportResult(
                    success = true,
                    summary = "Exported ${outputFile.name} ($fileCount files)",
                    exportedFilePath = outputFile.absolutePath
                )
            } finally {
                if (temp.exists()) temp.delete()
            }
        }.getOrElse { err ->
            BedrockExportResult(false, err.localizedMessage ?: "Failed to export world.")
        }
    }

    /**
     * Writes an already-packaged `.mcworld` file to a user-selected SAF URI (`CreateDocument`).
     */
    fun exportWorldToSafUri(context: Context, worldDir: File, destUri: Uri): BedrockExportResult {
        val tempArchive = File(context.cacheDir, "world_export_${System.nanoTime()}.mcworld")
        return try {
            val packed = exportWorldToMcworld(worldDir, tempArchive)
            if (!packed.success) return packed
            val out = context.contentResolver.openOutputStream(destUri)
                ?: return BedrockExportResult(false, "Unable to open selected destination for writing.")
            out.use { target ->
                BufferedInputStream(tempArchive.inputStream(), IO_BUFFER_BYTES).use { src ->
                    src.copyTo(target, IO_BUFFER_BYTES)
                }
                target.flush()
            }
            BedrockExportResult(true, "Saved world archive to selected device storage.")
        } catch (err: Exception) {
            BedrockExportResult(false, err.localizedMessage ?: "Could not save world to selected folder.")
        } finally {
            if (tempArchive.exists()) tempArchive.delete()
        }
    }

    /**
     * Saves a packaged `.mcworld` file into public `Downloads/ElderLauncher/Exports/Worlds/` on
     * Android 10+ via `MediaStore.Downloads` (zero storage permissions), falling back safely to
     * app-managed `filesDir/bedrock_storage/exports/worlds/`.
     */
    fun exportWorldToPublicDownloads(context: Context, worldDir: File, worldName: String): BedrockExportResult {
        val safeName = sanitizeFolderName(worldName)
        val fileName = "$safeName.mcworld"
        val localOut = uniqueFile(exportsWorldsDir(context.filesDir), fileName)
        val localPacked = exportWorldToMcworld(worldDir, localOut)
        if (!localPacked.success) return localPacked

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val copiedToMediaStore = runCatching {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, localOut.name)
                    put(MediaStore.Downloads.MIME_TYPE, "application/octet-stream")
                    put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/$PUBLIC_EXPORT_SUBDIR")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return@runCatching false
                resolver.openOutputStream(uri)?.use { dst ->
                    BufferedInputStream(localOut.inputStream(), IO_BUFFER_BYTES).use { src ->
                        src.copyTo(dst, IO_BUFFER_BYTES)
                    }
                } ?: return@runCatching false
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                true
            }.getOrDefault(false)

            if (copiedToMediaStore) {
                return BedrockExportResult(
                    success = true,
                    summary = "Exported to Downloads/$PUBLIC_EXPORT_SUBDIR/${localOut.name}",
                    exportedFilePath = localOut.absolutePath
                )
            }
        }
        return BedrockExportResult(
            success = true,
            summary = "Saved to app storage: ${localOut.name}",
            exportedFilePath = localOut.absolutePath
        )
    }

    internal fun validateHttpsUrl(rawUrl: String, context: String = "download"): URL {
        val parsed = runCatching { URL(rawUrl.trim()) }.getOrElse {
            throw IllegalArgumentException("Invalid $context URL.")
        }
        if (!parsed.protocol.equals("https", ignoreCase = true) || parsed.host.isNullOrBlank()) {
            throw IllegalArgumentException("Only HTTPS ${context}s are allowed.")
        }
        return parsed
    }

    /**
     * Downloads an intercepted HTTPS URL directly into [modsDir] with HTTPS-only redirect
     * verification, safe filename handling, and atomic temp-to-final promotion.
     */
    fun downloadUrlToStorage(
        url: String,
        modsDir: File,
        contentDisposition: String? = null,
        cookie: String? = null,
        userAgent: String? = null,
        onProgress: ((downloadedBytes: Long, totalBytes: Long) -> Unit)? = null
    ): Result<File> = runCatching {
        var currentUrlObj = validateHttpsUrl(url, "download")
        var currentUrl = currentUrlObj.toString()
        modsDir.mkdirs()
        var redirects = 0
        var conn: HttpsURLConnection? = null
        while (redirects < 8) {
            currentUrlObj = validateHttpsUrl(currentUrl, "download")
            val rawConn = currentUrlObj.openConnection()
            if (rawConn !is HttpsURLConnection) {
                throw SecurityException("Insecure non-HTTPS connection blocked.")
            }
            val c = rawConn.apply {
                connectTimeout = 20_000
                readTimeout = 60_000
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", userAgent?.takeIf { it.isNotBlank() } ?: "ElderLauncher/1.0 (Android)")
                if (!cookie.isNullOrBlank()) setRequestProperty("Cookie", cookie)
            }
            val code = c.responseCode
            if (code in listOf(301, 302, 303, 307, 308)) {
                val next = c.getHeaderField("Location") ?: run {
                    c.disconnect()
                    throw IOException("Redirect missing Location header.")
                }
                val resolved = URL(currentUrlObj, next).toString()
                c.disconnect()
                currentUrl = validateHttpsUrl(resolved, "redirect").toString()
                redirects++
                continue
            }
            if (code !in 200..299) {
                c.disconnect()
                throw IOException("Download failed (HTTP $code).")
            }
            conn = c
            break
        }
        val activeConn = conn ?: throw IOException("Too many redirects while downloading file.")
        try {
            val effectiveDisposition = activeConn.getHeaderField("Content-Disposition") ?: contentDisposition
            val resolvedName = resolveDownloadFileName(currentUrl, effectiveDisposition)
            val finalName = if (resolvedName.substringAfterLast('.', "").lowercase(Locale.ROOT) in SUPPORTED_EXTENSIONS) {
                resolvedName
            } else {
                "$resolvedName.zip"
            }
            val destination = uniqueFile(modsDir, finalName)
            val temp = File.createTempFile(".dl-", ".tmp", modsDir)
            val totalBytes = activeConn.contentLengthLong
            var readTotal = 0L
            val buf = ByteArray(IO_BUFFER_BYTES)
            try {
                BufferedInputStream(activeConn.inputStream, IO_BUFFER_BYTES).use { src ->
                    BufferedOutputStream(temp.outputStream(), IO_BUFFER_BYTES).use { out ->
                        while (true) {
                            val n = src.read(buf)
                            if (n < 0) break
                            readTotal += n
                            if (readTotal > MAX_DOWNLOAD_BYTES) {
                                throw IOException("File exceeds maximum allowed size (350 MB).")
                            }
                            out.write(buf, 0, n)
                            if (readTotal <= IO_BUFFER_BYTES * 2 || readTotal % (256 * 1024) < IO_BUFFER_BYTES) {
                                onProgress?.invoke(readTotal, totalBytes)
                            }
                        }
                        out.flush()
                    }
                }
                if (readTotal == 0L) throw IOException("Downloaded file is empty.")
                if (!temp.renameTo(destination)) {
                    temp.copyTo(destination, overwrite = true)
                    temp.delete()
                }
                destination
            } finally {
                if (temp.exists()) temp.delete()
            }
        } finally {
            activeConn.disconnect()
        }
    }

    /**
     * Returns candidate `com.mojang` roots safely (never throws when restricted on Android 11+).
     */
    fun candidateComMojangDirs(context: Context): List<Pair<String, File>> {
        val list = mutableListOf<Pair<String, File>>()
        runCatching {
            val extRoot = Environment.getExternalStorageDirectory()
            list.add("Bedrock Data" to File(extRoot, "Android/data/com.mojang.minecraftpe/files/games/com.mojang"))
            list.add("Bedrock Beta" to File(extRoot, "Android/data/com.mojang.minecraftbeta/files/games/com.mojang"))
            list.add("Legacy Games" to File(extRoot, "games/com.mojang"))
        }
        list.add("Elder Sandbox" to sandboxComMojangDir(context.filesDir))
        return list
    }

    /**
     * Launches a `.mcpack`, `.mcaddon`, `.mcworld`, or `.mctemplate` via scoped `FileProvider`
     * so Minecraft Bedrock can import it directly when direct `Android/data/` writes are blocked.
     */
    fun openPackageWithMinecraft(context: Context, packageFile: File): Result<Unit> = runCatching {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            packageFile
        )
        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/octet-stream")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            setPackage("com.mojang.minecraftpe")
        }
        runCatching {
            context.startActivity(viewIntent)
        }.onFailure {
            val generic = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/octet-stream")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(generic)
        }
    }

    fun extractZipSafely(archive: File, destination: File) {
        val canonicalRoot = destination.canonicalFile
        val buffer = ByteArray(IO_BUFFER_BYTES)
        var totalEntries = 0
        var extractedFileCount = 0
        var totalBytes = 0L

        ZipInputStream(BufferedInputStream(archive.inputStream(), IO_BUFFER_BYTES)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                totalEntries++
                if (totalEntries > MAX_ARCHIVE_ENTRIES) {
                    throw IOException("Archive exceeds safe entry limit ($MAX_ARCHIVE_ENTRIES entries).")
                }
                val rel = entry.name.replace('\\', '/')
                if (rel.startsWith('/') || DRIVE_PREFIX_REGEX.containsMatchIn(rel)) {
                    throw IOException("Archive contains an unsafe absolute path.")
                }
                val out = File(destination, rel).canonicalFile
                if (out.path != canonicalRoot.path && !out.path.startsWith(canonicalRoot.path + File.separator)) {
                    throw IOException("Archive contains a path traversal entry.")
                }
                if (entry.isDirectory) {
                    if (!out.exists() && !out.mkdirs()) throw IOException("Could not create ${out.name}.")
                } else {
                    out.parentFile?.let { parent ->
                        if (!parent.exists() && !parent.mkdirs()) throw IOException("Could not create ${parent.name}.")
                    }
                    var fileBytes = 0L
                    BufferedOutputStream(out.outputStream(), IO_BUFFER_BYTES).use { dst ->
                        while (true) {
                            val n = zis.read(buffer)
                            if (n < 0) break
                            fileBytes += n
                            totalBytes += n
                            if (fileBytes > MAX_SINGLE_ENTRY_BYTES) {
                                throw IOException("Archive entry exceeds 200 MB safety limit.")
                            }
                            if (totalBytes > MAX_TOTAL_ARCHIVE_BYTES) {
                                throw IOException("Archive exceeds 600 MB extracted safety limit.")
                            }
                            dst.write(buffer, 0, n)
                        }
                        dst.flush()
                    }
                    extractedFileCount++
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        if (extractedFileCount == 0) throw IOException("Archive contains no files.")
    }

    private fun flattenSingleWrapperDir(destination: File) {
        val children = destination.listFiles() ?: return
        if (children.size == 1 && children[0].isDirectory) {
            val wrapped = children[0]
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
    }

    private fun readBoundedBytes(input: InputStream, maxBytes: Int): ByteArray? {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(4096)
        var total = 0
        while (total < maxBytes) {
            val n = input.read(buf, 0, minOf(buf.size, maxBytes - total))
            if (n < 0) break
            out.write(buf, 0, n)
            total += n
        }
        return if (total > 0) out.toByteArray() else null
    }

    private fun uniqueFile(folder: File, name: String): File {
        val ext = name.substringAfterLast('.', "").takeIf { it.isNotEmpty() }?.let { ".$it" }.orEmpty()
        val base = if (ext.isEmpty()) name else name.dropLast(ext.length)
        var candidate = File(folder, name)
        var i = 2
        while (candidate.exists()) {
            candidate = File(folder, "$base ($i)$ext")
            i++
        }
        return candidate
    }

    private fun uniqueDir(folder: File, name: String): File {
        folder.mkdirs()
        var candidate = File(folder, name)
        var i = 2
        while (candidate.exists()) {
            candidate = File(folder, "$name ($i)")
            i++
        }
        return candidate
    }

    private fun safeDirSize(dir: File, maxDepth: Int = 6): Long {
        if (maxDepth < 0) return 0L
        var total = 0L
        runCatching {
            dir.listFiles()?.forEach { f ->
                total += if (f.isDirectory) safeDirSize(f, maxDepth - 1) else f.length()
            }
        }
        return total
    }
}
