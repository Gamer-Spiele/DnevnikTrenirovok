package com.example.dnevniktrenirovok.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        Athlete::class,
        Workout::class,
        Exercise::class,
        ExerciseSet::class,
        Meal::class,
        Measurement::class,
        WorkoutDrawing::class,
        ExerciseMedia::class,
        ReportNote::class,
    ],
    version = 8,
    exportSchema = false,
)
abstract class DiaryDatabase : RoomDatabase() {

    abstract fun athleteDao(): AthleteDao

    abstract fun workoutDao(): WorkoutDao

    abstract fun mealDao(): MealDao

    abstract fun measurementDao(): MeasurementDao

    abstract fun reportNoteDao(): ReportNoteDao

    companion object {
        private const val DB_NAME = "training_diary.db"

        @Volatile
        private var instance: DiaryDatabase? = null

        fun get(context: Context): DiaryDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    DiaryDatabase::class.java,
                    DB_NAME,
                )
                    .addMigrations(
                        MIGRATION_1_2,
                        MIGRATION_2_3,
                        MIGRATION_3_4,
                        MIGRATION_4_5,
                        MIGRATION_5_6,
                        MIGRATION_6_7,
                        MIGRATION_7_8,
                    )
                    .build()
                    .also { instance = it }
            }
    }
}
