package com.ricardo.gestioncalificaciones.ui.cursos

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ricardo.gestioncalificaciones.data.model.Alumno
import androidx.compose.material.ExperimentalMaterialApi
import androidx.compose.material.pullrefresh.PullRefreshIndicator
import androidx.compose.material.pullrefresh.pullRefresh
import androidx.compose.material.pullrefresh.rememberPullRefreshState

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterialApi::class)
@Composable
fun AlumnosScreen(
    cursoId: Int,
    totalAlumnos: Int,
    nombreMateria: String,
    periodoCodigo: String,
    cuatrimestreNivel: Int,
    profesor: String,
    carrera: String,
    onBack: () -> Unit,
    onEscanear: (Int) -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: AlumnosViewModel = viewModel(
        factory = AlumnosViewModel.Factory(LocalContext.current)
    )
) {
    val alumnos by viewModel.alumnos.collectAsState()
    val cargando by viewModel.cargando.collectAsState()
    val error by viewModel.error.collectAsState()
    val mesSeleccionado by viewModel.mesSeleccionado.collectAsState()
    val firmasPorAlumno by viewModel.firmasPorAlumno.collectAsState()
    val totalFirmasPorAlumno by viewModel.totalFirmasPorAlumno.collectAsState()

    LaunchedEffect(cursoId) {
        viewModel.cargarAlumnos(cursoId)
    }

    LaunchedEffect(mesSeleccionado) {
        viewModel.cargarFirmas(cursoId, mesSeleccionado)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(text = nombreMateria, maxLines = 1) },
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
                .padding(innerPadding)
        ) {
            // Info del curso
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                )
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        "Periodo: $periodoCodigo  •  Cuatrimestre: $cuatrimestreNivel",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        "Profesor: $profesor",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        "Total alumnos: $totalAlumnos",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Selector de mes
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(1, 2, 3).forEach { mes ->
                    FilterChip(
                        selected = mesSeleccionado == mes,
                        onClick = { viewModel.seleccionarMes(mes) },
                        label = { Text("Mes $mes") },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Button(
                onClick = { onEscanear(mesSeleccionado) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Text("Escanear QR — Mes $mesSeleccionado")
            }

            Spacer(modifier = Modifier.height(8.dp))

            val pullRefreshState = rememberPullRefreshState(
                refreshing = cargando,
                onRefresh = { viewModel.cargarAlumnos(cursoId) }
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pullRefresh(pullRefreshState)
            ) {
                when {
                    cargando && alumnos.isEmpty() -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                    error != null && alumnos.isEmpty() -> {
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
                                Button(onClick = { viewModel.cargarAlumnos(cursoId) }) {
                                    Text("Reintentar")
                                }
                            }
                        }
                    }
                    else -> {
                        val alumnosPorGrupo = alumnos.groupBy { it.grupo }
                        LazyColumn {
                            item {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text("Grp", modifier = Modifier.width(36.dp), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    Text("Matricula", modifier = Modifier.width(80.dp), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    Text("Nombre", modifier = Modifier.weight(1f), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    Text("#F", modifier = Modifier.width(28.dp), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    Text("Tot", modifier = Modifier.width(28.dp), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    Text("Fir", modifier = Modifier.width(36.dp), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            alumnosPorGrupo.forEach { (grupo, lista) ->
                                item {
                                    Text(
                                        text = "Grupo $grupo",
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(MaterialTheme.colorScheme.secondaryContainer)
                                            .padding(horizontal = 12.dp, vertical = 4.dp),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                                items(lista) { alumno ->
                                    AlumnoItem(
                                        alumno = alumno,
                                        mes = mesSeleccionado,
                                        firmasPorAlumno = firmasPorAlumno,
                                        totalFirmasPorAlumno = totalFirmasPorAlumno
                                    )
                                    HorizontalDivider(thickness = 0.5.dp)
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
}

@Composable
fun AlumnoItem(
    alumno: Alumno,
    mes: Int,
    firmasPorAlumno: Map<String, Int> = emptyMap(),
    totalFirmasPorAlumno: Map<String, Int> = emptyMap()
) {
    val firmas = when (mes) {
        1 -> alumno.firmas_mes1
        2 -> alumno.firmas_mes2
        else -> alumno.firmas_mes3
    }
    val cantidadFirmas = firmasPorAlumno[alumno.matricula] ?: 0
    val totalFirmas = totalFirmasPorAlumno[alumno.matricula] ?: 0

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(alumno.grupo, modifier = Modifier.width(36.dp), fontSize = 10.sp)
        Text(alumno.matricula, modifier = Modifier.width(80.dp), fontSize = 10.sp)
        Text(
            alumno.nombre,
            modifier = Modifier.weight(1f),
            fontSize = 10.sp,
            maxLines = 3,
            lineHeight = 13.sp
        )
        Text(
            cantidadFirmas.toString(),
            modifier = Modifier.width(28.dp),
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = if (cantidadFirmas > 0)
                MaterialTheme.colorScheme.tertiary
            else
                MaterialTheme.colorScheme.onSurface
        )
        Text(
            totalFirmas.toString(),
            modifier = Modifier.width(28.dp),
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.secondary
        )
        Text(
            "%.2f".format(firmas),
            modifier = Modifier.width(36.dp),
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
    }
}