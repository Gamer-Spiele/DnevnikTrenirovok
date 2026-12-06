package com.example.dnevniktrenirovok.util

import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.math.min

/**
 * Сборка настоящего документа Word (.docx) без внешних библиотек: формат — это zip
 * с XML-частями, поэтому достаточно `java.util.zip` из JDK.
 *
 * Документ содержит заголовок, подзаголовок с периодом и по таблице на секцию:
 * рамки, залитая шапка, повтор шапки на новой странице, альбомная ориентация —
 * широкая таблица тренировок иначе не помещается по ширине.
 *
 * Рисунки от руки вставляются в конце документа отдельной секцией: PNG кладётся
 * в `word/media/`, в тексте остаётся ссылка на часть.
 */
object WordDoc {

    private const val FONT = "Calibri"

    /** Ширина полосы набора в twips: A4 в альбомной ориентации минус поля по 1 см. */
    private const val LANDSCAPE_CONTENT_WIDTH = 16838 - 567 - 567
    private const val PORTRAIT_CONTENT_WIDTH = 11906 - 567 - 567

    /** Один пиксель при 96 dpi в английских метрических единицах Word. */
    private const val EMU_PER_PIXEL = 9525L

    /** Один twip — 1/1440 дюйма, то есть 635 EMU. */
    private const val EMU_PER_TWIP = 635L

    fun build(
        title: String,
        subtitle: String,
        tables: List<ExportTable>,
        images: List<ReportImage> = emptyList(),
        landscape: Boolean = true,
        note: String = "",
    ): ByteArray {
        val document = buildDocument(
            title = title,
            subtitle = subtitle,
            tables = tables.filter { it.headers.isNotEmpty() },
            images = images,
            landscape = landscape,
            note = note,
        )
        val output = ByteArrayOutputStream()
        ZipOutputStream(output).use { zip ->
            zip.writeEntry("[Content_Types].xml", contentTypes(images.isNotEmpty()))
            zip.writeEntry("_rels/.rels", ROOT_RELS)
            zip.writeEntry("word/_rels/document.xml.rels", documentRels(images.size))
            zip.writeEntry("word/styles.xml", STYLES)
            zip.writeEntry("word/document.xml", document)
            images.forEachIndexed { index, image ->
                zip.putNextEntry(ZipEntry("word/media/image${index + 1}.png"))
                zip.write(image.png)
                zip.closeEntry()
            }
        }
        return output.toByteArray()
    }

    private fun ZipOutputStream.writeEntry(name: String, content: String) {
        putNextEntry(ZipEntry(name))
        write(content.toByteArray(Charsets.UTF_8))
        closeEntry()
    }

    private fun buildDocument(
        title: String,
        subtitle: String,
        tables: List<ExportTable>,
        images: List<ReportImage>,
        landscape: Boolean,
        note: String,
    ): String = buildString {
        append(XML_HEADER)
        append("<w:document xmlns:w=\"$W_NS\" xmlns:r=\"$R_NS\"><w:body>")
        append(paragraph(title, bold = true, size = 32, spaceAfter = 120))
        if (subtitle.isNotBlank()) {
            append(paragraph(subtitle, bold = false, size = 20, color = "595959", spaceAfter = 240))
        }
        if (tables.isEmpty() && images.isEmpty() && note.isBlank()) {
            append(paragraph("Записей за период нет.", bold = false, size = 22, spaceAfter = 0))
        }
        tables.forEachIndexed { index, table ->
            if (index > 0) append(paragraph("", bold = false, size = 20, spaceAfter = 0))
            append(paragraph(table.title, bold = true, size = 24, spaceAfter = 80))
            if (table.isEmpty) {
                append(paragraph("Нет записей.", bold = false, size = 20, color = "808080", spaceAfter = 160))
            } else {
                append(tableXml(table, landscape))
            }
        }
        // Комментарий — обычный текст под таблицами: он не колонка и не строка таблицы.
        if (note.isNotBlank()) {
            append(paragraph("Комментарий", bold = true, size = 24, spaceAfter = 80))
            note.lines().dropWhile { it.isBlank() }.dropLastWhile { it.isBlank() }.forEach { line ->
                append(paragraph(line, bold = false, size = 21, spaceAfter = 40))
            }
        }
        if (images.isNotEmpty()) {
            append(paragraph("Рисунок от руки", bold = true, size = 24, spaceAfter = 80))
            val contentWidth = (if (landscape) LANDSCAPE_CONTENT_WIDTH else PORTRAIT_CONTENT_WIDTH).toLong()
            images.forEachIndexed { index, image ->
                append(imageXml(image, index + 1, contentWidth * EMU_PER_TWIP))
                append(
                    paragraph(
                        image.caption.ifBlank { "Рисунок ${index + 1}" },
                        bold = false,
                        size = 18,
                        color = "595959",
                        spaceAfter = 240,
                    ),
                )
            }
        }
        val width = if (landscape) 16838 else 11906
        val height = if (landscape) 11906 else 16838
        val orientation = if (landscape) "landscape" else "portrait"
        append(
            "<w:sectPr><w:pgSz w:w=\"$width\" w:h=\"$height\" w:orient=\"$orientation\"/>" +
                "<w:pgMar w:top=\"567\" w:right=\"567\" w:bottom=\"567\" w:left=\"567\"" +
                " w:header=\"284\" w:footer=\"284\" w:gutter=\"0\"/></w:sectPr>",
        )
        append("</w:body></w:document>")
    }

    /** Встроенный рисунок: вписан в полосу набора, пропорции сохранены. */
    private fun imageXml(image: ReportImage, index: Int, maxWidthEmu: Long): String {
        val naturalWidth = image.widthPx.toLong().coerceAtLeast(1L) * EMU_PER_PIXEL
        val naturalHeight = image.heightPx.toLong().coerceAtLeast(1L) * EMU_PER_PIXEL
        val scale = min(1.0, maxWidthEmu.toDouble() / naturalWidth.toDouble())
        val widthEmu = (naturalWidth * scale).toLong().coerceAtLeast(1L)
        val heightEmu = (naturalHeight * scale).toLong().coerceAtLeast(1L)
        val name = "Рисунок ${index}"
        return buildString {
            append("<w:p><w:pPr><w:spacing w:after=\"40\"/></w:pPr><w:r><w:drawing>")
            append("<wp:inline distT=\"0\" distB=\"0\" distL=\"0\" distR=\"0\"")
            append(" xmlns:wp=\"$WP_NS\">")
            append("<wp:extent cx=\"$widthEmu\" cy=\"$heightEmu\"/>")
            append("<wp:effectExtent l=\"0\" t=\"0\" r=\"0\" b=\"0\"/>")
            append("<wp:docPr id=\"${index + 100}\" name=\"${escape(name)}\"/>")
            append("<wp:cNvGraphicFramePr><a:graphicFrameLocks")
            append(" xmlns:a=\"$A_NS\" noChangeAspect=\"1\"/></wp:cNvGraphicFramePr>")
            append("<a:graphic xmlns:a=\"$A_NS\"><a:graphicData")
            append(" uri=\"http://schemas.openxmlformats.org/drawingml/2006/picture\">")
            append("<pic:pic xmlns:pic=\"$PIC_NS\">")
            append("<pic:nvPicPr><pic:cNvPr id=\"${index + 200}\" name=\"${escape(name)}\"/>")
            append("<pic:cNvPicPr/></pic:nvPicPr>")
            append("<pic:blipFill><a:blip r:embed=\"").append(imageRelId(index)).append("\"/>")
            append("<a:stretch><a:fillRect/></a:stretch></pic:blipFill>")
            append("<pic:spPr><a:xfrm><a:off x=\"0\" y=\"0\"/>")
            append("<a:ext cx=\"$widthEmu\" cy=\"$heightEmu\"/></a:xfrm>")
            append("<a:prstGeom prst=\"rect\"><a:avLst/></a:prstGeom></pic:spPr>")
            append("</pic:pic></a:graphicData></a:graphic>")
            append("</wp:inline></w:drawing></w:r></w:p>")
        }
    }

    private fun paragraph(
        text: String,
        bold: Boolean,
        size: Int,
        spaceAfter: Int,
        color: String? = null,
    ): String = buildString {
        append("<w:p><w:pPr><w:spacing w:after=\"$spaceAfter\"/></w:pPr>")
        if (text.isNotEmpty()) {
            append("<w:r><w:rPr>")
            append("<w:rFonts w:ascii=\"$FONT\" w:hAnsi=\"$FONT\" w:cs=\"$FONT\"/>")
            if (bold) append("<w:b/>")
            if (color != null) append("<w:color w:val=\"$color\"/>")
            append("<w:sz w:val=\"$size\"/><w:szCs w:val=\"$size\"/>")
            append("</w:rPr><w:t xml:space=\"preserve\">${escape(text)}</w:t></w:r>")
        }
        append("</w:p>")
    }

    private fun tableXml(table: ExportTable, landscape: Boolean): String = buildString {
        val total = if (landscape) LANDSCAPE_CONTENT_WIDTH else PORTRAIT_CONTENT_WIDTH
        val widths = columnWidths(table, total)
        append("<w:tbl><w:tblPr>")
        append("<w:tblW w:w=\"$total\" w:type=\"dxa\"/>")
        append("<w:tblBorders>")
        listOf("top", "left", "bottom", "right", "insideH", "insideV").forEach { side ->
            append("<w:$side w:val=\"single\" w:sz=\"4\" w:space=\"0\" w:color=\"A6A6A6\"/>")
        }
        append("</w:tblBorders>")
        append("<w:tblLayout w:type=\"fixed\"/>")
        append("</w:tblPr>")
        append("<w:tblGrid>")
        widths.forEach { append("<w:gridCol w:w=\"$it\"/>") }
        append("</w:tblGrid>")
        append(rowXml(table.headers, widths, header = true))
        table.rows.forEachIndexed { index, row ->
            append(rowXml(row, widths, header = false, highlight = index in table.highlightRows))
        }
        append("</w:tbl>")
    }

    /**
     * @param highlight подсветка строки: так разминочные подходы видно в таблице,
     * не добавляя им отдельного столбца с цветом.
     */
    private fun rowXml(
        cells: List<String>,
        widths: List<Int>,
        header: Boolean,
        highlight: Boolean = false,
    ): String = buildString {
        append("<w:tr>")
        if (header) append("<w:trPr><w:tblHeader/></w:trPr>")
        cells.forEachIndexed { index, value ->
            append("<w:tc><w:tcPr>")
            append("<w:tcW w:w=\"${widths.getOrElse(index) { widths.last() }}\" w:type=\"dxa\"/>")
            when {
                header -> append("<w:shd w:val=\"clear\" w:color=\"auto\" w:fill=\"DCE8DC\"/>")
                highlight -> append("<w:shd w:val=\"clear\" w:color=\"auto\" w:fill=\"EFF6E9\"/>")
            }
            append("</w:tcPr>")
            append("<w:p><w:pPr><w:spacing w:after=\"0\" w:before=\"0\"/></w:pPr><w:r><w:rPr>")
            append("<w:rFonts w:ascii=\"$FONT\" w:hAnsi=\"$FONT\" w:cs=\"$FONT\"/>")
            if (header) append("<w:b/>")
            append("<w:sz w:val=\"16\"/><w:szCs w:val=\"16\"/>")
            append("</w:rPr><w:t xml:space=\"preserve\">${escape(value)}</w:t></w:r></w:p>")
            append("</w:tc>")
        }
        append("</w:tr>")
    }

    /**
     * Ширины колонок пропорциональны содержимому, чтобы длинные названия упражнений
     * получали больше места, а числовые колонки не растягивались.
     */
    private fun columnWidths(table: ExportTable, total: Int): List<Int> {
        val weights = table.headers.indices.map { index ->
            val headerLength = table.headers[index].length
            val contentLength = table.rows.maxOfOrNull { row -> row.getOrElse(index) { "" }.length } ?: 0
            (maxOf(headerLength, contentLength) + 1).coerceIn(4, 28)
        }
        val sum = weights.sum().toDouble()
        val widths = weights.map { weight ->
            (total * weight / sum).toInt().coerceAtLeast(400)
        }
        // Остаток от округления отдаём последней колонке, чтобы таблица заняла всю ширину.
        val diff = total - widths.sum()
        return widths.dropLast(1) + (widths.last() + diff)
    }

    fun escape(value: String): String = value
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")

    private fun contentTypes(withImages: Boolean): String = buildString {
        append(XML_HEADER)
        append("<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">")
        append("<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>")
        append("<Default Extension=\"xml\" ContentType=\"application/xml\"/>")
        if (withImages) append("<Default Extension=\"png\" ContentType=\"image/png\"/>")
        append("<Override PartName=\"/word/document.xml\"")
        append(" ContentType=\"application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml\"/>")
        append("<Override PartName=\"/word/styles.xml\"")
        append(" ContentType=\"application/vnd.openxmlformats-officedocument.wordprocessingml.styles+xml\"/>")
        append("</Types>")
    }

    private fun documentRels(imageCount: Int): String = buildString {
        append(XML_HEADER)
        append("<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">")
        append("<Relationship Id=\"rId1\"")
        append(" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles\"")
        append(" Target=\"styles.xml\"/>")
        for (index in 1..imageCount) {
            append("<Relationship Id=\"").append(imageRelId(index)).append('"')
            append(" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/image\"")
            append(" Target=\"media/image$index.png\"/>")
        }
        append("</Relationships>")
    }

    /** Идентификаторы рисунков начинаются с rId10: rId1 уже занят стилями. */
    private fun imageRelId(index: Int): String = "rId${index + 9}"

    private const val W_NS = "http://schemas.openxmlformats.org/wordprocessingml/2006/main"
    private const val R_NS = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"
    private const val WP_NS = "http://schemas.openxmlformats.org/drawingml/2006/wordprocessingDrawing"
    private const val A_NS = "http://schemas.openxmlformats.org/drawingml/2006/main"
    private const val PIC_NS = "http://schemas.openxmlformats.org/drawingml/2006/picture"

    private const val XML_HEADER = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"

    private const val ROOT_RELS =
        XML_HEADER +
            "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
            "<Relationship Id=\"rId1\"" +
            " Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\"" +
            " Target=\"word/document.xml\"/>" +
            "</Relationships>"

    private const val STYLES =
        XML_HEADER +
            "<w:styles xmlns:w=\"$W_NS\">" +
            "<w:docDefaults><w:rPrDefault><w:rPr>" +
            "<w:rFonts w:ascii=\"$FONT\" w:hAnsi=\"$FONT\" w:cs=\"$FONT\"/>" +
            "<w:sz w:val=\"20\"/><w:szCs w:val=\"20\"/>" +
            "</w:rPr></w:rPrDefault>" +
            "<w:pPrDefault><w:pPr><w:spacing w:after=\"0\"/></w:pPr></w:pPrDefault></w:docDefaults>" +
            "<w:style w:type=\"paragraph\" w:default=\"1\" w:styleId=\"Normal\">" +
            "<w:name w:val=\"Normal\"/><w:qFormat/></w:style>" +
            "</w:styles>"
}
