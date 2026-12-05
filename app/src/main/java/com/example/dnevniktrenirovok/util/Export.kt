package com.example.dnevniktrenirovok.util

import java.time.LocalDate
import java.util.Locale

/**
 * Одна строка таблицы тренировок. Таблица плоская: тренировка, упражнение и подход
 * идут отдельными строками, поэтому её одинаково удобно читать и в чате, и в Excel.
 */
data class ExportRow(
    val date: LocalDate,
    val time: String? = null,
    val status: String? = null,
    val workout: String? = null,
    val durationMin: Double? = null,
    val exercise: String? = null,
    val kind: String? = null,
    val setIndex: Int? = null,
    val reps: Int? = null,
    val weightKg: Double? = null,
    val distanceM: Double? = null,
    val timeMin: Double? = null,
    val restMin: Double? = null,
    val note: String? = null,
)

/**
 * Готовая таблица выгрузки: заголовок секции, названия колонок и уже отформатированные
 * строки. Один и тот же объект уходит и в CSV, и в документ Word.
 */
data class ExportTable(
    val title: String,
    val headers: List<String>,
    val rows: List<List<String>>,
) {
    val isEmpty: Boolean get() = rows.isEmpty()
}

object Export {

    const val CSV_DELIMITER = ';'

    val workoutHeaders: List<String> = listOf(
        "Дата", "Время", "Статус", "Тренировка", "Мин", "Упражнение", "Тип",
        "Подход", "Повторы", "Вес, кг", "Дистанция, м", "Время, мин", "Отдых, мин", "Заметка",
    )

    val nutritionHeaders: List<String> = listOf(
        "Дата", "Время", "Приём", "Продукт", "Граммы", "Ккал",
        "Белки, г", "Жиры, г", "Углеводы, г",
    )

    val measurementHeaders: List<String> = listOf(
        "Дата", "Рост, см", "Вес, кг", "Шея", "Грудь", "Талия", "Живот", "Таз",
        "Плечо расслабленное", "Плечо напряжённое", "Предплечье", "Запястье",
        "Бедро", "Голень", "Щиколотка", "Заметка",
    )

    /** Таблица тренировок; дата в CSV идёт в ISO, в текстовой версии — день и месяц. */
    fun workoutTable(rows: List<ExportRow>, title: String = "Тренировки"): ExportTable =
        ExportTable(
            title = title,
            headers = workoutHeaders,
            rows = rows.map { it.cells(isoDate = true) },
        )

    /**
     * CSV из нескольких секций: заголовок секции, шапка, строки, пустая строка.
     * Excel покажет всё одним листом, но блоки не перемешаются.
     */
    fun tablesToCsv(tables: List<ExportTable>): String {
        val builder = StringBuilder()
        tables.forEachIndexed { index, table ->
            if (index > 0) builder.append("\r\n")
            builder.append(escape(table.title)).append("\r\n")
            builder.append(table.headers.joinToString(CSV_DELIMITER.toString()) { escape(it) }).append("\r\n")
            if (table.rows.isEmpty()) {
                builder.append(escape("нет записей")).append("\r\n")
            } else {
                for (row in table.rows) {
                    builder.append(row.joinToString(CSV_DELIMITER.toString()) { escape(it) }).append("\r\n")
                }
            }
        }
        return builder.toString()
    }

    /** Таблица с выравниванием по ширине колонок — читается в мессенджерах как есть. */
    fun tableToText(table: ExportTable, header: List<String> = table.headers): String {
        val widths = IntArray(header.size) { index ->
            maxOf(
                header[index].length,
                table.rows.maxOfOrNull { row -> row.getOrElse(index) { "" }.length } ?: 0,
            )
        }
        val builder = StringBuilder()
        builder.append(header.mapIndexed { index, cell -> pad(cell, widths[index]) }.joinToString(" | ").trimEnd())
        builder.append('\n')
        builder.append(widths.joinToString("-+-") { "-".repeat(it) })
        builder.append('\n')
        for (row in table.rows) {
            builder.append(row.mapIndexed { index, cell -> pad(cell, widths[index]) }.joinToString(" | ").trimEnd())
            builder.append('\n')
        }
        return builder.toString()
    }

    /** Текстовая версия строк тренировок: дата печатается как ДД.ММ. */
    fun rowsToText(rows: List<ExportRow>): String {
        val cells = rows.map { it.cells(isoDate = false) }
        return tableToText(ExportTable("Тренировки", workoutHeaders, cells))
    }

    fun escape(value: String): String {
        val needsQuotes = value.any { it == CSV_DELIMITER || it == '"' || it == '\n' || it == '\r' }
        if (!needsQuotes) return value
        return "\"" + value.replace("\"", "\"\"") + "\""
    }

    private fun pad(value: String, width: Int): String = value.padEnd(width)

    private fun ExportRow.cells(isoDate: Boolean): List<String> {
        val dateText = if (isoDate) {
            Dates.iso(date)
        } else {
            String.format(Locale.US, "%02d.%02d", date.dayOfMonth, date.monthValue)
        }
        return listOf(
            dateText,
            time.orEmpty(),
            status.orEmpty(),
            workout.orEmpty(),
            Numbers.format(durationMin, 2).orEmpty(),
            exercise.orEmpty(),
            kind.orEmpty(),
            setIndex?.toString().orEmpty(),
            reps?.toString().orEmpty(),
            Numbers.format(weightKg, 2).orEmpty(),
            Numbers.format(distanceM, 1).orEmpty(),
            Numbers.format(timeMin, 2).orEmpty(),
            Numbers.format(restMin, 2).orEmpty(),
            note.orEmpty(),
        )
    }
}
