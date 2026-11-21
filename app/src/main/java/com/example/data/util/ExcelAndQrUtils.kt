package com.example.data.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.example.data.model.LogisticsGeoPresets
import com.example.data.model.Workspace
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.util.zip.ZipInputStream

data class ExcelOrderDraft(
    val rowNumber: Int,
    val merchantName: String,
    val merchantPhone: String,
    val customerName: String,
    val customerPhone: String,
    val governorate: String,
    val region: String,
    val address: String,
    val parcelDetails: String,
    val weightKg: Double,
    val codAmount: Double,
    val deliveryFee: Double,
    val pickupCommission: Double,
    val driverCommission: Double,
    val trackingCode: String,
    val qrCode: String,
    val dropoffLat: Double,
    val dropoffLng: Double,
    val notes: String?
)

object QrBitmapGenerator {
    fun generateQrBitmap(content: String, sizePx: Int = 360): ImageBitmap? {
        val clean = content.trim()
        if (clean.isEmpty()) return null
        return try {
            val hints = mapOf(
                EncodeHintType.CHARACTER_SET to "UTF-8",
                EncodeHintType.MARGIN to 1
            )
            val matrix = QRCodeWriter().encode(clean, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
            val width = matrix.width
            val height = matrix.height
            val pixels = IntArray(width * height)
            for (y in 0 until height) {
                val offset = y * width
                for (x in 0 until width) {
                    pixels[offset + x] = if (matrix.get(x, y)) AndroidColor.BLACK else AndroidColor.WHITE
                }
            }
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            bitmap.setPixels(pixels, 0, width, 0, 0, width, height)
            bitmap.asImageBitmap()
        } catch (_: Exception) {
            null
        }
    }
}

object ExcelSheetParser {

    fun sampleJordanCsvTemplate(): String = buildString {
        appendLine("العميل,هاتف العميل,المحافظة,المنطقة,العنوان,تفاصيل الطرد,COD,رسوم التوصيل,عمولة الاستلام,عمولة التوصيل,رمز QR,ملاحظات")
        appendLine("يزيد الطراونة,0795112233,العاصمة عمّان,خلدا / دابوق,شارع الملك عبدالله الثاني - عمارة 14,حذاء رياضي مقاس 43,35.0,3.0,1.0,1.8,MSD-QR-201,التسليم بعد الساعة 3")
        appendLine("راما الخصاونة,0786445566,إربد,وسط إربد / الحي الشرقي,قرب دوار القبة - الطابق الثاني,مستحضرات تجميل,28.5,4.5,1.2,2.4,MSD-QR-202,الاتصال قبل الوصول")
        appendLine("عمر المعايطة,0777889900,الكرك,مؤتة / المزار الجنوبي,الشارع العام مقابل الجامعة,إكسسوارات هواتف,45.0,5.5,1.5,3.0,MSD-QR-203,قابل للكسر")
    }

    fun parseUri(
        context: Context,
        uri: Uri,
        workspace: Workspace?,
        defaultMerchantName: String,
        defaultMerchantPhone: String
    ): List<ExcelOrderDraft> {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IllegalStateException("تعذر قراءة الملف المختار")
        val isZipXlsx = bytes.size >= 2 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte()
        val rows = if (isZipXlsx) {
            parseXlsxBytes(bytes)
        } else {
            val text = bytes.toString(Charsets.UTF_8).removePrefix("\uFEFF")
            parseDelimitedRows(text)
        }
        return rowsToDrafts(rows, workspace, defaultMerchantName, defaultMerchantPhone)
    }

    fun parseDelimitedText(
        rawText: String,
        workspace: Workspace?,
        defaultMerchantName: String,
        defaultMerchantPhone: String
    ): List<ExcelOrderDraft> {
        val cleaned = rawText.removePrefix("\uFEFF").trim()
        if (cleaned.isEmpty()) return emptyList()
        val rows = parseDelimitedRows(cleaned)
        return rowsToDrafts(rows, workspace, defaultMerchantName, defaultMerchantPhone)
    }

    internal fun parseDelimitedRows(text: String): List<List<String>> {
        val lines = text.lines().filter { it.isNotBlank() }
        if (lines.isEmpty()) return emptyList()
        val firstLine = lines.first()
        val delimiter = when {
            firstLine.contains('\t') -> '\t'
            firstLine.count { it == ';' } > firstLine.count { it == ',' } -> ';'
            else -> ','
        }
        return lines.map { parseCsvLine(it, delimiter) }
    }

    private fun parseCsvLine(line: String, delimiter: Char): List<String> {
        val out = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' -> {
                    if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                        current.append('"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                ch == delimiter && !inQuotes -> {
                    out.add(current.toString().trim())
                    current.clear()
                }
                else -> current.append(ch)
            }
            i++
        }
        out.add(current.toString().trim())
        return out
    }

    private fun parseXlsxBytes(bytes: ByteArray): List<List<String>> {
        var sharedStringsBytes: ByteArray? = null
        var firstSheetBytes: ByteArray? = null

        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                val entryName = entry.name.lowercase()
                if (!entry.isDirectory) {
                    when {
                        entryName == "xl/sharedstrings.xml" -> sharedStringsBytes = zis.readBytes()
                        entryName == "xl/worksheets/sheet1.xml" -> firstSheetBytes = zis.readBytes()
                        entryName.startsWith("xl/worksheets/sheet") && entryName.endsWith(".xml") && firstSheetBytes == null -> {
                            firstSheetBytes = zis.readBytes()
                        }
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }

        val sheetData = firstSheetBytes
            ?: throw IllegalStateException("ملف Excel لا يحتوي على ورقة بيانات صالحة (sheet1.xml)")
        val sharedStrings = sharedStringsBytes?.let { parseSharedStrings(ByteArrayInputStream(it)) }.orEmpty()
        return parseWorksheetXml(ByteArrayInputStream(sheetData), sharedStrings)
    }

    private fun parseSharedStrings(stream: InputStream): List<String> {
        val list = mutableListOf<String>()
        val parser = XmlPullParserFactory.newInstance().newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(stream, "UTF-8")

        var inSi = false
        var inText = false
        val sb = StringBuilder()
        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "si" -> {
                        inSi = true
                        sb.clear()
                    }
                    "t" -> if (inSi) inText = true
                }
                XmlPullParser.TEXT -> if (inSi && inText) sb.append(parser.text)
                XmlPullParser.END_TAG -> when (parser.name) {
                    "t" -> inText = false
                    "si" -> {
                        inSi = false
                        list.add(sb.toString())
                    }
                }
            }
            eventType = parser.next()
        }
        return list
    }

    private fun parseWorksheetXml(stream: InputStream, sharedStrings: List<String>): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val parser = XmlPullParserFactory.newInstance().newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(stream, "UTF-8")

        var currentRow = mutableListOf<String>()
        var currentColIndex = 0
        var currentCellType: String? = null
        var inValueTag = false
        var inInlineTextTag = false
        val cellBuffer = StringBuilder()

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "row" -> currentRow = mutableListOf()
                    "c" -> {
                        currentCellType = parser.getAttributeValue(null, "t")
                        val ref = parser.getAttributeValue(null, "r")
                        currentColIndex = if (ref != null) columnIndexFromRef(ref) else currentRow.size
                        cellBuffer.clear()
                    }
                    "v" -> inValueTag = true
                    "t" -> if (currentCellType == "inlineStr") inInlineTextTag = true
                }
                XmlPullParser.TEXT -> if (inValueTag || inInlineTextTag) cellBuffer.append(parser.text)
                XmlPullParser.END_TAG -> when (parser.name) {
                    "v" -> inValueTag = false
                    "t" -> inInlineTextTag = false
                    "c" -> {
                        val rawVal = cellBuffer.toString()
                        val resolved = when (currentCellType) {
                            "s" -> rawVal.toIntOrNull()?.let { sharedStrings.getOrNull(it) } ?: rawVal
                            else -> rawVal
                        }.trim()
                        while (currentRow.size <= currentColIndex) {
                            currentRow.add("")
                        }
                        currentRow[currentColIndex] = resolved
                        currentCellType = null
                    }
                    "row" -> {
                        if (currentRow.any { it.isNotBlank() }) {
                            rows.add(currentRow)
                        }
                    }
                }
            }
            eventType = parser.next()
        }
        return rows
    }

    private fun columnIndexFromRef(cellRef: String): Int {
        var col = 0
        for (ch in cellRef) {
            if (ch.isLetter()) {
                col = col * 26 + (ch.uppercaseChar() - 'A' + 1)
            } else {
                break
            }
        }
        return (col - 1).coerceAtLeast(0)
    }

    private fun rowsToDrafts(
        rows: List<List<String>>,
        workspace: Workspace?,
        defaultMerchantName: String,
        defaultMerchantPhone: String
    ): List<ExcelOrderDraft> {
        if (rows.isEmpty()) return emptyList()

        val firstRow = rows.first().map { it.trim().lowercase() }
        val looksLikeHeader = firstRow.any { cell ->
            cell.contains("عميل") || cell.contains("customer") ||
                cell.contains("هاتف") || cell.contains("phone") ||
                cell.contains("محافظة") || cell.contains("governorate") ||
                cell.contains("cod") || cell.contains("qr")
        }

        val headerRow = if (looksLikeHeader) firstRow else emptyList()
        val dataRows = if (looksLikeHeader) rows.drop(1) else rows

        fun colIndex(vararg keywords: String): Int? {
            if (headerRow.isEmpty()) return null
            return headerRow.indexOfFirst { hdr -> keywords.any { kw -> hdr.contains(kw) } }
                .takeIf { it >= 0 }
        }

        val customerCol = colIndex("اسم العميل", "العميل", "customer_name", "customer") ?: 0
        val customerPhoneCol = colIndex("هاتف العميل", "رقم العميل", "رقم الهاتف", "الهاتف", "customer_phone", "phone", "mobile") ?: 1
        val govCol = colIndex("المحافظة", "governorate", "gov", "city") ?: 2
        val regionCol = colIndex("المنطقة", "اللواء", "region", "area", "zone") ?: 3
        val addressCol = colIndex("العنوان", "address", "location") ?: 4
        val detailsCol = colIndex("تفاصيل", "الطرد", "المحتوى", "parcel", "details", "item") ?: 5
        val codCol = colIndex("cod", "التحصيل", "مبلغ التحصيل", "المبلغ", "price", "amount") ?: 6
        val feeCol = colIndex("رسوم التوصيل", "أجرة التوصيل", "التوصيل", "delivery_fee", "fee") ?: 7
        val pickupCommCol = colIndex("عمولة الاستلام", "استلام", "pickup_commission", "pickup") ?: 8
        val driverCommCol = colIndex("عمولة التوصيل", "عمولة السائق", "driver_commission", "driver_comm") ?: 9
        val qrCol = colIndex("qr", "رمز qr", "التتبع", "tracking") ?: 10
        val notesCol = colIndex("ملاحظات", "notes", "note") ?: 11
        val merchantCol = colIndex("التاجر", "المتجر", "merchant_name", "merchant")
        val merchantPhoneCol = colIndex("هاتف التاجر", "merchant_phone")
        val weightCol = colIndex("الوزن", "weight")

        val safeMerchant = defaultMerchantName.trim().ifBlank { "تاجر MS Delivery" }
        val safeMerchantPhone = defaultMerchantPhone.trim().ifBlank { "0790000000" }

        return dataRows.mapIndexedNotNull { idx, row ->
            fun cellAt(col: Int?): String = if (col != null && col in row.indices) row[col].trim() else ""

            val custName = cellAt(customerCol)
            val custPhone = cellAt(customerPhoneCol)
            if (custName.isBlank() && custPhone.isBlank()) return@mapIndexedNotNull null

            val zone = LogisticsGeoPresets.findZone(cellAt(govCol), cellAt(regionCol))
            val fee = cellAt(feeCol).toDoubleOrNull()
                ?: workspace?.defaultDeliveryFee
                ?: zone.defaultDeliveryFee
            val pickupComm = cellAt(pickupCommCol).toDoubleOrNull()
                ?: workspace?.resolvePickupCommission(fee)
                ?: 1.0
            val driverComm = cellAt(driverCommCol).toDoubleOrNull()
                ?: workspace?.resolveDriverCommission(fee)
                ?: 2.0
            val cod = cellAt(codCol).toDoubleOrNull() ?: 0.0
            val weight = cellAt(weightCol).toDoubleOrNull()?.coerceAtLeast(0.1) ?: 1.0
            val rawQr = cellAt(qrCol)
            val randomSuffix = (1000..9999).random()
            val tracking = rawQr.takeIf { it.length >= 3 }?.take(32) ?: "MSD-$randomSuffix"
            val qr = rawQr.takeIf { it.length >= 3 }?.take(64) ?: tracking

            ExcelOrderDraft(
                rowNumber = idx + 1,
                merchantName = cellAt(merchantCol).ifBlank { safeMerchant },
                merchantPhone = cellAt(merchantPhoneCol).ifBlank { safeMerchantPhone },
                customerName = custName.ifBlank { "عميل #${idx + 1}" },
                customerPhone = custPhone.ifBlank { "0790000000" },
                governorate = zone.governorate,
                region = cellAt(regionCol).ifBlank { zone.region },
                address = cellAt(addressCol).ifBlank { "${zone.governorate} - ${zone.region}" },
                parcelDetails = cellAt(detailsCol).ifBlank { "طرد تجاري" },
                weightKg = weight,
                codAmount = cod.coerceAtLeast(0.0),
                deliveryFee = fee.coerceAtLeast(0.0),
                pickupCommission = pickupComm.coerceAtLeast(0.0),
                driverCommission = driverComm.coerceAtLeast(0.0),
                trackingCode = tracking,
                qrCode = qr,
                dropoffLat = zone.lat,
                dropoffLng = zone.lng,
                notes = cellAt(notesCol).takeIf { it.isNotBlank() }
            )
        }
    }
}
