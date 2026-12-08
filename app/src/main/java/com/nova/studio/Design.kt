package com.nova.studio

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint

/** A blank canvas size for a new document. */
data class CanvasPreset(val label: String, val w: Int, val h: Int)

/** One text slot a template fills in. */
data class TextSpec(
    val text: String,
    val cx: Float,
    val cy: Float,
    val size: Float,
    val color: Int,
    val bold: Boolean = true
)

/**
 * A template is a canvas plus a background colour plus text slots. Everything else
 * (moving, restyling, deleting) happens in the editor, so templates are data, not
 * baked images.
 */
data class Template(
    val id: String,
    val label: String,
    val w: Int,
    val h: Int,
    val bg: Int,
    val texts: List<TextSpec>
)

object Design {

    val canvases = listOf(
        CanvasPreset("مربع 1080", 1080, 1080),
        CanvasPreset("ستوري 1080×1920", 1080, 1920),
        CanvasPreset("يوتيوب 1280×720", 1280, 720),
        CanvasPreset("بوست 1080×1350", 1080, 1350),
        CanvasPreset("A4 1754×2480", 1754, 2480),
        CanvasPreset("كارت شخصي 1050×600", 1050, 600),
        CanvasPreset("غلاف كتاب 1600×2400", 1600, 2400),
        CanvasPreset("عرض تقديمي 1920×1080", 1920, 1080)
    )

    private fun t(
        id: String, label: String, w: Int, h: Int, bg: Int, texts: List<TextSpec>
    ) = Template(id, label, w, h, bg, texts)

    val templates = listOf(
        t(
            "post-dark", "بوست داكن", 1080, 1080, 0xFF101018.toInt(),
            listOf(
                TextSpec("عنوان البوست", 0.5f, 0.38f, 0.11f, 0xFFFFFFFF.toInt()),
                TextSpec("سطر توضيحي قصير", 0.5f, 0.55f, 0.045f, 0xFFB9B9C6.toInt(), false)
            )
        ),
        t(
            "post-light", "بوست فاتح", 1080, 1080, 0xFFF6F1E7.toInt(),
            listOf(
                TextSpec("عنوان", 0.5f, 0.4f, 0.12f, 0xFF1B1B22.toInt()),
                TextSpec("تفاصيل", 0.5f, 0.56f, 0.042f, 0xFF5A5A66.toInt(), false)
            )
        ),
        t(
            "story-promo", "ستوري عرض", 1080, 1920, 0xFF0E1B2A.toInt(),
            listOf(
                TextSpec("خصم ٣٠٪", 0.5f, 0.35f, 0.13f, 0xFFFFD54F.toInt()),
                TextSpec("لفترة محدودة", 0.5f, 0.47f, 0.05f, 0xFFFFFFFF.toInt(), false),
                TextSpec("اطلب الآن", 0.5f, 0.72f, 0.06f, 0xFFFFFFFF.toInt())
            )
        ),
        t(
            "thumb-youtube", "ثمبنيل يوتيوب", 1280, 720, 0xFF1A1030.toInt(),
            listOf(
                TextSpec("عنوان الفيديو", 0.5f, 0.42f, 0.13f, 0xFFFFFFFF.toInt()),
                TextSpec("قناة NOVA", 0.5f, 0.62f, 0.045f, 0xFF9C8CFF.toInt(), false)
            )
        ),
        t(
            "poster-event", "بوستر حدث", 1754, 2480, 0xFF120E1F.toInt(),
            listOf(
                TextSpec("اسم الحدث", 0.5f, 0.3f, 0.09f, 0xFFFFFFFF.toInt()),
                TextSpec("التاريخ والمكان", 0.5f, 0.45f, 0.035f, 0xFFC9C4E0.toInt(), false),
                TextSpec("الدعوة مفتوحة", 0.5f, 0.78f, 0.04f, 0xFFFFD54F.toInt(), false)
            )
        ),
        t(
            "card-business", "كارت شخصي", 1050, 600, 0xFF101014.toInt(),
            listOf(
                TextSpec("اسمك", 0.5f, 0.38f, 0.075f, 0xFFFFFFFF.toInt()),
                TextSpec("المسمى الوظيفي", 0.5f, 0.52f, 0.032f, 0xFF9C8CFF.toInt(), false),
                TextSpec("الهاتف · البريد", 0.5f, 0.72f, 0.026f, 0xFF9A9AA8.toInt(), false)
            )
        ),
        t(
            "book-cover", "غلاف كتاب", 1600, 2400, 0xFF1B2430.toInt(),
            listOf(
                TextSpec("عنوان الكتاب", 0.5f, 0.32f, 0.085f, 0xFFFFFFFF.toInt()),
                TextSpec("اسم المؤلف", 0.5f, 0.78f, 0.035f, 0xFFB9C6D6.toInt(), false)
            )
        ),
        t(
            "invitation", "دعوة", 1080, 1440, 0xFFF3E9DC.toInt(),
            listOf(
                TextSpec("دعوة", 0.5f, 0.3f, 0.09f, 0xFF3B2F2F.toInt()),
                TextSpec("يسعدنا حضوركم", 0.5f, 0.45f, 0.04f, 0xFF6B5B4F.toInt(), false),
                TextSpec("المكان والزمان", 0.5f, 0.7f, 0.032f, 0xFF6B5B4F.toInt(), false)
            )
        ),
        t(
            "slides-title", "شريحة عنوان", 1920, 1080, 0xFF0B0B10.toInt(),
            listOf(
                TextSpec("عنوان العرض", 0.5f, 0.42f, 0.07f, 0xFFFFFFFF.toInt()),
                TextSpec("اسمك · التاريخ", 0.5f, 0.56f, 0.028f, 0xFF9A9AA8.toInt(), false)
            )
        ),
        t(
            "cv-header", "سيرة ذاتية", 1754, 2480, 0xFFFFFFFF.toInt(),
            listOf(
                TextSpec("الاسم الكامل", 0.5f, 0.12f, 0.055f, 0xFF111118.toInt()),
                TextSpec("التخصص · الخبرة", 0.5f, 0.17f, 0.026f, 0xFF5A5A66.toInt(), false),
                TextSpec("الخبرات", 0.5f, 0.28f, 0.03f, 0xFF111118.toInt()),
                TextSpec("اكتب خبراتك هنا", 0.5f, 0.36f, 0.022f, 0xFF5A5A66.toInt(), false)
            )
        ),
        t(
            "quote", "اقتباس", 1080, 1080, 0xFF141018.toInt(),
            listOf(
                TextSpec("«الجملة اللي تحبها»", 0.5f, 0.45f, 0.075f, 0xFFFFFFFF.toInt()),
                TextSpec("— المصدر", 0.5f, 0.62f, 0.03f, 0xFF9C8CFF.toInt(), false)
            )
        )
    )

    /** A blank canvas as a document background. */
    fun blank(w: Int, h: Int, color: Int = 0xFFFFFFFF.toInt()): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(color)
        return bmp
    }

    /** The template's background plus its text layers, ready for the editor. */
    fun build(t: Template): Pair<Bitmap, List<LayerDef>> {
        val bg = blank(t.w, t.h, t.bg)
        var id = 500
        val layers = t.texts.map { spec ->
            LayerDef(
                id = id++,
                name = spec.text.take(14),
                text = spec.text,
                cx = spec.cx,
                cy = spec.cy,
                scale = 1f,
                fontSize = spec.size,
                color = spec.color,
                bold = spec.bold
            )
        }
        return bg to layers
    }
}
