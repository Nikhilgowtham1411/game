package com.ghostsquad

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.provider.Settings
import android.speech.tts.TextToSpeech
import java.util.Locale

/**
 * User-consented screen capture + local COCO object detection.
 * The generic model flags candidate persons and possible vehicle/bench cover.
 * It is not a BGMI-trained model and can miss distant/occluded players.
 */
class ScreenCaptureService : Service() {
    private var projection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private var worker: HandlerThread? = null
    private var detector: BgmiVisionDetector? = null
    private var overlay: OverlayWindow? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var language = "English"
    private var voiceAlertsEnabled = true
    private var lastEnemyAlert = 0L
    private var lastCoverAlert = 0L
    private var lastFrameAt = 0L
    @Volatile private var modelReady = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopCapture()
            stopSelf()
            return START_NOT_STICKY
        }
        if (intent?.action != ACTION_START) return START_NOT_STICKY

        language = intent.getStringExtra(EXTRA_LANGUAGE) ?: "English"
        voiceAlertsEnabled = intent.getBooleanExtra(EXTRA_VOICE_ENABLED, true)
        createNotificationChannel()
        val notification = Notification.Builder(this, CHANNEL_ID)
            .setContentTitle("Ghost Squad vision assistant")
            .setContentText("Local screen analysis is active")
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        tts = TextToSpeech(this) { status ->
            ttsReady = status == TextToSpeech.SUCCESS
            if (ttsReady) setVoiceLanguage()
        }

        val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, 0)
        @Suppress("DEPRECATION")
        val resultData: Intent? = if (Build.VERSION.SDK_INT >= 33) {
            intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
        } else {
            intent.getParcelableExtra(EXTRA_RESULT_DATA)
        }
        if (resultData == null) {
            stopSelf()
            return START_NOT_STICKY
        }

        val manager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        projection = manager.getMediaProjection(resultCode, resultData)
        startCapture()
        return START_NOT_STICKY
    }

    private fun startCapture() {
        val metrics = resources.displayMetrics
        val width = metrics.widthPixels
        val height = metrics.heightPixels
        val density = metrics.densityDpi
        worker = HandlerThread("GhostSquadVision").also { it.start() }
        val handler = Handler(worker!!.looper)

        if (Settings.canDrawOverlays(this)) {
            overlay = OverlayWindow(this).also { it.show() }
        }

        detector = BgmiVisionDetector(this)
        handler.post {
            try {
                detector?.initialize()
                modelReady = true
                speak(if (language == "తెలుగు") "విజన్ మోడల్ సిద్ధంగా ఉంది" else "Vision model ready")
            } catch (e: Exception) {
                modelReady = false
                speak(if (language == "తెలుగు") "డిటెక్షన్ మోడల్ లోడ్ కాలేదు" else "Detection model could not be loaded")
            }
        }

        imageReader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2)
        imageReader!!.setOnImageAvailableListener({ reader ->
            val now = System.currentTimeMillis()
            if (now - lastFrameAt < FRAME_INTERVAL_MS) {
                reader.acquireLatestImage()?.close()
                return@setOnImageAvailableListener
            }
            lastFrameAt = now
            val image = reader.acquireLatestImage() ?: return@setOnImageAvailableListener
            image.use { frame ->
                if (!modelReady) return@use
                try {
                    val bitmap = imageToBitmap(frame) ?: return@use
                    val found = detector?.detect(bitmap, frame.width, frame.height).orEmpty()
                    bitmap.recycle()
                    overlay?.update(found, frame.width, frame.height)
                    val enemyCount = found.count { it.isEnemy }
                    val coverCount = found.count { !it.isEnemy }
                    if (enemyCount > 0 && now - lastEnemyAlert > ALERT_COOLDOWN_MS) {
                        lastEnemyAlert = now
                        speak(if (language == "తెలుగు") "ప్రత్యర్థి కనిపించే అవకాశం ఉంది" else "Possible enemy detected")
                    } else if (coverCount > 0 && now - lastCoverAlert > ALERT_COOLDOWN_MS) {
                        lastCoverAlert = now
                        speak(if (language == "తెలుగు") "కవర్ వస్తువు కనిపించింది" else "Possible cover object detected")
                    }
                } catch (_: Exception) {
                    // Skip malformed or transient frames; never stop the capture loop.
                }
            }
        }, handler)

        projection?.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() {
                stopCapture()
                stopSelf()
            }
        }, handler)

        virtualDisplay = projection?.createVirtualDisplay(
            "GhostSquadCapture", width, height, density,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            imageReader?.surface, null, handler
        )
    }

    private fun imageToBitmap(image: Image): Bitmap? {
        val plane = image.planes.firstOrNull() ?: return null
        val pixelStride = plane.pixelStride
        val rowStride = plane.rowStride
        val rowPadding = rowStride - pixelStride * image.width
        val padded = Bitmap.createBitmap(
            image.width + rowPadding / pixelStride, image.height, Bitmap.Config.ARGB_8888
        )
        val buffer = plane.buffer
        buffer.rewind()
        padded.copyPixelsFromBuffer(buffer)
        val cropped = Bitmap.createBitmap(padded, 0, 0, image.width, image.height)
        if (cropped !== padded) padded.recycle()
        return cropped
    }

    private fun setVoiceLanguage() {
        val locale = if (language == "తెలుగు") Locale("te", "IN") else Locale.US
        val result = tts?.setLanguage(locale)
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            tts?.setLanguage(Locale.getDefault())
        }
    }

    private fun speak(message: String) {
        if (voiceAlertsEnabled && ttsReady) {
            setVoiceLanguage()
            tts?.speak(message, TextToSpeech.QUEUE_ADD, null, "ghost-squad-alert-${System.currentTimeMillis()}")
        }
    }

    private fun stopCapture() {
        modelReady = false
        overlay?.hide()
        overlay = null
        imageReader?.setOnImageAvailableListener(null, null)
        imageReader?.close()
        imageReader = null
        virtualDisplay?.release()
        virtualDisplay = null
        projection?.stop()
        projection = null
        detector?.close()
        detector = null
        worker?.quitSafely()
        worker = null
        tts?.stop()
        tts?.shutdown()
        tts = null
        ttsReady = false
        if (Build.VERSION.SDK_INT >= 24) stopForeground(STOP_FOREGROUND_REMOVE) else stopForeground(true)
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, "Vision assistant", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    override fun onDestroy() {
        stopCapture()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.ghostsquad.action.START_CAPTURE"
        const val ACTION_STOP = "com.ghostsquad.action.STOP_CAPTURE"
        const val EXTRA_RESULT_CODE = "capture_result_code"
        const val EXTRA_RESULT_DATA = "capture_result_data"
        const val EXTRA_LANGUAGE = "capture_language"
        const val EXTRA_VOICE_ENABLED = "capture_voice_enabled"
        private const val CHANNEL_ID = "ghost_squad_capture"
        private const val NOTIFICATION_ID = 4102
        private const val FRAME_INTERVAL_MS = 600L
        private const val ALERT_COOLDOWN_MS = 5000L
    }
}
