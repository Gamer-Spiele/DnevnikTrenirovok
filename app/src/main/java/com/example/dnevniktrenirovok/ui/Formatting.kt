package com.example.dnevniktrenirovok.ui

import com.example.dnevniktrenirovok.data.ExerciseSet
import com.example.dnevniktrenirovok.data.ExerciseWithSets
import com.example.dnevniktrenirovok.data.Meal
import com.example.dnevniktrenirovok.data.Measurement
import com.example.dnevniktrenirovok.data.WorkoutWithDetails
import com.example.dnevniktrenirovok.util.Body
import com.example.dnevniktrenirovok.util.Format
import com.example.dnevniktrenirovok.util.Numbers
import com.example.dnevniktrenirovok.util.Nutrition

fun WorkoutWithDetails.displayTitle(): String =
    workout.title?.takeIf { it.isNotBlank() } ?: "Тренировка"

fun ExerciseWithSets.displayName(): String =
    exercise.name?.takeIf { it.isNotBlank() } ?: "Упражнение"

/** «60 кг × 8», «5 км», «1:30», «отдых 90 с» — только заполненные параметры. */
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
    return if (parts.isEmpty()) "—" else parts.joinToString(" · ")
}

fun ExerciseWithSets.setsLine(): String {
    val filled = sortedSets.filter { it.hasAnyValue }
    return if (filled.isEmpty()) {
        "без подходов"
    } else {
        Format.sets(filled.size) + ": " + filled.joinToString(" / ") { it.describe() }
    }
}

fun WorkoutWithDetails.summaryLine(): String {
    val exercises = sortedExercises
    if (exercises.isEmpty()) return "Без деталей — отметка дня"
    val parts = ArrayList<String>(3)
    parts += Format.exercises(exercises.size)
    val sets = exercises.sumOf { item -> item.sortedSets.count { it.hasAnyValue } }
    if (sets > 0) parts += Format.sets(sets)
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
