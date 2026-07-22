package com.ricardo.gestioncalificaciones.data.model

// Formato del QR (ver informe de cambios). clave_curso reemplaza al viejo
// par {id del curso numerico + validacion por cursoId}: ahora la validez
// del QR se confirma comparando clave_curso contra el claveCurso guardado
// del curso que se esta escaneando, no contra un id numerico.
data class QrData(
    val matricula: String,
    val clave_curso: String,
    val clave_materia: String,
    val id_profesor: Int,
    val token: String,
    val periodo: String,
    val cuatrimestre: Int
)