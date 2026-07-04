package com.ricardo.gestioncalificaciones.data.model

data class CursoDetalle(
    val curso: Curso,
    val alumnos: List<Alumno>
)