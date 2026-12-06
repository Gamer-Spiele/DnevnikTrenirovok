package com.example.dnevniktrenirovok.ui

import com.example.dnevniktrenirovok.data.SetKinds
import com.example.dnevniktrenirovok.repo.ExerciseInput
import com.example.dnevniktrenirovok.repo.MediaInput
import com.example.dnevniktrenirovok.repo.SetInput
import com.example.dnevniktrenirovok.repo.WorkoutInput
import com.example.dnevniktrenirovok.util.Numbers
import com.example.dnevniktrenirovok.util.Sketch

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
    /** WARMUP или пусто — обычный рабочий подход. */
    val kind: String? = null,
    /** Подход отмечен выполненным во время тренировки. */
    val done: Boolean = false,
    /**
     * «Кол-во»: сколько одинаковых подходов записано одной строкой. Пустое поле
     * означает один подход, как и значение по умолчанию.
     */
    val count: String = "1",
) {
    val warmup: Boolean get() = SetKinds.isWarmup(kind)

    /** Сколько подходов закрывает строка: 1…99, мусор в поле даёт 1. */
    val repeats: Int
        get() = Numbers.parseIntOrNull(count)?.coerceIn(1, SetKinds.MAX_REPEATS) ?: 1

    /**
     * Есть ли что сохранять: цифры или отметка. Пустая строка формы в редактировании
     * нужна только для ввода и в счётчики прогресса не входит.
     */
    val hasData: Boolean
        get() = done || reps.isNotBlank() || weight.isNotBlank() ||
            distance.isNotBlank() || time.isNotBlank() || rest.isNotBlank()

    fun toInput(): SetInput = SetInput(
        reps = Numbers.parseIntOrNull(reps),
        weightKg = Numbers.parseDoubleOrNull(weight),
        distanceM = Numbers.parseDoubleOrNull(distance),
        timeMin = Numbers.parseDoubleOrNull(time),
        restMin = Numbers.parseDoubleOrNull(rest),
        kind = kind,
        done = done,
        repeatCount = repeats,
    )
}

/** Фото или видео упражнения: файл уже в `filesDir/media`, здесь только метаданные. */
data class MediaDraft(
    val kind: String,
    val fileName: String,
    val mime: String? = null,
    val widthPx: Int? = null,
    val heightPx: Int? = null,
    val durationMs: Long? = null,
) {
    fun toInput(): MediaInput = MediaInput(
        kind = kind,
        fileName = fileName,
        mime = mime,
        widthPx = widthPx,
        heightPx = heightPx,
        durationMs = durationMs,
    )
}

data class ExerciseDraft(
    /** id = 0 — упражнение ещё не сохранено; по нему сохранение понимает, что менять. */
    val id: Long = 0L,
    val name: String = "",
    val kind: String? = null,
    val rest: String = "",
    val note: String = "",
    val sets: List<SetDraft> = listOf(SetDraft()),
    val media: List<MediaDraft> = emptyList(),
    /** Упражнение отмечено выполненным вручную. */
    val done: Boolean = false,
) {
    /** Сколько подходов записано в форме: кол-во считается повторами, пустые строки — нет. */
    val filledSets: Int get() = sets.filter { it.hasData }.sumOf { it.repeats }

    /** Сколько заполненных подходов отмечено выполненными: кол-во считается повторами. */
    val doneSets: Int get() = sets.filter { it.hasData && it.done }.sumOf { it.repeats }

    /**
     * Галочка упражнения — мастер-переключатель для его подходов: отмеченное упражнение
     * означает, что сделаны все заполненные подходы, снятое — что не сделано ничего.
     *
     * Пустые строки-заготовки не трогаются: они нужны только для ввода и в отчёт
     * не попадают, поэтому превращать их в отмеченные подходы нельзя.
     */
    fun withDone(value: Boolean): ExerciseDraft = copy(
        done = value,
        sets = sets.map { set ->
            if (set.hasData) set.copy(done = value) else set
        },
    )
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
    /** Рисунок от руки; пустой — «не приложен». */
    val drawing: Sketch = Sketch(),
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
            id = exercise.id,
            name = exercise.name,
            kind = exercise.kind,
            restMin = Numbers.parseDoubleOrNull(exercise.rest),
            note = exercise.note,
            sets = exercise.sets.map { it.toInput() },
            media = exercise.media.map { it.toInput() },
            done = exercise.done,
        )
    },
    drawing = drawing,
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
            id = exercise.id,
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
                        kind = set.kind,
                        done = set.done,
                        count = set.repeatCount.toString(),
                    )
                }
                .ifEmpty { listOf(SetDraft()) },
            media = exercise.media.map { media ->
                MediaDraft(
                    kind = media.kind,
                    fileName = media.fileName,
                    mime = media.mime,
                    widthPx = media.widthPx,
                    heightPx = media.heightPx,
                    durationMs = media.durationMs,
                )
            },
            done = exercise.done,
        )
    },
    drawing = drawing,
)

/** Пустой черновик: заполнена только дата, остальное пользователь добавит сам. */
fun blankWorkoutDraft(athleteId: Long, date: String): WorkoutDraft = WorkoutDraft(
    athleteId = athleteId,
    date = date,
    exercises = emptyList(),
)
