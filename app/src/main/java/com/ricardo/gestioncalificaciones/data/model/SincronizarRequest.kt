package com.ricardo.gestioncalificaciones.data.model

data class SincronizarRequest(
    val clave_curso: String,
    val mes: Int,
    val firmas: List<FirmaSincronizar>
)

data class FirmaSincronizar(
    val matricula: String,
    val token: String,
    // Un uuid por cada firma local pendiente de este alumno/mes. El
    // servidor los usa para no volver a contar una firma que ya recibio
    // antes (idempotencia), en vez del "cantidad" anterior que no traia
    // forma de distinguir un reintento de una firma realmente nueva.
    val ids: List<String>
)

data class SincronizarResponse(
    val success: Boolean,
    val mensaje: String,
    val sincronizadas: Int? = null,
    val fallidas: Int? = null
)