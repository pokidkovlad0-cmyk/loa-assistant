package ru.loaassistant

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {
    private lateinit var kingdoms: EditText
    private lateinit var questions: EditText
    private lateinit var collect: EditText
    private lateinit var reward: EditText
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("loa", MODE_PRIVATE)
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(22, 24, 22, 24)
        }
        fun label(value: String) {
            page.addView(TextView(this).apply { text = value; textSize = 15f; setPadding(0, 14, 0, 5) })
        }
        fun field(hintText: String, value: String, lines: Int = 1): EditText {
            val edit = EditText(this).apply {
                hint = hintText
                setText(value)
                textSize = 14f
                minLines = lines
                if (lines > 1) setSingleLine(false)
            }
            page.addView(edit, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            return edit
        }

        page.addView(TextView(this).apply {
            text = "LOA Assistant"
            textSize = 27f
            gravity = Gravity.CENTER
        })
        page.addView(TextView(this).apply {
            text = "Исследование руин · координатный режим"
            textSize = 16f
            gravity = Gravity.CENTER
            setPadding(0, 8, 0, 12)
        })
        val access = Button(this).apply {
            text = "1. Включить службу специальных возможностей"
            setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        }
        page.addView(access)

        label("2. Координаты 6 королевств на карте события (по одной строке x,y):")
        kingdoms = field("Например: 120,300", prefs.getString("kingdoms", "") ?: "", 6)
        label("3. Координаты 10 значков «?» внутри королевства (x,y, по одной строке):")
        questions = field("Укажи 10 строк x,y", prefs.getString("questions", "") ?: "", 10)
        label("4. Координаты кнопки «Получить все» (x,y):")
        collect = field("Например: 700,900", prefs.getString("collect", "") ?: "")
        label("5. Координаты центра окна награды для закрытия (x,y):")
        reward = field("Например: 400,500", prefs.getString("reward", "") ?: "")

        val save = Button(this).apply {
            text = "Сохранить координаты"
            setOnClickListener {
                prefs.edit().putString("kingdoms", kingdoms.text.toString())
                    .putString("questions", questions.text.toString())
                    .putString("collect", collect.text.toString())
                    .putString("reward", reward.text.toString()).apply()
                status.text = "Координаты сохранены."
            }
        }
        page.addView(save)
        val start = Button(this).apply {
            text = "ЗАПУСТИТЬ 6 КОРОЛЕВСТВ"
            setOnClickListener {
                prefs.edit().putString("kingdoms", kingdoms.text.toString())
                    .putString("questions", questions.text.toString())
                    .putString("collect", collect.text.toString())
                    .putString("reward", reward.text.toString()).apply()
                val service = LoaAccessibilityService.instance
                if (service == null) status.text = "Сначала включи службу специальных возможностей."
                else if (!service.startRuinsRun()) status.text = "Проверь координаты: нужно 6 королевств, 10 значков и две кнопки."
                else status.text = "Запущено. Не переключай приложение; остановка — кнопкой ниже."
            }
        }
        page.addView(start)
        page.addView(Button(this).apply {
            text = "ОСТАНОВИТЬ"
            setOnClickListener { LoaAccessibilityService.instance?.stopRuinsRun(); status.text = "Остановлено." }
        })
        status = TextView(this).apply {
            text = "Важно: игра должна быть открыта на карте «Исследование руин» в горизонтальном режиме. Координаты задаются в пикселях экрана."
            textSize = 14f
            setPadding(0, 14, 0, 14)
        }
        page.addView(status)
        val scroll = ScrollView(this).apply { addView(page) }
        setContentView(scroll)
    }
}
