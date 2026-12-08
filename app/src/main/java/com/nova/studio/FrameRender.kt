package com.nova.studio

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF

/** Decorative frames drawn at document size, so they always line up with the canvas. */
object FrameRender {

    val kinds = listOf(
        "thin", "thick", "double", "rounded", "corners",
        "dashed", "dotted", "inset", "photo", "tape", "pill", "banner"
    )

    fun label(kind: String): String = when (kind) {
        "thin" -> Ui.t("رفيع", "Thin")
        "thick" -> Ui.t("سميك", "Thick")
        "double" -> Ui.t("مزدوج", "Double")
        "rounded" -> Ui.t("مدوّر", "Rounded")
        "dashed" -> Ui.t("متقطع", "Dashed")
        "dotted" -> Ui.t("نقطي", "Dotted")
        "inset" -> Ui.t("داخلي", "Inset")
        "photo" -> Ui.t("صورة", "Photo print")
        "tape" -> Ui.t("لزق", "Tape")
        "pill" -> Ui.t("كبسولة", "Pill")
        "banner" -> Ui.t("شريط", "Banner")
        else -> Ui.t("زوايا", "Corners")
    }

    fun toBitmap(def: LayerDef, docW: Int, docH: Int): Bitmap {
        val bmp = Bitmap.createBitmap(docW.coerceAtLeast(1), docH.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = def.color
            style = Paint.Style.STROKE
        }
        val unit = minOf(docW, docH) / 100f
        val inset = unit * 4f
        val rect = RectF(inset, inset, docW - inset, docH - inset)
        when (def.frame) {
            "thin" -> {
                paint.strokeWidth = unit * 1.2f
                canvas.drawRect(rect, paint)
            }
            "thick" -> {
                paint.strokeWidth = unit * 4f
                canvas.drawRect(rect, paint)
            }
            "double" -> {
                paint.strokeWidth = unit * 1.4f
                canvas.drawRect(rect, paint)
                val inner = RectF(rect.left + unit * 3f, rect.top + unit * 3f, rect.right - unit * 3f, rect.bottom - unit * 3f)
                canvas.drawRect(inner, paint)
            }
            "rounded" -> {
                paint.strokeWidth = unit * 2.4f
                val r = unit * 8f
                canvas.drawRoundRect(rect, r, r, paint)
            }
            "dashed" -> {
                paint.strokeWidth = unit * 1.6f
                paint.pathEffect = android.graphics.DashPathEffect(floatArrayOf(unit * 3f, unit * 2f), 0f)
                canvas.drawRect(rect, paint)
            }
            "dotted" -> {
                paint.strokeWidth = unit * 2f
                paint.strokeCap = Paint.Cap.ROUND
                paint.pathEffect = android.graphics.DashPathEffect(floatArrayOf(unit * 0.1f, unit * 2.4f), 0f)
                canvas.drawRect(rect, paint)
            }
            "inset" -> {
                paint.strokeWidth = unit * 0.8f
                canvas.drawRect(rect, paint)
                paint.strokeWidth = unit * 3.4f
                val inner = RectF(rect.left + unit * 5f, rect.top + unit * 5f, rect.right - unit * 5f, rect.bottom - unit * 5f)
                canvas.drawRect(inner, paint)
            }
            "photo" -> {
                paint.style = Paint.Style.FILL
                val band = unit * 7f
                canvas.drawRect(0f, 0f, docW.toFloat(), band, paint)
                canvas.drawRect(0f, docH - band, docW.toFloat(), docH.toFloat(), paint)
                canvas.drawRect(0f, 0f, band, docH.toFloat(), paint)
                canvas.drawRect(docW - band, 0f, docW.toFloat(), docH.toFloat(), paint)
            }
            "tape" -> {
                paint.style = Paint.Style.FILL
                val tw = unit * 14f
                val th = unit * 5f
                fun strip(cx: Float, cy: Float, deg: Float) {
                    canvas.save()
                    canvas.rotate(deg, cx, cy)
                    canvas.drawRect(cx - tw / 2f, cy - th / 2f, cx + tw / 2f, cy + th / 2f, paint)
                    canvas.restore()
                }
                strip(inset + tw * 0.2f, inset, -35f)
                strip(docW - inset - tw * 0.2f, inset, 35f)
                strip(inset + tw * 0.2f, docH - inset, 35f)
                strip(docW - inset - tw * 0.2f, docH - inset, -35f)
            }
            "pill" -> {
                paint.strokeWidth = unit * 2.6f
                val r = minOf(docW, docH) * 0.45f
                canvas.drawRoundRect(rect, r, r, paint)
            }
            "banner" -> {
                paint.style = Paint.Style.FILL
                val band = unit * 10f
                canvas.drawRect(0f, 0f, docW.toFloat(), band, paint)
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = unit * 1.2f
                canvas.drawRect(rect, paint)
            }
            else -> {
                paint.strokeWidth = unit * 2.2f
                val len = minOf(docW, docH) * 0.12f
                canvas.drawLine(rect.left, rect.top, rect.left + len, rect.top, paint)
                canvas.drawLine(rect.left, rect.top, rect.left, rect.top + len, paint)
                canvas.drawLine(rect.right, rect.top, rect.right - len, rect.top, paint)
                canvas.drawLine(rect.right, rect.top, rect.right, rect.top + len, paint)
                canvas.drawLine(rect.left, rect.bottom, rect.left + len, rect.bottom, paint)
                canvas.drawLine(rect.left, rect.bottom, rect.left, rect.bottom - len, paint)
                canvas.drawLine(rect.right, rect.bottom, rect.right - len, rect.bottom, paint)
                canvas.drawLine(rect.right, rect.bottom, rect.right, rect.bottom - len, paint)
            }
        }
        return bmp
    }
}
