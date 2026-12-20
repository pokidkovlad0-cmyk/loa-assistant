package ru.loaassistant

import android.accessibilityservice.AccessibilityService
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent

/**
 * Fail-closed Ruins calibration stage.
 * Start checks the live frame and OCR but sends no gestures until visual
 * candidates have been calibrated against real device screenshots.
 */
class LoaAccessibilityService : AccessibilityService() {
    @Volatile var lastError: String = "Служба подключена. Ожидаю захват экрана."
        private set
    @Volatile private var running = false
    private val handler = Handler(Looper.getMainLooper())
    private var analysisToken = 0

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        lastError = "Служба специальных возможностей подключена."
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() {
        stopRuinsRun()
        lastError = "Android прервал работу службы."
    }

    fun startRuinsRun(): Boolean {
        if (running) {
            lastError = "Проверка уже выполняется."
            return false
        }

        val frame = ScreenCaptureService.latestBitmap
        if (frame == null || frame.isRecycled) {
            lastError = "Нет кадра экрана. Сначала разреши захват экрана Android."
            return false
        }

        val snapshot = try {
            frame.copy(Bitmap.Config.ARGB_8888, false)
        } catch (_: Exception) {
            null
        }
        if (snapshot == null) {
            lastError = "Не удалось получить кадр. Повтори захват экрана."
            return false
        }

        running = true
        val token = ++analysisToken
        lastError = "Проверяю экран и ищу значки «?»…"

        val candidates = try {
            RuinsScreenDetector.findQuestionMarks(snapshot)
        } catch (_: Exception) {
            snapshot.recycle()
            running = false
            lastError = "Ошибка анализа изображения. Нажатия не выполнялись."
            return false
        }

        ScreenTextAnalyzer.recognize(snapshot) { hits, error ->
            snapshot.recycle()
            if (!running || token != analysisToken) return@recognize
            running = false

            if (error != null || hits == null) {
                lastError = "Не удалось распознать текст экрана. Нажатия не выполнялись."
                return@recognize
            }

            val visibleText = hits.joinToString(" ") { it.text }
                .replace(" ", "")
                .replace("O", "0")
                .replace("o", "0")
            val attemptsFound = Regex("(60|59|58|57|56|55|54|53|52|51|50)/60")
                .containsMatchIn(visibleText)

            lastError = when {
                !attemptsFound ->
                    "Экран не подтверждён: счётчик попыток /60 не найден. Нажатия запрещены."
                candidates.size != 6 ->
                    "Счётчик найден, но детектор видит значков-кандидатов: ${candidates.size}/6. Нужна калибровка; нажатия запрещены."
                else ->
                    "Найден экран-кандидат и 6 значков «?». Проверка завершена; позиции нужно подтвердить, нажатия не выполнялись."
            }
        }
        return true
    }

    fun stopRuinsRun() {
        running = false
        analysisToken++
        handler.removeCallbacksAndMessages(null)
        lastError = "Проверка остановлена."
    }

    override fun onDestroy() {
        stopRuinsRun()
        instance = null
        super.onDestroy()
    }

    companion object {
        @Volatile var instance: LoaAccessibilityService? = null
            private set
    }
}
