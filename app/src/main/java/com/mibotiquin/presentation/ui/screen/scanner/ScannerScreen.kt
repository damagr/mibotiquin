package com.mibotiquin.presentation.ui.screen.scanner

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.Pin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mibotiquin.presentation.ui.components.BodyText
import com.mibotiquin.presentation.ui.components.Group
import com.mibotiquin.presentation.ui.components.GroupRow
import com.mibotiquin.presentation.ui.components.MonthYearPickerDialog
import com.mibotiquin.presentation.ui.components.PrimaryButton
import com.mibotiquin.presentation.ui.components.SecondaryButton
import com.mibotiquin.presentation.ui.components.StepPage
import java.util.concurrent.Executors

@Composable
fun ScannerScreen(
    onScanComplete: (cn: String, name: String?, expiryYearMonth: String?, prospectoUrl: String?) -> Unit,
    onBack: () -> Unit,
    viewModel: ScannerViewModel
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val cameraExecutor = remember { Executors.newSingleThreadExecutor() }

    val step by viewModel.step.collectAsStateWithLifecycle()
    val cn by viewModel.cn.collectAsStateWithLifecycle()
    val cimaName by viewModel.cimaName.collectAsStateWithLifecycle()
    val cimaFound by viewModel.cimaFound.collectAsStateWithLifecycle()
    val cimaError by viewModel.cimaError.collectAsStateWithLifecycle()
    val prospectoUrl by viewModel.prospectoUrl.collectAsStateWithLifecycle()
    val dmExpiry by viewModel.dmExpiry.collectAsStateWithLifecycle()
    val dmConfirmed by viewModel.dmConfirmed.collectAsStateWithLifecycle()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                    PackageManager.PERMISSION_GRANTED
        )
    }
    var showPermissionDialog by remember { mutableStateOf(false) }
    var isTorchOn by remember { mutableStateOf(false) }
    var camera by remember { mutableStateOf<androidx.camera.core.Camera?>(null) }
    var showManualExpiryPicker by remember { mutableStateOf(false) }

    // Analyzer CONTINUO: no guarda estado (sin hasDetected) → nada que reiniciar por etapa.
    // El ViewModel decide por etapa qué códigos acepta; un EAN en etapa DataMatrix no para nada.

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        if (!granted) showPermissionDialog = true
    }
    // Sin permiso, las etapas de cámara quedarían en blanco → se sigue el camino manual
    val cameraReady = viewModel.useCamera && hasCameraPermission

    LaunchedEffect(Unit) {
        if (viewModel.useCamera && !hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    DisposableEffect(Unit) {
        onDispose { cameraExecutor.shutdown() }
    }

    // DataMatrix confirmado (lectura o manual) → entregar resultado a Home y volver
    LaunchedEffect(dmConfirmed) {
        if (dmConfirmed) {
            onScanComplete(cn ?: "", cimaName, dmExpiry, prospectoUrl)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {

        // Capa de cámara SOLO en etapas de lectura con permiso y cámara activada
        val showCamera = cameraReady &&
                (step == ScanStep.ReadCn || step == ScanStep.ReadDataMatrix)

        if (showCamera) {
            CameraPreviewLayer(
                lifecycleOwner = lifecycleOwner,
                cameraExecutor = cameraExecutor,
                onBarcode = viewModel::onBarcodeScanned,
                onCameraReady = { camera = it }
            )
            LightStatusBarIcons()
            val readingCode = step == ScanStep.ReadCn
            ScanFrame(square = !readingCode)
            CameraTopBar(
                isTorchOn = isTorchOn,
                onTorchToggle = {
                    isTorchOn = !isTorchOn
                    camera?.cameraControl?.enableTorch(isTorchOn)
                },
                onBack = onBack
            )
            if (readingCode) {
                ScanPanel(
                    title = "Escanea la caja",
                    text = "Apunta al código de barras.",
                    primaryLabel = "Escribir el código",
                    onPrimary = viewModel::onManualCnRequested,
                    secondaryLabel = "Añadir sin código",
                    onSecondary = { onScanComplete("", null, null, null) }
                )
            } else {
                ScanPanel(
                    title = "Ahora, la caducidad",
                    text = "Apunta al código cuadrado de la caja. Si no tiene, elige el mes.",
                    primaryLabel = "Elegir el mes",
                    onPrimary = { showManualExpiryPicker = true }
                )
            }
        }

        // Contenido por etapa (exclusivo: nunca se solapa con la cámara)
        when (step) {
            ScanStep.ChooseInput -> {
                // Sin cámara: pantalla de elección (como la cámara tiene su estado inicial)
                ChooseInputScreen(
                    onEnterCn = viewModel::onManualCnRequested,
                    onManualItem = { onScanComplete("", null, null, null) },
                    onCancel = onBack
                )
            }

            ScanStep.ReadCn -> {
                if (!viewModel.useCamera) {
                    ManualCnScreen(
                        onConfirm = viewModel::onManualCnEntered,
                        onCancel = onBack
                    )
                }
                // si cámara ON: solo la capa de cámara ya pintada
            }

            ScanStep.ManualCn -> {
                ManualCnScreen(
                    onConfirm = viewModel::onManualCnEntered,
                    onCancel = if (cameraReady) viewModel::onRescan else onBack
                )
            }

            ScanStep.ConsultingCima -> {
                LoadingScreen(onCancel = onBack)
            }

            ScanStep.CnResult -> {
                CnResultScreen(
                    cn = cn,
                    cimaName = cimaName,
                    cimaFound = cimaFound,
                    cimaError = cimaError,
                    onContinue = {
                        if (!cameraReady || !viewModel.onContinueAfterCima()) {
                            // Cámara OFF o sin permiso → formulario directo con nombre CIMA
                            onScanComplete(cn ?: "", cimaName, null, prospectoUrl)
                        }
                        // cámara ON → el VM ya pasó a DataMatrix
                    },
                    usesCamera = cameraReady,
                    onManualProduct = {
                        onScanComplete(cn ?: "", null, null, null)
                    },
                    onRetry = viewModel::onRetryCima,
                    onRescan = if (viewModel.useCamera && !cameraReady) {
                        viewModel::onManualCnRequested
                    } else {
                        viewModel::onRescan
                    },
                    onCancel = onBack
                )
            }

            ScanStep.ReadDataMatrix -> Unit // solo capa de cámara ya pintada
        }
    }

    // Diálogo: permiso de cámara denegado
    if (showPermissionDialog) {
        AlertDialog(
            onDismissRequest = {
                showPermissionDialog = false
                viewModel.onManualCnRequested()
            },
            title = { Text("Falta el permiso de cámara") },
            text = { Text("Sin él no se puede escanear, pero puedes escribir el código de la caja.") },
            confirmButton = {
                Button(onClick = {
                    showPermissionDialog = false
                    permissionLauncher.launch(Manifest.permission.CAMERA)
                }) { Text("Dar permiso") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showPermissionDialog = false
                    viewModel.onManualCnRequested()
                }) { Text("Escribir el código") }
            }
        )
    }

    // Picker de caducidad manual (MM/AAAA) — fallo/salto del DataMatrix
    if (showManualExpiryPicker) {
        MonthYearPickerDialog(
            onConfirm = { ym ->
                showManualExpiryPicker = false
                viewModel.onManualExpiry(ym.year, ym.monthValue)
            },
            onDismiss = { showManualExpiryPicker = false }
        )
    }
}

// ---- Componentes ----

@Composable
private fun CameraPreviewLayer(
    lifecycleOwner: androidx.lifecycle.LifecycleOwner,
    cameraExecutor: java.util.concurrent.Executor,
    onBarcode: (String, Boolean) -> Unit,
    onCameraReady: (androidx.camera.core.Camera?) -> Unit
) {
    val context = LocalContext.current
    val analyzer = remember { BarcodeAnalyzer(onBarcodeDetected = onBarcode) }

    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { ctx ->
            val previewView = PreviewView(ctx)
            val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
            cameraProviderFuture.addListener({
                val cameraProvider = cameraProviderFuture.get()
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                    .also { it.setAnalyzer(cameraExecutor, analyzer) }

                cameraProvider.unbindAll()
                onCameraReady(
                    cameraProvider.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        preview,
                        analysis
                    )
                )
            }, ContextCompat.getMainExecutor(ctx))
            previewView
        }
    )
}

/** Hora y batería en blanco mientras se ve la cámara; al salir, como estuvieran */
@Composable
private fun LightStatusBarIcons() {
    val view = LocalView.current
    DisposableEffect(view) {
        val controller = view.context.findActivity()?.window
            ?.let { WindowCompat.getInsetsController(it, view) }
        val previous = controller?.isAppearanceLightStatusBars
        controller?.isAppearanceLightStatusBars = false
        onDispose { if (previous != null) controller.isAppearanceLightStatusBars = previous }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/** Marco de lectura con el resto de la imagen oscurecido: apaisado para barras, cuadrado para DataMatrix */
@Composable
private fun ScanFrame(square: Boolean) {
    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    ) {
        val frame = if (square) Size(200.dp.toPx(), 200.dp.toPx()) else Size(300.dp.toPx(), 170.dp.toPx())
        // Algo por encima del centro: abajo está el panel
        val origin = Offset((size.width - frame.width) / 2, size.height * 0.38f - frame.height / 2)
        val radius = CornerRadius(24.dp.toPx())
        drawRect(Color.Black.copy(alpha = 0.5f))
        drawRoundRect(Color.Transparent, origin, frame, radius, blendMode = BlendMode.Clear)
        drawRoundRect(Color.White, origin, frame, radius, style = Stroke(3.dp.toPx()))
    }
}

@Composable
private fun CameraTopBar(isTorchOn: Boolean, onTorchToggle: () -> Unit, onBack: () -> Unit) {
    // Fondo oscuro propio: sobre la imagen de la cámara el icono solo no siempre se ve
    val colors = IconButtonDefaults.iconButtonColors(
        containerColor = Color.Black.copy(alpha = 0.45f),
        contentColor = Color.White
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        IconButton(onClick = onBack, colors = colors) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Atrás")
        }
        IconButton(onClick = onTorchToggle, colors = colors) {
            Icon(
                imageVector = if (isTorchOn) Icons.Filled.FlashOn else Icons.Filled.FlashOff,
                contentDescription = if (isTorchOn) "Apagar linterna" else "Encender linterna"
            )
        }
    }
}

/** Panel inferior del escáner: qué hay que hacer y la salida si no se puede escanear */
@Composable
private fun BoxScope.ScanPanel(
    title: String,
    text: String,
    primaryLabel: String,
    onPrimary: () -> Unit,
    secondaryLabel: String? = null,
    onSecondary: () -> Unit = {}
) {
    Surface(
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(title, style = MaterialTheme.typography.headlineSmall)
            BodyText(text, modifier = Modifier.padding(bottom = 8.dp))
            SecondaryButton(primaryLabel, onClick = onPrimary)
            if (secondaryLabel != null) {
                TextButton(onClick = onSecondary, modifier = Modifier.fillMaxWidth()) {
                    Text(secondaryLabel)
                }
            }
        }
    }
}

@Composable
private fun LoadingScreen(onCancel: () -> Unit) {
    StepPage(title = "Buscando el nombre…", onBack = onCancel, actions = {}) {
        BodyText("Consultando CIMA, la base de datos oficial de medicamentos.")
        CircularProgressIndicator(modifier = Modifier.padding(top = 16.dp))
    }
}

@Composable
private fun ChooseInputScreen(
    onEnterCn: () -> Unit,
    onManualItem: () -> Unit,
    onCancel: () -> Unit
) {
    StepPage(title = "Añadir producto", onBack = onCancel, actions = {}) {
        Group {
            GroupRow(
                title = "Escribir el código",
                subtitle = "Medicamentos: buscamos el nombre por ti",
                icon = Icons.Filled.Pin,
                onClick = onEnterCn
            )
            GroupRow(
                title = "Añadir sin código",
                subtitle = "Vendas, tiritas, termómetro…",
                icon = Icons.Filled.Edit,
                onClick = onManualItem
            )
        }
    }
}

@Composable
private fun ManualCnScreen(
    onConfirm: (String) -> Unit,
    onCancel: () -> Unit
) {
    var input by rememberSaveable { mutableStateOf("") }
    val valid = input.length == 6
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }

    StepPage(
        title = "Escribe el código",
        onBack = onCancel,
        actions = {
            PrimaryButton(
                text = when (val missing = 6 - input.length) {
                    0 -> "Buscar"
                    6 -> "Escribe las 6 cifras"
                    1 -> "Falta 1 cifra"
                    else -> "Faltan $missing cifras"
                },
                onClick = { onConfirm(input) },
                enabled = valid
            )
        }
    ) {
        BodyText("Es el Código Nacional: las 6 cifras que siguen a «C.N.» en la caja.")
        OutlinedTextField(
            value = input,
            onValueChange = { text -> if (text.length <= 6 && text.all { it in '0'..'9' }) input = text },
            label = { Text("Código Nacional") },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Number,
                imeAction = ImeAction.Search
            ),
            keyboardActions = KeyboardActions(onSearch = { if (valid) onConfirm(input) }),
            singleLine = true,
            textStyle = MaterialTheme.typography.headlineMedium.copy(letterSpacing = 4.sp),
            modifier = Modifier.fillMaxWidth().focusRequester(focus)
        )
    }
}

@Composable
private fun CnResultScreen(
    cn: String?,
    cimaName: String?,
    cimaFound: Boolean,
    cimaError: Boolean,
    usesCamera: Boolean,
    onContinue: () -> Unit,
    onManualProduct: () -> Unit,
    onRetry: () -> Unit,
    onRescan: () -> Unit,
    onCancel: () -> Unit
) {
    val otherCode = if (usesCamera) "Escanear otra vez" else "Escribir otro código"
    StepPage(
        title = when {
            cimaFound -> "¿Es este?"
            cimaError -> "Sin conexión con CIMA"
            else -> "No lo encontramos"
        },
        onBack = onCancel,
        actions = {
            when {
                cimaFound -> PrimaryButton("Sí, continuar", onClick = onContinue)
                cimaError -> {
                    PrimaryButton("Reintentar", onClick = onRetry)
                    SecondaryButton("Escribir el nombre a mano", onClick = onManualProduct)
                }
                else -> PrimaryButton("Escribir el nombre a mano", onClick = onManualProduct)
            }
            TextButton(onClick = onRescan, modifier = Modifier.fillMaxWidth()) { Text(otherCode) }
        }
    ) {
        if (cimaFound) {
            Group {
                GroupRow(
                    title = cimaName.orEmpty(),
                    subtitle = "Código ${cn.orEmpty()}",
                    icon = Icons.Filled.Medication
                )
            }
        } else {
            BodyText(
                if (cimaError) "Comprueba la conexión y reinténtalo. También puedes seguir y escribir el nombre: el código ${cn.orEmpty()} se guarda igual."
                else "El código ${cn.orEmpty()} no está en CIMA, la base de datos oficial de medicamentos. Puedes escribir el nombre tú."
            )
        }
    }
}
