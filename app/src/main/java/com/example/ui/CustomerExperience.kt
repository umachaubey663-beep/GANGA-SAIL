package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.DirectionsBoat
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.Boat
import com.example.domain.BoatCategory
import com.example.domain.Booking
import com.example.domain.BookingStatus
import com.example.domain.CommissionEngine
import com.example.domain.OfflinePaymentMethod
import com.example.domain.UserProfile
import com.example.ui.theme.EmeraldVerified
import com.example.ui.theme.GangaNavy
import com.example.ui.theme.GangaTurquoise
import com.example.ui.theme.GangaTurquoiseContainer
import com.example.ui.theme.KashiGold
import com.example.util.QrAndReceiptGenerator
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
fun CustomerExploreTab(
    viewModel: MainViewModel,
    userProfile: UserProfile,
    onNavigateToBookings: () -> Unit
) {
    val boatsState by viewModel.approvedBoatsState.collectAsStateWithLifecycle()
    val ghats by viewModel.approvedGhats.collectAsStateWithLifecycle()
    val settings by viewModel.platformSettings.collectAsStateWithLifecycle()

    var searchQuery by remember { mutableStateOf("") }
    var selectedGhatId by remember { mutableStateOf<String?>(null) }
    var selectedCategory by remember { mutableStateOf<BoatCategory?>(null) }
    var minCapacity by remember { mutableIntStateOf(1) }
    var maxBasePrice by remember { mutableStateOf(25000f) }
    var selectedBoat by remember { mutableStateOf<Boat?>(null) }
    var activeLegalDialog by remember { mutableStateOf<String?>(null) }
    var expandedFaqIndex by remember { mutableIntStateOf(-1) }

    if (selectedBoat != null) {
        BoatDetailAndBookingScreen(
            boat = selectedBoat!!,
            viewModel = viewModel,
            userProfile = userProfile,
            onBack = {
                viewModel.selectBoatForDetail(null)
                selectedBoat = null
            },
            onBookedSuccess = {
                viewModel.selectBoatForDetail(null)
                selectedBoat = null
                onNavigateToBookings()
            }
        )
        return
    }

    if (activeLegalDialog != null) {
        LegalPolicyDialog(policyTitle = activeLegalDialog!!, onDismiss = { activeLegalDialog = null })
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Hero Varanasi Section
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_hero_varanasi_ghats),
                    contentDescription = "Varanasi ghats boat marketplace banner",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(GangaNavy.copy(alpha = 0.3f), GangaNavy.copy(alpha = 0.88f))
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.Bottom
                ) {
                    Text("Sail the Sacred Ganga", style = MaterialTheme.typography.headlineLarge, color = Color.White)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "Compare verified Varanasi ghat boats, lock your time slot, and pay 100% offline cash with transparent pricing.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.9f)
                    )
                }
            }
        }

        // 2. Search & Filters Card
        item {
            Column(
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .widthIn(max = 720.dp)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("Search boats, ghats, or experiences") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth().testTag("search_boats_input")
                )

                // Popular Varanasi Ghats filter strip
                Text("Popular Varanasi Ghats", style = MaterialTheme.typography.titleMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedGhatId == null,
                        onClick = { selectedGhatId = null },
                        label = { Text("All Ghats") }
                    )
                    ghats.forEach { ghat ->
                        FilterChip(
                            selected = selectedGhatId == ghat.id,
                            onClick = { selectedGhatId = if (selectedGhatId == ghat.id) null else ghat.id },
                            label = { Text(ghat.name) },
                            leadingIcon = { Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        )
                    }
                }

                // Category & Capacity filter strip
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedCategory == null,
                        onClick = { selectedCategory = null },
                        label = { Text("All Boats") }
                    )
                    BoatCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
                            label = { Text(cat.label) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Min Guests: $minCapacity+", style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(1, 4, 8, 12).forEach { cap ->
                            FilterChip(
                                selected = minCapacity == cap,
                                onClick = { minCapacity = cap },
                                label = { Text("$cap+") }
                            )
                        }
                    }
                }

                Column {
                    Text(
                        "Max Base Price: ₹${maxBasePrice.toInt()}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Slider(
                        value = maxBasePrice,
                        onValueChange = { maxBasePrice = it },
                        valueRange = 300f..25000f
                    )
                }
            }
        }

        // 3. Boats Listing
        when (val state = boatsState) {
            is UiState.Loading -> {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            }
            is UiState.Error -> {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    ) {
                        Text(state.message, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.padding(16.dp))
                    }
                }
            }
            is UiState.Success -> {
                val filtered = state.data.filter { boat ->
                    val matchSearch = searchQuery.isBlank() ||
                        boat.name.contains(searchQuery, ignoreCase = true) ||
                        boat.ghatName.contains(searchQuery, ignoreCase = true) ||
                        boat.description.contains(searchQuery, ignoreCase = true)
                    val matchGhat = selectedGhatId == null || boat.ghatId == selectedGhatId
                    val matchCat = selectedCategory == null || boat.categoryEnum() == selectedCategory
                    val matchCap = boat.capacity >= minCapacity
                    val matchPrice = boat.basePrice <= maxBasePrice
                    matchSearch && matchGhat && matchCat && matchCap && matchPrice
                }

                item {
                    Text(
                        text = "Available Varanasi Boats (${filtered.size})",
                        style = MaterialTheme.typography.headlineMedium,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }

                if (filtered.isEmpty()) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.DirectionsBoat, contentDescription = null, modifier = Modifier.size(40.dp), tint = GangaTurquoise)
                                Text("No boats match these filters yet", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Try clearing a ghat or price filter, or check back as Boat Owners list and Super Admin approves new Varanasi vessels.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(filtered, key = { it.id }) { boat ->
                        val previewPrice = CommissionEngine.calculateBreakdown(
                            basePrice = boat.basePrice,
                            platformRate = settings.platformCommissionRate,
                            agentRate = settings.agentCommissionRate,
                            hasValidAgent = false
                        ).finalCustomerPrice
                        BoatMarketplaceCard(
                            boat = boat,
                            displayFinalPrice = previewPrice,
                            onClick = {
                                viewModel.selectBoatForDetail(boat.id)
                                selectedBoat = boat
                            },
                            modifier = Modifier
                                .padding(horizontal = 16.dp)
                                .testTag("boat_card_${boat.id}")
                        )
                    }
                }
            }
        }

        // 4. How It Works & Trust Sections
        item {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("How GangaSail Works", style = MaterialTheme.typography.headlineMedium)
                HowItWorksStep("1", "Pick Ghat, Date & Slot", "Choose an approved Varanasi ghat like Dashashwamedh, Assi, or Namo Ghat.")
                HowItWorksStep("2", "Transparent Price Before Booking", "See exact operator price + platform fee upfront. Zero hidden charges.")
                HowItWorksStep("3", "Boat Owner Confirms & Issues QR", "Receive your unique verification code & downloadable PDF receipt.")
                HowItWorksStep("4", "Pay Offline Cash & Board", "Pay cash safely at the ghat. Verified exclusively by GangaSail Admin.")

                Spacer(modifier = Modifier.height(6.dp))
                Text("Frequently Asked Questions", style = MaterialTheme.typography.headlineMedium)
                val faqs = listOf(
                    "Do you accept UPI, cards, or online payment?" to "No. GangaSail operates 100% offline cash settlement at boarding points or through authorized representatives.",
                    "Where does GangaSail operate?" to "Exclusively in Varanasi, Uttar Pradesh across admin-approved ghats.",
                    "What happens if I cancel a paid booking?" to "Your booking moves to Refund Pending and Super Admin processes your offline cash refund."
                )
                faqs.forEachIndexed { idx, (q, a) ->
                    Card(
                        onClick = { expandedFaqIndex = if (expandedFaqIndex == idx) -1 else idx },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(q, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                Icon(
                                    if (expandedFaqIndex == idx) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = null
                                )
                            }
                            AnimatedVisibility(visible = expandedFaqIndex == idx) {
                                Text(
                                    a,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 8.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text("Policies & Varanasi Safety", style = MaterialTheme.typography.titleMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "Terms & Conditions",
                        "Privacy Policy",
                        "Cancellation & Refund Policy",
                        "Safety Guidelines"
                    ).forEach { policy ->
                        OutlinedButton(onClick = { activeLegalDialog = policy }) {
                            Text(policy, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HowItWorksStep(number: String, title: String, body: String) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(color = GangaNavy, shape = RoundedCornerShape(10.dp)) {
                Text(
                    text = number,
                    color = KashiGold,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun BoatDetailAndBookingScreen(
    boat: Boat,
    viewModel: MainViewModel,
    userProfile: UserProfile,
    onBack: () -> Unit,
    onBookedSuccess: () -> Unit
) {
    BackHandler(onBack = onBack)

    val settings by viewModel.platformSettings.collectAsStateWithLifecycle()
    val slotLocks by viewModel.selectedBoatLocks.collectAsStateWithLifecycle()
    val reviews by viewModel.selectedBoatReviews.collectAsStateWithLifecycle()
    val referralCodes by viewModel.activeReferralCodes.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    val dateOptions = remember {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH)
        val cal = Calendar.getInstance()
        (0..6).map { offset ->
            val c = cal.clone() as Calendar
            c.add(Calendar.DAY_OF_YEAR, offset)
            sdf.format(c.time)
        }
    }

    var selectedDate by remember { mutableStateOf(dateOptions.first()) }
    var selectedSlot by remember { mutableStateOf(boat.availableSlots.firstOrNull() ?: "05:30 AM Sunrise") }
    var passengerCount by remember { mutableLongStateOf(1L) }
    var leadName by remember { mutableStateOf(userProfile.displayName) }
    var leadPhone by remember { mutableStateOf(userProfile.phone) }
    var notes by remember { mutableStateOf("") }
    var referralInput by remember { mutableStateOf("") }

    val matchedReferral = remember(referralInput, referralCodes) {
        val clean = referralInput.trim().uppercase()
        if (clean.isBlank()) null
        else referralCodes.firstOrNull { it.code.equals(clean, ignoreCase = true) && it.agentUid != userProfile.uid }
    }

    val breakdown = remember(boat.basePrice, settings, matchedReferral) {
        CommissionEngine.calculateBreakdown(
            basePrice = boat.basePrice,
            platformRate = settings.platformCommissionRate,
            agentRate = settings.agentCommissionRate,
            hasValidAgent = matchedReferral != null
        )
    }

    val currentLockKey = CommissionEngine.sanitizeSlotLockId(boat.id, selectedDate, selectedSlot)
    val isSlotLocked = slotLocks.any { it.id == currentLockKey || (it.bookingDate == selectedDate && it.timeSlot == selectedSlot && it.active) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 28.dp)
    ) {
        Box(modifier = Modifier.fillMaxWidth().height(230.dp)) {
            BoatVisualImage(boat = boat, modifier = Modifier.fillMaxSize())
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .padding(12.dp)
                    .background(GangaNavy.copy(alpha = 0.7f), RoundedCornerShape(50))
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
            }
        }

        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(boat.name, style = MaterialTheme.typography.headlineLarge)
            Text(
                "${boat.ghatName}, Varanasi • Operator: ${boat.ownerName} • Permit: ${boat.permitNumber}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(boat.description, style = MaterialTheme.typography.bodyMedium)

            // Safety equipment badges
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                boat.safetyEquipment.forEach { eq ->
                    Surface(color = GangaTurquoiseContainer, shape = RoundedCornerShape(50)) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Shield, contentDescription = null, tint = GangaNavy, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(eq, style = MaterialTheme.typography.labelSmall, color = GangaNavy)
                        }
                    }
                }
            }

            HorizontalDivider()

            Text("1. Select Trip Date", style = MaterialTheme.typography.titleMedium)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                dateOptions.forEach { date ->
                    FilterChip(
                        selected = selectedDate == date,
                        onClick = { selectedDate = date },
                        label = { Text(date) }
                    )
                }
            }

            Text("2. Select Time Slot", style = MaterialTheme.typography.titleMedium)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                boat.availableSlots.forEach { slot ->
                    val slotOccupied = slotLocks.any { it.bookingDate == selectedDate && it.timeSlot == slot && it.active }
                    FilterChip(
                        selected = selectedSlot == slot,
                        onClick = { selectedSlot = slot },
                        enabled = !slotOccupied,
                        label = { Text(if (slotOccupied) "$slot (Booked)" else slot) }
                    )
                }
            }

            if (isSlotLocked) {
                Surface(color = MaterialTheme.colorScheme.errorContainer, shape = MaterialTheme.shapes.small) {
                    Text(
                        "This boat slot is already reserved on $selectedDate. Please choose another slot.",
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("3. Passengers", style = MaterialTheme.typography.titleMedium)
                    Text("Max capacity: ${boat.capacity} guests", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { if (passengerCount > 1L) passengerCount-- }) {
                        Icon(Icons.Default.Remove, contentDescription = "Decrease passengers")
                    }
                    Text("$passengerCount", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 8.dp))
                    IconButton(onClick = { if (passengerCount < boat.capacity) passengerCount++ }) {
                        Icon(Icons.Default.Add, contentDescription = "Increase passengers")
                    }
                }
            }

            OutlinedTextField(
                value = leadName,
                onValueChange = { leadName = it },
                label = { Text("Lead Passenger Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = leadPhone,
                onValueChange = { leadPhone = it },
                label = { Text("Mobile Number for Boarding Coordination") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("booking_phone_input")
            )
            OutlinedTextField(
                value = referralInput,
                onValueChange = { referralInput = it },
                label = { Text("Agent Referral Code (Optional)") },
                placeholder = { Text("e.g. GS-ABCD-1234") },
                supportingText = {
                    if (referralInput.isNotBlank()) {
                        Text(
                            if (matchedReferral != null) "Agent verified: ${matchedReferral.agentName}"
                            else "Code will be verified server-side on submission"
                        )
                    }
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Trip Notes (Optional)") },
                modifier = Modifier.fillMaxWidth()
            )

            // Transparent Price Breakdown Card
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = MaterialTheme.shapes.medium
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Transparent Price Breakdown", style = MaterialTheme.typography.titleMedium)
                    PriceRow("Boat Owner Fare (100% to Operator)", "₹%.2f".format(breakdown.ownerBasePrice))
                    PriceRow("Platform Fee (${(breakdown.platformCommissionRate * 100).toInt()}%)", "₹%.2f".format(breakdown.platformCommissionAmount))
                    if (breakdown.agentCommissionAmount > 0.0) {
                        PriceRow("Agent Referral Fee (${(breakdown.agentCommissionRate * 100).toInt()}%)", "₹%.2f".format(breakdown.agentCommissionAmount))
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    PriceRow("Final Customer Price (Payable Offline)", "₹%.2f".format(breakdown.finalCustomerPrice), bold = true)
                    Text(
                        "100% Offline Cash Only • Supported: ${settings.enabledPaymentMethods.joinToString { OfflinePaymentMethod.fromRaw(it).label }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Button(
                onClick = {
                    viewModel.createBooking(
                        boat = boat,
                        bookingDate = selectedDate,
                        timeSlot = selectedSlot,
                        passengerCount = passengerCount,
                        customerName = leadName,
                        customerPhone = leadPhone,
                        notes = notes,
                        referralCode = referralInput.ifBlank { null },
                        onBooked = { onBookedSuccess() }
                    )
                },
                enabled = !isBusy && !isSlotLocked && leadName.isNotBlank() && leadPhone.length >= 6,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("submit_booking_button"),
                colors = ButtonDefaults.buttonColors(containerColor = GangaNavy, contentColor = Color.White)
            ) {
                if (isBusy) CircularProgressIndicator(modifier = Modifier.size(22.dp), color = Color.White, strokeWidth = 2.dp)
                else Text("Request Boat Booking • ₹%.2f".format(breakdown.finalCustomerPrice))
            }

            // Reviews Section
            if (reviews.isNotEmpty()) {
                HorizontalDivider()
                Text("Guest Reviews (${reviews.size})", style = MaterialTheme.typography.titleMedium)
                reviews.forEach { rev ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                Text(rev.customerName, style = MaterialTheme.typography.titleMedium)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Star, contentDescription = null, tint = KashiGold, modifier = Modifier.size(16.dp))
                                    Text("${rev.rating}/5", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            Text(rev.comment, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PriceRow(label: String, value: String, bold: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = if (bold) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium)
        Text(value, style = if (bold) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium, color = if (bold) GangaNavy else MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
fun CustomerBookingsTab(viewModel: MainViewModel) {
    val context = LocalContext.current
    val bookingsState by viewModel.customerBookingsState.collectAsStateWithLifecycle()

    var qrBooking by remember { mutableStateOf<Booking?>(null) }
    var cancelTarget by remember { mutableStateOf<Booking?>(null) }
    var cancelReason by remember { mutableStateOf("") }
    var reviewTarget by remember { mutableStateOf<Booking?>(null) }
    var reviewRating by remember { mutableLongStateOf(5L) }
    var reviewComment by remember { mutableStateOf("") }
    var pdfFeedback by remember { mutableStateOf<String?>(null) }

    if (qrBooking != null) {
        val bk = qrBooking!!
        QrDisplayDialog(
            title = "Boarding QR Pass",
            subtitle = "${bk.boatName} • ${bk.ghatName} • ${bk.bookingDate}",
            codeLabel = "Code: ${bk.verificationCode}",
            qrPayload = QrAndReceiptGenerator.buildBookingQrPayload(bk),
            onDismiss = { qrBooking = null }
        )
    }

    if (cancelTarget != null) {
        val bk = cancelTarget!!
        AlertDialog(
            onDismissRequest = { cancelTarget = null },
            title = { Text("Cancel ${bk.bookingNumber}?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (bk.amountPaid > 0.0)
                            "₹%.2f offline payment is recorded. Cancelling will submit a Refund Pending request to Super Admin.".format(bk.amountPaid)
                        else "This unpaid booking slot will be released immediately."
                    )
                    OutlinedTextField(
                        value = cancelReason,
                        onValueChange = { cancelReason = it },
                        label = { Text("Cancellation reason") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.cancelBooking(bk, cancelReason)
                        cancelTarget = null
                        cancelReason = ""
                    }
                ) { Text("Confirm Cancel") }
            },
            dismissButton = {
                TextButton(onClick = { cancelTarget = null }) { Text("Keep Booking") }
            }
        )
    }

    if (reviewTarget != null) {
        val bk = reviewTarget!!
        AlertDialog(
            onDismissRequest = { reviewTarget = null },
            title = { Text("Rate ${bk.boatName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        (1L..5L).forEach { star ->
                            FilterChip(
                                selected = reviewRating == star,
                                onClick = { reviewRating = star },
                                label = { Text("$star ★") }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = reviewComment,
                        onValueChange = { reviewComment = it },
                        label = { Text("Share your Varanasi Ganga voyage experience") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.submitReview(bk, reviewRating, reviewComment)
                    reviewTarget = null
                    reviewComment = ""
                }) { Text("Submit Review") }
            },
            dismissButton = {
                TextButton(onClick = { reviewTarget = null }) { Text("Cancel") }
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("My Varanasi Bookings", style = MaterialTheme.typography.headlineLarge)
            if (pdfFeedback != null) {
                Spacer(modifier = Modifier.height(6.dp))
                Surface(color = GangaTurquoiseContainer, shape = MaterialTheme.shapes.small) {
                    Text(pdfFeedback!!, style = MaterialTheme.typography.bodySmall, color = GangaNavy, modifier = Modifier.padding(10.dp))
                }
            }
        }

        when (val state = bookingsState) {
            is UiState.Loading -> item { CircularProgressIndicator() }
            is UiState.Error -> item { Text(state.message, color = MaterialTheme.colorScheme.error) }
            is UiState.Success -> {
                if (state.data.isEmpty()) {
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.ConfirmationNumber, contentDescription = null, modifier = Modifier.size(36.dp), tint = GangaTurquoise)
                                Text("No boat bookings yet", style = MaterialTheme.typography.titleMedium)
                                Text("Browse Dashashwamedh, Assi, or Namo Ghat boats in Explore to request your trip.", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                } else {
                    items(state.data, key = { it.id }) { booking ->
                        val st = booking.statusEnum()
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                            shape = MaterialTheme.shapes.large
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(booking.bookingNumber, style = MaterialTheme.typography.labelMedium, color = GangaNavy)
                                    BookingStatusPill(st)
                                }
                                Text(booking.boatName, style = MaterialTheme.typography.titleLarge)
                                Text("${booking.ghatName}, Varanasi • ${booking.bookingDate} • ${booking.timeSlot}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    "Total: ₹%.2f  •  Paid: ₹%.2f  •  Balance Due: ₹%.2f".format(
                                        booking.finalPrice, booking.amountPaid, booking.outstandingBalance
                                    ),
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                                )
                                Text(
                                    "Verification Code: ${booking.verificationCode} (${if (booking.qrVerified) "Boarded & Verified" else "Awaiting Boarding"})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (booking.qrVerified) EmeraldVerified else MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(onClick = { qrBooking = booking }) {
                                        Icon(Icons.Default.QrCode2, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("QR Pass")
                                    }
                                    OutlinedButton(onClick = {
                                        QrAndReceiptGenerator.generateBookingReceiptPdf(context, booking)
                                            .onSuccess { uri ->
                                                pdfFeedback = "PDF receipt ready for ${booking.bookingNumber}"
                                                QrAndReceiptGenerator.shareFileUri(context, uri, "application/pdf", "Save or Share GangaSail Receipt")
                                            }
                                            .onFailure { pdfFeedback = "PDF export error: ${it.message}" }
                                    }) {
                                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("PDF Receipt")
                                    }
                                    if (st in listOf(
                                            BookingStatus.BOOKING_REQUESTED,
                                            BookingStatus.BOOKING_CONFIRMED,
                                            BookingStatus.PAYMENT_PENDING,
                                            BookingStatus.PARTIALLY_PAID,
                                            BookingStatus.FULLY_PAID
                                        )
                                    ) {
                                        OutlinedButton(onClick = { cancelTarget = booking }) {
                                            Icon(Icons.Default.Cancel, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Cancel")
                                        }
                                    }
                                    if (st == BookingStatus.COMPLETED) {
                                        Button(onClick = { reviewTarget = booking }) {
                                            Icon(Icons.Default.Star, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Review")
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
}

@Composable
fun SupportAndNotificationsTab(
    viewModel: MainViewModel,
    userProfile: UserProfile
) {
    val notifications by viewModel.userNotifications.collectAsStateWithLifecycle()
    val tickets by viewModel.userTickets.collectAsStateWithLifecycle()

    var subject by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Alerts & Varanasi Support", style = MaterialTheme.typography.headlineLarge)
        }

        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.SupportAgent, contentDescription = null, tint = GangaTurquoise)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Contact GangaSail Varanasi Desk", style = MaterialTheme.typography.titleMedium)
                    }
                    OutlinedTextField(
                        value = subject,
                        onValueChange = { subject = it },
                        label = { Text("Subject") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = message,
                        onValueChange = { message = it },
                        label = { Text("Message / Booking Number") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            viewModel.submitSupportTicket(userProfile, subject, message)
                            subject = ""
                            message = ""
                        },
                        enabled = subject.trim().length >= 3 && message.trim().length >= 5,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Submit Support Ticket")
                    }
                }
            }
        }

        if (notifications.isNotEmpty()) {
            item { Text("Notifications", style = MaterialTheme.typography.titleLarge) }
            items(notifications, key = { it.id }) { notif ->
                Card(
                    onClick = { if (!notif.read) viewModel.markNotificationRead(notif.id) },
                    colors = CardDefaults.cardColors(
                        containerColor = if (notif.read) MaterialTheme.colorScheme.surface else GangaTurquoiseContainer.copy(alpha = 0.45f)
                    )
                ) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
                        Icon(Icons.Default.Notifications, contentDescription = null, tint = GangaNavy)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(notif.title, style = MaterialTheme.typography.titleMedium)
                            Text(notif.message, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }

        if (tickets.isNotEmpty()) {
            item { Text("My Support Tickets", style = MaterialTheme.typography.titleLarge) }
            items(tickets, key = { it.id }) { ticket ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(ticket.subject, style = MaterialTheme.typography.titleMedium)
                            StatusBadge(ticket.statusEnum().label, GangaTurquoiseContainer, GangaNavy)
                        }
                        Text(ticket.message, style = MaterialTheme.typography.bodySmall)
                        if (!ticket.adminReply.isNullOrBlank()) {
                            Surface(color = GangaTurquoiseContainer, shape = MaterialTheme.shapes.small) {
                                Text("Admin Reply: ${ticket.adminReply}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(8.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
