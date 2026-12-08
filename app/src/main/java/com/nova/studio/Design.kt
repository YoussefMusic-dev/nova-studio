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
    val texts: List<TextSpec>,
    val category: String = "سوشيال"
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
        id: String, label: String, w: Int, h: Int, bg: Int, texts: List<TextSpec>,
        category: String = "سوشيال"
    ) = Template(id, label, w, h, bg, texts, category)

    private val baseTemplates = listOf(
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
        ),
        t(
            "story-countdown", "ستوري عد تنازلي", 1080, 1920, 0xFF1E0B2E.toInt(),
            listOf(
                TextSpec("العد التنازلي", 0.5f, 0.32f, 0.09f, 0xFFFFFFFF.toInt()),
                TextSpec("٣ أيام متبقية", 0.5f, 0.46f, 0.13f, 0xFFFFD54F.toInt()),
                TextSpec("لا تفوّتها", 0.5f, 0.60f, 0.04f, 0xFFC9C4E0.toInt(), false)
            ), "سوشيال"
        ),
        t(
            "post-tip", "بوست نصيحة", 1080, 1080, 0xFF0F2A22.toInt(),
            listOf(
                TextSpec("نصيحة اليوم", 0.5f, 0.28f, 0.07f, 0xFF8FE3B8.toInt()),
                TextSpec("اكتب النصيحة هنا", 0.5f, 0.46f, 0.075f, 0xFFFFFFFF.toInt()),
                TextSpec("NOVA Studio", 0.5f, 0.82f, 0.03f, 0xFF9A9AA8.toInt(), false)
            ), "سوشيال"
        ),
        t(
            "story-question", "ستوري سؤال", 1080, 1920, 0xFF2A1030.toInt(),
            listOf(
                TextSpec("سؤال", 0.5f, 0.34f, 0.10f, 0xFFFFFFFF.toInt()),
                TextSpec("اسألني أي حاجة", 0.5f, 0.50f, 0.06f, 0xFFFFD54F.toInt()),
                TextSpec("الرد في الستوري", 0.5f, 0.60f, 0.032f, 0xFFC9C4E0.toInt(), false)
            ), "سوشيال"
        ),
        t(
            "reel-cover", "غلاف ريل", 1080, 1920, 0xFF101018.toInt(),
            listOf(
                TextSpec("ريل جديد", 0.5f, 0.30f, 0.08f, 0xFF9C8CFF.toInt()),
                TextSpec("عنوان الفيديو", 0.5f, 0.44f, 0.10f, 0xFFFFFFFF.toInt()),
                TextSpec("شاهد الآن", 0.5f, 0.80f, 0.04f, 0xFFFFFFFF.toInt())
            ), "سوشيال"
        ),
        t(
            "invoice-simple", "فاتورة", 1050, 1488, 0xFFFFFFFF.toInt(),
            listOf(
                TextSpec("فاتورة", 0.5f, 0.12f, 0.06f, 0xFF111118.toInt()),
                TextSpec("رقم الفاتورة ٠٠١", 0.5f, 0.19f, 0.026f, 0xFF5A5A66.toInt(), false),
                TextSpec("الإجمالي", 0.5f, 0.55f, 0.045f, 0xFF111118.toInt()),
                TextSpec("شكراً لتعاملكم", 0.5f, 0.86f, 0.024f, 0xFF5A5A66.toInt(), false)
            ), "أعمال"
        ),
        t(
            "proposal-cover", "غلاف عرض", 1754, 2480, 0xFF0D1B2A.toInt(),
            listOf(
                TextSpec("عرض مشروع", 0.5f, 0.30f, 0.085f, 0xFFFFFFFF.toInt()),
                TextSpec("مقدم إلى: اسم العميل", 0.5f, 0.45f, 0.032f, 0xFF9CC4E4.toInt(), false),
                TextSpec("إعداد: اسمك", 0.5f, 0.52f, 0.03f, 0xFF9CC4E4.toInt(), false),
                TextSpec("٢٠٢٦", 0.5f, 0.84f, 0.028f, 0xFF5A6A7A.toInt(), false)
            ), "أعمال"
        ),
        t(
            "agenda-slide", "شريحة أجندة", 1920, 1080, 0xFFF7F7FA.toInt(),
            listOf(
                TextSpec("الأجندة", 0.5f, 0.16f, 0.055f, 0xFF111118.toInt()),
                TextSpec("١. المقدمة", 0.22f, 0.40f, 0.03f, 0xFF3A3A46.toInt(), false),
                TextSpec("٢. العرض", 0.22f, 0.54f, 0.03f, 0xFF3A3A46.toInt(), false),
                TextSpec("٣. الخلاصة", 0.22f, 0.68f, 0.03f, 0xFF3A3A46.toInt(), false)
            ), "أعمال"
        ),
        t(
            "report-cover", "غلاف تقرير", 1754, 2480, 0xFF1A1A24.toInt(),
            listOf(
                TextSpec("تقرير", 0.5f, 0.34f, 0.09f, 0xFFFFFFFF.toInt()),
                TextSpec("العنوان الفرعي", 0.5f, 0.44f, 0.03f, 0xFFB9B9C6.toInt(), false),
                TextSpec("٢٠٢٦", 0.5f, 0.80f, 0.026f, 0xFF6A6A78.toInt(), false)
            ), "أعمال"
        ),
        t(
            "wedding", "دعوة زفاف", 1080, 1440, 0xFFF7EDE2.toInt(),
            listOf(
                TextSpec("حفل زفاف", 0.5f, 0.24f, 0.07f, 0xFF3B2F2F.toInt()),
                TextSpec("الاسم الأول", 0.5f, 0.44f, 0.055f, 0xFF6B5B4F.toInt()),
                TextSpec("والاسم الثاني", 0.5f, 0.53f, 0.055f, 0xFF6B5B4F.toInt()),
                TextSpec("التاريخ · المكان", 0.5f, 0.78f, 0.026f, 0xFF6B5B4F.toInt(), false)
            ), "مناسبات"
        ),
        t(
            "birthday", "عيد ميلاد", 1080, 1080, 0xFFFFD8E4.toInt(),
            listOf(
                TextSpec("عيد ميلاد سعيد", 0.5f, 0.40f, 0.085f, 0xFF6B1330.toInt()),
                TextSpec("كل سنة وأنت طيب", 0.5f, 0.55f, 0.038f, 0xFF9B3352.toInt(), false)
            ), "مناسبات"
        ),
        t(
            "ramadan", "رمضان كريم", 1080, 1920, 0xFF0B1F1A.toInt(),
            listOf(
                TextSpec("رمضان كريم", 0.5f, 0.38f, 0.11f, 0xFFFFD54F.toInt()),
                TextSpec("أهلاً بشهر الخير", 0.5f, 0.52f, 0.04f, 0xFFD8E8DC.toInt(), false),
                TextSpec("كل عام وأنتم بخير", 0.5f, 0.78f, 0.032f, 0xFF9AB8A4.toInt(), false)
            ), "مناسبات"
        ),
        t(
            "eid", "عيد مبارك", 1080, 1080, 0xFF14261E.toInt(),
            listOf(
                TextSpec("عيد مبارك", 0.5f, 0.42f, 0.10f, 0xFFFFE082.toInt()),
                TextSpec("كل عام وأنتم بخير", 0.5f, 0.58f, 0.035f, 0xFFCFE3D6.toInt(), false)
            ), "مناسبات"
        ),
        t(
            "congrats", "تهنئة", 1080, 1080, 0xFF1B1430.toInt(),
            listOf(
                TextSpec("مبروك", 0.5f, 0.38f, 0.12f, 0xFF9C8CFF.toInt()),
                TextSpec("بالتوفيق في اللي جاي", 0.5f, 0.55f, 0.035f, 0xFFE0DCFF.toInt(), false)
            ), "مناسبات"
        ),
        t(
            "condolence", "عزاء", 1080, 1080, 0xFF17181C.toInt(),
            listOf(
                TextSpec("إنا لله وإنا إليه راجعون", 0.5f, 0.40f, 0.055f, 0xFFE8E8EC.toInt()),
                TextSpec("خالص العزاء", 0.5f, 0.58f, 0.032f, 0xFF9A9AA8.toInt(), false)
            ), "مناسبات"
        ),
        t(
            "price-list", "قائمة أسعار", 1080, 1350, 0xFF0F0F14.toInt(),
            listOf(
                TextSpec("قائمة الأسعار", 0.5f, 0.14f, 0.06f, 0xFFFFFFFF.toInt()),
                TextSpec("المنتج الأول · ١٠٠", 0.5f, 0.34f, 0.034f, 0xFFB9B9C6.toInt(), false),
                TextSpec("المنتج الثاني · ٢٠٠", 0.5f, 0.46f, 0.034f, 0xFFB9B9C6.toInt(), false),
                TextSpec("المنتج الثالث · ٣٠٠", 0.5f, 0.58f, 0.034f, 0xFFB9B9C6.toInt(), false)
            ), "متجر"
        ),
        t(
            "product-promo", "عرض منتج", 1080, 1080, 0xFFFFF3E0.toInt(),
            listOf(
                TextSpec("منتج جديد", 0.5f, 0.30f, 0.07f, 0xFF4A2C0F.toInt()),
                TextSpec("خصم ٢٠٪", 0.5f, 0.48f, 0.11f, 0xFFC2410C.toInt()),
                TextSpec("اطلب الآن", 0.5f, 0.78f, 0.035f, 0xFF4A2C0F.toInt(), false)
            ), "متجر"
        ),
        t(
            "discount-badge", "خصم", 1080, 1080, 0xFFE91E63.toInt(),
            listOf(
                TextSpec("٥٠٪ خصم", 0.5f, 0.42f, 0.13f, 0xFFFFFFFF.toInt()),
                TextSpec("على كل المنتجات", 0.5f, 0.58f, 0.04f, 0xFFFFE3EE.toInt(), false)
            ), "متجر"
        ),
        t(
            "new-arrival", "وصل حديثاً", 1080, 1350, 0xFF12131A.toInt(),
            listOf(
                TextSpec("وصل حديثاً", 0.5f, 0.16f, 0.055f, 0xFF9C8CFF.toInt()),
                TextSpec("اسم المنتج", 0.5f, 0.50f, 0.075f, 0xFFFFFFFF.toInt()),
                TextSpec("السعر", 0.5f, 0.62f, 0.035f, 0xFFB9B9C6.toInt(), false)
            ), "متجر"
        ),
        t(
            "menu-restaurant", "منيو مطعم", 1080, 1920, 0xFF1C1410.toInt(),
            listOf(
                TextSpec("قائمة الطعام", 0.5f, 0.14f, 0.06f, 0xFFFFE0B2.toInt()),
                TextSpec("المقبلات", 0.5f, 0.34f, 0.034f, 0xFFFFB74D.toInt()),
                TextSpec("الأطباق الرئيسية", 0.5f, 0.56f, 0.034f, 0xFFFFB74D.toInt()),
                TextSpec("الحلويات", 0.5f, 0.78f, 0.034f, 0xFFFFB74D.toInt())
            ), "متجر"
        ),
        t(
            "certificate", "شهادة تقدير", 1754, 1240, 0xFFFDFBF4.toInt(),
            listOf(
                TextSpec("شهادة تقدير", 0.5f, 0.16f, 0.055f, 0xFF1B1B22.toInt()),
                TextSpec("يُمنح هذا التقدير لـ", 0.5f, 0.34f, 0.024f, 0xFF5A5A66.toInt(), false),
                TextSpec("الاسم", 0.5f, 0.48f, 0.06f, 0xFF1B1B22.toInt()),
                TextSpec("تقديراً لجهوده المتميزة", 0.5f, 0.66f, 0.024f, 0xFF5A5A66.toInt(), false)
            ), "تعليم"
        ),
        t(
            "lesson-slide", "شريحة درس", 1920, 1080, 0xFF0B1A2A.toInt(),
            listOf(
                TextSpec("الدرس الأول", 0.5f, 0.16f, 0.05f, 0xFF64B5F6.toInt()),
                TextSpec("العنوان الفرعي", 0.5f, 0.30f, 0.03f, 0xFFFFFFFF.toInt()),
                TextSpec("النقطة الأولى", 0.22f, 0.55f, 0.028f, 0xFFB0BEC5.toInt(), false),
                TextSpec("النقطة الثانية", 0.22f, 0.68f, 0.028f, 0xFFB0BEC5.toInt(), false)
            ), "تعليم"
        ),
        t(
            "course-cover", "غلاف كورس", 1080, 1350, 0xFF241033.toInt(),
            listOf(
                TextSpec("كورس جديد", 0.5f, 0.22f, 0.055f, 0xFFCE93D8.toInt()),
                TextSpec("اسم الكورس", 0.5f, 0.44f, 0.085f, 0xFFFFFFFF.toInt()),
                TextSpec("المدة · المستوى", 0.5f, 0.58f, 0.028f, 0xFFB39DDB.toInt(), false)
            ), "تعليم"
        ),
        t(
            "quiz-slide", "شريحة سؤال", 1920, 1080, 0xFFF2F4F8.toInt(),
            listOf(
                TextSpec("سؤال ١", 0.5f, 0.14f, 0.045f, 0xFF3A3A46.toInt()),
                TextSpec("اكتب السؤال هنا", 0.5f, 0.34f, 0.05f, 0xFF111118.toInt()),
                TextSpec("أ) الخيار الأول", 0.30f, 0.60f, 0.028f, 0xFF3A3A46.toInt(), false),
                TextSpec("ب) الخيار الثاني", 0.30f, 0.72f, 0.028f, 0xFF3A3A46.toInt(), false)
            ), "تعليم"
        ),
        t(
            "story-quote", "ستوري اقتباس", 1080, 1920, 0xFF141A2E.toInt(),
            listOf(
                TextSpec("«اقتباس تحبه»", 0.5f, 0.40f, 0.075f, 0xFFFFFFFF.toInt()),
                TextSpec("— المصدر", 0.5f, 0.54f, 0.03f, 0xFF9C8CFF.toInt(), false),
                TextSpec("NOVA", 0.5f, 0.86f, 0.024f, 0xFF6A6A78.toInt(), false)
            ), "سوشيال"
        ),
        t(
            "story-poll", "ستوري تصويت", 1080, 1920, 0xFF0E2A2E.toInt(),
            listOf(
                TextSpec("اختار معايا", 0.5f, 0.30f, 0.075f, 0xFFFFFFFF.toInt()),
                TextSpec("الأول", 0.5f, 0.46f, 0.05f, 0xFF8FE3D8.toInt()),
                TextSpec("التاني", 0.5f, 0.58f, 0.05f, 0xFFFFD54F.toInt()),
                TextSpec("صوّت في الستوري", 0.5f, 0.80f, 0.026f, 0xFF9AB8B4.toInt(), false)
            ), "سوشيال"
        ),
        t(
            "post-announce", "بوست إعلان", 1080, 1080, 0xFF14141C.toInt(),
            listOf(
                TextSpec("إعلان", 0.5f, 0.24f, 0.05f, 0xFF9C8CFF.toInt()),
                TextSpec("الخبر الجديد هنا", 0.5f, 0.44f, 0.075f, 0xFFFFFFFF.toInt()),
                TextSpec("التفاصيل في الوصف", 0.5f, 0.60f, 0.028f, 0xFFB9B9C6.toInt(), false)
            ), "سوشيال"
        ),
        t(
            "post-before-after", "بوست قبل وبعد", 1080, 1350, 0xFF0B0B10.toInt(),
            listOf(
                TextSpec("قبل", 0.28f, 0.12f, 0.032f, 0xFFB9B9C6.toInt(), false),
                TextSpec("بعد", 0.72f, 0.12f, 0.032f, 0xFF9C8CFF.toInt(), false),
                TextSpec("التغيير بالكامل", 0.5f, 0.88f, 0.032f, 0xFFFFFFFF.toInt(), false)
            ), "سوشيال"
        ),
        t(
            "story-link", "ستوري لينك", 1080, 1920, 0xFF1A1030.toInt(),
            listOf(
                TextSpec("جديد على الموقع", 0.5f, 0.34f, 0.06f, 0xFFFFFFFF.toInt()),
                TextSpec("اضغط على اللينك", 0.5f, 0.50f, 0.04f, 0xFF9C8CFF.toInt()),
                TextSpec("nova.example", 0.5f, 0.80f, 0.026f, 0xFF9A9AA8.toInt(), false)
            ), "سوشيال"
        ),
        t(
            "post-list", "بوست قائمة", 1080, 1350, 0xFFF7F7FA.toInt(),
            listOf(
                TextSpec("خمس أفكار", 0.5f, 0.14f, 0.055f, 0xFF111118.toInt()),
                TextSpec("١. الفكرة الأولى", 0.5f, 0.34f, 0.03f, 0xFF3A3A46.toInt(), false),
                TextSpec("٢. الفكرة التانية", 0.5f, 0.44f, 0.03f, 0xFF3A3A46.toInt(), false),
                TextSpec("٣. الفكرة التالتة", 0.5f, 0.54f, 0.03f, 0xFF3A3A46.toInt(), false)
            ), "سوشيال"
        ),
        t(
            "invoice-details", "فاتورة تفاصيل", 1050, 1488, 0xFFFFFFFF.toInt(),
            listOf(
                TextSpec("فاتورة ضريبية", 0.5f, 0.10f, 0.05f, 0xFF111118.toInt()),
                TextSpec("العميل", 0.24f, 0.24f, 0.024f, 0xFF5A5A66.toInt(), false),
                TextSpec("التاريخ", 0.76f, 0.24f, 0.024f, 0xFF5A5A66.toInt(), false),
                TextSpec("الإجمالي المستحق", 0.5f, 0.70f, 0.04f, 0xFF111118.toInt())
            ), "أعمال"
        ),
        t(
            "letterhead", "ورق رسمي", 1754, 2480, 0xFFFFFFFF.toInt(),
            listOf(
                TextSpec("اسم الشركة", 0.5f, 0.08f, 0.045f, 0xFF111118.toInt()),
                TextSpec("العنوان · الهاتف · البريد", 0.5f, 0.12f, 0.018f, 0xFF5A5A66.toInt(), false),
                TextSpec("الموضوع", 0.5f, 0.24f, 0.028f, 0xFF111118.toInt()),
                TextSpec("نص الخطاب", 0.5f, 0.36f, 0.02f, 0xFF3A3A46.toInt(), false)
            ), "أعمال"
        ),
        t(
            "quote-slide", "شريحة اقتباس", 1920, 1080, 0xFF101018.toInt(),
            listOf(
                TextSpec("«جملة تفتكرها»", 0.5f, 0.44f, 0.06f, 0xFFFFFFFF.toInt()),
                TextSpec("— المصدر", 0.5f, 0.60f, 0.026f, 0xFF9C8CFF.toInt(), false)
            ), "أعمال"
        ),
        t(
            "stats-slide", "شريحة أرقام", 1920, 1080, 0xFFF2F4F8.toInt(),
            listOf(
                TextSpec("الأرقام", 0.5f, 0.16f, 0.045f, 0xFF111118.toInt()),
                TextSpec("٩٨٪", 0.22f, 0.48f, 0.09f, 0xFF1B5E20.toInt()),
                TextSpec("رضا العملاء", 0.22f, 0.62f, 0.024f, 0xFF3A3A46.toInt(), false),
                TextSpec("٣ أضعاف", 0.72f, 0.48f, 0.09f, 0xFF0D47A1.toInt())
            ), "أعمال"
        ),
        t(
            "team-slide", "شريحة فريق", 1920, 1080, 0xFF0B1A2A.toInt(),
            listOf(
                TextSpec("الفريق", 0.5f, 0.14f, 0.045f, 0xFF64B5F6.toInt()),
                TextSpec("الاسم الأول · الدور", 0.25f, 0.50f, 0.026f, 0xFFB0BEC5.toInt(), false),
                TextSpec("الاسم التاني · الدور", 0.5f, 0.50f, 0.026f, 0xFFB0BEC5.toInt(), false),
                TextSpec("الاسم التالت · الدور", 0.75f, 0.50f, 0.026f, 0xFFB0BEC5.toInt(), false)
            ), "أعمال"
        ),
        t(
            "resume-two-col", "سيرة عمودين", 1754, 2480, 0xFFFFFFFF.toInt(),
            listOf(
                TextSpec("الاسم الكامل", 0.5f, 0.08f, 0.05f, 0xFF111118.toInt()),
                TextSpec("التخصص", 0.5f, 0.12f, 0.022f, 0xFF5A5A66.toInt(), false),
                TextSpec("الخبرة", 0.30f, 0.26f, 0.026f, 0xFF111118.toInt()),
                TextSpec("المهارات", 0.72f, 0.26f, 0.026f, 0xFF111118.toInt())
            ), "أعمال"
        ),
        t(
            "eid-adha", "عيد الأضحى", 1080, 1080, 0xFF12261C.toInt(),
            listOf(
                TextSpec("عيد أضحى مبارك", 0.5f, 0.40f, 0.085f, 0xFFFFE082.toInt()),
                TextSpec("تقبل الله منا ومنكم", 0.5f, 0.56f, 0.032f, 0xFFCFE3D6.toInt(), false)
            ), "مناسبات"
        ),
        t(
            "graduation", "تخرج", 1080, 1350, 0xFF1A1430.toInt(),
            listOf(
                TextSpec("مبروك التخرج", 0.5f, 0.30f, 0.08f, 0xFFFFD54F.toInt()),
                TextSpec("الاسم", 0.5f, 0.48f, 0.05f, 0xFFFFFFFF.toInt()),
                TextSpec("كل التوفيق في اللي جاي", 0.5f, 0.62f, 0.028f, 0xFFC9C4E0.toInt(), false)
            ), "مناسبات"
        ),
        t(
            "baby", "مولود جديد", 1080, 1080, 0xFFFFF3E0.toInt(),
            listOf(
                TextSpec("أهلاً بالمولود", 0.5f, 0.40f, 0.075f, 0xFF8D5524.toInt()),
                TextSpec("الاسم", 0.5f, 0.56f, 0.045f, 0xFF5D4037.toInt())
            ), "مناسبات"
        ),
        t(
            "anniversary", "عيد جواز", 1080, 1080, 0xFF2A1020.toInt(),
            listOf(
                TextSpec("عيد جواز سعيد", 0.5f, 0.40f, 0.075f, 0xFFFFB4C8.toInt()),
                TextSpec("سنين من الحب", 0.5f, 0.56f, 0.032f, 0xFFE0C4CE.toInt(), false)
            ), "مناسبات"
        ),
        t(
            "thank-you", "شكراً", 1080, 1080, 0xFF0F1F2A.toInt(),
            listOf(
                TextSpec("شكراً", 0.5f, 0.40f, 0.12f, 0xFF8FE3D8.toInt()),
                TextSpec("لدعمكم المستمر", 0.5f, 0.58f, 0.032f, 0xFFB9D8D4.toInt(), false)
            ), "مناسبات"
        ),
        t(
            "sale-banner", "بانر تخفيضات", 1080, 1080, 0xFFFFEB3B.toInt(),
            listOf(
                TextSpec("تخفيضات", 0.5f, 0.30f, 0.10f, 0xFF212121.toInt()),
                TextSpec("لحد ٧٠٪", 0.5f, 0.48f, 0.13f, 0xFFD32F2F.toInt()),
                TextSpec("لفترة محدودة", 0.5f, 0.66f, 0.032f, 0xFF424242.toInt(), false)
            ), "متجر"
        ),
        t(
            "product-specs", "مواصفات منتج", 1080, 1350, 0xFF12131A.toInt(),
            listOf(
                TextSpec("اسم المنتج", 0.5f, 0.14f, 0.055f, 0xFFFFFFFF.toInt()),
                TextSpec("المواصفات", 0.5f, 0.30f, 0.026f, 0xFF9C8CFF.toInt()),
                TextSpec("الوزن · المقاس · المادة", 0.5f, 0.44f, 0.022f, 0xFFB9B9C6.toInt(), false),
                TextSpec("السعر", 0.5f, 0.70f, 0.05f, 0xFFFFFFFF.toInt())
            ), "متجر"
        ),
        t(
            "delivery-info", "معلومات توصيل", 1080, 1350, 0xFFF6F1E7.toInt(),
            listOf(
                TextSpec("التوصيل", 0.5f, 0.14f, 0.055f, 0xFF1B1B22.toInt()),
                TextSpec("من ٢ لـ ٤ أيام", 0.5f, 0.34f, 0.045f, 0xFF6B5B4F.toInt()),
                TextSpec("الشحن مجاني فوق ٥٠٠", 0.5f, 0.50f, 0.026f, 0xFF6B5B4F.toInt(), false)
            ), "متجر"
        ),
        t(
            "coupon", "كوبون", 1080, 1080, 0xFF6A1B9A.toInt(),
            listOf(
                TextSpec("كود الخصم", 0.5f, 0.30f, 0.04f, 0xFFFFD54F.toInt()),
                TextSpec("NOVA25", 0.5f, 0.48f, 0.10f, 0xFFFFFFFF.toInt()),
                TextSpec("صالح لآخر الشهر", 0.5f, 0.66f, 0.026f, 0xFFE1BEE7.toInt(), false)
            ), "متجر"
        ),
        t(
            "worksheet", "ورقة عمل", 1754, 2480, 0xFFFFFFFF.toInt(),
            listOf(
                TextSpec("ورقة عمل", 0.5f, 0.08f, 0.045f, 0xFF111118.toInt()),
                TextSpec("الاسم: ................", 0.5f, 0.16f, 0.022f, 0xFF5A5A66.toInt(), false),
                TextSpec("السؤال الأول", 0.5f, 0.30f, 0.026f, 0xFF111118.toInt()),
                TextSpec("اكتب الإجابة هنا", 0.5f, 0.40f, 0.02f, 0xFF5A5A66.toInt(), false)
            ), "تعليم"
        ),
        t(
            "lesson-notes", "ملخص درس", 1080, 1920, 0xFFF2F4F8.toInt(),
            listOf(
                TextSpec("ملخص الدرس", 0.5f, 0.10f, 0.05f, 0xFF111118.toInt()),
                TextSpec("النقطة الأولى", 0.5f, 0.28f, 0.028f, 0xFF3A3A46.toInt(), false),
                TextSpec("النقطة التانية", 0.5f, 0.40f, 0.028f, 0xFF3A3A46.toInt(), false),
                TextSpec("النقطة التالتة", 0.5f, 0.52f, 0.028f, 0xFF3A3A46.toInt(), false)
            ), "تعليم"
        ),
        t(
            "graduation-cert", "شهادة تخرج", 1754, 1240, 0xFFFDFBF4.toInt(),
            listOf(
                TextSpec("شهادة إتمام", 0.5f, 0.16f, 0.05f, 0xFF1B1B22.toInt()),
                TextSpec("الاسم", 0.5f, 0.44f, 0.055f, 0xFF1B1B22.toInt()),
                TextSpec("أتم بنجاح الدورة", 0.5f, 0.58f, 0.022f, 0xFF5A5A66.toInt(), false),
                TextSpec("التاريخ · التوقيع", 0.5f, 0.80f, 0.02f, 0xFF5A5A66.toInt(), false)
            ), "تعليم"
        ),
        t(
            "class-timetable", "جدول حصص", 1080, 1350, 0xFFFFFFFF.toInt(),
            listOf(
                TextSpec("جدول الحصص", 0.5f, 0.10f, 0.05f, 0xFF111118.toInt()),
                TextSpec("السبت · الأحد · الاثنين", 0.5f, 0.30f, 0.024f, 0xFF3A3A46.toInt(), false),
                TextSpec("الثلاثاء · الأربعاء", 0.5f, 0.44f, 0.024f, 0xFF3A3A46.toInt(), false),
                TextSpec("الخميس", 0.5f, 0.58f, 0.024f, 0xFF3A3A46.toInt(), false)
            ), "تعليم"
        )
    )

    private val categoryOf = mapOf(
        "poster-event" to "أعمال",
        "card-business" to "أعمال",
        "book-cover" to "أعمال",
        "slides-title" to "أعمال",
        "cv-header" to "أعمال",
        "invitation" to "مناسبات"
    )

    val templates: List<Template> = baseTemplates.map {
        it.copy(category = categoryOf[it.id] ?: it.category)
    }

    /** Filter chips on the home screen; "الكل" shows everything. */
    val categories: List<String> = listOf("الكل") + templates.map { it.category }.distinct()

    fun inCategory(category: String): List<Template> =
        if (category == "الكل") templates else templates.filter { it.category == category }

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
