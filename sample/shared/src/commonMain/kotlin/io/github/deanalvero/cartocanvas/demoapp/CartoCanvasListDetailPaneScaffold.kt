package io.github.deanalvero.cartocanvas.demoapp

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
internal fun CartoCanvasListDetailPaneScaffold(
    detailVisible: Boolean,
    modifier: Modifier = Modifier,
    expandedWidthThreshold: Dp = 840.dp,
    listPaneWidth: Dp = 320.dp,
    listPane: @Composable () -> Unit,
    detailPane: @Composable () -> Unit
) {
    BoxWithConstraints(modifier = modifier) {
        if (maxWidth >= expandedWidthThreshold) {
            Row(Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .width(listPaneWidth)
                        .fillMaxHeight()
                ) {
                    listPane()
                }
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.outlineVariant)
                )
                Box(Modifier.weight(1f).fillMaxHeight()) {
                    detailPane()
                }
            }
        } else if (detailVisible) {
            Box(Modifier.fillMaxSize()) {
                detailPane()
            }
        } else {
            Box(Modifier.fillMaxSize()) {
                listPane()
            }
        }
    }
}
