package com.gramm.app.features.scanner

import android.Manifest
import android.content.pm.PackageManager
import android.view.MotionEvent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.gramm.app.R
import com.gramm.app.domain.model.PreparationState
import com.gramm.app.presentation.components.GrammSurfaceCard
import com.gramm.app.presentation.viewmodel.GrammViewModel
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

private enum class ScannerCameraState {
    STARTING,
    SCANNING,
    ERROR
}

@OptIn(ExperimentalGetImage::class)
@Composable
fun BarcodeScannerScreen(
    viewModel: GrammViewModel,
    targetMealId: Long,
    onBack: () -> Unit,
    onOpenSearchByName: () -> Unit = onBack
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val barcodeState by viewModel.barcodeState.collectAsState()
    val appSettings by viewModel.appSettings.collectAsState()
    val isRu = appSettings.languageTag == "ru"

    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    var cameraState by remember { mutableStateOf(ScannerCameraState.STARTING) }
    var cameraErrorText by remember { mutableStateOf<String?>(null) }
    var torchEnabled by remember { mutableStateOf(false) }
    var hasFlashUnit by remember { mutableStateOf(false) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }

    // Single-flight atomic lock prevents repeated triggers while processing or viewing a result
    val scanLock = remember { AtomicBoolean(false) }

    var manualBarcode by remember { mutableStateOf("") }
    var gramsText by remember { mutableStateOf("100") }
    var showCreateCustomDialog by remember { mutableStateOf(false) }
    var showQuickAddDialog by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPermission = granted
    }

    LaunchedEffect(Unit) {
        viewModel.resetBarcodeState()
        scanLock.set(false)
        if (!hasPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    LaunchedEffect(barcodeState.foundFood) {
        barcodeState.foundFood?.let {
            gramsText = it.defaultServingGrams.toInt().coerceAtLeast(10).toString()
        }
    }

    fun triggerRescan() {
        viewModel.resetBarcodeState()
        manualBarcode = ""
        scanLock.set(false)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                    Text(
                        text = stringResource(R.string.scanner_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (hasPermission && hasFlashUnit) {
                    IconButton(
                        onClick = {
                            val next = !torchEnabled
                            torchEnabled = next
                            runCatching { boundCamera?.cameraControl?.enableTorch(next) }
                        }
                    ) {
                        Icon(
                            imageVector = if (torchEnabled) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff,
                            contentDescription = stringResource(R.string.scanner_torch),
                            tint = if (torchEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Camera Viewfinder Card
            if (hasPermission) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(310.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(Color.Black)
                ) {
                    val cameraExecutor = remember { Executors.newSingleThreadExecutor() }
                    val scannerOptions = remember {
                        BarcodeScannerOptions.Builder()
                            .setBarcodeFormats(
                                Barcode.FORMAT_EAN_13,
                                Barcode.FORMAT_EAN_8,
                                Barcode.FORMAT_UPC_A,
                                Barcode.FORMAT_UPC_E,
                                Barcode.FORMAT_CODE_128
                            )
                            .build()
                    }
                    val barcodeScanner = remember { BarcodeScanning.getClient(scannerOptions) }
                    var providerRef by remember { mutableStateOf<ProcessCameraProvider?>(null) }

                    DisposableEffect(Unit) {
                        onDispose {
                            runCatching { boundCamera?.cameraControl?.enableTorch(false) }
                            runCatching { providerRef?.unbindAll() }
                            runCatching { barcodeScanner.close() }
                            runCatching { cameraExecutor.shutdown() }
                        }
                    }

                    AndroidView(
                        factory = { ctx ->
                            val previewView = PreviewView(ctx).apply {
                                implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                                scaleType = PreviewView.ScaleType.FILL_CENTER
                            }

                            previewView.setOnTouchListener { view, event ->
                                if (event.action == MotionEvent.ACTION_UP) {
                                    val cam = boundCamera
                                    if (cam != null) {
                                        val point = previewView.meteringPointFactory.createPoint(event.x, event.y)
                                        val action = FocusMeteringAction.Builder(point, FocusMeteringAction.FLAG_AF)
                                            .setAutoCancelDuration(3, TimeUnit.SECONDS)
                                            .build()
                                        runCatching { cam.cameraControl.startFocusAndMetering(action) }
                                    }
                                    view.performClick()
                                }
                                true
                            }

                            val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                            cameraProviderFuture.addListener({
                                runCatching {
                                    val cameraProvider = cameraProviderFuture.get()
                                    providerRef = cameraProvider
                                    val preview = Preview.Builder().build().also {
                                        it.setSurfaceProvider(previewView.surfaceProvider)
                                    }
                                    val analysis = ImageAnalysis.Builder()
                                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                        .build()

                                    analysis.setAnalyzer(cameraExecutor) { imageProxy ->
                                        val mediaImage = imageProxy.image
                                        if (mediaImage == null || scanLock.get()) {
                                            imageProxy.close()
                                            return@setAnalyzer
                                        }
                                        val inputImage = InputImage.fromMediaImage(
                                            mediaImage,
                                            imageProxy.imageInfo.rotationDegrees
                                        )
                                        barcodeScanner.process(inputImage)
                                            .addOnSuccessListener { barcodes ->
                                                val raw = barcodes.firstNotNullOfOrNull { it.rawValue?.trim() }
                                                if (!raw.isNullOrEmpty() && scanLock.compareAndSet(false, true)) {
                                                    ContextCompat.getMainExecutor(ctx).execute {
                                                        manualBarcode = raw
                                                        viewModel.lookupBarcode(raw)
                                                    }
                                                }
                                            }
                                            .addOnCompleteListener {
                                                imageProxy.close()
                                            }
                                    }

                                    cameraProvider.unbindAll()
                                    val cam = cameraProvider.bindToLifecycle(
                                        lifecycleOwner,
                                        CameraSelector.DEFAULT_BACK_CAMERA,
                                        preview,
                                        analysis
                                    )
                                    boundCamera = cam
                                    hasFlashUnit = cam.cameraInfo.hasFlashUnit()
                                    cameraState = ScannerCameraState.SCANNING
                                }.onFailure { err ->
                                    cameraState = ScannerCameraState.ERROR
                                    cameraErrorText = err.localizedMessage
                                }
                            }, ContextCompat.getMainExecutor(ctx))
                            previewView
                        },
                        modifier = Modifier.fillMaxSize()
                    )

                    // Reticle overlay
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .width(240.dp)
                            .height(140.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.Transparent)
                    ) {
                        Surface(
                            modifier = Modifier.fillMaxSize(),
                            color = Color.Transparent,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(
                                width = 2.dp,
                                color = when {
                                    barcodeState.foundFood != null -> Color(0xFF4CAF50)
                                    barcodeState.isLoading -> MaterialTheme.colorScheme.primary
                                    else -> Color.White.copy(alpha = 0.85f)
                                }
                            )
                        ) {}
                    }

                    // Live status pill at bottom of viewfinder
                    val statusLabel = when {
                        cameraState == ScannerCameraState.STARTING -> stringResource(R.string.scanner_state_starting)
                        cameraState == ScannerCameraState.ERROR -> stringResource(R.string.scanner_state_error)
                        barcodeState.isLoading -> stringResource(R.string.scanner_state_searching)
                        barcodeState.foundFood != null -> stringResource(R.string.scanner_state_found)
                        barcodeState.notFound -> stringResource(R.string.scanner_state_not_found)
                        else -> stringResource(R.string.scanner_state_scanning)
                    }
                    Surface(
                        color = Color.Black.copy(alpha = 0.68f),
                        shape = CircleShape,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (barcodeState.isLoading || cameraState == ScannerCameraState.STARTING) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp,
                                    color = Color.White
                                )
                            }
                            Text(
                                text = statusLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White
                            )
                        }
                    }
                }
            } else {
                // Camera permission denied / not granted card
                GrammSurfaceCard {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.NoPhotography,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(32.dp)
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = stringResource(R.string.scanner_permission_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = stringResource(R.string.scanner_permission_needed),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Button(
                        onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.scanner_grant_camera))
                    }
                }
            }

            if (cameraState == ScannerCameraState.ERROR && !cameraErrorText.isNullOrBlank()) {
                GrammSurfaceCard {
                    Text(
                        text = "${stringResource(R.string.scanner_state_error)}: $cameraErrorText",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            // Manual barcode entry (always available, preserves leading zeros)
            GrammSurfaceCard {
                Text(
                    text = stringResource(R.string.scanner_manual_hint),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = manualBarcode,
                        onValueChange = { manualBarcode = it.filter { ch -> ch.isDigit() || ch.isLetter() }.take(32) },
                        label = { Text(stringResource(R.string.field_barcode)) },
                        placeholder = { Text("4607065370016") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            if (manualBarcode.isNotBlank()) {
                                scanLock.set(true)
                                viewModel.lookupBarcode(manualBarcode)
                            }
                        },
                        enabled = manualBarcode.isNotBlank() && !barcodeState.isLoading,
                        modifier = Modifier.height(54.dp)
                    ) {
                        Text(stringResource(R.string.action_find))
                    }
                }
            }

            // FOUND PRODUCT CONFIRMATION CARD (never auto-logs silently)
            AnimatedVisibility(visible = barcodeState.foundFood != null) {
                barcodeState.foundFood?.let { food ->
                    val name = if (isRu) food.nameRu else food.nameEn
                    GrammSurfaceCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                if (!food.brandName.isNullOrBlank()) {
                                    Text(
                                        food.brandName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            AssistChip(
                                onClick = {},
                                label = {
                                    Text(
                                        if (barcodeState.fromRemote) "Open Food Facts"
                                        else stringResource(R.string.scanner_source_local)
                                    )
                                }
                            )
                        }

                        Text(
                            text = "${stringResource(R.string.field_barcode)}: ${barcodeState.normalizedCode} (${barcodeState.formatLabel})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Text(
                            text = "${food.caloriesPer100g.toInt()} ${stringResource(R.string.unit_kcal)} • " +
                                "${stringResource(R.string.macro_protein_short)} ${food.proteinPer100g} • " +
                                "${stringResource(R.string.macro_fat_short)} ${food.fatPer100g} • " +
                                "${stringResource(R.string.macro_carbs_short)} ${food.carbsPer100g} / 100${food.defaultUnit}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary
                        )

                        OutlinedTextField(
                            value = gramsText,
                            onValueChange = { gramsText = it.filter { ch -> ch.isDigit() || ch == '.' }.take(5) },
                            label = { Text(stringResource(R.string.field_grams)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { triggerRescan() },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(stringResource(R.string.scanner_rescan))
                            }
                            Button(
                                onClick = {
                                    val g = gramsText.toDoubleOrNull()?.coerceAtLeast(1.0) ?: food.defaultServingGrams
                                    viewModel.logFood(targetMealId, food, g, PreparationState.RAW)
                                    onBack()
                                },
                                modifier = Modifier.weight(1.3f)
                            ) {
                                Text(stringResource(R.string.action_add))
                            }
                        }
                    }
                }
            }

            // NOT FOUND RECOVERY CARD
            AnimatedVisibility(visible = barcodeState.notFound && !barcodeState.isLoading) {
                GrammSurfaceCard {
                    Text(
                        text = stringResource(R.string.scanner_not_found_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${stringResource(R.string.field_barcode)}: ${barcodeState.normalizedCode.ifBlank { barcodeState.lastScannedCode }}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (barcodeState.networkError) {
                        Text(
                            text = stringResource(R.string.scanner_offline_fallback_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else if (!barcodeState.isValidCheckDigit) {
                        Text(
                            text = stringResource(R.string.scanner_check_digit_warning),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { triggerRescan() },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(stringResource(R.string.scanner_rescan))
                        }
                        OutlinedButton(
                            onClick = onOpenSearchByName,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(stringResource(R.string.scanner_search_by_name))
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { showCreateCustomDialog = true },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(stringResource(R.string.scanner_create_product))
                        }
                        OutlinedButton(
                            onClick = { showQuickAddDialog = true },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(stringResource(R.string.scanner_quick_entry))
                        }
                    }
                }
            }
        }
    }

    if (showCreateCustomDialog) {
        CreateScannedProductDialog(
            barcode = barcodeState.normalizedCode.ifBlank { manualBarcode },
            onDismiss = { showCreateCustomDialog = false },
            onCreateAndLog = { name, brand, kcal, p, f, c, serving ->
                viewModel.createCustomFoodAndLog(
                    mealId = targetMealId,
                    name = name,
                    brand = brand.takeIf { it.isNotBlank() },
                    barcode = barcodeState.normalizedCode.ifBlank { manualBarcode }.takeIf { it.isNotBlank() },
                    calories = kcal,
                    protein = p,
                    fat = f,
                    carbs = c,
                    servingGrams = serving
                )
                showCreateCustomDialog = false
                onBack()
            }
        )
    }

    if (showQuickAddDialog) {
        QuickScannerEntryDialog(
            onDismiss = { showQuickAddDialog = false },
            onConfirm = { label, kcal, p, f, c ->
                viewModel.logQuickAdd(targetMealId, label, kcal, p, f, c)
                showQuickAddDialog = false
                onBack()
            }
        )
    }
}

@Composable
private fun CreateScannedProductDialog(
    barcode: String,
    onDismiss: () -> Unit,
    onCreateAndLog: (String, String, Double, Double, Double, Double, Double) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var brand by remember { mutableStateOf("") }
    var kcal by remember { mutableStateOf("") }
    var protein by remember { mutableStateOf("0") }
    var fat by remember { mutableStateOf("0") }
    var carbs by remember { mutableStateOf("0") }
    var serving by remember { mutableStateOf("100") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.scanner_create_product)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (barcode.isNotBlank()) {
                    Text(
                        text = "${stringResource(R.string.field_barcode)}: $barcode",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(stringResource(R.string.field_food_name)) }, singleLine = true)
                OutlinedTextField(value = brand, onValueChange = { brand = it }, label = { Text(stringResource(R.string.field_brand_optional)) }, singleLine = true)
                OutlinedTextField(value = kcal, onValueChange = { kcal = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text(stringResource(R.string.field_kcal_per_100g)) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = protein, onValueChange = { protein = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text(stringResource(R.string.macro_protein_short)) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = fat, onValueChange = { fat = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text(stringResource(R.string.macro_fat_short)) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = carbs, onValueChange = { carbs = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text(stringResource(R.string.macro_carbs_short)) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = serving, onValueChange = { serving = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text(stringResource(R.string.field_grams)) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val k = kcal.toDoubleOrNull() ?: return@Button
                    if (name.isBlank()) return@Button
                    onCreateAndLog(
                        name.trim(),
                        brand.trim(),
                        k.coerceAtLeast(0.0),
                        protein.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
                        fat.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
                        carbs.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
                        serving.toDoubleOrNull()?.coerceAtLeast(1.0) ?: 100.0
                    )
                },
                enabled = name.isNotBlank() && kcal.toDoubleOrNull() != null
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}

@Composable
private fun QuickScannerEntryDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, Double, Double, Double, Double) -> Unit
) {
    var label by remember { mutableStateOf("") }
    var kcal by remember { mutableStateOf("") }
    var protein by remember { mutableStateOf("0") }
    var fat by remember { mutableStateOf("0") }
    var carbs by remember { mutableStateOf("0") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.scanner_quick_entry)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = label, onValueChange = { label = it }, label = { Text(stringResource(R.string.field_food_name)) }, singleLine = true)
                OutlinedTextField(value = kcal, onValueChange = { kcal = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text(stringResource(R.string.unit_kcal)) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = protein, onValueChange = { protein = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text(stringResource(R.string.macro_protein_short)) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = fat, onValueChange = { fat = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text(stringResource(R.string.macro_fat_short)) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = carbs, onValueChange = { carbs = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text(stringResource(R.string.macro_carbs_short)) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val k = kcal.toDoubleOrNull() ?: return@Button
                    onConfirm(
                        label.trim().ifBlank { "Quick Entry" },
                        k.coerceAtLeast(0.0),
                        protein.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
                        fat.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
                        carbs.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                    )
                },
                enabled = kcal.toDoubleOrNull() != null
            ) {
                Text(stringResource(R.string.action_add))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}
