package io.github.deanalvero.cartocanvas.demoapp.data

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import java.io.File
import javax.swing.JFileChooser

@Composable
actual fun rememberGeoJsonDownloadHandler(): (fileName: String, contents: String) -> Unit =
    remember {
        { fileName, contents ->
            val chooser = JFileChooser().apply {
                dialogTitle = "Export map as GeoJSON"
                selectedFile = File(fileName)
            }
            if (chooser.showSaveDialog(null) == JFileChooser.APPROVE_OPTION) {
                val selected = chooser.selectedFile
                val target = if (selected.name.endsWith(".geojson", ignoreCase = true)) {
                    selected
                } else {
                    File(selected.parentFile, "${selected.name}.geojson")
                }
                runCatching { target.writeText(contents, Charsets.UTF_8) }
            }
        }
    }
