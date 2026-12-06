package com.example.dnevniktrenirovok

import com.example.dnevniktrenirovok.data.Exercise
import com.example.dnevniktrenirovok.data.ExerciseSet
import com.example.dnevniktrenirovok.data.ExerciseWithSets
import com.example.dnevniktrenirovok.data.SetKinds
import com.example.dnevniktrenirovok.data.Workout
import com.example.dnevniktrenirovok.data.WorkoutWithDetails
import com.example.dnevniktrenirovok.ui.describe
import com.example.dnevniktrenirovok.ui.setsLine
import com.example.dnevniktrenirovok.ui.summaryLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Как подходы с сериями и разминкой читаются в дневнике. */
class SetsFormattingTest {

    private fun set(
        reps: Int?,
        weight: Double?,
        series: Int = 1,
        warmup: Boolean = false,
    ) = ExerciseSet(
        exerciseId = 1,
        reps = reps,
        weightKg = weight,
        series = series,
        kind = if (warmup) SetKinds.WARMUP else null,
    )

    private fun exercise(vararg sets: ExerciseSet) = ExerciseWithSets(
        exercise = Exercise(id = 1, workoutId = 1, name = "Жим лёжа", position = 0),
        sets = sets.toList(),
    )

    @Test
    fun `серия дописывается к подходу как умножение`() {
        assertEquals("70 кг × 12", set(12, 70.0).describe())
        assertEquals("70 кг × 12 ×3", set(12, 70.0, series = 3).describe())
        assertEquals("100 м", set(null, null).copy(distanceM = 100.0).describe())
        assertEquals("—", set(null, null).describe())
    }

    @Test
    fun `разминка выводится отдельной группой, серия считается за несколько подходов`() {
        val line = exercise(
            set(12, 40.0, warmup = true),
            set(12, 40.0, warmup = true),
            set(8, 70.0, series = 3),
        ).setsLine()

        assertTrue(line, line.startsWith("5 подходов"))
        assertTrue(line, line.contains("разминка: 40 кг × 12, 40 кг × 12"))
        assertTrue(line, line.contains("70 кг × 8 ×3"))
    }

    @Test
    fun `упражнение без заполненных подходов так и говорит`() {
        assertEquals("без подходов", exercise(set(null, null)).setsLine())
    }

    @Test
    fun `итог тренировки считает серии и выделяет разминку`() {
        val workout = WorkoutWithDetails(
            workout = Workout(
                id = 1,
                athleteId = 1,
                date = "2026-12-05",
                startTime = "18:30",
                durationMin = 45.0,
            ),
            exercises = listOf(
                exercise(
                    set(12, 40.0, warmup = true),
                    set(12, 40.0, warmup = true),
                    set(8, 70.0, series = 3),
                ),
            ),
        )

        assertEquals(5, workout.totalRepeats)
        assertEquals("1 упражнение · 5 подходов · 2 разминочных · 45 мин · 18:30", workout.summaryLine())
    }

    @Test
    fun `пустая тренировка остаётся отметкой дня`() {
        val workout = WorkoutWithDetails(
            workout = Workout(id = 1, athleteId = 1, date = "2026-12-05"),
            exercises = emptyList(),
        )
        assertEquals("Без деталей — отметка дня", workout.summaryLine())
    }
}
