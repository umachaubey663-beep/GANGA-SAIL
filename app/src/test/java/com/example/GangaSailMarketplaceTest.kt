package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.domain.Booking
import com.example.domain.BookingStatus
import com.example.domain.CommissionEngine
import com.example.domain.OfflinePayment
import com.example.domain.OfflinePaymentMethod
import com.example.domain.PaymentStatus
import com.example.util.QrAndReceiptGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GangaSailMarketplaceTest {

    @Test
    fun `agent booking commission calculation matches exact 400-20-60-480 breakdown`() {
        val breakdown = CommissionEngine.calculateBreakdown(
            basePrice = 400.0,
            platformRate = 0.15,
            agentRate = 0.05,
            hasValidAgent = true
        )
        assertEquals(400.0, breakdown.ownerBasePrice, 0.001)
        assertEquals(20.0, breakdown.agentCommissionAmount, 0.001)
        assertEquals(60.0, breakdown.platformCommissionAmount, 0.001)
        assertEquals(480.0, breakdown.finalCustomerPrice, 0.001)
    }

    @Test
    fun `direct customer booking calculation matches exact 400-0-60-460 breakdown`() {
        val breakdown = CommissionEngine.calculateBreakdown(
            basePrice = 400.0,
            platformRate = 0.15,
            agentRate = 0.05,
            hasValidAgent = false
        )
        assertEquals(400.0, breakdown.ownerBasePrice, 0.001)
        assertEquals(0.0, breakdown.agentCommissionAmount, 0.001)
        assertEquals(60.0, breakdown.platformCommissionAmount, 0.001)
        assertEquals(460.0, breakdown.finalCustomerPrice, 0.001)
    }

    @Test
    fun `rounding accurately preserves 2 decimal places`() {
        val breakdown = CommissionEngine.calculateBreakdown(
            basePrice = 333.33,
            platformRate = 0.15,
            agentRate = 0.05,
            hasValidAgent = true
        )
        assertEquals(333.33, breakdown.ownerBasePrice, 0.001)
        assertEquals(16.67, breakdown.agentCommissionAmount, 0.001)
        assertEquals(50.00, breakdown.platformCommissionAmount, 0.001)
        assertEquals(400.00, breakdown.finalCustomerPrice, 0.001)
    }

    @Test
    fun `offline payment validation blocks overpayment, future date, and duplicate reference`() {
        val now = 1_750_000_000_000L
        val booking = Booking(
            id = "bk1",
            bookingNumber = "GS-2026-1001",
            customerId = "c1",
            finalPrice = 480.0,
            amountPaid = 200.0,
            outstandingBalance = 280.0,
            status = BookingStatus.PARTIALLY_PAID.name
        )
        val existing = listOf(
            OfflinePayment(
                id = "p1",
                bookingId = "bk1",
                referenceNumber = "CASH-001",
                paymentStatus = PaymentStatus.VERIFIED.name
            )
        )

        // Valid partial payment
        assertTrue(
            CommissionEngine.validateOfflinePayment(
                booking = booking,
                amount = 100.0,
                collectionDateMillis = now - 1000L,
                referenceNumber = "CASH-002",
                existingPayments = existing,
                nowMillis = now
            ).isSuccess
        )

        // Overpayment blocked
        assertTrue(
            CommissionEngine.validateOfflinePayment(
                booking = booking,
                amount = 300.0,
                collectionDateMillis = now - 1000L,
                referenceNumber = "CASH-003",
                existingPayments = existing,
                nowMillis = now
            ).isFailure
        )

        // Duplicate reference blocked
        assertTrue(
            CommissionEngine.validateOfflinePayment(
                booking = booking,
                amount = 50.0,
                collectionDateMillis = now - 1000L,
                referenceNumber = "cash-001",
                existingPayments = existing,
                nowMillis = now
            ).isFailure
        )

        // Future collection date blocked
        assertTrue(
            CommissionEngine.validateOfflinePayment(
                booking = booking,
                amount = 50.0,
                collectionDateMillis = now + 500_000L,
                referenceNumber = "CASH-004",
                existingPayments = existing,
                nowMillis = now
            ).isFailure
        )
    }

    @Test
    fun `agent commission eligibility requires completed fully paid non-self booking`() {
        val eligible = Booking(
            customerId = "cust1",
            agentId = "agent1",
            agentCommissionAmount = 20.0,
            finalPrice = 480.0,
            amountPaid = 480.0,
            outstandingBalance = 0.0,
            status = BookingStatus.COMPLETED.name
        )
        assertTrue(CommissionEngine.isEligibleForAgentCommissionCredit(eligible))

        val cancelled = eligible.copy(status = BookingStatus.CANCELLED.name)
        assertFalse(CommissionEngine.isEligibleForAgentCommissionCredit(cancelled))

        val unpaid = eligible.copy(amountPaid = 200.0, outstandingBalance = 280.0)
        assertFalse(CommissionEngine.isEligibleForAgentCommissionCredit(unpaid))

        val selfReferral = eligible.copy(customerId = "agent1")
        assertFalse(CommissionEngine.isEligibleForAgentCommissionCredit(selfReferral))
    }

    @Test
    fun `qr bitmap and pdf receipt generation succeed cleanly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val booking = Booking(
            id = "bk_pdf",
            bookingNumber = "GS-2026-8888",
            customerName = "Ananya Verma",
            customerPhone = "+919988776655",
            boatId = "boat_bajra",
            boatName = "Kashi Heritage Bajra",
            ownerName = "Ramesh Mallah",
            ghatName = "Dashashwamedh Ghat",
            bookingDate = "2026-12-12",
            timeSlot = "06:30 PM Ganga Aarti",
            passengerCount = 4,
            basePrice = 400.0,
            agentCommissionRate = 0.05,
            agentCommissionAmount = 20.0,
            platformCommissionRate = 0.15,
            platformCommissionAmount = 60.0,
            finalPrice = 480.0,
            amountPaid = 480.0,
            outstandingBalance = 0.0,
            status = BookingStatus.COMPLETED.name,
            verificationCode = "GSV-123456",
            qrVerified = true
        )
        val qr = QrAndReceiptGenerator.generateQrBitmap(QrAndReceiptGenerator.buildBookingQrPayload(booking), 128)
        assertEquals(128, qr.width)
        assertEquals(128, qr.height)

        val pdfResult = QrAndReceiptGenerator.generateBookingReceiptPdf(context, booking)
        assertTrue(pdfResult.exceptionOrNull()?.stackTraceToString() ?: "", pdfResult.isSuccess)
        assertTrue(pdfResult.getOrThrow().toString().contains("fileprovider"))

        val csvResult = QrAndReceiptGenerator.exportFinancialCsv(context, listOf(booking), emptyList())
        assertTrue(csvResult.isSuccess)
        assertTrue(csvResult.getOrThrow().toString().contains("reports"))

        val hash1 = QrAndReceiptGenerator.sha256Hex("gangasail_vault_1234")
        val hash2 = QrAndReceiptGenerator.sha256Hex("gangasail_vault_1234")
        assertEquals(64, hash1.length)
        assertEquals(hash1, hash2)
    }
}
