package com.example.dnevniktrenirovok.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material3.FilterChip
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
import com.example.dnevniktrenirovok.data.Meal
import com.example.dnevniktrenirovok.data.MealTypes
import com.example.dnevniktrenirovok.ui.DiaryViewModel
import com.example.dnevniktrenirovok.ui.components.EmptyHint
import com.example.dnevniktrenirovok.ui.components.NumberField
import com.example.dnevniktrenirovok.ui.components.NutritionTotalsRow
import com.example.dnevniktrenirovok.ui.components.SectionCard
import com.example.dnevniktrenirovok.ui.nutritionTotals
import com.example.dnevniktrenirovok.util.Dates
import com.example.dnevniktrenirovok.util.Format
import com.example.dnevniktrenirovok.util.Numbers
import com.example.dnevniktrenirovok.util.Nutrition

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MealsScreen(vm: DiaryViewModel, dateIso: String) {
    val date = remember(dateIso) { Dates.parse(dateIso) }
    val meals by remember(date) { vm.dayMeals(date) }.collectAsStateWithLifecycle(emptyList())
    val athleteId by vm.activeAthleteId.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<Meal?>(null) }
    var creating by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                title = {
                    Column {
                        Text("Питание", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = Dates.full(date),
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
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { creating = true }) {
                Icon(Icons.Default.Add, contentDescription = "Добавить приём пищи")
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
            val totals = meals.nutritionTotals()
            SectionCard {
                Text("Итого за день", style = MaterialTheme.typography.titleMedium)
                if (totals.isEmpty) {
                    EmptyHint("Калории появятся, когда добавите приёмы пищи или БЖУ.")
                } else {
                    NutritionTotalsRow(totals)
                }
            }

            if (meals.isEmpty()) {
                EmptyHint("Записей о питании нет. Дневник не требует заполнять питание.")
            }
            meals.forEach { meal ->
                MealCard(
                    meal = meal,
                    onClick = { editing = meal },
                    onDelete = { vm.deleteMeal(meal.id) },
                )
            }
        }
    }

    if (creating || editing != null) {
        MealDialog(
            initial = editing,
            athleteId = athleteId,
            date = dateIso,
            onDismiss = {
                creating = false
                editing = null
            },
            onSave = { meal ->
                vm.saveMeal(meal)
                creating = false
                editing = null
            },
        )
    }
}

@Composable
private fun MealCard(meal: Meal, onClick: () -> Unit, onDelete: () -> Unit) {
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
                    text = listOfNotNull(
                        MealTypes.label(meal.mealType),
                        meal.name?.takeIf { it.isNotBlank() },
                    ).joinToString(" · ").ifEmpty { "Приём пищи" },
                    style = MaterialTheme.typography.titleSmall,
                )
                val kcal = Nutrition.effectiveKcal(
                    kcal = meal.kcal,
                    proteinG = meal.proteinG,
                    fatG = meal.fatG,
                    carbsG = meal.carbsG,
                )
                val details = listOfNotNull(
                    Format.kcal(kcal),
                    meal.grams?.let { Format.grams(it) },
                    meal.proteinG?.let { "Б ${Numbers.format(it, 0)}" },
                    meal.fatG?.let { "Ж ${Numbers.format(it, 0)}" },
                    meal.carbsG?.let { "У ${Numbers.format(it, 0)}" },
                    meal.time,
                )
                Text(
                    text = if (details.isEmpty()) "Без данных" else details.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "Удалить приём пищи")
            }
        }
    }
}

@Composable
private fun MealDialog(
    initial: Meal?,
    athleteId: Long,
    date: String,
    onDismiss: () -> Unit,
    onSave: (Meal) -> Unit,
) {
    var mealType by remember { mutableStateOf(initial?.mealType) }
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var grams by remember { mutableStateOf(Numbers.format(initial?.grams, 1).orEmpty()) }
    var kcal by remember { mutableStateOf(Numbers.format(initial?.kcal, 0).orEmpty()) }
    var protein by remember { mutableStateOf(Numbers.format(initial?.proteinG, 1).orEmpty()) }
    var fat by remember { mutableStateOf(Numbers.format(initial?.fatG, 1).orEmpty()) }
    var carbs by remember { mutableStateOf(Numbers.format(initial?.carbsG, 1).orEmpty()) }
    var time by remember { mutableStateOf(initial?.time.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Новый приём пищи" else "Приём пищи") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MealTypes.all.forEach { type ->
                        FilterChip(
                            selected = mealType == type,
                            onClick = { mealType = if (mealType == type) null else type },
                            label = { Text(MealTypes.label(type).orEmpty()) },
                        )
                    }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Продукт или блюдо") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumberField(
                        value = grams,
                        onValueChange = { grams = it },
                        label = "Граммы",
                        decimal = true,
                        modifier = Modifier.weight(1f),
                    )
                    NumberField(
                        value = time,
                        onValueChange = { time = it },
                        label = "Время",
                        time = true,
                        isError = time.isNotBlank() && !Numbers.isValidTimeOfDay(time),
                        supportingText = if (time.isNotBlank() && !Numbers.isValidTimeOfDay(time)) {
                            "Формат ЧЧ:ММ"
                        } else {
                            null
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumberField(
                        value = protein,
                        onValueChange = { protein = it },
                        label = "Белки, г",
                        decimal = true,
                        modifier = Modifier.weight(1f),
                    )
                    NumberField(
                        value = fat,
                        onValueChange = { fat = it },
                        label = "Жиры, г",
                        decimal = true,
                        modifier = Modifier.weight(1f),
                    )
                    NumberField(
                        value = carbs,
                        onValueChange = { carbs = it },
                        label = "Углев., г",
                        decimal = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                NumberField(
                    value = kcal,
                    onValueChange = { kcal = it },
                    label = "Калории (можно не заполнять — посчитаем из БЖУ)",
                    decimal = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                val computed = Nutrition.kcalFromMacros(
                    Numbers.parseDoubleOrNull(protein),
                    Numbers.parseDoubleOrNull(fat),
                    Numbers.parseDoubleOrNull(carbs),
                )
                if (computed != null) {
                    Text(
                        text = "Из БЖУ получается ${Numbers.format(computed, 0)} ккал",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = time.isBlank() || Numbers.isValidTimeOfDay(time),
                onClick = {
                    onSave(
                        Meal(
                            id = initial?.id ?: 0L,
                            athleteId = athleteId,
                            date = date,
                            time = time.trim().takeIf { Numbers.isValidTimeOfDay(it) },
                            mealType = mealType,
                            name = name.trim().takeIf { it.isNotEmpty() },
                            grams = Numbers.parseDoubleOrNull(grams),
                            kcal = Numbers.parseDoubleOrNull(kcal),
                            proteinG = Numbers.parseDoubleOrNull(protein),
                            fatG = Numbers.parseDoubleOrNull(fat),
                            carbsG = Numbers.parseDoubleOrNull(carbs),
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
}
