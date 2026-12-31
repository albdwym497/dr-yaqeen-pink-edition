package com.dryaqeen.app.core.ai

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

data class OcrExtractionResult(
    val extractedText: String,
    val noteAr: String,
)

/**
 * Local on-device OCR engine using bundled ML Kit Text Recognition (Latin script).
 * Works 100% offline with zero Play Services download wait.
 *
 * Technical constraint honestly documented:
 * ML Kit v2 does not ship an Arabic script OCR model. Arabic text embedded in vector PDFs,
 * DOCX, or PPTX is extracted natively by DocumentProcessor; for scanned Arabic images,
 * the cropped snippet image can be sent directly to Gemini Vision after user consent.
 */
@Singleton
class OcrEngine @Inject constructor() {
    private val latinRecognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    suspend fun extractTextOffline(bitmap: Bitmap): OcrExtractionResult {
        return runCatching {
            val image = InputImage.fromBitmap(bitmap, 0)
            val visionText = latinRecognizer.process(image).await()
            val cleaned = visionText.text.trim()
            if (cleaned.isNotEmpty()) {
                OcrExtractionResult(
                    extractedText = cleaned,
                    noteAr = "تم استخراج النص الإنجليزي/اللاتيني محلياً دون إنترنت عبر ML Kit.",
                )
            } else {
                OcrExtractionResult(
                    extractedText = "",
                    noteAr = "لم يُعثر على نص لاتيني واضح. ملاحظة: نموذج OCR المحلي لا يدعم النص العربي الممسوح ضوئياً؛ يمكنك إرسال القصاصة المصوّرة مباشرة إلى Gemini بعد موافقتك.",
                )
            }
        }.getOrElse {
            OcrExtractionResult(
                extractedText = "",
                noteAr = "تعذر تشغيل OCR المحلي؛ يمكنك إرسال القصاصة المصوّرة مباشرة إلى Gemini بعد موافقتك.",
            )
        }
    }
}
