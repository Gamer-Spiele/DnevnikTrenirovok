package com.example.dnevniktrenirovok.data

import androidx.room.Embedded
import androidx.room.Relation

data class ExerciseWithSets(
    @Embedded val exercise: Exercise,
    @Relation(parentColumn = "id", entityColumn = "exerciseId")
    val sets: List<ExerciseSet>,
) {
    val sortedSets: List<ExerciseSet> get() = sets.sortedBy { it.position }
}

data class WorkoutWithDetails(
    @Embedded val workout: Workout,
    @Relation(entity = Exercise::class, parentColumn = "id", entityColumn = "workoutId")
    val exercises: List<ExerciseWithSets>,
) {
    val sortedExercises: List<ExerciseWithSets> get() = exercises.sortedBy { it.exercise.position }

    /** Есть ли в тренировке хоть какие-то данные помимо даты. */
    val hasDetails: Boolean
        get() = !workout.title.isNullOrBlank() ||
            !workout.note.isNullOrBlank() ||
            workout.startTime != null ||
            workout.durationMin != null ||
            workout.restMin != null ||
            workout.status != null ||
            exercises.any { item ->
                !item.exercise.name.isNullOrBlank() ||
                    !item.exercise.note.isNullOrBlank() ||
                    item.sets.any { set ->
                        set.reps != null || set.weightKg != null || set.distanceM != null ||
                            set.timeMin != null || set.restMin != null
                    }
            }
}
