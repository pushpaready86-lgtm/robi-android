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
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.util.Locale

/**
 * Earth Alexa v2.0 — Skydive-style dark OLED voice + screen agent for Android.
 * Wake word: "Hey Rockey" (English & Telugu: "రాకీ").
 */
class MainActivity : Activity() {

    private lateinit var settings: Settings
    private lateinit var rootLayout: LinearLayout
    private lateinit var settingsContainer: LinearLayout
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

    private lateinit var orbHalo: View
    private lateinit var orbButton: TextView
    private lateinit var orbCaption: TextView
    private lateinit var accPill: TextView
    private lateinit var ovlPill: TextView
    private lateinit var micPill: TextView
    private lateinit var contactsPill: TextView
    private lateinit var jarvisBtn: TextView
    private lateinit var modeBadge: TextView
    private lateinit var logView: TextView
    private lateinit var goButton: TextView
    private lateinit var stopButton: TextView

    private var pulseAnim: ObjectAnimator? = null
    private var isListening = false
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var partialDebounce: Runnable? = null
    private val voiceHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private val providerButtons = mutableListOf<Pair<Button, ProviderPreset>>()
    private var saveCustomBtn: View? = null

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
        if (active) intArrayOf(Color.parseColor("#00E676"), Color.parseColor("#00B4D8"))
        else intArrayOf(Color.parseColor("#00D4FF"), Color.parseColor("#6C63FF"))
    ).apply { shape = GradientDrawable.OVAL }

    private fun card(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = roundedBg(COL_CARD, 20, COL_BORDER, 1)
        setPadding(dp(16), dp(14), dp(16), dp(14))
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(12) }
    }

    private fun pill(text: String, bg: Int, fg: Int, stroke: Int? = null, onClick: () -> Unit): TextView =
        TextView(this).apply {
            this.text = text
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(fg)
            gravity = Gravity.CENTER
            background = roundedBg(bg, 999, stroke, 1)
            setPadding(dp(12), dp(8), dp(12), dp(8))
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

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(COL_BG)
            setPadding(dp(16), dp(18), dp(16), dp(24))
        }
        rootLayout = root

        AgentBus.commandListener = { goalText, queue ->
            goalInput.setText(goalText)
            runAgent(fromQueue = queue)
        }

        // ---- Header bar with custom Earth Alexa logo ----
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val logoView = ImageView(this).apply {
            setImageResource(R.drawable.earth_alexa_logo)
            scaleType = ImageView.ScaleType.CENTER_CROP
            background = roundedBg(COL_CARD, 14, COL_CYAN, 1)
            clipToOutline = true
            layoutParams = LinearLayout.LayoutParams(dp(46), dp(46)).apply { rightMargin = dp(12) }
        }
        header.addView(logoView)
        val titleStack = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        titleStack.addView(TextView(this).apply {
            text = "Earth Alexa"
            textSize = 22f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(COL_TEXT)
        })
        modeBadge = TextView(this).apply {
            text = "v2.0  •  WAKE: \"HEY ROCKEY\""
            textSize = 11f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(COL_CYAN)
            setPadding(0, dp(2), 0, 0)
        }
        titleStack.addView(modeBadge)
        header.addView(titleStack)

        val guideBtn = TextView(this).apply {
            text = "?"
            textSize = 19f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(COL_CYAN)
            gravity = Gravity.CENTER
            background = roundedBg(COL_CARD, 999, COL_CYAN, 1)
            layoutParams = LinearLayout.LayoutParams(dp(40), dp(40)).apply { rightMargin = dp(8) }
            setOnClickListener { showFeaturesGuide() }
        }
        header.addView(guideBtn)

        val settingsToggle = TextView(this).apply {
            text = "⚙"
            textSize = 19f
            setTextColor(COL_TEXT)
            gravity = Gravity.CENTER
            background = roundedBg(COL_CARD, 999, COL_BORDER, 1)
            layoutParams = LinearLayout.LayoutParams(dp(40), dp(40))
            setOnClickListener {
                val show = settingsContainer.visibility != View.VISIBLE
                settingsContainer.visibility = if (show) View.VISIBLE else View.GONE
            }
        }
        header.addView(settingsToggle)
        root.addView(header)

        // ---- Live Setup Status Strip (4 tappable pills) ----
        val statusRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(14) }
        }
        accPill = pill("Control", COL_CARD, COL_WARN, COL_WARN) {
            startActivity(Intent(AndroidSettings.ACTION_ACCESSIBILITY_SETTINGS))
        }.apply { textSize = 11f; setPadding(dp(6), dp(8), dp(6), dp(8)) }
        ovlPill = pill("Popup", COL_CARD, COL_MUTED, COL_BORDER) {
            if (!OverlayService.canDraw(this)) {
                startActivity(Intent(AndroidSettings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            } else {
                startService(Intent(this, OverlayService::class.java))
                appendLog("Mini popup active (no cursor!).")
            }
        }.apply { textSize = 11f; setPadding(dp(6), dp(8), dp(6), dp(8)) }
        micPill = pill("Mic", COL_CARD, COL_WARN, COL_WARN) { ensureMicPermission() }
            .apply { textSize = 11f; setPadding(dp(6), dp(8), dp(6), dp(8)) }
        contactsPill = pill("Contacts", COL_CARD, COL_MUTED, COL_BORDER) { ensureContactsPermission() }
            .apply { textSize = 11f; setPadding(dp(6), dp(8), dp(6), dp(8)) }
        statusRow.addView(accPill, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = dp(5) })
        statusRow.addView(ovlPill, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = dp(5) })
        statusRow.addView(micPill, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.9f).apply { rightMargin = dp(5) })
        statusRow.addView(contactsPill, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        root.addView(statusRow)

        // ---- Jarvis Always-On Background Mode Toggle ----
        jarvisBtn = pill("⚡ Jarvis Background: OFF — Tap to Start", COL_CARD, COL_CYAN, COL_CYAN) {
            toggleJarvis()
        }.apply {
            textSize = 13f
            setPadding(dp(14), dp(11), dp(14), dp(11))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(10) }
        }
        root.addView(jarvisBtn)

        // ---- Centerpiece Glowing Skydive Orb ----
        val orbWrap = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(168)
            ).apply { topMargin = dp(18) }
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
            layoutParams = FrameLayout.LayoutParams(dp(116), dp(116), Gravity.CENTER)
            setOnClickListener { onOrbTapped() }
        }
        orbWrap.addView(orbHalo)
        orbWrap.addView(orbButton)
        root.addView(orbWrap)

        orbCaption = TextView(this).apply {
            text = "Tap the orb & say: \"Rockey open Clock\""
            textSize = 14f
            gravity = Gravity.CENTER
            setTextColor(COL_MUTED)
            setPadding(dp(8), dp(2), dp(8), dp(10))
        }
        root.addView(orbCaption)

        // ---- Command Input Pill + Go / Stop ----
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
            appendLog("Stopped.")
            orbCaption.text = "Stopped — tap orb to speak again."
        }.apply {
            layoutParams = LinearLayout.LayoutParams(dp(42), dp(38)).apply { leftMargin = dp(6) }
        }
        inputRow.addView(goalInput)
        inputRow.addView(goButton)
        inputRow.addView(stopButton)
        root.addView(inputRow)

        // ---- One-tap Quick Action Chips ----
        root.addView(quickChipRow(
            listOf(
                "⏰ Clock" to "open Clock",
                "▶ YouTube" to "open YouTube",
                "⚙ Settings" to "open Settings",
                "🔦 Torch" to "turn on flashlight",
                "🔋 Battery" to "battery entha"
            )
        ))
        root.addView(quickChipRow(
            listOf(
                "🕐 Time" to "time enti",
                "🔊 Vol+" to "volume penchu",
                "🔉 Vol-" to "volume tagginchu",
                "📸 Selfie" to "take a selfie",
                "🏠 Home" to "go home",
                "👋 Namaskaram" to "namaskaram"
            )
        ))

        // ---- Compact Voice Controls Card ----
        val voiceCard = card()
        voiceCard.addView(TextView(this).apply {
            text = "Voice & Wake Word (auto-saved)"
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(COL_CYAN)
            setPadding(0, 0, 0, dp(6))
        })
        wakeWordCheck = styledCheck("Wake word \"Rockey\" (say \"Rockey …\" or \"రాకీ …\")", settings.wakeWordEnabled)
        hybridVoiceCheck = styledCheck("Hybrid voice (Vosk wake → Google STT for Telugu/English)", settings.hybridVoice)
        ttsCheck = styledCheck("Speak replies aloud (TTS — \"Yes Rockey!\")", settings.ttsEnabled)
        teluguVoiceCheck = styledCheck("Telugu voice mode (te-IN)", settings.teluguVoice)
        keepListenCheck = styledCheck("Keep listening hands-free", settings.keepListening)
        autoStartCheck = styledCheck("Auto-start Jarvis after phone restart", settings.autoStartOnBoot)
        wakeWordCheck.setOnCheckedChangeListener { _, v -> settings.wakeWordEnabled = v }
        hybridVoiceCheck.setOnCheckedChangeListener { _, v -> settings.hybridVoice = v }
        ttsCheck.setOnCheckedChangeListener { _, v -> settings.ttsEnabled = v }
        teluguVoiceCheck.setOnCheckedChangeListener { _, v -> settings.teluguVoice = v }
        keepListenCheck.setOnCheckedChangeListener { _, v -> settings.keepListening = v }
        autoStartCheck.setOnCheckedChangeListener { _, v -> settings.autoStartOnBoot = v }
        voiceCard.addView(wakeWordCheck)
        voiceCard.addView(hybridVoiceCheck)
        voiceCard.addView(ttsCheck)
        voiceCard.addView(teluguVoiceCheck)
        voiceCard.addView(keepListenCheck)
        voiceCard.addView(autoStartCheck)
        root.addView(voiceCard)

        // ---- Collapsible AI / API Settings Card (hidden by default!) ----
        settingsContainer = card().apply { visibility = View.GONE }
        settingsContainer.addView(TextView(this).apply {
            text = "Optional AI Model (for complex tasks)"
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(COL_TEXT)
            setPadding(0, 0, 0, dp(8))
        })
        useModelCheck = styledCheck("Use AI model planner (OFF = 100% offline & instant)", settings.useModel)
        attachCheck = styledCheck("Attach screenshot (vision models only)", settings.attachScreenshot)
        midCheck = styledCheck("Auto-run when speech pauses (Skydive-style)", settings.startOnPartial)
        settingsContainer.addView(useModelCheck)
        settingsContainer.addView(attachCheck)
        settingsContainer.addView(midCheck)

        urlInput = styledField(settingsContainer, "Base URL", settings.baseUrl)
        modelInput = styledField(settingsContainer, "Model name", settings.model)
        keyInput = styledField(settingsContainer, "API Key (Gemini / OpenRouter / Arena)", settings.apiKey).apply {
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
        }

        val apiBtnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) }
        }
        apiBtnRow.addView(pill("Test API", COL_BG, COL_CYAN, COL_CYAN) { testApi() },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = dp(6) })
        apiBtnRow.addView(pill("Find Models", COL_BG, COL_TEXT, COL_BORDER) { findModels() },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        settingsContainer.addView(apiBtnRow)

        settingsContainer.addView(TextView(this).apply {
            text = "Presets"
            textSize = 12f
            setTextColor(COL_MUTED)
            setPadding(0, dp(12), 0, dp(4))
        })
        providerListContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        settingsContainer.addView(providerListContainer)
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
        settingsContainer.addView(saveCustomBtn)
        settingsContainer.addView(Button(this).apply {
            text = "🗑 Remove custom provider…"
            setTextColor(COL_MUTED)
            background = roundedBg(COL_BG, 12, COL_BORDER, 1)
            setOnClickListener { deleteCustomDialog() }
        })
        root.addView(settingsContainer)

        // ---- Live Activity Feed ----
        val logCard = card()
        logCard.addView(TextView(this).apply {
            text = "Live Activity"
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(COL_CYAN)
            setPadding(0, 0, 0, dp(6))
        })
        logView = TextView(this).apply {
            textSize = 12f
            setTextColor(Color.parseColor("#CBD5E1"))
            text = "Ready! Tap any quick button above, or tap the glowing mic orb and say:\n• \"Rockey open Clock\"\n• \"Rockey selfie teeyu\"\n• \"namaskaram\"\n"
        }
        val logScroll = ScrollView(this).apply { addView(logView) }
        logCard.addView(logScroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(150)))
        root.addView(logCard)

        setContentView(ScrollView(this).apply {
            setBackgroundColor(COL_BG)
            addView(root)
        })

        AgentBus.logListener = { line -> runOnUiThread { appendLog(line) } }
    }

    private fun quickChipRow(items: List<Pair<String, String>>): View {
        val scroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) }
        }
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        for ((label, cmd) in items) {
            val chip = pill(label, COL_CARD, COL_TEXT, COL_BORDER) {
                goalInput.setText(cmd)
                runAgent()
            }.apply {
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { rightMargin = dp(8) }
            }
            row.addView(chip)
        }
        scroll.addView(row)
        return scroll
    }

    private fun styledCheck(label: String, checked: Boolean) = CheckBox(this).apply {
        text = label
        isChecked = checked
        setTextColor(COL_TEXT)
        textSize = 13f
        setPadding(dp(4), dp(2), dp(4), dp(2))
    }

    private fun styledField(parent: LinearLayout, label: String, initial: String): EditText {
        val tv = TextView(this).apply {
            text = label
            textSize = 12f
            setTextColor(COL_MUTED)
            setPadding(0, dp(8), 0, dp(2))
        }
        val et = EditText(this).apply {
            setText(initial)
            setSingleLine(true)
            setTextColor(COL_TEXT)
            setHintTextColor(Color.parseColor("#6E7C99"))
            background = roundedBg(COL_BG, 12, COL_BORDER, 1)
            setPadding(dp(12), dp(8), dp(12), dp(8))
            textSize = 13f
        }
        parent.addView(tv)
        parent.addView(et)
        return et
    }

    private fun makeProviderButton(p: ProviderPreset) = Button(this).apply {
        textSize = 12f
        setTextColor(COL_TEXT)
        isAllCaps = false
        background = roundedBg(COL_BG, 12, COL_BORDER, 1)
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(4) }
        setOnClickListener { selectProvider(p) }
    }

    private fun setOrbActive(active: Boolean) {
        isListening = active
        orbButton.background = orbGradient(active)
        if (active) {
            if (pulseAnim == null) {
                pulseAnim = ObjectAnimator.ofPropertyValuesHolder(
                    orbHalo,
                    PropertyValuesHolder.ofFloat("scaleX", 1f, 1.24f),
                    PropertyValuesHolder.ofFloat("scaleY", 1f, 1.24f),
                    PropertyValuesHolder.ofFloat("alpha", 0.9f, 0.25f)
                ).apply {
                    duration = 850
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

    private fun hasMicPermission(): Boolean =
        checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    private fun hasContactsPermission(): Boolean =
        checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED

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

    private fun showFeaturesGuide() {
        val msg = """
            🎙 WAKE WORD (Jarvis Mode)
            • Tap "Jarvis Background" button to turn ON.
            • Use any app (WhatsApp / YouTube / Home).
            • Say: "Hey Rockey open Clock"
            • Or say "Hey Rockey" → wait for "Yes Rockey!" → speak command.
            • Zero cursor dot — only a small popup pill at top!

            📞 CALLING & WHATSAPP (Enable Contacts pill)
            • "Amma ki call chey" / "call Ravi"
            • "Ravi ki hi ani whatsapp pampu"
            • "send hello to 9876543210 on whatsapp"

            ⚡ INSTANT ACTIONS (No API Key Needed)
            • "volume penchu" / "volume tagginchu" / "mute chey"
            • "time enti" / "ee roju date enti" / "battery entha"
            • "6:30 am ki alarm pettu"
            • "youtube lo telugu songs play chey"
            • "maps lo hyderabad airport vethuku"

            🇮🇳 TELUGU & TANGLISH APPS
            • "clock open chey" / "క్లాక్ ఓపెన్ చెయ్"
            • "selfie teeyu" / "torch on chey"
            • "venakki vellu" / "home ki vellu" / "kindaki scroll chey"
            • "namaskaram" / "nuvvu evaru"

            🧠 FULL AI POWER (Optional Free Key)
            • Tap ⚙ → Google Gemini → paste free key from aistudio.google.com/apikey.

            🔋 IMPORTANT FOR BACKGROUND
            • Phone Settings → Apps → Earth Alexa → Battery → Unrestricted.
        """.trimIndent()
        AlertDialog.Builder(this)
            .setTitle("Earth Alexa v2.0 — Guide")
            .setMessage(msg)
            .setPositiveButton("Got it!", null)
            .show()
    }

    private fun onOrbTapped() {
        if (isListening) {
            recognizer?.destroy(); recognizer = null
            setOrbActive(false)
            orbCaption.text = "Paused — tap orb to speak again."
            return
        }
        if (!ensureMicPermission()) {
            orbCaption.text = "Allow Mic permission to talk to Earth Alexa!"
            return
        }
        startVoice()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        refreshStatus()
        if (requestCode == REQ_MIC && grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) {
            appendLog("✓ Mic permission granted!")
            startVoice()
        } else if (requestCode == REQ_MIC) {
            appendLog("Mic permission denied — you can still tap quick buttons or type.")
        } else if (requestCode == REQ_CONTACTS && grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) {
            appendLog("✓ Contacts granted — try \"Amma ki call chey\"!")
        }
    }

    private fun toggleJarvis() {
        if (JarvisWakeService.isRunning) {
            settings.jarvisWasActive = false
            stopService(Intent(this, JarvisWakeService::class.java))
            appendLog("Stopping Jarvis background…")
            voiceHandler.postDelayed({ refreshStatus() }, 300)
            return
        }
        if (!ensureMicPermission()) {
            appendLog("Allow Mic permission first, then tap Jarvis Background again.")
            return
        }
        if (android.os.Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), REQ_NOTIF)
        }
        try {
            settings.jarvisWasActive = true
            val svc = Intent(this, JarvisWakeService::class.java)
            startForegroundService(svc)
            appendLog("⚡ Starting Jarvis offline background engine…")
            orbCaption.text = "Jarvis starting… say \"Hey Rockey\" in any app!"
            voiceHandler.postDelayed({ refreshStatus() }, 400)
        } catch (e: Exception) {
            appendLog("Could not start Jarvis background: ${e.message}")
        }
    }

    override fun onResume() {
        super.onResume()
        refreshStatus()
    }

    private fun refreshStatus() {
        val acc = DiveAccessibilityService.isEnabled(this)
        val ovl = OverlayService.canDraw(this)
        val mic = hasMicPermission()
        val contacts = hasContactsPermission()
        val jarvisOn = JarvisWakeService.isRunning

        accPill.text = if (acc) "✓ Control" else "⚠ Control"
        accPill.setTextColor(if (acc) COL_GREEN else COL_WARN)
        accPill.background = roundedBg(COL_CARD, 999, if (acc) COL_GREEN else COL_WARN, 1)

        ovlPill.text = if (ovl) "✓ Popup" else "○ Popup"
        ovlPill.setTextColor(if (ovl) COL_GREEN else COL_MUTED)
        ovlPill.background = roundedBg(COL_CARD, 999, if (ovl) COL_GREEN else COL_BORDER, 1)

        micPill.text = if (mic) "✓ Mic" else "⚠ Mic"
        micPill.setTextColor(if (mic) COL_GREEN else COL_WARN)
        micPill.background = roundedBg(COL_CARD, 999, if (mic) COL_GREEN else COL_WARN, 1)

        contactsPill.text = if (contacts) "✓ Contacts" else "○ Contacts"
        contactsPill.setTextColor(if (contacts) COL_GREEN else COL_MUTED)
        contactsPill.background = roundedBg(COL_CARD, 999, if (contacts) COL_GREEN else COL_BORDER, 1)

        jarvisBtn.text = if (jarvisOn) {
            "🟢 Jarvis ACTIVE — Say \"Hey Rockey\" in any app! (Tap to Stop)"
        } else {
            "⚡ Jarvis Background: OFF — Tap to Start"
        }
        jarvisBtn.setTextColor(if (jarvisOn) COL_GREEN else COL_CYAN)
        jarvisBtn.background = roundedBg(COL_CARD, 999, if (jarvisOn) COL_GREEN else COL_CYAN, 1)

        modeBadge.text = if (settings.useModel) {
            "v2.0  •  AI: ${settings.model.take(16)}"
        } else {
            "v2.0  •  WAKE: \"HEY ROCKEY\""
        }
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
    }

    private fun appendLog(line: String) {
        logView.append(line + "\n")
        val scroller = logView.parent as? ScrollView
        scroller?.post { scroller.fullScroll(View.FOCUS_DOWN) }
    }

    private fun cancelPartialDebounce() {
        partialDebounce?.let { voiceHandler.removeCallbacks(it) }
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

    private fun voiceLanguageTag(): String {
        return if (::teluguVoiceCheck.isInitialized && teluguVoiceCheck.isChecked) "te-IN"
        else Locale.getDefault().toLanguageTag()
    }

    private fun onSpeechPartial(t: String) {
        orbCaption.text = "Hearing: \"$t\""
        val cmd = if (wakeWordCheck.isChecked) {
            TeluguCommands.matchWakeWord(t) ?: return
        } else t
        if (cmd.isEmpty()) return
        goalInput.setText(cmd)
        if (!midCheck.isChecked) return
        cancelPartialDebounce()
        val r = Runnable {
            val text = goalInput.text.toString().trim()
            val words = text.split(Regex("\\s+")).filter { it.length > 1 }
            if (words.size >= 2) {
                appendLog("⚡ $text")
                runAgent()
            }
        }
        partialDebounce = r
        voiceHandler.postDelayed(r, 800)
    }

    private fun startVoice() {
        if (!ensureMicPermission()) return
        if (!SpeechRecognizer.isRecognitionAvailable(this)) { startVoiceIntent(); return }
        try {
            recognizer?.destroy()
            val sr = SpeechRecognizer.createSpeechRecognizer(this)
            recognizer = sr
            setOrbActive(true)
            orbCaption.text = if (wakeWordCheck.isChecked) {
                "Listening… say \"Rockey\" + command"
            } else "Listening… speak your command"
            sr.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onError(error: Int) {
                    setOrbActive(false)
                    orbCaption.text = "Didn't catch that — tap orb & retry."
                    appendLog("Voice error $error — tap orb and try again.")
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
                                appendLog("Ignored (no \"Rockey\"): $t")
                            } else if (cmd.isEmpty()) {
                                orbCaption.text = "Yes Rockey! Listening for command…"
                                appendLog("Wake word \"Rockey\" heard!")
                                speak("Yes Rockey!")
                                sr.destroy(); if (recognizer === sr) recognizer = null
                                voiceHandler.postDelayed({ startVoice() }, 450)
                                return
                            } else {
                                goalInput.setText(cmd)
                                orbCaption.text = "Rockey: \"$cmd\""
                                appendLog("Rockey heard: $cmd")
                                runAgent()
                            }
                        } else {
                            goalInput.setText(t)
                            orbCaption.text = "Heard: \"$t\""
                            appendLog("Heard: $t")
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
                putExtra(RecognizerIntent.EXTRA_PROMPT, "Say \"Rockey …\" (English or Telugu)")
            }
            sr.startListening(intent)
        } catch (e: Exception) {
            setOrbActive(false)
            appendLog("Live voice unavailable (${e.message}) — falling back.")
            startVoiceIntent()
        }
    }

    private fun startVoiceIntent() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, voiceLanguageTag())
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Say \"Rockey …\" (English or Telugu)")
        }
        try { startActivityForResult(intent, REQ_VOICE) }
        catch (e: Exception) { appendLog("Voice input not available on this device — type instead.") }
    }

    override fun onDestroy() {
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

    private fun testApi() {
        saveSettings()
        appendLog("Testing ${settings.baseUrl} …")
        Thread {
            val result = HttpChatClient(settings.baseUrl, settings.model, settings.apiKey, settings.activeFormat).ping()
            runOnUiThread { appendLog(result); refreshStatus() }
        }.start()
    }

    private fun refreshProviderButtons() {
        for ((btn, p) in providerButtons) {
            val marker = if (p.id == settings.activeProviderId) "● " else "○ "
            btn.text = marker + p.name
        }
    }

    private fun reloadProviderFields() {
        urlInput.setText(settings.baseUrl)
        modelInput.setText(settings.model)
        keyInput.setText(settings.apiKey)
        refreshProviderButtons()
        refreshStatus()
    }

    private fun selectProvider(p: ProviderPreset) {
        saveSettings()
        settings.activeProviderId = p.id
        reloadProviderFields()
        useModelCheck.isChecked = true
        appendLog("Provider: ${p.name}")
    }

    private fun saveCustomDialog() {
        val input = EditText(this).apply { hint = "Name e.g. My Gemini / Ollama" }
        AlertDialog.Builder(this)
            .setTitle("Save custom provider")
            .setView(input)
            .setPositiveButton("Save") { _, _ ->
                val name = input.text.toString().trim()
                if (name.isBlank()) { appendLog("Provider needs a name."); return@setPositiveButton }
                saveSettings()
                val id = "custom_" + name.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_') +
                    "_" + System.currentTimeMillis().toString(36)
                val preset = ProviderPreset(
                    id = id, name = name,
                    baseUrl = urlInput.text.toString().trim(),
                    defaultModel = modelInput.text.toString().trim(),
                    format = ApiFormat.OPENAI,
                    requiresKey = keyInput.text.toString().isNotBlank(),
                    keyHint = "Custom endpoint."
                )
                settings.saveCustomProvider(preset)
                settings.activeProviderId = id
                saveSettings()
                val btn = makeProviderButton(preset)
                providerButtons.add(btn to preset)
                providerListContainer.addView(btn)
                refreshProviderButtons()
                appendLog("Saved provider: $name")
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun deleteCustomDialog() {
        val customs = settings.customProviders()
        if (customs.isEmpty()) { appendLog("No custom providers saved yet."); return }
        AlertDialog.Builder(this)
            .setTitle("Remove custom provider")
            .setItems(customs.map { it.name }.toTypedArray()) { _, which ->
                val victim = customs[which]
                settings.deleteCustomProvider(victim.id)
                providerListContainer.removeAllViews()
                providerButtons.clear()
                for (p in settings.allProviders()) {
                    val btn = makeProviderButton(p)
                    providerButtons.add(btn to p)
                    providerListContainer.addView(btn)
                }
                reloadProviderFields()
                appendLog("Removed provider: ${victim.name}")
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun findModels() {
        saveSettings()
        appendLog("Fetching models from ${settings.baseUrl} …")
        Thread {
            val result = HttpChatClient(settings.baseUrl, settings.model, settings.apiKey, settings.activeFormat).listModels()
            runOnUiThread {
                if (result.ids.isEmpty()) {
                    appendLog("No models returned." + (result.error?.let { " $it" } ?: ""))
                } else {
                    AlertDialog.Builder(this)
                        .setTitle("Pick a model")
                        .setItems(result.ids.toTypedArray()) { _, which ->
                            modelInput.setText(result.ids[which])
                            appendLog("Model set to ${result.ids[which]}.")
                        }
                        .setNegativeButton("Cancel", null)
                        .show()
                }
            }
        }.start()
    }

    private fun runAgent(fromQueue: Boolean = false) {
        saveSettings()
        val rawGoal = goalInput.text.toString().trim()
        if (rawGoal.isEmpty()) {
            orbCaption.text = "Type or speak a command first!"
            appendLog("Type or speak a command first.")
            return
        }
        // Instant conversational reply works even before Accessibility is enabled!
        TeluguCommands.instantReply(rawGoal)?.let { reply ->
            orbCaption.text = reply
            appendLog("Earth Alexa: $reply")
            AgentBus.showAnswer(reply)
            speak(reply)
            return
        }
        // Instant direct Android intents (Volume, Time, Date, Battery, YouTube, Maps, Alarm, Dialer)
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
            appendLog("Stop requested.")
            return
        }
        val followUp = RulePlanner.followUpOf(rawGoal)
        val goal = followUp ?: rawGoal
        if (AgentBus.running) {
            if (fromQueue || followUp != null) {
                val pos = AgentBus.enqueueGoal(goal)
                appendLog("＋ Queued #$pos: $goal")
                return
            }
            AgentBus.pendingGoal = goal
            AgentBus.cancelRequested = true
            appendLog("↪ Switching to: $goal")
            return
        }
        val driver = DiveAccessibilityService.instance
        if (driver == null) {
            orbCaption.text = "Tap '⚠ Control OFF' at top to enable!"
            appendLog("Enable Earth Alexa Control in Accessibility settings first.")
            speak("Please enable Earth Alexa in Accessibility settings first.")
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
        AgentBus.cancelRequested = false
        AgentBus.paused = false
        AgentBus.pendingGoal = null
        AgentBus.running = true
        goButton.text = "↪"
        orbCaption.text = "Running: \"$goal\""
        appendLog("▶ $goal")
        speak("Okay Rockey!")
        Thread {
            val engine = AgentEngine(driver, planners, log = { line -> AgentBus.log(line) })
            var currentGoal = goal
            var seed: List<Step> = emptyList()
            var finalResult: AgentResult? = null
            while (true) {
                val result = engine.run(
                    currentGoal, settings.maxSteps,
                    initialHistory = seed,
                    isCancelled = { AgentBus.cancelRequested },
                    isPaused = { AgentBus.paused }
                )
                val redirect = AgentBus.pendingGoal?.takeIf { it.isNotBlank() }
                val queued = if (redirect == null) AgentBus.pollQueuedGoal() else null
                val next = redirect ?: queued
                if (next.isNullOrBlank()) { finalResult = result; break }
                AgentBus.pendingGoal = null
                AgentBus.cancelRequested = false
                seed = listOf(Step(Action(Action.Kind.WAIT, ms = 0), "", "", "continuing with $next"))
                currentGoal = next
            }
            AgentBus.running = false
            val fin = finalResult
            runOnUiThread {
                goButton.text = "▶ Go"
                if (fin != null) {
                    val summary = if (fin.success) "✓ ${fin.answer}" else "Stopped: ${fin.answer}"
                    orbCaption.text = summary
                    appendLog(summary)
                    if (fin.success) {
                        AgentBus.showAnswer(fin.answer)
                        speak(fin.answer.ifBlank { "Done Rockey!" })
                    }
                    refreshStatus()
                    if (settings.keepListening && fin.stoppedReason != "cancelled") {
                        startVoice()
                    }
                }
            }
        }.start()
    }

    companion object {
        private const val REQ_VOICE = 42
        private const val REQ_MIC = 43
        private const val REQ_NOTIF = 44
        private const val REQ_CONTACTS = 45

        private val COL_BG = Color.parseColor("#090D16")
        private val COL_CARD = Color.parseColor("#131A2A")
        private val COL_BORDER = Color.parseColor("#24324D")
        private val COL_TEXT = Color.parseColor("#F1F5F9")
        private val COL_MUTED = Color.parseColor("#94A3B8")
        private val COL_CYAN = Color.parseColor("#00D4FF")
        private val COL_GREEN = Color.parseColor("#00E676")
        private val COL_WARN = Color.parseColor("#FFB703")
        private val COL_DANGER = Color.parseColor("#FF4D6D")
    }
}
