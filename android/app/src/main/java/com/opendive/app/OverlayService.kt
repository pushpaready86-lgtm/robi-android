package com.opendive.app

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.animation.LinearInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.hypot
import kotlin.math.pow

/**
 * Pure cursor-motion math (ease-in-out cubic glide with distance-scaled duration).
 */
object CursorMotion {
    fun easeInOutCubic(t: Float): Float {
        val x = t.coerceIn(0f, 1f)
        return if (x < 0.5f) 4f * x * x * x
        else 1f - (-2f * x + 2f).pow(3) / 2f
    }

    fun easedPoint(x0: Float, y0: Float, x1: Float, y1: Float, t: Float): Pair<Float, Float> {
        val e = easeInOutCubic(t)
        return (x0 + (x1 - x0) * e) to (y0 + (y1 - y0) * e)
    }

    fun durationMs(fromX: Float, fromY: Float, toX: Float, toY: Float): Long {
        val dist = hypot((toX - fromX).toDouble(), (toY - fromY).toDouble())
        return (70.0 + dist * 0.13).toLong().coerceIn(85, 230)
    }
}

/**
 * Minimal Siri / Dynamic-Island style floating pill popup + tiny, sleek,
 * auto-hiding Skydive-style arrow pointer cursor (cyan vector arrow).
 *
 * The pointer ONLY appears while Earth Alexa glides to tap a target, then
 * auto-hides cleanly after ~1.3s so the screen stays completely clean.
 */
class OverlayService : Service() {

    private var wm: WindowManager? = null
    private var pillRoot: LinearLayout? = null
    private var dotView: View? = null
    private var messageText: TextView? = null
    private var stopBtn: TextView? = null

    private var cursorRoot: FrameLayout? = null
    private var cursorArrow: ImageView? = null
    private var cursorAnimator: ValueAnimator? = null
    private var cursorHideRunnable: Runnable? = null

    private val overlayHandler = Handler(Looper.getMainLooper())
    private var hideRunnable: Runnable? = null

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager

        dotView = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#00D4FF"))
            }
            layoutParams = LinearLayout.LayoutParams(dp(10), dp(10)).apply {
                rightMargin = dp(8)
            }
        }

        messageText = TextView(this).apply {
            setTextColor(Color.parseColor("#F1F5F9"))
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            maxLines = 3
            maxWidth = dp(250)
            text = "Earth Alexa ready"
        }

        stopBtn = TextView(this).apply {
            text = "■"
            textSize = 11f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#FF4D6D"))
            }
            layoutParams = LinearLayout.LayoutParams(dp(24), dp(24)).apply {
                leftMargin = dp(10)
            }
            visibility = View.GONE
            setOnClickListener {
                AgentBus.pendingGoal = null
                AgentBus.clearQueuedGoals()
                AgentBus.cancelRequested = true
                showPopup("Stopped", isError = true, showStop = false, autoHideMs = 2000L)
            }
        }

        pillRoot = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(999).toFloat()
                setColor(Color.argb(238, 12, 18, 32))
                setStroke(dp(1), Color.parseColor("#00D4FF"))
            }
            setPadding(dp(14), dp(9), dp(14), dp(9))
            elevation = dp(12).toFloat()
            addView(dotView)
            addView(messageText)
            addView(stopBtn)
            setOnClickListener { hidePopup() }
            visibility = View.GONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = dp(34)
        }

        try {
            wm?.addView(pillRoot, params)
        } catch (_: Exception) {
            stopSelf()
            return
        }

        // Tiny, sleek Skydive-style arrow pointer (hidden when idle!)
        val arrowSize = dp(24)
        cursorArrow = ImageView(this).apply {
            setImageResource(R.drawable.ic_skydive_pointer)
            visibility = View.GONE
            layoutParams = FrameLayout.LayoutParams(arrowSize, arrowSize)
        }
        cursorRoot = FrameLayout(this).apply { addView(cursorArrow) }
        val cursorParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START }
        try { wm?.addView(cursorRoot, cursorParams) } catch (_: Exception) {}

        AgentBus.cursorListener = { xPx, yPx ->
            if (!Settings(this).showPointer) {
                AgentBus.notifyCursorArrived()
            } else {
                cursorArrow?.post {
                    val arrow = cursorArrow ?: return@post
                    val tx = (xPx - dp(3)).toFloat()
                    val ty = (yPx - dp(3)).toFloat()
                    if (arrow.visibility != View.VISIBLE) {
                        arrow.translationX = tx
                        arrow.translationY = ty
                        arrow.alpha = 1f
                        arrow.visibility = View.VISIBLE
                    }
                    val sx = arrow.translationX
                    val sy = arrow.translationY
                    cursorAnimator?.cancel()
                    val anim = ValueAnimator.ofFloat(0f, 1f).apply {
                        duration = CursorMotion.durationMs(sx, sy, tx, ty)
                        interpolator = LinearInterpolator()
                        addUpdateListener { va ->
                            val (x, y) = CursorMotion.easedPoint(sx, sy, tx, ty, va.animatedValue as Float)
                            arrow.translationX = x
                            arrow.translationY = y
                        }
                        addListener(object : AnimatorListenerAdapter() {
                            override fun onAnimationEnd(animation: Animator) {
                                arrow.animate().scaleX(1.22f).scaleY(1.22f).setDuration(65)
                                    .withEndAction { arrow.animate().scaleX(1f).scaleY(1f).setDuration(100).start() }
                                    .start()
                                AgentBus.notifyCursorArrived()
                                scheduleCursorHide()
                            }
                        })
                    }
                    cursorAnimator = anim
                    anim.start()
                }
            }
        }

        AgentBus.statusListener = { text ->
            pillRoot?.post {
                val active = AgentBus.running
                showPopup(text.take(90), isActive = active, showStop = active, autoHideMs = if (active) 0L else 3500L)
            }
        }
        AgentBus.answerListener = { text ->
            pillRoot?.post {
                showPopup(text.take(160), isSuccess = true, showStop = false, autoHideMs = 5500L)
            }
        }

        showPopup("Earth Alexa ready", isSuccess = true, showStop = false, autoHideMs = 2500L)
    }

    private fun scheduleCursorHide() {
        cursorHideRunnable?.let { overlayHandler.removeCallbacks(it) }
        val r = Runnable {
            cursorArrow?.animate()?.alpha(0f)?.setDuration(220)
                ?.withEndAction { cursorArrow?.visibility = View.GONE }?.start()
        }
        cursorHideRunnable = r
        overlayHandler.postDelayed(r, 1300L)
    }

    private fun showPopup(
        text: String,
        isActive: Boolean = false,
        isSuccess: Boolean = false,
        isError: Boolean = false,
        showStop: Boolean = false,
        autoHideMs: Long = 3500L
    ) {
        val root = pillRoot ?: return
        val accent = when {
            isError -> Color.parseColor("#FF4D6D")
            isSuccess -> Color.parseColor("#00E676")
            isActive -> Color.parseColor("#00D4FF")
            else -> Color.parseColor("#00D4FF")
        }
        (dotView?.background as? GradientDrawable)?.setColor(accent)
        (root.background as? GradientDrawable)?.setStroke(dp(1), accent)
        messageText?.text = text
        stopBtn?.visibility = if (showStop) View.VISIBLE else View.GONE
        root.visibility = View.VISIBLE

        hideRunnable?.let { overlayHandler.removeCallbacks(it) }
        if (autoHideMs > 0L) {
            val r = Runnable { hidePopup() }
            hideRunnable = r
            overlayHandler.postDelayed(r, autoHideMs)
        }
    }

    private fun hidePopup() {
        hideRunnable?.let { overlayHandler.removeCallbacks(it) }
        pillRoot?.visibility = View.GONE
    }

    override fun onDestroy() {
        hideRunnable?.let { overlayHandler.removeCallbacks(it) }
        cursorHideRunnable?.let { overlayHandler.removeCallbacks(it) }
        cursorAnimator?.cancel()
        try { wm?.removeView(pillRoot) } catch (_: Exception) {}
        try { wm?.removeView(cursorRoot) } catch (_: Exception) {}
        AgentBus.statusListener = null
        AgentBus.answerListener = null
        AgentBus.cursorListener = null
        AgentBus.cursorArrivedListener = null
        super.onDestroy()
    }

    companion object {
        fun canDraw(context: Context): Boolean =
            android.provider.Settings.canDrawOverlays(context)
    }
}
