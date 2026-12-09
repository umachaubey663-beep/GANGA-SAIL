package com.example.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsBoat
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.domain.ApprovalStatus
import com.example.domain.Boat
import com.example.domain.BookingStatus
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldVerified
import com.example.ui.theme.GangaNavy
import com.example.ui.theme.GangaTurquoise
import com.example.ui.theme.GangaTurquoiseContainer
import com.example.ui.theme.KashiGold
import com.example.ui.theme.SaffronAmber
import com.example.ui.theme.SaffronContainer
import com.example.util.QrAndReceiptGenerator

fun boatDrawableRes(imageResKey: String): Int = when (imageResKey) {
    "img_boat_heritage_bajra" -> R.drawable.img_boat_heritage_bajra
    "img_boat_sunset_rowboat" -> R.drawable.img_boat_sunset_rowboat
    "img_boat_motor_cruiser" -> R.drawable.img_boat_motor_cruiser
    else -> R.drawable.img_boat_heritage_bajra
}

@Composable
fun BoatVisualImage(
    boat: Boat,
    modifier: Modifier = Modifier
) {
    val firstPhotoUri = boat.photoUris.firstOrNull()
    if (!firstPhotoUri.isNullOrBlank()) {
        AsyncImage(
            model = firstPhotoUri,
            contentDescription = "${boat.name} photograph",
            contentScale = ContentScale.Crop,
            modifier = modifier
        )
    } else {
        Image(
            painter = painterResource(id = boatDrawableRes(boat.imageResKey)),
            contentDescription = "${boat.name} photograph",
            contentScale = ContentScale.Crop,
            modifier = modifier
        )
    }
}

@Composable
fun StatusBadge(label: String, containerColor: Color, contentColor: Color) {
    Surface(
        color = containerColor,
        shape = RoundedCornerShape(50)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun BookingStatusPill(status: BookingStatus) {
    val (bg, fg) = when (status) {
        BookingStatus.COMPLETED, BookingStatus.FULLY_PAID -> EmeraldContainer to EmeraldVerified
        BookingStatus.BOOKING_CONFIRMED, BookingStatus.BOARDED -> GangaTurquoiseContainer to GangaNavy
        BookingStatus.BOOKING_REQUESTED, BookingStatus.PAYMENT_PENDING, BookingStatus.PARTIALLY_PAID, BookingStatus.REFUND_PENDING -> SaffronContainer to SaffronAmber
        BookingStatus.CANCELLED, BookingStatus.REFUNDED -> CrimsonContainer to CrimsonAlert
    }
    StatusBadge(status.label, bg, fg)
}

@Composable
fun ApprovalStatusPill(status: ApprovalStatus) {
    val (bg, fg) = when (status) {
        ApprovalStatus.APPROVED -> EmeraldContainer to EmeraldVerified
        ApprovalStatus.PENDING -> SaffronContainer to SaffronAmber
        ApprovalStatus.REJECTED, ApprovalStatus.SUSPENDED -> CrimsonContainer to CrimsonAlert
    }
    StatusBadge(status.label, bg, fg)
}

@Composable
fun MetricStatCard(
    title: String,
    value: String,
    subtitle: String? = null,
    accent: Color = GangaTurquoise,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        shape = MaterialTheme.shapes.medium
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(
                modifier = Modifier
                    .width(28.dp)
                    .height(3.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(accent)
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(title, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = accent)
            }
        }
    }
}

@Composable
fun BoatMarketplaceCard(
    boat: Boat,
    displayFinalPrice: Double,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        shape = MaterialTheme.shapes.large
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp)
            ) {
                BoatVisualImage(
                    boat = boat,
                    modifier = Modifier.fillMaxWidth().height(176.dp)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = GangaNavy.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = boat.categoryEnum().label,
                            style = MaterialTheme.typography.labelSmall,
                            color = KashiGold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                    Surface(
                        color = Color.White.copy(alpha = 0.94f),
                        shape = RoundedCornerShape(50)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Star, contentDescription = null, tint = KashiGold, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = if (boat.reviewCount > 0) "%.1f (%d)".format(boat.averageRating, boat.reviewCount) else "Verified",
                                style = MaterialTheme.typography.labelSmall,
                                color = GangaNavy
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = boat.name,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(Icons.Default.Verified, contentDescription = "Varanasi Permit Verified", tint = GangaTurquoise, modifier = Modifier.size(18.dp))
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.LocationOn, contentDescription = null, tint = GangaTurquoise, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text("${boat.ghatName}, Varanasi", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Groups, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text("Up to ${boat.capacity}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                if (boat.description.isNotBlank()) {
                    Text(
                        text = boat.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Total Customer Price", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = "₹%.2f".format(displayFinalPrice),
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = GangaNavy
                        )
                    }
                    Surface(
                        color = GangaTurquoiseContainer,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.DirectionsBoat, contentDescription = null, tint = GangaNavy, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Book Offline", style = MaterialTheme.typography.labelLarge, color = GangaNavy)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun QrDisplayDialog(
    title: String,
    subtitle: String,
    codeLabel: String,
    qrPayload: String,
    onDismiss: () -> Unit
) {
    val qrBitmap: Bitmap = remember(qrPayload) {
        QrAndReceiptGenerator.generateQrBitmap(qrPayload, 512)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.headlineMedium) },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Image(
                    bitmap = qrBitmap.asImageBitmap(),
                    contentDescription = "QR Verification Code",
                    modifier = Modifier
                        .size(220.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White)
                        .padding(8.dp)
                )
                Surface(color = GangaTurquoiseContainer, shape = RoundedCornerShape(10.dp)) {
                    Text(
                        text = codeLabel,
                        style = MaterialTheme.typography.titleMedium,
                        color = GangaNavy,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun LegalPolicyDialog(
    policyTitle: String,
    onDismiss: () -> Unit
) {
    val content = when (policyTitle) {
        "Terms & Conditions" -> "GangaSail operates exclusively in Varanasi, Uttar Pradesh. All boat bookings are subject to ghat operator availability, river weather safety clearance, and valid Varanasi municipal permits. Payments are strictly 100% offline cash settlement verified only by GangaSail Super Admin."
        "Privacy Policy" -> "GangaSail collects only essential traveler contact details (name, phone, Google email) needed for boarding verification, QR receipts, and offline payment accounting. Customer PII is never sold or shared publicly."
        "Cancellation & Refund Policy" -> "Free cancellation is available prior to the platform's configured window before boarding if unpaid. If a booking with verified offline payments is cancelled, its status transitions to Refund Pending and requires Super Admin verification for offline cash refund settlement."
        else -> "Safety Guidelines: All GangaSail boats must carry certified lifejackets for 100% of passenger capacity, a first-aid kit, and adhere strictly to Varanasi Water Police evening/flood advisories. Never exceed listed passenger limits."
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(policyTitle, style = MaterialTheme.typography.headlineMedium) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(content, style = MaterialTheme.typography.bodyMedium)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Understood") }
        }
    )
}
