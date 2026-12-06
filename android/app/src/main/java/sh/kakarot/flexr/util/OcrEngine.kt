package sh.kakarot.flexr.util

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.SystemClock
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import sh.kakarot.flexr.domain.OcrClaimParser
import sh.kakarot.flexr.domain.OcrExtraction
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

object OcrEngine {
    private val recognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    suspend fun scanBitmap(bitmap: Bitmap): OcrExtraction {
        val started = SystemClock.elapsedRealtime()
        val image = InputImage.fromBitmap(bitmap, 0)
        val text = processImage(image)
        val elapsed = SystemClock.elapsedRealtime() - started
        return OcrClaimParser.parse(text, elapsed)
    }

    suspend fun scanUri(context: Context, uri: Uri): OcrExtraction {
        val started = SystemClock.elapsedRealtime()
        val image = InputImage.fromFilePath(context, uri)
        val text = processImage(image)
        val elapsed = SystemClock.elapsedRealtime() - started
        return OcrClaimParser.parse(text, elapsed)
    }

    private suspend fun processImage(image: InputImage): String =
        suspendCancellableCoroutine { cont ->
            recognizer.process(image)
                .addOnSuccessListener { result ->
                    if (cont.isActive) cont.resume(result.text)
                }
                .addOnFailureListener { exc ->
                    if (cont.isActive) cont.resumeWithException(exc)
                }
        }
}
