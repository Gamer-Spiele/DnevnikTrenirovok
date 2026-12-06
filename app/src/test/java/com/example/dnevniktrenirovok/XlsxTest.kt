package com.example.dnevniktrenirovok

import com.example.dnevniktrenirovok.data.SetKinds
import com.example.dnevniktrenirovok.util.Export
import com.example.dnevniktrenirovok.util.ExportRow
import com.example.dnevniktrenirovok.util.ExportTable
import com.example.dnevniktrenirovok.util.Xlsx
import java.io.ByteArrayInputStream
import java.time.LocalDate
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Книга Excel: части пакета, ширины колонок, числа и согласованность связей. */
class XlsxTest {

    private val workoutTable = ExportTable(
        title = "Тренировки",
        headers = Export.workoutHeaders,
        rows = listOf(
            listOf(
                "2026-12-05", "18:30", "Выполнена", "Верх тела", "60", "Жим лёжа", "Силовое",
                "1–3", "Рабочий", "да", "3", "8", "82,5", "", "1,5", "", "",
            ),
            listOf(
                "2026-12-05", "18:30", "Выполнена", "Верх тела", "60", "Тяга блока", "Силовое",
                "1", "Рабочий", "", "", "12", "60", "", "", "", "",
            ),
        ),
    )

    private val nutritionTable = ExportTable(
        title = "Питание",
        headers = Export.nutritionHeaders,
        rows = listOf(listOf("2026-12-05", "", "Обед", "Рис", "250", "233", "6", "1", "50")),
    )

    private fun unzip(bytes: ByteArray): Map<String, ByteArray> {
        val entries = LinkedHashMap<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                entries[entry.name] = zip.readBytes()
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
        return entries
    }

    private fun text(files: Map<String, ByteArray>, name: String): String =
        files.getValue(name).toString(Charsets.UTF_8)

    private fun parse(xml: ByteArray) {
        val factory = DocumentBuilderFactory.newInstance()
        factory.isNamespaceAware = true
        factory.newDocumentBuilder().parse(ByteArrayInputStream(xml))
    }

    @Test
    fun `книга содержит обязательные части пакета`() {
        val files = unzip(Xlsx.build(listOf(workoutTable, nutritionTable)))
        assertTrue(files.containsKey("[Content_Types].xml"))
        assertTrue(files.containsKey("_rels/.rels"))
        assertTrue(files.containsKey("xl/workbook.xml"))
        assertTrue(files.containsKey("xl/_rels/workbook.xml.rels"))
        assertTrue(files.containsKey("xl/styles.xml"))
        assertTrue(files.containsKey("xl/worksheets/sheet1.xml"))
        assertTrue(files.containsKey("xl/worksheets/sheet2.xml"))
        assertFalse(files.containsKey("xl/worksheets/sheet3.xml"))
    }

    @Test
    fun `все части книги это корректный XML`() {
        val files = unzip(Xlsx.build(listOf(workoutTable, nutritionTable)))
        files.filterKeys { it.endsWith(".xml") || it.endsWith(".rels") }
            .forEach { (name, bytes) -> parse(bytes) }
    }

    @Test
    fun `каждая секция становится отдельным листом`() {
        val files = unzip(Xlsx.build(listOf(workoutTable, nutritionTable)))
        val workbook = text(files, "xl/workbook.xml")
        assertTrue(workbook.contains("name=\"Тренировки\""))
        assertTrue(workbook.contains("name=\"Питание\""))
        assertTrue(workbook.contains("sheetId=\"2\""))
    }

    @Test
    fun `комментарий становится отдельным листом и не попадает в таблицу`() {
        val note = "Плечо берегли, вес не догоняли.\n\n2026"
        val files = unzip(Xlsx.build(listOf(workoutTable), note))
        val workbook = text(files, "xl/workbook.xml")
        assertTrue(workbook.contains("name=\"Комментарий\""))

        val noteSheet = text(files, "xl/worksheets/sheet2.xml")
        assertTrue(noteSheet.contains("Плечо берегли, вес не догоняли."))
        // Строка «2026» остаётся текстом: в комментарии числа не складывают.
        assertTrue(noteSheet.contains("t=\"inlineStr\"><is><t xml:space=\"preserve\">2026"))

        val workoutSheet = text(files, "xl/worksheets/sheet1.xml")
        assertFalse(workoutSheet.contains("Плечо берегли"))
    }

    @Test
    fun `без комментария лишний лист не создаётся`() {
        val files = unzip(Xlsx.build(listOf(workoutTable), "   \n\n "))
        assertFalse(files.containsKey("xl/worksheets/sheet2.xml"))
        assertFalse(text(files, "xl/workbook.xml").contains("Комментарий"))
    }

    @Test
    fun `разминочная строка залита, рабочая остаётся обычной`() {
        val warmup = ExportRow(
            date = LocalDate.of(2026, 12, 5),
            exercise = "Жим лёжа",
            setIndex = 1,
            setKind = SetKinds.WARMUP,
            reps = 12,
            weightKg = 40.0,
        )
        val working = ExportRow(
            date = LocalDate.of(2026, 12, 5),
            exercise = "Жим лёжа",
            setIndex = 2,
            reps = 8,
            weightKg = 82.5,
        )
        val sheet = text(
            unzip(Xlsx.build(listOf(Export.workoutTable(listOf(warmup, working))))),
            "xl/worksheets/sheet1.xml",
        )
        val rows = Regex("<row r=\"\\d+\">.*?</row>", RegexOption.DOT_MATCHES_ALL)
            .findAll(sheet).map { it.value }.toList()
        assertEquals(3, rows.size)
        assertTrue("шапка", rows[0].contains("s=\"1\""))
        assertTrue("разминка", rows[1].contains("s=\"3\""))
        assertFalse("рабочий без заливки", rows[2].contains("s=\"3\""))
        assertTrue("рабочий обычный", rows[2].contains("s=\"2\""))

        val styles = text(unzip(Xlsx.build(listOf(workoutTable))), "xl/styles.xml")
        assertTrue("нет заливки разминки", styles.contains("FFEFF6E9"))
    }

    @Test
    fun `ширина колонки считается по содержимому`() {
        assertEquals(
            12.0,
            Xlsx.columnWidth("Дата", listOf("2026-12-05", "2026-12-31")),
            0.0,
        )
        // Длинная заметка расширяет колонку, но не бесконечно.
        assertTrue(Xlsx.columnWidth("x", listOf("a".repeat(200))) <= 60.0)
        // Короткая колонка не сжимается ниже минимума.
        assertEquals(6.0, Xlsx.columnWidth("a", emptyList()), 0.0)
    }

    @Test
    fun `ширины попадают в лист как customWidth и bestFit`() {
        val sheet = text(unzip(Xlsx.build(listOf(workoutTable))), "xl/worksheets/sheet1.xml")
        assertTrue(sheet.contains("customWidth=\"1\" bestFit=\"1\""))
        assertTrue(Regex("<col min=\"1\" max=\"\\d+\" width=\"[\\d.]+\"").containsMatchIn(sheet))
    }

    @Test
    fun `числовые ячейки пишутся числами, текст остаётся текстом`() {
        val sheet = text(unzip(Xlsx.build(listOf(workoutTable))), "xl/worksheets/sheet1.xml")
        // Вес 82,5 превращается в число 82.5, чтобы Excel считал его как число.
        assertTrue(sheet.contains("<v>82.5</v>"))
        assertTrue(sheet.contains("<v>8</v>"))
        // Дата и название остаются строками.
        assertTrue(sheet.contains("inlineStr"))
        assertTrue(sheet.contains("Жим лёжа"))
        assertEquals("82.5", Xlsx.numericValue("82,5"))
        assertEquals("12", Xlsx.numericValue("12"))
        assertEquals(null, Xlsx.numericValue("2026-12-05"))
        assertEquals(null, Xlsx.numericValue(""))
        assertEquals(null, Xlsx.numericValue("8 повт."))
    }

    @Test
    fun `шапка закреплена и оформлена`() {
        val sheet = text(unzip(Xlsx.build(listOf(workoutTable))), "xl/worksheets/sheet1.xml")
        assertTrue(sheet.contains("state=\"frozen\""))
        assertTrue(sheet.contains("s=\"1\""))
        val styles = text(unzip(Xlsx.build(listOf(workoutTable))), "xl/styles.xml")
        assertTrue(styles.contains("FF2E7D32"))
        assertTrue(styles.contains("<b/>"))
    }

    @Test
    fun `пустая секция печатает нет записей`() {
        val sheet = text(unzip(Xlsx.build(listOf(Export.workoutTable(emptyList())))), "xl/worksheets/sheet1.xml")
        assertTrue(sheet.contains("нет записей"))
    }

    @Test
    fun `связи листов ведут на листы, а не на стили`() {
        val files = unzip(Xlsx.build(listOf(workoutTable, nutritionTable)))
        val workbook = text(files, "xl/workbook.xml")
        val rels = text(files, "xl/_rels/workbook.xml.rels")
        val contentTypes = text(files, "[Content_Types].xml")

        val sheetRelIds = Regex("<sheet [^>]*r:id=\"(rId\\d+)\"").findAll(workbook)
            .map { it.groupValues[1] }
            .toList()
        assertEquals(listOf("rId1", "rId2"), sheetRelIds)

        val relTargets = Regex("<Relationship Id=\"(rId\\d+)\" Type=\"([^\"]+)\" Target=\"([^\"]+)\"/>")
            .findAll(rels)
            .associate { it.groupValues[1] to (it.groupValues[2] to it.groupValues[3]) }

        sheetRelIds.forEachIndexed { index, id ->
            val (type, target) = relTargets.getValue(id)
            assertTrue("$id ведёт на $type", type.endsWith("/worksheet"))
            assertEquals("worksheets/sheet${index + 1}.xml", target)
            assertTrue("нет объявления типа для $target", contentTypes.contains("PartName=\"/xl/$target\""))
            assertTrue("нет части $target", files.containsKey("xl/$target"))
        }
    }

    @Test
    fun `в книге нет листа и частей рисунка`() {
        val files = unzip(Xlsx.build(listOf(workoutTable)))
        assertTrue(files.keys.none { it.startsWith("xl/drawings/") || it.startsWith("xl/media/") })
        assertFalse(files.containsKey("xl/worksheets/sheet2.xml"))
    }

    @Test
    fun `пустая книга не ломается`() {
        val files = unzip(Xlsx.build(emptyList()))
        assertTrue(files.containsKey("xl/worksheets/sheet1.xml"))
        parse(files.getValue("xl/worksheets/sheet1.xml"))
    }

    @Test
    fun `имена листов чистятся и не повторяются`() {
        assertEquals("Тренировки", Xlsx.sheetName("Тренировки"))
        assertEquals("a b c", Xlsx.sheetName("a[b]c"))
        assertTrue(Xlsx.sheetName("x".repeat(50)).length <= 31)
        assertEquals("Лист", Xlsx.sheetName("   "))

        val files = unzip(
            Xlsx.build(
                listOf(
                    workoutTable.copy(title = "Отчёт"),
                    nutritionTable.copy(title = "Отчёт"),
                ),
            ),
        )
        val workbook = text(files, "xl/workbook.xml")
        assertTrue(workbook.contains("name=\"Отчёт\""))
        assertTrue(workbook.contains("name=\"Отчёт (2)\""))
    }

    @Test
    fun `буквы колонок идут по алфавиту`() {
        assertEquals("A", Xlsx.columnName(0))
        assertEquals("Z", Xlsx.columnName(25))
        assertEquals("AA", Xlsx.columnName(26))
        assertEquals("AB", Xlsx.columnName(27))
        assertEquals("BA", Xlsx.columnName(52))
    }

    @Test
    fun `спецсимволы экранируются`() {
        assertEquals("a &amp; b", Xlsx.escape("a & b"))
        val table = ExportTable("Т", listOf("Значение"), listOf(listOf("жим & присед <тест>")))
        val sheet = text(unzip(Xlsx.build(listOf(table))), "xl/worksheets/sheet1.xml")
        assertTrue(sheet.contains("жим &amp; присед &lt;тест&gt;"))
    }
}
