package com.nova.studio

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path

/**
 * Background patterns drawn at document size. Every pattern is generated from
 * the layer colour, so it recolours like any other layer and stays crisp at any
 * export size instead of being a stretched bitmap.
 */
object Patterns {

    val kinds = listOf("dots", "stripes", "checks", "waves", "grid", "confetti", "rings", "diagonals")

    fun label(kind: String): String = when (kind) {
        "dots" -> Ui.t("نقاط", "Dots")
        "stripes" -> Ui.t("خطوط", "Stripes")
        "checks" -> Ui.t("مربعات", "Checks")
        "waves" -> Ui.t("موج", "Waves")
        "grid" -> Ui.t("شبكة", "Grid")
        "confetti" -> Ui.t("قصاصات", "Confetti")
        "rings" -> Ui.t("حلقات", "Rings")
        else -> Ui.t("خطوط مائلة", "Diagonals")
    }

    fun toBitmap(def: LayerDef, docW: Int, docH: Int): Bitmap {
        val w = docW.coerceAtLeast(1)
        val h = docH.coerceAtLeast(1)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = def.color }
        val unit = minOf(w, h) / 20f
        when (def.pattern) {
            "dots" -> {
                var y = unit * 0.5f
                var row = 0
                while (y < h + unit) {
                    var x = if (row % 2 == 0) unit * 0.5f else unit
                    while (x < w + unit) {
                        canvas.drawCircle(x, y, unit * 0.18f, paint)
                        x += unit
                    }
                    y += unit * 0.8f
                    row++
                }
            }
            "stripes" -> {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = unit * 0.35f
                var x = -h.toFloat()
                while (x < w + h) {
                    canvas.drawLine(x, 0f, x + h, h.toFloat(), paint)
                    x += unit * 0.9f
                }
            }
            "checks" -> {
                var row = 0
                var y = 0f
                while (y < h) {
                    var col = 0
                    var x = 0f
                    while (x < w) {
                        if ((row + col) % 2 == 0) canvas.drawRect(x, y, x + unit, y + unit, paint)
                        x += unit
                        col++
                    }
                    y += unit
                    row++
                }
            }
            "waves" -> {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = unit * 0.16f
                var y = unit * 0.5f
                while (y < h + unit) {
                    val path = Path()
                    path.moveTo(0f, y)
                    var x = 0f
                    val step = unit * 0.25f
                    while (x < w) {
                        path.quadTo(x + step / 2f, y - unit * 0.35f, x + step, y)
                        x += step
                    }
                    canvas.drawPath(path, paint)
                    y += unit * 0.7f
                }
            }
            "grid" -> {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = unit * 0.08f
                var x = 0f
                while (x < w) {
                    canvas.drawLine(x, 0f, x, h.toFloat(), paint)
                    x += unit
                }
                var y = 0f
                while (y < h) {
                    canvas.drawLine(0f, y, w.toFloat(), y, paint)
                    y += unit
                }
            }
            "confetti" -> {
                var seed = 12345L
                fun next(): Float {
                    seed = (seed * 1103515245L + 12345L) and 0x7FFFFFFFL
                    return (seed % 1000L) / 1000f
                }
                repeat((w.toLong() * h / (unit * unit * 3f)).toInt().coerceIn(20, 400)) {
                    val cx = next() * w
                    val cy = next() * h
                    val len = unit * (0.15f + next() * 0.35f)
                    canvas.save()
                    canvas.rotate(next() * 360f, cx, cy)
                    canvas.drawRect(cx, cy, cx + len, cy + len * 0.35f, paint)
                    canvas.restore()
                }
            }
            "rings" -> {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = unit * 0.14f
                val cx = w / 2f
                val cy = h / 2f
                var r = unit * 0.5f
                while (r < maxOf(w, h)) {
                    canvas.drawCircle(cx, cy, r, paint)
                    r += unit * 0.8f
                }
            }
            else -> {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = unit * 0.18f
                var x = -h.toFloat()
                while (x < w + h) {
                    canvas.drawLine(x, 0f, x + h, h.toFloat(), paint)
                    x += unit * 1.4f
                }
                var x2 = w + h.toFloat()
                while (x2 > -h) {
                    canvas.drawLine(x2, 0f, x2 - h, h.toFloat(), paint)
                    x2 -= unit * 1.4f
                }
            }
        }
        return bmp
    }
}
