package com.nova.studio

import android.graphics.Bitmap
import com.nova.studio.engine.Adjust
import com.nova.studio.engine.ColorPipeline
import com.nova.studio.engine.Compositor
import com.nova.studio.engine.Effects
import com.nova.studio.engine.Geo
import com.nova.studio.engine.ImgBuffer
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class PreviewMode {
    /** Everything: perspective, rotation, flip, crop, colour. */
    Normal,
    /** Crop screen: rotation and flip applied, crop box shown on top. */
    Crop,
    /** Perspective screen: the raw photo, so the quad can be dragged on it. */
    Perspective
}

object Renderer {

    private val FULL_CROP = floatArrayOf(0f, 0f, 1f, 1f)

    fun toBuffer(bmp: Bitmap): ImgBuffer {
        val w = bmp.width
        val h = bmp.height
        val px = IntArray(w * h)
        bmp.getPixels(px, 0, w, 0, 0, w, h)
        return ImgBuffer(w, h, px)
    }

    fun toBitmap(buf: ImgBuffer): Bitmap =
        Bitmap.createBitmap(buf.px, buf.width, buf.height, Bitmap.Config.ARGB_8888)

    /** Output pixel size of the document at a given source resolution. */
    fun outputSize(srcW: Int, srcH: Int, geo: GeoState): IntArray {
        val bounds = Geo.rotatedBounds(srcW, srcH, geo.rotation)
        val w = max(1, (geo.crop[2] * bounds[0]).roundToInt())
        val h = max(1, (geo.crop[3] * bounds[1]).roundToInt())
        return intArrayOf(w, h)
    }

    private fun quadPixels(quad: FloatArray?, w: Int, h: Int): FloatArray? {
        if (quad == null) return null
        val out = FloatArray(8)
        for (i in 0 until 4) {
            out[i * 2] = quad[i * 2] * w
            out[i * 2 + 1] = quad[i * 2 + 1] * h
        }
        return out
    }

    fun renderPreview(
        src: Bitmap,
        geo: GeoState,
        adjust: Adjust,
        boxW: Int,
        boxH: Int,
        mode: PreviewMode,
        effectId: Int = 0,
        effectAmount: Float = 1f
    ): Bitmap {
        val rotation = if (mode == PreviewMode.Perspective) 0f else geo.rotation
        val flipH = mode != PreviewMode.Perspective && geo.flipH
        val flipV = mode != PreviewMode.Perspective && geo.flipV
        val crop = if (mode == PreviewMode.Normal) geo.crop else FULL_CROP
        val quad = if (mode == PreviewMode.Normal) quadPixels(geo.quad, src.width, src.height) else null
        val bounds = Geo.rotatedBounds(src.width, src.height, rotation)
        val cropW = max(1e-3f, crop[2] * bounds[0])
        val cropH = max(1e-3f, crop[3] * bounds[1])
        val scale = min(boxW / cropW, boxH / cropH)
        val outW = max(1, (cropW * scale).roundToInt())
        val outH = max(1, (cropH * scale).roundToInt())
        val buf = Geo.render(toBuffer(src), rotation, flipH, flipV, crop, quad, outW, outH)
        ColorPipeline.apply(buf, adjust)
        Effects.apply(buf, effectId, effectAmount)
        return toBitmap(buf)
    }

    /**
     * Draws image layers over a rendered base, in list order. Placement is stored as
     * fractions of the document size, so the same layer list works for the small
     * preview and the full resolution export.
     */
    fun applyLayers(base: Bitmap, layers: List<Triple<LayerDef, Bitmap, IntArray?>>): Bitmap {
        if (layers.isEmpty()) return base
        var buf = toBuffer(base)
        var lastCoverage: IntArray? = null
        val anyClip = layers.any { it.first.clipTo != 0 }
        for ((def, bmp, mask) in layers) {
            if (!def.visible || def.opacity <= 0f || bmp.width <= 0 || bmp.height <= 0) continue
            val lb = toBuffer(bmp)
            val target = def.scale * buf.width
            val cx = def.cx * buf.width
            val cy = def.cy * buf.height
            val pxScale = target / lb.width
            buf = Compositor.draw(
                buf, lb, cx, cy, pxScale,
                def.rot, def.opacity, def.blend, mask,
                if (def.clipTo != 0) lastCoverage else null
            )
            lastCoverage = if (anyClip) {
                Compositor.coverage(buf.width, buf.height, lb, cx, cy, pxScale, def.rot, mask)
            } else null
        }
        return toBitmap(buf)
    }

    /** Full resolution render, used for export. */
    fun renderFull(
        src: Bitmap,
        geo: GeoState,
        adjust: Adjust,
        effectId: Int = 0,
        effectAmount: Float = 1f,
        outW: Int = 0,
        outH: Int = 0
    ): Bitmap {
        val natural = outputSize(src.width, src.height, geo)
        val size = if (outW > 0 && outH > 0) intArrayOf(outW, outH) else natural
        val quad = quadPixels(geo.quad, src.width, src.height)
        val buf = Geo.render(toBuffer(src), geo.rotation, geo.flipH, geo.flipV, geo.crop, quad, size[0], size[1])
        ColorPipeline.apply(buf, adjust)
        Effects.apply(buf, effectId, effectAmount)
        return toBitmap(buf)
    }
}
