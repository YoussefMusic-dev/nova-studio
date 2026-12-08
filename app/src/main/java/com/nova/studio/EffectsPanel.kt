package com.nova.studio

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nova.studio.engine.Effects

private val EText: Color @Composable get() = Ui.colors.textMain
private val EAccent: Color @Composable get() = Ui.colors.accent
private val ECard: Color @Composable get() = Ui.colors.card

/** Artistic effects that work on neighbouring pixels. */
@Composable
fun EffectsPanel(vm: EditorVm) {
    Column(Modifier.fillMaxWidth().padding(10.dp)) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
            for (index in 0 until Effects.count()) {
                val name = Effects.name(index)
                val on = vm.effectId == index
                Surface(
                    color = if (on) EAccent else ECard,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.padding(horizontal = 3.dp)
                        .clickable { vm.effectId = index }
                ) {
                    Text(
                        name, color = if (on) Color.White else EText, fontSize = 13.sp,
                        fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }
            }
        }
        if (vm.effectId > 0) {
            Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(Ui.t("القوة", "Strength"), color = EText, fontSize = 12.sp, modifier = Modifier.padding(end = 8.dp))
                Slider(
                    value = vm.effectAmount, onValueChange = { vm.effectAmount = it },
                    valueRange = 0f..1f, modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
