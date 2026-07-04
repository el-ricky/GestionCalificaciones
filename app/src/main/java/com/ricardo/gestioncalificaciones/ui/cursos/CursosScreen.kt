package com.ricardo.gestioncalificaciones.ui.cursos

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
    modifier: Modifier = Modifier,
    onCursoClick: (Int, String, String, Int, String, String, Int) -> Unit = { _, _, _, _, _, _, _ -> },
    viewModel: CursosViewModel = viewModel(
        factory = CursosViewModel.Factory(LocalContext.current)
    )
) {
    val cursos by viewModel.cursos.collectAsState()
    val cargando by viewModel.cargando.collectAsState()
    val error by viewModel.error.collectAsState()
    val cursosDescargados by viewModel.cursosDescargados.collectAsState()
    val firmasPendientesPorCurso by viewModel.firmasPendientesPorCurso.collectAsState()
    val sincronizando by viewModel.sincronizando.collectAsState()
    val mensajeSincronizacion by viewModel.mensajeSincronizacion.collectAsState()
    val mostrarBottomSheet by viewModel.mostrarBottomSheet.collectAsState()
    val cursosSeleccionados by viewModel.cursosSeleccionados.collectAsState()
    val cargandoCursosTodos by viewModel.cargandoCursosTodos.collectAsState()
    val descargandoMultiple by viewModel.descargandoMultiple.collectAsState()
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
                    "Todos los cursos",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 12.dp)
                )

                if (cargandoCursosTodos) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f, fill = false),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(cursos) { curso ->
                            val estaDescargado = curso.id in cursosDescargados
                            val seleccionado = curso.id in cursosSeleccionados

                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(
                                    containerColor = when {
                                        estaDescargado -> MaterialTheme.colorScheme.surfaceVariant
                                        seleccionado -> MaterialTheme.colorScheme.primaryContainer
                                        else -> MaterialTheme.colorScheme.surfaceVariant
                                    }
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
                                        if (estaDescargado) {
                                            Text(
                                                "Descargado",
                                                fontSize = 11.sp,
                                                color = MaterialTheme.colorScheme.primary,
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier.padding(top = 4.dp)
                                            )
                                        }
                                    }
                                    if (!estaDescargado) {
                                        Checkbox(
                                            checked = seleccionado,
                                            onCheckedChange = {
                                                viewModel.toggleSeleccion(curso.id)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Button(
                        onClick = { viewModel.descargarSeleccionados() },
                        enabled = cursosSeleccionados.isNotEmpty() && !descargandoMultiple,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (descargandoMultiple) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Descargando...")
                        } else {
                            Text(
                                if (cursosSeleccionados.isEmpty()) "Selecciona cursos"
                                else "Descargar ${cursosSeleccionados.size} curso(s)"
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(24.dp))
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
            OutlinedButton(onClick = { viewModel.abrirBottomSheet() }) {
                Text("Ver todos", fontSize = 12.sp)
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
                    val cursosDescargadosList = cursos.filter { it.id in cursosDescargados }
                    if (cursosDescargadosList.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    "No tienes cursos descargados",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Button(onClick = { viewModel.abrirBottomSheet() }) {
                                    Text("Ver todos los cursos")
                                }
                            }
                        }
                    } else {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(cursosDescargadosList) { curso ->
                                CursoItem(
                                    curso = curso,
                                    firmasPendientes = firmasPendientesPorCurso[curso.id] ?: 0,
                                    estaSincronizando = curso.id in sincronizando,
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
                                    onSincronizar = { viewModel.sincronizarCurso(curso.id) }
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
    fechaDescarga: Long = 0L,
    onClick: () -> Unit = {},
    onSincronizar: () -> Unit = {}
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = curso.nombreMateria,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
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