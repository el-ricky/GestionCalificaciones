package com.ricardo.gestioncalificaciones.data.sync

import android.content.Context
import com.ricardo.gestioncalificaciones.data.local.LocalRepository
import com.ricardo.gestioncalificaciones.data.model.FirmaSincronizar
import com.ricardo.gestioncalificaciones.data.model.SincronizarRequest
import com.ricardo.gestioncalificaciones.data.network.RetrofitInstance
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

// Nucleo compartido para subir al servidor las firmas locales pendientes
// de sincronizar. Lo usan tanto el timer automatico de CursosViewModel
// (mientras la app esta abierta) como SyncWorker (en segundo plano), para
// no duplicar esta logica en dos lugares distintos.
//
// Solo sube lo pendiente; no descarga el detalle actualizado del curso
// (eso lo sigue haciendo CursosViewModel/AlumnosViewModel cuando la
// pantalla correspondiente esta realmente abierta).
class FirmaSyncRepository(context: Context) {

    private val localRepo = LocalRepository(context.applicationContext)

    // Evita que dos sincronizaciones del mismo curso corran al mismo
    // tiempo (por ejemplo, el boton manual y el timer automatico, o el
    // timer y el SyncWorker en segundo plano).
    private val mutex = Mutex()

    data class ResultadoSync(val exitosas: Int, val fallidas: Int)

    // Sube las firmas pendientes de un curso especifico.
    suspend fun subirFirmasPendientes(cursoId: Int): ResultadoSync = mutex.withLock {
        val cursoEntity = localRepo.obtenerCursoEntity(cursoId)
        val claveCurso = cursoEntity?.claveCurso
        if (claveCurso.isNullOrBlank()) return@withLock ResultadoSync(0, 0)

        val firmasPendientes = localRepo.obtenerFirmasPendientes().filter { it.cursoId == cursoId }
        if (firmasPendientes.isEmpty()) return@withLock ResultadoSync(0, 0)

        var exitosas = 0
        var fallidas = 0

        firmasPendientes.groupBy { it.mes }.forEach { (mes, firmasDelMes) ->
            val firmasPorAlumno = firmasDelMes
                .groupBy { it.matricula }
                .map { (matricula, firmas) ->
                    FirmaSincronizar(
                        matricula = matricula,
                        token = firmas.first().token,
                        ids = firmas.map { it.uuid }
                    )
                }

            val body = SincronizarRequest(
                clave_curso = claveCurso,
                mes = mes,
                firmas = firmasPorAlumno
            )

            try {
                val result = withContext(Dispatchers.IO) {
                    RetrofitInstance.api.sincronizarFirmas(body).execute()
                }
                if (result.isSuccessful && result.body()?.success == true) {
                    firmasDelMes.forEach { firma -> localRepo.marcarFirmaSincronizada(firma.id) }
                    exitosas += firmasDelMes.size
                } else {
                    fallidas += firmasDelMes.size
                }
            } catch (e: Exception) {
                fallidas += firmasDelMes.size
            }
        }

        ResultadoSync(exitosas, fallidas)
    }

    // Sube las firmas pendientes de TODOS los cursos que tengan alguna.
    // Lo usa SyncWorker, que no sabe (ni le importa) en que curso especifico
    // esta el profesor: revisa Room y sube lo que encuentre pendiente.
    suspend fun subirTodoPendiente(): ResultadoSync {
        val cursosConPendientes = localRepo.obtenerFirmasPendientes()
            .map { it.cursoId }
            .distinct()

        var exitosas = 0
        var fallidas = 0
        cursosConPendientes.forEach { cursoId ->
            val resultado = subirFirmasPendientes(cursoId)
            exitosas += resultado.exitosas
            fallidas += resultado.fallidas
        }
        return ResultadoSync(exitosas, fallidas)
    }
}
