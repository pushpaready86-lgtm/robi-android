package com.opendive.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.speech.tts.TextToSpeech
import org.json.JSONObject
import org.vosk.Model
import org.vosk.Recognizer
import org.vosk.android.RecognitionListener as VoskListener
import org.vosk.android.SpeechService
import org.vosk.android.StorageService
import java.util.Locale

/**
 * Always-on background Jarvis-style wake-word service powered by Vosk
 * (100% free, offline, zero beeps, Indian English model).
 *
 * Runs in the background while you use other apps (WhatsApp, YouTube,
 * Home screen, etc.). Say "Hey Rockey" or "Hey Rockey open Clock" to
 * activate Earth Alexa without opening the app.
 */
class JarvisWakeService : Service(), VoskListener {

    private var model: Model? = null
    private var speechService: SpeechService? = null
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
        startAsForeground("Loading offline voice engine…")

        val pm = getSystemService(POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "EarthAlexa::JarvisWake").apply {
            setReferenceCounted(false)
            acquire(6 * 60 * 60 * 1000L) // safety cap: 6h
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

        AgentBus.log("Jarvis background: unpacking offline voice model…")
        StorageService.unpack(
            this,
            "model-en-in",
            "model",
            { unpackedModel ->
                model = unpackedModel
                startListeningLoop()
                updateNotification("Listening for \"Hey Rockey\"")
                AgentBus.log("✓ Jarvis background active — say \"Hey Rockey\" in any app!")
                speak("Jarvis mode active. Say Hey Rockey anytime.")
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
            AgentBus.log("Jarvis background stopped.")
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    private fun startListeningLoop() {
        val m = model ?: return
        try {
            speechService?.stop()
            speechService?.shutdown()
            val rec = Recognizer(m, 16000.0f)
            speechService = SpeechService(rec, 16000.0f).apply {
                startListening(this@JarvisWakeService)
            }
        } catch (e: Exception) {
            AgentBus.log("Jarvis mic error: ${e.message}")
        }
    }

    private fun pauseBrieflyAndResume(delayMs: Long) {
        resumeRunnable?.let { mainHandler.removeCallbacks(it) }
        speechService?.setPause(true)
        val r = Runnable { speechService?.setPause(false) }
        resumeRunnable = r
        mainHandler.postDelayed(r, delayMs)
    }

    private fun speak(text: String) {
        if (!ttsReady) return
        val clean = text.replace(Regex("[\\u2600-\\u27BF\\uD83C-\\uDBFF\\uDC00-\\uDFFF]"), "").trim()
        if (clean.isEmpty()) return
        tts?.speak(clean, TextToSpeech.QUEUE_FLUSH, null, "jarvis_${System.currentTimeMillis()}")
    }

    private fun extractField(json: String, field: String): String {
        return try {
            JSONObject(json).optString(field, "").trim()
        } catch (_: Exception) {
            ""
        }
    }

    override fun onPartialResult(hypothesis: String) {
        val text = extractField(hypothesis, "partial")
        if (text.isBlank()) return
        if (!awaitingCommand) {
            val cmd = TeluguCommands.matchWakeWord(text) ?: return
            val now = System.currentTimeMillis()
            if (cmd.isEmpty() && now - lastTriggerAt > 2500L) {
                lastTriggerAt = now
                enterCommandMode()
            }
        }
    }

    override fun onResult(hypothesis: String) {
        val text = extractField(hypothesis, "text")
        if (text.isBlank()) return
        handleUtterance(text)
    }

    override fun onFinalResult(hypothesis: String) {
        val text = extractField(hypothesis, "text")
        if (text.isBlank()) return
        handleUtterance(text)
    }

    override fun onError(e: Exception) {
        AgentBus.log("Jarvis voice error: ${e.message}")
        mainHandler.postDelayed({ if (isRunning) startListeningLoop() }, 1000L)
    }

    override fun onTimeout() {
        if (isRunning) startListeningLoop()
    }

    private fun enterCommandMode() {
        awaitingCommand = true
        updateNotification("Yes Rockey! Listening for command…")
        AgentBus.log("🎙 Wake word \"Hey Rockey\" heard!")
        speak("Yes Rockey!")
        pauseBrieflyAndResume(1000L)

        commandTimeoutRunnable?.let { mainHandler.removeCallbacks(it) }
        val r = Runnable {
            if (awaitingCommand) {
                awaitingCommand = false
                updateNotification("Listening for \"Hey Rockey\"")
            }
        }
        commandTimeoutRunnable = r
        mainHandler.postDelayed(r, 8000L)
    }

    private fun handleUtterance(text: String) {
        val now = System.currentTimeMillis()
        if (awaitingCommand) {
            commandTimeoutRunnable?.let { mainHandler.removeCallbacks(it) }
            awaitingCommand = false
            updateNotification("Listening for \"Hey Rockey\"")
            val stripped = TeluguCommands.matchWakeWord(text)
            val cmd = if (!stripped.isNullOrBlank()) stripped else text
            executeCommand(cmd)
            return
        }

        val cmd = TeluguCommands.matchWakeWord(text) ?: return
        if (now - lastTriggerAt < 1800L) return
        lastTriggerAt = now

        if (cmd.isEmpty()) {
            enterCommandMode()
        } else {
            executeCommand(cmd)
        }
    }

    private fun executeCommand(cmd: String) {
        AgentBus.log("Jarvis command: $cmd")
        updateNotification("Running: $cmd")
        pauseBrieflyAndResume(1200L)

        TeluguCommands.instantReply(cmd)?.let { reply ->
            AgentBus.log("Earth Alexa: $reply")
            speak(reply)
            updateNotification("Listening for \"Hey Rockey\"")
            return
        }

        if (RulePlanner.isStopCommand(cmd)) {
            AgentBus.pendingGoal = null
            AgentBus.clearQueuedGoals()
            AgentBus.cancelRequested = true
            speak("Stopped.")
            updateNotification("Listening for \"Hey Rockey\"")
            return
        }

        val driver = DiveAccessibilityService.instance
        if (driver == null) {
            AgentBus.log("Enable Earth Alexa Control in Accessibility settings first.")
            speak("Please enable Earth Alexa Accessibility first.")
            updateNotification("Listening for \"Hey Rockey\"")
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

        speak("Okay Rockey!")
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
                    speak(result.answer.ifBlank { "Done Rockey!" })
                }
                updateNotification("Listening for \"Hey Rockey\"")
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
            .setContentTitle("Earth Alexa • Jarvis Active")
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
        @Volatile var isRunning: Boolean = false
    }
}
