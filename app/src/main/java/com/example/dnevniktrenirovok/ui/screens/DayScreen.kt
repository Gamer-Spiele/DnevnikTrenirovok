package com.example.dnevniktrenirovok.ui.screens

import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import com.example.dnevniktrenirovok.Screen
import com.example.dnevniktrenirovok.data.ExerciseWithSets
import com.example.dnevniktrenirovok.data.Meal
import com.example.dnevniktrenirovok.data.Measurement
import com.example.dnevniktrenirovok.data.WorkoutStatuses
import com.example.dnevniktrenirovok.data.WorkoutWithDetails
import com.example.dnevniktrenirovok.ui.DiaryViewModel
import com.example.dnevniktrenirovok.ui.MediaDraft
import com.example.dnevniktrenirovok.ui.components.ConfirmDialog
import com.example.dnevniktrenirovok.ui.components.EmptyHint
import com.example.dnevniktrenirovok.ui.components.GradientButton
import com.example.dnevniktrenirovok.ui.components.MediaThumbnail
import com.example.dnevniktrenirovok.ui.components.NutritionTotalsRow
import com.example.dnevniktrenirovok.ui.components.SectionCard
import com.example.dnevniktrenirovok.ui.components.SketchThumbnail
import com.example.dnevniktrenirovok.ui.describe
import com.example.dnevniktrenirovok.ui.displayName
import com.example.dnevniktrenirovok.ui.displayTitle
import com.example.dnevniktrenirovok.ui.nutritionTotals
import com.example.dnevniktrenirovok.ui.progressLine
import com.example.dnevniktrenirovok.ui.summaryLine
import com.example.dnevniktrenirovok.util.Dates
import com.example.dnevniktrenirovok.util.DrawingCodec

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DayScreen(vm: DiaryViewModel, dateIso: String) {
    val date = remember(dateIso) { Dates.parse(dateIso) }
    val workouts by remember(date) { vm.dayWorkouts(date) }.collectAsStateWithLifecycle(emptyList())
    val meals by remember(date) { vm.dayMeals(date) }.collectAsStateWithLifecycle(emptyList())
    val latestMeasurement by remember { vm.latestMeasurement() }.collectAsStateWithLifecycle(null)

    var workoutToDelete by remember { mutableStateOf<WorkoutWithDetails?>(null) }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                title = {
                    Column {
                        Text(Dates.full(date), style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = Dates.weekdayFull(date).replaceFirstChar { it.uppercase() },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { vm.back() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                    }
                },
                actions = {
                    IconButton(onClick = { vm.open(Screen.Export(dateIso)) }) {
                        Icon(Icons.Default.Share, contentDescription = "Поделиться днём")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Тренировки", style = MaterialTheme.typography.titleMedium)
                GradientButton(
                    text = "Добавить",
                    icon = Icons.Default.Add,
                    modifier = Modifier.width(170.dp),
                    onClick = { vm.openWorkoutEditor(0L, date) },
                )
            }

            if (workouts.isEmpty()) {
                EmptyHint("Записей нет. День можно оставить пустым или добавить тренировку.")
            } else {
                workouts.forEach { details ->
                    WorkoutCard(
                        details = details,
                        onEdit = { vm.openWorkoutEditor(details.workout.id, date) },
                        onDelete = { workoutToDelete = details },
                        onOpenMedia = vm::openMedia,
                        onSetDone = vm::setSetDone,
                        onExerciseDone = vm::setExerciseDone,
                        onStatusChange = { status ->
                            vm.setWorkoutStatus(
                                details.workout.id,
                                if (details.workout.status == status) null else status,
                            )
                        },
                    )
                }
            }

            NutritionCard(
                meals = meals,
                onClick = { vm.open(Screen.Meals(dateIso)) },
            )

            MeasurementCard(
                measurement = latestMeasurement,
                onClick = { vm.open(Screen.Measurements(dateIso)) },
            )

            TextButton(
                onClick = { vm.open(Screen.Export(dateIso)) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Default.Share, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Отправить таблицу тренировок")
            }
            Spacer(Modifier.height(8.dp))
        }
    }

    workoutToDelete?.let { details ->
        ConfirmDialog(
            title = "Удалить тренировку?",
            text = "«${details.displayTitle()}» от ${Dates.short(date)} будет удалена вместе с упражнениями.",
            onConfirm = { vm.deleteWorkout(details.workout.id) },
            onDismiss = { workoutToDelete = null },
        )
    }
}

@Composable
private fun WorkoutCard(
    details: WorkoutWithDetails,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onOpenMedia: (String, String) -> Unit,
    onSetDone: (Long, Boolean) -> Unit,
    onExerciseDone: (Long, Boolean) -> Unit,
    onStatusChange: (String) -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit),
        shape = MaterialTheme.shapes.large,
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(details.displayTitle(), style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = details.summaryLine(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                WorkoutStatusMenu(expanded = menuExpanded, onDismiss = { menuExpanded = false }, onEdit = onEdit, onDelete = onDelete) {
                    menuExpanded = true
                }
            }

            details.sortedExercises.forEach { exercise ->
                ExerciseRow(
                    exercise = exercise,
                    onOpenMedia = onOpenMedia,
                    onSetDone = onSetDone,
                    onExerciseDone = onExerciseDone,
                )
            }

            details.drawing?.let { drawing ->
                val sketch = remember(drawing.strokes) { DrawingCodec.decode(drawing.strokes) }
                if (!sketch.isEmpty) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        SketchThumbnail(sketch = sketch, size = 56.dp, onClick = onEdit)
                        Text(
                            text = "Рисунок от руки",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (!details.workout.note.isNullOrBlank()) {
                Text(
                    text = details.workout.note.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WorkoutStatuses.all.forEach { status ->
                    FilterChip(
                        selected = details.workout.status == status,
                        onClick = { onStatusChange(status) },
                        label = { Text(WorkoutStatuses.label(status).orEmpty()) },
                    )
                }
            }
        }
    }
}

@Composable
private fun WorkoutStatusMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onOpen: () -> Unit,
) {
    Box {
        IconButton(onClick = onOpen) {
            Icon(Icons.Default.MoreVert, contentDescription = "Действия")
        }
        DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
            DropdownMenuItem(text = { Text("Изменить") }, onClick = { onDismiss(); onEdit() })
            DropdownMenuItem(text = { Text("Удалить") }, onClick = { onDismiss(); onDelete() })
        }
    }
}

@Composable
private fun ExerciseRow(
    exercise: ExerciseWithSets,
    onOpenMedia: (String, String) -> Unit,
    onSetDone: (Long, Boolean) -> Unit,
    onExerciseDone: (Long, Boolean) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        // Галочка упражнения стоит первой и отмечается вручную: упражнение без подходов
        // тоже может быть сделано. Подходы отмечаются строками ниже, одним тапом.
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(
                checked = exercise.exercise.done,
                onCheckedChange = { onExerciseDone(exercise.exercise.id, it) },
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(exercise.displayName(), style = MaterialTheme.typography.bodyMedium)
                Text(
                    text = exercise.progressLine(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        exercise.orderedFilledSets.forEach { set ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = set.done, onCheckedChange = { onSetDone(set.id, it) })
                Text(
                    text = set.describe(),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (set.done) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        if (exercise.media.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                exercise.sortedMedia.forEach { media ->
                    MediaThumbnail(
                        media = MediaDraft(
                            kind = media.kind,
                            fileName = media.fileName,
                            mime = media.mime,
                            widthPx = media.widthPx,
                            heightPx = media.heightPx,
                            durationMs = media.durationMs,
                        ),
                        size = 44.dp,
                        onClick = { onOpenMedia(media.fileName, media.kind) },
                    )
                }
            }
        }
    }
}

@Composable
private fun NutritionCard(meals: List<Meal>, onClick: () -> Unit) {
    val totals = remember(meals) { meals.nutritionTotals() }
    SectionCard(modifier = Modifier.clickable(onClick = onClick)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Питание за день", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Text("Открыть ›", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        }
        if (meals.isEmpty() || totals.isEmpty) {
            EmptyHint("Пока не заполнено. Калории и БЖУ появятся, когда добавите приёмы пищи.")
        } else {
            NutritionTotalsRow(totals)
            Text(
                text = "Приёмов пищи: ${meals.size}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun MeasurementCard(measurement: Measurement?, onClick: () -> Unit) {
    SectionCard(modifier = Modifier.clickable(onClick = onClick)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Антропометрия", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Text("Открыть ›", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        }
        if (measurement == null) {
            EmptyHint("Замеров нет. Укажите рост, вес и обхваты, когда будет удобно.")
        } else {
            Text(measurement.summaryLine(), style = MaterialTheme.typography.bodyMedium)
            Text(
                text = "Последний замер: ${Dates.parseOrNull(measurement.date)?.let { Dates.full(it) } ?: measurement.date}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
