package com.animo

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.MotionEvent
import android.view.View
import java.nio.ByteBuffer

/**
 * Drawing surface. All document state and rasterisation lives in the C++ core;
 * this view only maps touch coordinates and blits the composited frame buffer.
 */
class AnimoView(
    context: Context,
    private val handle: Long,
    private val colorProvider: () -> Int,
    private val sizeProvider: () -> Float,
    private val eraserProvider: () -> Boolean,
    private val eyeDropperProvider: () -> Boolean,
    private val onColorPicked: (Int) -> Unit,
    private val onStrokeEnd: () -> Unit
) : View(context) {

    private val docWidth = Native.width(handle)
    private val docHeight = Native.height(handle)
    private val bitmap = Bitmap.createBitmap(docWidth, docHeight, Bitmap.Config.ARGB_8888)
    private val buffer: ByteBuffer = Native.buffer(handle)

    private fun mapping(): FloatArray {
        val scale = minOf(width.toFloat() / docWidth, height.toFloat() / docHeight)
        return floatArrayOf(
            scale,
            (width - docWidth * scale) / 2f,
            (height - docHeight * scale) / 2f
        )
    }

    private fun toDocument(px: Float, py: Float): FloatArray {
        val m = mapping()
        return floatArrayOf((px - m[1]) / m[0], (py - m[2]) / m[0])
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        Native.render(handle)
        buffer.position(0)
        bitmap.copyPixelsFromBuffer(buffer)
        canvas.drawColor(android.graphics.Color.WHITE)
        val m = mapping()
        canvas.save()
        canvas.translate(m[1], m[2])
        canvas.scale(m[0], m[0])
        canvas.drawBitmap(bitmap, 0f, 0f, null)
        canvas.restore()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val p = toDocument(event.x, event.y)
                if (eyeDropperProvider()) {
                    Native.render(handle)
                    val x = p[0].toInt().coerceIn(0, docWidth - 1)
                    val y = p[1].toInt().coerceIn(0, docHeight - 1)
                    val i = (y * docWidth + x) * 4
                    buffer.position(i)
                    val a = buffer.get().toInt() and 0xFF
                    val r = buffer.get().toInt() and 0xFF
                    val g = buffer.get().toInt() and 0xFF
                    val b = buffer.get().toInt() and 0xFF
                    onColorPicked((a shl 24) or (r shl 16) or (g shl 8) or b)
                    invalidate()
                    return true
                }
                Native.beginStroke(handle, p[0], p[1], colorProvider(), sizeProvider(), eraserProvider())
            }
            MotionEvent.ACTION_MOVE -> {
                for (i in 0 until event.historySize) {
                    val p = toDocument(event.getX(i), event.getY(i))
                    Native.moveStroke(handle, p[0], p[1])
                }
                val p = toDocument(event.x, event.y)
                Native.moveStroke(handle, p[0], p[1])
            }
            MotionEvent.ACTION_UP -> {
                val p = toDocument(event.x, event.y)
                Native.moveStroke(handle, p[0], p[1])
                Native.endStroke(handle)
                onStrokeEnd()
            }
            MotionEvent.ACTION_CANCEL -> {
                Native.cancelStroke(handle)
                onStrokeEnd()
            }
        }
        invalidate()
        return true
    }
}
