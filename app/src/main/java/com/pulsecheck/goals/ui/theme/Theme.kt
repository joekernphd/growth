package com.pulsecheck.goals.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF0F766E),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFCCFBF1),
    onPrimaryContainer = Color(0xFF0B4F4A),
    secondary = Color(0xFF3F6A64),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFDFEFEC),
    onSecondaryContainer = Color(0xFF1A3A36),
    tertiary = Color(0xFFC2410C),
    tertiaryContainer = Color(0xFFFFEDD5),
    onTertiaryContainer = Color(0xFF7C2D12),
    background = Color(0xFFF5F8F7),
    onBackground = Color(0xFF11201E),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF11201E),
    surfaceVariant = Color(0xFFE7EFED),
    onSurfaceVariant = Color(0xFF4F6460),
    outline = Color(0xFFBBD0CC),
    outlineVariant = Color(0xFFDCE6E3),
    error = Color(0xFFB42318),
    errorContainer = Color(0xFFFEE4E2),
    onErrorContainer = Color(0xFF7A271A),
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF2DD4BF),
    onPrimary = Color(0xFF062622),
    primaryContainer = Color(0xFF11443D),
    onPrimaryContainer = Color(0xFF99F6E4),
    secondary = Color(0xFF93BDB7),
    onSecondary = Color(0xFF102A27),
    secondaryContainer = Color(0xFF203A36),
    onSecondaryContainer = Color(0xFFCDE5E1),
    tertiary = Color(0xFFFB923C),
    tertiaryContainer = Color(0xFF5C280B),
    onTertiaryContainer = Color(0xFFFED7AA),
    background = Color(0xFF0E1514),
    onBackground = Color(0xFFECF4F2),
    surface = Color(0xFF16201E),
    onSurface = Color(0xFFECF4F2),
    surfaceVariant = Color(0xFF22312E),
    onSurfaceVariant = Color(0xFF9CB3AF),
    outline = Color(0xFF465C58),
    outlineVariant = Color(0xFF2A3B38),
    error = Color(0xFFF97066),
    errorContainer = Color(0xFF4A1D1B),
    onErrorContainer = Color(0xFFFECDCA),
)

@Composable
fun PulseCheckTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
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
        typography = Typography(),
        content = content,
    )
}
