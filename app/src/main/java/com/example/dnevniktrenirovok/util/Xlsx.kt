package com.example.dnevniktrenirovok.util

import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Книга Excel (.xlsx) без сторонних библиотек: формат — это zip с XML-частями,
 * поэтому достаточно `java.util.zip` из JDK, как и в [WordDoc].
 *
 * Что даёт xlsx по сравнению с CSV:
 * - ширина каждой колонки подбирается по содержимому (`bestFit` + `customWidth`);
 * - числа записываются числами, поэтому Excel складывает и сортирует их как числа;
 * - каждая секция отчёта — отдельный лист, а не блок на одном листе.
 *
 * Рисунок от руки в книгу не попадает: в отчёте он есть только в Word,
 * поэтому лишний лист не создаётся и пакет остаётся ровно из своих частей.
 */
object Xlsx {

    /** Строка листа Excel: значения уже отформатированы, но числа остаются числами. */
    private val NUMBER = Regex("^-?\\d{1,15}([.,]\\d{1,6})?$")

    private const val XML_HEADER = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
    private const val MAIN_NS = "http://schemas.openxmlformats.org/spreadsheetml/2006/main"
    private const val REL_NS = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"
    private const val PKG_REL_NS = "http://schemas.openxmlformats.org/package/2006/relationships"

    fun build(tables: List<ExportTable>, note: String = ""): ByteArray {
        val sheets = tables.filter { it.headers.isNotEmpty() }
            .ifEmpty { listOf(ExportTable(title = "Отчёт", headers = listOf("Запись"), rows = emptyList())) }
        // Комментарий живёт отдельным листом: в таблицу он не попадает и её не ломает.
        val noteLines = note.lines().map { it.trimEnd() }.dropWhile { it.isBlank() }.dropLastWhile { it.isBlank() }
        val noteSheet = if (noteLines.isEmpty()) {
            null
        } else {
            ExportTable(
                title = "Комментарий",
                headers = listOf("Комментарий"),
                rows = noteLines.map { listOf(it) },
            )
        }
        val all = if (noteSheet == null) sheets else sheets + noteSheet
        val names = sheetNames(all.map { it.title })

        val output = ByteArrayOutputStream()
        ZipOutputStream(output).use { zip ->
            zip.writeBytes("[Content_Types].xml", contentTypes(all.size))
            zip.writeBytes("_rels/.rels", ROOT_RELS)
            zip.writeBytes("xl/workbook.xml", workbook(names))
            zip.writeBytes("xl/_rels/workbook.xml.rels", workbookRels(all.size))
            zip.writeBytes("xl/styles.xml", STYLES)
            all.forEachIndexed { index, table ->
                zip.writeBytes(
                    "xl/worksheets/sheet${index + 1}.xml",
                    // В листе комментария текст остаётся текстом, даже если это «2026».
                    sheetXml(table, header = true, numbers = table !== noteSheet),
                )
            }
        }
        return output.toByteArray()
    }

    // --- Чистые помощники: проверяются тестами без Android ---

    /** Буквы колонки по индексу с нуля: 0 → A, 25 → Z, 26 → AA. */
    fun columnName(index: Int): String {
        var value = index.coerceAtLeast(0)
        val letters = StringBuilder()
        while (true) {
            letters.append(('A' + value % 26))
            value = value / 26 - 1
            if (value < 0) break
        }
        return letters.reverse().toString()
    }

    /** Ширина колонки в символах: по самой длинной ячейке, с запасом и разумными границами. */
    fun columnWidth(header: String, column: List<String>): Double {
        val longest = maxOf(header.length, column.maxOfOrNull { it.length } ?: 0)
        return (longest + 2).coerceIn(6, 60).toDouble()
    }

    /** Число для Excel: запятая как разделитель заменяется точкой; не число — null. */
    fun numericValue(text: String): String? {
        val trimmed = text.trim()
        if (!NUMBER.matches(trimmed)) return null
        return trimmed.replace(',', '.')
    }

    /** Имя листа Excel: не длиннее 31 символа, без запрещённых знаков, без повторов. */
    fun sheetName(title: String): String {
        val cleaned = title.map { ch ->
            if (ch in "[]:*?/\\") ' ' else ch
        }.joinToString("").trim().ifEmpty { "Лист" }
        return cleaned.take(31)
    }

    private fun sheetNames(titles: List<String>): List<String> {
        val used = HashSet<String>()
        return titles.map { title ->
            var name = sheetName(title)
            var suffix = 2
            while (!used.add(name.lowercase())) {
                val tail = " ($suffix)"
                name = name.take(31 - tail.length) + tail
                suffix++
            }
            name
        }
    }

    // --- Части книги ---

    private fun ZipOutputStream.writeBytes(name: String, content: String) =
        writeBytes(name, content.toByteArray(Charsets.UTF_8))

    private fun ZipOutputStream.writeBytes(name: String, content: ByteArray) {
        putNextEntry(ZipEntry(name))
        write(content)
        closeEntry()
    }

    private fun contentTypes(sheetCount: Int): String = buildString {
        append(XML_HEADER)
        append("<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">")
        append("<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>")
        append("<Default Extension=\"xml\" ContentType=\"application/xml\"/>")
        append("<Override PartName=\"/xl/workbook.xml\"")
        append(" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/>")
        append("<Override PartName=\"/xl/styles.xml\"")
        append(" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml\"/>")
        for (index in 1..sheetCount) {
            append("<Override PartName=\"/xl/worksheets/sheet$index.xml\"")
            append(" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>")
        }
        append("</Types>")
    }

    private fun workbook(names: List<String>): String = buildString {
        append(XML_HEADER)
        append("<workbook xmlns=\"$MAIN_NS\" xmlns:r=\"$REL_NS\">")
        append("<sheets>")
        names.forEachIndexed { index, name ->
            append("<sheet name=\"").append(escape(name)).append('"')
            append(" sheetId=\"").append(index + 1).append('"')
            append(" r:id=\"rId").append(index + 1).append("\"/>")
        }
        append("</sheets></workbook>")
    }

    private fun workbookRels(sheetCount: Int): String {
        val rels = ArrayList<Triple<String, String, String>>()
        for (index in 1..sheetCount) {
            rels += Triple("rId$index", "$REL_NS/worksheet", "worksheets/sheet$index.xml")
        }
        rels += Triple("rId${sheetCount + 1}", "$REL_NS/styles", "styles.xml")
        return relationships(rels)
    }

    private fun relationships(rels: List<Triple<String, String, String>>): String = buildString {
        append(XML_HEADER)
        append("<Relationships xmlns=\"$PKG_REL_NS\">")
        rels.forEach { (id, type, target) ->
            append("<Relationship Id=\"").append(id).append('"')
            append(" Type=\"").append(type).append('"')
            append(" Target=\"").append(escape(target)).append("\"/>")
        }
        append("</Relationships>")
    }

    private fun sheetXml(table: ExportTable, header: Boolean, numbers: Boolean = true): String = buildString {
        val rows = ArrayList<List<String>>(table.rows.size + 1)
        rows += table.headers
        if (table.rows.isEmpty()) rows += listOf("нет записей") else rows += table.rows
        val widths = table.headers.indices.map { index ->
            columnWidth(table.headers[index], rows.drop(1).map { it.getOrElse(index) { "" } })
        }
        val lastColumn = columnName(table.headers.lastIndex)
        val lastRow = rows.size

        append(XML_HEADER)
        append("<worksheet xmlns=\"$MAIN_NS\" xmlns:r=\"$REL_NS\">")
        append("<dimension ref=\"A1:$lastColumn$lastRow\"/>")
        append("<sheetViews><sheetView workbookViewId=\"0\">")
        if (header) {
            append("<pane ySplit=\"1\" topLeftCell=\"A2\" activePane=\"bottomLeft\" state=\"frozen\"/>")
            append("<selection pane=\"bottomLeft\" activeCell=\"A2\" sqref=\"A2\"/>")
        }
        append("</sheetView></sheetViews>")
        append("<sheetFormatPr defaultRowHeight=\"15\"/>")
        append("<cols>")
        widths.forEachIndexed { index, width ->
            append("<col min=\"").append(index + 1).append('"')
            append(" max=\"").append(index + 1).append('"')
            append(" width=\"").append(formatWidth(width)).append('"')
            append(" customWidth=\"1\" bestFit=\"1\"/>")
        }
        append("</cols>")
        append("<sheetData>")
        rows.forEachIndexed { rowIndex, cells ->
            val rowNumber = rowIndex + 1
            val isHeader = header && rowIndex == 0
            val bodyIndex = if (header) rowIndex - 1 else rowIndex
            val style = when {
                isHeader -> STYLE_HEADER
                bodyIndex in table.highlightRows -> STYLE_HIGHLIGHT
                else -> STYLE_BODY
            }
            append("<row r=\"").append(rowNumber).append("\">")
            cells.forEachIndexed { columnIndex, value ->
                append("<c r=\"").append(columnName(columnIndex)).append(rowNumber).append('"')
                append(" s=\"").append(style).append('"')
                val number = if (isHeader || !numbers) null else numericValue(value)
                if (number != null) {
                    append("><v>").append(number).append("</v></c>")
                } else {
                    append(" t=\"inlineStr\"><is><t xml:space=\"preserve\">")
                    append(escape(value)).append("</t></is></c>")
                }
            }
            append("</row>")
        }
        append("</sheetData>")
        append("<pageMargins left=\"0.5\" right=\"0.5\" top=\"0.5\" bottom=\"0.5\" header=\"0.3\" footer=\"0.3\"/>")
        append("</worksheet>")
    }

    private fun formatWidth(width: Double): String {
        val rounded = Math.round(width * 100.0) / 100.0
        return if (rounded == rounded.toLong().toDouble()) rounded.toLong().toString() else rounded.toString()
    }

    fun escape(value: String): String = value
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")

    /** Номера стилей ячеек из [STYLES]: шапка, обычная строка и разминочная. */
    private const val STYLE_HEADER = 1
    private const val STYLE_BODY = 2
    private const val STYLE_HIGHLIGHT = 3

    private const val STYLES =
        XML_HEADER +
            "<styleSheet xmlns=\"$MAIN_NS\">" +
            "<fonts count=\"2\">" +
            "<font><sz val=\"11\"/><color rgb=\"FF1A1C19\"/><name val=\"Calibri\"/><family val=\"2\"/></font>" +
            "<font><b/><sz val=\"11\"/><color rgb=\"FFFFFFFF\"/><name val=\"Calibri\"/><family val=\"2\"/></font>" +
            "</fonts>" +
            "<fills count=\"4\">" +
            "<fill><patternFill patternType=\"none\"/></fill>" +
            "<fill><patternFill patternType=\"gray125\"/></fill>" +
            "<fill><patternFill patternType=\"solid\"><fgColor rgb=\"FF2E7D32\"/> " +
            "<bgColor indexed=\"64\"/></patternFill></fill>" +
            // Разминочные подходы: бледная заливка вместо жирной рамки, таблица не пестрит.
            "<fill><patternFill patternType=\"solid\"><fgColor rgb=\"FFEFF6E9\"/> " +
            "<bgColor indexed=\"64\"/></patternFill></fill>" +
            "</fills>" +
            "<borders count=\"2\">" +
            "<border><left/><right/><top/><bottom/><diagonal/></border>" +
            "<border>" +
            "<left style=\"thin\"><color rgb=\"FFA6A6A6\"/></left>" +
            "<right style=\"thin\"><color rgb=\"FFA6A6A6\"/></right>" +
            "<top style=\"thin\"><color rgb=\"FFA6A6A6\"/></top>" +
            "<bottom style=\"thin\"><color rgb=\"FFA6A6A6\"/></bottom>" +
            "<diagonal/></border>" +
            "</borders>" +
            "<cellStyleXfs count=\"1\">" +
            "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\"/>" +
            "</cellStyleXfs>" +
            "<cellXfs count=\"4\">" +
            "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\"/>" +
            "<xf numFmtId=\"0\" fontId=\"1\" fillId=\"2\" borderId=\"1\" xfId=\"0\"" +
            " applyFont=\"1\" applyFill=\"1\" applyBorder=\"1\" applyAlignment=\"1\">" +
            "<alignment horizontal=\"center\" vertical=\"center\" wrapText=\"1\"/></xf>" +
            "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"1\" xfId=\"0\"" +
            " applyBorder=\"1\" applyAlignment=\"1\">" +
            "<alignment vertical=\"top\" wrapText=\"1\"/></xf>" +
            "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"3\" borderId=\"1\" xfId=\"0\"" +
            " applyFill=\"1\" applyBorder=\"1\" applyAlignment=\"1\">" +
            "<alignment vertical=\"top\" wrapText=\"1\"/></xf>" +
            "</cellXfs>" +
            "<cellStyles count=\"1\"><cellStyle name=\"Normal\" xfId=\"0\" builtinId=\"0\"/></cellStyles>" +
            "</styleSheet>"

    private const val ROOT_RELS =
        XML_HEADER +
            "<Relationships xmlns=\"$PKG_REL_NS\">" +
            "<Relationship Id=\"rId1\" Type=\"$REL_NS/officeDocument\" Target=\"xl/workbook.xml\"/>" +
            "</Relationships>"
}
