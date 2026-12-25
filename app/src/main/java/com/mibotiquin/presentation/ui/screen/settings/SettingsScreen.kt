package com.mibotiquin.presentation.ui.screen.settings

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mibotiquin.BuildConfig
import com.mibotiquin.data.transfer.LocalTransfer
import com.mibotiquin.domain.model.Category
import com.mibotiquin.presentation.ui.components.BodyText
import com.mibotiquin.presentation.ui.components.ConfirmDeleteDialog
import com.mibotiquin.presentation.ui.components.Group
import com.mibotiquin.presentation.ui.components.GroupRow
import com.mibotiquin.presentation.ui.components.NameDialog
import com.mibotiquin.presentation.ui.components.NoteCard
import com.mibotiquin.presentation.ui.components.PillChip
import com.mibotiquin.presentation.ui.components.ReminderPicker
import com.mibotiquin.presentation.ui.components.ScreenHeader
import com.mibotiquin.presentation.ui.screen.home.HomeViewModel
import com.mibotiquin.ui.UpdateState
import kotlinx.coroutines.launch

/** Apartados de Ajustes; [parent] es adónde vuelve "atrás" (null = menú) */
enum class SettingsSection(val title: String, val parent: SettingsSection? = null) {
    CABINETS("Botiquines"),
    FAMILIES("Familias"),
    REMINDERS("Avisos de caducidad"),
    SHARE("Compartir"),
    SEND("Enviar a otro móvil", SHARE),
    RECEIVE("Recibir de otro móvil", SHARE),
    BACKUP("Copias de seguridad"),
    HELP("Cómo funciona")
}

/**
 * Ajustes: menú y apartados. [initialSection] abre un apartado directamente (desde Inicio o
 * desde un aviso); en ese caso "atrás" sale de Ajustes en vez de pasar por el menú.
 */
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    viewModel: HomeViewModel,
    transferViewModel: LocalTransferViewModel,
    initialSection: SettingsSection? = null
) {
    val context = LocalContext.current
    var section by rememberSaveable { mutableStateOf(initialSection) }
    val goBack = {
        if (section == initialSection) onBack() else section = section?.parent
    }
    BackHandler(onBack = goBack)

    // Resultado de una transferencia directa: aviso y vuelta a Compartir
    val transferResult by transferViewModel.transferResult.collectAsStateWithLifecycle()
    LaunchedEffect(transferResult) {
        transferResult?.let { result ->
            val message = when (result) {
                is LocalTransfer.TransferResult.Sent -> "Enviado a ${result.deviceName}"
                is LocalTransfer.TransferResult.Received ->
                    "${result.description} recibido (${result.productCount} productos)"
                is LocalTransfer.TransferResult.RejectedOlderLocal ->
                    "No se ha importado: tu versión es más reciente"
                is LocalTransfer.TransferResult.Error -> result.message
            }
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
            if (result !is LocalTransfer.TransferResult.Error) section = SettingsSection.SHARE
            transferViewModel.consumeResult()
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let(viewModel::importCabinet) }
    val onImport = { importLauncher.launch(arrayOf("application/json")) }

    Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
        ScreenHeader(title = section?.title ?: "Ajustes", onBack = goBack)
        // key: cada apartado empieza arriba, sin heredar el desplazamiento del anterior
        key(section) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 16.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                when (section) {
                    null -> Menu(viewModel, onOpen = { section = it })
                    SettingsSection.CABINETS -> Cabinets(viewModel)
                    SettingsSection.FAMILIES -> Families(viewModel)
                    SettingsSection.REMINDERS -> Reminders(viewModel)
                    SettingsSection.SHARE -> Share(viewModel, onImport, onOpen = { section = it })
                    SettingsSection.SEND -> Send(viewModel, transferViewModel)
                    SettingsSection.RECEIVE -> Receive(transferViewModel)
                    SettingsSection.BACKUP -> Backups(viewModel, onImport)
                    SettingsSection.HELP -> Help()
                }
            }
        }
    }
}

@Composable
private fun Menu(viewModel: HomeViewModel, onOpen: (SettingsSection) -> Unit) {
    val activeCabinet by viewModel.activeCabinet.collectAsStateWithLifecycle()
    val cabinets by viewModel.cabinets.collectAsStateWithLifecycle()
    val categories by viewModel.allCategories.collectAsStateWithLifecycle()
    val useCamera by viewModel.useCamera.collectAsStateWithLifecycle()
    val day by viewModel.notifDayOfMonth.collectAsStateWithLifecycle()
    val hour by viewModel.notifHour.collectAsStateWithLifecycle()
    val backupFolder by viewModel.backupFolder.collectAsStateWithLifecycle()
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()

    Group("Tu botiquín") {
        GroupRow(
            title = SettingsSection.CABINETS.title,
            subtitle = activeCabinet?.name?.let { name ->
                if (cabinets.size > 1) "$name y ${cabinets.size - 1} más" else name
            },
            icon = Icons.Filled.Inventory2,
            onClick = { onOpen(SettingsSection.CABINETS) }
        )
        GroupRow(
            title = SettingsSection.FAMILIES.title,
            subtitle = categories.joinToString { it.displayName },
            icon = Icons.Filled.LocalOffer,
            onClick = { onOpen(SettingsSection.FAMILIES) }
        )
    }
    Group("Avisos y cámara") {
        GroupRow(
            title = SettingsSection.REMINDERS.title,
            subtitle = "El día $day de cada mes, a las %02d:00".format(hour),
            icon = Icons.Filled.Notifications,
            onClick = { onOpen(SettingsSection.REMINDERS) }
        )
        GroupRow(
            title = "Escanear con la cámara",
            subtitle = if (useCamera) "Lee el código de la caja" else "Escribes los datos a mano",
            icon = Icons.Filled.PhotoCamera,
            rowModifier = Modifier.toggleable(
                value = useCamera,
                role = Role.Switch,
                onValueChange = viewModel::setUseCamera
            ),
            trailing = { Switch(checked = useCamera, onCheckedChange = null) }
        )
    }
    Group("Tus datos") {
        GroupRow(
            title = SettingsSection.SHARE.title,
            subtitle = "Con otro móvil o con un fichero",
            icon = Icons.Filled.Share,
            onClick = { onOpen(SettingsSection.SHARE) }
        )
        GroupRow(
            title = SettingsSection.BACKUP.title,
            subtitle = backupFolder?.let { "Cada semana en «$it»" } ?: "Desactivadas: falta elegir carpeta",
            icon = Icons.Filled.Backup,
            onClick = { onOpen(SettingsSection.BACKUP) }
        )
    }
    Group("La app") {
        GroupRow(
            title = SettingsSection.HELP.title,
            icon = Icons.AutoMirrored.Filled.HelpOutline,
            onClick = { onOpen(SettingsSection.HELP) }
        )
        val checking = updateState is UpdateState.Checking
        GroupRow(
            title = if (checking) "Buscando…" else "Buscar actualizaciones",
            subtitle = "Tienes la versión ${BuildConfig.VERSION_NAME}",
            icon = Icons.Filled.SystemUpdate,
            onClick = { if (!checking) viewModel.checkForUpdate(userInitiated = true) }
        )
    }
}

@Composable
private fun Cabinets(viewModel: HomeViewModel) {
    val cabinets by viewModel.cabinets.collectAsStateWithLifecycle()
    val activeCabinet by viewModel.activeCabinet.collectAsStateWithLifecycle()

    BodyText("El que elijas es el que ves en Inicio.")
    Group {
        cabinets.forEach { cabinet ->
            val active = cabinet.id == activeCabinet?.id
            GroupRow(
                title = cabinet.name,
                subtitle = if (active) "En uso" else null,
                rowModifier = Modifier.selectable(
                    selected = active,
                    role = Role.RadioButton,
                    onClick = { viewModel.selectCabinet(cabinet.id) }
                ),
                leading = { RadioButton(selected = active, onClick = null) },
                trailing = {
                    IconButton(onClick = { viewModel.onRequestDeleteCabinet(cabinet) }) {
                        Icon(
                            Icons.Filled.DeleteOutline,
                            contentDescription = "Eliminar ${cabinet.name}",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            )
        }
        GroupRow(
            title = "Nuevo botiquín",
            icon = Icons.Filled.Add,
            onClick = { viewModel.onShowCreateCabinet(true) },
            trailing = {}
        )
    }
}

@Composable
private fun Families(viewModel: HomeViewModel) {
    val categories by viewModel.allCategories.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var creating by rememberSaveable { mutableStateOf(false) }
    // Se guarda el id: la familia puede cambiar mientras el diálogo está abierto
    var renamingId by rememberSaveable { mutableStateOf<String?>(null) }
    var deletingId by rememberSaveable { mutableStateOf<String?>(null) }
    val custom = categories.filterIsInstance<Category.CustomCategory>()

    BodyText("Agrupan los productos en Inicio.")
    Group {
        GroupRow(title = Category.Medicamentos.displayName, subtitle = "Viene con la app")
        custom.forEach { family ->
            GroupRow(
                title = family.displayName,
                trailing = {
                    Row {
                        IconButton(onClick = { renamingId = family.id }) {
                            Icon(
                                Icons.Filled.Edit,
                                contentDescription = "Cambiar el nombre de ${family.displayName}",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(onClick = { deletingId = family.id }) {
                            Icon(
                                Icons.Filled.DeleteOutline,
                                contentDescription = "Eliminar ${family.displayName}",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            )
        }
        GroupRow(
            title = "Nueva familia",
            icon = Icons.Filled.Add,
            onClick = { creating = true },
            trailing = {}
        )
    }

    if (creating) {
        NameDialog(
            title = "Nueva familia",
            label = "Nombre (Curas, Niños…)",
            confirmLabel = "Crear",
            onConfirm = {
                viewModel.addCustomCategoryQuick(it)
                creating = false
            },
            onDismiss = { creating = false }
        )
    }
    custom.firstOrNull { it.id == renamingId }?.let { family ->
        NameDialog(
            title = "Cambiar nombre",
            label = "Nombre de la familia",
            confirmLabel = "Guardar",
            initial = family.displayName,
            onConfirm = { name ->
                scope.launch { viewModel.renameCustomCategory(family.id, name) }
                renamingId = null
            },
            onDismiss = { renamingId = null }
        )
    }
    custom.firstOrNull { it.id == deletingId }?.let { family ->
        ConfirmDeleteDialog(
            title = "Eliminar familia",
            text = "¿Eliminar «${family.displayName}»? Sus productos no se borran: pasan a Medicamentos.",
            onConfirm = {
                scope.launch { viewModel.deleteCustomCategory(family.id) }
                deletingId = null
            },
            onDismiss = { deletingId = null }
        )
    }
}

@Composable
private fun Reminders(viewModel: HomeViewModel) {
    val context = LocalContext.current
    val day by viewModel.notifDayOfMonth.collectAsStateWithLifecycle()
    val hour by viewModel.notifHour.collectAsStateWithLifecycle()
    var allowed by remember {
        mutableStateOf(NotificationManagerCompat.from(context).areNotificationsEnabled())
    }
    val settingsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { allowed = NotificationManagerCompat.from(context).areNotificationsEnabled() }

    if (!allowed) {
        NoteCard(
            text = "Las notificaciones están desactivadas en el móvil: no te llegará ningún aviso.",
            warning = true,
            actionLabel = "Activar notificaciones",
            onAction = {
                settingsLauncher.launch(
                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                )
            }
        )
    }
    BodyText("Te recordamos cada mes lo que está caducado o a punto. Si algo empeora, te avisamos sin esperar a ese día.")
    ReminderPicker(
        day = day,
        hour = hour,
        onDay = viewModel::setNotifDayOfMonth,
        onHour = viewModel::setNotifHour
    )
}

@Composable
private fun Share(viewModel: HomeViewModel, onImport: () -> Unit, onOpen: (SettingsSection) -> Unit) {
    val name = viewModel.activeCabinet.collectAsStateWithLifecycle().value?.name ?: "tu botiquín"
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> uri?.let(viewModel::shareCabinet) }

    Group("De móvil a móvil") {
        GroupRow(
            title = SettingsSection.SEND.title,
            subtitle = "Los dos en la misma WiFi",
            icon = Icons.AutoMirrored.Filled.Send,
            onClick = { onOpen(SettingsSection.SEND) }
        )
        GroupRow(
            title = SettingsSection.RECEIVE.title,
            subtitle = "Ábrelo aquí antes de enviar desde el otro",
            icon = Icons.Filled.Download,
            onClick = { onOpen(SettingsSection.RECEIVE) }
        )
    }
    Group("Con quien está lejos") {
        GroupRow(
            title = "Compartir «$name»",
            subtitle = "Por WhatsApp, correo, Drive…",
            icon = Icons.Filled.Share,
            onClick = viewModel::shareCabinetDirect
        )
        GroupRow(
            title = "Guardar «$name» en un fichero",
            icon = Icons.Filled.Upload,
            onClick = { exportLauncher.launch("botiquin.json") }
        )
        GroupRow(
            title = "Abrir un botiquín recibido",
            subtitle = "Elige el fichero que te han pasado",
            icon = Icons.Filled.FolderOpen,
            onClick = onImport
        )
    }
}

@Composable
private fun Send(viewModel: HomeViewModel, transferViewModel: LocalTransferViewModel) {
    val activeCabinet by viewModel.activeCabinet.collectAsStateWithLifecycle()
    val devices by transferViewModel.devices.collectAsStateWithLifecycle()
    val searching by transferViewModel.searching.collectAsStateWithLifecycle()
    val sending by transferViewModel.sending.collectAsStateWithLifecycle()
    var what by rememberSaveable { mutableStateOf(TransferWhat.CABINET) }

    DisposableEffect(Unit) {
        transferViewModel.startDiscovery()
        onDispose { transferViewModel.stopDiscovery() }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("¿Qué envías?", style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PillChip(
                label = activeCabinet?.name ?: "Este botiquín",
                selected = what == TransferWhat.CABINET,
                onClick = { what = TransferWhat.CABINET },
                modifier = Modifier.weight(1f, fill = false)
            )
            PillChip(
                label = "Todos",
                selected = what == TransferWhat.BACKUP,
                onClick = { what = TransferWhat.BACKUP }
            )
        }
    }
    Group("¿A qué móvil?") {
        if (sending) {
            WaitingRow("Enviando…")
        } else {
            devices.forEach { device ->
                GroupRow(
                    title = device.name,
                    icon = Icons.Filled.Smartphone,
                    onClick = { transferViewModel.sendTo(device, what, activeCabinet?.id) }
                )
            }
            if (searching) {
                WaitingRow(if (devices.isEmpty()) "Buscando móviles…" else "Buscando más…")
            } else {
                GroupRow(title = "Buscar otra vez", onClick = transferViewModel::startDiscovery)
            }
        }
    }
    NoteCard("En el otro móvil abre Ajustes, Compartir, «${SettingsSection.RECEIVE.title}». $SAME_NETWORK")
}

@Composable
private fun Receive(transferViewModel: LocalTransferViewModel) {
    val view = LocalView.current
    DisposableEffect(Unit) {
        transferViewModel.startReceiving()
        // Si la pantalla se apaga, el envío se corta
        view.keepScreenOn = true
        onDispose {
            view.keepScreenOn = false
            transferViewModel.stopReceiving()
        }
    }
    Group { WaitingRow("Esperando al otro móvil…") }
    NoteCard("En el otro móvil abre Ajustes, Compartir, «${SettingsSection.SEND.title}» y elige este. $SAME_NETWORK")
}

private const val SAME_NETWORK =
    "Los dos tienen que estar en la misma WiFi; si no hay, activa el punto de acceso en uno y conecta el otro a él."

@Composable
private fun WaitingRow(text: String) {
    GroupRow(
        title = text,
        trailing = { CircularProgressIndicator(strokeWidth = 3.dp, modifier = Modifier.size(24.dp)) }
    )
}

@Composable
private fun Backups(viewModel: HomeViewModel, onRestore: () -> Unit) {
    val folder by viewModel.backupFolder.collectAsStateWithLifecycle()
    val folderLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri -> uri?.let(viewModel::setBackupFolder) }
    val saveLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> uri?.let(viewModel::exportBackup) }

    BodyText("Guardan todos tus botiquines. Sirven para recuperarlos o para pasarlos a un móvil nuevo.")
    if (folder == null) {
        NoteCard(
            text = "Sin carpeta no se hacen copias automáticas y la app no puede actualizarse.",
            warning = true
        )
    }
    Group("Automáticas") {
        GroupRow(
            title = if (folder == null) "Elegir carpeta" else "Carpeta «$folder»",
            subtitle = if (folder == null) "Donde se guardarán" else "Cada semana y antes de actualizar. Toca para cambiarla",
            icon = Icons.Filled.FolderOpen,
            onClick = { folderLauncher.launch(null) }
        )
    }
    Group("A mano") {
        GroupRow(
            title = "Guardar una copia ahora",
            icon = Icons.Filled.Upload,
            onClick = { saveLauncher.launch("mibotiquin_backup.json") }
        )
        GroupRow(
            title = "Restaurar una copia",
            subtitle = "Elige el fichero guardado",
            icon = Icons.Filled.Restore,
            onClick = onRestore
        )
    }
}

@Composable
private fun Help() {
    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        HelpItem(
            "Añadir productos",
            "Toca «Añadir» y escanea el código de barras: la app busca el nombre. Después lee la caducidad del código cuadrado, o eliges el mes a mano."
        )
        HelpItem(
            "Colores",
            "Rojo es caducado. Ámbar, que caduca en tres meses o menos. Gris, que no hay prisa."
        )
        HelpItem(
            "Reponer",
            "Cuando un producto llega a cero queda como agotado. Al comprar otro, toca «Reponer» y elige la caducidad de la caja nueva."
        )
        HelpItem(
            "Avisos",
            "Llegan el día y la hora que elijas, y siempre que algo empeore. «Silenciar aviso» calla un producto hasta que empeore. Si no te llegan, excluye la app de la optimización de batería."
        )
        HelpItem(
            "Accesos rápidos",
            "Mantén pulsado el icono de la app para añadir un producto o ver lo que hay por revisar."
        )
        HelpItem(
            "Compartir",
            "En la misma WiFi, un móvil envía y el otro recibe. Para alguien que está lejos, comparte el botiquín por WhatsApp o correo."
        )
        HelpItem(
            "Copias de seguridad",
            "Con una carpeta elegida se guarda una copia cada semana y otra antes de cada actualización."
        )
    }
}

@Composable
private fun HelpItem(title: String, text: String) {
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = MaterialTheme.typography.titleLarge)
        BodyText(text)
    }
}
