package com.example.ui.map

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.example.model.NearbyCourse
import com.example.model.PracticeSpot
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
import com.google.maps.android.compose.rememberCameraPositionState
import kotlinx.coroutines.launch

data class NearbyCoursesUiState(
    val userGps: GpsFix? = null,
    val isLocating: Boolean = false,
    val isSearching: Boolean = false,
    val courses: List<NearbyCourse> = emptyList(),
    val radiusMeters: Int = 16_093, // 10 miles
    val errorMessage: String? = null,
)

private enum class CourseListMode { NEARBY, SAVED }
private enum class CourseTypeFilter(val label: String) {
    ALL("All"),
    RANGES("Driving Ranges"),
    COURSES("Golf Courses"),
}

@Composable
fun CourseMapScreen(
    nearbyState: NearbyCoursesUiState,
    savedSpots: List<PracticeSpot>,
    syncErrorMessage: String?,
    onLocateAndSearch: (radiusMeters: Int) -> Unit,
    onAddSpot: (name: String, lat: Double, lng: Double, notes: String) -> Unit,
    onDeleteSpot: (String) -> Unit,
    onTrackShotsAtLocation: (name: String, lat: Double, lng: Double) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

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
    var permissionDeniedNote by remember { mutableStateOf(false) }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        hasLocationPermission = granted
        permissionDeniedNote = !granted
        if (granted) {
            onLocateAndSearch(nearbyState.radiusMeters)
        }
    }

    var listMode by remember { mutableStateOf(CourseListMode.NEARBY) }
    var typeFilter by remember { mutableStateOf(CourseTypeFilter.ALL) }
    var selectedRadiusMeters by remember(nearbyState.radiusMeters) { mutableIntStateOf(nearbyState.radiusMeters) }
    var pendingPinLatLng by remember { mutableStateOf<LatLng?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }

    LaunchedEffect(hasLocationPermission) {
        if (hasLocationPermission && nearbyState.userGps == null && !nearbyState.isLocating) {
            onLocateAndSearch(selectedRadiusMeters)
        }
    }

    val initialLatLng = remember(nearbyState.userGps, savedSpots) {
        nearbyState.userGps?.let { LatLng(it.latitude, it.longitude) }
            ?: savedSpots.firstOrNull()?.let { LatLng(it.latitude, it.longitude) }
            ?: LatLng(36.5683, -121.9506)
    }

    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(initialLatLng, 11.5f)
    }

    LaunchedEffect(nearbyState.userGps?.latitude, nearbyState.userGps?.longitude) {
        val gps = nearbyState.userGps ?: return@LaunchedEffect
        if (hasValidMapsKey) {
            cameraPositionState.animate(
                CameraUpdateFactory.newLatLngZoom(LatLng(gps.latitude, gps.longitude), 12f),
            )
        }
    }

    val filteredNearby = remember(nearbyState.courses, typeFilter) {
        when (typeFilter) {
            CourseTypeFilter.ALL -> nearbyState.courses
            CourseTypeFilter.RANGES -> nearbyState.courses.filter { it.isDrivingRange }
            CourseTypeFilter.COURSES -> nearbyState.courses.filter { !it.isDrivingRange }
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
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.tab_nearby_courses),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = nearbyState.userGps?.let {
                        "GPS locked (±${"%.0f".format(it.accuracyMeters)}m) · Find courses & ranges"
                    } ?: "Locate nearby golf courses & driving ranges",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(
                    onClick = {
                        if (hasLocationPermission) {
                            onLocateAndSearch(selectedRadiusMeters)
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
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(1.dp, FairwayEmerald.copy(alpha = 0.7f)),
                    modifier = Modifier.testTag("nearby_locate_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        if (nearbyState.isLocating || nearbyState.isSearching) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(15.dp),
                                strokeWidth = 2.dp,
                                color = FairwayEmerald,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.MyLocation,
                                contentDescription = "Find nearby courses",
                                tint = FairwayEmerald,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        Text(
                            text = if (hasLocationPermission) "Scan" else "Locate",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }

                IconButton(
                    onClick = {
                        pendingPinLatLng = nearbyState.userGps?.let { LatLng(it.latitude, it.longitude) }
                            ?: cameraPositionState.position.target
                        showAddDialog = true
                    },
                    modifier = Modifier.testTag("course_map_add_pin_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.AddLocationAlt,
                        contentDescription = "Pin custom practice spot",
                        tint = TourGold,
                    )
                }
            }
        }

        // Permission prompt banner when location permission hasn't been granted yet
        if (!hasLocationPermission) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = PineSurfaceElevated,
                border = BorderStroke(1.dp, FairwayEmerald.copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.GpsFixed,
                        contentDescription = null,
                        tint = FairwayEmerald,
                        modifier = Modifier.size(22.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (permissionDeniedNote) "Location Permission Denied" else "Enable GPS Location",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Grant foreground location access to discover golf courses and driving ranges near you.",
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
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = FairwayEmerald,
                            contentColor = PineObsidian,
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("grant_location_button"),
                    ) {
                        Text("Allow", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        val bannerError = nearbyState.errorMessage ?: syncErrorMessage
        if (!bannerError.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                border = BorderStroke(1.dp, SignalCrimson.copy(alpha = 0.7f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp),
            ) {
                Text(
                    text = bannerError,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(10.dp),
                )
            }
        }

        // Google Map Viewport
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(250.dp)
                .padding(horizontal = 14.dp, vertical = 6.dp)
                .clip(RoundedCornerShape(20.dp)),
        ) {
            if (hasValidMapsKey) {
                GoogleMap(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("google_map_view"),
                    cameraPositionState = cameraPositionState,
                    properties = MapProperties(
                        mapType = MapType.HYBRID,
                        isMyLocationEnabled = hasLocationPermission,
                    ),
                    uiSettings = MapUiSettings(
                        zoomControlsEnabled = true,
                        compassEnabled = true,
                        myLocationButtonEnabled = hasLocationPermission,
                    ),
                    onMapLongClick = { latLng ->
                        pendingPinLatLng = latLng
                        showAddDialog = true
                    },
                ) {
                    filteredNearby.forEach { course ->
                        Marker(
                            state = MarkerState(position = LatLng(course.latitude, course.longitude)),
                            title = course.name,
                            snippet = "${"%.1f".format(course.distanceMiles)} mi · ${if (course.isDrivingRange) "Driving Range" else "Golf Course"}",
                            icon = BitmapDescriptorFactory.defaultMarker(
                                if (course.isDrivingRange) BitmapDescriptorFactory.HUE_AZURE else BitmapDescriptorFactory.HUE_GREEN,
                            ),
                        )
                    }
                    savedSpots.forEach { spot ->
                        Marker(
                            state = MarkerState(position = LatLng(spot.latitude, spot.longitude)),
                            title = spot.name,
                            snippet = spot.notes.ifBlank { "Saved Practice Spot" },
                            icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_ORANGE),
                        )
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = PineSurfaceElevated,
                    border = BorderStroke(1.dp, TourGold.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("maps_api_key_setup_card"),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(TourGold.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Key,
                                contentDescription = null,
                                tint = TourGold,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Add MAPS_API_KEY for Interactive Satellite Map",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Set MAPS_API_KEY in the Secrets panel in AI Studio for Google Maps rendering. Live GPS nearby course discovery & Firestore pins work right below.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        // Mode & Radius Filter Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilterChip(
                selected = listMode == CourseListMode.NEARBY,
                onClick = { listMode = CourseListMode.NEARBY },
                label = { Text("Nearby (${filteredNearby.size})") },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
                modifier = Modifier.testTag("nearby_mode_chip"),
            )
            FilterChip(
                selected = listMode == CourseListMode.SAVED,
                onClick = { listMode = CourseListMode.SAVED },
                label = { Text("Saved (${savedSpots.size})") },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                ),
                modifier = Modifier.testTag("saved_mode_chip"),
            )

            if (listMode == CourseListMode.NEARBY) {
                CourseTypeFilter.entries.forEach { filter ->
                    FilterChip(
                        selected = typeFilter == filter,
                        onClick = { typeFilter = filter },
                        label = { Text(filter.label) },
                    )
                }
                listOf(8_047 to "5 mi", 16_093 to "10 mi", 32_186 to "20 mi").forEach { (meters, label) ->
                    FilterChip(
                        selected = selectedRadiusMeters == meters,
                        onClick = {
                            selectedRadiusMeters = meters
                            if (hasLocationPermission) {
                                onLocateAndSearch(meters)
                            }
                        },
                        label = { Text(label) },
                    )
                }
            }
        }

        // List of Nearby Courses OR Saved Spots
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (listMode == CourseListMode.NEARBY) {
                if (nearbyState.isLocating || nearbyState.isSearching) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = PineSurfaceElevated,
                            border = BorderStroke(1.dp, PineBorder),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(18.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    color = FairwayEmerald,
                                    strokeWidth = 2.5.dp,
                                )
                                Text(
                                    text = if (nearbyState.isLocating) {
                                        "Acquiring live GPS fix..."
                                    } else {
                                        "Searching golf courses & driving ranges near you..."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                } else if (filteredNearby.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = PineSurfaceElevated,
                            border = BorderStroke(1.dp, PineBorder),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = if (hasLocationPermission) {
                                        "No courses found in this radius yet"
                                    } else {
                                        "Ready to scan near your current location"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "Tap Scan to query live golf courses and driving ranges around your GPS coordinates, or expand the search radius to 20 mi.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                OutlinedButton(
                                    onClick = {
                                        if (hasLocationPermission) {
                                            onLocateAndSearch(selectedRadiusMeters)
                                        } else {
                                            locationPermissionLauncher.launch(
                                                arrayOf(
                                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                                    Manifest.permission.ACCESS_COARSE_LOCATION,
                                                ),
                                            )
                                        }
                                    },
                                    border = BorderStroke(1.dp, FairwayEmerald.copy(alpha = 0.6f)),
                                ) {
                                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Search Nearby Now")
                                }
                            }
                        }
                    }
                } else {
                    items(filteredNearby, key = { it.id }) { course ->
                        NearbyCourseCard(
                            course = course,
                            onFocusMap = {
                                if (hasValidMapsKey) {
                                    scope.launch {
                                        cameraPositionState.animate(
                                            CameraUpdateFactory.newLatLngZoom(
                                                LatLng(course.latitude, course.longitude),
                                                15f,
                                            ),
                                        )
                                    }
                                }
                            },
                            onSaveSpot = {
                                onAddSpot(
                                    course.name,
                                    course.latitude,
                                    course.longitude,
                                    course.address.ifBlank { if (course.isDrivingRange) "Driving Range" else "Golf Course" },
                                )
                            },
                            onTrackHere = {
                                onTrackShotsAtLocation(course.name, course.latitude, course.longitude)
                            },
                            onNavigateDirections = {
                                val geoUri = Uri.parse(
                                    "geo:${course.latitude},${course.longitude}?q=${Uri.encode(course.name)}",
                                )
                                val mapIntent = Intent(Intent.ACTION_VIEW, geoUri)
                                runCatching { context.startActivity(mapIntent) }
                            },
                        )
                    }
                }
            } else {
                if (savedSpots.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = PineSurfaceElevated,
                            border = BorderStroke(1.dp, PineBorder),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "No saved ranges yet. Tap Save on any nearby course or long-press the map to bookmark a driving range to Firestore.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp),
                            )
                        }
                    }
                } else {
                    items(savedSpots, key = { it.id }) { spot ->
                        SavedSpotCard(
                            spot = spot,
                            onFocus = {
                                if (hasValidMapsKey) {
                                    scope.launch {
                                        cameraPositionState.animate(
                                            CameraUpdateFactory.newLatLngZoom(
                                                LatLng(spot.latitude, spot.longitude),
                                                15f,
                                            ),
                                        )
                                    }
                                }
                            },
                            onTrackHere = {
                                onTrackShotsAtLocation(spot.name, spot.latitude, spot.longitude)
                            },
                            onDelete = { onDeleteSpot(spot.id) },
                        )
                    }
                }
            }
            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }

    if (showAddDialog) {
        AddSpotDialog(
            initialLatLng = pendingPinLatLng ?: initialLatLng,
            onDismiss = { showAddDialog = false },
            onSave = { name, lat, lng, notes ->
                onAddSpot(name, lat, lng, notes)
                showAddDialog = false
            },
        )
    }
}

@Composable
private fun NearbyCourseCard(
    course: NearbyCourse,
    onFocusMap: () -> Unit,
    onSaveSpot: () -> Unit,
    onTrackHere: () -> Unit,
    onNavigateDirections: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = PineSurfaceElevated,
        border = BorderStroke(1.dp, PineBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onFocusMap)
            .testTag("nearby_course_card_${course.id}"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(
                            if (course.isDrivingRange) LaserCyan.copy(alpha = 0.16f)
                            else FairwayEmerald.copy(alpha = 0.16f),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (course.isDrivingRange) Icons.Filled.Radar else Icons.Filled.Flag,
                        contentDescription = null,
                        tint = if (course.isDrivingRange) LaserCyan else FairwayEmerald,
                        modifier = Modifier.size(20.dp),
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = course.name,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${"%.1f".format(course.distanceMiles)} mi",
                            style = TelemetryTextStyle,
                            color = FairwayEmerald,
                        )
                        Text(
                            text = if (course.isDrivingRange) "RANGE" else "COURSE",
                            style = TelemetryTextStyle,
                            color = if (course.isDrivingRange) LaserCyan else TourGold,
                        )
                        if (course.rating != null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Star,
                                    contentDescription = null,
                                    tint = TourGold,
                                    modifier = Modifier.size(12.dp),
                                )
                                Text(
                                    text = "%.1f".format(course.rating),
                                    style = TelemetryTextStyle,
                                    color = TourGold,
                                )
                            }
                        }
                    }
                    if (course.address.isNotBlank()) {
                        Text(
                            text = course.address,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    onClick = onTrackHere,
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(1.dp, FairwayEmerald.copy(alpha = 0.6f)),
                    modifier = Modifier.weight(1f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Radar,
                            contentDescription = null,
                            tint = FairwayEmerald,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Track Shots",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
                Surface(
                    onClick = onSaveSpot,
                    shape = RoundedCornerShape(10.dp),
                    color = PineObsidian,
                    border = BorderStroke(1.dp, PineBorder),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.BookmarkAdd,
                            contentDescription = "Save course",
                            tint = TourGold,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Save",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
                Surface(
                    onClick = onNavigateDirections,
                    shape = RoundedCornerShape(10.dp),
                    color = PineObsidian,
                    border = BorderStroke(1.dp, PineBorder),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Directions,
                            contentDescription = "Open directions",
                            tint = LaserCyan,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SavedSpotCard(
    spot: PracticeSpot,
    onFocus: () -> Unit,
    onTrackHere: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = PineSurfaceElevated,
        border = BorderStroke(1.dp, PineBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onFocus),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Flag,
                    contentDescription = null,
                    tint = FairwayEmerald,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = spot.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${"%.4f".format(spot.latitude)}, ${"%.4f".format(spot.longitude)}",
                    style = TelemetryTextStyle,
                    color = LaserCyan,
                )
                if (spot.notes.isNotBlank()) {
                    Text(
                        text = spot.notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            IconButton(onClick = onTrackHere) {
                Icon(
                    imageVector = Icons.Filled.Radar,
                    contentDescription = "Track shots here",
                    tint = FairwayEmerald,
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("delete_spot_${spot.id}"),
            ) {
                Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = "Delete range pin",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun AddSpotDialog(
    initialLatLng: LatLng,
    onDismiss: () -> Unit,
    onSave: (String, Double, Double, String) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var latText by remember { mutableStateOf("%.5f".format(initialLatLng.latitude)) }
    var lngText by remember { mutableStateOf("%.5f".format(initialLatLng.longitude)) }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PineSurfaceElevated,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Filled.Place, contentDescription = null, tint = FairwayEmerald)
                Text("Pin Practice Range / Course")
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Course or Range Name") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = FairwayEmerald),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = latText,
                        onValueChange = { latText = it },
                        label = { Text("Latitude") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = lngText,
                        onValueChange = { lngText = it },
                        label = { Text("Longitude") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Turf / Lighting Notes") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val lat = latText.toDoubleOrNull()?.coerceIn(-90.0, 90.0) ?: initialLatLng.latitude
                    val lng = lngText.toDoubleOrNull()?.coerceIn(-180.0, 180.0) ?: initialLatLng.longitude
                    onSave(name.ifBlank { "Driving Range" }, lat, lng, notes)
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = FairwayEmerald,
                    contentColor = PineObsidian,
                ),
            ) {
                Text("Save Pin", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}
