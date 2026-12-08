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

enum class Tool(val labelAr: String, val labelEn: String) {
    Adjust("تعديل", "Adjust"),
    Filters("فلاتر", "Filters"),
    Hsl("HSL", "HSL"),
    Curves("منحنيات", "Curves"),
    Crop("قص", "Crop"),
    Perspective("منظور", "Perspective"),
    Blur("بلور", "Blur"),
    Layers("طبقات", "Layers"),
    Draw("رسم", "Draw"),
    Effects("مؤثرات", "Effects"),
    Select("تحديد", "Select")
}

/** Tool name in the current interface language. */
val Tool.label: String get() = Ui.t(labelAr, labelEn)

/** How the Select tool builds a mask. */
enum class SelMode(val labelAr: String, val labelEn: String) {
    Wand("عصا سحرية", "Magic wand"),
    Rect("مستطيل", "Rectangle"),
    Lasso("حر", "Free hand")
}

/** Which brush the drawing tool is using. */
enum class Brush(val labelAr: String, val labelEn: String) {
    Paint("فرشاة", "Brush"),
    Erase("ممحاة", "Eraser"),
    Smudge("سحب", "Smudge"),
    Clone("استنساخ", "Clone");

    val label: String get() = Ui.t(labelAr, labelEn)
}

/** One point in the edit history: geometry plus colour parameters, deep copied. */
class Snapshot(val geo: GeoState, val adjust: Adjust)

class EditorVm(
    val appContext: Context,
    val source: Bitmap,
    val previewSrc: Bitmap,
    val sourceUri: android.net.Uri? = null,
    initialProjectId: String? = null,
    initialName: String = Ui.t("مشروع جديد", "New project"),
    initialGeo: GeoState = GeoState(),
    initialAdjust: Adjust? = null,
    initialLayers: List<LayerDef> = emptyList(),
    initialLayerBitmaps: Map<Int, Bitmap> = emptyMap(),
    initialLayerMasks: Map<Int, IntArray> = emptyMap(),
    initialGroups: List<LayerGroup> = emptyList(),
    initialEffectId: Int = 0,
    initialEffectAmount: Float = 1f
) {

    var projectId by mutableStateOf(initialProjectId)
    var projectName by mutableStateOf(initialName)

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
    var effectId by mutableStateOf(initialEffectId)
    var effectAmount by mutableStateOf(initialEffectAmount)
    /** Custom export size in pixels; 0 means the document's own size. */
    var exportW by mutableStateOf(0)
    var exportH by mutableStateOf(0)

    init {
        geo = initialGeo
        if (initialAdjust != null) adjust = initialAdjust
    }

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

    // ---- layers ----

    var layers by mutableStateOf(initialLayers)
    var selectedLayerId by mutableStateOf(if (initialLayers.isEmpty()) -1 else initialLayers.last().id)
    /** Bumped on every layer change so the preview knows to re-render. */
    var layerKey by mutableStateOf(0)

    private val layerBitmaps = HashMap<Int, Bitmap>().apply { putAll(initialLayerBitmaps) }
    private val layerMasks = HashMap<Int, IntArray>().apply { putAll(initialLayerMasks) }
    private var nextLayerId = if (initialLayers.isEmpty()) 100 else maxOf(100, initialLayers.maxOf { it.id } + 1)

    fun layerBitmap(id: Int): Bitmap? = layerBitmaps[id]

    private fun touchLayers() {
        layerKey++
        dirty = true
    }

    suspend fun addLayer(uri: android.net.Uri) {
        busyLabel = Ui.t("بضيف الطبقة…", "Adding the layer…")
        try {
            val bmp = withContext(Dispatchers.IO) { ImageIo.load(appContext, uri, ImageIo.MAX_SIDE) }
            val id = nextLayerId++
            layerBitmaps[id] = bmp
            val fitted = minOf(1f, bmp.width.toFloat() / maxOf(1, source.width))
            layers = layers + LayerDef(
                id = id,
                name = "طبقة " + (layers.size + 1),
                srcPath = uri.toString(),
                scale = fitted
            )
            selectedLayerId = id
            touchLayers()
        } catch (t: Throwable) {
            message = Ui.t("الطبقة ما انضافتش", "The layer could not be added")
        } finally {
            busyLabel = null
        }
    }

    fun updateLayer(id: Int, block: (LayerDef) -> LayerDef) {
        var hit = false
        layers = layers.map { if (it.id == id) { hit = true; block(it) } else it }
        if (hit) touchLayers()
    }

    fun deleteLayer(id: Int) {
        layers = layers.filterNot { it.id == id }
        if (selectedLayerId == id) selectedLayerId = layers.lastOrNull()?.id ?: -1
        touchLayers()
    }

    fun duplicateLayer(id: Int) {
        val src = layers.firstOrNull { it.id == id } ?: return
        val nid = nextLayerId++
        layerBitmaps[id]?.let { layerBitmaps[nid] = it }
        layers = layers + src.copy(id = nid, name = src.name + " نسخة")
        selectedLayerId = nid
        touchLayers()
    }

    /** delta = +1 moves the layer up in the stack (drawn later). */
    fun moveLayer(id: Int, delta: Int) {
        val from = layers.indexOfFirst { it.id == id }
        if (from < 0) return
        val to = (from + delta).coerceIn(0, layers.size - 1)
        if (to == from) return
        val list = layers.toMutableList()
        val item = list.removeAt(from)
        list.add(to, item)
        layers = list
        touchLayers()
    }

    fun toggleLayer(id: Int) = updateLayer(id) { it.copy(visible = !it.visible) }

    fun setLayerOpacity(id: Int, v: Float) {
        if (locked(id)) return
        updateLayer(id) { it.copy(opacity = v.coerceIn(0f, 1f)) }
    }

    fun setLayerBlend(id: Int, m: com.nova.studio.engine.BlendMode) = updateLayer(id) { it.copy(blend = m) }

    fun setLayerScale(id: Int, v: Float) {
        if (locked(id)) return
        updateLayer(id) { it.copy(scale = v.coerceIn(0.05f, 3f)) }
    }

    fun setLayerRot(id: Int, v: Float) {
        if (locked(id)) return
        updateLayer(id) { it.copy(rot = v) }
    }

    /** One canvas gesture step on the selected layer: move, pinch and twist together. */
    fun transformSelected(dxDoc: Float, dyDoc: Float, zoom: Float, twist: Float) {
        val id = selectedLayerId ?: return
        if (locked(id)) return
        val d = layers.firstOrNull { it.id == id } ?: return
        val p = Transform.move(d.cx, d.cy, dxDoc, dyDoc, snapEnabled)
        updateLayer(id) {
            it.copy(
                cx = p[0], cy = p[1],
                scale = Transform.scaled(it.scale, zoom),
                rot = Transform.rotated(it.rot, twist)
            )
        }
    }

    /** Whether layer positions snap to the guides. */
    var snapEnabled by mutableStateOf(true)

    /** Whether the guide lines are drawn over the canvas. */
    var showGuides by mutableStateOf(true)

    fun setLayerCenter(id: Int, cx: Float, cy: Float) {
        if (locked(id)) return
        val p = if (snapEnabled) Snap.pair(cx, cy) else floatArrayOf(cx, cy)
        updateLayer(id) { it.copy(cx = p[0], cy = p[1]) }
    }

    /** Draws the visible image and text layers over a rendered base. */
    fun compositeLayers(base: Bitmap): Bitmap {
        if (layers.isEmpty()) return base
        val items = ArrayList<Triple<LayerDef, Bitmap, IntArray?>>()
        for (d in layers) {
            if (!d.visible) continue
            val g = if (d.groupId != 0) groups.firstOrNull { it.id == d.groupId } else null
            if (g != null && !g.visible) continue
            val effOpacity = d.opacity * (g?.opacity ?: 1f)
            if (effOpacity <= 0f) continue
            val d2 = if (effOpacity == d.opacity) d else d.copy(opacity = effOpacity)
            val b = if (d.text != null) {
                TextRender.toBitmap(d, base.width, Fonts.typeface(appContext, d.fontId))
            } else if (d.shape != null) {
                ShapeRender.toBitmap(d, base.width)
            } else if (d.frame != null) {
                FrameRender.toBitmap(d, base.width, base.height)
            } else if (d.pattern != null) {
                Patterns.toBitmap(d, base.width, base.height)
            } else {
                if (d.srcPath == null) continue
                layerBitmaps[d.id] ?: continue
            }
            items.add(Triple(d2, b, layerMasks[d.id]))
        }
        if (items.isEmpty()) return base
        return Renderer.applyLayers(base, items)
    }

    // ---- text layers ----

    fun addShape(kind: String) {
        val id = nextLayerId++
        layers = layers + LayerDef(
            id = id,
            name = ShapeRender.label(kind),
            shape = kind,
            scale = 0.35f,
            color = 0xFFFFFFFF.toInt()
        )
        selectedLayerId = id
        touchLayers()
    }

    fun addPattern(kind: String) {
        val id = nextLayerId++
        layers = layers + LayerDef(
            id = id,
            name = Patterns.label(kind),
            pattern = kind,
            scale = 1f,
            color = 0x33FFFFFF.toInt()
        )
        selectedLayerId = id
        touchLayers()
    }

    fun addFrame(kind: String) {
        val id = nextLayerId++
        layers = layers + LayerDef(
            id = id,
            name = FrameRender.label(kind),
            frame = kind,
            scale = 1f,
            color = 0xFFFFFFFF.toInt()
        )
        selectedLayerId = id
        touchLayers()
    }

    fun addTextLayer(text: String = Ui.t("اكتب هنا", "Type here")) {
        val id = nextLayerId++
        layers = layers + LayerDef(
            id = id,
            name = "نص " + (layers.size + 1),
            text = text,
            scale = 1f,
            cx = 0.5f,
            cy = 0.5f
        )
        selectedLayerId = id
        touchLayers()
    }

    fun setLayerText(id: Int, text: String) = updateLayer(id) { it.copy(text = text) }

    fun setLayerFontSize(id: Int, v: Float) = updateLayer(id) { it.copy(fontSize = v.coerceIn(0.01f, 0.4f)) }

    fun setLayerColor(id: Int, c: Int) = updateLayer(id) { it.copy(color = c) }

    fun setLayerFont(id: Int, fontId: String) = updateLayer(id) { it.copy(fontId = fontId) }

    /** Imports a font file chosen by the user and applies it to the selected layer. */
    suspend fun importFont(name: String, bytes: ByteArray) {
        val id = Fonts.import(appContext, name, bytes)
        if (id == null) {
            message = Ui.t("الخط مش صالح", "That font file is not usable")
            return
        }
        val sel = selectedLayerId
        if (sel > 0) setLayerFont(sel, id)
        message = Ui.t("اتضاف الخط", "Font added")
    }

    fun toggleLayerBold(id: Int) = updateLayer(id) { it.copy(bold = !it.bold) }

    fun toggleLayerShadow(id: Int) = updateLayer(id) { it.copy(shadow = !it.shadow) }
    fun toggleLayerOutline(id: Int) = updateLayer(id) { it.copy(outline = !it.outline) }
    fun toggleLayerGlow(id: Int) = updateLayer(id) { it.copy(glow = !it.glow) }
    fun toggleLayerGradient(id: Int) = updateLayer(id) { it.copy(gradient = !it.gradient) }
    fun setLayerLineSpacing(id: Int, v: Float) = updateLayer(id) { it.copy(lineSpacing = v.coerceIn(0.8f, 3f)) }

    // ---- selection ----

    /** Selection mask from the magic wand, at preview resolution. 0 or 255 per pixel. */
    var selection by mutableStateOf<IntArray?>(null)
    var selW by mutableStateOf(0)
    var selH by mutableStateOf(0)
    var selTolerance by mutableStateOf(32)

    /** Which selection gesture the canvas takes: wand tap, rectangle or lasso. */
    var selMode by mutableStateOf(SelMode.Wand)
    var selecting by mutableStateOf(false)

    fun clearSelection() {
        selection = null
        selecting = false
    }

    /** Flood fills from a tapped point on the composited preview. */
    suspend fun magicWand(fx: Float, fy: Float) {
        busyLabel = Ui.t("بحدد المنطقة…", "Selecting the area…")
        try {
            val bmp = withContext(Dispatchers.Default) {
                val base = Renderer.renderPreview(
                    previewSrc, geo, adjust, 320, 320, PreviewMode.Normal, effectId, effectAmount
                )
                compositeLayers(base)
            }
            val w = bmp.width
            val h = bmp.height
            val px = IntArray(w * h)
            bmp.getPixels(px, 0, w, 0, 0, w, h)
            val sx = (fx * w).toInt().coerceIn(0, w - 1)
            val sy = (fy * h).toInt().coerceIn(0, h - 1)
            val target = px[sy * w + sx]
            val tol = selTolerance * 3
            val out = IntArray(w * h)
            val stack = IntArray(w * h)
            var sp = 0
            stack[sp++] = sy * w + sx
            while (sp > 0) {
                val i = stack[--sp]
                if (out[i] != 0) continue
                val p = px[i]
                val dr = kotlin.math.abs(((p shr 16) and 0xFF) - ((target shr 16) and 0xFF))
                val dg = kotlin.math.abs(((p shr 8) and 0xFF) - ((target shr 8) and 0xFF))
                val db = kotlin.math.abs((p and 0xFF) - (target and 0xFF))
                if (dr + dg + db > tol) continue
                out[i] = 255
                val x = i % w
                if (x > 0) stack[sp++] = i - 1
                if (x < w - 1) stack[sp++] = i + 1
                if (i - w >= 0) stack[sp++] = i - w
                if (i + w < w * h) stack[sp++] = i + w
            }
            bmp.recycle()
            selection = out
            selW = w
            selH = h
            message = Ui.t("اتحددت المنطقة", "Area selected")
        } catch (t: Throwable) {
            message = Ui.t("التحديد ما نجحش", "Selection failed")
        } finally {
            busyLabel = null
        }
    }

    /** Rectangular selection from two document-fraction corners. */
    fun selectRect(fx0: Float, fy0: Float, fx1: Float, fy1: Float) {
        val size = 320
        selection = Selection.rectMask(size, size, fx0, fy0, fx1, fy1)
        selW = size
        selH = size
        message = Ui.t("اتحدد المستطيل", "Rectangle selected")
    }

    /** Free-hand (lasso) selection from a list of document-fraction points. */
    fun selectLasso(pts: FloatArray) {
        val size = 320
        selection = Selection.polygonMask(size, size, pts)
        selW = size
        selH = size
        message = Ui.t("اتحدد الشكل الحر", "Free shape selected")
    }

    /** Fills the selection with a two-colour gradient instead of a flat colour. */
    fun fillSelectionGradient(from: Int, to: Int, vertical: Boolean = true) {
        val sel = selection ?: return
        val box = Selection.bounds(sel, selW, selH) ?: return
        val w = source.width
        val h = source.height
        val span = if (vertical) (box[3] - box[1]).coerceAtLeast(1) else (box[2] - box[0]).coerceAtLeast(1)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val px = IntArray(w * h)
        for (y in 0 until h) {
            val my = (y * selH / h).coerceIn(0, selH - 1)
            for (x in 0 until w) {
                val mx = (x * selW / w).coerceIn(0, selW - 1)
                if (sel[my * selW + mx] <= 0) continue
                val sxp = x * selW / w
                val syp = y * selH / h
                val t = if (vertical) (syp - box[1]).toFloat() / span else (sxp - box[0]).toFloat() / span
                px[y * w + x] = Selection.mix(from, to, t)
            }
        }
        bmp.setPixels(px, 0, w, 0, 0, w, h)
        val id = nextLayerId++
        layerBitmaps[id] = bmp
        layers = layers + LayerDef(id = id, name = Ui.t("تدرج", "Gradient"), srcPath = "fill:" + id, scale = 1f)
        selectedLayerId = id
        touchLayers()
        message = Ui.t("اتعمل التدرج", "Gradient filled")
    }

    /** Fills the selection with the brush colour on a new layer. */
    fun fillSelection() {
        val sel = selection ?: return
        val w = source.width
        val h = source.height
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val px = IntArray(w * h)
        for (y in 0 until h) {
            val my = (y * selH / h).coerceIn(0, selH - 1)
            for (x in 0 until w) {
                val mx = (x * selW / w).coerceIn(0, selW - 1)
                if (sel[my * selW + mx] > 0) px[y * w + x] = drawColor
            }
        }
        bmp.setPixels(px, 0, w, 0, 0, w, h)
        val id = nextLayerId++
        layerBitmaps[id] = bmp
        layers = layers + LayerDef(id = id, name = Ui.t("تعبئة", "Fill"), srcPath = "fill:" + id, scale = 1f)
        selectedLayerId = id
        touchLayers()
        message = Ui.t("اتملأت المنطقة", "Area filled")
    }

    /** Erases the selected area from a layer. */
    fun eraseSelectionFromLayer(id: Int) {
        val sel = selection ?: return
        val bmp = layerBitmaps[id] ?: return
        val w = bmp.width
        val h = bmp.height
        val px = IntArray(w * h)
        bmp.getPixels(px, 0, w, 0, 0, w, h)
        for (y in 0 until h) {
            val my = (y * selH / h).coerceIn(0, selH - 1)
            for (x in 0 until w) {
                val mx = (x * selW / w).coerceIn(0, selW - 1)
                if (sel[my * selW + mx] > 0) px[y * w + x] = 0
            }
        }
        bmp.setPixels(px, 0, w, 0, 0, w, h)
        layerKey++
        dirty = true
        message = Ui.t("اتمسحت المنطقة", "Area erased")
    }

    // ---- drawing ----

    var drawColor by mutableStateOf(0xFFFFFFFF.toInt())
    var drawSize by mutableStateOf(0.02f)
    var drawErase by mutableStateOf(false)

    /** While true, a tap on the canvas picks the colour under the finger. */
    var eyedropper by mutableStateOf(false)
    var brush by mutableStateOf(Brush.Paint)
    /** Where the clone stamp copies from, in document fractions. */
    var cloneFrom by mutableStateOf<FloatArray?>(null)
    var pickingCloneSource by mutableStateOf(false)
    private var strokeOffset: FloatArray? = null
    private var drawLayerId = -1

    /** The layer brush strokes go into, created on first use. */
    fun ensureDrawLayer(): Int {
        val existing = layers.firstOrNull { it.id == drawLayerId }
        if (existing != null && layerBitmaps[drawLayerId] != null) return drawLayerId
        val id = nextLayerId++
        val bmp = Bitmap.createBitmap(
            source.width.coerceAtLeast(1), source.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888
        )
        layerBitmaps[id] = bmp
        layers = layers + LayerDef(id = id, name = "رسم " + (layers.size + 1), srcPath = "draw:" + id, scale = 1f)
        drawLayerId = id
        selectedLayerId = id
        touchLayers()
        return id
    }

    /** Picks the clone stamp's source point on the next tap. */
    fun setCloneSource(fx: Float, fy: Float) {
        cloneFrom = floatArrayOf(fx, fy)
        pickingCloneSource = false
        message = Ui.t("اتحدد مصدر الاستنساخ", "Clone source set")
    }

    /** Draws a segment in document fractions, so the stroke matches the preview. */
    fun paintStroke(fx0: Float, fy0: Float, fx1: Float, fy1: Float) {
        when (brush) {
            Brush.Smudge -> {
                smudgeSegment(fx0, fy0, fx1, fy1)
                return
            }
            Brush.Clone -> {
                cloneSegment(fx0, fy0, fx1, fy1)
                return
            }
            else -> Unit
        }
        val id = ensureDrawLayer()
        val bmp = layerBitmaps[id] ?: return
        val def = layers.firstOrNull { it.id == id } ?: return
        if (def.locked) return
        val w = bmp.width.toFloat()
        val h = bmp.height.toFloat()
        val canvas = android.graphics.Canvas(bmp)
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            style = android.graphics.Paint.Style.STROKE
            strokeCap = android.graphics.Paint.Cap.ROUND
            strokeJoin = android.graphics.Paint.Join.ROUND
            strokeWidth = (drawSize * w).coerceAtLeast(1f)
            if (drawErase) {
                xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.CLEAR)
                alpha = 255
            } else {
                color = drawColor
                alpha = 255
            }
        }
        canvas.drawLine(fx0 * w, fy0 * h, fx1 * w, fy1 * h, paint)
        layerKey++
        dirty = true
    }

    /** Pulls colour from where the finger was into where it is now. */
    private fun smudgeSegment(fx0: Float, fy0: Float, fx1: Float, fy1: Float) {
        val id = ensureDrawLayer()
        val bmp = layerBitmaps[id] ?: return
        val radius = (drawSize * bmp.width).coerceAtLeast(2f)
        val canvas = android.graphics.Canvas(bmp)
        canvas.save()
        val clip = android.graphics.Path().apply {
            addCircle(fx1 * bmp.width, fy1 * bmp.height, radius, android.graphics.Path.Direction.CW)
        }
        canvas.clipPath(clip)
        val paint = android.graphics.Paint().apply {
            alpha = 170
            isFilterBitmap = true
        }
        canvas.drawBitmap(bmp, (fx1 - fx0) * bmp.width, (fy1 - fy0) * bmp.height, paint)
        canvas.restore()
        layerKey++
        dirty = true
    }

    /** Copies pixels from the clone source, following the stroke. */
    private fun cloneSegment(fx0: Float, fy0: Float, fx1: Float, fy1: Float) {
        val src = cloneFrom
        if (src == null) {
            message = Ui.t("حدد مصدر الاستنساخ الأول", "Pick a clone source first")
            return
        }
        val id = ensureDrawLayer()
        val bmp = layerBitmaps[id] ?: return
        val w = bmp.width.toFloat()
        val h = bmp.height.toFloat()
        val offset = strokeOffset ?: floatArrayOf(fx0 - src[0], fy0 - src[1]).also { strokeOffset = it }
        val radius = (drawSize * w).coerceAtLeast(2f)
        val canvas = android.graphics.Canvas(bmp)
        val steps = maxOf(1, (Math.hypot((fx1 - fx0) * w.toDouble(), (fy1 - fy0) * h.toDouble()) / (radius * 0.5)).toInt())
        for (i in 1..steps) {
            val t = i.toFloat() / steps
            val x = (fx0 + (fx1 - fx0) * t) * w
            val y = (fy0 + (fy1 - fy0) * t) * h
            val sx = x - offset[0] * w
            val sy = y - offset[1] * h
            canvas.save()
            canvas.clipPath(
                android.graphics.Path().apply {
                    addCircle(x, y, radius, android.graphics.Path.Direction.CW)
                }
            )
            val paint = android.graphics.Paint().apply {
                alpha = 235
                isFilterBitmap = true
            }
            canvas.drawBitmap(bmp, x - sx, y - sy, paint)
            canvas.restore()
        }
        layerKey++
        dirty = true
    }

    fun endStroke() {
        strokeOffset = null
    }

    fun clearDrawLayer() {
        val bmp = layerBitmaps[drawLayerId] ?: return
        bmp.eraseColor(0)
        layerKey++
        dirty = true
    }

    // ---- layer groups ----

    var groups by mutableStateOf(initialGroups)
    private var nextGroupId = if (initialGroups.isEmpty()) 1 else initialGroups.maxOf { it.id } + 1

    fun createGroup(name: String = Ui.t("جموعة", "Group")) {
        val g = LayerGroup(id = nextGroupId++, name = name)
        groups = groups + g
        val sel = selectedLayerId
        if (sel > 0) updateLayer(sel) { it.copy(groupId = g.id) }
        else touchLayers()
    }

    fun assignToGroup(layerId: Int, groupId: Int) = updateLayer(layerId) { it.copy(groupId = groupId) }

    fun toggleGroup(id: Int) {
        groups = groups.map { if (it.id == id) it.copy(visible = !it.visible) else it }
        touchLayers()
    }

    fun setGroupOpacity(id: Int, v: Float) {
        groups = groups.map { if (it.id == id) it.copy(opacity = v.coerceIn(0f, 1f)) else it }
        touchLayers()
    }

    fun deleteGroup(id: Int) {
        groups = groups.filterNot { it.id == id }
        layers = layers.map { if (it.groupId == id) it.copy(groupId = 0) else it }
        touchLayers()
    }

    fun toggleLock(id: Int) = updateLayer(id) { it.copy(locked = !it.locked) }

    /** Clips a layer to the one directly below it, or releases it. */
    fun toggleClip(id: Int) {
        val idx = layers.indexOfFirst { it.id == id }
        if (idx < 0) return
        val current = layers[idx]
        if (current.clipTo != 0) {
            updateLayer(id) { it.copy(clipTo = 0) }
            return
        }
        if (idx == 0) {
            message = Ui.t("مفيش طبقة تحتها تقص عليها", "There is no layer below to clip to")
            return
        }
        val below = layers[idx - 1]
        updateLayer(id) { it.copy(clipTo = below.id) }
    }

    private fun locked(id: Int): Boolean = layers.firstOrNull { it.id == id }?.locked == true

    // ---- layer masks ----

    var maskPainting by mutableStateOf(false)
    var maskErase by mutableStateOf(false)
    /** Brush radius as a fraction of the layer width. */
    var maskBrush by mutableStateOf(0.09f)

    fun maskOf(id: Int): IntArray? = layerMasks[id]

    /** Adds a fully visible mask to a layer, then switches painting on. */
    fun addMask(id: Int) {
        val bmp = layerBitmaps[id] ?: return
        if (layerMasks[id] == null) layerMasks[id] = IntArray(bmp.width * bmp.height) { 255 }
        updateLayer(id) { it.copy(hasMask = true) }
        selectedLayerId = id
        maskPainting = true
    }

    fun clearMask(id: Int) {
        val bmp = layerBitmaps[id] ?: return
        val m = layerMasks[id] ?: IntArray(bmp.width * bmp.height) { 255 }
        m.fill(255)
        layerMasks[id] = m
        updateLayer(id) { it.copy(hasMask = true) }
    }

    /**
     * Paints the selected layer's mask at a point given as a fraction of the document.
     * [aspect] is document height / width, so rotation and scale match the compositor.
     */
    fun paintMask(fx: Float, fy: Float, aspect: Float, erase: Boolean) {
        val id = selectedLayerId
        val def = layers.firstOrNull { it.id == id } ?: return
        val bmp = layerBitmaps[id] ?: return
        val mask = layerMasks[id] ?: return
        val lw = bmp.width
        val lh = bmp.height
        if (lw <= 0 || lh <= 0) return
        val lwDoc = def.scale.coerceAtLeast(0.01f)
        val lhDoc = lwDoc * lh / lw
        val rad = Math.toRadians(-def.rot.toDouble())
        val c = kotlin.math.cos(rad).toFloat()
        val s = kotlin.math.sin(rad).toFloat()
        val dx = fx - def.cx
        val dy = (fy - def.cy) * aspect
        val rx = dx * c - dy * s
        val ry = dx * s + dy * c
        val lx = (rx / lwDoc + 0.5f) * lw
        val ly = (ry / lhDoc + 0.5f) * lh
        val rPix = (maskBrush * lw).coerceAtLeast(1.5f)
        val r2 = rPix * rPix
        val x0 = maxOf(0, (lx - rPix).toInt())
        val x1 = minOf(lw - 1, (lx + rPix).toInt())
        val y0 = maxOf(0, (ly - rPix).toInt())
        val y1 = minOf(lh - 1, (ly + rPix).toInt())
        if (x0 > x1 || y0 > y1) return
        val want = if (erase) 0 else 255
        for (y in y0..y1) {
            for (x in x0..x1) {
                val ddx = x - lx
                val ddy = y - ly
                val d2 = ddx * ddx + ddy * ddy
                if (d2 > r2) continue
                val t = 1f - d2 / r2
                val i = y * lw + x
                val cur = mask[i]
                mask[i] = (cur + (want - cur) * t * 0.6f).toInt().coerceIn(0, 255)
            }
        }
        layerKey++
    }

    fun outputSize(): IntArray = Renderer.outputSize(source.width, source.height, geo)

    /** Strips a flat border from the photo: measured on a small render, stored as the crop. */
    suspend fun autoTrimEdges() {
        busyLabel = Ui.t("بحسب القص التلقائي…", "Measuring the auto trim…")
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
            message = Ui.t("القص التلقائي ما نجحش", "Auto trim failed")
        } finally {
            busyLabel = null
        }
    }

    /** Eyedropper: reads the colour under a document-space point into the brush colour. */
    fun pickColor(fx: Float, fy: Float) {
        val bmp = preview ?: return
        drawColor = Picker.opaque(Picker.colorAt(bmp, fx, fy))
        eyedropper = false
        drawErase = false
        message = Ui.t("اتاخد اللون", "Colour picked")
    }

    /** Gray-world white balance measured on the current photo. */
    suspend fun autoWhiteBalance() {
        busyLabel = Ui.t("بحسب توازن الأبيض…", "Measuring white balance…")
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
            message = Ui.t("اتظبط توازن الأبيض", "White balance adjusted")
        } catch (t: Throwable) {
            message = Ui.t("توازن الأبيض ما نجحش", "White balance failed")
        } finally {
            busyLabel = null
        }
    }

    suspend fun saveProject() {
        if (saving) return
        saving = true
        try {
            val id = withContext(Dispatchers.IO) {
                ProjectStore.save(
                    appContext, projectId, projectName, sourceUri, geo, adjust,
                    source.width, source.height, layers, layerBitmaps, layerMasks, groups,
                    source, effectId, effectAmount
                )
            }
            projectId = id
            dirty = false
            message = Ui.t("تم حفظ المشروع", "Project saved")
        } catch (t: Throwable) {
            message = Ui.t("حفظ المشروع ما نجحش: ", "Saving the project failed: ") + (t.message ?: t.javaClass.simpleName)
        } finally {
            saving = false
        }
    }

    suspend fun doExport() {
        if (saving) return
        saving = true
        try {
            var bmp = withContext(Dispatchers.Default) {
                Renderer.renderFull(source, geo, adjust, effectId, effectAmount, exportW, exportH)
            }
            bmp = withContext(Dispatchers.Default) { compositeLayers(bmp) }
            withContext(Dispatchers.IO) { ImageIo.save(appContext, bmp, format, quality.toInt()) }
            bmp.recycle()
            showExport = false
            message = Ui.t("تم الحفظ في المعرض", "Saved to the gallery")
        } catch (t: Throwable) {
            message = Ui.t("التصدير ما نجحش: ", "Export failed: ") + (t.message ?: t.javaClass.simpleName)
        } finally {
            saving = false
        }
    }
}
