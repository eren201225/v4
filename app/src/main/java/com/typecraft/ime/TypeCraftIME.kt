package com.typecraft.ime

import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.AnimationDrawable
import android.graphics.drawable.GradientDrawable
import android.inputmethodservice.InputMethodService
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.core.view.inputmethod.EditorInfoCompat
import androidx.core.view.inputmethod.InputConnectionCompat
import androidx.core.view.inputmethod.InputContentInfoCompat
import org.json.JSONArray
import org.json.JSONObject

private enum class ActiveDrawer { NONE, MORE, EMOJI, STICKERS, GIFS, KITCHEN, CLIPBOARD, EDIT, AI }
private data class ClipEntry(val text: String, val pinned: Boolean)

class TypeCraftIME : InputMethodService() {
    private lateinit var config: ThemeConfig
    private lateinit var dictionary: DictionaryEngine
    private lateinit var rootView: LinearLayout
    private lateinit var topBar: LinearLayout
    private lateinit var suggestionScroll: HorizontalScrollView
    private lateinit var suggestionRow: LinearLayout
    private lateinit var drawerContainer: LinearLayout
    private lateinit var keyboardWrapper: LinearLayout
    private lateinit var keyboardView: KeyboardCanvasView
    private var speechRecognizer: SpeechRecognizer? = null
    private var activeLanguage = "en"
    private var currentWord = StringBuilder()
    private var activeDrawer = ActiveDrawer.NONE
    private var suggestionsExpanded = false
    private var lastCandidates: List<String> = emptyList()
    private var activeEmojiCat = 0
    private var kitchenBase = "😀"
    private var kitchenMixer = "🔥"
    private var lastSpaceMs = 0L
    private var editorInfoRef: EditorInfo? = null
    private var isNumberField = false
    private var isPhoneField = false
    private var isPasswordOrCodeField = false
    private var activeGifCategory = "all"
    private var gifQuery = ""
    private var gifPage = 0
    private val undoStack = ArrayDeque<String>()
    private val clipPrefsKey = "clipboard_history_json"

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun roundedBg(color: Int, radiusDp: Int = 10, strokeColor: Int = Color.TRANSPARENT): GradientDrawable {
        return GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radiusDp).toFloat()
            if (strokeColor != Color.TRANSPARENT) setStroke(dp(1), strokeColor)
        }
    }

    override fun onCreate() {
        super.onCreate()
        config = ThemeConfig.load(this)
        dictionary = DictionaryEngine(this)
        activeLanguage = config.primaryLanguage
        captureSystemClipboard()
    }

    private fun inspectEditorInfo(info: EditorInfo?) {
        editorInfoRef = info
        val type = info?.inputType ?: 0
        val cls = type and InputType.TYPE_MASK_CLASS
        val variation = type and InputType.TYPE_MASK_VARIATION
        isPhoneField = cls == InputType.TYPE_CLASS_PHONE
        isNumberField = cls == InputType.TYPE_CLASS_NUMBER || cls == InputType.TYPE_CLASS_DATETIME
        val isNumPass = cls == InputType.TYPE_CLASS_NUMBER && variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD
        val isTextPass = cls == InputType.TYPE_CLASS_TEXT && (
            variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
            variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD ||
            variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
        )
        val isEmailOrUrl = cls == InputType.TYPE_CLASS_TEXT && (
            variation == InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS ||
            variation == InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS ||
            variation == InputType.TYPE_TEXT_VARIATION_URI
        )
        isPasswordOrCodeField = isNumPass || isTextPass || isEmailOrUrl || isNumberField || isPhoneField
    }

    override fun onStartInput(attribute: EditorInfo?, restarting: Boolean) {
        super.onStartInput(attribute, restarting)
        inspectEditorInfo(attribute)
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        inspectEditorInfo(info)
        currentWord.clear()
        config = ThemeConfig.load(this)
        dictionary.reloadCustomWords(this)
        activeLanguage = config.primaryLanguage
        if (isPasswordOrCodeField) activeDrawer = ActiveDrawer.NONE
        captureSystemClipboard()
        if (::rootView.isInitialized) {
            applyThemeToShell()
            keyboardView.updateConfig(config)
            keyboardView.setInputMode(isNumberField, isPhoneField, isPasswordOrCodeField)
            renderTopBar()
            renderDrawer()
            refreshSuggestions()
        }
    }

    override fun onCreateInputView(): View {
        rootView = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(config.toolbarBg)
        }

        topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(4), dp(8), dp(4))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(config.toolbarHeightDp))
        }
        rootView.addView(topBar)

        suggestionScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
        }
        suggestionRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        suggestionScroll.addView(suggestionRow)

        drawerContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(255))
        }
        rootView.addView(drawerContainer)

        keyboardWrapper = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }

        keyboardView = KeyboardCanvasView(
            context = this,
            config = config,
            dictionary = dictionary,
            isPreview = false,
            onKeyCommit = { text -> handleCommit(text) },
            onDelete = { deleteWord -> handleDelete(deleteWord) },
            onEnter = {
                vibrateAndClick(true)
                val ic = currentInputConnection
                val ei = editorInfoRef
                val action = (ei?.imeOptions ?: 0) and EditorInfo.IME_MASK_ACTION
                val noAction = ((ei?.imeOptions ?: 0) and EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0
                val handled = if (ic != null && !noAction && action in listOf(
                    EditorInfo.IME_ACTION_GO,
                    EditorInfo.IME_ACTION_SEARCH,
                    EditorInfo.IME_ACTION_SEND,
                    EditorInfo.IME_ACTION_NEXT,
                    EditorInfo.IME_ACTION_DONE,
                    EditorInfo.IME_ACTION_PREVIOUS
                )) {
                    ic.performEditorAction(action)
                } else false
                if (!handled) {
                    if (isNumberField || isPhoneField || isPasswordOrCodeField) {
                        sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER)
                    } else {
                        ic?.commitText("\n", 1)
                    }
                }
                currentWord.clear()
                refreshSuggestions()
            },
            onVoiceClick = { startVoiceTyping() },
            onEmojiClick = { toggleDrawer(ActiveDrawer.EMOJI) },
            onCursorMove = { dir ->
                val ic = currentInputConnection ?: return@KeyboardCanvasView
                if (dir > 0) sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_RIGHT)
                else sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_LEFT)
                ic.finishComposingText()
            },
            onGlideResult = { matches ->
                if (isPasswordOrCodeField) return@KeyboardCanvasView
                val top = matches.firstOrNull() ?: return@KeyboardCanvasView
                val out = UnicodeStyler.transform(top, config.outputTextStyle)
                val suffix = if (config.autoSpaceAfterGlide) " " else ""
                currentInputConnection?.commitText(out + suffix, 1)
                currentWord.clear()
                lastCandidates = matches
                renderSuggestions(matches)
            },
            onLanguageCycle = { cycleLanguage() }
        )
        keyboardView.setInputMode(isNumberField, isPhoneField, isPasswordOrCodeField)

        keyboardWrapper.addView(keyboardView)
        rootView.addView(keyboardWrapper)

        applyThemeToShell()
        renderTopBar()
        refreshSuggestions()
        return rootView
    }

    private fun applyThemeToShell() {
        rootView.setBackgroundColor(config.toolbarBg)
        val tbAlpha = (config.toolbarOpacityPercent * 2.55f).toInt().coerceIn(0, 255)
        topBar.setBackgroundColor(Color.argb(tbAlpha, Color.red(config.toolbarBg), Color.green(config.toolbarBg), Color.blue(config.toolbarBg)))
        topBar.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(config.toolbarHeightDp))
        drawerContainer.setBackgroundColor(config.canvasBg)
        topBar.visibility = if (config.showToolbar) View.VISIBLE else View.GONE
    }

    private fun saveAndApply(newCfg: ThemeConfig) {
        config = newCfg
        ThemeConfig.save(this, newCfg)
        applyThemeToShell()
        keyboardView.updateConfig(newCfg)
        renderTopBar()
        renderDrawer()
        refreshSuggestions()
    }

    private fun cycleLanguage() {
        val list = config.enabledLanguages.ifEmpty { listOf("en", "hi") }
        val idx = list.indexOf(activeLanguage).coerceAtLeast(0)
        activeLanguage = list[(idx + 1) % list.size]
        saveAndApply(config.copy(primaryLanguage = activeLanguage))
    }

    private fun toggleDrawer(target: ActiveDrawer) {
        activeDrawer = if (activeDrawer == target) ActiveDrawer.NONE else target
        suggestionsExpanded = false
        renderTopBar()
        renderDrawer()
    }

    private fun sendMediaToApp(uri: Uri?, mimeType: String, label: String, fallbackText: String) {
        val ic = currentInputConnection
        val ei = editorInfoRef
        if (uri != null && ic != null && ei != null) {
            val accepted = EditorInfoCompat.getContentMimeTypes(ei)
            val supportsMime = accepted.any { pattern ->
                ClipDescription.compareMimeTypes(mimeType, pattern)
            }
            if (supportsMime) {
                try {
                    val desc = ClipDescription(label, arrayOf(mimeType))
                    val info = InputContentInfoCompat(uri, desc, null)
                    val ok = InputConnectionCompat.commitContent(
                        ic, ei, info,
                        InputConnectionCompat.INPUT_CONTENT_GRANT_READ_URI_PERMISSION,
                        null
                    )
                    if (ok) return
                } catch (_: Exception) {}
            }
        }
        // Smart fallback for apps that don't accept direct image/gif input (like plain SMS / Notes)
        ic?.commitText("$fallbackText ", 1)
        Toast.makeText(this, "App doesn't accept GIF paste — sent reaction! Try WhatsApp/Telegram/Instagram.", Toast.LENGTH_SHORT).show()
    }

    private fun shareMediaIntent(uri: Uri?, mimeType: String) {
        if (uri == null) return
        try {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(Intent.createChooser(intent, "Send GIF / Sticker").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
        } catch (_: Exception) {}
    }

    private fun renderTopBar() {
        topBar.removeAllViews()

        val moreBtn = TextView(this).apply {
            text = if (activeDrawer == ActiveDrawer.MORE) "✕" else "⊞"
            textSize = 18f
            gravity = Gravity.CENTER
            setTextColor(if (activeDrawer == ActiveDrawer.MORE) config.accentText else config.keyText)
            background = roundedBg(if (activeDrawer == ActiveDrawer.MORE) config.accentBg else config.keyBg, 8)
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(28)).apply { rightMargin = dp(8) }
            setOnClickListener { toggleDrawer(ActiveDrawer.MORE) }
        }
        topBar.addView(moreBtn)

        if (activeDrawer != ActiveDrawer.NONE && activeDrawer != ActiveDrawer.MORE) {
            topBar.addView(TextView(this).apply {
                text = when (activeDrawer) {
                    ActiveDrawer.EMOJI -> "Emoji"
                    ActiveDrawer.STICKERS -> "Stickers (Tap to send)"
                    ActiveDrawer.GIFS -> "Animated GIFs (Tap to send)"
                    ActiveDrawer.KITCHEN -> "Emoji Kitchen"
                    ActiveDrawer.CLIPBOARD -> "Clipboard"
                    ActiveDrawer.EDIT -> "Edit Pad"
                    ActiveDrawer.AI -> "Offline AI Writer"
                    else -> "More"
                }
                textSize = 13f
                setTextColor(config.keyText)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            topBar.addView(TextView(this).apply {
                text = "ABC"
                textSize = 12f
                gravity = Gravity.CENTER
                setTextColor(config.accentText)
                background = roundedBg(config.accentBg, 8)
                setPadding(dp(12), dp(4), dp(12), dp(4))
                setOnClickListener { toggleDrawer(ActiveDrawer.NONE) }
            })
            return
        }

        if (suggestionScroll.parent != null) (suggestionScroll.parent as ViewGroup).removeView(suggestionScroll)
        topBar.addView(suggestionScroll)

        if (config.showPredictions && lastCandidates.size > 3) {
            topBar.addView(TextView(this).apply {
                text = if (suggestionsExpanded) "▴" else "▾"
                textSize = 14f
                gravity = Gravity.CENTER
                setTextColor(config.hintText)
                layoutParams = LinearLayout.LayoutParams(dp(26), dp(26))
                setOnClickListener {
                    suggestionsExpanded = !suggestionsExpanded
                    renderTopBar()
                    renderDrawer()
                }
            })
        }

        if (config.handedMode == "left" || config.handedMode == "right") {
            topBar.addView(TextView(this).apply {
                text = "⤢"
                textSize = 14f
                gravity = Gravity.CENTER
                setTextColor(config.keyText)
                layoutParams = LinearLayout.LayoutParams(dp(26), dp(26)).apply { leftMargin = dp(4) }
                setOnClickListener { saveAndApply(config.copy(handedMode = "full")) }
            })
        }
    }

    private fun renderSuggestions(candidates: List<String>) {
        suggestionRow.removeAllViews()
        if (isPasswordOrCodeField) {
            suggestionRow.addView(TextView(this).apply {
                text = when {
                    isNumberField -> "🔢 PIN / Number Mode · Plain digits"
                    isPhoneField -> "📞 Phone Mode · Plain digits"
                    else -> "🔒 Secure Mode · Plain text (custom font paused)"
                }
                textSize = 11.5f
                setTextColor(config.accentBg)
                setPadding(dp(8), 0, dp(8), 0)
            })
            return
        }
        if (!config.showPredictions) {
            suggestionRow.addView(TextView(this).apply {
                text = "Suggestions off"
                textSize = 11.5f
                setTextColor(config.hintText)
                setPadding(dp(8), 0, dp(8), 0)
            })
            return
        }
        candidates.take(6).forEachIndexed { i, word ->
            suggestionRow.addView(TextView(this).apply {
                text = word
                textSize = 13f
                setTextColor(if (i == 0) config.accentBg else config.keyText)
                setPadding(dp(11), dp(4), dp(11), dp(4))
                background = roundedBg(if (i == 0) config.keyBg else Color.TRANSPARENT, 8)
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { rightMargin = dp(6) }
                setOnClickListener { applySuggestion(word) }
            })
        }
    }

    private fun applySuggestion(word: String) {
        vibrateAndClick()
        val ic = currentInputConnection ?: return
        if (currentWord.isNotEmpty()) ic.deleteSurroundingText(currentWord.length, 0)
        val out = UnicodeStyler.transform(word, config.outputTextStyle)
        ic.commitText("$out ", 1)
        currentWord.clear()
        lastCandidates = dictionary.predictNext(word, activeLanguage)
        renderSuggestions(lastCandidates)
        if (suggestionsExpanded) {
            suggestionsExpanded = false
            renderDrawer()
        }
    }

    private fun renderDrawer() {
        drawerContainer.removeAllViews()
        if (suggestionsExpanded && activeDrawer == ActiveDrawer.NONE) {
            drawerContainer.visibility = View.VISIBLE
            keyboardWrapper.visibility = View.VISIBLE
            drawerContainer.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(96))
            val scroll = ScrollView(this)
            val grid = GridLayout(this).apply { columnCount = 3; setPadding(dp(8), dp(6), dp(8), dp(6)) }
            lastCandidates.take(12).forEach { w ->
                grid.addView(Button(this).apply {
                    text = w
                    isAllCaps = false
                    textSize = 12f
                    setTextColor(config.keyText)
                    background = roundedBg(config.keyBg, 8)
                    layoutParams = GridLayout.LayoutParams().apply {
                        width = 0; columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                        setMargins(dp(4), dp(3), dp(4), dp(3)); height = dp(36)
                    }
                    setOnClickListener { applySuggestion(w) }
                })
            }
            scroll.addView(grid)
            drawerContainer.addView(scroll)
            return
        }

        if (activeDrawer == ActiveDrawer.NONE) {
            drawerContainer.visibility = View.GONE
            keyboardWrapper.visibility = View.VISIBLE
            return
        }

        drawerContainer.visibility = View.VISIBLE
        keyboardWrapper.visibility = View.GONE
        drawerContainer.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(260))

        when (activeDrawer) {
            ActiveDrawer.MORE -> buildMoreDrawer()
            ActiveDrawer.EMOJI, ActiveDrawer.STICKERS, ActiveDrawer.GIFS -> buildMediaDrawer()
            ActiveDrawer.KITCHEN -> buildKitchenDrawer()
            ActiveDrawer.CLIPBOARD -> buildClipboardDrawer()
            ActiveDrawer.EDIT -> buildEditDrawer()
            ActiveDrawer.AI -> buildAiDrawer()
            ActiveDrawer.NONE -> {}
        }
    }

    private fun buildMoreDrawer() {
        val scroll = ScrollView(this)
        val wrap = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(8), dp(8), dp(8), dp(10)) }
        val grid = GridLayout(this).apply { columnCount = 3 }
        listOf(
            Triple("😊", "Emoji", ActiveDrawer.EMOJI),
            Triple("🏷️", "Stickers", ActiveDrawer.STICKERS),
            Triple("🎞️", "GIFs", ActiveDrawer.GIFS),
            Triple("🧪", "Kitchen", ActiveDrawer.KITCHEN),
            Triple("📋", "Clipboard", ActiveDrawer.CLIPBOARD),
            Triple("✥", "Edit Pad", ActiveDrawer.EDIT),
            Triple("✨", "AI Writer", ActiveDrawer.AI)
        ).forEach { (icon, label, target) ->
            grid.addView(makeTile("$icon\n$label") { toggleDrawer(target) })
        }
        grid.addView(makeTile("🎙\nVoice") {
            activeDrawer = ActiveDrawer.NONE; renderTopBar(); renderDrawer(); startVoiceTyping()
        })
        grid.addView(makeTile("🎨\nCustomize") {
            startActivity(Intent(this, MainActivity::class.java).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) })
        })
        wrap.addView(grid)

        wrap.addView(TextView(this).apply {
            text = "QUICK TOGGLES"
            textSize = 10f
            setTextColor(config.hintText)
            setPadding(dp(4), dp(10), dp(4), dp(4))
        })

        val tGrid = GridLayout(this).apply { columnCount = 2 }
        tGrid.addView(makeToggleChip("Numbers: ${config.topNumberMode.uppercase()}", config.topNumberMode != "off") {
            val next = when (config.topNumberMode) { "row" -> "hints"; "hints" -> "off"; else -> "row" }
            saveAndApply(config.copy(topNumberMode = next))
        })
        tGrid.addView(makeToggleChip("Key Shape: ${config.keyShape.uppercase()}", true) {
            val shapes = listOf("rounded", "pill", "square", "outlined", "flat", "raised", "3d", "glass")
            val next = shapes[(shapes.indexOf(config.keyShape) + 1) % shapes.size]
            saveAndApply(config.copy(keyShape = next))
        })
        tGrid.addView(makeToggleChip("Wallpaper: ${config.wallpaperPresetId.uppercase()}", config.wallpaperPresetId != "none" || config.hasCustomWallpaper) {
            val wps = ThemeConfig.WALLPAPER_PRESETS.map { it.id }
            val next = wps[(wps.indexOf(config.wallpaperPresetId) + 1) % wps.size]
            saveAndApply(config.copy(wallpaperPresetId = next, hasCustomWallpaper = false))
        })
        tGrid.addView(makeToggleChip("Glide: ${if (config.glideEnabled) "ON" else "OFF"}", config.glideEnabled) {
            saveAndApply(config.copy(glideEnabled = !config.glideEnabled))
        })
        tGrid.addView(makeToggleChip("Layout: ${config.handedMode.uppercase()}", config.handedMode != "full") {
            val next = when (config.handedMode) { "full" -> "left"; "left" -> "right"; "right" -> "split"; else -> "full" }
            saveAndApply(config.copy(handedMode = next))
        })
        tGrid.addView(makeToggleChip("Style: ${UnicodeStyler.displayName(config.outputTextStyle)}", config.outputTextStyle != "normal") {
            saveAndApply(config.copy(outputTextStyle = UnicodeStyler.cycleNext(config.outputTextStyle)))
        })
        tGrid.addView(makeToggleChip("Lang: ${activeLanguage.uppercase()}", true) { cycleLanguage() })
        tGrid.addView(makeToggleChip("Sound: ${if (config.soundEnabled) "ON" else "OFF"}", config.soundEnabled) {
            saveAndApply(config.copy(soundProfile = if (config.soundEnabled) "off" else "click"))
        })
        wrap.addView(tGrid)
        scroll.addView(wrap)
        drawerContainer.addView(scroll)
    }

    private fun makeTile(label: String, onClick: () -> Unit): TextView = TextView(this).apply {
        text = label
        textSize = 12f
        gravity = Gravity.CENTER
        setTextColor(config.keyText)
        background = roundedBg(config.keyBg, 10, config.borderColor)
        setPadding(dp(6), dp(10), dp(6), dp(10))
        layoutParams = GridLayout.LayoutParams().apply {
            width = 0; columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
            setMargins(dp(4), dp(4), dp(4), dp(4))
        }
        setOnClickListener { vibrateAndClick(); onClick() }
    }

    private fun makeToggleChip(label: String, active: Boolean, onClick: () -> Unit): TextView = TextView(this).apply {
        text = label
        textSize = 11.5f
        gravity = Gravity.CENTER
        setTextColor(if (active) config.accentText else config.keyText)
        background = roundedBg(if (active) config.accentBg else config.keyBg, 8)
        setPadding(dp(8), dp(8), dp(8), dp(8))
        layoutParams = GridLayout.LayoutParams().apply {
            width = 0; columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
            setMargins(dp(4), dp(3), dp(4), dp(3))
        }
        setOnClickListener { vibrateAndClick(); onClick() }
    }

    private fun buildMediaDrawer() {
        val tabs = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(dp(8), dp(6), dp(8), dp(4)) }
        listOf(
            "Emoji" to ActiveDrawer.EMOJI,
            "Stickers" to ActiveDrawer.STICKERS,
            "GIFs" to ActiveDrawer.GIFS,
            "Mix" to ActiveDrawer.KITCHEN
        ).forEach { (name, target) ->
            tabs.addView(TextView(this).apply {
                text = name
                textSize = 12f
                gravity = Gravity.CENTER
                setTextColor(if (activeDrawer == target) config.accentText else config.keyText)
                background = roundedBg(if (activeDrawer == target) config.accentBg else config.keyBg, 8)
                layoutParams = LinearLayout.LayoutParams(0, dp(30), 1f).apply { rightMargin = dp(4) }
                setOnClickListener { activeDrawer = target; renderTopBar(); renderDrawer() }
            })
        }
        drawerContainer.addView(tabs)

        when (activeDrawer) {
            ActiveDrawer.EMOJI -> {
                val searchBox = EditText(this).apply {
                    hint = "Search emoji (happy, love, fire, party...)"
                    textSize = 12f
                    setTextColor(config.keyText)
                    setHintTextColor(config.hintText)
                    background = roundedBg(config.keyBg, 8)
                    setPadding(dp(10), dp(4), dp(10), dp(4))
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(32)).apply {
                        setMargins(dp(8), dp(2), dp(8), dp(4))
                    }
                }
                drawerContainer.addView(searchBox)

                val catScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
                val catRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(dp(8), 0, dp(8), dp(4)) }
                val emojiGridScroll = ScrollView(this).apply { layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f) }
                val emojiGrid = GridLayout(this).apply { columnCount = 7; setPadding(dp(6), dp(4), dp(6), dp(8)) }
                emojiGridScroll.addView(emojiGrid)

                fun fillGrid(items: List<String>) {
                    emojiGrid.removeAllViews()
                    items.forEach { e ->
                        emojiGrid.addView(TextView(this).apply {
                            text = e; textSize = 23f; gravity = Gravity.CENTER
                            layoutParams = GridLayout.LayoutParams().apply { width = 0; columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f); height = dp(38) }
                            setOnClickListener {
                                vibrateAndClick()
                                EmojiData.pushRecent(this@TypeCraftIME, e)
                                currentInputConnection?.commitText(e, 1)
                            }
                        })
                    }
                }

                catRow.addView(TextView(this).apply {
                    text = "🕒"; textSize = 16f; gravity = Gravity.CENTER
                    setPadding(dp(8), dp(2), dp(8), dp(2))
                    background = roundedBg(if (activeEmojiCat == -1) config.accentBg else config.keyBg, 6)
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(28)).apply { rightMargin = dp(4) }
                    setOnClickListener { activeEmojiCat = -1; fillGrid(EmojiData.getRecents(this@TypeCraftIME)) }
                })
                EmojiData.CATEGORIES.forEachIndexed { idx, cat ->
                    catRow.addView(TextView(this).apply {
                        text = cat.icon; textSize = 16f; gravity = Gravity.CENTER
                        setPadding(dp(8), dp(2), dp(8), dp(2))
                        background = roundedBg(if (activeEmojiCat == idx) config.accentBg else config.keyBg, 6)
                        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(28)).apply { rightMargin = dp(4) }
                        setOnClickListener { activeEmojiCat = idx; fillGrid(cat.emojis) }
                    })
                }
                catScroll.addView(catRow)
                drawerContainer.addView(catScroll)
                drawerContainer.addView(emojiGridScroll)
                fillGrid(if (activeEmojiCat == -1) EmojiData.getRecents(this) else EmojiData.CATEGORIES[activeEmojiCat].emojis)

                searchBox.addTextChangedListener(object : TextWatcher {
                    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                        val q = s?.toString() ?: ""
                        fillGrid(if (q.isBlank()) EmojiData.CATEGORIES[activeEmojiCat.coerceAtLeast(0)].emojis else EmojiData.search(q))
                    }
                    override fun afterTextChanged(s: Editable?) {}
                })
            }
            ActiveDrawer.STICKERS -> {
                val scroll = ScrollView(this)
                val grid = GridLayout(this).apply { columnCount = 3; setPadding(dp(6), dp(4), dp(6), dp(8)) }
                EmojiData.STICKERS.forEach { st ->
                    val iv = ImageView(this).apply {
                        setImageBitmap(GifMediaEngine.renderStickerBitmap(st, 160))
                        scaleType = ImageView.ScaleType.FIT_CENTER
                        adjustViewBounds = true
                        setPadding(dp(4), dp(4), dp(4), dp(4))
                        layoutParams = GridLayout.LayoutParams().apply {
                            width = 0; columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                            height = dp(86); setMargins(dp(3), dp(3), dp(3), dp(3))
                        }
                        setOnClickListener {
                            vibrateAndClick()
                            val uri = GifMediaEngine.getOrCreateStickerUri(this@TypeCraftIME, st)
                            sendMediaToApp(uri, "image/png", st.title, st.text)
                        }
                        setOnLongClickListener {
                            shareMediaIntent(GifMediaEngine.getOrCreateStickerUri(this@TypeCraftIME, st), "image/png")
                            true
                        }
                    }
                    grid.addView(iv)
                }
                scroll.addView(grid)
                drawerContainer.addView(scroll)
            }
            ActiveDrawer.GIFS -> {
                val searchBox = EditText(this).apply {
                    hint = "Search 48 GIFs (love, laugh, gm, bhai, party...)"
                    setText(gifQuery)
                    textSize = 11.5f
                    setTextColor(config.keyText)
                    setHintTextColor(config.hintText)
                    background = roundedBg(config.keyBg, 8)
                    setPadding(dp(10), dp(4), dp(10), dp(4))
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(30)).apply {
                        setMargins(dp(8), dp(2), dp(8), dp(4))
                    }
                }
                drawerContainer.addView(searchBox)

                val catScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
                val catRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(dp(8), 0, dp(8), dp(4)) }
                val pageWrap = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
                }

                fun renderGifGrid() {
                    pageWrap.removeAllViews()
                    val filtered = EmojiData.filterGifs(activeGifCategory, gifQuery)
                    val perPage = 9
                    val totalPages = ((filtered.size + perPage - 1) / perPage).coerceAtLeast(1)
                    if (gifPage >= totalPages) gifPage = 0
                    val pageItems = filtered.drop(gifPage * perPage).take(perPage)

                    val scroll = ScrollView(this).apply {
                        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
                    }
                    val grid = GridLayout(this).apply { columnCount = 3; setPadding(dp(6), dp(2), dp(6), dp(4)) }
                    if (pageItems.isEmpty()) {
                        scroll.addView(TextView(this).apply {
                            text = "No GIFs match — try: love, laugh, hype, gm, party, bhai"
                            textSize = 11.5f; gravity = Gravity.CENTER; setTextColor(config.hintText)
                            setPadding(dp(12), dp(24), dp(12), dp(24))
                        })
                    } else {
                        pageItems.forEach { gf ->
                            val frame = FrameLayout(this).apply {
                                layoutParams = GridLayout.LayoutParams().apply {
                                    width = 0; columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                                    height = dp(64); setMargins(dp(3), dp(3), dp(3), dp(3))
                                }
                                background = roundedBg(Color.parseColor(gf.bgHex), 10)
                            }
                            val animDrawable: AnimationDrawable = GifMediaEngine.buildAnimationDrawable(this, gf)
                            val iv = ImageView(this).apply {
                                setImageDrawable(animDrawable)
                                scaleType = ImageView.ScaleType.CENTER_CROP
                                layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                            }
                            iv.post { animDrawable.start() }
                            val badge = TextView(this).apply {
                                text = "GIF"; textSize = 8f; setTextColor(Color.WHITE)
                                background = roundedBg(Color.argb(165, 0, 0, 0), 4)
                                setPadding(dp(4), dp(1), dp(4), dp(1))
                                layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                                    gravity = Gravity.TOP or Gravity.START; setMargins(dp(3), dp(3), 0, 0)
                                }
                            }
                            frame.addView(iv); frame.addView(badge)
                            frame.setOnClickListener {
                                vibrateAndClick()
                                val uri = GifMediaEngine.getOrCreateGifUri(this@TypeCraftIME, gf)
                                sendMediaToApp(uri, "image/gif", gf.label, gf.payload)
                            }
                            frame.setOnLongClickListener {
                                shareMediaIntent(GifMediaEngine.getOrCreateGifUri(this@TypeCraftIME, gf), "image/gif")
                                true
                            }
                            grid.addView(frame)
                        }
                        scroll.addView(grid)
                    }
                    pageWrap.addView(scroll)

                    // Compact pagination bar keeps memory ultra-low on 2 GB RAM phones
                    val nav = LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                        setPadding(dp(8), dp(2), dp(8), dp(4))
                    }
                    if (totalPages > 1) {
                        nav.addView(TextView(this).apply {
                            text = "◀ Prev"; textSize = 11f; setTextColor(config.keyText)
                            background = roundedBg(config.keyBg, 6); setPadding(dp(10), dp(3), dp(10), dp(3))
                            setOnClickListener { gifPage = if (gifPage > 0) gifPage - 1 else totalPages - 1; renderGifGrid() }
                        })
                    }
                    nav.addView(TextView(this).apply {
                        text = "${filtered.size} GIFs · Page ${gifPage + 1}/$totalPages (Hold=Share)"
                        textSize = 10f; gravity = Gravity.CENTER; setTextColor(config.hintText)
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    })
                    if (totalPages > 1) {
                        nav.addView(TextView(this).apply {
                            text = "Next ▶"; textSize = 11f; setTextColor(config.accentText)
                            background = roundedBg(config.accentBg, 6); setPadding(dp(10), dp(3), dp(10), dp(3))
                            setOnClickListener { gifPage = (gifPage + 1) % totalPages; renderGifGrid() }
                        })
                    }
                    pageWrap.addView(nav)
                }

                EmojiData.GIF_CATEGORIES.forEach { (cid, cname) ->
                    catRow.addView(TextView(this).apply {
                        text = cname; textSize = 11f; gravity = Gravity.CENTER
                        setTextColor(if (activeGifCategory == cid) config.accentText else config.keyText)
                        background = roundedBg(if (activeGifCategory == cid) config.accentBg else config.keyBg, 8)
                        setPadding(dp(9), dp(3), dp(9), dp(3))
                        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(24)).apply { rightMargin = dp(4) }
                        setOnClickListener {
                            activeGifCategory = cid
                            gifPage = 0
                            renderDrawer()
                        }
                    })
                }
                catScroll.addView(catRow)
                drawerContainer.addView(catScroll)
                drawerContainer.addView(pageWrap)
                renderGifGrid()

                searchBox.addTextChangedListener(object : TextWatcher {
                    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                        gifQuery = s?.toString() ?: ""
                        gifPage = 0
                        renderGifGrid()
                    }
                    override fun afterTextChanged(s: Editable?) {}
                })
            }
            else -> {}
        }
    }

    private fun buildKitchenDrawer() {
        val wrap = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(10), dp(8), dp(10), dp(8)) }
        wrap.addView(TextView(this).apply {
            text = EmojiData.combine(kitchenBase, kitchenMixer)
            textSize = 26f; gravity = Gravity.CENTER; setTextColor(config.keyText)
            background = roundedBg(config.keyBg, 12); setPadding(dp(10), dp(14), dp(10), dp(14))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })
        fun rowLabel(t: String) = TextView(this).apply { text = t; textSize = 10f; setTextColor(config.hintText); setPadding(dp(2), dp(8), dp(2), dp(3)) }
        wrap.addView(rowLabel("BASE EMOJI"))
        val baseScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
        val baseRow = LinearLayout(this)
        EmojiData.KITCHEN_BASES.forEach { e ->
            baseRow.addView(TextView(this).apply {
                text = e; textSize = 22f; setPadding(dp(8), dp(4), dp(8), dp(4))
                background = roundedBg(if (e == kitchenBase) config.accentBg else config.keyBg, 8)
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { rightMargin = dp(4) }
                setOnClickListener { kitchenBase = e; renderDrawer() }
            })
        }
        baseScroll.addView(baseRow); wrap.addView(baseScroll)

        wrap.addView(rowLabel("MIX WITH"))
        val mixScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
        val mixRow = LinearLayout(this)
        EmojiData.KITCHEN_MIXERS.forEach { e ->
            mixRow.addView(TextView(this).apply {
                text = e; textSize = 22f; setPadding(dp(8), dp(4), dp(8), dp(4))
                background = roundedBg(if (e == kitchenMixer) config.accentBg else config.keyBg, 8)
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { rightMargin = dp(4) }
                setOnClickListener { kitchenMixer = e; renderDrawer() }
            })
        }
        mixScroll.addView(mixRow); wrap.addView(mixScroll)

        wrap.addView(Button(this).apply {
            text = "Insert Combo"; isAllCaps = false; setTextColor(config.accentText)
            background = roundedBg(config.accentBg, 10)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(42)).apply { topMargin = dp(10) }
            setOnClickListener {
                vibrateAndClick()
                currentInputConnection?.commitText(EmojiData.combine(kitchenBase, kitchenMixer) + " ", 1)
            }
        })
        drawerContainer.addView(wrap)
    }

    private fun loadClips(): MutableList<ClipEntry> {
        val raw = getSharedPreferences(ThemeConfig.PREFS_NAME, Context.MODE_PRIVATE).getString(clipPrefsKey, null) ?: return mutableListOf()
        return try {
            val arr = JSONArray(raw)
            val list = mutableListOf<ClipEntry>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                list.add(ClipEntry(o.optString("text", ""), o.optBoolean("pinned", false)))
            }
            list.filter { it.text.isNotBlank() }.toMutableList()
        } catch (_: Exception) { mutableListOf() }
    }

    private fun saveClips(list: List<ClipEntry>) {
        val sorted = (list.filter { it.pinned } + list.filter { !it.pinned }).take(25)
        val arr = JSONArray()
        sorted.forEach { arr.put(JSONObject().apply { put("text", it.text); put("pinned", it.pinned) }) }
        getSharedPreferences(ThemeConfig.PREFS_NAME, Context.MODE_PRIVATE).edit().putString(clipPrefsKey, arr.toString()).apply()
    }

    private fun captureSystemClipboard() {
        try {
            val cm = getSystemService(CLIPBOARD_SERVICE) as? ClipboardManager ?: return
            val txt = cm.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString()?.trim() ?: return
            if (txt.isEmpty()) return
            val clips = loadClips()
            if (clips.none { it.text == txt }) { clips.add(0, ClipEntry(txt, false)); saveClips(clips) }
        } catch (_: Exception) {}
    }

    private fun buildClipboardDrawer() {
        captureSystemClipboard()
        val wrap = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(8), dp(6), dp(8), dp(8)) }
        val addRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val input = EditText(this).apply {
            hint = "Add quick snippet..."; textSize = 12f
            setTextColor(config.keyText); setHintTextColor(config.hintText)
            background = roundedBg(config.keyBg, 8); setPadding(dp(10), dp(4), dp(10), dp(4))
            layoutParams = LinearLayout.LayoutParams(0, dp(36), 1f).apply { rightMargin = dp(6) }
        }
        val addBtn = Button(this).apply {
            text = "Save"; isAllCaps = false; setTextColor(config.accentText)
            background = roundedBg(config.accentBg, 8)
            layoutParams = LinearLayout.LayoutParams(dp(72), dp(36))
            setOnClickListener {
                val txt = input.text.toString().trim()
                if (txt.isNotEmpty()) { val clips = loadClips(); clips.add(0, ClipEntry(txt, false)); saveClips(clips); renderDrawer() }
            }
        }
        addRow.addView(input); addRow.addView(addBtn); wrap.addView(addRow)

        val scroll = ScrollView(this).apply { layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f).apply { topMargin = dp(6) } }
        val listCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val clips = loadClips()
        if (clips.isEmpty()) {
            listCol.addView(TextView(this).apply {
                text = "Copy any text or add a snippet above."; textSize = 12f; setTextColor(config.hintText)
                setPadding(dp(8), dp(20), dp(8), dp(20)); gravity = Gravity.CENTER
            })
        } else {
            clips.forEach { clip ->
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    background = roundedBg(config.keyBg, 8); setPadding(dp(10), dp(8), dp(6), dp(8))
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(5) }
                }
                row.addView(TextView(this).apply {
                    text = (if (clip.pinned) "📌 " else "") + clip.text; maxLines = 2; textSize = 12.5f; setTextColor(config.keyText)
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    setOnClickListener { vibrateAndClick(); currentInputConnection?.commitText(clip.text, 1) }
                })
                row.addView(TextView(this).apply {
                    text = if (clip.pinned) "★" else "☆"; textSize = 16f; setTextColor(config.accentBg)
                    setPadding(dp(8), dp(2), dp(8), dp(2))
                    setOnClickListener { saveClips(loadClips().map { if (it.text == clip.text) it.copy(pinned = !it.pinned) else it }); renderDrawer() }
                })
                row.addView(TextView(this).apply {
                    text = "✕"; textSize = 14f; setTextColor(config.hintText); setPadding(dp(8), dp(2), dp(8), dp(2))
                    setOnClickListener { saveClips(loadClips().filterNot { it.text == clip.text }); renderDrawer() }
                })
                listCol.addView(row)
            }
        }
        scroll.addView(listCol); wrap.addView(scroll); drawerContainer.addView(wrap)
    }

    private fun buildEditDrawer() {
        val grid = GridLayout(this).apply { columnCount = 4; setPadding(dp(8), dp(12), dp(8), dp(10)) }
        listOf<Pair<String, () -> Unit>>(
            "↖ Start" to { sendDownUpKeyEvents(KeyEvent.KEYCODE_MOVE_HOME) },
            "↑ Up" to { sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_UP) },
            "End ↗" to { sendDownUpKeyEvents(KeyEvent.KEYCODE_MOVE_END) },
            "⌫ Word" to { handleDelete(true) },
            "← Left" to { sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_LEFT) },
            "↓ Down" to { sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_DOWN) },
            "→ Right" to { sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_RIGHT) },
            "Select All" to { currentInputConnection?.performContextMenuAction(android.R.id.selectAll) },
            "Copy" to { currentInputConnection?.performContextMenuAction(android.R.id.copy) },
            "Cut" to { currentInputConnection?.performContextMenuAction(android.R.id.cut) },
            "Paste" to { currentInputConnection?.performContextMenuAction(android.R.id.paste) },
            "Undo" to {
                val ic = currentInputConnection
                val prev = undoStack.removeLastOrNull()
                if (ic != null && prev != null) {
                    val now = ic.getTextBeforeCursor(500, 0)?.toString() ?: ""
                    ic.deleteSurroundingText(now.length, 0)
                    ic.commitText(prev, 1)
                }
            }
        ).forEach { (label, fn) -> grid.addView(makeTile(label) { fn() }) }
        drawerContainer.addView(grid)
    }

    private fun buildAiDrawer() {
        val scroll = ScrollView(this)
        val wrap = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(8), dp(6), dp(8), dp(10)) }
        val input = EditText(this).apply {
            hint = "Optional text (or uses text in your box)..."; textSize = 12f
            setTextColor(config.keyText); setHintTextColor(config.hintText)
            background = roundedBg(config.keyBg, 8); setPadding(dp(10), dp(6), dp(10), dp(6))
        }
        wrap.addView(input)
        val resultBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dp(8), 0, 0) }
        fun showResults(items: List<String>, replaceMode: Boolean) {
            resultBox.removeAllViews()
            items.forEach { item ->
                val card = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    background = roundedBg(config.keyBg, 8); setPadding(dp(10), dp(8), dp(8), dp(8))
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(5) }
                }
                card.addView(TextView(this).apply {
                    text = item; textSize = 12.5f; setTextColor(config.keyText)
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                })
                card.addView(Button(this).apply {
                    text = if (replaceMode) "Replace" else "Insert"; isAllCaps = false; textSize = 11f
                    setTextColor(config.accentText); background = roundedBg(config.accentBg, 8)
                    layoutParams = LinearLayout.LayoutParams(dp(74), dp(32))
                    setOnClickListener {
                        vibrateAndClick()
                        val ic = currentInputConnection ?: return@setOnClickListener
                        if (replaceMode && input.text.isNullOrBlank()) {
                            val before = ic.getTextBeforeCursor(200, 0)?.toString() ?: ""
                            if (before.isNotEmpty()) { undoStack.addLast(before); ic.deleteSurroundingText(before.length, 0) }
                        }
                        ic.commitText("$item ", 1)
                    }
                })
                resultBox.addView(card)
            }
        }
        val chipGrid = GridLayout(this).apply { columnCount = 3; setPadding(0, dp(6), 0, 0) }
        fun src(): String {
            val typed = input.text.toString().trim()
            if (typed.isNotEmpty()) return typed
            return currentInputConnection?.getTextBeforeCursor(200, 0)?.toString()?.trim() ?: ""
        }
        chipGrid.addView(makeToggleChip("💬 Reply", true) { showResults(OfflineAiEngine.smartReplies(src(), activeLanguage), false) })
        chipGrid.addView(makeToggleChip("✨ Polish", false) { showResults(listOf(OfflineAiEngine.polish(src())), true) })
        chipGrid.addView(makeToggleChip("✂️ Shorten", false) { showResults(listOf(OfflineAiEngine.shorten(src())), true) })
        chipGrid.addView(makeToggleChip("😊 Casual", false) { showResults(listOf(OfflineAiEngine.casual(src())), true) })
        chipGrid.addView(makeToggleChip("👔 Formal", false) { showResults(listOf(OfflineAiEngine.formalize(src())), true) })
        chipGrid.addView(makeToggleChip("📝 Expand", false) { showResults(listOf(OfflineAiEngine.expand(src())), true) })
        wrap.addView(chipGrid); wrap.addView(resultBox)
        showResults(OfflineAiEngine.smartReplies(src(), activeLanguage), false)
        scroll.addView(wrap); drawerContainer.addView(scroll)
    }

    private fun handleCommit(text: String) {
        vibrateAndClick()
        val ic = currentInputConnection ?: return
        if (isPasswordOrCodeField) {
            lastSpaceMs = 0L
            // Always send plain ASCII text on PIN / Number / OTP / Password / Email / URL fields
            val ok = ic.commitText(text, 1)
            if (!ok && text.length == 1 && text[0] in '0'..'9') {
                sendDownUpKeyEvents(KeyEvent.KEYCODE_0 + (text[0] - '0'))
            }
            return
        }
        if (text == " ") {
            val now = System.currentTimeMillis()
            if (config.doubleSpacePeriod && currentWord.isEmpty() && now - lastSpaceMs < 360L) {
                ic.deleteSurroundingText(1, 0)
                ic.commitText(". ", 1)
                lastSpaceMs = 0L
                return
            }
            lastSpaceMs = now
            val wordRaw = currentWord.toString()
            val expanded = dictionary.expandShortcut(wordRaw)
            if (expanded != null) {
                ic.deleteSurroundingText(wordRaw.length, 0)
                ic.commitText(UnicodeStyler.transform(expanded, config.outputTextStyle) + " ", 1)
            } else {
                ic.commitText(" ", 1)
            }
            currentWord.clear()
            lastCandidates = dictionary.predictNext(wordRaw, activeLanguage)
            renderSuggestions(lastCandidates)
            return
        }
        lastSpaceMs = 0L
        ic.commitText(text, 1)
        if (text.length == 1 && text[0].isLetterOrDigit()) currentWord.append(text) else currentWord.clear()
        refreshSuggestions()
    }

    private fun handleDelete(deleteWord: Boolean) {
        vibrateAndClick(isDelete = true)
        val ic = currentInputConnection ?: return
        if (deleteWord) {
            val before = ic.getTextBeforeCursor(40, 0)?.toString() ?: ""
            val trimmed = before.trimEnd()
            val lastSpace = trimmed.lastIndexOf(' ')
            val count = before.length - (if (lastSpace >= 0) lastSpace + 1 else 0)
            ic.deleteSurroundingText(count.coerceAtLeast(1), 0)
            currentWord.clear()
        } else {
            ic.deleteSurroundingText(1, 0)
            if (currentWord.isNotEmpty()) currentWord.deleteCharAt(currentWord.length - 1)
        }
        refreshSuggestions()
    }

    private fun refreshSuggestions() {
        lastCandidates = dictionary.predict(currentWord.toString(), activeLanguage, 12)
        renderSuggestions(lastCandidates)
    }

    private fun startVoiceTyping() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) return
        speechRecognizer?.destroy()
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onError(error: Int) {}
                override fun onResults(results: Bundle?) {
                    val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                    if (!spoken.isNullOrBlank()) currentInputConnection?.commitText("$spoken ", 1)
                }
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
        }
        speechRecognizer?.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, dictionary.getSpeechLocale(activeLanguage))
        })
    }

    private fun vibrateAndClick(isReturn: Boolean = false, isDelete: Boolean = false) {
        if (config.soundEnabled && config.soundVolumePercent > 0) {
            try {
                val am = getSystemService(AUDIO_SERVICE) as? AudioManager
                val vol = (config.soundVolumePercent / 100f).coerceIn(0.05f, 1f)
                val fx = when {
                    isDelete && config.soundProfile == "thud" -> AudioManager.FX_KEYPRESS_DELETE
                    isReturn && config.soundProfile == "tick" -> AudioManager.FX_KEYPRESS_RETURN
                    config.soundProfile == "soft" -> AudioManager.FX_KEYPRESS_SPACEBAR
                    config.soundProfile == "tick" -> AudioManager.FX_KEYPRESS_STANDARD
                    else -> AudioManager.FX_KEY_CLICK
                }
                am?.playSoundEffect(fx, vol)
            } catch (_: Exception) {}
        }
        if (config.hapticDurationMs <= 0L) return
        val v = getSystemService(VIBRATOR_SERVICE) as? Vibrator ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            v.vibrate(VibrationEffect.createOneShot(config.hapticDurationMs, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            @Suppress("DEPRECATION")
            v.vibrate(config.hapticDurationMs)
        }
    }

    override fun onDestroy() {
        speechRecognizer?.destroy()
        super.onDestroy()
    }
}
