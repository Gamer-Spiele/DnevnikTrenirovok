package com.example.dnevniktrenirovok.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.dnevniktrenirovok.repo.ExportPayload
import com.example.dnevniktrenirovok.ui.DiaryViewModel
import com.example.dnevniktrenirovok.ui.ExportShare
import com.example.dnevniktrenirovok.ui.components.EmptyHint
import com.example.dnevniktrenirovok.ui.components.SectionCard
import com.example.dnevniktrenirovok.util.Dates
import java.time.LocalDate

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

    val range = remember(period, date) { period.range(date) }

    LaunchedEffect(range, includeNutrition, includeMeasurements) {
        payload = vm.buildExport(
            from = range.first,
            to = range.second,
            includeNutrition = includeNutrition,
            includeMeasurements = includeMeasurements,
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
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
                        text = current.text,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                    )
                }
            }

            Button(
                onClick = {
                    val data = payload ?: return@Button
                    val sent = ExportShare.shareText(context, data.title, data.text)
                    if (!sent) vm.showMessage("Не удалось открыть меню «Поделиться»")
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Default.Share, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Отправить текстом")
            }

            OutlinedButton(
                onClick = {
                    val data = payload ?: return@OutlinedButton
                    val fileName = "training-diary-${Dates.iso(range.first)}.csv"
                    val sent = ExportShare.shareCsv(context, data.title, fileName, data.csv)
                    if (!sent) vm.showMessage("Не удалось отправить CSV")
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Отправить файл CSV (Excel)")
            }

            OutlinedButton(
                onClick = {
                    val data = payload ?: return@OutlinedButton
                    val fileName = "training-diary-${Dates.iso(range.first)}.docx"
                    val sent = ExportShare.shareDocx(context, data.title, fileName, data.docx)
                    if (!sent) vm.showMessage("Не удалось отправить документ Word")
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
