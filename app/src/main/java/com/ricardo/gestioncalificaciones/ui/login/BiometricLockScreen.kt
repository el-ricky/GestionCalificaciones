package com.ricardo.gestioncalificaciones.ui.login

import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity

/**
 * Pantalla que se muestra cuando YA hay una sesion guardada (login previo
 * exitoso) y la app se vuelve a abrir. En vez de pedir usuario/contraseña
 * de nuevo, pide huella/PIN del celular. No depende de internet: es una
 * verificacion local del dispositivo, asi que funciona sin conexion.
 */
@Composable
fun BiometricLockScreen(
    nombreProfesor: String?,
    onDesbloqueado: () -> Unit,
    onCerrarSesion: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? FragmentActivity

    var mensajeError by remember { mutableStateOf<String?>(null) }
    var mostrandoPrompt by remember { mutableStateOf(false) }
    var promptActivo by remember { mutableStateOf<BiometricPrompt?>(null) }

    fun intentarAutenticar() {
        if (activity == null) return
        mensajeError = null
        mostrandoPrompt = true

        if (!BiometricHelper.hayMetodoDisponible(activity)) {
            // Sin huella ni PIN configurado en el celular: no se puede
            // bloquear con biometria, se deja pasar directo para no
            // encerrar al profesor fuera de su propia app.
            onDesbloqueado()
            return
        }

        promptActivo = BiometricHelper.autenticar(
            activity = activity,
            onExito = {
                mostrandoPrompt = false
                onDesbloqueado()
            },
            onError = { mensaje ->
                mostrandoPrompt = false
                mensajeError = mensaje
            },
            onCancelado = {
                mostrandoPrompt = false
            }
        )
    }

    // Se lanza automaticamente al entrar a esta pantalla.
    LaunchedEffect(Unit) {
        intentarAutenticar()
    }

    // Si esta pantalla deja de mostrarse (por ejemplo, la sesion se
    // invalido en segundo plano mientras el dialogo de huella seguia
    // abierto y AppNavigation ya cambio a LoginScreen), se cancela el
    // dialogo nativo: sin esto, el dialogo del sistema se queda abierto y
    // sigue interactivo aunque la pantalla de Compose ya haya cambiado.
    DisposableEffect(Unit) {
        onDispose {
            promptActivo?.cancelAuthentication()
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(24.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = null,
                modifier = Modifier.size(72.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                if (nombreProfesor != null) "Hola, $nombreProfesor" else "Verifica tu identidad",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                "Usa tu huella o PIN para continuar",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            mensajeError?.let {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    it,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            if (!mostrandoPrompt) {
                Button(onClick = { intentarAutenticar() }) {
                    Text("Reintentar")
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            TextButton(onClick = onCerrarSesion) {
                Text("Cerrar sesión y usar otra cuenta")
            }
        }
    }
}