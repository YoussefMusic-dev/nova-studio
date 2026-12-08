package com.nova.studio

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val SText: Color @Composable get() = Ui.colors.textMain
private val SDim: Color @Composable get() = Ui.colors.textDim
private val SAccent: Color @Composable get() = Ui.colors.accent

/** Magic wand selection: tolerance, then fill, erase or clear. */
@Composable
fun SelectPanel(vm: EditorVm) {
    Column(Modifier.fillMaxWidth().padding(10.dp)) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
            SelMode.values().forEach { m ->
                val on = vm.selMode == m
                Surface(
                    color = if (on) SAccent else Ui.colors.card,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.padding(horizontal = 3.dp).clickable { vm.selMode = m }
                ) {
                    Text(
                        Ui.t(m.labelAr, m.labelEn), color = if (on) Color.White else SText, fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }
        Text(
            Ui.t(
                "دوس لتختار لون متشابه، أو اسحب لمستطيل أو شكل حر",
                "Tap for a similar colour, or drag a rectangle or a free shape"
            ),
            color = SDim, fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp)
        )
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
            Text(Ui.t("التسامح", "Tolerance"), color = SDim, fontSize = 12.sp,
                modifier = Modifier.padding(end = 8.dp))
            Slider(
                value = vm.selTolerance.toFloat(), onValueChange = { vm.selTolerance = it.toInt() },
                valueRange = 4f..120f, modifier = Modifier.weight(1f)
            )
        }
        Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            val has = vm.selection != null
            TextButton(enabled = has, onClick = { vm.fillSelectionGradient(vm.drawColor, 0xFF9C8CFF.toInt()) }) {
                Text(Ui.t("تدرج", "Gradient"), color = if (has) SAccent else SDim, fontSize = 13.sp)
            }
            TextButton(enabled = has, onClick = { vm.fillSelection() }) {
                Text(Ui.t("املأ باللون", "Fill with colour"), color = if (has) SAccent else SDim, fontSize = 13.sp)
            }
            TextButton(enabled = has, onClick = { vm.eraseSelectionFromLayer(vm.selectedLayerId) }) {
                Text(Ui.t("امسح من الطبقة", "Erase from layer"), color = if (has) SText else SDim, fontSize = 13.sp)
            }
            TextButton(enabled = has, onClick = { vm.clearSelection() }) {
                Text(Ui.t("إلغاء", "Clear"), color = SDim, fontSize = 12.sp)
            }
        }
    }
}
