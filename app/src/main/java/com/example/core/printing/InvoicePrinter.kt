package com.example.core.printing

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.core.datastore.PrinterPaperFormat
import com.example.core.datastore.StoreSettings
import com.example.core.util.FormatUtils
import com.example.data.local.entities.SaleInvoiceEntity
import com.example.data.local.entities.SaleInvoiceItemEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.UUID

interface InvoicePrintAdapter {
    val name: String
    suspend fun printInvoice(
        context: Context,
        invoice: SaleInvoiceEntity,
        items: List<SaleInvoiceItemEntity>,
        settings: StoreSettings
    ): Result<Unit>
}

object PdfInvoiceGenerator {

    fun generatePdf(
        context: Context,
        invoice: SaleInvoiceEntity,
        items: List<SaleInvoiceItemEntity>,
        settings: StoreSettings
    ): File {
        val outDir = File(context.cacheDir, "invoices").apply { if (!exists()) mkdirs() }
        val outFile = File(outDir, "invoice_${invoice.invoiceNumber}_${settings.printerPaperFormat.name}.pdf")

        val pageWidthPt: Int
        val marginPt: Float
        val baseTextSize: Float

        when (settings.printerPaperFormat) {
            PrinterPaperFormat.THERMAL_58MM -> {
                pageWidthPt = 165 // ~58mm in PostScript points (72 dpi)
                marginPt = 8f
                baseTextSize = 8f
            }
            PrinterPaperFormat.THERMAL_80MM -> {
                pageWidthPt = 226 // ~80mm
                marginPt = 10f
                baseTextSize = 9.5f
            }
            PrinterPaperFormat.A4 -> {
                pageWidthPt = 595 // A4 width
                marginPt = 32f
                baseTextSize = 11.5f
            }
        }

        val contentWidth = (pageWidthPt - marginPt * 2).toInt().coerceAtLeast(100)
        val lines = buildInvoiceLines(invoice, items, settings)

        // Pre-measure height so thermal rolls fit dynamically
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = baseTextSize
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = baseTextSize + 3.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val boldPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = baseTextSize + 0.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        var estimatedHeight = marginPt * 2 + 120f
        if (settings.showLogoOnInvoice && !settings.logoUri.isNullOrBlank()) {
            estimatedHeight += 56f
        }
        for (line in lines) {
            val paint = if (line.isBold) boldPaint else bodyPaint
            val sl = StaticLayout.Builder.obtain(line.text, 0, line.text.length, paint, contentWidth)
                .setAlignment(Layout.Alignment.ALIGN_OPPOSITE)
                .build()
            estimatedHeight += sl.height + 4f
        }

        val finalHeight = if (settings.printerPaperFormat == PrinterPaperFormat.A4) {
            maxOf(842, estimatedHeight.toInt() + 40)
        } else {
            maxOf(320, estimatedHeight.toInt() + 32)
        }

        val pdf = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(pageWidthPt, finalHeight, 1).create()
        val page = pdf.startPage(pageInfo)
        val canvas: Canvas = page.canvas
        canvas.drawColor(Color.WHITE)

        var y = marginPt

        if (settings.showLogoOnInvoice && !settings.logoUri.isNullOrBlank()) {
            loadBitmapFromUri(context, settings.logoUri)?.let { bmp ->
                val logoSize = if (settings.printerPaperFormat == PrinterPaperFormat.A4) 64 else 42
                val scaled = Bitmap.createScaledBitmap(bmp, logoSize, logoSize, true)
                val x = (pageWidthPt - logoSize) / 2f
                canvas.drawBitmap(scaled, x, y, null)
                y += logoSize + 8f
            }
        }

        y = drawCenteredText(canvas, settings.storeName, titlePaint, pageWidthPt.toFloat(), contentWidth, y)
        if (settings.phone.isNotBlank()) {
            y = drawCenteredText(canvas, "هاتف: ${settings.phone}", bodyPaint, pageWidthPt.toFloat(), contentWidth, y)
        }
        if (settings.address.isNotBlank()) {
            y = drawCenteredText(canvas, settings.address, bodyPaint, pageWidthPt.toFloat(), contentWidth, y)
        }
        if (settings.invoiceHeaderNote.isNotBlank()) {
            y = drawCenteredText(canvas, settings.invoiceHeaderNote, bodyPaint, pageWidthPt.toFloat(), contentWidth, y)
        }

        y += 6f
        val linePaint = Paint().apply {
            color = Color.DKGRAY
            strokeWidth = 1f
        }
        canvas.drawLine(marginPt, y, pageWidthPt - marginPt, y, linePaint)
        y += 8f

        for (line in lines) {
            if (line.isDivider) {
                y += 4f
                canvas.drawLine(marginPt, y, pageWidthPt - marginPt, y, linePaint)
                y += 6f
                continue
            }
            val paint = if (line.isBold) boldPaint else bodyPaint
            val sl = StaticLayout.Builder.obtain(line.text, 0, line.text.length, paint, contentWidth)
                .setAlignment(Layout.Alignment.ALIGN_OPPOSITE)
                .build()
            canvas.save()
            canvas.translate(marginPt, y)
            sl.draw(canvas)
            canvas.restore()
            y += sl.height + 4f
        }

        if (settings.invoiceFooterNote.isNotBlank()) {
            y += 8f
            drawCenteredText(canvas, settings.invoiceFooterNote, bodyPaint, pageWidthPt.toFloat(), contentWidth, y)
        }

        pdf.finishPage(page)
        FileOutputStream(outFile).use { pdf.writeTo(it) }
        pdf.close()
        return outFile
    }

    private data class ReceiptLine(
        val text: String,
        val isBold: Boolean = false,
        val isDivider: Boolean = false
    )

    private fun buildInvoiceLines(
        invoice: SaleInvoiceEntity,
        items: List<SaleInvoiceItemEntity>,
        settings: StoreSettings
    ): List<ReceiptLine> {
        val rate = if (invoice.exchangeRateAtSale > 0.0) invoice.exchangeRateAtSale else 1.0
        val curr = invoice.currencyCode
        val list = mutableListOf<ReceiptLine>()
        list += ReceiptLine("فاتورة رقم: #${invoice.invoiceNumber}", isBold = true)
        list += ReceiptLine("التاريخ: ${FormatUtils.formatDateTime(invoice.createdAt)}")
        if (!invoice.customerNameSnapshot.isNullOrBlank()) {
            list += ReceiptLine("الزبون: ${invoice.customerNameSnapshot}")
        }
        list += ReceiptLine("العملة: $curr (سعر الصرف: ${FormatUtils.formatMoney(rate)})")
        list += ReceiptLine("", isDivider = true)

        items.forEachIndexed { idx, item ->
            val unitPriceDisp = item.unitSalePrice / rate
            val lineTotalDisp = item.lineTotal / rate
            list += ReceiptLine(
                "${idx + 1}. ${item.productNameSnapshot}",
                isBold = true
            )
            list += ReceiptLine(
                "   ${FormatUtils.formatQty(item.quantitySold)} ${item.unitNameSnapshot} × ${FormatUtils.formatMoney(unitPriceDisp, curr)} = ${FormatUtils.formatMoney(lineTotalDisp, curr)}"
            )
            if (item.itemDiscount > 0.0) {
                list += ReceiptLine("   خصم الصنف: ${FormatUtils.formatMoney(item.itemDiscount / rate, curr)}")
            }
        }

        list += ReceiptLine("", isDivider = true)
        list += ReceiptLine("المجموع الفرعي: ${FormatUtils.formatMoney(invoice.subtotal / rate, curr)}")
        if (invoice.discountAmount > 0.0) {
            list += ReceiptLine("الخصم: ${FormatUtils.formatMoney(invoice.discountAmount / rate, curr)}")
        }
        list += ReceiptLine("الإجمالي النهائي: ${FormatUtils.formatMoney(invoice.totalAmount / rate, curr)}", isBold = true)
        if (rate != 1.0) {
            list += ReceiptLine("المعادل بالعملة الأساسية: ${FormatUtils.formatMoney(invoice.totalAmount)}")
        }
        list += ReceiptLine("المدفوع: ${FormatUtils.formatMoney(invoice.paidAmount / rate, curr)}")
        if (invoice.remainingDebt > 0.0) {
            list += ReceiptLine("المتبقي (ذمة): ${FormatUtils.formatMoney(invoice.remainingDebt / rate, curr)}", isBold = true)
        }
        if (invoice.changeReturned > 0.0) {
            list += ReceiptLine("الباقي للزبون: ${FormatUtils.formatMoney(invoice.changeReturned / rate, curr)}")
        }
        list += ReceiptLine("", isDivider = true)
        return list
    }

    private fun drawCenteredText(
        canvas: Canvas,
        text: String,
        paint: TextPaint,
        pageWidth: Float,
        contentWidth: Int,
        startY: Float
    ): Float {
        val sl = StaticLayout.Builder.obtain(text, 0, text.length, paint, contentWidth)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .build()
        canvas.save()
        canvas.translate((pageWidth - contentWidth) / 2f, startY)
        sl.draw(canvas)
        canvas.restore()
        return startY + sl.height + 3f
    }

    private fun loadBitmapFromUri(context: Context, uriStr: String): Bitmap? {
        return runCatching {
            if (uriStr.startsWith("content://") || uriStr.startsWith("file://")) {
                context.contentResolver.openInputStream(Uri.parse(uriStr))?.use {
                    BitmapFactory.decodeStream(it)
                }
            } else {
                BitmapFactory.decodeFile(uriStr)
            }
        }.getOrNull()
    }

    fun sharePdf(context: Context, pdfFile: File) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            pdfFile
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "مشاركة الفاتورة PDF"))
    }
}

class AndroidPrintManagerAdapter : InvoicePrintAdapter {
    override val name: String = "طباعة النظام / PDF"

    override suspend fun printInvoice(
        context: Context,
        invoice: SaleInvoiceEntity,
        items: List<SaleInvoiceItemEntity>,
        settings: StoreSettings
    ): Result<Unit> = runCatching {
        val pdfFile = withContext(Dispatchers.IO) {
            PdfInvoiceGenerator.generatePdf(context, invoice, items, settings)
        }
        withContext(Dispatchers.Main) {
            val printManager = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
            val jobName = "Souqi_Invoice_${invoice.invoiceNumber}"
            val adapter = object : PrintDocumentAdapter() {
                override fun onLayout(
                    oldAttributes: PrintAttributes?,
                    newAttributes: PrintAttributes,
                    cancellationSignal: CancellationSignal?,
                    callback: LayoutResultCallback,
                    extras: Bundle?
                ) {
                    if (cancellationSignal?.isCanceled == true) {
                        callback.onLayoutCancelled()
                        return
                    }
                    val info = PrintDocumentInfo.Builder("invoice_${invoice.invoiceNumber}.pdf")
                        .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                        .setPageCount(1)
                        .build()
                    callback.onLayoutFinished(info, true)
                }

                override fun onWrite(
                    pages: Array<out PageRange>,
                    destination: ParcelFileDescriptor,
                    cancellationSignal: CancellationSignal?,
                    callback: WriteResultCallback
                ) {
                    runCatching {
                        FileInputStream(pdfFile).use { input ->
                            FileOutputStream(destination.fileDescriptor).use { output ->
                                input.copyTo(output)
                            }
                        }
                        callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                    }.onFailure {
                        callback.onWriteFailed(it.message)
                    }
                }
            }
            printManager.print(jobName, adapter, null)
        }
    }
}

class BluetoothEscPosAdapter : InvoicePrintAdapter {
    override val name: String = "طابعة بلوتوث ESC/POS"

    @SuppressLint("MissingPermission")
    override suspend fun printInvoice(
        context: Context,
        invoice: SaleInvoiceEntity,
        items: List<SaleInvoiceItemEntity>,
        settings: StoreSettings
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val address = settings.bluetoothPrinterAddress
            require(address.isNotBlank()) { "لم يتم تحديد عنوان طابعة البلوتوث في الإعدادات" }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.BLUETOOTH_CONNECT
                ) == PackageManager.PERMISSION_GRANTED
                require(granted) { "يرجى منح صلاحية البلوتوث للطباعة الحرارية" }
            }
            val bm = context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
            val adapter: BluetoothAdapter = bm.adapter ?: error("البلوتوث غير مدعوم على هذا الجهاز")
            val device = adapter.getRemoteDevice(address)
            val sppUuid = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
            val payload = buildEscPosBytes(invoice, items, settings)
            device.createRfcommSocketToServiceRecord(sppUuid).use { socket ->
                socket.connect()
                socket.outputStream.write(payload)
                socket.outputStream.flush()
            }
        }
    }

    private fun buildEscPosBytes(
        invoice: SaleInvoiceEntity,
        items: List<SaleInvoiceItemEntity>,
        settings: StoreSettings
    ): ByteArray {
        val sb = StringBuilder()
        sb.appendLine(settings.storeName)
        sb.appendLine("Invoice #${invoice.invoiceNumber}")
        sb.appendLine(FormatUtils.formatDateTime(invoice.createdAt))
        sb.appendLine("--------------------------------")
        items.forEach {
            sb.appendLine("${it.productNameSnapshot} x${FormatUtils.formatQty(it.quantitySold)} = ${FormatUtils.formatMoney(it.lineTotal)}")
        }
        sb.appendLine("--------------------------------")
        sb.appendLine("TOTAL: ${FormatUtils.formatMoney(invoice.totalAmount)} ${invoice.currencyCode}")
        sb.appendLine("PAID:  ${FormatUtils.formatMoney(invoice.paidAmount)}")
        sb.appendLine("\n\n\n")
        val initCmd = byteArrayOf(0x1B, 0x40)
        val cutCmd = byteArrayOf(0x1D, 0x56, 0x41, 0x10)
        return initCmd + sb.toString().toByteArray(Charsets.UTF_8) + cutCmd
    }
}
