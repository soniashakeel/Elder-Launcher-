package com.elderlauncher.data.storage

import com.elderlauncher.data.model.JavaContentItem
import com.elderlauncher.data.model.JavaContentTab
import com.elderlauncher.data.model.ModrinthDownloadFile
import com.elderlauncher.data.model.ModrinthProject
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.Locale
import java.util.zip.ZipInputStream

/**
 * Cubiq / Zalith style Java content manager for `mods/` (`.jar` / `.jar.disabled`) and
 * `shaderpacks/` (`.zip` / `.zip.disabled`).
 *
 * Pure JVM implementation: metadata extraction (`fabric.mod.json`, `quilt.mod.json`,
 * `META-INF/mods.toml`, `neoforge.mods.toml`, `mcmod.info`, `shaders.properties`, `pack.mcmeta`),
 * atomic enable/disable toggling, Modrinth API v2 search/version parsing, and SHA-verified
 * streaming downloads.
 */
object JavaContentManager {

    const val DISABLED_SUFFIX = ".disabled"
    const val MODRINTH_API_BASE = "https://api.modrinth.com/v2"
    private const val USER_AGENT = "ElderLauncher/1.0 (Android; Cubiq-Engine)"
    private const val IO_BUFFER_BYTES = 64 * 1024
    private const val MAX_META_BYTES = 256 * 1024
    private const val MAX_ICON_BYTES = 1024 * 1024
    private const val MAX_DOWNLOAD_BYTES = 300L * 1024 * 1024

    data class InspectedMeta(
        val displayName: String,
        val version: String = "",
        val author: String = "",
        val description: String = "",
        val loaderHint: String = "",
        val iconBytes: ByteArray? = null
    )

    fun modsDirFor(gameRoot: File): File = File(gameRoot, "mods")
    fun shaderpacksDirFor(gameRoot: File): File = File(gameRoot, "shaderpacks")
    fun contentDirFor(gameRoot: File, tab: JavaContentTab): File = File(gameRoot, tab.folderName)

    fun instanceVersionDirFor(gameRoot: File, version: String): File {
        val safe = version.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "1.19" }
        return File(File(gameRoot, "versions"), safe)
    }

    fun acceptedExtensionsFor(tab: JavaContentTab): Set<String> = when (tab) {
        JavaContentTab.MODS -> setOf("jar")
        JavaContentTab.SHADERS -> setOf("zip")
        JavaContentTab.RESOURCE_PACKS -> setOf("zip")
        JavaContentTab.MODPACKS -> setOf("mrpack", "zip")
        JavaContentTab.WORLDS -> setOf("zip", "mcworld")
    }

    /**
     * Checks if [fileName] matches a managed item (either enabled or `.disabled`).
     */
    fun isManagedFileName(fileName: String, tab: JavaContentTab): Boolean {
        val lower = fileName.lowercase(Locale.ROOT)
        return acceptedExtensionsFor(tab).any { ext ->
            lower.endsWith(".$ext") || lower.endsWith(".$ext$DISABLED_SUFFIX")
        }
    }

    fun isEnabledFileName(fileName: String): Boolean =
        !fileName.lowercase(Locale.ROOT).endsWith(DISABLED_SUFFIX)

    fun cleanBaseFileName(fileName: String): String =
        if (fileName.lowercase(Locale.ROOT).endsWith(DISABLED_SUFFIX)) {
            fileName.dropLast(DISABLED_SUFFIX.length)
        } else {
            fileName
        }

    fun formatCompactDownloads(count: Long): String = when {
        count >= 1_000_000L -> String.format(Locale.ROOT, "%.1fM", count / 1_000_000.0)
        count >= 1_000L -> String.format(Locale.ROOT, "%.1fK", count / 1_000.0)
        else -> count.toString()
    }

    /**
     * Scans the target folder for [tab] inside [gameRoot] and extracts real metadata + icons.
     */
    fun listContentItems(gameRoot: File, tab: JavaContentTab): List<JavaContentItem> {
        val dir = contentDirFor(gameRoot, tab)
        if (!dir.isDirectory) return emptyList()
        val entries = dir.listFiles().orEmpty()
        if (tab == JavaContentTab.WORLDS) {
            return entries
                .filter { (it.isDirectory && !it.name.startsWith('.')) || (it.isFile && isManagedFileName(it.name, tab)) }
                .sortedBy { it.name.lowercase(Locale.ROOT) }
                .map { entry ->
                    val meta = inspectWorldEntry(entry)
                    val size = if (entry.isDirectory) directorySizeBounded(entry) else entry.length()
                    JavaContentItem(
                        id = entry.absolutePath,
                        fileName = entry.name,
                        displayName = meta.displayName,
                        version = meta.version,
                        author = meta.author,
                        description = meta.description,
                        loaderHint = meta.loaderHint,
                        absolutePath = entry.absolutePath,
                        sizeBytes = size,
                        lastModifiedMs = entry.lastModified(),
                        enabled = true,
                        isShader = false,
                        iconBytes = meta.iconBytes
                    )
                }
        }
        return entries
            .filter { it.isFile && isManagedFileName(it.name, tab) }
            .sortedWith(compareByDescending<File> { isEnabledFileName(it.name) }.thenBy { it.name.lowercase(Locale.ROOT) })
            .map { file ->
                val enabled = isEnabledFileName(file.name)
                val meta = when (tab) {
                    JavaContentTab.MODS -> inspectModJar(file)
                    JavaContentTab.SHADERS -> inspectShaderZip(file)
                    JavaContentTab.RESOURCE_PACKS -> inspectPackZip(file, "Resource Pack")
                    JavaContentTab.MODPACKS -> inspectPackZip(file, if (file.name.lowercase(Locale.ROOT).contains(".mrpack")) "Modrinth Pack" else "Modpack")
                    JavaContentTab.WORLDS -> inspectWorldEntry(file)
                }
                JavaContentItem(
                    id = file.absolutePath,
                    fileName = file.name,
                    displayName = meta.displayName,
                    version = meta.version,
                    author = meta.author,
                    description = meta.description,
                    loaderHint = meta.loaderHint,
                    absolutePath = file.absolutePath,
                    sizeBytes = file.length(),
                    lastModifiedMs = file.lastModified(),
                    enabled = enabled,
                    isShader = tab == JavaContentTab.SHADERS,
                    iconBytes = meta.iconBytes
                )
            }
    }

    private fun directorySizeBounded(root: File, maxFiles: Int = 250): Long {
        var total = 0L
        var seen = 0
        val stack = ArrayDeque<File>()
        stack.addLast(root)
        while (stack.isNotEmpty() && seen < maxFiles) {
            val current = stack.removeLast()
            val list = current.listFiles().orEmpty()
            for (child in list) {
                if (seen >= maxFiles) break
                seen++
                if (child.isFile) total += child.length()
                else if (child.isDirectory) stack.addLast(child)
            }
        }
        return total
    }

    private fun inspectPackZip(file: File, fallbackHint: String): InspectedMeta {
        val baseTitle = cleanBaseFileName(file.name)
            .substringBeforeLast('.')
            .replace('_', ' ')
            .replace('-', ' ')
            .trim()
            .ifBlank { file.name }
        if (!file.isFile || file.length() == 0L) return InspectedMeta(displayName = baseTitle, loaderHint = fallbackHint)

        var packMcmeta: String? = null
        var modrinthIndex: String? = null
        var iconBytes: ByteArray? = null

        runCatching {
            ZipInputStream(BufferedInputStream(file.inputStream(), IO_BUFFER_BYTES)).use { zis ->
                var entry = zis.nextEntry
                var seen = 0
                while (entry != null && seen < 3000) {
                    seen++
                    val norm = entry.name.replace('\\', '/').trimStart('/')
                    val lower = norm.lowercase(Locale.ROOT)
                    if (!entry.isDirectory && !norm.contains("../")) {
                        when {
                            lower == "pack.mcmeta" || (lower.endsWith("/pack.mcmeta") && norm.count { it == '/' } == 1) -> {
                                if (packMcmeta == null) packMcmeta = readBoundedBytes(zis, MAX_META_BYTES)?.toString(Charsets.UTF_8)
                            }
                            lower == "modrinth.index.json" -> {
                                if (modrinthIndex == null) modrinthIndex = readBoundedBytes(zis, MAX_META_BYTES)?.toString(Charsets.UTF_8)
                            }
                            (lower == "pack.png" || lower == "icon.png") && iconBytes == null -> {
                                iconBytes = readBoundedBytes(zis, MAX_ICON_BYTES)
                            }
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
        }

        modrinthIndex?.let { raw ->
            runCatching {
                val obj = JSONObject(raw)
                val name = obj.optString("name").takeIf { it.isNotBlank() } ?: baseTitle
                val ver = obj.optString("versionId")
                val mcVer = obj.optJSONObject("dependencies")?.optString("minecraft").orEmpty()
                return InspectedMeta(
                    displayName = name,
                    version = ver,
                    description = if (mcVer.isNotBlank()) "Minecraft $mcVer" else obj.optString("summary"),
                    loaderHint = "mrpack",
                    iconBytes = iconBytes
                )
            }
        }

        var description = ""
        packMcmeta?.let { raw ->
            runCatching {
                val packObj = JSONObject(raw).optJSONObject("pack")
                val rawDesc = packObj?.opt("description")
                description = when (rawDesc) {
                    is String -> stripMcFormatting(rawDesc)
                    is JSONObject -> stripMcFormatting(rawDesc.optString("text"))
                    else -> ""
                }
            }
        }
        return InspectedMeta(
            displayName = baseTitle,
            description = description,
            loaderHint = fallbackHint,
            iconBytes = iconBytes
        )
    }

    private fun inspectWorldEntry(entry: File): InspectedMeta {
        if (entry.isDirectory) {
            val iconFile = File(entry, "icon.png")
            val iconBytes = if (iconFile.isFile && iconFile.length() <= MAX_ICON_BYTES) {
                runCatching { iconFile.readBytes() }.getOrNull()
            } else null
            val hasLevel = File(entry, "level.dat").isFile
            return InspectedMeta(
                displayName = entry.name,
                description = if (hasLevel) "Saved Java world folder" else "World directory",
                loaderHint = "World Folder",
                iconBytes = iconBytes
            )
        }
        val baseTitle = cleanBaseFileName(entry.name).substringBeforeLast('.').replace('_', ' ').trim().ifBlank { entry.name }
        return InspectedMeta(
            displayName = baseTitle,
            description = "World archive in saves/",
            loaderHint = if (entry.name.lowercase(Locale.ROOT).endsWith(".mcworld")) "mcworld" else "ZIP Archive"
        )
    }

    /**
     * Toggles a mod `.jar` or shader `.zip` using the standard Cubiq / Zalith `.disabled` suffix.
     * Returns the renamed [File] on success.
     */
    fun toggleContentEnabled(itemFile: File): Result<File> = runCatching {
        if (!itemFile.isFile) throw IOException("File no longer exists: ${itemFile.name}")
        val parent = itemFile.parentFile ?: throw IOException("Missing parent directory.")
        val currentlyEnabled = isEnabledFileName(itemFile.name)
        val targetName = if (currentlyEnabled) {
            "${itemFile.name}$DISABLED_SUFFIX"
        } else {
            cleanBaseFileName(itemFile.name)
        }
        val target = File(parent, targetName)
        if (target.exists() && target.canonicalPath != itemFile.canonicalPath) {
            throw IOException("Cannot toggle: $targetName already exists.")
        }
        if (!itemFile.renameTo(target)) {
            throw IOException("Could not rename ${itemFile.name} to $targetName.")
        }
        target
    }

    /**
     * Extracts real mod metadata from Fabric, Quilt, Forge, NeoForge, or legacy `mcmod.info` JARs.
     */
    fun inspectModJar(file: File): InspectedMeta {
        val baseTitle = cleanBaseFileName(file.name)
            .substringBeforeLast('.')
            .replace('_', ' ')
            .replace('-', ' ')
            .trim()
            .ifBlank { file.name }
        if (!file.isFile || file.length() == 0L) return InspectedMeta(displayName = baseTitle)

        var fabricJson: String? = null
        var quiltJson: String? = null
        var modsToml: String? = null
        var neoToml: String? = null
        var mcmodInfo: String? = null
        val pngCandidates = mutableMapOf<String, ByteArray>()

        runCatching {
            ZipInputStream(BufferedInputStream(file.inputStream(), IO_BUFFER_BYTES)).use { zis ->
                var entry = zis.nextEntry
                var seen = 0
                while (entry != null && seen < 6000) {
                    seen++
                    val norm = entry.name.replace('\\', '/').trimStart('/')
                    val lower = norm.lowercase(Locale.ROOT)
                    if (!entry.isDirectory && !norm.contains("../")) {
                        when {
                            lower == "fabric.mod.json" -> fabricJson = readBoundedBytes(zis, MAX_META_BYTES)?.toString(Charsets.UTF_8)
                            lower == "quilt.mod.json" -> quiltJson = readBoundedBytes(zis, MAX_META_BYTES)?.toString(Charsets.UTF_8)
                            lower == "meta-inf/neoforge.mods.toml" -> neoToml = readBoundedBytes(zis, MAX_META_BYTES)?.toString(Charsets.UTF_8)
                            lower == "meta-inf/mods.toml" -> modsToml = readBoundedBytes(zis, MAX_META_BYTES)?.toString(Charsets.UTF_8)
                            lower == "mcmod.info" -> mcmodInfo = readBoundedBytes(zis, MAX_META_BYTES)?.toString(Charsets.UTF_8)
                            lower.endsWith(".png") && norm.count { it == '/' } <= 3 && pngCandidates.size < 12 -> {
                                if (lower.contains("icon") || lower.contains("logo") || norm.count { it == '/' } == 0) {
                                    readBoundedBytes(zis, MAX_ICON_BYTES)?.let { pngCandidates[norm] = it }
                                }
                            }
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
        }

        fabricJson?.let { raw ->
            parseFabricModJson(raw, baseTitle, pngCandidates)?.let { return it }
        }
        quiltJson?.let { raw ->
            parseQuiltModJson(raw, baseTitle, pngCandidates)?.let { return it }
        }
        neoToml?.let { raw ->
            parseForgeModsToml(raw, baseTitle, "NeoForge", pngCandidates)?.let { return it }
        }
        modsToml?.let { raw ->
            parseForgeModsToml(raw, baseTitle, "Forge", pngCandidates)?.let { return it }
        }
        mcmodInfo?.let { raw ->
            parseMcmodInfo(raw, baseTitle, pngCandidates)?.let { return it }
        }
        return InspectedMeta(
            displayName = baseTitle,
            loaderHint = "JAR",
            iconBytes = pngCandidates.entries.firstOrNull { it.key.lowercase(Locale.ROOT).contains("icon") }?.value
        )
    }

    /**
     * Extracts shader metadata from `pack.mcmeta`, `shaders/shaders.properties`, and `pack.png`.
     */
    fun inspectShaderZip(file: File): InspectedMeta {
        val baseTitle = cleanBaseFileName(file.name)
            .substringBeforeLast('.')
            .replace('_', ' ')
            .replace('-', ' ')
            .trim()
            .ifBlank { file.name }
        if (!file.isFile || file.length() == 0L) return InspectedMeta(displayName = baseTitle, loaderHint = "Shader")

        var packMcmeta: String? = null
        var shaderProps: String? = null
        var iconBytes: ByteArray? = null
        var programCount = 0

        runCatching {
            ZipInputStream(BufferedInputStream(file.inputStream(), IO_BUFFER_BYTES)).use { zis ->
                var entry = zis.nextEntry
                var seen = 0
                while (entry != null && seen < 6000) {
                    seen++
                    val norm = entry.name.replace('\\', '/').trimStart('/')
                    val lower = norm.lowercase(Locale.ROOT)
                    if (!entry.isDirectory && !norm.contains("../")) {
                        when {
                            lower == "pack.mcmeta" || lower.endsWith("/pack.mcmeta") && norm.count { it == '/' } == 1 -> {
                                if (packMcmeta == null) packMcmeta = readBoundedBytes(zis, MAX_META_BYTES)?.toString(Charsets.UTF_8)
                            }
                            lower == "shaders/shaders.properties" || lower.endsWith("/shaders/shaders.properties") -> {
                                if (shaderProps == null) shaderProps = readBoundedBytes(zis, MAX_META_BYTES)?.toString(Charsets.UTF_8)
                            }
                            (lower == "pack.png" || lower.endsWith("/pack.png") && norm.count { it == '/' } == 1) && iconBytes == null -> {
                                iconBytes = readBoundedBytes(zis, MAX_ICON_BYTES)
                            }
                            lower.endsWith(".fsh") || lower.endsWith(".vsh") -> programCount++
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
        }

        var description = ""
        packMcmeta?.let { raw ->
            runCatching {
                val packObj = JSONObject(raw).optJSONObject("pack")
                val rawDesc = packObj?.opt("description")
                description = when (rawDesc) {
                    is String -> stripMcFormatting(rawDesc)
                    is JSONObject -> stripMcFormatting(rawDesc.optString("text"))
                    else -> ""
                }
            }
        }
        val profileCount = shaderProps?.lines()?.count { it.trim().startsWith("profile.") } ?: 0
        val hint = buildString {
            append(if (programCount > 0) "Shader ($programCount pass)" else "Shader Pack")
            if (profileCount > 0) append(" • $profileCount profiles")
        }
        return InspectedMeta(
            displayName = baseTitle,
            description = description,
            loaderHint = hint,
            iconBytes = iconBytes
        )
    }

    private fun parseFabricModJson(raw: String, fallback: String, icons: Map<String, ByteArray>): InspectedMeta? =
        runCatching {
            val obj = JSONObject(raw)
            val name = obj.optString("name").takeIf { it.isNotBlank() } ?: fallback
            val ver = obj.optString("version")
            val desc = obj.optString("description")
            val authorsArr = obj.optJSONArray("authors")
            val author = if (authorsArr != null && authorsArr.length() > 0) {
                val first = authorsArr.opt(0)
                when (first) {
                    is String -> first
                    is JSONObject -> first.optString("name")
                    else -> ""
                }
            } else ""
            val iconPath = obj.optString("icon").trimStart('/')
            val icon = icons.entries.firstOrNull { it.key.equals(iconPath, ignoreCase = true) }?.value
                ?: icons.entries.firstOrNull { it.key.lowercase(Locale.ROOT).contains("icon") }?.value
            InspectedMeta(name, ver, author, desc, "Fabric", icon)
        }.getOrNull()

    private fun parseQuiltModJson(raw: String, fallback: String, icons: Map<String, ByteArray>): InspectedMeta? =
        runCatching {
            val root = JSONObject(raw)
            val ql = root.optJSONObject("quilt_loader") ?: return@runCatching null
            val meta = ql.optJSONObject("metadata")
            val name = meta?.optString("name")?.takeIf { it.isNotBlank() } ?: fallback
            val ver = ql.optString("version")
            val desc = meta?.optString("description").orEmpty()
            val iconPath = meta?.optString("icon")?.trimStart('/').orEmpty()
            val icon = icons.entries.firstOrNull { it.key.equals(iconPath, ignoreCase = true) }?.value
                ?: icons.entries.firstOrNull { it.key.lowercase(Locale.ROOT).contains("icon") }?.value
            InspectedMeta(name, ver, "", desc, "Quilt", icon)
        }.getOrNull()

    private fun parseForgeModsToml(
        raw: String,
        fallback: String,
        loader: String,
        icons: Map<String, ByteArray>
    ): InspectedMeta? {
        fun grab(key: String): String? =
            Regex("""^\s*$key\s*=\s*"([^"]*)"""", setOf(RegexOption.MULTILINE))
                .find(raw)?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }
        val display = grab("displayName") ?: return null
        val version = grab("version")?.takeUnless { it.contains("\${") }.orEmpty()
        val authors = grab("authors").orEmpty()
        val desc = grab("description").orEmpty()
        val logo = grab("logoFile")?.trimStart('/').orEmpty()
        val icon = icons.entries.firstOrNull { it.key.equals(logo, ignoreCase = true) }?.value
            ?: icons.entries.firstOrNull { it.key.lowercase(Locale.ROOT).contains("logo") || it.key.lowercase(Locale.ROOT).contains("icon") }?.value
        return InspectedMeta(display, version, authors, desc, loader, icon)
    }

    private fun parseMcmodInfo(raw: String, fallback: String, icons: Map<String, ByteArray>): InspectedMeta? =
        runCatching {
            val trimmed = raw.trim()
            val obj = if (trimmed.startsWith("[")) JSONArray(trimmed).optJSONObject(0)
            else JSONObject(trimmed).optJSONArray("modList")?.optJSONObject(0)
            obj ?: return@runCatching null
            val name = obj.optString("name").takeIf { it.isNotBlank() } ?: fallback
            val ver = obj.optString("version")
            val desc = obj.optString("description")
            val authors = obj.optJSONArray("authorList")?.optString(0).orEmpty()
            InspectedMeta(name, ver, authors, desc, "Forge", icons.values.firstOrNull())
        }.getOrNull()

    private fun stripMcFormatting(text: String): String =
        text.replace(Regex("§[0-9A-FK-ORa-fk-or]"), "").trim()

    // --- Modrinth API v2 (HTTPS public API — no key required) ---

    fun buildModrinthSearchUrl(
        query: String,
        tab: JavaContentTab,
        gameVersion: String? = null,
        loader: String? = null,
        limit: Int = 20
    ): String {
        val facets = JSONArray()
        facets.put(JSONArray().put("project_type:${tab.modrinthProjectType}"))
        val cleanVer = gameVersion?.trim()?.takeIf { it.isNotBlank() }
        if (cleanVer != null) {
            facets.put(JSONArray().put("versions:$cleanVer"))
        }
        val cleanLoader = loader?.trim()?.lowercase(Locale.ROOT)
        if (tab == JavaContentTab.MODS || tab == JavaContentTab.MODPACKS) {
            if (!cleanLoader.isNullOrBlank() && cleanLoader != "vanilla") {
                facets.put(JSONArray().put("categories:$cleanLoader"))
            }
        }
        val encodedQuery = URLEncoder.encode(query.trim(), "UTF-8")
        val encodedFacets = URLEncoder.encode(facets.toString(), "UTF-8")
        return "$MODRINTH_API_BASE/search?query=$encodedQuery&facets=$encodedFacets&limit=${limit.coerceIn(5, 40)}"
    }

    fun parseModrinthSearchJson(json: String): List<ModrinthProject> = runCatching {
        val hits = JSONObject(json).optJSONArray("hits") ?: return@runCatching emptyList()
        buildList {
            for (i in 0 until hits.length()) {
                val h = hits.optJSONObject(i) ?: continue
                val projectId = h.optString("project_id").takeIf { it.isNotBlank() } ?: continue
                val title = h.optString("title").takeIf { it.isNotBlank() } ?: continue
                val cats = mutableListOf<String>()
                h.optJSONArray("categories")?.let { arr ->
                    for (j in 0 until arr.length()) {
                        arr.optString(j).takeIf { it.isNotBlank() }?.let { cats.add(it) }
                    }
                }
                add(
                    ModrinthProject(
                        projectId = projectId,
                        slug = h.optString("slug"),
                        title = title,
                        description = h.optString("description"),
                        author = h.optString("author"),
                        downloads = h.optLong("downloads", 0L),
                        projectType = h.optString("project_type"),
                        iconUrl = h.optString("icon_url").takeIf { it.startsWith("https://") },
                        categories = cats.take(3)
                    )
                )
            }
        }
    }.getOrDefault(emptyList())

    fun parseModrinthVersionsJson(
        json: String,
        preferredExtension: String,
        preferredVersion: String? = null,
        preferredLoader: String? = null
    ): ModrinthDownloadFile? = runCatching {
        val arr = JSONArray(json)
        val extLower = preferredExtension.lowercase(Locale.ROOT)
        val verTrim = preferredVersion?.trim()
        val loaderLower = preferredLoader?.trim()?.lowercase(Locale.ROOT)
        val candidates = mutableListOf<Pair<Int, ModrinthDownloadFile>>()
        for (i in 0 until arr.length()) {
            val v = arr.optJSONObject(i) ?: continue
            val files = v.optJSONArray("files") ?: continue
            var chosenFile: JSONObject? = null
            for (j in 0 until files.length()) {
                val f = files.optJSONObject(j) ?: continue
                val fname = f.optString("filename")
                val url = f.optString("url")
                if (url.startsWith("https://") && fname.lowercase(Locale.ROOT).endsWith(".$extLower")) {
                    if (f.optBoolean("primary", false)) {
                        chosenFile = f
                        break
                    }
                    if (chosenFile == null) chosenFile = f
                }
            }
            if (chosenFile == null) continue
            val gameVers = buildList {
                v.optJSONArray("game_versions")?.let { g ->
                    for (k in 0 until g.length()) g.optString(k).takeIf { it.isNotBlank() }?.let(::add)
                }
            }
            val loaders = buildList {
                v.optJSONArray("loaders")?.let { l ->
                    for (k in 0 until l.length()) l.optString(k).takeIf { it.isNotBlank() }?.lowercase(Locale.ROOT)?.let(::add)
                }
            }
            var score = 0
            if (!verTrim.isNullOrBlank() && verTrim in gameVers) score += 10
            if (!loaderLower.isNullOrBlank() && loaderLower != "vanilla" && loaderLower in loaders) score += 5
            if (v.optString("version_type") == "release") score += 2
            val hashes = chosenFile.optJSONObject("hashes")
            candidates.add(
                score to ModrinthDownloadFile(
                    versionId = v.optString("id"),
                    versionNumber = v.optString("version_number"),
                    fileName = BedrockStorageManager.sanitizeFileName(chosenFile.optString("filename")),
                    downloadUrl = chosenFile.optString("url"),
                    sizeBytes = chosenFile.optLong("size", 0L),
                    sha1 = hashes?.optString("sha1")?.takeIf { it.length == 40 },
                    sha512 = hashes?.optString("sha512")?.takeIf { it.length == 128 },
                    gameVersions = gameVers,
                    loaders = loaders
                )
            )
        }
        candidates.maxByOrNull { it.first }?.second
    }.getOrNull()

    fun searchModrinth(
        query: String,
        tab: JavaContentTab,
        gameVersion: String? = null,
        loader: String? = null
    ): Result<List<ModrinthProject>> = runCatching {
        val url = buildModrinthSearchUrl(query, tab, gameVersion, loader)
        val body = httpGetString(url)
        val parsed = parseModrinthSearchJson(body)
        // If strict version/loader facets returned 0 hits, retry without version/loader facets so users still find packs
        if (parsed.isEmpty() && (!gameVersion.isNullOrBlank() || !loader.isNullOrBlank())) {
            parseModrinthSearchJson(httpGetString(buildModrinthSearchUrl(query, tab, null, null)))
        } else {
            parsed
        }
    }

    fun resolveModrinthDownload(
        projectId: String,
        tab: JavaContentTab,
        gameVersion: String? = null,
        loader: String? = null
    ): Result<ModrinthDownloadFile> = runCatching {
        val url = "$MODRINTH_API_BASE/project/${URLEncoder.encode(projectId, "UTF-8")}/version"
        val body = httpGetString(url)
        val extensions = acceptedExtensionsFor(tab)
        extensions.firstNotNullOfOrNull { ext ->
            parseModrinthVersionsJson(body, ext, gameVersion, loader)
        } ?: throw IOException("No compatible .${extensions.joinToString("/.")} download found for this project.")
    }

    fun downloadContentToFolder(
        download: ModrinthDownloadFile,
        targetDir: File,
        onProgress: ((downloadedBytes: Long, totalBytes: Long) -> Unit)? = null
    ): Result<File> = runCatching {
        if (!download.downloadUrl.startsWith("https://", ignoreCase = true)) {
            throw IllegalArgumentException("Only HTTPS downloads are allowed.")
        }
        targetDir.mkdirs()
        val safeName = BedrockStorageManager.sanitizeFileName(download.fileName)
        val destination = File(targetDir, safeName)
        val temp = File.createTempFile(".dl-", ".tmp", targetDir)
        val conn = (URL(download.downloadUrl).openConnection() as HttpURLConnection).apply {
            connectTimeout = 20_000
            readTimeout = 60_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", USER_AGENT)
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) throw IOException("Download failed (HTTP $code).")
            val total = conn.contentLengthLong.takeIf { it > 0 } ?: download.sizeBytes
            val sha1Digest = download.sha1?.let { MessageDigest.getInstance("SHA-1") }
            val buf = ByteArray(IO_BUFFER_BYTES)
            var written = 0L
            BufferedInputStream(conn.inputStream, IO_BUFFER_BYTES).use { src ->
                BufferedOutputStream(temp.outputStream(), IO_BUFFER_BYTES).use { out ->
                    while (true) {
                        val n = src.read(buf)
                        if (n < 0) break
                        written += n
                        if (written > MAX_DOWNLOAD_BYTES) {
                            throw IOException("File exceeds 300 MB safety limit.")
                        }
                        sha1Digest?.update(buf, 0, n)
                        out.write(buf, 0, n)
                        if (written <= IO_BUFFER_BYTES * 2 || written % (128 * 1024) < IO_BUFFER_BYTES) {
                            onProgress?.invoke(written, total)
                        }
                    }
                    out.flush()
                }
            }
            if (written == 0L) throw IOException("Downloaded file is empty.")
            if (sha1Digest != null && download.sha1 != null) {
                val got = sha1Digest.digest().joinToString("") { "%02x".format(it) }
                if (!got.equals(download.sha1, ignoreCase = true)) {
                    throw IOException("SHA-1 verification failed for ${download.fileName}.")
                }
            }
            if (destination.exists()) destination.delete()
            if (!temp.renameTo(destination)) {
                temp.copyTo(destination, overwrite = true)
                temp.delete()
            }
            destination
        } finally {
            if (temp.exists()) temp.delete()
            conn.disconnect()
        }
    }

    private fun httpGetString(url: String): String {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 20_000
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Accept", "application/json")
        }
        return try {
            val code = conn.responseCode
            if (code !in 200..299) throw IOException("Modrinth API returned HTTP $code.")
            BufferedInputStream(conn.inputStream).use { it.readBytes().toString(Charsets.UTF_8) }
        } finally {
            conn.disconnect()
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
}
