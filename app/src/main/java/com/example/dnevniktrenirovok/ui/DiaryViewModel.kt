package com.example.dnevniktrenirovok.ui

import android.app.Application
import android.net.Uri
import androidx.compose.ui.geometry.Size
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.dnevniktrenirovok.Screen
import com.example.dnevniktrenirovok.data.Athlete
import com.example.dnevniktrenirovok.data.DiaryDatabase
import com.example.dnevniktrenirovok.data.Meal
import com.example.dnevniktrenirovok.data.Measurement
import com.example.dnevniktrenirovok.data.SetKinds
import com.example.dnevniktrenirovok.data.WorkoutWithDetails
import com.example.dnevniktrenirovok.repo.DiaryRepository
import com.example.dnevniktrenirovok.repo.ExportFiles
import com.example.dnevniktrenirovok.repo.ExportPayload
import com.example.dnevniktrenirovok.util.Dates
import com.example.dnevniktrenirovok.util.MediaFiles
import com.example.dnevniktrenirovok.util.MediaImportResult
import com.example.dnevniktrenirovok.util.Numbers
import com.example.dnevniktrenirovok.util.Sketch
import com.example.dnevniktrenirovok.util.Stroke
import java.io.File
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class DiaryViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = DiaryRepository(DiaryDatabase.get(application), application)

    // --- Навигация ---

    private val _stack = MutableStateFlow<List<Screen>>(listOf(Screen.Calendar))
    val stack: StateFlow<List<Screen>> = _stack.asStateFlow()

    fun open(screen: Screen) = _stack.update { it + screen }

    /** Возврат назад; false означает, что дальше выходить из приложения. */
    fun back(): Boolean {
        val current = _stack.value
        if (current.size <= 1) return false
        _stack.value = current.dropLast(1)
        return true
    }

    fun openDay(date: LocalDate) {
        _selectedDate.value = date
        _monthAnchor.value = YearMonth.from(date)
        open(Screen.Day(Dates.iso(date)))
    }

    // --- Профили ---

    private val _activeAthleteId = MutableStateFlow(0L)
    val activeAthleteId: StateFlow<Long> = _activeAthleteId.asStateFlow()

    val athletes: StateFlow<List<Athlete>> = repo.observeAthletes()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val activeAthlete: StateFlow<Athlete?> = combine(athletes, _activeAthleteId) { list, id ->
        list.firstOrNull { it.id == id } ?: list.firstOrNull { it.isSelf } ?: list.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    init {
        // Профиль «Я» создаётся один раз при первом запуске.
        viewModelScope.launch {
            val self = repo.ensureSelfAthlete()
            if (_activeAthleteId.value == 0L) _activeAthleteId.value = self.id
        }
        // Если выбранный профиль удалён, переключаемся на первый доступный.
        viewModelScope.launch {
            athletes.collect { list ->
                if (list.isNotEmpty() && list.none { it.id == _activeAthleteId.value }) {
                    _activeAthleteId.value = list.first().id
                }
            }
        }
        // Файлы, оставшиеся от прерванного редактирования, убираются при запуске.
        viewModelScope.launch { repo.collectMediaGarbage() }
    }

    fun selectAthlete(id: Long) {
        if (id == _activeAthleteId.value) return
        _activeAthleteId.value = id
        _stack.value = listOf(Screen.Calendar)
    }

    fun createAthlete(name: String, note: String? = null) {
        if (name.isBlank()) {
            showMessage("Введите имя профиля")
            return
        }
        viewModelScope.launch { repo.createAthlete(name, note) }
    }

    fun renameAthlete(id: Long, name: String, note: String?) {
        if (name.isBlank()) {
            showMessage("Введите имя профиля")
            return
        }
        viewModelScope.launch { repo.renameAthlete(id, name, note) }
    }

    fun deleteAthlete(id: Long) {
        viewModelScope.launch { repo.deleteAthlete(id) }
    }

    // --- Календарь ---

    private val _monthAnchor = MutableStateFlow(YearMonth.now())
    val monthAnchor: StateFlow<YearMonth> = _monthAnchor.asStateFlow()

    private val _selectedDate = MutableStateFlow(LocalDate.now())
    val selectedDate: StateFlow<LocalDate> = _selectedDate.asStateFlow()

    val monthWorkouts: StateFlow<List<WorkoutWithDetails>> =
        combine(_activeAthleteId, _monthAnchor) { id, month -> id to month }
            .flatMapLatest { (id, month) ->
                if (id == 0L) {
                    flowOf(emptyList())
                } else {
                    repo.observeWorkouts(id, month.atDay(1), month.atEndOfMonth())
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun shiftMonth(months: Long) = _monthAnchor.update { it.plusMonths(months) }

    fun goToToday() = openDay(LocalDate.now())

    fun dayWorkouts(date: LocalDate): Flow<List<WorkoutWithDetails>> =
        _activeAthleteId.flatMapLatest { id ->
            if (id == 0L) flowOf(emptyList()) else repo.observeDayWorkouts(id, date)
        }

    fun dayMeals(date: LocalDate): Flow<List<Meal>> =
        _activeAthleteId.flatMapLatest { id ->
            if (id == 0L) flowOf(emptyList()) else repo.observeDayMeals(id, date)
        }

    fun setWorkoutStatus(id: Long, status: String?) {
        viewModelScope.launch { repo.setWorkoutStatus(id, status) }
    }

    fun deleteWorkout(id: Long) {
        viewModelScope.launch { repo.deleteWorkout(id) }
    }

    /** Отметка выполнения прямо из дневника: черновик редактора при этом не трогается. */
    fun setSetDone(id: Long, done: Boolean) {
        viewModelScope.launch { repo.setSetDone(id, done) }
    }

    /** Галочка упражнения на экране дня отмечает или снимает все его подходы. */
    fun setExerciseDone(id: Long, done: Boolean) {
        viewModelScope.launch { repo.setExerciseDone(id, done) }
    }

    // --- Редактор тренировки ---

    private val _draft = MutableStateFlow<WorkoutDraft?>(null)
    val draft: StateFlow<WorkoutDraft?> = _draft.asStateFlow()

    /** Идёт запись тренировки в базу: повторное нажатие «Сохранить» игнорируется. */
    private var saving = false

    fun openWorkoutEditor(workoutId: Long, date: LocalDate) {
        _selectedDate.value = date
        _drawing.value = null
        if (workoutId == 0L) {
            _draft.value = blankWorkoutDraft(_activeAthleteId.value, Dates.iso(date))
        } else {
            _draft.value = null
            viewModelScope.launch {
                _draft.value = repo.workoutInput(workoutId)?.toDraft()
                    ?: blankWorkoutDraft(_activeAthleteId.value, Dates.iso(date))
            }
        }
        open(Screen.Editor(workoutId, Dates.iso(date)))
    }

    fun updateDraft(transform: (WorkoutDraft) -> WorkoutDraft) {
        _draft.update { current -> current?.let(transform) }
    }

    fun setDraftDate(date: LocalDate) = updateDraft { it.copy(date = Dates.iso(date)) }

    fun setDraftStartTime(text: String) = updateDraft { it.copy(startTime = Numbers.filterTime(text)) }

    fun setDraftDuration(text: String) = updateDraft { it.copy(duration = Numbers.filterDecimal(text)) }

    fun setDraftRest(text: String) = updateDraft { it.copy(rest = Numbers.filterDecimal(text)) }

    fun addExercise() = updateDraft { it.copy(exercises = it.exercises + ExerciseDraft()) }

    fun removeExercise(index: Int) = updateDraft { draft ->
        draft.copy(exercises = draft.exercises.filterIndexed { i, _ -> i != index })
    }

    fun updateExercise(index: Int, transform: (ExerciseDraft) -> ExerciseDraft) = updateDraft { draft ->
        draft.copy(exercises = draft.exercises.mapIndexed { i, exercise -> if (i == index) transform(exercise) else exercise })
    }

    /** Галочка упражнения отмечает или снимает все его заполненные подходы. */
    fun setDraftExerciseDone(index: Int, done: Boolean) =
        updateExercise(index) { it.withDone(done) }

    fun addSet(exerciseIndex: Int, warmup: Boolean = false) = updateExercise(exerciseIndex) {
        it.copy(
            sets = it.sets + SetDraft(kind = if (warmup) SetKinds.WARMUP else null),
        )
    }

    fun removeSet(exerciseIndex: Int, setIndex: Int) = updateExercise(exerciseIndex) { exercise ->
        exercise.copy(sets = exercise.sets.filterIndexed { i, _ -> i != setIndex })
    }

    fun updateSet(exerciseIndex: Int, setIndex: Int, transform: (SetDraft) -> SetDraft) =
        updateExercise(exerciseIndex) { exercise ->
            exercise.copy(
                sets = exercise.sets.mapIndexed { i, set -> if (i == setIndex) transform(set) else set },
            )
        }

    /** Копирует состав прошлой тренировки в текущий черновик. */
    fun fillDraftFromLastWorkout() {
        val current = _draft.value ?: return
        viewModelScope.launch {
            val date = Dates.parseOrNull(current.date) ?: _selectedDate.value
            val last = repo.lastWorkoutContent(current.athleteId, date)
            if (last == null) {
                showMessage("Предыдущих тренировок нет")
                return@launch
            }
            val draft = last.toDraft().copy(
                id = current.id,
                athleteId = current.athleteId,
                date = current.date,
            )
            _draft.value = draft
        }
    }

    /**
     * Сохраняет черновик. Проверяется только время начала: остальные поля
     * могут быть пустыми, тренировка без деталей работает как отметка дня.
     */
    fun saveDraft() {
        // Пока запись не легла в базу, повторное нажатие игнорируется: иначе
        // два быстрых тапа по «Сохранить» создавали бы две тренировки.
        if (saving) return
        val draft = _draft.value ?: return
        if (draft.startTimeError) {
            showMessage("Время начала нужно ввести как ЧЧ:ММ, например 18:30")
            return
        }
        saving = true
        viewModelScope.launch {
            try {
                repo.saveWorkout(draft.toInput())
                _draft.value = null
                _drawing.value = null
                val date = Dates.parseOrNull(draft.date) ?: _selectedDate.value
                _selectedDate.value = date
                _monthAnchor.value = YearMonth.from(date)
                _stack.value = listOf(Screen.Calendar, Screen.Day(Dates.iso(date)))
            } finally {
                saving = false
            }
        }
    }

    fun deleteCurrentWorkout() {
        val draft = _draft.value ?: return
        viewModelScope.launch {
            if (!draft.isNew) repo.deleteWorkout(draft.id)
            _draft.value = null
            _drawing.value = null
            back()
        }
    }

    // --- Рисунок от руки ---

    private val _drawing = MutableStateFlow<DrawingEditorState?>(null)
    val drawing: StateFlow<DrawingEditorState?> = _drawing.asStateFlow()

    /**
     * Рисование открывается отдельным экраном и ни к чему не обязывает:
     * выход без штрихов оставляет тренировку без рисунка и без сообщений.
     */
    fun openDrawing() {
        val draft = _draft.value ?: return
        _drawing.value = DrawingEditorState(strokes = draft.drawing.strokes)
        open(Screen.Drawing)
    }

    fun addStroke(stroke: Stroke) = _drawing.update { it?.withStroke(stroke) }

    fun undoStroke() = _drawing.update { it?.undone() }

    fun redoStroke() = _drawing.update { it?.redone() }

    fun clearDrawing() = _drawing.update { it?.cleared() }

    /** Ластик удаляет только ту часть штриха, по которой провели пальцем. */
    fun eraseStrokes(strokes: List<Stroke>) = _drawing.update { it?.erased(strokes) }

    fun setPenColor(color: Int) = _drawing.update { it?.copy(color = color, tool = DrawingTool.PEN) }

    fun setPenWidth(width: Float) = _drawing.update { it?.copy(width = width, tool = DrawingTool.PEN) }

    fun setTool(tool: DrawingTool) = _drawing.update { it?.copy(tool = tool) }

    fun setDrawView(zoom: Float, panX: Float, panY: Float) =
        _drawing.update { it?.withView(zoom, panX, panY) }

    fun zoomDrawingAround(factor: Float, viewport: Size) =
        _drawing.update { it?.zoomedAround(factor, viewport.width / 2f, viewport.height / 2f) }

    /** Сохраняет штрихи в черновик тренировки. Пустой рисунок просто ничего не прикрепляет. */
    fun applyDrawing() {
        val state = _drawing.value
        val draft = _draft.value
        if (state != null && draft != null) {
            _draft.value = draft.copy(drawing = Sketch(state.strokes))
        }
        _drawing.value = null
        back()
    }

    /** Выход без сохранения: черновик остаётся с прежним рисунком. */
    fun discardDrawing() {
        _drawing.value = null
        back()
    }

    fun removeDrawing() {
        _draft.update { it?.copy(drawing = Sketch()) }
    }

    // --- Медиа упражнений ---

    fun mediaFile(fileName: String): File = repo.mediaFile(fileName)

    /** Копирует выбранный файл в хранилище приложения и вешает на упражнение. */
    fun addMedia(exerciseIndex: Int, uri: Uri, mimeHint: String? = null) {
        viewModelScope.launch {
            when (val result = MediaFiles.import(getApplication(), uri, mimeHint)) {
                is MediaImportResult.Ok -> {
                    val imported = result.media
                    // Файл мог исчезнуть, если сборка мусора прошла между копированием и записью.
                    if (!MediaFiles.exists(getApplication(), imported.fileName)) {
                        showMessage("Не удалось добавить файл, попробуйте снова")
                        return@launch
                    }
                    updateExercise(exerciseIndex) { exercise ->
                        exercise.copy(
                            media = exercise.media + MediaDraft(
                                kind = imported.kind,
                                fileName = imported.fileName,
                                mime = imported.mime,
                                widthPx = imported.widthPx,
                                heightPx = imported.heightPx,
                                durationMs = imported.durationMs,
                            ),
                        )
                    }
                }

                is MediaImportResult.TooBig -> showMessage(
                    "Файл больше ${MediaFiles.formatSize(MediaFiles.MAX_VIDEO_BYTES)}: выберите другой",
                )

                MediaImportResult.Failed -> showMessage("Не удалось добавить файл")
            }
        }
    }

    fun removeMedia(exerciseIndex: Int, mediaIndex: Int) {
        updateExercise(exerciseIndex) { exercise ->
            exercise.copy(media = exercise.media.filterIndexed { index, _ -> index != mediaIndex })
        }
    }

    fun openMedia(fileName: String, kind: String) = open(Screen.Media(fileName, kind))

    // --- Питание ---

    fun saveMeal(meal: Meal) {
        viewModelScope.launch { repo.saveMeal(meal) }
    }

    fun deleteMeal(id: Long) {
        viewModelScope.launch { repo.deleteMeal(id) }
    }

    // --- Антропометрия ---

    fun measurements(): Flow<List<Measurement>> =
        _activeAthleteId.flatMapLatest { id ->
            if (id == 0L) flowOf(emptyList()) else repo.observeMeasurements(id)
        }

    fun latestMeasurement(): Flow<Measurement?> =
        _activeAthleteId.flatMapLatest { id ->
            if (id == 0L) flowOf(null) else repo.observeLatestMeasurement(id)
        }

    fun saveMeasurement(measurement: Measurement) {
        viewModelScope.launch {
            val id = repo.saveMeasurement(measurement)
            if (id == null) {
                showMessage("Замер пустой: заполните хотя бы одно поле")
            } else {
                // Дата видна сразу: замер мог уйти на другой день, чем кажется.
                val day = Dates.parseOrNull(measurement.date)?.let { Dates.full(it) } ?: measurement.date
                showMessage("Замер сохранён на $day")
            }
        }
    }

    fun deleteMeasurement(id: Long) {
        viewModelScope.launch { repo.deleteMeasurement(id) }
    }

    // --- Выгрузка ---

    /** Предпросмотр: таблицы и счётчики, без файлов и растеризации. */
    suspend fun buildPreview(
        from: LocalDate,
        to: LocalDate,
        includeNutrition: Boolean,
        includeMeasurements: Boolean,
    ): ExportPayload? {
        val athlete = activeAthlete.value ?: return null
        return repo.buildPreview(athlete, from, to, includeNutrition, includeMeasurements)
    }

    /** Файлы отчёта собираются по нажатию кнопки: предпросмотр не ждёт упаковки. */
    suspend fun buildFiles(
        from: LocalDate,
        to: LocalDate,
        includeNutrition: Boolean,
        includeMeasurements: Boolean,
        note: String,
    ): ExportFiles? {
        val athlete = activeAthlete.value ?: return null
        return repo.buildFiles(athlete, from, to, includeNutrition, includeMeasurements, note)
    }

    /** Комментарий к отчёту за период; null — ещё не писали. */
    fun reportNote(from: LocalDate, to: LocalDate): Flow<String?> =
        _activeAthleteId.flatMapLatest { id ->
            if (id == 0L) flowOf(null) else repo.observeReportNote(id, from, to)
        }

    fun saveReportNote(from: LocalDate, to: LocalDate, text: String) {
        val athleteId = activeAthleteId.value
        if (athleteId == 0L) return
        viewModelScope.launch { repo.saveReportNote(athleteId, from, to, text) }
    }

    // --- Сообщения ---

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun showMessage(text: String) {
        _message.value = text
    }

    fun consumeMessage() {
        _message.value = null
    }
}
