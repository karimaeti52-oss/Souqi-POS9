package com.example.core.util

import android.util.Xml
import com.example.data.local.entities.CategoryEntity
import com.example.data.local.entities.ProductEntity
import com.example.data.local.entities.UnitEntity
import com.example.domain.model.ProductImportRow
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Pure offline OOXML (.xlsx) and UTF-8 BOM CSV workbook generator & parser.
 * Zero heavy POI dependency; works 100% offline with Android SAF streams.
 */
object ExcelWorkbookHelper {

    private val EXPORT_HEADERS = listOf(
        "الاسم",
        "الباركود",
        "التصنيف",
        "الوحدة",
        "سعر الشراء",
        "سعر البيع",
        "سعر الجملة",
        "الرصيد",
        "حد التنبيه",
        "بالوزن"
    )

    fun exportProductsToXlsx(
        outputStream: OutputStream,
        products: List<ProductEntity>,
        categories: List<CategoryEntity>,
        units: List<UnitEntity>
    ) {
        val categoryMap = categories.associateBy { it.id }
        val unitMap = units.associateBy { it.id }
        val rows = mutableListOf<List<String>>()
        rows.add(EXPORT_HEADERS)
        products.forEach { p ->
            rows.add(
                listOf(
                    p.name,
                    p.barcode.orEmpty(),
                    categoryMap[p.categoryId]?.name.orEmpty(),
                    unitMap[p.baseUnitId]?.name ?: "قطعة",
                    FormatUtils.formatRawNumber(p.purchasePrice),
                    FormatUtils.formatRawNumber(p.salePrice),
                    FormatUtils.formatRawNumber(p.wholesalePrice),
                    FormatUtils.formatRawNumber(p.currentStock),
                    FormatUtils.formatRawNumber(p.minStockAlert),
                    if (p.isWeighted) "نعم" else "لا"
                )
            )
        }
        writeSimpleXlsx(outputStream, "المنتجات", rows)
    }

    fun exportProductsToCsv(
        outputStream: OutputStream,
        products: List<ProductEntity>,
        categories: List<CategoryEntity>,
        units: List<UnitEntity>
    ) {
        val categoryMap = categories.associateBy { it.id }
        val unitMap = units.associateBy { it.id }
        val sb = StringBuilder()
        sb.appendLine(EXPORT_HEADERS.joinToString(",") { csvEscape(it) })
        products.forEach { p ->
            val cols = listOf(
                p.name,
                p.barcode.orEmpty(),
                categoryMap[p.categoryId]?.name.orEmpty(),
                unitMap[p.baseUnitId]?.name ?: "قطعة",
                FormatUtils.formatRawNumber(p.purchasePrice),
                FormatUtils.formatRawNumber(p.salePrice),
                FormatUtils.formatRawNumber(p.wholesalePrice),
                FormatUtils.formatRawNumber(p.currentStock),
                FormatUtils.formatRawNumber(p.minStockAlert),
                if (p.isWeighted) "نعم" else "لا"
            )
            sb.appendLine(cols.joinToString(",") { csvEscape(it) })
        }
        // UTF-8 BOM for Arabic Excel compatibility
        outputStream.write(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()))
        outputStream.write(sb.toString().toByteArray(Charsets.UTF_8))
        outputStream.flush()
    }

    fun parseProductsFromStream(
        inputStream: InputStream,
        fileNameOrMime: String = ""
    ): List<ProductImportRow> {
        val bytes = inputStream.readBytes()
        if (bytes.isEmpty()) return emptyList()
        val isZip = bytes.size >= 2 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()
        val tableRows = if (isZip || fileNameOrMime.endsWith(".xlsx", ignoreCase = true)) {
            readSimpleXlsx(ByteArrayInputStream(bytes))
        } else {
            readCsvRows(bytes)
        }
        return mapRowsToProductImports(tableRows)
    }

    fun writeSimpleXlsx(
        outputStream: OutputStream,
        sheetTitle: String,
        rows: List<List<String>>
    ) {
        val safeTitle = escapeXml(sheetTitle.take(30).ifBlank { "Sheet1" })
        ZipOutputStream(outputStream).use { zip ->
            zip.putNextEntry(ZipEntry("[Content_Types].xml"))
            zip.write(CONTENT_TYPES_XML.toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("_rels/.rels"))
            zip.write(ROOT_RELS_XML.toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("xl/workbook.xml"))
            zip.write(workbookXml(safeTitle).toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("xl/_rels/workbook.xml.rels"))
            zip.write(WORKBOOK_RELS_XML.toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("xl/worksheets/sheet1.xml"))
            zip.write(sheetXml(rows).toByteArray(Charsets.UTF_8))
            zip.closeEntry()
        }
    }

    fun readSimpleXlsx(inputStream: InputStream): List<List<String>> {
        var sharedStringsBytes: ByteArray? = null
        var sheetBytes: ByteArray? = null

        ZipInputStream(inputStream).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    when (entry.name) {
                        "xl/sharedStrings.xml" -> sharedStringsBytes = zip.readBytes()
                        "xl/worksheets/sheet1.xml" -> sheetBytes = zip.readBytes()
                        else -> if (sheetBytes == null && entry.name.startsWith("xl/worksheets/sheet") && entry.name.endsWith(".xml")) {
                            sheetBytes = zip.readBytes()
                        }
                    }
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }

        val sharedStrings = sharedStringsBytes?.let { parseSharedStrings(it) } ?: emptyList()
        val sheet = sheetBytes ?: return emptyList()
        return parseSheetXml(sheet, sharedStrings)
    }

    private fun parseSharedStrings(bytes: ByteArray): List<String> {
        val result = mutableListOf<String>()
        val parser = Xml.newPullParser()
        parser.setInput(ByteArrayInputStream(bytes), "UTF-8")
        var inSi = false
        var inT = false
        val current = StringBuilder()
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "si" -> {
                            inSi = true
                            current.clear()
                        }
                        "t" -> if (inSi) inT = true
                    }
                }
                XmlPullParser.TEXT -> if (inSi && inT) current.append(parser.text)
                XmlPullParser.END_TAG -> {
                    when (parser.name) {
                        "t" -> inT = false
                        "si" -> {
                            inSi = false
                            result.add(current.toString())
                        }
                    }
                }
            }
            event = parser.next()
        }
        return result
    }

    private fun parseSheetXml(bytes: ByteArray, sharedStrings: List<String>): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val parser = Xml.newPullParser()
        parser.setInput(ByteArrayInputStream(bytes), "UTF-8")

        var currentRow = mutableListOf<String>()
        var cellType = ""
        var cellColIndex = -1
        var inCell = false
        var inV = false
        var inT = false
        val valueBuilder = StringBuilder()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "row" -> currentRow = mutableListOf()
                        "c" -> {
                            inCell = true
                            cellType = parser.getAttributeValue(null, "t").orEmpty()
                            val ref = parser.getAttributeValue(null, "r").orEmpty()
                            cellColIndex = columnIndexFromRef(ref).let { if (it >= 0) it else currentRow.size }
                            valueBuilder.clear()
                        }
                        "v" -> if (inCell) inV = true
                        "t" -> if (inCell) inT = true
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inV || inT) valueBuilder.append(parser.text)
                }
                XmlPullParser.END_TAG -> {
                    when (parser.name) {
                        "v" -> inV = false
                        "t" -> inT = false
                        "c" -> {
                            val raw = valueBuilder.toString()
                            val resolved = when (cellType) {
                                "s" -> raw.toIntOrNull()?.let { sharedStrings.getOrNull(it) } ?: raw
                                else -> raw
                            }
                            while (currentRow.size < cellColIndex) currentRow.add("")
                            if (cellColIndex == currentRow.size) currentRow.add(resolved)
                            else if (cellColIndex in currentRow.indices) currentRow[cellColIndex] = resolved
                            inCell = false
                        }
                        "row" -> {
                            if (currentRow.any { it.isNotBlank() }) rows.add(currentRow)
                        }
                    }
                }
            }
            event = parser.next()
        }
        return rows
    }

    private fun readCsvRows(bytes: ByteArray): List<List<String>> {
        var text = bytes.toString(Charsets.UTF_8)
        if (text.startsWith("\uFEFF")) text = text.substring(1)
        val rows = mutableListOf<List<String>>()
        text.lineSequence().forEach { line ->
            if (line.isBlank()) return@forEach
            rows.add(parseCsvLine(line))
        }
        return rows
    }

    private fun parseCsvLine(line: String): List<String> {
        val out = mutableListOf<String>()
        val cur = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            if (ch == '"') {
                if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                    cur.append('"')
                    i++
                } else {
                    inQuotes = !inQuotes
                }
            } else if ((ch == ',' || ch == ';') && !inQuotes) {
                out.add(cur.toString().trim())
                cur.clear()
            } else {
                cur.append(ch)
            }
            i++
        }
        out.add(cur.toString().trim())
        return out
    }

    private fun mapRowsToProductImports(rows: List<List<String>>): List<ProductImportRow> {
        if (rows.isEmpty()) return emptyList()
        val first = rows.first()
        val hasHeader = first.any { h ->
            val low = h.lowercase()
            h.contains("الاسم") || h.contains("الباركود") || low.contains("name") || low.contains("barcode") || low.contains("price")
        }
        val dataRows = if (hasHeader) rows.drop(1) else rows

        return dataRows.mapNotNull { cols ->
            val name = cols.getOrNull(0)?.trim().orEmpty()
            if (name.isBlank()) return@mapNotNull null
            val barcode = cols.getOrNull(1)?.trim()?.takeIf { it.isNotBlank() }
            val category = cols.getOrNull(2)?.trim()?.takeIf { it.isNotBlank() }
            val unit = cols.getOrNull(3)?.trim()?.takeIf { it.isNotBlank() }
            val purchasePrice = cols.getOrNull(4)?.trim()?.toDoubleOrNull() ?: 0.0
            val salePrice = cols.getOrNull(5)?.trim()?.toDoubleOrNull() ?: 0.0
            val wholesalePrice = cols.getOrNull(6)?.trim()?.toDoubleOrNull() ?: 0.0
            val stock = cols.getOrNull(7)?.trim()?.toDoubleOrNull() ?: 0.0
            val minAlert = cols.getOrNull(8)?.trim()?.toDoubleOrNull() ?: 5.0
            val weightedFlag = cols.getOrNull(9)?.trim()?.lowercase().orEmpty()
            val isWeighted = weightedFlag in setOf("نعم", "yes", "true", "1", "وزن", "كغ") ||
                unit?.contains("كغ") == true || unit?.contains("كيلو") == true || unit?.contains("لتر") == true

            ProductImportRow(
                name = name,
                barcode = barcode,
                categoryName = category,
                unitName = unit,
                purchasePrice = purchasePrice,
                salePrice = salePrice,
                wholesalePrice = wholesalePrice,
                currentStock = stock,
                minStockAlert = minAlert,
                isWeighted = isWeighted
            )
        }
    }

    private fun columnIndexFromRef(ref: String): Int {
        if (ref.isBlank()) return -1
        var idx = 0
        var found = false
        for (ch in ref) {
            if (ch in 'A'..'Z') {
                found = true
                idx = idx * 26 + (ch - 'A' + 1)
            } else if (ch in 'a'..'z') {
                found = true
                idx = idx * 26 + (ch - 'a' + 1)
            } else break
        }
        return if (found) idx - 1 else -1
    }

    private fun columnName(index: Int): String {
        var n = index + 1
        val sb = StringBuilder()
        while (n > 0) {
            val rem = (n - 1) % 26
            sb.append(('A'.code + rem).toChar())
            n = (n - 1) / 26
        }
        return sb.reverse().toString()
    }

    private fun sheetXml(rows: List<List<String>>): String {
        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sb.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
        sb.append("""<sheetViews><sheetView rightToLeft="1" workbookViewId="0"/></sheetViews>""")
        sb.append("<sheetData>")
        rows.forEachIndexed { rIdx, cols ->
            val rNum = rIdx + 1
            sb.append("""<row r="$rNum">""")
            cols.forEachIndexed { cIdx, cellVal ->
                val ref = "${columnName(cIdx)}$rNum"
                val num = if (rIdx > 0 && cIdx in 4..8) cellVal.toDoubleOrNull() else null
                if (num != null) {
                    sb.append("""<c r="$ref"><v>$cellVal</v></c>""")
                } else {
                    sb.append("""<c r="$ref" t="inlineStr"><is><t>${escapeXml(cellVal)}</t></is></c>""")
                }
            }
            sb.append("</row>")
        }
        sb.append("</sheetData></worksheet>")
        return sb.toString()
    }

    private fun workbookXml(sheetTitle: String): String =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
            """<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" """ +
            """xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">""" +
            """<sheets><sheet name="$sheetTitle" sheetId="1" r:id="rId1"/></sheets></workbook>"""

    private fun csvEscape(v: String): String {
        val needsQuotes = v.contains(',') || v.contains('"') || v.contains('\n')
        val escaped = v.replace("\"", "\"\"")
        return if (needsQuotes) "\"$escaped\"" else escaped
    }

    private fun escapeXml(s: String): String = s
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")

    private const val CONTENT_TYPES_XML =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
            """<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""" +
            """<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""" +
            """<Default Extension="xml" ContentType="application/xml"/>""" +
            """<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>""" +
            """<Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>""" +
            """</Types>"""

    private const val ROOT_RELS_XML =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
            """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""" +
            """<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>""" +
            """</Relationships>"""

    private const val WORKBOOK_RELS_XML =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
            """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""" +
            """<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>""" +
            """</Relationships>"""
}
