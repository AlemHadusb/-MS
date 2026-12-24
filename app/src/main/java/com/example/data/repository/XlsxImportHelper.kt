package com.example.data.repository

import com.example.data.model.EqubMember
import org.xml.sax.Attributes
import org.xml.sax.InputSource
import org.xml.sax.helpers.DefaultHandler
import java.io.ByteArrayInputStream
import java.io.StringReader
import java.util.zip.ZipInputStream
import javax.xml.parsers.SAXParserFactory
import kotlin.math.roundToLong

object XlsxImportHelper {

    fun parseMembersFromXlsx(bytes: ByteArray): List<EqubMember> {
        if (bytes.size < 4 || bytes[0] != 'P'.code.toByte() || bytes[1] != 'K'.code.toByte()) {
            return emptyList()
        }

        val xmlEntries = linkedMapOf<String, String>()
        runCatching {
            ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory) {
                        val name = entry.name.replace('\\', '/')
                        if (name.endsWith(".xml", ignoreCase = true)) {
                            xmlEntries[name] = zis.readBytes().toString(Charsets.UTF_8)
                        }
                    }
                    entry = zis.nextEntry
                }
            }
        }.getOrElse { return emptyList() }

        val sharedStringsXml = xmlEntries.entries
            .firstOrNull { it.key.equals("xl/sharedStrings.xml", ignoreCase = true) }
            ?.value
        val sharedStrings = if (sharedStringsXml != null) {
            parseSharedStrings(sharedStringsXml)
        } else {
            emptyList()
        }

        val sheetXml = xmlEntries.entries
            .firstOrNull { it.key.equals("xl/worksheets/sheet1.xml", ignoreCase = true) }
            ?.value
            ?: xmlEntries.entries
                .firstOrNull { it.key.startsWith("xl/worksheets/sheet", ignoreCase = true) }
                ?.value
            ?: return emptyList()

        val rows = parseWorksheetRows(sheetXml, sharedStrings)
        if (rows.isEmpty()) return emptyList()

        val headerRowIdx = findHeaderRowIndex(rows) ?: return emptyList()
        val headerRow = rows[headerRowIdx]
        val colMap = buildColumnMapping(headerRow)

        val nameCol = colMap.nameCol ?: return emptyList()
        val idCol = colMap.memberIdCol ?: return emptyList()

        val now = System.currentTimeMillis()
        val parsedMembers = mutableListOf<EqubMember>()
        var fallbackSerial = 1

        for (rIdx in (headerRowIdx + 1) until rows.size) {
            val row = rows[rIdx]
            if (row.isEmpty()) continue

            val firstCell = row[colMap.serialCol ?: 0]?.trim().orEmpty()
            val rawId = row[idCol]?.trim().orEmpty()
            val rawName = row[nameCol]?.trim().orEmpty()

            // Skip totals/summary rows or empty trailing rows
            if (firstCell == "ድምር" ||
                firstCell.equals("TOTAL", ignoreCase = true) ||
                rawId.endsWith("ኣባላት") ||
                rawId.isBlank() ||
                rawName.isBlank()
            ) {
                continue
            }

            val serial = parseLongOrNull(firstCell)?.toInt()?.takeIf { it > 0 } ?: fallbackSerial
            fallbackSerial = maxOf(fallbackSerial + 1, serial + 1)

            val phone = colMap.phoneCol?.let { row[it]?.trim() }.orEmpty()
            val dailyRate = (colMap.dailyRateCol?.let { parseLongOrNull(row[it]) } ?: 0L).coerceAtLeast(0L)
            val taken = (colMap.takenCol?.let { parseLongOrNull(row[it]) } ?: 0L).coerceAtLeast(0L)
            val serviceFee = (colMap.serviceFeeCol?.let { parseLongOrNull(row[it]) } ?: 0L).coerceAtLeast(0L)

            val daysMap = linkedMapOf<Int, Long>()
            colMap.dayColumns.forEach { (colIdx, dayNum) ->
                val amount = parseLongOrNull(row[colIdx]) ?: 0L
                if (amount > 0L && dayNum in 1..EqubMember.CYCLE_DAYS) {
                    daysMap[dayNum] = amount
                }
            }

            parsedMembers.add(
                EqubMember(
                    id = 0L,
                    serial = serial,
                    name = rawName,
                    memberId = rawId,
                    phone = phone,
                    dailyRate = dailyRate,
                    days = daysMap,
                    dayTimestamps = emptyMap(),
                    taken = taken,
                    serviceFee = serviceFee,
                    cycleStartMillis = 0L,
                    updatedAt = now
                )
            )
        }

        return parsedMembers
    }

    private data class ColumnMapping(
        val serialCol: Int?,
        val memberIdCol: Int?,
        val nameCol: Int?,
        val phoneCol: Int?,
        val dailyRateCol: Int?,
        val takenCol: Int?,
        val serviceFeeCol: Int?,
        val dayColumns: List<Pair<Int, Int>>
    )

    private fun findHeaderRowIndex(rows: List<Map<Int, String>>): Int? {
        for (i in rows.indices) {
            val values = rows[i].values.map { it.trim() }
            val hasMemberId = values.any {
                it.contains("መፍለይ ቁፅሪ") || it.equals("MemberID", ignoreCase = true) || it.equals("Member ID", ignoreCase = true)
            }
            val hasName = values.any {
                it.contains("ሙሉእ ሽም") || it.equals("Name", ignoreCase = true) || it.contains("ሽም")
            }
            if (hasMemberId && hasName) {
                return i
            }
        }
        return null
    }

    private fun buildColumnMapping(headerRow: Map<Int, String>): ColumnMapping {
        var serialCol: Int? = null
        var memberIdCol: Int? = null
        var nameCol: Int? = null
        var phoneCol: Int? = null
        var dailyRateCol: Int? = null
        var takenCol: Int? = null
        var serviceFeeCol: Int? = null
        val dayColumns = mutableListOf<Pair<Int, Int>>()

        headerRow.entries.sortedBy { it.key }.forEach { (colIdx, rawHeader) ->
            val h = rawHeader.trim()
            when {
                h == "ተራ ቁፅሪ" || h.equals("Serial", ignoreCase = true) -> serialCol = colIdx
                h == "መፍለይ ቁፅሪ" || h.equals("MemberID", ignoreCase = true) || h.equals("Member ID", ignoreCase = true) -> memberIdCol = colIdx
                h == "ሙሉእ ሽም" || h.equals("Name", ignoreCase = true) -> nameCol = colIdx
                h == "ስልኪ" || h.equals("Phone", ignoreCase = true) -> phoneCol = colIdx
                h == "ማዓልታዊ ክፍሊት" || h.equals("DailyRate", ignoreCase = true) || h.equals("Daily Rate", ignoreCase = true) -> dailyRateCol = colIdx
                h == "መጠን ብር ዝወሰዶ" || h == "ዝወሰዶ ብር" || h.equals("Taken", ignoreCase = true) -> takenCol = colIdx
                h == "ግልጋሎት ክፍሊት" || h.equals("ServiceFee", ignoreCase = true) || h.equals("Service Fee", ignoreCase = true) -> serviceFeeCol = colIdx
                else -> {
                    val dayMatch = Regex("^(?:መዓልቲ|Day)\\s*(\\d+)$", RegexOption.IGNORE_CASE).matchEntire(h)
                    val dayNum = dayMatch?.groupValues?.get(1)?.toIntOrNull()
                    if (dayNum != null && dayNum in 1..EqubMember.CYCLE_DAYS) {
                        dayColumns.add(colIdx to dayNum)
                    }
                }
            }
        }

        return ColumnMapping(
            serialCol = serialCol,
            memberIdCol = memberIdCol,
            nameCol = nameCol,
            phoneCol = phoneCol,
            dailyRateCol = dailyRateCol,
            takenCol = takenCol,
            serviceFeeCol = serviceFeeCol,
            dayColumns = dayColumns
        )
    }

    private fun parseSharedStrings(xml: String): List<String> {
        val result = mutableListOf<String>()
        runCatching {
            val factory = SAXParserFactory.newInstance().apply { isNamespaceAware = false }
            val parser = factory.newSAXParser()
            val handler = object : DefaultHandler() {
                private var inSi = false
                private var inT = false
                private val siText = StringBuilder()

                override fun startElement(uri: String?, localName: String?, qName: String?, attributes: Attributes?) {
                    val tag = localName?.takeIf { it.isNotEmpty() } ?: qName ?: ""
                    if (tag == "si") {
                        inSi = true
                        siText.setLength(0)
                    } else if (inSi && tag == "t") {
                        inT = true
                    }
                }

                override fun characters(ch: CharArray?, start: Int, length: Int) {
                    if (inSi && inT && ch != null) {
                        siText.append(ch, start, length)
                    }
                }

                override fun endElement(uri: String?, localName: String?, qName: String?) {
                    val tag = localName?.takeIf { it.isNotEmpty() } ?: qName ?: ""
                    if (tag == "t") {
                        inT = false
                    } else if (tag == "si") {
                        result.add(siText.toString())
                        inSi = false
                    }
                }
            }
            parser.parse(InputSource(StringReader(xml)), handler)
        }
        return result
    }

    private fun parseWorksheetRows(
        xml: String,
        sharedStrings: List<String>
    ): List<Map<Int, String>> {
        val rows = mutableListOf<Map<Int, String>>()
        runCatching {
            val factory = SAXParserFactory.newInstance().apply { isNamespaceAware = false }
            val parser = factory.newSAXParser()
            val handler = object : DefaultHandler() {
                private var currentRow: MutableMap<Int, String>? = null
                private var fallbackCol = 0
                private var currentCellCol = -1
                private var currentCellType = ""
                private var inV = false
                private var inIsT = false
                private val textBuf = StringBuilder()

                override fun startElement(uri: String?, localName: String?, qName: String?, attributes: Attributes?) {
                    val tag = localName?.takeIf { it.isNotEmpty() } ?: qName ?: ""
                    when (tag) {
                        "row" -> {
                            currentRow = linkedMapOf()
                            fallbackCol = 0
                        }
                        "c" -> {
                            val ref = attributes?.getValue("r")
                            currentCellCol = if (!ref.isNullOrBlank()) {
                                columnIndexFromRef(ref)
                            } else {
                                fallbackCol
                            }
                            fallbackCol = currentCellCol + 1
                            currentCellType = attributes?.getValue("t") ?: "n"
                            textBuf.setLength(0)
                        }
                        "v" -> {
                            inV = true
                            textBuf.setLength(0)
                        }
                        "t" -> {
                            if (currentCellCol >= 0) {
                                inIsT = true
                            }
                        }
                    }
                }

                override fun characters(ch: CharArray?, start: Int, length: Int) {
                    if ((inV || inIsT) && ch != null) {
                        textBuf.append(ch, start, length)
                    }
                }

                override fun endElement(uri: String?, localName: String?, qName: String?) {
                    val tag = localName?.takeIf { it.isNotEmpty() } ?: qName ?: ""
                    when (tag) {
                        "v" -> inV = false
                        "t" -> inIsT = false
                        "c" -> {
                            val rawText = textBuf.toString()
                            val value = when (currentCellType) {
                                "s" -> {
                                    val idx = rawText.trim().toIntOrNull()
                                    if (idx != null && idx in sharedStrings.indices) sharedStrings[idx] else ""
                                }
                                else -> rawText
                            }
                            if (currentCellCol >= 0) {
                                currentRow?.put(currentCellCol, value)
                            }
                            currentCellCol = -1
                            currentCellType = ""
                            textBuf.setLength(0)
                        }
                        "row" -> {
                            currentRow?.let { rows.add(it) }
                            currentRow = null
                        }
                    }
                }
            }
            parser.parse(InputSource(StringReader(xml)), handler)
        }
        return rows
    }

    private fun columnIndexFromRef(cellRef: String): Int {
        var col = 0
        for (ch in cellRef) {
            if (ch.isLetter()) {
                col = col * 26 + (ch.uppercaseChar().code - 'A'.code + 1)
            } else {
                break
            }
        }
        return (col - 1).coerceAtLeast(0)
    }

    private fun parseLongOrNull(raw: String?): Long? {
        if (raw.isNullOrBlank()) return null
        val cleaned = raw.trim().replace(",", "")
        return cleaned.toLongOrNull() ?: cleaned.toDoubleOrNull()?.roundToLong()
    }
}
