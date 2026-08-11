package com.ricardo.gestioncalificaciones.data.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

// Corre en segundo plano (con o sin la app abierta) y sube cualquier firma
// local pendiente de sincronizar. No descarga nada del servidor: eso pasa
// naturalmente cuando el profesor vuelve a abrir la pantalla de Cursos o
// Alumnos. Si falla por red, WorkManager reintenta solo, con backoff.
class SyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        return try {
            FirmaSyncRepository(applicationContext).subirTodoPendiente()
            // Ademas de subir firmas, aprovecha esta misma corrida periodica
            // para confirmar que la sesion del profesor siga siendo valida.
            SesionValidador(applicationContext).verificar()
            Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
    }
}
