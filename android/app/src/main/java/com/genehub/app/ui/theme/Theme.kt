package com.genehub.app.ui.theme

import android.os.Build
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Immutable
data class SemanticColors(
    val success: Color,
    val successContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val danger: Color,
    val dangerContainer: Color,
    val accentCyan: Color,
    val accentViolet: Color,
    val hairlineBorder: Color,
    val isDark: Boolean
)

private val DarkSemantic = SemanticColors(
    success = EmeraldPrimary,
    successContainer = EmeraldContainer,
    warning = AmberWarning,
    warningContainer = AmberContainer,
    danger = RoseDanger,
    dangerContainer = RoseContainer,
    accentCyan = CyanSecondary,
    accentViolet = VioletTertiary,
    hairlineBorder = ObsidianOutlineVariant,
    isDark = true
)

private val LightSemantic = SemanticColors(
    success = EmeraldLightPrimary,
    successContainer = EmeraldLightContainer,
    warning = AmberLightWarning,
    warningContainer = Color(0xFFFEF3C7),
    danger = RoseLightDanger,
    dangerContainer = RoseLightContainer,
    accentCyan = CyanLightSecondary,
    accentViolet = Color(0xFF7C3AED),
    hairlineBorder = PearlOutlineVariant,
    isDark = false
)

val LocalSemanticColors = staticCompositionLocalOf { DarkSemantic }

private val DarkColorScheme = darkColorScheme(
    primary = EmeraldPrimary,
    onPrimary = EmeraldOnPrimary,
    primaryContainer = EmeraldContainer,
    onPrimaryContainer = EmeraldOnContainer,
    secondary = CyanSecondary,
    onSecondary = CyanOnSecondary,
    secondaryContainer = CyanContainer,
    onSecondaryContainer = CyanOnContainer,
    tertiary = VioletTertiary,
    tertiaryContainer = VioletContainer,
    onTertiaryContainer = VioletOnContainer,
    background = ObsidianBg,
    onBackground = ObsidianText,
    surface = ObsidianSurface,
    onSurface = ObsidianText,
    surfaceVariant = ObsidianSurfaceHigh,
    onSurfaceVariant = ObsidianTextSecondary,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = ObsidianSurfaceLow,
    surfaceContainer = ObsidianSurface,
    surfaceContainerHigh = ObsidianSurfaceHigh,
    surfaceContainerHighest = ObsidianSurfaceHighest,
    outline = ObsidianOutline,
    outlineVariant = ObsidianOutlineVariant,
    error = RoseDanger,
    onError = RoseOnDanger,
    errorContainer = RoseContainer,
    onErrorContainer = Color(0xFFFDA4AF)
)

private val LightColorScheme = lightColorScheme(
    primary = EmeraldLightPrimary,
    onPrimary = Color.White,
    primaryContainer = EmeraldLightContainer,
    onPrimaryContainer = EmeraldLightOnContainer,
    secondary = CyanLightSecondary,
    onSecondary = Color.White,
    secondaryContainer = CyanLightContainer,
    onSecondaryContainer = CyanLightOnContainer,
    tertiary = Color(0xFF7C3AED),
    background = PearlBg,
    onBackground = PearlText,
    surface = PearlSurface,
    onSurface = PearlText,
    surfaceVariant = PearlSurfaceHigh,
    onSurfaceVariant = PearlTextSecondary,
    surfaceContainerLowest = PearlSurface,
    surfaceContainerLow = PearlSurfaceLow,
    surfaceContainer = PearlSurface,
    surfaceContainerHigh = PearlSurfaceHigh,
    surfaceContainerHighest = PearlSurfaceHighest,
    outline = PearlOutline,
    outlineVariant = PearlOutlineVariant,
    error = RoseLightDanger,
    onError = Color.White,
    errorContainer = RoseLightContainer,
    onErrorContainer = Color(0xFF9F1239)
)

private val GeneHubShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun GeneHubTheme(
    darkTheme: Boolean = true,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    val semantic = if (darkTheme) DarkSemantic else LightSemantic

    CompositionLocalProvider(LocalSemanticColors provides semantic) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = GeneHubTypography,
            shapes = GeneHubShapes,
            content = content
        )
    }
}
