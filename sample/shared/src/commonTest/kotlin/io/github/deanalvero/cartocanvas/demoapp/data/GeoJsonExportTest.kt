package io.github.deanalvero.cartocanvas.demoapp.data

import androidx.compose.ui.graphics.Color
import io.github.deanalvero.cartocanvas.Shape3D
import io.github.deanalvero.cartocanvas.ShapeId
import io.github.deanalvero.cartocanvas.ShapeStyle
import io.github.deanalvero.cartocanvas.core.BoxGeometry
import io.github.deanalvero.cartocanvas.core.CylinderGeometry
import io.github.deanalvero.cartocanvas.core.GeoCoordinate
import io.github.deanalvero.cartocanvas.core.Placement
import io.github.deanalvero.cartocanvas.core.PyramidGeometry
import io.github.deanalvero.cartocanvas.core.TableWithChairsGeometry
import io.github.deanalvero.cartocanvas.core.TreeGeometry
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals

class GeoJsonExportTest {
    private val shapes = listOf(
        Shape3D(
            ShapeId("cube-1"),
            BoxGeometry(15.0, 12.0, 8.0),
            Placement(GeoCoordinate(30.3601, -97.7412), elevationMeters = 0.5, headingDegrees = 18.0),
            ShapeStyle(Color(0xFF2563EB))
        ),
        Shape3D(
            ShapeId("cylinder-1"),
            CylinderGeometry(2.0, 2.0, 4.0),
            Placement(GeoCoordinate(30.3602, -97.7413)),
            ShapeStyle(Color(0xFF0F9D78))
        ),
        Shape3D(
            ShapeId("pyramid-1"),
            PyramidGeometry(3.0, 3.0, 5.0),
            Placement(GeoCoordinate(30.3603, -97.7414), headingDegrees = 45.0),
            ShapeStyle(Color(0xFFEA8A22))
        ),
        Shape3D(
            ShapeId("table-6"),
            TableWithChairsGeometry(chairCount = 6),
            Placement(GeoCoordinate(30.3604, -97.7415)),
            ShapeStyle(Color(0xFFB77945))
        ),
        Shape3D(
            ShapeId("table-8"),
            TableWithChairsGeometry(width = 2.4, depth = 2.0, height = 0.9, chairCount = 8),
            Placement(GeoCoordinate(30.36045, -97.74155)),
            ShapeStyle(Color(0xFFB77945))
        ),
        Shape3D(
            ShapeId("table-1"),
            TableWithChairsGeometry(width = 1.2, depth = 1.3, height = 0.9, chairCount = 1),
            Placement(GeoCoordinate(30.3605, -97.7416)),
            ShapeStyle(Color(0xFFB77945))
        ),
        Shape3D(
            ShapeId("tree-1"),
            TreeGeometry(),
            Placement(GeoCoordinate(30.3606, -97.7417), elevationMeters = 0.2),
            ShapeStyle(Color(0xFF2F855A))
        )
    )

    @Test
    fun exportMatchesTheDefaultFeatureCollectionStructureAndRoundTrips() {
        val encoded = GeoJsonShapeCodec.encodePointShapes(
            shapes = shapes,
            collectionName = "Current test map"
        )
        val root = Json.parseToJsonElement(encoded).jsonObject

        assertEquals("FeatureCollection", root["type"]?.jsonPrimitive?.content)
        assertEquals("Current test map", root["name"]?.jsonPrimitive?.content)

        val features = root["features"]!!.jsonArray
        assertEquals(shapes.size, features.size)
        assertEquals("cube-1", features.first().jsonObject["id"]?.jsonPrimitive?.content)

        val firstGeometry = features.first().jsonObject["geometry"]!!.jsonObject
        assertEquals("Point", firstGeometry["type"]?.jsonPrimitive?.content)
        val coordinates = firstGeometry["coordinates"]!!.jsonArray
        assertEquals(-97.7412, coordinates[0].jsonPrimitive.double)
        assertEquals(30.3601, coordinates[1].jsonPrimitive.double)

        val firstProperties = features.first().jsonObject["properties"]!!.jsonObject
        assertEquals("CUBE", firstProperties["shapeType"]?.jsonPrimitive?.content)
        assertEquals(0.5, firstProperties["elevationMeters"]?.jsonPrimitive?.double)

        assertEquals(shapes, GeoJsonShapeCodec.decodePointShapes(encoded))
    }

    @Test
    fun emptyMapExportsAnEmptyFeatureCollection() {
        val encoded = GeoJsonShapeCodec.encodePointShapes(emptyList(), "Empty map")
        val root = Json.parseToJsonElement(encoded).jsonObject

        assertEquals("FeatureCollection", root["type"]?.jsonPrimitive?.content)
        assertEquals(0, root["features"]!!.jsonArray.size)
    }
}
