package io.github.deanalvero.cartocanvas.demoapp.data

import io.github.deanalvero.cartocanvas.core.GeoCoordinate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class GeoJsonImportTest {
    @Test
    fun decodeMapUsesCollectionNameFeatureBoundsAndAllShapeFeatures() {
        val source = """
            {
              "type": "FeatureCollection",
              "name": "Imported park",
              "features": [
                {"type":"Feature","id":"a","geometry":{"type":"Point","coordinates":[-80.0,40.0]},"properties":{"shapeType":"CUBE"}},
                {"type":"Feature","id":"b","geometry":{"type":"Point","coordinates":[-78.0,42.0]},"properties":{"shapeType":"TABLE_WITH_8_CHAIRS"}}
              ]
            }
        """.trimIndent()

        val imported = GeoJsonShapeCodec.decodeMap(source, "park.geojson")
        assertEquals("Imported park", imported.name)
        assertEquals(GeoCoordinate(41.0, -79.0), imported.center)
        assertEquals(listOf("a", "b"), imported.shapes.map { it.id.value })
        assertEquals(2, imported.shapes.size)
    }

    @Test
    fun decodeMapFallsBackToFileNameWhenCollectionNameIsMissing() {
        val source = """
            {"type":"FeatureCollection","features":[
              {"type":"Feature","id":"a","geometry":{"type":"Point","coordinates":[-80.0,40.0]},"properties":{"shapeType":"CUBE"}}
            ]}
        """.trimIndent()

        assertEquals("New Park", GeoJsonShapeCodec.decodeMap(source, "new_park.geojson").name)
    }

    @Test
    fun decodeMapRejectsCollectionsWithoutCartoCanvasShapes() {
        val emptyCollection = """{"type":"FeatureCollection","features":[]}"""
        assertFailsWith<IllegalArgumentException> {
            GeoJsonShapeCodec.decodeMap(emptyCollection, "empty.geojson")
        }
    }
}
