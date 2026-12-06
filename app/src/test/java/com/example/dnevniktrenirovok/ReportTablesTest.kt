package com.example.dnevniktrenirovok

import com.example.dnevniktrenirovok.data.Meal
import com.example.dnevniktrenirovok.data.Measurement
import com.example.dnevniktrenirovok.util.Export
import com.example.dnevniktrenirovok.util.ReportTables
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Таблицы питания и замеров: состав колонок, форматирование и поведение пустых секций. */
class ReportTablesTest {

    private val measurement = Measurement(
        athleteId = 1,
        date = "2026-12-05",
        heightCm = 180.0,
        weightKg = 82.5,
        neckCm = 40.0,
        chestCm = 104.0,
        waistCm = 82.0,
        bicepsFlexedCm = 38.5,
        ankleCm = 23.0,
    )

    private val meal = Meal(
        athleteId = 1,
        date = "2026-12-05",
        time = "14:00",
        mealType = "LUNCH",
        name = "Рис с курицей",
        grams = 400.0,
        proteinG = 42.0,
        fatG = 14.0,
        carbsG = 76.0,
    )

    @Test
    fun `замеры попадают в таблицу с датой и обхватами`() {
        val table = ReportTables.measurements(listOf(measurement))
        assertEquals("Замеры", table.title)
        assertEquals(Export.measurementHeaders, table.headers)
        assertEquals(1, table.rows.size)
        val row = table.rows.single()
        assertEquals(Export.measurementHeaders.size, row.size)
        assertEquals("2026-12-05", row[0])
        assertEquals("180", row[1])
        assertEquals("82,5", row[2])
        assertEquals("40", row[3])
        assertEquals("104", row[4])
        assertEquals("82", row[5])
        assertEquals("38,5", row[9])
        assertEquals("23", row[14])
    }

    @Test
    fun `питание считается в калориях из БЖУ и подписано по-русски`() {
        val table = ReportTables.nutrition(listOf(meal))
        val row = table.rows.single()
        assertEquals("Питание", table.title)
        assertEquals("2026-12-05", row[0])
        assertEquals("14:00", row[1])
        assertEquals("Обед", row[2])
        assertEquals("Рис с курицей", row[3])
        assertEquals("400", row[4])
        // 42*4 + 14*9 + 76*4 = 168 + 126 + 304
        assertEquals("598", row[5])
        assertEquals("42", row[6])
        assertEquals("14", row[7])
        assertEquals("76", row[8])
    }

    @Test
    fun `пустая секция остаётся в отчёте с пояснением`() {
        val empty = ReportTables.measurements(emptyList())
        assertTrue(empty.isEmpty)
        assertEquals(Export.measurementHeaders, empty.headers)

        val csv = Export.tablesToCsv(listOf(ReportTables.measurements(emptyList())))
        assertTrue(csv.contains("Замеры"))
        assertTrue(csv.contains("нет записей"))
    }

    @Test
    fun `замеры сортируются по дате`() {
        val later = measurement.copy(id = 2, date = "2026-12-07", weightKg = 81.0)
        val table = ReportTables.measurements(listOf(later, measurement))
        assertEquals(listOf("2026-12-05", "2026-12-07"), table.rows.map { it[0] })
    }

    @Test
    fun `итоги питания сводятся по дням`() {
        val second = meal.copy(id = 2, date = "2026-12-06", name = "Овсянка", proteinG = 10.0, fatG = 5.0, carbsG = 40.0)
        val table = ReportTables.nutritionTotals(listOf(meal, second))
        assertEquals("Итоги питания", table.title)
        assertEquals(Export.totalsHeaders, table.headers)
        assertEquals(2, table.rows.size)

        val first = table.rows[0]
        assertEquals("2026-12-05", first[0])
        assertEquals("598", first[1])
        assertEquals("42", first[2])
        assertEquals("14", first[3])
        assertEquals("76", first[4])

        // 10*4 + 5*9 + 40*4 = 245
        assertEquals("245", table.rows[1][1])
    }

    @Test
    fun `пустые итоги питания не рисуют строк`() {
        assertTrue(ReportTables.nutritionTotals(emptyList()).isEmpty)
    }

    @Test
    fun `замер без даты попадает в таблицу как есть`() {
        val broken = measurement.copy(date = "не дата")
        val table = ReportTables.measurements(listOf(broken))
        assertEquals("не дата", table.rows.single()[0])
    }
}
