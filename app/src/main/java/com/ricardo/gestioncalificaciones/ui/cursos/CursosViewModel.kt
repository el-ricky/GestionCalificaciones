package com.ricardo.gestioncalificaciones.ui.cursos

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ricardo.gestioncalificaciones.data.local.LocalRepository
import com.ricardo.gestioncalificaciones.data.local.SyncSignal
import com.ricardo.gestioncalificaciones.data.model.Curso
import com.ricardo.gestioncalificaciones.data.model.CursoDetalle
import com.ricardo.gestioncalificaciones.data.model.FirmaSincronizar
import com.ricardo.gestioncalificaciones.data.model.SincronizarRequest
import com.ricardo.gestioncalificaciones.data.network.RetrofitInstance
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

class CursosViewModel(
    private val context: Context,
    private val idProfesor: Int
) : ViewModel() {

    private val localRepo = LocalRepository(context)

    private val _cursos = MutableStateFlow<List<Curso>>(emptyList())
    val cursos: StateFlow<List<Curso>> = _cursos

    private val _cargando = MutableStateFlow(false)
    val cargando: StateFlow<Boolean> = _cargando

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    private val _cursosDescargados = MutableStateFlow<Set<Int>>(emptySet())
    val cursosDescargados: StateFlow<Set<Int>> = _cursosDescargados

    private val _firmasPendientesPorCurso = MutableStateFlow<Map<Int, Int>>(emptyMap())
    val firmasPendientesPorCurso: StateFlow<Map<Int, Int>> = _firmasPendientesPorCurso

    private val _descargando = MutableStateFlow<Set<Int>>(emptySet())
    val descargando: StateFlow<Set<Int>> = _descargando

    private val _sincronizando = MutableStateFlow<Set<Int>>(emptySet())
    val sincronizando: StateFlow<Set<Int>> = _sincronizando

    private val _mensajeSincronizacion = MutableStateFlow<String?>(null)
    val mensajeSincronizacion: StateFlow<String?> = _mensajeSincronizacion

    // BottomSheet de cursos ocultos (antes era "ver todos")
    private val _mostrarBottomSheet = MutableStateFlow(false)
    val mostrarBottomSheet: StateFlow<Boolean> = _mostrarBottomSheet

    private val _cargandoCursosOcultos = MutableStateFlow(false)
    val cargandoCursosOcultos: StateFlow<Boolean> = _cargandoCursosOcultos

    private val _cursosOcultos = MutableStateFlow<List<Curso>>(emptyList())
    val cursosOcultos: StateFlow<List<Curso>> = _cursosOcultos

    // Cursos que se estan mostrando (re-descargando detalle) en este momento
    private val _mostrando = MutableStateFlow<Set<Int>>(emptySet())
    val mostrando: StateFlow<Set<Int>> = _mostrando

    // Cursos que se estan ocultando en este momento
    private val _ocultando = MutableStateFlow<Set<Int>>(emptySet())
    val ocultando: StateFlow<Set<Int>> = _ocultando

    private val _fechasDescarga = MutableStateFlow<Map<Int, Long>>(emptyMap())
    val fechasDescarga: StateFlow<Map<Int, Long>> = _fechasDescarga

    // Indica si el proceso de sincronizacion automatica en segundo plano
    // esta corriendo en este momento (para mostrar un indicador sutil en la UI)
    private val _sincronizandoAutomatico = MutableStateFlow(false)
    val sincronizandoAutomatico: StateFlow<Boolean> = _sincronizandoAutomatico

    private val _ultimaSincronizacionAuto = MutableStateFlow<Long?>(null)
    val ultimaSincronizacionAuto: StateFlow<Long?> = _ultimaSincronizacionAuto

    // Job del temporizador de sincronizacion automatica. Vive mientras el
    // ViewModel esta vivo, es decir, mientras la app esta abierta en memoria.
    // Se cancela solo en onCleared(). No usa WorkManager: si la app se cierra
    // o el proceso muere, este ciclo se detiene (comportamiento esperado).
    private var syncAutomaticoJob: Job? = null

    init {
        // 1. Carga inmediata desde Room: la app es utilizable sin internet
        // desde el primer instante, sin spinner ni bloqueo.
        cargarEstadoLocal()
        // 2. Intento de refresco silencioso contra el servidor. Si hay
        // internet, actualiza Room y la lista en segundo plano; si no hay
        // internet, simplemente no pasa nada (no hay spinner ni mensaje
        // de error que mostrar, porque el punto 1 ya dejo la pantalla lista).
        refrescarListaSilenciosamente()
        // 3. Timer de sincronizacion automatica de firmas cada 3 minutos.
        iniciarSincronizacionAutomatica()
    }

    // Cada 3 minutos, mientras la app esta abierta: para cada curso visible
    // que tenga detalle descargado, sube las firmas pendientes (si hay) y
    // siempre vuelve a bajar el detalle del curso por si hubo cambios desde
    // la web. No muestra dialogo de resultado, para no interrumpir al profesor.
    private fun iniciarSincronizacionAutomatica(intervaloMinutos: Long = 1) {
        syncAutomaticoJob?.cancel()
        syncAutomaticoJob = viewModelScope.launch {
            while (isActive) {
                delay(intervaloMinutos * 60 * 1000L)
                ejecutarSincronizacionAutomatica()
            }
        }
    }

    private suspend fun ejecutarSincronizacionAutomatica() {
        _sincronizandoAutomatico.value = true
        val cursosAVerificar = _cursosDescargados.value
        cursosAVerificar.forEach { cursoId ->
            // Evita chocar con una sincronizacion manual del mismo curso
            // que el profesor haya disparado con el boton "Actualizar".
            if (cursoId !in _sincronizando.value) {
                sincronizarCursoInterno(cursoId, mostrarMensaje = false)
            }
        }
        // Tambien refresca la lista general de cursos (por si hay uno nuevo
        // o cambios de metadata), siempre en silencio.
        refrescarListaSilenciosamente()
        _ultimaSincronizacionAuto.value = System.currentTimeMillis()
        _sincronizandoAutomatico.value = false
    }

    // Version silenciosa: intenta traer la lista de cursos del servidor y
    // guardar su metadata ligera en Room, pero NUNCA toca _cargando ni
    // _error. Si no hay internet, falla sin que la persona lo note; si hay
    // internet, la lista de "Mis Cursos" y "Ver ocultos" queda al dia.
    // Se usa al abrir la app y dentro del timer automatico.
    private fun refrescarListaSilenciosamente() {
        RetrofitInstance.api.getCursos(idProfesor).enqueue(object : Callback<List<Curso>> {
            override fun onResponse(call: Call<List<Curso>>, response: Response<List<Curso>>) {
                if (response.isSuccessful) {
                    val cursosApi = response.body() ?: emptyList()
                    viewModelScope.launch {
                        sincronizarListaConServidor(cursosApi)
                        recargarListaVisible()
                        cargarFechasDescarga()
                        actualizarFirmasPendientes()
                    }
                }
                // Si no fue exitosa, no hacemos nada: Room ya es lo que se
                // esta mostrando desde el arranque.
            }

            override fun onFailure(call: Call<List<Curso>>, t: Throwable) {
                // Sin internet: no pasa nada, la pantalla ya se cargo desde
                // Room y no debe mostrar ningun error ni spinner por esto.
            }
        })
    }

    // Version EXPLICITA para el pull-to-refresh manual: aqui si es correcto
    // mostrar el spinner, porque el usuario deslizo pidiendo una actualizacion.
    fun cargarCursos() {
        _cargando.value = true
        _error.value = null

        RetrofitInstance.api.getCursos(idProfesor).enqueue(object : Callback<List<Curso>> {
            override fun onResponse(call: Call<List<Curso>>, response: Response<List<Curso>>) {
                _cargando.value = false
                if (response.isSuccessful) {
                    val cursosApi = response.body() ?: emptyList()
                    viewModelScope.launch {
                        sincronizarListaConServidor(cursosApi)
                        recargarListaVisible()
                        cargarFechasDescarga()
                        actualizarFirmasPendientes()
                    }
                } else {
                    cargarCursosLocales()
                }
            }

            override fun onFailure(call: Call<List<Curso>>, t: Throwable) {
                _cargando.value = false
                cargarCursosLocales()
            }
        })
    }

    // Guarda/actualiza la fila ligera de todos los cursos que reporta el
    // servidor (preservando visible/tieneDetalle si ya existian), y limpia
    // de Room cualquier curso (visible u oculto) que el servidor ya no
    // reporte en absoluto (curso eliminado de raiz en el sistema web).
    //
    // Un curso visible solo se borra si NO tiene firmas pendientes de
    // sincronizar: si las tiene, se conserva para no perder ese trabajo
    // del profesor, aunque el curso ya no exista del lado del servidor.
    private suspend fun sincronizarListaConServidor(cursosApi: List<Curso>) {
        cursosApi.forEach { curso ->
            localRepo.guardarCursoLigero(curso)
        }

        val idsApi = cursosApi.map { it.id }.toSet()
        var seEliminoAlgunoOculto = false

        val ocultosLocales = localRepo.obtenerCursosOcultos()
        ocultosLocales.forEach { entity ->
            if (entity.id !in idsApi) {
                localRepo.eliminarCurso(entity.id)
                seEliminoAlgunoOculto = true
            }
        }

        val visiblesLocales = localRepo.obtenerCursosDescargados()
        visiblesLocales.forEach { entity ->
            if (entity.id !in idsApi) {
                val pendientes = localRepo.contarFirmasPendientesCurso(entity.id)
                if (pendientes == 0) {
                    localRepo.eliminarCurso(entity.id)
                }
                // Si tiene pendientes, se conserva: se reintentara sincronizar
                // y el profesor puede verlo para exportar/revisar esas firmas.
            }
        }

        // Si el BottomSheet de "Ver ocultos" esta abierto en este momento,
        // se refresca solo para reflejar la limpieza sin que el usuario
        // tenga que cerrarlo y abrirlo de nuevo.
        if (seEliminoAlgunoOculto && _mostrarBottomSheet.value) {
            cargarCursosOcultos()
        }
    }

    // Reconstruye la lista visible en pantalla a partir de Room (fuente de verdad
    // para lo que se muestra), sin depender de que la respuesta del servidor
    // siga viva en memoria.
    private suspend fun recargarListaVisible() {
        val visibles = localRepo.obtenerCursosDescargados() // visible = true
        _cursos.value = visibles.map { entity ->
            Curso(
                id = entity.id,
                nombreMateria = entity.nombreMateria,
                periodoCodigo = entity.periodoCodigo,
                profesor = entity.profesor,
                carrera = entity.carrera,
                cuatrimestreNivel = entity.cuatrimestreNivel,
                anio = 0,
                periodoNumero = 0,
                drive = "",
                fechaRegistro = "",
                alumnos = entity.totalAlumnos,
                claveCurso = entity.claveCurso
            )
        }
        _cursosDescargados.value = localRepo.cursosDescargados()
    }

    private fun cargarCursosLocales() {
        viewModelScope.launch {
            recargarListaVisible()
            if (_cursos.value.isEmpty()) {
                _error.value = "Sin conexion y no hay cursos descargados"
            } else {
                _error.value = null
            }
        }
    }

    private fun cargarEstadoLocal() {
        viewModelScope.launch {
            recargarListaVisible()
            cargarFechasDescarga()
            actualizarFirmasPendientes()
        }
    }

    fun recargarEstadoLocal() {
        viewModelScope.launch {
            recargarListaVisible()
            cargarFechasDescarga()
            actualizarFirmasPendientes()
        }
    }

    private suspend fun cargarFechasDescarga() {
        val mapa = mutableMapOf<Int, Long>()
        localRepo.obtenerCursosDescargados().forEach { entity ->
            mapa[entity.id] = entity.fechaDescarga
        }
        _fechasDescarga.value = mapa
    }

    private suspend fun actualizarFirmasPendientes() {
        val mapa = mutableMapOf<Int, Int>()
        _cursosDescargados.value.forEach { cursoId ->
            mapa[cursoId] = localRepo.contarFirmasPendientesCurso(cursoId)
        }
        _firmasPendientesPorCurso.value = mapa
    }

    fun abrirBottomSheet() {
        _mostrarBottomSheet.value = true
        cargarCursosOcultos()
    }

    fun cerrarBottomSheet() {
        _mostrarBottomSheet.value = false
    }

    // Lee los cursos ocultos directo de Room: funciona con o sin internet,
    // porque la fila ligera de cada curso siempre vive en la base local.
    private fun cargarCursosOcultos() {
        _cargandoCursosOcultos.value = true
        viewModelScope.launch {
            val ocultos = localRepo.obtenerCursosOcultos()
            _cursosOcultos.value = ocultos.map { entity ->
                Curso(
                    id = entity.id,
                    nombreMateria = entity.nombreMateria,
                    periodoCodigo = entity.periodoCodigo,
                    profesor = entity.profesor,
                    carrera = entity.carrera,
                    cuatrimestreNivel = entity.cuatrimestreNivel,
                    anio = 0,
                    periodoNumero = 0,
                    drive = "",
                    fechaRegistro = "",
                    alumnos = entity.totalAlumnos,
                    claveCurso = entity.claveCurso
                )
            }
            _cargandoCursosOcultos.value = false
        }
    }

    // Oculta un curso: solo si no tiene firmas pendientes de sincronizar.
    // Devuelve true si se pudo ocultar, false si se bloqueo por pendientes.
    fun ocultarCurso(cursoId: Int) {
        viewModelScope.launch {
            val pendientes = localRepo.contarFirmasPendientesCurso(cursoId)
            if (pendientes > 0) {
                _mensajeSincronizacion.value =
                    "Sincroniza las $pendientes firmas pendientes antes de ocultar este curso"
                return@launch
            }
            _ocultando.value = _ocultando.value + cursoId
            localRepo.ocultarCurso(cursoId)
            recargarListaVisible()
            cargarFechasDescarga()
            actualizarFirmasPendientes()
            _ocultando.value = _ocultando.value - cursoId
        }
    }

    // Muestra un curso oculto: pide su detalle completo al servidor y lo
    // vuelve a guardar en Room. Requiere internet porque el detalle
    // (alumnos, firmas) no se conserva mientras el curso esta oculto.
    fun mostrarCurso(curso: Curso) {
        _mostrando.value = _mostrando.value + curso.id
        RetrofitInstance.api.getCursoDetalle(curso.id).enqueue(object : Callback<CursoDetalle> {
            override fun onResponse(call: Call<CursoDetalle>, response: Response<CursoDetalle>) {
                if (response.isSuccessful) {
                    viewModelScope.launch {
                        response.body()?.let { detalle ->
                            localRepo.guardarCurso(curso)
                            localRepo.guardarAlumnos(curso.id, detalle.alumnos)
                            descargarFirmasDeTodosLosMeses(curso.id, detalle.alumnos)
                            recargarListaVisible()
                            cargarFechasDescarga()
                            actualizarFirmasPendientes()
                            cargarCursosOcultos()
                        }
                        _mostrando.value = _mostrando.value - curso.id
                    }
                } else {
                    _mostrando.value = _mostrando.value - curso.id
                    _mensajeSincronizacion.value = "No se pudo mostrar el curso, intenta de nuevo"
                }
            }
            override fun onFailure(call: Call<CursoDetalle>, t: Throwable) {
                _mostrando.value = _mostrando.value - curso.id
                _mensajeSincronizacion.value = "Necesitas internet para mostrar este curso"
            }
        })
    }

    fun descargarCurso(curso: Curso) {
        _descargando.value = _descargando.value + curso.id
        RetrofitInstance.api.getCursoDetalle(curso.id).enqueue(object : Callback<CursoDetalle> {
            override fun onResponse(call: Call<CursoDetalle>, response: Response<CursoDetalle>) {
                if (response.isSuccessful) {
                    viewModelScope.launch {
                        response.body()?.let { detalle ->
                            // 1. Guardar curso y alumnos
                            localRepo.guardarCurso(curso)
                            localRepo.guardarAlumnos(curso.id, detalle.alumnos)

                            // 2. Descargar firmas de los 3 meses
                            descargarFirmasDeTodosLosMeses(curso.id, detalle.alumnos)

                            recargarListaVisible()
                            cargarFechasDescarga()
                            actualizarFirmasPendientes()
                        }
                        _descargando.value = _descargando.value - curso.id
                    }
                } else {
                    _descargando.value = _descargando.value - curso.id
                }
            }
            override fun onFailure(call: Call<CursoDetalle>, t: Throwable) {
                _descargando.value = _descargando.value - curso.id
            }
        })
    }

    private suspend fun descargarFirmasDeTodosLosMeses(cursoId: Int, alumnos: List<com.ricardo.gestioncalificaciones.data.model.Alumno>) {
        // Inicializar todos los alumnos con 0
        val mapaTotales = mutableMapOf<String, MutableList<Int>>()
        val mapaExcel = mutableMapOf<String, MutableList<Int>>()
        val mapaMovil = mutableMapOf<String, MutableList<Int>>()
        // maximosPorMes[mes] = mapa de grupo -> maximo, para ese mes
        val maximosPorMes = mutableMapOf<Int, MutableMap<String, Int>>()
        alumnos.forEach { alumno ->
            mapaTotales[alumno.matricula] = mutableListOf(0, 0, 0)
            mapaExcel[alumno.matricula] = mutableListOf(0, 0, 0)
            mapaMovil[alumno.matricula] = mutableListOf(0, 0, 0)
        }

        // Para cada mes, obtener las firmas
        for (mes in 1..3) {
            try {
                val response = withContext(Dispatchers.IO) {
                    RetrofitInstance.api.getFirmasCurso(cursoId, mes).execute()
                }
                if (response.isSuccessful) {
                    response.body()?.let { firmasResponse ->
                        val maximosDelMes = mutableMapOf<String, Int>()
                        firmasResponse.grupos.forEach { grupo ->
                            maximosDelMes[grupo.grupo] = grupo.max_firmas_grupo
                            grupo.alumnos.forEach { alumnoFirmas ->
                                val totales = mapaTotales[alumnoFirmas.matricula]
                                val excel = mapaExcel[alumnoFirmas.matricula]
                                val movil = mapaMovil[alumnoFirmas.matricula]
                                val idx = mes - 1
                                totales?.set(idx, alumnoFirmas.total_firmas)
                                excel?.set(idx, alumnoFirmas.total_firmas_excel)
                                movil?.set(idx, alumnoFirmas.total_firmas_movil)
                            }
                        }
                        maximosPorMes[mes] = maximosDelMes
                    }
                }
            } catch (e: Exception) {
                android.util.Log.e("CursosViewModel", "Error al descargar firmas del mes $mes: ${e.message}")
            }
        }

        // Guardar todos los totales en SQLite
        mapaTotales.forEach { (matricula, totales) ->
            localRepo.guardarTotalFirmas(
                matricula = matricula,
                cursoId = cursoId,
                mes1 = totales[0],
                mes2 = totales[1],
                mes3 = totales[2]
            )
        }
        // Guardar el detalle excel/movil en SQLite
        mapaExcel.forEach { (matricula, excel) ->
            val movil = mapaMovil[matricula] ?: mutableListOf(0, 0, 0)
            localRepo.guardarFirmasDetalle(
                matricula = matricula,
                cursoId = cursoId,
                excelMes1 = excel[0],
                excelMes2 = excel[1],
                excelMes3 = excel[2],
                movilMes1 = movil[0],
                movilMes2 = movil[1],
                movilMes3 = movil[2]
            )
        }
        // Guardar los maximos por grupo de cada uno de los 3 meses
        maximosPorMes.forEach { (mes, maximos) ->
            localRepo.guardarMaximosGrupo(cursoId, mes, maximos)
        }
    }

    // Sincronizacion manual: la dispara el boton "Actualizar" del profesor.
    // Siempre muestra el dialogo con el resultado.
    fun sincronizarCurso(cursoId: Int) {
        viewModelScope.launch {
            sincronizarCursoInterno(cursoId, mostrarMensaje = true)
        }
    }

    // Nucleo real de la sincronizacion, compartido entre el boton manual y
    // el timer automatico. Sube firmas pendientes (si hay) y SIEMPRE vuelve
    // a bajar el detalle del curso, haya o no habido pendientes que subir,
    // para reflejar cambios hechos desde la web.
    private suspend fun sincronizarCursoInterno(cursoId: Int, mostrarMensaje: Boolean) {
        _sincronizando.value = _sincronizando.value + cursoId

        // El backend identifica al curso por claveCurso (string estable),
        // no por el id numerico interno de la app.
        val cursoEntity = localRepo.obtenerCursoEntity(cursoId)
        val claveCurso = cursoEntity?.claveCurso

        if (claveCurso.isNullOrBlank()) {
            _sincronizando.value = _sincronizando.value - cursoId
            if (mostrarMensaje) {
                _mensajeSincronizacion.value =
                    "Este curso aun no tiene clave de sincronizacion. Actualiza la lista de cursos con internet e intenta de nuevo."
            }
            return
        }

        val firmasPendientes = localRepo.obtenerFirmasPendientes()
            .filter { it.cursoId == cursoId }

        var exitosas = 0
        var fallidas = 0

        if (firmasPendientes.isNotEmpty()) {
            val firmasPorMes = firmasPendientes.groupBy { it.mes }

            firmasPorMes.forEach { (mes, firmasDelMes) ->
                val firmasPorAlumno = firmasDelMes
                    .groupBy { it.matricula }
                    .map { (matricula, firmas) ->
                        FirmaSincronizar(
                            matricula = matricula,
                            token = firmas.first().token,
                            cantidad = firmas.size
                        )
                    }

                val body = SincronizarRequest(
                    clave_curso = claveCurso,
                    mes = mes,
                    firmas = firmasPorAlumno
                )

                android.util.Log.d("SyncDebug", "Enviando: curso=$claveCurso mes=$mes firmas=$firmasPorAlumno")

                try {
                    val result = withContext(Dispatchers.IO) {
                        RetrofitInstance.api.sincronizarFirmas(body).execute()
                    }
                    android.util.Log.d(
                        "SyncDebug",
                        "Respuesta codigo=${result.code()} exitoso=${result.isSuccessful} " +
                                "body=${result.body()} errorBody=${result.errorBody()?.string()}"
                    )
                    if (result.isSuccessful && result.body()?.success == true) {
                        firmasDelMes.forEach { firma ->
                            localRepo.marcarFirmaSincronizada(firma.id)
                        }
                        exitosas += firmasDelMes.size
                    } else {
                        fallidas += firmasDelMes.size
                    }
                } catch (e: Exception) {
                    android.util.Log.e("SyncDebug", "Excepcion al sincronizar: ${e.message}", e)
                    fallidas += firmasDelMes.size
                }
            }
        }

        // Siempre se intenta bajar el detalle actualizado del curso, incluso
        // si no habia nada pendiente que subir: puede haber cambios hechos
        // desde la web (firmas registradas por Excel, por ejemplo).
        try {
            val cursoActual = _cursos.value.find { it.id == cursoId }
            cursoActual?.let { curso ->
                val result = withContext(Dispatchers.IO) {
                    RetrofitInstance.api.getCursoDetalle(cursoId).execute()
                }
                if (result.isSuccessful) {
                    result.body()?.let { detalle ->
                        localRepo.guardarCurso(curso)
                        localRepo.guardarAlumnos(cursoId, detalle.alumnos)
                        descargarFirmasDeTodosLosMeses(cursoId, detalle.alumnos)
                    }
                }
            }
        } catch (e: Exception) {
            // Sin internet o fallo de red: no bloquea, se reintenta en el
            // siguiente ciclo automatico o cuando el profesor use el boton.
        }

        actualizarFirmasPendientes()
        recargarListaVisible()
        _sincronizando.value = _sincronizando.value - cursoId

        // Avisa a cualquier pantalla abierta (como AlumnosScreen) que Room
        // se actualizo para este curso, para que se refresque sola sin
        // esperar a que el usuario deslice o navegue.
        SyncSignal.notificar(cursoId)

        if (mostrarMensaje) {
            _mensajeSincronizacion.value = when {
                firmasPendientes.isEmpty() -> "No hay firmas pendientes"
                else -> "$exitosas firmas sincronizadas" +
                        if (fallidas > 0) ", $fallidas fallidas" else ""
            }
        }
    }

    fun limpiarMensajeSincronizacion() {
        _mensajeSincronizacion.value = null
    }

    override fun onCleared() {
        super.onCleared()
        syncAutomaticoJob?.cancel()
    }

    class Factory(private val context: Context, private val idProfesor: Int) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            @Suppress("UNCHECKED_CAST")
            return CursosViewModel(context, idProfesor) as T
        }
    }
}