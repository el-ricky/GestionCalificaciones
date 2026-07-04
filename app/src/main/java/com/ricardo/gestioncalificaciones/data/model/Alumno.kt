package com.ricardo.gestioncalificaciones.data.model

data class Alumno(
    val id: Int,
    val grupo: String,
    val token: String,
    val matricula: String,
    val nombre: String,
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
    val acta_mes3: Double
)