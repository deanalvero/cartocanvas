package io.github.deanalvero.cartocanvas.demoapp.data

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import java.io.File
import javax.swing.JFileChooser
import javax.swing.JOptionPane
import javax.swing.filechooser.FileNameExtensionFilter

@Composable
actual fun rememberGeoJsonImportHandler(
    onFileSelected: (fileName: String, contents: String) -> Unit,
): () -> Unit {
    val latestOnFileSelected = rememberUpdatedState(onFileSelected)
    return remember {
        {
            val chooser = JFileChooser().apply {
                dialogTitle = "Import GeoJSON map"
                fileFilter = FileNameExtensionFilter("GeoJSON files (*.geojson, *.json)", "geojson", "json")
                isAcceptAllFileFilterUsed = true
            }
            if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
                val selected = chooser.selectedFile
                runCatching { selected.readText(Charsets.UTF_8) }
                    .onSuccess { latestOnFileSelected.value(selected.name, it) }
                    .onFailure { error ->
                        JOptionPane.showMessageDialog(
                            null,
                            "Unable to read GeoJSON: ${error.message ?: "unknown error"}",
                            "CartoCanvas",
                            JOptionPane.ERROR_MESSAGE,
                        )
                    }
            }
        }
    }
}
