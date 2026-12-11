package io.github.deanalvero.cartocanvas

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import io.github.deanalvero.cartocanvas.core.BoxGeometry
import io.github.deanalvero.cartocanvas.core.CameraPosition
import io.github.deanalvero.cartocanvas.core.ExtrudedFootprintGeometry
import io.github.deanalvero.cartocanvas.core.GeoCoordinate
import io.github.deanalvero.cartocanvas.core.Placement
import io.github.deanalvero.cartocanvas.core.TileCoordinate
import io.github.deanalvero.cartocanvas.core.Vec2
import io.github.deanalvero.cartocanvas.core.WebMercatorProjection
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame

class ShapesTest {
    private val austin = GeoCoordinate(30.3602697, -97.7423043)
    private fun projection(zoom: Double = 16.5) = WebMercatorProjection(CameraPosition(austin, zoom), 800.0, 600.0)
    private fun box(id: String, at: GeoCoordinate = austin, size: Double = 20.0, height: Double = 12.0) =
        Shape3D(ShapeId(id), BoxGeometry(size, size, height), Placement(at))

    @Test
    fun movedToOnlyChangesTheAnchor() {
        val shape = box("a").copy(placement = Placement(austin, elevationMeters = 3.0, headingDegrees = 40.0))
        val moved = shape.movedTo(GeoCoordinate(1.0, 2.0))
        assertEquals(GeoCoordinate(1.0, 2.0), moved.placement.anchor)
        assertEquals(3.0, moved.placement.elevationMeters)
        assertEquals(40.0, moved.placement.headingDegrees)
    }

    @Test
    fun rotationWrapsLikeTheOldNormalizeDegrees() {
        assertEquals(345.0, box("a").rotatedBy(-15.0).placement.headingDegrees, 1e-9)
        assertEquals(10.0, box("a").rotatedBy(370.0).placement.headingDegrees, 1e-9)
        assertEquals(0.0, box("a").rotatedBy(15.0).rotatedBy(-15.0).placement.headingDegrees, 1e-9)
    }

    @Test
    fun resizeIsClampedToOneToFiveHundredMetersLikeTheOldEditor() {
        val big = box("a").resizedBy(dWidth = 1000.0, dHeight = 1000.0).geometry as BoxGeometry
        assertEquals(500.0, big.width); assertEquals(500.0, big.height); assertEquals(20.0, big.depth)
        val small = box("a").resizedBy(dDepth = -1000.0).geometry as BoxGeometry
        assertEquals(1.0, small.depth)
    }

    @Test
    fun resizingAGeometryThatIsNotResizableIsANoOp() {
        val building = Shape3D(
            ShapeId("b"),
            ExtrudedFootprintGeometry(listOf(Vec2(0.0, 0.0), Vec2(10.0, 0.0), Vec2(10.0, 10.0)), 9.0),
            Placement(austin),
        )
        assertSame(building, building.resizedBy(dWidth = 5.0))
    }

    @Test
    fun pickFindsTheShapeUnderTheFingerAndNothingElse() {
        val proj = projection()
        val shapes = listOf(box("a"))
        val roof = proj.toScreen(austin, 12.0)
        assertEquals("a", shapes.pick(Offset(roof.x.toFloat(), roof.y.toFloat()), proj)?.id?.value)
        assertNull(shapes.pick(Offset(5f, 5f), proj))
    }

    @Test
    fun theNearerShapeWinsWhereTwoOverlap() {
        val proj = projection()
        val north = box("north", at = GeoCoordinate(austin.latitude + 0.00004, austin.longitude), height = 40.0)
        val south = box("south", at = GeoCoordinate(austin.latitude - 0.00004, austin.longitude), height = 40.0)
        val probe = proj.toScreen(austin, 20.0)
        val point = Offset(probe.x.toFloat(), probe.y.toFloat())
        val hit = assertNotNull(listOf(north, south).pick(point, proj))
        assertEquals(hit.id, listOf(south, north).pick(point, proj)?.id)
        assertEquals("south", hit.id.value)
    }

    @Test
    fun tinyShapesStayPickableAtLowZoomBecauseOfTheMinimumFootprint() {
        val proj = WebMercatorProjection(CameraPosition(austin, 8.0), 800.0, 600.0)
        val shapes = listOf(box("tiny"))
        val centre = proj.toScreen(austin, 0.0)
        assertEquals("tiny", shapes.pick(Offset(centre.x.toFloat(), centre.y.toFloat() - 1f), proj)?.id?.value)
        assertNull(shapes.pick(Offset(centre.x.toFloat(), centre.y.toFloat() - 1f), proj, minFootprintPx = 0f))
    }

    @Test
    fun osmSourceRequiresAnIdentifyingUserAgent() {
        assertFailsWith<IllegalArgumentException> { OsmTileSource(userAgent = " ") }
        val osm = OsmTileSource("Demo/1.0")
        assertEquals("Demo/1.0", osm.requestHeaders["User-Agent"])
        assertEquals("https://tile.openstreetmap.org/16/12345/26789.png", osm.urlFor(TileCoordinate(16, 12345, 26789)))
        assertEquals(1, osm.attribution.entries.size)
        assertEquals("© OpenStreetMap contributors", osm.attribution.entries.single().label)
        assertEquals(
            "https://www.openstreetmap.org/copyright",
            osm.attribution.entries.single().url
        )
    }

    @Test
    fun theTileUrlTemplateIsConfigurable() {
        val own = OsmTileSource("Demo/1.0", urlTemplate = "https://tiles.example.com/{z}/{x}/{y}.png")
        assertEquals("https://tiles.example.com/3/1/2.png", own.urlFor(TileCoordinate(3, 1, 2)))
    }

    @Test
    fun attributionSupportsMultipleLinkedAndUnlinkedEntries() {
        val attribution = Attribution(
            entries = listOf(
                AttributionEntry("© Map provider", "https://example.com/provider"),
                AttributionEntry("© OpenStreetMap contributors", "https://www.openstreetmap.org/copyright"),
                AttributionEntry("Additional data source")
            )
        )

        assertEquals(3, attribution.entries.size)
        assertEquals("© Map provider", attribution.entries[0].label)
        assertEquals("https://example.com/provider", attribution.entries[0].url)
        assertEquals("Additional data source", attribution.entries[2].label)
        assertEquals(null, attribution.entries[2].url)
    }

    @Test
    fun attributionRequiresAtLeastOneEntryAndNonBlankLabels() {
        assertFailsWith<IllegalArgumentException> { Attribution(emptyList()) }
        assertFailsWith<IllegalArgumentException> { Attribution(listOf(AttributionEntry(" "))) }
    }

    @Test
    fun styleIsARealColorNotAHexString() {
        assertEquals(Color(0xFF2563EB), ShapeStyle().fill)
    }
}
