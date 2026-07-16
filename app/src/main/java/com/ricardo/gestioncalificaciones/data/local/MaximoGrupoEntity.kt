package com.ricardo.gestioncalificaciones.data.local

import androidx.room.Entity

// Guarda el maximo de firmas de cada grupo (max_firmas_grupo del servidor)
// para poder mostrarlo en la Card de AlumnosScreen incluso sin internet.
// Clave compuesta cursoId+mes+grupo porque el maximo puede variar por mes.
@Entity(tableName = "maximos_grupo", primaryKeys = ["cursoId", "mes", "grupo"])
data class MaximoGrupoEntity(
    val cursoId: Int,
    val mes: Int,
    val grupo: String,
    val maximo: Int
)
