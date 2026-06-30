package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.IssueReport
import com.example.ui.theme.*
import kotlin.math.sqrt

@Composable
fun LocalRadarMap(
    issues: List<IssueReport>,
    userLatitude: Double = 37.7749,
    userLongitude: Double = -122.4194,
    onIssueSelected: (IssueReport) -> Unit,
    modifier: Modifier = Modifier
) {
    var zoomLevel by remember { mutableStateOf(1.0f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }
    var selectedIssueOnMap by remember { mutableStateOf<IssueReport?>(null) }

    // Map configuration
    val baseScale = 50000f // Scale to make degrees visible as pixels

    val isDark = MaterialTheme.colorScheme.background == CivicDarkBg

    // Colors styled exactly like Google Maps
    val waterColor = if (isDark) Color(0xFF1E3A8A) else Color(0xFFA5C9EB)
    val landColor = if (isDark) Color(0xFF1F2937) else Color(0xFFF4F3F0)
    val parkColor = if (isDark) Color(0xFF064E3B) else Color(0xFFD1E7DD)
    val highwayColor = if (isDark) Color(0xFF78350F) else Color(0xFFFCD34D)
    val localRoadColor = if (isDark) Color(0xFF374151) else Color(0xFFFFFFFF)
    val bridgeColor = if (isDark) Color(0xFF4B5563) else Color(0xFFD1D5DB)

    val textColor = if (isDark) Color(0xFFE5E7EB) else Color(0xFF374151)
    val textShadowColor = if (isDark) Color(0xFF111827) else Color(0xFFFFFFFF)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(landColor)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                // Independent pinch-to-zoom and pan gesture listener
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        zoomLevel = (zoomLevel * zoom).coerceIn(0.4f, 4.0f)
                        panOffset += pan
                    }
                }
                // Independent tap gesture listener to select issues/pins
                .pointerInput(issues, zoomLevel, panOffset) {
                    detectTapGestures { offset ->
                        val width = size.width
                        val height = size.height
                        val centerX = width / 2f + panOffset.x
                        val centerY = height / 2f + panOffset.y

                        var closestIssue: IssueReport? = null
                        var minDistance = 40f // Tap tolerance in pixels

                        for (issue in issues) {
                            val deltaLat = issue.latitude - userLatitude
                            val deltaLng = issue.longitude - userLongitude

                            val pinX = centerX + (deltaLng * baseScale * zoomLevel).toFloat()
                            val pinY = centerY - (deltaLat * baseScale * zoomLevel).toFloat()

                            val dx = offset.x - pinX
                            val dy = offset.y - pinY
                            val dist = sqrt(dx * dx + dy * dy)

                            if (dist < minDistance) {
                                minDistance = dist
                                closestIssue = issue
                            }
                        }
                        if (closestIssue != null) {
                            selectedIssueOnMap = closestIssue
                        } else {
                            selectedIssueOnMap = null
                        }
                    }
                }
        ) {
            val width = size.width
            val height = size.height
            val centerX = width / 2f + panOffset.x
            val centerY = height / 2f + panOffset.y

            // Coordinate conversion helper
            fun getOffset(lat: Double, lng: Double): Offset {
                val deltaLat = lat - userLatitude
                val deltaLng = lng - userLongitude
                val x = centerX + (deltaLng * baseScale * zoomLevel).toFloat()
                val y = centerY - (deltaLat * baseScale * zoomLevel).toFloat()
                return Offset(x, y)
            }

            // Draw Background (Land)
            drawRect(color = landColor, topLeft = Offset.Zero, size = size)

            // --- DRAW SECTORS & WATER BODIES (SF BAY & PACIFIC OCEAN) ---
            
            // 1. Draw Pacific Ocean
            val oceanPath = androidx.compose.ui.graphics.Path().apply {
                val p1 = getOffset(37.95, -122.54)
                moveTo(p1.x, p1.y)
                val oceanPoints = listOf(
                    Pair(37.95, -122.75),
                    Pair(37.35, -122.75),
                    Pair(37.35, -122.42),
                    Pair(37.50, -122.52),
                    Pair(37.70, -122.51),
                    Pair(37.78, -122.51),
                    Pair(37.82, -122.49)
                )
                for (pt in oceanPoints) {
                    val o = getOffset(pt.first, pt.second)
                    lineTo(o.x, o.y)
                }
                close()
            }
            drawPath(oceanPath, color = waterColor)

            // 2. Draw San Francisco Bay
            val bayPath = androidx.compose.ui.graphics.Path().apply {
                val p1 = getOffset(37.82, -122.48)
                moveTo(p1.x, p1.y)
                val bayPoints = listOf(
                    Pair(37.88, -122.45),
                    Pair(37.95, -122.48),
                    Pair(38.03, -122.42),
                    Pair(38.07, -122.25),
                    Pair(38.02, -122.12),
                    Pair(37.92, -122.31),
                    Pair(37.86, -122.31),
                    Pair(37.80, -122.33),
                    Pair(37.74, -122.22),
                    Pair(37.66, -122.16),
                    Pair(37.58, -122.08),
                    Pair(37.47, -121.96),
                    Pair(37.45, -122.10),
                    Pair(37.50, -122.21),
                    Pair(37.58, -122.28),
                    Pair(37.68, -122.38),
                    Pair(37.76, -122.38),
                    Pair(37.81, -122.41),
                    Pair(37.81, -122.47)
                )
                for (pt in bayPoints) {
                    val o = getOffset(pt.first, pt.second)
                    lineTo(o.x, o.y)
                }
                close()
            }
            drawPath(bayPath, color = waterColor)

            // --- DRAW PARKS & RECREATIONAL FIELDS ---
            // Golden Gate Park
            val ggp1 = getOffset(37.773, -122.51)
            val ggp2 = getOffset(37.769, -122.45)
            drawRect(
                color = parkColor,
                topLeft = Offset(ggp1.x, ggp1.y),
                size = Size(ggp2.x - ggp1.x, ggp2.y - ggp1.y)
            )

            // Presidio Park
            val presPath = androidx.compose.ui.graphics.Path().apply {
                val p1 = getOffset(37.81, -122.48)
                moveTo(p1.x, p1.y)
                val presPoints = listOf(
                    Pair(37.81, -122.45),
                    Pair(37.79, -122.45),
                    Pair(37.79, -122.48)
                )
                for (pt in presPoints) {
                    val o = getOffset(pt.first, pt.second)
                    lineTo(o.x, o.y)
                }
                close()
            }
            drawPath(presPath, color = parkColor)

            // --- DRAW ROADWAYS & HIGHWAYS ---
            val hwyStroke = 5f * zoomLevel
            val localRoadStroke = 2f * zoomLevel

            // US-101 highway path
            val us101Points = listOf(
                Pair(37.7749, -122.4194),
                Pair(37.66, -122.40),
                Pair(37.625, -122.415),
                Pair(37.56, -122.32),
                Pair(37.48, -122.23),
                Pair(37.44, -122.12),
                Pair(37.40, -122.08),
                Pair(37.33, -121.89)
            )
            val us101Path = androidx.compose.ui.graphics.Path().apply {
                val f = getOffset(us101Points[0].first, us101Points[0].second)
                moveTo(f.x, f.y)
                for (i in 1 until us101Points.size) {
                    val pt = getOffset(us101Points[i].first, us101Points[i].second)
                    lineTo(pt.x, pt.y)
                }
            }
            drawPath(us101Path, color = highwayColor, style = Stroke(width = hwyStroke))

            // I-280 highway path
            val i280Points = listOf(
                Pair(37.7749, -122.4194),
                Pair(37.68, -122.46),
                Pair(37.63, -122.45),
                Pair(37.52, -122.33),
                Pair(37.43, -122.21),
                Pair(37.32, -122.03),
                Pair(37.33, -121.89)
            )
            val i280Path = androidx.compose.ui.graphics.Path().apply {
                val f = getOffset(i280Points[0].first, i280Points[0].second)
                moveTo(f.x, f.y)
                for (i in 1 until i280Points.size) {
                    val pt = getOffset(i280Points[i].first, i280Points[i].second)
                    lineTo(pt.x, pt.y)
                }
            }
            drawPath(i280Path, color = highwayColor, style = Stroke(width = hwyStroke))

            // I-880 East Bay highway path
            val i880Points = listOf(
                Pair(37.80, -122.27),
                Pair(37.75, -122.20),
                Pair(37.66, -122.08),
                Pair(37.54, -121.98),
                Pair(37.36, -121.92),
                Pair(37.33, -121.89)
            )
            val i880Path = androidx.compose.ui.graphics.Path().apply {
                val f = getOffset(i880Points[0].first, i880Points[0].second)
                moveTo(f.x, f.y)
                for (i in 1 until i880Points.size) {
                    val pt = getOffset(i880Points[i].first, i880Points[i].second)
                    lineTo(pt.x, pt.y)
                }
            }
            drawPath(i880Path, color = highwayColor, style = Stroke(width = hwyStroke))

            // Local Street network mock grids (SF Downtown, Oakland, San Jose)
            for (i in 0..5) {
                val latOffset = i * 0.015
                val road1 = androidx.compose.ui.graphics.Path().apply {
                    val start = getOffset(37.75 + latOffset, -122.50)
                    val end = getOffset(37.75 + latOffset, -122.38)
                    moveTo(start.x, start.y)
                    lineTo(end.x, end.y)
                }
                drawPath(road1, color = localRoadColor, style = Stroke(width = localRoadStroke))

                val lngOffset = i * 0.02
                val road2 = androidx.compose.ui.graphics.Path().apply {
                    val start = getOffset(37.74, -122.48 + lngOffset)
                    val end = getOffset(37.80, -122.48 + lngOffset)
                    moveTo(start.x, start.y)
                    lineTo(end.x, end.y)
                }
                drawPath(road2, color = localRoadColor, style = Stroke(width = localRoadStroke))
            }

            // --- DRAW BRIDGES ---
            // Golden Gate Bridge (Red)
            val ggbStart = getOffset(37.81, -122.478)
            val ggbEnd = getOffset(37.83, -122.479)
            drawLine(
                color = Color(0xFFE05638), // Golden Gate Red
                start = ggbStart,
                end = ggbEnd,
                strokeWidth = 6f * zoomLevel
            )

            // SF-Oakland Bay Bridge
            val sfoStart = getOffset(37.79, -122.388)
            val sfoEnd = getOffset(37.82, -122.31)
            drawLine(
                color = bridgeColor,
                start = sfoStart,
                end = sfoEnd,
                strokeWidth = 5f * zoomLevel
            )

            // San Mateo-Hayward Bridge (SR-92)
            val smStart = getOffset(37.575, -122.27)
            val smEnd = getOffset(37.625, -122.12)
            drawLine(
                color = bridgeColor,
                start = smStart,
                end = smEnd,
                strokeWidth = 5f * zoomLevel
            )

            // Dumbarton Bridge
            val dbStart = getOffset(37.48, -122.12)
            val dbEnd = getOffset(37.50, -122.01)
            drawLine(
                color = bridgeColor,
                start = dbStart,
                end = dbEnd,
                strokeWidth = 4f * zoomLevel
            )

            // --- DRAW CITY TEXT LABELS ---
            val textPaint = android.graphics.Paint().apply {
                color = textColor.toArgb()
                textSize = (11f * zoomLevel).coerceIn(10f, 22f)
                isFakeBoldText = true
                isAntiAlias = true
            }
            val outlinePaint = android.graphics.Paint().apply {
                color = textShadowColor.toArgb()
                textSize = (11f * zoomLevel).coerceIn(10f, 22f)
                isFakeBoldText = true
                isAntiAlias = true
                style = android.graphics.Paint.Style.STROKE
                strokeWidth = 4f
            }

            fun drawCityLabel(text: String, lat: Double, lng: Double) {
                val o = getOffset(lat, lng)
                drawContext.canvas.nativeCanvas.drawText(text, o.x, o.y, outlinePaint)
                drawContext.canvas.nativeCanvas.drawText(text, o.x, o.y, textPaint)
            }

            drawCityLabel("San Francisco", 37.77, -122.44)
            drawCityLabel("Oakland", 37.80, -122.27)
            drawCityLabel("Berkeley", 37.87, -122.27)
            drawCityLabel("San Bruno", 37.62, -122.43)
            drawCityLabel("San Mateo", 37.56, -122.32)
            drawCityLabel("Redwood City", 37.48, -122.23)
            drawCityLabel("Palo Alto", 37.44, -122.14)
            drawCityLabel("Mountain View", 37.39, -122.08)
            drawCityLabel("San Jose", 37.33, -121.89)

            // --- DRAW GOOGLE OFFICES PINS & INFO WINDOW ---
            val googleOffices = listOf(
                Triple("SF Google Office", 37.79, -122.39),
                Triple("San Bruno Office", 37.625, -122.415),
                Triple("Mountain View (Googleplex)", 37.422, -122.084)
            )

            for (office in googleOffices) {
                val oPos = getOffset(office.second, office.third)
                // Draw Google Marker (Red Pin with white dot)
                drawCircle(
                    color = Color(0xFFEA4335), // Google Red
                    radius = 8f * zoomLevel,
                    center = oPos
                )
                drawCircle(
                    color = Color.White,
                    radius = 3.5f * zoomLevel,
                    center = oPos
                )
                // Small text label above pin
                val officeLabelPaint = android.graphics.Paint().apply {
                    color = (if (isDark) Color(0xFFFCA5A5) else Color(0xFFB91C1C)).toArgb()
                    textSize = (8f * zoomLevel).coerceIn(8f, 16f)
                    isFakeBoldText = true
                    isAntiAlias = true
                }
                drawContext.canvas.nativeCanvas.drawText(
                    office.first,
                    oPos.x - 30f * zoomLevel,
                    oPos.y - 12f * zoomLevel,
                    officeLabelPaint
                )
            }

            // Draw Mountain View info bubble (replica of the attached image!)
            val mvOffset = getOffset(37.422, -122.084)
            val bubbleWidth = 120f * zoomLevel
            val bubbleHeight = 44f * zoomLevel
            val bubbleLeft = mvOffset.x - bubbleWidth / 2f
            val bubbleTop = mvOffset.y - 64f * zoomLevel

            // Draw bubble background with soft shadow
            drawRoundRect(
                color = if (isDark) Color(0xFF1F2937) else Color(0xFFFFFFFF),
                topLeft = Offset(bubbleLeft, bubbleTop),
                size = Size(bubbleWidth, bubbleHeight),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(6.dp.toPx(), 6.dp.toPx())
            )
            drawRoundRect(
                color = if (isDark) Color(0xFF4B5563) else Color(0xFFD1D5DB),
                topLeft = Offset(bubbleLeft, bubbleTop),
                size = Size(bubbleWidth, bubbleHeight),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                style = Stroke(width = 1.5.dp.toPx())
            )
            
            // Draw text lines inside bubble
            drawContext.canvas.nativeCanvas.drawText(
                "Mountain View",
                bubbleLeft + 8f * zoomLevel,
                bubbleTop + 16f * zoomLevel,
                android.graphics.Paint().apply {
                    color = (if (isDark) Color.White else Color.Black).toArgb()
                    textSize = (7f * zoomLevel).coerceIn(7f, 14f)
                    isFakeBoldText = true
                    isAntiAlias = true
                }
            )
            drawContext.canvas.nativeCanvas.drawText(
                "1600 Amphitheatre Pkwy",
                bubbleLeft + 8f * zoomLevel,
                bubbleTop + 30f * zoomLevel,
                android.graphics.Paint().apply {
                    color = (if (isDark) Color(0xFF9CA3AF) else Color(0xFF4B5563)).toArgb()
                    textSize = (6f * zoomLevel).coerceIn(6f, 12f)
                    isAntiAlias = true
                }
            )

            // --- DRAW COMMUNITY ISSUE PINS ---
            for (issue in issues) {
                val oPos = getOffset(issue.latitude, issue.longitude)

                // Skip drawing pins outside canvas limits to save computations
                if (oPos.x < 0 || oPos.x > width || oPos.y < 0 || oPos.y > height) continue

                // Color based on category
                val pinColor = when (issue.category) {
                    "Roads" -> Color(0xFFF59E0B) // Amber
                    "Water" -> Color(0xFF0EA5E9) // Sky Blue
                    "Waste" -> Color(0xFFEF4444) // Red
                    "Streetlights" -> Color(0xFFEAB308) // Yellow
                    else -> CivicTealPrimary // Teal
                }

                // If selected, draw an active pulse ring
                if (selectedIssueOnMap?.id == issue.id) {
                    drawCircle(
                        color = pinColor.copy(alpha = 0.3f),
                        radius = 20f * zoomLevel,
                        center = oPos
                    )
                }

                // Draw solid marker circle
                drawCircle(
                    color = pinColor,
                    radius = 9f * zoomLevel,
                    center = oPos
                )
                // Inner white core dot
                drawCircle(
                    color = Color.White,
                    radius = 4f * zoomLevel,
                    center = oPos
                )
            }
        }

        // Overlay instructions
        Card(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)
            ),
            elevation = CardDefaults.cardElevation(4.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = "Radar Info",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Drag to pan. Pinch to zoom. Tap pins to select.",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        // Floating Zoom controls
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FloatingActionButton(
                onClick = { zoomLevel = (zoomLevel * 1.3f).coerceAtMost(4.0f) },
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(44.dp).testTag("zoom_in_button")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Zoom In")
            }

            FloatingActionButton(
                onClick = { zoomLevel = (zoomLevel / 1.3f).coerceAtLeast(0.4f) },
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(44.dp).testTag("zoom_out_button")
            ) {
                Icon(Icons.Default.Remove, contentDescription = "Zoom Out")
            }

            FloatingActionButton(
                onClick = {
                    panOffset = Offset.Zero
                    zoomLevel = 1.0f
                },
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(44.dp).testTag("recenter_button")
            ) {
                Icon(Icons.Default.MyLocation, contentDescription = "Recenter")
            }
        }

        // Active issue selection detail card at bottom
        AnimatedVisibility(
            visible = selectedIssueOnMap != null,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .fillMaxWidth()
        ) {
            selectedIssueOnMap?.let { issue ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("map_issue_card"),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(8.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            // Category Badge
                            SuggestionChip(
                                onClick = {},
                                label = { Text(issue.category) },
                                colors = SuggestionChipDefaults.suggestionChipColors(
                                    labelColor = MaterialTheme.colorScheme.primary
                                )
                            )

                            // Status Pill
                            val statusColor = when (issue.status) {
                                "Resolved" -> CivicSuccessGreen
                                "In Progress" -> CivicWarningYellow
                                "Verified" -> CivicTealSecondary
                                else -> MaterialTheme.colorScheme.outline
                            }
                            Card(
                                colors = CardDefaults.cardColors(containerColor = statusColor.copy(alpha = 0.15f)),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = issue.status,
                                    color = statusColor,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = issue.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = issue.address,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(6.dp))
                        val dist = calculateDistanceInMeters(userLatitude, userLongitude, issue.latitude, issue.longitude)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.LocationSearching, contentDescription = null, tint = CivicCoralAccent, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Proximity: ${if (dist < 1000) "$dist meters" else String.format("%.1f km", dist / 1000f)} away",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = CivicCoralAccent
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.ThumbUp,
                                    contentDescription = "Upvotes",
                                    tint = CivicTealPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "${issue.upvotes} validations",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }

                            Button(
                                onClick = { onIssueSelected(issue) },
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                            ) {
                                Text("View Report")
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(Icons.Default.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun calculateDistanceInMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Int {
    val theta = lon1 - lon2
    var dist = Math.sin(Math.toRadians(lat1)) * Math.sin(Math.toRadians(lat2)) +
            Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) * Math.cos(Math.toRadians(theta))
    dist = Math.acos(dist)
    dist = Math.toDegrees(dist)
    val miles = dist * 60 * 1.1515
    return (miles * 1609.344).toInt()
}
