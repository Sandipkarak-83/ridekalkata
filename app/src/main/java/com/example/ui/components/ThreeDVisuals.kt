package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.model.KolkataData
import com.example.model.VehicleType
import com.example.ui.theme.AutoGreen
import com.example.ui.theme.BikeSaffron
import com.example.ui.theme.CabAmber
import com.example.ui.theme.CngEmerald
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.HooghlyTeal
import com.example.ui.theme.ParcelCoral
import com.example.ui.theme.PrimeGold

fun vehicleAccentColor(type: VehicleType): Color = when (type) {
    VehicleType.CNG -> CngEmerald
    VehicleType.PRIME -> PrimeGold
    VehicleType.AUTO -> AutoGreen
    VehicleType.E_RICKSHAW -> ElectricBlue
    VehicleType.BIKE -> BikeSaffron
    VehicleType.PARCEL -> ParcelCoral
}

@Composable
fun KolkataAsyncDrawable(
    @DrawableRes resId: Int,
    contentDescription: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(resId)
    } else {
        null
    }
    AsyncImage(
        model = resId,
        contentDescription = contentDescription,
        placeholder = previewPainter,
        error = previewPainter,
        contentScale = contentScale,
        modifier = modifier
    )
}

@Composable
fun Tilt3DCard(
    selected: Boolean,
    onClick: () -> Unit,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val density = LocalDensity.current.density
    val rotX by animateFloatAsState(
        targetValue = if (selected) 4f else 0f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 280f),
        label = "tiltRotX"
    )
    val rotY by animateFloatAsState(
        targetValue = if (selected) -3.5f else 0f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 280f),
        label = "tiltRotY"
    )
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.02f else 0.985f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 320f),
        label = "tiltScale"
    )

    Surface(
        modifier = modifier
            .graphicsLayer {
                rotationX = rotX
                rotationY = rotY
                scaleX = scale
                scaleY = scale
                cameraDistance = 12f * density
            }
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.large,
        color = if (selected) {
            MaterialTheme.colorScheme.surfaceContainerHigh
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        border = BorderStroke(
            width = if (selected) 1.8.dp else 1.dp,
            color = if (selected) accentColor else MaterialTheme.colorScheme.outlineVariant
        ),
        tonalElevation = if (selected) 8.dp else 2.dp,
        shadowElevation = if (selected) 10.dp else 0.dp
    ) {
        Column(content = content)
    }
}

/**
 * Interactive 3D perspective-tilted animated Kolkata route map with the Hooghly River,
 * glowing Howrah & Vidyasagar bridges, pulsing pickup/drop beacons, and animated vehicle marker.
 */
@Composable
fun Animated3DKolkataMap(
    pickupName: String,
    dropName: String,
    selectedVehicle: VehicleType,
    shortcutName: String,
    etaMinutes: Int,
    gpsStatusLabel: String = "3D LIVE ROUTE",
    gpsIsLive: Boolean = false,
    gpsIsDemo: Boolean = false,
    modifier: Modifier = Modifier
) {
    val pickupSpot = KolkataData.spotByName(pickupName)
    val dropSpot = KolkataData.spotByName(dropName)
    val accent = vehicleAccentColor(selectedVehicle)
    val density = LocalDensity.current.density

    val infinite = rememberInfiniteTransition(label = "kolkataMap3d")
    val pulse by infinite.animateFloat(
        initialValue = 0.6f,
        targetValue = 1.6f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "beaconPulse"
    )
    val travel by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "vehicleTravel"
    )
    val dashOffset by infinite.animateFloat(
        initialValue = 40f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "dashFlow"
    )
    val subtleTilt by infinite.animateFloat(
        initialValue = 16f,
        targetValue = 21f,
        animationSpec = infiniteRepeatable(
            animation = tween(4200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "mapTilt"
    )

    val surfaceBg = MaterialTheme.colorScheme.surfaceContainerLow
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
    val riverColor = Color(0xFF0E2C3E)
    val riverGlow = Color(0xFF19526D)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(230.dp)
            .clip(MaterialTheme.shapes.extraLarge)
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF0B121C), surfaceBg, Color(0xFF121A26))
                )
            )
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.extraLarge)
    ) {
        // 3D tilted map plane
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 14.dp)
                .graphicsLayer {
                    rotationX = subtleTilt
                    cameraDistance = 14f * density
                }
        ) {
            val w = size.width
            val h = size.height

            // Subtle city street grid
            val cols = 10
            val rows = 6
            for (i in 1 until cols) {
                val x = w * i / cols
                drawLine(gridColor, Offset(x, 0f), Offset(x, h), strokeWidth = 1.2f)
            }
            for (j in 1 until rows) {
                val y = h * j / rows
                drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = 1.2f)
            }

            // Hooghly river curving along the western side
            val riverPath = Path().apply {
                moveTo(w * 0.25f, 0f)
                cubicTo(w * 0.21f, h * 0.28f, w * 0.28f, h * 0.56f, w * 0.16f, h)
                lineTo(w * 0.29f, h)
                cubicTo(w * 0.38f, h * 0.56f, w * 0.31f, h * 0.28f, w * 0.35f, 0f)
                close()
            }
            drawPath(riverPath, brush = Brush.horizontalGradient(listOf(riverColor, riverGlow, riverColor)))

            // Howrah Bridge & Vidyasagar Setu subtle golden spans
            drawLine(
                color = CabAmber.copy(alpha = 0.35f),
                start = Offset(w * 0.17f, h * 0.33f),
                end = Offset(w * 0.33f, h * 0.34f),
                strokeWidth = 6f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = HooghlyTeal.copy(alpha = 0.32f),
                start = Offset(w * 0.17f, h * 0.58f),
                end = Offset(w * 0.34f, h * 0.56f),
                strokeWidth = 5f,
                cap = StrokeCap.Round
            )

            // Secondary Kolkata landmark nodes
            KolkataData.spots.forEach { spot ->
                drawCircle(
                    color = Color.White.copy(alpha = 0.18f),
                    radius = 4.5f,
                    center = Offset(spot.xNorm * w, spot.yNorm * h)
                )
            }

            // Curved glowing route ribbon between pickup & drop
            val start = Offset(pickupSpot.xNorm * w, pickupSpot.yNorm * h)
            val end = Offset(dropSpot.xNorm * w, dropSpot.yNorm * h)
            val midX = (start.x + end.x) / 2f
            val midY = (start.y + end.y) / 2f - h * 0.20f
            val ctrl = Offset(midX.coerceIn(w * 0.08f, w * 0.92f), midY.coerceIn(h * 0.05f, h * 0.9f))

            val routePath = Path().apply {
                moveTo(start.x, start.y)
                quadraticTo(ctrl.x, ctrl.y, end.x, end.y)
            }

            // Shadow / 3D elevation line under route
            drawPath(
                path = routePath,
                color = accent.copy(alpha = 0.18f),
                style = Stroke(width = 18f, cap = StrokeCap.Round)
            )
            drawPath(
                path = routePath,
                color = accent,
                style = Stroke(
                    width = 6f,
                    cap = StrokeCap.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(22f, 14f), dashOffset)
                )
            )

            // Quadratic Bezier point for moving vehicle
            val inv = 1f - travel
            val vx = inv * inv * start.x + 2 * inv * travel * ctrl.x + travel * travel * end.x
            val vy = inv * inv * start.y + 2 * inv * travel * ctrl.y + travel * travel * end.y
            drawCircle(
                color = accent.copy(alpha = 0.35f),
                radius = 18f,
                center = Offset(vx, vy)
            )
            drawCircle(
                color = Color.White,
                radius = 9f,
                center = Offset(vx, vy)
            )
            drawCircle(
                color = accent,
                radius = 5.5f,
                center = Offset(vx, vy)
            )

            // Pickup Beacon + optional GPS live/demo radar halo
            if (gpsIsLive || gpsIsDemo) {
                val gpsColor = if (gpsIsLive) HooghlyTeal else CabAmber
                drawCircle(
                    color = gpsColor.copy(alpha = (1.6f - pulse).coerceIn(0f, 0.32f)),
                    radius = 28f * pulse,
                    center = start,
                    style = Stroke(width = 3.5f)
                )
                drawCircle(
                    color = gpsColor.copy(alpha = 0.14f),
                    radius = 26f,
                    center = start
                )
            }
            drawCircle(
                color = HooghlyTeal.copy(alpha = (1.6f - pulse).coerceIn(0f, 0.45f)),
                radius = 16f * pulse,
                center = start
            )
            drawCircle(HooghlyTeal, radius = 9.5f, center = start)
            drawCircle(Color.White, radius = 4f, center = start)

            // Drop Beacon
            drawCircle(
                color = CabAmber.copy(alpha = (1.6f - pulse).coerceIn(0f, 0.45f)),
                radius = 18f * pulse,
                center = end
            )
            drawCircle(CabAmber, radius = 10f, center = end)
            drawCircle(Color(0xFF1A1400), radius = 4f, center = end)
        }

        // Top floating live corridor / GPS pin badge
        val badgeAccent = when {
            gpsIsLive -> HooghlyTeal
            gpsIsDemo -> CabAmber
            else -> accent
        }
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(14.dp)
                .clip(RoundedCornerShape(50))
                .background(Color(0xCC0D141E))
                .border(1.dp, badgeAccent.copy(alpha = 0.55f), RoundedCornerShape(50))
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(badgeAccent)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = gpsStatusLabel,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White
            )
        }

        // Top-right ETA chip
        Surface(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(14.dp),
            shape = RoundedCornerShape(50),
            color = accent,
            contentColor = Color(0xFF0A1018)
        ) {
            Text(
                text = "$etaMinutes MIN",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
            )
        }

        // Bottom shortcut strip
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(12.dp),
            shape = MaterialTheme.shapes.medium,
            color = Color(0xD90E1520),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "EASY SHORTCUT",
                        style = MaterialTheme.typography.labelSmall,
                        color = accent
                    )
                    Text(
                        text = shortcutName,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White,
                        maxLines = 1
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = selectedVehicle.displayName.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = accent
                )
            }
        }
    }
}

/**
 * Custom 3D-shaded layered vector Canvas icons for all 6 Kolkata ride options:
 * CNG, Prime, Auto, E-Rickshaw, Bike, and Parcel.
 */
@Composable
fun Vehicle3DIcon(
    type: VehicleType,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier
) {
    val accent = vehicleAccentColor(type)
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(14.dp))
            .background(
                Brush.linearGradient(
                    listOf(accent.copy(alpha = 0.28f), accent.copy(alpha = 0.08f))
                )
            )
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size * 0.72f)) {
            val w = this.size.width
            val h = this.size.height
            when (type) {
                VehicleType.CNG, VehicleType.PRIME -> {
                    // Ground shadow
                    drawRoundRect(
                        color = Color.Black.copy(alpha = 0.35f),
                        topLeft = Offset(w * 0.08f, h * 0.78f),
                        size = Size(w * 0.84f, h * 0.14f),
                        cornerRadius = CornerRadius(10f, 10f)
                    )
                    // Car body
                    drawRoundRect(
                        brush = Brush.verticalGradient(listOf(accent, accent.copy(alpha = 0.68f))),
                        topLeft = Offset(w * 0.08f, h * 0.44f),
                        size = Size(w * 0.84f, h * 0.34f),
                        cornerRadius = CornerRadius(12f, 12f)
                    )
                    // Cabin roof
                    val cabin = Path().apply {
                        moveTo(w * 0.22f, h * 0.46f)
                        lineTo(w * 0.34f, h * 0.20f)
                        lineTo(w * 0.68f, h * 0.20f)
                        lineTo(w * 0.80f, h * 0.46f)
                        close()
                    }
                    drawPath(cabin, color = accent.copy(alpha = 0.92f))
                    // Windows
                    val win = Path().apply {
                        moveTo(w * 0.29f, h * 0.42f)
                        lineTo(w * 0.37f, h * 0.25f)
                        lineTo(w * 0.65f, h * 0.25f)
                        lineTo(w * 0.73f, h * 0.42f)
                        close()
                    }
                    drawPath(win, color = Color(0xFF102030))
                    // Taxi sign for Prime
                    if (type == VehicleType.PRIME) {
                        drawRoundRect(
                            color = Color.White,
                            topLeft = Offset(w * 0.42f, h * 0.12f),
                            size = Size(w * 0.18f, h * 0.09f),
                            cornerRadius = CornerRadius(4f, 4f)
                        )
                    }
                    // Wheels
                    drawCircle(Color(0xFF121821), radius = w * 0.11f, center = Offset(w * 0.26f, h * 0.76f))
                    drawCircle(Color(0xFF121821), radius = w * 0.11f, center = Offset(w * 0.74f, h * 0.76f))
                    drawCircle(Color(0xFFD0DCEB), radius = w * 0.045f, center = Offset(w * 0.26f, h * 0.76f))
                    drawCircle(Color(0xFFD0DCEB), radius = w * 0.045f, center = Offset(w * 0.74f, h * 0.76f))
                }

                VehicleType.AUTO, VehicleType.E_RICKSHAW -> {
                    // Canopy roof
                    drawRoundRect(
                        color = if (type == VehicleType.AUTO) Color(0xFFFFD60A) else accent,
                        topLeft = Offset(w * 0.14f, h * 0.16f),
                        size = Size(w * 0.70f, h * 0.18f),
                        cornerRadius = CornerRadius(14f, 14f)
                    )
                    // Lower shell
                    drawRoundRect(
                        brush = Brush.verticalGradient(listOf(accent, accent.copy(alpha = 0.65f))),
                        topLeft = Offset(w * 0.14f, h * 0.44f),
                        size = Size(w * 0.74f, h * 0.34f),
                        cornerRadius = CornerRadius(10f, 10f)
                    )
                    // Pillars
                    drawLine(Color(0xFF102030), Offset(w * 0.24f, h * 0.34f), Offset(w * 0.24f, h * 0.48f), strokeWidth = 5f)
                    drawLine(Color(0xFF102030), Offset(w * 0.74f, h * 0.34f), Offset(w * 0.74f, h * 0.48f), strokeWidth = 5f)
                    // Wheels
                    drawCircle(Color(0xFF121821), radius = w * 0.11f, center = Offset(w * 0.28f, h * 0.79f))
                    drawCircle(Color(0xFF121821), radius = w * 0.11f, center = Offset(w * 0.74f, h * 0.79f))
                    drawCircle(Color.White, radius = w * 0.04f, center = Offset(w * 0.28f, h * 0.79f))
                    drawCircle(Color.White, radius = w * 0.04f, center = Offset(w * 0.74f, h * 0.79f))
                }

                VehicleType.BIKE -> {
                    // Wheels
                    drawCircle(Color(0xFF121821), radius = w * 0.17f, center = Offset(w * 0.23f, h * 0.68f))
                    drawCircle(Color(0xFF121821), radius = w * 0.17f, center = Offset(w * 0.78f, h * 0.68f))
                    drawCircle(accent, radius = w * 0.08f, center = Offset(w * 0.23f, h * 0.68f))
                    drawCircle(accent, radius = w * 0.08f, center = Offset(w * 0.78f, h * 0.68f))
                    // Sleek chassis
                    drawLine(accent, Offset(w * 0.23f, h * 0.66f), Offset(w * 0.48f, h * 0.38f), strokeWidth = 9f, cap = StrokeCap.Round)
                    drawLine(accent, Offset(w * 0.48f, h * 0.38f), Offset(w * 0.76f, h * 0.66f), strokeWidth = 9f, cap = StrokeCap.Round)
                    drawLine(Color.White, Offset(w * 0.42f, h * 0.34f), Offset(w * 0.66f, h * 0.30f), strokeWidth = 6f, cap = StrokeCap.Round)
                    // Helmet dot
                    drawCircle(Color.White, radius = w * 0.11f, center = Offset(w * 0.56f, h * 0.22f))
                }

                VehicleType.PARCEL -> {
                    // 3D isometric parcel box
                    val top = Path().apply {
                        moveTo(w * 0.5f, h * 0.10f)
                        lineTo(w * 0.88f, h * 0.30f)
                        lineTo(w * 0.5f, h * 0.50f)
                        lineTo(w * 0.12f, h * 0.30f)
                        close()
                    }
                    val left = Path().apply {
                        moveTo(w * 0.12f, h * 0.30f)
                        lineTo(w * 0.5f, h * 0.50f)
                        lineTo(w * 0.5f, h * 0.90f)
                        lineTo(w * 0.12f, h * 0.70f)
                        close()
                    }
                    val right = Path().apply {
                        moveTo(w * 0.88f, h * 0.30f)
                        lineTo(w * 0.5f, h * 0.50f)
                        lineTo(w * 0.5f, h * 0.90f)
                        lineTo(w * 0.88f, h * 0.70f)
                        close()
                    }
                    drawPath(top, color = accent.copy(alpha = 0.95f))
                    drawPath(left, color = accent.copy(alpha = 0.70f))
                    drawPath(right, color = accent.copy(alpha = 0.48f))
                    // Ribbon tape
                    drawLine(Color.White, Offset(w * 0.31f, h * 0.20f), Offset(w * 0.69f, h * 0.40f), strokeWidth = 5f)
                    drawLine(Color.White, Offset(w * 0.69f, h * 0.20f), Offset(w * 0.31f, h * 0.40f), strokeWidth = 5f)
                }
            }
        }
    }
}
