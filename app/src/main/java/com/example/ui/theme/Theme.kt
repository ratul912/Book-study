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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.data.FontScaleOption
import com.example.data.SadhanaCategory
import com.example.data.ThemeMode

@Immutable
data class StatusColors(
    val completed: Color,
    val completedContainer: Color,
    val paused: Color,
    val pausedContainer: Color,
    val ringing: Color,
    val ringingContainer: Color,
)

@Immutable
data class CategoryColorPair(
    val content: Color,
    val container: Color,
)

@Immutable
data class CategoryColors(
    val meditation: CategoryColorPair,
    val asana: CategoryColorPair,
    val pranayama: CategoryColorPair,
    val mantra: CategoryColorPair,
    val puja: CategoryColorPair,
) {
    fun forCategory(category: SadhanaCategory): CategoryColorPair = when (category) {
        SadhanaCategory.MEDITATION -> meditation
        SadhanaCategory.ASANA -> asana
        SadhanaCategory.PRANAYAMA -> pranayama
        SadhanaCategory.MANTRA -> mantra
        SadhanaCategory.PUJA -> puja
    }
}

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

val LocalCategoryColors = staticCompositionLocalOf {
    CategoryColors(
        meditation = CategoryColorPair(CatMeditationLight, CatMeditationContainerLight),
        asana = CategoryColorPair(CatAsanaLight, CatAsanaContainerLight),
        pranayama = CategoryColorPair(CatPranayamaLight, CatPranayamaContainerLight),
        mantra = CategoryColorPair(CatMantraLight, CatMantraContainerLight),
        puja = CategoryColorPair(CatPujaLight, CatPujaContainerLight),
    )
}

private val LightColorScheme = lightColorScheme(
    primary = SaffronPrimaryLight,
    onPrimary = OnSaffronLight,
    primaryContainer = SaffronContainerLight,
    onPrimaryContainer = OnSaffronContainerLight,
    secondary = TealSecondaryLight,
    onSecondary = OnTealLight,
    secondaryContainer = TealContainerLight,
    onSecondaryContainer = OnTealContainerLight,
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
    secondary = TealSecondaryDark,
    onSecondary = OnTealDark,
    secondaryContainer = TealContainerDark,
    onSecondaryContainer = OnTealContainerDark,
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
    themeMode: ThemeMode = ThemeMode.LIGHT,
    fontScaleOption: FontScaleOption = FontScaleOption.MEDIUM,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val darkTheme = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> systemDark
    }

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

    val categoryColors = if (darkTheme) {
        CategoryColors(
            meditation = CategoryColorPair(CatMeditationDark, CatMeditationContainerDark),
            asana = CategoryColorPair(CatAsanaDark, CatAsanaContainerDark),
            pranayama = CategoryColorPair(CatPranayamaDark, CatPranayamaContainerDark),
            mantra = CategoryColorPair(CatMantraDark, CatMantraContainerDark),
            puja = CategoryColorPair(CatPujaDark, CatPujaContainerDark),
        )
    } else {
        CategoryColors(
            meditation = CategoryColorPair(CatMeditationLight, CatMeditationContainerLight),
            asana = CategoryColorPair(CatAsanaLight, CatAsanaContainerLight),
            pranayama = CategoryColorPair(CatPranayamaLight, CatPranayamaContainerLight),
            mantra = CategoryColorPair(CatMantraLight, CatMantraContainerLight),
            puja = CategoryColorPair(CatPujaLight, CatPujaContainerLight),
        )
    }

    val currentDensity = LocalDensity.current
    val scaledDensity = Density(
        density = currentDensity.density,
        fontScale = currentDensity.fontScale * fontScaleOption.multiplier,
    )

    CompositionLocalProvider(
        LocalStatusColors provides statusColors,
        LocalCategoryColors provides categoryColors,
        LocalDensity provides scaledDensity,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}
