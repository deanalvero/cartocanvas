package io.github.deanalvero.cartocanvas.demoapp.data

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSString
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.NSUserDomainMask
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.writeToFile

@OptIn(ExperimentalForeignApi::class)
@Composable
actual fun rememberGeoJsonDownloadHandler(): (fileName: String, contents: String) -> Unit =
    remember {
        { fileName, contents ->
            runCatching {
                val documentsDirectory = NSSearchPathForDirectoriesInDomains(
                    NSDocumentDirectory,
                    NSUserDomainMask,
                    true
                ).firstOrNull() as? String
                    ?: error("Unable to locate the app's Documents folder")
                val path = "$documentsDirectory/$fileName"
                val saved = (contents as NSString).writeToFile(
                    path,
                    atomically = true,
                    encoding = NSUTF8StringEncoding,
                    error = null
                )
                check(saved) { "Unable to write $fileName" }
            }.onFailure { error ->
                println("CartoCanvas GeoJSON export failed: ${error.message}")
            }
        }
    }
