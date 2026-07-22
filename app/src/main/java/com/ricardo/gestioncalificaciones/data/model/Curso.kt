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
    val alumnos: Int,
    // Identificadores estables para QR y sincronizacion de firmas (ver
    // informe de cambios): claveCurso ej "231-ECBD97-2026-2-09". El id
    // numerico sigue usandose SOLO para pedir el detalle del curso
    // (GET /api/cursos/{id}), no para QR ni para sincronizar.
    val claveMateria: String = "",
    val claveCurso: String = ""
)