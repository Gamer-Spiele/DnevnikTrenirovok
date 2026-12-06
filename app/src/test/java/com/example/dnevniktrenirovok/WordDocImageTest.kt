package com.example.dnevniktrenirovok

import com.example.dnevniktrenirovok.util.Export
import com.example.dnevniktrenirovok.util.ExportTable
import com.example.dnevniktrenirovok.util.ReportImage
import com.example.dnevniktrenirovok.util.WordDoc
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Рисунок внутри документа Word: часть пакета, связь и корректный DrawingML. */
class WordDocImageTest {

    private val table = ExportTable(
        title = "Тренировки",
        headers = Export.workoutHeaders,
        rows = listOf(
            listOf(
                "2026-12-05", "18:30", "Выполнена", "Верх тела", "60", "Жим лёжа", "Силовое",
                "1–3", "Рабочий", "да", "3", "8", "82,5", "", "1,5", "", "",
            ),
        ),
    )

    private val image = ReportImage(
        caption = "5 декабря 2026 — Верх тела",
        png = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47),
        widthPx = 640,
        heightPx = 480,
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
    fun `png попадает в пакет и объявлен в Content_Types`() {
        val files = unzip(WordDoc.build("Дневник", "5 декабря 2026", listOf(table), listOf(image)))
        assertTrue(files.containsKey("word/media/image1.png"))
        val contentTypes = text(files, "[Content_Types].xml")
        assertTrue(contentTypes.contains("<Default Extension=\"png\""))
        val rels = text(files, "word/_rels/document.xml.rels")
        assertTrue(rels.contains("media/image1.png"))
        assertTrue(rels.contains("relationships/image"))
    }

    @Test
    fun `рисунок вставляется с подписью и размерами`() {
        val files = unzip(WordDoc.build("Дневник", "5 декабря 2026", listOf(table), listOf(image)))
        val document = text(files, "word/document.xml")
        parse(files.getValue("word/document.xml"))
        assertTrue(document.contains("Рисунок от руки"))
        assertTrue(document.contains("5 декабря 2026 — Верх тела"))
        assertTrue(document.contains("<w:drawing>"))
        assertTrue(document.contains("wp:inline"))
        assertTrue(document.contains("r:embed=\"rId10\""))
        // 640 px * 9525 EMU = 6 096 000
        assertTrue(document.contains("cx=\"6096000\""))
        assertTrue(document.contains("cy=\"4572000\""))
    }

    @Test
    fun `несколько рисунков получают разные связи`() {
        val second = image.copy(caption = "6 декабря — Ноги", widthPx = 300, heightPx = 200)
        val files = unzip(WordDoc.build("Дневник", "", listOf(table), listOf(image, second)))
        val document = text(files, "word/document.xml")
        assertTrue(document.contains("r:embed=\"rId10\""))
        assertTrue(document.contains("r:embed=\"rId11\""))
        assertTrue(text(files, "word/_rels/document.xml.rels").contains("media/image2.png"))
        assertTrue(files.containsKey("word/media/image2.png"))
        assertEquals(2, Regex("<w:drawing>").findAll(document).count())
    }

    @Test
    fun `широкий рисунок вписывается в полосу набора`() {
        val wide = image.copy(widthPx = 4000, heightPx = 2000)
        val document = text(
            unzip(WordDoc.build("Дневник", "", listOf(table), listOf(wide))),
            "word/document.xml",
        )
        val extent = Regex("<wp:extent cx=\"(\\d+)\" cy=\"(\\d+)\"/>").find(document)!!
        val width = extent.groupValues[1].toLong()
        // Полоса набора A4 в альбомной ориентации: 15704 twips * 635 EMU.
        assertTrue("ширина $width", width <= 15704L * 635L)
        val height = extent.groupValues[2].toLong()
        assertTrue("высота $height", Math.abs(height - width / 2) <= 2L)
    }

    @Test
    fun `без рисунков пакет остаётся прежним`() {
        val files = unzip(WordDoc.build("Дневник", "", listOf(table)))
        assertTrue(files.keys.none { it.startsWith("word/media/") })
        assertTrue(!text(files, "[Content_Types].xml").contains("Extension=\"png\""))
    }
}
