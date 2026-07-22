package com.ricardo.gestioncalificaciones.data.model

data class SincronizarRequest(
    val clave_curso: String,
    val mes: Int,
    val firmas: List<FirmaSincronizar>
)

data class FirmaSincronizar(
    val matricula: String,
    val token: String,
    val cantidad: Int
)

data class SincronizarResponse(
    val success: Boolean,
    val mensaje: String,
    val sincronizadas: Int? = null,
    val fallidas: Int? = null
)