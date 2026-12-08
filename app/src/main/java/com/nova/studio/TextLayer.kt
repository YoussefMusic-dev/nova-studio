package com.nova.studio

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface

/**
 * Renders a text layer to a bitmap with the platform text stack, which does Arabic
 * shaping and bidi on its own. The bitmap width is the layer width, so the layer's
 * scale means the same thing for text as it does for images.
 */
object TextRender {

    fun toBitmap(def: LayerDef, docW: Int, custom: Typeface? = null): Bitmap {
        val text = (def.text ?: "").ifEmpty { "نص" }
        val w = (def.scale.coerceIn(0.05f, 3f) * docW).toInt().coerceIn(32, 4096)
        val sizePx = (def.fontSize * docW).coerceIn(6f, 600f)
        val pad = sizePx * 0.15f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = sizePx
            color = def.color
            typeface = custom ?: if (def.bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            textAlign = Paint.Align.CENTER
            if (def.shadow) setShadowLayer(sizePx * 0.07f, sizePx * 0.03f, sizePx * 0.03f, 0xB3000000.toInt())
            if (def.glow) setShadowLayer(sizePx * 0.22f, 0f, 0f, def.glowColor)
        }
        val lines = wrap(text, paint, w - 2 * pad)
        val lineH = sizePx * def.lineSpacing.coerceIn(0.8f, 3f)
        val h = (lines.size * lineH + pad * 2).toInt().coerceIn(1, 8192)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        if (def.gradient) {
            paint.shader = LinearGradient(
                0f, 0f, 0f, h.toFloat(), def.color, def.gradientEnd, Shader.TileMode.CLAMP
            )
        }
        val stroke = if (def.outline) {
            Paint(paint).apply {
                style = Paint.Style.STROKE
                strokeWidth = sizePx * 0.07f
                color = def.outlineColor
                shader = null
                clearShadowLayer()
            }
        } else null
        var y = pad + sizePx
        for (line in lines) {
            if (stroke != null) canvas.drawText(line, w / 2f, y, stroke)
            canvas.drawText(line, w / 2f, y, paint)
            y += lineH
        }
        return bmp
    }

    private fun wrap(text: String, paint: Paint, maxWidth: Float): List<String> {
        val out = ArrayList<String>()
        for (para in text.split("\n")) {
            if (para.isEmpty()) {
                out.add("")
                continue
            }
            val words = para.split(" ")
            var line = StringBuilder()
            for (word in words) {
                val candidate = if (line.isEmpty()) word else "$line $word"
                if (paint.measureText(candidate) <= maxWidth || line.isEmpty()) {
                    line = StringBuilder(candidate)
                } else {
                    out.add(line.toString())
                    line = StringBuilder(word)
                }
            }
            out.add(line.toString())
        }
        return if (out.isEmpty()) listOf("") else out
    }
}
