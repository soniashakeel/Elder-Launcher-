package com.elder.launcher.beta

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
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
import android.widget.RadioButton
import android.widget.RadioGroup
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
            Page.VERSION -> managerPage("Version Manager", "Install & Manage", "Java versions are managed in Cubiq Launcher. Bedrock versions are managed by Minecraft.")
            Page.MODS -> managerPage("Mods & Modpacks", "Easy Mods & Manage", "Java modpacks are managed in Cubiq Launcher. This screen does not install or modify game files.")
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
                showEngineResult(CubiqEngine().launch(this@MainActivity))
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
            addView(mouseModePicker())
            addView(label("These preferences are saved locally; game control integration is still in testing.", 12, Palette.muted))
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
                "MAIN DEVELOPER\nMADE BY HAMID | MADE IN PAKISTAN\nCreator of Elder Launcher, Elder Bedrock Engine, and Elder Java integration\n\n" +
                "JAVA ENGINE\nCubiq Launcher by VivxKumar07 - https://github.com/VivxKumar07/Cubiq-Launcher\n\n" +
                "Minecraft by Mojang - Elder Launcher is NOT affiliated with Mojang.\n\n" +
                "License: GPL-3.0 - https://www.gnu.org/licenses/gpl-3.0.html. Keep Cubiq license headers.",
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
        row.addView(Switch(this).apply {
            isChecked = preferences.getBoolean(key, defaultValue)
            setOnCheckedChangeListener { _, checked ->
                preferences.edit().putBoolean(key, checked).apply()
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
