package com.ricardo.gestioncalificaciones.ui.login

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.fragment.app.FragmentActivity

/**
 * Envuelve androidx.biometric para pedir huella/PIN al reabrir la app con
 * una sesion ya guardada. No valida contraseña del profesor: solo confirma
 * que quien tiene el celular en la mano puede desbloquearlo (huella, cara,
 * o PIN/patron como respaldo automatico que el propio sistema ofrece si no
 * hay biometria configurada).
 */
object BiometricHelper {

    // BIOMETRIC_WEAK en vez de STRONG: permite tambien PIN/patron como
    // metodo valido en dispositivos sin sensor de huella dedicado.
    private const val AUTHENTICATORS =
        BiometricManager.Authenticators.BIOMETRIC_WEAK or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL

    fun hayMetodoDisponible(activity: FragmentActivity): Boolean {
        val biometricManager = BiometricManager.from(activity)
        return when (biometricManager.canAuthenticate(AUTHENTICATORS)) {
            BiometricManager.BIOMETRIC_SUCCESS -> true
            else -> false
        }
    }

    // Devuelve el BiometricPrompt creado para que quien lo llame pueda
    // cancelarlo (ej. si la pantalla que lo pidio deja de tener sentido
    // porque la sesion se invalido mientras el dialogo seguia abierto).
    fun autenticar(
        activity: FragmentActivity,
        onExito: () -> Unit,
        onError: (String) -> Unit,
        onCancelado: () -> Unit
    ): BiometricPrompt {
        val executor = androidx.core.content.ContextCompat.getMainExecutor(activity)

        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                onExito()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                // El usuario cancelo explicitamente (boton atras o "Cancelar")
                if (errorCode == BiometricPrompt.ERROR_USER_CANCELED ||
                    errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON ||
                    errorCode == BiometricPrompt.ERROR_CANCELED
                ) {
                    onCancelado()
                } else {
                    onError(errString.toString())
                }
            }
        }

        val prompt = BiometricPrompt(activity, executor, callback)

        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Verifica tu identidad")
            .setSubtitle("Usa tu huella o PIN para continuar")
            .setAllowedAuthenticators(AUTHENTICATORS)
            .build()

        prompt.authenticate(promptInfo)
        return prompt
    }
}