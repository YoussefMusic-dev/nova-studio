package com.nova.studio

/**
 * Editor layout rules, kept pure so they can be tested on the host JVM.
 * A wide screen (tablet or landscape phone) puts the tool panel beside the
 * canvas; a narrow one keeps it under the canvas.
 */
object EditorLayout {
    /** Width in dp from which the panel moves to the side. */
    const val WIDE_MIN_DP = 720

    /** Width of the side panel in dp when the screen is wide. */
    const val SIDE_PANEL_DP = 340

    fun isWide(widthDp: Int): Boolean = widthDp >= WIDE_MIN_DP
}
