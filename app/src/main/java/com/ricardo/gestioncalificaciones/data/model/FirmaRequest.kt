package com.ricardo.gestioncalificaciones.data.model

data class FirmaRequest(
    val id: String,
    val curso: String,
    val token: String,
    val mes: Int
)