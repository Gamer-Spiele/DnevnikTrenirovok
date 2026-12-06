package com.example.dnevniktrenirovok.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import com.example.dnevniktrenirovok.data.Measurement
import com.example.dnevniktrenirovok.ui.DiaryViewModel
import com.example.dnevniktrenirovok.ui.MeasurementFields
import com.example.dnevniktrenirovok.ui.components.DateButton
import com.example.dnevniktrenirovok.ui.components.DiaryDatePickerDialog
import com.example.dnevniktrenirovok.ui.components.EmptyHint
import com.example.dnevniktrenirovok.ui.components.FieldGroupTitle
import com.example.dnevniktrenirovok.ui.components.NumberField
import com.example.dnevniktrenirovok.ui.components.SectionCard
import com.example.dnevniktrenirovok.ui.summaryLine
import com.example.dnevniktrenirovok.util.Body
import com.example.dnevniktrenirovok.util.Dates
import com.example.dnevniktrenirovok.util.Numbers
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MeasurementsScreen(vm: DiaryViewModel, dateIso: String) {
    val measurements by remember { vm.measurements() }.collectAsStateWithLifecycle(emptyList())
    val athleteId by vm.activeAthleteId.collectAsStateWithLifecycle()
    val dayDate = remember(dateIso) { Dates.parseOrNull(dateIso) ?: LocalDate.now() }
    var editing by remember { mutableStateOf<Measurement?>(null) }
    var creating by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                title = { Text("Антропометрия") },
                navigationIcon = {
                    IconButton(onClick = { vm.back() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { creating = true }) {
                Icon(Icons.Default.Add, contentDescription = "Новый замер")
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val latest = measurements.firstOrNull()
            if (latest != null) {
                SectionCard {
                    Text("Последний замер", style = MaterialTheme.typography.titleMedium)
                    Text(latest.summaryLine(), style = MaterialTheme.typography.bodyLarge)
                    Body.bmi(latest.heightCm, latest.weightKg)?.let { bmi ->
                        Text(
                            text = "Рост ${Numbers.format(latest.heightCm, 1)} см · вес " +
                                "${Numbers.format(latest.weightKg, 1)} кг · ИМТ " +
                                "${Numbers.format(bmi, 1)} (${Body.bmiLabel(bmi)})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                EmptyHint(
                    "Замеров пока нет. Достаточно заполнить одно поле — рост, вес или любой обхват.",
                )
            }

            measurements.forEachIndexed { index, measurement ->
                val previous = measurements.getOrNull(index + 1)
                MeasurementCard(
                    measurement = measurement,
                    previous = previous,
                    onClick = { editing = measurement },
                    onDelete = { vm.deleteMeasurement(measurement.id) },
                )
            }
        }
    }

    if (creating || editing != null) {
        MeasurementDialog(
            initial = editing,
            athleteId = athleteId,
            initialDate = dayDate,
            onDismiss = {
                creating = false
                editing = null
            },
            onSave = { measurement ->
                vm.saveMeasurement(measurement)
                creating = false
                editing = null
            },
        )
    }
}

@Composable
private fun MeasurementCard(
    measurement: Measurement,
    previous: Measurement?,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.large,
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = Dates.parseOrNull(measurement.date)?.let { Dates.full(it) } ?: measurement.date,
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    text = measurement.summaryLine(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Body.delta(measurement.weightKg, previous?.weightKg)?.let { delta ->
                    Text(
                        text = "Вес к прошлому замеру: ${Body.signedDelta(delta, "кг", 1)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "Удалить замер")
            }
        }
    }
}

@Composable
private fun MeasurementDialog(
    initial: Measurement?,
    athleteId: Long,
    initialDate: LocalDate,
    onDismiss: () -> Unit,
    onSave: (Measurement) -> Unit,
) {
    // Новый замер встаёт на день, который открыт в дневнике, а не на сегодняшний.
    var date by remember {
        mutableStateOf(initial?.date ?: Dates.iso(initialDate))
    }
    var values by remember { mutableStateOf(MeasurementFields.toMap(initial)) }
    var note by remember { mutableStateOf(initial?.note.orEmpty()) }
    var datePickerOpen by remember { mutableStateOf(false) }

    fun setValue(key: String, value: String) {
        values = values + (key to value)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Новый замер" else "Замер") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DateButton(
                    label = "Дата",
                    date = Dates.parseOrNull(date) ?: LocalDate.now(),
                    onClick = { datePickerOpen = true },
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumberField(
                        value = values[MeasurementFields.HEIGHT].orEmpty(),
                        onValueChange = { setValue(MeasurementFields.HEIGHT, it) },
                        label = "Рост, см",
                        decimal = true,
                        modifier = Modifier.weight(1f),
                    )
                    NumberField(
                        value = values[MeasurementFields.WEIGHT].orEmpty(),
                        onValueChange = { setValue(MeasurementFields.WEIGHT, it) },
                        label = "Вес, кг",
                        decimal = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                FieldGroupTitle("Обхваты, см")
                MeasurementFields.girths.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { (key, label) ->
                            NumberField(
                                value = values[key].orEmpty(),
                                onValueChange = { setValue(key, it) },
                                label = label,
                                decimal = true,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Заметка") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(
                        MeasurementFields.fromMap(
                            values = values,
                            id = initial?.id ?: 0L,
                            athleteId = athleteId,
                            date = date,
                            note = note,
                        ),
                    )
                },
            ) {
                Text("Сохранить")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Отмена") }
        },
    )

    if (datePickerOpen) {
        DiaryDatePickerDialog(
            initialDate = Dates.parseOrNull(date) ?: LocalDate.now(),
            onDismiss = { datePickerOpen = false },
            onDateSelected = { selected ->
                date = Dates.iso(selected)
                datePickerOpen = false
            },
        )
    }
}
