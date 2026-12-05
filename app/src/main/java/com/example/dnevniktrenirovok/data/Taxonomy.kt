package com.example.dnevniktrenirovok.data

/** Статус тренировки хранится строкой, чтобы пустое значение оставалось допустимым. */
object WorkoutStatuses {
    const val PLANNED = "PLANNED"
    const val DONE = "DONE"
    const val SKIPPED = "SKIPPED"

    val all = listOf(PLANNED, DONE, SKIPPED)

    fun label(key: String?): String? = when (key) {
        PLANNED -> "Запланирована"
        DONE -> "Выполнена"
        SKIPPED -> "Пропущена"
        else -> null
    }
}

/** Тип упражнения влияет только на подсказки в редакторе. */
object ExerciseKinds {
    const val STRENGTH = "STRENGTH"
    const val RUN = "RUN"
    const val CARDIO = "CARDIO"
    const val OTHER = "OTHER"

    val all = listOf(STRENGTH, RUN, CARDIO, OTHER)

    fun label(key: String?): String? = when (key) {
        STRENGTH -> "Силовое"
        RUN -> "Бег"
        CARDIO -> "Кардио"
        OTHER -> "Другое"
        else -> null
    }
}

object MealTypes {
    const val BREAKFAST = "BREAKFAST"
    const val LUNCH = "LUNCH"
    const val DINNER = "DINNER"
    const val SNACK = "SNACK"

    val all = listOf(BREAKFAST, LUNCH, DINNER, SNACK)

    fun label(key: String?): String? = when (key) {
        BREAKFAST -> "Завтрак"
        LUNCH -> "Обед"
        DINNER -> "Ужин"
        SNACK -> "Перекус"
        else -> null
    }
}
