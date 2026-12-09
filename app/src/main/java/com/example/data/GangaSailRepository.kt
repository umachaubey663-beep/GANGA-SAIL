package com.example.data

import android.content.Context
import com.example.R
import com.example.domain.AppNotification
import com.example.domain.ApprovalStatus
import com.example.domain.Boat
import com.example.domain.BoatCategory
import com.example.domain.BoatReview
import com.example.domain.Booking
import com.example.domain.BookingStatus
import com.example.domain.CommissionEngine
import com.example.domain.Ghat
import com.example.domain.OfflinePayment
import com.example.domain.PayoutRecord
import com.example.domain.PayoutStatus
import com.example.domain.PayoutType
import com.example.domain.PlatformSettings
import com.example.domain.ReferralCode
import com.example.domain.RefundRecord
import com.example.domain.RefundStatus
import com.example.domain.SUPER_ADMIN_EMAIL
import com.example.domain.SlotLock
import com.example.domain.SupportTicket
import com.example.domain.TicketStatus
import com.example.domain.UserProfile
import com.example.domain.UserRole
import com.example.domain.VARANASI_CITY
import com.example.util.OperationType
import com.example.util.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot.ServerTimestampBehavior
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

class GangaSailRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Google Sign-In required before accessing GangaSail.")

    private fun <T> observeQuery(
        path: String,
        flowFactory: (String) -> Flow<T>
    ): Flow<T> = flow {
        val uid = requireUserId()
        emitAll(
            flowFactory(uid).catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<com.google.firebase.firestore.FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                val toLog = fsErr ?: (error as? Exception)
                if (toLog != null && auth.currentUser?.uid == uid) {
                    handleFirestoreError(toLog, OperationType.LIST, path)
                }
                throw error
            }
        )
    }

    fun observeCurrentUserProfile(uid: String): Flow<UserProfile?> =
        db.collection("users").document(uid)
            .snapshots()
            .map { it.toObject(UserProfile::class.java, ServerTimestampBehavior.ESTIMATE) }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<com.google.firebase.firestore.FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == uid) {
                    handleFirestoreError(fsErr ?: error, OperationType.GET, "users/$uid")
                }
                throw error
            }

    fun observePlatformSettings(): Flow<PlatformSettings> =
        db.collection("platform_settings").document("global")
            .snapshots()
            .map { snap ->
                snap.toObject(PlatformSettings::class.java, ServerTimestampBehavior.ESTIMATE)
                    ?: PlatformSettings(id = "global")
            }

    fun observeApprovedGhats(): Flow<List<Ghat>> = observeQuery("ghats") {
        db.collection("ghats")
            .whereEqualTo("active", true)
            .snapshots()
            .map { snap ->
                snap.toObjects(Ghat::class.java, ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.name }
            }
    }

    fun observeApprovedBoats(): Flow<List<Boat>> = observeQuery("boats") {
        db.collection("boats")
            .whereEqualTo("approvalStatus", ApprovalStatus.APPROVED.name)
            .snapshots()
            .map { snap ->
                snap.toObjects(Boat::class.java, ServerTimestampBehavior.ESTIMATE)
                    .filter { it.active && it.city.equals(VARANASI_CITY, ignoreCase = true) }
                    .sortedByDescending { it.averageRating }
            }
    }

    fun observeOwnerBoats(ownerId: String): Flow<List<Boat>> = observeQuery("boats/owner/$ownerId") {
        db.collection("boats")
            .whereEqualTo("ownerId", ownerId)
            .snapshots()
            .map { snap ->
                snap.toObjects(Boat::class.java, ServerTimestampBehavior.ESTIMATE)
            }
    }

    fun observeCustomerBookings(customerId: String): Flow<List<Booking>> = observeQuery("bookings/customer/$customerId") {
        db.collection("bookings")
            .whereEqualTo("customerId", customerId)
            .snapshots()
            .map { snap ->
                snap.toObjects(Booking::class.java, ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
    }

    fun observeOwnerBookings(ownerId: String): Flow<List<Booking>> = observeQuery("bookings/owner/$ownerId") {
        db.collection("bookings")
            .whereEqualTo("ownerId", ownerId)
            .snapshots()
            .map { snap ->
                snap.toObjects(Booking::class.java, ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
    }

    fun observeAgentBookings(agentId: String): Flow<List<Booking>> = observeQuery("bookings/agent/$agentId") {
        db.collection("bookings")
            .whereEqualTo("agentId", agentId)
            .snapshots()
            .map { snap ->
                snap.toObjects(Booking::class.java, ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
    }

    fun observeActiveSlotLocks(boatId: String): Flow<List<SlotLock>> = observeQuery("slot_locks/$boatId") {
        db.collection("slot_locks")
            .whereEqualTo("boatId", boatId)
            .whereEqualTo("active", true)
            .snapshots()
            .map { snap -> snap.toObjects(SlotLock::class.java, ServerTimestampBehavior.ESTIMATE) }
    }

    fun observeCustomerPayments(customerId: String): Flow<List<OfflinePayment>> = observeQuery("payments/customer/$customerId") {
        db.collection("payments")
            .whereEqualTo("customerId", customerId)
            .snapshots()
            .map { snap -> snap.toObjects(OfflinePayment::class.java, ServerTimestampBehavior.ESTIMATE) }
    }

    fun observeRecipientPayouts(recipientId: String): Flow<List<PayoutRecord>> = observeQuery("payouts/$recipientId") {
        db.collection("payouts")
            .whereEqualTo("recipientId", recipientId)
            .snapshots()
            .map { snap -> snap.toObjects(PayoutRecord::class.java, ServerTimestampBehavior.ESTIMATE) }
    }

    fun observeActiveReferralCodes(): Flow<List<ReferralCode>> = observeQuery("referral_codes") {
        db.collection("referral_codes")
            .whereEqualTo("active", true)
            .snapshots()
            .map { snap -> snap.toObjects(ReferralCode::class.java, ServerTimestampBehavior.ESTIMATE) }
    }

    fun observeBoatReviews(boatId: String): Flow<List<BoatReview>> = observeQuery("reviews/$boatId") {
        db.collection("reviews")
            .whereEqualTo("boatId", boatId)
            .snapshots()
            .map { snap -> snap.toObjects(BoatReview::class.java, ServerTimestampBehavior.ESTIMATE) }
    }

    fun observeUserNotifications(uid: String): Flow<List<AppNotification>> = observeQuery("notifications/$uid") {
        db.collection("notifications")
            .whereEqualTo("recipientUid", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(AppNotification::class.java, ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
    }

    fun observeUserTickets(uid: String): Flow<List<SupportTicket>> = observeQuery("support_tickets/$uid") {
        db.collection("support_tickets")
            .whereEqualTo("userId", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(SupportTicket::class.java, ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
    }

    suspend fun registerUserProfile(
        role: UserRole,
        displayName: String,
        phone: String,
        permitNumber: String?,
        preferredGhatId: String?
    ): Result<Unit> = try {
        val user = auth.currentUser ?: error("Sign in with Google first.")
        val uid = user.uid
        val email = user.email.orEmpty()
        val isFounderEmail = email.equals(SUPER_ADMIN_EMAIL, ignoreCase = true) && user.isEmailVerified
        val effectiveRole = if (role == UserRole.SUPER_ADMIN && isFounderEmail) UserRole.SUPER_ADMIN else {
            if (role == UserRole.SUPER_ADMIN) UserRole.CUSTOMER else role
        }
        val approvalStatus = when (effectiveRole) {
            UserRole.CUSTOMER, UserRole.SUPER_ADMIN -> ApprovalStatus.APPROVED.name
            UserRole.BOAT_OWNER, UserRole.AGENT -> ApprovalStatus.PENDING.name
        }
        val cleanName = displayName.trim().ifBlank { user.displayName ?: "GangaSail User" }.take(95)
        val cleanCode = if (effectiveRole == UserRole.AGENT) {
            val prefix = cleanName.uppercase().replace(Regex("[^A-Z0-9]"), "").take(4).ifBlank { "GS" }
            "GS-${prefix}-${uid.take(4).uppercase()}"
        } else null

        val profile = UserProfile(
            uid = uid,
            email = email,
            displayName = cleanName,
            phone = phone.trim().take(20),
            role = effectiveRole.name,
            approvalStatus = approvalStatus,
            referralCode = cleanCode,
            permitNumber = permitNumber?.trim()?.take(60)?.takeIf { it.isNotBlank() },
            ghatId = preferredGhatId?.takeIf { it.isNotBlank() },
            active = true
        )
        db.collection("users").document(uid).set(profile.toCreateMap()).await()

        if (effectiveRole == UserRole.AGENT && cleanCode != null) {
            db.collection("referral_codes").document(cleanCode).set(
                mapOf(
                    "code" to cleanCode,
                    "agentUid" to uid,
                    "agentName" to cleanName,
                    "active" to true,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

        if (effectiveRole == UserRole.BOAT_OWNER || effectiveRole == UserRole.AGENT) {
            sendNotification(
                recipientUid = "ADMIN",
                title = "New ${effectiveRole.label} Registration",
                message = "$cleanName ($email) requested approval to join GangaSail Varanasi.",
                category = "APPROVAL"
            )
        }
        writeAuditLog(
            actorUid = uid,
            actorEmail = email,
            actorRole = effectiveRole.name,
            action = "USER_REGISTERED",
            targetType = "USER",
            targetId = uid,
            details = "Registered as ${effectiveRole.name} ($approvalStatus)"
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "users")
        Result.failure(e)
    }

    suspend fun registerBoat(
        ownerProfile: UserProfile,
        name: String,
        category: BoatCategory,
        description: String,
        capacity: Long,
        basePrice: Double,
        ghat: Ghat,
        permitNumber: String,
        safetyEquipment: List<String>,
        availableSlots: List<String>,
        imageResKey: String,
        photoUris: List<String>
    ): Result<Unit> = try {
        val uid = requireUserId()
        require(name.trim().length >= 2) { "Boat name must be at least 2 characters." }
        require(capacity in 1L..200L) { "Passenger capacity must be between 1 and 200." }
        require(basePrice > 0.0 && basePrice <= 500000.0) { "Base price must be between ₹1 and ₹5,00,000." }
        require(permitNumber.trim().length >= 2) { "Valid Varanasi boat permit number is required." }
        require(availableSlots.isNotEmpty()) { "Select at least one boarding time slot." }

        val docRef = db.collection("boats").document()
        val payload = buildMap<String, Any> {
            put("ownerId", uid)
            put("ownerName", ownerProfile.displayName.ifBlank { "Boat Operator" })
            put("name", name.trim().take(95))
            put("category", category.name)
            put("description", description.trim().take(950))
            put("capacity", capacity)
            put("basePrice", CommissionEngine.roundMoney(basePrice))
            put("ghatId", ghat.id)
            put("ghatName", ghat.name)
            put("city", VARANASI_CITY)
            put("permitNumber", permitNumber.trim().take(60))
            put("safetyEquipment", safetyEquipment.take(15))
            put("availableSlots", availableSlots.take(12))
            put("imageResKey", imageResKey)
            if (photoUris.isNotEmpty()) put("photoUris", photoUris.take(6))
            put("approvalStatus", ApprovalStatus.PENDING.name)
            put("active", true)
            put("averageRating", 0.0)
            put("reviewCount", 0L)
            put("createdAt", FieldValue.serverTimestamp())
            put("updatedAt", FieldValue.serverTimestamp())
        }
        docRef.set(payload).await()
        sendNotification(
            recipientUid = "ADMIN",
            title = "Boat Approval Needed",
            message = "${name.trim()} at ${ghat.name} submitted by ${ownerProfile.displayName} (Permit: ${permitNumber.trim()}).",
            category = "BOAT_APPROVAL"
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "boats")
        Result.failure(e)
    }

    suspend fun toggleBoatActive(boatId: String, active: Boolean): Result<Unit> = try {
        requireUserId()
        db.collection("boats").document(boatId).update(
            mapOf("active" to active, "updatedAt" to FieldValue.serverTimestamp())
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "boats/$boatId")
        Result.failure(e)
    }

    suspend fun createBookingWithLock(
        boat: Boat,
        bookingDate: String,
        timeSlot: String,
        passengerCount: Long,
        customerName: String,
        customerPhone: String,
        passengerNotes: String,
        referralCodeInput: String?,
        explicitAgentProfile: UserProfile? = null
    ): Result<Booking> = try {
        val uid = requireUserId()
        require(boat.city.equals(VARANASI_CITY, ignoreCase = true)) { "Only Varanasi ghats are supported." }
        require(boat.approvalEnum() == ApprovalStatus.APPROVED && boat.active) { "Selected boat is not currently active." }
        require(passengerCount in 1L..boat.capacity) { "Passengers must be between 1 and ${boat.capacity}." }
        require(customerName.trim().isNotBlank()) { "Passenger lead name is required." }
        require(customerPhone.trim().length >= 6) { "Valid contact phone number is required." }
        require(bookingDate.length == 10) { "Select a valid booking date (YYYY-MM-DD)." }

        // Resolve optional agent referral (prevent self-referral)
        var resolvedAgentUid: String? = null
        var resolvedAgentName: String? = null
        var resolvedCode: String? = null

        if (explicitAgentProfile != null && explicitAgentProfile.roleEnum() == UserRole.AGENT) {
            require(explicitAgentProfile.approvalEnum() == ApprovalStatus.APPROVED) {
                "Your agent account must be approved by Super Admin before booking."
            }
            resolvedAgentUid = explicitAgentProfile.uid
            resolvedAgentName = explicitAgentProfile.displayName
            resolvedCode = explicitAgentProfile.referralCode
        } else if (!referralCodeInput.isNullOrBlank()) {
            val cleanCode = referralCodeInput.trim().uppercase()
            val refSnap = db.collection("referral_codes").document(cleanCode).get().await()
            val refObj = refSnap.toObject(ReferralCode::class.java)
            if (refObj == null || !refObj.active) {
                throw IllegalArgumentException("Referral code '$cleanCode' is invalid or inactive.")
            }
            if (refObj.agentUid == uid) {
                throw IllegalArgumentException("Self-referral is not permitted on GangaSail.")
            }
            resolvedAgentUid = refObj.agentUid
            resolvedAgentName = refObj.agentName
            resolvedCode = refObj.code
        }

        val effectiveCustomerId = if (explicitAgentProfile != null) {
            "walkin_${customerPhone.filter { it.isDigit() }.takeLast(10).ifBlank { Random.nextInt(10000, 99999).toString() }}"
        } else {
            uid
        }
        if (resolvedAgentUid != null && resolvedAgentUid == effectiveCustomerId) {
            throw IllegalArgumentException("Agent cannot self-refer their own booking.")
        }

        val lockId = CommissionEngine.sanitizeSlotLockId(boat.id, bookingDate, timeSlot)
        val bookingRef = db.collection("bookings").document()
        val lockRef = db.collection("slot_locks").document(lockId)
        val settingsRef = db.collection("platform_settings").document("global")

        val bookingNum = "GS-${bookingDate.take(4)}-${Random.nextInt(1000, 9999)}"
        val verificationCode = "GSV-${Random.nextInt(100000, 999999)}"

        val createdBooking = db.runTransaction { tx ->
            val existingLock = tx.get(lockRef)
            if (existingLock.exists() && existingLock.getBoolean("active") == true) {
                throw IllegalStateException("Slot already booked for ${boat.name} on $bookingDate ($timeSlot). Please pick another slot.")
            }
            val settingsSnap = tx.get(settingsRef)
            val settings = settingsSnap.toObject(PlatformSettings::class.java) ?: PlatformSettings()
            val breakdown = CommissionEngine.calculateBreakdown(
                basePrice = boat.basePrice,
                platformRate = settings.platformCommissionRate,
                agentRate = settings.agentCommissionRate,
                hasValidAgent = resolvedAgentUid != null
            )

            val bookingMap = buildMap<String, Any> {
                put("bookingNumber", bookingNum)
                put("createdByUid", uid)
                put("customerId", effectiveCustomerId)
                put("customerName", customerName.trim().take(95))
                put("customerPhone", customerPhone.trim().take(24))
                put("boatId", boat.id)
                put("boatName", boat.name)
                put("ownerId", boat.ownerId)
                put("ownerName", boat.ownerName)
                put("ghatId", boat.ghatId)
                put("ghatName", boat.ghatName)
                if (resolvedAgentUid != null) put("agentId", resolvedAgentUid)
                if (resolvedAgentName != null) put("agentName", resolvedAgentName)
                if (resolvedCode != null) put("referralCode", resolvedCode)
                put("bookingDate", bookingDate)
                put("timeSlot", timeSlot)
                put("slotLockKey", lockId)
                put("passengerCount", passengerCount)
                if (passengerNotes.isNotBlank()) put("passengerNotes", passengerNotes.trim().take(380))
                put("basePrice", breakdown.ownerBasePrice)
                put("agentCommissionRate", breakdown.agentCommissionRate)
                put("agentCommissionAmount", breakdown.agentCommissionAmount)
                put("platformCommissionRate", breakdown.platformCommissionRate)
                put("platformCommissionAmount", breakdown.platformCommissionAmount)
                put("finalPrice", breakdown.finalCustomerPrice)
                put("amountPaid", 0.0)
                put("outstandingBalance", breakdown.finalCustomerPrice)
                put("status", BookingStatus.BOOKING_REQUESTED.name)
                put("verificationCode", verificationCode)
                put("qrVerified", false)
                put("commissionCredited", false)
                put("ownerPayoutStatus", "UNPAID")
                put("agentPayoutStatus", if (resolvedAgentUid != null) "UNPAID" else "NONE")
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }

            val lockMap = mapOf(
                "bookingId" to bookingRef.id,
                "boatId" to boat.id,
                "ownerId" to boat.ownerId,
                "customerId" to effectiveCustomerId,
                "createdByUid" to uid,
                "bookingDate" to bookingDate,
                "timeSlot" to timeSlot,
                "active" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            tx.set(bookingRef, bookingMap)
            tx.set(lockRef, lockMap)

            Booking(
                id = bookingRef.id,
                bookingNumber = bookingNum,
                createdByUid = uid,
                customerId = effectiveCustomerId,
                customerName = customerName.trim(),
                customerPhone = customerPhone.trim(),
                boatId = boat.id,
                boatName = boat.name,
                ownerId = boat.ownerId,
                ownerName = boat.ownerName,
                ghatId = boat.ghatId,
                ghatName = boat.ghatName,
                agentId = resolvedAgentUid,
                agentName = resolvedAgentName,
                referralCode = resolvedCode,
                bookingDate = bookingDate,
                timeSlot = timeSlot,
                slotLockKey = lockId,
                passengerCount = passengerCount,
                basePrice = breakdown.ownerBasePrice,
                agentCommissionRate = breakdown.agentCommissionRate,
                agentCommissionAmount = breakdown.agentCommissionAmount,
                platformCommissionRate = breakdown.platformCommissionRate,
                platformCommissionAmount = breakdown.platformCommissionAmount,
                finalPrice = breakdown.finalCustomerPrice,
                amountPaid = 0.0,
                outstandingBalance = breakdown.finalCustomerPrice,
                status = BookingStatus.BOOKING_REQUESTED.name,
                verificationCode = verificationCode
            )
        }.await()

        sendNotification(
            recipientUid = boat.ownerId,
            title = "New Booking Request (${createdBooking.bookingNumber})",
            message = "${createdBooking.customerName} requested ${boat.name} on $bookingDate ($timeSlot) for $passengerCount guest(s). Your base payout: ₹%.0f.".format(boat.basePrice),
            category = "BOOKING"
        )
        Result.success(createdBooking)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "bookings")
        Result.failure(e)
    }

    suspend fun ownerDecideBooking(
        booking: Booking,
        accept: Boolean,
        rejectionReason: String = ""
    ): Result<Unit> = try {
        requireUserId()
        val newStatus = if (accept) BookingStatus.BOOKING_CONFIRMED.name else BookingStatus.CANCELLED.name
        val updates = buildMap<String, Any> {
            put("status", newStatus)
            if (!accept) {
                put("cancellationReason", rejectionReason.ifBlank { "Rejected by boat owner" }.take(280))
            }
            put("updatedAt", FieldValue.serverTimestamp())
        }
        db.collection("bookings").document(booking.id).update(updates).await()
        if (!accept && booking.slotLockKey.isNotBlank()) {
            db.collection("slot_locks").document(booking.slotLockKey).delete().await()
        }
        sendNotification(
            recipientUid = booking.customerId,
            title = if (accept) "Booking Confirmed: ${booking.bookingNumber}" else "Booking Declined: ${booking.bookingNumber}",
            message = if (accept) {
                "${booking.boatName} is confirmed for ${booking.bookingDate} (${booking.timeSlot}). Code: ${booking.verificationCode}. Pay offline at boarding."
            } else {
                "Your request for ${booking.boatName} was declined. Please choose another boat."
            },
            category = "BOOKING"
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "bookings/${booking.id}")
        Result.failure(e)
    }

    suspend fun verifyBookingQr(booking: Booking, enteredCode: String): Result<Unit> = try {
        val uid = requireUserId()
        if (booking.qrVerified) {
            return Result.failure(IllegalStateException("Duplicate verification blocked: QR already verified."))
        }
        if (!booking.verificationCode.equals(enteredCode.trim(), ignoreCase = true)) {
            return Result.failure(IllegalArgumentException("Verification code mismatch. Expected ${booking.verificationCode}."))
        }
        db.collection("bookings").document(booking.id).update(
            mapOf(
                "qrVerified" to true,
                "qrVerifiedAt" to FieldValue.serverTimestamp(),
                "qrVerifiedByUid" to uid,
                "status" to BookingStatus.BOARDED.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "bookings/${booking.id}")
        Result.failure(e)
    }

    suspend fun cancelBookingByCustomer(booking: Booking, reason: String): Result<Unit> = try {
        val uid = requireUserId()
        val hasPaid = booking.amountPaid > 0.0
        val newStatus = if (hasPaid) BookingStatus.REFUND_PENDING.name else BookingStatus.CANCELLED.name
        val cleanReason = reason.trim().ifBlank { "Cancelled by customer" }.take(280)

        db.collection("bookings").document(booking.id).update(
            mapOf(
                "status" to newStatus,
                "cancellationReason" to cleanReason,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()

        if (booking.slotLockKey.isNotBlank()) {
            runCatching { db.collection("slot_locks").document(booking.slotLockKey).delete().await() }
        }

        if (hasPaid) {
            val refundRef = db.collection("refunds").document()
            refundRef.set(
                mapOf(
                    "bookingId" to booking.id,
                    "bookingNumber" to booking.bookingNumber,
                    "customerId" to booking.customerId,
                    "customerName" to booking.customerName,
                    "amount" to booking.amountPaid,
                    "reason" to cleanReason,
                    "status" to RefundStatus.REFUND_PENDING.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            sendNotification(
                recipientUid = "ADMIN",
                title = "Refund Request: ${booking.bookingNumber}",
                message = "${booking.customerName} cancelled a paid booking (₹%.2f). Review in Refunds.".format(booking.amountPaid),
                category = "REFUND"
            )
        }
        writeAuditLog(
            actorUid = uid,
            actorEmail = auth.currentUser?.email.orEmpty(),
            actorRole = "CUSTOMER",
            action = "BOOKING_CANCELLED",
            targetType = "BOOKING",
            targetId = booking.id,
            details = "Status -> $newStatus ($cleanReason)"
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "bookings/${booking.id}")
        Result.failure(e)
    }

    suspend fun requestAgentWithdrawal(agentProfile: UserProfile, amount: Double, booking: Booking): Result<Unit> = try {
        val uid = requireUserId()
        require(agentProfile.uid == uid)
        require(CommissionEngine.isEligibleForAgentCommissionCredit(booking)) {
            "Commission is only withdrawable after trip completion and full payment verification."
        }
        val docRef = db.collection("payouts").document()
        docRef.set(
            mapOf(
                "payoutType" to PayoutType.AGENT_PAYOUT.name,
                "recipientId" to uid,
                "recipientName" to agentProfile.displayName,
                "bookingId" to booking.id,
                "bookingNumber" to booking.bookingNumber,
                "amount" to CommissionEngine.roundMoney(amount),
                "paymentMethod" to "Offline Agent Settlement",
                "status" to PayoutStatus.PENDING.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        sendNotification(
            recipientUid = "ADMIN",
            title = "Agent Withdrawal Request",
            message = "${agentProfile.displayName} requested ₹%.2f commission payout for ${booking.bookingNumber}.".format(amount),
            category = "PAYOUT"
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "payouts")
        Result.failure(e)
    }

    suspend fun submitReview(booking: Booking, rating: Long, comment: String): Result<Unit> = try {
        val uid = requireUserId()
        require(rating in 1L..5L) { "Rating must be 1 to 5 stars." }
        val docRef = db.collection("reviews").document()
        docRef.set(
            mapOf(
                "boatId" to booking.boatId,
                "bookingId" to booking.id,
                "customerId" to uid,
                "customerName" to booking.customerName,
                "rating" to rating,
                "comment" to comment.trim().take(580),
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "reviews")
        Result.failure(e)
    }

    suspend fun submitSupportTicket(
        userProfile: UserProfile,
        subject: String,
        message: String
    ): Result<Unit> = try {
        val uid = requireUserId()
        require(subject.trim().length >= 3) { "Subject must be at least 3 characters." }
        require(message.trim().length >= 5) { "Describe your issue in at least 5 characters." }
        db.collection("support_tickets").document().set(
            mapOf(
                "userId" to uid,
                "userName" to userProfile.displayName,
                "userRole" to userProfile.role,
                "subject" to subject.trim().take(115),
                "message" to message.trim().take(950),
                "status" to TicketStatus.OPEN.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "support_tickets")
        Result.failure(e)
    }

    suspend fun markNotificationRead(notificationId: String): Result<Unit> = try {
        requireUserId()
        db.collection("notifications").document(notificationId).update("read", true).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "notifications/$notificationId")
        Result.failure(e)
    }

    suspend fun sendNotification(
        recipientUid: String,
        title: String,
        message: String,
        category: String
    ) {
        runCatching {
            db.collection("notifications").document().set(
                mapOf(
                    "recipientUid" to recipientUid,
                    "title" to title.take(115),
                    "message" to message.take(480),
                    "category" to category.take(50),
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    suspend fun writeAuditLog(
        actorUid: String,
        actorEmail: String,
        actorRole: String,
        action: String,
        targetType: String,
        targetId: String,
        details: String
    ) {
        runCatching {
            db.collection("audit_logs").document().set(
                mapOf(
                    "actorUid" to actorUid,
                    "actorEmail" to actorEmail.take(195),
                    "actorRole" to actorRole.take(38),
                    "action" to action.take(95),
                    "targetType" to targetType.take(75),
                    "targetId" to targetId.take(125),
                    "details" to details.take(580),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }
}
