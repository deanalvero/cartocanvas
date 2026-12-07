package io.github.deanalvero.cartocanvas.demoapp.state

data class CreateMapFormState(
    val name: String = "",
    val latitude: String = "",
    val longitude: String = "",
    val error: String? = null,
    val isCreating: Boolean = false
) {
    val canCreate: Boolean
        get() {
            val lat = latitude.toDoubleOrNull()
            val lon = longitude.toDoubleOrNull()
            return name.isNotBlank() &&
                    lat != null && lat.isFinite() && lat in -90.0..90.0 &&
                    lon != null && lon.isFinite() && lon in -180.0..180.0 &&
                    !isCreating
        }
}
