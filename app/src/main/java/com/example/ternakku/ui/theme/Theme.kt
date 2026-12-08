package com.example.ternakku.ui.theme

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
    primary = DarkForestPrimary,
    onPrimary = DarkForestOnPrimary,
    primaryContainer = DarkForestPrimaryContainer,
    onPrimaryContainer = SageTint,
    secondary = ForestGreenLight,
    onSecondary = Color.White,
    secondaryContainer = DarkForestSurfaceVariant,
    onSecondaryContainer = DarkCreamInk,
    tertiary = DarkWarmBrownAccent,
    onTertiary = DarkWarmBrownOnAccent,
    tertiaryContainer = DarkWarmBrownContainer,
    onTertiaryContainer = WarmBrownContainer,
    background = DarkForestBackground,
    onBackground = DarkCreamInk,
    surface = DarkForestSurface,
    onSurface = DarkCreamInk,
    surfaceVariant = DarkForestSurfaceVariant,
    onSurfaceVariant = DarkMutedInk,
    outline = DarkBorderOutline,
    outlineVariant = DarkForestSurfaceVariant,
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = DestructiveRedContainer
)

private val LightColorScheme = lightColorScheme(
    primary = ForestGreen,
    onPrimary = Color.White,
    primaryContainer = SageTint,
    onPrimaryContainer = SageOnContainer,
    secondary = ForestGreenLight,
    onSecondary = Color.White,
    secondaryContainer = SageContainer,
    onSecondaryContainer = ForestGreenDark,
    tertiary = WarmBrown,
    onTertiary = Color.White,
    tertiaryContainer = WarmBrownContainer,
    onTertiaryContainer = WarmBrownOnContainer,
    background = CreamBackground,
    onBackground = CharcoalInk,
    surface = PureCardSurface,
    onSurface = CharcoalInk,
    surfaceVariant = CreamSurfaceVariant,
    onSurfaceVariant = MutedForestInk,
    outline = SoftBorderOutline,
    outlineVariant = SoftBorderOutlineVariant,
    error = DestructiveRed,
    onError = Color.White,
    errorContainer = DestructiveRedContainer,
    onErrorContainer = DestructiveOnRedContainer
)

@Composable
fun TernakKUTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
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
