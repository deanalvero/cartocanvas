package io.github.deanalvero.cartocanvas.demoapp

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddLocation
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.deanalvero.cartocanvas.demoapp.data.SavedMap
import io.github.deanalvero.cartocanvas.demoapp.state.CreateMapFormState
import io.github.deanalvero.cartocanvas.demoapp.state.MapsStateHolder
import io.github.deanalvero.cartocanvas.demoapp.state.MapsUiState

@Composable
fun SavedMapsScreen(
    state: MapsUiState,
    stateHolder: MapsStateHolder,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val expanded = maxWidth >= 840.dp
        val activeMap = state.selectedMap
        val showBack = !expanded && activeMap != null

        Scaffold(
            modifier = Modifier.fillMaxSize(),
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
                        if (showBack) {
                            IconButton(onClick = stateHolder::clearSelection) {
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
            CartoCanvasListDetailPaneScaffold(
                detailVisible = activeMap != null,
                modifier = Modifier.fillMaxSize().padding(padding),
                listPane = {
                    SavedMapsListPane(
                        maps = state.maps,
                        selectedMapId = state.selectedMapId,
                        isLoading = state.isLoading,
                        onMapSelected = { map -> stateHolder.selectMap(map.id) }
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
                }
            )
        }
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

@Composable
private fun SavedMapCard(
    map: SavedMap,
    selected: Boolean,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) {
                MaterialTheme.colorScheme.secondaryContainer
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = if (selected) 2.dp else 0.dp
        )
    ) {
        Column(
            Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    map.name,
                    modifier = Modifier.weight(1f),
                    fontWeight = FontWeight.SemiBold,
                    style = MaterialTheme.typography.titleSmall
                )
                Surface(
                    color = if (map.isDefault) {
                        MaterialTheme.colorScheme.tertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer
                    },
                    contentColor = if (map.isDefault) {
                        MaterialTheme.colorScheme.onTertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    },
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = if (map.isDefault) "Default" else "User map",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
            Text(
                "${map.center.latitude}, ${map.center.longitude}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                if (map.isDefault) {
                    "Read-only · ${map.shapeCount} predefined shapes"
                } else {
                    "Editable · ${map.shapeCount} shapes"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun EmptyMapDetailPane() {
    Box(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Select a map", style = MaterialTheme.typography.headlineSmall)
            Text(
                "Choose a saved map from the list to open its map view.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun CreateMapDialog(
    form: CreateMapFormState,
    onFormChanged: (CreateMapFormState) -> Unit,
    onDismiss: () -> Unit,
    onCreate: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create map") },
        text = {
            Column(
                modifier = Modifier.scrollable(
                    state = rememberScrollState(),
                    orientation = Orientation.Vertical
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = form.name,
                    onValueChange = { onFormChanged(form.copy(name = it)) },
                    label = { Text("Map name") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    enabled = !form.isCreating,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = form.latitude,
                    onValueChange = { onFormChanged(form.copy(latitude = it)) },
                    label = { Text("Latitude") },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Next
                    ),
                    singleLine = true,
                    enabled = !form.isCreating,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = form.longitude,
                    onValueChange = { onFormChanged(form.copy(longitude = it)) },
                    label = { Text("Longitude") },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { if (form.canCreate) onCreate() }),
                    singleLine = true,
                    enabled = !form.isCreating,
                    modifier = Modifier.fillMaxWidth()
                )
                form.error?.let {
                    Text(
                        it,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(enabled = form.canCreate, onClick = onCreate) {
                Text(if (form.isCreating) "Creating..." else "Create map")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !form.isCreating) {
                Text("Cancel")
            }
        }
    )
}
