package com.example.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.SavedLocation
import com.example.ui.theme.*
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompassScreen(
    viewModel: CompassViewModel,
    modifier: Modifier = Modifier
) {
    val activeTab by viewModel.activeTab.collectAsStateWithLifecycle()
    val isSimulatorMode by viewModel.isSimulatorMode.collectAsStateWithLifecycle()
    val simulatedAzimuth by viewModel.simulatedAzimuth.collectAsStateWithLifecycle()
    val currentHeading by viewModel.currentHeading.collectAsStateWithLifecycle()
    
    val localLatitude by viewModel.localLatitude.collectAsStateWithLifecycle()
    val localLongitude by viewModel.localLongitude.collectAsStateWithLifecycle()
    val locationName by viewModel.locationName.collectAsStateWithLifecycle()
    val sensorStatus by viewModel.sensorStatus.collectAsStateWithLifecycle()
    val accuracy by viewModel.accuracy.collectAsStateWithLifecycle()
    
    val lockedLocation by viewModel.lockedLocation.collectAsStateWithLifecycle()
    val savedLocations by viewModel.savedLocationsList.collectAsStateWithLifecycle()
    
    val geminiTrivia by viewModel.geminiTrivia.collectAsStateWithLifecycle()
    val geminiLoading by viewModel.geminiLoading.collectAsStateWithLifecycle()
    
    val celestialGuide by viewModel.celestialGuide.collectAsStateWithLifecycle()
    val celestialLoading by viewModel.celestialLoading.collectAsStateWithLifecycle()
    val selectedCelestial by viewModel.selectedCelestial.collectAsStateWithLifecycle()
    
    val survivalTip by viewModel.survivalTip.collectAsStateWithLifecycle()
    val survivalTipLoading by viewModel.survivalTipLoading.collectAsStateWithLifecycle()
    val isCalibrating by viewModel.isCalibrating.collectAsStateWithLifecycle()
    
    val scope = rememberCoroutineScope()
    var showSaveLocationDialog by remember { mutableStateOf(false) }
    var showCustomCoordDialog by remember { mutableStateOf(false) }
    var customSpotName by remember { mutableStateOf("") }

    val context = LocalContext.current
    val permissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val fineGranted = permissions[android.Manifest.permission.ACCESS_FINE_LOCATION] ?: false
        val coarseGranted = permissions[android.Manifest.permission.ACCESS_COARSE_LOCATION] ?: false
        if (fineGranted || coarseGranted) {
            viewModel.setSimulatorMode(false) // Optionally auto transition to live readings when permissions granted
        }
    }

    LaunchedEffect(Unit) {
        permissionLauncher.launch(
            arrayOf(
                android.Manifest.permission.ACCESS_FINE_LOCATION,
                android.Manifest.permission.ACCESS_COARSE_LOCATION
            )
        )
    }
    
    // Smooth angle animation for compass needle rotation
    val animatedAngle by animateFloatAsState(
        targetValue = currentHeading,
        animationSpec = tween(durationMillis = 200),
        label = "CompassNeedleRotation"
    )

    if (isCalibrating) {
        CalibrationView(viewModel = viewModel)
    } else {
        Scaffold(
            modifier = modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars),
            containerColor = NaturalBackground,
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = "Compass",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Medium,
                                letterSpacing = (-0.5).sp,
                                color = NaturalOnBackground
                            )
                        )
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = { viewModel.startCalibration() },
                            modifier = Modifier.testTag("menu_button")
                        ) {
                        Column(
                            modifier = Modifier.width(24.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(modifier = Modifier.fillMaxWidth().height(2.dp).background(NaturalSecondary))
                            Box(modifier = Modifier.fillMaxWidth().height(2.dp).background(NaturalSecondary))
                            Box(modifier = Modifier.fillMaxWidth(0.6f).height(2.dp).background(NaturalSecondary))
                        }
                    }
                },
                actions = {
                    // Profile Initials icon mapped from design HTML ("JD" with NaturalCard background and NaturalDarkHeader label)
                    Box(
                        modifier = Modifier
                            .padding(end = 16.dp)
                            .size(40.dp)
                            .background(NaturalCard, shape = CircleShape)
                            .clickable { /* Toggle developer info/profile dialog */ },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "JD",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = NaturalDarkHeader
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                    titleContentColor = NaturalOnBackground
                )
            )
        },
        bottomBar = {
            // Elegant navigation bar conforming exactly to Natural Tones styling
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars),
                color = NaturalNavBar,
                border = BorderStroke(1.dp, NaturalCard)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(72.dp)
                        .padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.SpaceAround,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // TAB 1: Compass
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { viewModel.setTab("compass") }
                            .testTag("tab_compass")
                            .padding(vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 64.dp, height = 32.dp)
                                .background(
                                    color = if (activeTab == "compass") NaturalCard else Color.Transparent,
                                    shape = RoundedCornerShape(16.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Explore,
                                contentDescription = "Compass",
                                tint = if (activeTab == "compass") NaturalDarkHeader else NaturalSecondary
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Compass",
                            fontSize = 11.sp,
                            fontWeight = if (activeTab == "compass") FontWeight.Bold else FontWeight.Medium,
                            color = if (activeTab == "compass") NaturalDarkHeader else NaturalSecondary
                        )
                    }

                    // TAB 2: Maps & Presets
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { viewModel.setTab("map") }
                            .testTag("tab_map")
                            .padding(vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 64.dp, height = 32.dp)
                                .background(
                                    color = if (activeTab == "map") NaturalCard else Color.Transparent,
                                    shape = RoundedCornerShape(16.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Place,
                                contentDescription = "Locations",
                                tint = if (activeTab == "map") NaturalDarkHeader else NaturalSecondary
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Spots & GPS",
                            fontSize = 11.sp,
                            fontWeight = if (activeTab == "map") FontWeight.Bold else FontWeight.Medium,
                            color = if (activeTab == "map") NaturalDarkHeader else NaturalSecondary
                        )
                    }

                    // TAB 3: History & Saved Coords
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { viewModel.setTab("history") }
                            .testTag("tab_history")
                            .padding(vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 64.dp, height = 32.dp)
                                .background(
                                    color = if (activeTab == "history") NaturalCard else Color.Transparent,
                                    shape = RoundedCornerShape(16.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.History,
                                contentDescription = "Stored History",
                                tint = if (activeTab == "history") NaturalDarkHeader else NaturalSecondary
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "History logs",
                            fontSize = 11.sp,
                            fontWeight = if (activeTab == "history") FontWeight.Bold else FontWeight.Medium,
                            color = if (activeTab == "history") NaturalDarkHeader else NaturalSecondary
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Mode Select Header (Hardware Sensors vs. Draggable Simulator)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
                    .background(NaturalNavBar, shape = RoundedCornerShape(16.dp))
                    .padding(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (isSimulatorMode) "🔴 Mode: Dial Simulator" else "🟢 Mode: Live Sensors",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isSimulatorMode) NaturalNeedleRed else NaturalPrimary,
                    modifier = Modifier.padding(start = 10.dp)
                )
                Button(
                    onClick = { viewModel.setSimulatorMode(!isSimulatorMode) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NaturalCard,
                        contentColor = NaturalDarkHeader
                    ),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    modifier = Modifier.height(32.dp).testTag("mode_toggle")
                ) {
                    Text(
                        text = if (isSimulatorMode) "Use GPS/Sensors" else "Use Simulator",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Real-time Calibration status bar
            if (!isSimulatorMode) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Status: $sensorStatus",
                        fontSize = 11.sp,
                        color = NaturalSecondary
                    )
                    Text(
                        text = "Accuracy: $accuracy",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (accuracy.contains("High")) NaturalPrimary else NaturalNeedleRed
                    )
                }
            } else {
                // Interactive manual degree adjuster slider if in simulator mode
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Manual Direction Adjuster:",
                            fontSize = 12.sp,
                            color = NaturalSecondary
                        )
                        Text(
                            text = "${simulatedAzimuth.roundToInt()}°",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = NaturalPrimary
                        )
                    }
                    Slider(
                        value = simulatedAzimuth,
                        onValueChange = { viewModel.updateSimulatedAzimuth(it) },
                        valueRange = 0f..360f,
                        colors = SliderDefaults.colors(
                            thumbColor = NaturalPrimary,
                            activeTrackColor = NaturalPrimary,
                            inactiveTrackColor = NaturalCard
                        ),
                        modifier = Modifier.testTag("direction_slider")
                    )
                }
            }

            // DYNAMIC VIEWS SWITCHER
            when (activeTab) {
                "compass" -> {
                    CompassTabContent(
                        viewModel = viewModel,
                        animatedAngle = animatedAngle,
                        currentHeading = currentHeading,
                        localLatitude = localLatitude,
                        localLongitude = localLongitude,
                        locationName = locationName,
                        lockedLocation = lockedLocation,
                        survivalTip = survivalTip,
                        survivalTipLoading = survivalTipLoading,
                        onSaveSpotClick = {
                            customSpotName = ""
                            showSaveLocationDialog = true
                        }
                    )
                }
                "map" -> {
                    MapTabContent(
                        viewModel = viewModel,
                        localLatitude = localLatitude,
                        localLongitude = localLongitude,
                        locationName = locationName,
                        geminiTrivia = geminiTrivia,
                        geminiLoading = geminiLoading,
                        celestialGuide = celestialGuide,
                        celestialLoading = celestialLoading,
                        selectedCelestial = selectedCelestial,
                        onCustomCoordsClick = { showCustomCoordDialog = true }
                    )
                }
                "history" -> {
                    HistoryTabContent(
                        viewModel = viewModel,
                        savedLocations = savedLocations,
                        lockedLocation = lockedLocation
                    )
                }
            }
        }
    }

    // Modal dialog to save coordinates to history database
    if (showSaveLocationDialog) {
        AlertDialog(
            onDismissRequest = { showSaveLocationDialog = false },
            title = { Text("Log Current Spot to DB") },
            text = {
                Column {
                    Text(
                        text = "Save coordinates (Lat: ${localLatitude.toString().take(8)}, Lon: ${localLongitude.toString().take(8)}) permanently.",
                        fontSize = 13.sp,
                        color = NaturalSecondary
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = customSpotName,
                        onValueChange = { customSpotName = it },
                        placeholder = { Text("e.g. My Camping Spot, Valley Peak") },
                        label = { Text("Landmark Name") },
                        modifier = Modifier.fillMaxWidth().testTag("landmark_name_input"),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.saveCurrentSpot(customSpotName)
                        showSaveLocationDialog = false
                    },
                    modifier = Modifier.testTag("save_location_confirm")
                ) {
                    Text("Save Bookmark", color = NaturalPrimary)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveLocationDialog = false }) {
                    Text("Cancel", color = NaturalSecondary)
                }
            },
            containerColor = NaturalBackground
        )
    }

    // Modal dialog to input custom Lat / Lon
    if (showCustomCoordDialog) {
        var latInput by remember { mutableStateOf(localLatitude.toString()) }
        var lonInput by remember { mutableStateOf(localLongitude.toString()) }
        var customNameInput by remember { mutableStateOf("Custom Marker") }
        var inputError by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showCustomCoordDialog = false },
            title = { Text("Manually Set Coordinates") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Enter any geographic decimal coordinate details.",
                        fontSize = 12.sp,
                        color = NaturalSecondary
                    )
                    OutlinedTextField(
                        value = customNameInput,
                        onValueChange = { customNameInput = it },
                        label = { Text("Spot Name") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = latInput,
                        onValueChange = { latInput = it },
                        label = { Text("Latitude (-90.0 to 90.0)") },
                        modifier = Modifier.fillMaxWidth().testTag("input_lat"),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = lonInput,
                        onValueChange = { lonInput = it },
                        label = { Text("Longitude (-180.0 to 180.0)") },
                        modifier = Modifier.fillMaxWidth().testTag("input_lon"),
                        singleLine = true
                    )
                    if (inputError.isNotEmpty()) {
                        Text(text = inputError, color = NaturalNeedleRed, fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val latVal = latInput.toDoubleOrNull()
                        val lonVal = lonInput.toDoubleOrNull()
                        if (latVal == null || latVal < -90.0 || latVal > 90.0) {
                            inputError = "Invalid latitude value"
                        } else if (lonVal == null || lonVal < -180.0 || lonVal > 180.0) {
                            inputError = "Invalid longitude value"
                        } else {
                            viewModel.setCoordinates(latVal, lonVal, customNameInput)
                            showCustomCoordDialog = false
                        }
                    },
                    modifier = Modifier.testTag("custom_coords_confirm")
                ) {
                    Text("Apply Coordinates", color = NaturalPrimary)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCustomCoordDialog = false }) {
                    Text("Cancel", color = NaturalSecondary)
                }
            },
            containerColor = NaturalBackground
        )
    }
    }
}

// ================= COMPASS TAB LAYOUT =================
@Composable
fun CompassTabContent(
    viewModel: CompassViewModel,
    animatedAngle: Float,
    currentHeading: Float,
    localLatitude: Double,
    localLongitude: Double,
    locationName: String,
    lockedLocation: SavedLocation?,
    survivalTip: String,
    survivalTipLoading: Boolean,
    onSaveSpotClick: () -> Unit
) {
    val headingText = viewModel.getHeadingDirectionText(currentHeading)
    val targetBearing = viewModel.getBearingToTarget()
    val targetDistance = viewModel.getDistanceToTargetKm()
    
    Spacer(modifier = Modifier.height(16.dp))

    // THE COMPASS DIAL CANVAS CONTAINER
    Box(
        modifier = Modifier
            .size(310.dp)
            .testTag("compass_ring_outer"),
        contentAlignment = Alignment.Center
    ) {
        // Outer aesthetic ring from design HTML
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                color = NaturalCard,
                radius = size.minDimension / 2.05f,
                style = Stroke(width = 4f)
            )
            drawCircle(
                color = NaturalCard.copy(alpha = 0.4f),
                radius = size.minDimension / 2.4f,
                style = Stroke(width = 2f)
            )
        }

        // Concentric direction letters in fixed position
        Box(modifier = Modifier.size(265.dp)) {
            // N
            Text(
                text = "N",
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = NaturalPrimary,
                modifier = Modifier.align(Alignment.TopCenter)
            )
            // S
            Text(
                text = "S",
                fontWeight = FontWeight.Medium,
                fontSize = 16.sp,
                color = NaturalSecondary,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
            // W
            Text(
                text = "W",
                fontWeight = FontWeight.Medium,
                fontSize = 16.sp,
                color = NaturalSecondary,
                modifier = Modifier.align(Alignment.CenterStart)
            )
            // E
            Text(
                text = "E",
                fontWeight = FontWeight.Medium,
                fontSize = 16.sp,
                color = NaturalSecondary,
                modifier = Modifier.align(Alignment.CenterEnd)
            )
        }

        // Dynamic rotated canvas drawing needle and locks
        Canvas(
            modifier = Modifier
                .size(240.dp)
                .testTag("compass_dial_dynamic")
        ) {
            val centerOffset = Offset(size.width / 2f, size.height / 2f)
            val needleLength = size.minDimension * 0.44f

            // Rotate EVERYTHING on the dial so North points to 0, or rotate only needle relative to dial.
            // Under normal compass usage, rotating the Needle to current angle keeps card static. Let's rotate the needle!
            rotate(degrees = animatedAngle) {
                // 1. Draw Target Marker Rim needle if a location lock is active
                if (targetBearing != null) {
                    rotate(degrees = targetBearing) {
                        val targetLinePath = Path().apply {
                            moveTo(size.width / 2f, 10f)
                            lineTo(size.width / 2f - 12f, 32f)
                            lineTo(size.width / 2f + 12f, 32f)
                            close()
                        }
                        // Target pointer colored in rich forest green represent active targeted locked destination
                        drawPath(targetLinePath, color = NaturalPrimary)
                    }
                }

                // 2. Draw active needle
                // NORTH POINTER (Red Pointer)
                val pathNorth = Path().apply {
                    moveTo(size.width / 2f, size.height / 2f)
                    lineTo(size.width / 2f - 6f, size.height / 2f)
                    lineTo(size.width / 2f, 12f) // Pointing North
                    close()
                }
                drawPath(pathNorth, color = NaturalNeedleRed)

                val pathNorthShadow = Path().apply {
                    moveTo(size.width / 2f, size.height / 2f)
                    lineTo(size.width / 2f + 6f, size.height / 2f)
                    lineTo(size.width / 2f, 12f)
                    close()
                }
                drawPath(pathNorthShadow, color = NaturalNeedleRed.copy(alpha = 0.85f))

                // SOUTH POINTER (Secondary Olive Slate Pointer)
                val pathSouth = Path().apply {
                    moveTo(size.width / 2f, size.height / 2f)
                    lineTo(size.width / 2f - 6f, size.height / 2f)
                    lineTo(size.width / 2f, size.height - 12f) // Pointing South
                    close()
                }
                drawPath(pathSouth, color = NaturalSecondary)

                val pathSouthShadow = Path().apply {
                    moveTo(size.width / 2f, size.height / 2f)
                    lineTo(size.width / 2f + 6f, size.height / 2f)
                    lineTo(size.width / 2f, size.height - 12f)
                    close()
                }
                drawPath(pathSouthShadow, color = NaturalSecondary.copy(alpha = 0.85f))

                // 3. Draw central metallic pivot rivet
                drawCircle(color = NaturalBackground, radius = 9f, center = centerOffset)
                drawCircle(
                    color = NaturalSecondary,
                    radius = 9f,
                    center = centerOffset,
                    style = Stroke(width = 2.5f)
                )
            }
        }

        // Overlay central display reading inside compass central dial or below
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Invisible canvas space spacer to avoid drawing directly on top of needle pivot rivet
            Spacer(modifier = Modifier.height(130.dp))
            Text(
                text = "${currentHeading.roundToInt()}°",
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontSize = 40.sp,
                    fontWeight = FontWeight.Light,
                    color = NaturalOnBackground
                )
            )
            Text(
                text = headingText,
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = NaturalPrimary,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp
                )
            )
        }
    }

    Spacer(modifier = Modifier.height(24.dp))

    // LAT & LON DISPLAY GRID (Match exactly the design CSS cards)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Latitude card
        Card(
            modifier = Modifier.weight(1f),
            colors = CardDefaults.cardColors(containerColor = NaturalCard),
            shape = RoundedCornerShape(24.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp)
            ) {
                Text(
                    text = "LATITUDE",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = NaturalSecondary,
                    letterSpacing = 1.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = String.format("%.4f° %s", Math.abs(localLatitude), if (localLatitude >= 0) "N" else "S"),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    color = NaturalOnBackground
                )
            }
        }

        // Longitude card
        Card(
            modifier = Modifier.weight(1f),
            colors = CardDefaults.cardColors(containerColor = NaturalCard),
            shape = RoundedCornerShape(24.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp)
            ) {
                Text(
                    text = "LONGITUDE",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = NaturalSecondary,
                    letterSpacing = 1.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = String.format("%.4f° %s", Math.abs(localLongitude), if (localLongitude >= 0) "E" else "W"),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    color = NaturalOnBackground
                )
            }
        }
    }

    Spacer(modifier = Modifier.height(12.dp))

    // TARGET BEARING INDICATOR CARD IF ACTIVE LOCK
    if (lockedLocation != null && targetBearing != null && targetDistance != null) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = NaturalNavBar),
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, NaturalPrimary.copy(alpha = 0.4f))
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "NAVIGATIONAL TARGET LOCK",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = NaturalPrimary,
                        letterSpacing = 0.8.sp
                    )
                    Text(
                        text = "Heading to: " + lockedLocation.name,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = NaturalOnBackground
                    )
                    Text(
                        text = String.format("Distance: %.1f km | Direction: %d°", targetDistance, targetBearing.roundToInt()),
                        fontSize = 12.sp,
                        color = NaturalSecondary
                    )
                }
                IconButton(
                    onClick = { viewModel.lockTarget(null) },
                    modifier = Modifier.testTag("unlock_target_button")
                ) {
                    Icon(imageVector = Icons.Default.Close, contentDescription = "Unlock", tint = NaturalNeedleRed)
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
    }

    // CURRENT LOCATION PREMIUM ACCENT CARD (From Design HTML styled with background bg-[#386A20])
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = NaturalPrimary),
        shape = RoundedCornerShape(32.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "CURRENT LOCATION",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White.copy(alpha = 0.8f),
                    letterSpacing = 1.sp
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = locationName,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            // Small compass icon graphic rotated 45 degrees
            IconButton(
                onClick = onSaveSpotClick,
                modifier = Modifier
                    .size(48.dp)
                    .background(Color.White.copy(alpha = 0.15f), shape = RoundedCornerShape(16.dp))
                    .testTag("save_landmark_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.BookmarkAdd,
                    contentDescription = "Save Target",
                    tint = Color.White
                )
            }
        }
    }

    Spacer(modifier = Modifier.height(16.dp))

    // ORIENTEERING SURVIVAL TIP SUB-CARD
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = NaturalNavBar),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, NaturalCard)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = "Idea",
                        tint = NaturalPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Orienteering Survival Tip",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = NaturalPrimary
                    )
                }
                
                Button(
                    onClick = { viewModel.generateDetailedCompassTip() },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent, contentColor = NaturalPrimary),
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier.height(24.dp).testTag("ask_ai_tip")
                ) {
                    if (survivalTipLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(12.dp), strokeWidth = 1.5.dp, color = NaturalPrimary)
                    } else {
                        Text("AI Detailed Guide", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = survivalTip,
                fontSize = 12.sp,
                color = NaturalOnBackground,
                lineHeight = 18.sp
            )
        }
    }
}

// ================= MAP / PRESETS TAB LAYOUT =================
@Composable
fun MapTabContent(
    viewModel: CompassViewModel,
    localLatitude: Double,
    localLongitude: Double,
    locationName: String,
    geminiTrivia: String,
    geminiLoading: Boolean,
    celestialGuide: String,
    celestialLoading: Boolean,
    selectedCelestial: String,
    onCustomCoordsClick: () -> Unit
) {
    val scope = rememberCoroutineScope()
    
    // Geographical Landscape Presets to test Compass targeting/bearing calculations
    val presets = listOf(
        Triple("Presidio, San Francisco", 37.7749, -122.4194),
        Triple("Grand Canyon, USA", 36.0544, -112.1401),
        Triple("Eiffel Tower, Paris", 48.8584, 2.2945),
        Triple("Mount Everest Base", 27.9881, 86.9250),
        Triple("Shibuya Crossing, Tokyo", 35.6762, 139.6503),
        Triple("Great Pyramid of Giza", 29.9792, 31.1342)
    )

    Spacer(modifier = Modifier.height(12.dp))

    // Embedded Dynamic Web Leaflet Map showing current location and orientation wedging
    MapView(viewModel = viewModel)

    Spacer(modifier = Modifier.height(16.dp))

    // Header Custom location selection
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Geographical Presets",
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = NaturalOnBackground
        )
        IconButton(
            onClick = onCustomCoordsClick,
            modifier = Modifier
                .background(NaturalCard, shape = CircleShape)
                .size(36.dp)
                .testTag("custom_coords_trigger")
        ) {
            Icon(imageVector = Icons.Default.EditLocation, contentDescription = "Custom Coords", tint = NaturalPrimary)
        }
    }

    Spacer(modifier = Modifier.height(8.dp))

    // Preset list scrolling row
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        presets.forEach { preset ->
            val isSelected = Math.abs(localLatitude - preset.second) < 0.001
            Card(
                modifier = Modifier
                    .width(150.dp)
                    .clickable { viewModel.setCoordinates(preset.second, preset.third, preset.first) },
                colors = CardDefaults.cardColors(
                    containerColor = if (isSelected) NaturalPrimary else NaturalCard
                ),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = preset.first,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isSelected) Color.White else NaturalOnBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = String.format("Lat: %.2f", preset.second),
                        fontSize = 11.sp,
                        color = if (isSelected) Color.White.copy(alpha = 0.7f) else NaturalSecondary
                    )
                    Text(
                        text = String.format("Lon: %.2f", preset.third),
                        fontSize = 11.sp,
                        color = if (isSelected) Color.White.copy(alpha = 0.7f) else NaturalSecondary
                    )
                }
            }
        }
    }

    Spacer(modifier = Modifier.height(16.dp))

    // GEMINI GEOGRAPHIC TRIVIA PANEL
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = NaturalNavBar),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, NaturalCard)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "COORDINATE TRIVIA GUIDE",
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = NaturalPrimary,
                letterSpacing = 1.sp
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Near: $locationName",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = NaturalOnBackground
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = geminiTrivia,
                fontSize = 13.sp,
                color = NaturalOnBackground,
                lineHeight = 19.sp
            )
            Spacer(modifier = Modifier.height(12.dp))
            Button(
                onClick = { viewModel.fetchCoordinateTrivia() },
                colors = ButtonDefaults.buttonColors(containerColor = NaturalPrimary),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .testTag("fetch_trivia_button"),
                shape = RoundedCornerShape(12.dp),
                enabled = !geminiLoading
            ) {
                if (geminiLoading) {
                    CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(imageVector = Icons.Default.Explore, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Consult Nature Guide", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    Spacer(modifier = Modifier.height(16.dp))

    // CELESTIAL NAVIGATOR PANEL
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = NaturalCard.copy(alpha = 0.4f)),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, NaturalCard)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "CELESTIAL STELLAR COMPASS",
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = NaturalSecondary,
                letterSpacing = 1.sp
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Stellar Helper: $selectedCelestial",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = NaturalOnBackground
            )
            Spacer(modifier = Modifier.height(8.dp))
            
            // Constellation choices
            val stars = listOf("North Star (Polaris)", "Southern Cross", "Big Dipper Pointer", "Orion's Belt", "Sun Shadow Stick")
            var starExpanded by remember { mutableStateOf(false) }
            
            Box(modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { starExpanded = true },
                    modifier = Modifier.fillMaxWidth().testTag("celestial_dropdown_trigger"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = NaturalDarkHeader)
                ) {
                    Text("Select Celestial Reference Star")
                    Icon(imageVector = Icons.Default.ArrowDropDown, contentDescription = null)
                }
                DropdownMenu(
                    expanded = starExpanded,
                    onDismissRequest = { starExpanded = false },
                    modifier = Modifier.background(NaturalBackground).fillMaxWidth(0.85f)
                ) {
                    stars.forEach { star ->
                        DropdownMenuItem(
                            text = { Text(star) },
                            onClick = {
                                viewModel.fetchCelestialGuide(star)
                                starExpanded = false
                            },
                            modifier = Modifier.testTag("star_" + star.replace(" ", "_").replace("(", "").replace(")", ""))
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.White.copy(alpha = 0.5f), shape = RoundedCornerShape(14.dp))
                    .padding(12.dp)
            ) {
                Text(
                    text = celestialGuide,
                    fontSize = 12.sp,
                    color = NaturalSecondary,
                    lineHeight = 18.sp,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

// ================= HISTORY TAB LAYOUT =================
@Composable
fun HistoryTabContent(
    viewModel: CompassViewModel,
    savedLocations: List<SavedLocation>,
    lockedLocation: SavedLocation?
) {
    Spacer(modifier = Modifier.height(12.dp))
    Text(
        text = "Logged Landmarks & Coords",
        fontSize = 16.sp,
        fontWeight = FontWeight.Bold,
        color = NaturalOnBackground,
        modifier = Modifier.fillMaxWidth()
    )
    Text(
        text = "Save historical points, camping locations, research landmarks, and lock targets onto your outer compass needle dial.",
        fontSize = 12.sp,
        color = NaturalSecondary,
        modifier = Modifier.fillMaxWidth()
    )

    Spacer(modifier = Modifier.height(12.dp))

    if (savedLocations.isEmpty()) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            colors = CardDefaults.cardColors(containerColor = NaturalNavBar),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Default.ExploreOff,
                    contentDescription = null,
                    tint = NaturalSecondary.copy(alpha = 0.5f),
                    modifier = Modifier.size(36.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "No saved spots yet",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = NaturalSecondary
                )
                Text(
                    text = "Go to the Compass tab and click the bookmark button to flag your current spot.",
                    fontSize = 11.sp,
                    color = NaturalSecondary.copy(alpha = 0.8f),
                    textAlign = TextAlign.Center
                )
            }
        }
    } else {
        // Vertical scrollable items
        // We use Column with verticalScroll instead of LazyColumn since the parent is already verticalScroll
        // This ensures nested scrolling issues are fully avoided!
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            savedLocations.forEach { loc ->
                val isLocked = lockedLocation?.id == loc.id
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("history_item_" + loc.id)
                        .clickable { viewModel.lockTarget(if (isLocked) null else loc) },
                    colors = CardDefaults.cardColors(
                        containerColor = if (isLocked) NaturalCard else NaturalNavBar
                    ),
                    shape = RoundedCornerShape(18.dp),
                    border = if (isLocked) BorderStroke(1.5.dp, NaturalPrimary) else null
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            IconButton(
                                onClick = { viewModel.lockTarget(if (isLocked) null else loc) },
                                modifier = Modifier
                                    .size(40.dp)
                                    .background(
                                        color = if (isLocked) NaturalPrimary else NaturalCard,
                                        shape = CircleShape
                                    )
                                    .testTag("lock_target_" + loc.id)
                            ) {
                                Icon(
                                    imageVector = if (isLocked) Icons.Default.GpsFixed else Icons.Default.GpsNotFixed,
                                    contentDescription = "Target",
                                    tint = if (isLocked) Color.White else NaturalSecondary
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = loc.name,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = NaturalOnBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = String.format("Lat: %.4f, Lon: %.4f", loc.latitude, loc.longitude),
                                    fontSize = 11.sp,
                                    color = NaturalSecondary
                                )
                            }
                        }
                        IconButton(
                            onClick = { viewModel.deleteLocation(loc) },
                            modifier = Modifier.testTag("delete_spot_" + loc.id)
                        ) {
                            Icon(imageVector = Icons.Default.Delete, contentDescription = "Delete", tint = NaturalNeedleRed)
                        }
                    }
                }
            }
        }
    }
}
