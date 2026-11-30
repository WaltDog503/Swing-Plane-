package com.example.ui.range

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.SportsGolf
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.BuildConfig
import com.example.R
import com.example.data.GpsFix
import com.example.data.LocationAndCoursesRepository
import com.example.model.GolfClub
import com.example.model.RangeShot
import com.example.model.ShotShape
import com.example.model.ShotTrackingMethod
import com.example.ui.theme.FairwayEmerald
import com.example.ui.theme.LaserCyan
import com.example.ui.theme.PineBorder
import com.example.ui.theme.PineObsidian
import com.example.ui.theme.PineSurfaceElevated
import com.example.ui.theme.SignalCrimson
import com.example.ui.theme.TelemetryTextStyle
import com.example.ui.theme.TourGold
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapType
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.Polyline
import com.google.maps.android.compose.rememberCameraPositionState
import kotlin.math.abs
import kotlin.math.roundToInt

data class RangeTrackerUiState(
    val activeRangeName: String = "Driving Range Bay",
    val liveGps: GpsFix? = null,
    val liveCompassDeg: Float? = null,
    val teeAnchor: GpsFix? = null,
    val targetBearingDeg: Double? = null,
    val selectedClub: GolfClub = GolfClub.IRON_7,
    val selectedShape: ShotShape = ShotShape.STRAIGHT,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
)

private enum class RangeVisualMode { RADAR_SCOPE, SATELLITE_MAP }

@Composable
fun RangeTrackerScreen(
    state: RangeTrackerUiState,
    shots: List<RangeShot>,
    onStartSensors: (hasLocationPermission: Boolean) -> Unit,
    onStopSensors: () -> Unit,
    onLockTeeHere: () -> Unit,
    onLockTargetCompass: () -> Unit,
    onSelectClub: (GolfClub) -> Unit,
    onSelectShape: (ShotShape) -> Unit,
    onLogShotFromMapTap: (landingLat: Double, landingLng: Double) -> Unit,
    onLogShotAtCurrentGps: () -> Unit,
    onDeleteShot: (String) -> Unit,
) {
    val context = LocalContext.current
    val hasValidMapsKey = remember {
        val key = BuildConfig.MAPS_API_KEY
        key.isNotBlank() && key != "YOUR_GOOGLE_MAPS_API_KEY"
    }

    var hasLocationPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        hasLocationPermission = granted
        onStartSensors(granted)
    }

    DisposableEffect(hasLocationPermission) {
        onStartSensors(hasLocationPermission)
        onDispose { onStopSensors() }
    }

    var visualMode by remember {
        mutableStateOf(if (hasValidMapsKey) RangeVisualMode.SATELLITE_MAP else RangeVisualMode.RADAR_SCOPE)
    }

    val clubShots = remember(shots, state.selectedClub) {
        shots.filter { it.club == state.selectedClub }
    }
    val avgYards = remember(clubShots) {
        if (clubShots.isEmpty()) 0.0 else clubShots.map { it.distanceYards }.average()
    }
    val maxYards = remember(clubShots) {
        clubShots.maxOfOrNull { it.distanceYards } ?: 0.0
    }
    val avgOffline = remember(clubShots) {
        if (clubShots.isEmpty()) 0.0 else clubShots.map { it.offlineYards }.average()
    }

    val liveDistanceFromTeeYards = remember(state.teeAnchor, state.liveGps) {
        val tee = state.teeAnchor
        val gps = state.liveGps
        if (tee != null && gps != null) {
            LocationAndCoursesRepository.computeShotMetrics(
                tee.latitude,
                tee.longitude,
                gps.latitude,
                gps.longitude,
                state.targetBearingDeg,
            ).distanceYards
        } else {
            null
        }
    }

    val mapCenter = remember(state.teeAnchor, state.liveGps) {
        state.teeAnchor?.let { LatLng(it.latitude, it.longitude) }
            ?: state.liveGps?.let { LatLng(it.latitude, it.longitude) }
            ?: LatLng(36.5683, -121.9506)
    }

    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(mapCenter, 17f)
    }

    LaunchedEffect(state.teeAnchor?.latitude, state.teeAnchor?.longitude) {
        val tee = state.teeAnchor ?: return@LaunchedEffect
        if (hasValidMapsKey) {
            cameraPositionState.animate(
                CameraUpdateFactory.newLatLngZoom(LatLng(tee.latitude, tee.longitude), 17.5f),
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PineObsidian)
            .statusBarsPadding(),
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.tab_shot_tracker),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = state.activeRangeName,
                    style = MaterialTheme.typography.bodySmall,
                    color = FairwayEmerald,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // Live GPS & Compass Telemetry Pill
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = PineSurfaceElevated,
                border = BorderStroke(
                    1.dp,
                    if (state.liveGps != null) FairwayEmerald.copy(alpha = 0.6f) else PineBorder,
                ),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.GpsFixed,
                        contentDescription = null,
                        tint = if (state.liveGps != null) FairwayEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = state.liveGps?.let { "±${"%.0f".format(it.accuracyMeters)}m" } ?: "NO GPS",
                        style = TelemetryTextStyle,
                        color = if (state.liveGps != null) FairwayEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    state.liveCompassDeg?.let { deg ->
                        Text(
                            text = "${deg.roundToInt()}°",
                            style = TelemetryTextStyle,
                            color = LaserCyan,
                        )
                    }
                }
            }
        }

        // Scrollable Body
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Permission Banner if missing
            if (!hasLocationPermission) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = PineSurfaceElevated,
                        border = BorderStroke(1.dp, FairwayEmerald.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(Icons.Filled.MyLocation, contentDescription = null, tint = FairwayEmerald)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Enable GPS for Range Shot Tracking",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "Uses live Android GPS & compass heading to measure exact geodesic carry distance and dispersion.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Button(
                                onClick = {
                                    locationPermissionLauncher.launch(
                                        arrayOf(
                                            Manifest.permission.ACCESS_FINE_LOCATION,
                                            Manifest.permission.ACCESS_COARSE_LOCATION,
                                        ),
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = FairwayEmerald,
                                    contentColor = PineObsidian,
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier.testTag("tracker_grant_gps_button"),
                            ) {
                                Text("Enable", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Hardware accuracy & radar note
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = PineSurfaceElevated.copy(alpha = 0.7f),
                    border = BorderStroke(1.dp, PineBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Info,
                            contentDescription = null,
                            tint = LaserCyan,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Phones lack built-in Doppler radar hardware — track real geodesic yardage by locking your GPS tee bay and tapping ball landing on Satellite Map or walking to your ball with Live GPS.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Visual Mode Switcher: Satellite Range Map vs Polar Radar Scope
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = visualMode == RangeVisualMode.SATELLITE_MAP,
                        onClick = { visualMode = RangeVisualMode.SATELLITE_MAP },
                        leadingIcon = {
                            Icon(Icons.Filled.Map, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = { Text("GPS Satellite Map") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("range_mode_satellite"),
                    )
                    FilterChip(
                        selected = visualMode == RangeVisualMode.RADAR_SCOPE,
                        onClick = { visualMode = RangeVisualMode.RADAR_SCOPE },
                        leadingIcon = {
                            Icon(Icons.Filled.Radar, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = { Text("Dispersion Radar") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("range_mode_radar"),
                    )
                }
            }

            // Interactive Viewport (Satellite Map OR Polar Range Dispersion Radar)
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(270.dp)
                        .clip(RoundedCornerShape(20.dp)),
                ) {
                    if (visualMode == RangeVisualMode.SATELLITE_MAP && hasValidMapsKey) {
                        GoogleMap(
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("range_satellite_map"),
                            cameraPositionState = cameraPositionState,
                            properties = MapProperties(
                                mapType = MapType.HYBRID,
                                isMyLocationEnabled = hasLocationPermission,
                            ),
                            uiSettings = MapUiSettings(
                                zoomControlsEnabled = true,
                                compassEnabled = true,
                            ),
                            onMapClick = { latLng ->
                                onLogShotFromMapTap(latLng.latitude, latLng.longitude)
                            },
                        ) {
                            state.teeAnchor?.let { tee ->
                                val teeLatLng = LatLng(tee.latitude, tee.longitude)
                                Marker(
                                    state = MarkerState(position = teeLatLng),
                                    title = "Tee Bay (GPS Locked)",
                                    icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_GREEN),
                                )
                                state.targetBearingDeg?.let { bearing ->
                                    val (tLat, tLng) = LocationAndCoursesRepository.destinationPoint(
                                        tee.latitude,
                                        tee.longitude,
                                        bearing,
                                        250.0,
                                    )
                                    Polyline(
                                        points = listOf(teeLatLng, LatLng(tLat, tLng)),
                                        color = LaserCyan.copy(alpha = 0.75f),
                                        width = 5f,
                                    )
                                }
                            }

                            shots.take(25).forEach { shot ->
                                val teePt = LatLng(shot.teeLat, shot.teeLng)
                                val landPt = LatLng(shot.landingLat, shot.landingLng)
                                Polyline(
                                    points = listOf(teePt, landPt),
                                    color = if (shot.club == state.selectedClub) FairwayEmerald else TourGold.copy(alpha = 0.65f),
                                    width = if (shot.club == state.selectedClub) 7f else 4f,
                                )
                                Marker(
                                    state = MarkerState(position = landPt),
                                    title = "${shot.club.shortCode} · ${shot.distanceYards.roundToInt()} yds",
                                    snippet = formatOffline(shot.offlineYards),
                                    icon = BitmapDescriptorFactory.defaultMarker(
                                        if (shot.club == state.selectedClub) BitmapDescriptorFactory.HUE_YELLOW
                                        else BitmapDescriptorFactory.HUE_AZURE,
                                    ),
                                )
                            }
                        }

                        // Map instruction pill
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = PineObsidian.copy(alpha = 0.82f),
                            border = BorderStroke(1.dp, FairwayEmerald.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(10.dp),
                        ) {
                            Text(
                                text = if (state.teeAnchor != null) {
                                    "TAP BALL LANDING ON RANGE TO LOG SHOT"
                                } else {
                                    "LOCK TEE BAY GPS FIRST"
                                },
                                style = TelemetryTextStyle,
                                color = if (state.teeAnchor != null) FairwayEmerald else TourGold,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                            )
                        }
                    } else {
                        RangeDispersionRadarScope(
                            shots = shots,
                            selectedClub = state.selectedClub,
                            avgYards = avgYards,
                            targetBearingDeg = state.targetBearingDeg,
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("range_radar_scope"),
                        )
                    }
                }
            }

            // Tee Lock & Live GPS Shot Capture Controls
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = PineSurfaceElevated,
                    border = BorderStroke(1.dp, PineBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = {
                                    if (hasLocationPermission) {
                                        onLockTeeHere()
                                    } else {
                                        locationPermissionLauncher.launch(
                                            arrayOf(
                                                Manifest.permission.ACCESS_FINE_LOCATION,
                                                Manifest.permission.ACCESS_COARSE_LOCATION,
                                            ),
                                        )
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (state.teeAnchor != null) FairwayEmerald else TourGold,
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("lock_tee_gps_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.GpsFixed,
                                    contentDescription = null,
                                    tint = if (state.teeAnchor != null) FairwayEmerald else TourGold,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (state.teeAnchor != null) "Re-Lock Tee GPS" else "1. Lock Tee GPS",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }

                            OutlinedButton(
                                onClick = onLockTargetCompass,
                                enabled = state.liveCompassDeg != null,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, LaserCyan.copy(alpha = 0.6f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("lock_target_compass_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Explore,
                                    contentDescription = null,
                                    tint = LaserCyan,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = state.targetBearingDeg?.let { "Aim ${it.roundToInt()}°" } ?: "Set Aim Line",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        Button(
                            onClick = onLogShotAtCurrentGps,
                            enabled = state.teeAnchor != null && state.liveGps != null,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = FairwayEmerald,
                                contentColor = PineObsidian,
                            ),
                            contentPadding = PaddingValues(vertical = 12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("mark_ball_live_gps_button"),
                        ) {
                            Icon(Icons.Filled.Flag, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = liveDistanceFromTeeYards?.let {
                                    "Log Walk-to-Ball GPS (${it.roundToInt()} yds from Tee)"
                                } ?: "Mark Ball Landing at Current GPS",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            )
                        }

                        if (!state.statusMessage.isNullOrBlank()) {
                            Text(
                                text = state.statusMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = FairwayEmerald,
                            )
                        }
                        if (!state.errorMessage.isNullOrBlank()) {
                            Text(
                                text = state.errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = SignalCrimson,
                            )
                        }
                    }
                }
            }

            // Club & Shot Shape Selector
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "CLUB & SHOT SHAPE",
                        style = TelemetryTextStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        GolfClub.entries.forEach { club ->
                            FilterChip(
                                selected = state.selectedClub == club,
                                onClick = { onSelectClub(club) },
                                label = { Text(club.shortCode) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                ),
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        ShotShape.entries.forEach { shape ->
                            FilterChip(
                                selected = state.selectedShape == shape,
                                onClick = { onSelectShape(shape) },
                                label = { Text(shape.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                ),
                            )
                        }
                    }
                }
            }

            // Selected Club Telemetry Summary Row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TelemetryStatCard(
                        label = "${state.selectedClub.shortCode} AVG",
                        value = if (clubShots.isNotEmpty()) "${avgYards.roundToInt()}y" else "--",
                        accent = FairwayEmerald,
                        modifier = Modifier.weight(1f),
                    )
                    TelemetryStatCard(
                        label = "LONGEST",
                        value = if (clubShots.isNotEmpty()) "${maxYards.roundToInt()}y" else "--",
                        accent = TourGold,
                        modifier = Modifier.weight(1f),
                    )
                    TelemetryStatCard(
                        label = "AVG DISPERSION",
                        value = if (clubShots.isNotEmpty()) formatOfflineShort(avgOffline) else "--",
                        accent = LaserCyan,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Tracked Shots Log Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Tracked Range Shots",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "${shots.size} logged",
                        style = TelemetryTextStyle,
                        color = LaserCyan,
                    )
                }
            }

            if (shots.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = PineSurfaceElevated,
                        border = BorderStroke(1.dp, PineBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.SportsGolf,
                                contentDescription = null,
                                tint = FairwayEmerald,
                                modifier = Modifier.size(28.dp),
                            )
                            Text(
                                text = "No range shots logged yet",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Lock your Tee GPS, set your compass aim line, then tap landing spots on the Satellite Map or walk to the ball with Live GPS.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                items(shots, key = { it.id }) { shot ->
                    RangeShotRow(
                        shot = shot,
                        onDelete = { onDeleteShot(shot.id) },
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun RangeDispersionRadarScope(
    shots: List<RangeShot>,
    selectedClub: GolfClub,
    avgYards: Double,
    targetBearingDeg: Double?,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color(0xFF06100B),
        border = BorderStroke(1.dp, PineBorder),
        modifier = modifier,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRadarScope(
                    shots = shots,
                    selectedClub = selectedClub,
                    avgYards = avgYards,
                )
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = PineObsidian.copy(alpha = 0.8f),
                border = BorderStroke(1.dp, PineBorder),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp),
            ) {
                Text(
                    text = targetBearingDeg?.let {
                        "DISPERSION RADAR · AIM ${it.roundToInt()}°"
                    } ?: "DISPERSION RADAR · 50–300 YDS",
                    style = TelemetryTextStyle,
                    color = FairwayEmerald,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                )
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = PineObsidian.copy(alpha = 0.8f),
                border = BorderStroke(1.dp, PineBorder),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(10.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(modifier = Modifier.size(8.dp).background(FairwayEmerald, CircleShape))
                    Text(selectedClub.shortCode, style = TelemetryTextStyle, color = FairwayEmerald)
                    Box(modifier = Modifier.size(8.dp).background(TourGold, CircleShape))
                    Text("Other", style = TelemetryTextStyle, color = TourGold)
                }
            }
        }
    }
}

private fun DrawScope.drawRadarScope(
    shots: List<RangeShot>,
    selectedClub: GolfClub,
    avgYards: Double,
) {
    val originX = size.width * 0.5f
    val originY = size.height * 0.90f
    val maxRadiusPx = size.height * 0.80f
    val maxYards = 300f
    val pxPerYard = maxRadiusPx / maxYards

    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFF102A1C), Color(0xFF050C08)),
            center = Offset(originX, originY),
            radius = maxRadiusPx * 1.15f,
        ),
    )

    // Concentric yardage arcs (50, 100, 150, 200, 250, 300 yds)
    val ringColor = Color(0xFF214A34)
    for (yd in listOf(50, 100, 150, 200, 250, 300)) {
        val r = yd * pxPerYard
        drawArc(
            color = ringColor,
            startAngle = 205f,
            sweepAngle = 130f,
            useCenter = false,
            topLeft = Offset(originX - r, originY - r),
            size = Size(r * 2f, r * 2f),
            style = Stroke(width = if (yd % 100 == 0) 2.2f else 1.3f),
        )
    }

    // Center target line + ±25 yd dispersion corridor rails
    drawLine(
        color = FairwayEmerald.copy(alpha = 0.55f),
        start = Offset(originX, originY),
        end = Offset(originX, originY - maxRadiusPx),
        strokeWidth = 2.2f,
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
    )
    val railOffset = 25f * pxPerYard * 2.2f
    drawLine(
        color = LaserCyan.copy(alpha = 0.28f),
        start = Offset(originX - railOffset * 0.3f, originY),
        end = Offset(originX - railOffset, originY - maxRadiusPx),
        strokeWidth = 1.5f,
    )
    drawLine(
        color = LaserCyan.copy(alpha = 0.28f),
        start = Offset(originX + railOffset * 0.3f, originY),
        end = Offset(originX + railOffset, originY - maxRadiusPx),
        strokeWidth = 1.5f,
    )

    // Average carry arc for selected club
    if (avgYards > 1.0) {
        val avgR = (avgYards.toFloat().coerceAtMost(maxYards)) * pxPerYard
        drawArc(
            color = FairwayEmerald.copy(alpha = 0.65f),
            startAngle = 235f,
            sweepAngle = 70f,
            useCenter = false,
            topLeft = Offset(originX - avgR, originY - avgR),
            size = Size(avgR * 2f, avgR * 2f),
            style = Stroke(width = 3f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 6f))),
        )
    }

    // Plotted GPS shots
    shots.take(40).forEach { shot ->
        val distClamped = shot.distanceYards.toFloat().coerceIn(5f, maxYards)
        val offlineClamped = shot.offlineYards.toFloat().coerceIn(-75f, 75f)
        val sx = originX + offlineClamped * pxPerYard * 2.2f
        val sy = originY - distClamped * pxPerYard
        val isSelectedClub = shot.club == selectedClub
        val dotColor = if (isSelectedClub) FairwayEmerald else TourGold

        drawLine(
            color = dotColor.copy(alpha = if (isSelectedClub) 0.35f else 0.16f),
            start = Offset(originX, originY),
            end = Offset(sx, sy),
            strokeWidth = if (isSelectedClub) 2.5f else 1.4f,
            cap = StrokeCap.Round,
        )
        drawCircle(
            color = dotColor.copy(alpha = 0.25f),
            radius = if (isSelectedClub) 12f else 8f,
            center = Offset(sx, sy),
        )
        drawCircle(
            color = dotColor,
            radius = if (isSelectedClub) 6f else 4.5f,
            center = Offset(sx, sy),
        )
    }

    // Tee origin marker
    drawCircle(Color.White, radius = 6f, center = Offset(originX, originY))
}

@Composable
private fun TelemetryStatCard(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = PineSurfaceElevated,
        border = BorderStroke(1.dp, PineBorder),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = label,
                style = TelemetryTextStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = accent,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun RangeShotRow(
    shot: RangeShot,
    onDelete: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = PineSurfaceElevated,
        border = BorderStroke(1.dp, PineBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("range_shot_row_${shot.id}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = shot.club.shortCode,
                    style = TelemetryTextStyle.copy(fontWeight = FontWeight.Bold),
                    color = FairwayEmerald,
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "${shot.distanceYards.roundToInt()} yds",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = formatOffline(shot.offlineYards),
                        style = TelemetryTextStyle,
                        color = LaserCyan,
                    )
                    Text(
                        text = shot.shotShape.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = TourGold,
                    )
                }
                Text(
                    text = "${shot.trackingMethod.label}${if (shot.rangeName.isNotBlank()) " · ${shot.rangeName}" else ""}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = "Delete shot",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private fun formatOffline(offlineYards: Double): String {
    val absVal = abs(offlineYards)
    return when {
        absVal < 1.0 -> "On target"
        offlineYards < 0 -> "${"%.1f".format(absVal)}y L"
        else -> "${"%.1f".format(absVal)}y R"
    }
}

private fun formatOfflineShort(offlineYards: Double): String {
    val absVal = abs(offlineYards)
    return when {
        absVal < 1.0 -> "0y"
        offlineYards < 0 -> "${absVal.roundToInt()}y L"
        else -> "${absVal.roundToInt()}y R"
    }
}
