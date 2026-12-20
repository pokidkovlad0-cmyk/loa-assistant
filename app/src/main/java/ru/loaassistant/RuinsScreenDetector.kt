package ru.loaassistant

import android.graphics.Bitmap
import android.graphics.Color
import kotlin.math.abs

/**
 * Finds bright yellow question-mark glyphs on the Ruins map.
 *
 * This is a candidate detector, not a click authorization by itself:
 * callers must first verify the "Исследование руин" screen with OCR and
 * must stop if the expected number of candidates is not found.
 */
object RuinsScreenDetector {
    data class Target(val centerX: Float, val centerY: Float, val width: Int, val height: Int)

    fun findQuestionMarks(bitmap: Bitmap): List<Target> {
        val width = bitmap.width
        val height = bitmap.height
        if (width < 200 || height < 120) return emptyList()

        // Ignore the top HUD and lower navigation strip. The six kingdoms
        // occupy the central/lower map area in the supplied reference image.
        val left = (width * 0.08f).toInt()
        val right = (width * 0.96f).toInt()
        val top = (height * 0.12f).toInt()
        val bottom = (height * 0.82f).toInt()
        val step = 2
        val cols = ((right - left) / step).coerceAtLeast(1)
        val rows = ((bottom - top) / step).coerceAtLeast(1)
        val mask = BooleanArray(cols * rows)

        for (gy in 0 until rows) {
            val y = top + gy * step
            for (gx in 0 until cols) {
                val x = left + gx * step
                val pixel = bitmap.getPixel(x, y)
                val hsv = FloatArray(3)
                Color.colorToHSV(pixel, hsv)
                // Yellow glyphs: hue around yellow, bright and saturated.
                mask[gy * cols + gx] =
                    hsv[0] in 38f..68f && hsv[1] >= 0.52f && hsv[2] >= 0.72f
            }
        }

        val seen = BooleanArray(mask.size)
        val components = ArrayList<Rect>()
        val queue = IntArray(mask.size)
        for (index in mask.indices) {
            if (!mask[index] || seen[index]) continue
            var head = 0
            var tail = 0
            queue[tail++] = index
            seen[index] = true
            var minX = Int.MAX_VALUE
            var minY = Int.MAX_VALUE
            var maxX = Int.MIN_VALUE
            var maxY = Int.MIN_VALUE
            var count = 0
            while (head < tail) {
                val current = queue[head++]
                val x = current % cols
                val y = current / cols
                minX = minOf(minX, x); maxX = maxOf(maxX, x)
                minY = minOf(minY, y); maxY = maxOf(maxY, y)
                count++
                val neighbors = intArrayOf(
                    if (x > 0) current - 1 else -1,
                    if (x + 1 < cols) current + 1 else -1,
                    if (y > 0) current - cols else -1,
                    if (y + 1 < rows) current + cols else -1
                )
                for (next in neighbors) {
                    if (next >= 0 && mask[next] && !seen[next]) {
                        seen[next] = true
                        queue[tail++] = next
                    }
                }
            }
            val w = maxX - minX + 1
            val h = maxY - minY + 1
            if (count >= 5 && w in 2..24 && h in 3..30) {
                components += Rect(minX * step + left, minY * step + top,
                    maxX * step + left, maxY * step + top)
            }
        }

        // Join the detached dot and curved body of a question mark.
        val merged = ArrayList<Rect>()
        for (candidate in components.sortedBy { it.top }) {
            val match = merged.firstOrNull {
                abs(it.centerX - candidate.centerX) <= 12 &&
                    candidate.top - it.bottom in -3..18
            }
            if (match == null) merged += candidate
            else {
                match.left = minOf(match.left, candidate.left)
                match.top = minOf(match.top, candidate.top)
                match.right = maxOf(match.right, candidate.right)
                match.bottom = maxOf(match.bottom, candidate.bottom)
            }
        }

        return merged
            .filter { it.width in 4..34 && it.height in 8..42 }
            .sortedWith(compareBy<Rect> { it.centerY }.thenBy { it.centerX })
            .map { Target(it.centerX, it.centerY, it.width, it.height) }
    }

    private data class Rect(var left: Int, var top: Int, var right: Int, var bottom: Int) {
        val width get() = right - left + 1
        val height get() = bottom - top + 1
        val centerX get() = (left + right) / 2f
        val centerY get() = (top + bottom) / 2f
    }
}
