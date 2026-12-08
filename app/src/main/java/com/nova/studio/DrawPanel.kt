package com.nova.studio

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val DText: Color @Composable get() = Ui.colors.textMain
private val DDim: Color @Composable get() = Ui.colors.textDim
private val DAccent: Color @Composable get() = Ui.colors.accent

/** Brush colour, size, eraser and a clean drawing layer. */
@Composable
fun DrawPanel(vm: EditorVm) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { vm.drawErase = false }) {
                Text(
                    Ui.t("فرشاة", "Brush"), color = if (!vm.drawErase) DAccent else DText, fontSize = 13.sp,
                    fontWeight = if (!vm.drawErase) FontWeight.SemiBold else FontWeight.Normal
                )
            }
            TextButton(onClick = { vm.drawErase = true }) {
                Text(
                    Ui.t("ممحاة", "Eraser"), color = if (vm.drawErase) DAccent else DText, fontSize = 13.sp,
                    fontWeight = if (vm.drawErase) FontWeight.SemiBold else FontWeight.Normal
                )
            }
            TextButton(onClick = { vm.eyedropper = !vm.eyedropper }) {
                Text(
                    if (vm.eyedropper) Ui.t("قطارة ✓", "Eyedropper ✓") else Ui.t("قطارة", "Eyedropper"),
                    color = if (vm.eyedropper) DAccent else DText, fontSize = 13.sp,
                    fontWeight = if (vm.eyedropper) FontWeight.SemiBold else FontWeight.Normal
                )
            }
            TextButton(onClick = { vm.clearDrawLayer() }) {
                Text(Ui.t("امسح الرسم", "Clear drawing"), color = DDim, fontSize = 12.sp)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp)) {
            Text(Ui.t("الحجم", "Size"), color = DDim, fontSize = 12.sp, modifier = Modifier.padding(end = 6.dp))
            Slider(
                value = vm.drawSize, onValueChange = { vm.drawSize = it },
                valueRange = 0.002f..0.15f, modifier = Modifier.weight(1f)
            )
        }
        Row(Modifier.padding(top = 4.dp)) {
            for (c in listOf(0xFFFFFFFF, 0xFF000000, 0xFF7C5CFF, 0xFFFF5252, 0xFFFFD54F, 0xFF4FC3F7, 0xFF66BB6A)) {
                val on = vm.drawColor == c.toInt()
                Surface(
                    color = Color(c.toInt()),
                    shape = RoundedCornerShape(50),
                    border = if (on) BorderStroke(2.dp, DAccent) else null,
                    modifier = Modifier.padding(4.dp).size(28.dp)
                        .clickable { vm.drawColor = c.toInt(); vm.drawErase = false }
                ) { Box(Modifier) }
            }
        }
        Text(Ui.t("ارسم بإصبعك على الصورة", "Draw with your finger on the photo"), color = DDim, fontSize = 11.sp, modifier = Modifier.padding(start = 6.dp))
    }
}
