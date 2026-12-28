package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.data.preferences.ThemeMode

private val AtharLightColorScheme = lightColorScheme(
    primary = AtharPrimary,
    onPrimary = AtharOnPrimary,
    primaryContainer = AtharPrimaryContainer,
    onPrimaryContainer = AtharOnPrimaryContainer,
    secondary = AtharSecondary,
    onSecondary = AtharOnSecondary,
    secondaryContainer = AtharSecondaryContainer,
    onSecondaryContainer = AtharOnSecondaryContainer,
    tertiary = AtharGold,
    onTertiary = Color.White,
    tertiaryContainer = AtharGoldContainer,
    onTertiaryContainer = AtharOnGoldContainer,
    background = AtharBackgroundLight,
    onBackground = AtharDark,
    surface = AtharSurfaceLight,
    onSurface = AtharDark,
    surfaceVariant = AtharSurfaceVariantLight,
    onSurfaceVariant = Color(0xFF474C41),
    outline = AtharOutlineLight,
    outlineVariant = AtharOutlineVariantLight,
    error = AtharErrorLight
)

private val AtharDarkColorScheme = darkColorScheme(
    primary = AtharPrimaryDark,
    onPrimary = AtharOnPrimaryDark,
    primaryContainer = AtharPrimaryContainerDark,
    onPrimaryContainer = AtharOnPrimaryContainerDark,
    secondary = AtharSecondaryDark,
    onSecondary = AtharOnPrimaryDark,
    secondaryContainer = AtharSecondaryContainerDark,
    onSecondaryContainer = AtharOnSecondaryContainerDark,
    tertiary = AtharGoldDark,
    onTertiary = Color(0xFF281F0B),
    tertiaryContainer = AtharGoldContainerDark,
    onTertiaryContainer = AtharOnGoldContainerDark,
    background = AtharDark,
    onBackground = AtharOnDark,
    surface = AtharSurfaceDark,
    onSurface = AtharOnDark,
    surfaceVariant = AtharSurfaceVariantDark,
    onSurfaceVariant = AtharOnSurfaceVariantDark,
    outline = AtharOutlineDark,
    outlineVariant = AtharOutlineVariantDark,
    error = AtharErrorDark
)

val AtharShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun AtharTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colorScheme = if (darkTheme) AtharDarkColorScheme else AtharLightColorScheme

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AtharTypography,
            shapes = AtharShapes,
            content = content
        )
    }
}
