package ru.loaassistant

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent

class LoaAccessibilityService : AccessibilityService() {
    private val handler = Handler(Looper.getMainLooper())
    @Volatile private var running = false
    private var kingdomPoints: List<Pair<Float, Float>> = emptyList()
    private var questionPoints: List<Pair<Float, Float>> = emptyList()
    private var collectPoint = Pair(0f, 0f)
    private var rewardPoint = Pair(0f, 0f)
    private var kingdomIndex = 0
    private var questionIndex = 0

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() { stopRuinsRun() }

    fun startRuinsRun(): Boolean {
        val prefs = getSharedPreferences("loa", MODE_PRIVATE)
        kingdomPoints = parsePoints(prefs.getString("kingdoms", "") ?: "")
        questionPoints = parsePoints(prefs.getString("questions", "") ?: "")
        val collect = parsePoint(prefs.getString("collect", "") ?: "") ?: return false
        val reward = parsePoint(prefs.getString("reward", "") ?: "") ?: return false
        if (kingdomPoints.size != 6 || questionPoints.size != 10) return false
        collectPoint = collect
        rewardPoint = reward
        running = true
        kingdomIndex = 0
        questionIndex = 0
        tapKingdom()
        return true
    }

    fun stopRuinsRun() {
        running = false
        handler.removeCallbacksAndMessages(null)
    }

    private fun tapKingdom() {
        if (!running) return
        if (kingdomIndex >= kingdomPoints.size) {
            performGlobalAction(GLOBAL_ACTION_BACK)
            running = false
            return
        }
        tap(kingdomPoints[kingdomIndex]) {
            questionIndex = 0
            handler.postDelayed({ tapQuestion() }, 1800)
        }
    }

    private fun tapQuestion() {
        if (!running) return
        if (questionIndex >= questionPoints.size) {
            handler.postDelayed({ tap(collectPoint) {
                handler.postDelayed({ tap(rewardPoint) {
                    handler.postDelayed({
                        performGlobalAction(GLOBAL_ACTION_BACK)
                        handler.postDelayed({
                            kingdomIndex++
                            tapKingdom()
                        }, 1400)
                    }, 1800)
                } }, 1800)
            } }, 300)
            return
        }
        tap(questionPoints[questionIndex]) {
            questionIndex++
            handler.postDelayed({ tapQuestion() }, 8000)
        }
    }

    private fun tap(point: Pair<Float, Float>, done: () -> Unit) {
        if (!running) return
        val path = Path().apply { moveTo(point.first, point.second) }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 100))
            .build()
        dispatchGesture(gesture, object : GestureResultCallback() {
            override fun onCompleted(gestureDescription: GestureDescription?) { if (running) done() }
            override fun onCancelled(gestureDescription: GestureDescription?) { stopRuinsRun() }
        }, null)
    }

    private fun parsePoints(raw: String): List<Pair<Float, Float>> =
        raw.lines().mapNotNull { parsePoint(it) }

    private fun parsePoint(raw: String): Pair<Float, Float>? {
        val parts = raw.trim().split(",", ";", " ")
            .filter { it.isNotBlank() }
        if (parts.size != 2) return null
        val x = parts[0].toFloatOrNull() ?: return null
        val y = parts[1].toFloatOrNull() ?: return null
        return Pair(x, y)
    }

    companion object {
        @Volatile var instance: LoaAccessibilityService? = null
            private set
    }
}
