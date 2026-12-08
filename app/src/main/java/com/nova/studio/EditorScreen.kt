package com.nova.studio

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import com.nova.studio.engine.Curve
import com.nova.studio.engine.Filters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.hypot

val Bg: Color @Composable get() = Ui.colors.bg
val Panel: Color @Composable get() = Ui.colors.panel
val CardColor: Color @Composable get() = Ui.colors.card
val Accent: Color @Composable get() = Ui.colors.accent
val TextMain: Color @Composable get() = Ui.colors.textMain
val TextDim: Color @Composable get() = Ui.colors.textDim

private val BAND_NAMES: List<String>
    get() = listOf(
        Ui.t("أحمر", "Red"), Ui.t("برتقالي", "Orange"), Ui.t("أصفر", "Yellow"),
        Ui.t("أخضر", "Green"), Ui.t("سماوي", "Cyan"), Ui.t("أزرق", "Blue"),
        Ui.t("بنفسجي", "Violet"), Ui.t("أرجواني", "Magenta")
    )

private val CURVE_NAMES: List<String>
    get() = listOf("RGB", Ui.t("أحمر", "Red"), Ui.t("أخضر", "Green"), Ui.t("أزرق", "Blue"))

private enum class AspectPreset(val labelAr: String, val labelEn: String, val value: Float) {
    Free("حر", "Free", -1f),
    Square("1:1", "1:1", 1f),
    Portrait45("4:5", "4:5", 0.8f),
    Story("9:16", "9:16", 0.5625f),
    Wide("16:9", "16:9", 1.7777778f);

    val label: String get() = Ui.t(labelAr, labelEn)
}

@Composable
fun EditorScreen(vm: EditorVm, onClose: () -> Unit) {
    val scope = rememberCoroutineScope()
    BoxWithConstraints(Modifier.fillMaxSize().background(Bg)) {
        val wide = EditorLayout.isWide(maxWidth.value.toInt())
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().background(Panel).padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onClose) { Text(Ui.t("رجوع", "Back"), color = TextDim, fontSize = 14.sp) }
                TextButton(onClick = { vm.undo() }, enabled = vm.canUndo) {
                    Text(Ui.t("تراجع", "Undo"), color = if (vm.canUndo) TextMain else Color(0xFF4A4A55), fontSize = 13.sp)
                }
                TextButton(onClick = { vm.redo() }, enabled = vm.canRedo) {
                    Text(Ui.t("إعادة", "Redo"), color = if (vm.canRedo) TextMain else Color(0xFF4A4A55), fontSize = 13.sp)
                }
                Spacer(Modifier.weight(1f))
                Text("NOVA Studio", color = TextMain, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { scope.launch { vm.saveProject() } }) {
                    Text(Ui.t("حفظ", "Save"), color = TextMain, fontSize = 13.sp)
                }
                TextButton(onClick = { vm.showExport = true }) {
                    Text(Ui.t("تصدير", "Export"), color = Accent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            if (wide) {
                Row(Modifier.weight(1f).fillMaxWidth()) {
                    CanvasBox(vm, Modifier.weight(1f).fillMaxHeight())
                    Column(
                        Modifier.width(EditorLayout.SIDE_PANEL_DP.dp)
                            .fillMaxHeight().background(Panel)
                    ) {
                        ToolTabs(vm)
                        Box(Modifier.weight(1f).fillMaxWidth()) { ToolPanel(vm, scope) }
                    }
                }
            } else {
                CanvasBox(vm, Modifier.weight(1f).fillMaxWidth())
                ToolTabs(vm)
                Box(Modifier.fillMaxWidth().height(220.dp).background(Panel)) { ToolPanel(vm, scope) }
            }
        }
        vm.message?.let { msg ->
            Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 236.dp)) {
                Surface(color = CardColor, shape = RoundedCornerShape(12.dp)) {
                    Text(
                        msg, color = TextMain, fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    )
                }
            }
        }
        LaunchedEffect(vm.message) {
            if (vm.message != null) {
                delay(3500)
                vm.message = null
            }
        }
    }
    if (vm.showExport) ExportDialog(vm)
}

@Composable
private fun LayerGestureOverlay(vm: EditorVm, imgW: Int, imgH: Int, boxW: Float, boxH: Float) {
    // The preview is drawn with ContentScale.Fit, so a screen delta becomes a
    // document fraction by dividing by the fitted image size.
    val scale = if (imgW <= 0 || imgH <= 0) 0f else minOf(boxW / imgW, boxH / imgH)
    val dw = (imgW * scale).coerceAtLeast(1f)
    val dh = (imgH * scale).coerceAtLeast(1f)
    Box(
        Modifier.fillMaxSize().pointerInput(imgW, imgH, boxW, boxH) {
            detectTransformGestures { _, pan, zoom, rotation ->
                vm.transformSelected(pan.x / dw, pan.y / dh, zoom, rotation)
            }
        }
    )
}

@Composable
private fun CanvasBox(vm: EditorVm, modifier: Modifier) {
BoxWithConstraints(modifier.background(Color(0xFF0A0A0D))) {
            val boxW = constraints.maxWidth
            val boxH = constraints.maxHeight
            val mode = vm.previewMode
            val cropKey: FloatArray? = if (mode == PreviewMode.Crop) null else vm.geo.crop
            val quadKey: FloatArray? = if (mode == PreviewMode.Normal) vm.geo.quad else null
            LaunchedEffect(
                vm.geo.rotation, vm.geo.flipH, vm.geo.flipV, cropKey, quadKey,
                vm.adjust, boxW, boxH, mode, vm.layerKey, vm.effectId, vm.effectAmount
            ) {
                if (boxW <= 0 || boxH <= 0) return@LaunchedEffect
                delay(50)
                val bmp = withContext(Dispatchers.Default) {
                    val base = Renderer.renderPreview(
                        vm.previewSrc, vm.geo, vm.adjust, boxW, boxH, mode,
                        vm.effectId, vm.effectAmount
                    )
                    vm.compositeLayers(base)
                }
                vm.preview = bmp
            }
            val bmp = vm.preview
            if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit
                )
            } else {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Accent)
                }
            }
            if (vm.showGuides && bmp != null) {
                Canvas(Modifier.fillMaxSize()) {
                    val dash = PathEffect.dashPathEffect(floatArrayOf(14f, 14f))
                    for (f in Snap.GUIDES) {
                        drawLine(
                            Color(0x33FFFFFF), Offset(size.width * f, 0f),
                            Offset(size.width * f, size.height), strokeWidth = 1f, pathEffect = dash
                        )
                        drawLine(
                            Color(0x33FFFFFF), Offset(0f, size.height * f),
                            Offset(size.width, size.height * f), strokeWidth = 1f, pathEffect = dash
                        )
                    }
                }
            }
            if (bmp != null && vm.tool == Tool.Layers && vm.selectedLayerId != null) {
                LayerGestureOverlay(vm, bmp.width, bmp.height, boxW.toFloat(), boxH.toFloat())
            }
            if (bmp != null && mode == PreviewMode.Crop) CropOverlay(vm, bmp.width, bmp.height)
            if (bmp != null && mode == PreviewMode.Perspective) PerspectiveOverlay(vm, bmp.width, bmp.height)
            if (bmp != null && vm.tool == Tool.Select) {
                SelectOverlay(vm, bmp.width, bmp.height, boxW.toFloat(), boxH.toFloat())
            }
            if (bmp != null && vm.tool == Tool.Draw) {
                DrawOverlay(vm, bmp.width, bmp.height, boxW.toFloat(), boxH.toFloat())
            }
            if (bmp != null && vm.maskPainting) {
                MaskOverlay(vm, bmp.width, bmp.height, boxW.toFloat(), boxH.toFloat())
            }
            if (vm.saving) {
                Box(Modifier.fillMaxSize().background(Color(0xB3000000)), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = Accent)
                        Spacer(Modifier.height(12.dp))
                        Text(Ui.t("جاري التصدير…", "Exporting…"), color = TextMain, fontSize = 14.sp)
                    }
                }
            }
            vm.busyLabel?.let { label ->
                Box(Modifier.align(Alignment.TopCenter).padding(top = 12.dp)) {
                    Surface(color = CardColor, shape = RoundedCornerShape(10.dp)) {
                        Text(label, color = TextMain, fontSize = 12.sp, modifier = Modifier.padding(10.dp))
                    }
                }
            }
        }
}

@Composable
private fun ToolPanel(vm: EditorVm, scope: kotlinx.coroutines.CoroutineScope) {
    Column(Modifier.fillMaxSize()) {
        when (vm.tool) {
            Tool.Adjust -> AdjustPanel(vm, scope)
            Tool.Filters -> FiltersPanel(vm)
            Tool.Hsl -> HslPanel(vm)
            Tool.Curves -> CurvesPanel(vm)
            Tool.Crop -> CropPanel(vm, scope)
            Tool.Perspective -> PerspectivePanel(vm)
            Tool.Blur -> BlurPanel(vm)
            Tool.Layers -> LayersPanel(vm)
            Tool.Draw -> DrawPanel(vm)
            Tool.Effects -> EffectsPanel(vm)
            Tool.Select -> SelectPanel(vm)
        }
    
    }
}

@Composable
private fun Chip(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        color = if (selected) Accent else CardColor,
        shape = RoundedCornerShape(50),
        modifier = Modifier.padding(horizontal = 3.dp).clickable { onClick() }
    ) {
        Text(
            label,
            color = if (selected) Color.White else TextMain,
            fontSize = 13.sp,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
        )
    }
}

@Composable
private fun ToolTabs(vm: EditorVm) {
    Row(
        Modifier.fillMaxWidth().background(Color(0xFF141419))
            .horizontalScroll(rememberScrollState()).padding(vertical = 6.dp, horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Tool.values().forEach { t ->
            Chip(t.label, vm.tool == t) { vm.tool = t }
        }
    }
}

@Composable
private fun SliderRow(
    vm: EditorVm,
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float> = -1f..1f,
    onChange: (Float) -> Unit
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = TextDim, fontSize = 12.sp, modifier = Modifier.width(88.dp), maxLines = 1)
        Slider(
            value = value,
            onValueChange = { v ->
                vm.beginGesture()
                onChange(v)
            },
            onValueChangeFinished = { vm.endGesture() },
            valueRange = range,
            modifier = Modifier.weight(1f)
        )
        Text(
            String.format("%.2f", value),
            color = TextDim,
            fontSize = 11.sp,
            textAlign = TextAlign.End,
            modifier = Modifier.width(38.dp)
        )
    }
}

@Composable
private fun AdjustPanel(vm: EditorVm, scope: kotlinx.coroutines.CoroutineScope) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 4.dp)) {
        SliderRow(vm, Ui.t("السطوع", "Brightness"), vm.adjust.brightness) { v -> vm.updateAdjust { it.brightness = v } }
        SliderRow(vm, Ui.t("التباين", "Contrast"), vm.adjust.contrast) { v -> vm.updateAdjust { it.contrast = v } }
        SliderRow(vm, Ui.t("التشبع", "Saturation"), vm.adjust.saturation) { v -> vm.updateAdjust { it.saturation = v } }
        SliderRow(vm, Ui.t("حرارة اللون", "Temperature"), vm.adjust.temperature) { v -> vm.updateAdjust { it.temperature = v } }
        SliderRow(vm, Ui.t("توازن أبيض · أحمر", "White balance · red"), vm.adjust.wbR - 1f, -0.5f..0.5f) { v ->
            vm.updateAdjust { it.wbR = 1f + v }
        }
        SliderRow(vm, Ui.t("توازن أبيض · أخضر", "White balance · green"), vm.adjust.wbG - 1f, -0.5f..0.5f) { v ->
            vm.updateAdjust { it.wbG = 1f + v }
        }
        SliderRow(vm, Ui.t("توازن أبيض · أزرق", "White balance · blue"), vm.adjust.wbB - 1f, -0.5f..0.5f) { v ->
            vm.updateAdjust { it.wbB = 1f + v }
        }
        SliderRow(vm, Ui.t("الإبرازات", "Highlights"), vm.adjust.highlights) { v -> vm.updateAdjust { it.highlights = v } }
        SliderRow(vm, Ui.t("الظلال", "Shadows"), vm.adjust.shadows) { v -> vm.updateAdjust { it.shadows = v } }
        SliderRow(vm, Ui.t("الحدة", "Sharpness"), vm.adjust.sharpness, 0f..1f) { v -> vm.updateAdjust { it.sharpness = v } }
        SliderRow(vm, Ui.t("الوضوح", "Clarity"), vm.adjust.clarity, 0f..1f) { v -> vm.updateAdjust { it.clarity = v } }
        SliderRow(vm, Ui.t("فينييت", "Vignette"), vm.adjust.vignette, 0f..1f) { v -> vm.updateAdjust { it.vignette = v } }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Chip(Ui.t("توازن أبيض تلقائي", "Auto white balance"), vm.adjust.wbR != 1f || vm.adjust.wbB != 1f) {
                scope.launch { vm.autoWhiteBalance() }
            }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { vm.resetAdjust() }) {
                Text(Ui.t("إعادة ضبط الكل", "Reset everything"), color = TextDim, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun FiltersPanel(vm: EditorVm) {
    Column(Modifier.fillMaxSize().padding(top = 4.dp)) {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Filters.PRESETS.forEachIndexed { index, preset ->
                Chip(preset.name, vm.adjust.filterId == index) {
                    vm.record {
                        vm.updateAdjust {
                            it.filterId = index
                            it.filterIntensity = 1f
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        SliderRow(vm, Ui.t("شدة الفلتر", "Filter strength"), vm.adjust.filterIntensity, 0f..1f) { v ->
            vm.updateAdjust { it.filterIntensity = v }
        }
        Text(
            Ui.t("الفلتر بيتحفظ كأرقام مش بيتحرق في الصورة، فتقدر ترجع تغيّره أو تشيله في أي وقت.", "The filter is stored as numbers, not burned into the image, so you can change or remove it at any time."),
            color = TextDim, fontSize = 11.sp,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun HslPanel(vm: EditorVm) {
    val band = vm.hslBand
    Column(Modifier.fillMaxSize().padding(top = 4.dp)) {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BAND_NAMES.forEachIndexed { index, name ->
                Chip(name, band == index) { vm.hslBand = index }
            }
        }
        Spacer(Modifier.height(6.dp))
        SliderRow(vm, Ui.t("تدرّج اللون", "Gradient"), vm.adjust.hslHue[band]) { v -> vm.updateAdjust { it.hslHue[band] = v } }
        SliderRow(vm, Ui.t("التشبع", "Saturation"), vm.adjust.hslSat[band]) { v -> vm.updateAdjust { it.hslSat[band] = v } }
        SliderRow(vm, Ui.t("الإضاءة", "Lightness"), vm.adjust.hslLum[band]) { v -> vm.updateAdjust { it.hslLum[band] = v } }
    }
}

@Composable
private fun CurvesPanel(vm: EditorVm) {
    var channel by remember { mutableStateOf(0) }
    val curve = vm.adjust.curve
    val ch: Curve.Channel = when (channel) {
        1 -> curve.red
        2 -> curve.green
        3 -> curve.blue
        else -> curve.master
    }
    Column(Modifier.fillMaxSize().padding(top = 4.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CURVE_NAMES.forEachIndexed { index, name ->
                Chip(name, channel == index) { channel = index }
            }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { vm.updateAdjust { it.curve.reset() } }) {
                Text(Ui.t("إعادة ضبط", "Reset"), color = TextDim, fontSize = 12.sp)
            }
        }
        CurveEditor(vm, ch, onChanged = { vm.touchAdjust() })
        Text(
            Ui.t("اسحب النقطة لتعديل المنحنى، ودوس في مكان فاضي تضيف نقطة، ودوس على نقطة زيادة تشيلها.", "Drag a point to bend the curve, tap empty space to add a point, tap a point to remove it."),
            color = TextDim, fontSize = 11.sp, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)
        )
    }
}

@Composable
private fun CurveEditor(vm: EditorVm, channel: Curve.Channel, onChanged: () -> Unit) {
    var dragIndex by remember { mutableStateOf(-1) }
    val gridColor = Color(0xFF2E2E38)
    Canvas(
        Modifier.fillMaxWidth().height(150.dp).padding(horizontal = 14.dp, vertical = 4.dp)
            .pointerInput(channel) {
                detectDragGestures(
                    onDragStart = { off ->
                        var best = -1
                        var bestDist = 34f
                        for (i in 0 until channel.count) {
                            val px = channel.xs[i] * size.width
                            val py = (1f - channel.ys[i]) * size.height
                            val d = hypot(off.x - px, off.y - py)
                            if (d < bestDist) {
                                bestDist = d
                                best = i
                            }
                        }
                        dragIndex = best
                        if (best >= 0) vm.beginGesture()
                    },
                    onDragEnd = { dragIndex = -1 },
                    onDragCancel = { dragIndex = -1 },
                    onDrag = { change, _ ->
                        change.consume()
                        if (dragIndex >= 0) {
                            val nx = (change.position.x / size.width).coerceIn(0f, 1f)
                            val ny = (1f - change.position.y / size.height).coerceIn(0f, 1f)
                            channel.move(dragIndex, nx, ny)
                            onChanged()
                        }
                    }
                )
            }
            .pointerInput(channel) {
                detectTapGestures { off ->
                    val nx = (off.x / size.width).coerceIn(0f, 1f)
                    val ny = (1f - off.y / size.height).coerceIn(0f, 1f)
                    var hit = -1
                    for (i in 0 until channel.count) {
                        val px = channel.xs[i] * size.width
                        val py = (1f - channel.ys[i]) * size.height
                        if (hypot(off.x - px, off.y - py) < 34f) {
                            hit = i
                            break
                        }
                    }
                    vm.record {
                        if (hit >= 0) {
                            channel.remove(hit)
                        } else {
                            channel.add(nx, ny)
                        }
                        onChanged()
                    }
                }
            }
    ) {
        drawRect(Color(0xFF101015), Offset(0f, 0f), Size(size.width, size.height))
        for (i in 1..3) {
            val x = size.width * i / 4f
            val y = size.height * i / 4f
            drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), 1f)
            drawLine(gridColor, Offset(0f, y), Offset(size.width, y), 1f)
        }
        drawLine(gridColor, Offset(0f, size.height), Offset(size.width, 0f), 1f)
        val lut = channel.lut()
        var prev = Offset(0f, size.height - lut[0] / 255f * size.height)
        for (i in 1 until 256) {
            val x = size.width * i / 255f
            val y = size.height - lut[i] / 255f * size.height
            val cur = Offset(x, y)
            drawLine(Ui.paletteNow.accent, prev, cur, 2.5f)
            prev = cur
        }
        for (i in 0 until channel.count) {
            val px = channel.xs[i] * size.width
            val py = (1f - channel.ys[i]) * size.height
            drawCircle(Color.White, 7f, Offset(px, py))
            drawCircle(Ui.paletteNow.accent, 4.5f, Offset(px, py))
        }
    }
}

@Composable
private fun CropPanel(vm: EditorVm, scope: kotlinx.coroutines.CoroutineScope) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 4.dp)) {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AspectPreset.values().forEach { p ->
                Chip(p.label, vm.geo.aspect == p.value) { vm.setAspect(p.value) }
            }
        }
        SliderRow(vm, Ui.t("تدوير", "Rotate"), vm.geo.rotation / 180f) { v ->
            vm.setRotation((v * 180f).coerceIn(-180f, 180f))
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Chip(Ui.t("قلب أفقي", "Flip horizontally"), vm.geo.flipH) { vm.toggleFlipH() }
            Chip(Ui.t("قلب رأسي", "Flip vertically"), vm.geo.flipV) { vm.toggleFlipV() }
            Chip(Ui.t("قص تلقائي للحواف", "Auto trim edges"), false) { scope.launch { vm.autoTrimEdges() } }
            Chip(Ui.t("إعادة ضبط", "Reset"), false) { vm.resetGeometry() }
        }
        Text(
            Ui.t("اسحب من جوه المستطيل لتحريك القص، ومن الزوايا لتكبيره أو تصغيره.", "Drag inside the rectangle to move the crop, drag a corner to resize it."),
            color = TextDim, fontSize = 11.sp,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun PerspectivePanel(vm: EditorVm) {
    Column(Modifier.fillMaxSize().padding(top = 10.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Chip(Ui.t("إعادة ضبط", "Reset"), vm.geo.quad == null) { vm.resetQuad() }
            Spacer(Modifier.weight(1f))
        }
        Text(
            Ui.t("اسحب الأربع زوايا على حواف الحاجة المستقيمة (ورقة، شباك، لوحة)، والتطبيق هيعدّل الميل. الصورة هنا بتظهر زي ما هي؛ التصحيح تشوفه في تبويب تاني.", "Drag the four corners onto the edges of something straight (paper, window, board) and the app corrects the tilt. The photo shows unchanged here; the correction appears in the other tab."),
            color = TextDim, fontSize = 11.sp,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
        )
    }
}

@Composable
private fun BlurPanel(vm: EditorVm) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 4.dp)) {
        SliderRow(vm, Ui.t("بلور كامل", "Full blur"), vm.adjust.blur, 0f..1f) { v -> vm.updateAdjust { it.blur = v } }
        SliderRow(vm, Ui.t("بلور الخلفية", "Background blur"), vm.adjust.backgroundBlur, 0f..1f) { v ->
            vm.updateAdjust { it.backgroundBlur = v }
        }
        SliderRow(vm, Ui.t("حجم الشخص", "Subject size"), vm.adjust.maskRx, 0.12f..0.9f) { v ->
            vm.updateAdjust {
                it.maskRx = v
                it.maskRy = (v * 1.35f).coerceAtMost(0.95f)
            }
        }
        SliderRow(vm, Ui.t("نعومة الحافة", "Edge softness"), vm.adjust.maskFeather, 0.05f..0.8f) { v ->
            vm.updateAdjust { it.maskFeather = v }
        }
        SliderRow(vm, Ui.t("مكان الشخص", "Subject position"), vm.adjust.maskCy, 0.1f..0.9f) { v -> vm.updateAdjust { it.maskCy = v } }
        Text(
            Ui.t("بلور الخلفية بيفضل وسط الصورة حاد وبينعّم اللي حواليه. ظبط الحجم والمكان على اللي عايزه يفضل واضح.", "Background blur keeps the middle of the photo sharp and softens around it. Adjust size and position to what you want to keep clear."),
            color = TextDim, fontSize = 11.sp,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun CropOverlay(vm: EditorVm, imageW: Int, imageH: Int) {
    var handle by remember { mutableStateOf(Handle.None) }
    var lastPos by remember { mutableStateOf(Offset.Zero) }
    val imageAspect = imageW.toFloat() / imageH.toFloat()

    Canvas(
        Modifier.fillMaxSize().pointerInput(Unit) {
            detectDragGestures(
                onDragStart = { off ->
                    val img = fitRect(size.width.toFloat(), size.height.toFloat(), imageAspect)
                    if (img.width <= 0f) {
                        handle = Handle.None
                    } else {
                        vm.beginGesture()
                        val nx = (off.x - img.left) / img.width
                        val ny = (off.y - img.top) / img.height
                        handle = pickHandle(nx, ny, vm.geo.crop, 0.10f)
                        lastPos = Offset(nx, ny)
                    }
                },
                onDragEnd = { handle = Handle.None; vm.endGesture() },
                onDragCancel = { handle = Handle.None; vm.endGesture() },
                onDrag = { change, _ ->
                    change.consume()
                    val img = fitRect(size.width.toFloat(), size.height.toFloat(), imageAspect)
                    if (img.width > 0f && handle != Handle.None) {
                        val nx = (change.position.x - img.left) / img.width
                        val ny = (change.position.y - img.top) / img.height
                        val crop = vm.geo.crop
                        val next = if (handle == Handle.Move) {
                            moveCrop(crop, nx - lastPos.x, ny - lastPos.y)
                        } else {
                            resizeCrop(crop, handle, nx, ny, imageAspect, vm.geo.aspect)
                        }
                        lastPos = Offset(nx, ny)
                        vm.setCrop(next)
                    }
                }
            )
        }
    ) {
        val img = fitRect(size.width, size.height, imageAspect)
        if (img.width <= 0f) return@Canvas
        val crop = vm.geo.crop
        val left = img.left + crop[0] * img.width
        val top = img.top + crop[1] * img.height
        val right = left + crop[2] * img.width
        val bottom = top + crop[3] * img.height
        val dim = Color(0x99000000)
        drawRect(dim, Offset(0f, 0f), Size(size.width, top))
        drawRect(dim, Offset(0f, bottom), Size(size.width, size.height - bottom))
        drawRect(dim, Offset(0f, top), Size(left, bottom - top))
        drawRect(dim, Offset(right, top), Size(size.width - right, bottom - top))
        val border = Color(0xFFFFFFFF)
        drawRect(border, Offset(left, top), Size(right - left, bottom - top), style = Stroke(width = 2f))
        for (i in 1..2) {
            val x = left + (right - left) * i / 3f
            val y = top + (bottom - top) * i / 3f
            drawLine(Color(0x66FFFFFF), Offset(x, top), Offset(x, bottom), strokeWidth = 1f)
            drawLine(Color(0x66FFFFFF), Offset(left, y), Offset(right, y), strokeWidth = 1f)
        }
        val arm = 22f
        val thick = 4f
        drawRect(border, Offset(left - thick / 2, top - thick / 2), Size(arm, thick))
        drawRect(border, Offset(left - thick / 2, top - thick / 2), Size(thick, arm))
        drawRect(border, Offset(right - arm + thick / 2, top - thick / 2), Size(arm, thick))
        drawRect(border, Offset(right - thick / 2, top - thick / 2), Size(thick, arm))
        drawRect(border, Offset(left - thick / 2, bottom - thick / 2), Size(arm, thick))
        drawRect(border, Offset(left - thick / 2, bottom - arm + thick / 2), Size(thick, arm))
        drawRect(border, Offset(right - arm + thick / 2, bottom - thick / 2), Size(arm, thick))
        drawRect(border, Offset(right - thick / 2, bottom - arm + thick / 2), Size(thick, arm))
    }
}

@Composable
private fun PerspectiveOverlay(vm: EditorVm, imageW: Int, imageH: Int) {
    var dragIndex by remember { mutableStateOf(-1) }
    val imageAspect = imageW.toFloat() / imageH.toFloat()

    Canvas(
        Modifier.fillMaxSize().pointerInput(Unit) {
            detectDragGestures(
                onDragStart = { off ->
                    val img = fitRect(size.width.toFloat(), size.height.toFloat(), imageAspect)
                    if (img.width <= 0f) {
                        dragIndex = -1
                    } else {
                        vm.beginGesture()
                        val q = vm.geo.quad ?: floatArrayOf(0f, 0f, 1f, 0f, 1f, 1f, 0f, 1f)
                        var best = -1
                        var bestDist = 60f
                        for (i in 0 until 4) {
                            val px = img.left + q[i * 2] * img.width
                            val py = img.top + q[i * 2 + 1] * img.height
                            val d = hypot(off.x - px, off.y - py)
                            if (d < bestDist) {
                                bestDist = d
                                best = i
                            }
                        }
                        dragIndex = best
                    }
                },
                onDragEnd = { dragIndex = -1; vm.endGesture() },
                onDragCancel = { dragIndex = -1; vm.endGesture() },
                onDrag = { change, _ ->
                    change.consume()
                    val img = fitRect(size.width.toFloat(), size.height.toFloat(), imageAspect)
                    if (img.width > 0f && dragIndex >= 0) {
                        val base = vm.geo.quad ?: floatArrayOf(0f, 0f, 1f, 0f, 1f, 1f, 0f, 1f)
                        val q = base.copyOf()
                        q[dragIndex * 2] = ((change.position.x - img.left) / img.width).coerceIn(0f, 1f)
                        q[dragIndex * 2 + 1] = ((change.position.y - img.top) / img.height).coerceIn(0f, 1f)
                        vm.setQuad(q)
                    }
                }
            )
        }
    ) {
        val img = fitRect(size.width, size.height, imageAspect)
        if (img.width <= 0f) return@Canvas
        val q = vm.geo.quad ?: floatArrayOf(0f, 0f, 1f, 0f, 1f, 1f, 0f, 1f)
        val pts = Array(4) { i ->
            Offset(
                img.left + q[i * 2] * img.width,
                img.top + q[i * 2 + 1] * img.height
            )
        }
        for (i in 0 until 4) {
            drawLine(Color(0xCCFFFFFF), pts[i], pts[(i + 1) % 4], strokeWidth = 2f)
        }
        for (p in pts) {
            drawCircle(Color(0xFF4C8DFF), 12f, p)
            drawCircle(Color.White, 6f, p)
        }
    }
}

@Composable
private fun ExportDialog(vm: EditorVm) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val size = vm.outputSize()
    val needsPermission = Build.VERSION.SDK_INT < 29 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            scope.launch { vm.doExport() }
        } else {
            vm.message = Ui.t("من غير صلاحية التخزين مش هقدر أحفظ الصورة", "Without storage permission the photo cannot be saved")
        }
    }
    Dialog(onDismissRequest = { if (!vm.saving) vm.showExport = false }) {
        Surface(color = CardColor, shape = RoundedCornerShape(20.dp)) {
            Column(Modifier.width(310.dp).padding(20.dp)) {
                Text(Ui.t("تصدير الصورة", "Export image"), color = TextMain, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                Text(Ui.t("المقاس: ${size[0]} × ${size[1]} بكسل", "Size: ${size[0]} × ${size[1]} px"), color = TextDim, fontSize = 12.sp)
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = if (vm.exportW > 0) vm.exportW.toString() else size[0].toString(),
                        onValueChange = { txt ->
                            val v = txt.filter { it.isDigit() }.toIntOrNull()
                            vm.exportW = if (v == null) 0 else v.coerceIn(0, 8192)
                        },
                        label = { Text(Ui.t("العرض", "Width"), color = TextDim, fontSize = 11.sp) },
                        textStyle = LocalTextStyle.current.copy(color = TextMain, fontSize = 13.sp),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = if (vm.exportH > 0) vm.exportH.toString() else size[1].toString(),
                        onValueChange = { txt ->
                            val v = txt.filter { it.isDigit() }.toIntOrNull()
                            vm.exportH = if (v == null) 0 else v.coerceIn(0, 8192)
                        },
                        label = { Text(Ui.t("الارتفاع", "Height"), color = TextDim, fontSize = 11.sp) },
                        textStyle = LocalTextStyle.current.copy(color = TextMain, fontSize = 13.sp),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                TextButton(onClick = { vm.exportW = 0; vm.exportH = 0 }) {
                    Text(Ui.t("مقاس الأصل", "Original size"), color = TextDim, fontSize = 12.sp)
                }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutFormat.values().forEach { f ->
                        Chip(f.label, vm.format == f) { vm.format = f }
                    }
                }
                if (vm.format != OutFormat.PNG) {
                    Spacer(Modifier.height(8.dp))
                    SliderRow(vm, Ui.t("الجودة", "Quality"), vm.quality / 100f, 0.3f..1f) { v -> vm.quality = v * 100f }
                }
                Spacer(Modifier.height(16.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { if (!vm.saving) vm.showExport = false }) {
                        Text(Ui.t("إلغاء", "Cancel"), color = TextDim, fontSize = 14.sp)
                    }
                    Spacer(Modifier.weight(1f))
                    Surface(
                        color = Accent,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.clickable(enabled = !vm.saving) {
                            if (needsPermission) {
                                permissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                            } else {
                                scope.launch { vm.doExport() }
                            }
                        }
                    ) {
                        Text(
                            Ui.t("حفظ في المعرض", "Save to gallery"), color = Color.White, fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 11.dp)
                        )
                    }
                }
            }
        }
    }
}
