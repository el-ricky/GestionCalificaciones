package com.ricardo.gestioncalificaciones.navigation

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.ricardo.gestioncalificaciones.data.local.LocalRepository
import com.ricardo.gestioncalificaciones.data.local.SessionRepository
import com.ricardo.gestioncalificaciones.data.network.RetrofitInstance
import com.ricardo.gestioncalificaciones.data.sync.SesionValidador
import com.ricardo.gestioncalificaciones.ui.cursos.AlumnosScreen
import com.ricardo.gestioncalificaciones.ui.cursos.CursosScreen
import com.ricardo.gestioncalificaciones.ui.cursos.ScannerScreen
import com.ricardo.gestioncalificaciones.ui.login.AuthViewModel
import com.ricardo.gestioncalificaciones.ui.login.BiometricLockScreen
import com.ricardo.gestioncalificaciones.ui.login.LoginScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// Rutas que SI se recuerdan entre sesiones (pantallas reales de trabajo).
// "auth_gate" nunca se guarda como ultima ruta, para no quedar atrapado ahi.
private fun rutaEsRecordable(ruta: String?): Boolean {
    if (ruta == null) return false
    return ruta.startsWith("cursos") || ruta.startsWith("alumnos/") || ruta.startsWith("scanner/")
}

// El primer segmento de una ruta "alumnos/{cursoId}/..." o
// "scanner/{cursoId}/..." es siempre el cursoId.
private fun extraerCursoId(ruta: String): Int? {
    val partes = ruta.split("/")
    return if (partes.size >= 2) partes[1].toIntOrNull() else null
}

// Verifica contra el servidor que el curso de la ruta restaurada siga
// existiendo para el profesor (pudo haber sido eliminado desde la
// plataforma web mientras la app estaba cerrada). Si el servidor confirma
// que ya no existe, se limpia de Room para que tampoco quede huerfano ahi.
// Si no se puede verificar (sin internet, profesorId desconocido, error de
// red), se asume vigente: offline-first, no se borra nada sin confirmacion.
private suspend fun rutaGuardadaSigueVigente(
    context: Context,
    ruta: String?,
    idProfesor: Int?
): Boolean {
    if (ruta == null) return true
    if (!ruta.startsWith("alumnos/") && !ruta.startsWith("scanner/")) return true
    val cursoId = extraerCursoId(ruta) ?: return true
    if (idProfesor == null) return true

    return try {
        val response = withContext(Dispatchers.IO) {
            RetrofitInstance.api.getCursos(idProfesor).execute()
        }
        if (!response.isSuccessful) return true
        val cursosApi = response.body() ?: return true
        val sigueExistiendo = cursosApi.any { it.id == cursoId }
        if (!sigueExistiendo) {
            LocalRepository(context).eliminarCurso(cursoId)
        }
        sigueExistiendo
    } catch (e: Exception) {
        true
    }
}

@Composable
fun AppNavigation(
    modifier: Modifier = Modifier,
    permisoCamaraConcedido: Boolean = false,
    onPedirPermisoCamara: () -> Unit = {}
) {

    val context = LocalContext.current
    val sessionRepo = remember { SessionRepository(context) }
    val scope = rememberCoroutineScope()

    val navController = rememberNavController()
    val authViewModel: AuthViewModel = viewModel(
        factory = AuthViewModel.Factory(context)
    )

    val haySesionGuardada by authViewModel.haySesionGuardada.collectAsState()
    val profesorId by authViewModel.profesorId.collectAsState()
    val profesorNombre by authViewModel.profesorNombre.collectAsState()

    // Mientras no se sabe si hay sesion guardada (arranque de la app),
    // no se decide ninguna pantalla todavia, para evitar un parpadeo
    // hacia Login antes de confirmar que en realidad si habia sesion.
    if (haySesionGuardada == null) {
        return
    }

    var desbloqueado by remember { mutableStateOf(false) }

    // Ruta guardada de la sesion anterior (Cursos/Alumnos/Scanner con sus
    // argumentos). Se lee una sola vez al arrancar; null mientras no se ha
    // terminado de leer o si nunca hubo una ruta guardada.
    var ultimaRuta by remember { mutableStateOf<String?>(null) }
    var ultimaRutaCargada by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        ultimaRuta = sessionRepo.obtenerUltimaRuta()
        ultimaRutaCargada = true
    }

    // Chequeo de sesion al abrir la app: ademas del respaldo periodico que
    // corre en segundo plano (SyncWorker), esto confirma de una vez si hay
    // internet disponible justo al entrar. Best-effort: si no hay internet
    // o falla, no bloquea nada, la app sigue con huella normal.
    LaunchedEffect(Unit) {
        SesionValidador(context).verificar()
    }

    // En cuanto la sesion local (Room) quede marcada como inactiva -sea
    // porque este chequeo la detecto, o porque el SyncWorker la detecto
    // mientras la app estaba cerrada- se cierra sesion sola y se manda a
    // Login con un mensaje, en vez de dejar al profesor entrar con huella
    // a una cuenta que el servidor ya no reconoce.
    LaunchedEffect(Unit) {
        LocalRepository(context).observarProfesorSesion().collect { profesor ->
            if (profesor != null && !profesor.activo) {
                authViewModel.cerrarSesionPorInvalidez(
                    "Tu sesión ya no es válida (la cuenta fue desactivada o la contraseña cambió). Vuelve a iniciar sesión."
                )
                desbloqueado = false
                // Saca de encima cualquier pantalla en la que estuviera
                // (Cursos/Alumnos/Scanner) y deja solo Login en el backstack.
                navController.navigate("auth_gate") {
                    popUpTo(0) { inclusive = true }
                }
            }
        }
    }

    // Cada vez que cambia la pantalla activa, si es una pantalla "recordable"
    // (Cursos/Alumnos/Scanner), se guarda esa ruta completa con argumentos
    // para poder restaurarla la proxima vez que se abra la app. Se
    // reconstruye a mano por destino (no con reemplazo generico de texto)
    // para volver a codificar correctamente los argumentos de tipo String
    // con Uri.encode, tal como se hizo al navegar la primera vez.
    val backStackEntry by navController.currentBackStackEntryAsState()
    LaunchedEffect(backStackEntry) {
        val destino = backStackEntry?.destination?.route
        val args = backStackEntry?.arguments

        val ruta: String? = when {
            destino == "cursos" -> "cursos"

            destino?.startsWith("alumnos/") == true && args != null -> {
                val cursoId = args.getInt("cursoId")
                val totalAlumnos = args.getInt("totalAlumnos")
                val nombreMateria = args.getString("nombreMateria") ?: ""
                val periodoCodigo = args.getString("periodoCodigo") ?: ""
                val cuatrimestreNivel = args.getInt("cuatrimestreNivel")
                val profesor = args.getString("profesor") ?: ""
                val carrera = args.getString("carrera") ?: ""
                val mesInicial = args.getInt("mesInicial")
                "alumnos/$cursoId/$totalAlumnos/${Uri.encode(nombreMateria)}/${Uri.encode(periodoCodigo)}/$cuatrimestreNivel/${Uri.encode(profesor)}/${Uri.encode(carrera)}/$mesInicial"
            }

            destino?.startsWith("scanner/") == true && args != null -> {
                val cursoId = args.getInt("cursoId")
                val mes = args.getInt("mes")
                val nombreCurso = args.getString("nombreCurso") ?: ""
                val periodoCodigo = args.getString("periodoCodigo") ?: ""
                val cuatrimestreNivel = args.getInt("cuatrimestreNivel")
                val profesor = args.getString("profesor") ?: ""
                "scanner/$cursoId/$mes/${Uri.encode(nombreCurso)}/${Uri.encode(periodoCodigo)}/$cuatrimestreNivel/${Uri.encode(profesor)}"
            }

            else -> null
        }

        if (ruta != null) {
            sessionRepo.guardarUltimaRuta(ruta)
        }
    }

    NavHost(
        navController = navController,
        startDestination = "auth_gate"
    ) {
        composable("auth_gate") {
            when {
                haySesionGuardada == false -> {
                    LoginScreen(
                        viewModel = authViewModel,
                        onLoginExitoso = {
                            desbloqueado = true
                            navController.navigate("cursos") {
                                popUpTo("auth_gate") { inclusive = true }
                            }
                        }
                    )
                }
                haySesionGuardada == true && !desbloqueado -> {
                    // Espera a que la ultima ruta ya se haya intentado leer
                    // de DataStore antes de mostrar el desbloqueo, para no
                    // navegar a "cursos" por defecto antes de tiempo.
                    if (!ultimaRutaCargada) return@composable

                    BiometricLockScreen(
                        nombreProfesor = profesorNombre,
                        onDesbloqueado = {
                            val ruta = ultimaRuta
                            scope.launch {
                                // El dialogo nativo de huella se muestra casi
                                // de inmediato al entrar a esta pantalla, pero
                                // la validacion de sesion contra el servidor
                                // (SesionValidador) es una llamada de red que
                                // puede tardar mas. Si para cuando la huella
                                // termino la sesion ya se invalido en Room,
                                // no se entra a Cursos aunque la huella haya
                                // sido correcta: se reconfirma aqui mismo,
                                // justo antes de navegar.
                                val profesorVigente = LocalRepository(context).obtenerProfesorSesion()
                                if (profesorVigente == null || !profesorVigente.activo) {
                                    return@launch
                                }

                                desbloqueado = true

                                // Antes de restaurar una pantalla de Alumnos/
                                // Scanner, confirmar contra el servidor que
                                // ese curso siga existiendo: pudo haber sido
                                // eliminado desde la plataforma web mientras
                                // la app estaba cerrada.
                                val rutaValida = rutaGuardadaSigueVigente(context, ruta, profesorId)

                                // Se reconstruye el backstack completo (Cursos ->
                                // Alumnos -> Scanner segun corresponda) en vez de
                                // saltar directo a la pantalla final. Si solo se
                                // navegara al destino final, el boton "Atras"
                                // quedaria sin nada debajo y la app se trababa al
                                // intentar regresar.
                                navController.navigate("cursos") {
                                    popUpTo("auth_gate") { inclusive = true }
                                }

                                if (!rutaValida) {
                                    // El curso ya no existe: se queda en Mis
                                    // Cursos, como si nunca hubiera habido una
                                    // ruta guardada.
                                    return@launch
                                }

                                if (ruta != null && ruta.startsWith("alumnos/")) {
                                    navController.navigate(ruta)
                                } else if (ruta != null && ruta.startsWith("scanner/")) {
                                    // No se reabre directo a la camara: si el
                                    // profesor cerro la app estando en el
                                    // Scanner, al volver a entrar se le manda
                                    // a la pantalla de Alumnos con el mismo
                                    // mes que tenia seleccionado, para que sea
                                    // el quien decida si quiere volver a
                                    // escanear. Los segmentos de texto ya
                                    // vienen codificados con Uri.encode dentro
                                    // de "ruta", por eso se insertan tal cual
                                    // (sin volver a codificar).
                                    val partes = ruta.removePrefix("scanner/").split("/")
                                    if (partes.size >= 6) {
                                        val cursoId = partes[0]
                                        val mes = partes[1]
                                        val nombreCurso = partes[2]
                                        val periodoCodigo = partes[3]
                                        val cuatrimestreNivel = partes[4]
                                        val profesor = partes[5]
                                        // La ruta de Scanner no trae "carrera" (no la
                                        // necesita), pero Navigation exige que CADA
                                        // segmento tenga al menos un caracter: un
                                        // segmento vacio hace que la ruta completa no
                                        // matchee ningun destino del grafo y la app se
                                        // cae. Se recupera el valor real desde Room; si
                                        // por algo no esta disponible, se usa un
                                        // placeholder no vacio en vez de "".
                                        val cursoIdInt = cursoId.toIntOrNull() ?: 0
                                        val carrera = LocalRepository(context)
                                            .obtenerCursoEntity(cursoIdInt)
                                            ?.carrera
                                            ?.takeIf { it.isNotBlank() }
                                            ?: "-"
                                        navController.navigate(
                                            "alumnos/$cursoId/0/$nombreCurso/$periodoCodigo/$cuatrimestreNivel/$profesor/${Uri.encode(carrera)}/$mes"
                                        )
                                    }
                                }
                            }
                        },
                        onCerrarSesion = {
                            scope.launch {
                                authViewModel.cerrarSesion()
                            }
                        }
                    )
                }
            }
        }

        composable("cursos") {
            val idProfesorActual = profesorId ?: 0
            CursosScreen(
                modifier = modifier,
                idProfesor = idProfesorActual,
                onCursoClick = { cursoId, nombreMateria, periodoCodigo, cuatrimestreNivel, profesor, carrera, alumnos ->
                    navController.navigate(
                        "alumnos/$cursoId/$alumnos/${Uri.encode(nombreMateria)}/${Uri.encode(periodoCodigo)}/$cuatrimestreNivel/${Uri.encode(profesor)}/${Uri.encode(carrera)}/1"
                    )
                },
                onCerrarSesion = {
                    scope.launch {
                        authViewModel.cerrarSesion()
                        desbloqueado = false
                        // Igual que en el cierre forzado por sesion invalida:
                        // limpia todo el backstack (Cursos/Alumnos/Scanner si
                        // estaba abierto) y deja solo Login.
                        navController.navigate("auth_gate") {
                            popUpTo(0) { inclusive = true }
                        }
                    }
                }
            )
        }

        composable(
            route = "alumnos/{cursoId}/{totalAlumnos}/{nombreMateria}/{periodoCodigo}/{cuatrimestreNivel}/{profesor}/{carrera}/{mesInicial}",
            arguments = listOf(
                navArgument("cursoId") { type = NavType.IntType },
                navArgument("totalAlumnos") { type = NavType.IntType },
                navArgument("nombreMateria") { type = NavType.StringType },
                navArgument("periodoCodigo") { type = NavType.StringType },
                navArgument("cuatrimestreNivel") { type = NavType.IntType },
                navArgument("profesor") { type = NavType.StringType },
                navArgument("carrera") { type = NavType.StringType },
                navArgument("mesInicial") { type = NavType.IntType; defaultValue = 1 }
            )
        ) { backStackEntryLocal ->
            val args = backStackEntryLocal.arguments
            val cursoId = args?.getInt("cursoId") ?: 0
            val nombreMateria = args?.getString("nombreMateria") ?: ""
            val periodoCodigo = args?.getString("periodoCodigo") ?: ""
            val cuatrimestreNivel = args?.getInt("cuatrimestreNivel") ?: 0
            val profesor = args?.getString("profesor") ?: ""
            val mesInicial = args?.getInt("mesInicial") ?: 1

            AlumnosScreen(
                cursoId = cursoId,
                totalAlumnos = args?.getInt("totalAlumnos") ?: 0,
                nombreMateria = nombreMateria,
                periodoCodigo = periodoCodigo,
                cuatrimestreNivel = cuatrimestreNivel,
                profesor = profesor,
                carrera = args?.getString("carrera") ?: "",
                mesInicial = mesInicial,
                onBack = { navController.popBackStack() },
                onEscanear = { mes ->
                    navController.navigate(
                        "scanner/$cursoId/$mes/${Uri.encode(nombreMateria)}/${Uri.encode(periodoCodigo)}/$cuatrimestreNivel/${Uri.encode(profesor)}"
                    )
                },
                onCursoEliminado = {
                    // Regresa a Mis Cursos limpiando todo lo que haya arriba
                    // (incluido Scanner si estaba abierto), no solo un paso
                    // atras como onBack.
                    navController.popBackStack("cursos", inclusive = false)
                },
                modifier = modifier
            )
        }

        composable(
            route = "scanner/{cursoId}/{mes}/{nombreCurso}/{periodoCodigo}/{cuatrimestreNivel}/{profesor}",
            arguments = listOf(
                navArgument("cursoId") { type = NavType.IntType },
                navArgument("mes") { type = NavType.IntType },
                navArgument("nombreCurso") { type = NavType.StringType },
                navArgument("periodoCodigo") { type = NavType.StringType },
                navArgument("cuatrimestreNivel") { type = NavType.IntType },
                navArgument("profesor") { type = NavType.StringType }
            )
        ) { backStackEntryLocal ->
            val args = backStackEntryLocal.arguments
            ScannerScreen(
                cursoId = args?.getInt("cursoId") ?: 0,
                mes = args?.getInt("mes") ?: 1,
                nombreCurso = args?.getString("nombreCurso") ?: "",
                periodoCodigo = args?.getString("periodoCodigo") ?: "",
                cuatrimestreNivel = args?.getInt("cuatrimestreNivel") ?: 0,
                profesor = args?.getString("profesor") ?: "",
                onBack = { navController.popBackStack() },
                modifier = modifier,
                permisoCamaraConcedido = permisoCamaraConcedido,
                onPedirPermisoCamara = onPedirPermisoCamara
            )
        }
    }
}