package com.ghostsquad

import android.content.Context
import android.graphics.Bitmap
import android.graphics.RectF
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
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
        val buffer = model.inputStream().channel.use { channel ->
            channel.map(java.nio.channels.FileChannel.MapMode.READ_ONLY, 0, channel.size())
        }
        val base = BaseOptions.builder().setModelAssetBuffer(buffer).build()
        val options = ObjectDetector.ObjectDetectorOptions.builder()
            .setBaseOptions(base).setScoreThreshold(0.45f).setMaxResults(12).build()
        detector = ObjectDetector.createFromOptions(context, options)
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
            found += ScreenDetection(
                RectF(b.left*sx, b.top*sy, b.right*sx, b.bottom*sy),
                if (isPerson) "PERSON?" else "POSSIBLE COVER",
                category.score(), isPerson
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
