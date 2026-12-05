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

    @Update
    suspend fun update(athlete: Athlete)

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
    fun observeById(id: Long): Flow<WorkoutWithDetails?>

    @Transaction
    @Query("SELECT * FROM workouts WHERE id = :id")
    suspend fun findById(id: Long): WorkoutWithDetails?

    @Query(
        "SELECT * FROM workouts WHERE athleteId = :athleteId AND date < :date " +
            "ORDER BY date DESC, id DESC LIMIT 1",
    )
    suspend fun findLastBefore(athleteId: Long, date: String): Workout?

    @Query("SELECT COUNT(*) FROM workouts WHERE athleteId = :athleteId AND date = :date")
    fun observeDayCount(athleteId: Long, date: String): Flow<Int>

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

    @Query("DELETE FROM exercises WHERE workoutId = :workoutId")
    suspend fun deleteExercisesOf(workoutId: Long)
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

    @Query("SELECT * FROM measurements WHERE athleteId = :athleteId AND date = :date LIMIT 1")
    fun observeByDate(athleteId: Long, date: String): Flow<Measurement?>

    @Query("SELECT * FROM measurements WHERE athleteId = :athleteId ORDER BY date DESC LIMIT 1")
    fun observeLatest(athleteId: Long): Flow<Measurement?>

    @Query(
        "SELECT * FROM measurements WHERE athleteId = :athleteId AND date < :date " +
            "ORDER BY date DESC LIMIT 1",
    )
    suspend fun findPrevious(athleteId: Long, date: String): Measurement?

    @Query("SELECT * FROM measurements WHERE athleteId = :athleteId AND date = :date LIMIT 1")
    suspend fun findByDate(athleteId: Long, date: String): Measurement?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(measurement: Measurement): Long

    @Query("DELETE FROM measurements WHERE id = :id")
    suspend fun delete(id: Long)
}
