package com.example.dnevniktrenirovok.repo

import com.example.dnevniktrenirovok.util.ExportTable
import com.example.dnevniktrenirovok.util.Sketch

/** Значения подхода из редактора. Все поля необязательны. */
data class SetInput(
    val reps: Int? = null,
    val weightKg: Double? = null,
    val distanceM: Double? = null,
    /** Время выполнения подхода в минутах. */
    val timeMin: Double? = null,
    val restMin: Double? = null,
    /** WARMUP или пусто — обычный рабочий подход. */
    val kind: String? = null,
    /** Сколько одинаковых подходов подряд записано одной строкой. */
    val series: Int = 1,
) {
    val hasData: Boolean
        get() = reps != null || weightKg != null || distanceM != null ||
            timeMin != null || restMin != null
}

/** Медиа упражнения из редактора: файл уже лежит в `filesDir/media`. */
data class MediaInput(
    val kind: String,
    val fileName: String,
    val mime: String? = null,
    val widthPx: Int? = null,
    val heightPx: Int? = null,
    val durationMs: Long? = null,
)

/** Упражнение из редактора. [id] = 0 означает новое: по нему сохранение находит, что менять. */
data class ExerciseInput(
    val id: Long = 0L,
    val name: String? = null,
    val kind: String? = null,
    val restMin: Double? = null,
    val note: String? = null,
    val sets: List<SetInput> = emptyList(),
    val media: List<MediaInput> = emptyList(),
) {
    val hasData: Boolean
        get() = !name.isNullOrBlank() || !note.isNullOrBlank() || kind != null ||
            sets.any { it.hasData } || media.isNotEmpty()
}

/** Тренировка целиком. Обязательна только дата. */
data class WorkoutInput(
    val id: Long = 0L,
    val athleteId: Long,
    val date: String,
    val startTime: String? = null,
    val title: String? = null,
    val status: String? = null,
    val durationMin: Double? = null,
    val restMin: Double? = null,
    val note: String? = null,
    val exercises: List<ExerciseInput> = emptyList(),
    /** Рисунок от руки; пустой рисунок означает «не приложен». */
    val drawing: Sketch = Sketch(),
)

/** Сколько записей попало в отчёт — для предпросмотра. */
data class ExportCounts(
    val workouts: Int,
    val meals: Int,
    val measurements: Int,
    val drawing: Boolean = false,
) {
    fun summary(): String = buildString {
        append("Тренировок: $workouts · Приёмов пищи: $meals · Замеров: $measurements")
        if (drawing) append(" · Рисунок приложен")
    }
}

/**
 * Предпросмотр отчёта: готовые таблицы и счётчики. Файлы собираются отдельно
 * и только по нажатию кнопки — упаковка `.xlsx`/`.docx` и растеризация рисунков
 * не должны идти при каждом переключении периода.
 */
data class ExportPayload(
    val title: String,
    val counts: ExportCounts,
    val tables: List<ExportTable>,
)

/** Готовые файлы отчёта: CSV, книга Excel и документ Word. */
data class ExportFiles(
    val csv: String,
    val xlsx: ByteArray,
    val docx: ByteArray,
)
