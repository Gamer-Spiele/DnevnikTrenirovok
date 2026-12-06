package com.example.dnevniktrenirovok.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.dnevniktrenirovok.repo.ExportFiles
import com.example.dnevniktrenirovok.repo.ExportPayload
import com.example.dnevniktrenirovok.ui.DiaryViewModel
import com.example.dnevniktrenirovok.ui.ExportShare
import com.example.dnevniktrenirovok.ui.components.EmptyHint
import com.example.dnevniktrenirovok.ui.components.PreviewSection
import com.example.dnevniktrenirovok.ui.components.SectionCard
import com.example.dnevniktrenirovok.util.Dates
import java.time.LocalDate
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Период выгрузки: день, неделя или месяц вокруг выбранной даты. */
private enum class ExportPeriod(val label: String) {
    DAY("День"),
    WEEK("Неделя"),
    MONTH("Месяц"),
    ;

    fun range(date: LocalDate): Pair<LocalDate, LocalDate> = when (this) {
        DAY -> date to date
        WEEK -> Dates.startOfWeek(date) to Dates.startOfWeek(date).plusDays(6)
        MONTH -> Dates.startOfMonth(date) to Dates.endOfMonth(date)
    }
}

/** Пауза после последнего символа: не пишем в базу и не пересобираем отчёт на каждую букву. */
private const val NOTE_DEBOUNCE_MS = 500L

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportScreen(vm: DiaryViewModel, dateIso: String) {
    val date = remember(dateIso) { Dates.parse(dateIso) }
    val context = LocalContext.current
    val athlete by vm.activeAthlete.collectAsStateWithLifecycle()

    var period by remember { mutableStateOf(ExportPeriod.DAY) }
    var includeNutrition by remember { mutableStateOf(true) }
    var includeMeasurements by remember { mutableStateOf(true) }
    var payload by remember { mutableStateOf<ExportPayload?>(null) }
    var busy by remember { mutableStateOf(false) }

    val range = remember(period, date) { period.range(date) }

    // Комментарий хранится за профиль и период: у дня, недели и месяца он свой.
    val storedNote by remember(vm, range) { vm.reportNote(range.first, range.second) }
        .collectAsStateWithLifecycle(null)
    var note by remember(range) { mutableStateOf<String?>(null) }
    LaunchedEffect(storedNote) {
        if (note == null && storedNote != null) note = storedNote
    }
    val noteText = note ?: storedNote.orEmpty()

    LaunchedEffect(range, noteText) {
        delay(NOTE_DEBOUNCE_MS)
        // Сохраняем только то, что пользователь действительно правил: иначе открытие
        // экрана переписывало бы запись тем же текстом.
        if (note != null) vm.saveReportNote(range.first, range.second, noteText)
    }

    // Комментарий в таблицы не попадает, поэтому его набор не пересобирает предпросмотр:
    // таблицы перечитываются только при смене периода или состава секций.
    LaunchedEffect(range, includeNutrition, includeMeasurements) {
        payload = vm.buildPreview(
            from = range.first,
            to = range.second,
            includeNutrition = includeNutrition,
            includeMeasurements = includeMeasurements,
        )
    }

    val scope = rememberCoroutineScope()

    /** Файлы собираются по нажатию: предпросмотр не ждёт упаковки Word и Excel. */
    fun send(failure: String, action: (ExportFiles) -> Boolean) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                val files = vm.buildFiles(
                    from = range.first,
                    to = range.second,
                    includeNutrition = includeNutrition,
                    includeMeasurements = includeMeasurements,
                    note = noteText,
                )
                if (files == null || !action(files)) vm.showMessage(failure)
            } finally {
                busy = false
            }
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                title = { Text("Поделиться таблицей") },
                navigationIcon = {
                    IconButton(onClick = { vm.back() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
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
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ExportPeriod.entries.forEach { option ->
                    FilterChip(
                        selected = period == option,
                        onClick = { period = option },
                        label = { Text(option.label) },
                    )
                }
            }

            SectionCard {
                SwitchRow(
                    title = "Добавить питание",
                    checked = includeNutrition,
                    onCheckedChange = { includeNutrition = it },
                )
                SwitchRow(
                    title = "Добавить замеры",
                    checked = includeMeasurements,
                    onCheckedChange = { includeMeasurements = it },
                )
            }

            val current = payload
            if (current == null) {
                EmptyHint("Готовим таблицу…")
            } else {
                SectionCard {
                    Text("Предпросмотр", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = current.counts.summary(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "Таблицы прокручиваются вбок: на телефоне видны не все колонки сразу.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                // Каждая секция — настоящая таблица: колонки выровнены, числа под числами.
                current.tables.forEach { table ->
                    PreviewSection(table)
                }
            }

            // Свободный текст: идёт после таблиц, а не строкой в них.
            SectionCard {
                Text("Комментарий к отчёту", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "Печатается под таблицами: что угодно — самочувствие, замечания, план. " +
                        "В Excel это отдельный лист, в Word — абзац после таблиц.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = noteText,
                    onValueChange = { note = it },
                    label = { Text("Текст комментария") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            OutlinedButton(
                enabled = !busy,
                onClick = {
                    val fileName = "training-diary-${Dates.iso(range.first)}.xlsx"
                    send("Не удалось отправить книгу Excel") { files ->
                        ExportShare.shareXlsx(
                            context,
                            payload?.title ?: "Дневник тренировок",
                            fileName,
                            files.xlsx,
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Отправить Excel (.xlsx)")
            }

            OutlinedButton(
                enabled = !busy,
                onClick = {
                    val fileName = "training-diary-${Dates.iso(range.first)}.csv"
                    send("Не удалось отправить CSV") { files ->
                        ExportShare.shareCsv(
                            context,
                            payload?.title ?: "Дневник тренировок",
                            fileName,
                            files.csv,
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Отправить CSV (лёгкий файл для Excel)")
            }

            OutlinedButton(
                enabled = !busy,
                onClick = {
                    val fileName = "training-diary-${Dates.iso(range.first)}.docx"
                    send("Не удалось отправить документ Word") { files ->
                        ExportShare.shareDocx(
                            context,
                            payload?.title ?: "Дневник тренировок",
                            fileName,
                            files.docx,
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Отправить документ Word (.docx)")
            }

            if (athlete != null) {
                EmptyHint(
                    "Профиль: ${athlete?.name}. Период: ${Dates.full(range.first)}" +
                        if (range.first != range.second) " — ${Dates.full(range.second)}" else "",
                )
            }
            Spacer(Modifier.padding(bottom = 8.dp))
        }
    }
}

@Composable
private fun SwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
