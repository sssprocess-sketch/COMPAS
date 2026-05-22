package com.example.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cached
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CompassCalibration
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.*
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun CalibrationView(
    viewModel: CompassViewModel,
    modifier: Modifier = Modifier
) {
    val progress by viewModel.calibrationProgress.collectAsStateWithLifecycle()
    val step by viewModel.calibrationStep.collectAsStateWithLifecycle()
    val isSimulatorMode by viewModel.isSimulatorMode.collectAsStateWithLifecycle()

    // Animation for tracing path on the figure-eight
    val infiniteTransition = rememberInfiniteTransition(label = "FigureEightTrace")
    val alphaAnim by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 2f * Math.PI.toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(3000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "TraceAlpha"
    )

    Card(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
            .windowInsetsPadding(WindowInsets.safeContent),
        colors = CardDefaults.cardColors(containerColor = NaturalBackground),
        shape = RoundedCornerShape(28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Header Action Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.CompassCalibration,
                        contentDescription = null,
                        tint = NaturalPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Device Calibration",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = NaturalDarkHeader
                    )
                }

                IconButton(
                    onClick = { viewModel.cancelCalibration() },
                    modifier = Modifier.testTag("close_calibration_button")
                ) {
                    Icon(imageVector = Icons.Default.Close, contentDescription = "Cancel", tint = NaturalSecondary)
                }
            }

            // Interactive Progress Guide Graphic
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center
            ) {
                when (step) {
                    1 -> {
                        // Step 1: Stability Check
                        CircularProgressIndicator(
                            color = NaturalPrimary,
                            strokeWidth = 4.dp,
                            modifier = Modifier.size(72.dp)
                        )
                        Spacer(modifier = Modifier.height(24.dp))
                        Text(
                            text = "Checking Device Stability",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = NaturalOnBackground
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Keep your device horizontally flat and steady. Confirming sensor connection...",
                            fontSize = 13.sp,
                            color = NaturalSecondary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                    2 -> {
                        // Step 2: Lemniscate Motion Trace Path
                        Box(
                            modifier = Modifier
                                .size(width = 280.dp, height = 150.dp)
                                .testTag("figure_eight_canvas"),
                            contentAlignment = Alignment.Center
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val w = size.width
                                val h = size.height
                                val midX = w / 2f
                                val midY = h / 2f
                                val a = w * 0.35f // Lemniscate of Bernoulli parameter

                                val path = Path()
                                // Generate Bernoulli lemniscate points:
                                // x = a * cos(t) / (1 + sin^2(t))
                                // y = a * sin(t) * cos(t) / (1 + sin^2(t))
                                for (i in 0..100) {
                                    val t = (i / 100f) * 2f * Math.PI.toFloat()
                                    val denom = (1f + sin(t) * sin(t))
                                    val x = midX + (a * cos(t)) / denom
                                    val y = midY + (a * sin(t) * cos(t)) / denom
                                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                                }
                                path.close()

                                // Draw background path
                                drawPath(
                                    path = path,
                                    color = NaturalCard,
                                    style = Stroke(width = 6f, cap = StrokeCap.Round)
                                )

                                // Draw tracing position point
                                val animDenom = (1f + sin(alphaAnim) * sin(alphaAnim))
                                val traceX = midX + (a * cos(alphaAnim)) / animDenom
                                val traceY = midY + (a * sin(alphaAnim) * cos(alphaAnim)) / animDenom
                                
                                drawCircle(
                                    color = NaturalPrimary,
                                    radius = 12f,
                                    center = Offset(traceX, traceY)
                                )
                                drawCircle(
                                    color = NaturalPrimary.copy(alpha = 0.3f),
                                    radius = 24f,
                                    center = Offset(traceX, traceY)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "Tilt & Wave in Figure-8",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = NaturalOnBackground
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Rotate the device in three dimensions tracing the figure-8 trajectory. This calibrates internal tri-axis magnetometers against ambient electromagnetic noise fields.",
                            fontSize = 12.sp,
                            color = NaturalSecondary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )

                        Spacer(modifier = Modifier.height(16.dp))
                        
                        // Progress bar indicators
                        Column(modifier = Modifier.width(200.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Calibration Progress", fontSize = 11.sp, color = NaturalSecondary)
                                Text("${progress.toInt()}%", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = NaturalPrimary)
                            }
                            LinearProgressIndicator(
                                progress = { progress / 100f },
                                modifier = Modifier.fillMaxWidth().height(8.dp),
                                color = NaturalPrimary,
                                trackColor = NaturalCard,
                                strokeCap = StrokeCap.Round
                            )
                        }

                        // Web Emulator / Simulator Manual Wave trigger button
                        Spacer(modifier = Modifier.height(20.dp))
                        Button(
                            onClick = { viewModel.simulateProgressTrigger() },
                            colors = ButtonDefaults.buttonColors(containerColor = NaturalCard, contentColor = NaturalDarkHeader),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("simulate_wave_button")
                        ) {
                            Icon(imageVector = Icons.Default.Cached, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Simulate Sensor Rotation Movement",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    3 -> {
                        // Step 3: Success Completed
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "Success",
                            tint = NaturalPrimary,
                            modifier = Modifier.size(72.dp)
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        Text(
                            text = "Sensors Fully Calibrated!",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = NaturalPrimary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Dynamic tri-axis alignment vectors recorded. Magnetic North correction offset successfully calibrated and loaded into active dial guides.",
                            fontSize = 12.sp,
                            color = NaturalSecondary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }
            }

            // Bottom Buttons Action block
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (step == 3) {
                    Button(
                        onClick = { viewModel.confirmAndApplyCalibration() },
                        colors = ButtonDefaults.buttonColors(containerColor = NaturalPrimary),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("apply_calibration_button")
                    ) {
                        Text(
                            text = "Apply Calibration Correction",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = Color.White
                        )
                    }
                } else {
                    OutlinedButton(
                        onClick = { viewModel.cancelCalibration() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = NaturalSecondary)
                    ) {
                        Text("Abort Calibration Tool")
                    }
                }
            }
        }
    }
}
