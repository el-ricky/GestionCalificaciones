package com.ricardo.gestioncalificaciones.navigation

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.ricardo.gestioncalificaciones.ui.cursos.AlumnosScreen
import com.ricardo.gestioncalificaciones.ui.cursos.CursosScreen
import com.ricardo.gestioncalificaciones.ui.cursos.ScannerScreen

@Composable
fun AppNavigation(modifier: Modifier = Modifier) {

    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = "cursos"
    ) {
        composable("cursos") {
            CursosScreen(
                modifier = modifier,
                onCursoClick = { cursoId, nombreMateria, periodoCodigo, cuatrimestreNivel, profesor, carrera, alumnos ->
                    navController.navigate(
                        "alumnos/$cursoId/$alumnos/${Uri.encode(nombreMateria)}/${Uri.encode(periodoCodigo)}/$cuatrimestreNivel/${Uri.encode(profesor)}/${Uri.encode(carrera)}"
                    )
                }
            )
        }

        composable(
            route = "alumnos/{cursoId}/{totalAlumnos}/{nombreMateria}/{periodoCodigo}/{cuatrimestreNivel}/{profesor}/{carrera}",
            arguments = listOf(
                navArgument("cursoId") { type = NavType.IntType },
                navArgument("totalAlumnos") { type = NavType.IntType },
                navArgument("nombreMateria") { type = NavType.StringType },
                navArgument("periodoCodigo") { type = NavType.StringType },
                navArgument("cuatrimestreNivel") { type = NavType.IntType },
                navArgument("profesor") { type = NavType.StringType },
                navArgument("carrera") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val args = backStackEntry.arguments
            val cursoId = args?.getInt("cursoId") ?: 0
            val nombreMateria = args?.getString("nombreMateria") ?: ""
            val periodoCodigo = args?.getString("periodoCodigo") ?: ""
            val cuatrimestreNivel = args?.getInt("cuatrimestreNivel") ?: 0
            val profesor = args?.getString("profesor") ?: ""

            AlumnosScreen(
                cursoId = cursoId,
                totalAlumnos = args?.getInt("totalAlumnos") ?: 0,
                nombreMateria = nombreMateria,
                periodoCodigo = periodoCodigo,
                cuatrimestreNivel = cuatrimestreNivel,
                profesor = profesor,
                carrera = args?.getString("carrera") ?: "",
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
        ) { backStackEntry ->
            val args = backStackEntry.arguments
            ScannerScreen(
                cursoId = args?.getInt("cursoId") ?: 0,
                mes = args?.getInt("mes") ?: 1,
                nombreCurso = args?.getString("nombreCurso") ?: "",
                periodoCodigo = args?.getString("periodoCodigo") ?: "",
                cuatrimestreNivel = args?.getInt("cuatrimestreNivel") ?: 0,
                profesor = args?.getString("profesor") ?: "",
                onBack = { navController.popBackStack() },
                modifier = modifier
            )
        }
    }
}