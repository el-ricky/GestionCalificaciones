package com.ricardo.gestioncalificaciones.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(tableName = "firmas_locales")
data class FirmaLocalEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    // Identificador estable generado una sola vez al escanear, nunca
    // cambia entre reintentos. El servidor lo usa para reconocer una
    // firma ya recibida y no volver a contarla si la peticion se repite
    // (por ejemplo, si la respuesta se perdio por la red y la app la
    // vuelve a mandar en el siguiente ciclo automatico).
    val uuid: String = UUID.randomUUID().toString(),
    val alumnoId: Int,
    val matricula: String,
    val nombreAlumno: String,
    val grupo: String,
    val token: String,
    val cursoId: Int,
    val nombreCurso: String,
    val profesor: String,
    val mes: Int,
    val fechaHora: Long = System.currentTimeMillis(),
    val sincronizada: Boolean = false
)