package com.example.dnevniktrenirovok.util

import com.example.dnevniktrenirovok.data.SetKinds
import java.time.LocalDate

/**
 * Одна строка таблицы тренировок. Таблица плоская: тренировка, упражнение и подход
 * идут отдельными строками, поэтому её одинаково удобно читать и в чате, и в Excel.
 *
 * Один подход — одна строка: [setIndex] — его номер внутри упражнения.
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
    /** WARMUP или пусто: от этого зависит выделение строки в таблицах. */
    val setKind: String? = null,
    /** Подход отмечен выполненным; у строки без подходов — отметка упражнения. */
    val setDone: Boolean = false,
    /** Сколько одинаковых подходов закрывает строка: кол-во из трёх даёт три подхода. */
    val repeatCount: Int = 1,
    val reps: Int? = null,
    val weightKg: Double? = null,
    val distanceM: Double? = null,
    val timeMin: Double? = null,
    val restMin: Double? = null,
    val note: String? = null,
)

/**
 * Готовая таблица выгрузки: заголовок секции, названия колонок и уже отформатированные
 * строки. Один и тот же объект уходит в CSV, в книгу Excel и в документ Word.
 *
 * [highlightRows] — номера строк (с нуля, без учёта шапки), которые нужно выделить:
 * так разминочные подходы видно в таблице, и их можно скрыть автофильтром.
 */
data class ExportTable(
    val title: String,
    val headers: List<String>,
    val rows: List<List<String>>,
    val highlightRows: Set<Int> = emptySet(),
) {
    val isEmpty: Boolean get() = rows.isEmpty()
}

object Export {

    const val CSV_DELIMITER = ';'

    val workoutHeaders: List<String> = listOf(
        "Дата", "Время", "Статус", "Тренировка", "Мин", "Упражнение", "Тип",
        "Подход", "Тип подхода", "Выполнено", "Кол-во", "Повторы", "Вес, кг",
        "Дистанция, м", "Время, мин", "Отдых, мин", "Заметка",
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

    val totalsHeaders: List<String> = listOf(
        "Дата", "Ккал", "Белки, г", "Жиры, г", "Углеводы, г",
    )

    /** Таблица тренировок; дата в CSV идёт в ISO, в текстовой версии — день и месяц. */
    fun workoutTable(rows: List<ExportRow>, title: String = "Тренировки"): ExportTable =
        ExportTable(
            title = title,
            headers = workoutHeaders,
            rows = rows.map { it.cells() },
            highlightRows = rows.mapIndexedNotNull { index, row ->
                if (SetKinds.isWarmup(row.setKind)) index else null
            }.toSet(),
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

    /** Экранирование ячейки для CSV: кавычки удваиваются, разделитель берётся в кавычки. */
    fun escape(value: String): String {
        val needsQuotes = value.any { it == CSV_DELIMITER || it == '"' || it == '\n' || it == '\r' }
        if (!needsQuotes) return value
        return "\"" + value.replace("\"", "\"\"") + "\""
    }

    /** «1–3» для кол-ва из трёх: видно, какие номера подходов закрывает строка. */
    fun setRange(first: Int?, count: Int): String {
        if (first == null) return ""
        val repeats = count.coerceAtLeast(1)
        return if (repeats > 1) "$first–${first + repeats - 1}" else first.toString()
    }

    /** Ячейки строки таблицы. Дата печатается в ISO: так строка сортируется в CSV и Excel. */
    private fun ExportRow.cells(): List<String> = listOf(
        Dates.iso(date),
        time.orEmpty(),
        status.orEmpty(),
        workout.orEmpty(),
        Numbers.format(durationMin, 2).orEmpty(),
        exercise.orEmpty(),
        kind.orEmpty(),
        setRange(setIndex, repeatCount),
        if (setIndex == null) "" else SetKinds.label(setKind),
        // Отметка выполнения: «да» вместо галочки, чтобы колонка читалась в CSV и Excel.
        if (setDone) "да" else "",
        // Кол-во пишется только когда повторов больше одного: единицы — шум в таблице.
        if (repeatCount > 1) repeatCount.toString() else "",
        reps?.toString().orEmpty(),
        Numbers.format(weightKg, 2).orEmpty(),
        Numbers.format(distanceM, 1).orEmpty(),
        Numbers.format(timeMin, 2).orEmpty(),
        Numbers.format(restMin, 2).orEmpty(),
        note.orEmpty(),
    )
}
