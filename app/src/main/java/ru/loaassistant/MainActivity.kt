package ru.loaassistant

import android.app.Activity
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
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private lateinit var kingdoms: EditText
    private lateinit var questions: EditText
    private lateinit var collect: EditText
    private lateinit var reward: EditText
    private lateinit var status: TextView
    private val bg = Color.rgb(15, 12, 31)
    private val panel = Color.rgb(31, 25, 55)
    private val muted = Color.rgb(185, 176, 211)
    private val gold = Color.rgb(255, 202, 92)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        val prefs = getSharedPreferences("loa", MODE_PRIVATE)
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(18), dp(18), dp(26))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(26, 17, 54), bg, Color.rgb(13, 17, 38)))
        }
        fun text(value: String, size: Float, color: Int = Color.WHITE, bold: Boolean = false) = TextView(this).apply {
            text = value; textSize = size; setTextColor(color)
            if (bold) setTypeface(null, Typeface.BOLD)
        }
        fun card() = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = rounded(panel, 18)
        }
        fun title(value: String) = text(value, 16f, gold, true)
        fun field(hintText: String, value: String, lines: Int = 1) = EditText(this).apply {
            hint = hintText; setText(value); textSize = 14f; setTextColor(Color.WHITE)
            setHintTextColor(muted); setPadding(dp(12), dp(8), dp(12), dp(8))
            minLines = lines; if (lines > 1) setSingleLine(false)
            background = rounded(Color.rgb(20, 17, 39), 12)
        }
        fun gap(parent: LinearLayout, height: Int = 10) { parent.addView(View(this), LinearLayout.LayoutParams(1, dp(height))) }
        fun action(label: String, color: Int, onClick: () -> Unit) = Button(this).apply {
            text = label; isAllCaps = false; textSize = 14f; setTextColor(Color.rgb(25, 18, 38))
            background = rounded(color, 14); setPadding(dp(10), dp(4), dp(10), dp(4))
            setOnClickListener { onClick() }
        }

        val hero = card().apply {
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.rgb(82, 43, 139), Color.rgb(43, 31, 82), Color.rgb(32, 29, 65))).apply { cornerRadius = dp(20).toFloat() }
            addView(text("✦  LOA ASSISTANT", 25f, gold, true))
            gap(this, 5)
            addView(text("Умный помощник для события «Исследование руин»", 13f))
            gap(this, 12)
            addView(text("CONTROL CENTER  •  ВЕРСИЯ 0.3.0", 11f, Color.rgb(226, 211, 255), true))
        }
        page.addView(hero)
        gap(page, 14)

        val quick = card()
        quick.addView(title("Быстрый запуск"))
        gap(quick, 5)
        quick.addView(text("Запусти событие из игры или управляй им через компактную панель поверх экрана. Перед запуском проверь координаты.", 13f, muted))
        gap(quick, 12)
        quick.addView(action("▶  ЗАПУСТИТЬ АВТОМАТИЗАЦИЮ", gold) {
            save(prefs)
            val service = LoaAccessibilityService.instance
            if (service == null) status.text = "Сначала включи службу специальных возможностей."
            else if (!service.startRuinsRun()) status.text = "Проверь координаты: нужно 6 королевств, 10 значков и две кнопки."
            else status.text = "Автоматизация запущена. Остановить можно здесь или в плавающем окне."
        }.also { it.layoutParams = LinearLayout.LayoutParams(-1, dp(52)) })
        gap(quick, 8)
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        row.addView(action("■  Остановить", Color.rgb(232, 117, 129)) {
            LoaAccessibilityService.instance?.stopRuinsRun(); status.text = "Автоматизация остановлена."
        }, LinearLayout.LayoutParams(0, dp(48), 1f))
        row.addView(View(this), LinearLayout.LayoutParams(dp(8), 1))
        row.addView(action("▣  Открыть мини-панель", Color.rgb(190, 166, 255)) { openFloatingWindow() }, LinearLayout.LayoutParams(0, dp(48), 1f))
        quick.addView(row)
        page.addView(quick)
        gap(page, 12)

        val setup = card()
        setup.addView(title("Настройка координат"))
        gap(setup, 4)
        setup.addView(text("Координаты указываются в пикселях экрана игры (альбомная ориентация).", 12f, muted))
        gap(setup, 8)
        setup.addView(text("1. Точки входа в 6 королевств · x,y по одной строке", 13f, Color.WHITE, true))
        kingdoms = field("Например: 120,300", prefs.getString("kingdoms", "") ?: "", 6)
        setup.addView(kingdoms, LinearLayout.LayoutParams(-1, dp(116)))
        gap(setup, 10)
        setup.addView(text("2. 10 значков «?» внутри королевства · x,y", 13f, Color.WHITE, true))
        questions = field("Одна пара координат на строку", prefs.getString("questions", "") ?: "", 10)
        setup.addView(questions, LinearLayout.LayoutParams(-1, dp(174)))
        gap(setup, 10)
        setup.addView(text("3. Кнопка «Получить все» · x,y", 13f, Color.WHITE, true))
        collect = field("Например: 700,900", prefs.getString("collect", "") ?: "")
        setup.addView(collect, LinearLayout.LayoutParams(-1, dp(50)))
        gap(setup, 10)
        setup.addView(text("4. Центр окна награды · x,y", 13f, Color.WHITE, true))
        reward = field("Например: 400,500", prefs.getString("reward", "") ?: "")
        setup.addView(reward, LinearLayout.LayoutParams(-1, dp(50)))
        gap(setup, 12)
        setup.addView(action("Сохранить координаты", Color.rgb(207, 190, 255)) {
            save(prefs); status.text = "Координаты сохранены."
        }.also { it.layoutParams = LinearLayout.LayoutParams(-1, dp(48)) })
        page.addView(setup)
        gap(page, 12)

        val permissions = card()
        permissions.addView(title("Разрешения"))
        gap(permissions, 6)
        permissions.addView(action("Включить службу специальных возможностей", Color.rgb(207, 190, 255)) {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }.also { it.layoutParams = LinearLayout.LayoutParams(-1, dp(48)) })
        gap(permissions, 8)
        permissions.addView(text("Разреши отображение поверх других приложений, чтобы пользоваться мини-панелью прямо во время игры. Её можно перетаскивать за надпись LOA.", 12f, muted))
        page.addView(permissions)
        gap(page, 12)

        status = text("● ГОТОВ К РАБОТЕ  ·  Сначала откалибруй координаты и проверь одно королевство.", 13f, gold)
        status.setPadding(dp(4), dp(6), dp(4), dp(8))
        page.addView(status)
        page.addView(text("Важно: управление выполняется по координатам, распознавания элементов пока нет. Во время теста следи за экраном игры.", 11f, muted))
        setContentView(ScrollView(this).apply { clipToPadding = false; setPadding(0, 0, 0, dp(12)); addView(page) })
    }

    private fun save(prefs: android.content.SharedPreferences) {
        prefs.edit().putString("kingdoms", kingdoms.text.toString())
            .putString("questions", questions.text.toString())
            .putString("collect", collect.text.toString())
            .putString("reward", reward.text.toString()).apply()
    }

    private fun openFloatingWindow() {
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Разреши отображение поверх других приложений", Toast.LENGTH_LONG).show()
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            return
        }
        save(getSharedPreferences("loa", MODE_PRIVATE))
        startService(Intent(this, FloatingWidgetService::class.java))
        Toast.makeText(this, "Плавающая панель открыта поверх игры", Toast.LENGTH_SHORT).show()
    }

    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply { setColor(color); cornerRadius = dp(radius).toFloat() }
    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}