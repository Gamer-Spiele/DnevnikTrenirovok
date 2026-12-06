package com.example.dnevniktrenirovok.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AthleteDao {

    @Query("SELECT * FROM athletes ORDER BY isSelf DESC, name COLLATE NOCASE")
    fun observeAll(): Flow<List<Athlete>>

    @Query("SELECT * FROM athletes WHERE isSelf = 1 LIMIT 1")
    suspend fun findSelf(): Athlete?

    @Query("SELECT * FROM athletes WHERE id = :id")
    fun observeById(id: Long): Flow<Athlete?>

    @Insert
    suspend fun insert(athlete: Athlete): Long

    @Query("UPDATE athletes SET name = :name, note = :note WHERE id = :id")
    suspend fun rename(id: Long, name: String, note: String?)

    @Query("DELETE FROM athletes WHERE id = :id AND isSelf = 0")
    suspend fun deleteSecondary(id: Long)
}

@Dao
interface WorkoutDao {

    @Transaction
    @Query(
        "SELECT * FROM workouts WHERE athleteId = :athleteId AND date BETWEEN :from AND :to " +
            "ORDER BY date, startTime IS NULL, startTime, id",
    )
    fun observeRange(athleteId: Long, from: String, to: String): Flow<List<WorkoutWithDetails>>

    @Transaction
    @Query(
        "SELECT * FROM workouts WHERE athleteId = :athleteId AND date = :date " +
            "ORDER BY startTime IS NULL, startTime, id",
    )
    fun observeDay(athleteId: Long, date: String): Flow<List<WorkoutWithDetails>>

    @Transaction
    @Query("SELECT * FROM workouts WHERE id = :id")
    suspend fun findById(id: Long): WorkoutWithDetails?

    @Query(
        "SELECT * FROM workouts WHERE athleteId = :athleteId AND date < :date " +
            "ORDER BY date DESC, id DESC LIMIT 1",
    )
    suspend fun findLastBefore(athleteId: Long, date: String): Workout?

    @Query("SELECT createdAt FROM workouts WHERE id = :id")
    suspend fun createdAt(id: Long): Long?

    @Insert
    suspend fun insert(workout: Workout): Long

    @Update
    suspend fun update(workout: Workout)

    @Query("DELETE FROM workouts WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("UPDATE workouts SET status = :status WHERE id = :id")
    suspend fun setStatus(id: Long, status: String?)

    @Insert
    suspend fun insertExercises(exercises: List<Exercise>): List<Long>

    @Insert
    suspend fun insertSets(sets: List<ExerciseSet>): List<Long>

    @Query("SELECT * FROM exercises WHERE workoutId = :workoutId")
    suspend fun findExercises(workoutId: Long): List<Exercise>

    @Update
    suspend fun updateExercise(exercise: Exercise)

    /** Отметка выполнения упражнения одним тапом: переживает сохранение без черновика. */
    @Query("UPDATE exercises SET done = :done WHERE id = :id")
    suspend fun setExerciseDone(id: Long, done: Boolean)

    @Query("UPDATE exercise_sets SET done = :done WHERE id = :id")
    suspend fun setSetDone(id: Long, done: Boolean)

    /** Отметка всех подходов упражнения разом: мастер-галочка упражнения. */
    @Query("UPDATE exercise_sets SET done = :done WHERE exerciseId = :exerciseId")
    suspend fun setSetsDoneOf(exerciseId: Long, done: Boolean)

    @Query("DELETE FROM exercise_sets WHERE exerciseId = :exerciseId")
    suspend fun deleteSetsOf(exerciseId: Long)

    @Query("DELETE FROM exercises WHERE id = :id")
    suspend fun deleteExercise(id: Long)

    // --- Рисунок тренировки ---

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDrawing(drawing: WorkoutDrawing)

    @Query("DELETE FROM workout_drawings WHERE workoutId = :workoutId")
    suspend fun deleteDrawing(workoutId: Long)

    // --- Медиа упражнений ---

    @Insert
    suspend fun insertMedia(items: List<ExerciseMedia>): List<Long>

    @Query("DELETE FROM exercise_media WHERE exerciseId = :exerciseId")
    suspend fun deleteMediaOf(exerciseId: Long)

    /** Все имена файлов из базы: по ним сборщик мусора понимает, что оставить. */
    @Query("SELECT fileName FROM exercise_media")
    suspend fun allMediaFileNames(): List<String>
}

@Dao
interface MealDao {

    @Query(
        "SELECT * FROM meals WHERE athleteId = :athleteId AND date = :date " +
            "ORDER BY time IS NULL, time, id",
    )
    fun observeDay(athleteId: Long, date: String): Flow<List<Meal>>

    @Query(
        "SELECT * FROM meals WHERE athleteId = :athleteId AND date BETWEEN :from AND :to " +
            "ORDER BY date, time IS NULL, time, id",
    )
    fun observeRange(athleteId: Long, from: String, to: String): Flow<List<Meal>>

    @Insert
    suspend fun insert(meal: Meal): Long

    @Update
    suspend fun update(meal: Meal)

    @Query("DELETE FROM meals WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface MeasurementDao {

    @Query("SELECT * FROM measurements WHERE athleteId = :athleteId ORDER BY date DESC")
    fun observeAll(athleteId: Long): Flow<List<Measurement>>

    @Query("SELECT * FROM measurements WHERE athleteId = :athleteId ORDER BY date DESC LIMIT 1")
    fun observeLatest(athleteId: Long): Flow<Measurement?>

    @Query("SELECT * FROM measurements WHERE athleteId = :athleteId AND date = :date LIMIT 1")
    suspend fun findByDate(athleteId: Long, date: String): Measurement?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(measurement: Measurement): Long

    @Query("DELETE FROM measurements WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface ReportNoteDao {

    @Query(
        "SELECT text FROM report_notes " +
            "WHERE athleteId = :athleteId AND fromDate = :from AND toDate = :to",
    )
    fun observeText(athleteId: Long, from: String, to: String): Flow<String?>

    @Query(
        "SELECT text FROM report_notes " +
            "WHERE athleteId = :athleteId AND fromDate = :from AND toDate = :to",
    )
    suspend fun findText(athleteId: Long, from: String, to: String): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(note: ReportNote)

    @Query(
        "DELETE FROM report_notes " +
            "WHERE athleteId = :athleteId AND fromDate = :from AND toDate = :to",
    )
    suspend fun delete(athleteId: Long, from: String, to: String)
}