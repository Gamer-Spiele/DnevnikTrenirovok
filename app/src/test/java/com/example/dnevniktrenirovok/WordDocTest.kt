package com.example.dnevniktrenirovok

import com.example.dnevniktrenirovok.util.Export
import com.example.dnevniktrenirovok.util.ExportTable
import com.example.dnevniktrenirovok.util.WordDoc
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WordDocTest {

    private val workoutTable = ExportTable(
        title = "Тренировки",
        headers = Export.workoutHeaders,
        rows = listOf(
            listOf(
                "2026-12-05", "18:30", "Выполнена", "Верх тела", "60", "Жим лёжа", "Силовое",
                "1–3", "Рабочий", "да", "3", "8", "82,5", "", "1,5", "", "",
            ),
        ),
    )

    private val nutritionTable = ExportTable(
        title = "Питание",
        headers = Export.nutritionHeaders,
        rows = listOf(listOf("2026-12-05", "", "Обед", "Рис", "250", "233", "6", "1", "50")),
    )

    private fun unzip(bytes: ByteArray): Map<String, String> {
        val entries = LinkedHashMap<String, String>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                entries[entry.name] = zip.readBytes().toString(Charsets.UTF_8)
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
        return entries
    }

    private fun parse(xml: String) {
        val factory = DocumentBuilderFactory.newInstance()
        factory.isNamespaceAware = true
        val builder = factory.newDocumentBuilder()
        builder.parse(ByteArrayInputStream(xml.toByteArray(Charsets.UTF_8)))
    }

    @Test
    fun `docx содержит обязательные части пакета`() {
        val files = unzip(WordDoc.build("Дневник", "5 декабря 2026", listOf(workoutTable)))
        assertTrue(files.containsKey("[Content_Types].xml"))
        assertTrue(files.containsKey("_rels/.rels"))
        assertTrue(files.containsKey("word/document.xml"))
        assertTrue(files.containsKey("word/styles.xml"))
        assertTrue(files.containsKey("word/_rels/document.xml.rels"))
    }

    @Test
    fun `все части docx это корректный XML`() {
        val files = unzip(WordDoc.build("Дневник", "5 декабря 2026", listOf(workoutTable, nutritionTable)))
        files.forEach { (name, xml) -> parse(xml) }
    }

    @Test
    fun `таблицы попадают в документ с заголовками и данными`() {
        val files = unzip(WordDoc.build("Дневник тренировок", "5 декабря 2026", listOf(workoutTable, nutritionTable)))
        val document = files.getValue("word/document.xml")
        assertTrue(document.contains("Дневник тренировок"))
        assertTrue(document.contains("5 декабря 2026"))
        assertTrue(document.contains("Тренировки"))
        assertTrue(document.contains("Питание"))
        assertTrue(document.contains("Жим лёжа"))
        assertTrue(document.contains("Рис"))
        // Две секции с данными дают ровно две таблицы.
        assertEquals(2, Regex("<w:tbl>").findAll(document).count())
        assertTrue(document.contains("w:orient=\"landscape\"") || document.contains("w:orient=\"portrait\""))
    }

    @Test
    fun `пустой период описывается текстом без таблицы`() {
        val document = unzip(WordDoc.build("Дневник", "декабрь", listOf(Export.workoutTable(emptyList()))))
            .getValue("word/document.xml")
        assertTrue(document.contains("Нет записей."))
        assertEquals(0, Regex("<w:tbl>").findAll(document).count())
    }

    @Test
    fun `спецсимволы экранируются в XML`() {
        assertEquals("a &amp; b", WordDoc.escape("a & b"))
        assertEquals("&lt;tag&gt;", WordDoc.escape("<tag>"))
        assertEquals("&quot;q&quot;", WordDoc.escape("\"q\""))
        assertEquals("&apos;s&apos;", WordDoc.escape("'s'"))
        val table = ExportTable(
            title = "Тренировки",
            headers = listOf("Значение"),
            rows = listOf(listOf("жим & присед <тест>")),
        )
        val document = unzip(WordDoc.build("A & B", "", listOf(table))).getValue("word/document.xml")
        parse(document)
        assertTrue(document.contains("жим &amp; присед &lt;тест&gt;"))
        assertNotNull(document)
    }

    @Test
    fun `шапка таблицы помечена как повторяющаяся`() {
        val document = unzip(WordDoc.build("Дневник", "", listOf(workoutTable))).getValue("word/document.xml")
        assertTrue(document.contains("<w:tblHeader/>"))
        assertTrue(document.contains("<w:b/>"))
    }

    @Test
    fun `комментарий печатается после таблиц, а не внутри`() {
        val document = unzip(
            WordDoc.build(
                title = "Дневник",
                subtitle = "5 декабря 2026",
                tables = listOf(workoutTable),
                note = "Плечо не беспокоит.\n\nВес держим.",
            ),
        ).getValue("word/document.xml")

        assertTrue(document.contains("Комментарий"))
        assertTrue(document.contains("Плечо не беспокоит."))
        assertTrue(document.contains("Вес держим."))
        assertTrue(
            "комментарий должен стоять после таблицы",
            document.indexOf("</w:tbl>") < document.indexOf("Плечо не беспокоит."),
        )
        parse(document)
    }

    @Test
    fun `пустой комментарий не добавляет заголовок`() {
        val document = unzip(WordDoc.build("Дневник", "", listOf(workoutTable), note = "  \n ")).getValue("word/document.xml")
        assertFalse(document.contains("Комментарий"))
    }

    @Test
    fun `разминочная строка залита и в Word`() {
        val highlighted = workoutTable.copy(highlightRows = setOf(0))
        val document = unzip(WordDoc.build("Дневник", "", listOf(highlighted))).getValue("word/document.xml")
        assertTrue(document.contains("w:fill=\"EFF6E9\""))
        // Шапка остаётся своего цвета, заливка не переехала на неё.
        assertTrue(document.contains("w:fill=\"DCE8DC\""))
    }
}
