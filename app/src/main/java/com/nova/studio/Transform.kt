package com.nova.studio

/**
 * Layer transform maths for the canvas gestures, kept pure so it can be tested
 * on the host. Positions are document fractions; scale and rotation are what a
 * LayerDef stores.
 */
object Transform {

    const val MIN_SCALE = 0.05f
    const val MAX_SCALE = 3f

    /** New centre after a drag of [dxDoc] x [dyDoc] document fractions. */
    fun move(cx: Float, cy: Float, dxDoc: Float, dyDoc: Float, snap: Boolean): FloatArray {
        var nx = (cx + dxDoc).coerceIn(0f, 1f)
        var ny = (cy + dyDoc).coerceIn(0f, 1f)
        if (snap) {
            val p = Snap.pair(nx, ny)
            nx = p[0]
            ny = p[1]
        }
        return floatArrayOf(nx, ny)
    }

    /** Scale after a pinch of [zoom], clamped to what a layer may use. */
    fun scaled(scale: Float, zoom: Float): Float = (scale * zoom).coerceIn(MIN_SCALE, MAX_SCALE)

    /** Rotation after a twist of [delta] degrees, wrapped into -180..180. */
    fun rotated(rot: Float, delta: Float): Float {
        var r = (rot + delta) % 360f
        if (r > 180f) r -= 360f
        if (r < -180f) r += 360f
        return r
    }
}
