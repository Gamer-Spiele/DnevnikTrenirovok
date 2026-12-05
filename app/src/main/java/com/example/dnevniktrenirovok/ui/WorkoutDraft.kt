package com.example.dnevniktrenirovok.ui

import com.example.dnevniktrenirovok.repo.ExerciseInput
import com.example.dnevniktrenirovok.repo.SetInput
import com.example.dnevniktrenirovok.repo.WorkoutInput
import com.example.dnevniktrenirovok.util.Numbers

/**
 * Черновик редактора: все числовые поля хранятся строкой, чтобы пустое значение
 * оставалось пустым, а пользователь мог вводить данные в свободном порядке.
 */
data class SetDraft(
    val reps: String = "",
    val weight: String = "",
    val distance: String = "",
    val time: String = "",
    val rest: String = "",
) {
    val hasData: Boolean
        get() = reps.isNotBlank() || weight.isNotBlank() || distance.isNotBlank() ||
            time.isNotBlank() || rest.isNotBlank()

    fun toInput(): SetInput = SetInput(
        reps = Numbers.parseIntOrNull(reps),
        weightKg = Numbers.parseDoubleOrNull(weight),
        distanceM = Numbers.parseDoubleOrNull(distance),
        timeMin = Numbers.parseDoubleOrNull(time),
        restMin = Numbers.parseDoubleOrNull(rest),
    )
}

data class ExerciseDraft(
    val name: String = "",
    val kind: String? = null,
    val rest: String = "",
    val note: String = "",
    val sets: List<SetDraft> = listOf(SetDraft()),
) {
    val title: String
        get() = name.ifBlank { "Упражнение" }
}

data class WorkoutDraft(
    val id: Long = 0L,
    val athleteId: Long,
    val date: String,
    val startTime: String = "",
    val title: String = "",
    val status: String? = null,
    val duration: String = "",
    val rest: String = "",
    val note: String = "",
    val exercises: List<ExerciseDraft> = emptyList(),
) {
    val isNew: Boolean get() = id == 0L

    val startTimeError: Boolean
        get() = startTime.isNotBlank() && !Numbers.isValidTimeOfDay(startTime)
}

fun WorkoutDraft.toInput(): WorkoutInput = WorkoutInput(
    id = id,
    athleteId = athleteId,
    date = date,
    startTime = startTime.trim().takeIf { it.isNotBlank() },
    title = title,
    status = status,
    durationMin = Numbers.parseDoubleOrNull(duration),
    restMin = Numbers.parseDoubleOrNull(rest),
    note = note,
    exercises = exercises.map { exercise ->
        ExerciseInput(
            name = exercise.name,
            kind = exercise.kind,
            restMin = Numbers.parseDoubleOrNull(exercise.rest),
            note = exercise.note,
            sets = exercise.sets.map { it.toInput() },
        )
    },
)

fun WorkoutInput.toDraft(): WorkoutDraft = WorkoutDraft(
    id = id,
    athleteId = athleteId,
    date = date,
    startTime = startTime.orEmpty(),
    title = title.orEmpty(),
    status = status,
    duration = Numbers.format(durationMin, 2).orEmpty(),
    rest = Numbers.format(restMin, 2).orEmpty(),
    note = note.orEmpty(),
    exercises = exercises.map { exercise ->
        ExerciseDraft(
            name = exercise.name.orEmpty(),
            kind = exercise.kind,
            rest = Numbers.format(exercise.restMin, 2).orEmpty(),
            note = exercise.note.orEmpty(),
            sets = exercise.sets
                .map { set ->
                    SetDraft(
                        reps = set.reps?.toString().orEmpty(),
                        weight = Numbers.format(set.weightKg, 2).orEmpty(),
                        distance = Numbers.format(set.distanceM, 1).orEmpty(),
                        time = Numbers.format(set.timeMin, 2).orEmpty(),
                        rest = Numbers.format(set.restMin, 2).orEmpty(),
                    )
                }
                .ifEmpty { listOf(SetDraft()) },
        )
    },
)

/** Пустой черновик: заполнена только дата, остальное пользователь добавит сам. */
fun blankWorkoutDraft(athleteId: Long, date: String): WorkoutDraft = WorkoutDraft(
    athleteId = athleteId,
    date = date,
    exercises = emptyList(),
)
