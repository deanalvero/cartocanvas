package io.github.deanalvero.cartocanvas.demoapp.ui

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.deanalvero.cartocanvas.demoapp.state.CreateMapFormState

@Composable
fun CreateMapDialog(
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
