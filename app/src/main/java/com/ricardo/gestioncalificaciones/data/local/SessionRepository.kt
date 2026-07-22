package com.ricardo.gestioncalificaciones.data.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

// DataStore a nivel de archivo (una sola instancia por app).
private val Context.sessionDataStore by preferencesDataStore(name = "sesion_profesor")

/**
 * Guarda la sesion del profesor de forma simple y NO sensible: solo se
 * persisten su id y nombre, nunca la contraseña. La contraseña solo viaja
 * una vez al servidor durante el login y no se almacena en el celular.
 *
 * Esta sesion es lo que permite que la app, tras el primer login exitoso,
 * ya no vuelva a pedir usuario/contraseña — en su lugar, cada apertura
 * posterior de la app pide huella/PIN (ver BiometricHelper) como capa de
 * reingreso, sin depender de internet para esa verificacion.
 */
class SessionRepository(private val context: Context) {

    private object Keys {
        val PROFESOR_ID = intPreferencesKey("profesor_id")
        val PROFESOR_NOMBRE = stringPreferencesKey("profesor_nombre")
        val ULTIMA_RUTA = stringPreferencesKey("ultima_ruta")
    }

    val profesorId: Flow<Int?> = context.sessionDataStore.data.map { it[Keys.PROFESOR_ID] }
    val profesorNombre: Flow<String?> = context.sessionDataStore.data.map { it[Keys.PROFESOR_NOMBRE] }

    suspend fun guardarSesion(profesorId: Int, profesorNombre: String) {
        context.sessionDataStore.edit { prefs ->
            prefs[Keys.PROFESOR_ID] = profesorId
            prefs[Keys.PROFESOR_NOMBRE] = profesorNombre
        }
    }

    suspend fun haySesionGuardada(): Boolean {
        return context.sessionDataStore.data.first()[Keys.PROFESOR_ID] != null
    }

    suspend fun obtenerProfesorIdActual(): Int? {
        return context.sessionDataStore.data.first()[Keys.PROFESOR_ID]
    }

    // Guarda la ruta de navegacion completa (con argumentos ya codificados,
    // el mismo formato que usa NavController.navigate) donde estaba el
    // profesor cuando cerro la app. Al reabrir y pasar la huella, la app
    // navega directo ahi en vez de siempre volver a "Mis Cursos".
    suspend fun guardarUltimaRuta(ruta: String) {
        context.sessionDataStore.edit { it[Keys.ULTIMA_RUTA] = ruta }
    }

    suspend fun obtenerUltimaRuta(): String? {
        return context.sessionDataStore.data.first()[Keys.ULTIMA_RUTA]
    }

    // Actualiza solo el segmento final ("/mesInicial") de una ruta de
    // Alumnos ya guardada, sin tener que reconstruir toda la ruta desde la
    // pantalla. Se usa cuando el profesor cambia de Mes 1/2/3 sin navegar
    // (los chips de mes no generan una navegacion nueva).
    suspend fun actualizarMesEnUltimaRuta(nuevoMes: Int) {
        val actual = obtenerUltimaRuta() ?: return
        if (!actual.startsWith("alumnos/")) return
        val partes = actual.split("/").toMutableList()
        if (partes.isEmpty()) return
        partes[partes.size - 1] = nuevoMes.toString()
        context.sessionDataStore.edit { it[Keys.ULTIMA_RUTA] = partes.joinToString("/") }
    }

    suspend fun cerrarSesion() {
        context.sessionDataStore.edit { it.clear() }
    }
}