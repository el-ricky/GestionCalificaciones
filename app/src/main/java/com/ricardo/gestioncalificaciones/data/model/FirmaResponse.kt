package com.ricardo.gestioncalificaciones.data.model

data class FirmaResponse(
    val success: Boolean,
    val mensaje: String,
    val alumno: String?,
    val matricula: String?,
    val mes: Int?,
    val firmas_totales: Int?
)