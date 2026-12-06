package com.example.dnevniktrenirovok.ui.theme

import androidx.compose.ui.graphics.Color

/** Основная зелень приложения: цвета иконки — лист календаря и гантель. */
val GreenPrimary = Color(0xFF2E7D32)
val GreenPrimaryDark = Color(0xFF81C784)
val GreenHeader = Color(0xFFA5D6A7)
val GreenAccent = Color(0xFFFFCA28)
val SandSecondary = Color(0xFF6D5D3F)
val SandSecondaryDark = Color(0xFFD8C39A)
val ClayTertiary = Color(0xFF9C4A32)
val ClayTertiaryDark = Color(0xFFE8A48F)

val SurfaceLight = Color(0xFFFBFDF7)
val SurfaceDark = Color(0xFF101612)
val SurfaceVariantLight = Color(0xFFE4EDDD)
val SurfaceVariantDark = Color(0xFF232D26)

/** Фон-градиент: сверху мягкая зелень, к низу почти белый. */
val BackgroundTopLight = Color(0xFFE7F4DF)
val BackgroundBottomLight = Color(0xFFFBFDF7)
val BackgroundTopDark = Color(0xFF16211A)
val BackgroundBottomDark = Color(0xFF0C110D)

/** Градиент акцентных кнопок: от тёмно-зелёного к светло-зелёному. */
val AccentStartLight = Color(0xFF1B5E20)
// Верхняя граница света подобрана так, чтобы белый текст на градиенте держал 4,6:1.
val AccentEndLight = Color(0xFF35853A)
val AccentStartDark = Color(0xFF43A047)
val AccentEndDark = Color(0xFF66BB6A)

val OnSurfaceLight = Color(0xFF16211A)
val OnSurfaceDark = Color(0xFFE6EFE6)
val OnSurfaceVariantLight = Color(0xFF46524A)
val OnSurfaceVariantDark = Color(0xFFA9B8AC)
val OutlineLight = Color(0xFF7A8A7D)
val OutlineDark = Color(0xFF85968A)
val OutlineVariantLight = Color(0xFFC9D6C6)
val OutlineVariantDark = Color(0xFF3A473D)

/**
 * Полотно рисунка: «бумага» всегда светлая, поэтому цвет подсказок на ней берётся
 * не из темы, а из этой пары. Иначе в тёмной теме светлый текст ложился на белый холст.
 */
val PaperColor = Color(0xFFFFFFFF)
val InkOnPaper = Color(0xFF46524A)

val PlanColor = Color(0xFF1565C0)
val PlanColorDark = Color(0xFF90CAF9)
val DoneColor = Color(0xFF2E7D32)
val DoneColorDark = Color(0xFF81C784)
val SkipColor = Color(0xFFB23B2E)
val SkipColorDark = Color(0xFFEF9A9A)
