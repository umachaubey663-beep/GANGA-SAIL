package com.example.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.AppNotification
import com.example.domain.AuditLog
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
import com.example.domain.SupportTicket
import com.example.domain.TicketStatus
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldVerified
import com.example.ui.theme.GangaNavy
import com.example.ui.theme.GangaTurquoise
import com.example.ui.theme.GangaTurquoiseContainer
import com.example.ui.theme.SaffronAmber
import com.example.util.QrAndReceiptGenerator

@Composable
fun AdminOfflinePaymentsSection(
    bookings: List<Booking>,
    payments: List<OfflinePayment>,
    settings: PlatformSettings,
    viewModel: MainViewModel
) {
    val payableBookings = bookings.filter {
        it.outstandingBalance > 0.0 &&
            it.statusEnum() !in listOf(BookingStatus.CANCELLED, BookingStatus.REFUND_PENDING, BookingStatus.REFUNDED)
    }
    var selectedBooking by remember(payableBookings) { mutableStateOf(payableBookings.firstOrNull()) }
    var amountStr by remember { mutableStateOf("") }
    var selectedMethod by remember { mutableStateOf(OfflinePaymentMethod.CASH_AT_BOARDING) }
    var collectorName by remember { mutableStateOf("GangaSail Ghat Desk") }
    var refNumber by remember { mutableStateOf("") }
    var voidTarget by remember { mutableStateOf<OfflinePayment?>(null) }
    var voidReason by remember { mutableStateOf("") }

    if (voidTarget != null) {
        val p = voidTarget!!
        AlertDialog(
            onDismissRequest = { voidTarget = null },
            title = { Text("Void Payment ${p.referenceNumber}") },
            text = {
                OutlinedTextField(
                    value = voidReason,
                    onValueChange = { voidReason = it },
                    label = { Text("Mandatory Written Void Reason") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.adminVoidPayment(p, voidReason)
                        voidTarget = null
                        voidReason = ""
                    },
                    enabled = voidReason.trim().length >= 3
                ) { Text("Void Payment") }
            },
            dismissButton = { TextButton(onClick = { voidTarget = null }) { Text("Cancel") } }
        )
    }

    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Record Offline Cash Payment", style = MaterialTheme.typography.titleLarge)
                    Text("Exclusive Super Admin ledger. Supports partial or full cash settlement.", style = MaterialTheme.typography.bodySmall)
                    if (payableBookings.isEmpty()) {
                        Text("No bookings with outstanding balance.", style = MaterialTheme.typography.bodyMedium)
                    } else {
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            payableBookings.forEach { bk ->
                                FilterChip(
                                    selected = selectedBooking?.id == bk.id,
                                    onClick = {
                                        selectedBooking = bk
                                        amountStr = "%.2f".format(bk.outstandingBalance)
                                    },
                                    label = { Text("${bk.bookingNumber} (Due ₹${bk.outstandingBalance.toInt()})") }
                                )
                            }
                        }
                        OutlinedTextField(
                            value = amountStr,
                            onValueChange = { amountStr = it },
                            label = { Text("Cash Amount Collected (₹)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            settings.enabledPaymentMethods.map { OfflinePaymentMethod.fromRaw(it) }.forEach { m ->
                                FilterChip(selected = selectedMethod == m, onClick = { selectedMethod = m }, label = { Text(m.label) })
                            }
                        }
                        OutlinedTextField(value = collectorName, onValueChange = { collectorName = it }, label = { Text("Collector Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = refNumber, onValueChange = { refNumber = it }, label = { Text("Cash Receipt / Ref Number") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Button(
                            onClick = {
                                val target = selectedBooking ?: return@Button
                                val amt = amountStr.toDoubleOrNull() ?: 0.0
                                viewModel.adminRecordOfflinePayment(target, amt, selectedMethod, System.currentTimeMillis(), collectorName, refNumber)
                                refNumber = ""
                            },
                            enabled = selectedBooking != null && (amountStr.toDoubleOrNull() ?: 0.0) > 0.0 && refNumber.trim().length >= 2,
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Verify & Record Cash Payment") }
                    }
                }
            }
        }

        item { Text("Payment Audit History (${payments.size})", style = MaterialTheme.typography.titleLarge) }
        items(payments, key = { it.id }) { p ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${p.bookingNumber} • ₹%.2f".format(p.amount), style = MaterialTheme.typography.titleMedium)
                        StatusBadge(
                            p.statusEnum().label,
                            if (p.statusEnum() == PaymentStatus.VERIFIED) GangaTurquoiseContainer else Color(0xFFFEE2E2),
                            if (p.statusEnum() == PaymentStatus.VERIFIED) GangaNavy else CrimsonAlert
                        )
                    }
                    Text("${p.methodEnum().label} • Collector: ${p.collectorName} • Ref: ${p.referenceNumber}", style = MaterialTheme.typography.bodySmall)
                    if (!p.voidReason.isNullOrBlank()) Text("Void Reason: ${p.voidReason}", style = MaterialTheme.typography.labelSmall, color = CrimsonAlert)
                    if (p.statusEnum() == PaymentStatus.VERIFIED) {
                        OutlinedButton(onClick = { voidTarget = p; voidReason = "" }) { Text("Void Payment") }
                    }
                }
            }
        }
    }
}

@Composable
fun AdminCashManagementSection(
    bookings: List<Booking>,
    payments: List<OfflinePayment>,
    payouts: List<PayoutRecord>,
    refunds: List<RefundRecord>
) {
    val context = LocalContext.current
    var filterMethod by remember { mutableStateOf<OfflinePaymentMethod?>(null) }
    var search by remember { mutableStateOf("") }
    var exportStatus by remember { mutableStateOf<String?>(null) }

    val verifiedPayments = payments.filter { it.statusEnum() == PaymentStatus.VERIFIED }
    val totalCash = verifiedPayments.sumOf { it.amount }
    val totalPending = bookings.filter { it.statusEnum() !in listOf(BookingStatus.CANCELLED, BookingStatus.REFUNDED) }.sumOf { it.outstandingBalance }
    val totalRefunded = refunds.filter { it.statusEnum() == RefundStatus.REFUNDED }.sumOf { it.amount }

    val filtered = payments.filter { p ->
        val mOk = filterMethod == null || p.methodEnum() == filterMethod
        val sOk = search.isBlank() || p.bookingNumber.contains(search, true) || p.referenceNumber.contains(search, true) || p.collectorName.contains(search, true)
        mOk && sOk
    }

    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Text("Offline Cash Management", style = MaterialTheme.typography.headlineMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricStatCard("Total Cash Collected", "₹%.2f".format(totalCash), "${verifiedPayments.size} verified", EmeraldVerified, Modifier.weight(1f))
                MetricStatCard("Pending Balances", "₹%.2f".format(totalPending), "Refunded: ₹%.0f".format(totalRefunded), SaffronAmber, Modifier.weight(1f))
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(value = search, onValueChange = { search = it }, label = { Text("Filter by Booking #, Ref #, Collector") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(selected = filterMethod == null, onClick = { filterMethod = null }, label = { Text("All Methods") })
                OfflinePaymentMethod.entries.forEach { m ->
                    FilterChip(selected = filterMethod == m, onClick = { filterMethod = m }, label = { Text(m.label) })
                }
            }
            Button(
                onClick = {
                    QrAndReceiptGenerator.exportFinancialCsv(context, bookings, payments)
                        .onSuccess { uri ->
                            exportStatus = "CSV financial ledger exported."
                            QrAndReceiptGenerator.shareFileUri(context, uri, "text/csv", "Export GangaSail CSV Financial Report")
                        }
                        .onFailure { exportStatus = "Export failed: ${it.message}" }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Download, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Export Financial Ledger (CSV / Excel Compatible)")
            }
            if (exportStatus != null) Text(exportStatus!!, style = MaterialTheme.typography.bodySmall, color = GangaTurquoise)
        }
        items(filtered, key = { it.id }) { p ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text("${p.bookingNumber} • ${p.referenceNumber}", style = MaterialTheme.typography.titleMedium)
                        Text("${p.methodEnum().label} • ${p.collectorName}", style = MaterialTheme.typography.bodySmall)
                    }
                    Text("₹%.2f".format(p.amount), style = MaterialTheme.typography.titleMedium, color = if (p.statusEnum() == PaymentStatus.VERIFIED) EmeraldVerified else CrimsonAlert)
                }
            }
        }
    }
}

@Composable
fun AdminCommissionControlSection(
    settings: PlatformSettings,
    history: List<CommissionHistory>,
    viewModel: MainViewModel
) {
    var platformPct by remember(settings) { mutableStateOf("%.1f".format(settings.platformCommissionRate * 100)) }
    var agentPct by remember(settings) { mutableStateOf("%.1f".format(settings.agentCommissionRate * 100)) }
    var reason by remember { mutableStateOf("") }

    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Exclusive Commission Control", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Boat Owner Commission is locked at 0%. Rate updates apply strictly to future bookings and never alter existing confirmed bookings.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = platformPct,
                            onValueChange = { platformPct = it },
                            label = { Text("Platform %") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("admin_platform_rate_input")
                        )
                        OutlinedTextField(
                            value = agentPct,
                            onValueChange = { agentPct = it },
                            label = { Text("Agent %") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("admin_agent_rate_input")
                        )
                    }
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text("Mandatory Audit Reason") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("admin_commission_reason_input")
                    )
                    Button(
                        onClick = {
                            val pRate = (platformPct.toDoubleOrNull() ?: 15.0) / 100.0
                            val aRate = (agentPct.toDoubleOrNull() ?: 5.0) / 100.0
                            viewModel.adminUpdateCommissions(pRate, aRate, reason)
                            reason = ""
                        },
                        enabled = reason.trim().length >= 3,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Save Future Commission Rates") }
                }
            }
        }
        item { Text("Commission Change History (${history.size})", style = MaterialTheme.typography.titleLarge) }
        items(history, key = { it.id }) { h ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Platform: ${(h.previousPlatformRate * 100).toInt()}% -> ${(h.newPlatformRate * 100).toInt()}% | Agent: ${(h.previousAgentRate * 100).toInt()}% -> ${(h.newAgentRate * 100).toInt()}%", style = MaterialTheme.typography.titleMedium)
                    Text("Reason: ${h.reason} • By: ${h.adminEmail}", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
fun AdminOwnerPayoutsSection(bookings: List<Booking>, payouts: List<PayoutRecord>, viewModel: MainViewModel) {
    val due = bookings.filter { it.statusEnum() == BookingStatus.COMPLETED && it.ownerPayoutStatus != PayoutStatus.PAID.name }
    val settled = payouts.filter { it.typeEnum() == PayoutType.OWNER_PAYOUT }
    var refInput by remember { mutableStateOf("") }

    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Text("Owner Payout Obligations (${due.size})", style = MaterialTheme.typography.headlineMedium)
            OutlinedTextField(value = refInput, onValueChange = { refInput = it }, label = { Text("Settlement Reference # (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        }
        items(due, key = { it.id }) { bk ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Row(modifier = Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text("${bk.ownerName} • ${bk.bookingNumber}", style = MaterialTheme.typography.titleMedium)
                        Text("100% Base Payout: ₹%.2f".format(bk.basePrice), style = MaterialTheme.typography.bodySmall, color = EmeraldVerified)
                    }
                    Button(onClick = { viewModel.adminProcessOwnerPayout(bk, refInput) }) { Text("Mark Paid") }
                }
            }
        }
        item { Text("Settled Owner Payouts (${settled.size})", style = MaterialTheme.typography.titleLarge) }
        items(settled, key = { it.id }) { p ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("${p.recipientName} (${p.bookingNumber})")
                    Text("₹%.2f • ${p.referenceNumber ?: ""}".format(p.amount), color = EmeraldVerified)
                }
            }
        }
    }
}

@Composable
fun AdminAgentPayoutsSection(bookings: List<Booking>, payouts: List<PayoutRecord>, viewModel: MainViewModel) {
    val due = bookings.filter { CommissionEngine.isEligibleForAgentCommissionCredit(it) && it.agentPayoutStatus != PayoutStatus.PAID.name }
    var refInput by remember { mutableStateOf("") }

    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Text("Agent Commission Payouts (${due.size})", style = MaterialTheme.typography.headlineMedium)
            OutlinedTextField(value = refInput, onValueChange = { refInput = it }, label = { Text("Agent Payout Reference #") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        }
        items(due, key = { it.id }) { bk ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Row(modifier = Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text("${bk.agentName ?: "Agent"} • ${bk.bookingNumber}", style = MaterialTheme.typography.titleMedium)
                        Text("Commission: ₹%.2f".format(bk.agentCommissionAmount), style = MaterialTheme.typography.bodySmall)
                    }
                    Button(onClick = { viewModel.adminProcessAgentPayout(bk, refInput) }) { Text("Pay Agent") }
                }
            }
        }
        items(payouts.filter { it.typeEnum() == PayoutType.AGENT_PAYOUT }, key = { it.id }) { p ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("${p.recipientName} • ${p.bookingNumber} (${p.statusEnum().label})")
                    Text("₹%.2f".format(p.amount))
                }
            }
        }
    }
}

@Composable
fun AdminRefundsSection(refunds: List<RefundRecord>, viewModel: MainViewModel) {
    var refNum by remember { mutableStateOf("") }
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Text("Refund Requests (${refunds.size})", style = MaterialTheme.typography.headlineMedium)
            OutlinedTextField(value = refNum, onValueChange = { refNum = it }, label = { Text("Refund Receipt Ref #") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        }
        items(refunds, key = { it.id }) { r ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${r.bookingNumber} • ₹%.2f".format(r.amount), style = MaterialTheme.typography.titleMedium)
                        StatusBadge(r.statusEnum().label, GangaTurquoiseContainer, GangaNavy)
                    }
                    Text("${r.customerName} • Reason: ${r.reason}", style = MaterialTheme.typography.bodySmall)
                    if (r.statusEnum() == RefundStatus.REFUND_PENDING) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { viewModel.adminProcessRefund(r, true, refNum) }) { Text("Approve & Mark Refunded") }
                            OutlinedButton(onClick = { viewModel.adminProcessRefund(r, false, refNum) }) { Text("Reject") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdminReportsSection(bookings: List<Booking>, payments: List<OfflinePayment>, payouts: List<PayoutRecord>, refunds: List<RefundRecord>) {
    val context = LocalContext.current
    val grossVolume = bookings.filter { it.statusEnum() == BookingStatus.COMPLETED }.sumOf { it.finalPrice }
    val platformRev = bookings.filter { it.statusEnum() == BookingStatus.COMPLETED }.sumOf { it.platformCommissionAmount }
    val ownerPaid = payouts.filter { it.typeEnum() == PayoutType.OWNER_PAYOUT && it.statusEnum() == PayoutStatus.PAID }.sumOf { it.amount }
    val agentPaid = payouts.filter { it.typeEnum() == PayoutType.AGENT_PAYOUT && it.statusEnum() == PayoutStatus.PAID }.sumOf { it.amount }

    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Text("Complete Financial Reports", style = MaterialTheme.typography.headlineMedium) }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Completed Gross Booking Volume: ₹%.2f".format(grossVolume), style = MaterialTheme.typography.titleMedium)
                    Text("GangaSail Platform Commission Earned: ₹%.2f".format(platformRev), color = EmeraldVerified)
                    Text("Owner Payouts Settled (100% Base): ₹%.2f".format(ownerPaid))
                    Text("Agent Commissions Settled: ₹%.2f".format(agentPaid))
                    Text("Verified Offline Receipts: ${payments.count { it.statusEnum() == PaymentStatus.VERIFIED }}")
                    Text("Refunds Settled: ${refunds.count { it.statusEnum() == RefundStatus.REFUNDED }}")
                    Button(
                        onClick = {
                            QrAndReceiptGenerator.exportFinancialCsv(context, bookings, payments)
                                .onSuccess { uri -> QrAndReceiptGenerator.shareFileUri(context, uri, "text/csv", "Share GangaSail Report") }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Download Full Financial Report (CSV)") }
                }
            }
        }
    }
}

@Composable
fun AdminNotificationsSection(notifications: List<AppNotification>, tickets: List<SupportTicket>, viewModel: MainViewModel) {
    var replyMap by remember { mutableStateOf(mapOf<String, String>()) }
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Text("Admin Notifications (${notifications.size})", style = MaterialTheme.typography.headlineMedium) }
        items(notifications, key = { it.id }) { n ->
            Card(onClick = { viewModel.markNotificationRead(n.id) }) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(n.title, style = MaterialTheme.typography.titleMedium)
                    Text(n.message, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        item { Text("Support Desk Tickets (${tickets.size})", style = MaterialTheme.typography.titleLarge) }
        items(tickets, key = { it.id }) { t ->
            val replyText = replyMap[t.id] ?: ""
            Card {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("${t.subject} (${t.userName} • ${t.statusEnum().label})", style = MaterialTheme.typography.titleMedium)
                    Text(t.message, style = MaterialTheme.typography.bodySmall)
                    if (t.statusEnum() != TicketStatus.RESOLVED) {
                        OutlinedTextField(
                            value = replyText,
                            onValueChange = { replyMap = replyMap + (t.id to it) },
                            label = { Text("Admin Reply") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(onClick = { viewModel.adminResolveTicket(t, replyText) }) { Text("Resolve Ticket") }
                    }
                }
            }
        }
    }
}

@Composable
fun AdminSettingsSection(settings: PlatformSettings, ghats: List<Ghat>, viewModel: MainViewModel) {
    val enabledMethods = remember(settings) { mutableStateListOf(*settings.enabledPaymentMethods.toTypedArray()) }
    var cancelHours by remember(settings) { mutableStateOf(settings.cancellationHoursFree.toString()) }
    var newGhatName by remember { mutableStateOf("") }
    var newGhatZone by remember { mutableStateOf("Central Varanasi") }
    var newGhatDesc by remember { mutableStateOf("") }

    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Offline Payment & Business Rules", style = MaterialTheme.typography.titleLarge)
                    OfflinePaymentMethod.entries.forEach { method ->
                        val active = method.name in enabledMethods
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(method.label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            Switch(
                                checked = active,
                                onCheckedChange = { checked ->
                                    if (checked && !active) enabledMethods.add(method.name)
                                    else if (!checked && enabledMethods.size > 1) enabledMethods.remove(method.name)
                                }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = cancelHours,
                        onValueChange = { cancelHours = it },
                        label = { Text("Free Cancellation Window (Hours)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = { viewModel.adminUpdatePaymentMethods(enabledMethods.toList(), cancelHours.toLongOrNull() ?: 24L) },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Save Payment & Policy Settings") }
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Add Approved Varanasi Ghat", style = MaterialTheme.typography.titleLarge)
                    OutlinedTextField(value = newGhatName, onValueChange = { newGhatName = it }, label = { Text("Varanasi Ghat Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = newGhatZone, onValueChange = { newGhatZone = it }, label = { Text("Varanasi Zone") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = newGhatDesc, onValueChange = { newGhatDesc = it }, label = { Text("Boarding Landmark & Notes") }, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = {
                            viewModel.adminSaveGhat(newGhatName, newGhatZone, newGhatDesc, "${newGhatName}, Varanasi")
                            newGhatName = ""
                            newGhatDesc = ""
                        },
                        enabled = newGhatName.trim().length >= 2,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Add Varanasi Ghat") }
                }
            }
        }
        items(ghats, key = { it.id }) { ghat ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Row(modifier = Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(ghat.name, style = MaterialTheme.typography.titleMedium)
                        Text("${ghat.zone} • ${ghat.landmark}", style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(checked = ghat.active, onCheckedChange = { viewModel.adminToggleGhat(ghat, it) })
                }
            }
        }
    }
}

@Composable
fun AdminSecurityAuditSection(auditLogs: List<AuditLog>, viewModel: MainViewModel) {
    var newPin by remember { mutableStateOf("") }
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Super Admin Vault PIN Reset", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = newPin,
                        onValueChange = { if (it.length <= 8) newPin = it },
                        label = { Text("New 4-8 Digit PIN") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = { viewModel.adminUpdateVaultPin(newPin); newPin = "" },
                        enabled = newPin.length in 4..8 && newPin.all { it.isDigit() }
                    ) { Text("Update Vault PIN") }
                }
            }
        }
        item { Text("Immutable Security & Financial Audit Logs (${auditLogs.size})", style = MaterialTheme.typography.titleLarge) }
        items(auditLogs, key = { it.id }) { log ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("${log.action} (${log.targetType})", style = MaterialTheme.typography.titleMedium)
                    Text(log.details, style = MaterialTheme.typography.bodySmall)
                    Text("Actor: ${log.actorEmail} [${log.actorRole}]", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
