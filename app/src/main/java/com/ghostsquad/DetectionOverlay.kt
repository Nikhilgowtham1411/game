package com.ghostsquad

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.os.Build

data class ScreenDetection(val box: RectF, val label: String, val confidence: Float, val isEnemy: Boolean)

class DetectionOverlay(context: Context) : View(context) {
    private val red = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(255,65,75); style = Paint.Style.STROKE; strokeWidth = 5f }
    private val green = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(40,230,130); style = Paint.Style.STROKE; strokeWidth = 5f }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 28f; style = Paint.Style.FILL; isFakeBoldText = true }
    @Volatile private var detections: List<ScreenDetection> = emptyList()
    @Volatile private var sourceWidth = 1
    @Volatile private var sourceHeight = 1

    fun update(items: List<ScreenDetection>, width: Int, height: Int) {
        detections = items
        sourceWidth = width.coerceAtLeast(1)
        sourceHeight = height.coerceAtLeast(1)
        postInvalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val sx = width.toFloat() / sourceWidth
        val sy = height.toFloat() / sourceHeight
        detections.forEach { d ->
            val box = RectF(d.box.left*sx, d.box.top*sy, d.box.right*sx, d.box.bottom*sy)
            val paint = if (d.isEnemy) red else green
            canvas.drawRect(box, paint)
            text.color = paint.color
            canvas.drawText("${d.label} ${(d.confidence*100).toInt()}%", box.left, (box.top-8f).coerceAtLeast(28f), text)
        }
    }
}

class OverlayWindow(private val context: Context) {
    private val manager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private var view: DetectionOverlay? = null

    fun show() {
        if (view != null) return
        val overlay = DetectionOverlay(context)
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT, type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            android.graphics.PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START }
        try { manager.addView(overlay, params); view = overlay } catch (_: Exception) { view = null }
    }

    fun update(items: List<ScreenDetection>, width: Int, height: Int) { view?.update(items, width, height) }
    fun hide() { view?.let { try { manager.removeView(it) } catch (_: Exception) {} }; view = null }
}
