package com.example.dnevniktrenirovok.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.dnevniktrenirovok.Screen
import com.example.dnevniktrenirovok.data.Athlete
import com.example.dnevniktrenirovok.data.DiaryDatabase
import com.example.dnevniktrenirovok.data.Meal
import com.example.dnevniktrenirovok.data.Measurement
import com.example.dnevniktrenirovok.data.WorkoutWithDetails
import com.example.dnevniktrenirovok.repo.DiaryRepository
import com.example.dnevniktrenirovok.repo.ExportPayload
import com.example.dnevniktrenirovok.util.Dates
import com.example.dnevniktrenirovok.util.Numbers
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

    private val repo = DiaryRepository(DiaryDatabase.get(application))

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
    }

    fun selectAthlete(id: Long) {
        if (id == _activeAthleteId.value) return
        _activeAthleteId.value = id
        _stack.value = listOf(Screen.Calendar)
    }

    fun createAthlete(name: String) {
        if (name.isBlank()) {
            showMessage("Введите имя профиля")
            return
        }
        viewModelScope.launch { repo.createAthlete(name) }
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

    // --- Редактор тренировки ---

    private val _draft = MutableStateFlow<WorkoutDraft?>(null)
    val draft: StateFlow<WorkoutDraft?> = _draft.asStateFlow()

    fun openWorkoutEditor(workoutId: Long, date: LocalDate) {
        _selectedDate.value = date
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

    fun addSet(exerciseIndex: Int) = updateExercise(exerciseIndex) { it.copy(sets = it.sets + SetDraft()) }

    fun duplicateSet(exerciseIndex: Int, setIndex: Int) = updateExercise(exerciseIndex) { exercise ->
        val set = exercise.sets.getOrNull(setIndex)
        if (set == null) {
            exercise
        } else {
            exercise.copy(sets = exercise.sets.toMutableList().apply { add(setIndex + 1, set) })
        }
    }

    fun removeSet(exerciseIndex: Int, setIndex: Int) = updateExercise(exerciseIndex) { exercise ->
        exercise.copy(
            sets = exercise.sets.filterIndexed { i, _ -> i != setIndex }.ifEmpty { listOf(SetDraft()) },
        )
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
        val draft = _draft.value ?: return
        if (draft.startTimeError) {
            showMessage("Время начала нужно ввести как ЧЧ:ММ, например 18:30")
            return
        }
        viewModelScope.launch {
            repo.saveWorkout(draft.toInput())
            _draft.value = null
            val date = Dates.parseOrNull(draft.date) ?: _selectedDate.value
            _selectedDate.value = date
            _monthAnchor.value = YearMonth.from(date)
            _stack.value = listOf(Screen.Calendar, Screen.Day(Dates.iso(date)))
        }
    }

    fun deleteCurrentWorkout() {
        val draft = _draft.value ?: return
        viewModelScope.launch {
            if (!draft.isNew) repo.deleteWorkout(draft.id)
            _draft.value = null
            back()
        }
    }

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

    fun measurementFor(date: LocalDate): Flow<Measurement?> =
        _activeAthleteId.flatMapLatest { id ->
            if (id == 0L) flowOf(null) else repo.observeMeasurement(id, date)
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

    suspend fun buildExport(
        from: LocalDate,
        to: LocalDate,
        includeNutrition: Boolean,
        includeMeasurements: Boolean,
    ): ExportPayload? {
        val athlete = activeAthlete.value ?: return null
        return repo.buildExport(athlete, from, to, includeNutrition, includeMeasurements)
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
