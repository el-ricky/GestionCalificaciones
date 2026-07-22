package com.ricardo.gestioncalificaciones.navigation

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
import com.ricardo.gestioncalificaciones.data.local.SessionRepository
import com.ricardo.gestioncalificaciones.ui.cursos.AlumnosScreen
import com.ricardo.gestioncalificaciones.ui.cursos.CursosScreen
import com.ricardo.gestioncalificaciones.ui.cursos.ScannerScreen
import com.ricardo.gestioncalificaciones.ui.login.AuthViewModel
import com.ricardo.gestioncalificaciones.ui.login.BiometricLockScreen
import com.ricardo.gestioncalificaciones.ui.login.LoginScreen
import kotlinx.coroutines.launch

// Rutas que SI se recuerdan entre sesiones (pantallas reales de trabajo).
// "auth_gate" nunca se guarda como ultima ruta, para no quedar atrapado ahi.
private fun rutaEsRecordable(ruta: String?): Boolean {
    if (ruta == null) return false
    return ruta.startsWith("cursos") || ruta.startsWith("alumnos/") || ruta.startsWith("scanner/")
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
                            desbloqueado = true
                            // Se reconstruye el backstack completo (Cursos ->
                            // Alumnos -> Scanner segun corresponda) en vez de
                            // saltar directo a la pantalla final. Si solo se
                            // navegara al destino final, el boton "Atras"
                            // quedaria sin nada debajo y la app se trababa al
                            // intentar regresar.
                            val ruta = ultimaRuta
                            navController.navigate("cursos") {
                                popUpTo("auth_gate") { inclusive = true }
                            }
                            if (ruta != null && ruta.startsWith("alumnos/")) {
                                navController.navigate(ruta)
                            } else if (ruta != null && ruta.startsWith("scanner/")) {
                                // Un Scanner guardado siempre vino de una
                                // pantalla de Alumnos: se reconstruye esa
                                // pantalla intermedia a partir de los mismos
                                // datos que trae la ruta de Scanner, para que
                                // "Atras" desde Scanner regrese a Alumnos.
                                // Los segmentos de texto ya vienen codificados
                                // con Uri.encode dentro de "ruta", por eso se
                                // insertan tal cual (sin volver a codificar).
                                val partes = ruta.removePrefix("scanner/").split("/")
                                if (partes.size >= 6) {
                                    val cursoId = partes[0]
                                    val mes = partes[1]
                                    val nombreCurso = partes[2]
                                    val periodoCodigo = partes[3]
                                    val cuatrimestreNivel = partes[4]
                                    val profesor = partes[5]
                                    navController.navigate(
                                        "alumnos/$cursoId/0/$nombreCurso/$periodoCodigo/$cuatrimestreNivel/$profesor/${Uri.encode("")}/$mes"
                                    )
                                    navController.navigate(ruta)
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