package com.example.domain

import java.math.BigDecimal
import java.math.RoundingMode

data class CommissionBreakdown(
    val ownerBasePrice: Double,
    val agentCommissionRate: Double,
    val agentCommissionAmount: Double,
    val platformCommissionRate: Double,
    val platformCommissionAmount: Double,
    val finalCustomerPrice: Double
)

object CommissionEngine {

    fun roundMoney(value: Double): Double =
        BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).toDouble()

    /**
     * Authoritative commission engine:
     * - Boat Owner ALWAYS receives 100% of basePrice (0% owner commission).
     * - Agent receives basePrice * agentRate when booking is attributed to a valid non-self agent.
     * - GangaSail Platform receives basePrice * platformRate.
     * - Final Customer Price = basePrice + agentCommission + platformCommission.
     */
    fun calculateBreakdown(
        basePrice: Double,
        platformRate: Double,
        agentRate: Double,
        hasValidAgent: Boolean
    ): CommissionBreakdown {
        require(basePrice > 0.0) { "Base price must be greater than zero." }
        require(platformRate in 0.0..0.50) { "Platform commission rate out of bounds (0% - 50%)." }
        require(agentRate in 0.0..0.30) { "Agent commission rate out of bounds (0% - 30%)." }

        val ownerPrice = roundMoney(basePrice)
        val effectiveAgentRate = if (hasValidAgent) agentRate else 0.0
        val agentAmount = if (hasValidAgent) {
            BigDecimal.valueOf(ownerPrice)
                .multiply(BigDecimal.valueOf(effectiveAgentRate))
                .setScale(2, RoundingMode.HALF_UP)
                .toDouble()
        } else {
            0.0
        }
        val platformAmount = BigDecimal.valueOf(ownerPrice)
            .multiply(BigDecimal.valueOf(platformRate))
            .setScale(2, RoundingMode.HALF_UP)
            .toDouble()

        val finalPrice = BigDecimal.valueOf(ownerPrice)
            .add(BigDecimal.valueOf(agentAmount))
            .add(BigDecimal.valueOf(platformAmount))
            .setScale(2, RoundingMode.HALF_UP)
            .toDouble()

        return CommissionBreakdown(
            ownerBasePrice = ownerPrice,
            agentCommissionRate = effectiveAgentRate,
            agentCommissionAmount = agentAmount,
            platformCommissionRate = platformRate,
            platformCommissionAmount = platformAmount,
            finalCustomerPrice = finalPrice
        )
    }

    fun validateOfflinePayment(
        booking: Booking,
        amount: Double,
        collectionDateMillis: Long,
        referenceNumber: String,
        existingPayments: List<OfflinePayment>,
        nowMillis: Long = System.currentTimeMillis()
    ): Result<Unit> {
        if (booking.statusEnum() == BookingStatus.CANCELLED ||
            booking.statusEnum() == BookingStatus.REFUND_PENDING ||
            booking.statusEnum() == BookingStatus.REFUNDED
        ) {
            return Result.failure(IllegalArgumentException("Cannot record payment for cancelled or refunded booking."))
        }
        if (amount <= 0.0) {
            return Result.failure(IllegalArgumentException("Payment amount must be greater than ₹0."))
        }
        val roundedAmount = roundMoney(amount)
        val roundedOutstanding = roundMoney(booking.outstandingBalance)
        if (roundedAmount > roundedOutstanding) {
            return Result.failure(
                IllegalArgumentException("Amount ₹$roundedAmount exceeds outstanding balance ₹$roundedOutstanding.")
            )
        }
        if (collectionDateMillis > nowMillis + 60_000L) {
            return Result.failure(IllegalArgumentException("Collection date cannot be in the future."))
        }
        val trimmedRef = referenceNumber.trim()
        if (trimmedRef.length < 2) {
            return Result.failure(IllegalArgumentException("Valid payment reference number is required."))
        }
        val duplicateRef = existingPayments.any {
            it.referenceNumber.equals(trimmedRef, ignoreCase = true) &&
                it.statusEnum() == PaymentStatus.VERIFIED
        }
        if (duplicateRef) {
            return Result.failure(IllegalArgumentException("Duplicate payment reference number '$trimmedRef' blocked."))
        }
        return Result.success(Unit)
    }

    fun isEligibleForAgentCommissionCredit(booking: Booking): Boolean {
        val status = booking.statusEnum()
        return !booking.agentId.isNullOrBlank() &&
            booking.agentId != booking.customerId &&
            booking.agentCommissionAmount > 0.0 &&
            status == BookingStatus.COMPLETED &&
            roundMoney(booking.outstandingBalance) == 0.0 &&
            roundMoney(booking.amountPaid) >= roundMoney(booking.finalPrice)
    }

    fun sanitizeSlotLockId(boatId: String, bookingDate: String, timeSlot: String): String {
        val cleanSlot = timeSlot.replace(Regex("[^a-zA-Z0-9]"), "_")
        val cleanDate = bookingDate.replace(Regex("[^0-9\\-]"), "")
        return "${boatId}_${cleanDate}_${cleanSlot}".take(120)
    }
}
