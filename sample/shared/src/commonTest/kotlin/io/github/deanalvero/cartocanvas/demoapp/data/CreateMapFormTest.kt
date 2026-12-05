package io.github.deanalvero.cartocanvas.demoapp.data

import io.github.deanalvero.cartocanvas.demoapp.state.CreateMapFormState
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CreateMapFormTest {
    @Test
    fun validCoordinatesEnableCreation() {
        assertTrue(
            CreateMapFormState(
                name = "Austin test map",
                latitude = "30.3602697",
                longitude = "-97.7423043"
            ).canCreate
        )
    }

    @Test
    fun blankNameAndOutOfRangeCoordinatesAreRejected() {
        assertFalse(
            CreateMapFormState(
                name = " ",
                latitude = "30",
                longitude = "-97"
            ).canCreate
        )
        assertFalse(
            CreateMapFormState(
                name = "Invalid latitude",
                latitude = "91",
                longitude = "-97"
            ).canCreate
        )
        assertFalse(
            CreateMapFormState(
                name = "Invalid longitude",
                latitude = "30",
                longitude = "181"
            ).canCreate
        )
    }
}
