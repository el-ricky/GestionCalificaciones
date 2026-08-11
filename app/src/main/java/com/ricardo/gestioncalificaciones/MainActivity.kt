package com.ricardo.gestioncalificaciones

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.mutableStateOf
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.ricardo.gestioncalificaciones.data.sync.SyncScheduler
import com.ricardo.gestioncalificaciones.navigation.AppNavigation
import com.ricardo.gestioncalificaciones.ui.theme.GestionCalificacionesTheme

// FragmentActivity (no ComponentActivity) porque BiometricPrompt lo requiere
// para el flujo de huella/PIN al reabrir la app.
//
// El permiso de camara se registra AQUI, a nivel Activity, en vez de con
// rememberLauncherForActivityResult dentro de un @Composable. Registrarlo
// dentro de Compose sobre un FragmentActivity dispara un bug conocido de
// AndroidX ("Can only use lower 16 bits for requestCode") porque el
// requestCode que genera Compose choca con la validacion mas estricta que
// hace FragmentActivity. Registrando el launcher en onCreate() se evita
// ese conflicto por completo.
class MainActivity : FragmentActivity() {

    // Estado observable por Compose: true/false segun el resultado del
    // dialogo de permiso, para que ScannerScreen reaccione sin tener que
    // registrar su propio launcher.
    val permisoCamaraConcedido = mutableStateOf(false)

    private lateinit var cameraPermissionLauncher: ActivityResultLauncher<String>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        cameraPermissionLauncher = registerForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { concedido ->
            permisoCamaraConcedido.value = concedido
        }

        permisoCamaraConcedido.value = ContextCompat.checkSelfPermission(
            this, Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED

        // Programa el respaldo en segundo plano: si por lo que sea el
        // sync inmediato de despues de escanear no se pudo completar (sin
        // internet en ese momento, app cerrada de golpe, etc.), esto
        // garantiza que como maximo cada 15 minutos (minimo que permite
        // Android para trabajos periodicos) se reintenta solo.
        SyncScheduler.programarPeriodico(this)

        enableEdgeToEdge()
        setContent {
            GestionCalificacionesTheme {
                // Sin Scaffold aqui: cada pantalla (CursosScreen, AlumnosScreen,
                // ScannerScreen) ya trae su propio Scaffold con su TopAppBar y
                // maneja su propio innerPadding. Envolver todo en un Scaffold
                // extra aqui duplicaba el padding de la barra de estado y
                // dejaba un hueco vacio debajo de cada TopAppBar.
                AppNavigation(
                    permisoCamaraConcedido = permisoCamaraConcedido.value,
                    onPedirPermisoCamara = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) }
                )
            }
        }
    }
}