package com.example.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsBoat
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.VerifiedUser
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.ApprovalStatus
import com.example.domain.BoatCategory
import com.example.domain.Booking
import com.example.domain.BookingStatus
import com.example.domain.PayoutStatus
import com.example.domain.PayoutType
import com.example.domain.UserProfile
import com.example.ui.theme.EmeraldVerified
import com.example.ui.theme.GangaNavy
import com.example.ui.theme.GangaTurquoise
import com.example.ui.theme.GangaTurquoiseContainer
import com.example.ui.theme.KashiGold
import com.example.ui.theme.SaffronAmber

@Composable
fun BoatOwnerDashboard(
    viewModel: MainViewModel,
    userProfile: UserProfile
) {
    val boats by viewModel.ownerBoats.collectAsStateWithLifecycle()
    val bookings by viewModel.ownerBookings.collectAsStateWithLifecycle()
    val payouts by viewModel.recipientPayouts.collectAsStateWithLifecycle()
    val ghats by viewModel.approvedGhats.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) } // 0: Bookings, 1: Fleet & Add Boat, 2: Earnings & Payouts
    var qrVerifyTarget by remember { mutableStateOf<Booking?>(null) }
    var qrCodeInput by remember { mutableStateOf("") }
    var showAddBoatDialog by remember { mutableStateOf(false) }

    // Earnings strictly reflect 100% of owner's basePrice (zero commission deduction shown)
    val completedBaseEarnings = bookings
        .filter { it.statusEnum() == BookingStatus.COMPLETED }
        .sumOf { it.basePrice }
    val upcomingBasePipeline = bookings
        .filter {
            it.statusEnum() in listOf(
                BookingStatus.BOOKING_CONFIRMED,
                BookingStatus.PAYMENT_PENDING,
                BookingStatus.PARTIALLY_PAID,
                BookingStatus.FULLY_PAID,
                BookingStatus.BOARDED
            )
        }
        .sumOf { it.basePrice }
    val settledPayoutsTotal = payouts
        .filter { it.typeEnum() == PayoutType.OWNER_PAYOUT && it.statusEnum() == PayoutStatus.PAID }
        .sumOf { it.amount }

    if (qrVerifyTarget != null) {
        val bk = qrVerifyTarget!!
        AlertDialog(
            onDismissRequest = { qrVerifyTarget = null },
            title = { Text("Verify Boarding QR") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Booking: ${bk.bookingNumber} • ${bk.customerName} (${bk.passengerCount} guests)")
                    Text(
                        "Enter the customer's 6-digit verification code (e.g. ${bk.verificationCode}). Note: QR verification confirms boarding only and never marks offline payment received.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = qrCodeInput,
                        onValueChange = { qrCodeInput = it },
                        label = { Text("Verification Code") },
                        placeholder = { Text("GSV-XXXXXX") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("owner_qr_code_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.verifyBookingQr(bk, qrCodeInput)
                        qrVerifyTarget = null
                        qrCodeInput = ""
                    },
                    enabled = qrCodeInput.isNotBlank()
                ) { Text("Verify Boarding") }
            },
            dismissButton = {
                TextButton(onClick = { qrVerifyTarget = null }) { Text("Cancel") }
            }
        )
    }

    if (showAddBoatDialog) {
        AddBoatDialog(
            ghats = ghats,
            isBusy = isBusy,
            onDismiss = { showAddBoatDialog = false },
            onSubmit = { name, cat, desc, cap, price, ghat, permit, safety, slots, imgKey, uris ->
                viewModel.registerBoat(userProfile, name, cat, desc, cap, price, ghat, permit, safety, slots, imgKey, uris)
                showAddBoatDialog = false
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
                        Text("Boat Owner Command", style = MaterialTheme.typography.headlineMedium, color = Color.White)
                        ApprovalStatusPill(userProfile.approvalEnum())
                    }
                    Text(
                        "${userProfile.displayName} • Permit: ${userProfile.permitNumber ?: "Pending"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                    Surface(color = KashiGold.copy(alpha = 0.18f), shape = MaterialTheme.shapes.small) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = KashiGold, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                "0% Owner Commission • You receive 100% of your listed base price",
                                style = MaterialTheme.typography.labelSmall,
                                color = KashiGold
                            )
                        }
                    }
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricStatCard(
                    title = "100% Base Earnings",
                    value = "₹%.0f".format(completedBaseEarnings),
                    subtitle = "Completed trips",
                    accent = EmeraldVerified,
                    modifier = Modifier.weight(1f)
                )
                MetricStatCard(
                    title = "Upcoming Pipeline",
                    value = "₹%.0f".format(upcomingBasePipeline),
                    subtitle = "${bookings.count { it.statusEnum() == BookingStatus.BOOKING_REQUESTED }} pending req",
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
                listOf("Bookings & QR", "My Varanasi Fleet (${boats.size})", "Earnings & Payouts").forEachIndexed { idx, label ->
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
                                "No booking requests yet. List and approve your Varanasi boat to receive tourist bookings.",
                                modifier = Modifier.padding(18.dp),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                } else {
                    items(bookings, key = { it.id }) { booking ->
                        val st = booking.statusEnum()
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${booking.bookingNumber} • ${booking.boatName}", style = MaterialTheme.typography.titleMedium)
                                    BookingStatusPill(st)
                                }
                                Text(
                                    "Guest: ${booking.customerName} (${booking.customerPhone}) • ${booking.passengerCount} guest(s)",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(
                                    "${booking.ghatName} • ${booking.bookingDate} • ${booking.timeSlot}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    "Your Listed Fare (100%): ₹%.2f".format(booking.basePrice),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = EmeraldVerified
                                )

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (st == BookingStatus.BOOKING_REQUESTED) {
                                        Button(
                                            onClick = { viewModel.ownerDecideBooking(booking, true) },
                                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldVerified)
                                        ) {
                                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Accept")
                                        }
                                        OutlinedButton(onClick = { viewModel.ownerDecideBooking(booking, false, "Slot unavailable") }) {
                                            Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Decline")
                                        }
                                    }
                                    if (!booking.qrVerified && st in listOf(
                                            BookingStatus.BOOKING_CONFIRMED,
                                            BookingStatus.PAYMENT_PENDING,
                                            BookingStatus.PARTIALLY_PAID,
                                            BookingStatus.FULLY_PAID
                                        )
                                    ) {
                                        Button(
                                            onClick = {
                                                qrCodeInput = ""
                                                qrVerifyTarget = booking
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = GangaNavy)
                                        ) {
                                            Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Verify Boarding QR")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                item {
                    Button(
                        onClick = { showAddBoatDialog = true },
                        enabled = ghats.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("add_boat_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = GangaTurquoise)
                    ) {
                        Icon(Icons.Default.DirectionsBoat, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (ghats.isNotEmpty()) "Register New Varanasi Boat" else "Waiting for Admin Varanasi Ghats")
                    }
                }
                items(boats, key = { it.id }) { boat ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(boat.name, style = MaterialTheme.typography.titleLarge)
                                ApprovalStatusPill(boat.approvalEnum())
                            }
                            Text("${boat.ghatName}, ${boat.city} • ${boat.categoryEnum().label} • Cap: ${boat.capacity}")
                            Text("Base Price (100% yours): ₹%.2f • Permit: ${boat.permitNumber}".format(boat.basePrice), style = MaterialTheme.typography.bodyMedium)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Listing Active", style = MaterialTheme.typography.bodySmall)
                                Switch(
                                    checked = boat.active,
                                    onCheckedChange = { viewModel.toggleBoatActive(boat.id, it) }
                                )
                            }
                        }
                    }
                }
            }

            2 -> {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Owner Earnings Summary (Zero Commission)", style = MaterialTheme.typography.titleMedium)
                            Text("Total Completed Base Earnings: ₹%.2f".format(completedBaseEarnings), style = MaterialTheme.typography.bodyLarge)
                            Text("Settled Payouts Received: ₹%.2f".format(settledPayoutsTotal), style = MaterialTheme.typography.bodyMedium, color = EmeraldVerified)
                            Text(
                                "Pending Settlement: ₹%.2f".format((completedBaseEarnings - settledPayoutsTotal).coerceAtLeast(0.0)),
                                style = MaterialTheme.typography.bodyMedium,
                                color = SaffronAmber
                            )
                        }
                    }
                }
                items(payouts, key = { it.id }) { payout ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Booking ${payout.bookingNumber}", style = MaterialTheme.typography.titleMedium)
                                Text("Ref: ${payout.referenceNumber ?: "Pending"} • ${payout.paymentMethod}", style = MaterialTheme.typography.bodySmall)
                            }
                            Text("₹%.2f".format(payout.amount), style = MaterialTheme.typography.titleMedium, color = EmeraldVerified)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AddBoatDialog(
    ghats: List<com.example.domain.Ghat>,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (
        String, BoatCategory, String, Long, Double,
        com.example.domain.Ghat, String, List<String>, List<String>, String, List<String>
    ) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(BoatCategory.BAJRA) }
    var description by remember { mutableStateOf("") }
    var capacityStr by remember { mutableStateOf("8") }
    var basePriceStr by remember { mutableStateOf("400") }
    var selectedGhat by remember { mutableStateOf(ghats.first()) }
    var permitNumber by remember { mutableStateOf("") }
    var imageResKey by remember { mutableStateOf("img_boat_heritage_bajra") }
    val selectedSlots = remember { mutableStateListOf("05:30 AM Sunrise", "06:30 PM Ganga Aarti") }
    val safetyOptions = listOf("Lifejackets", "First Aid Kit", "Night Lamp", "Life Buoy Ring")
    val selectedSafety = remember { mutableStateListOf("Lifejackets", "First Aid Kit") }
    val pickedUris = remember { mutableStateListOf<String>() }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(4)
    ) { uris ->
        pickedUris.clear()
        pickedUris.addAll(uris.map { it.toString() })
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("List Varanasi Boat") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().height(430.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Boat Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = permitNumber, onValueChange = { permitNumber = it }, label = { Text("Varanasi Boat Permit #") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = basePriceStr,
                        onValueChange = { basePriceStr = it },
                        label = { Text("Base Price (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = capacityStr,
                        onValueChange = { capacityStr = it },
                        label = { Text("Capacity") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Text("Approved Varanasi Boarding Ghat", style = MaterialTheme.typography.labelLarge)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ghats.forEach { g ->
                        FilterChip(selected = selectedGhat.id == g.id, onClick = { selectedGhat = g }, label = { Text(g.name) })
                    }
                }
                Text("Boat Category", style = MaterialTheme.typography.labelLarge)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BoatCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = {
                                category = cat
                                imageResKey = when (cat) {
                                    BoatCategory.ROWBOAT -> "img_boat_sunset_rowboat"
                                    BoatCategory.MOTOR_BOAT -> "img_boat_motor_cruiser"
                                    else -> "img_boat_heritage_bajra"
                                }
                            },
                            label = { Text(cat.label) }
                        )
                    }
                }
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Description & Route") }, modifier = Modifier.fillMaxWidth())

                Text("Available Time Slots", style = MaterialTheme.typography.labelLarge)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("05:30 AM Sunrise", "09:00 AM Morning", "04:30 PM Sunset", "06:30 PM Ganga Aarti").forEach { slot ->
                        val active = slot in selectedSlots
                        FilterChip(
                            selected = active,
                            onClick = { if (active && selectedSlots.size > 1) selectedSlots.remove(slot) else if (!active) selectedSlots.add(slot) },
                            label = { Text(slot) }
                        )
                    }
                }

                Text("Safety Equipment Compliance", style = MaterialTheme.typography.labelLarge)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    safetyOptions.forEach { eq ->
                        val active = eq in selectedSafety
                        FilterChip(
                            selected = active,
                            onClick = { if (active) selectedSafety.remove(eq) else selectedSafety.add(eq) },
                            label = { Text(eq) }
                        )
                    }
                }

                OutlinedButton(
                    onClick = {
                        photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.AddPhotoAlternate, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (pickedUris.isEmpty()) "Upload Boat Photos (Photo Picker)" else "${pickedUris.size} Photo(s) Selected")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cap = capacityStr.toLongOrNull() ?: 6L
                    val price = basePriceStr.toDoubleOrNull() ?: 400.0
                    onSubmit(name, category, description, cap, price, selectedGhat, permitNumber, selectedSafety.toList(), selectedSlots.toList(), imageResKey, pickedUris.toList())
                },
                enabled = !isBusy && name.trim().length >= 2 && permitNumber.trim().length >= 2
            ) { Text("Submit Boat") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
