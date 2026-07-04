package com.ricardo.gestioncalificaciones.data.model

data class FirmasResponse(
    val ok: Boolean,
    val curso: CursoFirmas,
    val mes: Int,
    val grupos: List<GrupoFirmas>
)

data class CursoFirmas(
    val id: Int,
    val nombre: String
)

data class GrupoFirmas(
    val grupo: String,
    val max_firmas_grupo: Int,
    val alumnos: List<AlumnoFirmas>
)

data class AlumnoFirmas(
    val matricula: String,
    val nombre: String,
    val total_firmas: Int
)