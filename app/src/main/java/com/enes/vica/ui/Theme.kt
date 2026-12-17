package com.enes.vica.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object VicaThemeColors {
    val accents: List<Pair<String, Color>> = listOf(
        "Pembe" to Color(0xFFF54587),
        "Mor" to Color(0xFF8C5CF5),
        "Mavi" to Color(0xFF338CFF),
        "Turkuaz" to Color(0xFF1AC7C2),
        "Yeşil" to Color(0xFF33CC66),
        "Turuncu" to Color(0xFFFF9426),
        "Kırmızı" to Color(0xFFF23B3B),
        "Altın" to Color(0xFFEBBF40)
    )

    fun accentAt(index: Int): Color = accents.getOrElse(index) { accents[0] }.second
}

@Composable
fun VicaTheme(
    accentIndex: Int,
    appearance: Int, // 0=System, 1=Dark, 2=Light
    content: @Composable () -> Unit
) {
    val dark = when (appearance) {
        1 -> true
        2 -> false
        else -> isSystemInDarkTheme()
    }
    val accent = VicaThemeColors.accentAt(accentIndex)

    val colors = if (dark) {
        darkColorScheme(
            primary = accent,
            onPrimary = Color.White,
            secondary = accent.copy(alpha = 0.85f),
            background = Color(0xFF0B0912),
            surface = Color(0xFF14111F),
            surfaceVariant = Color(0xFF1E1A2D),
            onBackground = Color(0xFFF4F2F8),
            onSurface = Color(0xFFF4F2F8),
            onSurfaceVariant = Color(0xFFA8A2B8)
        )
    } else {
        lightColorScheme(
            primary = accent,
            onPrimary = Color.White,
            secondary = accent.copy(alpha = 0.85f),
            background = Color(0xFFF5F4F8),
            surface = Color.White,
            surfaceVariant = Color(0xFFEBE8F2),
            onBackground = Color(0xFF14111F),
            onSurface = Color(0xFF14111F),
            onSurfaceVariant = Color(0xFF5D576E)
        )
    }

    MaterialTheme(
        colorScheme = colors,
        content = content
    )
}
