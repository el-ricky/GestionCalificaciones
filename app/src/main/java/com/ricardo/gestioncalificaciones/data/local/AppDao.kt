package com.ricardo.gestioncalificaciones.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface AppDao {

    // ── Sesion del profesor ────────────────────────────────
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun guardarProfesorSesion(profesor: ProfesorEntity)

    @Query("SELECT * FROM profesor_sesion LIMIT 1")
    suspend fun obtenerProfesorSesion(): ProfesorEntity?

    @Query("SELECT * FROM profesor_sesion LIMIT 1")
    fun observarProfesorSesion(): Flow<ProfesorEntity?>

    @Query("UPDATE profesor_sesion SET activo = :activo WHERE id = :id")
    suspend fun actualizarActivoProfesorSesion(id: Int, activo: Boolean)

    @Query("UPDATE profesor_sesion SET ultimaVerificacion = :timestamp WHERE id = :id")
    suspend fun actualizarUltimaVerificacionProfesorSesion(id: Int, timestamp: Long)

    @Query("DELETE FROM profesor_sesion")
    suspend fun borrarProfesorSesion()

    // ── Cursos ──────────────────────────────────────────
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertarCurso(curso: CursoEntity)

    @Query("SELECT * FROM cursos")
    suspend fun obtenerCursos(): List<CursoEntity>

    @Query("SELECT * FROM cursos WHERE id = :cursoId")
    suspend fun obtenerCurso(cursoId: Int): CursoEntity?

    @Query("DELETE FROM cursos WHERE id = :cursoId")
    suspend fun eliminarCurso(cursoId: Int)

    @Query("SELECT * FROM cursos WHERE visible = 1")
    suspend fun obtenerCursosVisibles(): List<CursoEntity>

    @Query("SELECT * FROM cursos WHERE visible = 0")
    suspend fun obtenerCursosOcultos(): List<CursoEntity>

    @Query("UPDATE cursos SET visible = :visible WHERE id = :cursoId")
    suspend fun actualizarVisibilidad(cursoId: Int, visible: Boolean)

    @Query("UPDATE cursos SET tieneDetalle = :tieneDetalle WHERE id = :cursoId")
    suspend fun actualizarTieneDetalle(cursoId: Int, tieneDetalle: Boolean)

    @Query("UPDATE cursos SET ultimoGrupoSeleccionado = :grupo WHERE id = :cursoId")
    suspend fun actualizarUltimoGrupoSeleccionado(cursoId: Int, grupo: String)

    // ── Alumnos ──────────────────────────────────────────
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertarAlumnos(alumnos: List<AlumnoEntity>)

    @Query("SELECT * FROM alumnos WHERE cursoId = :cursoId")
    suspend fun obtenerAlumnos(cursoId: Int): List<AlumnoEntity>

    @Query("SELECT * FROM alumnos WHERE matricula = :matricula AND cursoId = :cursoId")
    suspend fun obtenerAlumno(matricula: String, cursoId: Int): AlumnoEntity?

    @Query("DELETE FROM alumnos WHERE cursoId = :cursoId")
    suspend fun eliminarAlumnos(cursoId: Int)

    @Query("""
        UPDATE alumnos SET 
        totalFirmas_mes1 = :mes1,
        totalFirmas_mes2 = :mes2,
        totalFirmas_mes3 = :mes3
        WHERE matricula = :matricula AND cursoId = :cursoId
    """)
    suspend fun actualizarTotalFirmas(
        matricula: String,
        cursoId: Int,
        mes1: Int,
        mes2: Int,
        mes3: Int
    )

    @Query("""
        UPDATE alumnos SET 
        firmasExcel_mes1 = :excelMes1,
        firmasExcel_mes2 = :excelMes2,
        firmasExcel_mes3 = :excelMes3,
        firmasMovil_mes1 = :movilMes1,
        firmasMovil_mes2 = :movilMes2,
        firmasMovil_mes3 = :movilMes3
        WHERE matricula = :matricula AND cursoId = :cursoId
    """)
    suspend fun actualizarFirmasDetalle(
        matricula: String,
        cursoId: Int,
        excelMes1: Int,
        excelMes2: Int,
        excelMes3: Int,
        movilMes1: Int,
        movilMes2: Int,
        movilMes3: Int
    )

    // ── Maximos por grupo ─────────────────────────────────
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertarMaximosGrupo(maximos: List<MaximoGrupoEntity>)

    @Query("SELECT * FROM maximos_grupo WHERE cursoId = :cursoId AND mes = :mes")
    suspend fun obtenerMaximosGrupo(cursoId: Int, mes: Int): List<MaximoGrupoEntity>

    @Query("DELETE FROM maximos_grupo WHERE cursoId = :cursoId")
    suspend fun eliminarMaximosGrupo(cursoId: Int)

    // ── Firmas locales ───────────────────────────────────
    @Insert
    suspend fun insertarFirma(firma: FirmaLocalEntity)

    @Query("SELECT * FROM firmas_locales WHERE sincronizada = 0")
    suspend fun obtenerFirmasPendientes(): List<FirmaLocalEntity>

    @Query("SELECT * FROM firmas_locales WHERE cursoId = :cursoId AND mes = :mes AND sincronizada = 0")
    suspend fun obtenerFirmasPendientesCurso(cursoId: Int, mes: Int): List<FirmaLocalEntity>

    @Query("SELECT COUNT(*) FROM firmas_locales WHERE matricula = :matricula AND cursoId = :cursoId AND mes = :mes AND sincronizada = 0")
    suspend fun contarFirmasPendientes(matricula: String, cursoId: Int, mes: Int): Int

    @Query("UPDATE firmas_locales SET sincronizada = 1 WHERE id = :firmaId")
    suspend fun marcarFirmaSincronizada(firmaId: Int)

    @Query("SELECT COUNT(*) FROM firmas_locales WHERE cursoId = :cursoId AND sincronizada = 0")
    suspend fun contarFirmasPendientesCurso(cursoId: Int): Int

    @Query("DELETE FROM firmas_locales WHERE cursoId = :cursoId")
    suspend fun eliminarFirmasCurso(cursoId: Int)

}