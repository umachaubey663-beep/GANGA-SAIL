package com.example.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.ApprovalStatus
import com.example.domain.Boat
import com.example.domain.BookingStatus
import com.example.domain.CommissionEngine
import com.example.domain.PayoutStatus
import com.example.domain.PayoutType
import com.example.domain.UserProfile
import com.example.ui.theme.EmeraldVerified
import com.example.ui.theme.GangaNavy
import com.example.ui.theme.GangaTurquoise
import com.example.ui.theme.GangaTurquoiseContainer
import com.example.ui.theme.KashiGold
import com.example.ui.theme.SaffronAmber
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AgentDashboard(
    viewModel: MainViewModel,
    userProfile: UserProfile
) {
    val context = LocalContext.current
    val bookings by viewModel.agentBookings.collectAsStateWithLifecycle()
    val boatsState by viewModel.approvedBoatsState.collectAsStateWithLifecycle()
    val payouts by viewModel.recipientPayouts.collectAsStateWithLifecycle()
    val settings by viewModel.platformSettings.collectAsStateWithLifecycle()
    val referralCodes by viewModel.activeReferralCodes.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) } // 0: Overview & Referrals, 1: Create Customer Booking, 2: Performance
    var showReferralQr by remember { mutableStateOf(false) }
    var showBookDialog by remember { mutableStateOf(false) }
    var copiedBanner by remember { mutableStateOf(false) }

    val refCode = userProfile.referralCode ?: "PENDING"
    val refUrl = "https://gangasail.in/book?ref=$refCode"

    // Commission earned ONLY on Completed + Fully Paid + Admin Verified bookings
    val creditedCommission = bookings
        .filter { CommissionEngine.isEligibleForAgentCommissionCredit(it) }
        .sumOf { it.agentCommissionAmount }
    val paidCommission = payouts
        .filter { it.typeEnum() == PayoutType.AGENT_PAYOUT && it.statusEnum() == PayoutStatus.PAID }
        .sumOf { it.amount }
    val pendingCommission = bookings
        .filter {
            it.statusEnum() !in listOf(BookingStatus.CANCELLED, BookingStatus.REFUND_PENDING, BookingStatus.REFUNDED) &&
                !CommissionEngine.isEligibleForAgentCommissionCredit(it)
        }
        .sumOf { it.agentCommissionAmount }

    if (showReferralQr) {
        QrDisplayDialog(
            title = "Agent Referral QR",
            subtitle = "Tourists can mention or scan this referral code at booking to attribute commissions to ${userProfile.displayName}.",
            codeLabel = refCode,
            qrPayload = refUrl,
            onDismiss = { showReferralQr = false }
        )
    }

    val approvedBoats = (boatsState as? UiState.Success)?.data ?: emptyList()
    if (showBookDialog && approvedBoats.isNotEmpty()) {
        AgentAssistedBookingDialog(
            boats = approvedBoats,
            agentProfile = userProfile,
            settings = settings,
            onDismiss = { showBookDialog = false },
            onSubmit = { boat, date, slot, count, custName, custPhone ->
                viewModel.createBooking(
                    boat = boat,
                    bookingDate = date,
                    timeSlot = slot,
                    passengerCount = count,
                    customerName = custName,
                    customerPhone = custPhone,
                    notes = "Referred by Agent $refCode",
                    referralCode = null,
                    agentProfile = userProfile,
                    onBooked = { showBookDialog = false }
                )
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = GangaNavy),
                shape = MaterialTheme.shapes.large
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Agent Partner Portal", style = MaterialTheme.typography.headlineMedium, color = Color.White)
                        ApprovalStatusPill(userProfile.approvalEnum())
                    }
                    Text(
                        "Default Commission: ${(settings.agentCommissionRate * 100).toInt()}% of Boat Owner Base Price (credited after trip completion & Admin cash verification).",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                    Surface(color = Color.White.copy(alpha = 0.12f), shape = MaterialTheme.shapes.medium) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Your Referral Code", style = MaterialTheme.typography.labelSmall, color = KashiGold)
                                Text(refCode, style = MaterialTheme.typography.titleLarge, color = Color.White)
                                Text(refUrl, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.75f))
                            }
                            Row {
                                IconButton(onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("GangaSail Referral", refUrl))
                                    copiedBanner = true
                                }) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy referral URL", tint = Color.White)
                                }
                                IconButton(onClick = { showReferralQr = true }) {
                                    Icon(Icons.Default.QrCode2, contentDescription = "Show referral QR", tint = KashiGold)
                                }
                            }
                        }
                    }
                    if (copiedBanner) {
                        Text("Referral URL copied to clipboard.", style = MaterialTheme.typography.labelSmall, color = KashiGold)
                    }
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricStatCard(
                    title = "Credited Commission",
                    value = "₹%.2f".format(creditedCommission),
                    subtitle = "Paid: ₹%.2f".format(paidCommission),
                    accent = EmeraldVerified,
                    modifier = Modifier.weight(1f)
                )
                MetricStatCard(
                    title = "Pending Pipeline",
                    value = "₹%.2f".format(pendingCommission),
                    subtitle = "${bookings.size} referrals",
                    accent = SaffronAmber,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("Referrals & Bookings", "Book for Customer", "Performance & Leaderboard").forEachIndexed { idx, label ->
                    FilterChip(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        label = { Text(label) }
                    )
                }
            }
        }

        when (selectedTab) {
            0 -> {
                if (bookings.isEmpty()) {
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                            Text(
                                "Share your referral code $refCode or create a customer booking to start earning ${(settings.agentCommissionRate * 100).toInt()}% commission.",
                                modifier = Modifier.padding(18.dp),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                } else {
                    items(bookings, key = { it.id }) { booking ->
                        val eligible = CommissionEngine.isEligibleForAgentCommissionCredit(booking)
                        val alreadyRequestedOrPaid = payouts.any { it.bookingId == booking.id } || booking.agentPayoutStatus == PayoutStatus.PAID.name
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${booking.bookingNumber} • ${booking.customerName}", style = MaterialTheme.typography.titleMedium)
                                    BookingStatusPill(booking.statusEnum())
                                }
                                Text("${booking.boatName} (${booking.ghatName}) • ${booking.bookingDate}", style = MaterialTheme.typography.bodySmall)
                                Text(
                                    "Commission: ₹%.2f (${(booking.agentCommissionRate * 100).toInt()}%) • Payout: ${booking.agentPayoutStatus}".format(booking.agentCommissionAmount),
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (eligible) EmeraldVerified else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (eligible && !alreadyRequestedOrPaid) {
                                    OutlinedButton(onClick = { viewModel.requestAgentWithdrawal(userProfile, booking) }) {
                                        Text("Request Withdrawal (₹%.2f)".format(booking.agentCommissionAmount))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                item {
                    if (userProfile.approvalEnum() != ApprovalStatus.APPROVED) {
                        Surface(color = MaterialTheme.colorScheme.errorContainer, shape = MaterialTheme.shapes.medium) {
                            Text(
                                "Your Agent account is ${userProfile.approvalEnum().label}. Once Super Admin approves you, you can create customer bookings directly.",
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    } else {
                        Button(
                            onClick = { showBookDialog = true },
                            enabled = approvedBoats.isNotEmpty(),
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = GangaTurquoise)
                        ) {
                            Icon(Icons.Default.AddCircleOutline, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Create Tourist Booking Request")
                        }
                    }
                }
            }

            2 -> {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Leaderboard, contentDescription = null, tint = KashiGold)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Active Varanasi Agents (${referralCodes.size})", style = MaterialTheme.typography.titleMedium)
                            }
                            Text(
                                "Your completed verified trips: ${bookings.count { CommissionEngine.isEligibleForAgentCommissionCredit(it) }} / ${bookings.size}",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            referralCodes.forEachIndexed { idx, rc ->
                                Surface(color = GangaTurquoiseContainer.copy(alpha = 0.4f), shape = MaterialTheme.shapes.small) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("#${idx + 1} ${rc.agentName}", style = MaterialTheme.typography.bodyMedium)
                                        Text(rc.code, style = MaterialTheme.typography.labelSmall, color = GangaNavy)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AgentAssistedBookingDialog(
    boats: List<Boat>,
    agentProfile: UserProfile,
    settings: com.example.domain.PlatformSettings,
    onDismiss: () -> Unit,
    onSubmit: (Boat, String, String, Long, String, String) -> Unit
) {
    var selectedBoat by remember { mutableStateOf(boats.first()) }
    var selectedSlot by remember { mutableStateOf(boats.first().availableSlots.firstOrNull() ?: "05:30 AM Sunrise") }
    val today = remember { SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH).format(Date()) }
    var bookingDate by remember { mutableStateOf(today) }
    var passengerCount by remember { mutableLongStateOf(2L) }
    var custName by remember { mutableStateOf("") }
    var custPhone by remember { mutableStateOf("") }

    val breakdown = CommissionEngine.calculateBreakdown(
        basePrice = selectedBoat.basePrice,
        platformRate = settings.platformCommissionRate,
        agentRate = settings.agentCommissionRate,
        hasValidAgent = true
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Book for Tourist (${agentProfile.referralCode})") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Select Varanasi Boat", style = MaterialTheme.typography.labelLarge)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    boats.forEach { b ->
                        FilterChip(
                            selected = selectedBoat.id == b.id,
                            onClick = {
                                selectedBoat = b
                                selectedSlot = b.availableSlots.firstOrNull() ?: "05:30 AM Sunrise"
                            },
                            label = { Text("${b.name} (₹${b.basePrice.toInt()})") }
                        )
                    }
                }
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    selectedBoat.availableSlots.forEach { s ->
                        FilterChip(selected = selectedSlot == s, onClick = { selectedSlot = s }, label = { Text(s) })
                    }
                }
                OutlinedTextField(value = bookingDate, onValueChange = { bookingDate = it }, label = { Text("Date (YYYY-MM-DD)") }, singleLine = true)
                OutlinedTextField(value = custName, onValueChange = { custName = it }, label = { Text("Tourist Lead Name") }, singleLine = true)
                OutlinedTextField(value = custPhone, onValueChange = { custPhone = it }, label = { Text("Tourist Mobile") }, singleLine = true)
                Text(
                    "Final Tourist Price: ₹%.2f (Your ${(settings.agentCommissionRate * 100).toInt()}% commission: ₹%.2f)".format(
                        breakdown.finalCustomerPrice, breakdown.agentCommissionAmount
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = EmeraldVerified
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(selectedBoat, bookingDate, selectedSlot, passengerCount, custName, custPhone) },
                enabled = custName.isNotBlank() && custPhone.length >= 6
            ) { Text("Create Booking") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
