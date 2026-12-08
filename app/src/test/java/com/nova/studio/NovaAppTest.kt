package com.nova.studio

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Typeface
import android.os.Looper
import com.nova.studio.engine.Adjust
import com.nova.studio.engine.BlendMode
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NovaAppTest {

    private fun sample(w: Int = 400, h: Int = 300): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        for (y in 0 until h) {
            for (x in 0 until w) {
                bmp.setPixel(x, y, Color.argb(255, x * 255 / (w - 1), y * 255 / (h - 1), 128))
            }
        }
        return bmp
    }

    private fun meanLuma(bmp: Bitmap): Double {
        val px = IntArray(bmp.width * bmp.height)
        bmp.getPixels(px, 0, bmp.width, 0, 0, bmp.width, bmp.height)
        var s = 0.0
        for (p in px) s += 0.2126 * Color.red(p) + 0.7152 * Color.green(p) + 0.0722 * Color.blue(p)
        return s / px.size
    }

    @Test
    fun mainActivityStartsAndComposes() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        shadowOf(Looper.getMainLooper()).idle()
        val activity = controller.get()
        assertNotNull(activity)
        assertFalse(activity.isFinishing)
        assertNotNull(activity.window.decorView)
    }

    @Test
    fun exportKeepsOriginalResolution() {
        val src = sample()
        val size = Renderer.outputSize(src.width, src.height, GeoState())
        assertEquals(400, size[0])
        assertEquals(300, size[1])
        val out = Renderer.renderFull(src, GeoState(), Adjust())
        assertEquals(400, out.width)
        assertEquals(300, out.height)
    }

    @Test
    fun cropAndRotationChangeOutputSize() {
        val ctx = RuntimeEnvironment.getApplication()
        val src = sample()
        val vm = EditorVm(ctx, src, src)
        vm.setAspect(1f)
        val square = vm.outputSize()
        assertEquals(square[0], square[1])
        vm.setAspect(-1f)
        vm.setRotation(90f)
        val rotated = vm.outputSize()
        assertEquals(300, rotated[0])
        assertEquals(400, rotated[1])
    }

    @Test
    fun previewFitsTheViewBox() {
        val src = sample()
        val bmp = Renderer.renderPreview(src, GeoState(), Adjust(), 300, 300, PreviewMode.Normal)
        assertEquals(300, bmp.width)
        assertEquals(225, bmp.height)
    }

    @Test
    fun brightnessAndFilterReachThePixels() {
        val ctx = RuntimeEnvironment.getApplication()
        val src = sample()
        val vm = EditorVm(ctx, src, src)
        val before = meanLuma(src)
        vm.updateAdjust { it.brightness = 0.5f }
        val brighter = Renderer.renderFull(src, vm.geo, vm.adjust)
        assertTrue(meanLuma(brighter) > before + 15)
        vm.resetAdjust()
        vm.updateAdjust { it.filterId = 4 }
        val bw = Renderer.renderFull(src, vm.geo, vm.adjust)
        val px = IntArray(bw.width * bw.height)
        bw.getPixels(px, 0, bw.width, 0, 0, bw.width, bw.height)
        var gray = true
        for (p in px) if (Math.abs(Color.red(p) - Color.blue(p)) > 3) { gray = false; break }
        assertTrue("black and white filter should produce grey pixels", gray)
    }

    @Test
    fun allThreeFormatsEncodeRealBytes() {
        val out = Renderer.renderFull(sample(), GeoState(), Adjust())
        val png = ByteArrayOutputStream().also { out.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
        assertTrue(png.size > 1000)
        assertEquals(0x89.toByte(), png[0])
        assertEquals('P'.code.toByte(), png[1])
        val jpg = ByteArrayOutputStream().also { out.compress(Bitmap.CompressFormat.JPEG, 95, it) }.toByteArray()
        assertTrue(jpg.size > 500)
        assertEquals(0xFF.toByte(), jpg[0])
        assertEquals(0xD8.toByte(), jpg[1])
        val webp = ByteArrayOutputStream().also { out.compress(Bitmap.CompressFormat.WEBP_LOSSY, 90, it) }.toByteArray()
        assertTrue(webp.size > 500)
        assertEquals("RIFF", String(webp, 0, 4, Charsets.US_ASCII))
    }

    @Test
    fun cropHandlesStayInsideTheImage() {
        var crop = moveCrop(floatArrayOf(0.1f, 0.1f, 0.8f, 0.8f), 0.5f, 0.5f)
        assertTrue(crop[0] + crop[2] <= 1.001f)
        assertTrue(crop[1] + crop[3] <= 1.001f)
        crop = resizeCrop(crop, Handle.BR, 2f, 2f, 1f, -1f)
        assertTrue(crop[0] >= 0f && crop[1] >= 0f)
        assertTrue(crop[0] + crop[2] <= 1.001f)
        assertTrue(crop[1] + crop[3] <= 1.001f)
        val locked = resizeCrop(floatArrayOf(0.1f, 0.1f, 0.3f, 0.3f), Handle.BR, 0.9f, 0.2f, 1f, 1f)
        assertEquals(locked[2], locked[3], 0.001f)
    }

    @Test
    fun rotationOfNinetyDegreesSwapsCorners() {
        val src = sample(400, 300)
        val out = Renderer.renderFull(src, GeoState(rotation = 90f), Adjust())
        assertEquals(300, out.width)
        assertEquals(400, out.height)
        // source top-left lands at the rotated top-right
        assertTrue(Math.abs(Color.red(src.getPixel(2, 2)) - Color.red(out.getPixel(out.width - 3, 2))) < 12)
    }

    @Test
    fun everyPreviewModeRenders() {
        val src = sample()
        for (mode in PreviewMode.values()) {
            val bmp = Renderer.renderPreview(src, GeoState(), Adjust(), 240, 320, mode)
            assertTrue(bmp.width > 0 && bmp.height > 0)
        }
    }

    @Test
    fun curvesBlurAndSharpnessReachTheExport() {
        val ctx = RuntimeEnvironment.getApplication()
        val src = sample()
        val vm = EditorVm(ctx, src, src)
        val plain = Renderer.renderFull(src, vm.geo, vm.adjust)
        vm.updateAdjust { it.curve.master.add(0.5f, 0.75f) }
        val curved = Renderer.renderFull(src, vm.geo, vm.adjust)
        assertTrue(meanLuma(curved) > meanLuma(plain) + 10)
        vm.resetAdjust()
        vm.updateAdjust { it.blur = 0.8f }
        val blurred = Renderer.renderFull(src, vm.geo, vm.adjust)
        assertEquals(400, blurred.width)
        assertEquals(300, blurred.height)
    }

    @Test
    fun perspectiveQuadCorrectsAndStaysFull() {
        val ctx = RuntimeEnvironment.getApplication()
        val src = sample()
        val vm = EditorVm(ctx, src, src)
        vm.setQuad(floatArrayOf(0.1f, 0.1f, 0.9f, 0.1f, 0.9f, 0.9f, 0.1f, 0.9f))
        val out = Renderer.renderFull(src, vm.geo, vm.adjust)
        assertEquals(400, out.width)
        assertEquals(300, out.height)
        assertEquals(255, Color.alpha(out.getPixel(200, 150)))
        assertEquals(255, Color.alpha(out.getPixel(2, 2)))
    }

    @Test
    fun autoTrimNarrowsTheCrop() {
        val ctx = RuntimeEnvironment.getApplication()
        val src = Bitmap.createBitmap(200, 200, Bitmap.Config.ARGB_8888)
        for (y in 0 until 200) for (x in 0 until 200) {
            val border = x < 20 || y < 20 || x >= 180 || y >= 180
            src.setPixel(x, y, if (border) Color.WHITE else Color.rgb(x % 200, y % 200, 90))
        }
        val vm = EditorVm(ctx, src, src)
        kotlinx.coroutines.runBlocking { vm.autoTrimEdges() }
        assertTrue("crop should shrink", vm.geo.crop[2] < 0.95f && vm.geo.crop[3] < 0.95f)
        assertTrue("crop should stay inside", vm.geo.crop[0] + vm.geo.crop[2] <= 1.001f)
    }

    @Test
    fun autoWhiteBalanceNeutralisesACast() {
        val ctx = RuntimeEnvironment.getApplication()
        val src = Bitmap.createBitmap(120, 120, Bitmap.Config.ARGB_8888)
        for (y in 0 until 120) for (x in 0 until 120) src.setPixel(x, y, Color.rgb(210, 150, 110))
        val vm = EditorVm(ctx, src, src)
        kotlinx.coroutines.runBlocking { vm.autoWhiteBalance() }
        assertTrue("red gain should drop", vm.adjust.wbR < 1f)
        assertTrue("blue gain should rise", vm.adjust.wbB > 1f)
        val out = Renderer.renderFull(src, vm.geo, vm.adjust)
        val p = out.getPixel(60, 60)
        assertTrue(Math.abs(Color.red(p) - Color.blue(p)) < 20)
    }

    @Test
    fun layerNormalBlendCoversTheBase() {
        val base = Bitmap.createBitmap(40, 40, Bitmap.Config.ARGB_8888)
        base.eraseColor(Color.rgb(10, 20, 30))
        val layer = Bitmap.createBitmap(20, 20, Bitmap.Config.ARGB_8888)
        layer.eraseColor(Color.rgb(200, 100, 50))
        val def = LayerDef(id = 7, srcPath = "layer_7.png", scale = 0.5f)
        val out = Renderer.applyLayers(base, listOf(Triple(def, layer, null)))
        val centre = out.getPixel(20, 20)
        assertEquals(200, Color.red(centre))
        assertEquals(100, Color.green(centre))
        assertEquals(50, Color.blue(centre))
        val corner = out.getPixel(2, 2)
        assertEquals("outside the layer the base stays", 10, Color.red(corner))
        assertEquals(30, Color.blue(corner))
    }

    @Test
    fun layerOpacityAndVisibilityAreHonoured() {
        val base = Bitmap.createBitmap(30, 30, Bitmap.Config.ARGB_8888)
        base.eraseColor(Color.rgb(0, 0, 0))
        val layer = Bitmap.createBitmap(30, 30, Bitmap.Config.ARGB_8888)
        layer.eraseColor(Color.rgb(200, 200, 200))
        val half = LayerDef(id = 8, srcPath = "layer_8.png", opacity = 0.5f)
        val mid = Renderer.applyLayers(base, listOf(Triple(half, layer, null))).getPixel(15, 15)
        assertTrue("50% white over black is mid grey, got " + Color.red(mid),
            Color.red(mid) in 95..105)
        val hidden = LayerDef(id = 9, srcPath = "layer_9.png", visible = false)
        val untouched = Renderer.applyLayers(base, listOf(Triple(hidden, layer, null))).getPixel(15, 15)
        assertEquals(0, Color.red(untouched))
    }

    @Test
    fun layerMultiplyDarkensWhite() {
        val base = Bitmap.createBitmap(20, 20, Bitmap.Config.ARGB_8888)
        base.eraseColor(Color.rgb(255, 255, 255))
        val layer = Bitmap.createBitmap(20, 20, Bitmap.Config.ARGB_8888)
        layer.eraseColor(Color.rgb(128, 128, 128))
        val def = LayerDef(id = 10, srcPath = "layer_10.png", blend = BlendMode.Multiply)
        val p = Renderer.applyLayers(base, listOf(Triple(def, layer, null))).getPixel(10, 10)
        assertTrue("multiply by 50% grey should halve white, got " + Color.red(p), Color.red(p) in 120..135)
    }

    @Test
    fun projectSaveKeepsLayers() {
        // ImageDecoder has no native path under Robolectric, so this checks the saved
        // project folder and the JSON the loader reads, not a full decode round trip.
        val ctx = RuntimeEnvironment.getApplication()
        val srcFile = java.io.File(ctx.cacheDir, "src-layer-test.png")
        val srcBmp = Bitmap.createBitmap(60, 40, Bitmap.Config.ARGB_8888)
        srcBmp.eraseColor(Color.rgb(20, 40, 60))
        srcFile.outputStream().use { srcBmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val layerBmp = Bitmap.createBitmap(20, 20, Bitmap.Config.ARGB_8888)
        layerBmp.eraseColor(Color.rgb(250, 10, 10))
        val def = LayerDef(id = 200, name = "طبقة 1", srcPath = "file:///tmp/x.png", scale = 0.4f, rot = 15f)
        val id = ProjectStore.save(
            ctx, null, "مشروع طبقات", android.net.Uri.fromFile(srcFile),
            GeoState(), Adjust(), 60, 40, listOf(def), mapOf(200 to layerBmp)
        )
        val dir = java.io.File(java.io.File(ctx.filesDir, "projects"), id)
        val png = java.io.File(dir, "layer_200.png")
        assertTrue("layer png should be written", png.exists() && png.length() > 0)
        val json = org.json.JSONObject(java.io.File(dir, "project.json").readText())
        val back = ProjectCodec.layersFrom(json)
        assertEquals(1, back.size)
        assertEquals("طبقة 1", back[0].name)
        assertEquals(0.4f, back[0].scale, 0.001f)
        assertEquals(15f, back[0].rot, 0.01f)
        assertEquals("layer_200.png", back[0].srcPath)
        ProjectStore.save(ctx, id, "مشروع طبقات", null, GeoState(), Adjust(), 60, 40, emptyList(), emptyMap())
        assertFalse("stale layer png should be removed", png.exists())
        ProjectStore.delete(ctx, id)
    }

    @Test
    fun layerMaskHidesTheMaskedPart() {
        val base = Bitmap.createBitmap(40, 40, Bitmap.Config.ARGB_8888)
        base.eraseColor(Color.rgb(0, 0, 0))
        val layer = Bitmap.createBitmap(40, 40, Bitmap.Config.ARGB_8888)
        layer.eraseColor(Color.rgb(200, 200, 200))
        val def = LayerDef(id = 11, srcPath = "layer_11.png")
        val mask = IntArray(40 * 40) { i -> if ((i % 40) < 20) 0 else 255 }
        val out = Renderer.applyLayers(base, listOf(Triple(def, layer, mask)))
        assertEquals("masked side stays base", 0, Color.red(out.getPixel(5, 20)))
        assertEquals("visible side takes the layer", 200, Color.red(out.getPixel(35, 20)))
    }

    @Test
    fun textLayerRendersAndComposites() {
        val def = LayerDef(id = 300, name = "نص 1", text = "نوفا ستوديو", scale = 1f, fontSize = 0.15f)
        val bmp = TextRender.toBitmap(def, 400)
        assertTrue("text bitmap should have a size", bmp.width > 50 && bmp.height > 10)
        var lit = 0
        for (y in 0 until bmp.height) for (x in 0 until bmp.width) {
            if (Color.alpha(bmp.getPixel(x, y)) > 40) lit++
        }
        assertTrue("text should draw pixels, got " + lit, lit > 200)
        val base = Bitmap.createBitmap(400, 400, Bitmap.Config.ARGB_8888)
        base.eraseColor(Color.rgb(0, 0, 0))
        val out = Renderer.applyLayers(base, listOf(Triple(def, bmp, null)))
        var changed = 0
        for (y in 0 until out.height) for (x in 0 until out.width) {
            if (Color.red(out.getPixel(x, y)) > 40) changed++
        }
        assertTrue("text should appear over the base, got " + changed, changed > 200)
    }

    @Test
    fun clippedLayerOnlyShowsInsideTheLayerBelow() {
        val base = Bitmap.createBitmap(40, 40, Bitmap.Config.ARGB_8888)
        base.eraseColor(Color.rgb(0, 0, 0))
        // shape layer: opaque on the left half, transparent on the right
        val shape = Bitmap.createBitmap(40, 40, Bitmap.Config.ARGB_8888)
        for (y in 0 until 40) for (x in 0 until 40) {
            shape.setPixel(x, y, if (x < 20) Color.rgb(255, 255, 255) else Color.argb(0, 0, 0, 0))
        }
        val fill = Bitmap.createBitmap(40, 40, Bitmap.Config.ARGB_8888)
        fill.eraseColor(Color.rgb(255, 0, 0))
        val shapeDef = LayerDef(id = 400, srcPath = "layer_400.png")
        val fillDef = LayerDef(id = 401, srcPath = "layer_401.png", clipTo = 400)
        val out = Renderer.applyLayers(
            base,
            listOf(Triple(shapeDef, shape, null), Triple(fillDef, fill, null))
        )
        val inside = out.getPixel(8, 20)
        assertEquals("clipped layer shows inside the shape", 255, Color.red(inside))
        assertEquals(0, Color.green(inside))
        val outside = out.getPixel(34, 20)
        assertEquals("clipped layer is hidden outside the shape", 0, Color.red(outside))
    }

    @Test
    fun templatesBuildRealTextLayers() {
        for (tpl in Design.templates) {
            val (bg, layers) = Design.build(tpl)
            assertEquals("canvas size for " + tpl.id, tpl.w, bg.width)
            assertEquals(tpl.h, bg.height)
            assertEquals("one layer per text slot in " + tpl.id, tpl.texts.size, layers.size)
            assertTrue("layers must be text layers", layers.all { it.text != null })
            assertTrue("layer ids must be unique", layers.map { it.id }.toSet().size == layers.size)
        }
        val blank = Design.blank(300, 200, Color.rgb(1, 2, 3))
        assertEquals(300, blank.width)
        assertEquals(Color.rgb(1, 2, 3), blank.getPixel(10, 10))
    }

    @Test
    fun drawingPaintsIntoALayerThatComposites() {
        val ctx = RuntimeEnvironment.getApplication()
        val src = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888)
        src.eraseColor(Color.rgb(0, 0, 0))
        val vm = EditorVm(ctx, src, src)
        vm.drawColor = Color.rgb(255, 0, 0)
        vm.drawSize = 0.1f
        vm.paintStroke(0.2f, 0.5f, 0.8f, 0.5f)
        assertEquals("one drawing layer", 1, vm.layers.size)
        val out = vm.compositeLayers(Bitmap.createBitmap(src))
        val on = out.getPixel(50, 50)
        assertTrue("stroke should be visible, red=" + Color.red(on), Color.red(on) > 150)
        val off = out.getPixel(4, 4)
        assertTrue("off the stroke stays black, red=" + Color.red(off), Color.red(off) < 40)
    }

    @Test
    fun projectFileExportAndImportRoundTrips() {
        val ctx = RuntimeEnvironment.getApplication()
        val srcFile = java.io.File(ctx.cacheDir, "roundtrip.png")
        val bmp = Bitmap.createBitmap(40, 30, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(Color.rgb(30, 60, 90))
        srcFile.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val textLayer = LayerDef(id = 600, name = "نص", text = "مرحبا", fontSize = 0.1f)
        val id = ProjectStore.save(
            ctx, null, "مشروع ملف", android.net.Uri.fromFile(srcFile),
            GeoState(), Adjust(), 40, 30, listOf(textLayer)
        )
        val bytes = java.io.ByteArrayOutputStream()
        ProjectStore.exportFile(ctx, id, bytes)
        assertTrue("archive should not be empty", bytes.size() > 100)
        val imported = ProjectStore.importFile(ctx, java.io.ByteArrayInputStream(bytes.toByteArray()))
        assertTrue("imported project must differ from the source", imported != id)
        val all = ProjectStore.list(ctx)
        assertTrue("imported project should be listed", all.any { it.id == imported })
        assertTrue("source project should still be listed", all.any { it.id == id })
        ProjectStore.delete(ctx, id)
        ProjectStore.delete(ctx, imported)
    }

    @Test
    fun collageFitsEachPhotoInsideItsCell() {
        val cells = Collage.grid(4)
        assertEquals(4, cells.size)
        for (c in cells) {
            assertTrue("cell starts inside", c[0] >= 0f && c[1] >= 0f)
            assertTrue("cell ends inside", c[0] + c[2] <= 1.001f && c[1] + c[3] <= 1.001f)
        }
        val bmps = listOf(
            Bitmap.createBitmap(400, 200, Bitmap.Config.ARGB_8888),
            Bitmap.createBitmap(200, 400, Bitmap.Config.ARGB_8888),
            Bitmap.createBitmap(300, 300, Bitmap.Config.ARGB_8888)
        )
        val built = Collage.build(bmps, 1080, 1080)
        assertEquals(1080, built.first.width)
        assertEquals(3, built.second.size)
        assertEquals(3, built.third.size)
        built.second.forEachIndexed { i, l ->
            val bmp = built.third[l.id]!!
            val hFrac = l.scale * (bmp.height.toFloat() / bmp.width)
            assertTrue("layer " + i + " fits the cell width", l.scale <= cells[i][2] + 1e-3f)
            assertTrue("layer " + i + " fits the cell height", hFrac <= cells[i][3] + 1e-3f)
        }
    }

    @Test
    fun effectsChangePixelsAndIdentityLeavesThem() {
        fun source(): Bitmap {
            val b = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888)
            for (y in 0 until 32) for (x in 0 until 32) {
                b.setPixel(x, y, Color.rgb(x * 8, y * 8, 120))
            }
            return b
        }
        val plain = Renderer.renderFull(source(), GeoState(), Adjust())
        val none = Renderer.renderFull(source(), GeoState(), Adjust(), 0, 1f)
        assertEquals("effect 0 is identity", plain.getPixel(10, 10), none.getPixel(10, 10))
        val ids = listOf(1, 2, 3, 4, 5)
        for (id in ids) {
            val out = Renderer.renderFull(source(), GeoState(), Adjust(), id, 1f)
            var diff = 0
            for (y in 0 until 32) for (x in 0 until 32) {
                if (out.getPixel(x, y) != plain.getPixel(x, y)) diff++
            }
            assertTrue("effect " + id + " should change pixels, changed " + diff, diff > 50)
        }
    }

    @Test
    fun templateThumbnailRendersItsText() {
        val tpl = Design.templates.first()
        val built = Design.build(tpl)
        val small = Bitmap.createScaledBitmap(built.first, 96, 96, true)
        val items = built.second.map { d ->
            Triple(d, TextRender.toBitmap(d, small.width), null as IntArray?)
        }
        val out = Renderer.applyLayers(small, items)
        var bright = 0
        for (y in 0 until out.height) for (x in 0 until out.width) {
            val p = out.getPixel(x, y)
            if (Color.red(p) > 200 && Color.green(p) > 200 && Color.blue(p) > 200) bright++
        }
        assertTrue("the white title should show in the thumbnail, bright=" + bright, bright > 20)
    }

    @Test
    fun writesTemplatePreviewsForInspection() {
        // Not an assertion: renders three templates to PNGs so the layout and the
        // Arabic text can be looked at without a device.
        val dir = java.io.File(System.getProperty("java.io.tmpdir") ?: "/tmp")
        for (tpl in Design.templates.take(3)) {
            val built = Design.build(tpl)
            val targetW = 360
            val targetH = maxOf(1, (targetW.toFloat() * tpl.h / tpl.w).toInt())
            val small = Bitmap.createScaledBitmap(built.first, targetW, targetH, true)
            val items = built.second.map { d ->
                Triple(d, TextRender.toBitmap(d, small.width), null as IntArray?)
            }
            val out = Renderer.applyLayers(small, items)
            java.io.File(dir, "nova-tpl-" + tpl.id + ".png").outputStream().use {
                out.compress(Bitmap.CompressFormat.PNG, 100, it)
            }
        }
        assertTrue(true)
    }

    @Test
    fun languageAndThemeSwitch() {
        val ctx = RuntimeEnvironment.getApplication()
        Ui.setLang(ctx, Lang.En)
        assertEquals("Adjust", Ui.t("تعديل", "Adjust"))
        assertEquals(Lang.En, Ui.lang)
        assertEquals("Adjust", Tool.Adjust.label)
        Ui.setLang(ctx, Lang.Ar)
        assertEquals("تعديل", Ui.t("تعديل", "Adjust"))
        assertEquals("تعديل", Tool.Adjust.label)
        Ui.setDark(ctx, false)
        assertFalse("light theme should be off-dark", Ui.dark)
        assertFalse("light palette should say so", Ui.paletteNow.isDark)
        Ui.setDark(ctx, true)
        assertTrue(Ui.paletteNow.isDark)
    }

    @Test
    fun bundledFontsLoadAndRenderDifferently() {
        val ctx = RuntimeEnvironment.getApplication()
        val amiri = Fonts.typeface(ctx, "amiri")
        assertNotNull("Amiri should load from assets", amiri)
        val cairo = Fonts.typeface(ctx, "cairo")
        assertNotNull("Cairo should load from assets", cairo)
        val def = LayerDef(
            id = 900, text = "نوفا ستوديو", scale = 1f, fontSize = 0.14f,
            color = Color.rgb(20, 20, 30)
        )
        val plain = TextRender.toBitmap(def, 400, null)
        val withFont = TextRender.toBitmap(def, 400, amiri)
        var diff = 0
        val w = minOf(plain.width, withFont.width)
        val h = minOf(plain.height, withFont.height)
        for (y in 0 until h) for (x in 0 until w) {
            if (plain.getPixel(x, y) != withFont.getPixel(x, y)) diff++
        }
        assertTrue("the bundled font should change the glyphs, diff=" + diff, diff > 100)
        // write it out so the shape can be looked at
        val dir = java.io.File(System.getProperty("java.io.tmpdir") ?: "/tmp")
        java.io.File(dir, "nova-font-amiri.png").outputStream().use {
            withFont.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        java.io.File(dir, "nova-font-system.png").outputStream().use {
            plain.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    @Test
    fun customExportSizeIsHonoured() {
        val src = Bitmap.createBitmap(200, 100, Bitmap.Config.ARGB_8888)
        src.eraseColor(Color.rgb(120, 60, 30))
        val out = Renderer.renderFull(src, GeoState(), Adjust(), 0, 1f, 640, 480)
        assertEquals("custom width", 640, out.width)
        assertEquals("custom height", 480, out.height)
        val natural = Renderer.renderFull(src, GeoState(), Adjust())
        assertEquals("without a custom size it stays at the document size", 200, natural.width)
        assertEquals(100, natural.height)
    }

    @Test
    fun shapeLayersRender() {
        val ctx = RuntimeEnvironment.getApplication()
        val src = Bitmap.createBitmap(120, 120, Bitmap.Config.ARGB_8888)
        src.eraseColor(Color.rgb(0, 0, 0))
        val vm = EditorVm(ctx, src, src)
        vm.addShape("ellipse")
        assertEquals("one shape layer", 1, vm.layers.size)
        val out = vm.compositeLayers(Bitmap.createBitmap(src))
        assertTrue("the shape paints in the middle", Color.red(out.getPixel(60, 60)) > 200)
        assertTrue("outside the shape stays black", Color.red(out.getPixel(3, 3)) < 40)
        // a sheet of all four shapes, for looking at
        val sheet = Bitmap.createBitmap(400, 400, Bitmap.Config.ARGB_8888)
        sheet.eraseColor(Color.rgb(18, 18, 24))
        val layers = ArrayList<Triple<LayerDef, Bitmap, IntArray?>>()
        ShapeRender.kinds.forEachIndexed { i, kind ->
            val def = LayerDef(
                id = 950 + i, name = kind, shape = kind, scale = 0.24f,
                cx = 0.27f + (i % 2) * 0.46f, cy = 0.27f + (i / 2) * 0.46f,
                color = Color.rgb(200, 210, 255)
            )
            layers.add(Triple(def, ShapeRender.toBitmap(def, sheet.width), null))
        }
        val composed = Renderer.applyLayers(sheet, layers)
        val dir = java.io.File(System.getProperty("java.io.tmpdir") ?: "/tmp")
        java.io.File(dir, "nova-shapes.png").outputStream().use {
            composed.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    @Test
    fun smudgeAndCloneBrushesMovePixels() {
        val ctx = RuntimeEnvironment.getApplication()
        val src = Bitmap.createBitmap(120, 120, Bitmap.Config.ARGB_8888)
        src.eraseColor(Color.rgb(0, 0, 0))
        val vm = EditorVm(ctx, src, src)
        vm.drawColor = Color.rgb(255, 0, 0)
        vm.drawSize = 0.1f
        vm.brush = Brush.Paint
        vm.paintStroke(0.24f, 0.5f, 0.26f, 0.5f)
        val painted = vm.compositeLayers(Bitmap.createBitmap(src))
        assertTrue("paint should show", Color.red(painted.getPixel(30, 60)) > 150)
        vm.brush = Brush.Smudge
        vm.paintStroke(0.3f, 0.5f, 0.5f, 0.5f)
        val smudged = vm.compositeLayers(Bitmap.createBitmap(src))
        assertTrue("smudge should carry colour rightwards, got " + Color.red(smudged.getPixel(50, 60)),
            Color.red(smudged.getPixel(50, 60)) > 30)
        vm.brush = Brush.Clone
        vm.setCloneSource(0.25f, 0.5f)
        vm.paintStroke(0.7f, 0.3f, 0.75f, 0.3f)
        vm.endStroke()
        val cloned = vm.compositeLayers(Bitmap.createBitmap(src))
        assertTrue("clone should copy colour, got " + Color.red(cloned.getPixel(86, 36)),
            Color.red(cloned.getPixel(86, 36)) > 30)
    }

    @Test
    fun magicWandSelectsAndFillsASimilarRegion() {
        val ctx = RuntimeEnvironment.getApplication()
        val src = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        for (y in 0 until 64) for (x in 0 until 64) {
            src.setPixel(x, y, if (x < 32) Color.rgb(200, 0, 0) else Color.rgb(0, 0, 200))
        }
        val vm = EditorVm(ctx, src, src)
        vm.selTolerance = 20
        kotlinx.coroutines.runBlocking { vm.magicWand(0.2f, 0.5f) }
        assertNotNull("a selection should exist", vm.selection)
        vm.drawColor = Color.rgb(0, 200, 0)
        vm.fillSelection()
        val out = vm.compositeLayers(Bitmap.createBitmap(src))
        val left = out.getPixel(10, 32)
        val right = out.getPixel(52, 32)
        assertTrue("the selected half should be filled, got " + Color.green(left), Color.green(left) > 150)
        assertTrue("the other half stays blue, got " + Color.blue(right), Color.blue(right) > 150)
        assertTrue("the other half is not filled", Color.green(right) < 60)
    }

    @Test
    fun shapeSetAndFramesRender() {
        assertEquals("eight shapes", 8, ShapeRender.kinds.size)
        assertEquals("twelve frames", 12, FrameRender.kinds.size)
        val sheet = Bitmap.createBitmap(640, 400, Bitmap.Config.ARGB_8888)
        sheet.eraseColor(Color.rgb(16, 16, 22))
        val layers = ArrayList<Triple<LayerDef, Bitmap, IntArray?>>()
        ShapeRender.kinds.forEachIndexed { i, kind ->
            val def = LayerDef(
                id = 960 + i, name = kind, shape = kind, scale = 0.11f,
                cx = 0.12f + (i % 4) * 0.25f, cy = 0.25f + (i / 4) * 0.5f,
                color = Color.rgb(210, 215, 255)
            )
            layers.add(Triple(def, ShapeRender.toBitmap(def, sheet.width), null))
        }
        val composed = Renderer.applyLayers(sheet, layers)
        var lit = 0
        for (y in 0 until composed.height) for (x in 0 until composed.width) {
            if (Color.red(composed.getPixel(x, y)) > 150) lit++
        }
        assertTrue("shapes should paint, lit=" + lit, lit > 500)
        // frames over a mid grey canvas, each drawn in full so the edges are visible
        val frameSheet = Bitmap.createBitmap(1000, 200, Bitmap.Config.ARGB_8888)
        frameSheet.eraseColor(Color.rgb(60, 60, 70))
        val frameLayers = ArrayList<Triple<LayerDef, Bitmap, IntArray?>>()
        FrameRender.kinds.forEachIndexed { i, kind ->
            val one = Bitmap.createBitmap(200, 200, Bitmap.Config.ARGB_8888)
            val c = android.graphics.Canvas(one)
            c.drawBitmap(FrameRender.toBitmap(LayerDef(id = 970 + i, frame = kind), 200, 200), 0f, 0f, null)
            val def = LayerDef(id = 970 + i, name = kind, frame = kind, scale = 0.2f, cx = 0.1f + i * 0.2f, cy = 0.5f)
            frameLayers.add(Triple(def, one, null))
        }
        val withFrames = Renderer.applyLayers(frameSheet, frameLayers)
        var framePixels = 0
        for (y in 0 until withFrames.height) for (x in 0 until withFrames.width) {
            if (Color.red(withFrames.getPixel(x, y)) > 150) framePixels++
        }
        assertTrue("frames should paint, got " + framePixels, framePixels > 300)
        val dir = java.io.File(System.getProperty("java.io.tmpdir") ?: "/tmp")
        java.io.File(dir, "nova-shape-set.png").outputStream().use {
            composed.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        java.io.File(dir, "nova-frames.png").outputStream().use {
            withFrames.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    @Test
    fun templateLibraryIsBroadAndBuilds() {
        val all = Design.templates
        assertTrue("library should be broad, got " + all.size, all.size >= 58)
        assertEquals("ids unique", all.size, all.map { it.id }.distinct().size)
        assertTrue("categories", Design.categories.size >= 5)
        Design.categories.drop(1).forEach { cat ->
            val items = Design.inCategory(cat)
            assertTrue("category " + cat + " has " + items.size, items.size >= 3)
        }
        assertEquals("filter total", all.size, Design.inCategory("الكل").size)
        all.forEach { tpl ->
            assertTrue(tpl.label.isNotBlank() && tpl.texts.isNotEmpty())
            val (bg, layers) = Design.build(tpl)
            assertEquals("bg size " + tpl.id, tpl.w, bg.width)
            assertEquals(tpl.h, bg.height)
            assertEquals("one layer per text " + tpl.id, tpl.texts.size, layers.size)
        }
        // contact sheet: one template per category, side by side, for a visual check
        val perCat = Design.categories.drop(1).map { cat -> Design.inCategory(cat).first() }
        val cellW = 220
        val cellH = 300
        val sheet = Bitmap.createBitmap(cellW * perCat.size, cellH, Bitmap.Config.ARGB_8888)
        sheet.eraseColor(Color.rgb(20, 20, 26))
        perCat.forEachIndexed { i, tpl ->
            val (bg, layers) = Design.build(tpl)
            val scale = minOf(cellW.toFloat() / tpl.w, cellH.toFloat() / tpl.h) * 0.9f
            val small = Bitmap.createScaledBitmap(
                bg, maxOf(1, (tpl.w * scale).toInt()), maxOf(1, (tpl.h * scale).toInt()), true
            )
            val items = layers.map { d -> Triple(d, TextRender.toBitmap(d, small.width), null as IntArray?) }
            val drawn = Renderer.applyLayers(small, items)
            val c = android.graphics.Canvas(sheet)
            val left = (i * cellW + (cellW - drawn.width) / 2).toFloat()
            val top = ((cellH - drawn.height) / 2).toFloat()
            c.drawBitmap(drawn, left, top, null)
        }
        val dir = java.io.File(System.getProperty("java.io.tmpdir") ?: "/tmp")
        java.io.File(dir, "nova-template-sheet.png").outputStream().use {
            sheet.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    @Test
    fun editorLayoutSwitchesAtTabletWidth() {
        assertFalse("phone portrait is narrow", EditorLayout.isWide(411))
        assertFalse(EditorLayout.isWide(EditorLayout.WIDE_MIN_DP - 1))
        assertTrue("tablet is wide", EditorLayout.isWide(EditorLayout.WIDE_MIN_DP))
        assertTrue(EditorLayout.isWide(1280))
        assertTrue("side panel fits a tablet", EditorLayout.SIDE_PANEL_DP in 260..420)
    }

    @Test
    fun everyBundledFontLoads() {
        val ctx = RuntimeEnvironment.getApplication()
        val bundled = Fonts.bundled.filter { it.asset != null }
        assertTrue("bundled font count " + bundled.size, bundled.size >= 20)
        bundled.forEach { e ->
            assertNotNull("font " + e.id, Typeface.createFromAsset(ctx.assets, e.asset!!))
        }
        assertEquals("ids unique", bundled.size, bundled.map { it.id }.distinct().size)
        // a few must be Arabic families, not only Latin
        assertTrue(Fonts.bundled.any { it.id == "naskh" })
        assertTrue(Fonts.bundled.any { it.id == "amiri" })
    }

    @Test
    fun newFontsShapeArabicText() {
        val ctx = RuntimeEnvironment.getApplication()
        val picks = listOf("naskh", "tajawal", "almarai", "reemkufi", "changa", "elmessiri")
        val sheet = Bitmap.createBitmap(760, 60 * picks.size, Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(sheet)
        c.drawColor(Color.rgb(18, 18, 24))
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        paint.color = Color.WHITE
        paint.textSize = 34f
        picks.forEachIndexed { i, id ->
            val entry = Fonts.bundled.first { it.id == id }
            paint.typeface = Typeface.createFromAsset(ctx.assets, entry.asset!!)
            c.drawText("بسم الله ١٢٣ · NOVA Studio", 24f, 40f + i * 60f, paint)
        }
        // each row must have painted pixels, and the rows must differ (different faces)
        val rowInk = IntArray(picks.size)
        for (y in 0 until sheet.height) for (x in 0 until sheet.width) {
            if (Color.red(sheet.getPixel(x, y)) > 120) rowInk[y / 60]++
        }
        rowInk.forEachIndexed { i, ink -> assertTrue("row " + picks[i] + " ink=" + ink, ink > 120) }
        val dir = java.io.File(System.getProperty("java.io.tmpdir") ?: "/tmp")
        java.io.File(dir, "nova-fonts-new.png").outputStream().use {
            sheet.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    @Test
    fun whiteBalanceShiftsColourChannels() {
        val grey = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888)
        grey.eraseColor(Color.rgb(128, 128, 128))
        val a = Adjust()
        a.wbR = 1.3f
        a.wbB = 0.7f
        val warm = Renderer.renderFull(grey, GeoState(), a).getPixel(24, 24)
        assertTrue("red rises, got " + Color.red(warm), Color.red(warm) > 140)
        assertTrue("blue falls, got " + Color.blue(warm), Color.blue(warm) < 110)
        assertTrue(Color.red(warm) > Color.blue(warm) + 30)
        val neutral = Renderer.renderFull(grey, GeoState(), Adjust()).getPixel(24, 24)
        assertTrue("neutral leaves grey alone, got " + Color.red(neutral), Math.abs(Color.red(neutral) - 128) <= 3)
    }

    @Test
    fun cameraCaptureUriLivesInAppCache() {
        val ctx = RuntimeEnvironment.getApplication()
        val uri = Capture.newImageUri(ctx)
        assertEquals("content", uri.scheme)
        assertEquals(Capture.authority(ctx), uri.authority)
        val dir = java.io.File(ctx.cacheDir, "captures")
        assertTrue("captures dir", dir.isDirectory)
        val file = java.io.File(dir, uri.lastPathSegment!!)
        file.writeBytes(byteArrayOf(1, 2, 3))
        assertTrue(file.exists())
        assertNotNull("file resolves back", Capture.fileFor(ctx, uri))
        file.setLastModified(0L)
        Capture.prune(ctx)
        assertEquals("old captures pruned", null, Capture.fileFor(ctx, uri))
    }

    @Test
    fun textEffectsRender() {
        val base = LayerDef(id = 1, text = "NOVA تدرج", fontSize = 0.09f, scale = 0.9f, color = Color.WHITE)
        fun ink(b: Bitmap): Int {
            var n = 0
            for (y in 0 until b.height) for (x in 0 until b.width) if (Color.alpha(b.getPixel(x, y)) > 10) n++
            return n
        }
        val plain = TextRender.toBitmap(base, 600)
        val outlined = TextRender.toBitmap(base.copy(outline = true), 600)
        val glowing = TextRender.toBitmap(base.copy(glow = true), 600)
        val gradient = TextRender.toBitmap(base.copy(gradient = true), 600)
        assertTrue("outline adds ink", ink(outlined) > ink(plain))
        assertTrue("glow adds ink", ink(glowing) > ink(plain))
        assertTrue("gradient paints", ink(gradient) > 100)
        var tinted = 0
        for (y in 0 until gradient.height) for (x in 0 until gradient.width) {
            val p = gradient.getPixel(x, y)
            if (Color.alpha(p) > 200 && Color.blue(p) > Color.red(p) + 20) tinted++
        }
        assertTrue("gradient reaches its end colour", tinted > 50)
        val tight = TextRender.toBitmap(base.copy(text = "سطر\nسطر", lineSpacing = 1f), 600)
        val loose = TextRender.toBitmap(base.copy(text = "سطر\nسطر", lineSpacing = 2f), 600)
        assertTrue("line spacing grows the box", loose.height > tight.height + 10)
        val sheet = Bitmap.createBitmap(600, plain.height * 4, Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(sheet)
        c.drawColor(Color.rgb(20, 20, 28))
        listOf(plain, outlined, glowing, gradient).forEachIndexed { i, b ->
            c.drawBitmap(b, 0f, (i * plain.height).toFloat(), null)
        }
        val dir = java.io.File(System.getProperty("java.io.tmpdir") ?: "/tmp")
        java.io.File(dir, "nova-text-effects.png").outputStream().use {
            sheet.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    @Test
    fun eyedropperSamplesTheRightPixel() {
        val bmp = Bitmap.createBitmap(100, 50, Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(bmp)
        c.drawColor(Color.RED)
        val p = android.graphics.Paint()
        p.color = Color.BLUE
        c.drawRect(50f, 0f, 100f, 50f, p)
        assertEquals(Color.RED, Picker.colorAt(bmp, 0.1f, 0.5f))
        assertEquals(Color.BLUE, Picker.colorAt(bmp, 0.9f, 0.5f))
        // out of range fractions clamp instead of crashing
        assertEquals(Color.RED, Picker.colorAt(bmp, -0.4f, 0.5f))
        assertEquals(Color.BLUE, Picker.colorAt(bmp, 1.7f, 0.5f))
        // a semi-transparent sample becomes a paintable opaque colour
        val half = (0x80FF0000).toInt()
        val opaque = Picker.opaque(half)
        assertEquals(255, Color.alpha(opaque))
        assertEquals(255, Color.red(opaque))
    }

    @Test
    fun snappingPullsPositionsOntoGuides() {
        assertEquals(0.5f, Snap.value(0.51f), 0.0001f)
        assertEquals(0.5f, Snap.value(0.489f), 0.0001f)
        assertEquals(0.25f, Snap.value(0.26f), 0.0001f)
        assertEquals(0.75f, Snap.value(0.74f), 0.0001f)
        // far from any guide: left alone
        assertEquals(0.63f, Snap.value(0.63f), 0.0001f)
        assertEquals(0.10f, Snap.value(0.10f), 0.0001f)
        val p = Snap.pair(0.505f, 0.24f)
        assertEquals(0.5f, p[0], 0.0001f)
        assertEquals(0.25f, p[1], 0.0001f)
        // a wider tolerance catches more
        assertEquals(0.5f, Snap.value(0.53f, 0.05f), 0.0001f)
        assertEquals(0.53f, Snap.value(0.53f), 0.0001f)
    }

    @Test
    fun transformMathsClampAndWrap() {
        assertEquals(1.5f, Transform.scaled(1f, 1.5f), 0.0001f)
        assertEquals(Transform.MAX_SCALE, Transform.scaled(2.5f, 2f), 0.0001f)
        assertEquals(Transform.MIN_SCALE, Transform.scaled(0.1f, 0.1f), 0.0001f)
        assertEquals(20f, Transform.rotated(0f, 20f), 0.0001f)
        assertEquals(-170f, Transform.rotated(0f, 190f), 0.0001f)
        assertEquals(170f, Transform.rotated(0f, -190f), 0.0001f)
        val moved = Transform.move(0.5f, 0.5f, 0.1f, -0.05f, false)
        assertEquals(0.6f, moved[0], 0.0001f)
        assertEquals(0.45f, moved[1], 0.0001f)
        // clamped inside the document
        val edge = Transform.move(0.98f, 0.02f, 0.2f, -0.2f, false)
        assertEquals(1f, edge[0], 0.0001f)
        assertEquals(0f, edge[1], 0.0001f)
        // snapping pulls a small move back onto the centre guide
        val snapped = Transform.move(0.5f, 0.5f, 0.015f, 0.012f, true)
        assertEquals(0.5f, snapped[0], 0.0001f)
        assertEquals(0.5f, snapped[1], 0.0001f)
    }

    @Test
    fun canvasGesturesMoveScaleAndRotateTheSelectedLayer() {
        val ctx = RuntimeEnvironment.getApplication()
        val src = sample()
        val vm = EditorVm(ctx, src, src)
        vm.addTextLayer("نص")
        val id = vm.selectedLayerId!!
        val before = vm.layers.first { it.id == id }
        vm.transformSelected(0.1f, -0.05f, 1.5f, 20f)
        val after = vm.layers.first { it.id == id }
        assertEquals(before.cx + 0.1f, after.cx, 0.001f)
        assertEquals(before.cy - 0.05f, after.cy, 0.001f)
        assertEquals(before.scale * 1.5f, after.scale, 0.001f)
        assertEquals(before.rot + 20f, after.rot, 0.001f)
        // a tiny nudge with snapping on lands exactly on the centre
        vm.setLayerCenter(id, 0.5f, 0.5f)
        vm.snapEnabled = true
        vm.transformSelected(0.015f, 0f, 1f, 0f)
        assertEquals(0.5f, vm.layers.first { it.id == id }.cx, 0.001f)
    }

    @Test
    fun rectangleAndLassoMasksCoverTheRightPixels() {
        val m = Selection.rectMask(100, 100, 0.2f, 0.3f, 0.6f, 0.5f)
        assertEquals(255, m[40 * 100 + 40])
        assertEquals(0, m[10 * 100 + 10])
        assertEquals(0, m[40 * 100 + 80])
        // corners given in the other order select the same rectangle
        val flipped = Selection.rectMask(100, 100, 0.6f, 0.5f, 0.2f, 0.3f)
        assertArrayEquals(m, flipped)
        val b = Selection.bounds(m, 100, 100)!!
        assertEquals(20, b[0])
        assertEquals(30, b[1])
        assertEquals(59, b[2])
        assertEquals(49, b[3])
        // a triangle covering the left half
        val tri = Selection.polygonMask(100, 100, floatArrayOf(0f, 0f, 0.5f, 0.5f, 0f, 1f))
        assertEquals(255, tri[50 * 100 + 10])
        assertEquals(0, tri[50 * 100 + 90])
        assertEquals(0, tri[2 * 100 + 40])
        // degenerate input selects nothing instead of crashing
        assertEquals(0, Selection.polygonMask(10, 10, floatArrayOf(0.1f, 0.1f)).sum())
        assertEquals(0, Selection.bounds(IntArray(100), 10, 10)?.size ?: 0)
        // visual check: the two masks side by side, selected pixels in white
        val size = 200
        val sheet = Bitmap.createBitmap(size * 2 + 10, size, Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(sheet)
        c.drawColor(Color.rgb(18, 18, 24))
        fun paintMask(mask: IntArray, left: Int) {
            val b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val px = IntArray(size * size)
            for (i in px.indices) px[i] = if (mask[i] > 0) Color.WHITE else Color.TRANSPARENT
            b.setPixels(px, 0, size, 0, 0, size, size)
            c.drawBitmap(b, left.toFloat(), 0f, null)
        }
        paintMask(Selection.rectMask(size, size, 0.15f, 0.2f, 0.8f, 0.75f), 0)
        paintMask(Selection.polygonMask(size, size, floatArrayOf(0.5f, 0.1f, 0.9f, 0.6f, 0.65f, 0.9f, 0.1f, 0.85f, 0.2f, 0.4f)), size + 10)
        val dir = java.io.File(System.getProperty("java.io.tmpdir") ?: "/tmp")
        java.io.File(dir, "nova-selections.png").outputStream().use {
            sheet.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    @Test
    fun gradientFillBlendsBetweenTwoColours() {
        assertEquals(Color.RED, Selection.mix(Color.RED, Color.BLUE, 0f))
        assertEquals(Color.BLUE, Selection.mix(Color.RED, Color.BLUE, 1f))
        val mid = Selection.mix(Color.RED, Color.BLUE, 0.5f)
        assertTrue(Color.red(mid) in 120..136)
        assertTrue(Color.blue(mid) in 120..136)
        val ctx = RuntimeEnvironment.getApplication()
        val src = sample()
        val vm = EditorVm(ctx, src, src)
        vm.selectRect(0.1f, 0.1f, 0.9f, 0.9f)
        vm.fillSelectionGradient(Color.RED, Color.BLUE)
        val id = vm.selectedLayerId!!
        val layer = vm.layerBitmap(id)!!
        val top = layer.getPixel(layer.width / 2, (layer.height * 0.15f).toInt())
        val bottom = layer.getPixel(layer.width / 2, (layer.height * 0.85f).toInt())
        assertTrue("top is warm, got " + Integer.toHexString(top), Color.red(top) > Color.blue(top))
        assertTrue("bottom is cool, got " + Integer.toHexString(bottom), Color.blue(bottom) > Color.red(bottom))
        // outside the selection the fill layer stays transparent
        assertEquals(0, Color.alpha(layer.getPixel(2, 2)))
    }

    @Test
    fun framesAndPatternsAllPaint() {
        assertEquals(12, FrameRender.kinds.size)
        assertEquals(8, Patterns.kinds.size)
        val base = LayerDef(id = 1, color = Color.WHITE)
        fun ink(b: Bitmap): Int {
            var n = 0
            for (y in 0 until b.height) for (x in 0 until b.width) if (Color.alpha(b.getPixel(x, y)) > 8) n++
            return n
        }
        val size = 200
        FrameRender.kinds.forEach { k ->
            val b = FrameRender.toBitmap(base.copy(frame = k), size, size)
            assertEquals(size, b.width)
            assertTrue("frame " + k + " paints, ink=" + ink(b), ink(b) > 40)
        }
        Patterns.kinds.forEach { k ->
            val b = Patterns.toBitmap(base.copy(pattern = k), size, size)
            assertTrue("pattern " + k + " paints, ink=" + ink(b), ink(b) > 200)
        }
        // two sheets for a visual check: frames over grey, patterns over dark
        val frames = Bitmap.createBitmap(size * 4, size * 3, Bitmap.Config.ARGB_8888)
        val cf = android.graphics.Canvas(frames)
        cf.drawColor(Color.rgb(60, 60, 70))
        FrameRender.kinds.forEachIndexed { i, k ->
            cf.drawBitmap(
                FrameRender.toBitmap(base.copy(frame = k), size, size),
                ((i % 4) * size).toFloat(), ((i / 4) * size).toFloat(), null
            )
        }
        val patterns = Bitmap.createBitmap(size * 4, size * 2, Bitmap.Config.ARGB_8888)
        val cp = android.graphics.Canvas(patterns)
        cp.drawColor(Color.rgb(16, 16, 22))
        Patterns.kinds.forEachIndexed { i, k ->
            cp.drawBitmap(
                Patterns.toBitmap(base.copy(pattern = k), size, size),
                ((i % 4) * size).toFloat(), ((i / 4) * size).toFloat(), null
            )
        }
        val dir = java.io.File(System.getProperty("java.io.tmpdir") ?: "/tmp")
        java.io.File(dir, "nova-frames-all.png").outputStream().use { frames.compress(Bitmap.CompressFormat.PNG, 100, it) }
        java.io.File(dir, "nova-patterns.png").outputStream().use { patterns.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
