package io.github.deanalvero.cartocanvas.demoapp.data

import io.github.deanalvero.cartocanvas.core.BoxGeometry
import io.github.deanalvero.cartocanvas.core.PyramidGeometry
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DefaultMapSeedTest {
    @Test
    fun defaultMapIdentityAndCenterAreStable() {
        assertEquals("shoal-creek-default", DEFAULT_MAP_ID)
        assertEquals(
            "7800 Shoal Creek Blvd, Austin, TX 78758, United States",
            DEFAULT_MAP_NAME
        )
        assertEquals(30.3602697, DEFAULT_MAP_CENTER.latitude, 0.0000001)
        assertEquals(-97.7423043, DEFAULT_MAP_CENTER.longitude, 0.0000001)
    }

    @Test
    fun geoJsonFeatureCollectionContainsTwoCubesAndOnePyramid() {
        val source = """
            {
              "type": "FeatureCollection",
              "features": [
                {"type":"Feature","id":"cube-a","geometry":{"type":"Point","coordinates":[-97.7423043,30.3602697]},"properties":{"shapeType":"CUBE"}},
                {"type":"Feature","id":"cube-b","geometry":{"type":"Point","coordinates":[-97.74210,30.3602697]},"properties":{"shapeType":"CUBE"}},
                {"type":"Feature","id":"pyramid-a","geometry":{"type":"Point","coordinates":[-97.7423043,30.36043]},"properties":{"shapeType":"PYRAMID"}}
              ]
            }
        """.trimIndent()

        val shapes = GeoJsonShapeCodec.decodePointShapes(source)

        assertEquals(3, shapes.size)
        assertEquals(2, shapes.count { it.geometry is BoxGeometry })
        assertEquals(1, shapes.count { it.geometry is PyramidGeometry })
        assertEquals(-97.7423043, shapes.first().placement.anchor.longitude, 0.0000001)
        assertEquals(30.3602697, shapes.first().placement.anchor.latitude, 0.0000001)
    }

    @Test
    fun geoJsonUsesLongitudeLatitudeCoordinateOrder() {
        val source = """
            {
              "type": "FeatureCollection",
              "features": [
                {"type":"Feature","id":"cube","geometry":{"type":"Point","coordinates":[-97.7,30.3]},"properties":{"shapeType":"CUBE"}}
              ]
            }
        """.trimIndent()

        val shape = GeoJsonShapeCodec.decodePointShapes(source).single()

        assertEquals(30.3, shape.placement.anchor.latitude, 0.0000001)
        assertEquals(-97.7, shape.placement.anchor.longitude, 0.0000001)
    }

    @Test
    fun malformedCoordinatesAreRejected() {
        val source = """
            {
              "type": "FeatureCollection",
              "features": [
                {"type":"Feature","id":"bad","geometry":{"type":"Point","coordinates":[220,30.3]},"properties":{"shapeType":"CUBE"}}
              ]
            }
        """.trimIndent()

        val error = runCatching {
            GeoJsonShapeCodec.decodePointShapes(source)
        }.exceptionOrNull()

        assertTrue(error != null)
    }
}
