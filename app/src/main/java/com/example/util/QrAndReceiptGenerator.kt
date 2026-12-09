package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.domain.Booking
import com.example.domain.OfflinePayment
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object QrAndReceiptGenerator {

    fun sha256Hex(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun generateQrBitmap(content: String, sizePx: Int = 512): Bitmap {
        val hints = mapOf(
            EncodeHintType.MARGIN to 1,
            EncodeHintType.CHARACTER_SET to "UTF-8"
        )
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        for (x in 0 until sizePx) {
            for (y in 0 until sizePx) {
                bitmap.setPixel(x, y, if (matrix.get(x, y)) Color.rgb(10, 29, 55) else Color.WHITE)
            }
        }
        return bitmap
    }

    fun buildBookingQrPayload(booking: Booking): String {
        return "GANGASAIL|${booking.bookingNumber}|${booking.verificationCode}|${booking.boatId}|${booking.bookingDate}"
    }

    fun generateBookingReceiptPdf(context: Context, booking: Booking): Result<Uri> = runCatching {
        val receiptsDir = File(context.cacheDir, "receipts").apply { mkdirs() }
        val safeName = booking.bookingNumber.replace(Regex("[^a-zA-Z0-9\\-_]"), "_")
        val outFile = File(receiptsDir, "GangaSail_Receipt_${safeName}.pdf")

        try {
            val document = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
            val page = document.startPage(pageInfo)
            val canvas: Canvas = page.canvas

            val navyPaint = Paint().apply {
                color = Color.rgb(10, 29, 55)
                style = Paint.Style.FILL
            }
            val goldPaint = Paint().apply {
                color = Color.rgb(212, 175, 55)
                style = Paint.Style.FILL
            }
            val titlePaint = Paint().apply {
                color = Color.WHITE
                textSize = 24f
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
                isAntiAlias = true
            }
            val subtitlePaint = Paint().apply {
                color = Color.rgb(214, 244, 246)
                textSize = 12f
                isAntiAlias = true
            }
            val sectionPaint = Paint().apply {
                color = Color.rgb(10, 29, 55)
                textSize = 14f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val bodyPaint = Paint().apply {
                color = Color.rgb(30, 41, 59)
                textSize = 11.5f
                isAntiAlias = true
            }
            val monoBoldPaint = Paint().apply {
                color = Color.rgb(10, 29, 55)
                textSize = 12f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                isAntiAlias = true
            }
            val dividerPaint = Paint().apply {
                color = Color.rgb(226, 221, 211)
                strokeWidth = 1f
            }

            // Header Banner
            canvas.drawRect(0f, 0f, 595f, 108f, navyPaint)
            canvas.drawRect(0f, 108f, 595f, 113f, goldPaint)
            canvas.drawText("GANGASAIL", 36f, 48f, titlePaint)
            canvas.drawText("Varanasi's Official Offline-Settlement Boat Booking Receipt", 36f, 72f, subtitlePaint)
            canvas.drawText("Booking ID: ${booking.bookingNumber}   |   Verification: ${booking.verificationCode}", 36f, 92f, subtitlePaint)

            var y = 148f
            fun drawRow(label: String, value: String, boldValue: Boolean = false) {
                canvas.drawText(label, 36f, y, bodyPaint)
                canvas.drawText(value, 240f, y, if (boldValue) monoBoldPaint else bodyPaint)
                y += 22f
            }

            canvas.drawText("Trip & Passenger Details", 36f, y, sectionPaint)
            y += 22f
            drawRow("Customer Name", booking.customerName)
            drawRow("Contact Phone", booking.customerPhone)
            drawRow("Boat Name", booking.boatName)
            drawRow("Boat Operator", booking.ownerName)
            drawRow("Boarding Ghat", "${booking.ghatName}, Varanasi")
            drawRow("Trip Date & Slot", "${booking.bookingDate}  •  ${booking.timeSlot}")
            drawRow("Passengers", "${booking.passengerCount} guest(s)")
            drawRow("Booking Status", booking.statusEnum().label, boldValue = true)
            drawRow("QR Boarding Status", if (booking.qrVerified) "Verified at Boarding" else "Pending Boarding Scan")

            y += 8f
            canvas.drawLine(36f, y, 559f, y, dividerPaint)
            y += 26f

            canvas.drawText("Transparent Price & Commission Breakdown", 36f, y, sectionPaint)
            y += 22f
            drawRow("Owner Base Price (100% to Operator)", "₹%.2f".format(booking.basePrice))
            drawRow("Agent Commission (${(booking.agentCommissionRate * 100).toInt()}%)", "₹%.2f".format(booking.agentCommissionAmount))
            drawRow("Platform Commission (${(booking.platformCommissionRate * 100).toInt()}%)", "₹%.2f".format(booking.platformCommissionAmount))
            drawRow("Final Customer Price", "₹%.2f".format(booking.finalPrice), boldValue = true)
            drawRow("Offline Cash Paid (Admin Verified)", "₹%.2f".format(booking.amountPaid), boldValue = true)
            drawRow("Outstanding Balance Due", "₹%.2f".format(booking.outstandingBalance), boldValue = true)
            drawRow("Payment Mode", "100% Offline Cash Settlement Only")

            y += 12f
            canvas.drawLine(36f, y, 559f, y, dividerPaint)
            y += 24f

            // QR Code
            val qrBitmap = generateQrBitmap(buildBookingQrPayload(booking), 160)
            canvas.drawBitmap(qrBitmap, 36f, y, null)
            canvas.drawText("Boarding Verification QR", 216f, y + 26f, sectionPaint)
            canvas.drawText("Code: ${booking.verificationCode}", 216f, y + 50f, monoBoldPaint)
            canvas.drawText("Show this QR to the authorized Boat Owner at", 216f, y + 74f, bodyPaint)
            canvas.drawText("${booking.ghatName} before boarding.", 216f, y + 92f, bodyPaint)
            canvas.drawText("Note: QR verification confirms boarding only.", 216f, y + 118f, bodyPaint)
            canvas.drawText("All cash payments are verified exclusively by GangaSail Admin.", 216f, y + 136f, bodyPaint)

            val generatedAt = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH).format(Date())
            canvas.drawText("Generated by GangaSail Varanasi  •  $generatedAt", 36f, 812f, bodyPaint)

            document.finishPage(page)
            FileOutputStream(outFile).use { fos -> document.writeTo(fos) }
            document.close()
        } catch (_: IllegalStateException) {
            writeMinimalTextPdf(outFile, booking)
        }

        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
    }

    private fun writeMinimalTextPdf(outFile: File, booking: Booking) {
        val lines = listOf(
            "GANGASAIL - VARANASI BOAT BOOKING RECEIPT",
            "Booking: ${booking.bookingNumber} | Verification: ${booking.verificationCode}",
            "Customer: ${booking.customerName} (${booking.customerPhone})",
            "Boat: ${booking.boatName} | Ghat: ${booking.ghatName}, Varanasi",
            "Date & Slot: ${booking.bookingDate} - ${booking.timeSlot}",
            "Base Price: INR %.2f | Agent: INR %.2f | Platform: INR %.2f".format(
                booking.basePrice, booking.agentCommissionAmount, booking.platformCommissionAmount
            ),
            "Final Price: INR %.2f | Paid: INR %.2f | Balance: INR %.2f".format(
                booking.finalPrice, booking.amountPaid, booking.outstandingBalance
            ),
            "Status: ${booking.statusEnum().label} | 100% Offline Cash Settlement"
        )
        val streamContent = buildString {
            append("BT\n/F1 11 Tf\n40 780 Td\n16 TL\n")
            lines.forEachIndexed { idx, line ->
                val clean = line.replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)")
                if (idx == 0) append("($clean) Tj\n") else append("T* ($clean) Tj\n")
            }
            append("ET")
        }
        val streamBytes = streamContent.toByteArray(Charsets.US_ASCII)
        val pdf = buildString {
            append("%PDF-1.4\n")
            append("1 0 obj << /Type /Catalog /Pages 2 0 R >> endobj\n")
            append("2 0 obj << /Type /Pages /Kids [3 0 R] /Count 1 >> endobj\n")
            append("3 0 obj << /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Resources << /Font << /F1 4 0 R >> >> /Contents 5 0 R >> endobj\n")
            append("4 0 obj << /Type /Font /Subtype /Type1 /BaseFont /Helvetica >> endobj\n")
            append("5 0 obj << /Length ${streamBytes.size} >>\nstream\n")
            append(streamContent)
            append("\nendstream endobj\n")
            append("xref\n0 6\n0000000000 65535 f \n")
            append("trailer << /Size 6 /Root 1 0 R >>\nstartxref\n0\n%%EOF")
        }
        outFile.writeBytes(pdf.toByteArray(Charsets.US_ASCII))
    }

    fun exportFinancialCsv(
        context: Context,
        bookings: List<Booking>,
        payments: List<OfflinePayment>
    ): Result<Uri> = runCatching {
        val reportsDir = File(context.cacheDir, "reports").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.ENGLISH).format(Date())
        val outFile = File(reportsDir, "GangaSail_Financial_Ledger_$stamp.csv")

        val sb = StringBuilder()
        sb.appendLine("RecordType,Reference,BookingNumber,Customer,Owner,Ghat,BasePrice,AgentComm,PlatformComm,FinalPrice,AmountPaid,Outstanding,Status,MethodOrCollector")
        bookings.forEach { b ->
            sb.appendLine(
                listOf(
                    "BOOKING",
                    b.verificationCode,
                    b.bookingNumber,
                    csvEscape(b.customerName),
                    csvEscape(b.ownerName),
                    csvEscape(b.ghatName),
                    "%.2f".format(b.basePrice),
                    "%.2f".format(b.agentCommissionAmount),
                    "%.2f".format(b.platformCommissionAmount),
                    "%.2f".format(b.finalPrice),
                    "%.2f".format(b.amountPaid),
                    "%.2f".format(b.outstandingBalance),
                    b.status,
                    "Offline Settlement"
                ).joinToString(",")
            )
        }
        payments.forEach { p ->
            sb.appendLine(
                listOf(
                    "PAYMENT",
                    csvEscape(p.referenceNumber),
                    p.bookingNumber,
                    p.customerId,
                    p.ownerId,
                    "Varanasi",
                    "",
                    "",
                    "",
                    "",
                    "%.2f".format(p.amount),
                    "",
                    p.paymentStatus,
                    csvEscape("${p.methodEnum().label} (${p.collectorName})")
                ).joinToString(",")
            )
        }
        outFile.writeText(sb.toString())
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
    }

    private fun csvEscape(value: String): String {
        val escaped = value.replace("\"", "\"\"")
        return "\"$escaped\""
    }

    fun shareFileUri(context: Context, uri: Uri, mimeType: String, chooserTitle: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }
}
