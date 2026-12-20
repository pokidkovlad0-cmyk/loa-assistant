package ru.loaassistant

import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class FloatingWidgetService : Service() {
    private lateinit var windowManager: WindowManager
    private var panel: View? = null
    private lateinit var params: WindowManager.LayoutParams
    private lateinit var statusText: TextView
    private lateinit var stateDot: View
    private val handler = Handler(Looper.getMainLooper())
    private var pulse = false

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density + 0.5f).toInt()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        showPanel()
        handler.post(statusUpdater)
    }

    private val statusUpdater = object : Runnable {
        override fun run() {
            val service = LoaAccessibilityService.instance
            val message = service?.lastError ?: "Служба не подключена"
            statusText.text = message
            val active = message.contains("Королевство") ||
                message.contains("нажатие") || message.contains("Запуск")
            stateDot.background = circle(
                if (active) Color.rgb(80, 225, 155)
                else if (service == null) Color.rgb(239, 125, 139)
                else Color.rgb(255, 202, 92)
            )
            pulse = !pulse
            statusText.alpha = if (active && pulse) 1f else 0.82f
            handler.postDelayed(this, 450)
        }
    }

    private fun showPanel() {
        if (panel != null) return
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(13), dp(10), dp(13), dp(10))
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(48, 34, 83), Color.rgb(24, 20, 44))
            ).apply {
                cornerRadius = dp(20).toFloat()
                setStroke(dp(2), Color.rgb(204, 169, 255))
            }
            elevation = dp(12).toFloat()
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val brand = TextView(this).apply {
            text = "✦ LOA ASSISTANT"
            textSize = 15f
            setTextColor(Color.rgb(255, 215, 132))
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(5), dp(5), dp(8), dp(5))
            contentDescription = "Перетащить панель"
        }
        header.addView(brand, LinearLayout.LayoutParams(0, dp(36), 1f))
        val hint = TextView(this).apply {
            text = "RUINS"
            textSize = 10f
            setTextColor(Color.rgb(190, 166, 255))
            typeface = Typeface.DEFAULT_BOLD
        }
        header.addView(hint)
        root.addView(header)

        val statusRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), dp(2), dp(4), dp(7))
        }
        stateDot = View(this).apply {
            background = circle(Color.rgb(255, 202, 92))
        }
        statusRow.addView(stateDot, LinearLayout.LayoutParams(dp(9), dp(9)))
        statusText = TextView(this).apply {
            text = "Готов к запуску"
            textSize = 11f
            setTextColor(Color.WHITE)
            maxLines = 2
            setPadding(dp(7), 0, 0, 0)
        }
        statusRow.addView(statusText, LinearLayout.LayoutParams(0, -2, 1f))
        root.addView(statusRow)

        val buttons = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        buttons.addView(makeButton("⌕  ПРОВЕРИТЬ", Color.rgb(255, 207, 112), "Проверить экран и найти значки вопроса") {
            val service = LoaAccessibilityService.instance
            val ok = service?.startRuinsRun() ?: false
            if (!ok) {
                val reason = service?.lastError ?: "Включи службу специальных возможностей"
                Toast.makeText(this, reason, Toast.LENGTH_LONG).show()
            }
            refreshStatus()
        }, LinearLayout.LayoutParams(0, dp(46), 1.25f))
        buttons.addView(View(this), LinearLayout.LayoutParams(dp(7), 1))
        buttons.addView(makeButton("■", Color.rgb(239, 125, 139), "Остановить") {
            LoaAccessibilityService.instance?.stopRuinsRun()
            refreshStatus()
        }, LinearLayout.LayoutParams(0, dp(46), 0.75f))
        buttons.addView(View(this), LinearLayout.LayoutParams(dp(7), 1))
        buttons.addView(makeButton("×", Color.rgb(190, 166, 255), "Закрыть панель") {
            stopSelf()
        }, LinearLayout.LayoutParams(dp(46), dp(46)))
        root.addView(buttons)

        brand.setOnTouchListener(DragTouchListener())
        params = WindowManager.LayoutParams(
            dp(316),
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(12)
            y = dp(100)
        }
        panel = root
        windowManager.addView(root, params)
    }

    private fun refreshStatus() {
        statusText.text = LoaAccessibilityService.instance?.lastError
            ?: "Служба не подключена"
    }

    private fun circle(color: Int) = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(color)
    }

    private fun makeButton(
        label: String,
        color: Int,
        description: String,
        action: () -> Unit
    ) = TextView(this).apply {
        text = label
        textSize = if (label.length > 2) 12f else 21f
        setTextColor(Color.rgb(30, 21, 44))
        gravity = Gravity.CENTER
        typeface = Typeface.DEFAULT_BOLD
        setPadding(dp(6), dp(5), dp(6), dp(5))
        background = GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(14).toFloat()
        }
        contentDescription = description
        isClickable = true
        isFocusable = true
        setOnClickListener {
            animate().scaleX(0.92f).scaleY(0.92f).setDuration(75).withEndAction {
                animate().scaleX(1f).scaleY(1f).setDuration(90).start()
            }.start()
            action()
        }
    }

    private inner class DragTouchListener : View.OnTouchListener {
        private var startX = 0
        private var startY = 0
        private var touchX = 0f
        private var touchY = 0f
        private var moved = false

        override fun onTouch(v: View, event: MotionEvent): Boolean {
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = params.x
                    startY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    moved = false
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - touchX
                    val dy = event.rawY - touchY
                    if (kotlin.math.abs(dx) + kotlin.math.abs(dy) > dp(4)) moved = true
                    params.x = startX + dx.toInt()
                    params.y = startY + dy.toInt()
                    panel?.let { windowManager.updateViewLayout(it, params) }
                    return true
                }
                MotionEvent.ACTION_UP -> return true
            }
            return false
        }
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        panel?.let { windowManager.removeView(it) }
        panel = null
        super.onDestroy()
    }
}
