package com.typecraft.ime

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.AnimationDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.GridLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat

class MainActivity : AppCompatActivity() {
    private lateinit var config: ThemeConfig
    private lateinit var dictionary: DictionaryEngine
    private lateinit var rootCol: LinearLayout
    private lateinit var previewKeyboard: KeyboardCanvasView
    private lateinit var tabBar: LinearLayout
    private lateinit var tabBody: LinearLayout
    private var activeTab = "themes"
    private var activeColorSlot = "accentBg"
    private var lastTestText = ""

    private val pickWallpaper = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            val ok = GifMediaEngine.saveWallpaperFromUri(this, uri)
            if (ok) {
                save(config.copy(hasCustomWallpaper = true, wallpaperVersion = System.currentTimeMillis()), refreshBody = true)
                Toast.makeText(this, "Wallpaper set! Preview & keyboard updated.", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this, "Could not load that image.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun bg(color: Int, radiusDp: Int = 12, strokeColor: Int = Color.TRANSPARENT, strokeDp: Int = 1): GradientDrawable {
        return GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radiusDp).toFloat()
            if (strokeColor != Color.TRANSPARENT) setStroke(dp(strokeDp), strokeColor)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        config = ThemeConfig.load(this)
        dictionary = DictionaryEngine(this)

        rootCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(config.canvasBg)
        }

        // Fixed Top Header + Live Keyboard Preview + Setup Buttons + Tab Bar
        val topHeader = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(12), dp(12), dp(8))
        }
        val titleRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        titleRow.addView(TextView(this).apply {
            text = "My Keyboard Studio"
            textSize = 19f
            setTypeface(null, Typeface.BOLD)
            setTextColor(config.keyText)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        titleRow.addView(smallBtn("Enable", true) { startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)) })
        titleRow.addView(smallBtn("Select", false) {
            (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).showInputMethodPicker()
        })
        titleRow.addView(smallBtn("Mic", false) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.RECORD_AUDIO), 101)
        })
        topHeader.addView(titleRow)

        // LIVE Preview Keyboard (updates instantly on every slider/color/wallpaper tweak!)
        val previewWrap = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = bg(config.toolbarBg, 12, config.borderColor)
            setPadding(dp(4), dp(4), dp(4), dp(4))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) }
        }
        previewKeyboard = KeyboardCanvasView(context = this, config = config, dictionary = dictionary, isPreview = true)
        previewWrap.addView(previewKeyboard)
        topHeader.addView(previewWrap)
        rootCol.addView(topHeader)

        // Category Tab Bar
        val tabScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            setPadding(dp(10), dp(2), dp(10), dp(6))
        }
        tabBar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        tabScroll.addView(tabBar)
        rootCol.addView(tabScroll)

        // Scrollable Settings Body
        val bodyScroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        tabBody = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(4), dp(12), dp(36))
        }
        bodyScroll.addView(tabBody)
        rootCol.addView(bodyScroll)

        setContentView(rootCol)
        renderTabs()
        renderActiveTab()
    }

    private fun smallBtn(label: String, primary: Boolean, onClick: () -> Unit): TextView = TextView(this).apply {
        text = label
        textSize = 11f
        gravity = Gravity.CENTER
        setTextColor(if (primary) config.accentText else config.keyText)
        background = bg(if (primary) config.accentBg else config.keyBg, 8, config.borderColor)
        setPadding(dp(10), dp(6), dp(10), dp(6))
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { leftMargin = dp(5) }
        setOnClickListener { onClick() }
    }

    private fun save(newCfg: ThemeConfig, refreshBody: Boolean = false) {
        config = newCfg
        ThemeConfig.save(this, newCfg)
        rootCol.setBackgroundColor(config.canvasBg)
        previewKeyboard.updateConfig(newCfg)
        if (refreshBody) {
            renderTabs()
            renderActiveTab()
        }
    }

    private fun renderTabs() {
        tabBar.removeAllViews()
        listOf(
            "themes" to "Themes & BG",
            "keys" to "Keys & Borders",
            "fonts" to "Fonts & Hints",
            "feel" to "GIFs & Feel",
            "langs" to "Lang & Test"
        ).forEach { (id, label) ->
            val active = activeTab == id
            tabBar.addView(TextView(this).apply {
                text = label
                textSize = 12.5f
                setTypeface(null, if (active) Typeface.BOLD else Typeface.NORMAL)
                setTextColor(if (active) config.accentText else config.keyText)
                background = bg(if (active) config.accentBg else config.keyBg, 10, config.borderColor)
                setPadding(dp(14), dp(8), dp(14), dp(8))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { rightMargin = dp(6) }
                setOnClickListener {
                    activeTab = id
                    renderTabs()
                    renderActiveTab()
                }
            })
        }
    }

    private fun card(title: String, subtitle: String? = null): LinearLayout {
        val c = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = bg(config.toolbarBg, 14, config.borderColor)
            setPadding(dp(14), dp(12), dp(14), dp(12))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) }
        }
        c.addView(TextView(this).apply {
            text = title; textSize = 14.5f; setTypeface(null, Typeface.BOLD); setTextColor(config.keyText)
        })
        if (!subtitle.isNullOrBlank()) {
            c.addView(TextView(this).apply {
                text = subtitle; textSize = 11f; setTextColor(config.hintText); setPadding(0, dp(2), 0, dp(6))
            })
        }
        return c
    }

    private fun addChips(parent: LinearLayout, opts: List<Pair<String, String>>, selected: String, onPick: (String) -> Unit) {
        val scroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(5) }
        }
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        opts.forEach { (id, label) ->
            val active = id == selected
            row.addView(TextView(this).apply {
                text = label; textSize = 12f
                setTextColor(if (active) config.accentText else config.keyText)
                background = bg(if (active) config.accentBg else config.keyBg, 9, config.borderColor)
                setPadding(dp(12), dp(8), dp(12), dp(8))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { rightMargin = dp(6) }
                setOnClickListener { onPick(id) }
            })
        }
        scroll.addView(row); parent.addView(scroll)
    }

    private fun addSwitch(parent: LinearLayout, label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
        parent.addView(Switch(this).apply {
            text = label; textSize = 12.5f; isChecked = checked; setTextColor(config.keyText)
            setPadding(0, dp(5), 0, dp(5))
            setOnCheckedChangeListener { _, v -> onChange(v) }
        })
    }

    private fun addSlider(parent: LinearLayout, label: String, min: Int, max: Int, value: Int, unit: String, onChange: (Int) -> Unit) {
        val tv = TextView(this).apply {
            text = "$label: $value$unit"; textSize = 12f; setTextColor(config.keyText)
            setPadding(0, dp(6), 0, dp(1))
        }
        val sb = SeekBar(this).apply {
            this.max = (max - min).coerceAtLeast(1)
            progress = (value - min).coerceIn(0, this.max)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, p: Int, fromUser: Boolean) {
                    val v = min + p
                    tv.text = "$label: $v$unit"
                    if (fromUser) onChange(v)
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                override fun onStopTrackingTouch(seekBar: SeekBar?) {}
            })
        }
        parent.addView(tv); parent.addView(sb)
    }

    private fun addFloatSlider(parent: LinearLayout, label: String, minX10: Int, maxX10: Int, valueX10: Int, unit: String, onChange: (Float) -> Unit) {
        val tv = TextView(this).apply {
            text = "$label: ${valueX10 / 10f}$unit"; textSize = 12f; setTextColor(config.keyText)
            setPadding(0, dp(6), 0, dp(1))
        }
        val sb = SeekBar(this).apply {
            this.max = (maxX10 - minX10).coerceAtLeast(1)
            progress = (valueX10 - minX10).coerceIn(0, this.max)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, p: Int, fromUser: Boolean) {
                    val v = (minX10 + p) / 10f
                    tv.text = "$label: $v$unit"
                    if (fromUser) onChange(v)
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                override fun onStopTrackingTouch(seekBar: SeekBar?) {}
            })
        }
        parent.addView(tv); parent.addView(sb)
    }

    private fun renderActiveTab() {
        tabBody.removeAllViews()
        when (activeTab) {
            "themes" -> buildThemesTab()
            "keys" -> buildKeysTab()
            "fonts" -> buildFontsTab()
            "feel" -> buildFeelTab()
            "langs" -> buildLangsTab()
        }
    }

    private fun buildThemesTab() {
        // 1. Wallpaper Photo & Gradient Picker
        val wpCard = card("Keyboard Background Wallpaper", "Apni Gallery se photo lagao ya ready gradient chuno.")
        val btnRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        btnRow.addView(Button(this).apply {
            text = "Pick Gallery Photo"; isAllCaps = false; setTextColor(config.accentText)
            background = bg(config.accentBg, 10)
            layoutParams = LinearLayout.LayoutParams(0, dp(40), 1f).apply { rightMargin = dp(6) }
            setOnClickListener { pickWallpaper.launch("image/*") }
        })
        btnRow.addView(Button(this).apply {
            text = "Remove Photo"; isAllCaps = false; setTextColor(config.keyText)
            background = bg(config.keyBg, 10, config.borderColor)
            layoutParams = LinearLayout.LayoutParams(0, dp(40), 1f)
            setOnClickListener {
                GifMediaEngine.clearWallpaper(this@MainActivity)
                save(config.copy(hasCustomWallpaper = false, wallpaperPresetId = "none", wallpaperVersion = System.currentTimeMillis()), refreshBody = true)
            }
        })
        wpCard.addView(btnRow)

        val wpGrid = GridLayout(this).apply { columnCount = 4; setPadding(0, dp(8), 0, dp(4)) }
        ThemeConfig.WALLPAPER_PRESETS.forEach { wp ->
            val active = !config.hasCustomWallpaper && config.wallpaperPresetId == wp.id
            val swatch = TextView(this).apply {
                text = wp.name; textSize = 10.5f; gravity = Gravity.CENTER; setTextColor(Color.WHITE)
                background = GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    intArrayOf(Color.parseColor(wp.startHex), Color.parseColor(wp.endHex))
                ).apply {
                    cornerRadius = dp(9).toFloat()
                    setStroke(dp(if (active) 2 else 1), if (active) config.accentBg else config.borderColor)
                }
                layoutParams = GridLayout.LayoutParams().apply {
                    width = 0; columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                    height = dp(38); setMargins(dp(3), dp(3), dp(3), dp(3))
                }
                setOnClickListener {
                    save(config.copy(wallpaperPresetId = wp.id, hasCustomWallpaper = false, wallpaperVersion = System.currentTimeMillis()), refreshBody = true)
                }
            }
            wpGrid.addView(swatch)
        }
        wpCard.addView(wpGrid)
        addSlider(wpCard, "Wallpaper Darkness (Dim)", 0, 90, config.wallpaperDimPercent, "%") {
            save(config.copy(wallpaperDimPercent = it))
        }
        addSlider(wpCard, "Wallpaper Blur", 0, 20, config.wallpaperBlurRadius, "") {
            save(config.copy(wallpaperBlurRadius = it))
        }
        addChips(wpCard, listOf("crop" to "Crop Fill", "stretch" to "Stretch", "center" to "Center"), config.wallpaperFitMode) {
            save(config.copy(wallpaperFitMode = it), refreshBody = true)
        }
        tabBody.addView(wpCard)

        // 2. Theme Presets + Custom Saved Themes
        val tCard = card("Theme Presets", "8 built-in themes + apni custom themes save karo.")
        val pGrid = GridLayout(this).apply { columnCount = 2 }
        ThemeConfig.PRESETS.forEach { p ->
            val active = config.themeId == p.id
            val tile = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                background = bg(p.canvasBg, 10, if (active) config.accentBg else p.borderColor, if (active) 2 else 1)
                setPadding(dp(10), dp(9), dp(10), dp(9))
                layoutParams = GridLayout.LayoutParams().apply {
                    width = 0; columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                    setMargins(dp(3), dp(3), dp(3), dp(3))
                }
                setOnClickListener { save(config.applyPreset(p), refreshBody = true) }
            }
            tile.addView(TextView(this).apply {
                text = "MK"; textSize = 9.5f; gravity = Gravity.CENTER; setTextColor(p.accentText)
                background = bg(p.accentBg, 5)
                layoutParams = LinearLayout.LayoutParams(dp(24), dp(24)).apply { rightMargin = dp(8) }
            })
            tile.addView(TextView(this).apply { text = p.name + (if (active) " ✓" else ""); textSize = 12f; setTextColor(p.keyText) })
            pGrid.addView(tile)
        }
        tCard.addView(pGrid)

        val saveRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, dp(8), 0, dp(4)) }
        val nameIn = EditText(this).apply {
            hint = "Save current theme name..."; textSize = 12f; setTextColor(config.keyText); setHintTextColor(config.hintText)
            background = bg(config.keyBg, 8, config.borderColor); setPadding(dp(10), dp(5), dp(10), dp(5))
            layoutParams = LinearLayout.LayoutParams(0, dp(36), 1f).apply { rightMargin = dp(6) }
        }
        saveRow.addView(nameIn)
        saveRow.addView(Button(this).apply {
            text = "Save"; isAllCaps = false; setTextColor(config.accentText); background = bg(config.accentBg, 8)
            layoutParams = LinearLayout.LayoutParams(dp(64), dp(36))
            setOnClickListener {
                ThemeConfig.saveCustomTheme(this@MainActivity, nameIn.text.toString(), config)
                Toast.makeText(this@MainActivity, "Custom theme saved!", Toast.LENGTH_SHORT).show()
                renderActiveTab()
            }
        })
        tCard.addView(saveRow)

        val customs = ThemeConfig.loadCustomThemes(this)
        if (customs.isNotEmpty()) {
            val row = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dp(4), 0, 0) }
            customs.forEach { cp ->
                val item = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
                item.addView(TextView(this).apply {
                    text = "★ ${cp.name}"; textSize = 12f; setTextColor(config.keyText); setPadding(dp(4), dp(6), dp(4), dp(6))
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    setOnClickListener { save(config.applyPreset(cp), refreshBody = true) }
                })
                item.addView(TextView(this).apply {
                    text = "Del"; textSize = 11f; setTextColor(config.hintText); setPadding(dp(8), dp(4), dp(8), dp(4))
                    setOnClickListener { ThemeConfig.deleteCustomTheme(this@MainActivity, cp.name); renderActiveTab() }
                })
                row.addView(item)
            }
            tCard.addView(row)
        }
        tabBody.addView(tCard)

        // 3. Deep 11-Slot Color Studio
        val cCard = card("Deep Color Studio (All 11 Slots)", "Kisi bhi part ka color badlo — HEX code bhi daal sakte ho.")
        val slots = listOf(
            "canvasBg" to "Canvas", "keyBg" to "Key BG", "keyPressedBg" to "Pressed",
            "modifierBg" to "Mod Key", "borderColor" to "Border", "keyText" to "Text",
            "hintText" to "Hints", "accentBg" to "Accent", "accentText" to "Acc Txt",
            "toolbarBg" to "Top Bar", "trailColor" to "Trail"
        )
        addChips(cCard, slots, activeColorSlot) { activeColorSlot = it; renderActiveTab() }

        fun getSlotColor(slot: String): Int = when (slot) {
            "canvasBg" -> config.canvasBg; "keyBg" -> config.keyBg; "keyPressedBg" -> config.keyPressedBg
            "modifierBg" -> config.modifierBg; "borderColor" -> config.borderColor; "keyText" -> config.keyText
            "hintText" -> config.hintText; "accentBg" -> config.accentBg; "accentText" -> config.accentText
            "toolbarBg" -> config.toolbarBg; else -> config.trailColor
        }
        fun applySlotColor(color: Int) {
            val next = when (activeColorSlot) {
                "canvasBg" -> config.copy(canvasBg = color); "keyBg" -> config.copy(keyBg = color)
                "keyPressedBg" -> config.copy(keyPressedBg = color); "modifierBg" -> config.copy(modifierBg = color)
                "borderColor" -> config.copy(borderColor = color); "keyText" -> config.copy(keyText = color)
                "hintText" -> config.copy(hintText = color); "accentBg" -> config.copy(accentBg = color)
                "accentText" -> config.copy(accentText = color); "toolbarBg" -> config.copy(toolbarBg = color)
                else -> config.copy(trailColor = color)
            }
            save(next, refreshBody = true)
        }

        val swGrid = GridLayout(this).apply { columnCount = 10; setPadding(0, dp(8), 0, dp(6)) }
        val curHex = ThemeConfig.colorToHex(getSlotColor(activeColorSlot))
        ThemeConfig.COLOR_SWATCHES.forEach { hex ->
            val ci = Color.parseColor(hex)
            swGrid.addView(TextView(this).apply {
                text = if (curHex.equals(hex, true)) "✓" else ""
                textSize = 11f; gravity = Gravity.CENTER
                setTextColor(if (hex in listOf("#FFFFFF", "#F1F5F9", "#CBD5E1", "#EAB308")) Color.BLACK else Color.WHITE)
                background = bg(ci, 16, config.borderColor)
                layoutParams = GridLayout.LayoutParams().apply {
                    width = 0; columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                    height = dp(26); setMargins(dp(2), dp(2), dp(2), dp(2))
                }
                setOnClickListener { applySlotColor(ci) }
            })
        }
        cCard.addView(swGrid)

        val hexRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val hexIn = EditText(this).apply {
            setText(curHex); hint = "#2563EB"; textSize = 12f
            setTextColor(config.keyText); setHintTextColor(config.hintText)
            background = bg(config.keyBg, 8, config.borderColor); setPadding(dp(10), dp(5), dp(10), dp(5))
            layoutParams = LinearLayout.LayoutParams(0, dp(36), 1f).apply { rightMargin = dp(6) }
        }
        hexRow.addView(hexIn)
        hexRow.addView(Button(this).apply {
            text = "Apply HEX"; isAllCaps = false; setTextColor(config.accentText); background = bg(config.accentBg, 8)
            layoutParams = LinearLayout.LayoutParams(dp(96), dp(36))
            setOnClickListener { applySlotColor(ThemeConfig.safeColor(hexIn.text.toString(), getSlotColor(activeColorSlot))) }
        })
        cCard.addView(hexRow)
        tabBody.addView(cCard)
    }

    private fun buildKeysTab() {
        val profCard = card("One-Tap Key Profiles")
        addChips(profCard, listOf(
            "balanced" to "Balanced", "compact" to "Compact", "tall" to "Tall Thumb",
            "mech" to "3D Mech", "glass" to "Glass BG", "neon" to "Neon Outline"
        ), "") { id ->
            val next = when (id) {
                "compact" -> config.copy(keyHeightDp = 40f, keyRadiusDp = 6f, horizontalGapDp = 3f, verticalGapDp = 4f, topNumberMode = "hints")
                "tall" -> config.copy(keyHeightDp = 58f, keyRadiusDp = 12f, horizontalGapDp = 6f, verticalGapDp = 8f, topNumberMode = "row")
                "mech" -> config.copy(keyShape = "3d", keyBorderStyle = "3d", keyBorderWidthDp = 1.5f, keyShadow = true, keyShadowStrength = 80, keyOpacityPercent = 100)
                "glass" -> config.copy(keyShape = "glass", keyBorderStyle = "top", keyBorderWidthDp = 1f, keyOpacityPercent = 45, wallpaperPresetId = if (config.wallpaperPresetId == "none") "aurora" else config.wallpaperPresetId)
                "neon" -> config.copy(keyShape = "outlined", keyBorderStyle = "glow", keyBorderWidthDp = 1.5f, keyOpacityPercent = 20, keyShadow = false)
                else -> config.copy(keyHeightDp = 48f, keyWidthPercent = 100, keyRadiusDp = 8f, keyShape = "rounded", keyBorderStyle = "solid", keyBorderWidthDp = 1f, keyOpacityPercent = 96, horizontalGapDp = 5f, verticalGapDp = 7f)
            }
            save(next, refreshBody = true)
        }
        tabBody.addView(profCard)

        val sizeCard = card("Key Size, Spacing & Ergonomics")
        addChips(sizeCard, listOf("row" to "Number Row", "hints" to "Corner Hints", "off" to "No Numbers"), config.topNumberMode) {
            save(config.copy(topNumberMode = it), refreshBody = true)
        }
        addChips(sizeCard, listOf("full" to "Full", "left" to "Left Hand", "right" to "Right Hand", "split" to "Split"), config.handedMode) {
            save(config.copy(handedMode = it), refreshBody = true)
        }
        addSlider(sizeCard, "Key Height", 34, 72, config.keyHeightDp.toInt(), "dp") { save(config.copy(keyHeightDp = it.toFloat())) }
        addSlider(sizeCard, "Keyboard Width Scale", 80, 100, config.keyWidthPercent, "%") { save(config.copy(keyWidthPercent = it)) }
        addSlider(sizeCard, "Corner Radius", 0, 26, config.keyRadiusDp.toInt(), "dp") { save(config.copy(keyRadiusDp = it.toFloat())) }
        addSlider(sizeCard, "Horizontal Gap", 0, 14, config.horizontalGapDp.toInt(), "dp") { save(config.copy(horizontalGapDp = it.toFloat())) }
        addSlider(sizeCard, "Vertical Gap", 0, 16, config.verticalGapDp.toInt(), "dp") { save(config.copy(verticalGapDp = it.toFloat())) }
        addSlider(sizeCard, "Side Margin", 0, 24, config.sideMarginDp.toInt(), "dp") { save(config.copy(sideMarginDp = it.toFloat())) }
        addSlider(sizeCard, "Bottom Safe Padding", 0, 36, config.bottomPaddingDp.toInt(), "dp") { save(config.copy(bottomPaddingDp = it.toFloat())) }
        addSlider(sizeCard, "Number Row Height Scale", 60, 110, config.numberRowScalePercent, "%") { save(config.copy(numberRowScalePercent = it)) }
        tabBody.addView(sizeCard)

        val borderCard = card("Deep Key Boundaries, Glass & Shadows")
        addChips(borderCard, listOf(
            "rounded" to "Rounded", "pill" to "Pill", "square" to "Square",
            "outlined" to "Outlined", "flat" to "Flat", "raised" to "Raised",
            "3d" to "3D Mech", "glass" to "Glass"
        ), config.keyShape) { save(config.copy(keyShape = it), refreshBody = true) }

        addChips(borderCard, listOf(
            "solid" to "Solid Border", "3d" to "3D Lip", "glow" to "Neon Glow", "top" to "Top Line", "none" to "No Border"
        ), config.keyBorderStyle) { save(config.copy(keyBorderStyle = it), refreshBody = true) }

        addFloatSlider(borderCard, "Border Width", 0, 40, (config.keyBorderWidthDp * 10).toInt(), "dp") { save(config.copy(keyBorderWidthDp = it)) }
        addSlider(borderCard, "Key Fill Opacity (0% = Clear Glass)", 0, 100, config.keyOpacityPercent, "%") { save(config.copy(keyOpacityPercent = it)) }
        addSwitch(borderCard, "Key Drop Shadows", config.keyShadow) { save(config.copy(keyShadow = it)) }
        addSlider(borderCard, "Shadow Strength", 0, 100, config.keyShadowStrength, "%") { save(config.copy(keyShadowStrength = it)) }
        addFloatSlider(borderCard, "Shadow Offset", 0, 60, (config.keyShadowOffsetDp * 10).toInt(), "dp") { save(config.copy(keyShadowOffsetDp = it)) }

        borderCard.addView(TextView(this).apply { text = "Quick Border Color"; textSize = 11.5f; setTextColor(config.hintText); setPadding(0, dp(8), 0, dp(4)) })
        val bcRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf("#313B4B", "#FFFFFF", "#38BDF8", "#EC4899", "#F59E0B", "#22C55E", "#8B5CF6", "#000000").forEach { hex ->
            val ci = Color.parseColor(hex)
            bcRow.addView(TextView(this).apply {
                text = if (ThemeConfig.colorToHex(config.borderColor).equals(hex, true)) "✓" else ""
                gravity = Gravity.CENTER; textSize = 11f
                setTextColor(if (hex == "#FFFFFF") Color.BLACK else Color.WHITE)
                background = bg(ci, 16, config.accentBg)
                layoutParams = LinearLayout.LayoutParams(dp(30), dp(30)).apply { rightMargin = dp(6) }
                setOnClickListener { save(config.copy(borderColor = ci), refreshBody = true) }
            })
        }
        borderCard.addView(bcRow)
        tabBody.addView(borderCard)
    }

    private fun buildFontsTab() {
        val fCard = card("Typography & Keycap Hints")
        addChips(fCard, listOf(
            "dm-sans" to "Sans", "bricolage" to "Bold Sans", "fraunces" to "Serif",
            "jetbrains-mono" to "Mono", "italic" to "Italic", "cursive" to "Cursive"
        ), config.keycapFont) { save(config.copy(keycapFont = it), refreshBody = true) }
        addSwitch(fCard, "Bold Key Labels", config.keyLabelBold) { save(config.copy(keyLabelBold = it)) }
        addSwitch(fCard, "Key Label Text Shadow", config.keyLabelShadow) { save(config.copy(keyLabelShadow = it)) }
        addSlider(fCard, "Key Label Size", 11, 26, config.keyLabelSp.toInt(), "sp") { save(config.copy(keyLabelSp = it.toFloat())) }
        addChips(fCard, listOf("smart" to "Smart Case", "upper" to "ALL CAPS", "lower" to "all lower"), config.textCaseMode) {
            save(config.copy(textCaseMode = it), refreshBody = true)
        }
        addSwitch(fCard, "Show Symbol Hints on ALL Keys (@ # $ %)", config.showAllKeyHints) { save(config.copy(showAllKeyHints = it)) }
        addFloatSlider(fCard, "Hint Digit/Symbol Size", 70, 140, (config.hintLabelSp * 10).toInt(), "sp") { save(config.copy(hintLabelSp = it)) }
        addChips(fCard, listOf("right" to "Hint Right", "center" to "Hint Center", "left" to "Hint Left"), config.hintPosition) {
            save(config.copy(hintPosition = it), refreshBody = true)
        }
        tabBody.addView(fCard)

        val uCard = card("Stylish Output Typing Font (Unicode)")
        addChips(uCard, UnicodeStyler.STYLES.map { it.id to "${it.name} (${it.preview})" }, config.outputTextStyle) {
            save(config.copy(outputTextStyle = it), refreshBody = true)
        }
        tabBody.addView(uCard)

        val barCard = card("Top Bar & Bottom Row Keys")
        addSwitch(barCard, "Show Top Bar (More + Suggestions)", config.showToolbar) { save(config.copy(showToolbar = it)) }
        addSlider(barCard, "Top Bar Height", 32, 56, config.toolbarHeightDp, "dp") { save(config.copy(toolbarHeightDp = it)) }
        addSlider(barCard, "Top Bar Opacity", 0, 100, config.toolbarOpacityPercent, "%") { save(config.copy(toolbarOpacityPercent = it)) }
        addSwitch(barCard, "Word Suggestions", config.showPredictions) { save(config.copy(showPredictions = it)) }
        addSwitch(barCard, "Auto-Correct", config.autoCorrect) { save(config.copy(autoCorrect = it)) }
        addSwitch(barCard, "Show Comma (,)", config.showCommaKey) { save(config.copy(showCommaKey = it)) }
        addSwitch(barCard, "Show Period (.)", config.showPeriodKey) { save(config.copy(showPeriodKey = it)) }
        addSwitch(barCard, "Show Globe Key", config.showGlobeKey) { save(config.copy(showGlobeKey = it)) }
        addSwitch(barCard, "Show Emoji Key", config.showEmojiKey) { save(config.copy(showEmojiKey = it)) }
        addChips(barCard, listOf("language" to "Space: Lang", "brand" to "Space: MK", "hidden" to "Space: Blank"), config.spacebarLabelMode) {
            save(config.copy(spacebarLabelMode = it), refreshBody = true)
        }
        addChips(barCard, listOf("cursor" to "Swipe: Cursor", "language" to "Swipe: Lang", "off" to "Swipe: Off"), config.spacebarGestureMode) {
            save(config.copy(spacebarGestureMode = it), refreshBody = true)
        }
        tabBody.addView(barCard)
    }

    private fun buildFeelTab() {
        val gifCard = card("Live Offline Animated GIF Preview", "Ab REAL animated GIF89a files banti hain! Keyboard ke More → GIFs se WhatsApp/Instagram/Telegram par seedha bhejo.")
        val grid = GridLayout(this).apply { columnCount = 3 }
        EmojiData.GIFS.take(6).forEach { gf ->
            val anim: AnimationDrawable = GifMediaEngine.buildAnimationDrawable(this, gf)
            val iv = ImageView(this).apply {
                setImageDrawable(anim)
                scaleType = ImageView.ScaleType.CENTER_CROP
                layoutParams = GridLayout.LayoutParams().apply {
                    width = 0; columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                    height = dp(68); setMargins(dp(3), dp(3), dp(3), dp(3))
                }
            }
            iv.post { anim.start() }
            grid.addView(iv)
        }
        gifCard.addView(grid)
        tabBody.addView(gifCard)

        val gCard = card("Glide Typing, Trail & Key Animations")
        addSwitch(gCard, "Glide / Swipe Typing", config.glideEnabled) { save(config.copy(glideEnabled = it)) }
        addSwitch(gCard, "Show Glide Trail", config.showGlideTrail) { save(config.copy(showGlideTrail = it)) }
        addChips(gCard, listOf("glow" to "Glow", "solid" to "Solid", "rainbow" to "Rainbow", "dotted" to "Dotted", "tapered" to "Tapered"), config.trailStyle) {
            save(config.copy(trailStyle = it), refreshBody = true)
        }
        addSlider(gCard, "Trail Width", 2, 14, config.trailWidthDp.toInt(), "dp") { save(config.copy(trailWidthDp = it.toFloat())) }
        addSlider(gCard, "Trail Opacity", 25, 100, config.trailOpacityPercent, "%") { save(config.copy(trailOpacityPercent = it)) }
        addSwitch(gCard, "Key Press Flash Glow", config.keyPressFlash) { save(config.copy(keyPressFlash = it)) }
        addSwitch(gCard, "Key Press Bounce Scale", config.keyPressScale) { save(config.copy(keyPressScale = it)) }
        addSwitch(gCard, "Key Press Popup Bubble", config.showKeyPopup) { save(config.copy(showKeyPopup = it)) }
        addSwitch(gCard, "Double-Space for Period (. )", config.doubleSpacePeriod) { save(config.copy(doubleSpacePeriod = it)) }
        addSwitch(gCard, "Auto-Space After Glide", config.autoSpaceAfterGlide) { save(config.copy(autoSpaceAfterGlide = it)) }
        addSwitch(gCard, "Auto-Capitalize", config.autoCapitalize) { save(config.copy(autoCapitalize = it)) }
        addSwitch(gCard, "Swipe Backspace Delete Word", config.swipeBackspaceDeleteWord) { save(config.copy(swipeBackspaceDeleteWord = it)) }
        addSlider(gCard, "Long-Press Delay", 160, 700, config.longPressMs.toInt(), "ms") { save(config.copy(longPressMs = it.toLong())) }
        tabBody.addView(gCard)

        val sCard = card("Sound & Haptic Feedback")
        addChips(sCard, listOf("off" to "Off", "soft" to "Soft", "click" to "Click", "tick" to "Tick", "thud" to "Thud"), config.soundProfile) {
            save(config.copy(soundProfile = it), refreshBody = true)
        }
        addSlider(sCard, "Sound Volume", 0, 100, config.soundVolumePercent, "%") { save(config.copy(soundVolumePercent = it)) }
        addSlider(sCard, "Haptic Vibration", 0, 60, config.hapticDurationMs.toInt(), "ms") { save(config.copy(hapticDurationMs = it.toLong())) }
        tabBody.addView(sCard)
    }

    private fun buildLangsTab() {
        val testCard = card("Test Typing Box", "Niche tap karke apna live customized keyboard check karo.")
        val testInput = EditText(this).apply {
            hint = "Yahan type karo aur More → GIFs / Stickers check karo..."
            setText(lastTestText); textSize = 13.5f; gravity = Gravity.TOP or Gravity.START
            setTextColor(config.keyText); setHintTextColor(config.hintText)
            background = bg(config.keyBg, 10, config.borderColor); setPadding(dp(10), dp(8), dp(10), dp(8))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(88))
        }
        testCard.addView(testInput)
        tabBody.addView(testCard)

        val langCard = card("Languages & Custom Shortcuts")
        addChips(langCard, ThemeConfig.ALL_LANGUAGES, config.primaryLanguage) { code ->
            val enabled = config.enabledLanguages.toMutableList()
            if (!enabled.contains(code)) enabled.add(code)
            lastTestText = testInput.text.toString()
            save(config.copy(primaryLanguage = code, enabledLanguages = enabled), refreshBody = true)
        }

        val addRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, dp(10), 0, dp(6)) }
        val scIn = EditText(this).apply {
            hint = "brb"; textSize = 12f; setTextColor(config.keyText); setHintTextColor(config.hintText)
            background = bg(config.keyBg, 8, config.borderColor); setPadding(dp(8), dp(5), dp(8), dp(5))
            layoutParams = LinearLayout.LayoutParams(dp(80), dp(36)).apply { rightMargin = dp(6) }
        }
        val wIn = EditText(this).apply {
            hint = "Be right back"; textSize = 12f; setTextColor(config.keyText); setHintTextColor(config.hintText)
            background = bg(config.keyBg, 8, config.borderColor); setPadding(dp(8), dp(5), dp(8), dp(5))
            layoutParams = LinearLayout.LayoutParams(0, dp(36), 1f).apply { rightMargin = dp(6) }
        }
        addRow.addView(scIn); addRow.addView(wIn)
        addRow.addView(Button(this).apply {
            text = "Add"; isAllCaps = false; setTextColor(config.accentText); background = bg(config.accentBg, 8)
            layoutParams = LinearLayout.LayoutParams(dp(58), dp(36))
            setOnClickListener {
                if (wIn.text.toString().isNotBlank()) {
                    dictionary.addCustomWord(this@MainActivity, wIn.text.toString(), config.primaryLanguage, scIn.text.toString())
                    lastTestText = testInput.text.toString()
                    renderActiveTab()
                }
            }
        })
        langCard.addView(addRow)
        dictionary.getCustomWords(this).forEach { cw ->
            val r = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            r.addView(TextView(this).apply {
                text = (if (cw.shortcut.isNotBlank()) "[${cw.shortcut}] → " else "") + cw.word
                textSize = 12.5f; setTextColor(config.keyText)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            r.addView(TextView(this).apply {
                text = "Delete"; textSize = 11f; setTextColor(config.hintText); setPadding(dp(8), dp(4), dp(8), dp(4))
                setOnClickListener { dictionary.removeCustomWord(this@MainActivity, cw.word); renderActiveTab() }
            })
            langCard.addView(r)
        }
        tabBody.addView(langCard)

        val utilCard = card("Backup & Reset")
        utilCard.addView(Button(this).apply {
            text = "Copy Config JSON to Clipboard"; isAllCaps = false; setTextColor(config.keyText)
            background = bg(config.keyBg, 10, config.borderColor)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(42)).apply { bottomMargin = dp(8) }
            setOnClickListener {
                val cm = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("MyKeyboardConfig", config.toJson()))
                Toast.makeText(this@MainActivity, "Config JSON copied!", Toast.LENGTH_SHORT).show()
            }
        })
        utilCard.addView(Button(this).apply {
            text = "Reset All Settings to Default"; isAllCaps = false; setTextColor(Color.WHITE)
            background = bg(Color.parseColor("#DC2626"), 10)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(42))
            setOnClickListener {
                GifMediaEngine.clearWallpaper(this@MainActivity)
                config = ThemeConfig.resetToAssetDefaults(this@MainActivity)
                previewKeyboard.updateConfig(config)
                rootCol.setBackgroundColor(config.canvasBg)
                renderTabs(); renderActiveTab()
                Toast.makeText(this@MainActivity, "All defaults restored!", Toast.LENGTH_SHORT).show()
            }
        })
        tabBody.addView(utilCard)
    }
}
