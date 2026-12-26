package com.typecraft.ime

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs

class KeyboardCanvasView(
    context: Context,
    private var config: ThemeConfig,
    private val dictionary: DictionaryEngine,
    private val isPreview: Boolean = false,
    private val onKeyCommit: (String) -> Unit = {},
    private val onDelete: (Boolean) -> Unit = {},
    private val onEnter: () -> Unit = {},
    private val onVoiceClick: () -> Unit = {},
    private val onEmojiClick: () -> Unit = {},
    private val onCursorMove: (Int) -> Unit = {},
    private val onGlideResult: (List<String>) -> Unit = {},
    private val onLanguageCycle: () -> Unit = {}
) : View(context) {

    private val density = resources.displayMetrics.density
    private fun dp(v: Float): Float = v * density
    private fun sp(v: Float): Float = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v, resources.displayMetrics)

    private var shifted = config.autoCapitalize
    private var symbolsMode = false
    private var symbolsPage2 = false
    private var activeLanguage = config.primaryLanguage
    private val keyBoxes = mutableListOf<KeyHitbox>()
    private var numpadMode = false
    private var phoneMode = false
    private var bypassOutputStyle = false
    private val rowsNumpad = listOf(
        listOf("1","2","3","-"),
        listOf("4","5","6","SPACE"),
        listOf("7","8","9","DEL"),
        listOf("ABC",".","0","ENTER")
    )
    private val rowsPhonepad = listOf(
        listOf("1","2","3","-"),
        listOf("4","5","6","+"),
        listOf("7","8","9","DEL"),
        listOf("*","0","#","ENTER")
    )
    private val activeTrail = mutableListOf<PointF>()
    private var pressedKey: KeyHitbox? = null
    private var touchStartX = 0f
    private var touchStartY = 0f
    private var lastScrubX = 0f
    private var isGliding = false
    private var longPressTriggered = false
    private val handler = Handler(Looper.getMainLooper())
    private val longPressRunnable = Runnable {
        val k = pressedKey
        val h = k?.hint
        if (k != null && !isGliding && !h.isNullOrEmpty()) {
            longPressTriggered = true
            onKeyCommit(h)
            invalidate()
        }
    }

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val dimPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val keyPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val glowBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val lipPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val hintPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val popupPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val popupTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val trailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val trailGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private val qwertyHints = listOf("1","2","3","4","5","6","7","8","9","0")
    private val row2Hints = listOf("@","#","₹","%","&","-","+","(",")")
    private val row3Hints = listOf("*","\"","'",":",";","!","?")

    private val rowsAlpha = listOf(
        listOf("q","w","e","r","t","y","u","i","o","p"),
        listOf("a","s","d","f","g","h","j","k","l"),
        listOf("SHIFT","z","x","c","v","b","n","m","DEL")
    )

    private val rowsSymbols1 = listOf(
        listOf("1","2","3","4","5","6","7","8","9","0"),
        listOf("@","#","₹","_","&","-","+","(",")","/"),
        listOf("MORE_SYM","*","\"","'",":",";","!","?","DEL")
    )

    private val rowsSymbols2 = listOf(
        listOf("~","`","|","•","√","π","÷","×","¶","Δ"),
        listOf("£","€","¥","¢","^","°","=","{","}","\\"),
        listOf("SYM1","%","©","®","™","✓","[","]","DEL")
    )

    init { syncPaints() }

    private fun scaleFactor(): Float = if (isPreview) 0.72f else 1f

    private fun syncPaints() {
        val sc = scaleFactor()
        bgPaint.color = config.canvasBg
        dimPaint.color = Color.argb((config.wallpaperDimPercent * 2.55f).toInt().coerceIn(0, 235), 0, 0, 0)
        shadowPaint.color = Color.argb((config.keyShadowStrength * 1.6f).toInt().coerceIn(0, 180), 0, 0, 0)
        borderPaint.color = config.borderColor
        val bw = if (config.keyShape == "outlined") config.keyBorderWidthDp.coerceAtLeast(1.6f) else config.keyBorderWidthDp
        borderPaint.strokeWidth = dp(bw * sc)
        glowBorderPaint.color = config.accentBg
        glowBorderPaint.alpha = 115
        glowBorderPaint.strokeWidth = dp((bw + 1.8f) * sc)
        lipPaint.color = Color.argb(95, 0, 0, 0)

        textPaint.color = config.keyText
        textPaint.textSize = sp(config.keyLabelSp * sc)
        textPaint.typeface = resolveTypeface()
        if (config.keyLabelShadow) {
            textPaint.setShadowLayer(dp(2f), 0f, dp(1f), Color.argb(170, 0, 0, 0))
        } else {
            textPaint.clearShadowLayer()
        }

        hintPaint.color = config.hintText
        hintPaint.textSize = sp(config.hintLabelSp * sc)
        hintPaint.typeface = Typeface.SANS_SERIF
        hintPaint.textAlign = when (config.hintPosition) {
            "left" -> Paint.Align.LEFT
            "center" -> Paint.Align.CENTER
            else -> Paint.Align.RIGHT
        }

        popupPaint.color = config.keyPressedBg
        popupTextPaint.color = config.keyText
        popupTextPaint.textSize = sp((config.keyLabelSp + 6f) * sc)
        popupTextPaint.typeface = resolveTypeface()

        val trailAlpha = (config.trailOpacityPercent * 2.55f).toInt().coerceIn(40, 255)
        trailPaint.color = config.trailColor
        trailPaint.alpha = trailAlpha
        trailPaint.strokeWidth = dp(config.trailWidthDp * sc)
        trailPaint.pathEffect = if (config.trailStyle == "dotted") {
            DashPathEffect(floatArrayOf(dp(2f), dp(10f)), 0f)
        } else null
        trailGlowPaint.color = config.trailColor
        trailGlowPaint.alpha = (trailAlpha * 0.35f).toInt()
        trailGlowPaint.strokeWidth = dp(config.trailWidthDp * 2.2f * sc)
    }

    private fun resolveTypeface(): Typeface {
        val style = if (config.keyLabelBold) Typeface.BOLD else Typeface.NORMAL
        return when (config.keycapFont) {
            "jetbrains-mono" -> Typeface.create(Typeface.MONOSPACE, style)
            "fraunces", "lora", "playfair" -> Typeface.create(Typeface.SERIF, style)
            "bricolage", "outfit" -> Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            "italic" -> Typeface.create(Typeface.SANS_SERIF, if (config.keyLabelBold) Typeface.BOLD_ITALIC else Typeface.ITALIC)
            "cursive" -> Typeface.create(Typeface.SERIF, Typeface.ITALIC)
            else -> Typeface.create(Typeface.SANS_SERIF, style)
        }
    }

    fun updateConfig(newConfig: ThemeConfig) {
        config = newConfig
        activeLanguage = config.primaryLanguage
        syncPaints()
        requestLayout()
        invalidate()
    }

    fun setLanguage(code: String) {
        activeLanguage = code
        invalidate()
    }

    fun setInputMode(isNumber: Boolean, isPhone: Boolean, isPlainTextOnly: Boolean) {
        numpadMode = isNumber || isPhone
        phoneMode = isPhone
        bypassOutputStyle = isPlainTextOnly || numpadMode
        if (bypassOutputStyle) shifted = false
        else shifted = config.autoCapitalize
        if (!numpadMode) {
            symbolsMode = false
            symbolsPage2 = false
        }
        requestLayout()
        invalidate()
    }

    private fun buildBottomRow(): List<String> {
        val row = mutableListOf(if (symbolsMode) "ABC" else "SYM")
        if (config.showEmojiKey) row.add("EMOJI")
        if (config.showCommaKey) row.add(",")
        if (config.showGlobeKey) row.add("LANG")
        row.add("SPACE")
        if (config.showPeriodKey) row.add(".")
        row.add("MIC")
        row.add("ENTER")
        return row
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val sc = scaleFactor()
        val w = MeasureSpec.getSize(widthMeasureSpec)
        val hasNumRow = !numpadMode && config.showNumberRow && !symbolsMode
        val numH = if (hasNumRow) {
            dp(config.keyHeightDp * sc) * (config.numberRowScalePercent / 100f) + dp(config.verticalGapDp * sc)
        } else 0f
        val rowMult = if (numpadMode) 1.08f else 1f
        val bodyH = 4 * dp(config.keyHeightDp * sc * rowMult) + 5 * dp(config.verticalGapDp * sc) + dp(config.bottomPaddingDp * sc)
        setMeasuredDimension(w, (numH + bodyH).toInt())
    }

    private fun layoutKeys(totalWidth: Int) {
        keyBoxes.clear()
        val sc = scaleFactor()
        val gapX = dp(config.horizontalGapDp * sc)
        val gapY = dp(config.verticalGapDp * sc)
        val keyH = dp(config.keyHeightDp * sc)
        val sidePad = dp(config.sideMarginDp * sc)
        val innerW = (totalWidth - sidePad * 2f).coerceAtLeast(100f)

        val widthScale = when (config.handedMode) {
            "left", "right" -> 0.80f
            else -> config.keyWidthPercent / 100f
        }
        val areaWidth = innerW * widthScale
        val offsetX = when (config.handedMode) {
            "right" -> totalWidth - sidePad - areaWidth
            "left" -> sidePad
            else -> (totalWidth - areaWidth) / 2f
        }
        val splitGap = if (config.handedMode == "split" && !numpadMode) dp(26f * sc) else 0f

        var y = gapY

        if (numpadMode) {
            val nh = keyH * 1.08f
            val nRows = if (phoneMode) rowsPhonepad else rowsNumpad
            nRows.forEach { row ->
                val usableW = areaWidth - gapX * (row.size + 1)
                val kw = usableW / row.size
                var x = offsetX + gapX
                row.forEach { label ->
                    keyBoxes.add(KeyHitbox(label, RectF(x, y, x + kw, y + nh)))
                    x += kw + gapX
                }
                y += nh + gapY
            }
            return
        }

        if (config.showNumberRow && !symbolsMode) {
            val nh = keyH * (config.numberRowScalePercent / 100f)
            val usableW = areaWidth - gapX * (qwertyHints.size + 1) - splitGap
            val kw = usableW / qwertyHints.size
            var x = offsetX + gapX
            qwertyHints.forEachIndexed { i, n ->
                if (i == 5 && splitGap > 0f) x += splitGap
                keyBoxes.add(KeyHitbox(n, RectF(x, y, x + kw, y + nh)))
                x += kw + gapX
            }
            y += nh + gapY
        }

        val bodyRows = when {
            symbolsMode && symbolsPage2 -> rowsSymbols2
            symbolsMode -> rowsSymbols1
            else -> rowsAlpha
        }

        bodyRows.forEachIndexed { rowIdx, row ->
            val weights = row.map { label ->
                when (label) {
                    "SHIFT", "DEL", "MORE_SYM", "SYM1" -> 1.45f
                    else -> 1f
                }
            }
            val totalWeight = weights.sum()
            val rowPad = if (!symbolsMode && rowIdx == 1) dp(12f * sc) else 0f
            val usableW = areaWidth - rowPad * 2 - gapX * (row.size + 1) - splitGap
            var x = offsetX + rowPad + gapX
            val splitAt = row.size / 2
            row.forEachIndexed { i, label ->
                if (i == splitAt && splitGap > 0f) x += splitGap
                val kw = usableW * (weights[i] / totalWeight)
                val hint = when {
                    !symbolsMode && rowIdx == 0 && config.showSymbolHints -> qwertyHints[i]
                    !symbolsMode && rowIdx == 1 && config.showAllKeyHints && i < row2Hints.size -> row2Hints[i]
                    !symbolsMode && rowIdx == 2 && config.showAllKeyHints && i in 1..7 -> row3Hints[i - 1]
                    else -> null
                }
                keyBoxes.add(KeyHitbox(label, RectF(x, y, x + kw, y + keyH), hint))
                x += kw + gapX
            }
            y += keyH + gapY
        }

        val bottomRow = buildBottomRow()
        val bWeights = bottomRow.map { label ->
            when (label) {
                "SPACE" -> 3.6f
                "SYM", "ABC", "ENTER" -> 1.35f
                ",", "." -> 0.85f
                else -> 0.95f
            }
        }
        val bTotal = bWeights.sum()
        val bUsable = areaWidth - gapX * (bottomRow.size + 1) - (if (splitGap > 0f) splitGap * 0.6f else 0f)
        var bx = offsetX + gapX
        bottomRow.forEachIndexed { i, label ->
            val kw = bUsable * (bWeights[i] / bTotal)
            keyBoxes.add(KeyHitbox(label, RectF(bx, y, bx + kw, y + keyH)))
            bx += kw + gapX
            if (label == "SPACE" && splitGap > 0f) bx += splitGap * 0.6f
        }
    }

    private fun resolveRadius(rect: RectF): Float {
        val sc = scaleFactor()
        return when (config.keyShape) {
            "pill" -> rect.height() / 2f
            "square" -> dp(2f * sc)
            else -> dp(config.keyRadiusDp * sc)
        }
    }

    private fun drawWallpaperLayer(canvas: Canvas) {
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)
        val wp = GifMediaEngine.getWallpaperBitmap(context, config, width, height) ?: return
        val dst = RectF(0f, 0f, width.toFloat(), height.toFloat())
        when (config.wallpaperFitMode) {
            "stretch" -> canvas.drawBitmap(wp, null, dst, null)
            "center" -> {
                val left = (width - wp.width) / 2f
                val top = (height - wp.height) / 2f
                canvas.drawBitmap(wp, left, top, null)
            }
            else -> {
                // Crop fill
                val viewRatio = width.toFloat() / height.toFloat().coerceAtLeast(1f)
                val bmpRatio = wp.width.toFloat() / wp.height.toFloat().coerceAtLeast(1f)
                val src = if (bmpRatio > viewRatio) {
                    val cropW = (wp.height * viewRatio).toInt()
                    val sx = (wp.width - cropW) / 2
                    Rect(sx, 0, sx + cropW, wp.height)
                } else {
                    val cropH = (wp.width / viewRatio).toInt()
                    val sy = (wp.height - cropH) / 2
                    Rect(0, sy, wp.width, sy + cropH)
                }
                canvas.drawBitmap(wp, src, dst, null)
            }
        }
        if (config.wallpaperDimPercent > 0) {
            canvas.drawRect(dst, dimPaint)
        }
    }

    override fun onDraw(canvas: Canvas) {
        drawWallpaperLayer(canvas)
        layoutKeys(width)
        val sc = scaleFactor()

        for (kb in keyBoxes) {
            val isPressed = kb == pressedKey
            val rect = if (isPressed && config.keyPressScale) {
                val grow = dp(2.2f * sc)
                RectF(kb.rect.left - grow, kb.rect.top - grow, kb.rect.right + grow, kb.rect.bottom + grow)
            } else kb.rect

            val r = resolveRadius(rect)
            val isAccent = kb.label == "ENTER"
            val isShiftActive = kb.label == "SHIFT" && shifted
            val isMod = kb.label in listOf("SHIFT", "DEL", "SYM", "ABC", "LANG", "MIC", "EMOJI", "MORE_SYM", "SYM1")

            // Shadows & 3D mechanical depth
            if ((config.keyShadow || config.keyShape == "3d") && config.keyShape != "flat" && config.keyShape != "outlined" && config.keyShadowStrength > 0) {
                val off = when (config.keyShape) {
                    "3d" -> dp(3.5f * sc)
                    "raised" -> dp((config.keyShadowOffsetDp + 1.5f) * sc)
                    else -> dp(config.keyShadowOffsetDp * sc)
                }
                canvas.drawRoundRect(RectF(rect.left, rect.top + off, rect.right, rect.bottom + off), r, r, shadowPaint)
            }

            // Key fill
            if (config.keyShape == "outlined" && !isAccent && !isPressed) {
                keyPaint.color = Color.TRANSPARENT
            } else {
                keyPaint.color = when {
                    isPressed && config.keyPressFlash -> config.accentBg
                    isPressed -> config.keyPressedBg
                    isAccent || isShiftActive -> config.accentBg
                    isMod -> config.modifierBg
                    else -> config.keyBg
                }
                val baseAlpha = when {
                    isPressed && config.keyPressFlash -> 185
                    config.keyShape == "glass" -> (config.keyOpacityPercent * 0.45f * 2.55f).toInt().coerceIn(30, 150)
                    else -> (255 * (config.keyOpacityPercent / 100f)).toInt()
                }
                keyPaint.alpha = baseAlpha
            }
            canvas.drawRoundRect(rect, r, r, keyPaint)

            // 3D bottom lip highlight
            if (config.keyBorderStyle == "3d" || config.keyShape == "3d") {
                canvas.drawRoundRect(RectF(rect.left + dp(1f), rect.bottom - dp(3f * sc), rect.right - dp(1f), rect.bottom), r, r, lipPaint)
            }

            // Key boundaries / borders
            val hasBorder = config.keyBorderStyle != "none" && (config.keyBorderWidthDp > 0f || config.keyShape == "outlined" || config.keyShape == "glass")
            if (hasBorder && !isAccent) {
                when (config.keyBorderStyle) {
                    "glow" -> {
                        canvas.drawRoundRect(rect, r, r, glowBorderPaint)
                        canvas.drawRoundRect(rect, r, r, borderPaint)
                    }
                    "top" -> {
                        canvas.drawLine(rect.left + r, rect.top + dp(1f), rect.right - r, rect.top + dp(1f), borderPaint)
                    }
                    "3d" -> {
                        canvas.drawRoundRect(rect, r, r, borderPaint)
                    }
                    else -> canvas.drawRoundRect(rect, r, r, borderPaint)
                }
            }

            textPaint.color = if (isAccent || isShiftActive || (isPressed && config.keyPressFlash)) config.accentText else config.keyText
            textPaint.textSize = when {
                numpadMode && kb.label.length == 1 && kb.label[0].isDigit() -> sp((config.keyLabelSp + 5f).coerceAtLeast(18f) * sc)
                kb.label in listOf("SYM", "ABC", "MORE_SYM", "SYM1") -> sp((config.keyLabelSp - 3f).coerceAtLeast(10f) * sc)
                kb.label == "SPACE" -> sp(11.5f * sc)
                else -> sp(config.keyLabelSp * sc)
            }

            val useUpper = when {
                bypassOutputStyle -> shifted
                config.textCaseMode == "upper" -> true
                config.textCaseMode == "lower" -> false
                else -> shifted
            }

            val display = when (kb.label) {
                "SPACE" -> if (numpadMode) "␣" else when (config.spacebarLabelMode) {
                    "brand" -> "My Keyboard"
                    "hidden" -> ""
                    else -> dictionary.getLanguageName(activeLanguage)
                }
                "SHIFT" -> if (shifted) "⬆" else "⇧"
                "DEL" -> "⌫"
                "ENTER" -> "↵"
                "MIC" -> "🎙"
                "LANG" -> "🌐"
                "EMOJI" -> "😊"
                "SYM" -> "?123"
                "ABC" -> "ABC"
                "MORE_SYM" -> "=<"
                "SYM1" -> "?123"
                else -> if (kb.label.length == 1 && useUpper) kb.label.uppercase() else kb.label
            }

            if (display.isNotEmpty()) {
                val textY = rect.centerY() - (textPaint.descent() + textPaint.ascent()) / 2f
                canvas.drawText(display, rect.centerX(), textY, textPaint)
            }

            val hintStr = kb.hint
            if (!hintStr.isNullOrEmpty()) {
                val hx = when (config.hintPosition) {
                    "left" -> rect.left + dp(4f * sc)
                    "center" -> rect.centerX()
                    else -> rect.right - dp(4f * sc)
                }
                canvas.drawText(hintStr, hx, rect.top + dp(10.5f * sc), hintPaint)
            }
        }

        // Glide trail
        if (config.showGlideTrail && activeTrail.size > 1) {
            val p = Path()
            p.moveTo(activeTrail[0].x, activeTrail[0].y)
            for (i in 1 until activeTrail.size) {
                val prev = activeTrail[i - 1]
                val curr = activeTrail[i]
                p.quadTo(prev.x, prev.y, (prev.x + curr.x) / 2f, (prev.y + curr.y) / 2f)
            }
            if (config.trailStyle == "rainbow") {
                trailPaint.shader = LinearGradient(
                    0f, 0f, width.toFloat(), height.toFloat(),
                    intArrayOf(Color.parseColor("#EC4899"), Color.parseColor("#F59E0B"), Color.parseColor("#22C55E"), Color.parseColor("#38BDF8")),
                    null, Shader.TileMode.CLAMP
                )
            } else {
                trailPaint.shader = null
            }
            if (config.trailStyle == "glow" || config.trailStyle == "rainbow") {
                canvas.drawPath(p, trailGlowPaint)
            }
            canvas.drawPath(p, trailPaint)
        }

        // Key-press popup bubble
        val pk = pressedKey
        if (config.showKeyPopup && !isPreview && pk != null && !isGliding && pk.label.length == 1) {
            val pw = (pk.rect.width() * 1.15f).coerceAtLeast(dp(38f))
            val ph = dp(48f)
            val left = (pk.cx - pw / 2f).coerceIn(dp(2f), (width - pw - dp(2f)).coerceAtLeast(dp(2f)))
            val top = (pk.rect.top - ph - dp(6f)).coerceAtLeast(dp(2f))
            val popRect = RectF(left, top, left + pw, top + ph)
            canvas.drawRoundRect(popRect, dp(10f), dp(10f), popupPaint)
            canvas.drawRoundRect(popRect, dp(10f), dp(10f), borderPaint)
            val popHint = pk.hint
            val popText = if (longPressTriggered && !popHint.isNullOrEmpty()) popHint
            else if (config.textCaseMode == "upper" || (config.textCaseMode == "smart" && shifted)) pk.label.uppercase()
            else pk.label
            val py = popRect.centerY() - (popupTextPaint.descent() + popupTextPaint.ascent()) / 2f
            canvas.drawText(popText, popRect.centerX(), py, popupTextPaint)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (isPreview) return false
        val x = event.x
        val y = event.y
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                touchStartX = x
                touchStartY = y
                lastScrubX = x
                isGliding = false
                longPressTriggered = false
                activeTrail.clear()
                activeTrail.add(PointF(x, y))
                pressedKey = keyBoxes.firstOrNull { it.rect.contains(x, y) }
                if (!pressedKey?.hint.isNullOrEmpty()) handler.postDelayed(longPressRunnable, config.longPressMs)
                invalidate()
            }
            MotionEvent.ACTION_MOVE -> {
                if (abs(x - touchStartX) > dp(14f) || abs(y - touchStartY) > dp(14f)) {
                    handler.removeCallbacks(longPressRunnable)
                }
                if (pressedKey?.label == "SPACE" && config.spacebarGestureMode == "cursor" && config.swipeSpacebarCursor) {
                    val delta = x - lastScrubX
                    if (abs(delta) > dp(16f)) {
                        onCursorMove(if (delta > 0) 1 else -1)
                        lastScrubX = x
                    }
                    return true
                }
                if (config.glideEnabled && !bypassOutputStyle && pressedKey != null && pressedKey!!.label.length == 1 && !symbolsMode) {
                    activeTrail.add(PointF(x, y))
                    if (abs(x - touchStartX) > dp(22f) || abs(y - touchStartY) > dp(22f)) isGliding = true
                    invalidate()
                }
            }
            MotionEvent.ACTION_UP -> {
                handler.removeCallbacks(longPressRunnable)
                val startKey = pressedKey
                if (longPressTriggered) {
                    // Already emitted hint
                } else if (startKey?.label == "DEL" && config.swipeBackspaceDeleteWord && (touchStartX - x) > dp(40f)) {
                    onDelete(true)
                } else if (startKey?.label == "SPACE" && !numpadMode && config.spacebarGestureMode == "language" && abs(x - touchStartX) > dp(32f)) {
                    onLanguageCycle()
                } else if (isGliding && !bypassOutputStyle && activeTrail.size >= 3 && !symbolsMode) {
                    val matches = GlideDecoder.decode(activeTrail, keyBoxes, dictionary.getAllWords(activeLanguage))
                    if (matches.isNotEmpty()) onGlideResult(matches)
                } else if (startKey != null) {
                    when (startKey.label) {
                        "SHIFT" -> shifted = !shifted
                        "DEL" -> onDelete(false)
                        "ENTER" -> onEnter()
                        "SPACE" -> onKeyCommit(" ")
                        "MIC" -> onVoiceClick()
                        "EMOJI" -> onEmojiClick()
                        "LANG" -> onLanguageCycle()
                        "SYM" -> { symbolsMode = true; symbolsPage2 = false }
                        "ABC" -> { numpadMode = false; symbolsMode = false; symbolsPage2 = false; requestLayout() }
                        "MORE_SYM" -> symbolsPage2 = true
                        "SYM1" -> symbolsPage2 = false
                        else -> {
                            val ch = if (startKey.label.length == 1 && shifted) startKey.label.uppercase() else startKey.label
                            // CRITICAL: NEVER apply custom Unicode fonts on PIN / Number / Password / Email / URL fields!
                            val out = if (bypassOutputStyle || numpadMode) ch else UnicodeStyler.transform(ch, config.outputTextStyle)
                            onKeyCommit(out)
                            if (shifted && (bypassOutputStyle || config.textCaseMode != "upper") && startKey.label.length == 1 && startKey.label[0].isLetter()) {
                                shifted = false
                            }
                        }
                    }
                }
                pressedKey = null
                isGliding = false
                longPressTriggered = false
                activeTrail.clear()
                invalidate()
            }
            MotionEvent.ACTION_CANCEL -> {
                handler.removeCallbacks(longPressRunnable)
                pressedKey = null
                isGliding = false
                activeTrail.clear()
                invalidate()
            }
        }
        return true
    }
}
