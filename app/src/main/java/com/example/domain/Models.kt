package com.example.domain

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

const val SUPER_ADMIN_EMAIL = "umachaubey663@gmail.com"
const val VARANASI_CITY = "Varanasi"

enum class UserRole(val label: String) {
    CUSTOMER("Customer / Tourist"),
    BOAT_OWNER("Boat Owner"),
    AGENT("Booking Agent"),
    SUPER_ADMIN("Super Admin");

    companion object {
        fun fromRaw(raw: String?): UserRole =
            entries.firstOrNull { it.name == raw } ?: CUSTOMER
    }
}

enum class ApprovalStatus(val label: String) {
    PENDING("Pending Approval"),
    APPROVED("Approved"),
    REJECTED("Rejected"),
    SUSPENDED("Suspended");

    companion object {
        fun fromRaw(raw: String?): ApprovalStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class BoatCategory(val label: String) {
    ROWBOAT("Traditional Rowboat"),
    BAJRA("Heritage Bajra"),
    MOTOR_BOAT("Motor Cruiser"),
    HERITAGE_CRUISE("Luxury Heritage Cruise");

    companion object {
        fun fromRaw(raw: String?): BoatCategory =
            entries.firstOrNull { it.name == raw } ?: ROWBOAT
    }
}

enum class BookingStatus(val label: String) {
    BOOKING_REQUESTED("Booking Requested"),
    BOOKING_CONFIRMED("Booking Confirmed"),
    PAYMENT_PENDING("Payment Pending"),
    PARTIALLY_PAID("Partially Paid"),
    FULLY_PAID("Fully Paid"),
    BOARDED("Boarded"),
    COMPLETED("Completed"),
    CANCELLED("Cancelled"),
    REFUND_PENDING("Refund Pending"),
    REFUNDED("Refunded");

    companion object {
        fun fromRaw(raw: String?): BookingStatus =
            entries.firstOrNull { it.name == raw } ?: BOOKING_REQUESTED
    }
}

enum class OfflinePaymentMethod(val label: String) {
    CASH_AT_BOARDING("Cash at Boarding Point"),
    CASH_TO_BOAT_REP("Direct Cash to Authorized Boat Rep"),
    CASH_TO_AGENT_REP("Cash Collected by Authorized Business Rep");

    companion object {
        fun fromRaw(raw: String?): OfflinePaymentMethod =
            entries.firstOrNull { it.name == raw } ?: CASH_AT_BOARDING
    }
}

enum class PaymentStatus(val label: String) {
    VERIFIED("Verified"),
    VOIDED("Voided");

    companion object {
        fun fromRaw(raw: String?): PaymentStatus =
            entries.firstOrNull { it.name == raw } ?: VERIFIED
    }
}

enum class PayoutType(val label: String) {
    OWNER_PAYOUT("Owner Payout"),
    AGENT_PAYOUT("Agent Commission Payout");

    companion object {
        fun fromRaw(raw: String?): PayoutType =
            entries.firstOrNull { it.name == raw } ?: OWNER_PAYOUT
    }
}

enum class PayoutStatus(val label: String) {
    PENDING("Pending"),
    PAID("Paid");

    companion object {
        fun fromRaw(raw: String?): PayoutStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class RefundStatus(val label: String) {
    REFUND_PENDING("Refund Pending"),
    APPROVED("Approved"),
    REFUNDED("Refunded"),
    REJECTED("Rejected");

    companion object {
        fun fromRaw(raw: String?): RefundStatus =
            entries.firstOrNull { it.name == raw } ?: REFUND_PENDING
    }
}

enum class TicketStatus(val label: String) {
    OPEN("Open"),
    IN_PROGRESS("In Progress"),
    RESOLVED("Resolved");

    companion object {
        fun fromRaw(raw: String?): TicketStatus =
            entries.firstOrNull { it.name == raw } ?: OPEN
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val uid: String = "",
    val email: String = "",
    val displayName: String = "",
    val phone: String = "",
    val role: String = UserRole.CUSTOMER.name,
    val approvalStatus: String = ApprovalStatus.APPROVED.name,
    val referralCode: String? = null,
    val permitNumber: String? = null,
    val ghatId: String? = null,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun roleEnum(): UserRole = UserRole.fromRaw(role)
    fun approvalEnum(): ApprovalStatus = ApprovalStatus.fromRaw(approvalStatus)

    fun toCreateMap(): Map<String, Any> = buildMap {
        put("uid", uid)
        put("email", email)
        put("displayName", displayName)
        if (phone.isNotBlank()) put("phone", phone)
        put("role", role)
        put("approvalStatus", approvalStatus)
        if (!referralCode.isNullOrBlank()) put("referralCode", referralCode)
        if (!permitNumber.isNullOrBlank()) put("permitNumber", permitNumber)
        if (!ghatId.isNullOrBlank()) put("ghatId", ghatId)
        put("active", active)
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

@Keep
@IgnoreExtraProperties
data class PlatformSettings(
    @DocumentId val id: String = "",
    val platformCommissionRate: Double = 0.15,
    val agentCommissionRate: Double = 0.05,
    val ownerCommissionRate: Double = 0.0,
    val enabledPaymentMethods: List<String> = listOf(
        OfflinePaymentMethod.CASH_AT_BOARDING.name,
        OfflinePaymentMethod.CASH_TO_BOAT_REP.name,
        OfflinePaymentMethod.CASH_TO_AGENT_REP.name
    ),
    val varanasiOnlyEnforced: Boolean = true,
    val cancellationHoursFree: Long = 24L,
    val adminPinHash: String? = null,
    val updatedByUid: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CommissionHistory(
    @DocumentId val id: String = "",
    val previousPlatformRate: Double = 0.15,
    val newPlatformRate: Double = 0.15,
    val previousAgentRate: Double = 0.05,
    val newAgentRate: Double = 0.05,
    val adminUid: String = "",
    val adminEmail: String = "",
    val reason: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Ghat(
    @DocumentId val id: String = "",
    val name: String = "",
    val zone: String = "",
    val description: String = "",
    val landmark: String = "",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Boat(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val ownerName: String = "",
    val name: String = "",
    val category: String = BoatCategory.ROWBOAT.name,
    val description: String = "",
    val capacity: Long = 6L,
    val basePrice: Double = 400.0,
    val ghatId: String = "",
    val ghatName: String = "",
    val city: String = VARANASI_CITY,
    val permitNumber: String = "",
    val safetyEquipment: List<String> = listOf("Lifejackets", "First Aid Kit"),
    val availableSlots: List<String> = listOf(
        "05:30 AM Sunrise",
        "09:00 AM Morning",
        "04:30 PM Sunset",
        "06:30 PM Ganga Aarti"
    ),
    val imageResKey: String = "img_boat_heritage_bajra",
    val photoUris: List<String> = emptyList(),
    val approvalStatus: String = ApprovalStatus.PENDING.name,
    val active: Boolean = true,
    val averageRating: Double = 0.0,
    val reviewCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun categoryEnum(): BoatCategory = BoatCategory.fromRaw(category)
    fun approvalEnum(): ApprovalStatus = ApprovalStatus.fromRaw(approvalStatus)
}

@Keep
@IgnoreExtraProperties
data class Booking(
    @DocumentId val id: String = "",
    val bookingNumber: String = "",
    val createdByUid: String = "",
    val customerId: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val boatId: String = "",
    val boatName: String = "",
    val ownerId: String = "",
    val ownerName: String = "",
    val ghatId: String = "",
    val ghatName: String = "",
    val agentId: String? = null,
    val agentName: String? = null,
    val referralCode: String? = null,
    val bookingDate: String = "",
    val timeSlot: String = "",
    val slotLockKey: String = "",
    val passengerCount: Long = 1L,
    val passengerNotes: String? = null,
    val basePrice: Double = 0.0,
    val agentCommissionRate: Double = 0.0,
    val agentCommissionAmount: Double = 0.0,
    val platformCommissionRate: Double = 0.15,
    val platformCommissionAmount: Double = 0.0,
    val finalPrice: Double = 0.0,
    val amountPaid: Double = 0.0,
    val outstandingBalance: Double = 0.0,
    val status: String = BookingStatus.BOOKING_REQUESTED.name,
    val verificationCode: String = "",
    val qrVerified: Boolean = false,
    val qrVerifiedAt: Timestamp? = null,
    val qrVerifiedByUid: String? = null,
    val commissionCredited: Boolean = false,
    val ownerPayoutStatus: String = "UNPAID",
    val agentPayoutStatus: String = "NONE",
    val cancellationReason: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun statusEnum(): BookingStatus = BookingStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class SlotLock(
    @DocumentId val id: String = "",
    val bookingId: String = "",
    val boatId: String = "",
    val ownerId: String = "",
    val customerId: String = "",
    val createdByUid: String = "",
    val bookingDate: String = "",
    val timeSlot: String = "",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class OfflinePayment(
    @DocumentId val id: String = "",
    val bookingId: String = "",
    val bookingNumber: String = "",
    val ownerId: String = "",
    val agentId: String? = null,
    val customerId: String = "",
    val amount: Double = 0.0,
    val paymentMethod: String = OfflinePaymentMethod.CASH_AT_BOARDING.name,
    val collectionDateMillis: Long = 0L,
    val collectorName: String = "",
    val referenceNumber: String = "",
    val recordedByAdminUid: String = "",
    val recordedByAdminEmail: String = "",
    val paymentStatus: String = PaymentStatus.VERIFIED.name,
    val voidReason: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun methodEnum(): OfflinePaymentMethod = OfflinePaymentMethod.fromRaw(paymentMethod)
    fun statusEnum(): PaymentStatus = PaymentStatus.fromRaw(paymentStatus)
}

@Keep
@IgnoreExtraProperties
data class RefundRecord(
    @DocumentId val id: String = "",
    val bookingId: String = "",
    val bookingNumber: String = "",
    val customerId: String = "",
    val customerName: String = "",
    val amount: Double = 0.0,
    val reason: String = "",
    val status: String = RefundStatus.REFUND_PENDING.name,
    val processedByAdminUid: String? = null,
    val referenceNumber: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun statusEnum(): RefundStatus = RefundStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class PayoutRecord(
    @DocumentId val id: String = "",
    val payoutType: String = PayoutType.OWNER_PAYOUT.name,
    val recipientId: String = "",
    val recipientName: String = "",
    val bookingId: String = "",
    val bookingNumber: String = "",
    val amount: Double = 0.0,
    val paymentMethod: String = "Offline Cash Settlement",
    val referenceNumber: String? = null,
    val status: String = PayoutStatus.PENDING.name,
    val processedByAdminUid: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun typeEnum(): PayoutType = PayoutType.fromRaw(payoutType)
    fun statusEnum(): PayoutStatus = PayoutStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class ReferralCode(
    @DocumentId val id: String = "",
    val code: String = "",
    val agentUid: String = "",
    val agentName: String = "",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BoatReview(
    @DocumentId val id: String = "",
    val boatId: String = "",
    val bookingId: String = "",
    val customerId: String = "",
    val customerName: String = "",
    val rating: Long = 5L,
    val comment: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppNotification(
    @DocumentId val id: String = "",
    val recipientUid: String = "",
    val title: String = "",
    val message: String = "",
    val category: String = "SYSTEM",
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SupportTicket(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userName: String = "",
    val userRole: String = "",
    val subject: String = "",
    val message: String = "",
    val status: String = TicketStatus.OPEN.name,
    val adminReply: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun statusEnum(): TicketStatus = TicketStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class AuditLog(
    @DocumentId val id: String = "",
    val actorUid: String = "",
    val actorEmail: String = "",
    val actorRole: String = "",
    val action: String = "",
    val targetType: String = "",
    val targetId: String = "",
    val details: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)
