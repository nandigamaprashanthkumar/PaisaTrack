package com.prashanth.paisatrack.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Teal = Color(0xFF00897B)
val TealDark = Color(0xFF4DB6AC)
val Green = Color(0xFF2E7D32)
val GreenLight = Color(0xFF66BB6A)
val Red = Color(0xFFC62828)
val RedLight = Color(0xFFEF5350)
val Amber = Color(0xFFF9A825)

private val Light = lightColorScheme(
    primary = Teal, secondary = Amber, background = Color(0xFFF6F7F9), surface = Color.White
)
private val Dark = darkColorScheme(
    primary = TealDark, secondary = Amber, background = Color(0xFF121416), surface = Color(0xFF1E2124)
)

@Composable
fun PaisaTrackTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) Dark else Light,
        content = content
    )
}
