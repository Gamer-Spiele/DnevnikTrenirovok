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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.example.dnevniktrenirovok.ui.components.NumberField
import com.example.dnevniktrenirovok.ui.components.SectionCard
import com.example.dnevniktrenirovok.util.Dates
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkoutEditorScreen(vm: DiaryViewModel) {
    val draft by vm.draft.collectAsStateWithLifecycle()
    var datePickerOpen by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val current = draft

    Scaffold(
        topBar = {
            TopAppBar(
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

                FieldGroupTitle("Упражнения")
                if (current.exercises.isEmpty()) {
                    EmptyHint("Упражнений нет — тренировка сохранится как отметка дня в календаре.")
                }
                current.exercises.forEachIndexed { index, exercise ->
                    ExerciseEditor(index = index, exercise = exercise, vm = vm)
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

@Composable
private fun ExerciseEditor(
    index: Int,
    exercise: ExerciseDraft,
    vm: DiaryViewModel,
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

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Подходы", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            TextButton(onClick = { vm.addSet(index) }) { Text("+ подход") }
        }

        exercise.sets.forEachIndexed { setIndex, set ->
            SetEditor(
                exerciseIndex = index,
                setIndex = setIndex,
                set = set,
                vm = vm,
            )
        }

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

@Composable
private fun SetEditor(
    exerciseIndex: Int,
    setIndex: Int,
    set: SetDraft,
    vm: DiaryViewModel,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "${setIndex + 1}",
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
            TextButton(onClick = { vm.duplicateSet(exerciseIndex, setIndex) }) { Text("×2") }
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
