package io.github.deanalvero.cartocanvas.demoapp.data

import androidx.compose.runtime.Composable

@Composable
expect fun rememberGeoJsonImportHandler(
    onFileSelected: (fileName: String, contents: String) -> Unit,
): () -> Unit
