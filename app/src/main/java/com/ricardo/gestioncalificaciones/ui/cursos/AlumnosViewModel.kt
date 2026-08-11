package com.ricardo.gestioncalificaciones.ui.cursos

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ricardo.gestioncalificaciones.data.local.AlumnoEntity
import com.ricardo.gestioncalificaciones.data.local.LocalRepository
import com.ricardo.gestioncalificaciones.data.local.SessionRepository
import com.ricardo.gestioncalificaciones.data.model.Alumno
import com.ricardo.gestioncalificaciones.data.model.Curso
import com.ricardo.gestioncalificaciones.data.model.CursoDetalle
import com.ricardo.gestioncalificaciones.data.model.FirmasResponse
import com.ricardo.gestioncalificaciones.data.network.RetrofitInstance
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

class AlumnosViewModel(private val context: Context) : ViewModel() {

    private val localRepo = LocalRepository(context)
    private val sessionRepo = SessionRepository(context)

    private val _alumnos = MutableStateFlow<List<Alumno>>(emptyList())
    val alumnos: StateFlow<List<Alumno>> = _alumnos

    // Se pone en true cuando se detecta que este curso ya no existe del
    // lado del servidor (fue eliminado desde la plataforma web). La
    // pantalla debe mostrar un aviso y regresar a Mis Cursos.
    private val _cursoEliminado = MutableStateFlow(false)
    val cursoEliminado: StateFlow<Boolean> = _cursoEliminado

    private val _cargando = MutableStateFlow(false)
    val cargando: StateFlow<Boolean> = _cargando

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    private val _mesSeleccionado = MutableStateFlow(1)
    val mesSeleccionado: StateFlow<Int> = _mesSeleccionado

    // Ultimo grupo (A, B, C...) que el profesor tenia filtrado en esta
    // pantalla, persistido en Room por curso. Null = todavia no se cargo o
    // el profesor nunca ha elegido uno (la pantalla usa el primero
    // disponible por defecto en ese caso).
    private val _grupoSeleccionado = MutableStateFlow<String?>(null)
    val grupoSeleccionado: StateFlow<String?> = _grupoSeleccionado

    // #F - firmas locales pendientes
    private val _firmasPorAlumno = MutableStateFlow<Map<String, Int>>(emptyMap())
    val firmasPorAlumno: StateFlow<Map<String, Int>> = _firmasPorAlumno

    // Total - total_firmas del servidor o desde SQLite (offline)
    private val _totalFirmasPorAlumno = MutableStateFlow<Map<String, Int>>(emptyMap())
    val totalFirmasPorAlumno: StateFlow<Map<String, Int>> = _totalFirmasPorAlumno

    // #Excel - total_firmas_excel del servidor o desde SQLite (offline)
    private val _firmasExcelPorAlumno = MutableStateFlow<Map<String, Int>>(emptyMap())
    val firmasExcelPorAlumno: StateFlow<Map<String, Int>> = _firmasExcelPorAlumno

    // #App - total_firmas_movil del servidor o desde SQLite (offline)
    private val _firmasMovilPorAlumno = MutableStateFlow<Map<String, Int>>(emptyMap())
    val firmasMovilPorAlumno: StateFlow<Map<String, Int>> = _firmasMovilPorAlumno

    // Maximo de firmas por grupo (ej: "A" -> 61), viene de max_firmas_grupo
    // del servidor. Se guarda en Room (tabla maximos_grupo) para poder
    // mostrarlo tambien sin internet.
    private val _maximosPorGrupo = MutableStateFlow<Map<String, Int>>(emptyMap())
    val maximosPorGrupo: StateFlow<Map<String, Int>> = _maximosPorGrupo

    private var cursoIdActual: Int = 0

    // Para reintentar verificarCursoVigente() en cuanto vuelva la conexion,
    // sin necesidad de que el profesor navegue o haga pull-to-refresh.
    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    fun seleccionarMes(mes: Int) {
        _mesSeleccionado.value = mes
        viewModelScope.launch {
            cargarFirmasLocales(cursoIdActual, mes)
            cargarTotalFirmas(cursoIdActual, mes)
        }
    }

    // Se llama cuando el profesor elige un chip de grupo distinto: actualiza
    // la pantalla y lo persiste en Room para que sobreviva a cerrar/reabrir
    // la app, sin importar si se llego aqui por navegacion normal o por la
    // reconstruccion desde una ruta de Scanner guardada.
    fun seleccionarGrupo(grupo: String) {
        _grupoSeleccionado.value = grupo
        viewModelScope.launch {
            localRepo.guardarUltimoGrupoSeleccionado(cursoIdActual, grupo)
        }
    }

    fun cargarAlumnos(cursoId: Int) {
        cursoIdActual = cursoId
        _cargando.value = true
        _error.value = null

        viewModelScope.launch {
            // Restaura el grupo que el profesor tenia filtrado la ultima
            // vez para este curso (vacio = nunca eligio uno).
            val grupoGuardado = localRepo.obtenerCursoEntity(cursoId)?.ultimoGrupoSeleccionado
            _grupoSeleccionado.value = grupoGuardado?.takeIf { it.isNotBlank() }

            // Cargar desde local primero
            val alumnosLocales = localRepo.obtenerAlumnos(cursoId)
            if (alumnosLocales.isNotEmpty()) {
                _alumnos.value = alumnosLocales.map { it.aAlumno() }
                cargarFirmasLocales(cursoId, _mesSeleccionado.value)
                cargarTotalFirmas(cursoId, _mesSeleccionado.value)
                _error.value = null
            } else {
                _error.value = "No hay datos descargados para este curso"
            }
            _cargando.value = false

            // Refrescar silenciosamente desde el servidor
            refrescarDesdeServidor(cursoId)
            // Verificar que el curso siga existiendo (pudo ser eliminado
            // desde la web mientras la app estaba cerrada o en background).
            // Si no hay internet en este momento no pasa nada: el
            // NetworkCallback de abajo se encarga de reintentar en cuanto
            // vuelva la conexion, sin bloquear ni molestar al profesor.
            verificarCursoVigente(cursoId)
            registrarReintentoConectividad(cursoId)
        }
    }

    // Se queda escuchando cambios de conectividad mientras esta pantalla
    // este abierta: si el profesor entro sin internet (o lo perdio en el
    // camino), en cuanto la conexion vuelva se reintenta automaticamente
    // verificarCursoVigente(), sin que el profesor tenga que hacer nada.
    // Solo se registra una vez por instancia del ViewModel.
    private fun registrarReintentoConectividad(cursoId: Int) {
        if (networkCallback != null) return
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                verificarCursoVigente(cursoId)
            }
        }
        networkCallback = callback
        connectivityManager.registerDefaultNetworkCallback(callback)
    }

    // Confirma contra el servidor que este curso sigue existiendo para el
    // profesor. Usa el mismo endpoint de lista que ya usa Mis Cursos para
    // detectar cursos eliminados, porque no hay un endpoint de "existe/no
    // existe" por id suelto. Si no hay internet o la llamada falla, no se
    // asume nada (offline-first): se mantienen los datos locales tal cual.
    private fun verificarCursoVigente(cursoId: Int) {
        viewModelScope.launch {
            val idProfesor = sessionRepo.obtenerProfesorIdActual() ?: return@launch
            RetrofitInstance.api.getCursos(idProfesor).enqueue(object : Callback<List<Curso>> {
                override fun onResponse(call: Call<List<Curso>>, response: Response<List<Curso>>) {
                    if (!response.isSuccessful) return
                    val cursosApi = response.body() ?: return
                    val sigueExistiendo = cursosApi.any { it.id == cursoId }
                    if (!sigueExistiendo) {
                        viewModelScope.launch {
                            localRepo.eliminarCurso(cursoId)
                            _cursoEliminado.value = true
                        }
                    }
                }
                override fun onFailure(call: Call<List<Curso>>, t: Throwable) {
                    // Sin internet: no se puede confirmar nada, se deja como esta.
                }
            })
        }
    }

    // Recarga SOLO desde Room, sin pegarle al servidor. Se usa cuando la
    // senal de sincronizacion automatica (SyncSignal) avisa que Room ya
    // fue actualizado por el timer en segundo plano: aqui no hace falta
    // volver a pedir nada por red, solo reflejar en pantalla lo que el
    // timer ya guardo.
    fun recargarDesdeRoom(cursoId: Int, mes: Int) {
        viewModelScope.launch {
            // Se activa y desactiva brevemente el flag de carga para forzar
            // que la pantalla re-evalue su rama del "when" (imita lo que
            // hace el pull-to-refresh manual, que si se refleja en pantalla).
            _cargando.value = true
            val alumnosLocales = localRepo.obtenerAlumnos(cursoId)
            _alumnos.value = alumnosLocales.map { it.aAlumno() }
            cargarFirmasLocales(cursoId, mes)
            cargarTotalFirmasDesdeSQLite(cursoId, mes)
            _cargando.value = false
        }
    }

    private fun AlumnoEntity.aAlumno() = Alumno(
        id = id,
        grupo = grupo,
        token = token,
        matricula = matricula,
        nombre = nombre,
        firmas_mes1 = firmas_mes1,
        proyecto_mes1 = proyecto_mes1,
        examen_mes1 = examen_mes1,
        total_mes1 = total_mes1,
        acta_mes1 = acta_mes1,
        firmas_mes2 = firmas_mes2,
        proyecto_mes2 = proyecto_mes2,
        examen_mes2 = examen_mes2,
        total_mes2 = total_mes2,
        acta_mes2 = acta_mes2,
        firmas_mes3 = firmas_mes3,
        proyecto_mes3 = proyecto_mes3,
        examen_mes3 = examen_mes3,
        total_mes3 = total_mes3,
        acta_mes3 = acta_mes3
    )

    fun cargarFirmas(cursoId: Int, mes: Int) {
        viewModelScope.launch {
            cargarFirmasLocales(cursoId, mes)
            cargarTotalFirmas(cursoId, mes)
        }
    }

    private suspend fun cargarFirmasLocales(cursoId: Int, mes: Int) {
        val firmasPendientes = localRepo.obtenerFirmasPendientesCurso(cursoId, mes)
        val mapa = mutableMapOf<String, Int>()
        firmasPendientes.forEach { firma ->
            val actual = mapa[firma.matricula] ?: 0
            mapa[firma.matricula] = actual + 1
        }
        _firmasPorAlumno.value = mapa
    }

    private fun cargarTotalFirmas(cursoId: Int, mes: Int) {
        // Primero cargar desde SQLite (offline)
        viewModelScope.launch {
            cargarTotalFirmasDesdeSQLite(cursoId, mes)
        }

        // Luego intentar desde servidor (online)
        RetrofitInstance.api.getFirmasCurso(cursoId, mes)
            .enqueue(object : Callback<FirmasResponse> {
                override fun onResponse(
                    call: Call<FirmasResponse>,
                    response: Response<FirmasResponse>
                ) {
                    if (response.isSuccessful) {
                        val mapaTotal = mutableMapOf<String, Int>()
                        val mapaExcel = mutableMapOf<String, Int>()
                        val mapaMovil = mutableMapOf<String, Int>()
                        val mapaMaximos = mutableMapOf<String, Int>()
                        response.body()?.grupos?.forEach { grupo ->
                            mapaMaximos[grupo.grupo] = grupo.max_firmas_grupo
                            grupo.alumnos.forEach { alumno ->
                                mapaTotal[alumno.matricula] = alumno.total_firmas
                                mapaExcel[alumno.matricula] = alumno.total_firmas_excel
                                mapaMovil[alumno.matricula] = alumno.total_firmas_movil
                            }
                        }
                        _maximosPorGrupo.value = mapaMaximos
                        _totalFirmasPorAlumno.value = mapaTotal
                        _firmasExcelPorAlumno.value = mapaExcel
                        _firmasMovilPorAlumno.value = mapaMovil
                        // Guardar en SQLite para uso offline
                        viewModelScope.launch {
                            guardarTotalFirmasEnSQLite(cursoId, mes, mapaTotal)
                            guardarFirmasDetalleEnSQLite(cursoId, mes, mapaExcel, mapaMovil)
                            localRepo.guardarMaximosGrupo(cursoId, mes, mapaMaximos)
                        }
                    }
                }
                override fun onFailure(call: Call<FirmasResponse>, t: Throwable) {
                    // Sin internet, ya tenemos los datos de SQLite cargados
                    // No hacer nada, mantener los datos locales
                }
            })
    }

    private suspend fun cargarTotalFirmasDesdeSQLite(cursoId: Int, mes: Int) {
        val alumnosLocales = localRepo.obtenerAlumnos(cursoId)
        val mapaTotal = mutableMapOf<String, Int>()
        val mapaExcel = mutableMapOf<String, Int>()
        val mapaMovil = mutableMapOf<String, Int>()
        alumnosLocales.forEach { entity ->
            val total = when (mes) {
                1 -> entity.totalFirmas_mes1
                2 -> entity.totalFirmas_mes2
                else -> entity.totalFirmas_mes3
            }
            val excel = when (mes) {
                1 -> entity.firmasExcel_mes1
                2 -> entity.firmasExcel_mes2
                else -> entity.firmasExcel_mes3
            }
            val movil = when (mes) {
                1 -> entity.firmasMovil_mes1
                2 -> entity.firmasMovil_mes2
                else -> entity.firmasMovil_mes3
            }
            mapaTotal[entity.matricula] = total
            mapaExcel[entity.matricula] = excel
            mapaMovil[entity.matricula] = movil
        }
        if (mapaTotal.isNotEmpty()) {
            _totalFirmasPorAlumno.value = mapaTotal
            _firmasExcelPorAlumno.value = mapaExcel
            _firmasMovilPorAlumno.value = mapaMovil
        }

        _maximosPorGrupo.value = localRepo.obtenerMaximosGrupo(cursoId, mes)

    }

    private suspend fun guardarTotalFirmasEnSQLite(cursoId: Int, mes: Int, mapa: Map<String, Int>) {
        // Actualiza solo el mes correspondiente para cada alumno,
        // conservando los totales ya guardados de los otros dos meses.
        val alumnosLocales = localRepo.obtenerAlumnos(cursoId)
        alumnosLocales.forEach { entity ->
            val nuevoTotal = mapa[entity.matricula] ?: return@forEach
            val mes1 = if (mes == 1) nuevoTotal else entity.totalFirmas_mes1
            val mes2 = if (mes == 2) nuevoTotal else entity.totalFirmas_mes2
            val mes3 = if (mes == 3) nuevoTotal else entity.totalFirmas_mes3
            localRepo.guardarTotalFirmas(
                matricula = entity.matricula,
                cursoId = cursoId,
                mes1 = mes1,
                mes2 = mes2,
                mes3 = mes3
            )
        }
    }

    private suspend fun guardarFirmasDetalleEnSQLite(
        cursoId: Int,
        mes: Int,
        mapaExcel: Map<String, Int>,
        mapaMovil: Map<String, Int>
    ) {
        // Igual que con el total: solo actualiza el mes correspondiente,
        // conservando los valores ya guardados de los otros dos meses.
        val alumnosLocales = localRepo.obtenerAlumnos(cursoId)
        alumnosLocales.forEach { entity ->
            val nuevoExcel = mapaExcel[entity.matricula] ?: return@forEach
            val nuevoMovil = mapaMovil[entity.matricula] ?: return@forEach

            val excelMes1 = if (mes == 1) nuevoExcel else entity.firmasExcel_mes1
            val excelMes2 = if (mes == 2) nuevoExcel else entity.firmasExcel_mes2
            val excelMes3 = if (mes == 3) nuevoExcel else entity.firmasExcel_mes3

            val movilMes1 = if (mes == 1) nuevoMovil else entity.firmasMovil_mes1
            val movilMes2 = if (mes == 2) nuevoMovil else entity.firmasMovil_mes2
            val movilMes3 = if (mes == 3) nuevoMovil else entity.firmasMovil_mes3

            localRepo.guardarFirmasDetalle(
                matricula = entity.matricula,
                cursoId = cursoId,
                excelMes1 = excelMes1,
                excelMes2 = excelMes2,
                excelMes3 = excelMes3,
                movilMes1 = movilMes1,
                movilMes2 = movilMes2,
                movilMes3 = movilMes3
            )
        }
    }

    private fun refrescarDesdeServidor(cursoId: Int) {
        RetrofitInstance.api.getCursoDetalle(cursoId)
            .enqueue(object : Callback<CursoDetalle> {
                override fun onResponse(
                    call: Call<CursoDetalle>,
                    response: Response<CursoDetalle>
                ) {
                    if (response.isSuccessful) {
                        response.body()?.let { detalle ->
                            viewModelScope.launch {
                                // Actualizar alumnos en local con datos frescos
                                val curso = detalle.curso
                                localRepo.guardarAlumnos(cursoId, detalle.alumnos)
                                // Recargar desde local con datos actualizados
                                val alumnosActualizados = localRepo.obtenerAlumnos(cursoId)
                                _alumnos.value = alumnosActualizados.map { it.aAlumno() }
                                cargarTotalFirmas(cursoId, _mesSeleccionado.value)
                            }
                        }
                    }
                }
                override fun onFailure(call: Call<CursoDetalle>, t: Throwable) {
                    // Sin internet, mantener datos locales
                }
            })
    }

    override fun onCleared() {
        super.onCleared()
        networkCallback?.let { connectivityManager.unregisterNetworkCallback(it) }
    }

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AlumnosViewModel(context) as T
        }
    }
}