package io.github.deanalvero.cartocanvas.demoapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddLocation
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.layout.ListDetailPaneScaffold
import androidx.compose.material3.adaptive.layout.ListDetailPaneScaffoldRole
import androidx.compose.material3.adaptive.layout.PaneAdaptedValue
import androidx.compose.material3.adaptive.navigation.rememberListDetailPaneScaffoldNavigator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import io.github.deanalvero.cartocanvas.demoapp.data.SavedMap
import io.github.deanalvero.cartocanvas.demoapp.data.rememberGeoJsonDownloadHandler
import io.github.deanalvero.cartocanvas.demoapp.data.rememberGeoJsonImportHandler
import io.github.deanalvero.cartocanvas.demoapp.state.MapsViewModel
import io.github.deanalvero.cartocanvas.demoapp.state.MapsUiState
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3AdaptiveApi::class)
@Composable
fun SavedMapsScreen(
    state: MapsUiState,
    viewModel: MapsViewModel,
    modifier: Modifier = Modifier
) {
    val navigator = rememberListDetailPaneScaffoldNavigator<String>()
    val coroutineScope = rememberCoroutineScope()
    val isListVisible = navigator.scaffoldValue[ListDetailPaneScaffoldRole.List] == PaneAdaptedValue.Expanded
    val showBackButton = navigator.canNavigateBack() && !isListVisible

    val activeMap = state.selectedMap
    val downloadGeoJson = rememberGeoJsonDownloadHandler()
    val importGeoJson = rememberGeoJsonImportHandler(viewModel::importMap)
    val uriHandler = LocalUriHandler.current
    var importWasInProgress by remember { mutableStateOf(false) }
    var selectedMapBeforeImport by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(state.isImporting, state.selectedMapId) {
        if (state.isImporting && !importWasInProgress) {
            importWasInProgress = true
            selectedMapBeforeImport = state.selectedMapId
        } else if (!state.isImporting && importWasInProgress) {
            importWasInProgress = false
            val importedMapId = state.selectedMapId
            if (importedMapId != null && importedMapId != selectedMapBeforeImport &&
                navigator.currentDestination?.contentKey != importedMapId
            ) {
                navigator.navigateTo(
                    pane = ListDetailPaneScaffoldRole.Detail,
                    contentKey = importedMapId,
                )
            }
            selectedMapBeforeImport = null
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = activeMap?.name ?: "CartoCanvas",
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1
                    )
                },
                navigationIcon = {
                    if (showBackButton) {
                        IconButton(
                            onClick = {
                                coroutineScope.launch {
                                    navigator.navigateBack()
                                    viewModel.clearSelection()
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back"
                            )
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            runCatching {
                                uriHandler.openUri("https://github.com/deanalvero/cartocanvas")
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Code,
                            contentDescription = "Open Source Code Repository"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { padding ->
        ListDetailPaneScaffold(
            directive = navigator.scaffoldDirective,
            value = navigator.scaffoldValue,
            listPane = {
                SavedMapsListPane(
                    maps = state.maps,
                    selectedMapId = state.selectedMapId,
                    isLoading = state.isLoading,
                    isImporting = state.isImporting,
                    onImportMap = importGeoJson,
                    onCreateMap = viewModel::showCreateMapDialog,
                    onMapSelected = { map ->
                        viewModel.selectMap(map.id)
                        coroutineScope.launch {
                            if (navigator.currentDestination?.contentKey != map.id) {
                                navigator.navigateTo(
                                    pane = ListDetailPaneScaffoldRole.Detail,
                                    contentKey = map.id
                                )
                            }
                        }
                    }
                )
            },
            detailPane = {
                if (activeMap == null) {
                    EmptyMapDetailPane()
                } else {
                    MapDetailPane(
                        state = state,
                        map = activeMap,
                        viewModel = viewModel,
                        downloadGeoJson = downloadGeoJson,
                    )
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        )
    }

    if (state.showCreateMapDialog) {
        CreateMapDialog(
            form = state.createMapForm,
            onFormChanged = viewModel::updateCreateMapForm,
            onDismiss = viewModel::dismissCreateMapDialog,
            onCreate = { viewModel.createMap() }
        )
    }

    state.errorMessage?.let { message ->
        AlertDialog(
            onDismissRequest = viewModel::clearError,
            title = { Text("CartoCanvas") },
            text = { Text(message) },
            confirmButton = {
                TextButton(onClick = viewModel::clearError) { Text("OK") }
            }
        )
    }
}


@Composable
private fun SavedMapsListPane(
    maps: List<SavedMap>,
    selectedMapId: String?,
    isLoading: Boolean,
    isImporting: Boolean,
    onImportMap: () -> Unit,
    onCreateMap: () -> Unit,
    onMapSelected: (SavedMap) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
    ) {
        when {
            isLoading -> Box(
                Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Text("Loading maps...")
            }
            maps.isEmpty() -> Box(
                Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Text("No saved maps yet")
            }
            else -> LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(maps, key = { it.id }) { map ->
                    SavedMapCard(
                        map = map,
                        selected = map.id == selectedMapId,
                        onClick = { onMapSelected(map) }
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                modifier = Modifier.weight(1f),
                enabled = !isLoading && !isImporting,
                onClick = onImportMap,
            ) {
                Icon(Icons.Filled.FileOpen, contentDescription = null)
                Text("Import Map", modifier = Modifier.padding(start = 6.dp))
            }
            Button(
                modifier = Modifier.weight(1f),
                enabled = !isLoading && !isImporting,
                onClick = onCreateMap,
            ) {
                Icon(Icons.Filled.AddLocation, contentDescription = null)
                Text("Create Map", modifier = Modifier.padding(start = 6.dp))
            }
        }
    }
}
