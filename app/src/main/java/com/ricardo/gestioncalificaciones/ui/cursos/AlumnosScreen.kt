package com.ricardo.gestioncalificaciones.ui.cursos

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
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
import com.ricardo.gestioncalificaciones.data.local.SessionRepository
import com.ricardo.gestioncalificaciones.data.local.SyncSignal
import com.ricardo.gestioncalificaciones.data.model.Alumno
import androidx.compose.material.ExperimentalMaterialApi
import androidx.compose.material.pullrefresh.PullRefreshIndicator
import androidx.compose.material.pullrefresh.pullRefresh
import androidx.compose.material.pullrefresh.rememberPullRefreshState
import kotlinx.coroutines.flow.collectLatest
import androidx.compose.ui.graphics.Color

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterialApi::class, ExperimentalFoundationApi::class)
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
    onCursoEliminado: () -> Unit = onBack,
    modifier: Modifier = Modifier,
    // Mes con el que abre la pantalla (1 por defecto). Se usa para restaurar
    // el mes que el profesor tenia seleccionado antes de cerrar la app.
    mesInicial: Int = 1,
    viewModel: AlumnosViewModel = viewModel(
        factory = AlumnosViewModel.Factory(LocalContext.current)
    )
) {
    val context = LocalContext.current
    val alumnos by viewModel.alumnos.collectAsState()
    val cargando by viewModel.cargando.collectAsState()
    val error by viewModel.error.collectAsState()
    val mesSeleccionado by viewModel.mesSeleccionado.collectAsState()
    val firmasPorAlumno by viewModel.firmasPorAlumno.collectAsState()
    val totalFirmasPorAlumno by viewModel.totalFirmasPorAlumno.collectAsState()
    val firmasExcelPorAlumno by viewModel.firmasExcelPorAlumno.collectAsState()
    val firmasMovilPorAlumno by viewModel.firmasMovilPorAlumno.collectAsState()
    val maximosPorGrupo by viewModel.maximosPorGrupo.collectAsState()
    val cursoEliminado by viewModel.cursoEliminado.collectAsState()
    val grupoSeleccionado by viewModel.grupoSeleccionado.collectAsState()

    LaunchedEffect(cursoId) {
        viewModel.cargarAlumnos(cursoId)
        if (mesInicial != 1) {
            viewModel.seleccionarMes(mesInicial)
        }
    }

    LaunchedEffect(mesSeleccionado) {
        viewModel.cargarFirmas(cursoId, mesSeleccionado)
        // Actualiza el mes guardado como "ultima pantalla" sin necesidad de
        // navegar (los chips de Mes 1/2/3 no generan una nueva ruta).
        SessionRepository(context).actualizarMesEnUltimaRuta(mesSeleccionado)
    }

    // Escucha la senal global de sincronizacion: cuando el hilo automatico
    // (o el boton manual desde Mis Cursos) termina de actualizar Room para
    // ESTE curso, esta pantalla se refresca sola leyendo de Room, sin que
    // el profesor tenga que deslizar el pull-to-refresh ni navegar, y sin
    // disparar una peticion de red extra (Room ya quedo al dia).
    LaunchedEffect(cursoId) {
        SyncSignal.ultimaActualizacion.collectLatest { evento ->
            val (cursoNotificado, _) = evento ?: return@collectLatest
            if (cursoNotificado == cursoId) {
                viewModel.recargarDesdeRoom(cursoId, mesSeleccionado)
            }
        }
    }

    // El curso fue eliminado desde la plataforma web: avisar y regresar a
    // Mis Cursos, en vez de seguir mostrando datos de un curso que ya no
    // existe.
    if (cursoEliminado) {
        AlertDialog(
            onDismissRequest = onCursoEliminado,
            title = { Text("Curso no disponible") },
            text = { Text("Este curso ya no existe: fue eliminado desde la plataforma web.") },
            confirmButton = {
                TextButton(onClick = onCursoEliminado) {
                    Text("OK")
                }
            }
        )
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

            // Dos tarjetas lado a lado: info del curso a la izquierda (toma
            // el espacio restante), maximos de firmas a la derecha (solo el
            // ancho que necesita su contenido, no se estira de mas).
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .padding(top = 6.dp, bottom = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Card(
                    modifier = Modifier.weight(1f),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    )
                ) {
                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)) {
                        Text(
                            "Periodo: $periodoCodigo",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            "Cuatrimestre: $cuatrimestreNivel",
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

                if (maximosPorGrupo.isNotEmpty()) {
                    Card(
                        modifier = Modifier.wrapContentWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = Color(0xFFEDE7F6)
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            horizontalAlignment = Alignment.Start
                        ) {
                            Text(
                                "Max firmas",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF4A148C)
                            )
                            maximosPorGrupo.entries.sortedBy { it.key }.forEach { (grupo, max) ->
                                Text(
                                    "$grupo: $max",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF4A148C)
                                )
                            }
                        }
                    }
                }
            }

            // Selector de mes: el mes activo resalta con color solido para
            // que sea evidente de un vistazo cual mes se esta viendo.
            // Chips compactos (SizeSmall) para ahorrar espacio vertical.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(1, 2, 3).forEach { mes ->
                    val seleccionado = mesSeleccionado == mes
                    FilterChip(
                        selected = seleccionado,
                        onClick = { viewModel.seleccionarMes(mes) },
                        label = { Text("Mes $mes", fontSize = 12.sp) },
                        modifier = Modifier.weight(1f).height(32.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = seleccionado,
                            selectedBorderColor = MaterialTheme.colorScheme.primary,
                            borderWidth = 1.dp,
                            selectedBorderWidth = 0.dp
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Button(
                onClick = { onEscanear(mesSeleccionado) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 2.dp)
                    .height(40.dp),
                contentPadding = PaddingValues(vertical = 0.dp)
            ) {
                Text("Escanear QR — Mes $mesSeleccionado", fontSize = 13.sp)
            }

            Spacer(modifier = Modifier.height(6.dp))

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
                        // Grupos disponibles en este curso, ordenados (A, B, C...).
                        val gruposDisponibles = remember(alumnos) {
                            alumnos.map { it.grupo }.distinct().sorted()
                        }

                        // Sin opcion "Todos": siempre hay un grupo seleccionado.
                        // Si el grupo persistido (Room) ya no existe en la lista
                        // actual, o aun no se ha elegido ninguno, se selecciona
                        // el primero disponible por defecto.
                        LaunchedEffect(gruposDisponibles, grupoSeleccionado) {
                            if (grupoSeleccionado == null || grupoSeleccionado !in gruposDisponibles) {
                                gruposDisponibles.firstOrNull()?.let { viewModel.seleccionarGrupo(it) }
                            }
                        }

                        val alumnosFiltrados = if (grupoSeleccionado == null) {
                            emptyList()
                        } else {
                            alumnos.filter { it.grupo == grupoSeleccionado }
                        }
                        val alumnosPorGrupo = alumnosFiltrados.groupBy { it.grupo }

                        Column(modifier = Modifier.fillMaxSize()) {
                            // Filtro de grupos: un chip por cada grupo que exista
                            // en este curso (sin opcion "Todos"). Fila con scroll
                            // horizontal para que quepan aunque haya muchos grupos.
                            LazyRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 2.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                items(gruposDisponibles) { grupo ->
                                    FilterChip(
                                        selected = grupoSeleccionado == grupo,
                                        onClick = { viewModel.seleccionarGrupo(grupo) },
                                        label = { Text("Grupo $grupo", fontSize = 12.sp) },
                                        modifier = Modifier.height(32.dp),
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                        )
                                    )
                                }
                            }

                            // Header de columnas: fijo siempre arriba, fuera de la
                            // lista, no se mueve nunca con el scroll.
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                            ) {
                                Text("Grp", modifier = Modifier.width(22.dp), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                Text("Matricula", modifier = Modifier.width(58.dp), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                Text("Nombre", modifier = Modifier.weight(1f), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                Text("#F", modifier = Modifier.width(22.dp), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                Text("#App", modifier = Modifier.width(28.dp), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                Text("#Exc", modifier = Modifier.width(28.dp), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                Text("Tot", modifier = Modifier.width(24.dp), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                Text("Fir", modifier = Modifier.width(32.dp), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            }

                            LazyColumn(modifier = Modifier.weight(1f)) {
                                alumnosPorGrupo.forEach { (grupo, lista) ->
                                    // El encabezado "Grupo X" solo se muestra en
                                    // "Todos": si ya se filtro un grupo especifico,
                                    // el chip de arriba ya indica cual es, y este
                                    // encabezado seria redundante.
                                    if (grupoSeleccionado == null) {
                                        stickyHeader {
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
                                    }
                                    items(lista) { alumno ->
                                        AlumnoItem(
                                            alumno = alumno,
                                            mes = mesSeleccionado,
                                            firmasPorAlumno = firmasPorAlumno,
                                            totalFirmasPorAlumno = totalFirmasPorAlumno,
                                            firmasExcelPorAlumno = firmasExcelPorAlumno,
                                            firmasMovilPorAlumno = firmasMovilPorAlumno
                                        )
                                        HorizontalDivider(thickness = 0.5.dp)
                                    }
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
    totalFirmasPorAlumno: Map<String, Int> = emptyMap(),
    firmasExcelPorAlumno: Map<String, Int> = emptyMap(),
    firmasMovilPorAlumno: Map<String, Int> = emptyMap()
) {
    val firmas = when (mes) {
        1 -> alumno.firmas_mes1
        2 -> alumno.firmas_mes2
        else -> alumno.firmas_mes3
    }
    val cantidadFirmas = firmasPorAlumno[alumno.matricula] ?: 0
    val totalFirmas = totalFirmasPorAlumno[alumno.matricula] ?: 0
    val firmasExcel = firmasExcelPorAlumno[alumno.matricula] ?: 0
    val firmasMovil = firmasMovilPorAlumno[alumno.matricula] ?: 0

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(alumno.grupo, modifier = Modifier.width(22.dp), fontSize = 9.sp)
        Text(alumno.matricula, modifier = Modifier.width(58.dp), fontSize = 9.sp)
        Text(
            alumno.nombre,
            modifier = Modifier.weight(1f).padding(end = 4.dp),
            fontSize = 9.sp,
            maxLines = 3,
            lineHeight = 12.sp
        )
        Text(
            cantidadFirmas.toString(),
            modifier = Modifier.width(22.dp),
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            color = if (cantidadFirmas > 0)
                MaterialTheme.colorScheme.tertiary
            else
                MaterialTheme.colorScheme.onSurface
        )
        Text(
            firmasMovil.toString(),
            modifier = Modifier.width(28.dp),
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.tertiary
        )
        Text(
            firmasExcel.toString(),
            modifier = Modifier.width(28.dp),
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.secondary
        )
        Text(
            totalFirmas.toString(),
            modifier = Modifier.width(24.dp),
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.secondary
        )
        Text(
            "%.2f".format(firmas),
            modifier = Modifier.width(32.dp),
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
    }
}