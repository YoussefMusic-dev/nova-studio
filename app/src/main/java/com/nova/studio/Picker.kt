package com.nova.studio

import android.graphics.Bitmap

/** Colour sampling for the eyedropper, kept pure so it can be tested on the host. */
object Picker {

    /** The colour of [bmp] at document fractions (0..1), clamped to the edges. */
    fun colorAt(bmp: Bitmap, fx: Float, fy: Float): Int {
        if (bmp.width <= 0 || bmp.height <= 0) return 0
        val x = (fx.coerceIn(0f, 1f) * (bmp.width - 1)).toInt()
        val y = (fy.coerceIn(0f, 1f) * (bmp.height - 1)).toInt()
        return bmp.getPixel(x, y)
    }

    /** Opaque version of a sampled colour, which is what a brush can paint. */
    fun opaque(color: Int): Int = (color and 0x00FFFFFF) or 0xFF000000.toInt()
}
