package com.kanzz.editor

import android.content.Context
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import androidx.appcompat.widget.AppCompatTextView

/** TextView preview dengan pass stroke, fill/gradient, dan shadow. */
class StyledTextView(context: Context) : AppCompatTextView(context) {
    var strokeWidthPx: Float = 0f
    var strokeColor: Int = Color.BLACK
    var gradientEnabled: Boolean = false
    var gradientStartColor: Int = Color.WHITE
    var gradientEndColor: Int = Color.rgb(24, 213, 138)
    var shadowRadiusPx: Float = 3f
    var shadowColor: Int = Color.BLACK

    override fun onDraw(canvas: android.graphics.Canvas) {
        val fillColor = currentTextColor
        val p = paint
        val oldStyle = p.style
        val oldStroke = p.strokeWidth
        val oldShader = p.shader
        if (strokeWidthPx > 0f) {
            setTextColor(strokeColor)
            p.shader = null
            p.style = Paint.Style.STROKE
            p.strokeWidth = strokeWidthPx
            p.strokeJoin = Paint.Join.ROUND
            p.clearShadowLayer()
            super.onDraw(canvas)
        }
        setTextColor(fillColor)
        p.style = Paint.Style.FILL
        p.strokeWidth = oldStroke
        p.shader = if (gradientEnabled && width > 1) {
            LinearGradient(0f, 0f, width.toFloat(), 0f,
                gradientStartColor, gradientEndColor, Shader.TileMode.CLAMP)
        } else null
        if (shadowRadiusPx > 0f) p.setShadowLayer(
            shadowRadiusPx, shadowRadiusPx / 3f, shadowRadiusPx * 2f / 3f, shadowColor
        )
        else p.clearShadowLayer()
        super.onDraw(canvas)
        p.style = oldStyle
        p.strokeWidth = oldStroke
        p.shader = oldShader
        setTextColor(fillColor)
    }
}
