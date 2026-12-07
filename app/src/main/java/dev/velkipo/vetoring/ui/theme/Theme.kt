package dev.velkipo.vetoring.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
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
data class VetoRingSemanticColors(
    val allow: Color,
    val allowContainer: Color,
    val warn: Color,
    val warnContainer: Color,
    val veto: Color,
    val vetoContainer: Color,
    val sim1: Color,
    val sim2: Color
)

private val DarkSemantics = VetoRingSemanticColors(
    allow = VrAllowMintDark,
    allowContainer = VrAllowMintContainerDark,
    warn = VrWarnAmberDark,
    warnContainer = VrWarnAmberContainerDark,
    veto = VrCoralDark,
    vetoContainer = VrCoralContainerDark,
    sim1 = VrSim1CyanDark,
    sim2 = VrSim2VioletDark
)

private val LightSemantics = VetoRingSemanticColors(
    allow = VrAllowMintLight,
    allowContainer = VrAllowMintContainerLight,
    warn = VrWarnAmberLight,
    warnContainer = VrWarnAmberContainerLight,
    veto = VrCoralLight,
    vetoContainer = VrCoralContainerLight,
    sim1 = VrSim1CyanLight,
    sim2 = VrSim2VioletLight
)

val LocalVetoRingSemantics = staticCompositionLocalOf { DarkSemantics }

private val VetoRingDarkScheme = darkColorScheme(
    primary = VrCoralDark,
    onPrimary = VrOnCoralDark,
    primaryContainer = VrCoralContainerDark,
    onPrimaryContainer = VrOnCoralContainerDark,
    secondary = VrAllowMintDark,
    onSecondary = Color(0xFF003824),
    secondaryContainer = VrAllowMintContainerDark,
    onSecondaryContainer = VrAllowMintDark,
    tertiary = VrSim1CyanDark,
    onTertiary = Color(0xFF00344B),
    background = VrDarkBg,
    onBackground = VrDarkOnSurface,
    surface = VrDarkBg,
    onSurface = VrDarkOnSurface,
    surfaceVariant = VrDarkSurfaceHigh,
    onSurfaceVariant = VrDarkOnSurfaceVariant,
    surfaceContainerLowest = Color(0xFF0C0E12),
    surfaceContainerLow = VrDarkSurfaceLow,
    surfaceContainer = VrDarkSurface,
    surfaceContainerHigh = VrDarkSurfaceHigh,
    surfaceContainerHighest = VrDarkSurfaceHighest,
    outline = VrDarkOutline,
    outlineVariant = VrDarkOutlineVariant,
    error = VrDangerRedDark,
    onError = Color(0xFF470007),
    errorContainer = VrDangerRedContainerDark,
    onErrorContainer = VrDangerRedDark
)

private val VetoRingLightScheme = lightColorScheme(
    primary = VrCoralLight,
    onPrimary = VrOnCoralLight,
    primaryContainer = VrCoralContainerLight,
    onPrimaryContainer = VrOnCoralContainerLight,
    secondary = VrAllowMintLight,
    onSecondary = Color.White,
    secondaryContainer = VrAllowMintContainerLight,
    onSecondaryContainer = Color(0xFF002114),
    tertiary = VrSim1CyanLight,
    onTertiary = Color.White,
    background = VrLightBg,
    onBackground = VrLightOnSurface,
    surface = VrLightBg,
    onSurface = VrLightOnSurface,
    surfaceVariant = VrLightSurfaceHigh,
    onSurfaceVariant = VrLightOnSurfaceVariant,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = VrLightSurfaceLow,
    surfaceContainer = VrLightSurface,
    surfaceContainerHigh = VrLightSurfaceHigh,
    surfaceContainerHighest = VrLightSurfaceHighest,
    outline = VrLightOutline,
    outlineVariant = VrLightOutlineVariant,
    error = VrDangerRedLight,
    onError = Color.White,
    errorContainer = VrDangerRedContainerLight,
    onErrorContainer = Color(0xFF410004)
)

val VetoRingExpressiveShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun VetoRingTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> VetoRingDarkScheme
        else -> VetoRingLightScheme
    }

    val semantics = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val base = if (darkTheme) DarkSemantics else LightSemantics
            base.copy(
                veto = colorScheme.primary,
                vetoContainer = colorScheme.primaryContainer
            )
        }
        darkTheme -> DarkSemantics
        else -> LightSemantics
    }

    CompositionLocalProvider(LocalVetoRingSemantics provides semantics) {
        MaterialTheme(
            colorScheme = colorScheme,
            shapes = VetoRingExpressiveShapes,
            typography = VetoRingTypography,
            content = content
        )
    }
}
