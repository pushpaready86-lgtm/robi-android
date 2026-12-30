package com.opendive.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.speech.RecognitionListener as AndroidRecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import org.json.JSONObject
import org.vosk.Model
import org.vosk.Recognizer
import org.vosk.android.RecognitionListener as VoskListener
import org.vosk.android.SpeechService
import org.vosk.android.StorageService
import java.util.Locale

/**
 * Ultra-fast Grammar-Mode Jarvis Wake-Word Service for Earth Alexa v2.1.
 *
 * 1. Uses Vosk GRAMMAR MODE focused strictly on "Hey Rockey" / "Rockey" /
 *    "Rocky" variants — 5-10x faster and far more accurate than open-vocab.
 * 2. Triggers from onPartialResult in ~250ms with an instant haptic pulse,
 *    mini popup pill, and crisp "Yes?" reply.
 * 3. Immediately hands command capture to Android SpeechRecognizer
 *    (te-IN / en-IN) for high-accuracy Telugu, Tanglish, and English commands.
 * 4. Runs DirectIntents (Torch ON/OFF, Briefing, Volume, Time, Date, Battery,
 *    YouTube, Maps, Alarm, Contacts Call, WhatsApp) in milliseconds.
 */
class JarvisWakeService : Service(), VoskListener {

    private var model: Model? = null
    private var speechService: SpeechService? = null
    private var androidRecognizer: SpeechRecognizer? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private val mainHandler = Handler(Looper.getMainLooper())

    private var awaitingCommand = false
    private var lastTriggerAt = 0L
    private var commandTimeoutRunnable: Runnable? = null
    private var resumeRunnable: Runnable? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        createChannel()
        startAsForeground("Loading fast wake engine…")

        val pm = getSystemService(POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "EarthAlexa::JarvisWake").apply {
            setReferenceCounted(false)
            acquire(6 * 60 * 60 * 1000L)
        }

        tts = TextToSpeech(this) { status ->
            ttsReady = status == TextToSpeech.SUCCESS
            if (ttsReady) {
                val res = tts?.setLanguage(Locale("en", "IN"))
                if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                    tts?.language = Locale.getDefault()
                }
            }
        }

        AgentBus.log("Jarvis v2.1: loading fast grammar wake engine…")
        StorageService.unpack(
            this,
            "model-en-in",
            "model",
            { unpackedModel ->
                model = unpackedModel
                startGrammarWakeLoop()
                updateNotification("Ready — say \"Hey Rockey\"")
                AgentBus.log("✓ Fast wake engine ready! Say \"Hey Rockey\" anytime.")
                speak("Ready Rockey.")
            },
            { err ->
                AgentBus.log("Jarvis model error: ${err.message}")
                updateNotification("Model error: ${err.message}")
                stopSelf()
            }
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            Settings(this).jarvisWasActive = false
            AgentBus.log("Jarvis stopped.")
            stopSelf()
            return START_NOT_STICKY
        }
        Settings(this).jarvisWasActive = true
        return START_STICKY
    }

    private fun startGrammarWakeLoop() {
        val m = model ?: return
        try {
            speechService?.stop()
            speechService?.shutdown()
            // Tight grammar mode = instant (~250ms), super accurate wake detection!
            val rec = Recognizer(m, 16000.0f, WAKE_GRAMMAR)
            speechService = SpeechService(rec, 16000.0f).apply {
                startListening(this@JarvisWakeService)
            }
        } catch (e: Exception) {
            AgentBus.log("Jarvis mic error: ${e.message}")
        }
    }

    private fun startOpenVocabLoop() {
        val m = model ?: return
        try {
            speechService?.stop()
            speechService?.shutdown()
            val rec = Recognizer(m, 16000.0f)
            speechService = SpeechService(rec, 16000.0f).apply {
                startListening(this@JarvisWakeService)
            }
        } catch (e: Exception) {
            AgentBus.log("Jarvis fallback error: ${e.message}")
        }
    }

    private fun pauseVosk() {
        resumeRunnable?.let { mainHandler.removeCallbacks(it) }
        speechService?.setPause(true)
    }

    private fun returnToWakeMode(delayMs: Long) {
        resumeRunnable?.let { mainHandler.removeCallbacks(it) }
        val r = Runnable {
            if (isRunning && !awaitingCommand) {
                destroyAndroidRecognizer()
                startGrammarWakeLoop()
                updateNotification("Ready — say \"Hey Rockey\"")
            }
        }
        resumeRunnable = r
        mainHandler.postDelayed(r, delayMs)
    }

    private fun buzzWake() {
        try {
            @Suppress("DEPRECATION")
            val vib = getSystemService(VIBRATOR_SERVICE) as Vibrator
            vib.vibrate(VibrationEffect.createOneShot(65, VibrationEffect.DEFAULT_AMPLITUDE))
        } catch (_: Exception) {}
    }

    private fun speak(text: String) {
        val settings = Settings(this)
        if (!ttsReady || !settings.ttsEnabled) return
        val clean = text.replace(Regex("[\\u2600-\\u27BF\\uD83C-\\uDBFF\\uDC00-\\uDFFF]"), "").trim()
        if (clean.isEmpty()) return
        val targetLocale = if (DirectIntents.isTeluguText(clean)) Locale("te", "IN") else Locale("en", "IN")
        val res = tts?.setLanguage(targetLocale)
        if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
            tts?.language = Locale.getDefault()
        }
        tts?.speak(clean, TextToSpeech.QUEUE_FLUSH, null, "jarvis_${System.currentTimeMillis()}")
    }

    private fun extractField(json: String, field: String): String {
        return try {
            JSONObject(json).optString(field, "").trim()
        } catch (_: Exception) {
            ""
        }
    }

    private fun isWakeGrammarHit(text: String): Boolean {
        if (text.isBlank() || text == "[unk]") return false
        return TeluguCommands.matchWakeWord(text) != null
    }

    override fun onPartialResult(hypothesis: String) {
        val text = extractField(hypothesis, "partial")
        if (text.isBlank() || text == "[unk]") return
        lastHeard = text
        if (!awaitingCommand && isWakeGrammarHit(text)) {
            val now = System.currentTimeMillis()
            if (now - lastTriggerAt > 2000L) {
                lastTriggerAt = now
                enterCommandMode()
            }
        }
    }

    override fun onResult(hypothesis: String) {
        val text = extractField(hypothesis, "text")
        if (text.isBlank() || text == "[unk]") return
        lastHeard = text
        handleUtterance(text)
    }

    override fun onFinalResult(hypothesis: String) {
        val text = extractField(hypothesis, "text")
        if (text.isBlank() || text == "[unk]") return
        lastHeard = text
        handleUtterance(text)
    }

    override fun onError(e: Exception) {
        AgentBus.log("Jarvis voice error: ${e.message}")
        mainHandler.postDelayed({ if (isRunning) startGrammarWakeLoop() }, 800L)
    }

    override fun onTimeout() {
        if (isRunning && !awaitingCommand) startGrammarWakeLoop()
    }

    private fun enterCommandMode() {
        awaitingCommand = true
        buzzWake()
        pauseVosk()
        updateNotification("Yes Rockey! Listening…")
        AgentBus.log("⚡ Wake word detected!")
        AgentBus.showAnswer("Yes Rockey! Listening…")
        speak("Yes?")

        val settings = Settings(this)
        val useAndroidStt = settings.hybridVoice && SpeechRecognizer.isRecognitionAvailable(this)
        // Very fast 320ms handoff — zero awkward lag!
        mainHandler.postDelayed({
            if (isRunning && awaitingCommand) {
                if (useAndroidStt) startAndroidSttCommandCapture(settings)
                else startOpenVocabLoop()
            }
        }, 320L)

        commandTimeoutRunnable?.let { mainHandler.removeCallbacks(it) }
        val r = Runnable {
            if (awaitingCommand) {
                awaitingCommand = false
                destroyAndroidRecognizer()
                returnToWakeMode(150L)
            }
        }
        commandTimeoutRunnable = r
        mainHandler.postDelayed(r, 8500L)
    }

    private fun startAndroidSttCommandCapture(settings: Settings) {
        try {
            destroyAndroidRecognizer()
            val sr = SpeechRecognizer.createSpeechRecognizer(this)
            androidRecognizer = sr
            val lang = if (settings.teluguVoice) "te-IN" else "en-IN"
            sr.setRecognitionListener(object : AndroidRecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onError(error: Int) {
                    destroyAndroidRecognizer()
                    if (awaitingCommand) {
                        // Fall back quickly to open-vocab Vosk.
                        startOpenVocabLoop()
                    }
                }
                override fun onResults(results: Bundle?) {
                    val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                    destroyAndroidRecognizer()
                    if (!spoken.isNullOrBlank() && awaitingCommand) {
                        commandTimeoutRunnable?.let { mainHandler.removeCallbacks(it) }
                        awaitingCommand = false
                        lastHeard = spoken
                        val stripped = TeluguCommands.matchWakeWord(spoken)
                        executeCommand(if (!stripped.isNullOrBlank()) stripped else spoken)
                    } else {
                        awaitingCommand = false
                        returnToWakeMode(200L)
                    }
                }
                override fun onPartialResults(partialResults: Bundle?) {
                    val p = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                    if (!p.isNullOrBlank()) {
                        lastHeard = p
                        AgentBus.showAnswer("Listening: $p")
                    }
                }
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }
            sr.startListening(intent)
        } catch (_: Exception) {
            destroyAndroidRecognizer()
            if (awaitingCommand) startOpenVocabLoop()
        }
    }

    private fun destroyAndroidRecognizer() {
        try { androidRecognizer?.destroy() } catch (_: Exception) {}
        androidRecognizer = null
    }

    private fun handleUtterance(text: String) {
        val now = System.currentTimeMillis()
        if (awaitingCommand) {
            commandTimeoutRunnable?.let { mainHandler.removeCallbacks(it) }
            awaitingCommand = false
            destroyAndroidRecognizer()
            val stripped = TeluguCommands.matchWakeWord(text)
            val cmd = if (!stripped.isNullOrBlank()) stripped else text
            executeCommand(cmd)
            return
        }

        if (isWakeGrammarHit(text) && now - lastTriggerAt > 2000L) {
            lastTriggerAt = now
            enterCommandMode()
        }
    }

    private fun executeCommand(rawCmd: String) {
        val cmd = TeluguCommands.cleanSpeech(rawCmd)
        if (cmd.isEmpty()) {
            returnToWakeMode(400L)
            return
        }
        AgentBus.log("▶ $cmd")
        updateNotification("Running: $cmd")
        AgentBus.showAnswer("Rockey: $cmd")
        pauseVosk()

        // 1. Instant offline conversational reply
        TeluguCommands.instantReply(cmd)?.let { reply ->
            AgentBus.log("Earth Alexa: $reply")
            AgentBus.showAnswer(reply)
            speak(reply)
            returnToWakeMode(1000L)
            return
        }

        // 2. Instant stop command
        if (RulePlanner.isStopCommand(cmd)) {
            AgentBus.pendingGoal = null
            AgentBus.clearQueuedGoals()
            AgentBus.cancelRequested = true
            AgentBus.showAnswer("Stopped.")
            speak("Stopped.")
            returnToWakeMode(800L)
            return
        }

        // 3. Direct Android intents (Torch, Briefing, Volume, Time, Date, Battery, YouTube, Maps, Alarm, Call, WhatsApp)
        DirectIntents.tryExecute(this, cmd)?.let { reply ->
            AgentBus.log("✓ $reply")
            AgentBus.showAnswer(reply)
            speak(reply)
            returnToWakeMode(1000L)
            return
        }

        // 4. Accessibility UI agent fallback (+ optional AI model)
        val driver = DiveAccessibilityService.instance
        if (driver == null) {
            AgentBus.log("Enable Earth Alexa Control in Accessibility first.")
            speak("Enable Earth Alexa Accessibility first.")
            returnToWakeMode(1000L)
            return
        }

        if (OverlayService.canDraw(this)) {
            try { startService(Intent(this, OverlayService::class.java)) } catch (_: Exception) {}
        }

        val settings = Settings(this)
        val planners = mutableListOf<Planner>(RulePlanner.asPlanner)
        if (settings.useModel && settings.apiKey.isNotBlank()) {
            planners.add(
                ModelPlanner(HttpChatClient(settings.baseUrl, settings.model, settings.apiKey, settings.activeFormat)) { line ->
                    AgentBus.log(line)
                }
            )
        }

        Thread {
            AgentBus.cancelRequested = false
            AgentBus.running = true
            val engine = AgentEngine(driver, planners, log = { line -> AgentBus.log(line) })
            val result = engine.run(
                cmd,
                settings.maxSteps,
                isCancelled = { AgentBus.cancelRequested },
                isPaused = { AgentBus.paused }
            )
            AgentBus.running = false
            mainHandler.post {
                if (result.success) {
                    AgentBus.showAnswer(result.answer)
                    speak(result.answer.ifBlank { "Done!" })
                    returnToWakeMode(900L)
                } else if (result.stoppedReason == "no-decision" && !settings.useModel) {
                    AgentBus.showAnswer("Searching web for: $cmd")
                    ResearchHelper.researchAsync(this, cmd) { answer ->
                        mainHandler.post {
                            AgentBus.log("🔎 $answer")
                            AgentBus.showAnswer(answer)
                            speak(answer)
                            returnToWakeMode(1000L)
                        }
                    }
                } else {
                    AgentBus.showAnswer(result.answer)
                    returnToWakeMode(900L)
                }
            }
        }.start()
    }

    private fun createChannel() {
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        val ch = NotificationChannel(
            CHANNEL_ID,
            "Earth Alexa Jarvis Background",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Keeps offline \"Hey Rockey\" wake-word detection active in the background."
            setShowBadge(false)
        }
        nm.createNotificationChannel(ch)
    }

    private fun buildNotification(status: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this, 1, Intent(this, JarvisWakeService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return Notification.Builder(this, CHANNEL_ID)
            .setContentTitle("Earth Alexa • Fast Wake")
            .setContentText(status)
            .setSmallIcon(R.drawable.ic_tile)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .addAction(Notification.Action.Builder(null, "Stop", stopIntent).build())
            .build()
    }

    private fun startAsForeground(status: String) {
        val n = buildNotification(status)
        if (Build.VERSION.SDK_INT >= 30) {
            startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        } else {
            startForeground(NOTIF_ID, n)
        }
    }

    private fun updateNotification(status: String) {
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIF_ID, buildNotification(status))
    }

    override fun onDestroy() {
        isRunning = false
        commandTimeoutRunnable?.let { mainHandler.removeCallbacks(it) }
        resumeRunnable?.let { mainHandler.removeCallbacks(it) }
        destroyAndroidRecognizer()
        speechService?.stop()
        speechService?.shutdown()
        speechService = null
        model?.close()
        model = null
        tts?.stop()
        tts?.shutdown()
        tts = null
        try { if (wakeLock?.isHeld == true) wakeLock?.release() } catch (_: Exception) {}
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_ID = "earth_alexa_jarvis"
        const val NOTIF_ID = 77
        const val ACTION_STOP = "com.rockey.earthalexa.STOP_JARVIS"
        const val WAKE_GRAMMAR =
            """["hey rockey","hey rocky","hey rockie","rockey","rocky","rockie","hello rockey","hello rocky","ok rockey","ok rocky","hi rockey","hi rocky","hey rock","rock","[unk]"]"""
        @Volatile var isRunning: Boolean = false
        @Volatile var lastHeard: String = ""
    }
}
