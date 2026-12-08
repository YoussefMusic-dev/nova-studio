package com.nova.studio

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput

/** Finger painting on the selected layer's mask, mapped through the same fit as the preview. */
@Composable
fun MaskOverlay(vm: EditorVm, imgW: Int, imgH: Int, boxW: Float, boxH: Float) {
    val paint: (Offset) -> Unit = { pos -> paintAt(vm, pos, imgW, imgH, boxW, boxH) }
    Box(
        Modifier.fillMaxSize()
            .pointerInput(imgW, imgH, boxW, boxH) {
                detectTapGestures(onTap = { paint(it) })
            }
            .pointerInput(imgW, imgH, boxW, boxH) {
                detectDragGestures(
                    onDragStart = { paint(it) },
                    onDrag = { change, _ -> paint(change.position) }
                )
            }
    )
}

private fun paintAt(vm: EditorVm, pos: Offset, imgW: Int, imgH: Int, boxW: Float, boxH: Float) {
    if (imgW <= 0 || imgH <= 0 || boxW <= 0f || boxH <= 0f) return
    val scale = minOf(boxW / imgW, boxH / imgH)
    val dw = imgW * scale
    val dh = imgH * scale
    val ox = (boxW - dw) / 2f
    val oy = (boxH - dh) / 2f
    val fx = (pos.x - ox) / dw
    val fy = (pos.y - oy) / dh
    if (fx < 0f || fx > 1f || fy < 0f || fy > 1f) return
    vm.paintMask(fx, fy, imgH.toFloat() / imgW, vm.maskErase)
}
