package com.nova.studio

import com.nova.studio.engine.Adjust
import com.nova.studio.engine.BlendMode

/**
 * Non-destructive document model.
 *
 * Stage 1 carries one image layer, but the document is already a layer tree with a
 * parameter op stack (geometry + colour numbers), never baked pixels. Layers, text,
 * shapes and templates are added by extending [layers]; the renderer contract does not change.
 */
data class GeoState(
    val rotation: Float = 0f,
    val flipH: Boolean = false,
    val flipV: Boolean = false,
    /** Crop rectangle normalized inside the rotated bounding box: {left, top, width, height}. */
    val crop: FloatArray = floatArrayOf(0f, 0f, 1f, 1f),
    /** Crop aspect (width / height) or -1 for free. */
    val aspect: Float = -1f,
    /** Perspective quad in normalized source coordinates: TL, TR, BR, BL. Null means none. */
    val quad: FloatArray? = null
)

data class LayerDef(
    val id: Int = 1,
    val name: String = "الصورة",
    val visible: Boolean = true,
    val opacity: Float = 1f,
    val adjust: Adjust = Adjust(),
    /** Where the layer image came from; null means the base photo itself. */
    val srcPath: String? = null,
    /** Centre of the layer, as a fraction of the document width and height. */
    val cx: Float = 0.5f,
    val cy: Float = 0.5f,
    /** Layer width as a fraction of the document width. */
    val scale: Float = 1f,
    val rot: Float = 0f,
    val blend: BlendMode = BlendMode.Normal,
    /** True when this layer has a painted mask saved with the project. */
    val hasMask: Boolean = false,
    /** Text layers carry their text here and have no image of their own. */
    val text: String? = null,
    /** Text size as a fraction of the document width. */
    val fontSize: Float = 0.08f,
    val color: Int = 0xFFFFFFFF.toInt(),
    val bold: Boolean = false,
    val shadow: Boolean = false,
    val pattern: String? = null,
    val outline: Boolean = false,
    val outlineColor: Int = 0xFF000000.toInt(),
    val glow: Boolean = false,
    val glowColor: Int = 0xFFFFD54F.toInt(),
    val gradient: Boolean = false,
    val gradientEnd: Int = 0xFF9C8CFF.toInt(),
    val lineSpacing: Float = 1.25f,
    /** Empty means the system font; otherwise a bundled or imported font id. */
    val fontId: String = "",
    /** Non-null for a shape layer: rect, ellipse, triangle or star. */
    val shape: String? = null,
    /** Non-null for a frame layer: thin, thick, double, rounded or corners. */
    val frame: String? = null,
    /** 0 means no group; otherwise the id of the layer group this layer belongs to. */
    val groupId: Int = 0,
    /** A locked layer keeps its position, size, rotation and opacity. */
    val locked: Boolean = false,
    /** When non-zero, this layer only shows inside the layer with this id below it. */
    val clipTo: Int = 0
)

/** A group of layers with its own visibility and opacity. */
data class LayerGroup(
    val id: Int = 0,
    val name: String = "جموعة",
    val visible: Boolean = true,
    val opacity: Float = 1f
)

data class NovaDocument(
    val width: Int = 0,
    val height: Int = 0,
    val geo: GeoState = GeoState(),
    val layers: List<LayerDef> = emptyList()
)
