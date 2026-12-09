package com.example.data

import com.example.domain.AppNotification
import com.example.domain.ApprovalStatus
import com.example.domain.AuditLog
import com.example.domain.Boat
import com.example.domain.Booking
import com.example.domain.BookingStatus
import com.example.domain.CommissionEngine
import com.example.domain.CommissionHistory
import com.example.domain.Ghat
import com.example.domain.OfflinePayment
import com.example.domain.OfflinePaymentMethod
import com.example.domain.PaymentStatus
import com.example.domain.PayoutRecord
import com.example.domain.PayoutStatus
import com.example.domain.PayoutType
import com.example.domain.PlatformSettings
import com.example.domain.RefundRecord
import com.example.domain.RefundStatus
import com.example.domain.SUPER_ADMIN_EMAIL
import com.example.domain.SupportTicket
import com.example.domain.TicketStatus
import com.example.domain.UserProfile
import com.example.domain.UserRole
import com.example.util.OperationType
import com.example.util.QrAndReceiptGenerator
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

class GangaSailAdminRepository(
    private val db: FirebaseFirestore,
    private val coreRepo: GangaSailRepository,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireAdmin(): Pair<String, String> {
        val user = auth.currentUser ?: throw IllegalStateException("Authentication required.")
        val email = user.email.orEmpty()
        if (!email.equals(SUPER_ADMIN_EMAIL, ignoreCase = true) || !user.isEmailVerified) {
            throw SecurityException("Super Admin authorization required.")
        }
        return user.uid to email
    }

    private fun <T> observeAdminQuery(path: String, factory: () -> Flow<T>): Flow<T> = flow {
        val (uid, _) = requireAdmin()
        emitAll(
            factory().catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<com.google.firebase.firestore.FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == uid) {
                    handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                }
                throw error
            }
        )
    }

    fun observeAllUsers(): Flow<List<UserProfile>> = observeAdminQuery("users") {
        db.collection("users").snapshots()
            .map { it.toObjects(UserProfile::class.java, ServerTimestampBehavior.ESTIMATE) }
    }

    fun observeAllBoats(): Flow<List<Boat>> = observeAdminQuery("boats") {
        db.collection("boats").snapshots()
            .map { it.toObjects(Boat::class.java, ServerTimestampBehavior.ESTIMATE) }
    }

    fun observeAllGhats(): Flow<List<Ghat>> = observeAdminQuery("ghats") {
        db.collection("ghats").snapshots()
            .map { it.toObjects(Ghat::class.java, ServerTimestampBehavior.ESTIMATE).sortedBy { g -> g.name } }
    }

    fun observeAllBookings(): Flow<List<Booking>> = observeAdminQuery("bookings") {
        db.collection("bookings").snapshots()
            .map { snap ->
                snap.toObjects(Booking::class.java, ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
    }

    fun observeAllPayments(): Flow<List<OfflinePayment>> = observeAdminQuery("payments") {
        db.collection("payments").snapshots()
            .map { snap ->
                snap.toObjects(OfflinePayment::class.java, ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
    }

    fun observeAllRefunds(): Flow<List<RefundRecord>> = observeAdminQuery("refunds") {
        db.collection("refunds").snapshots()
            .map { snap ->
                snap.toObjects(RefundRecord::class.java, ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
    }

    fun observeAllPayouts(): Flow<List<PayoutRecord>> = observeAdminQuery("payouts") {
        db.collection("payouts").snapshots()
            .map { snap ->
                snap.toObjects(PayoutRecord::class.java, ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
    }

    fun observeCommissionHistory(): Flow<List<CommissionHistory>> = observeAdminQuery("commission_history") {
        db.collection("commission_history").snapshots()
            .map { snap ->
                snap.toObjects(CommissionHistory::class.java, ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
    }

    fun observeAuditLogs(): Flow<List<AuditLog>> = observeAdminQuery("audit_logs") {
        db.collection("audit_logs").snapshots()
            .map { snap ->
                snap.toObjects(AuditLog::class.java, ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
    }

    fun observeAdminNotifications(): Flow<List<AppNotification>> = observeAdminQuery("notifications/ADMIN") {
        db.collection("notifications").whereEqualTo("recipientUid", "ADMIN").snapshots()
            .map { snap ->
                snap.toObjects(AppNotification::class.java, ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
    }

    fun observeAllSupportTickets(): Flow<List<SupportTicket>> = observeAdminQuery("support_tickets") {
        db.collection("support_tickets").snapshots()
            .map { snap ->
                snap.toObjects(SupportTicket::class.java, ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
    }

    suspend fun seedAdminInfrastructureIfNeeded(): Result<Unit> = try {
        val (uid, email) = requireAdmin()
        db.collection("admins").document(uid).set(
            mapOf("uid" to uid, "email" to email, "createdAt" to FieldValue.serverTimestamp())
        ).await()

        val settingsRef = db.collection("platform_settings").document("global")
        if (!settingsRef.get().await().exists()) {
            settingsRef.set(
                mapOf(
                    "platformCommissionRate" to 0.15,
                    "agentCommissionRate" to 0.05,
                    "ownerCommissionRate" to 0.0,
                    "enabledPaymentMethods" to listOf(
                        OfflinePaymentMethod.CASH_AT_BOARDING.name,
                        OfflinePaymentMethod.CASH_TO_BOAT_REP.name,
                        OfflinePaymentMethod.CASH_TO_AGENT_REP.name
                    ),
                    "varanasiOnlyEnforced" to true,
                    "cancellationHoursFree" to 24L,
                    "updatedByUid" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

        val ghatsSeed = listOf(
            Triple("dashashwamedh", "Dashashwamedh Ghat", "Central Varanasi" to "Iconic evening Ganga Aarti boarding point near Kashi Vishwanath Corridor"),
            Triple("assi_ghat", "Assi Ghat", "South Varanasi" to "Serene sunrise Subah-e-Banaras boarding hub near Assi Crossing"),
            Triple("namo_ghat", "Namo Ghat", "North Varanasi" to "Modern riverfront promenade with wide boarding decks"),
            Triple("kedar_ghat", "Kedar Ghat", "South-Central Varanasi" to "Historic red-and-white striped steps near Kedarnath Temple"),
            Triple("rajendra_prasad_ghat", "Rajendra Prasad Ghat", "Central Varanasi" to "Spacious stone boarding terrace adjacent to Dashashwamedh"),
            Triple("manikarnika_view", "Manikarnika View Ghat", "Heritage Corridor" to "River view route passing ancient Kashi waterfront temples")
        )
        ghatsSeed.forEach { (id, name, zoneAndDesc) ->
            val ref = db.collection("ghats").document(id)
            if (!ref.get().await().exists()) {
                ref.set(
                    mapOf(
                        "name" to name,
                        "zone" to zoneAndDesc.first,
                        "description" to zoneAndDesc.second,
                        "landmark" to "$name Steps, Varanasi",
                        "active" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "admin_seed")
        Result.failure(e)
    }

    suspend fun saveAdminVaultPin(pin: String): Result<Unit> = try {
        val (uid, email) = requireAdmin()
        require(pin.length in 4..8 && pin.all { it.isDigit() }) { "PIN must be 4 to 8 digits." }
        val hash = QrAndReceiptGenerator.sha256Hex("gangasail_vault_$pin")
        db.collection("platform_settings").document("global").update(
            mapOf(
                "adminPinHash" to hash,
                "updatedByUid" to uid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        coreRepo.writeAuditLog(uid, email, UserRole.SUPER_ADMIN.name, "ADMIN_PIN_UPDATED", "SETTINGS", "global", "Super Admin security vault PIN updated.")
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "platform_settings/global")
        Result.failure(e)
    }

    suspend fun updateCommissionRates(
        currentSettings: PlatformSettings,
        newPlatformRate: Double,
        newAgentRate: Double,
        reason: String
    ): Result<Unit> = try {
        val (uid, email) = requireAdmin()
        require(newPlatformRate in 0.0..0.50) { "Platform commission must be between 0% and 50%." }
        require(newAgentRate in 0.0..0.30) { "Agent commission must be between 0% and 30%." }
        require(reason.trim().length >= 3) { "Written reason is mandatory for commission updates." }

        val settingsRef = db.collection("platform_settings").document("global")
        val historyRef = db.collection("commission_history").document()

        db.runBatch { batch ->
            batch.update(
                settingsRef,
                mapOf(
                    "platformCommissionRate" to newPlatformRate,
                    "agentCommissionRate" to newAgentRate,
                    "ownerCommissionRate" to 0.0,
                    "updatedByUid" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                historyRef,
                mapOf(
                    "previousPlatformRate" to currentSettings.platformCommissionRate,
                    "newPlatformRate" to newPlatformRate,
                    "previousAgentRate" to currentSettings.agentCommissionRate,
                    "newAgentRate" to newAgentRate,
                    "adminUid" to uid,
                    "adminEmail" to email,
                    "reason" to reason.trim().take(290),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
        }.await()

        coreRepo.writeAuditLog(
            uid,
            email,
            UserRole.SUPER_ADMIN.name,
            "COMMISSION_RATES_CHANGED",
            "PLATFORM_SETTINGS",
            "global",
            "Platform: ${currentSettings.platformCommissionRate} -> $newPlatformRate, Agent: ${currentSettings.agentCommissionRate} -> $newAgentRate. Reason: ${reason.trim()}"
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "platform_settings/global")
        Result.failure(e)
    }

    suspend fun updateOfflinePaymentMethods(methods: List<String>, cancellationHours: Long): Result<Unit> = try {
        val (uid, email) = requireAdmin()
        require(methods.isNotEmpty()) { "At least one offline cash method must remain enabled." }
        db.collection("platform_settings").document("global").update(
            mapOf(
                "enabledPaymentMethods" to methods,
                "cancellationHoursFree" to cancellationHours.coerceIn(0L, 168L),
                "updatedByUid" to uid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        coreRepo.writeAuditLog(uid, email, UserRole.SUPER_ADMIN.name, "PAYMENT_METHODS_UPDATED", "SETTINGS", "global", "Methods: $methods, Free cancel hrs: $cancellationHours")
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "platform_settings/global")
        Result.failure(e)
    }

    suspend fun updateUserApproval(user: UserProfile, status: ApprovalStatus, active: Boolean): Result<Unit> = try {
        val (uid, email) = requireAdmin()
        db.collection("users").document(user.uid).update(
            mapOf(
                "approvalStatus" to status.name,
                "active" to active,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        coreRepo.sendNotification(
            recipientUid = user.uid,
            title = "Account Status: ${status.label}",
            message = if (status == ApprovalStatus.APPROVED) {
                "Your GangaSail ${user.roleEnum().label} account is now approved."
            } else {
                "Your GangaSail account status was updated to ${status.label}."
            },
            category = "ACCOUNT"
        )
        coreRepo.writeAuditLog(uid, email, UserRole.SUPER_ADMIN.name, "USER_STATUS_UPDATED", "USER", user.uid, "${user.displayName} -> ${status.name}, active=$active")
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/${user.uid}")
        Result.failure(e)
    }

    suspend fun updateBoatApproval(boat: Boat, status: ApprovalStatus): Result<Unit> = try {
        val (uid, email) = requireAdmin()
        db.collection("boats").document(boat.id).update(
            mapOf(
                "approvalStatus" to status.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        coreRepo.sendNotification(
            recipientUid = boat.ownerId,
            title = "Boat ${status.label}: ${boat.name}",
            message = "Super Admin updated ${boat.name} listing status to ${status.label}.",
            category = "BOAT"
        )
        coreRepo.writeAuditLog(uid, email, UserRole.SUPER_ADMIN.name, "BOAT_STATUS_UPDATED", "BOAT", boat.id, "${boat.name} -> ${status.name}")
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "boats/${boat.id}")
        Result.failure(e)
    }

    suspend fun saveGhat(name: String, zone: String, description: String, landmark: String): Result<Unit> = try {
        val (uid, email) = requireAdmin()
        require(name.trim().length >= 2) { "Ghat name required." }
        val docId = name.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').take(60)
        db.collection("ghats").document(docId).set(
            mapOf(
                "name" to name.trim().take(95),
                "zone" to zone.trim().ifBlank { "Varanasi Riverfront" }.take(75),
                "description" to description.trim().take(380),
                "landmark" to landmark.trim().ifBlank { "${name.trim()}, Varanasi" }.take(140),
                "active" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        coreRepo.writeAuditLog(uid, email, UserRole.SUPER_ADMIN.name, "GHAT_ADDED", "GHAT", docId, "Added Varanasi ghat: ${name.trim()}")
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "ghats")
        Result.failure(e)
    }

    suspend fun toggleGhatActive(ghat: Ghat, active: Boolean): Result<Unit> = try {
        val (uid, email) = requireAdmin()
        db.collection("ghats").document(ghat.id).update(
            mapOf("active" to active, "updatedAt" to FieldValue.serverTimestamp())
        ).await()
        coreRepo.writeAuditLog(uid, email, UserRole.SUPER_ADMIN.name, "GHAT_TOGGLED", "GHAT", ghat.id, "${ghat.name} active=$active")
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "ghats/${ghat.id}")
        Result.failure(e)
    }

    suspend fun recordOfflinePayment(
        booking: Booking,
        amount: Double,
        method: OfflinePaymentMethod,
        collectionDateMillis: Long,
        collectorName: String,
        referenceNumber: String,
        existingPayments: List<OfflinePayment>
    ): Result<Unit> = try {
        val (uid, email) = requireAdmin()
        val validation = CommissionEngine.validateOfflinePayment(
            booking = booking,
            amount = amount,
            collectionDateMillis = collectionDateMillis,
            referenceNumber = referenceNumber,
            existingPayments = existingPayments
        )
        validation.getOrThrow()

        val roundedAmount = CommissionEngine.roundMoney(amount)
        val bookingRef = db.collection("bookings").document(booking.id)
        val paymentRef = db.collection("payments").document()

        db.runTransaction { tx ->
            val snap = tx.get(bookingRef)
            val currentPaid = snap.getDouble("amountPaid") ?: 0.0
            val finalPrice = snap.getDouble("finalPrice") ?: booking.finalPrice
            val currentStatus = snap.getString("status") ?: booking.status
            val newPaid = CommissionEngine.roundMoney(currentPaid + roundedAmount)
            val newBalance = CommissionEngine.roundMoney((finalPrice - newPaid).coerceAtLeast(0.0))
            if (newPaid > CommissionEngine.roundMoney(finalPrice)) {
                throw IllegalArgumentException("Payment exceeds outstanding balance.")
            }
            val nextStatus = when {
                currentStatus == BookingStatus.BOARDED.name || currentStatus == BookingStatus.COMPLETED.name -> currentStatus
                newBalance == 0.0 -> BookingStatus.FULLY_PAID.name
                else -> BookingStatus.PARTIALLY_PAID.name
            }

            tx.update(
                bookingRef,
                mapOf(
                    "amountPaid" to newPaid,
                    "outstandingBalance" to newBalance,
                    "status" to nextStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val paymentMap = buildMap<String, Any> {
                put("bookingId", booking.id)
                put("bookingNumber", booking.bookingNumber)
                put("ownerId", booking.ownerId)
                if (!booking.agentId.isNullOrBlank()) put("agentId", booking.agentId)
                put("customerId", booking.customerId)
                put("amount", roundedAmount)
                put("paymentMethod", method.name)
                put("collectionDateMillis", collectionDateMillis)
                put("collectorName", collectorName.trim().take(95))
                put("referenceNumber", referenceNumber.trim().take(75))
                put("recordedByAdminUid", uid)
                put("recordedByAdminEmail", email)
                put("paymentStatus", PaymentStatus.VERIFIED.name)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            tx.set(paymentRef, paymentMap)
        }.await()

        coreRepo.writeAuditLog(
            uid,
            email,
            UserRole.SUPER_ADMIN.name,
            "OFFLINE_PAYMENT_RECORDED",
            "BOOKING",
            booking.id,
            "₹$roundedAmount via ${method.name} by ${collectorName.trim()} (Ref: ${referenceNumber.trim()})"
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "payments")
        Result.failure(e)
    }

    suspend fun voidOfflinePayment(payment: OfflinePayment, reason: String): Result<Unit> = try {
        val (uid, email) = requireAdmin()
        require(payment.statusEnum() == PaymentStatus.VERIFIED) { "Payment is already voided." }
        require(reason.trim().length >= 3) { "Written reason is mandatory to void a payment." }

        val paymentRef = db.collection("payments").document(payment.id)
        val bookingRef = db.collection("bookings").document(payment.bookingId)

        db.runTransaction { tx ->
            val bkSnap = tx.get(bookingRef)
            val currentPaid = bkSnap.getDouble("amountPaid") ?: 0.0
            val finalPrice = bkSnap.getDouble("finalPrice") ?: 0.0
            val newPaid = CommissionEngine.roundMoney((currentPaid - payment.amount).coerceAtLeast(0.0))
            val newBalance = CommissionEngine.roundMoney((finalPrice - newPaid).coerceAtLeast(0.0))
            val curStatus = bkSnap.getString("status") ?: BookingStatus.PAYMENT_PENDING.name
            val nextStatus = when {
                curStatus in listOf(BookingStatus.CANCELLED.name, BookingStatus.REFUND_PENDING.name, BookingStatus.REFUNDED.name) -> curStatus
                newPaid == 0.0 -> BookingStatus.PAYMENT_PENDING.name
                else -> BookingStatus.PARTIALLY_PAID.name
            }
            tx.update(
                paymentRef,
                mapOf(
                    "paymentStatus" to PaymentStatus.VOIDED.name,
                    "voidReason" to reason.trim().take(280),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            tx.update(
                bookingRef,
                mapOf(
                    "amountPaid" to newPaid,
                    "outstandingBalance" to newBalance,
                    "status" to nextStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }.await()

        coreRepo.writeAuditLog(
            uid,
            email,
            UserRole.SUPER_ADMIN.name,
            "OFFLINE_PAYMENT_VOIDED",
            "PAYMENT",
            payment.id,
            "Voided ₹${payment.amount} on ${payment.bookingNumber}. Reason: ${reason.trim()}"
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "payments/${payment.id}")
        Result.failure(e)
    }

    suspend fun completeBookingAndCreditCommissions(booking: Booking): Result<Unit> = try {
        val (uid, email) = requireAdmin()
        val isFullyPaid = CommissionEngine.roundMoney(booking.outstandingBalance) == 0.0 &&
            CommissionEngine.roundMoney(booking.amountPaid) >= CommissionEngine.roundMoney(booking.finalPrice)
        require(isFullyPaid) { "Full offline payment must be verified before marking Completed." }

        val agentId = booking.agentId
        val eligibleAgent = !agentId.isNullOrBlank() &&
            agentId != booking.customerId &&
            booking.agentCommissionAmount > 0.0

        db.collection("bookings").document(booking.id).update(
            mapOf(
                "status" to BookingStatus.COMPLETED.name,
                "commissionCredited" to eligibleAgent,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()

        if (eligibleAgent) {
            coreRepo.sendNotification(
                recipientUid = agentId.orEmpty(),
                title = "Commission Credited: ${booking.bookingNumber}",
                message = "₹%.2f agent commission is now unlocked and payable.".format(booking.agentCommissionAmount),
                category = "COMMISSION"
            )
        }
        coreRepo.writeAuditLog(
            uid,
            email,
            UserRole.SUPER_ADMIN.name,
            "BOOKING_COMPLETED",
            "BOOKING",
            booking.id,
            "Marked COMPLETED; commissionCredited=$eligibleAgent"
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "bookings/${booking.id}")
        Result.failure(e)
    }

    suspend fun processOwnerPayout(booking: Booking, referenceNumber: String): Result<Unit> = try {
        val (uid, email) = requireAdmin()
        require(booking.ownerPayoutStatus != PayoutStatus.PAID.name) { "Owner payout already settled." }
        require(booking.statusEnum() == BookingStatus.COMPLETED) { "Complete booking & verify payment before owner payout." }
        val refNum = referenceNumber.trim().ifBlank { "OWN-${booking.bookingNumber}" }

        val payoutRef = db.collection("payouts").document()
        val bookingRef = db.collection("bookings").document(booking.id)

        db.runBatch { batch ->
            batch.set(
                payoutRef,
                mapOf(
                    "payoutType" to PayoutType.OWNER_PAYOUT.name,
                    "recipientId" to booking.ownerId,
                    "recipientName" to booking.ownerName,
                    "bookingId" to booking.id,
                    "bookingNumber" to booking.bookingNumber,
                    "amount" to booking.basePrice,
                    "paymentMethod" to "Offline Owner Settlement",
                    "referenceNumber" to refNum,
                    "status" to PayoutStatus.PAID.name,
                    "processedByAdminUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                bookingRef,
                mapOf(
                    "ownerPayoutStatus" to PayoutStatus.PAID.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }.await()
        coreRepo.writeAuditLog(uid, email, UserRole.SUPER_ADMIN.name, "OWNER_PAYOUT_PAID", "BOOKING", booking.id, "Paid ₹${booking.basePrice} (100% base price) to ${booking.ownerName}")
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "payouts")
        Result.failure(e)
    }

    suspend fun processAgentPayout(booking: Booking, referenceNumber: String): Result<Unit> = try {
        val (uid, email) = requireAdmin()
        require(CommissionEngine.isEligibleForAgentCommissionCredit(booking)) {
            "Booking is not eligible for agent commission payout."
        }
        require(booking.agentPayoutStatus != PayoutStatus.PAID.name) { "Agent commission already paid." }
        val agentId = requireNotNull(booking.agentId)
        val refNum = referenceNumber.trim().ifBlank { "AGT-${booking.bookingNumber}" }

        val payoutRef = db.collection("payouts").document()
        val bookingRef = db.collection("bookings").document(booking.id)

        db.runBatch { batch ->
            batch.set(
                payoutRef,
                mapOf(
                    "payoutType" to PayoutType.AGENT_PAYOUT.name,
                    "recipientId" to agentId,
                    "recipientName" to (booking.agentName ?: "Agent"),
                    "bookingId" to booking.id,
                    "bookingNumber" to booking.bookingNumber,
                    "amount" to booking.agentCommissionAmount,
                    "paymentMethod" to "Offline Agent Settlement",
                    "referenceNumber" to refNum,
                    "status" to PayoutStatus.PAID.name,
                    "processedByAdminUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                bookingRef,
                mapOf(
                    "agentPayoutStatus" to PayoutStatus.PAID.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }.await()
        coreRepo.writeAuditLog(uid, email, UserRole.SUPER_ADMIN.name, "AGENT_PAYOUT_PAID", "BOOKING", booking.id, "Paid ₹${booking.agentCommissionAmount} to ${booking.agentName}")
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "payouts")
        Result.failure(e)
    }

    suspend fun processRefund(refund: RefundRecord, approveAndMarkRefunded: Boolean, refNum: String): Result<Unit> = try {
        val (uid, email) = requireAdmin()
        val newRefundStatus = if (approveAndMarkRefunded) RefundStatus.REFUNDED.name else RefundStatus.REJECTED.name
        val refundRef = db.collection("refunds").document(refund.id)
        val bookingRef = db.collection("bookings").document(refund.bookingId)

        db.runBatch { batch ->
            batch.update(
                refundRef,
                buildMap<String, Any> {
                    put("status", newRefundStatus)
                    put("processedByAdminUid", uid)
                    if (refNum.isNotBlank()) put("referenceNumber", refNum.trim().take(75))
                    put("updatedAt", FieldValue.serverTimestamp())
                }
            )
            if (approveAndMarkRefunded) {
                batch.update(
                    bookingRef,
                    mapOf(
                        "status" to BookingStatus.REFUNDED.name,
                        "commissionCredited" to false,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
        }.await()

        coreRepo.sendNotification(
            recipientUid = refund.customerId,
            title = "Refund $newRefundStatus: ${refund.bookingNumber}",
            message = if (approveAndMarkRefunded) {
                "Your offline refund of ₹%.2f has been processed (Ref: ${refNum.ifBlank { "ADMIN" }}).".format(refund.amount)
            } else {
                "Your refund request for ${refund.bookingNumber} was declined."
            },
            category = "REFUND"
        )
        coreRepo.writeAuditLog(uid, email, UserRole.SUPER_ADMIN.name, "REFUND_PROCESSED", "REFUND", refund.id, "${refund.bookingNumber} -> $newRefundStatus")
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "refunds/${refund.id}")
        Result.failure(e)
    }

    suspend fun resolveSupportTicket(ticket: SupportTicket, reply: String): Result<Unit> = try {
        val (uid, email) = requireAdmin()
        db.collection("support_tickets").document(ticket.id).update(
            mapOf(
                "status" to TicketStatus.RESOLVED.name,
                "adminReply" to reply.trim().take(950),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        coreRepo.writeAuditLog(uid, email, UserRole.SUPER_ADMIN.name, "SUPPORT_RESOLVED", "TICKET", ticket.id, "Resolved ticket ${ticket.subject}")
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "support_tickets/${ticket.id}")
        Result.failure(e)
    }
}
