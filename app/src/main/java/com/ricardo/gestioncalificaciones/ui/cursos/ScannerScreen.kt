package com.ricardo.gestioncalificaciones.ui.cursos

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import com.ricardo.gestioncalificaciones.data.model.QrData
import org.json.JSONObject
import java.util.concurrent.Executors

@androidx.annotation.OptIn(androidx.camera.core.ExperimentalGetImage::class)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScannerScreen(
    cursoId: Int,
    mes: Int,
    nombreCurso: String = "",
    periodoCodigo: String = "",
    cuatrimestreNivel: Int = 0,
    profesor: String = "",
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ScannerViewModel = viewModel(
        factory = ScannerViewModel.Factory(LocalContext.current)
    )
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val resultado by viewModel.resultado.collectAsState()
    val cargando by viewModel.cargando.collectAsState()
    val error by viewModel.error.collectAsState()
    val alumnoParaConfirmar by viewModel.alumnoParaConfirmar.collectAsState()

    var tieneCamara by remember { mutableStateOf(false) }
    var escaneando by remember { mutableStateOf(true) }
    var scannerKey by remember { mutableStateOf(0) }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> tieneCamara = granted }

    LaunchedEffect(Unit) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA)
            == PackageManager.PERMISSION_GRANTED
        ) {
            tieneCamara = true
        } else {
            launcher.launch(Manifest.permission.CAMERA)
        }
    }

    LaunchedEffect(resultado) {
        if (resultado != null) escaneando = false
    }

    LaunchedEffect(alumnoParaConfirmar) {
        if (alumnoParaConfirmar != null) escaneando = false
    }

    // Dialogo de confirmacion
    alumnoParaConfirmar?.let { alumno ->
        AlertDialog(
            onDismissRequest = {
                viewModel.cancelarConfirmacion()
                scannerKey++
                escaneando = true
            },
            title = {
                Text(
                    text = alumno.nombre,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "Matricula: ${alumno.matricula}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        "Periodo: $periodoCodigo",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        "Materia: $nombreCurso",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        "Cuatrimestre/Grupo: ${cuatrimestreNivel}${alumno.grupo}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        "Mes: $mes",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        "Se guardara localmente hasta sincronizar",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.confirmarFirmaOffline(alumno, nombreCurso, profesor)
                }) {
                    Text("Confirmar")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    viewModel.cancelarConfirmacion()
                    scannerKey++
                    escaneando = true
                }) {
                    Text("Cancelar")
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Escanear QR — Mes $mes") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Regresar")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(380.dp)
            ) {
                if (tieneCamara && escaneando) {
                    key(scannerKey) {
                        AndroidView(
                            factory = { ctx ->
                                val previewView = PreviewView(ctx)
                                val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                                val executor = Executors.newSingleThreadExecutor()
                                var fueEscaneado = false

                                cameraProviderFuture.addListener({
                                    val cameraProvider = cameraProviderFuture.get()
                                    val preview = Preview.Builder().build().also {
                                        it.setSurfaceProvider(previewView.surfaceProvider)
                                    }

                                    val barcodeScanner = BarcodeScanning.getClient()
                                    val imageAnalyzer = ImageAnalysis.Builder()
                                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                        .build()
                                        .also { analysis ->
                                            analysis.setAnalyzer(executor) { imageProxy ->
                                                val mediaImage = imageProxy.image
                                                if (mediaImage != null) {
                                                    val image = InputImage.fromMediaImage(
                                                        mediaImage,
                                                        imageProxy.imageInfo.rotationDegrees
                                                    )
                                                    barcodeScanner.process(image)
                                                        .addOnSuccessListener { barcodes ->
                                                            for (barcode in barcodes) {
                                                                if (barcode.rawValue != null && !fueEscaneado) {
                                                                    fueEscaneado = true
                                                                    barcode.rawValue?.let { raw ->
                                                                        try {
                                                                            val json = JSONObject(raw)
                                                                            val qrData = QrData(
                                                                                id = json.getString("id"),
                                                                                curso = json.getString("curso"),
                                                                                token = json.getString("token")
                                                                            )
                                                                            escaneando = false
                                                                            viewModel.registrarFirma(
                                                                                matricula = qrData.id,
                                                                                cursoId = cursoId,
                                                                                token = qrData.token,
                                                                                mes = mes
                                                                            )
                                                                        } catch (e: Exception) {
                                                                            android.util.Log.e("SCANNER", "Error: ${e.message}")
                                                                        }
                                                                    }
                                                                }
                                                            }
                                                        }
                                                        .addOnCompleteListener { imageProxy.close() }
                                                } else {
                                                    imageProxy.close()
                                                }
                                            }
                                        }

                                    cameraProvider.unbindAll()
                                    cameraProvider.bindToLifecycle(
                                        lifecycleOwner,
                                        CameraSelector.DEFAULT_BACK_CAMERA,
                                        preview,
                                        imageAnalyzer
                                    )
                                }, ContextCompat.getMainExecutor(ctx))
                                previewView
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                } else if (!tieneCamara) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            "Se necesita permiso de camara",
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            when {
                cargando -> {
                    CircularProgressIndicator()
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Procesando...")
                }
                resultado != null -> {
                    if (resultado!!.success) {
                        Card(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    "Firma registrada",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    resultado!!.alumno ?: "",
                                    fontWeight = FontWeight.Bold
                                )
                                Text("Firmas en mes $mes: ${resultado!!.firmas_totales}")
                            }
                        }
                    } else {
                        Card(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer
                            )
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    resultado!!.mensaje,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(onClick = {
                        viewModel.limpiarEstado()
                        scannerKey++
                        escaneando = true
                    }) {
                        Text("Escanear otro QR")
                    }
                }
                error != null -> {
                    Card(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer
                        )
                    ) {
                        Text(
                            error ?: "",
                            modifier = Modifier.padding(16.dp),
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    Button(onClick = {
                        viewModel.limpiarEstado()
                        scannerKey++
                        escaneando = true
                    }) {
                        Text("Reintentar")
                    }
                }
                else -> {
                    Text(
                        "Apunta la camara al codigo QR del alumno",
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}