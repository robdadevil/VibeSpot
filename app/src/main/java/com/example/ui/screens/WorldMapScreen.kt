package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddLocationAlt
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Nightlife
import androidx.compose.material.icons.rounded.Park
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.data.AvatarAppearance
import com.example.data.GeoPointState
import com.example.data.HubCategory
import com.example.data.LocationHelper
import com.example.data.SocialHub
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.ui.components.AvatarFigure
import com.example.ui.components.CoinCounterPill
import com.example.ui.components.GlassHudPill
import com.example.ui.components.LevelBadgePill
import com.example.ui.components.OnlineDot
import com.example.ui.components.hubAccentColor
import com.example.ui.components.hubBackdropRes
import com.example.ui.theme.DeepIndigo
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.MidnightVoid
import com.example.ui.theme.NeonCoral
import com.example.ui.theme.SolarGold
import com.example.ui.theme.SurfaceGlass
import com.example.ui.theme.SurfaceIndigo
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorldMapScreen(
    profile: UserProfile?,
    hubsState: UiState<List<SocialHub>>,
    geoState: GeoPointState,
    onUpdateLocation: (Double, Double, Boolean, String) -> Unit,
    onEnterHub: (SocialHub) -> Unit,
    onCreateHub: (String, String, HubCategory, String, (String) -> Unit) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedHub by remember { mutableStateOf<SocialHub?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var mapZoom by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants.values.any { it }
        if (granted) {
            scope.launch {
                val loc = LocationHelper.fetchCurrentLocation(context)
                if (loc != null) {
                    onUpdateLocation(loc.latitude, loc.longitude, true, "Near You")
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        if (LocationHelper.hasLocationPermission(context)) {
            val loc = LocationHelper.fetchCurrentLocation(context)
            if (loc != null) {
                onUpdateLocation(loc.latitude, loc.longitude, true, "Near You")
            }
        }
    }

    val hubs = (hubsState as? UiState.Success)?.data.orEmpty()
    val infinite = rememberInfiniteTransition(label = "radar")
    val sweepAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sweep"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightVoid)
    ) {
        // Interactive stylized real-world radar map
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        mapZoom = (mapZoom * zoom).coerceIn(0.75f, 1.85f)
                        panOffset = Offset(
                            (panOffset.x + pan.x).coerceIn(-220f, 220f),
                            (panOffset.y + pan.y).coerceIn(-220f, 220f)
                        )
                    }
                }
        ) {
            val widthPx = constraints.maxWidth.toFloat()
            val heightPx = constraints.maxHeight.toFloat()
            val centerX = widthPx / 2f + panOffset.x
            val centerY = heightPx * 0.46f + panOffset.y

            // Map Grid, Parks, Water, Roads & Radar Sweep
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF1A2249), Color(0xFF0E132B), MidnightVoid),
                        center = Offset(centerX, centerY),
                        radius = size.maxDimension * 0.72f
                    )
                )

                // Stylized river curve
                val river = Path().apply {
                    moveTo(0f, centerY - 260f * mapZoom)
                    cubicTo(
                        size.width * 0.3f, centerY - 190f * mapZoom,
                        size.width * 0.55f, centerY + 40f * mapZoom,
                        size.width, centerY + 210f * mapZoom
                    )
                }
                drawPath(river, color = Color(0xFF132D52), style = Stroke(width = 48f * mapZoom))
                drawPath(river, color = Color(0xFF1D4F7A).copy(alpha = 0.5f), style = Stroke(width = 18f * mapZoom))

                // City road grid lines
                val gridStep = 110f * mapZoom
                val gridColor = Color(0xFF283363).copy(alpha = 0.65f)
                var x = (centerX % gridStep)
                while (x < size.width) {
                    drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 2f)
                    x += gridStep
                }
                var y = (centerY % gridStep)
                while (y < size.height) {
                    drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 2f)
                    y += gridStep
                }

                // Glowing radar rings
                val radii = listOf(120f, 230f, 340f)
                radii.forEachIndexed { idx, r ->
                    val scaled = r * mapZoom
                    drawCircle(
                        color = ElectricCyan.copy(alpha = 0.24f - idx * 0.05f),
                        radius = scaled,
                        center = Offset(centerX, centerY),
                        style = Stroke(width = if (idx == 0) 2.5f else 1.5f)
                    )
                }

                // Radar sweep cone
                rotate(degrees = sweepAngle, pivot = Offset(centerX, centerY)) {
                    drawArc(
                        brush = Brush.sweepGradient(
                            colors = listOf(
                                Color.Transparent,
                                ElectricCyan.copy(alpha = 0.20f),
                                Color.Transparent
                            ),
                            center = Offset(centerX, centerY)
                        ),
                        startAngle = 0f,
                        sweepAngle = 60f,
                        useCenter = true,
                        topLeft = Offset(centerX - 340f * mapZoom, centerY - 340f * mapZoom),
                        size = androidx.compose.ui.geometry.Size(680f * mapZoom, 680f * mapZoom)
                    )
                }
            }

            // Player avatar anchored at center of the radar
            Column(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (centerX - 50.dp.toPx()).roundToInt(),
                            (centerY - 78.dp.toPx()).roundToInt()
                        )
                    },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                AvatarFigure(
                    appearance = profile?.toAppearance() ?: AvatarAppearance(),
                    size = 100.dp,
                    showPedestal = true
                )
                Surface(
                    color = ElectricCyan,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.offset(y = (-8).dp)
                ) {
                    Text(
                        text = profile?.displayName?.take(12) ?: "You",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }

            // Real-world Hub Pins placed relative to player coordinates (or radial spread if far)
            hubs.forEachIndexed { idx, hub ->
                val distMeters = LocationHelper.distanceMeters(
                    geoState.latitude, geoState.longitude, hub.latitude, hub.longitude
                )
                val (dx, dy) = if (distMeters < 2000.0 && distMeters > 15.0) {
                    val scale = 0.55f * mapZoom
                    val east = (hub.longitude - geoState.longitude) * 111320.0 * cos(Math.toRadians(geoState.latitude))
                    val north = (hub.latitude - geoState.latitude) * 110540.0
                    Pair(
                        (east * scale).toFloat().coerceIn(-widthPx * 0.39f, widthPx * 0.39f),
                        (-north * scale).toFloat().coerceIn(-heightPx * 0.25f, heightPx * 0.25f)
                    )
                } else {
                    val angle = ((idx * (360.0 / hubs.size.coerceAtLeast(1))) + 25.0) * PI / 180.0
                    val r = (135f + (idx % 2) * 85f) * mapZoom
                    Pair((cos(angle) * r).toFloat(), (sin(angle) * r * 0.78f).toFloat())
                }

                HubMapPin(
                    hub = hub,
                    modifier = Modifier.offset {
                        IntOffset(
                            (centerX + dx - 30.dp.toPx()).roundToInt(),
                            (centerY + dy - 64.dp.toPx()).roundToInt()
                        )
                    },
                    onClick = { selectedHub = hub }
                )
            }
        }

        // Top Floating HUD
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LevelBadgePill(level = profile?.level ?: 1L)
                    CoinCounterPill(coins = profile?.coins ?: 250L)
                }

                // GPS Status Pill
                GlassHudPill(
                    borderColor = if (geoState.hasGpsFix) ElectricCyan.copy(alpha = 0.6f) else SolarGold.copy(alpha = 0.6f),
                    modifier = Modifier
                        .clickable {
                            if (LocationHelper.hasLocationPermission(context)) {
                                panOffset = Offset.Zero
                                mapZoom = 1f
                                scope.launch {
                                    val loc = LocationHelper.fetchCurrentLocation(context)
                                    if (loc != null) {
                                        onUpdateLocation(loc.latitude, loc.longitude, true, "Near You")
                                    }
                                }
                            } else {
                                permissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    )
                                )
                            }
                        }
                        .testTag("gps_status_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = if (geoState.hasGpsFix) Icons.Rounded.GpsFixed else Icons.Rounded.MyLocation,
                            contentDescription = "GPS status",
                            tint = if (geoState.hasGpsFix) ElectricCyan else SolarGold,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (geoState.hasGpsFix) "Live GPS" else "Enable GPS",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // Floating Drop Spot button
        FloatingActionButton(
            onClick = { showCreateDialog = true },
            containerColor = NeonCoral,
            contentColor = Color.White,
            shape = CircleShape,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 152.dp)
                .testTag("create_spot_fab")
        ) {
            Icon(
                imageVector = Icons.Rounded.AddLocationAlt,
                contentDescription = "Drop a new hangout spot"
            )
        }

        // Bottom Nearby Spots Carousel
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OnlineDot(color = ElectricCyan)
                Text(
                    text = if (hubs.isEmpty()) "Scanning nearby 3D spaces…" else "${hubs.size} Live 3D Hubs Nearby",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(hubs, key = { it.id }) { hub ->
                    NearbyHubCard(
                        hub = hub,
                        distanceLabel = LocationHelper.formatDistance(
                            LocationHelper.distanceMeters(
                                geoState.latitude, geoState.longitude, hub.latitude, hub.longitude
                            )
                        ),
                        onClick = { selectedHub = hub }
                    )
                }
            }
        }
    }

    // Hub Preview Bottom Sheet
    val sheetHub = selectedHub
    if (sheetHub != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { selectedHub = null },
            sheetState = sheetState,
            containerColor = DeepIndigo
        ) {
            HubPreviewSheetContent(
                hub = sheetHub,
                distanceLabel = LocationHelper.formatDistance(
                    LocationHelper.distanceMeters(
                        geoState.latitude, geoState.longitude, sheetHub.latitude, sheetHub.longitude
                    )
                ),
                onEnter = {
                    val toEnter = sheetHub
                    selectedHub = null
                    onEnterHub(toEnter)
                }
            )
        }
    }

    // Drop Spot Dialog
    if (showCreateDialog) {
        CreateHubDialog(
            cityLabel = geoState.areaLabel,
            onDismiss = { showCreateDialog = false },
            onSubmit = { name, desc, cat, vibe ->
                showCreateDialog = false
                onCreateHub(name, desc, cat, vibe) { _ -> }
            }
        )
    }
}

@Composable
private fun HubMapPin(
    hub: SocialHub,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val category = hub.hubCategory()
    val accent = hubAccentColor(category)
    val icon = when (category) {
        HubCategory.ROOFTOP -> Icons.Rounded.Nightlife
        HubCategory.PARK -> Icons.Rounded.Park
        HubCategory.BOARDWALK -> Icons.Rounded.SportsEsports
    }

    Column(
        modifier = modifier
            .clickable(onClick = onClick)
            .testTag("hub_pin_${hub.id}"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            color = SurfaceIndigo,
            shape = CircleShape,
            border = BorderStroke(2.dp, accent),
            shadowElevation = 8.dp,
            modifier = Modifier.size(48.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = hub.name,
                    tint = accent,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        Surface(
            color = MidnightVoid.copy(alpha = 0.88f),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.padding(top = 3.dp)
        ) {
            Text(
                text = hub.name.split(" ").first(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
private fun NearbyHubCard(
    hub: SocialHub,
    distanceLabel: String,
    onClick: () -> Unit
) {
    val accent = hubAccentColor(hub.hubCategory())
    Surface(
        modifier = Modifier
            .width(220.dp)
            .height(104.dp)
            .clickable(onClick = onClick)
            .testTag("nearby_hub_card_${hub.id}"),
        shape = RoundedCornerShape(18.dp),
        color = SurfaceGlass,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
    ) {
        Row(modifier = Modifier.fillMaxSize()) {
            Image(
                painter = painterResource(id = hubBackdropRes(hub.hubCategory())),
                contentDescription = hub.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .width(82.dp)
                    .fillMaxSize()
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(10.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = hub.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = hub.vibeTag,
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        maxLines = 1
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LocationOn,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = distanceLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun HubPreviewSheetContent(
    hub: SocialHub,
    distanceLabel: String,
    onEnter: () -> Unit
) {
    val accent = hubAccentColor(hub.hubCategory())
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(170.dp)
                .clip(RoundedCornerShape(20.dp))
        ) {
            Image(
                painter = painterResource(id = hubBackdropRes(hub.hubCategory())),
                contentDescription = hub.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Surface(
                color = MidnightVoid.copy(alpha = 0.8f),
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp)
            ) {
                Text(
                    text = hub.vibeTag,
                    style = MaterialTheme.typography.labelLarge,
                    color = accent,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = hub.name,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = hub.description,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            GlassHudPill(borderColor = ElectricCyan.copy(alpha = 0.45f)) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Rounded.LocationOn, null, tint = ElectricCyan, modifier = Modifier.size(16.dp))
                    Text(distanceLabel, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
                }
            }
            GlassHudPill(borderColor = SolarGold.copy(alpha = 0.45f)) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Rounded.Groups, null, tint = SolarGold, modifier = Modifier.size(16.dp))
                    Text("${hub.visitCount} check-ins", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
                }
            }
        }

        Text(
            text = "First visit bonus: +50 Vibe Coins & +40 XP",
            style = MaterialTheme.typography.labelLarge,
            color = SolarGold
        )

        Button(
            onClick = onEnter,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("enter_hub_button"),
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = accent,
                contentColor = MidnightVoid
            )
        ) {
            Text(
                text = "Enter 3D Space",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun CreateHubDialog(
    cityLabel: String,
    onDismiss: () -> Unit,
    onSubmit: (String, String, HubCategory, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var vibeTag by remember { mutableStateOf("Chill Hangout") }
    var selectedCategory by remember { mutableStateOf(HubCategory.ROOFTOP) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DeepIndigo,
        title = {
            Text(
                text = "Drop a 3D Spot",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Pinned at $cityLabel",
                    style = MaterialTheme.typography.labelMedium,
                    color = ElectricCyan
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 40) name = it },
                    label = { Text("Spot name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { if (it.length <= 160) description = it },
                    label = { Text("Description") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = vibeTag,
                    onValueChange = { if (it.length <= 24) vibeTag = it },
                    label = { Text("Vibe tag") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    HubCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = {
                                Text(
                                    text = when (cat) {
                                        HubCategory.ROOFTOP -> "Rooftop"
                                        HubCategory.PARK -> "Park"
                                        HubCategory.BOARDWALK -> "Pier"
                                    },
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(name, description, selectedCategory, vibeTag) },
                enabled = name.trim().length >= 2,
                colors = ButtonDefaults.buttonColors(containerColor = NeonCoral, contentColor = Color.White)
            ) {
                Text("Create Spot")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
