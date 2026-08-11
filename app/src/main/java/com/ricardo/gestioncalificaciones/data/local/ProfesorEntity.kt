package com.ricardo.gestioncalificaciones.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

// Copia local del profesor logueado en este celular. Una sola fila (la del
// profesor actual). "activo" se pone en false cuando SesionValidador
// detecta que el servidor ya no reconoce el token (password cambiada o
// profesor desactivado); la UI observa esta tabla y cierra sesion sola
// cuando eso pasa.
@Entity(tableName = "profesor_sesion")
data class ProfesorEntity(
    @PrimaryKey val id: Int,
    val nombre: String,
    val token: String,
    val activo: Boolean = true,
    val ultimaVerificacion: Long = System.currentTimeMillis()
)
