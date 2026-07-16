package com.ricardo.gestioncalificaciones.data.local

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Señal global y ligera para avisar a las pantallas que Room acaba de
 * actualizarse para un curso (por sincronizacion automatica o manual),
 * sin que el usuario tenga que deslizar el pull-to-refresh ni navegar.
 *
 * No transporta datos pesados, solo un contador que cambia cada vez que
 * ocurre una sincronizacion exitosa para un cursoId. Cualquier pantalla
 * puede observar cambios de este flujo y recargar desde Room sola.
 */
object SyncSignal {
    private val _ultimaActualizacion = MutableStateFlow<Pair<Int, Long>?>(null)

    // Pair(cursoId, timestamp). El timestamp asegura que el value cambie
    // aunque se notifique dos veces seguidas el mismo cursoId.
    val ultimaActualizacion: StateFlow<Pair<Int, Long>?> = _ultimaActualizacion

    fun notificar(cursoId: Int) {
        _ultimaActualizacion.value = cursoId to System.currentTimeMillis()
    }
}