package ru.loaassistant

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Bitmap
import android.graphics.Path
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/**
 * One-task Ruins automation.
 *
 * The game screen is verified from the live captured frame (the /60 counter)
 * before any gesture. Each question-mark tap is followed by an 8 second wait
 * and a fresh-frame check that exactly one marker disappeared. Any mismatch
 * stops the run instead of guessing.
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
            lastError = "Задание уже выполняется."
            return false
        }
        val frame = ScreenCaptureService.latestBitmap
        if (frame == null || frame.isRecycled) {
            lastError = "Нет кадра экрана. Сначала разреши захват экрана Android."
            return false
        }
        running = true
        val token = ++analysisToken
        lastError = "Проверяю экран игры…"
        analyzeCurrentFrame(token) { bitmap, hits, error ->
            if (!isCurrent(token)) {
                bitmap?.recycle()
                return@analyzeCurrentFrame
            }
            if (error != null || bitmap == null || hits == null) {
                bitmap?.recycle()
                fail("Не удалось прочитать экран. Нажатия остановлены.")
                return@analyzeCurrentFrame
            }

            val inRuins = hasAttemptsCounter(hits)
            bitmap.recycle()
            if (!inRuins) {
                // Some games expose their buttons to Accessibility. Try the
                // semantic label first; if unavailable, stop and ask for manual
                // navigation rather than using guessed screen coordinates.
                val opened = clickAccessibleLabel(rootInActiveWindow, "исслед")
                if (opened) {
                    lastError = "Открываю исследование через доступную кнопку. Проверяю экран…"
                    handler.postDelayed({
                        if (isCurrent(token)) verifyRuinsScreen(token)
                    }, 1800)
                } else {
                    fail("Открой в игре «Исследование руин», затем нажми «Старт». Экран ещё не подтверждён.")
                }
                return@analyzeCurrentFrame
            }
            verifyRuinsScreen(token)
        }
        return true
    }

    private fun verifyRuinsScreen(token: Int) {
        if (!isCurrent(token)) return
        val bitmap = copyLatestFrame()
        if (bitmap == null) {
            fail("Не удалось получить свежий кадр экрана.")
            return
        }
        val targets = try { RuinsScreenDetector.findQuestionMarks(bitmap) }
        catch (_: Exception) {
            bitmap.recycle()
            fail("Ошибка поиска значков «?». Нажатия остановлены.")
            return
        }
        ScreenTextAnalyzer.recognize(bitmap) { hits, error ->
            bitmap.recycle()
            if (!isCurrent(token)) return@recognize
            if (error != null || hits == null || !hasAttemptsCounter(hits)) {
                fail("Не подтверждён экран «Исследование руин». Нажатия запрещены.")
                return@recognize
            }
            when (targets.size) {
                6 -> {
                    lastError = "Экран подтверждён. Найдено 6 королевств. Начинаю сбор…"
                    handler.postDelayed({ processNextKingdom(token, 6) }, 350)
                }
                0 -> collectAll(token)
                else -> fail("Распознано значков «?»: ${targets.size}/6. Нужна проверка кадра; остановлено.")
            }
        }
    }

    private fun processNextKingdom(token: Int, expectedCount: Int) {
        if (!isCurrent(token)) return
        if (expectedCount <= 0) {
            collectAll(token)
            return
        }
        val bitmap = copyLatestFrame()
        if (bitmap == null) {
            fail("Нет свежего кадра перед нажатием.")
            return
        }
        val targets = try { RuinsScreenDetector.findQuestionMarks(bitmap) }
        catch (_: Exception) {
            bitmap.recycle()
            fail("Ошибка распознавания королевств.")
            return
        }
        val width = bitmap.width
        val height = bitmap.height
        bitmap.recycle()

        if (targets.size != expectedCount) {
            fail("Ожидалось значков «?»: $expectedCount, найдено: ${targets.size}. Остановлено без нажатия.")
            return
        }

        val target = targets.first()
        lastError = "Королевств осталось: $expectedCount. Нажимаю найденный значок и жду 8 секунд…"
        tap(target.centerX, target.centerY, width, height) { success ->
            if (!isCurrent(token)) return@tap
            if (!success) {
                fail("Android не подтвердил нажатие. Остановлено.")
                return@tap
            }
            handler.postDelayed({
                if (!isCurrent(token)) return@postDelayed
                verifyAfterKingdomTap(token, expectedCount - 1)
            }, 8000)
        }
    }

    private fun verifyAfterKingdomTap(token: Int, expectedRemaining: Int) {
        if (!isCurrent(token)) return
        val bitmap = copyLatestFrame()
        if (bitmap == null) {
            fail("Не удалось проверить результат нажатия.")
            return
        }
        val count = try { RuinsScreenDetector.findQuestionMarks(bitmap).size }
        catch (_: Exception) { -1 }
        bitmap.recycle()
        if (count != expectedRemaining) {
            fail("После ожидания ожидалось королевств: $expectedRemaining, распознано: $count. Остановлено.")
            return
        }
        if (expectedRemaining == 0) collectAll(token)
        else processNextKingdom(token, expectedRemaining)
    }

    private fun collectAll(token: Int) {
        if (!isCurrent(token)) return
        val bitmap = copyLatestFrame()
        if (bitmap == null) {
            fail("Не удалось проверить кнопку «Получить все».")
            return
        }
        val button = RuinsScreenDetector.findCollectAllButton(bitmap)
        val width = bitmap.width
        val height = bitmap.height
        bitmap.recycle()
        if (button == null) {
            fail("Все значки обработаны, но кнопка «Получить все» не распознана. Остановлено.")
            return
        }
        lastError = "Все 6 королевств обработаны. Нажимаю найденную кнопку получения награды…"
        tap(button.centerX, button.centerY, width, height) { success ->
            if (!isCurrent(token)) return@tap
            if (!success) {
                fail("Не удалось нажать «Получить все».")
                return@tap
            }
            handler.postDelayed({ verifyRewardPopup(token) }, 1800)
        }
    }

    private fun verifyRewardPopup(token: Int) {
        if (!isCurrent(token)) return
        val bitmap = copyLatestFrame()
        if (bitmap == null) {
            fail("Награда нажата, но не удалось проверить окно результата.")
            return
        }
        ScreenTextAnalyzer.recognize(bitmap) { hits, error ->
            bitmap.recycle()
            if (!isCurrent(token)) return@recognize
            if (error != null || hits == null) {
                fail("Не удалось проверить окно награды. Закрой его вручную.")
                return@recognize
            }
            val rewardTitle = hits.firstOrNull {
                it.text.contains("congratulations", ignoreCase = true)
            }
            if (rewardTitle == null) {
                fail("Кнопка награды нажата. Окно не подтверждено; проверь игру вручную.")
                return@recognize
            }
            val frame = copyLatestFrame()
            if (frame == null) {
                fail("Окно награды найдено, но кадр недоступен.")
                return@recognize
            }
            val w = frame.width
            val h = frame.height
            frame.recycle()
            lastError = "Награда получена. Закрываю подтверждённое окно…"
            tap(rewardTitle.centerX, rewardTitle.centerY, w, h) { success ->
                if (!isCurrent(token)) return@tap
                if (!success) {
                    fail("Не удалось закрыть окно награды. Закрой его вручную.")
                    return@tap
                }
                handler.postDelayed({
                    if (!isCurrent(token)) return@postDelayed
                    val returned = performGlobalAction(GLOBAL_ACTION_BACK)
                    lastError = if (returned) {
                        "Задание «Исследование руин» завершено. Возврат назад выполнен."
                    } else {
                        "Награда закрыта. Вернись на главный экран вручную."
                    }
                    running = false
                }, 900)
            }
        }
    }

    private fun analyzeCurrentFrame(
        token: Int,
        callback: (Bitmap?, List<ScreenTextAnalyzer.Hit>?, String?) -> Unit
    ) {
        val bitmap = copyLatestFrame()
        if (bitmap == null) {
            callback(null, null, "no frame")
            return
        }
        ScreenTextAnalyzer.recognize(bitmap) { hits, error ->
            callback(bitmap, hits, error)
        }
    }

    private fun copyLatestFrame(): Bitmap? {
        val frame = ScreenCaptureService.latestBitmap ?: return null
        if (frame.isRecycled) return null
        return try { frame.copy(Bitmap.Config.ARGB_8888, false) } catch (_: Exception) { null }
    }

    private fun hasAttemptsCounter(hits: List<ScreenTextAnalyzer.Hit>): Boolean {
        val visible = hits.joinToString(" ") { it.text }
            .replace(" ", "").replace("O", "0").replace("o", "0")
        return Regex("(60|59|58|57|56|55|54|53|52|51|50)/60").containsMatchIn(visible)
    }

    private fun tap(x: Float, y: Float, width: Int, height: Int, callback: (Boolean) -> Unit) {
        if (x !in 0f..width.toFloat() || y !in 0f..height.toFloat()) {
            callback(false)
            return
        }
        val path = Path().apply { moveTo(x, y) }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 90))
            .build()
        val accepted = dispatchGesture(gesture, object : GestureResultCallback() {
            override fun onCompleted(gestureDescription: GestureDescription?) = callback(true)
            override fun onCancelled(gestureDescription: GestureDescription?) = callback(false)
        }, null)
        if (!accepted) callback(false)
    }

    private fun clickAccessibleLabel(root: AccessibilityNodeInfo?, fragment: String): Boolean {
        if (root == null) return false
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            val label = (node.text?.toString() ?: "") + " " + (node.contentDescription?.toString() ?: "")
            if (label.contains(fragment, ignoreCase = true) && node.isEnabled && node.isClickable) {
                return node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            }
            for (i in 0 until node.childCount) node.getChild(i)?.let(queue::addLast)
        }
        return false
    }

    private fun isCurrent(token: Int) = running && token == analysisToken

    private fun fail(message: String) {
        running = false
        analysisToken++
        handler.removeCallbacksAndMessages(null)
        lastError = message
    }

    fun stopRuinsRun() {
        running = false
        analysisToken++
        handler.removeCallbacksAndMessages(null)
        lastError = "Остановлено пользователем."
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
