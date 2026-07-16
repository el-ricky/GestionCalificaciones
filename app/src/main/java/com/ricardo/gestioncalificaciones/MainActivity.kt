package com.ricardo.gestioncalificaciones

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.ricardo.gestioncalificaciones.navigation.AppNavigation
import com.ricardo.gestioncalificaciones.ui.theme.GestionCalificacionesTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            GestionCalificacionesTheme {
                // Sin Scaffold aqui: cada pantalla (CursosScreen, AlumnosScreen,
                // ScannerScreen) ya trae su propio Scaffold con su TopAppBar y
                // maneja su propio innerPadding. Envolver todo en un Scaffold
                // extra aqui duplicaba el padding de la barra de estado y
                // dejaba un hueco vacio debajo de cada TopAppBar.
                AppNavigation()
            }
        }
    }
}