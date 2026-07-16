package com.ricardo.gestioncalificaciones.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "alumnos")
data class AlumnoEntity(
    @PrimaryKey val id: Int,
    val cursoId: Int,
    val matricula: String,
    val nombre: String,
    val grupo: String,
    val token: String,
    val firmas_mes1: Double,
    val proyecto_mes1: Double,
    val examen_mes1: Double,
    val total_mes1: Double,
    val acta_mes1: Double,
    val firmas_mes2: Double,
    val proyecto_mes2: Double,
    val examen_mes2: Double,
    val total_mes2: Double,
    val acta_mes2: Double,
    val firmas_mes3: Double,
    val proyecto_mes3: Double,
    val examen_mes3: Double,
    val total_mes3: Double,
    val acta_mes3: Double,
    val totalFirmas_mes1: Int = 0,
    val totalFirmas_mes2: Int = 0,
    val totalFirmas_mes3: Int = 0,
    val firmasExcel_mes1: Int = 0,
    val firmasExcel_mes2: Int = 0,
    val firmasExcel_mes3: Int = 0,
    val firmasMovil_mes1: Int = 0,
    val firmasMovil_mes2: Int = 0,
    val firmasMovil_mes3: Int = 0
)