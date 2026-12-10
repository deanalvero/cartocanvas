package io.github.deanalvero.cartocanvas.demoapp.data

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSString
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.NSURL
import platform.Foundation.stringWithContentsOfURL
import platform.UIKit.UIApplication
import platform.UIKit.UIDocumentPickerDelegateProtocol
import platform.UIKit.UIDocumentPickerMode
import platform.UIKit.UIDocumentPickerViewController
import platform.UIKit.UIViewController
import platform.UIKit.UIWindow
import platform.darwin.NSObject

private class GeoJsonDocumentPickerDelegate(
    private val onFileSelected: (fileName: String, contents: String) -> Unit,
) : NSObject(), UIDocumentPickerDelegateProtocol {
    @OptIn(ExperimentalForeignApi::class)
    override fun documentPicker(
        controller: UIDocumentPickerViewController,
        didPickDocumentsAtURLs: List<*>,
    ) {
        val url = didPickDocumentsAtURLs.firstOrNull() as? NSURL ?: return
        val hasSecurityScope = url.startAccessingSecurityScopedResource()
        try {
            val contents = NSString.stringWithContentsOfURL(
                url,
                encoding = NSUTF8StringEncoding,
                error = null,
            ) as? String ?: error("Unable to read the selected GeoJSON file")
            onFileSelected(url.lastPathComponent ?: "import.geojson", contents)
        } catch (error: Throwable) {
            println("CartoCanvas GeoJSON import failed: ${error.message}")
        } finally {
            if (hasSecurityScope) url.stopAccessingSecurityScopedResource()
            activeGeoJsonPickerDelegate = null
        }
    }

    override fun documentPickerWasCancelled(controller: UIDocumentPickerViewController) {
        activeGeoJsonPickerDelegate = null
    }
}

private var activeGeoJsonPickerDelegate: GeoJsonDocumentPickerDelegate? = null

@Composable
actual fun rememberGeoJsonImportHandler(
    onFileSelected: (fileName: String, contents: String) -> Unit,
): () -> Unit {
    val latestOnFileSelected = rememberUpdatedState(onFileSelected)
    return remember {
        {
            val application = UIApplication.sharedApplication
            val presenter: UIViewController = application.keyWindow?.rootViewController
                ?: (application.windows.firstOrNull() as? UIWindow)?.rootViewController
                ?: error("Unable to present the document picker")
            val picker = UIDocumentPickerViewController(
                documentTypes = listOf("public.json", "public.data"),
                inMode = UIDocumentPickerMode.UIDocumentPickerModeImport,
            )
            val delegate = GeoJsonDocumentPickerDelegate { fileName, contents ->
                latestOnFileSelected.value(fileName, contents)
            }
            activeGeoJsonPickerDelegate = delegate
            picker.delegate = delegate
            picker.allowsMultipleSelection = false
            presenter.presentViewController(picker, animated = true, completion = null)
        }
    }
}
