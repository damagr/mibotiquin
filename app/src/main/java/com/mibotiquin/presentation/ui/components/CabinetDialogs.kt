package com.mibotiquin.presentation.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mibotiquin.domain.model.Cabinet

/** Diálogo de creación de botiquín. Obligatorio cuando la DB está vacía (no dismissible). */
@Composable
fun CreateCabinetDialog(
    isMandatory: Boolean,
    onCreate: (String) -> Unit,
    onDismiss: () -> Unit
) {
    NameDialog(
        title = if (isMandatory) "Dale nombre a tu botiquín" else "Nuevo botiquín",
        text = if (isMandatory) "Necesitas al menos uno para guardar productos." else null,
        label = "Nombre (Casa, Coche…)",
        confirmLabel = "Crear",
        dismissible = !isMandatory,
        onConfirm = onCreate,
        onDismiss = onDismiss
    )
}

/** Borrado estilo GitHub: confirmar escribiendo el nombre exacto. */
@Composable
fun DeleteCabinetDialog(
    cabinet: Cabinet,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    var typedName by rememberSaveable { mutableStateOf("") }
    val matches = typedName.trim() == cabinet.name

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Eliminar «${cabinet.name}»")
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Se borrarán también todos sus productos. No se puede deshacer.",
                    style = MaterialTheme.typography.bodyLarge
                )
                Text(
                    text = "Escribe «${cabinet.name}» para confirmar.",
                    style = MaterialTheme.typography.bodyLarge
                )
                OutlinedTextField(
                    value = typedName,
                    onValueChange = { typedName = it },
                    label = { Text("Nombre del botiquín") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = matches,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                )
            ) {
                Text("Eliminar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}
