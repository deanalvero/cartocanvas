package io.github.deanalvero.cartocanvas.demoapp.data

import androidx.compose.runtime.Composable

@Composable
expect fun rememberGeoJsonDownloadHandler(): (fileName: String, contents: String) -> Unit
