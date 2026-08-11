package com.ricardo.gestioncalificaciones.ui.login

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ricardo.gestioncalificaciones.data.local.LocalRepository
import com.ricardo.gestioncalificaciones.data.local.ProfesorEntity
import com.ricardo.gestioncalificaciones.data.local.SessionRepository
import com.ricardo.gestioncalificaciones.data.model.LoginRequest
import com.ricardo.gestioncalificaciones.data.model.LoginResponse
import com.ricardo.gestioncalificaciones.data.model.ValidarSesionRequest
import com.ricardo.gestioncalificaciones.data.network.RetrofitInstance
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

class AuthViewModel(private val context: Context) : ViewModel() {

    private val sessionRepo = SessionRepository(context)
    private val localRepo = LocalRepository(context)

    private val _cargando = MutableStateFlow(false)
    val cargando: StateFlow<Boolean> = _cargando

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    // Estado de arranque: si ya hay una sesion guardada de un login previo.
    // Mientras es null, la UI debe esperar (evita parpadear a Login antes
    // de saber si en realidad ya habia sesion).
    private val _haySesionGuardada = MutableStateFlow<Boolean?>(null)
    val haySesionGuardada: StateFlow<Boolean?> = _haySesionGuardada

    private val _profesorId = MutableStateFlow<Int?>(null)
    val profesorId: StateFlow<Int?> = _profesorId

    private val _profesorNombre = MutableStateFlow<String?>(null)
    val profesorNombre: StateFlow<String?> = _profesorNombre

    init {
        viewModelScope.launch {
            val hay = sessionRepo.haySesionGuardada()
            _haySesionGuardada.value = hay
            if (hay) {
                _profesorId.value = sessionRepo.obtenerProfesorIdActual()
            }
        }
    }

    fun login(id: Int, password: String) {
        _cargando.value = true
        _error.value = null

        RetrofitInstance.api.login(LoginRequest(id, password))
            .enqueue(object : Callback<LoginResponse> {
                override fun onResponse(call: Call<LoginResponse>, response: Response<LoginResponse>) {
                    _cargando.value = false
                    val body = response.body()
                    if (response.isSuccessful && body?.ok == true && body.profesor != null) {
                        viewModelScope.launch {
                            sessionRepo.guardarSesion(body.profesor.id, body.profesor.nombre)
                            // El token solo se guarda en Room: es lo que
                            // SesionValidador usa despues, en segundo plano,
                            // para confirmar contra el servidor que la
                            // sesion sigue siendo valida.
                            if (body.token != null) {
                                localRepo.guardarProfesorSesion(
                                    ProfesorEntity(
                                        id = body.profesor.id,
                                        nombre = body.profesor.nombre,
                                        token = body.token
                                    )
                                )
                            }
                            _profesorId.value = body.profesor.id
                            _profesorNombre.value = body.profesor.nombre
                            _haySesionGuardada.value = true
                        }
                    } else {
                        _error.value = body?.mensaje ?: "Id o contraseña incorrectos"
                    }
                }

                override fun onFailure(call: Call<LoginResponse>, t: Throwable) {
                    _cargando.value = false
                    _error.value = "No se pudo conectar. Verifica tu internet e intenta de nuevo."
                }
            })
    }

    fun limpiarError() {
        _error.value = null
    }

    fun cerrarSesion() {
        viewModelScope.launch {
            // Avisa al servidor para que revoque el token ahi tambien (best
            // effort: si no hay internet, no bloquea el cierre de sesion
            // local, que es lo que de verdad le importa al profesor).
            val profesor = localRepo.obtenerProfesorSesion()
            if (profesor != null) {
                try {
                    RetrofitInstance.api.cerrarSesionServidor(
                        ValidarSesionRequest(id = profesor.id, token = profesor.token)
                    ).enqueue(object : Callback<Unit> {
                        override fun onResponse(call: Call<Unit>, response: Response<Unit>) {}
                        override fun onFailure(call: Call<Unit>, t: Throwable) {}
                    })
                } catch (e: Exception) {
                    // Sin internet u otro error: no bloquea el cierre local.
                }
            }
            localRepo.borrarProfesorSesion()
            sessionRepo.cerrarSesion()
            _haySesionGuardada.value = false
            _profesorId.value = null
            _profesorNombre.value = null
        }
    }

    // Igual que cerrarSesion(), pero deja un mensaje visible en Login para
    // explicar por que se cerro sola (cuenta desactivada o password
    // cambiada), en vez de dejar al profesor sin ninguna explicacion.
    fun cerrarSesionPorInvalidez(mensaje: String) {
        viewModelScope.launch {
            localRepo.borrarProfesorSesion()
            sessionRepo.cerrarSesion()
            _haySesionGuardada.value = false
            _profesorId.value = null
            _profesorNombre.value = null
            _error.value = mensaje
        }
    }

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            @Suppress("UNCHECKED_CAST")
            return AuthViewModel(context) as T
        }
    }
}