package com.ricardo.gestioncalificaciones.data.model

data class LoginRequest(
    val id: Int,
    val password: String
)

data class LoginResponse(
    val ok: Boolean,
    val token: String? = null,
    val profesor: ProfesorLogin? = null,
    // Si el backend responde con error (ok=false), suele venir un mensaje
    // aqui; se deja opcional por si el backend usa otro nombre de campo.
    val mensaje: String? = null
)

data class ProfesorLogin(
    val id: Int,
    val nombre: String
)

data class ValidarSesionRequest(
    val id: Int,
    val token: String
)

data class ValidarSesionResponse(
    val valido: Boolean,
    val activo: Boolean,
    val nombre: String? = null
)