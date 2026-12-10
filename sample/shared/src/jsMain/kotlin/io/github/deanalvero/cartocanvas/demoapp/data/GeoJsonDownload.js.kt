@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package io.github.deanalvero.cartocanvas.demoapp.data

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlin.js.js

private fun triggerBrowserGeoJsonDownload(fileName: String, contents: String): Unit =
    js(
        """(() => {
            const blob = new Blob([contents], { type: "application/geo+json;charset=utf-8" });
            const url = URL.createObjectURL(blob);
            const anchor = document.createElement("a");
            anchor.href = url;
            anchor.download = fileName;
            anchor.style.display = "none";
            document.body.appendChild(anchor);
            anchor.click();
            anchor.remove();
            window.setTimeout(() => URL.revokeObjectURL(url), 1000);
        })()"""
    )

@Composable
actual fun rememberGeoJsonDownloadHandler(): (fileName: String, contents: String) -> Unit =
    remember {
        { fileName, contents -> triggerBrowserGeoJsonDownload(fileName, contents) }
    }
