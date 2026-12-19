package ru.loaassistant

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent

class LoaAccessibilityService : AccessibilityService() {
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Распознавание экранов и управление событием будут добавлены после теста APK.
    }
    override fun onInterrupt() = Unit
}
