package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val FocusDarkColorScheme = darkColorScheme(
    primary = MintPrimaryDark,
    onPrimary = OnMintPrimaryDark,
    primaryContainer = MintPrimaryContainerDark,
    onPrimaryContainer = OnMintPrimaryContainerDark,
    secondary = LichenSecondaryDark,
    onSecondary = OnLichenSecondaryDark,
    secondaryContainer = LichenSecondaryContainerDark,
    onSecondaryContainer = OnLichenSecondaryContainerDark,
    tertiary = OchreTertiaryDark,
    onTertiary = OnOchreTertiaryDark,
    tertiaryContainer = OchreContainerDark,
    onTertiaryContainer = OnOchreContainerDark,
    background = WoodlandBackgroundDark,
    onBackground = OnWoodlandBackgroundDark,
    surface = WoodlandSurfaceDark,
    onSurface = OnWoodlandBackgroundDark,
    surfaceVariant = WoodlandSurfaceVariantDark,
    onSurfaceVariant = OnSurfaceVariantDark,
    surfaceContainerLow = PineCardDark,
    surfaceContainer = PineCardDark,
    surfaceContainerHigh = PineCardHighDark,
    outline = OutlineDark,
    outlineVariant = OutlineVariantDark,
    error = ErrorDark,
    onError = OnErrorDark
)

private val FocusLightColorScheme = lightColorScheme(
    primary = ForestPrimaryLight,
    onPrimary = OnForestPrimaryLight,
    primaryContainer = ForestPrimaryContainerLight,
    onPrimaryContainer = OnForestPrimaryContainerLight,
    secondary = MossSecondaryLight,
    onSecondary = OnMossSecondaryLight,
    secondaryContainer = MossSecondaryContainerLight,
    onSecondaryContainer = OnMossSecondaryContainerLight,
    tertiary = TerracottaTertiaryLight,
    onTertiary = OnTerracottaTertiaryLight,
    tertiaryContainer = TerracottaContainerLight,
    onTertiaryContainer = OnTerracottaContainerLight,
    background = MistBackgroundLight,
    onBackground = OnMistBackgroundLight,
    surface = MistSurfaceLight,
    onSurface = OnMistBackgroundLight,
    surfaceVariant = MistSurfaceVariantLight,
    onSurfaceVariant = OnSurfaceVariantLight,
    surfaceContainerLow = SageCardLight,
    surfaceContainer = SageCardLight,
    surfaceContainerHigh = SageCardHighLight,
    outline = OutlineLight,
    outlineVariant = OutlineVariantLight,
    error = ErrorLight,
    onError = OnErrorLight
)

val FocusFlowShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

enum class ThemeMode {
    DARK,
    LIGHT,
    SYSTEM
}

@Composable
fun FocusFlowTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val colorScheme = if (darkTheme) FocusDarkColorScheme else FocusLightColorScheme
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = FocusFlowTypography,
        shapes = FocusFlowShapes,
        content = content
    )
}

@Composable
fun FocusAuroraBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val bg = MaterialTheme.colorScheme.background
    val isDark = bg.red < 0.2f
    val auroraBrush = if (isDark) {
        Brush.verticalGradient(
            colors = listOf(AuroraEmeraldGlow.copy(alpha = 0.72f), AuroraIndigoGlow.copy(alpha = 0.35f), bg)
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(Color(0xFFE7F5EE), bg, bg)
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(auroraBrush),
        content = content
    )
}
