package com.ricardo.gestioncalificaciones.data.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

// Punto unico para programar la sincronizacion en segundo plano con
// WorkManager. Android no permite trabajos periodicos mas seguidos que
// cada 15 minutos (el minimo del sistema); para reaccionar de inmediato
// (por ejemplo justo despues de escanear un QR) se usa por separado
// sincronizarAhora(), un trabajo unico que corre en cuanto haya internet.
object SyncScheduler {

    private const val TRABAJO_PERIODICO = "sync_firmas_periodico"
    private const val TRABAJO_INMEDIATO = "sync_firmas_ahora"

    // Se llama una sola vez, por ejemplo en MainActivity.onCreate. Si ya
    // estaba programado, ExistingPeriodicWorkPolicy.KEEP no lo reinicia.
    fun programarPeriodico(context: Context) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = PeriodicWorkRequestBuilder<SyncWorker>(1, TimeUnit.MINUTES)
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES)
            .build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            TRABAJO_PERIODICO,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    // Dispara una sincronizacion inmediata (apenas haya internet), sin
    // esperar al ciclo periodico. Se usa justo despues de guardar una
    // firma local, para no depender de que la app siga abierta.
    fun sincronizarAhora(context: Context) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = OneTimeWorkRequestBuilder<SyncWorker>()
            .setConstraints(constraints)
            .build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            TRABAJO_INMEDIATO,
            ExistingWorkPolicy.KEEP,
            request
        )
    }
}
