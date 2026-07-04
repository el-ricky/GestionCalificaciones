package com.ricardo.gestioncalificaciones.data.model

data class Curso(
    val id: Int,
    val nombreMateria: String,
    val cuatrimestreNivel: Int,
    val periodoCodigo: String,
    val anio: Int,
    val periodoNumero: Int,
    val drive: String,
    val fechaRegistro: String,
    val profesor: String,
    val carrera: String,
    val alumnos: Int
)