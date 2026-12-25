package com.mibotiquin.presentation.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mibotiquin.data.api.GitHubRelease

/** Novedades legibles: solo las líneas para el usuario, sin título ni firmas del commit */
internal fun releaseNotes(body: String?): String = body.orEmpty().lines()
    .map { it.trim() }
    .filter { it.startsWith("- ") }
    .joinToString("\n") { "• " + it.removePrefix("- ") }

@Composable
fun UpdateAvailableDialog(
    release: com.mibotiquin.data.api.GitHubRelease,
    onUpdate: () -> Unit,
    onDismiss: () -> Unit
) {
    val notes = releaseNotes(release.body)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Versión ${release.tagName.removePrefix("v")} disponible") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                if (notes.isNotEmpty()) {
                    Text(
                        text = notes,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState())
                    )
                }
                Text(
                    "Antes de instalar se guarda una copia de tus datos.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = { Button(onClick = onUpdate) { Text("Actualizar") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Ahora no") } }
    )
}

@Composable
fun UpdateDownloadingDialog(
    progress: Int,
    preparing: Boolean = false,   // true = guardando la copia (aún sin porcentaje)
    onCancel: () -> Unit
) {
    AlertDialog(
        // Sin cierre al tocar fuera: cancelaría la descarga sin querer
        onDismissRequest = {},
        title = { Text(if (preparing) "Guardando una copia…" else "Descargando…") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (preparing) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                } else {
                    LinearProgressIndicator(
                        progress = { progress / 100f },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("$progress %", style = MaterialTheme.typography.titleMedium)
                }
            }
        },
        confirmButton = { TextButton(onClick = onCancel) { Text("Cancelar") } }
    )
}

@Composable
fun UpdateReadyDialog(onInstall: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Lista para instalar") },
        text = {
            Text(
                "Android te pedirá confirmación. Tus datos se conservan.",
                style = MaterialTheme.typography.bodyLarge
            )
        },
        confirmButton = { Button(onClick = onInstall) { Text("Instalar") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Ahora no") } }
    )
}

/** [onChooseFolder] no nulo = el fallo se arregla eligiendo la carpeta de copias */
@Composable
fun UpdateErrorDialog(message: String, onChooseFolder: (() -> Unit)?, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (onChooseFolder != null) "Falta la carpeta de copias" else "No se pudo actualizar") },
        text = { Text(message, style = MaterialTheme.typography.bodyLarge) },
        confirmButton = {
            if (onChooseFolder != null) Button(onClick = onChooseFolder) { Text("Elegir carpeta") }
            else TextButton(onClick = onDismiss) { Text("Cerrar") }
        },
        dismissButton = {
            if (onChooseFolder != null) TextButton(onClick = onDismiss) { Text("Ahora no") }
        }
    )
}
