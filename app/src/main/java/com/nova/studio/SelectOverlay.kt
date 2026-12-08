package com.nova.studio

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.launch

/**
 * Selection gestures: a tap for the magic wand, a drag for a rectangle, and a
 * free-hand drag for the lasso. Points are converted to document fractions
 * through the same fit the preview uses.
 */
@Composable
fun SelectOverlay(vm: EditorVm, imgW: Int, imgH: Int, boxW: Float, boxH: Float) {
    val scope = rememberCoroutineScope()
    val mode = vm.selMode
    val toDoc: (Offset) -> Offset? = { pos ->
        if (imgW <= 0 || imgH <= 0 || boxW <= 0f || boxH <= 0f) {
            null
        } else {
            val scale = minOf(boxW / imgW, boxH / imgH)
            val dw = imgW * scale
            val dh = imgH * scale
            val fx = (pos.x - (boxW - dw) / 2f) / dw
            val fy = (pos.y - (boxH - dh) / 2f) / dh
            if (fx < 0f || fy < 0f || fx > 1f || fy > 1f) null else Offset(fx, fy)
        }
    }
    Box(
        Modifier.fillMaxSize()
            .pointerInput(mode, imgW, imgH, boxW, boxH) {
                if (mode == SelMode.Wand) {
                    detectTapGestures(onTap = { pos ->
                        val d = toDoc(pos)
                        if (d != null) scope.launch { vm.magicWand(d.x, d.y) }
                    })
                }
            }
            .pointerInput(mode, imgW, imgH, boxW, boxH) {
                if (mode != SelMode.Wand) {
                    var start: Offset? = null
                    var last: Offset? = null
                    val pts = ArrayList<Float>()
                    detectDragGestures(
                        onDragStart = { p ->
                            start = toDoc(p)
                            last = start
                            pts.clear()
                            start?.let { pts.add(it.x); pts.add(it.y) }
                        },
                        onDrag = { change, _ ->
                            val d = toDoc(change.position)
                            if (d != null) {
                                last = d
                                if (mode == SelMode.Lasso) {
                                    pts.add(d.x)
                                    pts.add(d.y)
                                }
                            }
                        },
                        onDragEnd = {
                            val s = start
                            val e = last
                            if (s != null && e != null) {
                                if (mode == SelMode.Rect) {
                                    vm.selectRect(s.x, s.y, e.x, e.y)
                                } else if (pts.size >= 6) {
                                    vm.selectLasso(pts.toFloatArray())
                                }
                            }
                            start = null
                            last = null
                            pts.clear()
                        },
                        onDragCancel = { start = null; last = null; pts.clear() }
                    )
                }
            }
    )
}
