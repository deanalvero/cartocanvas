package io.github.deanalvero.cartocanvas.demoapp.data

import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext

@Composable
actual fun rememberGeoJsonImportHandler(
    onFileSelected: (fileName: String, contents: String) -> Unit,
): () -> Unit {
    val context = LocalContext.current
    val latestOnFileSelected = rememberUpdatedState(onFileSelected)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                val fileName = context.contentResolver.query(
                    uri,
                    arrayOf(OpenableColumns.DISPLAY_NAME),
                    null,
                    null,
                    null,
                )?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                } ?: "import.geojson"
                val contents = context.contentResolver.openInputStream(uri)
                    ?.bufferedReader(Charsets.UTF_8)
                    ?.use { it.readText() }
                    ?: error("Unable to read the selected GeoJSON file")
                fileName to contents
            }.onSuccess { (fileName, contents) ->
                latestOnFileSelected.value(fileName, contents)
            }.onFailure { error ->
                Toast.makeText(
                    context,
                    "Unable to read GeoJSON: ${error.message ?: "unknown error"}",
                    Toast.LENGTH_LONG,
                ).show()
            }
        }
    }

    return remember(launcher) {
        { launcher.launch(arrayOf("application/geo+json", "application/json", "*/*")) }
    }
}
