package io.github.deanalvero.cartocanvas.demoapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddLocation
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.deanalvero.cartocanvas.demoapp.data.SavedMap
import io.github.deanalvero.cartocanvas.demoapp.state.MapsStateHolder
import io.github.deanalvero.cartocanvas.demoapp.state.MapsUiState
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3AdaptiveApi::class)
@Composable
fun SavedMapsScreen(
    state: MapsUiState,
    stateHolder: MapsStateHolder,
    modifier: Modifier = Modifier
) {
    val navigator = rememberListDetailPaneScaffoldNavigator<String>()
    val coroutineScope = rememberCoroutineScope()
    val isListVisible = navigator.scaffoldValue[ListDetailPaneScaffoldRole.List] == PaneAdaptedValue.Expanded
    val showBackButton = navigator.canNavigateBack() && !isListVisible

    val activeMap = state.selectedMap

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = activeMap?.name ?: "CartoCanvas",
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1
                        )
                        if (activeMap == null) {
                            Text(
                                text = "Saved maps",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                navigationIcon = {
                    if (showBackButton) {
                        IconButton(
                            onClick = {
                                coroutineScope.launch {
                                    navigator.navigateBack()
                                    stateHolder.clearSelection()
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
                        enabled = !state.isLoading,
                        onClick = stateHolder::showCreateMapDialog
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AddLocation,
                            contentDescription = "Add new map"
                        )
                    }
                    val canEdit = activeMap?.isDefault == false &&
                        !state.isDocumentLoading &&
                        state.selectedDocument?.mapId == activeMap.id
                    IconButton(
                        onClick = {
                            if (state.isEditing) stateHolder.finishEditing()
                            else stateHolder.startEditing()
                        },
                        enabled = canEdit
                    ) {
                        Icon(
                            imageVector = if (state.isEditing) {
                                Icons.Filled.Check
                            } else {
                                Icons.Filled.Edit
                            },
                            contentDescription = if (state.isEditing) {
                                "Finish editing map"
                            } else {
                                "Edit map"
                            }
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
                    onMapSelected = { map ->
                        stateHolder.selectMap(map.id)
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
                        stateHolder = stateHolder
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
            onFormChanged = stateHolder::updateCreateMapForm,
            onDismiss = stateHolder::dismissCreateMapDialog,
            onCreate = { stateHolder.createMap() }
        )
    }

    state.errorMessage?.let { message ->
        AlertDialog(
            onDismissRequest = stateHolder::clearError,
            title = { Text("CartoCanvas") },
            text = { Text(message) },
            confirmButton = {
                TextButton(onClick = stateHolder::clearError) { Text("OK") }
            }
        )
    }
}

@Composable
private fun SavedMapsListPane(
    maps: List<SavedMap>,
    selectedMapId: String?,
    isLoading: Boolean,
    onMapSelected: (SavedMap) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Text("Your maps", style = MaterialTheme.typography.titleLarge)
            Text(
                "Choose a map to view it. User maps can be edited.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        when {
            isLoading -> Box(
                Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text("Loading maps…")
            }
            maps.isEmpty() -> Box(
                Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text("No saved maps yet")
            }
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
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
    }
}
