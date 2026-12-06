package com.example.dnevniktrenirovok.data

import androidx.room.Embedded
import androidx.room.Relation

data class ExerciseWithSets(
    @Embedded val exercise: Exercise,
    @Relation(parentColumn = "id", entityColumn = "exerciseId")
    val sets: List<ExerciseSet>,
    @Relation(parentColumn = "id", entityColumn = "exerciseId")
    val media: List<ExerciseMedia> = emptyList(),
) {
    val sortedSets: List<ExerciseSet> get() = sets.sortedBy { it.position }

    val sortedMedia: List<ExerciseMedia> get() = media.sortedBy { it.position }

    /**
     * Заполненные подходы в порядке показа: сначала разминочные, затем рабочие.
     * Ввод в редакторе идёт двумя блоками, поэтому порядок задаётся при чтении,
     * а не хранением: старые записи без типа остаются рабочими.
     */
    val orderedFilledSets: List<ExerciseSet>
        get() {
            val filled = sortedSets.filter { it.hasAnyValue }
            return filled.filter { SetKinds.isWarmup(it.kind) } +
                filled.filterNot { SetKinds.isWarmup(it.kind) }
        }

    /** Сколько подходов записано у упражнения: кол-во из трёх считается за три. */
    val setCount: Int get() = orderedFilledSets.sumOf { it.repeats }

    /** Сколько подходов уже отмечено выполненными, с учётом кол-ва. */
    val doneCount: Int get() = orderedFilledSets.filter { it.done }.sumOf { it.repeats }

    /** Все записанные подходы отмечены; у упражнения без подходов — false. */
    val allSetsDone: Boolean get() = setCount > 0 && doneCount == setCount
}

data class WorkoutWithDetails(
    @Embedded val workout: Workout,
    @Relation(entity = Exercise::class, parentColumn = "id", entityColumn = "workoutId")
    val exercises: List<ExerciseWithSets>,
    @Relation(parentColumn = "id", entityColumn = "workoutId")
    val drawing: WorkoutDrawing? = null,
) {
    val sortedExercises: List<ExerciseWithSets> get() = exercises.sortedBy { it.exercise.position }

    /** Сколько подходов в тренировке: кол-во подходов учитывается. */
    val setCount: Int get() = sortedExercises.sumOf { it.setCount }

    /** Сколько подходов отмечено выполненными. */
    val doneSets: Int get() = sortedExercises.sumOf { it.doneCount }

    /** Сколько упражнений отмечено выполненными вручную. */
    val doneExercises: Int get() = sortedExercises.count { it.exercise.done }

    /** Приложен ли рисунок от руки. */
    val hasDrawing: Boolean get() = !drawing?.strokes.isNullOrBlank()
}
