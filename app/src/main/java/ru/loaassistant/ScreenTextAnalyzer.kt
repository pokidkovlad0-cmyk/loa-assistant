package ru.loaassistant

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions

/**
 * On-device OCR for the current captured frame. It only reports text and bounds;
 * the automation must verify the expected screen before sending any gesture.
 */
object ScreenTextAnalyzer {
    data class Hit(val text: String, val left: Int, val top: Int, val right: Int, val bottom: Int) {
        val centerX: Float get() = (left + right) / 2f
        val centerY: Float get() = (top + bottom) / 2f
    }

    private val recognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    fun recognize(bitmap: Bitmap, onResult: (List<Hit>?, String?) -> Unit) {
        val image = InputImage.fromBitmap(bitmap, 0)
        recognizer.process(image)
            .addOnSuccessListener { result ->
                onResult(result.textBlocks.flatMap { block ->
                    block.lines.mapNotNull { line ->
                        val box = line.boundingBox ?: return@mapNotNull null
                        Hit(line.text.trim(), box.left, box.top, box.right, box.bottom)
                    }
                }, null)
            }
            .addOnFailureListener { error ->
                onResult(null, error.message ?: "OCR error")
            }
    }

    fun findExact(hits: List<Hit>, labels: Set<String>): Hit? {
        return hits.firstOrNull { hit ->
            normalize(hit.text) in labels.map(::normalize).toSet()
        }
    }

    fun normalize(value: String): String =
        value.lowercase().replace('ё', 'е').replace(Regex("[^\\p{L}\\p{N}?]+"), " ").trim()
}
