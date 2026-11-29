package com.elder.launcher.beta

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.method.LinkMovementMethod
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Space
import android.widget.Switch
import android.widget.TextView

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
    JAVA("Java Edition"),
    BEDROCK("Bedrock Edition"),
    VERSION("Version Manager"),
    MODS("Mods & Modpacks"),
    WORLDS("Worlds / Maps"),
    SKINS("Skins & Capes"),
    SHADERS("Shaders"),
    CONTROLS("Smart Controls"),
    SETTINGS("Settings & About")
}

class MainActivity : Activity() {
    private lateinit var screen: LinearLayout
    private val preferences by lazy { getSharedPreferences("elder_beta", MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Palette.background
        window.navigationBarColor = Palette.background
        showPage(Page.HOME)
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
            Page.JAVA -> javaPage()
            Page.BEDROCK -> bedrockPage()
            Page.VERSION -> managerPage("Version Manager", "Install & Manage", "Java engine integration is not bundled in this BETA. Bedrock version details are managed by the official Minecraft app.")
            Page.MODS -> managerPage("Mods & Modpacks", "Easy Mods & Manage", "No modpacks are imported. Java mod installation is unavailable until a Java engine is integrated.")
            Page.WORLDS -> managerPage("Worlds / Maps", "1 Click Play", "World browsing and import are not enabled in this BETA. Your Minecraft data is not modified.")
            Page.SKINS -> managerPage("Skins & Capes", "Show Your Style", "Skin and cape management is not enabled in this BETA. Sign in or manage content through official Minecraft services.")
            Page.SHADERS -> managerPage("Shaders", "Beautiful Graphics", "Shader installation is not enabled in this BETA.")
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
        row.addView(BrandMark(this), LinearLayout.LayoutParams(dp(54), dp(54)))
        val titleColumn = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        titleColumn.addView(label("ELDER LAUNCHER BETA", 14, Palette.green, true))
        titleColumn.addView(label("MADE BY HAMID | MADE IN PAKISTAN 🇵🇰", 10, Palette.muted, true))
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
        listOf(Page.HOME, Page.JAVA, Page.BEDROCK, Page.VERSION, Page.SETTINGS).forEach { page ->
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
            gap(10)
            addView(label("PLAY IN YOUR WAY", 30, Palette.green, true).apply {
                gravity = Gravity.CENTER
            })
            gap(8)
            addView(label("LET'S PLAY MINECRAFT YOUR WAY", 15, Palette.white, true).apply {
                gravity = Gravity.CENTER
            })
            gap(16)
            addView(actionButton("JAVA EDITION", true) { showPage(Page.JAVA) },
                LinearLayout.LayoutParams(-1, dp(52)))
            gap(8)
            addView(actionButton("BEDROCK EDITION", true) { showPage(Page.BEDROCK) },
                LinearLayout.LayoutParams(-1, dp(52)))
        })
        gap(12)
        screen.addView(infoCard(
            "BETA NOTICE",
            "You are using BETA version. Some features may be in testing."
        ))
        gap(18)
        sectionTitle("CHOOSE YOUR EDITION")
        gap(8)
        screen.addView(editionCard("JAVA EDITION", "Launcher engine integration is not bundled in this BETA.", Page.JAVA))
        gap(9)
        screen.addView(editionCard("BEDROCK EDITION", "Launch the official Minecraft app installed on your device.", Page.BEDROCK))
        gap(18)
        sectionTitle("INSTANCES")
        gap(8)
        listOf("Survive World", "SkyBlock", "Adventure Rock", "Creative Build").forEach { world ->
            screen.addView(card {
                val row = horizontal().apply { gravity = Gravity.CENTER_VERTICAL }
                row.addView(label(world, 16, Palette.white, true), LinearLayout.LayoutParams(0, -2, 1f))
                row.addView(actionButton("PLAY", true, small = true) {
                    showPage(Page.BEDROCK)
                }, LinearLayout.LayoutParams(-2, dp(40)))
                addView(row)
                addView(label("Open Bedrock Edition to select or create a world.", 12, Palette.muted))
            })
            gap(8)
        }
        gap(10)
        sectionTitle("AMAZING FEATURES")
        gap(8)
        val features = listOf(
            "Java Edition Support", "Bedrock Edition Support", "Mods & Modpacks",
            "Worlds / Maps", "Skins & Capes", "Shaders Support", "Resource Packs",
            "Version Manager", "Enhancements & Bugfixes", "Mouse & Keyboard"
        )
        features.chunked(2).forEach { pair ->
            val row = horizontal()
            pair.forEach { feature ->
                row.addView(card {
                    addView(label(feature, 13, Palette.white, true))
                }, LinearLayout.LayoutParams(0, -2, 1f).apply { rightMargin = dp(7) })
            }
            screen.addView(row)
            gap(7)
        }
        gap(10)
        sectionTitle("MANAGERS")
        gap(8)
        addManagerGrid()
    }

    private fun javaPage() {
        screen.addView(sectionTitleView("JAVA EDITION"))
        gap(8)
        screen.addView(infoCard(
            "ENGINE STATUS",
            "Cubiq Launcher is credited below, but its source code and runtime are not bundled in this independent BETA project. Java launch is unavailable until a compatible engine is integrated."
        ))
        gap(12)
        screen.addView(card {
            addView(label("Minecraft Java", 19, Palette.white, true))
            gap(6)
            addView(label("No game files are included. This app does not download Minecraft or third-party launcher code.", 14, Palette.muted))
            gap(14)
            addView(actionButton("CHECK JAVA ENGINE", true) {
                showEngineResult(CubiqEngine().launch(this))
            })
        })
    }

    private fun bedrockPage() {
        screen.addView(sectionTitleView("BEDROCK EDITION"))
        gap(8)
        screen.addView(infoCard(
            "OFFICIAL APP LAUNCH",
            "This button opens the installed Minecraft Bedrock app (com.mojang.minecraftpe). It does not unlock, modify, or install Minecraft."
        ))
        gap(12)
        screen.addView(card {
            addView(label("Ready to play?", 19, Palette.white, true))
            gap(6)
            addView(label("Minecraft must already be installed from an official source.", 14, Palette.muted))
            gap(14)
            addView(actionButton("LAUNCH MINECRAFT", true) {
                showEngineResult(LeviLauncherUnlocked.launch(this))
            })
        })
    }

    private fun managerPage(title: String, subtitle: String, detail: String) {
        screen.addView(sectionTitleView(title.uppercase()))
        gap(8)
        screen.addView(label(subtitle, 14, Palette.muted))
        gap(14)
        screen.addView(infoCard("BETA STATUS", detail))
        gap(12)
        screen.addView(card {
            addView(label("No changes made to your game", 16, Palette.white, true))
            gap(6)
            addView(label("This manager is an informational BETA screen; it will not show success for actions that are not implemented.", 13, Palette.muted))
        })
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
            gap(6)
            addView(preferenceSwitch(
                "Auto mouse",
                "Let the launcher select the mouse mode.",
                "mouse_auto",
                true
            ))
            addView(preferenceSwitch(
                "Manual mouse",
                "Prefer manual mouse control.",
                "mouse_manual",
                false
            ))
            addView(label("These preferences are saved locally; game control integration is still in testing.", 12, Palette.muted))
        })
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
                "MADE BY HAMID | MADE IN PAKISTAN - Main Developer - BETA Owner\n\n" +
                    "Java Engine: Cubiq Launcher by VivxKumar07 - https://github.com/VivxKumar07/Cubiq-Launcher\n\n" +
                    "Bedrock Engine: Levi Launcher Unlocked / LeviLaunchroid by LiteLDev - https://github.com/LiteLDev/LeviLaunchroid\n\n" +
                    "Minecraft by Mojang Studios / Microsoft - Elder Launcher is NOT affiliated with Mojang\n\n" +
                    "License: GPL-3.0 - https://www.gnu.org/licenses/gpl-3.0.html - Keep all original license headers",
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

    private fun editionCard(title: String, detail: String, page: Page): View = card {
        addView(label(title, 17, Palette.white, true))
        gap(5)
        addView(label(detail, 13, Palette.muted))
        gap(12)
        addView(actionButton("OPEN ${if (page == Page.JAVA) "JAVA" else "BEDROCK"}", true, small = true) {
            showPage(page)
        })
    }

    private fun addFooter() {
        gap(24)
        divider()
        gap(12)
        horizontal().also { row ->
            row.addView(label("MADE BY HAMID | MADE IN PAKISTAN 🇵🇰", 11, Palette.muted, true))
            screen.addView(row)
        }
        gap(9)
        listOf(
            "High Performance", "Safe & Secure", "Regular Updates",
            "Official Support", "BUILT FOR MINECRAFT LOVERS", "BETA VERSION"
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
        row.addView(Switch(this).apply {
            isChecked = preferences.getBoolean(key, defaultValue)
            setOnCheckedChangeListener { _, checked ->
                preferences.edit().putBoolean(key, checked).apply()
                if (key == "mouse_auto" && checked) {
                    preferences.edit().putBoolean("mouse_manual", false).apply()
                } else if (key == "mouse_manual" && checked) {
                    preferences.edit().putBoolean("mouse_auto", false).apply()
                }
            }
            buttonTintList = android.content.res.ColorStateList.valueOf(Palette.green)
        })
        column.addView(row)
        column.addView(label(description, 12, Palette.muted))
        return column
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

private class BrandMark(context: android.content.Context) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val size = minOf(width, height).toFloat()
        val left = (width - size) / 2f
        val top = (height - size) / 2f
        paint.color = Palette.green
        canvas.drawRoundRect(RectF(left, top, left + size, top + size), size * .2f, size * .2f, paint)
        paint.color = 0xFF00C96F.toInt()
        canvas.drawRect(left + size * .1f, top + size * .12f, left + size * .4f, top + size * .37f, paint)
        canvas.drawRect(left + size * .6f, top + size * .63f, left + size * .9f, top + size * .88f, paint)
        paint.color = Palette.background
        canvas.drawRoundRect(RectF(left + size * .13f, top + size * .13f, left + size * .87f, top + size * .87f), size * .12f, size * .12f, paint)
        paint.color = Palette.green
        paint.textSize = size * .37f
        paint.typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
        canvas.drawText("EL", left + size * .17f, top + size * .57f, paint)
        paint.color = Palette.green
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = size * .045f
        val smile = Path().apply {
            moveTo(left + size * .28f, top + size * .67f)
            quadTo(left + size * .5f, top + size * .88f, left + size * .73f, top + size * .67f)
        }
        canvas.drawPath(smile, paint)
        paint.style = Paint.Style.FILL
    }
}
