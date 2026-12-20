package ru.loaassistant

import android.app.Activity
import android.media.projection.MediaProjectionManager
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    companion object { private const val REQUEST_SCREEN_CAPTURE = 4102 }

    @Deprecated("Activity result API retained for compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_SCREEN_CAPTURE) {
            if (resultCode == RESULT_OK && data != null) {
                val serviceIntent = Intent(this, ScreenCaptureService::class.java).apply {
                    putExtra(ScreenCaptureService.EXTRA_RESULT_CODE, resultCode)
                    putExtra(ScreenCaptureService.EXTRA_RESULT_DATA, data)
                }
                if (android.os.Build.VERSION.SDK_INT >= 26) startForegroundService(serviceIntent)
                else startService(serviceIntent)
                Toast.makeText(this, "Захват экрана разрешён", Toast.LENGTH_LONG).show()
            } else {
                Toast.makeText(this, "Захват экрана не разрешён", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun requestScreenCapture() {
        val manager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        startActivityForResult(manager.createScreenCaptureIntent(), REQUEST_SCREEN_CAPTURE)
    }

    private lateinit var status: TextView
    private val bg = Color.rgb(15, 12, 31)
    private val panel = Color.rgb(31, 25, 55)
    private val muted = Color.rgb(185, 176, 211)
    private val gold = Color.rgb(255, 202, 92)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg

        fun text(value: String, size: Float, color: Int = Color.WHITE, bold: Boolean = false) =
            TextView(this).apply {
                text = value
                textSize = size
                setTextColor(color)
                if (bold) setTypeface(null, Typeface.BOLD)
            }
        fun card() = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(16), dp(18), dp(16))
            background = rounded(panel, 18)
        }
        fun gap(parent: LinearLayout, height: Int = 12) {
            parent.addView(View(this), LinearLayout.LayoutParams(1, dp(height)))
        }
        fun action(label: String, color: Int, onClick: () -> Unit) =
            Button(this).apply {
                text = label
                isAllCaps = false
                textSize = 15f
                setTextColor(Color.rgb(25, 18, 38))
                background = rounded(color, 14)
                setPadding(dp(12), dp(8), dp(12), dp(8))
                setOnClickListener { onClick() }
            }

        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(18), dp(18), dp(24))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(26, 17, 54), bg, Color.rgb(13, 17, 38)))
        }
        val hero = card().apply {
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.rgb(82, 43, 139), Color.rgb(43, 31, 82), Color.rgb(32, 29, 65)))
                .apply { cornerRadius = dp(20).toFloat() }
            addView(text("✦  LOA ASSISTANT", 25f, gold, true))
            gap(this, 6)
            addView(text("Помощник для события «Исследование руин»", 14f))
            gap(this, 12)
            addView(text("ВЕРСИЯ 0.5.0", 11f, Color.rgb(226, 211, 255), true))
        }
        page.addView(hero)
        gap(page, 14)

        val controls = card()
        controls.addView(text("Управление", 17f, gold, true))
        gap(controls, 6)
        controls.addView(text(
            "Открой игру. Для надёжной проверки сначала перейди на экран «Исследование руин», затем нажми «Старт».",
            13f, muted
        ))
        gap(controls, 14)
        controls.addView(action("▶  СТАРТ", gold) {
            val service = LoaAccessibilityService.instance
            if (service == null) {
                status.text = "Служба специальных возможностей выключена. Включи её ниже."
            } else {
                service.startRuinsRun()
                status.text = service.lastError
            }
        }.also { it.layoutParams = LinearLayout.LayoutParams(-1, dp(56)) })
        gap(controls, 9)
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        row.addView(action("■  Остановить", Color.rgb(232, 117, 129)) {
            LoaAccessibilityService.instance?.stopRuinsRun()
            status.text = "Автоматизация остановлена."
        }, LinearLayout.LayoutParams(0, dp(52), 1f))
        row.addView(View(this), LinearLayout.LayoutParams(dp(9), 1))
        row.addView(action("▣  Мини-панель", Color.rgb(190, 166, 255)) {
            openFloatingWindow()
        }, LinearLayout.LayoutParams(0, dp(52), 1f))
        controls.addView(row)
        page.addView(controls)
        gap(page, 12)

        val permissions = card()
        permissions.addView(text("Первый запуск", 17f, gold, true))
        gap(permissions, 6)
        permissions.addView(text(
            "1. Разреши службу LOA Assistant в специальных возможностях.\n" +
            "2. Разреши отображение поверх других приложений.\n" +
            "3. Открой игру и покажи экран события для настройки автоматизации.",
            13f, muted
        ))
        gap(permissions, 12)
        permissions.addView(action("Включить специальные возможности", Color.rgb(207, 190, 255)) {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }.also { it.layoutParams = LinearLayout.LayoutParams(-1, dp(50)) })
        gap(permissions, 8)
        permissions.addView(action("Разрешить плавающее окно", Color.rgb(207, 190, 255)) {
            if (!Settings.canDrawOverlays(this)) {
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            } else {
                Toast.makeText(this, "Разрешение уже включено", Toast.LENGTH_SHORT).show()
            }
        }.also { it.layoutParams = LinearLayout.LayoutParams(-1, dp(50)) })
        permissions.addView(action("Разрешить захват экрана", Color.rgb(255, 202, 92)) {
            requestScreenCapture()
        }.also { it.layoutParams = LinearLayout.LayoutParams(-1, dp(50)) })
        page.addView(permissions)
        gap(page, 12)

        status = text(
            if (LoaAccessibilityService.instance == null) "● СЛУЖБА НЕ ПОДКЛЮЧЕНА"
            else "● СЛУЖБА ПОДКЛЮЧЕНА",
            13f, gold
        )
        status.setPadding(dp(4), dp(8), dp(4), dp(8))
        page.addView(status)
        page.addView(text(
            "Режим «Исследование руин»: проверка экрана, последовательный сбор шести королевств, ожидание 8 секунд после каждого нажатия и получение общей награды. При любой ошибке бот останавливается.",
            11f, muted
        ))
        setContentView(ScrollView(this).apply {
            clipToPadding = false
            setPadding(0, 0, 0, dp(12))
            addView(page)
        })
    }

    private fun openFloatingWindow() {
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Сначала разреши отображение поверх других приложений", Toast.LENGTH_LONG).show()
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            return
        }
        startService(Intent(this, FloatingWidgetService::class.java))
        Toast.makeText(this, "Плавающая панель открыта", Toast.LENGTH_SHORT).show()
    }

    private fun rounded(color: Int, radius: Int) =
        GradientDrawable().apply { setColor(color); cornerRadius = dp(radius).toFloat() }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density + 0.5f).toInt()
}