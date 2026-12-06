package com.example.dnevniktrenirovok.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.dnevniktrenirovok.data.Athlete
import com.example.dnevniktrenirovok.data.WorkoutStatuses
import com.example.dnevniktrenirovok.ui.DiaryViewModel
import com.example.dnevniktrenirovok.ui.components.EmptyHint
import com.example.dnevniktrenirovok.ui.theme.LocalStatusColors
import com.example.dnevniktrenirovok.util.Dates
import java.time.LocalDate
import java.time.YearMonth

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarScreen(vm: DiaryViewModel) {
    val athletes by vm.athletes.collectAsStateWithLifecycle()
    val activeAthlete by vm.activeAthlete.collectAsStateWithLifecycle()
    val month by vm.monthAnchor.collectAsStateWithLifecycle()
    val monthWorkouts by vm.monthWorkouts.collectAsStateWithLifecycle()
    val selectedDate by vm.selectedDate.collectAsStateWithLifecycle()

    // Любая запись на день даёт точку в календаре, даже без статуса.
    val markers = remember(monthWorkouts) {
        monthWorkouts.groupBy { it.workout.date }
            .mapValues { (_, list) -> list.mapNotNull { it.workout.status }.toSet() }
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                title = {
                    AthleteSelector(
                        active = activeAthlete,
                        athletes = athletes,
                        onSelect = vm::selectAthlete,
                        onManage = { vm.open(com.example.dnevniktrenirovok.Screen.Profiles) },
                    )
                },
                actions = {
                    IconButton(onClick = vm::goToToday) {
                        Icon(Icons.Default.DateRange, contentDescription = "Сегодня")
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
            MonthHeader(
                month = month,
                onPrevious = { vm.shiftMonth(-1) },
                onNext = { vm.shiftMonth(1) },
                onToday = vm::goToToday,
            )
            WeekdayHeader()
            MonthGrid(
                month = month,
                markers = markers,
                selectedDate = selectedDate,
                onDateClick = vm::openDay,
            )
            MonthSummary(monthWorkouts.size, markers.values.count { WorkoutStatuses.DONE in it })
            Legend()
        }
    }
}

@Composable
private fun AthleteSelector(
    active: Athlete?,
    athletes: List<Athlete>,
    onSelect: (Long) -> Unit,
    onManage: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        Row(
            modifier = Modifier.clickable { expanded = true },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Default.Person, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(
                text = active?.name ?: "Профиль",
                style = MaterialTheme.typography.titleMedium,
            )
            Icon(Icons.Default.ArrowDropDown, contentDescription = null)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            athletes.forEach { athlete ->
                DropdownMenuItem(
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(athlete.name)
                            if (athlete.isSelf) {
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "(я)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    },
                    trailingIcon = {
                        if (athlete.id == active?.id) {
                            Icon(Icons.Default.Check, contentDescription = null)
                        }
                    },
                    onClick = {
                        expanded = false
                        onSelect(athlete.id)
                    },
                )
            }
            HorizontalDivider()
            DropdownMenuItem(
                text = { Text("Профили и подопечные") },
                onClick = {
                    expanded = false
                    onManage()
                },
            )
        }
    }
}

@Composable
private fun MonthHeader(
    month: YearMonth,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onToday: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(onClick = onPrevious) { Text("‹") }
        Text(
            text = Dates.monthTitle(month),
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onNext) { Text("›") }
    }
}

@Composable
private fun WeekdayHeader() {
    val labels = listOf("пн", "вт", "ср", "чт", "пт", "сб", "вс")
    Row(modifier = Modifier.fillMaxWidth()) {
        labels.forEach { label ->
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun MonthGrid(
    month: YearMonth,
    markers: Map<String, Set<String>>,
    selectedDate: LocalDate,
    onDateClick: (LocalDate) -> Unit,
) {
    val cells = remember(month) { Dates.monthCells(month) }
    val statusColors = LocalStatusColors.current
    val today = LocalDate.now()
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        cells.chunked(7).forEach { week ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                week.forEach { date ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(0.85f),
                    ) {
                        if (date != null) {
                            val statuses = markers[Dates.iso(date)]
                            val isSelected = date == selectedDate
                            val isToday = date == today
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .then(
                                        if (isSelected) {
                                            Modifier
                                                .border(
                                                    width = 1.5.dp,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    shape = MaterialTheme.shapes.medium,
                                                )
                                                .background(
                                                    color = MaterialTheme.colorScheme.primaryContainer,
                                                    shape = MaterialTheme.shapes.medium,
                                                )
                                        } else {
                                            Modifier
                                        },
                                    )
                                    .clickable { onDateClick(date) }
                                    .padding(4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                Text(
                                    text = date.dayOfMonth.toString(),
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isToday) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    modifier = Modifier.height(8.dp),
                                ) {
                                    if (statuses != null) {
                                        val color = when {
                                            WorkoutStatuses.DONE in statuses -> statusColors.done
                                            statuses == setOf(WorkoutStatuses.SKIPPED) -> statusColors.skipped
                                            else -> statusColors.plan
                                        }
                                        Box(
                                            Modifier
                                                .size(6.dp)
                                                .background(color, CircleShape),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthSummary(workoutCount: Int, doneCount: Int) {
    if (workoutCount == 0) {
        EmptyHint("В этом месяце тренировок пока нет. Нажмите на день, чтобы записать.")
    } else {
        EmptyHint("Тренировок в месяце: $workoutCount, выполнено: $doneCount")
    }
}

@Composable
private fun Legend() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        LegendItem(LocalStatusColors.current.plan, "запись без статуса")
        LegendItem(LocalStatusColors.current.done, "выполнена")
        LegendItem(LocalStatusColors.current.skipped, "пропущена")
    }
}

@Composable
private fun LegendItem(color: androidx.compose.ui.graphics.Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(8.dp)
                .background(color, CircleShape),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
