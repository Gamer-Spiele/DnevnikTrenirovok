package com.example.dnevniktrenirovok

import com.example.dnevniktrenirovok.util.Export
import com.example.dnevniktrenirovok.util.ExportTable
import com.example.dnevniktrenirovok.util.PreviewLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Раскладка предпросмотра: сокращение дат, ширины колонок, числовые колонки
 * и потолок видимых строк. Ничего из этого не должно требовать Android.
 */
class PreviewLayoutTest {

    @Test
    fun `дата печатается без года, неразобранная строка остаётся как есть`() {
        assertEquals("05.12", PreviewLayout.compactDate("2026-12-05"))
        assertEquals("01.01", PreviewLayout.compactDate("2027-01-01"))
        assertEquals("не дата", PreviewLayout.compactDate("не дата"))
        assertEquals("", PreviewLayout.compactDate(""))
    }

    @Test
    fun `ширина колонки растёт по длинной ячейке и упирается в пределы`() {
        val table = ExportTable(
            title = "Тренировки",
            headers = listOf("Дата", "Упражнение", "Заметка"),
            rows = listOf(
                listOf("2026-12-05", "Жим лёжа", "коротко"),
                listOf("2026-12-06", "Приседания со штангой", "о".repeat(200)),
            ),
        )
        val preview = PreviewLayout.prepare(table)

        // Дата сжата до «05.12»: колонка не шире минимума.
        assertEquals(PreviewLayout.MIN_COLUMN_DP, preview.columnWidths[0], 0.01f)
        // Средняя колонка шире минимума, но в пределы вписана.
        assertTrue(preview.columnWidths[1] > PreviewLayout.MIN_COLUMN_DP)
        assertTrue(preview.columnWidths[1] < PreviewLayout.MAX_COLUMN_DP)
        // Длинная заметка не выталкивает остальные колонки за экран.
        assertEquals(PreviewLayout.MAX_COLUMN_DP, preview.columnWidths[2], 0.01f)
    }

    @Test
    fun `числовые колонки помечаются, дата и текст остаются текстовыми`() {
        val table = ExportTable(
            title = "Тренировки",
            headers = listOf("Дата", "Повторы", "Вес, кг", "Упражнение"),
            rows = listOf(
                listOf("2026-12-05", "8", "82,5", "Жим лёжа"),
                listOf("2026-12-06", "", "", "Тяга блока"),
            ),
        )
        val preview = PreviewLayout.prepare(table)

        // Пустая ячейка не делает колонку текстовой, а сокращённая дата — числовой.
        assertEquals(setOf(1, 2), preview.numericColumns)
        assertFalse(0 in preview.numericColumns)
        assertFalse(3 in preview.numericColumns)
    }

    @Test
    fun `без раскрытия видно восемь строк, с раскрытием все`() {
        assertEquals(8, PreviewLayout.visibleRows(120, expanded = false))
        assertEquals(5, PreviewLayout.visibleRows(5, expanded = false))
        assertEquals(120, PreviewLayout.visibleRows(120, expanded = true))
        assertEquals(0, PreviewLayout.visibleRows(0, expanded = false))
    }

    @Test
    fun `пустая таблица сохраняет шапку и не даёт строк`() {
        val preview = PreviewLayout.prepare(Export.workoutTable(emptyList()))

        assertTrue(preview.rows.isEmpty())
        assertEquals(Export.workoutHeaders, preview.headers)
        // Колонки есть у пустой секции тоже: заголовок «нет записей» их не заменяет.
        assertEquals(Export.workoutHeaders.size, preview.columnWidths.size)
    }

    @Test
    fun `номера разминочных строк отбрасываются, если строки нет`() {
        val table = ExportTable(
            title = "Тренировки",
            headers = listOf("Подход"),
            rows = listOf(listOf("1"), listOf("2")),
            highlightRows = setOf(1, 5),
        )

        assertEquals(setOf(1), PreviewLayout.prepare(table).highlightRows)
    }

    @Test
    fun `узкая таблица растягивается на всю ширину, широкая не сжимается`() {
        val widths = listOf(52f, 104f)
        val stretched = PreviewLayout.stretchedWidths(widths, 400f)

        assertEquals(400f, stretched.sum(), 0.01f)
        // Пропорции колонок сохраняются: широкая колонка получает больше прибавки.
        assertEquals(
            widths[0] / widths[1],
            stretched[0] / stretched[1],
            0.01f,
        )
        // Широкая таблица прокручивается, а не ужимается до экрана.
        assertEquals(widths, PreviewLayout.stretchedWidths(widths, 100f))
        assertEquals(widths, PreviewLayout.stretchedWidths(widths, Float.POSITIVE_INFINITY))
    }

    @Test
    fun `строка короче шапки дополняется пустыми ячейками`() {
        val table = ExportTable(
            title = "Замеры",
            headers = listOf("Дата", "Вес, кг", "Заметка"),
            rows = listOf(listOf("2026-12-05", "82,5")),
        )

        assertEquals(listOf("05.12", "82,5", ""), PreviewLayout.prepare(table).rows.single())
    }
}
