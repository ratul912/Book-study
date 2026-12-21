package com.example.ui.theme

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
data class StatusColors(
    val completed: Color,
    val completedContainer: Color,
    val paused: Color,
    val pausedContainer: Color,
    val ringing: Color,
    val ringingContainer: Color,
)

val LocalStatusColors = staticCompositionLocalOf {
    StatusColors(
        completed = StatusCompletedLight,
        completedContainer = StatusCompletedContainerLight,
        paused = StatusPausedLight,
        pausedContainer = StatusPausedContainerLight,
        ringing = StatusRingingLight,
        ringingContainer = StatusRingingContainerLight,
    )
}

private val LightColorScheme = lightColorScheme(
    primary = SaffronPrimaryLight,
    onPrimary = OnSaffronLight,
    primaryContainer = SaffronContainerLight,
    onPrimaryContainer = OnSaffronContainerLight,
    secondary = IndigoSecondaryLight,
    onSecondary = OnIndigoLight,
    secondaryContainer = IndigoContainerLight,
    onSecondaryContainer = OnIndigoContainerLight,
    tertiary = SageTertiaryLight,
    onTertiary = OnSageLight,
    tertiaryContainer = SageContainerLight,
    onTertiaryContainer = OnSageContainerLight,
    background = CreamBackgroundLight,
    onBackground = WarmOnSurfaceLight,
    surface = CreamSurfaceLight,
    onSurface = WarmOnSurfaceLight,
    surfaceVariant = CreamSurfaceVariantLight,
    onSurfaceVariant = WarmOnSurfaceVariantLight,
    outline = WarmOutlineLight,
    outlineVariant = WarmOutlineVariantLight,
)

private val DarkColorScheme = darkColorScheme(
    primary = SaffronPrimaryDark,
    onPrimary = OnSaffronDark,
    primaryContainer = SaffronContainerDark,
    onPrimaryContainer = OnSaffronContainerDark,
    secondary = IndigoSecondaryDark,
    onSecondary = OnIndigoDark,
    secondaryContainer = IndigoContainerDark,
    onSecondaryContainer = OnIndigoContainerDark,
    tertiary = SageTertiaryDark,
    onTertiary = OnSageDark,
    tertiaryContainer = SageContainerDark,
    onTertiaryContainer = OnSageContainerDark,
    background = NightBackgroundDark,
    onBackground = WarmOnSurfaceDark,
    surface = NightSurfaceDark,
    onSurface = WarmOnSurfaceDark,
    surfaceVariant = NightSurfaceVariantDark,
    onSurfaceVariant = WarmOnSurfaceVariantDark,
    outline = WarmOutlineDark,
    outlineVariant = WarmOutlineVariantDark,
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun JoyguruTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    val statusColors = if (darkTheme) {
        StatusColors(
            completed = StatusCompletedDark,
            completedContainer = StatusCompletedContainerDark,
            paused = StatusPausedDark,
            pausedContainer = StatusPausedContainerDark,
            ringing = StatusRingingDark,
            ringingContainer = StatusRingingContainerDark,
        )
    } else {
        StatusColors(
            completed = StatusCompletedLight,
            completedContainer = StatusCompletedContainerLight,
            paused = StatusPausedLight,
            pausedContainer = StatusPausedContainerLight,
            ringing = StatusRingingLight,
            ringingContainer = StatusRingingContainerLight,
        )
    }

    CompositionLocalProvider(LocalStatusColors provides statusColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}
