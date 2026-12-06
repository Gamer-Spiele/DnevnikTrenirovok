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

/** Тип медиа упражнения: от него зависит и миниатюра, и способ просмотра. */
object MediaKinds {
    const val IMAGE = "IMAGE"
    const val VIDEO = "VIDEO"

    fun isVideo(key: String?): Boolean = key == VIDEO
}

/**
 * Разминочный подход отличается от рабочего только подписью в дневнике и отчёте:
 * в базе это отдельное значение, чтобы разминку можно было показать отдельным блоком
 * и выделить в таблице. Отсутствие значения — обычный рабочий подход.
 */
object SetKinds {
    const val WARMUP = "WARMUP"
    const val WORKING = "WORKING"

    /**
     * Предел кол-ва повторов подхода: страховка от случайно введённого «999».
     * Ровно это значение принимает и `repeatCount`, и поле «Кол-во» в редакторе.
     */
    const val MAX_REPEATS = 99

    fun isWarmup(key: String?): Boolean = key == WARMUP

    fun label(key: String?): String = if (isWarmup(key)) "Разминочный" else "Рабочий"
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
