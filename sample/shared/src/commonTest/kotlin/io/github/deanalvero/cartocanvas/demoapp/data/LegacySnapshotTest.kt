package io.github.deanalvero.cartocanvas.demoapp.data

import io.github.deanalvero.cartocanvas.core.BoxGeometry
import io.github.deanalvero.cartocanvas.core.CameraPosition
import io.github.deanalvero.cartocanvas.core.CylinderGeometry
import io.github.deanalvero.cartocanvas.core.GeoCoordinate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LegacySnapshotTest {

    @Test
    fun decodesAFullSnapshotAndIgnoresSelectionAndTool() {
        val raw = """
            {"camera":{"center":{"latitude":10.5,"longitude":-20.25},"zoom":14.0,"bearing":30.0,"pitch":5.0},
             "shapes":[{"id":"a","type":"CYLINDER","anchor":{"latitude":10.5,"longitude":-20.25},
                        "widthMeters":10.0,"depthMeters":8.0,"heightMeters":30.0,"rotationDegrees":45.0,
                        "colorHex":"#0F9D78","elevationMeters":3.0}],
             "selectedId":"a","tool":"ADD_CUBE"}
        """.trimIndent()

        val snapshot = assertNotNullSnapshot(raw)
        assertEquals(CameraPosition(GeoCoordinate(10.5, -20.25), 14.0, 30.0, 5.0), snapshot.camera)
        val shape = snapshot.shapes.single()
        assertEquals(CylinderGeometry(10.0, 8.0, 30.0), shape.geometry)
        assertEquals(45.0, shape.placement.headingDegrees)
        assertEquals(3.0, shape.placement.elevationMeters)
    }

    @Test
    fun omittedFieldsTakeTheOldModelDefaults() {
        val raw = """{"shapes":[{"id":"a","type":"CUBE","anchor":{"latitude":1.0,"longitude":2.0}}]}"""
        val snapshot = assertNotNullSnapshot(raw)

        assertEquals(CameraPosition(GeoCoordinate(30.3602697, -97.7423043), 16.5), snapshot.camera)
        val shape = snapshot.shapes.single()
        assertEquals(BoxGeometry(24.0, 20.0, 16.0), shape.geometry)
        assertEquals(0.0, shape.placement.headingDegrees)
        assertEquals(parseHexColor("#2563EB"), shape.style.fill)
    }

    @Test
    fun anEmptyObjectIsAnUntouchedDefaultSnapshot() {
        val snapshot = assertNotNullSnapshot("{}")
        assertTrue(snapshot.shapes.isEmpty())
        assertTrue(snapshot.isUntouchedLegacyDefault())
    }

    @Test
    fun unreadableInputYieldsNullLikeTheOldRunCatching() {
        assertNull(LegacySnapshotJson.decode("not json"))
        assertNull(LegacySnapshotJson.decode("""{"shapes":[{"id":"a","type":"SPHERE","anchor":{"latitude":1,"longitude":2}}]}"""))
        assertNull(LegacySnapshotJson.decode("""{"shapes":[{"type":"CUBE"}]}"""))
    }

    @Test
    fun movingTheCameraOrAddingShapesCountsAsTouched() {
        val moved = LegacySnapshot(CameraPosition(GeoCoordinate(1.0, 1.0), 16.5), emptyList())
        assertFalse(moved.isUntouchedLegacyDefault())

        val atOldDefault = LegacySnapshot(CameraPosition(DEFAULT_MAP_CENTER, 16.5), emptyList())
        assertTrue(atOldDefault.isUntouchedLegacyDefault())
        val earlierDefault = LegacySnapshot(CameraPosition(GeoCoordinate(30.3602142, -97.7429507), 16.5), emptyList())
        assertTrue(earlierDefault.isUntouchedLegacyDefault())

        val zoomed = LegacySnapshot(CameraPosition(DEFAULT_MAP_CENTER, 17.0), emptyList())
        assertFalse(zoomed.isUntouchedLegacyDefault())
    }

    private fun assertNotNullSnapshot(raw: String): LegacySnapshot =
        LegacySnapshotJson.decode(raw) ?: error("expected a snapshot for: $raw")
}
