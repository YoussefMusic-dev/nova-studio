package com.nova.studio

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF

/** Decorative frames drawn at document size, so they always line up with the canvas. */
object FrameRender {

    val kinds = listOf("thin", "thick", "double", "rounded", "corners")

    fun label(kind: String): String = when (kind) {
        "thin" -> Ui.t("رفيع", "Thin")
        "thick" -> Ui.t("سميك", "Thick")
        "double" -> Ui.t("مزدوج", "Double")
        "rounded" -> Ui.t("مدوّر", "Rounded")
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
