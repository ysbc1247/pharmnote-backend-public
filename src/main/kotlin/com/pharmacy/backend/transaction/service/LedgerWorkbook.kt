package com.pharmacy.backend.transaction.service

import java.io.OutputStream
import java.math.BigDecimal
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Minimal streaming OOXML workbook: inline text never becomes an Excel formula. */
internal class LedgerWorkbook(output: OutputStream, private val sheetNames: List<String>) : AutoCloseable {
    private val zip = ZipOutputStream(output)
    private var rowNumber = 0
    private var sheetOpen = false

    init {
        part("[Content_Types].xml", """<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/><Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>${sheetNames.indices.joinToString("") { "<Override PartName=\"/xl/worksheets/sheet${it + 1}.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>" }}</Types>""")
        part("_rels/.rels", """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/></Relationships>""")
        part("xl/workbook.xml", """<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><sheets>${sheetNames.mapIndexed { i, name -> "<sheet name=\"${escape(name)}\" sheetId=\"${i + 1}\" r:id=\"rId${i + 1}\"/>" }.joinToString("")}</sheets></workbook>""")
        part("xl/_rels/workbook.xml.rels", """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">${sheetNames.indices.joinToString("") { "<Relationship Id=\"rId${it + 1}\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet${it + 1}.xml\"/>" }}<Relationship Id="styles" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/></Relationships>""")
        part("xl/styles.xml", """<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><numFmts count="1"><numFmt numFmtId="164" formatCode="yyyy-mm-dd"/></numFmts><fonts count="1"><font><sz val="11"/><name val="Calibri"/></font></fonts><fills count="2"><fill><patternFill patternType="none"/></fill><fill><patternFill patternType="gray125"/></fill></fills><borders count="1"><border/></borders><cellStyleXfs count="1"><xf/></cellStyleXfs><cellXfs count="2"><xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/><xf numFmtId="164" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/></cellXfs><cellStyles count="1"><cellStyle name="Normal" xfId="0" builtinId="0"/></cellStyles></styleSheet>""")
    }

    fun sheet(index: Int) {
        finishSheet()
        require(index in sheetNames.indices)
        zip.putNextEntry(ZipEntry("xl/worksheets/sheet${index + 1}.xml"))
        write("""<?xml version="1.0" encoding="UTF-8"?><worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetViews><sheetView workbookViewId="0"><pane ySplit="1" topLeftCell="A2" activePane="bottomLeft" state="frozen"/></sheetView></sheetViews><sheetData>""")
        rowNumber = 0
        sheetOpen = true
    }

    fun row(values: List<Any?>) {
        check(sheetOpen && rowNumber < 1_048_576)
        rowNumber++
        write("<row r=\"$rowNumber\">")
        values.forEachIndexed { index, value ->
            val cell = "${column(index)}$rowNumber"
            when (value) {
                null -> write("<c r=\"$cell\"/>")
                is LocalDate -> write("<c r=\"$cell\" s=\"1\"><v>${ChronoUnit.DAYS.between(LocalDate.of(1899, 12, 30), value)}</v></c>")
                is BigDecimal -> write("<c r=\"$cell\"><v>${value.toPlainString()}</v></c>")
                is Number -> write("<c r=\"$cell\"><v>$value</v></c>")
                else -> write("<c r=\"$cell\" t=\"inlineStr\"><is><t xml:space=\"preserve\">${escape(value.toString())}</t></is></c>")
            }
        }
        write("</row>")
    }

    private fun finishSheet() {
        if (sheetOpen) { write("</sheetData></worksheet>"); zip.closeEntry(); sheetOpen = false }
    }
    private fun part(path: String, body: String) {
        zip.putNextEntry(ZipEntry(path)); write("<?xml version=\"1.0\" encoding=\"UTF-8\"?>$body"); zip.closeEntry()
    }
    private fun write(value: String) = zip.write(value.toByteArray(Charsets.UTF_8))
    override fun close() { try { finishSheet() } finally { zip.close() } }
    private fun column(index: Int): String {
        var n = index + 1
        var result = ""
        while (n > 0) { result = ('A' + (n - 1) % 26) + result; n = (n - 1) / 26 }
        return result
    }
    private fun escape(value: String) = value.filter { it == '\t' || it == '\n' || it == '\r' || it >= ' ' }
        .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&apos;")
}
