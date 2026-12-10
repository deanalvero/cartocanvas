package io.github.deanalvero.cartocanvas.demoapp.data

import androidx.compose.ui.graphics.Color
import io.github.deanalvero.cartocanvas.Shape3D
import io.github.deanalvero.cartocanvas.ShapeId
import io.github.deanalvero.cartocanvas.ShapeStyle
import io.github.deanalvero.cartocanvas.core.BoxGeometry
import io.github.deanalvero.cartocanvas.core.CylinderGeometry
import io.github.deanalvero.cartocanvas.core.ExtrudedFootprintGeometry
import io.github.deanalvero.cartocanvas.core.GeoCoordinate
import io.github.deanalvero.cartocanvas.core.Placement
import io.github.deanalvero.cartocanvas.core.PyramidGeometry
import io.github.deanalvero.cartocanvas.core.TableWithChairsGeometry
import io.github.deanalvero.cartocanvas.core.TreeGeometry
import io.github.deanalvero.cartocanvas.core.Vec2
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ShapeMappingTest {
    private val here = GeoCoordinate(30.3602697, -97.7423043)

    private fun entity(type: String) = MapShapeEntity(
        id = "s1", mapId = "m", layerId = "l", type = type,
        latitude = here.latitude, longitude = here.longitude,
        widthMeters = 30.0, depthMeters = 12.5, heightMeters = 21.0,
        elevationMeters = 2.0, rotationDegrees = 18.0, colorHex = "#0F9D78",
    )

    @Test
    fun existingRowsLoadAsTheMatchingGeometry() {
        assertEquals(BoxGeometry(30.0, 12.5, 21.0), entity("CUBE").toShape().geometry)
        assertEquals(CylinderGeometry(30.0, 12.5, 21.0), entity("CYLINDER").toShape().geometry)
        assertEquals(PyramidGeometry(30.0, 12.5, 21.0), entity("PYRAMID").toShape().geometry)
        assertEquals(TableWithChairsGeometry(30.0, 12.5, 21.0, 6), entity("TABLE_WITH_6_CHAIRS").toShape().geometry)
        assertEquals(TableWithChairsGeometry(30.0, 12.5, 21.0, 8), entity("TABLE_WITH_8_CHAIRS").toShape().geometry)
        assertEquals(TableWithChairsGeometry(30.0, 12.5, 21.0, 1), entity("TABLE_WITH_1_CHAIR").toShape().geometry)
        assertEquals(TreeGeometry(30.0, 12.5, 21.0), entity("TREE").toShape().geometry)
    }

    @Test
    fun columnsMapOntoPlacementAndStyle() {
        val shape = entity("CUBE").toShape()
        assertEquals(ShapeId("s1"), shape.id)
        assertEquals(Placement(here, elevationMeters = 2.0, headingDegrees = 18.0), shape.placement)
        assertEquals(parseHexColor("#0F9D78"), shape.style.fill)
    }

    @Test
    fun savingThenLoadingIsLossless() {
        for (type in listOf(
            "CUBE", "CYLINDER", "PYRAMID",
            "TABLE_WITH_6_CHAIRS", "TABLE_WITH_8_CHAIRS", "TABLE_WITH_1_CHAIR", "TREE",
        )) {
            val original = entity(type)
            assertEquals(original, original.toShape().toEntity("m", "l"), type)
        }
    }

    @Test
    fun loadedShapesEqualFreshlyBuiltOnesSoTheDefaultMapGuardStillWorks() {
        val fromDb = entity("CUBE").toShape()
        val built = Shape3D(
            ShapeId("s1"), BoxGeometry(30.0, 12.5, 21.0),
            Placement(here, elevationMeters = 2.0, headingDegrees = 18.0),
            ShapeStyle(Color(0xFF0F9D78)),
        )
        assertEquals(built, fromDb)
    }

    @Test
    fun unknownTypesAreRejectedLikeTheOldEnumValueOf() {
        assertFailsWith<IllegalArgumentException> { entity("SPHERE").toShape() }
    }

    @Test
    fun geometriesTheDemoCannotStoreAreRejectedInsteadOfSilentlyDropped() {
        val building = Shape3D(
            ShapeId("b"),
            ExtrudedFootprintGeometry(listOf(Vec2(0.0, 0.0), Vec2(5.0, 0.0), Vec2(5.0, 5.0)), 9.0),
            Placement(here),
        )
        assertFailsWith<IllegalArgumentException> { building.toEntity("m", "l") }
    }

    @Test
    fun hexColorsRoundTripAndFallBackLikeTheOldParser() {
        for (hex in listOf("#2563EB", "#0F9D78", "#EA8A22", "#000000", "#FFFFFF", "#0A0B0C")) {
            assertEquals(hex, parseHexColor(hex).toHex())
        }
        assertEquals(parseHexColor("#2563EB"), parseHexColor("not-a-color"))
        assertEquals(parseHexColor("2563EB"), parseHexColor("#2563EB"))
    }
}
