package com.example.dnevniktrenirovok.util

import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

/**
 * Работа с датами. В базе дата хранится строкой ISO (2026-12-05):
 * так она сортируется лексикографически и сравнивается диапазоном.
 */
object Dates {

    private val monthsNominative = listOf(
        "январь", "февраль", "март", "апрель", "май", "июнь",
        "июль", "август", "сентябрь", "октябрь", "ноябрь", "декабрь",
    )

    private val monthsGenitive = listOf(
        "января", "февраля", "марта", "апреля", "мая", "июня",
        "июля", "августа", "сентября", "октября", "ноября", "декабря",
    )

    private val weekdaysShort = listOf("пн", "вт", "ср", "чт", "пт", "сб", "вс")

    fun iso(date: LocalDate): String = date.toString()

    fun parse(iso: String): LocalDate = LocalDate.parse(iso)

    fun parseOrNull(iso: String?): LocalDate? =
        if (iso.isNullOrBlank()) null else runCatching { LocalDate.parse(iso) }.getOrNull()

    fun monthTitle(month: YearMonth): String =
        monthsNominative[month.monthValue - 1].replaceFirstChar { it.uppercase() } + " " + month.year

    /** Например «5 декабря 2026». */
    fun full(date: LocalDate): String =
        "${date.dayOfMonth} ${monthsGenitive[date.monthValue - 1]} ${date.year}"

    /** Например «5 декабря». */
    fun short(date: LocalDate): String =
        "${date.dayOfMonth} ${monthsGenitive[date.monthValue - 1]}"

    fun weekdayShort(date: LocalDate): String = weekdaysShort[date.dayOfWeek.value - 1]

    fun weekdayFull(date: LocalDate): String =
        date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.forLanguageTag("ru-RU"))

    /** Понедельник текущей недели. */
    fun startOfWeek(date: LocalDate): LocalDate = date.minusDays((date.dayOfWeek.value - 1).toLong())

    fun startOfMonth(date: LocalDate): LocalDate = date.withDayOfMonth(1)

    fun endOfMonth(date: LocalDate): LocalDate = date.withDayOfMonth(date.lengthOfMonth())

    /** Сетка месяца: только дни от понедельника до воскресенья, без дней соседних месяцев. */
    fun monthCells(month: YearMonth): List<LocalDate?> {
        val first = month.atDay(1)
        val lead = first.dayOfWeek.value - 1
        val cells = ArrayList<LocalDate?>(42)
        repeat(lead) { cells.add(null) }
        for (day in 1..month.lengthOfMonth()) {
            cells.add(month.atDay(day))
        }
        while (cells.size % 7 != 0) cells.add(null)
        return cells
    }
}
