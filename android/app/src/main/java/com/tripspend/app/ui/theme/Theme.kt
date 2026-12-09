package com.tripspend.app.ui.theme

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

private val Teal40 = Color(0xFF00696E)
private val Teal80 = Color(0xFF4FD8DF)
private val Sand40 = Color(0xFF7A5900)
private val Sand80 = Color(0xFFF5BF48)

private val LightColors = lightColorScheme(
    primary = Teal40,
    secondary = Color(0xFF4A6365),
    tertiary = Sand40,
)

private val DarkColors = darkColorScheme(
    primary = Teal80,
    secondary = Color(0xFFB1CBCD),
    tertiary = Sand80,
)

@Composable
fun TripSpendTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColors
        else -> LightColors
    }
    MaterialTheme(colorScheme = colorScheme, content = content)
}
