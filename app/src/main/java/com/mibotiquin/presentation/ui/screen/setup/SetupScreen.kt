package com.mibotiquin.presentation.ui.screen.setup

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mibotiquin.R
import com.mibotiquin.presentation.ui.components.BodyText
import com.mibotiquin.presentation.ui.components.NoteCard
import com.mibotiquin.presentation.ui.components.PillChip
import com.mibotiquin.presentation.ui.components.PrimaryButton
import com.mibotiquin.presentation.ui.components.ReminderPicker
import com.mibotiquin.presentation.ui.components.SecondaryButton
import com.mibotiquin.presentation.ui.components.StepPage
import com.mibotiquin.presentation.ui.screen.home.HomeViewModel

private enum class SetupStep { CAMERA, REMINDERS, FOLDER, NAME }

/**
 * Primera instalación: cámara, avisos, carpeta de copias y nombre del primer botiquín.
 * [onComplete] recibe ese nombre, o null si ya hay botiquín (se restauró una copia).
 */
@Composable
fun SetupScreen(onComplete: (cabinetName: String?) -> Unit, viewModel: HomeViewModel) {
    var step by rememberSaveable { mutableStateOf(SetupStep.CAMERA) }
    val activeCabinet by viewModel.activeCabinet.collectAsStateWithLifecycle()
    val back = { step = SetupStep.entries[step.ordinal - 1] }
    BackHandler(enabled = step != SetupStep.CAMERA, onBack = back)

    // Restaurada una copia (o abierto un botiquín recibido): no hace falta crear otro
    LaunchedEffect(step, activeCabinet) {
        if (step == SetupStep.NAME && activeCabinet != null) onComplete(null)
    }

    when (step) {
        SetupStep.CAMERA -> CameraStep(
            onChoose = {
                viewModel.setUseCamera(it)
                step = SetupStep.REMINDERS
            }
        )
        SetupStep.REMINDERS -> RemindersStep(viewModel, onBack = back, onNext = { step = SetupStep.FOLDER })
        SetupStep.FOLDER -> FolderStep(viewModel, onBack = back, onNext = { step = SetupStep.NAME })
        SetupStep.NAME -> NameStep(viewModel, onBack = back, onDone = { onComplete(it) })
    }
}

@Composable
private fun Progress(step: SetupStep) {
    LinearProgressIndicator(
        progress = { (step.ordinal + 1f) / SetupStep.entries.size },
        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        drawStopIndicator = {},
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun CameraStep(onChoose: (Boolean) -> Unit) {
    StepPage(
        title = "Mi Botiquín",
        onBack = null,
        actions = {
            PrimaryButton("Escanear con la cámara", onClick = { onChoose(true) })
            SecondaryButton("Escribir los datos a mano", onClick = { onChoose(false) })
        }
    ) {
        Progress(SetupStep.CAMERA)
        Image(
            painter = painterResource(R.drawable.ic_launcher_foreground),
            contentDescription = null,
            modifier = Modifier
                .size(120.dp)
                .clip(RoundedCornerShape(32.dp))
                .background(colorResource(R.color.brand_green))
        )
        Text(
            "Lo que tienes en casa y cuándo caduca, sin abrir el cajón.",
            style = MaterialTheme.typography.titleLarge
        )
        BodyText("¿Cómo quieres añadir los productos? Con la cámara, la app lee el código de la caja y busca el nombre. Puedes cambiarlo después en Ajustes.")
    }
}

@Composable
private fun RemindersStep(viewModel: HomeViewModel, onBack: () -> Unit, onNext: () -> Unit) {
    val day by viewModel.notifDayOfMonth.collectAsStateWithLifecycle()
    val hour by viewModel.notifHour.collectAsStateWithLifecycle()
    StepPage(
        title = "¿Cuándo te avisamos?",
        onBack = onBack,
        actions = { PrimaryButton("Continuar", onClick = onNext) }
    ) {
        Progress(SetupStep.REMINDERS)
        BodyText("Una vez al mes te recordamos lo que está caducado o a punto de caducar.")
        ReminderPicker(day, hour, viewModel::setNotifDayOfMonth, viewModel::setNotifHour)
    }
}

@Composable
private fun FolderStep(viewModel: HomeViewModel, onBack: () -> Unit, onNext: () -> Unit) {
    val folder by viewModel.backupFolder.collectAsStateWithLifecycle()
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri -> if (uri != null && viewModel.setBackupFolder(uri)) onNext() }

    StepPage(
        title = "Copias de seguridad",
        onBack = onBack,
        actions = {
            if (folder == null) {
                PrimaryButton("Elegir carpeta", onClick = { launcher.launch(null) })
                SecondaryButton("Ahora no", onClick = onNext)
            } else {
                PrimaryButton("Continuar", onClick = onNext)
                SecondaryButton("Cambiar carpeta", onClick = { launcher.launch(null) })
            }
        }
    ) {
        Progress(SetupStep.FOLDER)
        BodyText("Elige una carpeta y la app guardará ahí una copia cada semana y otra antes de actualizarse. Por ejemplo, una carpeta nueva dentro de Documentos.")
        NoteCard(
            folder?.let { "Carpeta elegida: «$it»" }
                ?: "Sin carpeta no hay copias automáticas y la app no puede actualizarse. Puedes elegirla después en Ajustes."
        )
    }
}

@Composable
private fun NameStep(viewModel: HomeViewModel, onBack: () -> Unit, onDone: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf("Casa") }
    val restoreLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let(viewModel::importCabinet) }
    val finish = { if (name.isNotBlank()) onDone(name.trim()) }

    StepPage(
        title = "Tu primer botiquín",
        onBack = onBack,
        actions = {
            PrimaryButton(
                text = if (name.isBlank()) "Escribe un nombre para empezar" else "Empezar",
                onClick = finish,
                enabled = name.isNotBlank()
            )
            TextButton(
                onClick = { restoreLauncher.launch(arrayOf("application/json")) },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Ya tengo una copia: restaurarla") }
        }
    ) {
        Progress(SetupStep.NAME)
        BodyText("Puedes tener varios: el de casa, el del coche, el de los abuelos…")
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Nombre") },
                textStyle = MaterialTheme.typography.titleLarge,
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(onDone = { finish() }),
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Casa", "Coche", "Trabajo").forEach {
                    PillChip(label = it, selected = name == it, onClick = { name = it })
                }
            }
        }
    }
}
