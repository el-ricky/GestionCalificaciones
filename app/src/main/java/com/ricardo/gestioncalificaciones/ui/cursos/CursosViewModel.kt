package com.ricardo.gestioncalificaciones.ui.cursos

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ricardo.gestioncalificaciones.data.local.LocalRepository
import com.ricardo.gestioncalificaciones.data.model.Curso
import com.ricardo.gestioncalificaciones.data.model.CursoDetalle
import com.ricardo.gestioncalificaciones.data.model.FirmaSincronizar
import com.ricardo.gestioncalificaciones.data.model.SincronizarRequest
import com.ricardo.gestioncalificaciones.data.network.RetrofitInstance
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

class CursosViewModel(private val context: Context) : ViewModel() {

    private val localRepo = LocalRepository(context)

    private val _cursos = MutableStateFlow<List<Curso>>(emptyList())
    val cursos: StateFlow<List<Curso>> = _cursos

    private val _cargando = MutableStateFlow(false)
    val cargando: StateFlow<Boolean> = _cargando

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    private val _cursosDescargados = MutableStateFlow<Set<Int>>(emptySet())
    val cursosDescargados: StateFlow<Set<Int>> = _cursosDescargados

    private val _firmasPendientesPorCurso = MutableStateFlow<Map<Int, Int>>(emptyMap())
    val firmasPendientesPorCurso: StateFlow<Map<Int, Int>> = _firmasPendientesPorCurso

    private val _descargando = MutableStateFlow<Set<Int>>(emptySet())
    val descargando: StateFlow<Set<Int>> = _descargando

    private val _sincronizando = MutableStateFlow<Set<Int>>(emptySet())
    val sincronizando: StateFlow<Set<Int>> = _sincronizando

    private val _mensajeSincronizacion = MutableStateFlow<String?>(null)
    val mensajeSincronizacion: StateFlow<String?> = _mensajeSincronizacion

    private val _mostrarBottomSheet = MutableStateFlow(false)
    val mostrarBottomSheet: StateFlow<Boolean> = _mostrarBottomSheet

    private val _cargandoCursosTodos = MutableStateFlow(false)
    val cargandoCursosTodos: StateFlow<Boolean> = _cargandoCursosTodos

    private val _cursosSeleccionados = MutableStateFlow<Set<Int>>(emptySet())
    val cursosSeleccionados: StateFlow<Set<Int>> = _cursosSeleccionados

    private val _descargandoMultiple = MutableStateFlow(false)
    val descargandoMultiple: StateFlow<Boolean> = _descargandoMultiple

    private val _fechasDescarga = MutableStateFlow<Map<Int, Long>>(emptyMap())
    val fechasDescarga: StateFlow<Map<Int, Long>> = _fechasDescarga

    init {
        cargarCursos()
        cargarEstadoLocal()
    }

    fun cargarCursos() {
        _cargando.value = true
        _error.value = null

        RetrofitInstance.api.getCursos().enqueue(object : Callback<List<Curso>> {
            override fun onResponse(call: Call<List<Curso>>, response: Response<List<Curso>>) {
                _cargando.value = false
                if (response.isSuccessful) {
                    val cursosApi = response.body() ?: emptyList()
                    _cursos.value = cursosApi
                    viewModelScope.launch {
                        val idsApi = cursosApi.map { it.id }.toSet()
                        val cursosLocales = localRepo.cursosDescargados()
                        cursosLocales.forEach { cursoId ->
                            if (cursoId !in idsApi) {
                                localRepo.eliminarCurso(cursoId)
                            }
                        }
                        _cursosDescargados.value = localRepo.cursosDescargados()
                        cargarFechasDescarga()
                        actualizarFirmasPendientes()
                    }
                } else {
                    cargarCursosLocales()
                }
            }

            override fun onFailure(call: Call<List<Curso>>, t: Throwable) {
                _cargando.value = false
                cargarCursosLocales()
            }
        })
    }

    private fun cargarCursosLocales() {
        viewModelScope.launch {
            val cursosLocales = localRepo.obtenerCursosDescargados()
            if (cursosLocales.isNotEmpty()) {
                _cursos.value = cursosLocales.map { entity ->
                    Curso(
                        id = entity.id,
                        nombreMateria = entity.nombreMateria,
                        periodoCodigo = entity.periodoCodigo,
                        profesor = entity.profesor,
                        carrera = entity.carrera,
                        cuatrimestreNivel = entity.cuatrimestreNivel,
                        anio = 0,
                        periodoNumero = 0,
                        drive = "",
                        fechaRegistro = "",
                        alumnos = entity.totalAlumnos
                    )
                }
                _error.value = null
            } else {
                _error.value = "Sin conexion y no hay cursos descargados"
            }
        }
    }

    private fun cargarEstadoLocal() {
        viewModelScope.launch {
            _cursosDescargados.value = localRepo.cursosDescargados()
            cargarFechasDescarga()
            actualizarFirmasPendientes()
        }
    }

    fun recargarEstadoLocal() {
        viewModelScope.launch {
            _cursosDescargados.value = localRepo.cursosDescargados()
            cargarFechasDescarga()
            actualizarFirmasPendientes()
        }
    }

    private suspend fun cargarFechasDescarga() {
        val mapa = mutableMapOf<Int, Long>()
        localRepo.obtenerCursosDescargados().forEach { entity ->
            mapa[entity.id] = entity.fechaDescarga
        }
        _fechasDescarga.value = mapa
    }

    private suspend fun actualizarFirmasPendientes() {
        val mapa = mutableMapOf<Int, Int>()
        _cursosDescargados.value.forEach { cursoId ->
            mapa[cursoId] = localRepo.contarFirmasPendientesCurso(cursoId)
        }
        _firmasPendientesPorCurso.value = mapa
    }

    fun abrirBottomSheet() {
        _mostrarBottomSheet.value = true
        _cursosSeleccionados.value = emptySet()
        cargarTodosLosCursos()
    }

    fun cerrarBottomSheet() {
        _mostrarBottomSheet.value = false
        _cursosSeleccionados.value = emptySet()
    }

    private fun cargarTodosLosCursos() {
        _cargandoCursosTodos.value = true
        RetrofitInstance.api.getCursos().enqueue(object : Callback<List<Curso>> {
            override fun onResponse(call: Call<List<Curso>>, response: Response<List<Curso>>) {
                _cargandoCursosTodos.value = false
                if (response.isSuccessful) {
                    _cursos.value = response.body() ?: emptyList()
                }
            }
            override fun onFailure(call: Call<List<Curso>>, t: Throwable) {
                _cargandoCursosTodos.value = false
            }
        })
    }

    fun toggleSeleccion(cursoId: Int) {
        val actual = _cursosSeleccionados.value.toMutableSet()
        if (cursoId in actual) actual.remove(cursoId) else actual.add(cursoId)
        _cursosSeleccionados.value = actual
    }

    fun descargarSeleccionados() {
        val seleccionados = _cursosSeleccionados.value
        if (seleccionados.isEmpty()) return

        _descargandoMultiple.value = true
        val cursosADescargar = _cursos.value.filter { it.id in seleccionados }

        viewModelScope.launch {
            cursosADescargar.forEach { curso ->
                try {
                    val result = withContext(Dispatchers.IO) {
                        RetrofitInstance.api.getCursoDetalle(curso.id).execute()
                    }
                    if (result.isSuccessful) {
                        result.body()?.let { detalle ->
                            localRepo.guardarCurso(curso)
                            localRepo.guardarAlumnos(curso.id, detalle.alumnos)
                            // Descargar firmas de los 3 meses
                            descargarFirmasDeTodosLosMeses(curso.id, detalle.alumnos)
                        }
                    }
                } catch (e: Exception) {
                    // continuar con el siguiente
                }
            }
            _cursosDescargados.value = localRepo.cursosDescargados()
            cargarFechasDescarga()
            actualizarFirmasPendientes()
            _descargandoMultiple.value = false
            _cursosSeleccionados.value = emptySet()
            cerrarBottomSheet()
        }
    }

    fun descargarCurso(curso: Curso) {
        _descargando.value = _descargando.value + curso.id
        RetrofitInstance.api.getCursoDetalle(curso.id).enqueue(object : Callback<CursoDetalle> {
            override fun onResponse(call: Call<CursoDetalle>, response: Response<CursoDetalle>) {
                if (response.isSuccessful) {
                    viewModelScope.launch {
                        response.body()?.let { detalle ->
                            // 1. Guardar curso y alumnos
                            localRepo.guardarCurso(curso)
                            localRepo.guardarAlumnos(curso.id, detalle.alumnos)

                            // 2. Descargar firmas de los 3 meses
                            descargarFirmasDeTodosLosMeses(curso.id, detalle.alumnos)

                            _cursosDescargados.value = localRepo.cursosDescargados()
                            cargarFechasDescarga()
                            actualizarFirmasPendientes()
                        }
                        _descargando.value = _descargando.value - curso.id
                    }
                } else {
                    _descargando.value = _descargando.value - curso.id
                }
            }
            override fun onFailure(call: Call<CursoDetalle>, t: Throwable) {
                _descargando.value = _descargando.value - curso.id
            }
        })
    }

    private suspend fun descargarFirmasDeTodosLosMeses(cursoId: Int, alumnos: List<com.ricardo.gestioncalificaciones.data.model.Alumno>) {
        // Inicializar todos los alumnos con 0
        val mapaTotales = mutableMapOf<String, MutableList<Int>>()
        alumnos.forEach { alumno ->
            mapaTotales[alumno.matricula] = mutableListOf(0, 0, 0)
        }

        // Para cada mes, obtener las firmas
        for (mes in 1..3) {
            try {
                val response = withContext(Dispatchers.IO) {
                    RetrofitInstance.api.getFirmasCurso(cursoId, mes).execute()
                }
                if (response.isSuccessful) {
                    response.body()?.let { firmasResponse ->
                        firmasResponse.grupos.forEach { grupo ->
                            grupo.alumnos.forEach { alumnoFirmas ->
                                val totales = mapaTotales[alumnoFirmas.matricula]
                                if (totales != null) {
                                    when (mes) {
                                        1 -> totales[0] = alumnoFirmas.total_firmas
                                        2 -> totales[1] = alumnoFirmas.total_firmas
                                        3 -> totales[2] = alumnoFirmas.total_firmas
                                    }
                                }
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                android.util.Log.e("CursosViewModel", "Error al descargar firmas del mes $mes: ${e.message}")
            }
        }

        // Guardar todos los totales en SQLite
        mapaTotales.forEach { (matricula, totales) ->
            localRepo.guardarTotalFirmas(
                matricula = matricula,
                cursoId = cursoId,
                mes1 = totales[0],
                mes2 = totales[1],
                mes3 = totales[2]
            )
        }
    }

    fun sincronizarCurso(cursoId: Int) {
        _sincronizando.value = _sincronizando.value + cursoId

        viewModelScope.launch {
            val firmasPendientes = localRepo.obtenerFirmasPendientes()
                .filter { it.cursoId == cursoId }

            if (firmasPendientes.isEmpty()) {
                _mensajeSincronizacion.value = "No hay firmas pendientes"
                _sincronizando.value = _sincronizando.value - cursoId
                return@launch
            }

            val firmasPorMes = firmasPendientes.groupBy { it.mes }
            var exitosas = 0
            var fallidas = 0

            firmasPorMes.forEach { (mes, firmasDelMes) ->
                val firmasPorAlumno = firmasDelMes
                    .groupBy { it.matricula }
                    .map { (matricula, firmas) ->
                        FirmaSincronizar(
                            id = matricula,
                            token = firmas.first().token,
                            cantidad = firmas.size
                        )
                    }

                val body = SincronizarRequest(
                    curso = cursoId.toString(),
                    mes = mes,
                    firmas = firmasPorAlumno
                )

                try {
                    val result = withContext(Dispatchers.IO) {
                        RetrofitInstance.api.sincronizarFirmas(body).execute()
                    }
                    if (result.isSuccessful && result.body()?.success == true) {
                        firmasDelMes.forEach { firma ->
                            localRepo.marcarFirmaSincronizada(firma.id)
                        }
                        exitosas += firmasDelMes.size
                    } else {
                        fallidas += firmasDelMes.size
                    }
                } catch (e: Exception) {
                    fallidas += firmasDelMes.size
                }
            }

            if (exitosas > 0) {
                try {
                    val cursoActual = _cursos.value.find { it.id == cursoId }
                    cursoActual?.let { curso ->
                        val result = withContext(Dispatchers.IO) {
                            RetrofitInstance.api.getCursoDetalle(cursoId).execute()
                        }
                        if (result.isSuccessful) {
                            result.body()?.let { detalle ->
                                localRepo.guardarCurso(curso)
                                localRepo.guardarAlumnos(cursoId, detalle.alumnos)
                                // También actualizar firmas totales después de sincronizar
                                descargarFirmasDeTodosLosMeses(cursoId, detalle.alumnos)
                            }
                        }
                    }
                } catch (e: Exception) {
                    // No bloquear si falla la re-descarga
                }
            }

            actualizarFirmasPendientes()
            _sincronizando.value = _sincronizando.value - cursoId
            _mensajeSincronizacion.value = "$exitosas firmas sincronizadas" +
                    if (fallidas > 0) ", $fallidas fallidas" else ""
        }
    }

    fun limpiarMensajeSincronizacion() {
        _mensajeSincronizacion.value = null
    }

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return CursosViewModel(context) as T
        }
    }
}