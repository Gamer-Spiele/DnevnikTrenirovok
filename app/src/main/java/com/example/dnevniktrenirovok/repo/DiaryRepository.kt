package com.example.dnevniktrenirovok.repo

import android.content.Context
import androidx.room.withTransaction
import com.example.dnevniktrenirovok.data.Athlete
import com.example.dnevniktrenirovok.data.DiaryDatabase
import com.example.dnevniktrenirovok.data.Exercise
import com.example.dnevniktrenirovok.data.ExerciseKinds
import com.example.dnevniktrenirovok.data.ExerciseMedia
import com.example.dnevniktrenirovok.data.ExerciseSet
import com.example.dnevniktrenirovok.data.ExerciseWithSets
import com.example.dnevniktrenirovok.data.Meal
import com.example.dnevniktrenirovok.data.Measurement
import com.example.dnevniktrenirovok.data.ReportNote
import com.example.dnevniktrenirovok.data.SetKinds
import com.example.dnevniktrenirovok.data.Workout
import com.example.dnevniktrenirovok.data.WorkoutDrawing
import com.example.dnevniktrenirovok.data.WorkoutStatuses
import com.example.dnevniktrenirovok.data.WorkoutWithDetails
import com.example.dnevniktrenirovok.util.Dates
import com.example.dnevniktrenirovok.util.DrawingCodec
import com.example.dnevniktrenirovok.util.Export
import com.example.dnevniktrenirovok.util.ExportRow
import com.example.dnevniktrenirovok.util.ExportTable
import com.example.dnevniktrenirovok.util.MediaFiles
import com.example.dnevniktrenirovok.util.ReportTables
import com.example.dnevniktrenirovok.util.Sketch
import com.example.dnevniktrenirovok.util.SketchRaster
import com.example.dnevniktrenirovok.util.WordDoc
import com.example.dnevniktrenirovok.util.Xlsx
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Единственная точка доступа к базе: экраны не знают про Room.
 * Всё, что не заполнено пользователем, сохраняется как null.
 *
 * Медиафайлы лежат на диске, поэтому после каждой записи, меняющей состав упражнений,
 * вызывается сборка мусора: файлы без строки в базе удаляются.
 */
class DiaryRepository(
    private val db: DiaryDatabase,
    private val context: Context,
) {

    private val athletes = db.athleteDao()
    private val workouts = db.workoutDao()
    private val meals = db.mealDao()
    private val measurements = db.measurementDao()
    private val reportNotes = db.reportNoteDao()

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

    suspend fun createAthlete(name: String, note: String? = null): Long =
        athletes.insert(
            Athlete(
                name = name.trim(),
                note = note?.trim()?.takeIf { it.isNotEmpty() },
            ),
        )

    suspend fun renameAthlete(id: Long, name: String, note: String?) {
        athletes.rename(
            id = id,
            name = name.trim(),
            note = note?.trim()?.takeIf { it.isNotEmpty() },
        )
    }

    suspend fun deleteAthlete(id: Long) {
        athletes.deleteSecondary(id)
        collectMediaGarbage()
    }

    // --- Тренировки ---

    fun observeWorkouts(athleteId: Long, from: LocalDate, to: LocalDate): Flow<List<WorkoutWithDetails>> =
        workouts.observeRange(athleteId, Dates.iso(from), Dates.iso(to))

    fun observeDayWorkouts(athleteId: Long, date: LocalDate): Flow<List<WorkoutWithDetails>> =
        workouts.observeDay(athleteId, Dates.iso(date))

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
                drawing = DrawingCodec.decode(details.drawing?.strokes),
            )
        }

    /**
     * Содержимое последней тренировки до указанной даты — для кнопки «Из прошлой».
     * Фото, рисунок и отметки выполнения не копируются: они относятся к прошедшему дню.
     */
    suspend fun lastWorkoutContent(athleteId: Long, date: LocalDate): WorkoutInput? {
        val last = workouts.findLastBefore(athleteId, Dates.iso(date)) ?: return null
        val source = workoutInput(last.id) ?: return null
        return source.copy(
            id = 0L,
            date = Dates.iso(date),
            status = WorkoutStatuses.PLANNED,
            drawing = Sketch(),
            exercises = source.exercises.map { it.copy(id = 0L, media = emptyList()) },
        ).withProgressCleared()
    }

    suspend fun saveWorkout(input: WorkoutInput): Long {
        val id = db.withTransaction { writeWorkout(input) }
        collectMediaGarbage()
        return id
    }

    private suspend fun writeWorkout(input: WorkoutInput): Long {
        // Дата создания не должна съезжать при каждом сохранении правок.
        val createdAt = if (input.id == 0L) null else workouts.createdAt(input.id)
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
            createdAt = createdAt ?: System.currentTimeMillis(),
        )
        val workoutId = if (input.id == 0L) {
            workouts.insert(entity)
        } else {
            workouts.update(entity)
            input.id
        }

        // Упражнения правятся по id, а не перезаписываются целиком: иначе медиа,
        // привязанное к упражнению, терялось бы при каждом сохранении.
        val existing = workouts.findExercises(workoutId).associateBy { it.id }
        val kept = HashSet<Long>()
        var position = 0
        for (exercise in input.exercises) {
            if (!exercise.hasData) continue
            val base = Exercise(
                workoutId = workoutId,
                name = exercise.name?.trim()?.takeIf { it.isNotEmpty() },
                kind = exercise.kind,
                restMin = exercise.restMin,
                note = exercise.note?.trim()?.takeIf { it.isNotEmpty() },
                position = position++,
                done = exercise.done,
            )
            val exerciseId = if (exercise.id != 0L && existing.containsKey(exercise.id)) {
                workouts.updateExercise(base.copy(id = exercise.id))
                exercise.id
            } else {
                workouts.insertExercises(listOf(base)).first()
            }
            kept += exerciseId

            val filledSets = exercise.sets.filter { it.hasData }
            workouts.deleteSetsOf(exerciseId)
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
                            kind = set.kind?.takeIf { it.isNotBlank() },
                            done = set.done,
                            repeatCount = set.repeatCount.coerceIn(1, SetKinds.MAX_REPEATS),
                        )
                    },
                )
            }

            // Медиа: строки переписываются, файлы остаются те же — их имена в черновике.
            workouts.deleteMediaOf(exerciseId)
            if (exercise.media.isNotEmpty()) {
                workouts.insertMedia(
                    exercise.media.mapIndexed { index, media ->
                        ExerciseMedia(
                            exerciseId = exerciseId,
                            kind = media.kind,
                            fileName = media.fileName,
                            mime = media.mime,
                            widthPx = media.widthPx,
                            heightPx = media.heightPx,
                            durationMs = media.durationMs,
                            position = index,
                        )
                    },
                )
            }
        }
        existing.keys.filter { it !in kept }.forEach { workouts.deleteExercise(it) }

        if (input.drawing.isEmpty) {
            workouts.deleteDrawing(workoutId)
        } else {
            workouts.upsertDrawing(
                WorkoutDrawing(workoutId = workoutId, strokes = DrawingCodec.encode(input.drawing)),
            )
        }
        return workoutId
    }

    suspend fun deleteWorkout(id: Long) {
        workouts.delete(id)
        collectMediaGarbage()
    }

    suspend fun setWorkoutStatus(id: Long, status: String?) = workouts.setStatus(id, status)

    /**
     * Отметка выполнения прямо из дневника: подход и упражнение обновляются одной строкой,
     * поэтому галочка ставится и снимается без открытия редактора и без черновика.
     */
    suspend fun setSetDone(id: Long, done: Boolean) = workouts.setSetDone(id, done)

    /**
     * Галочка упражнения — мастер-переключатель: вместе с отметкой упражнения
     * отмечаются или снимаются все его подходы. Транзакция нужна, чтобы в базе
     * не появлялось промежуточное состояние «упражнение сделано, подходы нет».
     */
    suspend fun setExerciseDone(id: Long, done: Boolean) = db.withTransaction {
        workouts.setExerciseDone(id, done)
        workouts.setSetsDoneOf(id, done)
    }

    // --- Медиа ---

    fun mediaFile(fileName: String): File = MediaFiles.file(context, fileName)

    /** Удаляет файлы, на которые не ссылается ни одно упражнение. */
    suspend fun collectMediaGarbage(): Int = withContext(Dispatchers.IO) {
        val referenced = workouts.allMediaFileNames().toSet()
        MediaFiles.garbageCollect(context, referenced)
    }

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

    suspend fun saveMeasurement(measurement: Measurement): Long? {
        if (!measurement.hasAnyValue && measurement.note.isNullOrBlank()) return null
        // Дата могла измениться: пара «профиль + дата» уникальна, поэтому запись
        // на целевой день заменяется, а редактируемая сохраняет свой id и уезжает на новый день.
        val target = measurements.findByDate(measurement.athleteId, measurement.date)
        if (measurement.id != 0L && target != null && target.id != measurement.id) {
            measurements.delete(target.id)
        }
        return measurements.upsert(measurement.copy(id = target?.id ?: measurement.id))
    }

    suspend fun deleteMeasurement(id: Long) = measurements.delete(id)

    // --- Комментарий к отчёту ---

    /** Текст комментария за период; null, если его ещё не писали. */
    fun observeReportNote(athleteId: Long, from: LocalDate, to: LocalDate): Flow<String?> =
        reportNotes.observeText(athleteId, Dates.iso(from), Dates.iso(to))

    /**
     * Пустой текст удаляет запись: комментарий «из пробелов» считался бы заполненным
     * и попадал в отчёт пустым блоком.
     */
    suspend fun saveReportNote(athleteId: Long, from: LocalDate, to: LocalDate, text: String) {
        val fromDate = Dates.iso(from)
        val toDate = Dates.iso(to)
        if (text.isBlank()) {
            reportNotes.delete(athleteId, fromDate, toDate)
        } else {
            reportNotes.upsert(
                ReportNote(
                    athleteId = athleteId,
                    fromDate = fromDate,
                    toDate = toDate,
                    text = text.trimEnd(),
                ),
            )
        }
    }

    // --- Выгрузка ---

    /**
     * Предпросмотр отчёта: таблицы и счётчики. Рисунки не растеризуются —
     * предпросмотр должен появляться сразу, даже если за месяц десяток схем.
     */
    suspend fun buildPreview(
        athlete: Athlete,
        from: LocalDate,
        to: LocalDate,
        includeNutrition: Boolean,
        includeMeasurements: Boolean,
    ): ExportPayload = withContext(Dispatchers.Default) {
        val report = collectReport(athlete, from, to, includeNutrition, includeMeasurements)
        ExportPayload(title = report.title, counts = report.counts, tables = report.tables)
    }

    /**
     * Файлы отчёта: собираются по нажатию кнопки, поэтому растеризация рисунков
     * и упаковка `.xlsx`/`.docx` не тормозят экран при смене периода.
     */
    suspend fun buildFiles(
        athlete: Athlete,
        from: LocalDate,
        to: LocalDate,
        includeNutrition: Boolean,
        includeMeasurements: Boolean,
        note: String,
    ): ExportFiles = withContext(Dispatchers.Default) {
        val report = collectReport(athlete, from, to, includeNutrition, includeMeasurements)
        // Рисунки периода: у каждой тренировки свой рисунок, в отчёт попадают все.
        val images = report.details.mapNotNull { item ->
            val sketch = DrawingCodec.decode(item.drawing?.strokes)
            if (sketch.isEmpty) return@mapNotNull null
            val rendered = SketchRaster.render(sketch) ?: return@mapNotNull null
            val date = Dates.parseOrNull(item.workout.date) ?: from
            rendered.copy(caption = "${Dates.full(date)} — ${item.displayTitleForReport()}")
        }
        ExportFiles(
            csv = Export.tablesToCsv(report.tables),
            xlsx = Xlsx.build(report.tables, note),
            docx = WordDoc.build(
                title = "Дневник тренировок — ${athlete.name}",
                subtitle = report.period,
                tables = report.tables,
                images = images,
                note = note,
            ),
        )
    }

    /** Всё, что нужно и предпросмотру, и файлам: читается из базы один раз. */
    private class Report(
        val title: String,
        val period: String,
        val tables: List<ExportTable>,
        val details: List<WorkoutWithDetails>,
        val counts: ExportCounts,
    )

    private suspend fun collectReport(
        athlete: Athlete,
        from: LocalDate,
        to: LocalDate,
        includeNutrition: Boolean,
        includeMeasurements: Boolean,
    ): Report {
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

        // Таблицы собираются в одном месте: предпросмотр и файлы показывают одно и то же.
        val workoutTable = Export.workoutTable(rows)
        val nutritionTable = if (includeNutrition) ReportTables.nutrition(mealList) else null
        val totalsTable = if (includeNutrition && mealList.isNotEmpty()) {
            ReportTables.nutritionTotals(mealList)
        } else {
            null
        }
        val measurementTable = if (includeMeasurements) ReportTables.measurements(measurementList) else null
        val tables = listOfNotNull(workoutTable, nutritionTable, totalsTable, measurementTable)

        // Сколько тренировок с рисунком: считать байты для этого не нужно.
        val drawings = details.count { !it.drawing?.strokes.isNullOrBlank() }

        return Report(
            title = "Дневник — ${athlete.name}, $period",
            period = period,
            tables = tables,
            details = details,
            counts = ExportCounts(
                workouts = details.size,
                meals = mealList.size,
                measurements = measurementList.size,
                drawing = drawings > 0,
            ),
        )
    }

    private fun WorkoutWithDetails.displayTitleForReport(): String =
        workout.title?.takeIf { it.isNotBlank() } ?: "Тренировка"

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
            // Разминочные идут первыми, рабочие за ними: так таблица читается сверху вниз.
            val sets = item.orderedFilledSets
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
                    // У строки без подходов колонка «Выполнено» — это отметка упражнения.
                    setDone = item.exercise.done,
                )
            } else {
                // Номер подхода накапливается: кол-во из трёх занимает три номера одной строкой.
                var position = 1
                sets.forEach { set ->
                    rows += ExportRow(
                        date = date,
                        time = workout.startTime,
                        status = status,
                        workout = title,
                        durationMin = workout.durationMin,
                        exercise = name,
                        kind = kind,
                        setIndex = position,
                        setKind = set.kind,
                        setDone = set.done,
                        repeatCount = set.repeats,
                        reps = set.reps,
                        weightKg = set.weightKg,
                        distanceM = set.distanceM,
                        timeMin = set.timeMin,
                        restMin = set.restMin,
                        note = item.exercise.note,
                    )
                    position += set.repeats
                }
            }
        }
        return rows
    }

    private fun ExerciseWithSets.toInput(): ExerciseInput = ExerciseInput(
        id = exercise.id,
        name = exercise.name,
        kind = exercise.kind,
        restMin = exercise.restMin,
        note = exercise.note,
        done = exercise.done,
        sets = sortedSets.map {
            SetInput(
                reps = it.reps,
                weightKg = it.weightKg,
                distanceM = it.distanceM,
                timeMin = it.timeMin,
                restMin = it.restMin,
                kind = it.kind,
                done = it.done,
                repeatCount = it.repeats,
            )
        },
        media = sortedMedia.map {
            MediaInput(
                kind = it.kind,
                fileName = it.fileName,
                mime = it.mime,
                widthPx = it.widthPx,
                heightPx = it.heightPx,
                durationMs = it.durationMs,
            )
        },
    )
}
