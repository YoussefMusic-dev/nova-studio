package com.nova.studio

import androidx.compose.ui.geometry.Rect
import kotlin.math.abs

enum class Handle { None, Move, TL, TR, BL, BR }

/** Rectangle of the drawn image inside the preview box (ContentScale.Fit). */
fun fitRect(boxW: Float, boxH: Float, imageAspect: Float): Rect {
    if (boxW <= 0f || boxH <= 0f || imageAspect <= 0f) return Rect(0f, 0f, 0f, 0f)
    val boxAspect = boxW / boxH
    return if (imageAspect >= boxAspect) {
        val h = boxW / imageAspect
        Rect(0f, (boxH - h) / 2f, boxW, (boxH + h) / 2f)
    } else {
        val w = boxH * imageAspect
        Rect((boxW - w) / 2f, 0f, (boxW + w) / 2f, boxH)
    }
}

fun pickHandle(x: Float, y: Float, crop: FloatArray, tol: Float): Handle {
    val l = crop[0]
    val t = crop[1]
    val r = l + crop[2]
    val b = t + crop[3]
    val nearL = abs(x - l) < tol
    val nearR = abs(x - r) < tol
    val nearT = abs(y - t) < tol
    val nearB = abs(y - b) < tol
    return when {
        nearL && nearT -> Handle.TL
        nearR && nearT -> Handle.TR
        nearL && nearB -> Handle.BL
        nearR && nearB -> Handle.BR
        x > l && x < r && y > t && y < b -> Handle.Move
        else -> Handle.None
    }
}

fun moveCrop(crop: FloatArray, dx: Float, dy: Float): FloatArray {
    val l = (crop[0] + dx).coerceIn(0f, 1f - crop[2])
    val t = (crop[1] + dy).coerceIn(0f, 1f - crop[3])
    return floatArrayOf(l, t, crop[2], crop[3])
}

/**
 * Resize the crop box from a corner. The opposite corner stays put.
 * When an aspect preset is active the box keeps that pixel aspect.
 */
fun resizeCrop(
    crop: FloatArray,
    handle: Handle,
    x: Float,
    y: Float,
    imageAspect: Float,
    aspect: Float
): FloatArray {
    val minSide = 0.08f
    val l0 = crop[0]
    val t0 = crop[1]
    val r0 = l0 + crop[2]
    val b0 = t0 + crop[3]
    val anchorX = if (handle == Handle.TL || handle == Handle.BL) r0 else l0
    val anchorY = if (handle == Handle.TL || handle == Handle.TR) b0 else t0
    val dirX = if (x >= anchorX) 1f else -1f
    val dirY = if (y >= anchorY) 1f else -1f
    val maxW = if (dirX > 0f) 1f - anchorX else anchorX
    val maxH = if (dirY > 0f) 1f - anchorY else anchorY
    var w = abs(x - anchorX).coerceIn(minSide, maxW.coerceAtLeast(minSide))
    var h = abs(y - anchorY).coerceIn(minSide, maxH.coerceAtLeast(minSide))
    if (aspect > 0f && imageAspect > 0f) {
        h = w * imageAspect / aspect
        if (h > maxH) {
            h = maxH
            w = h * aspect / imageAspect
        }
        if (w > maxW) {
            w = maxW
            h = w * imageAspect / aspect
        }
        w = w.coerceAtLeast(minSide)
        h = h.coerceAtLeast(minSide)
    }
    val left = if (dirX > 0f) anchorX else anchorX - w
    val top = if (dirY > 0f) anchorY else anchorY - h
    return floatArrayOf(left, top, w, h)
}
