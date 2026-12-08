package com.nova.studio

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import kotlin.math.cos
import kotlin.math.sin

/** Simple filled shapes, drawn as their own layer so they stay editable. */
object ShapeRender {

    val kinds = listOf("rect", "ellipse", "triangle", "star")

    fun label(kind: String): String = when (kind) {
        "rect" -> Ui.t("مربع", "Square")
        "ellipse" -> Ui.t("دايرة", "Circle")
        "triangle" -> Ui.t("مثلث", "Triangle")
        else -> Ui.t("نجمة", "Star")
    }

    fun toBitmap(def: LayerDef, docW: Int): Bitmap {
        val w = (def.scale.coerceIn(0.05f, 3f) * docW).toInt().coerceIn(16, 4096)
        val h = w
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = def.color
            style = Paint.Style.FILL
        }
        val pad = w * 0.04f
        val left = pad
        val top = pad
        val right = w - pad
        val bottom = h - pad
        when (def.shape) {
            "rect" -> canvas.drawRect(left, top, right, bottom, paint)
            "ellipse" -> canvas.drawOval(left, top, right, bottom, paint)
            "triangle" -> {
                val path = Path()
                path.moveTo(w / 2f, top)
                path.lineTo(right, bottom)
                path.lineTo(left, bottom)
                path.close()
                canvas.drawPath(path, paint)
            }
            else -> {
                val path = Path()
                val cx = w / 2f
                val cy = h / 2f
                val outer = (w / 2f) - pad
                val inner = outer * 0.42f
                for (i in 0 until 10) {
                    val r = if (i % 2 == 0) outer else inner
                    val angle = Math.toRadians(-90.0 + i * 36.0)
                    val x = cx + (r * cos(angle)).toFloat()
                    val y = cy + (r * sin(angle)).toFloat()
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
                canvas.drawPath(path, paint)
            }
        }
        return bmp
    }
}
