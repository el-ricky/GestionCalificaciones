package com.ricardo.gestioncalificaciones.ui.cursos

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ricardo.gestioncalificaciones.data.model.Curso
import androidx.compose.material.ExperimentalMaterialApi
import androidx.compose.material.pullrefresh.PullRefreshIndicator
import androidx.compose.material.pullrefresh.pullRefresh
import androidx.compose.material.pullrefresh.rememberPullRefreshState

@OptIn(ExperimentalMaterialApi::class, ExperimentalMaterial3Api::class)
@Composable
fun CursosScreen(
    idProfesor: Int,
    modifier: Modifier = Modifier,
    onCursoClick: (Int, String, String, Int, String, String, Int) -> Unit = { _, _, _, _, _, _, _ -> },
    onCerrarSesion: () -> Unit = {},
    viewModel: CursosViewModel = viewModel(
        factory = CursosViewModel.Factory(LocalContext.current, idProfesor)
    )
) {
    var mostrarConfirmacionCerrarSesion by remember { mutableStateOf(false) }
    val cursos by viewModel.cursos.collectAsState()
    val cargando by viewModel.cargando.collectAsState()
    val error by viewModel.error.collectAsState()
    val cursosDescargados by viewModel.cursosDescargados.collectAsState()
    val firmasPendientesPorCurso by viewModel.firmasPendientesPorCurso.collectAsState()
    val sincronizando by viewModel.sincronizando.collectAsState()
    val mensajeSincronizacion by viewModel.mensajeSincronizacion.collectAsState()
    val mostrarBottomSheet by viewModel.mostrarBottomSheet.collectAsState()
    val cursosOcultos by viewModel.cursosOcultos.collectAsState()
    val cargandoCursosOcultos by viewModel.cargandoCursosOcultos.collectAsState()
    val mostrando by viewModel.mostrando.collectAsState()
    val ocultando by viewModel.ocultando.collectAsState()
    val fechasDescarga by viewModel.fechasDescarga.collectAsState()

    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                viewModel.recargarEstadoLocal()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    mensajeSincronizacion?.let { mensaje ->
        AlertDialog(
            onDismissRequest = { viewModel.limpiarMensajeSincronizacion() },
            title = { Text("Sincronizacion") },
            text = { Text(mensaje) },
            confirmButton = {
                TextButton(onClick = { viewModel.limpiarMensajeSincronizacion() }) {
                    Text("OK")
                }
            }
        )
    }

    if (mostrarConfirmacionCerrarSesion) {
        AlertDialog(
            onDismissRequest = { mostrarConfirmacionCerrarSesion = false },
            title = { Text("Cerrar sesión") },
            text = { Text("¿Seguro que quieres cerrar sesión? La próxima vez tendrás que iniciar sesión con tu usuario y contraseña en vez de con huella.") },
            confirmButton = {
                TextButton(onClick = {
                    mostrarConfirmacionCerrarSesion = false
                    onCerrarSesion()
                }) {
                    Text("Cerrar sesión")
                }
            },
            dismissButton = {
                TextButton(onClick = { mostrarConfirmacionCerrarSesion = false }) {
                    Text("Cancelar")
                }
            }
        )
    }

    if (mostrarBottomSheet) {
        ModalBottomSheet(
            onDismissRequest = { viewModel.cerrarBottomSheet() }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Text(
                    "Cursos ocultos",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 12.dp)
                )

                if (cargandoCursosOcultos) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                } else if (cursosOcultos.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(120.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "No tienes cursos ocultos",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .padding(bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(cursosOcultos) { curso ->
                            val estaMostrando = curso.id in mostrando

                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            curso.nombreMateria,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp
                                        )
                                        Text(
                                            "${curso.periodoCodigo} - Cuatrimestre ${curso.cuatrimestreNivel}",
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            curso.profesor,
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Button(
                                        onClick = { viewModel.mostrarCurso(curso) },
                                        enabled = !estaMostrando
                                    ) {
                                        if (estaMostrando) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(16.dp),
                                                strokeWidth = 2.dp,
                                                color = MaterialTheme.colorScheme.onPrimary
                                            )
                                        } else {
                                            Text("Mostrar", fontSize = 12.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val pullRefreshState = rememberPullRefreshState(
        refreshing = cargando,
        onRefresh = { viewModel.cargarCursos() }
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Mis Cursos",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )

            var menuOpcionesAbierto by remember { mutableStateOf(false) }
            Box {
                IconButton(onClick = { menuOpcionesAbierto = true }) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "Mas opciones"
                    )
                }
                DropdownMenu(
                    expanded = menuOpcionesAbierto,
                    onDismissRequest = { menuOpcionesAbierto = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Ver ocultos") },
                        onClick = {
                            menuOpcionesAbierto = false
                            viewModel.abrirBottomSheet()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Cerrar sesión") },
                        onClick = {
                            menuOpcionesAbierto = false
                            mostrarConfirmacionCerrarSesion = true
                        }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pullRefresh(pullRefreshState)
        ) {
            when {
                cargando && cursos.isEmpty() -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
                error != null && cursos.isEmpty() -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = error ?: "",
                                color = MaterialTheme.colorScheme.error
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(onClick = { viewModel.cargarCursos() }) {
                                Text("Reintentar")
                            }
                        }
                    }
                }
                else -> {
                    if (cursos.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    "No tienes cursos visibles",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Button(onClick = { viewModel.abrirBottomSheet() }) {
                                    Text("Ver cursos ocultos")
                                }
                            }
                        }
                    } else {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(cursos) { curso ->
                                CursoItem(
                                    curso = curso,
                                    firmasPendientes = firmasPendientesPorCurso[curso.id] ?: 0,
                                    estaSincronizando = curso.id in sincronizando,
                                    estaOcultando = curso.id in ocultando,
                                    fechaDescarga = fechasDescarga[curso.id] ?: 0L,
                                    onClick = {
                                        onCursoClick(
                                            curso.id,
                                            curso.nombreMateria,
                                            curso.periodoCodigo,
                                            curso.cuatrimestreNivel,
                                            curso.profesor,
                                            curso.carrera,
                                            curso.alumnos
                                        )
                                    },
                                    onSincronizar = { viewModel.sincronizarCurso(curso.id) },
                                    onOcultar = { viewModel.ocultarCurso(curso.id) }
                                )
                            }
                        }
                    }
                }
            }

            PullRefreshIndicator(
                refreshing = cargando,
                state = pullRefreshState,
                modifier = Modifier.align(Alignment.TopCenter)
            )
        }
    }
}

@Composable
fun CursoItem(
    curso: Curso,
    firmasPendientes: Int,
    estaSincronizando: Boolean,
    estaOcultando: Boolean = false,
    fechaDescarga: Long = 0L,
    onClick: () -> Unit = {},
    onSincronizar: () -> Unit = {},
    onOcultar: () -> Unit = {}
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    text = curso.nombreMateria,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )

                var menuAbierto by remember { mutableStateOf(false) }
                Box {
                    IconButton(
                        onClick = { menuAbierto = true },
                        modifier = Modifier.size(32.dp)
                    ) {
                        if (estaOcultando) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = "Mas opciones"
                            )
                        }
                    }
                    DropdownMenu(
                        expanded = menuAbierto,
                        onDismissRequest = { menuAbierto = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Ocultar curso") },
                            onClick = {
                                menuAbierto = false
                                onOcultar()
                            },
                            enabled = !estaOcultando
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f)) {
                    InfoRow(label = "Periodo", value = curso.periodoCodigo)
                    InfoRow(label = "Cuatrimestre", value = curso.cuatrimestreNivel.toString())
                    InfoRow(
                        label = "Alumnos",
                        value = if (curso.alumnos > 0) curso.alumnos.toString() else "—"
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    InfoRow(label = "Profesor", value = curso.profesor)
                    InfoRow(label = "Carrera", value = curso.carrera)
                }
            }

            if (fechaDescarga > 0L) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Descargado ${tiempoRelativo(fechaDescarga)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            val textoBoton = when {
                estaSincronizando -> "Sincronizando..."
                firmasPendientes > 0 -> "Actualizar ($firmasPendientes firmas pendientes)"
                else -> "Sin firmas pendientes"
            }

            Button(
                onClick = onSincronizar,
                enabled = !estaSincronizando && firmasPendientes > 0,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondary,
                    disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                if (estaSincronizando) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onSecondary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    textoBoton,
                    fontSize = 12.sp,
                    color = if (firmasPendientes > 0)
                        MaterialTheme.colorScheme.onSecondary
                    else
                        MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

fun tiempoRelativo(timestamp: Long): String {
    val ahora = System.currentTimeMillis()
    val diferencia = ahora - timestamp
    val minutos = diferencia / (1000 * 60)
    val horas = diferencia / (1000 * 60 * 60)
    val dias = diferencia / (1000 * 60 * 60 * 24)

    return when {
        minutos < 1 -> "hace un momento"
        minutos < 60 -> "hace $minutos min"
        horas < 24 -> "hace $horas h"
        dias == 1L -> "hace 1 dia"
        dias < 7 -> "hace $dias dias"
        else -> "hace mas de una semana"
    }
}

@Composable
fun InfoRow(label: String, value: String) {
    Row(modifier = Modifier.padding(vertical = 2.dp)) {
        Text(
            text = "$label: ",
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}