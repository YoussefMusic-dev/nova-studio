package com.nova.studio

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.nova.studio.engine.BlendMode
import kotlinx.coroutines.launch

private val LText = Color(0xFFEDEDF2)
private val LDim = Color(0xFF9A9AA8)
private val LAccent = Color(0xFF7C5CFF)
private val LCard = Color(0xFF1C1C22)
private val LDanger = Color(0xFFFF6B6B)

/** Layer stack: add, reorder, hide, opacity, size, rotation and blend mode. */
@Composable
fun LayersPanel(vm: EditorVm) {
    val scope = rememberCoroutineScope()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) scope.launch { vm.addLayer(uri) }
    }
    Column(
        Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 4.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { picker.launch("image/*") }) {
                Text("+ صورة كطبقة", color = LAccent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
            TextButton(onClick = { vm.createGroup() }) {
                Text("جموعة", color = LText, fontSize = 13.sp)
            }
            TextButton(onClick = { vm.addTextLayer() }) {
                Text("نص", color = LAccent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
            val sel = vm.selectedLayerId
            if (sel > 0) {
                TextButton(onClick = { vm.duplicateLayer(sel) }) {
                    Text("نسخ", color = LText, fontSize = 13.sp)
                }
                TextButton(onClick = { vm.deleteLayer(sel) }) {
                    Text("حذف", color = LDanger, fontSize = 13.sp)
                }
            }
        }
        if (vm.layers.isEmpty()) {
            Text(
                "مفيش طبقات لسه. ضيف صورة تبقى طبقة فوق الصورة الأصلية، وتقدر تغيّر حجمها وشفافيتها ودورانها وطريقة دمجها.",
                color = LDim, fontSize = 12.sp, modifier = Modifier.padding(6.dp)
            )
            return@Column
        }
        // Top of the stack first, the way layer panels usually read.
        for (layer in vm.layers.reversed()) {
            val selected = layer.id == vm.selectedLayerId
            Surface(
                color = if (selected) LAccent.copy(alpha = 0.22f) else LCard,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
                    .clickable { vm.selectedLayerId = layer.id }
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        if (layer.visible) "👁" else "✕",
                        color = if (layer.visible) LText else LDim, fontSize = 14.sp,
                        modifier = Modifier.clickable { vm.toggleLayer(layer.id) }.padding(4.dp)
                    )
                    Text(
                        layer.name, color = LText, fontSize = 12.sp,
                        modifier = Modifier.weight(1f).padding(start = 6.dp)
                    )
                    Text(
                        if (layer.locked) "🔒" else "🔓", color = LDim, fontSize = 12.sp,
                        modifier = Modifier.clickable { vm.toggleLock(layer.id) }.padding(4.dp)
                    )
                    Text(
                        if (layer.clipTo != 0) "✂" else "✂", color = if (layer.clipTo != 0) LAccent else LDim,
                        fontSize = 12.sp,
                        modifier = Modifier.clickable { vm.toggleClip(layer.id) }.padding(4.dp)
                    )
                    Text(
                        "▲", color = LDim, fontSize = 13.sp,
                        modifier = Modifier.clickable { vm.moveLayer(layer.id, 1) }.padding(6.dp)
                    )
                    Text(
                        "▼", color = LDim, fontSize = 13.sp,
                        modifier = Modifier.clickable { vm.moveLayer(layer.id, -1) }.padding(6.dp)
                    )
                }
            }
        }
        for (g in vm.groups) {
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(g.name, color = LText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(end = 6.dp))
                Text(if (g.visible) "👁" else "✕", color = LDim, fontSize = 12.sp,
                    modifier = Modifier.clickable { vm.toggleGroup(g.id) }.padding(4.dp))
                Slider(value = g.opacity, onValueChange = { vm.setGroupOpacity(g.id, it) },
                    valueRange = 0f..1f, modifier = Modifier.weight(1f))
                Text("حذف", color = LDanger, fontSize = 11.sp,
                    modifier = Modifier.clickable { vm.deleteGroup(g.id) }.padding(4.dp))
            }
        }
        val sel = vm.layers.firstOrNull { it.id == vm.selectedLayerId } ?: return@Column
        if (sel.text != null) {
            TextDialogButton(vm, sel)
            LSlider("حجم النص", sel.fontSize, 0.02f..0.3f) { vm.setLayerFontSize(sel.id, it) }
        }
        LSlider("شفافية", sel.opacity, 0f..1f) { vm.setLayerOpacity(sel.id, it) }
        LSlider("حجم", sel.scale, 0.05f..2f) { vm.setLayerScale(sel.id, it) }
        LSlider("دوران", sel.rot, -180f..180f) { vm.setLayerRot(sel.id, it) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = {
                if (!sel.hasMask) vm.addMask(sel.id) else vm.maskPainting = !vm.maskPainting
            }) {
                Text(
                    if (vm.maskPainting) "قناع: ارسم" else "قناع",
                    color = if (vm.maskPainting) LAccent else LText, fontSize = 13.sp
                )
            }
            if (sel.hasMask) {
                TextButton(onClick = { vm.maskErase = !vm.maskErase }) {
                    Text(if (vm.maskErase) "وضع: مسح" else "وضع: رسم", color = LText, fontSize = 12.sp)
                }
                TextButton(onClick = { vm.clearMask(sel.id) }) {
                    Text("امسح القناع", color = LDim, fontSize = 12.sp)
                }
            }
        }
        if (vm.maskPainting) {
            Text("ارسم بإصبعك على الصورة", color = LDim, fontSize = 11.sp, modifier = Modifier.padding(start = 6.dp))
            LSlider("فرشاة", vm.maskBrush, 0.01f..0.4f) { vm.maskBrush = it }
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 2.dp)) {
            for (m in BlendMode.values()) {
                val on = sel.blend == m
                Surface(
                    color = if (on) LAccent else LCard,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.padding(horizontal = 3.dp).clickable { vm.setLayerBlend(sel.id, m) }
                ) {
                    Text(
                        m.label,
                        color = if (on) Color.White else LText,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun LSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = LDim, fontSize = 12.sp, modifier = Modifier.width(52.dp))
        Slider(value = value, onValueChange = onChange, valueRange = range, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun TextDialogButton(vm: EditorVm, sel: LayerDef) {
    var open by remember { mutableStateOf(false) }
    TextButton(onClick = { open = true }) {
        Text("تعديل النص", color = LAccent, fontSize = 13.sp)
    }
    if (open) {
        var draft by remember(sel.id) { mutableStateOf(sel.text ?: "") }
        Dialog(onDismissRequest = { open = false }) {
            Surface(color = LCard, shape = RoundedCornerShape(14.dp)) {
                Column(Modifier.padding(14.dp)) {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it; vm.setLayerText(sel.id, it) },
                        label = { Text("النص", color = LDim) },
                        textStyle = LocalTextStyle.current.copy(color = LText, textAlign = TextAlign.End),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(Modifier.padding(top = 8.dp)) {
                        TextButton(onClick = { vm.toggleLayerBold(sel.id) }) {
                            Text(if (sel.bold) "عريض ✓" else "عريض", color = LText, fontSize = 12.sp)
                        }
                        TextButton(onClick = { vm.toggleLayerShadow(sel.id) }) {
                            Text(if (sel.shadow) "ظل ✓" else "ظل", color = LText, fontSize = 12.sp)
                        }
                        TextButton(onClick = { open = false }) {
                            Text("تم", color = LAccent, fontSize = 13.sp)
                        }
                    }
                    Row(Modifier.padding(top = 4.dp)) {
                        for (c in listOf(0xFFFFFFFF, 0xFF000000, 0xFF7C5CFF, 0xFFFF5252, 0xFFFFD54F, 0xFF4FC3F7)) {
                            Box(
                                Modifier.padding(4.dp)
                                    .size(26.dp)
                                    .background(Color(c.toInt()), RoundedCornerShape(50))
                                    .clickable { vm.setLayerColor(sel.id, c.toInt()) }
                            )
                        }
                    }
                }
            }
        }
    }
}
