package com.ricardo.gestioncalificaciones.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "cursos")
data class CursoEntity(
    @PrimaryKey val id: Int,
    val nombreMateria: String,
    val periodoCodigo: String,
    val profesor: String,
    val carrera: String,
    val cuatrimestreNivel: Int,
    val totalAlumnos: Int = 0,
    val fechaDescarga: Long = System.currentTimeMillis(),
    val visible: Boolean = true,
    val tieneDetalle: Boolean = false,
    // Identificador estable usado para QR y sincronizacion de firmas.
    val claveCurso: String = ""
)