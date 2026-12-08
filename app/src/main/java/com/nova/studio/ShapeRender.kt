package com.nova.studio

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import kotlin.math.cos
import kotlin.math.sin

/** Simple filled shapes, drawn as their own layer so they stay editable. */
object ShapeRender {

    val kinds = listOf("rect", "ellipse", "triangle", "star", "heart", "arrow", "bubble", "hexagon")

    fun label(kind: String): String = when (kind) {
        "rect" -> Ui.t("مربع", "Square")
        "ellipse" -> Ui.t("دايرة", "Circle")
        "triangle" -> Ui.t("مثلث", "Triangle")
        "star" -> Ui.t("نجمة", "Star")
        "heart" -> Ui.t("قلب", "Heart")
        "arrow" -> Ui.t("سهم", "Arrow")
        "bubble" -> Ui.t("فقاعة كلام", "Speech bubble")
        else -> Ui.t("سُدَاسي", "Hexagon")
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
            "heart" -> {
                val path = Path()
                val cx = w / 2f
                val top = h * 0.28f
                val bottom = h * 0.86f
                path.moveTo(cx, bottom)
                path.cubicTo(left, h * 0.52f, left, top, cx, h * 0.38f)
                path.cubicTo(right, top, right, h * 0.52f, cx, bottom)
                path.close()
                canvas.drawPath(path, paint)
            }
            "arrow" -> {
                val path = Path()
                path.moveTo(left, h * 0.4f)
                path.lineTo(w * 0.62f, h * 0.4f)
                path.lineTo(w * 0.62f, h * 0.24f)
                path.lineTo(right, h * 0.5f)
                path.lineTo(w * 0.62f, h * 0.76f)
                path.lineTo(w * 0.62f, h * 0.6f)
                path.lineTo(left, h * 0.6f)
                path.close()
                canvas.drawPath(path, paint)
            }
            "bubble" -> {
                val path = Path()
                val r = w * 0.1f
                path.addRoundRect(left, top, right, h * 0.72f, r, r, Path.Direction.CW)
                val tail = Path()
                tail.moveTo(w * 0.32f, h * 0.72f)
                tail.lineTo(w * 0.26f, h * 0.9f)
                tail.lineTo(w * 0.48f, h * 0.72f)
                tail.close()
                path.op(tail, Path.Op.UNION)
                canvas.drawPath(path, paint)
            }
            "hexagon" -> {
                val path = Path()
                val cx = w / 2f
                val cy = h / 2f
                val r = (w / 2f) - pad
                for (i in 0 until 6) {
                    val angle = Math.toRadians(-90.0 + i * 60.0)
                    val x = cx + (r * cos(angle)).toFloat()
                    val y = cy + (r * sin(angle)).toFloat()
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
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
