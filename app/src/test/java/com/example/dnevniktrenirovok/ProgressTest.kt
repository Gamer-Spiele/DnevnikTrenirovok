package com.example.dnevniktrenirovok

import com.example.dnevniktrenirovok.repo.ExerciseInput
import com.example.dnevniktrenirovok.repo.SetInput
import com.example.dnevniktrenirovok.repo.WorkoutInput
import com.example.dnevniktrenirovok.repo.withProgressCleared
import com.example.dnevniktrenirovok.ui.ExerciseDraft
import com.example.dnevniktrenirovok.ui.SetDraft
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Отметки выполнения: что считается записанным подходом и почему «Заполнить из прошлой»
 * приходит без галочек.
 */
class ProgressTest {

    @Test
    fun `подход с одной отметкой уже не пустой`() {
        assertTrue(SetInput(done = true).hasData)
        assertFalse(SetInput().hasData)
        assertTrue(ExerciseInput(done = true).hasData)
        assertFalse(ExerciseInput().hasData)
    }

    @Test
    fun `копия прошлой тренировки приходит без отметок`() {
        val source = WorkoutInput(
            id = 7L,
            athleteId = 1L,
            date = "2026-12-05",
            exercises = listOf(
                ExerciseInput(
                    id = 3L,
                    name = "Жим лёжа",
                    done = true,
                    sets = listOf(
                        SetInput(reps = 12, weightKg = 40.0, done = true),
                        SetInput(reps = 8, weightKg = 70.0, done = true),
                    ),
                ),
            ),
        )

        val copy = source.withProgressCleared()

        assertFalse(copy.exercises.single().done)
        assertTrue(copy.exercises.single().sets.none { it.done })
        // Состав не страдает: числа и названия остаются как были.
        assertEquals("Жим лёжа", copy.exercises.single().name)
        assertEquals(listOf(12, 8), copy.exercises.single().sets.map { it.reps })
        assertEquals(listOf(40.0, 70.0), copy.exercises.single().sets.map { it.weightKg })
        // Исходный объект не меняется: данные прошлой тренировки остаются её собственными.
        assertTrue(source.exercises.single().done)
    }

    @Test
    fun `кол-во не делает пустую строку подходом`() {
        // «Кол-во 3» без повторов и веса — ещё не подход: сохранять нечего.
        assertFalse(SetDraft(count = "3").hasData)
        assertTrue(SetDraft(count = "3", reps = "12").hasData)
    }

    @Test
    fun `галочка упражнения отмечает все заполненные подходы`() {
        val draft = ExerciseDraft(
            name = "Жим лёжа",
            sets = listOf(
                SetDraft(reps = "12", weight = "40"),
                SetDraft(reps = "8", weight = "70"),
                SetDraft(),
            ),
        )

        val done = draft.withDone(true)

        assertTrue(done.done)
        assertEquals(2, done.filledSets)
        assertEquals(2, done.doneSets)
        // Пустая заготовка остаётся пустой: она не подход и в отчёт не попадает.
        assertFalse(done.sets.last().done)
        assertFalse(done.sets.last().hasData)
        // Исходный черновик не меняется: состояние Compose неизменяемо.
        assertFalse(draft.done)
        assertTrue(draft.sets.none { it.done })
    }

    @Test
    fun `снятая галочка упражнения снимает отметки со всех подходов`() {
        val marked = ExerciseDraft(
            name = "Жим лёжа",
            done = true,
            sets = listOf(
                SetDraft(reps = "12", done = true),
                SetDraft(reps = "8", weight = "70", done = true),
                SetDraft(time = "1"),
            ),
        )
        val cleared = marked.withDone(true).withDone(false)

        assertFalse(cleared.done)
        assertEquals(0, cleared.doneSets)
        assertTrue(cleared.sets.none { it.done })
        // Заполненность не зависит от отметки: подходы остаются подходами.
        assertEquals(3, cleared.filledSets)
    }
}
