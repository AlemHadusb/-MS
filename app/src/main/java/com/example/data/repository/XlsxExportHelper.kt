package com.example.data.repository

import com.example.data.model.EqubMember
import com.example.data.model.MemberFilter
import com.example.security.FormatUtils
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object XlsxExportHelper {
    const val XLSX_MIME_TYPE = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"

    fun filterLabelTigrinya(filter: MemberFilter): String = when (filter) {
        MemberFilter.ALL -> "ኩሎም ኣባላት"
        MemberFilter.NEGATIVE -> "ኣሉታ (<0)"
        MemberFilter.POSITIVE -> "ኣወንታ (>0)"
        MemberFilter.ZERO -> "ዜሮ (=0)"
    }

    fun filterFileSuffix(filter: MemberFilter): String = when (filter) {
        MemberFilter.ALL -> "all"
        MemberFilter.NEGATIVE -> "negative"
        MemberFilter.POSITIVE -> "positive"
        MemberFilter.ZERO -> "zero"
    }

    fun filterMembers(members: List<EqubMember>, filter: MemberFilter): List<EqubMember> {
        return members.filter { member ->
            when (filter) {
                MemberFilter.ALL -> true
                MemberFilter.NEGATIVE -> member.balance < 0L
                MemberFilter.POSITIVE -> member.balance > 0L
                MemberFilter.ZERO -> member.balance == 0L
            }
        }.sortedBy { it.serial }
    }

    fun exportMembersToXlsx(
        members: List<EqubMember>,
        filter: MemberFilter,
        exportedAtMillis: Long = System.currentTimeMillis()
    ): ByteArray {
        val sortedMembers = filterMembers(members, filter)
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zip ->
            writeZipEntry(zip, "[Content_Types].xml", contentTypesXml())
            writeZipEntry(zip, "_rels/.rels", rootRelsXml())
            writeZipEntry(zip, "xl/workbook.xml", workbookXml())
            writeZipEntry(zip, "xl/_rels/workbook.xml.rels", workbookRelsXml())
            writeZipEntry(zip, "xl/styles.xml", stylesXml())
            writeZipEntry(
                zip,
                "xl/worksheets/sheet1.xml",
                worksheetXml(
                    members = sortedMembers,
                    filter = filter,
                    exportedAtMillis = exportedAtMillis
                )
            )
        }
        return baos.toByteArray()
    }

    private fun writeZipEntry(zip: ZipOutputStream, name: String, content: String) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(content.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    private fun contentTypesXml(): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
          <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
          <Default Extension="xml" ContentType="application/xml"/>
          <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
          <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
          <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
        </Types>
    """.trimIndent()

    private fun rootRelsXml(): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
          <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
        </Relationships>
    """.trimIndent()

    private fun workbookXml(): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
          <sheets>
            <sheet name="እምነት ዕቁብ" sheetId="1" r:id="rId1"/>
          </sheets>
        </workbook>
    """.trimIndent()

    private fun workbookRelsXml(): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
          <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
          <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
        </Relationships>
    """.trimIndent()

    private fun stylesXml(): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
          <fonts count="3">
            <font><sz val="11"/><name val="Calibri"/></font>
            <font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font>
            <font><b/><sz val="11"/><color rgb="FF0D3B12"/><name val="Calibri"/></font>
          </fonts>
          <fills count="4">
            <fill><patternFill patternType="none"/></fill>
            <fill><patternFill patternType="gray125"/></fill>
            <fill><patternFill patternType="solid"><fgColor rgb="FF1B5E20"/></patternFill></fill>
            <fill><patternFill patternType="solid"><fgColor rgb="FFE8F5E9"/></patternFill></fill>
          </fills>
          <borders count="2">
            <border><left/><right/><top/><bottom/><diagonal/></border>
            <border>
              <left style="thin"><color rgb="FFD6E0D5"/></left>
              <right style="thin"><color rgb="FFD6E0D5"/></right>
              <top style="thin"><color rgb="FFD6E0D5"/></top>
              <bottom style="thin"><color rgb="FFD6E0D5"/></bottom>
              <diagonal/>
            </border>
          </borders>
          <cellStyleXfs count="1">
            <xf numFmtId="0" fontId="0" fillId="0" borderId="0"/>
          </cellStyleXfs>
          <cellXfs count="5">
            <xf numFmtId="0" fontId="0" fillId="0" borderId="1" xfId="0"/>
            <xf numFmtId="0" fontId="1" fillId="2" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1"/>
            <xf numFmtId="0" fontId="2" fillId="3" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1"/>
            <xf numFmtId="3" fontId="0" fillId="0" borderId="1" xfId="0" applyNumberFormat="1" applyBorder="1"/>
            <xf numFmtId="3" fontId="2" fillId="3" borderId="1" xfId="0" applyNumberFormat="1" applyFont="1" applyFill="1" applyBorder="1"/>
          </cellXfs>
        </styleSheet>
    """.trimIndent()

    private fun worksheetXml(
        members: List<EqubMember>,
        filter: MemberFilter,
        exportedAtMillis: Long
    ): String {
        val sb = StringBuilder()
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>")
        sb.append("<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">")
        sb.append("<cols>")
        sb.append("<col min=\"1\" max=\"1\" width=\"10\" customWidth=\"1\"/>")
        sb.append("<col min=\"2\" max=\"2\" width=\"14\" customWidth=\"1\"/>")
        sb.append("<col min=\"3\" max=\"3\" width=\"24\" customWidth=\"1\"/>")
        sb.append("<col min=\"4\" max=\"4\" width=\"16\" customWidth=\"1\"/>")
        sb.append("<col min=\"5\" max=\"10\" width=\"16\" customWidth=\"1\"/>")
        sb.append("<col min=\"11\" max=\"375\" width=\"12\" customWidth=\"1\"/>")
        sb.append("</cols>")
        sb.append("<sheetData>")

        // Row 1: Title Banner
        val title = "እምነት ዕቁብ — ${filterLabelTigrinya(filter)} (${members.size} ኣባላት • 1 ዓመት / ${EqubMember.CYCLE_DAYS} መዓልቲ) • ${FormatUtils.formatEthiopianDate(exportedAtMillis)}"
        sb.append("<row r=\"1\">")
        appendStringCell(sb, colIndex = 0, rowIndex = 1, value = title, style = 2)
        sb.append("</row>")

        // Row 2: Headers
        val baseHeaders = listOf(
            "ተራ ቁፅሪ",
            "መፍለይ ቁፅሪ",
            "ሙሉእ ሽም",
            "ስልኪ",
            "ማዓልታዊ ክፍሊት",
            "ዝተኣከበ ብር",
            "መጠን ብር ዝወሰዶ",
            "ግልጋሎት ክፍሊት",
            "Balance ብር",
            "ዝተኸፈሉ መዓልታት"
        )
        val dayHeaders = (1..EqubMember.CYCLE_DAYS).map { "መዓልቲ $it" }
        val allHeaders = baseHeaders + dayHeaders

        sb.append("<row r=\"2\">")
        allHeaders.forEachIndexed { colIdx, header ->
            appendStringCell(sb, colIdx, 2, header, style = 1)
        }
        sb.append("</row>")

        // Member Data Rows
        members.forEachIndexed { index, m ->
            val rowNum = index + 3
            sb.append("<row r=\"$rowNum\">")
            appendNumberCell(sb, 0, rowNum, m.serial.toLong(), style = 0)
            appendStringCell(sb, 1, rowNum, m.memberId, style = 0)
            appendStringCell(sb, 2, rowNum, m.name, style = 0)
            appendStringCell(sb, 3, rowNum, m.phone, style = 0)
            appendNumberCell(sb, 4, rowNum, m.dailyRate, style = 3)
            appendNumberCell(sb, 5, rowNum, m.collected, style = 3)
            appendNumberCell(sb, 6, rowNum, m.taken, style = 3)
            appendNumberCell(sb, 7, rowNum, m.effectiveServiceFee, style = 3)
            appendNumberCell(sb, 8, rowNum, m.balance, style = 3)
            appendNumberCell(sb, 9, rowNum, m.paidDaysCount.toLong(), style = 0)
            for (day in 1..EqubMember.CYCLE_DAYS) {
                appendNumberCell(sb, 9 + day, rowNum, m.days[day] ?: 0L, style = 3)
            }
            sb.append("</row>")
        }

        // Summary Totals Row
        val totalsRow = members.size + 3
        sb.append("<row r=\"$totalsRow\">")
        appendStringCell(sb, 0, totalsRow, "ድምር", style = 2)
        appendStringCell(sb, 1, totalsRow, "${members.size} ኣባላት", style = 2)
        appendStringCell(sb, 2, totalsRow, filterLabelTigrinya(filter), style = 2)
        appendStringCell(sb, 3, totalsRow, "", style = 2)
        appendNumberCell(sb, 4, totalsRow, members.sumOf { it.dailyRate }, style = 4)
        appendNumberCell(sb, 5, totalsRow, members.sumOf { it.collected }, style = 4)
        appendNumberCell(sb, 6, totalsRow, members.sumOf { it.taken }, style = 4)
        appendNumberCell(sb, 7, totalsRow, members.sumOf { it.effectiveServiceFee }, style = 4)
        appendNumberCell(sb, 8, totalsRow, members.sumOf { it.balance }, style = 4)
        appendNumberCell(sb, 9, totalsRow, members.sumOf { it.paidDaysCount.toLong() }, style = 2)
        sb.append("</row>")

        sb.append("</sheetData>")
        sb.append("</worksheet>")
        return sb.toString()
    }

    private fun appendStringCell(
        sb: StringBuilder,
        colIndex: Int,
        rowIndex: Int,
        value: String,
        style: Int
    ) {
        val ref = "${columnLetter(colIndex)}$rowIndex"
        sb.append("<c r=\"$ref\" s=\"$style\" t=\"inlineStr\"><is><t>${escapeXml(value)}</t></is></c>")
    }

    private fun appendNumberCell(
        sb: StringBuilder,
        colIndex: Int,
        rowIndex: Int,
        value: Long,
        style: Int
    ) {
        val ref = "${columnLetter(colIndex)}$rowIndex"
        sb.append("<c r=\"$ref\" s=\"$style\" t=\"n\"><v>$value</v></c>")
    }

    fun columnLetter(zeroBasedIndex: Int): String {
        var n = zeroBasedIndex + 1
        val sb = StringBuilder()
        while (n > 0) {
            val rem = (n - 1) % 26
            sb.append(('A'.code + rem).toChar())
            n = (n - 1) / 26
        }
        return sb.reverse().toString()
    }

    private fun escapeXml(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                '&' -> sb.append("&amp;")
                '<' -> sb.append("&lt;")
                '>' -> sb.append("&gt;")
                '"' -> sb.append("&quot;")
                '\'' -> sb.append("&apos;")
                else -> {
                    if (ch.code >= 0x20 || ch == '\t' || ch == '\n' || ch == '\r') {
                        sb.append(ch)
                    }
                }
            }
        }
        return sb.toString()
    }
}
