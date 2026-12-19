package com.elder.launcher.beta

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.text.method.LinkMovementMethod
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.Space
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import com.movtery.zalithlauncher.R
import java.io.File
import java.io.IOException
import java.util.Locale
import java.util.zip.ZipInputStream

private object Palette {
    const val background = 0xFF0A0A0A.toInt()
    const val card = 0xFF1A1A1A.toInt()
    const val green = 0xFF00FF8C.toInt()
    const val white = 0xFFFFFFFF.toInt()
    const val muted = 0xFFAAAAAA.toInt()
    const val border = green
}

private enum class Page(val title: String) {
    HOME("Home"),
    VERSION("Version Manager"),
    MODS("Mods & Modpacks"),
    WORLDS("Worlds / Maps"),
    SKINS("Skins & Capes"),
    SHADERS("Shaders"),
    RESOURCE_PACKS("Resource Packs"),
    CONTROLS("Smart Controls"),
    SETTINGS("Settings & About")
}

class MainActivity : Activity() {
    private lateinit var screen: LinearLayout
    private val preferences by lazy { getSharedPreferences("elder_beta", MODE_PRIVATE) }
    private var pendingImportPage: Page? = null
    private var touchHiddenSwitch: Switch? = null
    private var touchModeSwitch: Switch? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Palette.background
        window.navigationBarColor = Palette.background
        showPage(Page.HOME)
    }

    @Deprecated("Use Activity Result APIs when migrating this Activity to ComponentActivity.")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQUEST_IMPORT || resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        val page = pendingImportPage ?: return
        pendingImportPage = null
        try {
            importFile(uri, page)
            Toast.makeText(this, "Imported", Toast.LENGTH_SHORT).show()
            showPage(page)
        } catch (error: IOException) {
            showOperationError("Unable to import file", error)
        } catch (error: SecurityException) {
            showOperationError("Unable to access selected file", error)
        } catch (error: IllegalArgumentException) {
            showOperationError("Invalid selected file", error)
        }
    }

    private fun showPage(page: Page) {
        val scroll = ScrollView(this).apply {
            setBackgroundColor(Palette.background)
            isFillViewport = true
        }
        screen = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(14), dp(20), dp(28))
        }
        scroll.addView(screen)
        setContentView(scroll)

        addHeader()
        addNavigation()
        gap(18)
        when (page) {
            Page.HOME -> homePage()
            Page.VERSION -> versionManagerPage()
            Page.MODS -> fileManagerPage(Page.MODS, "Mods & Modpacks", "Import .jar mods or .zip modpacks into the default Java mods folder.", "mods", setOf("jar", "zip"), "PICK MOD / MODPACK")
            Page.WORLDS -> fileManagerPage(Page.WORLDS, "Worlds / Maps", "Unpack .zip or .mcworld archives in the default Java saves folder. Bedrock worlds are not converted.", "saves", setOf("zip", "mcworld"), "PICK WORLD / MAP")
            Page.SKINS -> fileManagerPage(Page.SKINS, "Skins & Capes", "Save an image here for preview. It is not automatically applied to your Minecraft account.", "skins", setOf("png", "jpg", "jpeg", "webp"), "PICK SKIN IMAGE")
            Page.SHADERS -> fileManagerPage(Page.SHADERS, "Shaders", "Import a .zip shader pack into the default Java shaderpacks folder.", "shaderpacks", setOf("zip"), "PICK SHADER PACK")
            Page.RESOURCE_PACKS -> fileManagerPage(Page.RESOURCE_PACKS, "Resource Packs", "Import a .zip resource pack into the default Java resourcepacks folder.", "resourcepacks", setOf("zip"), "PICK RESOURCE PACK")
            Page.CONTROLS -> controlsPage()
            Page.SETTINGS -> settingsPage()
        }
        addFooter()
    }

    private fun addHeader() {
        val row = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            orientation = LinearLayout.HORIZONTAL
        }
        row.addView(ImageView(this).apply {
            setImageResource(R.drawable.ic_launcher)
            contentDescription = "Elder Launcher BETA logo"
        }, LinearLayout.LayoutParams(dp(54), dp(54)))
        val titleColumn = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        titleColumn.addView(label("ELDER LAUNCHER BETA", 14, Palette.green, true))
        titleColumn.addView(label("MADE BY HAMID | MADE IN PAKISTAN", 10, Palette.muted, true))
        row.addView(titleColumn, LinearLayout.LayoutParams(0, -2, 1f).apply {
            leftMargin = dp(12)
        })
        row.addView(badge("BETA", Palette.green, Palette.background))
        screen.addView(row)
        val creditsRow = horizontal().apply { gravity = Gravity.END }
        creditsRow.addView(actionButton("CREDITS", false, small = true) {
            showPage(Page.SETTINGS)
        }, LinearLayout.LayoutParams(-2, dp(36)))
        screen.addView(creditsRow)
    }

    private fun addNavigation() {
        val nav = horizontal()
        listOf(Page.HOME, Page.VERSION, Page.SETTINGS).forEach { page ->
            nav.addView(actionButton(page.title, page == Page.HOME, small = true) {
                showPage(page)
            }, LinearLayout.LayoutParams(-2, dp(40)).apply { rightMargin = dp(7) })
        }
        screen.addView(nav)
    }

    private fun homePage() {
        screen.addView(card {
            gravity = Gravity.CENTER
            addView(badge("BETA VERSION", Palette.green, Palette.background))
            gap(8)
            addView(CharacterBackdrop(this@MainActivity), LinearLayout.LayoutParams(-1, dp(138)))
            gap(8)
            addView(label("PLAY IN YOUR WAY", 30, Palette.green, true).apply {
                gravity = Gravity.CENTER
            })
            gap(8)
            addView(label("LET'S PLAY MINECRAFT YOUR WAY", 15, Palette.white, true).apply {
                gravity = Gravity.CENTER
            })
            gap(16)
            addView(actionButton("JAVA EDITION", true) {
                showEngineResult(JavaEngine().launch(this@MainActivity))
            },
                LinearLayout.LayoutParams(-1, dp(52)))
            gap(8)
            addView(actionButton("BEDROCK EDITION", true) {
                startActivity(Intent(this@MainActivity, com.elder.launcher.beta.bedrock.BedrockEngineActivity::class.java))
            },
                LinearLayout.LayoutParams(-1, dp(52)))
        })
        gap(12)
        screen.addView(infoCard(
            "BETA NOTICE",
            "You are using BETA version. Some features may be in testing."
        ))
        gap(18)
        sectionTitle("MANAGERS")
        gap(8)
        addManagerGrid()
    }

    private fun versionManagerPage() {
        screen.addView(sectionTitleView("VERSION MANAGER"))
        gap(8)
        screen.addView(label("Manage Java installations in the Java launcher, or manage Bedrock versions through Minecraft.", 14, Palette.muted))
        gap(14)
        screen.addView(actionButton("OPEN JAVA VERSION MANAGER", true) {
            showEngineResult(JavaEngine().launch(this))
        }, LinearLayout.LayoutParams(-1, dp(50)))
        gap(8)
        screen.addView(actionButton("OPEN BEDROCK VERSION MANAGER", false) {
            startActivity(Intent(this, com.elder.launcher.beta.bedrock.BedrockEngineActivity::class.java))
        }, LinearLayout.LayoutParams(-1, dp(50)))
    }

    private fun controlsPage() {
        screen.addView(sectionTitleView("SMART CONTROLS"))
        gap(8)
        screen.addView(label("🖱 MOUSE + ☝ TOUCH", 16, Palette.green, true))
        gap(5)
        screen.addView(label("Auto/Manual Mouse + TOUCH CONTROLS HIDDEN + TOUCH MODE ON/OFF", 13, Palette.muted))
        gap(5)
        screen.addView(label("Control options are saved on this device.", 14, Palette.muted))
        gap(12)
        screen.addView(card {
            addView(preferenceSwitch(
                "Touch controls hidden",
                "Hide touch overlays when supported by the game.",
                "touch_hidden",
                false
            ))
            divider()
            addView(preferenceSwitch(
                "Touch mode",
                "Enable touch-oriented control behavior.",
                "touch_mode",
                true
            ))
            divider()
            addView(label("Mouse mode", 15, Palette.white, true))
            addView(mouseModePicker())
            addView(label("These preferences are saved locally; game control integration is still in testing.", 12, Palette.muted))
            gap(10)
            addView(actionButton("SAVE CONTROLS", true) {
                preferences.edit()
                    .putBoolean("touch_hidden", touchHiddenSwitch?.isChecked ?: false)
                    .putBoolean("touch_mode", touchModeSwitch?.isChecked ?: true)
                    .apply()
                Toast.makeText(this@MainActivity, "Saved", Toast.LENGTH_SHORT).show()
            }, LinearLayout.LayoutParams(-1, dp(48)))
        })
    }

    private fun mouseModePicker(): View {
        val automatic = RadioButton(this).apply {
            id = View.generateViewId()
            text = "Auto"
            setTextColor(Palette.white)
            buttonTintList = android.content.res.ColorStateList.valueOf(Palette.green)
        }
        val manual = RadioButton(this).apply {
            id = View.generateViewId()
            text = "Manual"
            setTextColor(Palette.white)
            buttonTintList = android.content.res.ColorStateList.valueOf(Palette.green)
        }
        return RadioGroup(this).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(automatic)
            addView(manual)
            check(if (preferences.getBoolean("mouse_auto", true)) automatic.id else manual.id)
            setOnCheckedChangeListener { _, checkedId ->
                preferences.edit()
                    .putBoolean("mouse_auto", checkedId == automatic.id)
                    .putBoolean("mouse_manual", checkedId == manual.id)
                    .apply()
            }
        }
    }

    private fun settingsPage() {
        screen.addView(sectionTitleView("SETTINGS"))
        gap(8)
        screen.addView(infoCard(
            "ELDER LAUNCHER BETA",
            "Version 1.0-BETA\nPackage: com.elder.launcher.beta\nMade by Hamid | Made in Pakistan 🇵🇰"
        ))
        gap(14)
        sectionTitle("ABOUT & CREDITS")
        gap(8)
        screen.addView(card {
            addView(label("CREDITS", 17, Palette.white, true))
            gap(10)
            val credits = label(
                "MAIN DEVELOPER\nMADE BY HAMID | MADE IN PAKISTAN\nCreator of Elder Launcher and its Bedrock and Java integrations\n\n" +
                "Java Engine: Cubiq Launcher by VivxKumar07 - https://github.com/VivxKumar07/Cubiq-Launcher\n\n" +
                "Minecraft by Mojang - Elder Launcher is NOT affiliated with Mojang.\n\n" +
                "License: GPL-3.0 - https://www.gnu.org/licenses/gpl-3.0.html.",
                13,
                Palette.muted
            )
            credits.autoLinkMask = android.text.util.Linkify.WEB_URLS
            credits.linksClickable = true
            credits.movementMethod = LinkMovementMethod.getInstance()
            addView(credits)
        })
    }

    private fun addManagerGrid() {
        val managerPages = listOf(
            Triple(Page.VERSION, "VERSION MANAGER", "Install & Manage"),
            Triple(Page.MODS, "MODS & MODPACKS", "Easy Mods & Manage"),
            Triple(Page.WORLDS, "WORLDS / MAPS", "1 Click Play"),
            Triple(Page.SKINS, "SKINS & CAPES", "Show Your Style"),
            Triple(Page.SHADERS, "SHADERS", "Beautiful Graphics"),
            Triple(Page.RESOURCE_PACKS, "RESOURCE PACKS", "Customize Your Game"),
            Triple(Page.CONTROLS, "SMART CONTROLS", "Auto/Manual Mouse + TOUCH CONTROLS HIDDEN + TOUCH MODE ON/OFF")
        )
        managerPages.chunked(2).forEach { pair ->
            val row = horizontal()
            pair.forEach { (page, title, subtitle) ->
                row.addView(card {
                    addView(label(title, 13, Palette.green, true))
                    gap(5)
                    addView(label(subtitle, 12, Palette.muted))
                    gap(8)
                    addView(actionButton("OPEN", false, small = true) {
                        showPage(page)
                    })
                }, LinearLayout.LayoutParams(0, -2, 1f).apply {
                    rightMargin = dp(7)
                })
            }
            screen.addView(row)
            gap(9)
        }
    }

    private fun addFooter() {
        gap(24)
        divider()
        gap(12)
        horizontal().also { row ->
            row.addView(label("MADE BY HAMID | MADE IN PAKISTAN", 11, Palette.muted, true))
            screen.addView(row)
        }
        gap(9)
        listOf(
            "High Performance", "Safe & Secure", "Regular Updates",
            "Official Support", "BUILT FOR MINECRAFT LOVERS"
        ).forEach { text ->
            screen.addView(badge(text, Palette.green, Palette.background))
            gap(6)
        }
    }

    private fun showEngineResult(result: EngineResult) {
        when (result) {
            EngineResult.Launched -> Unit
            is EngineResult.Error -> AlertDialog.Builder(this)
                .setTitle(result.title)
                .setMessage(result.message)
                .setPositiveButton("OK", null)
                .show()
        }
    }

    private fun preferenceSwitch(
        title: String,
        description: String,
        key: String,
        defaultValue: Boolean
    ): View {
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(10), 0, dp(10))
        }
        val row = horizontal().apply { gravity = Gravity.CENTER_VERTICAL }
        row.addView(label(title, 15, Palette.white, true), LinearLayout.LayoutParams(0, -2, 1f))
        val toggle = Switch(this).apply {
            isChecked = preferences.getBoolean(key, defaultValue)
            setOnCheckedChangeListener { _, checked ->
                preferences.edit().putBoolean(key, checked).apply()
            }
            buttonTintList = android.content.res.ColorStateList.valueOf(Palette.green)
        }
        when (key) {
            "touch_hidden" -> touchHiddenSwitch = toggle
            "touch_mode" -> touchModeSwitch = toggle
        }
        row.addView(toggle)
        column.addView(row)
        column.addView(label(description, 12, Palette.muted))
        return column
    }

    private fun fileManagerPage(
        page: Page,
        title: String,
        description: String,
        folderName: String,
        extensions: Set<String>,
        importLabel: String
    ) {
        screen.addView(sectionTitleView(title.uppercase()))
        gap(8)
        screen.addView(label(description, 14, Palette.muted))
        gap(8)
        val folder = managerFolder(page, folderName)
        screen.addView(label(folder.absolutePath, 11, Palette.muted))
        gap(12)
        screen.addView(actionButton(importLabel, true) {
            pendingImportPage = page
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = if (page == Page.SKINS) "image/*" else "*/*"
            }
            startActivityForResult(intent, REQUEST_IMPORT)
        }, LinearLayout.LayoutParams(-1, dp(50)))
        gap(16)
        screen.addView(label("INSTALLED", 15, Palette.green, true))
        gap(8)
        showManagedFiles(page, folder, extensions)
    }

    private fun managerFolder(page: Page, folderName: String): File {
        val filesDirectory = getExternalFilesDir(null) ?: filesDir
        val parent = if (page == Page.SKINS) filesDirectory else File(filesDirectory, ".minecraft")
        return File(parent, folderName)
    }

    private fun showManagedFiles(page: Page, folder: File, extensions: Set<String>) {
        if (!folder.exists() && !folder.mkdirs()) {
            screen.addView(label("Could not create the manager folder.", 14, Palette.white))
            return
        }
        val entries = folder.listFiles()
        if (entries == null) {
            screen.addView(label("Could not read the manager folder.", 14, Palette.white))
            return
        }
        val installed = entries.filter { file ->
            if (page == Page.WORLDS) {
                file.isDirectory
            } else {
                file.isFile && file.extension.lowercase(Locale.ROOT) in extensions
            }
        }.sortedBy { it.name.lowercase(Locale.ROOT) }

        if (page == Page.SKINS && installed.isNotEmpty()) {
            decodeSkinPreview(installed.first())?.let { bitmap ->
                screen.addView(ImageView(this).apply {
                    setImageBitmap(bitmap)
                    contentDescription = "Preview of ${installed.first().name}"
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    background = rounded(Palette.card, 12, Palette.border)
                    setPadding(dp(8), dp(8), dp(8), dp(8))
                }, LinearLayout.LayoutParams(-1, dp(210)))
                gap(10)
            }
        }

        if (installed.isEmpty()) {
            screen.addView(label("Nothing installed yet.", 14, Palette.muted))
            return
        }

        installed.forEach { file ->
            val row = horizontal().apply {
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(12), dp(8), dp(8), dp(8))
                background = rounded(Palette.card, 10, Palette.border)
            }
            row.addView(label(file.name, 14, Palette.white), LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(actionButton("DELETE", false, small = true) {
                AlertDialog.Builder(this)
                    .setTitle("Delete ${file.name}?")
                    .setMessage("This will remove it from ${folder.name}.")
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("Delete") { _, _ ->
                        val deleted = if (file.isDirectory) file.deleteRecursively() else file.delete()
                        if (deleted) {
                            Toast.makeText(this, "Deleted", Toast.LENGTH_SHORT).show()
                            showPage(page)
                        } else {
                            showError("Unable to delete ${file.name}.")
                        }
                    }
                    .show()
            })
            screen.addView(row)
            gap(7)
        }
    }

    private fun decodeSkinPreview(file: File): android.graphics.Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val targetSize = dp(800)
        var sampleSize = 1
        while (bounds.outWidth / sampleSize > targetSize || bounds.outHeight / sampleSize > targetSize) {
            sampleSize *= 2
        }
        return BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply {
            inSampleSize = sampleSize
        })
    }

    private fun importFile(uri: Uri, page: Page) {
        val extensions = when (page) {
            Page.MODS -> setOf("jar", "zip")
            Page.WORLDS -> setOf("zip", "mcworld")
            Page.SKINS -> setOf("png", "jpg", "jpeg", "webp")
            Page.SHADERS, Page.RESOURCE_PACKS -> setOf("zip")
            else -> throw IllegalArgumentException("This screen does not accept files.")
        }
        val name = selectedFileName(uri)
        val extension = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
        if (extension !in extensions) {
            throw IllegalArgumentException("Choose a supported file: ${extensions.joinToString()}.")
        }
        val folderName = when (page) {
            Page.MODS -> "mods"
            Page.WORLDS -> "saves"
            Page.SKINS -> "skins"
            Page.SHADERS -> "shaderpacks"
            Page.RESOURCE_PACKS -> "resourcepacks"
            else -> throw IllegalArgumentException("This screen does not accept files.")
        }
        val folder = managerFolder(page, folderName)
        if (!folder.exists() && !folder.mkdirs()) throw IOException("Could not create ${folder.absolutePath}.")

        if (page == Page.WORLDS) {
            extractWorld(uri, name, folder)
        } else {
            copySelectedFile(uri, name, folder)
        }
    }

    private fun selectedFileName(uri: Uri): String {
        var name: String? = null
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) name = cursor.getString(0)
        }
        val safeName = (name ?: uri.lastPathSegment ?: "").replace('\\', '/').substringAfterLast('/')
        if (safeName.isBlank() || safeName == "." || safeName == "..") {
            throw IllegalArgumentException("The selected file has no usable name.")
        }
        return safeName
    }

    private fun copySelectedFile(uri: Uri, name: String, folder: File) {
        val destination = uniqueFile(folder, name)
        val temporary = File.createTempFile(".import-", ".tmp", folder)
        try {
            val input = contentResolver.openInputStream(uri) ?: throw IOException("Could not open the selected file.")
            input.use { source ->
                temporary.outputStream().use { output -> source.copyTo(output) }
            }
            if (!temporary.renameTo(destination)) throw IOException("Could not save ${destination.name}.")
        } finally {
            if (temporary.exists()) temporary.delete()
        }
    }

    private fun extractWorld(uri: Uri, name: String, folder: File) {
        val worldName = name.substringBeforeLast('.').ifBlank { "Imported World" }
        val destination = uniqueDirectory(folder, worldName)
        if (!destination.mkdirs()) throw IOException("Could not create ${destination.absolutePath}.")
        var extractedFiles = 0
        try {
            val input = contentResolver.openInputStream(uri) ?: throw IOException("Could not open the selected archive.")
            ZipInputStream(input).use { archive ->
                var entry = archive.nextEntry
                while (entry != null) {
                    val relativePath = entry.name.replace('\\', '/')
                    if (relativePath.startsWith('/') || Regex("^[A-Za-z]:").containsMatchIn(relativePath)) {
                        throw IOException("The archive contains an unsafe path.")
                    }
                    val output = File(destination, relativePath).canonicalFile
                    val root = destination.canonicalFile
                    if (output.path != root.path && !output.path.startsWith(root.path + File.separator)) {
                        throw IOException("The archive contains an unsafe path.")
                    }
                    if (entry.isDirectory) {
                        if (!output.exists() && !output.mkdirs()) throw IOException("Could not create ${output.path}.")
                    } else {
                        val parent = output.parentFile
                        if (parent != null && !parent.exists() && !parent.mkdirs()) {
                            throw IOException("Could not create ${parent.path}.")
                        }
                        output.outputStream().use { target -> archive.copyTo(target) }
                        extractedFiles++
                    }
                    archive.closeEntry()
                    entry = archive.nextEntry
                }
            }
            if (extractedFiles == 0) throw IOException("The archive contains no world files.")
            val topLevelEntries = destination.listFiles()
            if (topLevelEntries?.size == 1 && topLevelEntries[0].isDirectory) {
                val wrappedWorld = topLevelEntries[0]
                wrappedWorld.listFiles()?.forEach { child ->
                    if (!child.renameTo(File(destination, child.name))) {
                        throw IOException("Could not unpack ${child.name}.")
                    }
                }
                if (!wrappedWorld.delete()) throw IOException("Could not finish unpacking the world.")
            }
        } catch (error: IOException) {
            destination.deleteRecursively()
            throw error
        } catch (error: SecurityException) {
            destination.deleteRecursively()
            throw error
        }
    }

    private fun uniqueFile(folder: File, name: String): File {
        val extension = name.substringAfterLast('.', "").takeIf { it.isNotEmpty() }?.let { ".$it" }.orEmpty()
        val base = if (extension.isEmpty()) name else name.dropLast(extension.length)
        var candidate = File(folder, name)
        var suffix = 2
        while (candidate.exists()) {
            candidate = File(folder, "$base ($suffix)$extension")
            suffix++
        }
        return candidate
    }

    private fun uniqueDirectory(folder: File, name: String): File {
        var candidate = File(folder, name)
        var suffix = 2
        while (candidate.exists()) {
            candidate = File(folder, "$name ($suffix)")
            suffix++
        }
        return candidate
    }

    private fun showOperationError(title: String, error: Exception) {
        AlertDialog.Builder(this)
            .setTitle(title)
            .setMessage(error.localizedMessage ?: "The operation could not be completed.")
            .setPositiveButton("OK", null)
            .show()
    }

    private fun showError(message: String) {
        showOperationError("Operation failed", IOException(message))
    }

    companion object {
        private const val REQUEST_IMPORT = 1001
    }

    private fun infoCard(title: String, body: String): View = card {
        addView(label(title, 12, Palette.green, true))
        gap(7)
        addView(label(body, 14, Palette.white))
    }

    private fun card(content: LinearLayout.() -> Unit): LinearLayout =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(15), dp(16), dp(15))
            background = rounded(Palette.card, 14, Palette.border)
            content()
        }

    private fun sectionTitleView(text: String): View = label(text, 23, Palette.green, true)
    private fun sectionTitle(text: String) { screen.addView(label(text, 15, Palette.green, true)) }

    private fun actionButton(text: String, primary: Boolean, small: Boolean = false, onClick: () -> Unit): Button =
        Button(this).apply {
            this.text = text
            isAllCaps = false
            textSize = if (small) 12f else 14f
            setTextColor(if (primary) Palette.background else Palette.white)
            background = rounded(if (primary) Palette.green else Palette.card, 10, if (primary) Palette.green else Palette.border)
            minHeight = dp(if (small) 38 else 48)
            minimumHeight = dp(if (small) 38 else 48)
            setPadding(dp(12), 0, dp(12), 0)
            setOnClickListener { onClick() }
        }

    private fun badge(text: String, backgroundColor: Int, textColor: Int): TextView =
        label(text, 10, textColor, true).apply {
            setPadding(dp(9), dp(6), dp(9), dp(6))
            background = rounded(backgroundColor, 30)
        }

    private fun label(text: String, size: Int, color: Int, bold: Boolean = false): TextView =
        TextView(this).apply {
            this.text = text
            textSize = size.toFloat()
            setTextColor(color)
            if (bold) typeface = Typeface.create("sans-serif", Typeface.BOLD)
            setLineSpacing(dp(2).toFloat(), 1f)
        }

    private fun horizontal() = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }

    private fun divider() {
        screen.addView(View(this).apply { setBackgroundColor(Palette.border) },
            LinearLayout.LayoutParams(-1, dp(1)).apply { topMargin = dp(7); bottomMargin = dp(7) })
    }

    private fun gap(height: Int) {
        screen.addView(Space(this), LinearLayout.LayoutParams(1, dp(height)))
    }

    private fun rounded(fill: Int, radius: Int, stroke: Int? = null) =
        GradientDrawable().apply {
            setColor(fill)
            cornerRadius = dp(radius).toFloat()
            if (stroke != null) setStroke(dp(1), stroke)
        }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}

private class CharacterBackdrop(context: android.content.Context) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val scale = minOf(width / 180f, height / 108f)
        val left = (width - 180f * scale) / 2f
        val top = (height - 108f * scale) / 2f

        fun block(x: Float, y: Float, blockWidth: Float, blockHeight: Float, color: Int) {
            paint.color = color
            canvas.drawRect(
                left + x * scale,
                top + y * scale,
                left + (x + blockWidth) * scale,
                top + (y + blockHeight) * scale,
                paint
            )
        }

        val skin = 0xFFD8A477.toInt()
        val hair = 0xFF493125.toInt()
        val shirtBlue = 0xFF3676B8.toInt()
        val pantsBlue = 0xFF263F78.toInt()
        val hairOrange = 0xFFE58A3A.toInt()
        val shirtGreen = 0xFF6D9B3D.toInt()
        val pantsBrown = 0xFF684A35.toInt()
        val eyes = 0xFF252525.toInt()

        block(25f, 4f, 30f, 29f, skin)
        block(25f, 4f, 30f, 7f, hair)
        block(25f, 11f, 5f, 8f, hair)
        block(50f, 11f, 5f, 8f, hair)
        block(32f, 17f, 4f, 4f, eyes)
        block(44f, 17f, 4f, 4f, eyes)
        block(37f, 25f, 7f, 3f, 0xFF9A4F47.toInt())
        block(20f, 36f, 40f, 30f, shirtBlue)
        block(12f, 38f, 8f, 27f, skin)
        block(60f, 38f, 8f, 27f, skin)
        block(22f, 66f, 17f, 36f, pantsBlue)
        block(41f, 66f, 17f, 36f, pantsBlue)
        block(18f, 101f, 21f, 5f, hair)
        block(41f, 101f, 21f, 5f, hair)

        block(112f, 4f, 30f, 29f, skin)
        block(108f, 4f, 34f, 8f, hairOrange)
        block(108f, 12f, 7f, 29f, hairOrange)
        block(135f, 12f, 7f, 29f, hairOrange)
        block(119f, 17f, 4f, 4f, eyes)
        block(131f, 17f, 4f, 4f, eyes)
        block(124f, 25f, 7f, 3f, 0xFF9A4F47.toInt())
        block(108f, 38f, 38f, 28f, shirtGreen)
        block(101f, 39f, 8f, 26f, skin)
        block(145f, 39f, 8f, 26f, skin)
        block(110f, 66f, 16f, 36f, pantsBrown)
        block(128f, 66f, 16f, 36f, pantsBrown)
        block(108f, 101f, 19f, 5f, hair)
        block(128f, 101f, 19f, 5f, hair)

        paint.color = 0x880A0A0A.toInt()
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
    }
}
