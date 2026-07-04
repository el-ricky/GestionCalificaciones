package com.ricardo.gestioncalificaciones.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "firmas_locales")
data class FirmaLocalEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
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