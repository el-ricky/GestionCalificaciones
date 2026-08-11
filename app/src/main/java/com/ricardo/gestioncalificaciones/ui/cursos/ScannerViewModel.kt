package com.ricardo.gestioncalificaciones.ui.cursos

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ricardo.gestioncalificaciones.data.local.LocalRepository
import com.ricardo.gestioncalificaciones.data.model.FirmaResponse
import com.ricardo.gestioncalificaciones.data.sync.SyncScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class ScannerViewModel(private val context: Context) : ViewModel() {

    private val localRepo = LocalRepository(context)

    private val _resultado = MutableStateFlow<FirmaResponse?>(null)
    val resultado: StateFlow<FirmaResponse?> = _resultado

    private val _cargando = MutableStateFlow(false)
    val cargando: StateFlow<Boolean> = _cargando

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    private val _alumnoParaConfirmar = MutableStateFlow<AlumnoConfirmacion?>(null)
    val alumnoParaConfirmar: StateFlow<AlumnoConfirmacion?> = _alumnoParaConfirmar

    data class AlumnoConfirmacion(
        val matricula: String,
        val nombre: String,
        val grupo: String,
        val token: String,
        val cursoId: Int,
        val mes: Int
    )

    fun registrarFirma(
        matricula: String,
        cursoId: Int,
        token: String,
        mes: Int,
        claveCursoQr: String
    ) {
        viewModelScope.launch {
            _cargando.value = true
            _error.value = null
            _resultado.value = null

            // 1. El curso activo (el que se esta escaneando) debe tener
            // guardada su claveCurso, y esta debe coincidir con la que
            // trae el QR. Si no coincide, el QR es de otro curso.
            val cursoEntity = localRepo.obtenerCursoEntity(cursoId)
            val claveCursoLocal = cursoEntity?.claveCurso

            if (claveCursoLocal.isNullOrBlank()) {
                _error.value = "Este curso aun no tiene clave de sincronizacion. Actualiza con internet e intenta de nuevo."
                _cargando.value = false
                return@launch
            }

            if (claveCursoLocal != claveCursoQr) {
                _error.value = "El QR no corresponde a este curso."
                _cargando.value = false
                return@launch
            }

            // 2. Con el curso confirmado, se valida el alumno y su token.
            val alumno = localRepo.verificarAlumno(matricula, cursoId)

            if (alumno == null) {
                _error.value = "Alumno no encontrado en este curso"
                _cargando.value = false
                return@launch
            }

            if (alumno.token != token) {
                _error.value = "Token inválido. QR no autorizado."
                _cargando.value = false
                return@launch
            }

            _cargando.value = false

            // Mostrar diálogo de confirmación
            _alumnoParaConfirmar.value = AlumnoConfirmacion(
                matricula = alumno.matricula,
                nombre = alumno.nombre,
                grupo = alumno.grupo,
                token = alumno.token,
                cursoId = cursoId,
                mes = mes
            )
        }
    }

    fun confirmarFirmaOffline(
        alumnoConfirmacion: AlumnoConfirmacion,
        nombreCurso: String,
        profesor: String
    ) {
        viewModelScope.launch {
            val alumno = localRepo.verificarAlumno(
                alumnoConfirmacion.matricula,
                alumnoConfirmacion.cursoId
            )
            alumno?.let {
                localRepo.guardarFirmaLocal(
                    alumno = it,
                    cursoId = alumnoConfirmacion.cursoId,
                    nombreCurso = nombreCurso,
                    profesor = profesor,
                    mes = alumnoConfirmacion.mes
                )
                // No espera a que la app siga abierta ni al timer de 1
                // minuto: dispara de inmediato un intento de sincronizacion
                // en segundo plano apenas haya internet.
                SyncScheduler.sincronizarAhora(context)
                val firmasPendientes = localRepo.contarFirmasPendientes(
                    matricula = it.matricula,
                    cursoId = alumnoConfirmacion.cursoId,
                    mes = alumnoConfirmacion.mes
                )
                _resultado.value = FirmaResponse(
                    success = true,
                    mensaje = "Firma guardada localmente",
                    alumno = it.nombre,
                    matricula = it.matricula,
                    mes = alumnoConfirmacion.mes,
                    firmas_totales = firmasPendientes
                )
            }
            _alumnoParaConfirmar.value = null
        }
    }

    fun cancelarConfirmacion() {
        _alumnoParaConfirmar.value = null
        _error.value = null
    }

    fun limpiarEstado() {
        _resultado.value = null
        _error.value = null
        _alumnoParaConfirmar.value = null
    }

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ScannerViewModel(context) as T
        }
    }
}