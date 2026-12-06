package com.example.dnevniktrenirovok

import com.example.dnevniktrenirovok.data.SetKinds
import com.example.dnevniktrenirovok.util.Dates
import com.example.dnevniktrenirovok.util.Export
import com.example.dnevniktrenirovok.util.ExportRow
import com.example.dnevniktrenirovok.util.ExportTable
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExportTest {

    private val row = ExportRow(
        date = LocalDate.of(2026, 12, 5),
        time = "18:30",
        status = "Выполнена",
        workout = "Верх тела",
        durationMin = 60.0,
        exercise = "Жим лёжа",
        kind = "Силовое",
        setIndex = 2,
        reps = 8,
        weightKg = 82.5,
        restMin = 1.5,
        note = "без боли в плече",
    )

    @Test
    fun `CSV секции начинается с заголовка и содержит значения`() {
        val csv = Export.tablesToCsv(listOf(Export.workoutTable(listOf(row))))
        val lines = csv.trim().split("\r\n")
        assertEquals(3, lines.size)
        assertEquals("Тренировки", lines[0])
        assertTrue(lines[1].startsWith("Дата;Время;Статус"))
        assertTrue(lines[1].contains("Отдых, мин"))
        assertTrue(lines[1].contains("Время, мин"))
        assertTrue(lines[1].contains("Тип подхода"))
        assertTrue(lines[1].contains("Кол-во"))
        assertTrue(lines[2].startsWith("2026-12-05;18:30;Выполнена;Верх тела;60;Жим лёжа"))
        assertTrue(lines[2].contains("1,5"))
        assertTrue(lines[2].endsWith(";без боли в плече"))
    }

    @Test
    fun `время подхода выгружается в минутах`() {
        val withTime = row.copy(timeMin = 30.0, restMin = 2.0)
        val row1 = Export.workoutTable(listOf(withTime)).rows.single()
        assertEquals("30", row1[14])
        assertEquals("2", row1[15])
        val quarter = Export.workoutTable(listOf(row.copy(timeMin = 0.75))).rows.single()
        assertEquals("0,75", quarter[14])
    }

    @Test
    fun `разминочный подход помечен и выделен, рабочий нет`() {
        val warmup = row.copy(setIndex = 1, setKind = SetKinds.WARMUP)
        val working = row.copy(setIndex = 2)
        val table = Export.workoutTable(listOf(warmup, working))

        assertEquals(setOf(0), table.highlightRows)
        assertEquals("Разминочный", table.rows[0][8])
        assertEquals("1", table.rows[0][7])
        assertEquals("Рабочий", table.rows[1][8])
        // Номер подхода — порядковый номер строки, без диапазонов.
        assertEquals("2", table.rows[1][7])
        assertEquals("8", table.rows[1][11])
    }

    @Test
    fun `кол-во занимает диапазон номеров и не размножает строки`() {
        val repeated = row.copy(setIndex = 1, repeatCount = 3)
        val table = Export.workoutTable(listOf(repeated))
        assertEquals(1, table.rows.size)
        val cells = table.rows.single()
        assertEquals("1–3", cells[7])
        assertEquals("3", cells[10])
        assertEquals("8", cells[11])
        assertEquals("82,5", cells[12])
    }

    @Test
    fun `кол-во из одного повтора не печатается`() {
        val single = Export.workoutTable(listOf(row.copy(repeatCount = 1))).rows.single()
        // Пустая ячейка честнее единицы: кол-во нужно только для групп.
        assertEquals("", single[10])
    }

    @Test
    fun `диапазон номеров считается по кол-ву`() {
        assertEquals("4", Export.setRange(4, 1))
        assertEquals("4–6", Export.setRange(4, 3))
        assertEquals("1–2", Export.setRange(1, 2))
        assertEquals("", Export.setRange(null, 3))
    }

    @Test
    fun `отметка выполнения идёт отдельной колонкой`() {
        val done = row.copy(setIndex = 1, setDone = true)
        val notDone = row.copy(setIndex = 2, reps = 10)
        val table = Export.workoutTable(listOf(done, notDone))

        assertTrue(Export.workoutHeaders.contains("Выполнено"))
        assertEquals("Выполнено", Export.workoutHeaders[9])
        assertEquals("да", table.rows[0][9])
        // Невыполненный подход оставляет ячейку пустой: «нет» в каждой строке — шум.
        assertEquals("", table.rows[1][9])
        // Отметка упражнения без подходов тоже попадает в колонку.
        val exerciseOnly = ExportRow(date = row.date, exercise = "Планка", setDone = true)
        assertEquals("да", Export.workoutTable(listOf(exerciseOnly)).rows.single()[9])
    }

    @Test
    fun `несколько секций разделены пустой строкой`() {
        val workouts = Export.workoutTable(listOf(row))
        val nutrition = ExportTable(
            title = "Питание",
            headers = Export.nutritionHeaders,
            rows = listOf(listOf("2026-12-05", "", "Обед", "Рис", "250", "233", "6", "1", "50")),
        )
        val measurements = ExportTable(
            title = "Замеры",
            headers = Export.measurementHeaders,
            rows = listOf(listOf("2026-12-05", "180", "82,5")),
        )
        val csv = Export.tablesToCsv(listOf(workouts, nutrition, measurements))
        val lines = csv.split("\r\n")
        assertTrue(lines.contains("Питание"))
        assertTrue(lines.contains("Замеры"))
        assertTrue(lines.any { it.startsWith("Дата;Рост, см;Вес, кг") })
        assertTrue(csv.contains("\r\n\r\nЗамеры\r\n"))
    }

    @Test
    fun `пустая секция не остаётся без пояснения`() {
        val csv = Export.tablesToCsv(listOf(Export.workoutTable(emptyList())))
        assertTrue(csv.contains("нет записей"))
    }

    @Test
    fun `экранирование спецсимволов CSV`() {
        assertEquals("plain", Export.escape("plain"))
        assertEquals("\"a;b\"", Export.escape("a;b"))
        assertEquals("\"a\"\"b\"", Export.escape("a\"b"))
        assertEquals("\"a\nb\"", Export.escape("a\nb"))
    }

    @Test
    fun `пустая тренировка попадает в выгрузку одной строкой`() {
        val empty = ExportRow(date = LocalDate.of(2026, 12, 6))
        val csv = Export.tablesToCsv(listOf(Export.workoutTable(listOf(empty))))
        assertTrue(csv.contains("2026-12-06"))
    }

    @Test
    fun `сетка месяца начинается с понедельника`() {
        val cells = Dates.monthCells(YearMonth.of(2026, 12))
        assertEquals(0, cells.size % 7)
        assertNull(cells[0])
        assertEquals(LocalDate.of(2026, 12, 1), cells[1])
    }

    @Test
    fun `русские подписи даты`() {
        assertEquals("Декабрь 2026", Dates.monthTitle(YearMonth.of(2026, 12)))
        assertEquals("5 декабря 2026", Dates.full(LocalDate.of(2026, 12, 5)))
        assertEquals("5 декабря", Dates.short(LocalDate.of(2026, 12, 5)))
        assertEquals("2026-12-05", Dates.iso(LocalDate.of(2026, 12, 5)))
        assertEquals(LocalDate.of(2026, 12, 5), Dates.parseOrNull("2026-12-05"))
        assertNull(Dates.parseOrNull("не дата"))
        assertEquals(LocalDate.of(2026, 11, 30), Dates.startOfWeek(LocalDate.of(2026, 12, 5)))
    }
}
