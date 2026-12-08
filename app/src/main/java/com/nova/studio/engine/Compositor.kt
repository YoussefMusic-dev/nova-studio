package com.nova.studio.engine

import kotlin.math.cos
import kotlin.math.sin

/** How a layer is mixed into what is under it. */
enum class BlendMode(val label: String) {
    Normal("عادي"),
    Multiply("ضرب"),
    Screen("شاشة"),
    Overlay("تراكب"),
    Add("إضافة")
}

/**
 * CPU compositor for image layers. The layer is placed with its centre at (cx, cy),
 * scaled and rotated, then blended over the base in place.
 */
object Compositor {

    fun draw(
        base: ImgBuffer,
        layer: ImgBuffer,
        cx: Float,
        cy: Float,
        scale: Float,
        rotDeg: Float,
        opacity: Float,
        mode: BlendMode,
        mask: IntArray? = null,
        clip: IntArray? = null
    ): ImgBuffer {
        val op = opacity.coerceIn(0f, 1f)
        if (op <= 0f || scale <= 0.0001f || layer.width <= 0 || layer.height <= 0) return base
        val rad = Math.toRadians(-rotDeg.toDouble())
        val c = cos(rad).toFloat()
        val s = sin(rad).toFloat()
        val lw = layer.width
        val lh = layer.height
        val inv = 1f / scale
        val out = base.px
        val src = layer.px
        val halfW = lw * 0.5f
        val halfH = lh * 0.5f
        for (y in 0 until base.height) {
            val dy = y + 0.5f - cy
            val row = y * base.width
            for (x in 0 until base.width) {
                val dx = x + 0.5f - cx
                val lx = (dx * c - dy * s) * inv + halfW
                val ly = (dx * s + dy * c) * inv + halfH
                if (lx < 0f || ly < 0f || lx >= lw || ly >= lh) continue
                val idx = ly.toInt() * lw + lx.toInt()
                val sp = src[idx]
                var sa = ((sp ushr 24) and 0xFF) / 255f * op
                if (mask != null) {
                    val mv = mask[idx]
                    if (mv <= 0) continue
                    sa *= mv / 255f
                }
                val i = row + x
                if (clip != null) {
                    val cv = clip[i]
                    if (cv <= 0) continue
                    sa *= cv / 255f
                }
                if (sa <= 0.001f) continue
                out[i] = blendPixel(out[i], sp, sa, mode)
            }
        }
        return base
    }

    /**
     * Where a layer is visible in document space, as 0..255 per pixel. Used as the
     * clipping mask for the layer that clips to it.
     */
    fun coverage(
        w: Int,
        h: Int,
        layer: ImgBuffer,
        cx: Float,
        cy: Float,
        scale: Float,
        rotDeg: Float,
        mask: IntArray? = null
    ): IntArray {
        val out = IntArray(w * h)
        if (scale <= 0.0001f || layer.width <= 0 || layer.height <= 0) return out
        val rad = Math.toRadians(-rotDeg.toDouble())
        val c = cos(rad).toFloat()
        val s = sin(rad).toFloat()
        val lw = layer.width
        val lh = layer.height
        val inv = 1f / scale
        val src = layer.px
        val halfW = lw * 0.5f
        val halfH = lh * 0.5f
        for (y in 0 until h) {
            val dy = y + 0.5f - cy
            val row = y * w
            for (x in 0 until w) {
                val dx = x + 0.5f - cx
                val lx = (dx * c - dy * s) * inv + halfW
                val ly = (dx * s + dy * c) * inv + halfH
                if (lx < 0f || ly < 0f || lx >= lw || ly >= lh) continue
                val idx = ly.toInt() * lw + lx.toInt()
                var a = (src[idx] ushr 24) and 0xFF
                if (mask != null) a = a * mask[idx] / 255
                if (a > 0) out[row + x] = a
            }
        }
        return out
    }

    private fun blendPixel(dst: Int, src: Int, a: Float, mode: BlendMode): Int {
        val dr = (dst shr 16) and 0xFF
        val dg = (dst shr 8) and 0xFF
        val db = dst and 0xFF
        val sr = (src shr 16) and 0xFF
        val sg = (src shr 8) and 0xFF
        val sb = src and 0xFF
        val r = (dr + (mix(dr, sr, mode) - dr) * a).toInt().coerceIn(0, 255)
        val g = (dg + (mix(dg, sg, mode) - dg) * a).toInt().coerceIn(0, 255)
        val b = (db + (mix(db, sb, mode) - db) * a).toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }

    private fun mix(d: Int, s: Int, mode: BlendMode): Int = when (mode) {
        BlendMode.Normal -> s
        BlendMode.Multiply -> d * s / 255
        BlendMode.Screen -> 255 - (255 - d) * (255 - s) / 255
        BlendMode.Overlay -> if (d < 128) 2 * d * s / 255 else 255 - 2 * (255 - d) * (255 - s) / 255
        BlendMode.Add -> minOf(255, d + s)
    }
}
