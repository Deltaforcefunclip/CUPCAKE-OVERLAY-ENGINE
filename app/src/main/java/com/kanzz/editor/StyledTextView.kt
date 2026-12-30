package com.kanzz.editor

import android.content.Context
import android.graphics.LinearGradient
import android.graphics.Paint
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

    override fun onDraw(canvas: android.graphics.Canvas) {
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
}
