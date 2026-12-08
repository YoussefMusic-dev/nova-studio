package com.nova.studio

import android.graphics.Bitmap

/**
 * Photo collage: a grid of cells, one photo fitted and centred in each. The result is
 * a normal document (background plus image layers), so every photo stays movable and
 * replaceable in the editor.
 */
object Collage {

    private const val GAP = 0.012f

    /** Cell rectangles in document fractions: x, y, width, height. */
    fun grid(count: Int): List<FloatArray> {
        if (count <= 0) return emptyList()
        val cols: Int
        val rows: Int
        when {
            count == 1 -> { cols = 1; rows = 1 }
            count == 2 -> { cols = 1; rows = 2 }
            count <= 4 -> { cols = 2; rows = 2 }
            count <= 6 -> { cols = 2; rows = 3 }
            else -> { cols = 3; rows = 3 }
        }
        val cellW = (1f - GAP * (cols + 1)) / cols
        val cellH = (1f - GAP * (rows + 1)) / rows
        val out = ArrayList<FloatArray>()
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                if (out.size >= count) return out
                out.add(
                    floatArrayOf(
                        GAP + c * (cellW + GAP),
                        GAP + r * (cellH + GAP),
                        cellW,
                        cellH
                    )
                )
            }
        }
        return out
    }

    fun build(
        bitmaps: List<Bitmap>,
        docW: Int = 1080,
        docH: Int = 1080
    ): Triple<Bitmap, List<LayerDef>, Map<Int, Bitmap>> {
        val bg = Design.blank(docW, docH, 0xFF101018.toInt())
        val cells = grid(bitmaps.size)
        val layers = ArrayList<LayerDef>()
        val maps = HashMap<Int, Bitmap>()
        var id = 700
        for (i in bitmaps.indices) {
            val bmp = bitmaps[i]
            val cell = cells.getOrNull(i) ?: continue
            if (bmp.width <= 0 || bmp.height <= 0) continue
            val aspect = bmp.height.toFloat() / bmp.width
            // cell height expressed in document-width units, so one scale fits both axes
            val cellHInWidthUnits = cell[3] * docH / docW
            var widthFrac = cell[2]
            if (widthFrac * aspect > cellHInWidthUnits) widthFrac = cellHInWidthUnits / aspect
            val layerId = id++
            layers.add(
                LayerDef(
                    id = layerId,
                    name = "صورة " + (i + 1),
                    srcPath = "collage:" + layerId,
                    cx = cell[0] + cell[2] / 2f,
                    cy = cell[1] + cell[3] / 2f,
                    scale = widthFrac
                )
            )
            maps[layerId] = bmp
        }
        return Triple(bg, layers, maps)
    }
}
