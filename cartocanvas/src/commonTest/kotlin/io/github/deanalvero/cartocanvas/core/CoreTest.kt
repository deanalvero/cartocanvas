package io.github.deanalvero.cartocanvas.core

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.round
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private val austin = GeoCoordinate(30.3602697, -97.7423043)

private fun projection(
    zoom: Double = 16.5,
    bearing: Double = 0.0,
    center: GeoCoordinate = austin,
    lift: Double = DEFAULT_OBLIQUE_LIFT,
    pitch: Double = CameraPosition.TOP_DOWN_PITCH,
) = WebMercatorProjection(CameraPosition(center, zoom, bearing, pitch), 800.0, 600.0, lift)

class ProjectionTest {

    @Test
    fun cameraCenterProjectsToViewportCenter() {
        val p = projection(bearing = 33.0).toScreen(austin)
        assertEquals(400.0, p.x, 1e-6)
        assertEquals(300.0, p.y, 1e-6)
    }

    @Test
    fun toGeoInvertsToScreenAcrossZoomsAndBearings() {
        for (zoom in listOf(2.0, 10.3, 16.5, 19.0)) for (bearing in listOf(0.0, 37.0, 90.0, 213.0)) {
            val proj = projection(zoom, bearing)
            val target = proj.toGeo(ScreenPoint(123.0, 456.0))
            val back = proj.toScreen(target)
            assertEquals(123.0, back.x, 1e-4, "x @ zoom=$zoom bearing=$bearing")
            assertEquals(456.0, back.y, 1e-4, "y @ zoom=$zoom bearing=$bearing")
        }
    }

    @Test
    fun bearingNinetyPutsEastAtTheTop() {
        val east = GeoCoordinate(austin.latitude, austin.longitude + 0.001)
        assertTrue(projection(bearing = 90.0).toScreen(east).y < 300.0, "east should be above centre when bearing=90")
        assertTrue(projection(bearing = 0.0).toScreen(east).x > 400.0, "east should be right of centre when bearing=0")
    }

    @Test
    fun topDownViewDoesNotProjectHeightIntoTheScreenPlane() {
        val proj = projection()
        val ground = proj.toScreen(austin, 0.0)
        val roof = proj.toScreen(austin, 20.0)
        assertEquals(ground.x, roof.x, 1e-9)
        assertEquals(ground.y, roof.y, 1e-9)
    }

    @Test
    fun isometricViewProjectsGroundAndHeightAlongTheCameraAxes() {
        val proj = projection(bearing = 45.0, pitch = CameraPosition.ISOMETRIC_PITCH)
        val ground = proj.toScreen(austin, 0.0)
        val roof = proj.toScreen(austin, 20.0)
        val expectedLift = 20.0 * proj.pixelsPerMeter(austin) * kotlin.math.sin(CameraPosition.ISOMETRIC_PITCH * PI / 180.0)
        assertEquals(expectedLift, ground.y - roof.y, 1e-6)
        assertEquals(ground.x, roof.x, 1e-9)

        val north = offsetBy(austin, 0.0, 100.0)
        val northPoint = proj.toScreen(north)
        val expectedGroundY = -100.0 * proj.pixelsPerMeter(austin) * kotlin.math.cos(CameraPosition.ISOMETRIC_PITCH * PI / 180.0) / kotlin.math.sqrt(2.0)
        assertEquals(expectedGroundY, northPoint.y - ground.y, 0.05)
    }

    @Test
    fun pitchedProjectionInvertsScreenCoordinatesForGroundPicking() {
        for (pitch in listOf(15.0, 35.0, CameraPosition.ISOMETRIC_PITCH, 70.0)) {
            for (bearing in listOf(0.0, 37.0, 90.0, 213.0)) {
                val proj = projection(bearing = bearing, pitch = pitch)
                val screen = ScreenPoint(123.0, 456.0)
                val recovered = proj.toScreen(proj.toGeo(screen))
                assertEquals(screen.x, recovered.x, 1e-4, "x @ pitch=$pitch bearing=$bearing")
                assertEquals(screen.y, recovered.y, 1e-4, "y @ pitch=$pitch bearing=$bearing")
            }
        }
    }

    @Test
    fun hundredMetresEastMatchesPixelsPerMeter() {
        val proj = projection(zoom = 16.0, center = GeoCoordinate(0.0, 0.0))
        val east = offsetBy(GeoCoordinate(0.0, 0.0), 100.0, 0.0)
        val dx = proj.toScreen(east).x - proj.toScreen(GeoCoordinate(0.0, 0.0)).x
        assertEquals(100.0 * proj.pixelsPerMeter(GeoCoordinate(0.0, 0.0)), dx, 1e-3)
        assertEquals(256.0 * 65536.0 / 40_075_016.68557849, proj.pixelsPerMeter(GeoCoordinate(0.0, 0.0)), 1e-9)
    }

    @Test
    fun antimeridianTakesTheShortWay() {
        val proj = projection(zoom = 10.0, center = GeoCoordinate(10.0, 179.9995))
        val across = proj.toScreen(GeoCoordinate(10.0, -179.9995))
        assertTrue(abs(across.x - 400.0) < 5.0, "expected ~1px of separation, got ${across.x - 400.0}")
    }
}

class GeometryTest {

    @Test
    fun boxHasOutwardNormals() {
        val mesh = BoxGeometry(10.0, 6.0, 4.0).createMesh()
        assertEquals(6, mesh.faces.size)
        val normals = mesh.faces.map { mesh.faceNormal(it) }
        assertEquals(Vec3(0.0, 0.0, 1.0), normals[0].rounded())
        assertEquals(Vec3(0.0, 0.0, -1.0), normals[1].rounded())
        assertEquals(Vec3(0.0, -1.0, 0.0), normals[2].rounded())
        assertEquals(Vec3(1.0, 0.0, 0.0), normals[3].rounded())
        assertEquals(Vec3(0.0, 1.0, 0.0), normals[4].rounded())
        assertEquals(Vec3(-1.0, 0.0, 0.0), normals[5].rounded())
    }

    @Test
    fun cylinderSidesAreHorizontalAndCapsAreVertical() {
        val mesh = CylinderGeometry(10.0, 10.0, 8.0, segments = 16).createMesh()
        assertEquals(16 + 2, mesh.faces.size)
        mesh.faces.take(16).forEach { assertEquals(0.0, mesh.faceNormal(it).z, 1e-9) }
        assertEquals(1.0, mesh.faceNormal(mesh.faces[16]).z, 1e-9)
        assertEquals(-1.0, mesh.faceNormal(mesh.faces[17]).z, 1e-9)
    }

    @Test
    fun pyramidSlopesUpAndBaseFacesDown() {
        val mesh = PyramidGeometry(10.0, 10.0, 8.0).createMesh()
        mesh.faces.take(4).forEach { assertTrue(mesh.faceNormal(it).z > 0.0) }
        assertEquals(-1.0, mesh.faceNormal(mesh.faces[4]).z, 1e-9)
    }

    @Test
    fun customFootprintGivesOutwardNormalsForEitherWinding() {
        val lShape = listOf(Vec2(0.0, 0.0), Vec2(10.0, 0.0), Vec2(10.0, 4.0), Vec2(4.0, 4.0), Vec2(4.0, 10.0), Vec2(0.0, 10.0))
        for (ring in listOf(lShape, lShape.reversed())) {
            val mesh = ExtrudedFootprintGeometry(ring, 12.0).createMesh()
            assertEquals(ring.size + 1, mesh.faces.size)
            assertEquals(1.0, mesh.faceNormal(mesh.faces.last()).z, 1e-9, "roof must face up")
            val cx = ring.map { it.x }.average(); val cy = ring.map { it.y }.average()
            mesh.faces.dropLast(1).forEachIndexed { i, f ->
                val n = mesh.faceNormal(f)
                assertEquals(0.0, n.z, 1e-9)
                val mid = f.vertexIndices.map { mesh.vertices[it] }.let { Vec3(it.map { v -> v.x }.average(), it.map { v -> v.y }.average(), 0.0) }
                if (mid.x == 0.0 || mid.y == 0.0 || mid.x == 10.0) assertTrue((mid.x - cx) * n.x + (mid.y - cy) * n.y > 0.0, "wall $i faces inward")
            }
        }
    }

    @Test
    fun rejectsDegenerateInput() {
        assertFailsWith<IllegalArgumentException> { Size3D(0.0, 1.0, 1.0) }
        assertFailsWith<IllegalArgumentException> { ExtrudedFootprintGeometry(listOf(Vec2(0.0, 0.0), Vec2(1.0, 1.0)), 5.0) }
        assertFailsWith<IllegalArgumentException> { GeoCoordinate(91.0, 0.0) }
    }

    private fun Vec3.rounded() = Vec3(round(x * 1e6) / 1e6, round(y * 1e6) / 1e6, round(z * 1e6) / 1e6)
}

class BuiltInCompositeGeometryTest {
    @Test
    fun aSixChairTableAndOneChairTableAreEachSingleCombinedMeshes() {
        val sixChairMesh = TableWithChairsGeometry().createMesh()
        val eightChairMesh = TableWithChairsGeometry(width = 2.4, depth = 2.0, height = 0.9, chairCount = 8).createMesh()
        val oneChairMesh = TableWithChairsGeometry(width = 1.2, depth = 1.3, height = 0.9, chairCount = 1).createMesh()

        assertTrue(sixChairMesh.vertices.isNotEmpty())
        assertTrue(sixChairMesh.faces.isNotEmpty())
        assertTrue(eightChairMesh.faces.size > sixChairMesh.faces.size)
        assertEquals(53 * 6, eightChairMesh.faces.size)
        assertTrue(sixChairMesh.faces.size > oneChairMesh.faces.size)
        assertTrue(sixChairMesh.footprintMeters > 0.0)
        assertTrue(oneChairMesh.footprintMeters > 0.0)
    }

    @Test
    fun furniturePresetsUseRealWorldMetreScaleDimensions() {
        val sixChairTable = TableWithChairsGeometry()
        val sixChairMesh = sixChairTable.createMesh()
        assertEquals(Size3D(1.8, 2.0, 0.9), sixChairTable.size)
        assertEquals(1.8, sixChairMesh.vertices.maxOf { it.x } - sixChairMesh.vertices.minOf { it.x }, 1e-9)
        assertEquals(1.9, sixChairMesh.vertices.maxOf { it.y } - sixChairMesh.vertices.minOf { it.y }, 1e-9)
        assertEquals(0.9, sixChairMesh.heightMeters, 1e-9)

        val oneChairTable = TableWithChairsGeometry(width = 1.2, depth = 1.3, height = 0.9, chairCount = 1)
        val oneChairMesh = oneChairTable.createMesh()
        assertEquals(Size3D(1.2, 1.3, 0.9), oneChairTable.size)
        assertEquals(1.2, oneChairMesh.vertices.maxOf { it.x } - oneChairMesh.vertices.minOf { it.x }, 1e-9)
        assertEquals(1.25, oneChairMesh.vertices.maxOf { it.y } - oneChairMesh.vertices.minOf { it.y }, 1e-9)
        assertEquals(0.9, oneChairMesh.heightMeters, 1e-9)
    }

    @Test
    fun defaultTreeUsesFourAndAHalfMetreCanopyAndSixMetreHeight() {
        val tree = TreeGeometry()
        val mesh = tree.createMesh()

        assertEquals(Size3D(4.5, 4.5, 6.0), tree.size)
        assertEquals(4.5, mesh.vertices.maxOf { it.x } - mesh.vertices.minOf { it.x }, 1e-9)
        assertEquals(4.5, mesh.vertices.maxOf { it.y } - mesh.vertices.minOf { it.y }, 1e-9)
        assertEquals(6.0, mesh.heightMeters, 1e-9)
    }

    @Test
    fun tableGeometryRejectsUnsupportedChairCounts() {
        assertFailsWith<IllegalArgumentException> { TableWithChairsGeometry(chairCount = 2) }
    }

    @Test
    fun treeTrunkFacesHaveBrownMaterialWhileFoliageUsesTheShapeStyle() {
        val mesh = TreeGeometry().createMesh()
        val trunkFaceCount = 12 + 2
        assertTrue(mesh.faces.take(trunkFaceCount).all { it.materialColorArgb == 0xFF8B5A2B })
        assertTrue(mesh.faces.drop(trunkFaceCount).all { it.materialColorArgb == null })
    }

    @Test
    fun treeMeshContainsTrunkAndLayeredCanopyWithinItsConfiguredHeight() {
        val tree = TreeGeometry(width = 2.0, depth = 1.5, height = 5.0)
        val mesh = tree.createMesh()

        assertTrue(mesh.faces.isNotEmpty())
        assertTrue(mesh.footprintMeters > 0.0)
        assertEquals(5.0, mesh.heightMeters, 1e-9)
        assertEquals(Size3D(3.0, 2.0, 6.0), tree.resizedTo(Size3D(3.0, 2.0, 6.0)).size)
    }

    @Test
    fun compositeGeometryAppliesChildOffsetsAndHeadingIntoOneVertexCollection() {
        val composite = CompositeGeometry(
            listOf(
                MeshPart(BoxGeometry(2.0, 2.0, 1.0)),
                MeshPart(BoxGeometry(2.0, 2.0, 1.0), offset = Vec3(4.0, 0.0, 0.0), headingDegrees = 90.0),
            )
        )
        val mesh = composite.createMesh()

        assertEquals(16, mesh.vertices.size)
        assertEquals(12, mesh.faces.size)
        assertEquals(5.0, mesh.vertices.maxOf { it.x }, 1e-9)
    }
}

class ProjectedMeshTest {
    private val box = BoxGeometry(20.0, 10.0, 12.0).createMesh()
    private val placement = Placement(austin)

    @Test
    fun topDownViewShowsTheRoofWithoutProjectedSideWalls() {
        val faces = projection().project(box, placement)
        val front = faces.withIndex().filter { it.value.isFrontFacing }.map { it.index }
        assertEquals(listOf(0), front)
    }

    @Test
    fun isometricViewShowsTheRoofAndTwoVisibleWalls() {
        val proj = projection(bearing = 45.0, pitch = CameraPosition.ISOMETRIC_PITCH)
        val faces = proj.project(box, placement)
        val front = faces.withIndex().filter { it.value.isFrontFacing }.map { it.index }
        assertEquals(listOf(0, 2, 5), front)
    }

    @Test
    fun pickingHitsRoofAndWallButNotEmptyGround() {
        val proj = projection(bearing = 45.0, pitch = CameraPosition.ISOMETRIC_PITCH)
        val faces = proj.project(box, placement)
        fun hit(p: ScreenPoint) = faces.any { it.isFrontFacing && it.contains(p) }

        val roofCentre = proj.toScreen(austin, 12.0)
        val wallMid = proj.toScreen(offsetBy(austin, 0.0, -5.0), 6.0)
        val farAway = ScreenPoint(10.0, 10.0)
        assertTrue(hit(roofCentre))
        assertTrue(hit(wallMid))
        assertFalse(hit(farAway))
    }

    @Test
    fun headingNinetyTurnsEastWestFootprintIntoNorthSouth() {
        val proj = projection()
        fun roofExtent(headingDeg: Double): Pair<Double, Double> {
            val roof = proj.project(box, Placement(austin, headingDegrees = headingDeg))[0]
            return (roof.points.maxOf { it.x } - roof.points.minOf { it.x }) to (roof.points.maxOf { it.y } - roof.points.minOf { it.y })
        }
        val ppm = proj.pixelsPerMeter(austin)
        val (w0, h0) = roofExtent(0.0)
        val (w90, h90) = roofExtent(90.0)
        assertEquals(20.0 * ppm, w0, 0.05); assertEquals(10.0 * ppm, h0, 0.05)
        assertEquals(10.0 * ppm, w90, 0.05); assertEquals(20.0 * ppm, h90, 0.05)
    }

    @Test
    fun isometricHeightLiftsUpTheScreenRegardlessOfShapeHeading() {
        val proj = projection(pitch = CameraPosition.ISOMETRIC_PITCH)
        val expectedLift = 12.0 * proj.pixelsPerMeter(austin) * kotlin.math.sin(CameraPosition.ISOMETRIC_PITCH * PI / 180.0)
        val ground = proj.toScreen(austin, 0.0)
        for (heading in listOf(0.0, 30.0, 90.0, 180.0, 250.0)) {
            val roof = proj.project(box, Placement(austin, headingDegrees = heading))[0]
            val cx = roof.points.map { it.x }.average(); val cy = roof.points.map { it.y }.average()
            assertEquals(ground.x, cx, 1e-3, "roof must stay directly above the base @ heading $heading")
            assertEquals(ground.y - expectedLift, cy, 1e-3, "lift distance @ heading $heading")
        }
    }

    @Test
    fun meshReportsFootprintAndHeight() {
        assertEquals(20.0, box.footprintMeters, 1e-9)
        assertEquals(12.0, box.heightMeters, 1e-9)
    }

    @Test
    fun localScaleGrowsTheShapeAboutItsAnchor() {
        val proj = projection()
        fun width(scale: Double): Double {
            val roof = proj.project(box, placement, scale)[0]
            return roof.points.maxOf { it.x } - roof.points.minOf { it.x }
        }
        assertEquals(width(1.0) * 3.0, width(3.0), 1e-6)
        val centre = proj.project(box, placement, 3.0)[0].points.map { it.x }.average()
        assertEquals(proj.toScreen(austin).x, centre, 1e-3)
    }

    @Test
    fun visibleWallsFollowTheCameraBearing() {
        val facing = mapOf(0.0 to 2, 90.0 to 5, 180.0 to 4, 270.0 to 3)
        val opposite = mapOf(2 to 4, 3 to 5, 4 to 2, 5 to 3)
        for ((bearing, wall) in facing) {
            val faces = projection(bearing = bearing, pitch = CameraPosition.ISOMETRIC_PITCH).project(box, placement)
            assertTrue(faces[0].isFrontFacing, "roof @ $bearing")
            assertTrue(faces[wall].isFrontFacing, "wall $wall should be visible @ $bearing")
            assertFalse(faces[opposite.getValue(wall)].isFrontFacing, "opposite wall hidden @ $bearing")
            assertFalse(faces[1].isFrontFacing, "floor never visible @ $bearing")
        }
        for (bearing in listOf(45.0, 135.0, 225.0, 315.0)) {
            val front = projection(bearing = bearing, pitch = CameraPosition.ISOMETRIC_PITCH).project(box, placement).count { it.isFrontFacing }
            assertEquals(3, front, "bearing $bearing")
        }
    }
}
