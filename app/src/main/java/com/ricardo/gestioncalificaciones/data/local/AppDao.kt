package com.ricardo.gestioncalificaciones.data.local

import androidx.room.*

@Dao
interface AppDao {

    // ── Cursos ──────────────────────────────────────────
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertarCurso(curso: CursoEntity)

    @Query("SELECT * FROM cursos")
    suspend fun obtenerCursos(): List<CursoEntity>

    @Query("SELECT * FROM cursos WHERE id = :cursoId")
    suspend fun obtenerCurso(cursoId: Int): CursoEntity?

    @Query("DELETE FROM cursos WHERE id = :cursoId")
    suspend fun eliminarCurso(cursoId: Int)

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
}