package com.example.dnevniktrenirovok.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.dnevniktrenirovok.util.Numbers
import com.example.dnevniktrenirovok.util.Nutrition

/**
 * Итоги питания за день четырьмя плитками: калории, белки, жиры, углеводы.
 * Значения считаются там же, где и в отчёте: введённые ккал важнее расчёта из БЖУ.
 */
@Composable
fun NutritionTotalsRow(
    totals: Nutrition.Totals,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        TotalCell("ккал", Numbers.format(totals.kcal, 0), Modifier.weight(1f))
        TotalCell("Б, г", Numbers.format(totals.proteinG, 0), Modifier.weight(1f))
        TotalCell("Ж, г", Numbers.format(totals.fatG, 0), Modifier.weight(1f))
        TotalCell("У, г", Numbers.format(totals.carbsG, 0), Modifier.weight(1f))
    }
}

@Composable
private fun TotalCell(label: String, value: String?, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(
            text = value ?: "—",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
