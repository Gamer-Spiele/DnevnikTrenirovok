package com.example.dnevniktrenirovok

import com.example.dnevniktrenirovok.data.Exercise
import com.example.dnevniktrenirovok.data.ExerciseSet
import com.example.dnevniktrenirovok.data.ExerciseWithSets
import com.example.dnevniktrenirovok.data.SetKinds
import com.example.dnevniktrenirovok.data.Workout
import com.example.dnevniktrenirovok.data.WorkoutWithDetails
import com.example.dnevniktrenirovok.ui.describe
import com.example.dnevniktrenirovok.ui.progressLine
import com.example.dnevniktrenirovok.ui.summaryLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Как подходы с разминкой читаются в дневнике. */
class SetsFormattingTest {

    private fun set(
        reps: Int?,
        weight: Double?,
        warmup: Boolean = false,
        done: Boolean = false,
        count: Int = 1,
    ) = ExerciseSet(
        exerciseId = 1,
        reps = reps,
        weightKg = weight,
        kind = if (warmup) SetKinds.WARMUP else null,
        done = done,
        repeatCount = count,
    )

    private fun exercise(vararg sets: ExerciseSet) = ExerciseWithSets(
        exercise = Exercise(id = 1, workoutId = 1, name = "Жим лёжа", position = 0),
        sets = sets.toList(),
    )

    @Test
    fun `подход описывается весом и повторами`() {
        assertEquals("70 кг × 12", set(12, 70.0).describe())
        assertEquals("100 м", set(null, null).copy(distanceM = 100.0).describe())
        assertEquals("—", set(null, null).describe())
    }

    @Test
    fun `кол-во дописывается к подходу как умножение`() {
        assertEquals("70 кг × 12 ×3", set(12, 70.0, count = 3).describe())
        // Кол-во из одного повтора не пишется: «×1» — шум.
        assertEquals("70 кг × 8", set(8, 70.0, count = 1).describe())
    }

    @Test
    fun `строка упражнения считает подходы, разминку и прогресс`() {
        val line = exercise(
            set(12, 40.0, warmup = true),
            set(12, 40.0, warmup = true),
            set(8, 70.0, done = true),
        ).progressLine()

        assertEquals("3 подхода · 2 разминочных · выполнено 1 из 3", line)
    }

    @Test
    fun `кол-во считается повторами в сводке`() {
        val line = exercise(
            set(12, 40.0, warmup = true),
            set(8, 70.0, count = 3),
        ).progressLine()

        // Три повтора рабочего подхода — это три подхода, а не один.
        assertEquals("4 подхода · 1 разминочных · выполнено 0 из 4", line)
    }

    @Test
    fun `разминочные подходы идут первыми`() {
        val ordered = exercise(
            set(8, 70.0),
            set(12, 40.0, warmup = true),
        ).orderedFilledSets

        assertEquals(2, ordered.size)
        assertTrue(SetKinds.isWarmup(ordered.first().kind))
        assertFalse(SetKinds.isWarmup(ordered.last().kind))
    }

    @Test
    fun `упражнение без заполненных подходов так и говорит`() {
        assertEquals("без подходов", exercise(set(null, null)).progressLine())
    }

    @Test
    fun `итог тренировки считает подходы и выделяет разминку`() {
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
                    set(8, 70.0),
                ),
            ),
        )

        assertEquals(3, workout.setCount)
        assertEquals("1 упражнение · 3 подхода · 2 разминочных · 45 мин · 18:30", workout.summaryLine())
    }

    @Test
    fun `отмеченные подходы видны в строке и в сводке`() {
        val marked = exercise(
            set(12, 40.0, warmup = true),
            set(8, 70.0, done = true),
        )
        val line = marked.progressLine()
        assertEquals("2 подхода · 1 разминочных · выполнено 1 из 2", line)
        assertEquals(1, marked.doneCount)
        assertEquals(2, marked.setCount)
        assertFalse(marked.allSetsDone)

        val workout = WorkoutWithDetails(
            workout = Workout(id = 1, athleteId = 1, date = "2026-12-05"),
            exercises = listOf(marked),
        )
        assertEquals(1, workout.doneSets)
        assertTrue(workout.summaryLine(), workout.summaryLine().contains("выполнено 1 из 2"))
    }

    @Test
    fun `подход без цифр, но отмеченный, остаётся записью`() {
        val markedOnly = ExerciseSet(exerciseId = 1, done = true)
        val single = exercise(markedOnly)

        assertEquals(1, single.setCount)
        assertEquals("1 подход · выполнено 1 из 1", single.progressLine())
        assertEquals("без цифр", single.orderedFilledSets.single().describe())
        assertTrue(single.allSetsDone)
    }

    @Test
    fun `упражнение без подходов отмечается вручную`() {
        val done = ExerciseWithSets(
            exercise = Exercise(id = 1, workoutId = 1, name = "Планка", done = true),
            sets = emptyList(),
        )
        val workout = WorkoutWithDetails(
            workout = Workout(id = 1, athleteId = 1, date = "2026-12-05"),
            exercises = listOf(done),
        )

        assertEquals(1, workout.doneExercises)
        // Подходов нет — прогресс по подходам не выдумывается.
        assertEquals(0, workout.doneSets)
        assertFalse(done.allSetsDone)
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
