package com.example.dnevniktrenirovok.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** Семантические цвета статусов: план / выполнено / пропущено. */
data class StatusColors(
    val plan: Color,
    val done: Color,
    val skipped: Color,
)

/**
 * Градиенты приложения. Собраны в одном месте, чтобы фон, кнопки и шапки
 * не расходились по оттенкам между экранами.
 */
data class GradientColors(
    val backgroundTop: Color,
    val backgroundBottom: Color,
    val accentStart: Color,
    val accentEnd: Color,
    /** Цвет текста и иконок поверх акцентного градиента. */
    val onAccent: Color,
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

private val LightGradients = GradientColors(
    backgroundTop = BackgroundTopLight,
    backgroundBottom = BackgroundBottomLight,
    accentStart = AccentStartLight,
    accentEnd = AccentEndLight,
    onAccent = Color.White,
)

private val DarkGradients = GradientColors(
    backgroundTop = BackgroundTopDark,
    backgroundBottom = BackgroundBottomDark,
    accentStart = AccentStartDark,
    accentEnd = AccentEndDark,
    onAccent = Color(0xFF04180A),
)

val LocalStatusColors = staticCompositionLocalOf { LightStatusColors }

val LocalGradients = staticCompositionLocalOf { LightGradients }

/** Скругления крупнее стандартных: карточки выглядят мягче на градиентном фоне. */
private val DiaryShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp),
)

/**
 * Роли Material 3 заполнены полностью, хотя часть из них не используется напрямую:
 * если роль не задана, компонент берёт значение из базовой палитры M3 и уходит
 * в лавандово-фиолетовые оттенки. Заметнее всего это было на `error` (подписи
 * `isError` на тёмном фоне) и `secondaryContainer` (подсветка выбора на полотне).
 */
private val DarkScheme = darkColorScheme(
    primary = GreenPrimaryDark,
    onPrimary = Color(0xFF08240C),
    primaryContainer = Color(0xFF1B3D22),
    onPrimaryContainer = Color(0xFFC8E6C9),
    inversePrimary = GreenPrimary,
    secondary = SandSecondaryDark,
    onSecondary = Color(0xFF3A2E17),
    secondaryContainer = Color(0xFF4A3E28),
    onSecondaryContainer = Color(0xFFF3E3C3),
    tertiary = ClayTertiaryDark,
    onTertiary = Color(0xFF3A1208),
    tertiaryContainer = Color(0xFF6B2F1D),
    onTertiaryContainer = Color(0xFFFFDAD1),
    background = SurfaceDark,
    onBackground = OnSurfaceDark,
    surface = Color(0xFF151C17),
    onSurface = OnSurfaceDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = OnSurfaceVariantDark,
    surfaceTint = GreenPrimaryDark,
    inverseSurface = Color(0xFFE6EFE6),
    inverseOnSurface = Color(0xFF1A221C),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    outline = OutlineDark,
    outlineVariant = OutlineVariantDark,
    scrim = Color.Black,
    surfaceBright = Color(0xFF2B352D),
    surfaceDim = Color(0xFF0B100C),
    surfaceContainer = Color(0xFF1A221C),
    surfaceContainerHigh = Color(0xFF212B23),
    surfaceContainerHighest = Color(0xFF2A342C),
    surfaceContainerLow = Color(0xFF171E19),
    surfaceContainerLowest = Color(0xFF0A0F0B),
)

private val LightScheme = lightColorScheme(
    primary = GreenPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFC8E6C9),
    onPrimaryContainer = Color(0xFF0B3D13),
    inversePrimary = GreenHeader,
    secondary = SandSecondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE8DFC8),
    onSecondaryContainer = Color(0xFF2E2617),
    tertiary = ClayTertiary,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFDAD1),
    onTertiaryContainer = Color(0xFF3A0B01),
    background = SurfaceLight,
    onBackground = OnSurfaceLight,
    surface = Color.White,
    onSurface = OnSurfaceLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = OnSurfaceVariantLight,
    surfaceTint = GreenPrimary,
    inverseSurface = Color(0xFF2F332E),
    inverseOnSurface = Color(0xFFF0F1EB),
    error = Color(0xFFB3261E),
    onError = Color.White,
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
    outline = OutlineLight,
    outlineVariant = OutlineVariantLight,
    scrim = Color.Black,
    surfaceBright = Color(0xFFFBFDF7),
    surfaceDim = Color(0xFFDCE5D7),
    surfaceContainer = Color(0xFFF3F9EE),
    surfaceContainerHigh = Color(0xFFEDF5E7),
    surfaceContainerHighest = Color(0xFFE4EDDD),
    surfaceContainerLow = Color(0xFFF6FAF2),
    surfaceContainerLowest = Color.White,
)

/**
 * Тема приложения. Динамические цвета системы не используются: обои телефона
 * не должны перебивать зелёный градиент дневника.
 */
@Composable
fun DiaryTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val scheme = if (darkTheme) DarkScheme else LightScheme
    val gradients = if (darkTheme) DarkGradients else LightGradients
    val statuses = if (darkTheme) DarkStatusColors else LightStatusColors

    CompositionLocalProvider(
        LocalStatusColors provides statuses,
        LocalGradients provides gradients,
    ) {
        MaterialTheme(
            colorScheme = scheme,
            shapes = DiaryShapes,
            content = content,
        )
    }
}
