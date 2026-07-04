package com.ricardo.gestioncalificaciones.ui.cursos

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ricardo.gestioncalificaciones.data.local.LocalRepository
import com.ricardo.gestioncalificaciones.data.model.Alumno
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

    private val _alumnos = MutableStateFlow<List<Alumno>>(emptyList())
    val alumnos: StateFlow<List<Alumno>> = _alumnos

    private val _cargando = MutableStateFlow(false)
    val cargando: StateFlow<Boolean> = _cargando

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    private val _mesSeleccionado = MutableStateFlow(1)
    val mesSeleccionado: StateFlow<Int> = _mesSeleccionado

    // #F - firmas locales pendientes
    private val _firmasPorAlumno = MutableStateFlow<Map<String, Int>>(emptyMap())
    val firmasPorAlumno: StateFlow<Map<String, Int>> = _firmasPorAlumno

    // Total - total_firmas del servidor o desde SQLite (offline)
    private val _totalFirmasPorAlumno = MutableStateFlow<Map<String, Int>>(emptyMap())
    val totalFirmasPorAlumno: StateFlow<Map<String, Int>> = _totalFirmasPorAlumno

    private var cursoIdActual: Int = 0

    fun seleccionarMes(mes: Int) {
        _mesSeleccionado.value = mes
        viewModelScope.launch {
            cargarFirmasLocales(cursoIdActual, mes)
            cargarTotalFirmas(cursoIdActual, mes)
        }
    }

    fun cargarAlumnos(cursoId: Int) {
        cursoIdActual = cursoId
        _cargando.value = true
        _error.value = null

        viewModelScope.launch {
            // Cargar desde local primero
            val alumnosLocales = localRepo.obtenerAlumnos(cursoId)
            if (alumnosLocales.isNotEmpty()) {
                _alumnos.value = alumnosLocales.map { entity ->
                    Alumno(
                        id = entity.id,
                        grupo = entity.grupo,
                        token = entity.token,
                        matricula = entity.matricula,
                        nombre = entity.nombre,
                        firmas_mes1 = entity.firmas_mes1,
                        proyecto_mes1 = entity.proyecto_mes1,
                        examen_mes1 = entity.examen_mes1,
                        total_mes1 = entity.total_mes1,
                        acta_mes1 = entity.acta_mes1,
                        firmas_mes2 = entity.firmas_mes2,
                        proyecto_mes2 = entity.proyecto_mes2,
                        examen_mes2 = entity.examen_mes2,
                        total_mes2 = entity.total_mes2,
                        acta_mes2 = entity.acta_mes2,
                        firmas_mes3 = entity.firmas_mes3,
                        proyecto_mes3 = entity.proyecto_mes3,
                        examen_mes3 = entity.examen_mes3,
                        total_mes3 = entity.total_mes3,
                        acta_mes3 = entity.acta_mes3
                    )
                }
                cargarFirmasLocales(cursoId, _mesSeleccionado.value)
                cargarTotalFirmas(cursoId, _mesSeleccionado.value)
                _error.value = null
            } else {
                _error.value = "No hay datos descargados para este curso"
            }
            _cargando.value = false

            // Refrescar silenciosamente desde el servidor
            refrescarDesdeServidor(cursoId)
        }
    }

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
                        val mapa = mutableMapOf<String, Int>()
                        response.body()?.grupos?.forEach { grupo ->
                            grupo.alumnos.forEach { alumno ->
                                mapa[alumno.matricula] = alumno.total_firmas
                            }
                        }
                        _totalFirmasPorAlumno.value = mapa
                        // Guardar en SQLite para uso offline
                        viewModelScope.launch {
                            guardarTotalFirmasEnSQLite(cursoId, mapa)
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
        val mapa = mutableMapOf<String, Int>()
        alumnosLocales.forEach { entity ->
            val total = when (mes) {
                1 -> entity.totalFirmas_mes1
                2 -> entity.totalFirmas_mes2
                else -> entity.totalFirmas_mes3
            }
            mapa[entity.matricula] = total
        }
        if (mapa.isNotEmpty()) {
            _totalFirmasPorAlumno.value = mapa
        }
    }

    private suspend fun guardarTotalFirmasEnSQLite(cursoId: Int, mapa: Map<String, Int>) {
        // Guardar los totales para cada mes en SQLite
        // Esto se hace en CursosViewModel.descargarFirmasDeTodosLosMeses()
        // pero aquí lo dejamos como respaldo
        mapa.forEach { (matricula, total) ->
            // Solo guardamos para el mes actual
            // Los otros meses ya se guardaron durante la descarga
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
                                _alumnos.value = alumnosActualizados.map { entity ->
                                    Alumno(
                                        id = entity.id,
                                        grupo = entity.grupo,
                                        token = entity.token,
                                        matricula = entity.matricula,
                                        nombre = entity.nombre,
                                        firmas_mes1 = entity.firmas_mes1,
                                        proyecto_mes1 = entity.proyecto_mes1,
                                        examen_mes1 = entity.examen_mes1,
                                        total_mes1 = entity.total_mes1,
                                        acta_mes1 = entity.acta_mes1,
                                        firmas_mes2 = entity.firmas_mes2,
                                        proyecto_mes2 = entity.proyecto_mes2,
                                        examen_mes2 = entity.examen_mes2,
                                        total_mes2 = entity.total_mes2,
                                        acta_mes2 = entity.acta_mes2,
                                        firmas_mes3 = entity.firmas_mes3,
                                        proyecto_mes3 = entity.proyecto_mes3,
                                        examen_mes3 = entity.examen_mes3,
                                        total_mes3 = entity.total_mes3,
                                        acta_mes3 = entity.acta_mes3
                                    )
                                }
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

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AlumnosViewModel(context) as T
        }
    }
}