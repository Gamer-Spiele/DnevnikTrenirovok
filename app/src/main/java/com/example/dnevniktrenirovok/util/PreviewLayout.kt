package com.example.dnevniktrenirovok.util

/**
 * Готовая к показу таблица предпросмотра: ширины колонок посчитаны, даты сокращены,
 * числовые колонки помечены. Строится один раз на таблицу, поэтому Composable
 * не пересчитывает длину строк на каждом кадре.
 */
data class PreviewTable(
    val headers: List<String>,
    val rows: List<List<String>>,
    /** Строки, которые нужно выделить: разминочные подходы. */
    val highlightRows: Set<Int>,
    /** Ширина каждой колонки в dp, в том же порядке, что и `headers`. */
    val columnWidths: List<Float>,
    /** Колонки с числами: их содержимое выравнивается по правому краю. */
    val numericColumns: Set<Int>,
)

/**
 * Раскладка таблицы предпросмотра отчёта.
 *
 * Ширина колонки считается по самой длинной ячейке и ограничена с двух сторон:
 * колонка «Повторы» не растянется на пол-экрана из-за одного числа, а длинная заметка
 * не вытолкнет остальные колонки за пределы прокрутки. Даты печатаются как «05.12»:
 * год в отчёте за период не нужен, а колонка даты сужается почти вдвое.
 *
 * Всё это чистые функции без Compose, поэтому раскладка проверяется тестами без Android.
 */
object PreviewLayout {

    /** Средняя ширина символа при 12 sp: по ней оценивается ширина колонки. */
    const val CHAR_DP = 6.5f

    /** Отступы внутри ячейки: слева и справа по 8 dp. */
    const val CELL_PADDING_DP = 16f

    /** Уже этой ширины колонка не читается: «Серия» из одного числа всё равно должна влезть. */
    const val MIN_COLUMN_DP = 52f

    /** Дальше колонка не растёт: остальное покажет перенос на две строки. */
    const val MAX_COLUMN_DP = 200f

    /** Сколько строк видно без раскрытия: месяц с сотней строк иначе не пролистать. */
    const val COLLAPSED_ROWS = 8

    fun prepare(table: ExportTable): PreviewTable {
        val headers = table.headers
        // Строка короче шапки дополняется пустыми ячейками, длиннее — обрезается:
        // иначе сетка разъезжается по числу колонок.
        val rows = table.rows.map { row ->
            List(headers.size) { index ->
                val value = row.getOrElse(index) { "" }
                if (index == 0) compactDate(value) else value
            }
        }
        return PreviewTable(
            headers = headers,
            rows = rows,
            highlightRows = table.highlightRows.filter { it in rows.indices }.toSet(),
            columnWidths = headers.indices.map { index -> columnWidth(index, headers[index], rows) },
            // Числа ищутся в исходных значениях: «05.12» после сокращения выглядит
            // как дробь, и колонка даты иначе уехала бы к правому краю.
            numericColumns = numericColumns(headers, table.rows),
        )
    }

    /** Сколько строк таблицы рисуется сейчас. */
    fun visibleRows(total: Int, expanded: Boolean): Int =
        if (expanded) total else total.coerceAtMost(COLLAPSED_ROWS)

    /**
     * Ширины на всю доступную ширину: узкая таблица из пяти колонок не должна липнуть
     * к левому краю на планшете. Широкая таблица не сжимается — её прокручивают,
     * поэтому возвращается исходный список.
     */
    fun stretchedWidths(widths: List<Float>, availableDp: Float): List<Float> {
        val sum = widths.sum()
        if (sum <= 0f || !availableDp.isFinite() || availableDp <= sum) return widths
        val extra = availableDp - sum
        return widths.map { it + extra * (it / sum) }
    }

    /** «2026-12-05» -> «05.12». Неразобранную строку оставляем как есть. */
    fun compactDate(value: String): String {
        val date = Dates.parseOrNull(value) ?: return value
        val day = date.dayOfMonth.toString().padStart(2, '0')
        val month = date.monthValue.toString().padStart(2, '0')
        return "$day.$month"
    }

    private fun columnWidth(index: Int, header: String, rows: List<List<String>>): Float {
        val longest = maxOf(
            header.length,
            rows.maxOfOrNull { row -> row.getOrElse(index) { "" }.length } ?: 0,
        )
        return (longest * CHAR_DP + CELL_PADDING_DP)
            .coerceIn(MIN_COLUMN_DP, MAX_COLUMN_DP)
    }

    /**
     * Колонка считается числовой, если в ней есть хотя бы одно значение и все
     * заполненные значения — числа. Пустые ячейки пропускаются: незаполненный вес
     * в одной строке не делает колонку текстовой.
     */
    private fun numericColumns(headers: List<String>, rows: List<List<String>>): Set<Int> =
        headers.indices.filterTo(HashSet()) { index ->
            val values = rows.mapNotNull { row -> row.getOrNull(index)?.takeIf { it.isNotBlank() } }
            values.isNotEmpty() && values.all { Xlsx.numericValue(it) != null }
        }
}
