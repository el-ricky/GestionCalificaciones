package com.ricardo.gestioncalificaciones.data.local

import android.content.Context
import com.ricardo.gestioncalificaciones.data.model.Alumno
import com.ricardo.gestioncalificaciones.data.model.Curso
import kotlinx.coroutines.flow.Flow

class LocalRepository(context: Context) {

    private val dao = AppDatabase.getInstance(context).appDao()

    // ── Cursos ──────────────────────────────────────────

    // Guarda o actualiza SOLO la metadata ligera de un curso (lo que el profe
    // llamo "la tablita"): id, nombre, periodo, cuatrimestre, profesor.
    // Preserva visible/tieneDetalle si el curso ya existia en Room. Si es
    // un curso NUEVO (primera vez que la app lo ve, ej: primera apertura
    // en un celular limpio), nace OCULTO por defecto: el profesor decide
    // manualmente que cursos mostrar desde "Ver ocultos" -> "Mostrar".
    suspend fun guardarCursoLigero(curso: Curso) {
        val previo = dao.obtenerCurso(curso.id)
        dao.insertarCurso(
            CursoEntity(
                id = curso.id,
                nombreMateria = curso.nombreMateria,
                periodoCodigo = curso.periodoCodigo,
                profesor = curso.profesor,
                carrera = curso.carrera,
                cuatrimestreNivel = curso.cuatrimestreNivel,
                totalAlumnos = curso.alumnos,
                fechaDescarga = previo?.fechaDescarga ?: System.currentTimeMillis(),
                visible = previo?.visible ?: false,
                tieneDetalle = previo?.tieneDetalle ?: false,
                claveCurso = curso.claveCurso.ifBlank { previo?.claveCurso ?: "" },
                ultimoGrupoSeleccionado = previo?.ultimoGrupoSeleccionado ?: ""
            )
        )
    }

    // Guarda el curso completo y lo marca con detalle descargado y visible.
    // Se usa cuando se descarga por primera vez o se "muestra" un curso oculto.
    suspend fun guardarCurso(curso: Curso) {
        val previo = dao.obtenerCurso(curso.id)
        dao.insertarCurso(
            CursoEntity(
                id = curso.id,
                nombreMateria = curso.nombreMateria,
                periodoCodigo = curso.periodoCodigo,
                profesor = curso.profesor,
                carrera = curso.carrera,
                cuatrimestreNivel = curso.cuatrimestreNivel,
                totalAlumnos = curso.alumnos,
                fechaDescarga = System.currentTimeMillis(),
                visible = true,
                tieneDetalle = true,
                claveCurso = curso.claveCurso.ifBlank { previo?.claveCurso ?: "" },
                ultimoGrupoSeleccionado = previo?.ultimoGrupoSeleccionado ?: ""
            )
        )
    }

    // Devuelve la entidad completa (incluye claveCurso), usada al validar
    // QR y al armar la sincronizacion de firmas.
    suspend fun obtenerCursoEntity(cursoId: Int): CursoEntity? {
        return dao.obtenerCurso(cursoId)
    }

    suspend fun obtenerCursosDescargados(): List<CursoEntity> {
        return dao.obtenerCursosVisibles()
    }

    suspend fun obtenerCursosOcultos(): List<CursoEntity> {
        return dao.obtenerCursosOcultos()
    }

    suspend fun cursosDescargados(): Set<Int> {
        return dao.obtenerCursosVisibles()
            .filter { it.tieneDetalle }
            .map { it.id }
            .toSet()
    }

    // Borra el curso por completo: fila ligera, alumnos, firmas pendientes
    // de sincronizar y maximos por grupo. Se usa cuando el curso ya no
    // existe del lado del servidor (fue eliminado desde la web), caso en el
    // que no tiene sentido conservar firmas pendientes que nunca se van a
    // poder sincronizar contra un curso que ya no existe.
    suspend fun eliminarCurso(cursoId: Int) {
        dao.eliminarCurso(cursoId)
        dao.eliminarAlumnos(cursoId)
        dao.eliminarFirmasCurso(cursoId)
        dao.eliminarMaximosGrupo(cursoId)
    }

    suspend fun guardarUltimoGrupoSeleccionado(cursoId: Int, grupo: String) {
        dao.actualizarUltimoGrupoSeleccionado(cursoId, grupo)
    }

    // Oculta un curso: borra su detalle pesado (alumnos, firmas) de Room,
    // pero conserva la fila ligera en la tabla cursos.
    suspend fun ocultarCurso(cursoId: Int) {
        dao.eliminarAlumnos(cursoId)
        dao.actualizarVisibilidad(cursoId, false)
        dao.actualizarTieneDetalle(cursoId, false)
    }

    // Marca un curso como visible de nuevo. El detalle (alumnos/firmas) se
    // debe volver a descargar aparte, con guardarCurso + guardarAlumnos.
    suspend fun mostrarCurso(cursoId: Int) {
        dao.actualizarVisibilidad(cursoId, true)
    }

    // ── Alumnos ──────────────────────────────────────────
    suspend fun guardarAlumnos(cursoId: Int, alumnos: List<Alumno>) {
        // Leer los totales ya guardados para no perderlos al reinsertar
        val existentes = dao.obtenerAlumnos(cursoId).associateBy { it.matricula }

        val entities = alumnos.map { a ->
            val previo = existentes[a.matricula]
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
                // Preservar los totales ya descargados en vez de resetearlos a 0
                totalFirmas_mes1 = previo?.totalFirmas_mes1 ?: 0,
                totalFirmas_mes2 = previo?.totalFirmas_mes2 ?: 0,
                totalFirmas_mes3 = previo?.totalFirmas_mes3 ?: 0,
                firmasExcel_mes1 = previo?.firmasExcel_mes1 ?: 0,
                firmasExcel_mes2 = previo?.firmasExcel_mes2 ?: 0,
                firmasExcel_mes3 = previo?.firmasExcel_mes3 ?: 0,
                firmasMovil_mes1 = previo?.firmasMovil_mes1 ?: 0,
                firmasMovil_mes2 = previo?.firmasMovil_mes2 ?: 0,
                firmasMovil_mes3 = previo?.firmasMovil_mes3 ?: 0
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

    suspend fun guardarFirmasDetalle(
        matricula: String,
        cursoId: Int,
        excelMes1: Int,
        excelMes2: Int,
        excelMes3: Int,
        movilMes1: Int,
        movilMes2: Int,
        movilMes3: Int
    ) {
        dao.actualizarFirmasDetalle(
            matricula, cursoId,
            excelMes1, excelMes2, excelMes3,
            movilMes1, movilMes2, movilMes3
        )
    }

    suspend fun obtenerAlumnos(cursoId: Int): List<AlumnoEntity> {
        return dao.obtenerAlumnos(cursoId)
    }

    suspend fun verificarAlumno(matricula: String, cursoId: Int): AlumnoEntity? {
        return dao.obtenerAlumno(matricula, cursoId)
    }

    // ── Maximos por grupo ─────────────────────────────────

    suspend fun guardarMaximosGrupo(cursoId: Int, mes: Int, maximos: Map<String, Int>) {
        val entities = maximos.map { (grupo, max) ->
            MaximoGrupoEntity(cursoId = cursoId, mes = mes, grupo = grupo, maximo = max)
        }
        dao.insertarMaximosGrupo(entities)
    }

    suspend fun obtenerMaximosGrupo(cursoId: Int, mes: Int): Map<String, Int> {
        return dao.obtenerMaximosGrupo(cursoId, mes).associate { it.grupo to it.maximo }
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

    // ── Sesion del profesor ────────────────────────────────

    suspend fun guardarProfesorSesion(profesor: ProfesorEntity) {
        dao.guardarProfesorSesion(profesor)
    }

    suspend fun obtenerProfesorSesion(): ProfesorEntity? {
        return dao.obtenerProfesorSesion()
    }

    fun observarProfesorSesion(): Flow<ProfesorEntity?> {
        return dao.observarProfesorSesion()
    }

    suspend fun marcarProfesorInactivo(id: Int) {
        dao.actualizarActivoProfesorSesion(id, false)
    }

    suspend fun actualizarUltimaVerificacionProfesor(id: Int, timestamp: Long) {
        dao.actualizarUltimaVerificacionProfesorSesion(id, timestamp)
    }

    suspend fun borrarProfesorSesion() {
        dao.borrarProfesorSesion()
    }
}