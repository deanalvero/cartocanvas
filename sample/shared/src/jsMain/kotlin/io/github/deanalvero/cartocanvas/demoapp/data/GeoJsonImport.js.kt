@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package io.github.deanalvero.cartocanvas.demoapp.data

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import kotlin.js.js

private fun openBrowserGeoJsonPicker(
    onFileSelected: (fileName: String, contents: String) -> Unit,
): Unit = js(
    """(() => {
        const input = document.createElement("input");
        input.type = "file";
        input.accept = ".geojson,.json,application/geo+json,application/json";
        input.style.display = "none";
        input.addEventListener("change", () => {
            const file = input.files && input.files[0];
            if (!file) {
                input.remove();
                return;
            }
            const reader = new FileReader();
            reader.onload = () => {
                try {
                    onFileSelected(file.name, String(reader.result || ""));
                } finally {
                    input.remove();
                }
            };
            reader.onerror = () => input.remove();
            reader.readAsText(file);
        }, { once: true });
        document.body.appendChild(input);
        input.click();
    })()"""
)

@Composable
actual fun rememberGeoJsonImportHandler(
    onFileSelected: (fileName: String, contents: String) -> Unit,
): () -> Unit {
    val latestOnFileSelected = rememberUpdatedState(onFileSelected)
    return remember {
        { openBrowserGeoJsonPicker { fileName, contents -> latestOnFileSelected.value(fileName, contents) } }
    }
}
