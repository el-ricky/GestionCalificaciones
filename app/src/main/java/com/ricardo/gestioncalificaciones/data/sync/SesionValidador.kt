package com.ricardo.gestioncalificaciones.data.sync

import android.content.Context
import com.ricardo.gestioncalificaciones.data.local.LocalRepository
import com.ricardo.gestioncalificaciones.data.model.ValidarSesionRequest
import com.ricardo.gestioncalificaciones.data.network.RetrofitInstance
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// Confirma contra el servidor que la sesion del profesor logueado en este
// celular siga siendo valida (cuenta activa, password sin cambiar desde el
// login). Si el servidor dice que no, primero sube cualquier firma
// pendiente (para no perder trabajo ya hecho) y luego marca la sesion
// como inactiva en Room; la UI (AppNavigation) observa esa tabla y cierra
// sesion sola en cuanto lo detecta.
//
// Si no hay internet o la llamada falla, no se asume nada: offline-first,
// la sesion se queda como estaba hasta poder confirmar de verdad.
class SesionValidador(context: Context) {

    private val localRepo = LocalRepository(context.applicationContext)
    private val firmaSyncRepo = FirmaSyncRepository(context.applicationContext)

    suspend fun verificar() {
        val profesor = localRepo.obtenerProfesorSesion() ?: return
        if (!profesor.activo) return // ya se detecto antes, nada que hacer

        val response = try {
            withContext(Dispatchers.IO) {
                RetrofitInstance.api.validarSesion(
                    ValidarSesionRequest(id = profesor.id, token = profesor.token)
                ).execute()
            }
        } catch (e: Exception) {
            return
        }

        if (!response.isSuccessful) return
        val body = response.body() ?: return

        if (body.valido && body.activo) {
            localRepo.actualizarUltimaVerificacionProfesor(profesor.id, System.currentTimeMillis())
            return
        }

        // Sesion ya no valida: ultima sincronizacion antes de cerrar.
        firmaSyncRepo.subirTodoPendiente()
        localRepo.marcarProfesorInactivo(profesor.id)
    }
}
