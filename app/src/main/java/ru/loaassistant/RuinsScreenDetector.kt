package ru.loaassistant

import android.graphics.Bitmap
import android.graphics.Color
import kotlin.math.abs

/**
 * Image-based candidates for the six Ruins question marks and the green
 * "Получить все" button. Coordinates are always derived from the live frame.
 */
object RuinsScreenDetector {
    data class Target(val centerX: Float, val centerY: Float, val width: Int, val height: Int)
    private data class Rect(var left: Int, var top: Int, var right: Int, var bottom: Int) {
        val width get() = right - left + 1
        val height get() = bottom - top + 1
        val centerX get() = (left + right) / 2f
        val centerY get() = (top + bottom) / 2f
    }

    fun findQuestionMarks(bitmap: Bitmap): List<Target> =
        findColorComponents(bitmap, 38f, 68f, 0.52f, 0.72f, 0.12f, 0.82f)
            .filter { it.width in 4..42 && it.height in 8..48 }
            .sortedWith(compareBy<Rect> { it.centerY }.thenBy { it.centerX })
            .map { Target(it.centerX, it.centerY, it.width, it.height) }

    fun findCollectAllButton(bitmap: Bitmap): Target? {
        val candidates = findColorComponents(
            bitmap, 82f, 165f, 0.28f, 0.38f, 0.72f, 0.99f
        ).filter {
            it.width >= bitmap.width * 0.075f &&
                it.height >= bitmap.height * 0.025f &&
                it.width <= bitmap.width * 0.55f &&
                it.height <= bitmap.height * 0.16f
        }
        val best = candidates.maxByOrNull { it.width * it.height } ?: return null
        return Target(best.centerX, best.centerY, best.width, best.height)
    }

    private fun findColorComponents(
        bitmap: Bitmap,
        minHue: Float,
        maxHue: Float,
        minSaturation: Float,
        minValue: Float,
        topFraction: Float,
        bottomFraction: Float
    ): List<Rect> {
        val width = bitmap.width
        val height = bitmap.height
        if (width < 200 || height < 120) return emptyList()

        val left = (width * 0.06f).toInt()
        val right = (width * 0.97f).toInt()
        val top = (height * topFraction).toInt()
        val bottom = (height * bottomFraction).toInt()
        val step = 2
        val cols = ((right - left) / step).coerceAtLeast(1)
        val rows = ((bottom - top) / step).coerceAtLeast(1)
        val mask = BooleanArray(cols * rows)
        val hsv = FloatArray(3)

        for (gy in 0 until rows) {
            val y = top + gy * step
            for (gx in 0 until cols) {
                val x = left + gx * step
                Color.colorToHSV(bitmap.getPixel(x, y), hsv)
                mask[gy * cols + gx] =
                    hsv[0] in minHue..maxHue &&
                    hsv[1] >= minSaturation &&
                    hsv[2] >= minValue
            }
        }

        val seen = BooleanArray(mask.size)
        val queue = IntArray(mask.size)
        val components = ArrayList<Rect>()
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
            if (count >= 5 && w in 2..120 && h in 3..60) {
                components += Rect(
                    minX * step + left, minY * step + top,
                    maxX * step + left, maxY * step + top
                )
            }
        }

        // Join detached dot/body parts of the same question mark.
        val merged = ArrayList<Rect>()
        for (candidate in components.sortedBy { it.top }) {
            val match = merged.firstOrNull {
                abs(it.centerX - candidate.centerX) <= 20 &&
                    candidate.top - it.bottom in -4..24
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
    }
}
