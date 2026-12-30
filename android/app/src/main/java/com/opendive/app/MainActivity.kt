package com.opendive.app

import android.Manifest
import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.provider.Settings as AndroidSettings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.util.Locale

/**
 * Earth Alexa v2.1 — Next-gen 3-Tab Dark Glass UI (Home | Commands | Setup).
 * Powered by Vosk Grammar Mode for fast (~250ms) "Hey Rockey" wake detection,
 * Hybrid Android STT (te-IN / en-IN), instant DirectIntents (Torch, Briefing,
 * Volume, Alarm, YouTube, Maps, Contacts Call, WhatsApp), and optional AI key.
 */
class MainActivity : Activity() {

    private lateinit var settings: Settings
    private lateinit var providerListContainer: LinearLayout
    private lateinit var goalInput: EditText
    private lateinit var urlInput: EditText
    private lateinit var modelInput: EditText
    private lateinit var keyInput: EditText
    private lateinit var useModelCheck: CheckBox
    private lateinit var attachCheck: CheckBox
    private lateinit var midCheck: CheckBox
    private lateinit var keepListenCheck: CheckBox
    private lateinit var wakeWordCheck: CheckBox
    private lateinit var ttsCheck: CheckBox
    private lateinit var teluguVoiceCheck: CheckBox
    private lateinit var hybridVoiceCheck: CheckBox
    private lateinit var autoStartCheck: CheckBox
    private lateinit var showPointerCheck: CheckBox

    private lateinit var homeTab: ScrollView
    private lateinit var cmdsTab: ScrollView
    private lateinit var setupTab: ScrollView
    private lateinit var navHome: TextView
    private lateinit var navCmds: TextView
    private lateinit var navSetup: TextView

    private lateinit var orbHalo: View
    private lateinit var orbButton: TextView
    private lateinit var orbCaption: TextView
    private lateinit var lastHeardView: TextView
    private lateinit var jarvisBtn: TextView
    private lateinit var modeBadge: TextView
    private lateinit var headerDot: View
    private lateinit var accCardBtn: TextView
    private lateinit var ovlCardBtn: TextView
    private lateinit var micCardBtn: TextView
    private lateinit var contactsCardBtn: TextView
    private lateinit var callCardBtn: TextView
    private lateinit var smsCardBtn: TextView
    private lateinit var apiStatusView: TextView
    private lateinit var providerHintView: TextView
    private lateinit var logView: TextView
    private lateinit var goButton: TextView
    private lateinit var stopButton: TextView

    private var pulseAnim: ObjectAnimator? = null
    private var isListening = false
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var partialDebounce: Runnable? = null
    private val uiHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private val providerButtons = mutableListOf<Pair<Button, ProviderPreset>>()
    private var saveCustomBtn: View? = null

    private val liveHeardTicker = object : Runnable {
        override fun run() {
            val h = JarvisWakeService.lastHeard
            if (::lastHeardView.isInitialized) {
                lastHeardView.text = if (h.isNotBlank()) "Last heard: \"$h\"" else "Last heard: (waiting for speech…)"
            }
            if (::jarvisBtn.isInitialized) updateJarvisButton()
            uiHandler.postDelayed(this, 600L)
        }
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun roundedBg(
        fill: Int,
        radiusDp: Int = 18,
        strokeColor: Int? = null,
        strokeDp: Int = 1
    ): GradientDrawable = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = dp(radiusDp).toFloat()
        setColor(fill)
        if (strokeColor != null) setStroke(dp(strokeDp), strokeColor)
    }

    private fun orbGradient(active: Boolean): GradientDrawable = GradientDrawable(
        GradientDrawable.Orientation.TL_BR,
        if (active) intArrayOf(Color.parseColor("#00E676"), Color.parseColor("#00D4FF"))
        else intArrayOf(Color.parseColor("#00D4FF"), Color.parseColor("#7C5CFF"))
    ).apply { shape = GradientDrawable.OVAL }

    private fun card(marginTopDp: Int = 12): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = roundedBg(COL_CARD, 20, COL_BORDER, 1)
        setPadding(dp(16), dp(14), dp(16), dp(14))
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(marginTopDp) }
    }

    private fun pill(text: String, bg: Int, fg: Int, stroke: Int? = null, onClick: () -> Unit): TextView =
        TextView(this).apply {
            this.text = text
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(fg)
            gravity = Gravity.CENTER
            background = roundedBg(bg, 999, stroke, 1)
            setPadding(dp(12), dp(9), dp(12), dp(9))
            setOnClickListener { onClick() }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        settings = Settings(this)
        tts = TextToSpeech(this) { status ->
            ttsReady = status == TextToSpeech.SUCCESS
            if (ttsReady) {
                val res = tts?.setLanguage(Locale("en", "IN"))
                if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                    tts?.language = Locale.getDefault()
                }
            }
        }

        AgentBus.commandListener = { goalText, queue ->
            goalInput.setText(goalText)
            runAgent(fromQueue = queue)
        }

        val shell = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(COL_BG)
        }

        // ---- Persistent Top Header ----
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(10))
            setBackgroundColor(Color.parseColor("#0D1322"))
        }
        val logoView = ImageView(this).apply {
            setImageResource(R.drawable.earth_alexa_logo)
            scaleType = ImageView.ScaleType.CENTER_CROP
            background = roundedBg(COL_CARD, 12, COL_CYAN, 1)
            clipToOutline = true
            layoutParams = LinearLayout.LayoutParams(dp(42), dp(42)).apply { rightMargin = dp(12) }
        }
        header.addView(logoView)
        val titleStack = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        titleStack.addView(TextView(this).apply {
            text = "Earth Alexa"
            textSize = 21f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(COL_TEXT)
        })
        modeBadge = TextView(this).apply {
            text = "v2.1  •  FAST WAKE: \"HEY ROCKEY\""
            textSize = 11f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(COL_CYAN)
        }
        titleStack.addView(modeBadge)
        header.addView(titleStack)

        headerDot = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(COL_WARN)
            }
            layoutParams = LinearLayout.LayoutParams(dp(12), dp(12)).apply { rightMargin = dp(6) }
        }
        header.addView(headerDot)
        shell.addView(header)

        // ---- Tab Content Area ----
        val contentFrame = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        homeTab = buildHomeTab()
        cmdsTab = buildCommandsTab()
        setupTab = buildSetupTab()
        contentFrame.addView(homeTab)
        contentFrame.addView(cmdsTab)
        contentFrame.addView(setupTab)
        shell.addView(contentFrame)

        // ---- Sleek Bottom Navigation Bar ----
        val bottomBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Color.parseColor("#0D1322"))
            setPadding(dp(10), dp(8), dp(10), dp(12))
        }
        navHome = makeNavItem("🏠\nHome") { switchTab(0) }
        navCmds = makeNavItem("✨\nCommands") { switchTab(1) }
        navSetup = makeNavItem("⚙\nSetup") { switchTab(2) }
        bottomBar.addView(navHome, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        bottomBar.addView(navCmds, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        bottomBar.addView(navSetup, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        shell.addView(bottomBar)

        setContentView(shell)
        switchTab(0)
        AgentBus.logListener = { line -> runOnUiThread { appendLog(line) } }
    }

    private fun makeNavItem(label: String, onClick: () -> Unit): TextView = TextView(this).apply {
        text = label
        textSize = 11f
        typeface = Typeface.DEFAULT_BOLD
        gravity = Gravity.CENTER
        setPadding(dp(8), dp(6), dp(8), dp(6))
        setOnClickListener { onClick() }
    }

    private fun switchTab(idx: Int) {
        homeTab.visibility = if (idx == 0) View.VISIBLE else View.GONE
        cmdsTab.visibility = if (idx == 1) View.VISIBLE else View.GONE
        setupTab.visibility = if (idx == 2) View.VISIBLE else View.GONE
        val items = listOf(navHome, navCmds, navSetup)
        items.forEachIndexed { i, tv ->
            val active = i == idx
            tv.setTextColor(if (active) COL_CYAN else COL_MUTED)
            tv.background = if (active) roundedBg(Color.parseColor("#16233A"), 14, COL_CYAN, 1) else null
        }
    }

    // =========================================================================
    // TAB 1: HOME (Jarvis Hub)
    // =========================================================================
    private fun buildHomeTab(): ScrollView {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(20))
        }

        // Fast Wake Hero Card
        val hero = card(marginTopDp = 0)
        jarvisBtn = pill("⚡ Start \"Hey Rockey\" Background", COL_CARD, COL_CYAN, COL_CYAN) {
            toggleJarvis()
        }.apply {
            textSize = 14f
            setPadding(dp(14), dp(12), dp(14), dp(12))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        hero.addView(jarvisBtn)
        lastHeardView = TextView(this).apply {
            text = "Last heard: (waiting for speech…)"
            textSize = 12f
            setTextColor(COL_MUTED)
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, 0)
        }
        hero.addView(lastHeardView)
        root.addView(hero)

        // Glowing Skydive Mic Orb
        val orbWrap = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(166)).apply { topMargin = dp(10) }
        }
        orbHalo = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#2600D4FF"))
            }
            layoutParams = FrameLayout.LayoutParams(dp(146), dp(146), Gravity.CENTER)
        }
        orbButton = TextView(this).apply {
            text = "🎤"
            textSize = 42f
            gravity = Gravity.CENTER
            background = orbGradient(false)
            elevation = dp(10).toFloat()
            layoutParams = FrameLayout.LayoutParams(dp(114), dp(114), Gravity.CENTER)
            setOnClickListener { onOrbTapped() }
        }
        orbWrap.addView(orbHalo)
        orbWrap.addView(orbButton)
        root.addView(orbWrap)

        orbCaption = TextView(this).apply {
            text = "Tap the orb or say \"Hey Rockey\"!"
            textSize = 14f
            gravity = Gravity.CENTER
            setTextColor(COL_TEXT)
            setPadding(dp(8), 0, dp(8), dp(12))
        }
        root.addView(orbCaption)

        // Command Input Pill
        val inputRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = roundedBg(COL_CARD, 24, COL_BORDER, 1)
            setPadding(dp(14), dp(6), dp(8), dp(6))
        }
        goalInput = EditText(this).apply {
            hint = "Ask Earth Alexa… (English / Telugu)"
            setTextColor(COL_TEXT)
            setHintTextColor(Color.parseColor("#6E7C99"))
            background = null
            textSize = 14f
            setSingleLine(true)
            layoutParams = LinearLayout.LayoutParams(0, dp(42), 1f)
        }
        goButton = pill("▶ Go", COL_CYAN, Color.parseColor("#06101C")) { runAgent() }.apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(38)).apply { leftMargin = dp(6) }
        }
        stopButton = pill("■", COL_DANGER, Color.WHITE) {
            AgentBus.pendingGoal = null; AgentBus.clearQueuedGoals()
            AgentBus.cancelRequested = true; AgentBus.paused = false
            setOrbActive(false)
            recognizer?.destroy(); recognizer = null
            orbCaption.text = "Stopped."
        }.apply {
            layoutParams = LinearLayout.LayoutParams(dp(42), dp(38)).apply { leftMargin = dp(6) }
        }
        inputRow.addView(goalInput)
        inputRow.addView(goButton)
        inputRow.addView(stopButton)
        root.addView(inputRow)

        // 2x2 Quick Action Tiles
        root.addView(tileRow("🔦 Torch ON" to "torch on", "🔦 Torch OFF" to "torch off"))
        root.addView(tileRow("📊 Briefing" to "briefing", "⏰ Open Clock" to "open Clock"))
        root.addView(tileRow("🔋 Battery" to "battery entha", "👋 Namaskaram" to "namaskaram"))

        return ScrollView(this).apply { addView(root) }
    }

    private fun tileRow(left: Pair<String, String>, right: Pair<String, String>): LinearLayout =
        LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                .apply { topMargin = dp(10) }
            addView(actionTile(left.first, left.second), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = dp(6) })
            addView(actionTile(right.first, right.second), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { leftMargin = dp(6) })
        }

    private fun actionTile(label: String, cmd: String): TextView = TextView(this).apply {
        text = label
        textSize = 13f
        typeface = Typeface.DEFAULT_BOLD
        setTextColor(COL_TEXT)
        gravity = Gravity.CENTER
        background = roundedBg(COL_CARD, 16, COL_BORDER, 1)
        setPadding(dp(12), dp(14), dp(12), dp(14))
        setOnClickListener {
            goalInput.setText(cmd)
            switchTab(0)
            runAgent()
        }
    }

    // =========================================================================
    // TAB 2: COMMANDS (Easy Feature Explorer — Tap any command to run!)
    // =========================================================================
    private fun buildCommandsTab(): ScrollView {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(20))
        }
        root.addView(commandSection("📞 Calling & WhatsApp", listOf(
            "Call Amma" to "Amma ki call chey",
            "Call Ravi" to "call Ravi",
            "WhatsApp Ravi: Hi" to "Ravi ki hi ani whatsapp pampu",
            "WhatsApp Number" to "send hello to 9876543210 on whatsapp",
            "Auto SMS Amma" to "Amma ki reached home ani sms pampu",
            "🔎 Research Abdul Kalam" to "who is Abdul Kalam",
            "🔎 Research AI" to "research artificial intelligence"
        )))
        root.addView(commandSection("⚡ Instant Phone Controls (No API Key)", listOf(
            "🔦 Torch ON (50ms hardware)" to "torch on",
            "🔦 Torch OFF" to "torch off",
            "📊 Phone Briefing (Time+Date+Battery)" to "briefing",
            "🔊 Volume Up" to "volume penchu",
            "🔉 Volume Down" to "volume tagginchu",
            "🔇 Mute" to "mute chey",
            "🕐 Current Time" to "time enti",
            "🔋 Battery Level" to "battery entha"
        )))
        root.addView(commandSection("▶ Apps, YouTube & Alarm", listOf(
            "▶ Play Telugu Songs on YouTube" to "youtube lo telugu songs play chey",
            "🗺 Maps: Hyderabad Airport" to "maps lo hyderabad airport vethuku",
            "⏰ Set Alarm 6:30 AM" to "6:30 am ki alarm pettu",
            "📸 Take a Selfie" to "selfie teeyu",
            "⚙ Open Settings" to "open Settings"
        )))
        root.addView(commandSection("🇮🇳 Telugu & Tanglish Voice", listOf(
            "క్లాక్ ఓపెన్ చెయ్" to "క్లాక్ ఓపెన్ చెయ్",
            "వెనక్కి వెళ్ళు (Go Back)" to "వెనక్కి వెళ్ళు",
            "హోమ్ కి వెళ్ళు (Go Home)" to "హోమ్ కి వెళ్ళు",
            "కిందకి స్క్రోల్ చెయ్ (Scroll Down)" to "కిందకి స్క్రోల్ చెయ్",
            "నమస్కారం (Instant Voice Reply)" to "namaskaram"
        )))
        return ScrollView(this).apply { addView(root) }
    }

    private fun commandSection(title: String, items: List<Pair<String, String>>): LinearLayout {
        val c = card()
        c.addView(TextView(this).apply {
            text = title
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(COL_CYAN)
            setPadding(0, 0, 0, dp(8))
        })
        for ((label, cmd) in items) {
            c.addView(TextView(this).apply {
                text = "$label   →"
                textSize = 13f
                setTextColor(COL_TEXT)
                background = roundedBg(COL_BG, 12, COL_BORDER, 1)
                setPadding(dp(12), dp(10), dp(12), dp(10))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                    .apply { topMargin = dp(6) }
                setOnClickListener {
                    goalInput.setText(cmd)
                    switchTab(0)
                    runAgent()
                }
            })
        }
        return c
    }

    // =========================================================================
    // TAB 3: SETUP (Permissions, Voice Toggles, AI Key & Activity Log)
    // =========================================================================
    private fun buildSetupTab(): ScrollView {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(24))
        }

        // Permissions Card
        val permCard = card(marginTopDp = 0)
        permCard.addView(sectionTitle("1 · Permissions (Tap to Enable)"))
        accCardBtn = permRow("Accessibility Control") { startActivity(Intent(AndroidSettings.ACTION_ACCESSIBILITY_SETTINGS)) }
        ovlCardBtn = permRow("Mini Popup Overlay (No Cursor)") {
            if (!OverlayService.canDraw(this)) {
                startActivity(Intent(AndroidSettings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            } else {
                startService(Intent(this, OverlayService::class.java))
                appendLog("Mini popup started.")
            }
        }
        micCardBtn = permRow("Microphone (Wake Word + Voice)") { ensureMicPermission() }
        contactsCardBtn = permRow("Contacts (Call & WhatsApp Names)") { ensureContactsPermission() }
        callCardBtn = permRow("Direct Phone Call (Dial Immediately)") { ensureCallPermission() }
        smsCardBtn = permRow("Send SMS (Automatic Voice Messages)") { ensureSmsPermission() }
        permCard.addView(accCardBtn)
        permCard.addView(ovlCardBtn)
        permCard.addView(micCardBtn)
        permCard.addView(contactsCardBtn)
        permCard.addView(callCardBtn)
        permCard.addView(smsCardBtn)
        permCard.addView(TextView(this).apply {
            text = "Tip: Phone Settings → Apps → Earth Alexa → Battery → Unrestricted"
            textSize = 11f
            setTextColor(COL_WARN)
            setPadding(0, dp(8), 0, 0)
        })
        root.addView(permCard)

        // Voice Settings Card
        val voiceCard = card()
        voiceCard.addView(sectionTitle("2 · Voice & Wake Word (Auto-Saved)"))
        wakeWordCheck = styledCheck("Require wake word \"Hey Rockey\" / \"రాకీ\"", settings.wakeWordEnabled)
        hybridVoiceCheck = styledCheck("Hybrid fast voice (Vosk wake → Google STT)", settings.hybridVoice)
        ttsCheck = styledCheck("Speak replies aloud (auto Telugu te-IN)", settings.ttsEnabled)
        teluguVoiceCheck = styledCheck("Telugu voice input (te-IN)", settings.teluguVoice)
        keepListenCheck = styledCheck("Keep listening hands-free", settings.keepListening)
        autoStartCheck = styledCheck("Auto-start Jarvis after phone reboot", settings.autoStartOnBoot)
        showPointerCheck = styledCheck("Show Skydive arrow pointer cursor (auto-hides)", settings.showPointer)
        wakeWordCheck.setOnCheckedChangeListener { _, v -> settings.wakeWordEnabled = v }
        hybridVoiceCheck.setOnCheckedChangeListener { _, v -> settings.hybridVoice = v }
        ttsCheck.setOnCheckedChangeListener { _, v -> settings.ttsEnabled = v }
        teluguVoiceCheck.setOnCheckedChangeListener { _, v -> settings.teluguVoice = v }
        keepListenCheck.setOnCheckedChangeListener { _, v -> settings.keepListening = v }
        autoStartCheck.setOnCheckedChangeListener { _, v -> settings.autoStartOnBoot = v }
        showPointerCheck.setOnCheckedChangeListener { _, v -> settings.showPointer = v }
        voiceCard.addView(wakeWordCheck)
        voiceCard.addView(hybridVoiceCheck)
        voiceCard.addView(ttsCheck)
        voiceCard.addView(teluguVoiceCheck)
        voiceCard.addView(keepListenCheck)
        voiceCard.addView(autoStartCheck)
        voiceCard.addView(showPointerCheck)
        root.addView(voiceCard)

        // AI Brain Card
        val aiCard = card()
        aiCard.addView(sectionTitle("3 · Optional AI Brain (Free Gemini Key)"))
        useModelCheck = styledCheck("Enable AI model planner (OFF = offline fast)", settings.useModel)
        attachCheck = styledCheck("Attach screenshot (vision models only)", settings.attachScreenshot)
        midCheck = styledCheck("Auto-run when speech pauses", settings.startOnPartial)
        useModelCheck.setOnCheckedChangeListener { _, v -> settings.useModel = v; refreshStatus() }
        attachCheck.setOnCheckedChangeListener { _, v -> settings.attachScreenshot = v }
        midCheck.setOnCheckedChangeListener { _, v -> settings.startOnPartial = v }
        aiCard.addView(useModelCheck)
        aiCard.addView(attachCheck)
        aiCard.addView(midCheck)
        urlInput = styledField(aiCard, "Base URL", settings.baseUrl)
        modelInput = styledField(aiCard, "Model name", settings.model)

        aiCard.addView(TextView(this).apply {
            text = "API Key (Gemini / OpenRouter / Groq / Arena)"
            textSize = 12f
            setTextColor(COL_MUTED)
            setPadding(0, dp(8), 0, dp(2))
        })
        val keyRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        keyInput = EditText(this).apply {
            setText(settings.apiKey)
            setSingleLine(true)
            setTextColor(COL_TEXT)
            hint = "Paste key here (AIza... / sk-...)"
            setHintTextColor(Color.parseColor("#6E7C99"))
            background = roundedBg(COL_BG, 12, COL_BORDER, 1)
            setPadding(dp(12), dp(8), dp(12), dp(8))
            textSize = 13f
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        var keyVisible = false
        val eyeBtn = pill("👁", COL_BG, COL_TEXT, COL_BORDER) {
            keyVisible = !keyVisible
            keyInput.inputType = if (keyVisible) {
                android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
            } else {
                android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
            }
            keyInput.setSelection(keyInput.text?.length ?: 0)
        }.apply {
            layoutParams = LinearLayout.LayoutParams(dp(44), dp(38)).apply { leftMargin = dp(6) }
        }
        keyRow.addView(keyInput)
        keyRow.addView(eyeBtn)
        aiCard.addView(keyRow)

        providerHintView = TextView(this).apply {
            text = settings.activeProvider.keyHint
            textSize = 11f
            setTextColor(COL_MUTED)
            setPadding(0, dp(5), 0, 0)
        }
        aiCard.addView(providerHintView)

        val apiRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) }
        }
        apiRow.addView(pill("Test API", COL_BG, COL_CYAN, COL_CYAN) { testApi() },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = dp(6) })
        apiRow.addView(pill("Find Models", COL_BG, COL_TEXT, COL_BORDER) { findModels() },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        aiCard.addView(apiRow)

        apiStatusView = TextView(this).apply {
            text = "Status: Not tested yet. Paste key & tap Test API."
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(COL_MUTED)
            background = roundedBg(COL_BG, 10, COL_BORDER, 1)
            setPadding(dp(10), dp(8), dp(10), dp(8))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                .apply { topMargin = dp(8) }
        }
        aiCard.addView(apiStatusView)

        providerListContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        aiCard.addView(providerListContainer)
        for (p in settings.allProviders()) {
            val btn = makeProviderButton(p)
            providerButtons.add(btn to p)
            providerListContainer.addView(btn)
        }
        refreshProviderButtons()
        saveCustomBtn = Button(this).apply {
            text = "＋ Save custom provider…"
            setTextColor(COL_CYAN)
            background = roundedBg(COL_BG, 12, COL_BORDER, 1)
            setOnClickListener { saveCustomDialog() }
        }
        aiCard.addView(saveCustomBtn)
        aiCard.addView(Button(this).apply {
            text = "🗑 Remove custom provider…"
            setTextColor(COL_MUTED)
            background = roundedBg(COL_BG, 12, COL_BORDER, 1)
            setOnClickListener { deleteCustomDialog() }
        })
        root.addView(aiCard)

        // Activity Log Card
        val logCard = card()
        logCard.addView(sectionTitle("Live Activity Log"))
        logView = TextView(this).apply {
            textSize = 12f
            setTextColor(Color.parseColor("#CBD5E1"))
            text = "Earth Alexa v2.1 ready!\n"
        }
        val logScroll = ScrollView(this).apply { addView(logView) }
        logCard.addView(logScroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(160)))
        root.addView(logCard)

        return ScrollView(this).apply { addView(root) }
    }

    private fun sectionTitle(text: String) = TextView(this).apply {
        this.text = text
        textSize = 14f
        typeface = Typeface.DEFAULT_BOLD
        setTextColor(COL_CYAN)
        setPadding(0, 0, 0, dp(6))
    }

    private fun permRow(label: String, onClick: () -> Unit) = TextView(this).apply {
        text = label
        textSize = 13f
        typeface = Typeface.DEFAULT_BOLD
        setTextColor(COL_TEXT)
        background = roundedBg(COL_BG, 12, COL_BORDER, 1)
        setPadding(dp(12), dp(11), dp(12), dp(11))
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            .apply { topMargin = dp(6) }
        setOnClickListener { onClick() }
    }

    private fun styledCheck(label: String, checked: Boolean) = CheckBox(this).apply {
        text = label
        isChecked = checked
        setTextColor(COL_TEXT)
        textSize = 13f
        setPadding(dp(4), dp(2), dp(4), dp(2))
    }

    private fun styledField(parent: LinearLayout, label: String, initial: String): EditText {
        parent.addView(TextView(this).apply {
            text = label; textSize = 12f; setTextColor(COL_MUTED); setPadding(0, dp(8), 0, dp(2))
        })
        return EditText(this).apply {
            setText(initial); setSingleLine(true); setTextColor(COL_TEXT)
            background = roundedBg(COL_BG, 12, COL_BORDER, 1)
            setPadding(dp(12), dp(8), dp(12), dp(8)); textSize = 13f
        }.also { parent.addView(it) }
    }

    private fun makeProviderButton(p: ProviderPreset) = Button(this).apply {
        textSize = 12f; setTextColor(COL_TEXT); isAllCaps = false
        background = roundedBg(COL_BG, 12, COL_BORDER, 1)
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            .apply { topMargin = dp(4) }
        setOnClickListener { selectProvider(p) }
    }

    private fun setOrbActive(active: Boolean) {
        isListening = active
        orbButton.background = orbGradient(active)
        if (active) {
            if (pulseAnim == null) {
                pulseAnim = ObjectAnimator.ofPropertyValuesHolder(
                    orbHalo,
                    PropertyValuesHolder.ofFloat("scaleX", 1f, 1.25f),
                    PropertyValuesHolder.ofFloat("scaleY", 1f, 1.25f),
                    PropertyValuesHolder.ofFloat("alpha", 0.9f, 0.25f)
                ).apply {
                    duration = 750
                    repeatCount = ObjectAnimator.INFINITE
                    repeatMode = ObjectAnimator.REVERSE
                }
            }
            pulseAnim?.start()
        } else {
            pulseAnim?.cancel()
            orbHalo.scaleX = 1f; orbHalo.scaleY = 1f; orbHalo.alpha = 0.8f
        }
    }

    private fun hasMicPermission() = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    private fun hasContactsPermission() = checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
    private fun hasCallPermission() = checkSelfPermission(Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED
    private fun hasSmsPermission() = checkSelfPermission(Manifest.permission.SEND_SMS) == PackageManager.PERMISSION_GRANTED

    private fun ensureMicPermission(): Boolean {
        if (hasMicPermission()) return true
        requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), REQ_MIC)
        return false
    }

    private fun ensureContactsPermission(): Boolean {
        if (hasContactsPermission()) return true
        requestPermissions(arrayOf(Manifest.permission.READ_CONTACTS), REQ_CONTACTS)
        return false
    }

    private fun ensureCallPermission(): Boolean {
        if (hasCallPermission()) return true
        requestPermissions(arrayOf(Manifest.permission.CALL_PHONE), REQ_CALL)
        return false
    }

    private fun ensureSmsPermission(): Boolean {
        if (hasSmsPermission()) return true
        requestPermissions(arrayOf(Manifest.permission.SEND_SMS), REQ_SMS)
        return false
    }

    private fun onOrbTapped() {
        if (isListening) {
            recognizer?.destroy(); recognizer = null
            setOrbActive(false)
            orbCaption.text = "Paused — tap orb to speak again."
            return
        }
        if (!ensureMicPermission()) return
        startVoice()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        refreshStatus()
        if (requestCode == REQ_MIC && grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) {
            appendLog("✓ Mic permission granted!")
            startVoice()
        } else if (requestCode == REQ_CONTACTS && grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) {
            appendLog("✓ Contacts granted!")
        } else if (requestCode == REQ_CALL && grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) {
            appendLog("✓ Direct Phone Call granted! Calls will dial immediately.")
        } else if (requestCode == REQ_SMS && grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) {
            appendLog("✓ Send SMS granted! Voice messages will send automatically.")
        }
    }

    private fun toggleJarvis() {
        if (JarvisWakeService.isRunning) {
            settings.jarvisWasActive = false
            stopService(Intent(this, JarvisWakeService::class.java))
            appendLog("Stopping Jarvis…")
            uiHandler.postDelayed({ refreshStatus() }, 300)
            return
        }
        if (!ensureMicPermission()) {
            appendLog("Allow Mic permission first!")
            return
        }
        if (android.os.Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), REQ_NOTIF)
        }
        try {
            settings.jarvisWasActive = true
            startForegroundService(Intent(this, JarvisWakeService::class.java))
            appendLog("⚡ Starting fast grammar wake engine…")
            orbCaption.text = "Fast Wake ON — say \"Hey Rockey\"!"
            uiHandler.postDelayed({ refreshStatus() }, 400)
        } catch (e: Exception) {
            appendLog("Could not start Jarvis: ${e.message}")
        }
    }

    private fun updateJarvisButton() {
        val on = JarvisWakeService.isRunning
        jarvisBtn.text = if (on) "🟢 Listening for \"Hey Rockey\" (Tap to Stop)"
        else "⚡ Start \"Hey Rockey\" Background"
        jarvisBtn.setTextColor(if (on) COL_GREEN else COL_CYAN)
        jarvisBtn.background = roundedBg(COL_CARD, 999, if (on) COL_GREEN else COL_CYAN, 1)
        (headerDot.background as? GradientDrawable)?.setColor(if (on) COL_GREEN else COL_WARN)
    }

    override fun onResume() {
        super.onResume()
        refreshStatus()
        uiHandler.removeCallbacks(liveHeardTicker)
        uiHandler.post(liveHeardTicker)
    }

    override fun onPause() {
        uiHandler.removeCallbacks(liveHeardTicker)
        super.onPause()
    }

    private fun refreshStatus() {
        val acc = DiveAccessibilityService.isEnabled(this)
        val ovl = OverlayService.canDraw(this)
        val mic = hasMicPermission()
        val contacts = hasContactsPermission()
        val callOk = hasCallPermission()
        val smsOk = hasSmsPermission()

        accCardBtn.text = if (acc) "✓ Accessibility Control: ON" else "⚠ Accessibility Control: TAP TO ENABLE"
        accCardBtn.setTextColor(if (acc) COL_GREEN else COL_WARN)
        accCardBtn.background = roundedBg(COL_BG, 12, if (acc) COL_GREEN else COL_WARN, 1)

        ovlCardBtn.text = if (ovl) "✓ Popup + Skydive Pointer: ON" else "○ Popup + Skydive Pointer: TAP TO ENABLE"
        ovlCardBtn.setTextColor(if (ovl) COL_GREEN else COL_MUTED)
        ovlCardBtn.background = roundedBg(COL_BG, 12, if (ovl) COL_GREEN else COL_BORDER, 1)

        micCardBtn.text = if (mic) "✓ Microphone: ON" else "⚠ Microphone: TAP TO ENABLE"
        micCardBtn.setTextColor(if (mic) COL_GREEN else COL_WARN)
        micCardBtn.background = roundedBg(COL_BG, 12, if (mic) COL_GREEN else COL_WARN, 1)

        contactsCardBtn.text = if (contacts) "✓ Contacts (Call & WhatsApp): ON" else "○ Contacts: TAP TO ENABLE"
        contactsCardBtn.setTextColor(if (contacts) COL_GREEN else COL_MUTED)
        contactsCardBtn.background = roundedBg(COL_BG, 12, if (contacts) COL_GREEN else COL_BORDER, 1)

        callCardBtn.text = if (callOk) "✓ Direct Phone Call: ON" else "⚠ Direct Phone Call: TAP TO ENABLE"
        callCardBtn.setTextColor(if (callOk) COL_GREEN else COL_WARN)
        callCardBtn.background = roundedBg(COL_BG, 12, if (callOk) COL_GREEN else COL_WARN, 1)

        smsCardBtn.text = if (smsOk) "✓ Auto Send SMS: ON" else "○ Auto Send SMS: TAP TO ENABLE"
        smsCardBtn.setTextColor(if (smsOk) COL_GREEN else COL_MUTED)
        smsCardBtn.background = roundedBg(COL_BG, 12, if (smsOk) COL_GREEN else COL_BORDER, 1)

        updateJarvisButton()
        modeBadge.text = if (settings.useModel) "v2.5  •  AI: ${settings.model.take(16)}" else "v2.5  •  FAST WAKE: \"HEY ROCKEY\""
    }

    private fun saveSettings() {
        settings.baseUrl = urlInput.text.toString().trim()
        settings.model = modelInput.text.toString().trim()
        settings.apiKey = keyInput.text.toString().trim()
        settings.useModel = useModelCheck.isChecked
        settings.attachScreenshot = attachCheck.isChecked
        settings.startOnPartial = midCheck.isChecked
        settings.keepListening = keepListenCheck.isChecked
        settings.wakeWordEnabled = wakeWordCheck.isChecked
        settings.hybridVoice = hybridVoiceCheck.isChecked
        settings.ttsEnabled = ttsCheck.isChecked
        settings.teluguVoice = teluguVoiceCheck.isChecked
        settings.autoStartOnBoot = autoStartCheck.isChecked
        settings.showPointer = showPointerCheck.isChecked
    }

    private fun appendLog(line: String) {
        if (!::logView.isInitialized) return
        logView.append(line + "\n")
        (logView.parent as? ScrollView)?.post { (logView.parent as ScrollView).fullScroll(View.FOCUS_DOWN) }
    }

    private fun cancelPartialDebounce() {
        partialDebounce?.let { uiHandler.removeCallbacks(it) }
        partialDebounce = null
    }

    private fun speak(text: String) {
        if (!ttsReady || !::ttsCheck.isInitialized || !ttsCheck.isChecked) return
        val clean = text.replace(Regex("[\\u2600-\\u27BF\\uD83C-\\uDBFF\\uDC00-\\uDFFF]"), "").trim()
        if (clean.isEmpty()) return
        val targetLocale = if (DirectIntents.isTeluguText(clean)) Locale("te", "IN") else Locale("en", "IN")
        val res = tts?.setLanguage(targetLocale)
        if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
            tts?.language = Locale.getDefault()
        }
        tts?.speak(clean, TextToSpeech.QUEUE_FLUSH, null, "earth_alexa_${System.currentTimeMillis()}")
    }

    private fun voiceLanguageTag() =
        if (::teluguVoiceCheck.isInitialized && teluguVoiceCheck.isChecked) "te-IN" else Locale.getDefault().toLanguageTag()

    private fun onSpeechPartial(t: String) {
        orbCaption.text = "Hearing: \"$t\""
        val cmd = if (wakeWordCheck.isChecked) TeluguCommands.matchWakeWord(t) ?: return else t
        if (cmd.isEmpty()) return
        goalInput.setText(cmd)
        if (!midCheck.isChecked) return
        cancelPartialDebounce()
        val r = Runnable {
            val text = goalInput.text.toString().trim()
            if (text.split(Regex("\\s+")).count { it.length > 1 } >= 2) runAgent()
        }
        partialDebounce = r
        uiHandler.postDelayed(r, 700)
    }

    private fun startVoice() {
        if (!ensureMicPermission()) return
        if (!SpeechRecognizer.isRecognitionAvailable(this)) { startVoiceIntent(); return }
        try {
            recognizer?.destroy()
            val sr = SpeechRecognizer.createSpeechRecognizer(this)
            recognizer = sr
            setOrbActive(true)
            orbCaption.text = if (wakeWordCheck.isChecked) "Listening… say \"Rockey\" + command" else "Listening…"
            sr.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onError(error: Int) {
                    setOrbActive(false)
                    orbCaption.text = "Didn't catch that — tap orb & retry."
                    sr.destroy(); if (recognizer === sr) recognizer = null
                }
                override fun onResults(results: Bundle?) {
                    setOrbActive(false)
                    val t = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                    cancelPartialDebounce()
                    if (!t.isNullOrBlank()) {
                        if (wakeWordCheck.isChecked) {
                            val cmd = TeluguCommands.matchWakeWord(t)
                            if (cmd == null) {
                                orbCaption.text = "Say \"Rockey\" first (heard: $t)"
                            } else if (cmd.isEmpty()) {
                                orbCaption.text = "Yes Rockey! Listening…"
                                speak("Yes?")
                                sr.destroy(); if (recognizer === sr) recognizer = null
                                uiHandler.postDelayed({ startVoice() }, 320)
                                return
                            } else {
                                goalInput.setText(cmd)
                                orbCaption.text = "Rockey: \"$cmd\""
                                runAgent()
                            }
                        } else {
                            goalInput.setText(t)
                            orbCaption.text = "Heard: \"$t\""
                            runAgent()
                        }
                    }
                    sr.destroy(); if (recognizer === sr) recognizer = null
                }
                override fun onPartialResults(partialResults: Bundle?) {
                    val t = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                    if (!t.isNullOrBlank()) onSpeechPartial(t)
                }
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, voiceLanguageTag())
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }
            sr.startListening(intent)
        } catch (e: Exception) {
            setOrbActive(false)
            startVoiceIntent()
        }
    }

    private fun startVoiceIntent() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, voiceLanguageTag())
        }
        try { startActivityForResult(intent, REQ_VOICE) }
        catch (_: Exception) { appendLog("Voice input unavailable on this device.") }
    }

    override fun onDestroy() {
        uiHandler.removeCallbacks(liveHeardTicker)
        cancelPartialDebounce()
        pulseAnim?.cancel()
        AgentBus.commandListener = null
        recognizer?.destroy(); recognizer = null
        tts?.stop(); tts?.shutdown(); tts = null
        super.onDestroy()
    }

    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_VOICE && resultCode == RESULT_OK) {
            val spoken = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                goalInput.setText(spoken)
                runAgent()
            }
        }
    }

    private fun autoDetectProviderForKey(key: String) {
        val k = key.trim()
        val targetId = when {
            k.startsWith("AIza") && !urlInput.text.toString().contains("generativelanguage.googleapis.com") -> "google"
            k.startsWith("sk-or-") && !urlInput.text.toString().contains("openrouter.ai") -> "openrouter"
            k.startsWith("gsk_") && !urlInput.text.toString().contains("groq.com") -> "groq"
            else -> return
        }
        val preset = settings.providerById(targetId)
        settings.activeProviderId = preset.id
        urlInput.setText(preset.baseUrl)
        modelInput.setText(preset.defaultModel)
        if (::providerHintView.isInitialized) providerHintView.text = preset.keyHint
        refreshProviderButtons()
        appendLog("Auto-selected ${preset.name} based on your API key format.")
    }

    private fun setApiStatus(text: String, color: Int) {
        if (!::apiStatusView.isInitialized) return
        apiStatusView.text = text
        apiStatusView.setTextColor(color)
        apiStatusView.background = roundedBg(COL_BG, 10, color, 1)
    }

    private fun testApi() {
        val k = keyInput.text.toString().trim()
        keyInput.setText(k)
        autoDetectProviderForKey(k)
        saveSettings()
        if (settings.apiKey.isBlank() && settings.activeProvider.requiresKey) {
            val msg = "✗ Paste your API key first!"
            setApiStatus(msg, COL_DANGER)
            appendLog(msg)
            return
        }
        setApiStatus("⏳ Testing ${settings.activeProvider.name}…", COL_CYAN)
        appendLog("Testing ${settings.baseUrl} …")
        Thread {
            val result = HttpChatClient(settings.baseUrl, settings.model, settings.apiKey, settings.activeFormat).ping()
            val ok = result.startsWith("Connected")
            runOnUiThread {
                setApiStatus(if (ok) "✓ $result" else "✗ $result", if (ok) COL_GREEN else COL_DANGER)
                appendLog(result)
                if (ok && !useModelCheck.isChecked) {
                    useModelCheck.isChecked = true
                    settings.useModel = true
                }
                refreshStatus()
            }
        }.start()
    }

    private fun refreshProviderButtons() {
        for ((btn, p) in providerButtons) {
            btn.text = (if (p.id == settings.activeProviderId) "● " else "○ ") + p.name
        }
    }

    private fun reloadProviderFields() {
        urlInput.setText(settings.baseUrl)
        modelInput.setText(settings.model)
        keyInput.setText(settings.apiKey)
        if (::providerHintView.isInitialized) providerHintView.text = settings.activeProvider.keyHint
        refreshProviderButtons()
        refreshStatus()
    }

    private fun selectProvider(p: ProviderPreset) {
        saveSettings()
        settings.activeProviderId = p.id
        reloadProviderFields()
        setApiStatus("Selected ${p.name}. Paste key & tap Test API.", COL_CYAN)
        appendLog("Provider: ${p.name}")
    }

    private fun saveCustomDialog() {
        val input = EditText(this).apply { hint = "Name e.g. My Gemini" }
        AlertDialog.Builder(this)
            .setTitle("Save custom provider")
            .setView(input)
            .setPositiveButton("Save") { _, _ ->
                val name = input.text.toString().trim()
                if (name.isBlank()) return@setPositiveButton
                saveSettings()
                val id = "custom_" + name.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_') +
                    "_" + System.currentTimeMillis().toString(36)
                val preset = ProviderPreset(id, name, urlInput.text.toString().trim(), modelInput.text.toString().trim(),
                    ApiFormat.OPENAI, keyInput.text.toString().isNotBlank(), "Custom endpoint.")
                settings.saveCustomProvider(preset)
                settings.activeProviderId = id
                saveSettings()
                val btn = makeProviderButton(preset)
                providerButtons.add(btn to preset)
                providerListContainer.addView(btn)
                refreshProviderButtons()
            }
            .setNegativeButton("Cancel", null).show()
    }

    private fun deleteCustomDialog() {
        val customs = settings.customProviders()
        if (customs.isEmpty()) return
        AlertDialog.Builder(this)
            .setTitle("Remove custom provider")
            .setItems(customs.map { it.name }.toTypedArray()) { _, which ->
                settings.deleteCustomProvider(customs[which].id)
                providerListContainer.removeAllViews()
                providerButtons.clear()
                for (p in settings.allProviders()) {
                    val btn = makeProviderButton(p)
                    providerButtons.add(btn to p)
                    providerListContainer.addView(btn)
                }
                reloadProviderFields()
            }
            .setNegativeButton("Cancel", null).show()
    }

    private fun findModels() {
        val k = keyInput.text.toString().trim()
        keyInput.setText(k)
        autoDetectProviderForKey(k)
        saveSettings()
        setApiStatus("⏳ Fetching models from ${settings.activeProvider.name}…", COL_CYAN)
        Thread {
            val result = HttpChatClient(settings.baseUrl, settings.model, settings.apiKey, settings.activeFormat).listModels()
            runOnUiThread {
                if (result.ids.isEmpty()) {
                    val err = result.error ?: "No models returned — check Base URL & API key."
                    setApiStatus("✗ $err", COL_DANGER)
                    appendLog("Find Models failed: $err")
                    AlertDialog.Builder(this)
                        .setTitle("Could not load models")
                        .setMessage(err)
                        .setPositiveButton("OK", null).show()
                } else {
                    setApiStatus("✓ Found ${result.ids.size} models. Tap one to select.", COL_GREEN)
                    AlertDialog.Builder(this)
                        .setTitle("Pick a model (${result.ids.size})")
                        .setItems(result.ids.toTypedArray()) { _, which ->
                            modelInput.setText(result.ids[which])
                            saveSettings()
                            setApiStatus("✓ Model set: ${result.ids[which]}", COL_GREEN)
                        }
                        .setNegativeButton("Cancel", null).show()
                }
            }
        }.start()
    }

    private fun runAgent(fromQueue: Boolean = false) {
        saveSettings()
        val rawGoal = TeluguCommands.cleanSpeech(goalInput.text.toString())
        if (rawGoal.isEmpty()) {
            orbCaption.text = "Type or speak a command first!"
            return
        }
        TeluguCommands.instantReply(rawGoal)?.let { reply ->
            orbCaption.text = reply
            appendLog("Earth Alexa: $reply")
            AgentBus.showAnswer(reply)
            speak(reply)
            return
        }
        DirectIntents.tryExecute(this, rawGoal)?.let { reply ->
            orbCaption.text = reply
            appendLog("✓ $reply")
            AgentBus.showAnswer(reply)
            speak(reply)
            return
        }
        if (RulePlanner.isStopCommand(rawGoal)) {
            AgentBus.pendingGoal = null; AgentBus.clearQueuedGoals(); AgentBus.cancelRequested = true
            orbCaption.text = "Stopped."
            return
        }
        val followUp = RulePlanner.followUpOf(rawGoal)
        val goal = followUp ?: rawGoal
        if (AgentBus.running) {
            if (fromQueue || followUp != null) {
                AgentBus.enqueueGoal(goal)
                return
            }
            AgentBus.pendingGoal = goal
            AgentBus.cancelRequested = true
            return
        }
        val driver = DiveAccessibilityService.instance
        if (driver == null) {
            orbCaption.text = "Enable Accessibility Control in Setup tab!"
            switchTab(2)
            speak("Please enable Earth Alexa in Accessibility settings.")
            startActivity(Intent(AndroidSettings.ACTION_ACCESSIBILITY_SETTINGS))
            return
        }
        if (OverlayService.canDraw(this)) {
            try { startService(Intent(this, OverlayService::class.java)) } catch (_: Exception) {}
        }
        val planners = mutableListOf<Planner>(RulePlanner.asPlanner)
        if (settings.useModel) {
            planners.add(ModelPlanner(HttpChatClient(settings.baseUrl, settings.model, settings.apiKey, settings.activeFormat)) { line ->
                runOnUiThread { appendLog(line) }
            })
        }
        AgentBus.cancelRequested = false; AgentBus.paused = false; AgentBus.pendingGoal = null; AgentBus.running = true
        goButton.text = "↪"
        orbCaption.text = "Running: \"$goal\""
        Thread {
            val engine = AgentEngine(driver, planners, log = { line -> AgentBus.log(line) })
            val result = engine.run(goal, settings.maxSteps, isCancelled = { AgentBus.cancelRequested }, isPaused = { AgentBus.paused })
            AgentBus.running = false
            runOnUiThread {
                goButton.text = "▶ Go"
                if (result.success) {
                    val summary = "✓ ${result.answer}"
                    orbCaption.text = summary
                    appendLog(summary)
                    AgentBus.showAnswer(result.answer)
                    speak(result.answer.ifBlank { "Done!" })
                } else if (result.stoppedReason == "no-decision" && !settings.useModel) {
                    orbCaption.text = "Searching web for \"$goal\"…"
                    ResearchHelper.researchAsync(this, goal) { answer ->
                        runOnUiThread {
                            orbCaption.text = answer
                            appendLog("🔎 $answer")
                            AgentBus.showAnswer(answer)
                            speak(answer)
                        }
                    }
                } else {
                    val summary = "Stopped: ${result.answer}"
                    orbCaption.text = summary
                    appendLog(summary)
                }
                refreshStatus()
                if (settings.keepListening && result.stoppedReason != "cancelled") startVoice()
            }
        }.start()
    }

    companion object {
        private const val REQ_VOICE = 42
        private const val REQ_MIC = 43
        private const val REQ_NOTIF = 44
        private const val REQ_CONTACTS = 45
        private const val REQ_CALL = 46
        private const val REQ_SMS = 47

        private val COL_BG = Color.parseColor("#080C15")
        private val COL_CARD = Color.parseColor("#121A2B")
        private val COL_BORDER = Color.parseColor("#23324E")
        private val COL_TEXT = Color.parseColor("#F1F5F9")
        private val COL_MUTED = Color.parseColor("#94A3B8")
        private val COL_CYAN = Color.parseColor("#00D4FF")
        private val COL_GREEN = Color.parseColor("#00E676")
        private val COL_WARN = Color.parseColor("#FFB703")
        private val COL_DANGER = Color.parseColor("#FF4D6D")
    }
}
