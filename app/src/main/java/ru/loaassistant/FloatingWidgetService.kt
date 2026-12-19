package ru.loaassistant

import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.IBinder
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

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density + 0.5f).toInt()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        showPanel()
    }

    private fun showPanel() {
        if (panel != null) return
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(10))
            minimumWidth = dp(268)
            minimumHeight = dp(76)
            background = GradientDrawable().apply {
                setColor(Color.argb(245, 29, 21, 52))
                cornerRadius = dp(24).toFloat()
                setStroke(dp(2), Color.rgb(204, 169, 255))
            }
        }
        val brand = TextView(this).apply {
            text = "✦ LOA"
            textSize = 17f
            setTextColor(Color.rgb(255, 215, 132))
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(8), dp(12), dp(8))
            minWidth = dp(76)
            minHeight = dp(54)
            contentDescription = "Перетащить панель"
        }
        root.addView(brand)
        root.addView(makeButton("▶", Color.rgb(255, 207, 112), "Запустить") {
            val service = LoaAccessibilityService.instance
            val ok = service?.startRuinsRun() ?: false
            Toast.makeText(
                this,
                if (ok) "Автоматизация запущена" else "Не удалось запустить. Проверь разрешения и настройку экрана.",
                Toast.LENGTH_LONG
            ).show()
        })
        root.addView(makeButton("■", Color.rgb(239, 125, 139), "Остановить") {
            LoaAccessibilityService.instance?.stopRuinsRun()
            Toast.makeText(this, "Остановлено", Toast.LENGTH_SHORT).show()
        })
        root.addView(makeButton("×", Color.rgb(190, 166, 255), "Закрыть панель") {
            stopSelf()
        })
        brand.setOnTouchListener(DragTouchListener())

        params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(16)
            y = dp(120)
        }
        panel = root
        windowManager.addView(root, params)
    }

    private fun makeButton(
        label: String,
        color: Int,
        description: String,
        action: () -> Unit
    ) = TextView(this).apply {
        text = label
        textSize = 23f
        setTextColor(Color.rgb(30, 21, 44))
        gravity = Gravity.CENTER
        typeface = Typeface.DEFAULT_BOLD
        minWidth = dp(54)
        minHeight = dp(54)
        setPadding(dp(10), dp(8), dp(10), dp(8))
        background = GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(17).toFloat()
        }
        layoutParams = LinearLayout.LayoutParams(dp(56), dp(56)).apply {
            leftMargin = dp(6)
        }
        contentDescription = description
        setOnClickListener { action() }
    }

    private inner class DragTouchListener : View.OnTouchListener {
        private var startX = 0
        private var startY = 0
        private var touchX = 0f
        private var touchY = 0f

        override fun onTouch(v: View, event: MotionEvent): Boolean {
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = params.x
                    startY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    params.x = startX + (event.rawX - touchX).toInt()
                    params.y = startY + (event.rawY - touchY).toInt()
                    panel?.let { windowManager.updateViewLayout(it, params) }
                    return true
                }
                MotionEvent.ACTION_UP -> return true
            }
            return false
        }
    }

    override fun onDestroy() {
        panel?.let { windowManager.removeView(it) }
        panel = null
        super.onDestroy()
    }
}