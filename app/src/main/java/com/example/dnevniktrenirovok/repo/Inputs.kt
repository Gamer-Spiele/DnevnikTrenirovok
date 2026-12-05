package com.example.dnevniktrenirovok.repo

/** Значения подхода из редактора. Все поля необязательны. */
data class SetInput(
    val reps: Int? = null,
    val weightKg: Double? = null,
    val distanceM: Double? = null,
    /** Время выполнения подхода в минутах. */
    val timeMin: Double? = null,
    val restMin: Double? = null,
) {
    val hasData: Boolean
        get() = reps != null || weightKg != null || distanceM != null ||
            timeMin != null || restMin != null
}

/** Упражнение из редактора. */
data class ExerciseInput(
    val name: String? = null,
    val kind: String? = null,
    val restMin: Double? = null,
    val note: String? = null,
    val sets: List<SetInput> = emptyList(),
) {
    val hasData: Boolean
        get() = !name.isNullOrBlank() || !note.isNullOrBlank() || kind != null ||
            sets.any { it.hasData }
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
)

/** Сколько записей попало в отчёт — для предпросмотра. */
data class ExportCounts(
    val workouts: Int,
    val meals: Int,
    val measurements: Int,
) {
    fun summary(): String = "Тренировок: $workouts · Приёмов пищи: $meals · Замеров: $measurements"
}

/** Готовая выгрузка: текст в мессенджер, CSV для Excel, документ Word и счётчики. */
data class ExportPayload(
    val title: String,
    val text: String,
    val csv: String,
    val docx: ByteArray,
    val counts: ExportCounts,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ExportPayload) return false
        return title == other.title && text == other.text && csv == other.csv &&
            docx.contentEquals(other.docx) && counts == other.counts
    }

    override fun hashCode(): Int {
        var result = title.hashCode()
        result = 31 * result + text.hashCode()
        result = 31 * result + csv.hashCode()
        result = 31 * result + docx.contentHashCode()
        result = 31 * result + counts.hashCode()
        return result
    }
}
