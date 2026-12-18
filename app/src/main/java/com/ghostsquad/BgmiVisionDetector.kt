package com.ghostsquad

import android.content.Context
import android.graphics.Bitmap
import android.graphics.RectF
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.vision.objectdetector.ObjectDetector
import java.io.File
import java.net.URL
import java.security.MessageDigest

/**
 * Generic COCO baseline, not BGMI-trained. "person" boxes are candidate
 * enemy detections; vehicle/bench boxes are only possible cover objects.
 * Small/occluded enemies and game-specific cover require custom training.
 */
class BgmiVisionDetector(private val context: Context) {
    private var detector: ObjectDetector? = null

    fun initialize() {
        val model = File(context.filesDir, MODEL_NAME)
        if (!model.exists() || sha256(model) != MODEL_SHA256) {
            model.delete()
            URL(MODEL_URL).openStream().use { input -> model.outputStream().use { output -> input.copyTo(output) } }
            check(sha256(model) == MODEL_SHA256) { "Detector model checksum mismatch" }
        }
        detector = ObjectDetector.createFromFile(context, model)
    }

    fun detect(bitmap: Bitmap, originalWidth: Int, originalHeight: Int): List<ScreenDetection> {
        val active = detector ?: return emptyList()
        val scaled = Bitmap.createScaledBitmap(bitmap, 320, 320, true)
        val result = active.detect(BitmapImageBuilder(scaled).build())
        if (scaled !== bitmap) scaled.recycle()
        val sx = originalWidth / 320f
        val sy = originalHeight / 320f
        val found = mutableListOf<ScreenDetection>()
        result.detections().forEach { detection ->
            val category = detection.categories().firstOrNull() ?: return@forEach
            val name = category.categoryName().lowercase()
            val isPerson = name == "person"
            val possibleCover = name in COVER_CLASSES
            if (!isPerson && !possibleCover) return@forEach
            val b = detection.boundingBox()
            val score = category.score()
            // Reject weak and implausibly large detections. A generic COCO model
            // can mistake the game scene/HUD for one giant "person" box.
            val left = (b.left * sx).coerceIn(0f, originalWidth.toFloat())
            val top = (b.top * sy).coerceIn(0f, originalHeight.toFloat())
            val right = (b.right * sx).coerceIn(0f, originalWidth.toFloat())
            val bottom = (b.bottom * sy).coerceIn(0f, originalHeight.toFloat())
            val boxWidth = (right - left).coerceAtLeast(0f)
            val boxHeight = (bottom - top).coerceAtLeast(0f)
            val screenArea = originalWidth.toFloat() * originalHeight.toFloat()
            val boxAreaRatio = (boxWidth * boxHeight) / screenArea
            val minimumScore = if (isPerson) 0.65f else 0.60f
            if (score < minimumScore || boxWidth < originalWidth * 0.015f ||
                boxHeight < originalHeight * 0.015f || boxAreaRatio > 0.30f ||
                right <= left || bottom <= top) return@forEach
            found += ScreenDetection(
                RectF(left, top, right, bottom),
                if (isPerson) "PERSON?" else "POSSIBLE COVER",
                score, isPerson
            )
        }
        return found
    }

    fun close() { detector?.close(); detector = null }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val bytes = ByteArray(8192)
            while (true) { val count = input.read(bytes); if (count <= 0) break; digest.update(bytes, 0, count) }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    companion object {
        private const val MODEL_NAME = "efficientdet_lite0_int8.tflite"
        private const val MODEL_URL = "https://huggingface.co/litert-community/MediaPipe-ObjectDetector-EfficientDet-Lite0/resolve/main/efficientdet_lite0_int8.tflite"
        private const val MODEL_SHA256 = "0720bf247bd76e6594ea28fa9c6f7c5242be774818997dbbeffc4da460c723bb"
        private val COVER_CLASSES = setOf("car", "truck", "bus", "bench")
    }
}
