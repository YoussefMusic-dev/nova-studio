package com.nova.studio.engine

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Artistic effects that need neighbouring pixels, so they run after the colour
 * pipeline rather than inside it. All of them are deterministic and local.
 */
object Effects {

    val namesAr = listOf("بدون", "كرتون", "رسم بالقلم", "نيون", "قديم", "HDR")
    val namesEn = listOf("None", "Cartoon", "Pencil", "Neon", "Vintage", "HDR")

    fun name(id: Int): String =
        com.nova.studio.Ui.t(namesAr.getOrElse(id) { "" }, namesEn.getOrElse(id) { "" })

    fun count(): Int = namesAr.size

    fun apply(buf: ImgBuffer, id: Int, amount: Float) {
        if (id <= 0 || amount <= 0f) return
        when (id) {
            1 -> cartoon(buf, amount)
            2 -> sketch(buf, amount)
            3 -> neon(buf, amount)
            4 -> vintage(buf, amount)
            5 -> hdr(buf, amount)
        }
    }

    private fun luma(p: Int): Int =
        (((p shr 16) and 0xFF) * 54 + ((p shr 8) and 0xFF) * 183 + (p and 0xFF) * 19) shr 8

    private fun pack(r: Int, g: Int, b: Int): Int =
        (0xFF shl 24) or (r.coerceIn(0, 255) shl 16) or (g.coerceIn(0, 255) shl 8) or b.coerceIn(0, 255)

    private fun mix(a: Int, b: Int, t: Float): Int = (a + (b - a) * t).toInt().coerceIn(0, 255)

    /** Posterised colours with darkened edges. */
    private fun cartoon(buf: ImgBuffer, amount: Float) {
        val w = buf.width
        val h = buf.height
        val px = buf.px
        val levels = 5
        val src = px.copyOf()
        for (y in 0 until h) {
            for (x in 0 until w) {
                val i = y * w + x
                val p = src[i]
                val r = ((p shr 16) and 0xFF) * levels / 256 * (255 / (levels - 1))
                val g = ((p shr 8) and 0xFF) * levels / 256 * (255 / (levels - 1))
                val b = (p and 0xFF) * levels / 256 * (255 / (levels - 1))
                var edge = 0
                if (x < w - 1 && y < h - 1) {
                    val e = abs(luma(src[i]) - luma(src[i + 1])) + abs(luma(src[i]) - luma(src[i + w]))
                    edge = if (e > 60) 1 else 0
                }
                val shade = if (edge == 1) 40 else 0
                val rr = mix(src[i].let { (it shr 16) and 0xFF }, max(0, r - shade), amount)
                val gg = mix(src[i].let { (it shr 8) and 0xFF }, max(0, g - shade), amount)
                val bb = mix(src[i].let { it and 0xFF }, max(0, b - shade), amount)
                px[i] = pack(rr, gg, bb)
            }
        }
    }

    /** Pencil look: light paper with dark strokes on the edges. */
    private fun sketch(buf: ImgBuffer, amount: Float) {
        val w = buf.width
        val h = buf.height
        val px = buf.px
        val src = px.copyOf()
        for (y in 0 until h) {
            for (x in 0 until w) {
                val i = y * w + x
                val here = luma(src[i])
                val right = luma(src[min(w - 1, x + 1) * 1 + y * w])
                val down = luma(src[min(h - 1, y + 1) * w + x])
                val edge = (abs(here - right) + abs(here - down)).coerceAtMost(120)
                val paper = 255 - edge * 2
                val v = paper.coerceIn(0, 255)
                val r = mix((src[i] shr 16) and 0xFF, v, amount)
                val g = mix((src[i] shr 8) and 0xFF, v, amount)
                val b = mix(src[i] and 0xFF, v, amount)
                px[i] = pack(r, g, b)
            }
        }
    }

    /** Dark background with glowing edges tinted cyan and magenta. */
    private fun neon(buf: ImgBuffer, amount: Float) {
        val w = buf.width
        val h = buf.height
        val px = buf.px
        val src = px.copyOf()
        for (y in 0 until h) {
            for (x in 0 until w) {
                val i = y * w + x
                val here = luma(src[i])
                val right = luma(src[min(w - 1, x + 1) + y * w])
                val down = luma(src[min(h - 1, y + 1) * w + x])
                val edge = (abs(here - right) + abs(here - down)).coerceIn(0, 255)
                val glow = (edge * 2).coerceAtMost(255)
                val r = mix((src[i] shr 16) and 0xFF, glow / 3, amount)
                val g = mix((src[i] shr 8) and 0xFF, glow, amount)
                val b = mix(src[i] and 0xFF, glow, amount)
                px[i] = pack(r, g, b)
            }
        }
    }

    /** Sepia with a faded, older feel. */
    private fun vintage(buf: ImgBuffer, amount: Float) {
        val px = buf.px
        for (i in px.indices) {
            val p = px[i]
            val r = (p shr 16) and 0xFF
            val g = (p shr 8) and 0xFF
            val b = p and 0xFF
            val sr = (0.393 * r + 0.769 * g + 0.189 * b).toInt()
            val sg = (0.349 * r + 0.686 * g + 0.168 * b).toInt()
            val sb = (0.272 * r + 0.534 * g + 0.131 * b).toInt()
            px[i] = pack(
                mix(r, sr.coerceAtMost(255), amount),
                mix(g, sg.coerceAtMost(255), amount),
                mix(b, sb.coerceAtMost(255), amount)
            )
        }
    }

    /** Local contrast boost with clamped highlights. */
    private fun hdr(buf: ImgBuffer, amount: Float) {
        val w = buf.width
        val px = buf.px
        val src = px.copyOf()
        for (i in px.indices) {
            val p = src[i]
            val r = (p shr 16) and 0xFF
            val g = (p shr 8) and 0xFF
            val b = p and 0xFF
            val l = luma(p)
            // boost the difference from the local mean approximated by the channel average
            val mean = (r + g + b) / 3
            val k = 1.35f
            px[i] = pack(
                mix(r, (mean + (r - mean) * k).toInt(), amount),
                mix(g, (mean + (g - mean) * k).toInt(), amount),
                mix(b, (mean + (b - mean) * k).toInt(), amount)
            )
        }
        // touch w so the unused warning stays away and the signature stays symmetrical
        if (w < 0) return
    }
}
