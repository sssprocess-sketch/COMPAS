package com.example.ui

import android.annotation.SuppressLint
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.NaturalBackground
import com.example.ui.theme.NaturalCard
import com.example.ui.theme.NaturalPrimary
import com.example.ui.theme.NaturalSecondary

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun MapView(
    viewModel: CompassViewModel,
    modifier: Modifier = Modifier
) {
    val localLatitude by viewModel.localLatitude.collectAsStateWithLifecycle()
    val localLongitude by viewModel.localLongitude.collectAsStateWithLifecycle()
    val currentHeading by viewModel.currentHeading.collectAsStateWithLifecycle()
    val lockedLocation by viewModel.lockedLocation.collectAsStateWithLifecycle()
    val locationName by viewModel.locationName.collectAsStateWithLifecycle()

    val context = LocalContext.current
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    // HTML source holding Leaflet.js rendering
    val htmlContent = remember {
        """
        <!DOCTYPE html>
        <html>
        <head>
            <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
            <link rel="stylesheet" href="https://unpkg.com/leaflet@1.9.4/dist/leaflet.css" integrity="sha256-p4NxAoJBhIIN+hmNHrzRCf9tD/miZyoHS5obTRR9BMY=" crossorigin="" />
            <script src="https://unpkg.com/leaflet@1.9.4/dist/leaflet.js" integrity="sha256-20nQCchB9co0qIjJZRGuk2/Z9VM+kNiyxNV1lvTlZBo=" crossorigin=""></script>
            <style>
                html, body, #map {
                    height: 100%;
                    width: 100%;
                    margin: 0;
                    padding: 0;
                    background: #F0F5E9;
                }
                .compass-marker {
                    position: relative;
                }
                .navigation-cone {
                    width: 100px;
                    height: 100px;
                    position: absolute;
                    top: -50px;
                    left: -50px;
                    background: radial-gradient(circle, rgba(56, 106, 32, 0.5) 0%, rgba(56, 106, 32, 0) 70%);
                    clip-path: polygon(50% 50%, 25% 0%, 75% 0%);
                    transform-origin: center center;
                }
                .center-point {
                    width: 14px;
                    height: 14px;
                    background-color: #386A20;
                    border: 3px solid #FFF;
                    border-radius: 50%;
                    position: absolute;
                    top: -7px;
                    left: -7px;
                    box-shadow: 0 0 10px rgba(0,0,0,0.4);
                }
            </style>
        </head>
        <body>
            <div id="map"></div>
            <script>
                var map = L.map('map', {
                    zoomControl: false,
                    attributionControl: false
                }).setView([$localLatitude, $localLongitude], 15);

                L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', {
                    maxZoom: 19
                }).addTo(map);

                // User orientation marker group
                var userMarkerGroup = L.layerGroup().addTo(map);
                var targetMarkerGroup = L.layerGroup().addTo(map);
                var targetLine = null;

                function drawUserMarker(lat, lon, heading) {
                    userMarkerGroup.clearLayers();

                    var compassHtml = `
                        <div class="compass-marker">
                            <div class="navigation-cone" style="transform: rotate(` + heading + `deg)"></div>
                            <div class="center-point"></div>
                        </div>
                    `;

                    var compassIcon = L.divIcon({
                        html: compassHtml,
                        iconSize: [0, 0],
                        className: 'user-orienteering-icon'
                    });

                    L.marker([lat, lon], {icon: compassIcon}).addTo(userMarkerGroup);
                }

                function drawTargetMarker(lat, lon, userLat, userLon, targetLat, targetLon, targetName) {
                    targetMarkerGroup.clearLayers();
                    if (targetLine) {
                        map.removeLayer(targetLine);
                        targetLine = null;
                    }

                    if (targetLat && targetLon) {
                        // Place green pin for targeted destination
                        var targetPin = L.marker([targetLat, targetLon]).addTo(targetMarkerGroup);
                        targetPin.bindPopup("<b>Target: " + targetName + "</b>").openPopup();

                        // Visual guidance connecting dotted line
                        targetLine = L.polyline([[userLat, userLon], [targetLat, targetLon]], {
                            color: '#386A20',
                            weight: 3,
                            dashArray: '5, 10',
                            opacity: 0.8
                        }).addTo(map);
                    }
                }

                function updateMapState(lat, lon, heading, targetLat, targetLon, targetName) {
                    map.panTo([lat, lon]);
                    drawUserMarker(lat, lon, heading);
                    drawTargetMarker(lat, lon, lat, lon, targetLat, targetLon, targetName);
                }

                // Initial load execution
                drawUserMarker($localLatitude, $localLongitude, $currentHeading);
                if (${lockedLocation != null}) {
                    drawTargetMarker($localLatitude, $localLongitude, $localLatitude, $localLongitude, ${lockedLocation?.latitude ?: 0.0}, ${lockedLocation?.longitude ?: 0.0}, '${lockedLocation?.name ?: ""}');
                }
            </script>
        </body>
        </html>
        """.trimIndent()
    }

    // Dynamic state collection update triggers
    LaunchedEffect(localLatitude, localLongitude, currentHeading, lockedLocation) {
        webViewRef?.let { webView ->
            val targetLatVal = lockedLocation?.latitude ?: "null"
            val targetLonVal = lockedLocation?.longitude ?: "null"
            val targetNameVal = lockedLocation?.name?.replace("'", "\\'") ?: ""
            
            webView.evaluateJavascript(
                "updateMapState($localLatitude, $localLongitude, $currentHeading, $targetLatVal, $targetLonVal, '$targetNameVal');",
                null
            )
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(280.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(NaturalCard)
            .testTag("interactive_leaf_map_view"),
        contentAlignment = Alignment.Center
    ) {
        AndroidView(
            factory = { ctx ->
                WebView(ctx).apply {
                    webViewClient = WebViewClient()
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.cacheMode = WebSettings.LOAD_DEFAULT
                    loadDataWithBaseURL("https://openstreetmap.org", htmlContent, "text/html", "UTF-8", null)
                    webViewRef = this
                }
            },
            modifier = Modifier.fillMaxSize(),
            update = { /* Updates are performed responsively in LaunchedEffect */ }
        )

        // HUD overlay elements inside map frame
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(12.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.background.copy(alpha = 0.9f))
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Text(
                text = "GPS HDOP Connection Active",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = NaturalPrimary
            )
            Text(
                text = String.format("Center: %.4f°, %.4f°", localLatitude, localLongitude),
                fontSize = 10.sp,
                color = NaturalSecondary
            )
        }

        // Floating orientation toggle / map utility overlay
        Column(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SmallFloatingActionButton(
                onClick = {
                    webViewRef?.evaluateJavascript("map.setView([$localLatitude, $localLongitude], 16);", null)
                },
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = NaturalPrimary,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.size(36.dp).testTag("recenter_gps_map")
            ) {
                Icon(imageVector = Icons.Default.MyLocation, contentDescription = "Recenter Map", modifier = Modifier.size(16.dp))
            }
        }
    }
}
