package com.example.mictester

import android.Manifest
import android.media.AudioDeviceInfo
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.mictester.ui.theme.MicTesterTheme
import kotlin.math.sin

class MainActivity : ComponentActivity() {
    private val hasAudioPermission = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val permissionLauncher = registerForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ) { result ->
            hasAudioPermission.value = result[Manifest.permission.RECORD_AUDIO] == true
        }

        setContent {
            MicTesterTheme {
                MicTesterApp(hasPermission = hasAudioPermission.value)
            }
        }

        val permissions = mutableListOf(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            permissions.add(Manifest.permission.BLUETOOTH_CONNECT)
        }
        permissionLauncher.launch(permissions.toTypedArray())
    }
}

enum class AppState { IDLE, RECORDING, PLAYING }

@Composable
fun MicTesterApp(
    hasPermission: Boolean,
    vm: MicTesterViewModel = viewModel()
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "Mic Tester",
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp
                ),
                color = MaterialTheme.colorScheme.onBackground
            )

            Text(
                text = "Record & play back from any microphone",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp)
            )

            Spacer(modifier = Modifier.height(28.dp))

            if (!hasPermission) {
                PermissionCard()
                return@Scaffold
            }

            MicrophoneSelector(
                microphones = vm.microphones,
                selectedIndex = vm.selectedMicIndex,
                onSelected = { vm.selectMicrophone(it) },
                onRefresh = { vm.refreshMicrophones() },
                enabled = vm.appState == AppState.IDLE
            )

            Spacer(modifier = Modifier.height(24.dp))

            WaveformCard(
                samples = vm.waveformSamples,
                amplitude = vm.amplitude,
                appState = vm.appState
            )

            Spacer(modifier = Modifier.height(32.dp))

            ControlPanel(
                appState = vm.appState,
                hasRecording = vm.hasRecording,
                onRecord = { vm.startRecording() },
                onStopRecording = { vm.stopRecording() },
                onPlay = { vm.startPlayback() },
                onStopPlayback = { vm.stopPlayback() }
            )

            Spacer(modifier = Modifier.height(16.dp))

            StatusText(
                appState = vm.appState,
                durationText = vm.recordingDurationText
            )

            AnimatedVisibility(
                visible = vm.selectedMicIndex in vm.microphones.indices,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                if (vm.selectedMicIndex in vm.microphones.indices) {
                    Column {
                        Spacer(modifier = Modifier.height(24.dp))
                        MicrophoneDetails(vm.microphones[vm.selectedMicIndex])
                    }
                }
            }

            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

@Composable
fun PermissionCard() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer
        )
    ) {
        Column(
            modifier = Modifier.padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Filled.MicOff,
                contentDescription = null,
                modifier = Modifier.size(48.dp),
                tint = MaterialTheme.colorScheme.error
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Microphone Access Required",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onErrorContainer
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Please grant microphone permission in your device settings to use this app.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.7f),
                textAlign = TextAlign.Center
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MicrophoneSelector(
    microphones: List<AudioDeviceInfo>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    onRefresh: () -> Unit,
    enabled: Boolean
) {
    var expanded by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (selectedIndex >= 0) Icons.Filled.Mic else Icons.Filled.MicOff,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            ExposedDropdownMenuBox(
                expanded = expanded,
                onExpandedChange = { if (enabled) expanded = it },
                modifier = Modifier.weight(1f)
            ) {
                OutlinedTextField(
                    value = if (selectedIndex in microphones.indices)
                        micDisplayName(microphones[selectedIndex])
                    else
                        "No microphones found",
                    onValueChange = {},
                    readOnly = true,
                    enabled = enabled,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.Medium
                    ),
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                        .fillMaxWidth()
                )

                ExposedDropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false }
                ) {
                    microphones.forEachIndexed { index, device ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    micDisplayName(device),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            },
                            onClick = {
                                onSelected(index)
                                expanded = false
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.Mic,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        )
                    }
                    if (microphones.isEmpty()) {
                        DropdownMenuItem(
                            text = { Text("No microphones available") },
                            onClick = { expanded = false },
                            enabled = false
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            IconButton(
                onClick = onRefresh,
                enabled = enabled,
                colors = IconButtonDefaults.iconButtonColors(
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            ) {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = "Refresh microphones",
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
fun WaveformCard(
    samples: List<Float>,
    amplitude: Float,
    appState: AppState,
    modifier: Modifier = Modifier
) {
    val animatedAmplitude by animateFloatAsState(
        targetValue = amplitude,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 300f),
        label = "amplitude"
    )

    val accentColor = when (appState) {
        AppState.RECORDING -> MaterialTheme.colorScheme.error
        AppState.PLAYING -> MaterialTheme.colorScheme.primary
        AppState.IDLE -> MaterialTheme.colorScheme.outlineVariant
    }
    val animatedAccent by animateColorAsState(
        targetValue = accentColor,
        animationSpec = tween(400),
        label = "accent"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "waveAnim")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 2f * Math.PI.toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "phase"
    )

    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.02f,
        animationSpec = infiniteRepeatable(
            animation = tween(800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    val cardScale = if (appState == AppState.RECORDING) pulseScale else 1f

    Card(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 120.dp, max = 280.dp)
            .aspectRatio(1.8f)
            .scale(cardScale),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = if (appState != AppState.IDLE) 6.dp else 2.dp
        )
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            val samplesSnapshot = samples.toList()

            Canvas(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                val centerY = size.height / 2
                val w = size.width
                val h = size.height

                if (appState == AppState.RECORDING && samplesSnapshot.isNotEmpty()) {
                    val barWidth = 3.dp.toPx()
                    val gap = 1.5.dp.toPx()
                    val step = barWidth + gap
                    val maxBars = (w / step).toInt()
                    val startIdx = (samplesSnapshot.size - maxBars).coerceAtLeast(0)
                    val visibleSamples = samplesSnapshot.subList(startIdx, samplesSnapshot.size)

                    visibleSamples.forEachIndexed { index, sample ->
                        val x = index * step
                        val normalizedSample = (sample * 3f).coerceAtMost(1f)
                        val barHeight = (normalizedSample * h * 0.8f).coerceAtLeast(2.dp.toPx())
                        val alpha = 0.4f + 0.6f * (index.toFloat() / visibleSamples.size)

                        drawRoundRect(
                            color = animatedAccent.copy(alpha = alpha),
                            topLeft = Offset(x, centerY - barHeight / 2),
                            size = Size(barWidth, barHeight),
                            cornerRadius = CornerRadius(barWidth / 2)
                        )
                    }

                    val glowAlpha = (animatedAmplitude * 2f).coerceIn(0f, 0.3f)
                    drawRoundRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                animatedAccent.copy(alpha = glowAlpha),
                                Color.Transparent
                            ),
                            center = Offset(w * 0.8f, centerY),
                            radius = h * 0.8f
                        ),
                        topLeft = Offset.Zero,
                        size = Size(w, h)
                    )

                } else if (appState == AppState.PLAYING && samplesSnapshot.isNotEmpty()) {
                    val barWidth = 3.dp.toPx()
                    val gap = 1.5.dp.toPx()
                    val step = barWidth + gap
                    val maxBars = (w / step).toInt()

                    for (i in 0 until maxBars) {
                        val x = i * step
                        val sampleIdx = (i.toFloat() / maxBars * samplesSnapshot.size).toInt()
                            .coerceIn(0, samplesSnapshot.lastIndex)
                        val sample = (samplesSnapshot[sampleIdx] * 3f).coerceAtMost(1f)
                        val waveOffset = sin((phase + i * 0.08f).toDouble()).toFloat() * 0.15f
                        val barHeight = ((sample + waveOffset).coerceAtLeast(0.02f) * h * 0.8f)

                        val progress = i.toFloat() / maxBars
                        val alpha = 0.5f + 0.5f * sin((phase + progress * 6f).toDouble()).toFloat()

                        drawRoundRect(
                            color = animatedAccent.copy(alpha = alpha.coerceIn(0.3f, 1f)),
                            topLeft = Offset(x, centerY - barHeight / 2),
                            size = Size(barWidth, barHeight),
                            cornerRadius = CornerRadius(barWidth / 2)
                        )
                    }

                } else if (samplesSnapshot.isNotEmpty()) {
                    val barWidth = 2.5.dp.toPx()
                    val gap = 1.5.dp.toPx()
                    val step = barWidth + gap
                    val maxBars = (w / step).toInt()

                    for (i in 0 until maxBars) {
                        val x = i * step
                        val sampleIdx = (i.toFloat() / maxBars * samplesSnapshot.size).toInt()
                            .coerceIn(0, samplesSnapshot.lastIndex)
                        val sample = (samplesSnapshot[sampleIdx] * 3f).coerceAtMost(1f)
                        val barHeight = (sample * h * 0.6f).coerceAtLeast(2.dp.toPx())

                        drawRoundRect(
                            color = animatedAccent.copy(alpha = 0.5f),
                            topLeft = Offset(x, centerY - barHeight / 2),
                            size = Size(barWidth, barHeight),
                            cornerRadius = CornerRadius(barWidth / 2)
                        )
                    }

                } else {
                    val path = Path()
                    val waveAmplitude = 4.dp.toPx()
                    val waveLength = w / 3f
                    path.moveTo(0f, centerY)
                    var x = 0f
                    while (x <= w) {
                        val y = centerY + sin(((x / waveLength) * 2 * Math.PI + phase).toDouble()).toFloat() * waveAmplitude
                        path.lineTo(x, y)
                        x += 2f
                    }
                    drawPath(
                        path = path,
                        color = animatedAccent.copy(alpha = 0.4f),
                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }

            if (appState == AppState.RECORDING) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.error.copy(alpha = 0.15f))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val dotAlpha by rememberInfiniteTransition(label = "dot").animateFloat(
                        initialValue = 1f,
                        targetValue = 0.2f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(600),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "dotAlpha"
                    )
                    Icon(
                        imageVector = Icons.Filled.FiberManualRecord,
                        contentDescription = null,
                        modifier = Modifier.size(10.dp),
                        tint = MaterialTheme.colorScheme.error.copy(alpha = dotAlpha)
                    )
                    Text(
                        text = "REC",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        ),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            if (appState == AppState.RECORDING) {
                val levelWidth by animateFloatAsState(
                    targetValue = (amplitude * 3f).coerceAtMost(1f),
                    animationSpec = spring(dampingRatio = 0.5f, stiffness = 400f),
                    label = "level"
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 24.dp, vertical = 12.dp)
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(levelWidth)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        MaterialTheme.colorScheme.primary,
                                        MaterialTheme.colorScheme.error
                                    )
                                )
                            )
                    )
                }
            }
        }
    }
}

@Composable
fun ControlPanel(
    appState: AppState,
    hasRecording: Boolean,
    onRecord: () -> Unit,
    onStopRecording: () -> Unit,
    onPlay: () -> Unit,
    onStopPlayback: () -> Unit
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(32.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RecordButton(
            isRecording = appState == AppState.RECORDING,
            enabled = appState != AppState.PLAYING,
            onClick = {
                if (appState == AppState.RECORDING) onStopRecording() else onRecord()
            }
        )

        PlayButton(
            isPlaying = appState == AppState.PLAYING,
            enabled = appState != AppState.RECORDING && hasRecording,
            onClick = {
                if (appState == AppState.PLAYING) onStopPlayback() else onPlay()
            }
        )
    }
}

@Composable
fun RecordButton(isRecording: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val buttonColor = MaterialTheme.colorScheme.error

    Box(contentAlignment = Alignment.Center) {
        if (isRecording) {
            val infiniteTransition = rememberInfiniteTransition(label = "recBtn")
            val ringScale by infiniteTransition.animateFloat(
                initialValue = 1f,
                targetValue = 1.25f,
                animationSpec = infiniteRepeatable(
                    animation = tween(1000, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "ring"
            )
            val ringAlpha by infiniteTransition.animateFloat(
                initialValue = 0.5f,
                targetValue = 0f,
                animationSpec = infiniteRepeatable(
                    animation = tween(1000, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "ringAlpha"
            )
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .scale(ringScale)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.error.copy(alpha = ringAlpha))
            )
        }

        Box(
            modifier = Modifier
                .size(72.dp)
                .shadow(
                    elevation = if (isRecording) 12.dp else 4.dp,
                    shape = CircleShape,
                    ambientColor = if (isRecording) MaterialTheme.colorScheme.error else Color.Black,
                    spotColor = if (isRecording) MaterialTheme.colorScheme.error else Color.Black
                )
                .clip(CircleShape)
                .background(
                    if (enabled) buttonColor
                    else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
                ),
            contentAlignment = Alignment.Center
        ) {
            IconButton(
                onClick = onClick,
                enabled = enabled,
                modifier = Modifier.fillMaxSize()
            ) {
                Icon(
                    imageVector = if (isRecording) Icons.Filled.Stop else Icons.Filled.Mic,
                    contentDescription = if (isRecording) "Stop recording" else "Start recording",
                    modifier = Modifier.size(32.dp),
                    tint = if (enabled) Color.White
                    else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                )
            }
        }
    }
}

@Composable
fun PlayButton(isPlaying: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val disabledColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)

    Box(
        modifier = Modifier
            .size(72.dp)
            .shadow(
                elevation = if (isPlaying) 8.dp else 4.dp,
                shape = CircleShape,
                ambientColor = if (isPlaying) primaryColor else Color.Black,
                spotColor = if (isPlaying) primaryColor else Color.Black
            )
            .clip(CircleShape)
            .background(if (enabled) primaryColor else disabledColor),
        contentAlignment = Alignment.Center
    ) {
        IconButton(
            onClick = onClick,
            enabled = enabled,
            modifier = Modifier.fillMaxSize()
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                contentDescription = if (isPlaying) "Stop playback" else "Play recording",
                modifier = Modifier.size(32.dp),
                tint = if (enabled) Color.White
                else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
            )
        }
    }
}

@Composable
fun StatusText(appState: AppState, durationText: String?) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = when (appState) {
                AppState.IDLE -> if (durationText != null) "Ready to play back" else "Select a mic and tap record"
                AppState.RECORDING -> "Recording..."
                AppState.PLAYING -> "Playing back..."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = when (appState) {
                AppState.RECORDING -> MaterialTheme.colorScheme.error
                AppState.PLAYING -> MaterialTheme.colorScheme.primary
                AppState.IDLE -> MaterialTheme.colorScheme.onSurfaceVariant
            }
        )

        AnimatedVisibility(
            visible = durationText != null,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            if (durationText != null) {
                Text(
                    text = durationText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }
}

@Composable
fun MicrophoneDetails(device: AudioDeviceInfo) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Mic,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text(
                    text = "Device Details",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 14.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            )

            DetailRow("ID", device.id.toString())
            DetailRow("Type", deviceTypeName(device.type))
            DetailRow("Product Name", device.productName.toString().ifBlank { "Unknown" })
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                DetailRow("Address", device.address.ifBlank { "N/A" })
            }
            DetailRow("Sample Rates",
                device.sampleRates.takeIf { it.isNotEmpty() }
                    ?.joinToString(", ") { "${it}Hz" }
                    ?: "Default"
            )
            DetailRow("Channel Counts",
                device.channelCounts.takeIf { it.isNotEmpty() }
                    ?.joinToString(", ")
                    ?: "Default"
            )
        }
    }
}

@Composable
fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

fun micDisplayName(device: AudioDeviceInfo): String {
    val typeName = deviceTypeName(device.type)
    val productName = device.productName.toString()
    val base = if (productName.isNotBlank() && productName != typeName) {
        "$productName ($typeName)"
    } else {
        typeName
    }
    return "$base #${device.id}"
}

fun deviceTypeName(type: Int): String = when (type) {
    AudioDeviceInfo.TYPE_BUILTIN_MIC -> "Built-in Mic"
    AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> "Bluetooth SCO"
    AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> "Bluetooth A2DP"
    AudioDeviceInfo.TYPE_WIRED_HEADSET -> "Wired Headset"
    AudioDeviceInfo.TYPE_USB_DEVICE -> "USB Device"
    AudioDeviceInfo.TYPE_USB_ACCESSORY -> "USB Accessory"
    AudioDeviceInfo.TYPE_USB_HEADSET -> "USB Headset"
    AudioDeviceInfo.TYPE_TELEPHONY -> "Telephony"
    AudioDeviceInfo.TYPE_IP -> "IP"
    AudioDeviceInfo.TYPE_BUS -> "Bus"
    AudioDeviceInfo.TYPE_REMOTE_SUBMIX -> "Remote Submix"
    else -> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            when (type) {
                AudioDeviceInfo.TYPE_BLE_HEADSET -> "BLE Headset"
                AudioDeviceInfo.TYPE_BLE_SPEAKER -> "BLE Speaker"
                else -> "Audio Device ($type)"
            }
        } else {
            "Audio Device ($type)"
        }
    }
}
