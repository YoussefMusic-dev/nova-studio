package com.nova.studio

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.nova.studio.engine.Adjust
import com.nova.studio.engine.Blur
import com.nova.studio.engine.Geo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class Tool(val label: String) {
    Adjust("تعديل"),
    Filters("فلاتر"),
    Hsl("HSL"),
    Curves("منحنيات"),
    Crop("قص"),
    Perspective("منظور"),
    Blur("بلور")
}

/** One point in the edit history: geometry plus colour parameters, deep copied. */
class Snapshot(val geo: GeoState, val adjust: Adjust)

class EditorVm(val appContext: Context, val source: Bitmap, val previewSrc: Bitmap) {

    private val undoStack = ArrayDeque<Snapshot>()
    private val redoStack = ArrayDeque<Snapshot>()
    private var gestureStart: Snapshot? = null
    var canUndo by mutableStateOf(false)
    var canRedo by mutableStateOf(false)
    var dirty by mutableStateOf(false)

    var geo by mutableStateOf(GeoState())
    var adjust by mutableStateOf(Adjust())
    var tool by mutableStateOf(Tool.Adjust)
    var preview by mutableStateOf<Bitmap?>(null)
    var saving by mutableStateOf(false)
    var busyLabel by mutableStateOf<String?>(null)
    var message by mutableStateOf<String?>(null)
    var showExport by mutableStateOf(false)
    var format by mutableStateOf(OutFormat.JPG)
    var quality by mutableStateOf(95f)
    var hslBand by mutableStateOf(0)

    val previewMode: PreviewMode
        get() = when (tool) {
            Tool.Crop -> PreviewMode.Crop
            Tool.Perspective -> PreviewMode.Perspective
            else -> PreviewMode.Normal
        }

    private fun snapshot(): Snapshot = Snapshot(
        geo.copy(crop = geo.crop.copyOf(), quad = geo.quad?.copyOf()),
        adjust.copy()
    )

    private fun pushUndo(s: Snapshot) {
        undoStack.addLast(s)
        while (undoStack.size > 40) undoStack.removeFirst()
        redoStack.clear()
        canUndo = true
        canRedo = false
    }

    /** One undo entry for a discrete change. */
    fun record(block: () -> Unit) {
        pushUndo(snapshot())
        block()
        dirty = true
    }

    /** Sliders and drags: history is pushed once per gesture, not per pixel. */
    fun beginGesture() {
        if (gestureStart == null) gestureStart = snapshot()
    }

    fun endGesture() {
        val start = gestureStart ?: return
        gestureStart = null
        pushUndo(start)
        dirty = true
    }

    fun undo() {
        if (undoStack.isEmpty()) return
        redoStack.addLast(snapshot())
        val s = undoStack.removeLast()
        geo = s.geo
        adjust = s.adjust
        canUndo = undoStack.isNotEmpty()
        canRedo = true
        dirty = true
    }

    fun redo() {
        if (redoStack.isEmpty()) return
        undoStack.addLast(snapshot())
        val s = redoStack.removeLast()
        geo = s.geo
        adjust = s.adjust
        canUndo = true
        canRedo = redoStack.isNotEmpty()
        dirty = true
    }

    fun updateAdjust(block: (Adjust) -> Unit) {
        val next = adjust.copy()
        block(next)
        adjust = next
    }

    /** Bumps state after a curve point was mutated in place. */
    fun touchAdjust() = updateAdjust { }

    fun resetAdjust() = record { updateAdjust { it.reset() } }

    fun setRotation(deg: Float) {
        geo = geo.copy(
            rotation = deg,
            crop = Geo.centeredMaxCrop(source.width, source.height, deg, geo.aspect)
        )
    }

    fun setAspect(aspect: Float) = record {
        geo = geo.copy(
            aspect = aspect,
            crop = Geo.centeredMaxCrop(source.width, source.height, geo.rotation, aspect)
        )
    }

    fun setCrop(crop: FloatArray) {
        geo = geo.copy(crop = crop)
    }

    fun toggleFlipH() = record { geo = geo.copy(flipH = !geo.flipH) }

    fun toggleFlipV() = record { geo = geo.copy(flipV = !geo.flipV) }

    fun resetGeometry() = record { geo = GeoState() }

    fun setQuad(quad: FloatArray?) {
        geo = geo.copy(quad = quad)
    }

    fun resetQuad() = record { geo = geo.copy(quad = null) }

    fun outputSize(): IntArray = Renderer.outputSize(source.width, source.height, geo)

    /** Strips a flat border from the photo: measured on a small render, stored as the crop. */
    suspend fun autoTrimEdges() {
        busyLabel = "بحسب القص التلقائي…"
        try {
            val trim = withContext(Dispatchers.Default) {
                val bmp = Renderer.renderPreview(
                    previewSrc, geo, Adjust(), 900, 900, PreviewMode.Crop
                )
                val buf = Renderer.toBuffer(bmp)
                bmp.recycle()
                Geo.autoTrim(buf, 8)
            }
            record { setCrop(trim) }
        } catch (t: Throwable) {
            message = "القص التلقائي ما نجحش"
        } finally {
            busyLabel = null
        }
    }

    /** Gray-world white balance measured on the current photo. */
    suspend fun autoWhiteBalance() {
        busyLabel = "بحسب توازن الأبيض…"
        try {
            val gains = withContext(Dispatchers.Default) {
                val small = Bitmap.createScaledBitmap(
                    previewSrc,
                    maxOf(1, previewSrc.width / 3),
                    maxOf(1, previewSrc.height / 3),
                    true
                )
                val buf = Renderer.toBuffer(small)
                small.recycle()
                Blur.autoWhiteBalance(buf)
            }
            record {
                updateAdjust {
                    it.wbR = gains[0]
                    it.wbG = gains[1]
                    it.wbB = gains[2]
                }
            }
            message = "اتظبط توازن الأبيض"
        } catch (t: Throwable) {
            message = "توازن الأبيض ما نجحش"
        } finally {
            busyLabel = null
        }
    }

    suspend fun doExport() {
        if (saving) return
        saving = true
        try {
            val bmp = withContext(Dispatchers.Default) { Renderer.renderFull(source, geo, adjust) }
            withContext(Dispatchers.IO) { ImageIo.save(appContext, bmp, format, quality.toInt()) }
            bmp.recycle()
            showExport = false
            message = "تم الحفظ في المعرض"
        } catch (t: Throwable) {
            message = "التصدير ما نجحش: " + (t.message ?: t.javaClass.simpleName)
        } finally {
            saving = false
        }
    }
}
