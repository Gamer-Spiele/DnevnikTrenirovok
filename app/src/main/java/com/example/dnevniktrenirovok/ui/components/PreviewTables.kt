package com.example.dnevniktrenirovok.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.dnevniktrenirovok.util.ExportTable
import com.example.dnevniktrenirovok.util.Format
import com.example.dnevniktrenirovok.util.PreviewLayout
import com.example.dnevniktrenirovok.util.PreviewTable

/**
 * Секция предпросмотра отчёта: название, число строк и настоящая таблица вместо
 * склеенного текста.
 *
 * Таблица одна и та же на любом экране: колонки выровнены, числа стоят под числами,
 * а на узком телефоне сетка прокручивается вбок. Поэтому предпросмотр совпадает
 * с тем, что попадёт в Excel и Word, и остаётся читаемым на 320 dp.
 */
@Composable
fun PreviewSection(table: ExportTable, modifier: Modifier = Modifier) {
    val preview = remember(table) { PreviewLayout.prepare(table) }
    // Раскрытие строк живёт в состоянии секции: переключение периода начинает заново.
    var expanded by remember(table) { mutableStateOf(false) }

    SectionCard(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = table.title,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
            if (!table.isEmpty) {
                Text(
                    text = Format.rows(table.rows.size),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (table.isEmpty) {
            // Секция не исчезает молча: в отчёте на её месте тоже стоит эта строка.
            EmptyHint("нет записей")
        } else {
            PreviewGrid(
                table = preview,
                visibleRows = PreviewLayout.visibleRows(preview.rows.size, expanded),
            )
            if (preview.rows.size > PreviewLayout.COLLAPSED_ROWS) {
                TextButton(
                    onClick = { expanded = !expanded },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = if (expanded) {
                            "Свернуть до ${PreviewLayout.COLLAPSED_ROWS}"
                        } else {
                            "Показать все ${preview.rows.size}"
                        },
                    )
                }
            }
        }
    }
}

/**
 * Сетка таблицы: шапка, строки и разделители внутри одной горизонтальной прокрутки.
 * Ширина сетки равна сумме ширин колонок, поэтому строки не разъезжаются между собой.
 */
@Composable
private fun PreviewGrid(table: PreviewTable, visibleRows: Int) {
    val scrollState = rememberScrollState()

    // Узкая таблица растягивается на всю карточку, широкая — прокручивается вбок.
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val widths = remember(table, maxWidth) {
            PreviewLayout.stretchedWidths(table.columnWidths, maxWidth.value)
        }
        val gridWidth = widths.sum().dp

        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(scrollState)) {
            Column(modifier = Modifier.width(gridWidth)) {
                PreviewRow(
                    cells = table.headers,
                    widths = widths,
                    numericColumns = emptySet(),
                    header = true,
                )
                HorizontalDivider(
                    thickness = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant,
                )
                table.rows.take(visibleRows).forEachIndexed { index, row ->
                    if (index > 0) {
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                        )
                    }
                    PreviewRow(
                        cells = row,
                        widths = widths,
                        numericColumns = table.numericColumns,
                        header = false,
                        highlight = index in table.highlightRows,
                    )
                }
            }
        }
    }
}

@Composable
private fun PreviewRow(
    cells: List<String>,
    widths: List<Float>,
    numericColumns: Set<Int>,
    header: Boolean,
    highlight: Boolean = false,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                when {
                    header -> MaterialTheme.colorScheme.surfaceVariant
                    highlight -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                    else -> Color.Transparent
                },
            ),
        verticalAlignment = Alignment.Top,
    ) {
        cells.forEachIndexed { index, value ->
            PreviewCell(
                text = value,
                width = widths.getOrElse(index) { widths.lastOrNull() ?: 0f }.dp,
                numeric = !header && index in numericColumns,
                header = header,
            )
        }
    }
}

@Composable
private fun PreviewCell(text: String, width: Dp, numeric: Boolean, header: Boolean) {
    Text(
        text = text,
        modifier = Modifier
            .width(width)
            .padding(horizontal = 8.dp, vertical = 7.dp),
        style = if (header) {
            MaterialTheme.typography.labelMedium
        } else {
            MaterialTheme.typography.bodySmall
        },
        fontWeight = if (header) FontWeight.SemiBold else FontWeight.Normal,
        textAlign = if (numeric) TextAlign.End else TextAlign.Start,
        // Две строки — предел: выше строки таблицы становятся неравномерными и её
        // невозможно читать по горизонтали.
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
}
