package com.example.dnevniktrenirovok.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.dnevniktrenirovok.data.ExerciseKinds
import com.example.dnevniktrenirovok.data.WorkoutStatuses
import com.example.dnevniktrenirovok.ui.DiaryViewModel
import com.example.dnevniktrenirovok.ui.ExerciseDraft
import com.example.dnevniktrenirovok.ui.SetDraft
import com.example.dnevniktrenirovok.ui.WorkoutDraft
import com.example.dnevniktrenirovok.ui.components.ConfirmDialog
import com.example.dnevniktrenirovok.ui.components.DateButton
import com.example.dnevniktrenirovok.ui.components.DiaryDatePickerDialog
import com.example.dnevniktrenirovok.ui.components.EmptyHint
import com.example.dnevniktrenirovok.ui.components.FieldGroupTitle
import com.example.dnevniktrenirovok.ui.components.MediaThumbnail
import com.example.dnevniktrenirovok.ui.components.NumberField
import com.example.dnevniktrenirovok.ui.components.SectionCard
import com.example.dnevniktrenirovok.ui.components.SketchThumbnail
import com.example.dnevniktrenirovok.util.Dates
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkoutEditorScreen(vm: DiaryViewModel) {
    val draft by vm.draft.collectAsStateWithLifecycle()
    var datePickerOpen by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var pendingExercise by remember { mutableStateOf(-1) }
    val current = draft

    // Системный выбор фото или видео: без разрешений, файл копируется в приложение.
    val pickMedia = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        val index = pendingExercise
        pendingExercise = -1
        if (uri != null && index >= 0) vm.addMedia(index, uri)
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                title = {
                    Text(if (current?.isNew != false) "Новая тренировка" else "Тренировка")
                },
                navigationIcon = {
                    IconButton(onClick = vm::saveDraft) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Сохранить и выйти")
                    }
                },
                actions = {
                    IconButton(onClick = vm::saveDraft) {
                        Icon(Icons.Default.Check, contentDescription = "Сохранить")
                    }
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(Icons.Default.MoreVert, contentDescription = "Ещё")
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("Заполнить из прошлой тренировки") },
                            onClick = {
                                menuOpen = false
                                vm.fillDraftFromLastWorkout()
                            },
                        )
                        if (current?.isNew == false) {
                            DropdownMenuItem(
                                text = { Text("Удалить тренировку") },
                                onClick = {
                                    menuOpen = false
                                    confirmDelete = true
                                },
                            )
                        }
                    }
                },
            )
        },
    ) { padding ->
        if (current == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                HeaderCard(
                    draft = current,
                    vm = vm,
                    onPickDate = { datePickerOpen = true },
                )

                DrawingRow(
                    hasDrawing = !current.drawing.isEmpty,
                    drawing = current.drawing,
                    onOpen = vm::openDrawing,
                    onRemove = vm::removeDrawing,
                )

                FieldGroupTitle("Упражнения")
                if (current.exercises.isEmpty()) {
                    EmptyHint("Упражнений нет — тренировка сохранится как отметка дня в календаре.")
                }
                current.exercises.forEachIndexed { index, exercise ->
                    ExerciseEditor(
                        index = index,
                        exercise = exercise,
                        vm = vm,
                        onPickMedia = { exerciseIndex ->
                            pendingExercise = exerciseIndex
                            pickMedia.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo),
                            )
                        },
                    )
                }

                OutlinedButton(
                    onClick = vm::addExercise,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Добавить упражнение")
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    if (datePickerOpen && current != null) {
        DiaryDatePickerDialog(
            initialDate = Dates.parseOrNull(current.date) ?: LocalDate.now(),
            onDismiss = { datePickerOpen = false },
            onDateSelected = { date ->
                vm.setDraftDate(date)
                datePickerOpen = false
            },
        )
    }

    if (confirmDelete) {
        ConfirmDialog(
            title = "Удалить тренировку?",
            text = "Запись будет удалена вместе с упражнениями и подходами.",
            onConfirm = vm::deleteCurrentWorkout,
            onDismiss = { confirmDelete = false },
        )
    }
}

@Composable
private fun HeaderCard(
    draft: WorkoutDraft,
    vm: DiaryViewModel,
    onPickDate: () -> Unit,
) {
    SectionCard {
        DateButton(
            label = "Дата",
            date = Dates.parseOrNull(draft.date) ?: LocalDate.now(),
            onClick = onPickDate,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NumberField(
                value = draft.startTime,
                onValueChange = vm::setDraftStartTime,
                label = "Начало",
                time = true,
                isError = draft.startTimeError,
                supportingText = if (draft.startTimeError) "Формат ЧЧ:ММ" else null,
                modifier = Modifier.weight(1f),
            )
            NumberField(
                value = draft.duration,
                onValueChange = vm::setDraftDuration,
                label = "Длит., мин",
                decimal = true,
                modifier = Modifier.weight(1f),
            )
            NumberField(
                value = draft.rest,
                onValueChange = vm::setDraftRest,
                label = "Отдых, мин",
                decimal = true,
                modifier = Modifier.weight(1f),
            )
        }
        OutlinedTextField(
            value = draft.title,
            onValueChange = { value -> vm.updateDraft { it.copy(title = value) } },
            label = { Text("Название тренировки") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            WorkoutStatuses.all.forEach { status ->
                FilterChip(
                    selected = draft.status == status,
                    onClick = {
                        vm.updateDraft { it.copy(status = if (it.status == status) null else status) }
                    },
                    label = { Text(WorkoutStatuses.label(status).orEmpty()) },
                )
            }
        }
        OutlinedTextField(
            value = draft.note,
            onValueChange = { value -> vm.updateDraft { it.copy(note = value) } },
            label = { Text("Заметка") },
            minLines = 2,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** Строка рисунка: свёрнутая миниатюра вместо формы рисования внутри редактора. */
@Composable
private fun DrawingRow(
    hasDrawing: Boolean,
    drawing: com.example.dnevniktrenirovok.util.Sketch,
    onOpen: () -> Unit,
    onRemove: () -> Unit,
) {
    SectionCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (hasDrawing) {
                SketchThumbnail(sketch = drawing, onClick = onOpen)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (hasDrawing) "Рисунок приложен" else "Рисунок от руки",
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    text = if (hasDrawing) {
                        "Нажмите на миниатюру, чтобы поправить"
                    } else {
                        "Необязательно: схема зала, техника упражнения, заметка на память"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (hasDrawing) {
                IconButton(onClick = onRemove) {
                    Icon(Icons.Default.Delete, contentDescription = "Удалить рисунок")
                }
            } else {
                TextButton(onClick = onOpen) { Text("Добавить") }
            }
        }
    }
}

@Composable
private fun ExerciseEditor(
    index: Int,
    exercise: ExerciseDraft,
    vm: DiaryViewModel,
    onPickMedia: (Int) -> Unit,
) {
    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "${index + 1}.",
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.width(20.dp),
            )
            OutlinedTextField(
                value = exercise.name,
                onValueChange = { value ->
                    vm.updateExercise(index) { it.copy(name = value) }
                },
                label = { Text("Упражнение") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { vm.removeExercise(index) }) {
                Icon(Icons.Default.Delete, contentDescription = "Удалить упражнение")
            }
        }

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ExerciseKinds.all.forEach { kind ->
                FilterChip(
                    selected = exercise.kind == kind,
                    onClick = {
                        vm.updateExercise(index) { it.copy(kind = if (it.kind == kind) null else kind) }
                    },
                    label = { Text(ExerciseKinds.label(kind).orEmpty()) },
                )
            }
        }

        // Медиа упражнения: фото снаряда или короткое видео. Прикреплять не обязательно.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            exercise.media.forEachIndexed { mediaIndex, media ->
                MediaThumbnail(
                    media = media,
                    onClick = { vm.openMedia(media.fileName, media.kind) },
                    onRemove = { vm.removeMedia(index, mediaIndex) },
                )
            }
            AddMediaTile(onClick = { onPickMedia(index) })
        }

        // Подходы делятся на два блока: разминка и рабочие. Список остаётся одним,
        // блоки — это фильтр по типу, поэтому порядок ввода никуда не съезжает.
        val warmups = exercise.sets.withIndex().filter { it.value.warmup }
        val working = exercise.sets.withIndex().filterNot { it.value.warmup }

        SetGroup(
            title = "Разминочные подходы",
            sets = warmups,
            exerciseIndex = index,
            vm = vm,
            warmup = true,
        )

        SetGroup(
            title = "Рабочие подходы",
            sets = working,
            exerciseIndex = index,
            vm = vm,
            warmup = false,
        )

        ExerciseProgress(exercise = exercise, index = index, vm = vm)

        OutlinedTextField(
            value = exercise.note,
            onValueChange = { value ->
                vm.updateExercise(index) { it.copy(note = value) }
            },
            label = { Text("Заметка к упражнению") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/**
 * Прогресс упражнения: сколько подходов уже отмечено и галочка самого упражнения.
 *
 * Галочка — мастер-переключатель: она отмечает все заполненные подходы упражнения
 * и снимает их, когда её снимают. Отдельная галочка подхода обратно упражнение
 * не трогает: частично сделанное упражнение — нормальное состояние.
 */
@Composable
private fun ExerciseProgress(
    exercise: ExerciseDraft,
    index: Int,
    vm: DiaryViewModel,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(
            checked = exercise.done,
            onCheckedChange = { value -> vm.setDraftExerciseDone(index, value) },
        )
        Column(modifier = Modifier.weight(1f)) {
            Text("Упражнение выполнено", style = MaterialTheme.typography.bodyMedium)
            Text(
                text = if (exercise.filledSets == 0) {
                    "Подходов нет — отметка относится к упражнению целиком"
                } else {
                    "Отмечено ${exercise.doneSets} из ${exercise.filledSets}"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * Один блок подходов упражнения: заголовок с количеством, кнопка добавления
 * и строки. Номер считается внутри блока: это место строки в блоке, а не данные.
 *
 * Кнопка добавления стоит в заголовке, пока подходов нет. Как только появилась
 * хотя бы одна строка, она уходит под список и растягивается на всю ширину:
 * так под ней не остаётся пустого места, а новый подход добавляется там, где кончился список.
 */
@Composable
private fun SetGroup(
    title: String,
    sets: List<IndexedValue<SetDraft>>,
    exerciseIndex: Int,
    vm: DiaryViewModel,
    warmup: Boolean,
) {
    val label = if (warmup) "Разминка" else "Подход"
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = if (sets.isEmpty()) title else "$title: ${sets.size}",
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f),
            )
            if (sets.isEmpty()) {
                TextButton(onClick = { vm.addSet(exerciseIndex, warmup) }) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(label)
                }
            }
        }
        sets.forEachIndexed { position, entry ->
            SetEditor(
                exerciseIndex = exerciseIndex,
                setIndex = entry.index,
                number = position + 1,
                set = entry.value,
                vm = vm,
            )
        }
        if (sets.isNotEmpty()) {
            OutlinedButton(
                onClick = { vm.addSet(exerciseIndex, warmup) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(if (warmup) "Добавить разминку" else "Добавить подход")
            }
        }
    }
}

/** Плитка «добавить медиа» того же размера, что и миниатюры. */
@Composable
private fun AddMediaTile(onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier.size(60.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(2.dp),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(10.dp),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Default.PlayArrow,
                contentDescription = "Добавить фото или видео",
                modifier = Modifier.size(18.dp),
            )
            Text("медиа", style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun SetEditor(
    exerciseIndex: Int,
    setIndex: Int,
    number: Int,
    set: SetDraft,
    vm: DiaryViewModel,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // Галочка выполнения: отмечать подходы можно прямо во время тренировки.
            Checkbox(
                checked = set.done,
                onCheckedChange = { value ->
                    vm.updateSet(exerciseIndex, setIndex) { it.copy(done = value) }
                },
            )
            Text(
                text = number.toString(),
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.width(16.dp),
            )
            NumberField(
                value = set.reps,
                onValueChange = { value ->
                    vm.updateSet(exerciseIndex, setIndex) { it.copy(reps = value) }
                },
                label = "Повт.",
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(6.dp))
            NumberField(
                value = set.weight,
                onValueChange = { value ->
                    vm.updateSet(exerciseIndex, setIndex) { it.copy(weight = value) }
                },
                label = "Вес, кг",
                decimal = true,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(6.dp))
            // Кол-во вместо копирования строки: двенадцать повторов трижды — одно число.
            NumberField(
                value = set.count,
                onValueChange = { value ->
                    vm.updateSet(exerciseIndex, setIndex) { it.copy(count = value) }
                },
                label = "Кол-во",
                modifier = Modifier.weight(0.7f),
            )
            IconButton(onClick = { vm.removeSet(exerciseIndex, setIndex) }) {
                Icon(Icons.Default.Close, contentDescription = "Удалить подход")
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.width(16.dp))
            NumberField(
                value = set.distance,
                onValueChange = { value ->
                    vm.updateSet(exerciseIndex, setIndex) { it.copy(distance = value) }
                },
                label = "Дист., м",
                decimal = true,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(6.dp))
            NumberField(
                value = set.time,
                onValueChange = { value ->
                    vm.updateSet(exerciseIndex, setIndex) { it.copy(time = value) }
                },
                label = "Время, мин",
                decimal = true,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(6.dp))
            NumberField(
                value = set.rest,
                onValueChange = { value ->
                    vm.updateSet(exerciseIndex, setIndex) { it.copy(rest = value) }
                },
                label = "Отдых, мин",
                decimal = true,
                modifier = Modifier.weight(1f),
            )
        }
    }
}
