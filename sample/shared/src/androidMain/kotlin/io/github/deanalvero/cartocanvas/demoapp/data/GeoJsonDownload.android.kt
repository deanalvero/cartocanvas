package io.github.deanalvero.cartocanvas.demoapp.data

import android.content.ContentValues
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import java.io.File

@Composable
actual fun rememberGeoJsonDownloadHandler(): (fileName: String, contents: String) -> Unit {
    val context = LocalContext.current
    return remember(context) {
        { fileName, contents ->
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val values = ContentValues().apply {
                        put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                        put(MediaStore.MediaColumns.MIME_TYPE, "application/geo+json")
                        put(
                            MediaStore.MediaColumns.RELATIVE_PATH,
                            "${Environment.DIRECTORY_DOWNLOADS}/CartoCanvas"
                        )
                        put(MediaStore.MediaColumns.IS_PENDING, 1)
                    }
                    val uri = context.contentResolver.insert(
                        MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                        values
                    ) ?: error("Unable to create the GeoJSON download")

                    try {
                        val output = context.contentResolver.openOutputStream(uri)
                            ?: error("Unable to open the GeoJSON download")
                        output.bufferedWriter(Charsets.UTF_8).use { it.write(contents) }
                        val published = ContentValues().apply {
                            put(MediaStore.MediaColumns.IS_PENDING, 0)
                        }
                        context.contentResolver.update(uri, published, null, null)
                    } catch (error: Exception) {
                        context.contentResolver.delete(uri, null, null)
                        throw error
                    }
                } else {
                    val directory = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
                        ?.resolve("CartoCanvas")
                        ?: context.filesDir.resolve("Downloads/CartoCanvas")
                    directory.mkdirs()
                    File(directory, fileName).writeText(contents, Charsets.UTF_8)
                }
            }.onSuccess {
                Toast.makeText(
                    context,
                    "GeoJSON saved to Downloads/CartoCanvas",
                    Toast.LENGTH_LONG
                ).show()
            }.onFailure { error ->
                Toast.makeText(
                    context,
                    "Unable to export GeoJSON: ${error.message ?: "unknown error"}",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }
}
