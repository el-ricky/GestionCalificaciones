package com.ricardo.gestioncalificaciones.data.local

import android.content.Context
import com.ricardo.gestioncalificaciones.data.model.Alumno
import com.ricardo.gestioncalificaciones.data.model.Curso

class LocalRepository(context: Context) {

    private val dao = AppDatabase.getInstance(context).appDao()

    // ── Cursos ──────────────────────────────────────────

    suspend fun guardarCurso(curso: Curso) {
        dao.insertarCurso(
            CursoEntity(
                id = curso.id,
                nombreMateria = curso.nombreMateria,
                periodoCodigo = curso.periodoCodigo,
                profesor = curso.profesor,
                carrera = curso.carrera,
                cuatrimestreNivel = curso.cuatrimestreNivel,
                totalAlumnos = curso.alumnos
            )
        )
    }

    suspend fun obtenerCursosDescargados(): List<CursoEntity> {
        return dao.obtenerCursos()
    }

    suspend fun cursosDescargados(): Set<Int> {
        return dao.obtenerCursos().map { it.id }.toSet()
    }

    suspend fun eliminarCurso(cursoId: Int) {
        dao.eliminarCurso(cursoId)
        dao.eliminarAlumnos(cursoId)
    }

    // ── Alumnos ──────────────────────────────────────────
    suspend fun guardarAlumnos(cursoId: Int, alumnos: List<Alumno>) {
        val entities = alumnos.map { a ->
            AlumnoEntity(
                id = a.id,
                cursoId = cursoId,
                matricula = a.matricula,
                nombre = a.nombre,
                grupo = a.grupo,
                token = a.token,
                firmas_mes1 = a.firmas_mes1,
                proyecto_mes1 = a.proyecto_mes1,
                examen_mes1 = a.examen_mes1,
                total_mes1 = a.total_mes1,
                acta_mes1 = a.acta_mes1,
                firmas_mes2 = a.firmas_mes2,
                proyecto_mes2 = a.proyecto_mes2,
                examen_mes2 = a.examen_mes2,
                total_mes2 = a.total_mes2,
                acta_mes2 = a.acta_mes2,
                firmas_mes3 = a.firmas_mes3,
                proyecto_mes3 = a.proyecto_mes3,
                examen_mes3 = a.examen_mes3,
                total_mes3 = a.total_mes3,
                acta_mes3 = a.acta_mes3,
                totalFirmas_mes1 = 0,  // Inicializar en 0
                totalFirmas_mes2 = 0,  // Inicializar en 0
                totalFirmas_mes3 = 0   // Inicializar en 0
            )
        }
        dao.insertarAlumnos(entities)
    }


    suspend fun guardarTotalFirmas(
        matricula: String,
        cursoId: Int,
        mes1: Int,
        mes2: Int,
        mes3: Int
    ) {
        dao.actualizarTotalFirmas(matricula, cursoId, mes1, mes2, mes3)
    }

    suspend fun obtenerAlumnos(cursoId: Int): List<AlumnoEntity> {
        return dao.obtenerAlumnos(cursoId)
    }

    suspend fun verificarAlumno(matricula: String, cursoId: Int): AlumnoEntity? {
        return dao.obtenerAlumno(matricula, cursoId)
    }

    // ── Firmas locales ───────────────────────────────────

    suspend fun guardarFirmaLocal(
        alumno: AlumnoEntity,
        cursoId: Int,
        nombreCurso: String,
        profesor: String,
        mes: Int
    ) {
        dao.insertarFirma(
            FirmaLocalEntity(
                alumnoId = alumno.id,
                matricula = alumno.matricula,
                nombreAlumno = alumno.nombre,
                grupo = alumno.grupo,
                token = alumno.token,
                cursoId = cursoId,
                nombreCurso = nombreCurso,
                profesor = profesor,
                mes = mes
            )
        )
    }

    suspend fun obtenerFirmasPendientes(): List<FirmaLocalEntity> {
        return dao.obtenerFirmasPendientes()
    }

    suspend fun obtenerFirmasPendientesCurso(cursoId: Int, mes: Int): List<FirmaLocalEntity> {
        return dao.obtenerFirmasPendientesCurso(cursoId, mes)
    }

    suspend fun contarFirmasPendientes(matricula: String, cursoId: Int, mes: Int): Int {
        return dao.contarFirmasPendientes(matricula, cursoId, mes)
    }

    suspend fun marcarFirmaSincronizada(firmaId: Int) {
        dao.marcarFirmaSincronizada(firmaId)
    }

    suspend fun contarFirmasPendientesCurso(cursoId: Int): Int {
        return dao.contarFirmasPendientesCurso(cursoId)
    }
}