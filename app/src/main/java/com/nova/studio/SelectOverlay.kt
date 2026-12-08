package com.nova.studio

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.launch

/** Tap to pick a colour region with the magic wand. */
@Composable
fun SelectOverlay(vm: EditorVm, imgW: Int, imgH: Int, boxW: Float, boxH: Float) {
    val scope = rememberCoroutineScope()
    Box(
        Modifier.fillMaxSize().pointerInput(imgW, imgH, boxW, boxH) {
            detectTapGestures(onTap = { pos ->
                if (imgW > 0 && imgH > 0 && boxW > 0f && boxH > 0f) {
                    val scale = minOf(boxW / imgW, boxH / imgH)
                    val dw = imgW * scale
                    val dh = imgH * scale
                    val fx = (pos.x - (boxW - dw) / 2f) / dw
                    val fy = (pos.y - (boxH - dh) / 2f) / dh
                    if (fx in 0f..1f && fy in 0f..1f) {
                        scope.launch { vm.magicWand(fx, fy) }
                    }
                }
            })
        }
    )
}
