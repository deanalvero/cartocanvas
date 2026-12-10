package io.github.deanalvero.cartocanvas.demoapp.data

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import io.github.deanalvero.cartocanvas.Shape3D
import io.github.deanalvero.cartocanvas.ShapeId
import io.github.deanalvero.cartocanvas.ShapeStyle
import io.github.deanalvero.cartocanvas.core.BoxGeometry
import io.github.deanalvero.cartocanvas.core.CylinderGeometry
import io.github.deanalvero.cartocanvas.core.GeoCoordinate
import io.github.deanalvero.cartocanvas.core.Geometry3D
import io.github.deanalvero.cartocanvas.core.Placement
import io.github.deanalvero.cartocanvas.core.PyramidGeometry
import io.github.deanalvero.cartocanvas.core.TableWithChairsGeometry
import io.github.deanalvero.cartocanvas.core.TreeGeometry
import io.github.deanalvero.cartocanvas.core.ResizableGeometry

internal const val DEFAULT_SHAPE_COLOR_HEX = "#2563EB"

internal object ShapeKinds {
    fun geometryFor(type: String, width: Double, depth: Double, height: Double): ResizableGeometry = when (type) {
        "CUBE" -> BoxGeometry(width, depth, height)
        "CYLINDER" -> CylinderGeometry(width, depth, height)
        "PYRAMID" -> PyramidGeometry(width, depth, height)
        "TABLE_WITH_6_CHAIRS" -> TableWithChairsGeometry(width, depth, height, chairCount = 6)
        "TABLE_WITH_8_CHAIRS" -> TableWithChairsGeometry(width, depth, height, chairCount = 8)
        "TABLE_WITH_1_CHAIR" -> TableWithChairsGeometry(width, depth, height, chairCount = 1)
        "TREE" -> TreeGeometry(width, depth, height)
        else -> throw IllegalArgumentException("Unknown shape type: $type")
    }

    fun typeOf(geometry: Geometry3D): String = when (geometry) {
        is BoxGeometry -> "CUBE"
        is CylinderGeometry -> "CYLINDER"
        is PyramidGeometry -> "PYRAMID"
        is TableWithChairsGeometry -> when (geometry.chairCount) {
            1 -> "TABLE_WITH_1_CHAIR"
            6 -> "TABLE_WITH_6_CHAIRS"
            8 -> "TABLE_WITH_8_CHAIRS"
            else -> error("Unsupported chair count: ${geometry.chairCount}")
        }
        is TreeGeometry -> "TREE"
        else -> throw IllegalArgumentException(
            "This demo cannot store ${geometry::class.simpleName}"
        )
    }

    fun labelOf(geometry: Geometry3D): String = when (geometry) {
        is BoxGeometry -> "cube"
        is CylinderGeometry -> "cylinder"
        is PyramidGeometry -> "pyramid"
        is TableWithChairsGeometry -> when (geometry.chairCount) {
            1 -> "table with one chair"
            6 -> "table with six chairs"
            8 -> "table with eight chairs"
            else -> "table with chairs"
        }
        is TreeGeometry -> "tree"
        else -> "shape"
    }
}

internal fun parseHexColor(hex: String): Color {
    val value = hex.removePrefix("#").toLongOrNull(16) ?: 0x2563EBL
    return Color(0xFF000000L or (value and 0xFFFFFFL))
}

internal fun Color.toHex(): String =
    "#" + (toArgb() and 0xFFFFFF).toString(16).padStart(6, '0').uppercase()

internal fun shapeOf(
    id: String,
    type: String,
    anchor: GeoCoordinate,
    widthMeters: Double = 24.0,
    depthMeters: Double = 20.0,
    heightMeters: Double = 16.0,
    rotationDegrees: Double = 0.0,
    colorHex: String = DEFAULT_SHAPE_COLOR_HEX,
    elevationMeters: Double = 0.0,
): Shape3D = Shape3D(
    id = ShapeId(id),
    geometry = ShapeKinds.geometryFor(type, widthMeters, depthMeters, heightMeters),
    placement = Placement(anchor, elevationMeters, rotationDegrees),
    style = ShapeStyle(fill = parseHexColor(colorHex)),
)

internal fun Shape3D.toEntity(mapId: String, layerId: String): MapShapeEntity {
    val type = ShapeKinds.typeOf(geometry)
    val size = (geometry as ResizableGeometry).size
    return MapShapeEntity(
        id = id.value,
        mapId = mapId,
        layerId = layerId,
        type = type,
        latitude = placement.anchor.latitude,
        longitude = placement.anchor.longitude,
        widthMeters = size.width,
        depthMeters = size.depth,
        heightMeters = size.height,
        elevationMeters = placement.elevationMeters,
        rotationDegrees = placement.headingDegrees,
        colorHex = style.fill.toHex(),
    )
}

internal fun MapShapeEntity.toShape(): Shape3D = shapeOf(
    id = id,
    type = type,
    anchor = GeoCoordinate(latitude, longitude),
    widthMeters = widthMeters,
    depthMeters = depthMeters,
    heightMeters = heightMeters,
    rotationDegrees = rotationDegrees,
    colorHex = colorHex,
    elevationMeters = elevationMeters,
)
