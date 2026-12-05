package com.example.dnevniktrenirovok.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

/** Семантические цвета статусов: план / выполнено / пропущено. */
data class StatusColors(
    val plan: Color,
    val done: Color,
    val skipped: Color,
)

private val LightStatusColors = StatusColors(
    plan = PlanColor,
    done = DoneColor,
    skipped = SkipColor,
)

private val DarkStatusColors = StatusColors(
    plan = PlanColorDark,
    done = DoneColorDark,
    skipped = SkipColorDark,
)

val LocalStatusColors = staticCompositionLocalOf { LightStatusColors }

private val DarkScheme = darkColorScheme(
    primary = GreenPrimaryDark,
    secondary = SandSecondaryDark,
    tertiary = ClayTertiaryDark,
    background = SurfaceDark,
    surface = SurfaceDark,
    surfaceVariant = SurfaceVariantDark,
)

private val LightScheme = lightColorScheme(
    primary = GreenPrimary,
    secondary = SandSecondary,
    tertiary = ClayTertiary,
    background = SurfaceLight,
    surface = SurfaceLight,
    surfaceVariant = SurfaceVariantLight,
)

@Composable
fun DiaryTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    val scheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }

        darkTheme -> DarkScheme
        else -> LightScheme
    }

    CompositionLocalProvider(LocalStatusColors provides if (darkTheme) DarkStatusColors else LightStatusColors) {
        MaterialTheme(
            colorScheme = scheme,
            content = content,
        )
    }
}
