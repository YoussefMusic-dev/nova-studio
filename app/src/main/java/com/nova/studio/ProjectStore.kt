package com.nova.studio

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import com.nova.studio.engine.Adjust
import com.nova.studio.engine.BlendMode
import com.nova.studio.engine.Curve
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException

data class ProjectInfo(
    val id: String,
    val name: String,
    val modified: Long,
    val width: Int,
    val height: Int
)

class LoadedProject(
    val bitmap: Bitmap,
    val geo: GeoState,
    val adjust: Adjust,
    val name: String,
    val layers: List<LayerDef> = emptyList(),
    val layerBitmaps: Map<Int, Bitmap> = emptyMap(),
    val layerMasks: Map<Int, IntArray> = emptyMap(),
    val groups: List<LayerGroup> = emptyList(),
    val effectId: Int = 0,
    val effectAmount: Float = 1f
)

/**
 * Projects on the device only: one folder per project holding the untouched source
 * image plus project.json (the editable document). Saving writes a temp file and
 * renames it, so a save that is interrupted cannot corrupt the project.
 */
object ProjectStore {

    private const val META = "project.json"
    private const val IMAGE = "source.img"

    private fun root(ctx: Context): File = File(ctx.filesDir, "projects").apply { mkdirs() }

    private fun folder(ctx: Context, id: String): File = File(root(ctx), id)

    fun list(ctx: Context): List<ProjectInfo> {
        val out = ArrayList<ProjectInfo>()
        root(ctx).listFiles()?.forEach { d ->
            if (!d.isDirectory) return@forEach
            val meta = File(d, META)
            if (!meta.exists()) return@forEach
            try {
                val o = JSONObject(meta.readText())
                out.add(
                    ProjectInfo(
                        id = d.name,
                        name = o.optString("name", d.name),
                        modified = o.optLong("modified", meta.lastModified()),
                        width = o.optInt("width", 0),
                        height = o.optInt("height", 0)
                    )
                )
            } catch (e: Exception) {
                // a half-written folder is skipped, never shown broken
            }
        }
        return out.sortedByDescending { it.modified }
    }

    fun save(
        ctx: Context,
        id: String?,
        name: String,
        srcUri: Uri?,
        geo: GeoState,
        adjust: Adjust,
        width: Int,
        height: Int,
        layers: List<LayerDef> = emptyList(),
        layerBitmaps: Map<Int, Bitmap> = emptyMap(),
        layerMasks: Map<Int, IntArray> = emptyMap(),
        groups: List<LayerGroup> = emptyList(),
        srcBitmap: Bitmap? = null,
        effectId: Int = 0,
        effectAmount: Float = 1f
    ): String {
        val targetId = id ?: ("p" + System.currentTimeMillis())
        val dir = folder(ctx, targetId)
        dir.mkdirs()
        val image = File(dir, IMAGE)
        if (!image.exists()) {
            if (srcUri != null) {
                ctx.contentResolver.openInputStream(srcUri)?.use { input ->
                    image.outputStream().use { output -> input.copyTo(output) }
                }
            } else if (srcBitmap != null) {
                // documents that start from a blank canvas have no gallery uri
                image.outputStream().use { out ->
                    srcBitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
            }
        }
        // Layer images are stored as PNGs next to the source; the JSON keeps only
        // their placement, so a reopened project stays fully editable.
        val keep = HashSet<String>()
        for (l in layers) {
            if (l.srcPath == null) continue
            val bmp = layerBitmaps[l.id] ?: continue
            val fileName = "layer_" + l.id + ".png"
            keep.add(fileName)
            try {
                File(dir, fileName).outputStream().use { out ->
                    bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
            } catch (t: Throwable) {
                keep.remove(fileName)
            }
        }
        val keepMasks = HashSet<String>()
        for (l in layers) {
            if (l.srcPath == null || !l.hasMask) continue
            val m = layerMasks[l.id] ?: continue
            val lb = layerBitmaps[l.id] ?: continue
            if (m.size != lb.width * lb.height) continue
            val fileName = "mask_" + l.id + ".png"
            keepMasks.add(fileName)
            try {
                val px = IntArray(m.size)
                for (i in m.indices) {
                    val v = m[i].coerceIn(0, 255)
                    px[i] = (0xFF shl 24) or (v shl 16) or (v shl 8) or v
                }
                val maskBmp = Bitmap.createBitmap(m, lb.width, lb.height, Bitmap.Config.ARGB_8888)
                File(dir, fileName).outputStream().use { out ->
                    maskBmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
            } catch (t: Throwable) {
                keepMasks.remove(fileName)
            }
        }
        dir.listFiles()?.forEach { f ->
            val isLayer = f.name.startsWith("layer_")
            val isMask = f.name.startsWith("mask_")
            if (isLayer && f.name !in keep) f.delete()
            if (isMask && f.name !in keepMasks) f.delete()
        }
        val json = ProjectCodec.toJson(name, geo, adjust, width, height)
        json.put("groups", ProjectCodec.groupsJson(groups))
        json.put("effectId", effectId)
        json.put("effectAmount", effectAmount.toDouble())
        json.put(
            "layers",
            ProjectCodec.layersJson(
                layers.filter { l ->
                    (l.srcPath != null && File(dir, "layer_" + l.id + ".png").exists()) ||
                        l.text != null || l.shape != null || l.frame != null
                }
                    .map { l -> if (File(dir, "mask_" + l.id + ".png").exists()) l.copy(hasMask = true) else l.copy(hasMask = false) }
            )
        )
        val target = File(dir, META)
        val tmp = File(dir, "$META.tmp")
        tmp.writeText(json.toString())
        if (!tmp.renameTo(target)) {
            target.writeText(json.toString())
            tmp.delete()
        }
        return targetId
    }

    fun load(ctx: Context, id: String): LoadedProject {
        val dir = folder(ctx, id)
        val meta = File(dir, META)
        if (!meta.exists()) throw IOException(Ui.t("المشروع مش موجود", "The project does not exist"))
        val o = JSONObject(meta.readText())
        val image = File(dir, IMAGE)
        if (!image.exists()) throw IOException(Ui.t("الصورة الأصلية للمشروع مش موجودة", "The project's source image is missing"))
        val bmp = ImageIo.load(ctx, Uri.fromFile(image), ImageIo.MAX_SIDE)
        val layers = ProjectCodec.layersFrom(o)
        val maps = HashMap<Int, Bitmap>()
        for (l in layers) {
            val f = File(dir, l.srcPath ?: continue)
            if (!f.exists()) continue
            val lb = try { ImageIo.load(ctx, Uri.fromFile(f), ImageIo.MAX_SIDE) } catch (t: Throwable) { null }
            if (lb != null) maps[l.id] = lb
        }
        val masks = HashMap<Int, IntArray>()
        for (l in layers) {
            if (!l.hasMask) continue
            val f = File(dir, "mask_" + l.id + ".png")
            if (!f.exists()) continue
            try {
                val mb = ImageIo.load(ctx, Uri.fromFile(f), ImageIo.MAX_SIDE)
                val w = mb.width
                val h = mb.height
                val px = IntArray(w * h)
                mb.getPixels(px, 0, w, 0, 0, w, h)
                val m = IntArray(w * h)
                for (i in px.indices) m[i] = (px[i] shr 16) and 0xFF
                masks[l.id] = m
            } catch (t: Throwable) {
                // a mask that will not decode is dropped, the layer still loads
            }
        }
        return LoadedProject(
            bmp, ProjectCodec.geoFrom(o), ProjectCodec.adjustFrom(o),
            o.optString("name", Ui.t("مشروع", "Project")),
            layers.filter { it.text != null || it.shape != null || it.frame != null || maps.containsKey(it.id) }, maps, masks,
            ProjectCodec.groupsFrom(o),
            o.optInt("effectId", 0),
            o.optDouble("effectAmount", 1.0).toFloat()
        )
    }

    /** Writes a project folder as one .nova file (a zip) the user can keep or share. */
    fun exportFile(ctx: Context, id: String, out: java.io.OutputStream) {
        val dir = folder(ctx, id)
        if (!File(dir, META).exists()) throw IOException(Ui.t("المشروع مش موجود", "The project does not exist"))
        java.util.zip.ZipOutputStream(out).use { zip ->
            dir.listFiles()?.forEach { f ->
                if (!f.isFile) return@forEach
                zip.putNextEntry(java.util.zip.ZipEntry(f.name))
                f.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
    }

    /** Imports a .nova file as a new project, never overwriting an existing one. */
    fun importFile(ctx: Context, input: java.io.InputStream): String {
        val id = "p" + System.currentTimeMillis()
        val dir = folder(ctx, id)
        dir.mkdirs()
        try {
            java.util.zip.ZipInputStream(input).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    // keep the flat name only, so an archive cannot write outside the folder
                    val name = entry.name.substringAfterLast('/')
                    if (!entry.isDirectory && name.isNotEmpty() && !name.contains("..")) {
                        File(dir, name).outputStream().use { out -> zip.copyTo(out) }
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }
            if (!File(dir, META).exists()) throw IOException(Ui.t("الملف مش مشروع NOVA", "That file is not a NOVA project"))
            return id
        } catch (t: Throwable) {
            dir.deleteRecursively()
            throw if (t is IOException) t else IOException(t.message ?: Ui.t("استيراد فشل", "Import failed"))
        }
    }

    fun delete(ctx: Context, id: String) {
        folder(ctx, id).deleteRecursively()
    }
}

/** JSON form of the document. Only parameters, never pixels. */
object ProjectCodec {

    fun toJson(name: String, geo: GeoState, adjust: Adjust, width: Int, height: Int): JSONObject {
        val o = JSONObject()
        o.put("version", 1)
        o.put("name", name)
        o.put("modified", System.currentTimeMillis())
        o.put("width", width)
        o.put("height", height)

        val g = JSONObject()
        g.put("rotation", geo.rotation.toDouble())
        g.put("flipH", geo.flipH)
        g.put("flipV", geo.flipV)
        g.put("crop", numbers(geo.crop))
        g.put("aspect", geo.aspect.toDouble())
        geo.quad?.let { g.put("quad", numbers(it)) }
        o.put("geo", g)

        val a = JSONObject()
        a.put("brightness", adjust.brightness.toDouble())
        a.put("contrast", adjust.contrast.toDouble())
        a.put("saturation", adjust.saturation.toDouble())
        a.put("temperature", adjust.temperature.toDouble())
        a.put("wbR", adjust.wbR.toDouble())
        a.put("wbG", adjust.wbG.toDouble())
        a.put("wbB", adjust.wbB.toDouble())
        a.put("highlights", adjust.highlights.toDouble())
        a.put("shadows", adjust.shadows.toDouble())
        a.put("vignette", adjust.vignette.toDouble())
        a.put("filterId", adjust.filterId)
        a.put("filterIntensity", adjust.filterIntensity.toDouble())
        a.put("wbR", adjust.wbR.toDouble())
        a.put("wbG", adjust.wbG.toDouble())
        a.put("wbB", adjust.wbB.toDouble())
        a.put("blur", adjust.blur.toDouble())
        a.put("backgroundBlur", adjust.backgroundBlur.toDouble())
        a.put("sharpness", adjust.sharpness.toDouble())
        a.put("clarity", adjust.clarity.toDouble())
        a.put("maskCx", adjust.maskCx.toDouble())
        a.put("maskCy", adjust.maskCy.toDouble())
        a.put("maskRx", adjust.maskRx.toDouble())
        a.put("maskRy", adjust.maskRy.toDouble())
        a.put("maskFeather", adjust.maskFeather.toDouble())
        a.put("hslHue", numbers(adjust.hslHue))
        a.put("hslSat", numbers(adjust.hslSat))
        a.put("hslLum", numbers(adjust.hslLum))
        val curve = JSONObject()
        curve.put("master", points(adjust.curve.master))
        curve.put("red", points(adjust.curve.red))
        curve.put("green", points(adjust.curve.green))
        curve.put("blue", points(adjust.curve.blue))
        a.put("curve", curve)
        o.put("adjust", a)
        return o
    }

    fun groupsJson(groups: List<LayerGroup>): JSONArray {
        val arr = JSONArray()
        for (g in groups) {
            val o = JSONObject()
            o.put("id", g.id)
            o.put("name", g.name)
            o.put("visible", g.visible)
            o.put("opacity", g.opacity.toDouble())
            arr.put(o)
        }
        return arr
    }

    fun groupsFrom(o: JSONObject): List<LayerGroup> {
        val arr = o.optJSONArray("groups") ?: return emptyList()
        val out = ArrayList<LayerGroup>()
        for (i in 0 until arr.length()) {
            val g = arr.optJSONObject(i) ?: continue
            val id = g.optInt("id", 0)
            if (id <= 0) continue
            out.add(
                LayerGroup(
                    id = id,
                    name = g.optString("name", Ui.t("جموعة", "Group")),
                    visible = g.optBoolean("visible", true),
                    opacity = g.optDouble("opacity", 1.0).toFloat()
                )
            )
        }
        return out
    }

    fun layersJson(layers: List<LayerDef>): JSONArray {
        val arr = JSONArray()
        for (l in layers) {
            if (l.srcPath == null && l.text == null && l.shape == null && l.frame == null) continue
            val o = JSONObject()
            o.put("id", l.id)
            o.put("name", l.name)
            o.put("visible", l.visible)
            o.put("opacity", l.opacity.toDouble())
            o.put("cx", l.cx.toDouble())
            o.put("cy", l.cy.toDouble())
            o.put("scale", l.scale.toDouble())
            o.put("rot", l.rot.toDouble())
            o.put("blend", l.blend.name)
            o.put("mask", l.hasMask)
            l.text?.let { o.put("text", it) }
            o.put("fontSize", l.fontSize.toDouble())
            o.put("color", l.color)
            o.put("bold", l.bold)
            o.put("shadow", l.shadow)
            l.pattern?.let { o.put("pattern", it) }
            o.put("outline", l.outline)
            o.put("outlineColor", l.outlineColor)
            o.put("glow", l.glow)
            o.put("glowColor", l.glowColor)
            o.put("gradient", l.gradient)
            o.put("gradientEnd", l.gradientEnd)
            o.put("lineSpacing", l.lineSpacing.toDouble())
            o.put("fontId", l.fontId)
            l.shape?.let { o.put("shape", it) }
            l.frame?.let { o.put("frame", it) }
            o.put("groupId", l.groupId)
            o.put("locked", l.locked)
            o.put("clipTo", l.clipTo)
            arr.put(o)
        }
        return arr
    }

    fun layersFrom(o: JSONObject): List<LayerDef> {
        val arr = o.optJSONArray("layers") ?: return emptyList()
        val out = ArrayList<LayerDef>()
        for (i in 0 until arr.length()) {
            val l = arr.optJSONObject(i) ?: continue
            val id = l.optInt("id", 0)
            if (id <= 0) continue
            out.add(
                LayerDef(
                    id = id,
                    name = l.optString("name", Ui.t("طبقة", "Layer")),
                    visible = l.optBoolean("visible", true),
                    opacity = l.optDouble("opacity", 1.0).toFloat(),
                    srcPath = "layer_" + id + ".png",
                    cx = l.optDouble("cx", 0.5).toFloat(),
                    cy = l.optDouble("cy", 0.5).toFloat(),
                    scale = l.optDouble("scale", 1.0).toFloat(),
                    rot = l.optDouble("rot", 0.0).toFloat(),
                    blend = try { BlendMode.valueOf(l.optString("blend", "Normal")) } catch (t: Throwable) { BlendMode.Normal },
                    hasMask = l.optBoolean("mask", false),
                    text = if (l.has("text")) l.optString("text", "") else null,
                    fontSize = l.optDouble("fontSize", 0.08).toFloat(),
                    color = l.optInt("color", 0xFFFFFFFF.toInt()),
                    bold = l.optBoolean("bold", false),
                    shadow = l.optBoolean("shadow", false),
                    pattern = l.optString("pattern", "").ifEmpty { null },
                    outline = l.optBoolean("outline", false),
                    outlineColor = l.optInt("outlineColor", 0xFF000000.toInt()),
                    glow = l.optBoolean("glow", false),
                    glowColor = l.optInt("glowColor", 0xFFFFD54F.toInt()),
                    gradient = l.optBoolean("gradient", false),
                    gradientEnd = l.optInt("gradientEnd", 0xFF9C8CFF.toInt()),
                    lineSpacing = l.optDouble("lineSpacing", 1.25).toFloat(),
                    fontId = l.optString("fontId", ""),
                    shape = if (l.has("shape")) l.optString("shape", "rect") else null,
                    frame = if (l.has("frame")) l.optString("frame", "thin") else null,
                    groupId = l.optInt("groupId", 0),
                    locked = l.optBoolean("locked", false),
                    clipTo = l.optInt("clipTo", 0)
                )
            )
        }
        return out
    }

    fun geoFrom(o: JSONObject): GeoState {
        val g = o.optJSONObject("geo") ?: return GeoState()
        val crop = floats(g.optJSONArray("crop"), floatArrayOf(0f, 0f, 1f, 1f))
        val quad = g.optJSONArray("quad")?.let { floats(it, floatArrayOf(0f, 0f, 1f, 0f, 1f, 1f, 0f, 1f)) }
        return GeoState(
            rotation = g.optDouble("rotation", 0.0).toFloat(),
            flipH = g.optBoolean("flipH", false),
            flipV = g.optBoolean("flipV", false),
            crop = crop,
            aspect = g.optDouble("aspect", -1.0).toFloat(),
            quad = quad
        )
    }

    fun adjustFrom(o: JSONObject): Adjust {
        val a = Adjust()
        val j = o.optJSONObject("adjust") ?: return a
        a.brightness = j.optDouble("brightness", 0.0).toFloat()
        a.contrast = j.optDouble("contrast", 0.0).toFloat()
        a.saturation = j.optDouble("saturation", 0.0).toFloat()
        a.temperature = j.optDouble("temperature", 0.0).toFloat()
        a.wbR = j.optDouble("wbR", 1.0).toFloat()
        a.wbG = j.optDouble("wbG", 1.0).toFloat()
        a.wbB = j.optDouble("wbB", 1.0).toFloat()
        a.highlights = j.optDouble("highlights", 0.0).toFloat()
        a.shadows = j.optDouble("shadows", 0.0).toFloat()
        a.vignette = j.optDouble("vignette", 0.0).toFloat()
        a.filterId = j.optInt("filterId", 0)
        a.filterIntensity = j.optDouble("filterIntensity", 1.0).toFloat()
        a.wbR = j.optDouble("wbR", 1.0).toFloat()
        a.wbG = j.optDouble("wbG", 1.0).toFloat()
        a.wbB = j.optDouble("wbB", 1.0).toFloat()
        a.blur = j.optDouble("blur", 0.0).toFloat()
        a.backgroundBlur = j.optDouble("backgroundBlur", 0.0).toFloat()
        a.sharpness = j.optDouble("sharpness", 0.0).toFloat()
        a.clarity = j.optDouble("clarity", 0.0).toFloat()
        a.maskCx = j.optDouble("maskCx", 0.5).toFloat()
        a.maskCy = j.optDouble("maskCy", 0.45).toFloat()
        a.maskRx = j.optDouble("maskRx", 0.42).toFloat()
        a.maskRy = j.optDouble("maskRy", 0.58).toFloat()
        a.maskFeather = j.optDouble("maskFeather", 0.3).toFloat()
        readInto(j.optJSONArray("hslHue"), a.hslHue)
        readInto(j.optJSONArray("hslSat"), a.hslSat)
        readInto(j.optJSONArray("hslLum"), a.hslLum)
        val curve = j.optJSONObject("curve")
        if (curve != null) {
            readChannel(curve.optJSONArray("master"), a.curve.master)
            readChannel(curve.optJSONArray("red"), a.curve.red)
            readChannel(curve.optJSONArray("green"), a.curve.green)
            readChannel(curve.optJSONArray("blue"), a.curve.blue)
        }
        return a
    }

    private fun numbers(values: FloatArray): JSONArray {
        val arr = JSONArray()
        for (v in values) arr.put(v.toDouble())
        return arr
    }

    private fun points(ch: Curve.Channel): JSONArray {
        val arr = JSONArray()
        for (i in 0 until ch.count) {
            val pair = JSONArray()
            pair.put(ch.xs[i].toDouble())
            pair.put(ch.ys[i].toDouble())
            arr.put(pair)
        }
        return arr
    }

    private fun floats(arr: JSONArray?, fallback: FloatArray): FloatArray {
        if (arr == null || arr.length() != fallback.size) return fallback
        val out = FloatArray(arr.length())
        for (i in 0 until arr.length()) out[i] = arr.optDouble(i, 0.0).toFloat()
        return out
    }

    private fun readInto(arr: JSONArray?, target: FloatArray) {
        if (arr == null) return
        for (i in 0 until minOf(arr.length(), target.size)) target[i] = arr.optDouble(i, 0.0).toFloat()
    }

    private fun readChannel(arr: JSONArray?, ch: Curve.Channel) {
        if (arr == null || arr.length() < 2) return
        ch.reset()
        ch.count = 0
        for (i in 0 until arr.length()) {
            val pair = arr.optJSONArray(i) ?: continue
            ch.add(pair.optDouble(0, 0.0).toFloat(), pair.optDouble(1, 0.0).toFloat())
        }
        if (ch.count < 2) ch.reset()
    }
}
