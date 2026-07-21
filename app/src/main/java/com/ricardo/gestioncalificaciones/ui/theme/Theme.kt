package com.ricardo.gestioncalificaciones.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme = darkColorScheme(
    primary = AzulPrimarioOscuro,
    onPrimary = Color(0xFF00305F),
    primaryContainer = AzulCardOscuro,
    onPrimaryContainer = AzulCardTextoOscuro,
    secondary = AzulSecundarioOscuro,
    onSecondary = Color.White,
    secondaryContainer = AzulSecundarioOscuro,
    onSecondaryContainer = AzulSecundarioTextoOscuro,
    tertiary = Pink80,
    background = FondoNegro,
    onBackground = Color(0xFFE3E3E3),
    surface = SuperficieOscura,
    onSurface = Color(0xFFE3E3E3),
    surfaceVariant = SuperficieVarianteOscura,
    onSurfaceVariant = Color(0xFFC4C4C4)
)

private val LightColorScheme = lightColorScheme(
    primary = Purple40,
    secondary = PurpleGrey40,
    tertiary = Pink40

    /* Other default colors to override
    background = Color(0xFFFFFBFE),
    surface = Color(0xFFFFFBFE),
    onPrimary = Color.White,
    onSecondary = Color.White,
    onTertiary = Color.White,
    onBackground = Color(0xFF1C1B1F),
    onSurface = Color(0xFF1C1B1F),
    */
)

@Composable
fun GestionCalificacionesTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    // Se desactiva dynamicColor: con esto en true, Android 12+ ignoraba
    // nuestra paleta y usaba colores automaticos sacados del wallpaper del
    // usuario (por eso se veian grises/apagados en vez del azul definido).
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }

        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}