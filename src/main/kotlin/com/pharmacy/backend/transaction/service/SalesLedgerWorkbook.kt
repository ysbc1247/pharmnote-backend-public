package com.pharmacy.backend.transaction.service

import java.io.OutputStream
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Bounded OOXML writer for the sales export. The purchase workbook contract stays independent. */
internal class SalesLedgerWorkbook(output: OutputStream, private val sheetNames: List<String>) : AutoCloseable {
    private val zip = ZipOutputStream(output)
    private var rowNumber = 0
    private var columnCount = 0
    private var sheetOpen = false
    private var filtered = false
    private var filterLastRow = 1

    init {
        part("[Content_Types].xml", """<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/><Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>${sheetNames.indices.joinToString("") { "<Override PartName=\"/xl/worksheets/sheet${it + 1}.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>" }}</Types>""")
        part("_rels/.rels", """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/></Relationships>""")
        part("xl/workbook.xml", """<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><bookViews><workbookView activeTab="0"/></bookViews><sheets>${sheetNames.mapIndexed { i, name -> "<sheet name=\"${escape(name)}\" sheetId=\"${i + 1}\" r:id=\"rId${i + 1}\"/>" }.joinToString("")}</sheets></workbook>""")
        part("xl/_rels/workbook.xml.rels", """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">${sheetNames.indices.joinToString("") { "<Relationship Id=\"rId${it + 1}\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet${it + 1}.xml\"/>" }}<Relationship Id="styles" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/></Relationships>""")
        part("xl/styles.xml", styles())
    }

    fun sheet(index: Int, headers: List<String>, widths: List<Int>, filter: Boolean = true) {
        finishSheet()
        require(index in sheetNames.indices && headers.size == widths.size)
        zip.putNextEntry(ZipEntry("xl/worksheets/sheet${index + 1}.xml"))
        write("""<?xml version="1.0" encoding="UTF-8"?><worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetViews><sheetView workbookViewId="0"${if (index == 0) " tabSelected=\"1\"" else ""}><pane ySplit="1" topLeftCell="A2" activePane="bottomLeft" state="frozen"/></sheetView></sheetViews><sheetFormatPr defaultRowHeight="20"/><cols>${widths.mapIndexed { i, width -> "<col min=\"${i + 1}\" max=\"${i + 1}\" width=\"$width\" customWidth=\"1\"/>" }.joinToString("")}</cols><sheetData>""")
        rowNumber = 0
        columnCount = headers.size
        filtered = filter
        filterLastRow = 1
        sheetOpen = true
        row(headers, header = true)
    }

    fun row(values: List<Any?>, cancelled: Boolean = false, total: Boolean = false, header: Boolean = false, wrapColumn: Int? = null) {
        check(sheetOpen && rowNumber < MAX_ROWS && values.size == columnCount)
        rowNumber++
        if (!total) filterLastRow = rowNumber
        write("<row r=\"$rowNumber\"${if (header) " ht=\"28\" customHeight=\"1\"" else ""}>")
        values.forEachIndexed { index, value ->
            val numeric = value is Number
            val date = value is LocalDateTime
            val band = if (cancelled) 2 else if (rowNumber % 2 == 0) 0 else 1
            val style = when {
                header -> 9
                total -> if (numeric) 11 else 10
                value is UnitPrice -> 15 + band
                index == wrapColumn -> 12 + band
                else -> band * 3 + if (date) 1 else if (numeric) 2 else 0
            }
            val cell = "${column(index)}$rowNumber"
            when (value) {
                null -> write("<c r=\"$cell\" s=\"$style\"/>")
                is LocalDateTime -> {
                    val days = ChronoUnit.DAYS.between(LocalDate.of(1899, 12, 30), value.toLocalDate())
                    val serial = BigDecimal.valueOf(days).add(BigDecimal.valueOf(value.toLocalTime().toSecondOfDay().toLong())
                        .divide(BigDecimal.valueOf(86_400), 12, java.math.RoundingMode.HALF_UP))
                    write("<c r=\"$cell\" s=\"$style\"><v>${serial.toPlainString()}</v></c>")
                }
                is UnitPrice -> write("<c r=\"$cell\" s=\"$style\"><v>${value.value.toPlainString()}</v></c>")
                is BigDecimal -> write("<c r=\"$cell\" s=\"$style\"><v>${value.toPlainString()}</v></c>")
                is Number -> write("<c r=\"$cell\" s=\"$style\"><v>$value</v></c>")
                else -> write("<c r=\"$cell\" s=\"$style\" t=\"inlineStr\"><is><t xml:space=\"preserve\">${escape(value.toString())}</t></is></c>")
            }
        }
        write("</row>")
    }

    private fun finishSheet() {
        if (!sheetOpen) return
        write("</sheetData>")
        if (filtered) write("<autoFilter ref=\"A1:${column(columnCount - 1)}$filterLastRow\"/>")
        write("</worksheet>")
        zip.closeEntry()
        sheetOpen = false
    }

    private fun styles(): String {
        fun xf(format: Int, font: Int, fill: Int, align: String) =
            """<xf numFmtId="$format" fontId="$font" fillId="$fill" borderId="1" xfId="0" applyNumberFormat="1" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment vertical="center" $align/></xf>"""
        val body = (0..2).joinToString("") { band ->
            val fill = listOf(0, 3, 4)[band]
            val font = if (band == 2) 2 else 0
            xf(0, font, fill, "horizontal=\"left\"") + xf(164, font, fill, "horizontal=\"center\"") + xf(165, font, fill, "horizontal=\"right\"")
        }
        val wrap = (0..2).joinToString("") { xf(0, if (it == 2) 2 else 0, listOf(0, 3, 4)[it], "horizontal=\"left\" wrapText=\"1\"") }
        val prices = (0..2).joinToString("") { xf(166, if (it == 2) 2 else 0, listOf(0, 3, 4)[it], "horizontal=\"right\"") }
        return """<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><numFmts count="3"><numFmt numFmtId="164" formatCode="yyyy-mm-dd hh:mm:ss"/><numFmt numFmtId="165" formatCode="#,##0;[Red](#,##0)"/><numFmt numFmtId="166" formatCode="#,##0.####;[Red](#,##0.####)"/></numFmts><fonts count="3"><font><sz val="11"/><name val="맑은 고딕"/></font><font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="맑은 고딕"/></font><font><sz val="11"/><color rgb="FF6B7280"/><name val="맑은 고딕"/></font></fonts><fills count="5"><fill><patternFill patternType="none"/></fill><fill><patternFill patternType="gray125"/></fill><fill><patternFill patternType="solid"><fgColor rgb="FF1E2450"/><bgColor indexed="64"/></patternFill></fill><fill><patternFill patternType="solid"><fgColor rgb="FFF1F5F9"/><bgColor indexed="64"/></patternFill></fill><fill><patternFill patternType="solid"><fgColor rgb="FFF3F4F6"/><bgColor indexed="64"/></patternFill></fill></fills><borders count="2"><border/><border><bottom style="thin"><color rgb="FFE2E8F0"/></bottom></border></borders><cellStyleXfs count="1"><xf/></cellStyleXfs><cellXfs count="18">$body${xf(0, 1, 2, "horizontal=\"center\" wrapText=\"1\"")}${xf(0, 1, 2, "horizontal=\"left\"")}${xf(165, 1, 2, "horizontal=\"right\"")}$wrap$prices</cellXfs><cellStyles count="1"><cellStyle name="Normal" xfId="0" builtinId="0"/></cellStyles></styleSheet>"""
    }

    private fun part(path: String, body: String) {
        zip.putNextEntry(ZipEntry(path)); write("<?xml version=\"1.0\" encoding=\"UTF-8\"?>$body"); zip.closeEntry()
    }
    private fun write(value: String) = zip.write(value.toByteArray(Charsets.UTF_8))
    override fun close() { try { finishSheet() } finally { zip.close() } }

    internal data class UnitPrice(val value: BigDecimal)

    companion object {
        const val MAX_ROWS = 1_048_576
        const val DATA_ROWS = MAX_ROWS - 1L
        fun names(name: String, count: Long, capacity: Long = DATA_ROWS): List<String> {
            require(count >= 0 && capacity in 1..DATA_ROWS)
            val pages = maxOf(1L, (count + capacity - 1) / capacity).toInt()
            return if (pages == 1) listOf(name) else (1..pages).map { "$name $it" }
        }
        private fun column(index: Int): String {
            var n = index + 1
            var result = ""
            while (n > 0) { result = ('A' + (n - 1) % 26) + result; n = (n - 1) / 26 }
            return result
        }
        private fun escape(value: String) = value.filter { it == '\t' || it == '\n' || it == '\r' || it >= ' ' }
            .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&apos;")
    }
}
