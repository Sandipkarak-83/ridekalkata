package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.AnalyticsRollupEntity
import com.example.data.local.RideTelemetryEntity
import com.example.data.local.WarehouseReport
import com.example.data.stores.StoreHealthMetric
import com.example.data.stores.StoreKind
import com.example.model.PaymentLedgerRecord
import com.example.model.PaymentStatus
import com.example.model.UiState
import com.example.ui.theme.CabAmber
import com.example.ui.theme.HooghlyTeal
import com.example.ui.theme.ParcelCoral
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun AnalyticsScreen(
    report: WarehouseReport,
    storeMetrics: Map<StoreKind, StoreHealthMetric>,
    telemetryCount: Int,
    recentTelemetry: List<RideTelemetryEntity>,
    paymentsState: UiState<List<PaymentLedgerRecord>>,
    onRefreshWarehouse: () -> Unit,
    modifier: Modifier = Modifier
) {
    val timeFormatter = remember { SimpleDateFormat("hh:mm:ss a", Locale.getDefault()) }
    val refreshedLabel = if (report.lastRefreshedMs > 0L) {
        "Synced ${timeFormatter.format(Date(report.lastRefreshedMs))}"
    } else {
        "Waiting for trip data"
    }
    val payments = (paymentsState as? UiState.Success)?.data.orEmpty()

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("analytics_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header + Refresh Warehouse action
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Demand Analytics",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Isolated OLAP warehouse • $refreshedLabel",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = onRefreshWarehouse,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CabAmber,
                        contentColor = Color(0xFF1A1400)
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("refresh_warehouse_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Refresh warehouse",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Refresh", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Warehouse KPI Summary Grid (2x2)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiCard(
                        label = "Total Trips",
                        value = report.totalTrips.toString(),
                        accent = CabAmber,
                        modifier = Modifier.weight(1f)
                    )
                    KpiCard(
                        label = "Completed",
                        value = report.completedTrips.toString(),
                        accent = HooghlyTeal,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiCard(
                        label = "Gross Revenue",
                        value = "₹${report.grossRevenueInr}",
                        accent = HooghlyTeal,
                        modifier = Modifier.weight(1f)
                    )
                    KpiCard(
                        label = "Total Distance",
                        value = "${((report.totalDistanceKm * 10.0).roundToInt() / 10.0)} km",
                        accent = ParcelCoral,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Peak Hours Bar Chart (Compose Canvas)
        item {
            PeakHoursChartCard(hourlyBuckets = report.hourlyBuckets)
        }

        // Top Kolkata Area Hotspots
        item {
            AreaHotspotsCard(areas = report.areaHotspots.take(5))
        }

        // Vehicle Revenue Mix
        if (report.vehicleMix.isNotEmpty()) {
            item {
                VehicleMixCard(vehicles = report.vehicleMix)
            }
        }

        // Recent ACID Payment Ledger
        item {
            PaymentLedgerCard(payments = payments.take(5))
        }

        // Append-Only Room Telemetry Log Preview
        item {
            TelemetryLogPreviewCard(
                totalCount = telemetryCount,
                recentPoints = recentTelemetry.take(5)
            )
        }

        // 6-Store Polyglot Architecture Inspector Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Layers,
                        contentDescription = null,
                        tint = CabAmber,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "6-Store Architecture Inspector",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                Text(
                    text = "LIVE",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = HooghlyTeal
                )
            }
        }

        items(StoreKind.entries, key = { it.name }) { kind ->
            val metric = storeMetrics[kind] ?: StoreHealthMetric(kind = kind)
            StoreInspectorCard(kind = kind, metric = metric)
        }

        item { Spacer(modifier = Modifier.height(10.dp)) }
    }
}

@Composable
private fun KpiCard(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = accent
            )
        }
    }
}

@Composable
private fun PeakHoursChartCard(hourlyBuckets: List<AnalyticsRollupEntity>) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("peak_hours_chart_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Peak Demand Hours",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Warehouse Rollup",
                    style = MaterialTheme.typography.labelSmall,
                    color = HooghlyTeal
                )
            }

            if (hourlyBuckets.isEmpty()) {
                Text(
                    text = "Book a ride to populate hourly demand bars inside the isolated analytics store.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                val maxTrips = (hourlyBuckets.maxOfOrNull { it.tripCount } ?: 1).coerceAtLeast(1)
                val barColor = CabAmber
                val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                ) {
                    val count = hourlyBuckets.size
                    val slotWidth = size.width / count
                    val barWidth = (slotWidth * 0.56f).coerceAtMost(42.dp.toPx())
                    val bottomPad = 6.dp.toPx()
                    val usableHeight = size.height - bottomPad * 2

                    hourlyBuckets.forEachIndexed { idx, bucket ->
                        val ratio = (bucket.tripCount.toFloat() / maxTrips).coerceIn(0.08f, 1f)
                        val barH = usableHeight * ratio
                        val x = idx * slotWidth + (slotWidth - barWidth) / 2f

                        drawRoundRect(
                            color = trackColor,
                            topLeft = Offset(x, bottomPad),
                            size = Size(barWidth, usableHeight),
                            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                        )
                        drawRoundRect(
                            color = barColor,
                            topLeft = Offset(x, size.height - bottomPad - barH),
                            size = Size(barWidth, barH),
                            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    hourlyBuckets.forEach { bucket ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = bucket.tripCount.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = CabAmber
                            )
                            Text(
                                text = bucket.label.take(5),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AreaHotspotsCard(areas: List<AnalyticsRollupEntity>) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Top Kolkata Pickup Zones",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (areas.isEmpty()) {
                Text(
                    text = "No area hotspots yet. Completed and booked trips will rank Kolkata landmarks here.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                val maxTrips = (areas.maxOfOrNull { it.tripCount } ?: 1).coerceAtLeast(1)
                areas.forEach { area ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = area.label,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${area.tripCount} trips • ₹${area.totalFareInr}",
                                style = MaterialTheme.typography.labelSmall,
                                color = HooghlyTeal
                            )
                        }
                        LinearProgressIndicator(
                            progress = { (area.tripCount.toFloat() / maxTrips).coerceIn(0f, 1f) },
                            color = HooghlyTeal,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(50))
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VehicleMixCard(vehicles: List<AnalyticsRollupEntity>) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Fleet Revenue Mix",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            vehicles.forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${row.label} (${row.tripCount})",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "₹${row.totalFareInr} • ${((row.totalDistanceKm * 10.0).roundToInt() / 10.0)} km",
                        style = MaterialTheme.typography.labelMedium,
                        color = CabAmber
                    )
                }
            }
        }
    }
}

@Composable
private fun PaymentLedgerCard(payments: List<PaymentLedgerRecord>) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "ACID Payment Ledger",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${payments.size} recent",
                    style = MaterialTheme.typography.labelSmall,
                    color = HooghlyTeal
                )
            }
            if (payments.isEmpty()) {
                Text(
                    text = "No payment ledger entries yet. Booking a ride commits ride + payment atomically.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                payments.forEach { payment ->
                    val statusColor = when (PaymentStatus.fromRaw(payment.status)) {
                        PaymentStatus.SETTLED -> HooghlyTeal
                        PaymentStatus.REFUNDED -> ParcelCoral
                        PaymentStatus.PENDING -> CabAmber
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "₹${payment.amountInr} • ${payment.method}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Ride ${payment.rideId.take(8)}…",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = statusColor.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f))
                        ) {
                            Text(
                                text = payment.status,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = statusColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TelemetryLogPreviewCard(
    totalCount: Int,
    recentPoints: List<RideTelemetryEntity>
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Ride Location History Log",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = ParcelCoral.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = "$totalCount rows",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = ParcelCoral,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            if (recentPoints.isEmpty()) {
                Text(
                    text = "GPS route breadcrumbs append to the isolated local Room log whenever you book a ride.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                recentPoints.forEach { pt ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "#${pt.sequenceIndex} • ${pt.label}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = String.format(Locale.US, "%.4f, %.4f", pt.lat, pt.lng),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "${pt.speedKmh.roundToInt()} km/h",
                            style = MaterialTheme.typography.labelSmall,
                            color = ParcelCoral
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StoreInspectorCard(
    kind: StoreKind,
    metric: StoreHealthMetric
) {
    val icon: ImageVector = when (kind) {
        StoreKind.OTP_TTL -> Icons.Rounded.Timer
        StoreKind.SPATIAL_GEO -> Icons.Rounded.GpsFixed
        StoreKind.PICKUP_SEARCH -> Icons.Rounded.Search
        StoreKind.RIDE_TELEMETRY -> Icons.Rounded.Timeline
        StoreKind.BOOKING_PAYMENT -> Icons.Rounded.AccountBalanceWallet
        StoreKind.ANALYTICS_OLAP -> Icons.Rounded.Analytics
    }
    val accent = when (kind) {
        StoreKind.OTP_TTL -> CabAmber
        StoreKind.SPATIAL_GEO -> HooghlyTeal
        StoreKind.PICKUP_SEARCH -> CabAmber
        StoreKind.RIDE_TELEMETRY -> ParcelCoral
        StoreKind.BOOKING_PAYMENT -> HooghlyTeal
        StoreKind.ANALYTICS_OLAP -> ParcelCoral
    }
    val latencyLabel = if (metric.lastLatencyMicros >= 1000L) {
        String.format(Locale.US, "%.1f ms", metric.lastLatencyMicros / 1000.0)
    } else {
        "${metric.lastLatencyMicros} μs"
    }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("inspector_card_${kind.name.lowercase()}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(accent.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = kind.displayTitle,
                            tint = accent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = kind.displayTitle,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${kind.serverPattern} → ${kind.androidEngine}",
                            style = MaterialTheme.typography.labelSmall,
                            color = accent
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = accent.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = latencyLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = accent,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            Text(
                text = kind.whyChosen,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Storage,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Records: ${metric.recordCount}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = "Last: ${metric.lastOperation}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
