package com.ricardo.gestioncalificaciones.data.model

data class SincronizarRequest(
    val curso: String,
    val mes: Int,
    val firmas: List<FirmaSincronizar>
)

data class FirmaSincronizar(
    val id: String,
    val token: String,
    val cantidad: Int
)

data class SincronizarResponse(
    val success: Boolean,
    val mensaje: String,
    val sincronizadas: Int? = null,
    val fallidas: Int? = null
)