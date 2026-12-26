package com.typecraft.ime

import android.content.Context
import android.graphics.Color
import org.json.JSONArray
import org.json.JSONObject

data class ThemePreset(
    val id: String,
    val name: String,
    val canvasBg: Int,
    val keyBg: Int,
    val keyPressedBg: Int,
    val modifierBg: Int,
    val keyText: Int,
    val hintText: Int,
    val accentBg: Int,
    val accentText: Int,
    val toolbarBg: Int,
    val borderColor: Int,
    val trailColor: Int,
    val keyBorderWidthDp: Float,
    val keyShadow: Boolean
)

data class WallpaperPreset(
    val id: String,
    val name: String,
    val startHex: String,
    val endHex: String,
    val accentHex: String
)

data class ThemeConfig(
    val themeId: String,
    val canvasBg: Int,
    val keyBg: Int,
    val keyPressedBg: Int,
    val modifierBg: Int,
    val keyText: Int,
    val hintText: Int,
    val accentBg: Int,
    val accentText: Int,
    val toolbarBg: Int,
    val borderColor: Int,
    val trailColor: Int,
    // Wallpaper
    val wallpaperPresetId: String,
    val hasCustomWallpaper: Boolean,
    val wallpaperDimPercent: Int,
    val wallpaperBlurRadius: Int,
    val wallpaperFitMode: String,
    val wallpaperVersion: Long,
    // Key size & layout
    val keyHeightDp: Float,
    val keyWidthPercent: Int,
    val keyRadiusDp: Float,
    val keyShape: String,
    val horizontalGapDp: Float,
    val verticalGapDp: Float,
    val sideMarginDp: Float,
    val bottomPaddingDp: Float,
    val numberRowScalePercent: Int,
    // Key boundaries & shadows
    val keyBorderWidthDp: Float,
    val keyBorderStyle: String,
    val keyOpacityPercent: Int,
    val keyShadow: Boolean,
    val keyShadowStrength: Int,
    val keyShadowOffsetDp: Float,
    // Layout & bars
    val handedMode: String,
    val topNumberMode: String,
    val numberRowCompact: Boolean,
    val showToolbar: Boolean,
    val toolbarHeightDp: Int,
    val toolbarOpacityPercent: Int,
    val showAllKeyHints: Boolean,
    val showKeyPopup: Boolean,
    val keyPressFlash: Boolean,
    val keyPressScale: Boolean,
    val showCommaKey: Boolean,
    val showPeriodKey: Boolean,
    val showGlobeKey: Boolean,
    val showEmojiKey: Boolean,
    val spacebarLabelMode: String,
    val spacebarGestureMode: String,
    val longPressMs: Long,
    // Typography
    val keycapFont: String,
    val keyLabelSp: Float,
    val keyLabelBold: Boolean,
    val hintLabelSp: Float,
    val hintPosition: String,
    val textCaseMode: String,
    val keyLabelShadow: Boolean,
    val outputTextStyle: String,
    // Gestures & glide
    val glideEnabled: Boolean,
    val showGlideTrail: Boolean,
    val trailStyle: String,
    val trailWidthDp: Float,
    val trailOpacityPercent: Int,
    val trailFadeMs: Long,
    val autoSpaceAfterGlide: Boolean,
    val swipeSpacebarCursor: Boolean,
    val swipeBackspaceDeleteWord: Boolean,
    val autoCapitalize: Boolean,
    val doubleSpacePeriod: Boolean,
    // Sound & haptic
    val soundProfile: String,
    val soundVolumePercent: Int,
    val hapticDurationMs: Long,
    // Language & predictions
    val primaryLanguage: String,
    val enabledLanguages: List<String>,
    val autoCorrect: Boolean,
    val showPredictions: Boolean
) {
    val showNumberRow: Boolean get() = topNumberMode == "row"
    val showSymbolHints: Boolean get() = topNumberMode == "hints"
    val uppercaseKeys: Boolean get() = textCaseMode == "upper"
    val soundEnabled: Boolean get() = soundProfile != "off"

    fun applyPreset(preset: ThemePreset): ThemeConfig = copy(
        themeId = preset.id,
        canvasBg = preset.canvasBg,
        keyBg = preset.keyBg,
        keyPressedBg = preset.keyPressedBg,
        modifierBg = preset.modifierBg,
        keyText = preset.keyText,
        hintText = preset.hintText,
        accentBg = preset.accentBg,
        accentText = preset.accentText,
        toolbarBg = preset.toolbarBg,
        borderColor = preset.borderColor,
        trailColor = preset.trailColor,
        keyBorderWidthDp = preset.keyBorderWidthDp,
        keyShadow = preset.keyShadow
    )

    fun toJson(): String {
        val c = JSONObject().apply {
            put("canvasBg", colorToHex(canvasBg))
            put("keyBg", colorToHex(keyBg))
            put("keyPressedBg", colorToHex(keyPressedBg))
            put("modifierBg", colorToHex(modifierBg))
            put("keyText", colorToHex(keyText))
            put("hintText", colorToHex(hintText))
            put("accentBg", colorToHex(accentBg))
            put("accentText", colorToHex(accentText))
            put("toolbarBg", colorToHex(toolbarBg))
            put("borderColor", colorToHex(borderColor))
            put("trailColor", colorToHex(trailColor))
        }
        val wp = JSONObject().apply {
            put("presetId", wallpaperPresetId)
            put("hasCustomWallpaper", hasCustomWallpaper)
            put("dimPercent", wallpaperDimPercent)
            put("blurRadius", wallpaperBlurRadius)
            put("fitMode", wallpaperFitMode)
            put("version", wallpaperVersion)
        }
        val l = JSONObject().apply {
            put("keyHeightDp", keyHeightDp.toDouble())
            put("keyWidthPercent", keyWidthPercent)
            put("keyRadiusDp", keyRadiusDp.toDouble())
            put("keyShape", keyShape)
            put("horizontalGapDp", horizontalGapDp.toDouble())
            put("verticalGapDp", verticalGapDp.toDouble())
            put("sideMarginDp", sideMarginDp.toDouble())
            put("bottomPaddingDp", bottomPaddingDp.toDouble())
            put("numberRowScalePercent", numberRowScalePercent)
            put("keyBorderWidthDp", keyBorderWidthDp.toDouble())
            put("keyBorderStyle", keyBorderStyle)
            put("keyOpacityPercent", keyOpacityPercent)
            put("keyShadow", keyShadow)
            put("keyShadowStrength", keyShadowStrength)
            put("keyShadowOffsetDp", keyShadowOffsetDp.toDouble())
            put("handedMode", handedMode)
            put("topNumberMode", topNumberMode)
            put("showNumberRow", showNumberRow)
            put("numberRowCompact", numberRowCompact)
            put("showToolbar", showToolbar)
            put("toolbarHeightDp", toolbarHeightDp)
            put("toolbarOpacityPercent", toolbarOpacityPercent)
            put("showSymbolHints", showSymbolHints)
            put("showAllKeyHints", showAllKeyHints)
            put("showKeyPopup", showKeyPopup)
            put("keyPressFlash", keyPressFlash)
            put("keyPressScale", keyPressScale)
            put("showCommaKey", showCommaKey)
            put("showPeriodKey", showPeriodKey)
            put("showGlobeKey", showGlobeKey)
            put("showEmojiKey", showEmojiKey)
            put("spacebarLabelMode", spacebarLabelMode)
            put("spacebarGestureMode", spacebarGestureMode)
            put("longPressMs", longPressMs)
        }
        val t = JSONObject().apply {
            put("keycapFont", keycapFont)
            put("keyLabelSp", keyLabelSp.toDouble())
            put("keyLabelBold", keyLabelBold)
            put("hintLabelSp", hintLabelSp.toDouble())
            put("hintPosition", hintPosition)
            put("textCaseMode", textCaseMode)
            put("keyLabelShadow", keyLabelShadow)
            put("outputTextStyle", outputTextStyle)
            put("uppercaseKeys", uppercaseKeys)
        }
        val g = JSONObject().apply {
            put("glideEnabled", glideEnabled)
            put("showGlideTrail", showGlideTrail)
            put("trailStyle", trailStyle)
            put("trailWidthDp", trailWidthDp.toDouble())
            put("trailOpacityPercent", trailOpacityPercent)
            put("trailFadeMs", trailFadeMs)
            put("autoSpaceAfterGlide", autoSpaceAfterGlide)
            put("swipeSpacebarCursor", swipeSpacebarCursor)
            put("swipeBackspaceDeleteWord", swipeBackspaceDeleteWord)
            put("autoCapitalize", autoCapitalize)
            put("doubleSpacePeriod", doubleSpacePeriod)
        }
        val f = JSONObject().apply {
            put("soundEnabled", soundEnabled)
            put("soundProfile", soundProfile)
            put("soundVolumePercent", soundVolumePercent)
            put("hapticDurationMs", hapticDurationMs)
        }
        val langArr = JSONArray()
        enabledLanguages.forEach { langArr.put(it) }
        val lang = JSONObject().apply {
            put("primaryLanguage", primaryLanguage)
            put("enabledLanguages", langArr)
            put("autoCorrect", autoCorrect)
            put("showPredictions", showPredictions)
        }
        return JSONObject().apply {
            put("schemaVersion", 3)
            put("themeId", themeId)
            put("colors", c)
            put("wallpaper", wp)
            put("layout", l)
            put("typography", t)
            put("gestures", g)
            put("feedback", f)
            put("languages", lang)
        }.toString()
    }

    companion object {
        const val PREFS_NAME = "my_keyboard_prefs"
        private const val KEY_CONFIG_JSON = "saved_config_json"
        private const val KEY_CUSTOM_THEMES = "saved_custom_themes_json"

        val ALL_LANGUAGES = listOf(
            "en" to "English",
            "hi" to "Hindi",
            "es" to "Spanish",
            "fr" to "French",
            "de" to "German",
            "ar" to "Arabic",
            "pt" to "Portuguese",
            "ja" to "Japanese"
        )

        val PRESETS = listOf(
            ThemePreset(
                id = "obsidian-slate", name = "Obsidian",
                canvasBg = Color.parseColor("#12161D"), keyBg = Color.parseColor("#232A36"),
                keyPressedBg = Color.parseColor("#374254"), modifierBg = Color.parseColor("#1A2029"),
                keyText = Color.parseColor("#F1F5F9"), hintText = Color.parseColor("#8A96A8"),
                accentBg = Color.parseColor("#2563EB"), accentText = Color.parseColor("#FFFFFF"),
                toolbarBg = Color.parseColor("#0E1218"), borderColor = Color.parseColor("#313B4B"),
                trailColor = Color.parseColor("#60A5FA"), keyBorderWidthDp = 1f, keyShadow = true
            ),
            ThemePreset(
                id = "chalk-minimal", name = "Chalk",
                canvasBg = Color.parseColor("#E6E9EE"), keyBg = Color.parseColor("#FFFFFF"),
                keyPressedBg = Color.parseColor("#DCE2EB"), modifierBg = Color.parseColor("#D4DAE3"),
                keyText = Color.parseColor("#111827"), hintText = Color.parseColor("#64748B"),
                accentBg = Color.parseColor("#111827"), accentText = Color.parseColor("#FFFFFF"),
                toolbarBg = Color.parseColor("#EEF0F4"), borderColor = Color.parseColor("#CBD2DC"),
                trailColor = Color.parseColor("#2563EB"), keyBorderWidthDp = 0.5f, keyShadow = true
            ),
            ThemePreset(
                id = "arctic-frost", name = "Arctic",
                canvasBg = Color.parseColor("#DFEBF4"), keyBg = Color.parseColor("#F6FAFD"),
                keyPressedBg = Color.parseColor("#CBE0F0"), modifierBg = Color.parseColor("#C4D9EA"),
                keyText = Color.parseColor("#0E2439"), hintText = Color.parseColor("#4F6D87"),
                accentBg = Color.parseColor("#0284C7"), accentText = Color.parseColor("#FFFFFF"),
                toolbarBg = Color.parseColor("#EAF3FA"), borderColor = Color.parseColor("#BDD5E8"),
                trailColor = Color.parseColor("#0284C7"), keyBorderWidthDp = 1f, keyShadow = false
            ),
            ThemePreset(
                id = "forest-moss", name = "Forest",
                canvasBg = Color.parseColor("#131A16"), keyBg = Color.parseColor("#202B24"),
                keyPressedBg = Color.parseColor("#314237"), modifierBg = Color.parseColor("#18211C"),
                keyText = Color.parseColor("#ECF3EE"), hintText = Color.parseColor("#87A090"),
                accentBg = Color.parseColor("#16A34A"), accentText = Color.parseColor("#FFFFFF"),
                toolbarBg = Color.parseColor("#0F1512"), borderColor = Color.parseColor("#2D3D33"),
                trailColor = Color.parseColor("#4ADE80"), keyBorderWidthDp = 1f, keyShadow = true
            ),
            ThemePreset(
                id = "sunset-copper", name = "Sunset",
                canvasBg = Color.parseColor("#1E1513"), keyBg = Color.parseColor("#2E211D"),
                keyPressedBg = Color.parseColor("#46322C"), modifierBg = Color.parseColor("#251A17"),
                keyText = Color.parseColor("#FBF1ED"), hintText = Color.parseColor("#B79388"),
                accentBg = Color.parseColor("#EA580C"), accentText = Color.parseColor("#FFFFFF"),
                toolbarBg = Color.parseColor("#17100E"), borderColor = Color.parseColor("#422E28"),
                trailColor = Color.parseColor("#FB923C"), keyBorderWidthDp = 1f, keyShadow = true
            ),
            ThemePreset(
                id = "midnight-indigo", name = "Indigo",
                canvasBg = Color.parseColor("#121324"), keyBg = Color.parseColor("#1F223D"),
                keyPressedBg = Color.parseColor("#32365E"), modifierBg = Color.parseColor("#181A30"),
                keyText = Color.parseColor("#EEF0FF"), hintText = Color.parseColor("#8E93C4"),
                accentBg = Color.parseColor("#4F46E5"), accentText = Color.parseColor("#FFFFFF"),
                toolbarBg = Color.parseColor("#0E0F1D"), borderColor = Color.parseColor("#2E3257"),
                trailColor = Color.parseColor("#818CF8"), keyBorderWidthDp = 1f, keyShadow = true
            ),
            ThemePreset(
                id = "paper-warm", name = "Paper",
                canvasBg = Color.parseColor("#EAE4DA"), keyBg = Color.parseColor("#FAF7F2"),
                keyPressedBg = Color.parseColor("#DFD6C7"), modifierBg = Color.parseColor("#D8CEBD"),
                keyText = Color.parseColor("#2A251D"), hintText = Color.parseColor("#756C5E"),
                accentBg = Color.parseColor("#B45309"), accentText = Color.parseColor("#FFFFFF"),
                toolbarBg = Color.parseColor("#F2EDE4"), borderColor = Color.parseColor("#CFC4B2"),
                trailColor = Color.parseColor("#D97706"), keyBorderWidthDp = 1f, keyShadow = true
            ),
            ThemePreset(
                id = "carbon-amber", name = "Carbon",
                canvasBg = Color.parseColor("#0D0E10"), keyBg = Color.parseColor("#1A1C20"),
                keyPressedBg = Color.parseColor("#2C3038"), modifierBg = Color.parseColor("#141518"),
                keyText = Color.parseColor("#F5F5F4"), hintText = Color.parseColor("#9CA3AF"),
                accentBg = Color.parseColor("#D97706"), accentText = Color.parseColor("#0B0C0E"),
                toolbarBg = Color.parseColor("#090A0B"), borderColor = Color.parseColor("#2A2D34"),
                trailColor = Color.parseColor("#FBBF24"), keyBorderWidthDp = 1f, keyShadow = false
            )
        )

        val WALLPAPER_PRESETS = listOf(
            WallpaperPreset("none", "None", "#12161D", "#12161D", "#2563EB"),
            WallpaperPreset("aurora", "Aurora", "#0B122B", "#0E4D64", "#22D3EE"),
            WallpaperPreset("cyber", "Cyber", "#140A26", "#2E0F4E", "#EC4899"),
            WallpaperPreset("sunset", "Sunset", "#2B102F", "#C2410C", "#FBBF24"),
            WallpaperPreset("ocean", "Ocean", "#07192F", "#0369A1", "#38BDF8"),
            WallpaperPreset("emerald", "Emerald", "#071F17", "#0F766E", "#34D399"),
            WallpaperPreset("rose", "Rose", "#2D0E1E", "#9D174D", "#FB7185"),
            WallpaperPreset("gold", "Gold", "#121212", "#451A03", "#F59E0B")
        )

        val COLOR_SWATCHES = listOf(
            "#000000", "#0D0E10", "#12161D", "#1E293B", "#334155", "#64748B",
            "#CBD5E1", "#F1F5F9", "#FFFFFF", "#2563EB", "#06B6D4", "#38BDF8",
            "#16A34A", "#22C55E", "#EAB308", "#F97316", "#EF4444", "#EC4899",
            "#8B5CF6", "#4F46E5"
        )

        fun colorToHex(color: Int): String = String.format("#%06X", 0xFFFFFF and color)

        fun safeColor(str: String?, fallback: Int): Int {
            return try {
                if (str.isNullOrBlank()) fallback else Color.parseColor(str.trim())
            } catch (_: Exception) {
                fallback
            }
        }

        private fun safeColorHex(str: String?, fallback: String): Int = safeColor(str, Color.parseColor(fallback))

        fun load(context: Context): ThemeConfig {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val saved = prefs.getString(KEY_CONFIG_JSON, null)
            if (!saved.isNullOrBlank()) {
                try {
                    return parseJson(JSONObject(saved))
                } catch (_: Exception) {}
            }
            return loadFromAssets(context)
        }

        fun save(context: Context, config: ThemeConfig) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_CONFIG_JSON, config.toJson())
                .apply()
        }

        fun saveCustomTheme(context: Context, name: String, config: ThemeConfig) {
            val clean = name.trim().ifEmpty { "Custom" }
            val list = loadCustomThemes(context).toMutableList()
            list.removeAll { it.name.equals(clean, ignoreCase = true) }
            list.add(0, ThemePreset(
                id = "custom-${clean.lowercase().replace(' ', '-')}",
                name = clean,
                canvasBg = config.canvasBg,
                keyBg = config.keyBg,
                keyPressedBg = config.keyPressedBg,
                modifierBg = config.modifierBg,
                keyText = config.keyText,
                hintText = config.hintText,
                accentBg = config.accentBg,
                accentText = config.accentText,
                toolbarBg = config.toolbarBg,
                borderColor = config.borderColor,
                trailColor = config.trailColor,
                keyBorderWidthDp = config.keyBorderWidthDp,
                keyShadow = config.keyShadow
            ))
            val arr = JSONArray()
            list.take(6).forEach { p ->
                arr.put(JSONObject().apply {
                    put("id", p.id); put("name", p.name)
                    put("canvasBg", colorToHex(p.canvasBg))
                    put("keyBg", colorToHex(p.keyBg))
                    put("keyPressedBg", colorToHex(p.keyPressedBg))
                    put("modifierBg", colorToHex(p.modifierBg))
                    put("keyText", colorToHex(p.keyText))
                    put("hintText", colorToHex(p.hintText))
                    put("accentBg", colorToHex(p.accentBg))
                    put("accentText", colorToHex(p.accentText))
                    put("toolbarBg", colorToHex(p.toolbarBg))
                    put("borderColor", colorToHex(p.borderColor))
                    put("trailColor", colorToHex(p.trailColor))
                    put("borderW", p.keyBorderWidthDp.toDouble())
                    put("shadow", p.keyShadow)
                })
            }
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit().putString(KEY_CUSTOM_THEMES, arr.toString()).apply()
        }

        fun loadCustomThemes(context: Context): List<ThemePreset> {
            val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_CUSTOM_THEMES, null) ?: return emptyList()
            return try {
                val arr = JSONArray(raw)
                val out = mutableListOf<ThemePreset>()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    out.add(ThemePreset(
                        id = o.optString("id", "custom-$i"),
                        name = o.optString("name", "Custom"),
                        canvasBg = safeColorHex(o.optString("canvasBg"), "#12161D"),
                        keyBg = safeColorHex(o.optString("keyBg"), "#232A36"),
                        keyPressedBg = safeColorHex(o.optString("keyPressedBg"), "#374254"),
                        modifierBg = safeColorHex(o.optString("modifierBg"), "#1A2029"),
                        keyText = safeColorHex(o.optString("keyText"), "#F1F5F9"),
                        hintText = safeColorHex(o.optString("hintText"), "#8A96A8"),
                        accentBg = safeColorHex(o.optString("accentBg"), "#2563EB"),
                        accentText = safeColorHex(o.optString("accentText"), "#FFFFFF"),
                        toolbarBg = safeColorHex(o.optString("toolbarBg"), "#0E1218"),
                        borderColor = safeColorHex(o.optString("borderColor"), "#313B4B"),
                        trailColor = safeColorHex(o.optString("trailColor"), "#60A5FA"),
                        keyBorderWidthDp = o.optDouble("borderW", 1.0).toFloat(),
                        keyShadow = o.optBoolean("shadow", true)
                    ))
                }
                out
            } catch (_: Exception) {
                emptyList()
            }
        }

        fun deleteCustomTheme(context: Context, name: String) {
            val list = loadCustomThemes(context).filterNot { it.name == name }
            val arr = JSONArray()
            list.forEach { p ->
                arr.put(JSONObject().apply {
                    put("id", p.id); put("name", p.name)
                    put("canvasBg", colorToHex(p.canvasBg))
                    put("keyBg", colorToHex(p.keyBg))
                    put("keyPressedBg", colorToHex(p.keyPressedBg))
                    put("modifierBg", colorToHex(p.modifierBg))
                    put("keyText", colorToHex(p.keyText))
                    put("hintText", colorToHex(p.hintText))
                    put("accentBg", colorToHex(p.accentBg))
                    put("accentText", colorToHex(p.accentText))
                    put("toolbarBg", colorToHex(p.toolbarBg))
                    put("borderColor", colorToHex(p.borderColor))
                    put("trailColor", colorToHex(p.trailColor))
                    put("borderW", p.keyBorderWidthDp.toDouble())
                    put("shadow", p.keyShadow)
                })
            }
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit().putString(KEY_CUSTOM_THEMES, arr.toString()).apply()
        }

        fun resetToAssetDefaults(context: Context): ThemeConfig {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit().remove(KEY_CONFIG_JSON).apply()
            return loadFromAssets(context)
        }

        fun loadFromAssets(context: Context): ThemeConfig {
            val raw = context.assets.open("typecraft_config.json").bufferedReader().use { it.readText() }
            return parseJson(JSONObject(raw))
        }

        private fun parseJson(json: JSONObject): ThemeConfig {
            val c = json.optJSONObject("colors") ?: JSONObject()
            val wp = json.optJSONObject("wallpaper") ?: JSONObject()
            val l = json.optJSONObject("layout") ?: JSONObject()
            val t = json.optJSONObject("typography") ?: JSONObject()
            val g = json.optJSONObject("gestures") ?: JSONObject()
            val f = json.optJSONObject("feedback") ?: JSONObject()
            val lang = json.optJSONObject("languages") ?: JSONObject()

            val showNum = l.optBoolean("showNumberRow", true)
            val showHints = l.optBoolean("showSymbolHints", true)
            val topMode = l.optString(
                "topNumberMode",
                when { showNum -> "row"; showHints -> "hints"; else -> "off" }
            )

            val langArr = lang.optJSONArray("enabledLanguages")
            val enabledList = mutableListOf<String>()
            if (langArr != null) {
                for (i in 0 until langArr.length()) {
                    val code = langArr.optString(i, "")
                    if (code.isNotBlank() && !enabledList.contains(code)) enabledList.add(code)
                }
            }
            if (enabledList.isEmpty()) enabledList.addAll(listOf("en", "hi", "es"))
            val primary = lang.optString("primaryLanguage", enabledList.first())
            if (!enabledList.contains(primary)) enabledList.add(0, primary)

            val upperOld = t.optBoolean("uppercaseKeys", false)
            val caseMode = t.optString("textCaseMode", if (upperOld) "upper" else "smart")
            val soundProfile = f.optString("soundProfile", if (f.optBoolean("soundEnabled", true)) "click" else "off")

            return ThemeConfig(
                themeId = json.optString("themeId", "obsidian-slate"),
                canvasBg = safeColorHex(c.optString("canvasBg"), "#12161D"),
                keyBg = safeColorHex(c.optString("keyBg"), "#232A36"),
                keyPressedBg = safeColorHex(c.optString("keyPressedBg"), "#374254"),
                modifierBg = safeColorHex(c.optString("modifierBg"), "#1A2029"),
                keyText = safeColorHex(c.optString("keyText"), "#F1F5F9"),
                hintText = safeColorHex(c.optString("hintText"), "#8A96A8"),
                accentBg = safeColorHex(c.optString("accentBg"), "#2563EB"),
                accentText = safeColorHex(c.optString("accentText"), "#FFFFFF"),
                toolbarBg = safeColorHex(c.optString("toolbarBg"), "#0E1218"),
                borderColor = safeColorHex(c.optString("borderColor"), "#313B4B"),
                trailColor = safeColorHex(c.optString("trailColor"), "#60A5FA"),
                wallpaperPresetId = wp.optString("presetId", "none"),
                hasCustomWallpaper = wp.optBoolean("hasCustomWallpaper", false),
                wallpaperDimPercent = wp.optInt("dimPercent", 40).coerceIn(0, 90),
                wallpaperBlurRadius = wp.optInt("blurRadius", 0).coerceIn(0, 20),
                wallpaperFitMode = wp.optString("fitMode", "crop"),
                wallpaperVersion = wp.optLong("version", 0L),
                keyHeightDp = l.optDouble("keyHeightDp", 48.0).toFloat().coerceIn(34f, 72f),
                keyWidthPercent = l.optInt("keyWidthPercent", 100).coerceIn(80, 100),
                keyRadiusDp = l.optDouble("keyRadiusDp", 8.0).toFloat().coerceIn(0f, 26f),
                keyShape = l.optString("keyShape", "rounded"),
                horizontalGapDp = l.optDouble("horizontalGapDp", 5.0).toFloat().coerceIn(0f, 14f),
                verticalGapDp = l.optDouble("verticalGapDp", 7.0).toFloat().coerceIn(0f, 16f),
                sideMarginDp = l.optDouble("sideMarginDp", 2.0).toFloat().coerceIn(0f, 24f),
                bottomPaddingDp = l.optDouble("bottomPaddingDp", 10.0).toFloat().coerceIn(0f, 36f),
                numberRowScalePercent = l.optInt("numberRowScalePercent", if (l.optBoolean("numberRowCompact", true)) 78 else 100).coerceIn(60, 110),
                keyBorderWidthDp = l.optDouble("keyBorderWidthDp", 1.0).toFloat().coerceIn(0f, 4f),
                keyBorderStyle = l.optString("keyBorderStyle", "solid"),
                keyOpacityPercent = l.optInt("keyOpacityPercent", 96).coerceIn(0, 100),
                keyShadow = l.optBoolean("keyShadow", true),
                keyShadowStrength = l.optInt("keyShadowStrength", 55).coerceIn(0, 100),
                keyShadowOffsetDp = l.optDouble("keyShadowOffsetDp", 2.0).toFloat().coerceIn(0f, 6f),
                handedMode = l.optString("handedMode", "full"),
                topNumberMode = if (topMode in listOf("row", "hints", "off")) topMode else "row",
                numberRowCompact = l.optBoolean("numberRowCompact", true),
                showToolbar = l.optBoolean("showToolbar", true),
                toolbarHeightDp = l.optInt("toolbarHeightDp", 42).coerceIn(32, 56),
                toolbarOpacityPercent = l.optInt("toolbarOpacityPercent", 100).coerceIn(0, 100),
                showAllKeyHints = l.optBoolean("showAllKeyHints", false),
                showKeyPopup = l.optBoolean("showKeyPopup", true),
                keyPressFlash = l.optBoolean("keyPressFlash", true),
                keyPressScale = l.optBoolean("keyPressScale", true),
                showCommaKey = l.optBoolean("showCommaKey", true),
                showPeriodKey = l.optBoolean("showPeriodKey", true),
                showGlobeKey = l.optBoolean("showGlobeKey", true),
                showEmojiKey = l.optBoolean("showEmojiKey", false),
                spacebarLabelMode = l.optString("spacebarLabelMode", "language"),
                spacebarGestureMode = l.optString("spacebarGestureMode", "cursor"),
                longPressMs = l.optLong("longPressMs", 320L).coerceIn(160L, 700L),
                keycapFont = t.optString("keycapFont", "dm-sans"),
                keyLabelSp = t.optDouble("keyLabelSp", 16.0).toFloat().coerceIn(11f, 26f),
                keyLabelBold = t.optBoolean("keyLabelBold", false),
                hintLabelSp = t.optDouble("hintLabelSp", 9.5).toFloat().coerceIn(7f, 14f),
                hintPosition = t.optString("hintPosition", "right"),
                textCaseMode = caseMode,
                keyLabelShadow = t.optBoolean("keyLabelShadow", false),
                outputTextStyle = t.optString("outputTextStyle", "normal"),
                glideEnabled = g.optBoolean("glideEnabled", true),
                showGlideTrail = g.optBoolean("showGlideTrail", true),
                trailStyle = g.optString("trailStyle", "glow"),
                trailWidthDp = g.optDouble("trailWidthDp", 5.0).toFloat().coerceIn(2f, 14f),
                trailOpacityPercent = g.optInt("trailOpacityPercent", 90).coerceIn(25, 100),
                trailFadeMs = g.optLong("trailFadeMs", 420L),
                autoSpaceAfterGlide = g.optBoolean("autoSpaceAfterGlide", true),
                swipeSpacebarCursor = g.optBoolean("swipeSpacebarCursor", true),
                swipeBackspaceDeleteWord = g.optBoolean("swipeBackspaceDeleteWord", true),
                autoCapitalize = g.optBoolean("autoCapitalize", true),
                doubleSpacePeriod = g.optBoolean("doubleSpacePeriod", true),
                soundProfile = soundProfile,
                soundVolumePercent = f.optInt("soundVolumePercent", 65).coerceIn(0, 100),
                hapticDurationMs = f.optLong("hapticDurationMs", 12L).coerceIn(0L, 60L),
                primaryLanguage = primary,
                enabledLanguages = enabledList,
                autoCorrect = lang.optBoolean("autoCorrect", true),
                showPredictions = lang.optBoolean("showPredictions", true)
            )
        }
    }
}
