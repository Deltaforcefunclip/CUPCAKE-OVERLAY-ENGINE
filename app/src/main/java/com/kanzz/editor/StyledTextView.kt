package com.kanzz.editor

import android.content.Context
import android.graphics.Bitmap
import cupcake.text.CupcakeText
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.util.AttributeSet
import android.widget.TextView

/**
 * TextView dua-pass untuk outline dan gradient. Properti style hanya memengaruhi
 * glyph; ukuran, posisi, rotasi, dan animasi tetap dikelola oleh TextView induk.
 */
class StyledTextView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = android.R.attr.textViewStyle
) : TextView(context, attrs, defStyleAttr) {

    var outlineWidthPx: Float = 0f
        set(value) { field = value.coerceIn(0f, 24f); invalidate() }
    var outlineColor: Int = android.graphics.Color.BLACK
        set(value) { field = value; invalidate() }
    var gradientEnabled: Boolean = false
        set(value) { field = value; invalidate() }
    var gradientStartColor: Int = android.graphics.Color.WHITE
        set(value) { field = value; invalidate() }
    var gradientEndColor: Int = 0xFF18D58A.toInt()
        set(value) { field = value; invalidate() }

    private var nativeEngineConfig: CupcakeText.ClipConfig? = null
    private var nativeEngineTimeSeconds: Double = 0.0
    private var nativeEngineBitmap: Bitmap? = null
    private val nativeEnginePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val nativeVisualBounds = RectF()

    fun getNativeVisualBounds(out: RectF): Boolean {
        if (nativeEngineConfig == null || nativeVisualBounds.isEmpty) return false
        out.set(nativeVisualBounds)
        return true
    }

    private fun updateNativeVisualBounds(bitmap: Bitmap) {
        var left = bitmap.width
        var top = bitmap.height
        var right = -1
        var bottom = -1
        val row = IntArray(bitmap.width)
        for (y in 0 until bitmap.height) {
            bitmap.getPixels(row, 0, bitmap.width, 0, y, bitmap.width, 1)
            for (x in row.indices) {
                if ((row[x] ushr 24) > 0) {
                    if (x < left) left = x
                    if (x > right) right = x
                    if (y < top) top = y
                    if (y > bottom) bottom = y
                }
            }
        }
        if (right >= left && bottom >= top) {
            nativeVisualBounds.set(
                left.toFloat() - width / 2f,
                top.toFloat() - height / 2f,
                right.toFloat() + 1f - width / 2f,
                bottom.toFloat() + 1f - height / 2f
            )
        } else nativeVisualBounds.setEmpty()
    }

    fun setNativeEnginePreview(config: CupcakeText.ClipConfig?, timeSeconds: Double) {
        nativeEngineConfig = config
        nativeEngineTimeSeconds = timeSeconds.coerceAtLeast(0.0)
        invalidate()
    }

    override fun onDraw(canvas: android.graphics.Canvas) {
        val engineConfig = nativeEngineConfig
        if (engineConfig != null && width > 1 && height > 1) {
            var bitmap = nativeEngineBitmap
            if (bitmap == null || bitmap.width != width || bitmap.height != height || bitmap.isRecycled) {
                bitmap?.takeUnless { it.isRecycled }?.recycle()
                bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                nativeEngineBitmap = bitmap
            }
            val scale = (minOf(width, height).toFloat() / 720f).coerceAtLeast(0.001f)
            val scaledConfig = engineConfig.copy(
                gaya = engineConfig.gaya.copy(
                    ukuran = (textSize / scale).coerceIn(1f, 4000f),
                    stroke = engineConfig.gaya.stroke.copy(
                        tebal = engineConfig.gaya.stroke.tebal / scale
                    )
                ),
                bayangan = engineConfig.bayangan.copy(
                    x = engineConfig.bayangan.x / scale,
                    y = engineConfig.bayangan.y / scale,
                    buram = engineConfig.bayangan.buram / scale,
                    ukuran = engineConfig.bayangan.ukuran / scale
                )
            )
            CupcakeText.render(bitmap, scaledConfig, nativeEngineTimeSeconds)
            updateNativeVisualBounds(bitmap)
            canvas.drawBitmap(bitmap, 0f, 0f, nativeEnginePaint)
            return
        }
        val textPaint = paint
        val originalColor = textPaint.color
        val originalStyle = textPaint.style
        val originalStrokeWidth = textPaint.strokeWidth
        val originalShader = textPaint.shader

        if (outlineWidthPx > 0f) {
            textPaint.shader = null
            textPaint.style = Paint.Style.STROKE
            textPaint.strokeJoin = Paint.Join.ROUND
            textPaint.strokeWidth = outlineWidthPx * 2f
            textPaint.color = outlineColor
            super.onDraw(canvas)
        }

        textPaint.style = Paint.Style.FILL
        textPaint.strokeWidth = originalStrokeWidth
        textPaint.color = originalColor
        textPaint.shader = if (gradientEnabled && width > 1) {
            LinearGradient(
                0f, 0f, width.toFloat(), 0f,
                gradientStartColor, gradientEndColor, Shader.TileMode.CLAMP
            )
        } else originalShader

        super.onDraw(canvas)

        textPaint.color = originalColor
        textPaint.style = originalStyle
        textPaint.strokeWidth = originalStrokeWidth
        textPaint.shader = originalShader
    }

    override fun onDetachedFromWindow() {
        nativeEngineBitmap?.takeUnless { it.isRecycled }?.recycle()
        nativeEngineBitmap = null
        super.onDetachedFromWindow()
    }
}
