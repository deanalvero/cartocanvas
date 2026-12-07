package io.github.deanalvero.cartocanvas

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import io.github.deanalvero.cartocanvas.core.CameraPosition
import io.github.deanalvero.cartocanvas.core.GeoCoordinate
import io.github.deanalvero.cartocanvas.core.ScreenPoint
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class CameraStateTest {
    private val austin = GeoCoordinate(30.3602697, -97.7423043)

    private fun laidOut(zoom: Double = 16.5, bearing: Double = 0.0) =
        CameraState(CameraPosition(austin, zoom, bearing)).also { it.viewportSize = IntSize(800, 600) }

    @Test
    fun projectionIsUnavailableUntilTheFirstLayout() {
        val camera = CameraState(CameraPosition(austin, 16.5))
        assertNull(camera.projection)
        camera.viewportSize = IntSize(800, 600)
        assertNotNull(camera.projection)
    }

    @Test
    fun panMovesTheMapWithTheFinger() {
        val camera = laidOut()
        val under = camera.projection!!.toGeo(ScreenPoint(300.0, 300.0))
        camera.panBy(Offset(100f, 0f))
        val after = camera.projection!!.toScreen(under)
        assertEquals(400.0, after.x, 1e-6)
        assertEquals(300.0, after.y, 1e-6)
    }

    @Test
    fun panFollowsTheFingerWhenTheMapIsRotated() {
        val camera = laidOut(bearing = 70.0)
        val under = camera.projection!!.toGeo(ScreenPoint(250.0, 420.0))
        camera.panBy(Offset(-37f, 55f))
        val after = camera.projection!!.toScreen(under)
        assertEquals(250.0 - 37.0, after.x, 1e-6)
        assertEquals(420.0 + 55.0, after.y, 1e-6)
    }

    @Test
    fun zoomKeepsThePointUnderTheFocalFingerFixed() {
        for (bearing in listOf(0.0, 33.0, 200.0)) {
            val camera = laidOut(bearing = bearing)
            val focal = Offset(200f, 150f)
            val under = camera.projection!!.toGeo(ScreenPoint(200.0, 150.0))
            camera.zoomBy(2.0, focal)
            assertEquals(17.5, camera.position.zoom, 1e-9)
            val after = camera.projection!!.toScreen(under)
            assertEquals(200.0, after.x, 1e-5, "x @ bearing $bearing")
            assertEquals(150.0, after.y, 1e-5, "y @ bearing $bearing")
        }
    }

    @Test
    fun zoomIsClampedToTheConfiguredRange() {
        val camera = laidOut(zoom = 18.5)
        camera.zoomBy(1000.0)
        assertEquals(19.0, camera.position.zoom, 1e-9)
        camera.zoomBy(1e-9)
        assertEquals(CameraState.DefaultZoomRange.start, camera.position.zoom, 1e-9)
    }

    @Test
    fun invalidZoomFactorsAreIgnored() {
        val camera = laidOut()
        val before = camera.position
        camera.zoomBy(0.0); camera.zoomBy(-2.0); camera.zoomBy(Double.NaN)
        assertEquals(before, camera.position)
    }

    @Test
    fun rotationWrapsIntoZeroTo360() {
        val camera = laidOut()
        camera.rotateBy(-30.0)
        assertEquals(330.0, camera.position.bearing, 1e-9)
        camera.rotateBy(50.0)
        assertEquals(20.0, camera.position.bearing, 1e-9)
    }

    @Test
    fun moveToClampsZoom() {
        val camera = laidOut()
        camera.moveTo(CameraPosition(austin, 99.0))
        assertEquals(19.0, camera.position.zoom, 1e-9)
    }
}
