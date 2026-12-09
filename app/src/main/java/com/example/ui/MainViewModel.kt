package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.GangaSailAdminRepository
import com.example.data.GangaSailRepository
import com.example.domain.AppNotification
import com.example.domain.ApprovalStatus
import com.example.domain.AuditLog
import com.example.domain.Boat
import com.example.domain.BoatCategory
import com.example.domain.BoatReview
import com.example.domain.Booking
import com.example.domain.CommissionHistory
import com.example.domain.Ghat
import com.example.domain.OfflinePayment
import com.example.domain.OfflinePaymentMethod
import com.example.domain.PayoutRecord
import com.example.domain.PlatformSettings
import com.example.domain.ReferralCode
import com.example.domain.RefundRecord
import com.example.domain.SUPER_ADMIN_EMAIL
import com.example.domain.SlotLock
import com.example.domain.SupportTicket
import com.example.domain.UserProfile
import com.example.domain.UserRole
import com.example.util.QrAndReceiptGenerator
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.random.Random

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

class MainViewModel(
    private val repo: GangaSailRepository,
    private val adminRepo: GangaSailAdminRepository,
    val currentUserId: String,
    val currentUserEmail: String,
    val isEmailVerified: Boolean
) : ViewModel() {

    val isSuperAdminAccount: Boolean =
        currentUserEmail.equals(SUPER_ADMIN_EMAIL, ignoreCase = true) && isEmailVerified

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private val _actionError = MutableStateFlow<String?>(null)
    val actionError: StateFlow<String?> = _actionError.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    // Super Admin Vault Security State (in-memory session lock, attempt lockout, OTP challenge)
    private val _adminVaultUnlocked = MutableStateFlow(false)
    val adminVaultUnlocked: StateFlow<Boolean> = _adminVaultUnlocked.asStateFlow()

    private val _adminFailedAttempts = MutableStateFlow(0)
    val adminFailedAttempts: StateFlow<Int> = _adminFailedAttempts.asStateFlow()

    private val _adminLockoutUntilMs = MutableStateFlow(0L)
    val adminLockoutUntilMs: StateFlow<Long> = _adminLockoutUntilMs.asStateFlow()

    private val _currentAdminOtp = MutableStateFlow<String?>(null)
    val currentAdminOtp: StateFlow<String?> = _currentAdminOtp.asStateFlow()

    private val _lastAdminActivityMs = MutableStateFlow(System.currentTimeMillis())

    private fun <T> Flow<T>.toSafeUiState(tag: String, fallbackLabel: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w("MainVM-$tag", "Failed to observe $fallbackLabel", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load $fallbackLabel"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val userProfileState: StateFlow<UiState<UserProfile?>> =
        repo.observeCurrentUserProfile(currentUserId)
            .toSafeUiState("Profile", "user profile")

    val platformSettings: StateFlow<PlatformSettings> =
        repo.observePlatformSettings()
            .catch { emit(PlatformSettings(id = "global")) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), PlatformSettings(id = "global"))

    val approvedGhats: StateFlow<List<Ghat>> =
        repo.observeApprovedGhats()
            .catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val approvedBoatsState: StateFlow<UiState<List<Boat>>> =
        repo.observeApprovedBoats()
            .toSafeUiState("Boats", "Varanasi boats")

    val customerBookingsState: StateFlow<UiState<List<Booking>>> =
        repo.observeCustomerBookings(currentUserId)
            .toSafeUiState("CustomerBookings", "bookings")

    val customerPayments: StateFlow<List<OfflinePayment>> =
        repo.observeCustomerPayments(currentUserId)
            .catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val userNotifications: StateFlow<List<AppNotification>> =
        repo.observeUserNotifications(currentUserId)
            .catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val userTickets: StateFlow<List<SupportTicket>> =
        repo.observeUserTickets(currentUserId)
            .catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val activeReferralCodes: StateFlow<List<ReferralCode>> =
        repo.observeActiveReferralCodes()
            .catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    // Role-conditional streams for Boat Owner & Agent
    @OptIn(ExperimentalCoroutinesApi::class)
    val ownerBoats: StateFlow<List<Boat>> = userProfileState.flatMapLatest { state ->
        val profile = (state as? UiState.Success)?.data
        if (profile?.roleEnum() == UserRole.BOAT_OWNER) {
            repo.observeOwnerBoats(currentUserId).catch { emit(emptyList()) }
        } else {
            flowOf(emptyList())
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val ownerBookings: StateFlow<List<Booking>> = userProfileState.flatMapLatest { state ->
        val profile = (state as? UiState.Success)?.data
        if (profile?.roleEnum() == UserRole.BOAT_OWNER) {
            repo.observeOwnerBookings(currentUserId).catch { emit(emptyList()) }
        } else {
            flowOf(emptyList())
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val agentBookings: StateFlow<List<Booking>> = userProfileState.flatMapLatest { state ->
        val profile = (state as? UiState.Success)?.data
        if (profile?.roleEnum() == UserRole.AGENT) {
            repo.observeAgentBookings(currentUserId).catch { emit(emptyList()) }
        } else {
            flowOf(emptyList())
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val recipientPayouts: StateFlow<List<PayoutRecord>> = userProfileState.flatMapLatest { state ->
        val profile = (state as? UiState.Success)?.data
        if (profile?.roleEnum() == UserRole.BOAT_OWNER || profile?.roleEnum() == UserRole.AGENT) {
            repo.observeRecipientPayouts(currentUserId).catch { emit(emptyList()) }
        } else {
            flowOf(emptyList())
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    // Selected boat dynamic streams (slot locks & reviews)
    private val _selectedBoatId = MutableStateFlow<String?>(null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val selectedBoatLocks: StateFlow<List<SlotLock>> = _selectedBoatId.flatMapLatest { id ->
        if (id.isNullOrBlank()) flowOf(emptyList())
        else repo.observeActiveSlotLocks(id).catch { emit(emptyList()) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val selectedBoatReviews: StateFlow<List<BoatReview>> = _selectedBoatId.flatMapLatest { id ->
        if (id.isNullOrBlank()) flowOf(emptyList())
        else repo.observeBoatReviews(id).catch { emit(emptyList()) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    // Super Admin EXCLUSIVE streams (strictly gated by isSuperAdminAccount)
    val adminUsers: StateFlow<List<UserProfile>> =
        if (isSuperAdminAccount) adminRepo.observeAllUsers().catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
        else MutableStateFlow(emptyList())

    val adminBoats: StateFlow<List<Boat>> =
        if (isSuperAdminAccount) adminRepo.observeAllBoats().catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
        else MutableStateFlow(emptyList())

    val adminGhats: StateFlow<List<Ghat>> =
        if (isSuperAdminAccount) adminRepo.observeAllGhats().catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
        else MutableStateFlow(emptyList())

    val adminBookings: StateFlow<List<Booking>> =
        if (isSuperAdminAccount) adminRepo.observeAllBookings().catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
        else MutableStateFlow(emptyList())

    val adminPayments: StateFlow<List<OfflinePayment>> =
        if (isSuperAdminAccount) adminRepo.observeAllPayments().catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
        else MutableStateFlow(emptyList())

    val adminRefunds: StateFlow<List<RefundRecord>> =
        if (isSuperAdminAccount) adminRepo.observeAllRefunds().catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
        else MutableStateFlow(emptyList())

    val adminPayouts: StateFlow<List<PayoutRecord>> =
        if (isSuperAdminAccount) adminRepo.observeAllPayouts().catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
        else MutableStateFlow(emptyList())

    val adminCommissionHistory: StateFlow<List<CommissionHistory>> =
        if (isSuperAdminAccount) adminRepo.observeCommissionHistory().catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
        else MutableStateFlow(emptyList())

    val adminAuditLogs: StateFlow<List<AuditLog>> =
        if (isSuperAdminAccount) adminRepo.observeAuditLogs().catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
        else MutableStateFlow(emptyList())

    val adminNotifications: StateFlow<List<AppNotification>> =
        if (isSuperAdminAccount) adminRepo.observeAdminNotifications().catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
        else MutableStateFlow(emptyList())

    val adminSupportTickets: StateFlow<List<SupportTicket>> =
        if (isSuperAdminAccount) adminRepo.observeAllSupportTickets().catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
        else MutableStateFlow(emptyList())

    init {
        if (isSuperAdminAccount) {
            viewModelScope.launch {
                adminRepo.seedAdminInfrastructureIfNeeded()
            }
        }
    }

    fun clearFeedback() {
        _actionMessage.value = null
        _actionError.value = null
    }

    fun selectBoatForDetail(boatId: String?) {
        _selectedBoatId.value = boatId
    }

    fun touchAdminSession() {
        val now = System.currentTimeMillis()
        if (_adminVaultUnlocked.value && now - _lastAdminActivityMs.value > 15 * 60_000L) {
            _adminVaultUnlocked.value = false
            _actionError.value = "Super Admin Vault auto-locked after 15 minutes of inactivity."
        }
        _lastAdminActivityMs.value = now
    }

    fun lockAdminVault() {
        _adminVaultUnlocked.value = false
        _currentAdminOtp.value = null
    }

    fun generateAdminOtpChallenge() {
        _currentAdminOtp.value = Random.nextInt(100000, 999999).toString()
    }

    fun unlockAdminVault(pin: String, otpInput: String) {
        val now = System.currentTimeMillis()
        if (now < _adminLockoutUntilMs.value) {
            val secs = ((_adminLockoutUntilMs.value - now) / 1000L) + 1
            _actionError.value = "Too many failed attempts. Retry in ${secs}s."
            return
        }
        val expectedPinHash = platformSettings.value.adminPinHash
        if (expectedPinHash.isNullOrBlank()) {
            // First-run Vault PIN setup
            if (pin.length !in 4..8 || !pin.all { it.isDigit() }) {
                _actionError.value = "Set a 4-8 digit Super Admin Vault PIN."
                return
            }
            runAction("Super Admin Vault PIN initialized & unlocked.") {
                adminRepo.saveAdminVaultPin(pin).onSuccess {
                    _adminVaultUnlocked.value = true
                    _lastAdminActivityMs.value = System.currentTimeMillis()
                    _adminFailedAttempts.value = 0
                }
            }
            return
        }

        val enteredHash = QrAndReceiptGenerator.sha256Hex("gangasail_vault_$pin")
        val otpRequired = _currentAdminOtp.value
        val otpValid = otpRequired == null || otpInput.trim() == otpRequired
        if (enteredHash == expectedPinHash && otpValid) {
            _adminVaultUnlocked.value = true
            _adminFailedAttempts.value = 0
            _currentAdminOtp.value = null
            _lastAdminActivityMs.value = System.currentTimeMillis()
            _actionMessage.value = "Super Admin Vault unlocked."
        } else {
            val attempts = _adminFailedAttempts.value + 1
            _adminFailedAttempts.value = attempts
            if (attempts >= 5) {
                _adminLockoutUntilMs.value = now + 60_000L
                _actionError.value = "5 failed Super Admin attempts. Locked for 60 seconds."
            } else {
                _actionError.value = "Invalid Vault PIN or OTP (${5 - attempts} attempts remaining)."
            }
        }
    }

    private fun runAction(successMessage: String, block: suspend () -> Result<Unit>) {
        viewModelScope.launch {
            _isBusy.value = true
            _actionError.value = null
            _actionMessage.value = null
            val res = block()
            _isBusy.value = false
            res.onSuccess {
                _actionMessage.value = successMessage
            }.onFailure { err ->
                _actionError.value = err.message ?: "Operation failed."
            }
        }
    }

    fun registerProfile(role: UserRole, displayName: String, phone: String, permitNumber: String?) {
        runAction("Welcome to GangaSail!") {
            repo.registerUserProfile(role, displayName, phone, permitNumber, null)
        }
    }

    fun registerBoat(
        owner: UserProfile,
        name: String,
        category: BoatCategory,
        description: String,
        capacity: Long,
        basePrice: Double,
        ghat: Ghat,
        permitNumber: String,
        safetyEquipment: List<String>,
        slots: List<String>,
        imageResKey: String,
        photoUris: List<String>
    ) {
        runAction("Boat submitted for Super Admin permit verification.") {
            repo.registerBoat(owner, name, category, description, capacity, basePrice, ghat, permitNumber, safetyEquipment, slots, imageResKey, photoUris)
        }
    }

    fun toggleBoatActive(boatId: String, active: Boolean) {
        runAction(if (active) "Boat marked active." else "Boat paused from listings.") {
            repo.toggleBoatActive(boatId, active)
        }
    }

    fun createBooking(
        boat: Boat,
        bookingDate: String,
        timeSlot: String,
        passengerCount: Long,
        customerName: String,
        customerPhone: String,
        notes: String,
        referralCode: String?,
        agentProfile: UserProfile? = null,
        onBooked: (Booking) -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            _actionError.value = null
            val res = repo.createBookingWithLock(
                boat = boat,
                bookingDate = bookingDate,
                timeSlot = timeSlot,
                passengerCount = passengerCount,
                customerName = customerName,
                customerPhone = customerPhone,
                passengerNotes = notes,
                referralCodeInput = referralCode,
                explicitAgentProfile = agentProfile
            )
            _isBusy.value = false
            res.onSuccess { booking ->
                _actionMessage.value = "Booking ${booking.bookingNumber} requested! Code: ${booking.verificationCode}"
                onBooked(booking)
            }.onFailure { err ->
                _actionError.value = err.message ?: "Failed to create booking."
            }
        }
    }

    fun ownerDecideBooking(booking: Booking, accept: Boolean, reason: String = "") {
        runAction(if (accept) "Booking ${booking.bookingNumber} confirmed." else "Booking declined.") {
            repo.ownerDecideBooking(booking, accept, reason)
        }
    }

    fun verifyBookingQr(booking: Booking, code: String) {
        runAction("QR verified! Passenger marked Boarded.") {
            repo.verifyBookingQr(booking, code)
        }
    }

    fun cancelBooking(booking: Booking, reason: String) {
        runAction(
            if (booking.amountPaid > 0.0) "Booking cancelled. Refund request sent to Super Admin."
            else "Booking ${booking.bookingNumber} cancelled."
        ) {
            repo.cancelBookingByCustomer(booking, reason)
        }
    }

    fun submitReview(booking: Booking, rating: Long, comment: String) {
        runAction("Thank you for reviewing ${booking.boatName}!") {
            repo.submitReview(booking, rating, comment)
        }
    }

    fun requestAgentWithdrawal(agent: UserProfile, booking: Booking) {
        runAction("Withdrawal request submitted for ${booking.bookingNumber}.") {
            repo.requestAgentWithdrawal(agent, booking.agentCommissionAmount, booking)
        }
    }

    fun submitSupportTicket(user: UserProfile, subject: String, message: String) {
        runAction("Support ticket submitted to GangaSail Varanasi desk.") {
            repo.submitSupportTicket(user, subject, message)
        }
    }

    fun markNotificationRead(id: String) {
        viewModelScope.launch { repo.markNotificationRead(id) }
    }

    // Super Admin exclusive mutations
    fun adminUpdateUserApproval(user: UserProfile, status: ApprovalStatus, active: Boolean) {
        runAction("${user.displayName} updated to ${status.label}.") {
            adminRepo.updateUserApproval(user, status, active)
        }
    }

    fun adminUpdateBoatApproval(boat: Boat, status: ApprovalStatus) {
        runAction("${boat.name} updated to ${status.label}.") {
            adminRepo.updateBoatApproval(boat, status)
        }
    }

    fun adminUpdateCommissions(newPlatformRate: Double, newAgentRate: Double, reason: String) {
        runAction("Commission rates updated for future bookings & logged in audit history.") {
            adminRepo.updateCommissionRates(platformSettings.value, newPlatformRate, newAgentRate, reason)
        }
    }

    fun adminUpdatePaymentMethods(methods: List<String>, cancelHours: Long) {
        runAction("Offline payment methods & cancellation policy updated.") {
            adminRepo.updateOfflinePaymentMethods(methods, cancelHours)
        }
    }

    fun adminSaveGhat(name: String, zone: String, description: String, landmark: String) {
        runAction("Varanasi ghat '$name' added to approved boarding locations.") {
            adminRepo.saveGhat(name, zone, description, landmark)
        }
    }

    fun adminToggleGhat(ghat: Ghat, active: Boolean) {
        runAction("${ghat.name} ${if (active) "enabled" else "disabled"}.") {
            adminRepo.toggleGhatActive(ghat, active)
        }
    }

    fun adminRecordOfflinePayment(
        booking: Booking,
        amount: Double,
        method: OfflinePaymentMethod,
        collectionDateMillis: Long,
        collectorName: String,
        referenceNumber: String
    ) {
        runAction("Offline payment ₹%.2f verified for ${booking.bookingNumber}.".format(amount)) {
            adminRepo.recordOfflinePayment(
                booking = booking,
                amount = amount,
                method = method,
                collectionDateMillis = collectionDateMillis,
                collectorName = collectorName,
                referenceNumber = referenceNumber,
                existingPayments = adminPayments.value
            )
        }
    }

    fun adminVoidPayment(payment: OfflinePayment, reason: String) {
        runAction("Payment ${payment.referenceNumber} voided & ledger updated.") {
            adminRepo.voidOfflinePayment(payment, reason)
        }
    }

    fun adminCompleteBooking(booking: Booking) {
        runAction("${booking.bookingNumber} marked Completed & eligible commissions credited.") {
            adminRepo.completeBookingAndCreditCommissions(booking)
        }
    }

    fun adminProcessOwnerPayout(booking: Booking, referenceNumber: String) {
        runAction("Owner payout ₹%.2f recorded for ${booking.ownerName}.".format(booking.basePrice)) {
            adminRepo.processOwnerPayout(booking, referenceNumber)
        }
    }

    fun adminProcessAgentPayout(booking: Booking, referenceNumber: String) {
        runAction("Agent commission ₹%.2f recorded.".format(booking.agentCommissionAmount)) {
            adminRepo.processAgentPayout(booking, referenceNumber)
        }
    }

    fun adminProcessRefund(refund: RefundRecord, approve: Boolean, refNum: String) {
        runAction(if (approve) "Refund ₹%.2f marked Refunded.".format(refund.amount) else "Refund request rejected.") {
            adminRepo.processRefund(refund, approve, refNum)
        }
    }

    fun adminResolveTicket(ticket: SupportTicket, reply: String) {
        runAction("Support ticket resolved.") {
            adminRepo.resolveSupportTicket(ticket, reply)
        }
    }

    fun adminUpdateVaultPin(newPin: String) {
        runAction("Super Admin Security Vault PIN updated.") {
            adminRepo.saveAdminVaultPin(newPin)
        }
    }
}
