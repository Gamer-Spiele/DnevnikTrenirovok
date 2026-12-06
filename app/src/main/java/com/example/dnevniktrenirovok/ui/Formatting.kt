package com.example.dnevniktrenirovok.ui

import com.example.dnevniktrenirovok.data.ExerciseSet
import com.example.dnevniktrenirovok.data.ExerciseWithSets
import com.example.dnevniktrenirovok.data.Meal
import com.example.dnevniktrenirovok.data.Measurement
import com.example.dnevniktrenirovok.data.SetKinds
import com.example.dnevniktrenirovok.data.WorkoutWithDetails
import com.example.dnevniktrenirovok.util.Body
import com.example.dnevniktrenirovok.util.Format
import com.example.dnevniktrenirovok.util.Numbers
import com.example.dnevniktrenirovok.util.Nutrition

fun WorkoutWithDetails.displayTitle(): String =
    workout.title?.takeIf { it.isNotBlank() } ?: "Тренировка"

fun ExerciseWithSets.displayName(): String =
    exercise.name?.takeIf { it.isNotBlank() } ?: "Упражнение"

/**
 * «60 кг × 8», «82,5 кг × 8 ×3», «5 км», «1,5 мин», «отдых 2 мин» — только заполненные
 * параметры. «×3» означает серию: подход повторили три раза.
 */
fun ExerciseSet.describe(): String {
    val parts = ArrayList<String>(4)
    when {
        weightKg != null && reps != null -> parts += "${Format.weight(weightKg)} × $reps"
        weightKg != null -> parts += Format.weight(weightKg).orEmpty()
        reps != null -> parts += "$reps повт."
    }
    Format.distance(distanceM)?.let { parts += it }
    Format.minutesValue(timeMin)?.let { parts += it }
    Format.restMinutes(restMin)?.let { parts += "отдых $it" }
    if (parts.isEmpty()) return "—"
    val text = parts.joinToString(" · ")
    return if (repeats > 1) "$text ×$repeats" else text
}

/**
 * Строка подходов упражнения: разминка отдельной группой, рабочие подходы — россыпью.
 * Серия считается за несколько подходов, поэтому «3 подхода» при одной строке — норма.
 */
fun ExerciseWithSets.setsLine(): String {
    val filled = orderedFilledSets
    if (filled.isEmpty()) return "без подходов"
    val warmup = filled.filter { SetKinds.isWarmup(it.kind) }
    val working = filled.filterNot { SetKinds.isWarmup(it.kind) }
    val parts = ArrayList<String>(3)
    parts += Format.sets(totalRepeats)
    if (warmup.isNotEmpty()) {
        parts += "разминка: " + warmup.joinToString(", ") { it.describe() }
    }
    if (working.isNotEmpty()) {
        parts += working.joinToString(" / ") { it.describe() }
    }
    return parts.joinToString(" · ")
}

fun WorkoutWithDetails.summaryLine(): String {
    val exercises = sortedExercises
    if (exercises.isEmpty()) return "Без деталей — отметка дня"
    val parts = ArrayList<String>(4)
    parts += Format.exercises(exercises.size)
    val warmup = exercises.sumOf { exercise ->
        exercise.orderedFilledSets.filter { SetKinds.isWarmup(it.kind) }.sumOf { it.repeats }
    }
    val total = totalRepeats
    if (total > 0) parts += Format.sets(total)
    if (warmup > 0) parts += "$warmup разминочных"
    val duration = Format.minutesValue(workout.durationMin)
    if (duration != null) parts += duration
    if (workout.startTime != null) parts += workout.startTime
    return parts.joinToString(" · ")
}

fun List<Meal>.nutritionTotals(): Nutrition.Totals = Nutrition.totals(
    map {
        Nutrition.Entry(
            kcal = it.kcal,
            proteinG = it.proteinG,
            fatG = it.fatG,
            carbsG = it.carbsG,
        )
    },
)

fun Nutrition.Totals.summaryLine(): String =
    "${Numbers.format(kcal, 0)} ккал · Б ${Numbers.format(proteinG, 0)} · Ж ${Numbers.format(fatG, 0)} · У ${Numbers.format(carbsG, 0)}"

fun Measurement.summaryLine(): String {
    val parts = ArrayList<String>(4)
    Body.bmi(heightCm, weightKg)?.let { bmi ->
        parts += "ИМТ ${Numbers.format(bmi, 1)} (${Body.bmiLabel(bmi)})"
    }
    weightKg?.let { parts += "вес ${Numbers.format(it, 1)} кг" }
    waistCm?.let { parts += "талия ${Numbers.format(it, 1)} см" }
    chestCm?.let { parts += "грудь ${Numbers.format(it, 1)} см" }
    return if (parts.isEmpty()) "Замер без показателей" else parts.joinToString(" · ")
}
