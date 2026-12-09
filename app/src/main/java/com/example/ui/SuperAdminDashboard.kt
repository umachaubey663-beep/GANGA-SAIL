package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.ApprovalStatus
import com.example.domain.Booking
import com.example.domain.BookingStatus
import com.example.domain.CommissionEngine
import com.example.domain.OfflinePaymentMethod
import com.example.domain.PaymentStatus
import com.example.domain.PayoutStatus
import com.example.domain.RefundStatus
import com.example.domain.UserRole
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldVerified
import com.example.ui.theme.GangaNavy
import com.example.ui.theme.GangaTurquoise
import com.example.ui.theme.GangaTurquoiseContainer
import com.example.ui.theme.KashiGold
import com.example.ui.theme.SaffronAmber
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class AdminSection(val title: String) {
    OVERVIEW("1. Overview"),
    BOAT_OWNERS("2. Boat Owners"),
    BOAT_MANAGEMENT("3. Boat Management"),
    AGENTS("4. Agents"),
    CUSTOMERS("5. Customers"),
    BOOKINGS("6. Bookings"),
    OFFLINE_PAYMENTS("7. Offline Payments"),
    CASH_MANAGEMENT("8. Cash Management"),
    COMMISSION_CONTROL("9. Commission Control"),
    OWNER_PAYOUTS("10. Owner Payouts"),
    AGENT_PAYOUTS("11. Agent Payouts"),
    REFUNDS("12. Refunds"),
    REPORTS("13. Reports"),
    NOTIFICATIONS("14. Notifications"),
    SETTINGS("15. Settings"),
    SECURITY_AUDIT("16. Security & Audit Logs")
}

@Composable
fun SuperAdminDashboard(viewModel: MainViewModel) {
    if (!viewModel.isSuperAdminAccount) {
        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text(
                "Access Denied: Exclusive Super Admin authorization required.",
                color = CrimsonAlert,
                style = MaterialTheme.typography.titleMedium
            )
        }
        return
    }

    val vaultUnlocked by viewModel.adminVaultUnlocked.collectAsStateWithLifecycle()
    val settings by viewModel.platformSettings.collectAsStateWithLifecycle()
    val otpChallenge by viewModel.currentAdminOtp.collectAsStateWithLifecycle()
    val actionError by viewModel.actionError.collectAsStateWithLifecycle()

    if (!vaultUnlocked) {
        SuperAdminVaultGate(
            hasConfiguredPin = !settings.adminPinHash.isNullOrBlank(),
            otpChallenge = otpChallenge,
            errorMessage = actionError,
            onRequestOtp = { viewModel.generateAdminOtpChallenge() },
            onUnlock = { pin, otp -> viewModel.unlockAdminVault(pin, otp) }
        )
        return
    }

    var activeSection by remember { mutableStateOf(AdminSection.OVERVIEW) }
    LaunchedEffect(activeSection) {
        viewModel.touchAdminSession()
    }

    val users by viewModel.adminUsers.collectAsStateWithLifecycle()
    val boats by viewModel.adminBoats.collectAsStateWithLifecycle()
    val ghats by viewModel.adminGhats.collectAsStateWithLifecycle()
    val bookings by viewModel.adminBookings.collectAsStateWithLifecycle()
    val payments by viewModel.adminPayments.collectAsStateWithLifecycle()
    val refunds by viewModel.adminRefunds.collectAsStateWithLifecycle()
    val payouts by viewModel.adminPayouts.collectAsStateWithLifecycle()
    val commissionHistory by viewModel.adminCommissionHistory.collectAsStateWithLifecycle()
    val auditLogs by viewModel.adminAuditLogs.collectAsStateWithLifecycle()
    val adminNotifs by viewModel.adminNotifications.collectAsStateWithLifecycle()
    val supportTickets by viewModel.adminSupportTickets.collectAsStateWithLifecycle()

    Column(modifier = Modifier.fillMaxSize()) {
        // Super Admin Header Bar
        Surface(color = GangaNavy, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.AdminPanelSettings, contentDescription = null, tint = KashiGold)
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text("Super Admin Command Center", style = MaterialTheme.typography.titleMedium, color = Color.White)
                            Text("Exclusive Founder Control • ${viewModel.currentUserEmail}", style = MaterialTheme.typography.labelSmall, color = KashiGold)
                        }
                    }
                    IconButton(onClick = { viewModel.lockAdminVault() }) {
                        Icon(Icons.Default.Lock, contentDescription = "Lock Admin Vault", tint = Color.White)
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AdminSection.entries.forEach { sec ->
                        FilterChip(
                            selected = activeSection == sec,
                            onClick = { activeSection = sec },
                            label = { Text(sec.title) }
                        )
                    }
                }
            }
        }

        // Section Body
        when (activeSection) {
            AdminSection.OVERVIEW -> AdminOverviewSection(users, bookings, payments, refunds)
            AdminSection.BOAT_OWNERS -> AdminUsersSection(
                title = "Boat Owners",
                users = users.filter { it.roleEnum() == UserRole.BOAT_OWNER },
                viewModel = viewModel
            )
            AdminSection.BOAT_MANAGEMENT -> AdminBoatsSection(boats = boats, viewModel = viewModel)
            AdminSection.AGENTS -> AdminUsersSection(
                title = "Independent Agents",
                users = users.filter { it.roleEnum() == UserRole.AGENT },
                viewModel = viewModel
            )
            AdminSection.CUSTOMERS -> AdminCustomersSection(
                customers = users.filter { it.roleEnum() == UserRole.CUSTOMER },
                bookings = bookings
            )
            AdminSection.BOOKINGS -> AdminBookingsSection(bookings = bookings, viewModel = viewModel)
            AdminSection.OFFLINE_PAYMENTS -> AdminOfflinePaymentsSection(bookings = bookings, payments = payments, settings = settings, viewModel = viewModel)
            AdminSection.CASH_MANAGEMENT -> AdminCashManagementSection(bookings = bookings, payments = payments, payouts = payouts, refunds = refunds)
            AdminSection.COMMISSION_CONTROL -> AdminCommissionControlSection(settings = settings, history = commissionHistory, viewModel = viewModel)
            AdminSection.OWNER_PAYOUTS -> AdminOwnerPayoutsSection(bookings = bookings, payouts = payouts, viewModel = viewModel)
            AdminSection.AGENT_PAYOUTS -> AdminAgentPayoutsSection(bookings = bookings, payouts = payouts, viewModel = viewModel)
            AdminSection.REFUNDS -> AdminRefundsSection(refunds = refunds, viewModel = viewModel)
            AdminSection.REPORTS -> AdminReportsSection(bookings = bookings, payments = payments, payouts = payouts, refunds = refunds)
            AdminSection.NOTIFICATIONS -> AdminNotificationsSection(notifications = adminNotifs, tickets = supportTickets, viewModel = viewModel)
            AdminSection.SETTINGS -> AdminSettingsSection(settings = settings, ghats = ghats, viewModel = viewModel)
            AdminSection.SECURITY_AUDIT -> AdminSecurityAuditSection(auditLogs = auditLogs, viewModel = viewModel)
        }
    }
}

@Composable
private fun SuperAdminVaultGate(
    hasConfiguredPin: Boolean,
    otpChallenge: String?,
    errorMessage: String?,
    onRequestOtp: () -> Unit,
    onUnlock: (String, String) -> Unit
) {
    var pin by remember { mutableStateOf("") }
    var otp by remember { mutableStateOf("") }

    Box(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier.widthIn(max = 460.dp).fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
        ) {
            Column(modifier = Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Security, contentDescription = null, tint = GangaNavy, modifier = Modifier.size(28.dp))
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        if (hasConfiguredPin) "Super Admin Security Vault" else "Initialize Super Admin Vault PIN",
                        style = MaterialTheme.typography.headlineMedium
                    )
                }
                Text(
                    if (hasConfiguredPin) "Enter your private Super Admin PIN (with optional 6-digit OTP verification) to unlock commission, payment, and payout controls."
                    else "Create your private 4-8 digit Super Admin Vault PIN. Stored as a SHA-256 hash on Firestore.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = pin,
                    onValueChange = { if (it.length <= 8) pin = it },
                    label = { Text(if (hasConfiguredPin) "Vault PIN" else "New 4-8 Digit Vault PIN") },
                    leadingIcon = { Icon(Icons.Default.Key, contentDescription = null) },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("admin_vault_pin_input")
                )

                if (hasConfiguredPin) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            if (otpChallenge != null) "Session OTP Code: $otpChallenge" else "Optional 2FA OTP Step",
                            style = MaterialTheme.typography.labelMedium,
                            color = GangaTurquoise
                        )
                        TextButton(onClick = onRequestOtp) {
                            Text(if (otpChallenge == null) "Generate OTP" else "Regenerate")
                        }
                    }
                    if (otpChallenge != null) {
                        OutlinedTextField(
                            value = otp,
                            onValueChange = { otp = it },
                            label = { Text("Enter 6-Digit OTP") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                if (errorMessage != null) {
                    Surface(color = MaterialTheme.colorScheme.errorContainer, shape = MaterialTheme.shapes.small) {
                        Text(errorMessage, color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(10.dp))
                    }
                }

                Button(
                    onClick = { onUnlock(pin, otp) },
                    enabled = pin.length >= 4,
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("unlock_admin_vault_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = GangaNavy, contentColor = Color.White)
                ) {
                    Icon(Icons.Default.LockOpen, contentDescription = null, tint = KashiGold)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (hasConfiguredPin) "Unlock Command Center" else "Set PIN & Unlock")
                }
            }
        }
    }
}

@Composable
private fun AdminOverviewSection(
    users: List<com.example.domain.UserProfile>,
    bookings: List<Booking>,
    payments: List<com.example.domain.OfflinePayment>,
    refunds: List<com.example.domain.RefundRecord>
) {
    val todayStr = remember { SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH).format(Date()) }
    val monthPrefix = todayStr.take(7)

    val ownersCount = users.count { it.roleEnum() == UserRole.BOAT_OWNER }
    val agentsCount = users.count { it.roleEnum() == UserRole.AGENT }
    val customersCount = users.count { it.roleEnum() == UserRole.CUSTOMER }
    val todayCount = bookings.count { it.bookingDate == todayStr }
    val monthCount = bookings.count { it.bookingDate.startsWith(monthPrefix) }
    val completedCount = bookings.count { it.statusEnum() == BookingStatus.COMPLETED }
    val cancelledCount = bookings.count { it.statusEnum() == BookingStatus.CANCELLED || it.statusEnum() == BookingStatus.REFUNDED }
    val pendingPaymentsTotal = bookings
        .filter { it.statusEnum() !in listOf(BookingStatus.CANCELLED, BookingStatus.REFUNDED) }
        .sumOf { it.outstandingBalance }
    val verifiedCash = payments.filter { it.statusEnum() == PaymentStatus.VERIFIED }.sumOf { it.amount }
    val platformComm = bookings.filter { it.statusEnum() == BookingStatus.COMPLETED }.sumOf { it.platformCommissionAmount }
    val agentPayable = bookings
        .filter { CommissionEngine.isEligibleForAgentCommissionCredit(it) && it.agentPayoutStatus != PayoutStatus.PAID.name }
        .sumOf { it.agentCommissionAmount }
    val ownerObligation = bookings
        .filter { it.statusEnum() == BookingStatus.COMPLETED && it.ownerPayoutStatus != PayoutStatus.PAID.name }
        .sumOf { it.basePrice }
    val pendingRefunds = refunds.count { it.statusEnum() == RefundStatus.REFUND_PENDING }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item { Text("Business Command Overview", style = MaterialTheme.typography.headlineMedium) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricStatCard("Total Bookings", "${bookings.size}", "Today: $todayCount • Month: $monthCount", GangaTurquoise, Modifier.weight(1f))
                MetricStatCard("Offline Cash Recorded", "₹%.0f".format(verifiedCash), "Pending: ₹%.0f".format(pendingPaymentsTotal), EmeraldVerified, Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricStatCard("Platform Commission", "₹%.2f".format(platformComm), "Completed trips", KashiGold, Modifier.weight(1f))
                MetricStatCard("Owner Obligations", "₹%.2f".format(ownerObligation), "100% base price due", GangaNavy, Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricStatCard("Agent Payable", "₹%.2f".format(agentPayable), "Verified completed", SaffronAmber, Modifier.weight(1f))
                MetricStatCard("Refund Requests", "$pendingRefunds", "Pending approval", CrimsonAlert, Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricStatCard("Boat Owners", "$ownersCount", "Agents: $agentsCount", GangaTurquoise, Modifier.weight(1f))
                MetricStatCard("Customers", "$customersCount", "Done: $completedCount • Canc: $cancelledCount", GangaNavy, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun AdminUsersSection(title: String, users: List<com.example.domain.UserProfile>, viewModel: MainViewModel) {
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Text("$title (${users.size})", style = MaterialTheme.typography.headlineMedium) }
        items(users, key = { it.uid }) { user ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(user.displayName, style = MaterialTheme.typography.titleMedium)
                        ApprovalStatusPill(user.approvalEnum())
                    }
                    Text("${user.email} • ${user.phone}", style = MaterialTheme.typography.bodySmall)
                    if (!user.permitNumber.isNullOrBlank()) Text("Permit: ${user.permitNumber}", style = MaterialTheme.typography.labelSmall)
                    if (!user.referralCode.isNullOrBlank()) Text("Referral Code: ${user.referralCode}", style = MaterialTheme.typography.labelSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { viewModel.adminUpdateUserApproval(user, ApprovalStatus.APPROVED, true) }) {
                            Text("Approve")
                        }
                        OutlinedButton(onClick = { viewModel.adminUpdateUserApproval(user, ApprovalStatus.SUSPENDED, false) }) {
                            Text("Suspend")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminBoatsSection(boats: List<com.example.domain.Boat>, viewModel: MainViewModel) {
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Text("Varanasi Boat Management (${boats.size})", style = MaterialTheme.typography.headlineMedium) }
        items(boats, key = { it.id }) { boat ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(boat.name, style = MaterialTheme.typography.titleMedium)
                        ApprovalStatusPill(boat.approvalEnum())
                    }
                    Text("Owner: ${boat.ownerName} • ${boat.ghatName}, ${boat.city}", style = MaterialTheme.typography.bodySmall)
                    Text("Base Price: ₹%.2f • Cap: ${boat.capacity} • Permit: ${boat.permitNumber}".format(boat.basePrice), style = MaterialTheme.typography.bodySmall)
                    Text("Safety: ${boat.safetyEquipment.joinToString()}", style = MaterialTheme.typography.labelSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { viewModel.adminUpdateBoatApproval(boat, ApprovalStatus.APPROVED) }) { Text("Approve") }
                        OutlinedButton(onClick = { viewModel.adminUpdateBoatApproval(boat, ApprovalStatus.REJECTED) }) { Text("Reject") }
                        OutlinedButton(onClick = { viewModel.adminUpdateBoatApproval(boat, ApprovalStatus.SUSPENDED) }) { Text("Suspend") }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminCustomersSection(customers: List<com.example.domain.UserProfile>, bookings: List<Booking>) {
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Text("Registered Customers (${customers.size})", style = MaterialTheme.typography.headlineMedium) }
        items(customers, key = { it.uid }) { cust ->
            val count = bookings.count { it.customerId == cust.uid }
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Row(modifier = Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text(cust.displayName, style = MaterialTheme.typography.titleMedium)
                        Text("${cust.email} • ${cust.phone}", style = MaterialTheme.typography.bodySmall)
                    }
                    StatusBadge("$count trips", GangaTurquoiseContainer, GangaNavy)
                }
            }
        }
    }
}

@Composable
private fun AdminBookingsSection(bookings: List<Booking>, viewModel: MainViewModel) {
    var qrTarget by remember { mutableStateOf<Booking?>(null) }
    var codeInput by remember { mutableStateOf("") }

    if (qrTarget != null) {
        val bk = qrTarget!!
        AlertDialog(
            onDismissRequest = { qrTarget = null },
            title = { Text("Admin QR Verification: ${bk.bookingNumber}") },
            text = {
                OutlinedTextField(value = codeInput, onValueChange = { codeInput = it }, label = { Text("Code (e.g. ${bk.verificationCode})") })
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.verifyBookingQr(bk, codeInput)
                    qrTarget = null
                    codeInput = ""
                }) { Text("Verify") }
            },
            dismissButton = { TextButton(onClick = { qrTarget = null }) { Text("Cancel") } }
        )
    }

    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Text("All Bookings (${bookings.size})", style = MaterialTheme.typography.headlineMedium) }
        items(bookings, key = { it.id }) { bk ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${bk.bookingNumber} • ${bk.boatName}", style = MaterialTheme.typography.titleMedium)
                        BookingStatusPill(bk.statusEnum())
                    }
                    Text("${bk.customerName} -> ${bk.ghatName} (${bk.bookingDate}, ${bk.timeSlot})", style = MaterialTheme.typography.bodySmall)
                    Text(
                        "Final: ₹%.2f | Base: ₹%.2f | Agent: ₹%.2f | Plat: ₹%.2f".format(
                            bk.finalPrice, bk.basePrice, bk.agentCommissionAmount, bk.platformCommissionAmount
                        ),
                        style = MaterialTheme.typography.labelSmall
                    )
                    Text(
                        "Paid: ₹%.2f | Due: ₹%.2f | Code: ${bk.verificationCode}".format(bk.amountPaid, bk.outstandingBalance),
                        style = MaterialTheme.typography.bodySmall
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!bk.qrVerified) {
                            OutlinedButton(onClick = { qrTarget = bk; codeInput = "" }) {
                                Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Verify QR")
                            }
                        }
                        if (bk.statusEnum() != BookingStatus.COMPLETED && CommissionEngine.roundMoney(bk.outstandingBalance) == 0.0) {
                            Button(onClick = { viewModel.adminCompleteBooking(bk) }) {
                                Text("Mark Completed")
                            }
                        }
                    }
                }
            }
        }
    }
}
