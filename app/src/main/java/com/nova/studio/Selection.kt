package com.nova.studio

import kotlin.math.max
import kotlin.math.min

/**
 * Selection masks: rectangles and free-hand polygons, plus gradient colour
 * mixing. Pure functions so the geometry can be tested on the host. A mask is
 * one byte per pixel (0 or 255), laid over the document fractions.
 */
object Selection {

    /** Mask covering the rectangle spanned by two document-fraction corners. */
    fun rectMask(w: Int, h: Int, fx0: Float, fy0: Float, fx1: Float, fy1: Float): IntArray {
        val out = IntArray(w * h)
        if (w <= 0 || h <= 0) return out
        val xa = (min(fx0, fx1).coerceIn(0f, 1f) * w).toInt().coerceIn(0, w)
        val xb = (max(fx0, fx1).coerceIn(0f, 1f) * w).toInt().coerceIn(0, w)
        val ya = (min(fy0, fy1).coerceIn(0f, 1f) * h).toInt().coerceIn(0, h)
        val yb = (max(fy0, fy1).coerceIn(0f, 1f) * h).toInt().coerceIn(0, h)
        for (y in ya until yb) {
            val row = y * w
            for (x in xa until xb) out[row + x] = 255
        }
        return out
    }

    /**
     * Mask of the polygon through [pts] (pairs of document fractions), filled
     * with the even-odd rule, which is what a free-hand lasso needs.
     */
    fun polygonMask(w: Int, h: Int, pts: FloatArray): IntArray {
        val out = IntArray(w * h)
        val n = pts.size / 2
        if (w <= 0 || h <= 0 || n < 3) return out
        val xs = DoubleArray(n)
        val ys = DoubleArray(n)
        for (i in 0 until n) {
            xs[i] = (pts[i * 2].coerceIn(0f, 1f) * w).toDouble()
            ys[i] = (pts[i * 2 + 1].coerceIn(0f, 1f) * h).toDouble()
        }
        val cross = DoubleArray(n)
        for (y in 0 until h) {
            val sy = y + 0.5
            var count = 0
            for (i in 0 until n) {
                val j = (i + 1) % n
                val y1 = ys[i]
                val y2 = ys[j]
                if ((y1 <= sy && y2 > sy) || (y2 <= sy && y1 > sy)) {
                    val t = (sy - y1) / (y2 - y1)
                    cross[count++] = xs[i] + t * (xs[j] - xs[i])
                }
            }
            if (count < 2) continue
            val spans = cross.copyOf(count).also { it.sort() }
            var k = 0
            while (k + 1 < count) {
                val xa = max(0.0, spans[k])
                val xb = min(w.toDouble(), spans[k + 1])
                var x = kotlin.math.ceil(xa - 0.5).toInt()
                val end = kotlin.math.floor(xb - 0.5).toInt()
                while (x <= end) {
                    if (x in 0 until w) out[y * w + x] = 255
                    x++
                }
                k += 2
            }
        }
        return out
    }

    /** Bounding box of the selected pixels as {x0, y0, x1, y1}, or null when empty. */
    fun bounds(mask: IntArray, w: Int, h: Int): IntArray? {
        var x0 = w
        var y0 = h
        var x1 = -1
        var y1 = -1
        for (y in 0 until h) for (x in 0 until w) {
            if (mask[y * w + x] > 0) {
                if (x < x0) x0 = x
                if (y < y0) y0 = y
                if (x > x1) x1 = x
                if (y > y1) y1 = y
            }
        }
        return if (x1 < 0) null else intArrayOf(x0, y0, x1, y1)
    }

    /** Mixes two ARGB colours, [t] running 0..1 from [from] to [to]. */
    fun mix(from: Int, to: Int, t: Float): Int {
        val f = t.coerceIn(0f, 1f)
        fun channel(shift: Int): Int {
            val a = (from shr shift) and 0xFF
            val b = (to shr shift) and 0xFF
            return (a + (b - a) * f).toInt().coerceIn(0, 255)
        }
        return (channel(24) shl 24) or (channel(16) shl 16) or (channel(8) shl 8) or channel(0)
    }
}
