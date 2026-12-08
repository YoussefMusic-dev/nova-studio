package com.nova.studio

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
        Text(
            Ui.t("دوس على الصورة تختار منطقة متشابهة اللون", "Tap the photo to select a similar colour area"),
            color = SDim, fontSize = 11.sp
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
