package com.example.dnevniktrenirovok.repo

import androidx.room.withTransaction
import com.example.dnevniktrenirovok.data.Athlete
import com.example.dnevniktrenirovok.data.DiaryDatabase
import com.example.dnevniktrenirovok.data.Exercise
import com.example.dnevniktrenirovok.data.ExerciseKinds
import com.example.dnevniktrenirovok.data.ExerciseSet
import com.example.dnevniktrenirovok.data.ExerciseWithSets
import com.example.dnevniktrenirovok.data.Meal
import com.example.dnevniktrenirovok.data.Measurement
import com.example.dnevniktrenirovok.data.Workout
import com.example.dnevniktrenirovok.data.WorkoutStatuses
import com.example.dnevniktrenirovok.data.WorkoutWithDetails
import com.example.dnevniktrenirovok.util.Dates
import com.example.dnevniktrenirovok.util.Export
import com.example.dnevniktrenirovok.util.ExportRow
import com.example.dnevniktrenirovok.util.Numbers
import com.example.dnevniktrenirovok.util.Nutrition
import com.example.dnevniktrenirovok.util.ReportTables
import com.example.dnevniktrenirovok.util.WordDoc
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Единственная точка доступа к базе: экраны не знают про Room.
 * Всё, что не заполнено пользователем, сохраняется как null.
 */
class DiaryRepository(private val db: DiaryDatabase) {

    private val athletes = db.athleteDao()
    private val workouts = db.workoutDao()
    private val meals = db.mealDao()
    private val measurements = db.measurementDao()

    private val selfAthleteLock = Mutex()

    // --- Профили ---

    fun observeAthletes(): Flow<List<Athlete>> = athletes.observeAll()

    /** Гарантирует наличие профиля «Я»: без него дневник некуда писать. */
    suspend fun ensureSelfAthlete(): Athlete = selfAthleteLock.withLock {
        athletes.findSelf() ?: run {
            val id = athletes.insert(Athlete(name = "Я", isSelf = true))
            athletes.observeById(id).first() ?: Athlete(id = id, name = "Я", isSelf = true)
        }
    }

    suspend fun createAthlete(name: String): Long =
        athletes.insert(Athlete(name = name.trim()))

    suspend fun renameAthlete(id: Long, name: String, note: String?) {
        athletes.rename(
            id = id,
            name = name.trim(),
            note = note?.trim()?.takeIf { it.isNotEmpty() },
        )
    }

    suspend fun deleteAthlete(id: Long) = athletes.deleteSecondary(id)

    // --- Тренировки ---

    fun observeWorkouts(athleteId: Long, from: LocalDate, to: LocalDate): Flow<List<WorkoutWithDetails>> =
        workouts.observeRange(athleteId, Dates.iso(from), Dates.iso(to))

    fun observeDayWorkouts(athleteId: Long, date: LocalDate): Flow<List<WorkoutWithDetails>> =
        workouts.observeDay(athleteId, Dates.iso(date))

    fun observeWorkout(id: Long): Flow<WorkoutWithDetails?> = workouts.observeById(id)

    suspend fun workoutInput(id: Long): WorkoutInput? =
        workouts.findById(id)?.let { details ->
            WorkoutInput(
                id = details.workout.id,
                athleteId = details.workout.athleteId,
                date = details.workout.date,
                startTime = details.workout.startTime,
                title = details.workout.title,
                status = details.workout.status,
                durationMin = details.workout.durationMin,
                restMin = details.workout.restMin,
                note = details.workout.note,
                exercises = details.sortedExercises.map { it.toInput() },
            )
        }

    /** Содержимое последней тренировки до указанной даты — для кнопки «Из прошлой». */
    suspend fun lastWorkoutContent(athleteId: Long, date: LocalDate): WorkoutInput? {
        val last = workouts.findLastBefore(athleteId, Dates.iso(date)) ?: return null
        val details = workouts.findById(last.id) ?: return null
        return WorkoutInput(
            athleteId = athleteId,
            date = Dates.iso(date),
            startTime = details.workout.startTime,
            title = details.workout.title,
            status = WorkoutStatuses.PLANNED,
            durationMin = details.workout.durationMin,
            restMin = details.workout.restMin,
            exercises = details.sortedExercises.map { it.toInput() },
        )
    }

    suspend fun saveWorkout(input: WorkoutInput): Long = db.withTransaction { writeWorkout(input) }

    private suspend fun writeWorkout(input: WorkoutInput): Long {
        val entity = Workout(
            id = input.id,
            athleteId = input.athleteId,
            date = input.date,
            startTime = input.startTime?.trim()?.takeIf { it.isNotEmpty() },
            title = input.title?.trim()?.takeIf { it.isNotEmpty() },
            status = input.status,
            durationMin = input.durationMin,
            restMin = input.restMin,
            note = input.note?.trim()?.takeIf { it.isNotEmpty() },
        )
        val workoutId = if (input.id == 0L) {
            workouts.insert(entity)
        } else {
            workouts.update(entity)
            input.id
        }
        // Состав упражнений перезаписывается целиком: так не остаётся «висячих» подходов.
        workouts.deleteExercisesOf(workoutId)
        var position = 0
        for (exercise in input.exercises) {
            if (!exercise.hasData) continue
            val exerciseId = workouts.insertExercises(
                listOf(
                    Exercise(
                        workoutId = workoutId,
                        name = exercise.name?.trim()?.takeIf { it.isNotEmpty() },
                        kind = exercise.kind,
                        restMin = exercise.restMin,
                        note = exercise.note?.trim()?.takeIf { it.isNotEmpty() },
                        position = position++,
                    ),
                ),
            ).first()
            val filledSets = exercise.sets.filter { it.hasData }
            if (filledSets.isNotEmpty()) {
                workouts.insertSets(
                    filledSets.mapIndexed { index, set ->
                        ExerciseSet(
                            exerciseId = exerciseId,
                            position = index,
                            reps = set.reps,
                            weightKg = set.weightKg,
                            distanceM = set.distanceM,
                            timeMin = set.timeMin,
                            restMin = set.restMin,
                        )
                    },
                )
            }
        }
        return workoutId
    }

    suspend fun deleteWorkout(id: Long) = workouts.delete(id)

    suspend fun setWorkoutStatus(id: Long, status: String?) = workouts.setStatus(id, status)

    // --- Питание ---

    fun observeDayMeals(athleteId: Long, date: LocalDate): Flow<List<Meal>> =
        meals.observeDay(athleteId, Dates.iso(date))

    fun observeMeals(athleteId: Long, from: LocalDate, to: LocalDate): Flow<List<Meal>> =
        meals.observeRange(athleteId, Dates.iso(from), Dates.iso(to))

    suspend fun saveMeal(meal: Meal): Long =
        if (meal.id == 0L) meals.insert(meal) else {
            meals.update(meal)
            meal.id
        }

    suspend fun deleteMeal(id: Long) = meals.delete(id)

    // --- Антропометрия ---

    fun observeMeasurements(athleteId: Long): Flow<List<Measurement>> =
        measurements.observeAll(athleteId)

    fun observeLatestMeasurement(athleteId: Long): Flow<Measurement?> =
        measurements.observeLatest(athleteId)

    fun observeMeasurement(athleteId: Long, date: LocalDate): Flow<Measurement?> =
        measurements.observeByDate(athleteId, Dates.iso(date))

    suspend fun saveMeasurement(measurement: Measurement): Long? {
        if (!measurement.hasAnyValue && measurement.note.isNullOrBlank()) return null
        val existing = measurements.findByDate(measurement.athleteId, measurement.date)
        return measurements.upsert(measurement.copy(id = existing?.id ?: 0L))
    }

    suspend fun deleteMeasurement(id: Long) = measurements.delete(id)

    // --- Выгрузка ---

    suspend fun buildExport(
        athlete: Athlete,
        from: LocalDate,
        to: LocalDate,
        includeNutrition: Boolean,
        includeMeasurements: Boolean,
    ): ExportPayload {
        val details = workouts.observeRange(athlete.id, Dates.iso(from), Dates.iso(to)).first()
        val rows = details.flatMap { it.toExportRows() }
        val period = periodLabel(from, to)
        val mealList = if (includeNutrition) {
            meals.observeRange(athlete.id, Dates.iso(from), Dates.iso(to)).first()
        } else {
            emptyList()
        }
        val measurementList = if (includeMeasurements) {
            measurements.observeAll(athlete.id).first()
                .filter { it.date >= Dates.iso(from) && it.date <= Dates.iso(to) }
                .sortedBy { it.date }
        } else {
            emptyList()
        }

        // Один набор таблиц уходит и в CSV, и в Word: оба файла показывают одно и то же.
        val workoutTable = Export.workoutTable(rows)
        val nutritionTable = if (includeNutrition) ReportTables.nutrition(mealList) else null
        val measurementTable = if (includeMeasurements) ReportTables.measurements(measurementList) else null
        val tables = listOfNotNull(workoutTable, nutritionTable, measurementTable)

        val text = buildString {
            appendLine("Дневник тренировок — ${athlete.name}")
            appendLine(period)
            appendLine()
            if (rows.isEmpty()) {
                appendLine("Тренировки: нет записей")
            } else {
                append(Export.rowsToText(rows))
            }
            if (nutritionTable != null) {
                appendLine()
                append(ReportTables.sectionText(nutritionTable))
                val lines = nutritionLines(mealList)
                if (lines.isNotEmpty()) {
                    appendLine("Итого за день:")
                    lines.forEach { appendLine(it) }
                }
            }
            if (measurementTable != null) {
                appendLine()
                append(ReportTables.sectionText(measurementTable))
            }
        }

        return ExportPayload(
            title = "Дневник — ${athlete.name}, $period",
            text = text.trimEnd() + "\n",
            csv = Export.tablesToCsv(tables),
            docx = WordDoc.build(
                title = "Дневник тренировок — ${athlete.name}",
                subtitle = period,
                tables = tables,
            ),
            counts = ExportCounts(
                workouts = details.size,
                meals = mealList.size,
                measurements = measurementList.size,
            ),
        )
    }

    private fun nutritionLines(mealList: List<Meal>): List<String> =
        mealList.groupBy { it.date }
            .toSortedMap()
            .mapNotNull { (date, dayMeals) ->
                val totals = Nutrition.totals(
                    dayMeals.map {
                        Nutrition.Entry(
                            kcal = it.kcal,
                            proteinG = it.proteinG,
                            fatG = it.fatG,
                            carbsG = it.carbsG,
                        )
                    },
                )
                if (totals.isEmpty) return@mapNotNull null
                val day = Dates.parseOrNull(date)?.let { Dates.short(it) } ?: date
                val kcal = Numbers.format(totals.kcal, 0)
                val protein = Numbers.format(totals.proteinG, 0)
                val fat = Numbers.format(totals.fatG, 0)
                val carbs = Numbers.format(totals.carbsG, 0)
                "$day — $kcal ккал (Б $protein / Ж $fat / У $carbs)"
            }

    private fun periodLabel(from: LocalDate, to: LocalDate): String = when {
        from == to -> Dates.full(from)
        from.year == to.year && from.month == to.month ->
            "${from.dayOfMonth}–${to.dayOfMonth} " + Dates.full(from).substringAfter(' ')

        else -> "${Dates.full(from)} — ${Dates.full(to)}"
    }

    private fun WorkoutWithDetails.toExportRows(): List<ExportRow> {
        val date = Dates.parseOrNull(workout.date) ?: return emptyList()
        val status = WorkoutStatuses.label(workout.status)
        val title = workout.title
        val exercises = sortedExercises
        if (exercises.isEmpty()) {
            return listOf(
                ExportRow(
                    date = date,
                    time = workout.startTime,
                    status = status,
                    workout = title,
                    durationMin = workout.durationMin,
                    note = workout.note,
                ),
            )
        }
        val rows = ArrayList<ExportRow>()
        for (item in exercises) {
            val name = item.exercise.name
            val kind = ExerciseKinds.label(item.exercise.kind)
            val sets = item.sortedSets.filter { it.hasAnyValue }
            if (sets.isEmpty()) {
                rows += ExportRow(
                    date = date,
                    time = workout.startTime,
                    status = status,
                    workout = title,
                    durationMin = workout.durationMin,
                    exercise = name,
                    kind = kind,
                    note = item.exercise.note,
                )
            } else {
                sets.forEachIndexed { index, set ->
                    rows += ExportRow(
                        date = date,
                        time = workout.startTime,
                        status = status,
                        workout = title,
                        durationMin = workout.durationMin,
                        exercise = name,
                        kind = kind,
                        setIndex = index + 1,
                        reps = set.reps,
                        weightKg = set.weightKg,
                        distanceM = set.distanceM,
                        timeMin = set.timeMin,
                        restMin = set.restMin,
                        note = item.exercise.note,
                    )
                }
            }
        }
        return rows
    }

    private fun ExerciseWithSets.toInput(): ExerciseInput = ExerciseInput(
        name = exercise.name,
        kind = exercise.kind,
        restMin = exercise.restMin,
        note = exercise.note,
        sets = sortedSets.map {
            SetInput(
                reps = it.reps,
                weightKg = it.weightKg,
                distanceM = it.distanceM,
                timeMin = it.timeMin,
                restMin = it.restMin,
            )
        },
    )
}
