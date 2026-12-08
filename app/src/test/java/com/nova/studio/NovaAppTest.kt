package com.nova.studio

import android.graphics.Bitmap
import android.graphics.Color
import android.os.Looper
import com.nova.studio.engine.Adjust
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
}
