package com.nova.studio

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput

/**
 * Freehand drawing over the preview. The drawing layer fills the document, so a touch
 * maps straight to document fractions with the same fit the preview uses.
 */
@Composable
fun DrawOverlay(vm: EditorVm, imgW: Int, imgH: Int, boxW: Float, boxH: Float) {
    val toDoc: (Offset) -> Offset? = { pos ->
        if (imgW <= 0 || imgH <= 0 || boxW <= 0f || boxH <= 0f) {
            null
        } else {
            val scale = minOf(boxW / imgW, boxH / imgH)
            val dw = imgW * scale
            val dh = imgH * scale
            val ox = (boxW - dw) / 2f
            val oy = (boxH - dh) / 2f
            val fx = (pos.x - ox) / dw
            val fy = (pos.y - oy) / dh
            if (fx < 0f || fy < 0f || fx > 1f || fy > 1f) null else Offset(fx, fy)
        }
    }
    Box(
        Modifier.fillMaxSize()
            .pointerInput(imgW, imgH, boxW, boxH) {
                detectTapGestures(onTap = { pos ->
                    val d = toDoc(pos)
                    when {
                        d == null -> Unit
                        vm.eyedropper -> vm.pickColor(d.x, d.y)
                        vm.pickingCloneSource -> vm.setCloneSource(d.x, d.y)
                    }
                })
            }
            .pointerInput(imgW, imgH, boxW, boxH) {
            var last: Offset? = null
            detectDragGestures(
                onDragStart = { start ->
                    val d = toDoc(start)
                    if (d != null) {
                        if (vm.pickingCloneSource) {
                            vm.setCloneSource(d.x, d.y)
                        } else {
                            last = d
                        }
                    }
                },
                onDrag = { change, _ ->
                    val now = toDoc(change.position)
                    val prev = last
                    if (now != null) {
                        if (prev != null) vm.paintStroke(prev.x, prev.y, now.x, now.y)
                        else vm.paintStroke(now.x, now.y, now.x, now.y)
                        last = now
                    }
                },
                onDragEnd = { last = null; vm.endStroke() },
                onDragCancel = { last = null; vm.endStroke() }
            )
        }
    )
}
