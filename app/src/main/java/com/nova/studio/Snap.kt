package com.nova.studio

import kotlin.math.abs

/**
 * Snapping and guides for layer positions, kept pure so they can be tested on
 * the host. Positions are document fractions (0..1), so a guide is just a
 * fraction the layer centre likes to land on.
 */
object Snap {

    /** Where the guides sit: quarter lines and the middle of the document. */
    val GUIDES = floatArrayOf(0.25f, 0.5f, 0.75f)

    /** How close a position must be, in document fractions, before it snaps. */
    const val TOLERANCE = 0.02f

    /** [v] moved onto the nearest guide when it is within [tolerance], else unchanged. */
    fun value(v: Float, tolerance: Float = TOLERANCE): Float {
        var best = v
        var bestDistance = tolerance
        for (g in GUIDES) {
            val d = abs(v - g)
            if (d <= bestDistance) {
                bestDistance = d
                best = g
            }
        }
        return best
    }

    /** Snaps both axes of a layer centre. */
    fun pair(cx: Float, cy: Float, tolerance: Float = TOLERANCE): FloatArray =
        floatArrayOf(value(cx, tolerance), value(cy, tolerance))
}
