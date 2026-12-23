package com.triplecam.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FlipCameraAndroid
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import android.graphics.Bitmap
import androidx.compose.foundation.border
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.util.Locale

private val Ink = Color(0xFF080A0F)
private val Panel = Color(0xFF151923)
private val Accent = Color(0xFFFF3B4E)
private val Muted = Color(0xFF9BA4B4)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(8, 10, 15)
        window.navigationBarColor = android.graphics.Color.rgb(8, 10, 15)
        setContent { TripleCamApp() }
    }
}

@Composable
private fun TripleCamApp() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var hasPermissions by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        hasPermissions = result[Manifest.permission.CAMERA] == true && result[Manifest.permission.RECORD_AUDIO] == true
    }
    var liveFrame by remember { mutableStateOf<Bitmap?>(null) }
    var cameraController by remember { mutableStateOf<CameraController?>(null) }
    var recording by remember { mutableStateOf(false) }
    var cameraReady by remember { mutableStateOf(false) }
    var exporting by remember { mutableStateOf(false) }
    var elapsed by remember { mutableLongStateOf(0L) }
    var status by remember { mutableStateOf("Ready to capture") }
    var frontCamera by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var selectedFps by remember { mutableIntStateOf(30) }
    var selectedQuality by remember { mutableStateOf("1080p") }
    var includeAudio by remember { mutableStateOf(true) }

    LaunchedEffect(recording) {
        while (recording) {
            delay(1000)
            elapsed += 1000
        }
    }

    LaunchedEffect(hasPermissions, frontCamera, selectedQuality, selectedFps) {
        cameraReady = false
        if (hasPermissions) {
            status = "Opening camera…"
            val controller = CameraController(context, lifecycleOwner)
            cameraController = controller
            controller.bind(frontCamera, selectedQuality, selectedFps, onFrame = { frame -> liveFrame = frame }, onStatus = { message ->
                status = message
                cameraReady = message == "Ready to capture"
            })
        }
    }

    MaterialTheme(colorScheme = darkColorScheme(background = Ink, surface = Panel, primary = Accent, onBackground = Color.White, onSurface = Color.White)) {
        Surface(Modifier.fillMaxSize(), color = Ink) {
            Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("TRIPLE CAM", fontSize = 21.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                        Text("ONE TAKE. THREE FORMATS.", color = Muted, fontSize = 10.sp, letterSpacing = 1.5.sp)
                    }
                    IconButton(enabled = !recording && !exporting, onClick = { showSettings = true }) { Icon(Icons.Default.Settings, contentDescription = "Settings", tint = Color.White) }
                    IconButton(enabled = cameraReady && !recording && !exporting, onClick = { frontCamera = !frontCamera }) { Icon(Icons.Default.FlipCameraAndroid, contentDescription = "Switch camera", tint = Color.White) }
                }
                Spacer(Modifier.height(12.dp))
                Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    if (hasPermissions) {
                        BoxWithConstraints(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            val verticalHeight = maxHeight * 0.37f
                            val landscapeHeight = maxHeight * 0.29f
                            val squareSize = maxHeight * 0.29f
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                RatioPreview(
                                    liveFrame, "9:16", "VERTICAL",
                                    verticalHeight * (9f / 16f), 9f / 16f
                                )
                                RatioPreview(
                                    liveFrame, "16:9", "LANDSCAPE",
                                    landscapeHeight * (16f / 9f), 16f / 9f
                                )
                                RatioPreview(
                                    liveFrame, "1:1", "SQUARE",
                                    squareSize, 1f
                                )
                            }
                        }
                        if (recording) {
                            Row(Modifier.align(Alignment.TopEnd).padding(12.dp).background(Color(0xCC10131A), RoundedCornerShape(20.dp)).padding(horizontal = 12.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(8.dp).background(Accent, CircleShape))
                                Spacer(Modifier.width(7.dp))
                                Text(formatTime(elapsed), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                        }
                    } else {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Camera and microphone access", fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(8.dp))
                            Text("Allow both permissions to start recording.", color = Muted)
                            Spacer(Modifier.height(12.dp))
                            Button(onClick = { permissionLauncher.launch(arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)) }) { Text("Grant permissions") }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(if (exporting) "EXPORTING 3 FORMATS" else status, color = if (exporting) Color(0xFFFFC857) else Muted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        Text("$selectedQuality  •  $selectedFps FPS  •  " + if (includeAudio) "MIC ON" else "MIC OFF", color = Color.White, fontSize = 12.sp)
                    }
                    Icon(Icons.Default.VideoLibrary, contentDescription = null, tint = Muted)
                }
                Spacer(Modifier.height(12.dp))
                Box(Modifier.fillMaxWidth().height(88.dp), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(76.dp).background(Color.White, CircleShape).padding(7.dp).background(Accent, CircleShape))
                    IconButton(
                        enabled = hasPermissions && !exporting && (recording || cameraReady),
                        onClick = {
                            if (!recording) {
                                status = "Recording master video…"
                                cameraController?.startRecording(includeAudio) { file ->
                                    recording = false
                                    exporting = true
                                    TripleExporter(context).export(file) { message, done ->
                                        status = message
                                        exporting = !done
                                    }
                                }
                                recording = true
                                elapsed = 0
                            } else {
                                cameraController?.stopRecording()
                                recording = false
                                status = "Finalizing master video…"
                            }
                        },
                        modifier = Modifier.size(76.dp)
                    ) {
                        Box(Modifier.size(if (recording) 26.dp else 27.dp).background(Color.White, RoundedCornerShape(if (recording) 6.dp else 14.dp)))
                    }
                }
                Text(if (recording) "TAP TO STOP" else if (exporting) "EXPORTING…" else "TAP TO RECORD", color = Muted, fontSize = 10.sp, letterSpacing = 2.sp)
                Spacer(Modifier.height(6.dp))
            }
        }
        if (showSettings) {
            AlertDialog(
                onDismissRequest = { showSettings = false },
                title = { Text("Camera settings") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Resolution", color = Muted)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("720p", "1080p", "4K").forEach { value ->
                                FilterChip(selected = selectedQuality == value, onClick = { selectedQuality = value }, label = { Text(value) })
                            }
                        }
                        Text("Frame rate", color = Muted)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(24, 30, 60).forEach { value ->
                                FilterChip(selected = selectedFps == value, onClick = { selectedFps = value }, label = { Text("$value FPS") })
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Record microphone", Modifier.weight(1f))
                            Switch(checked = includeAudio, onCheckedChange = { includeAudio = it })
                        }
                        Text("Camera profile options are device-dependent. Unsupported modes must fall back to a supported profile.", color = Muted, fontSize = 11.sp)
                    }
                },
                confirmButton = { TextButton(onClick = { showSettings = false }) { Text("Done") } }
            )
        }
    }
}

@Composable
private fun RatioPreview(
    bitmap: Bitmap?,
    ratio: String,
    label: String,
    width: androidx.compose.ui.unit.Dp,
    aspect: Float
) {
    Box(
        Modifier.width(width).aspectRatio(aspect)
            .background(Color(0xFF202632), RoundedCornerShape(10.dp))
            .border(1.5.dp, Color.White.copy(alpha = 0.82f), RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null && !bitmap.isRecycled) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "$ratio live camera crop",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            Text("LIVE", color = Color.White.copy(alpha = 0.65f), fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
        Column(
            Modifier.align(Alignment.BottomStart)
                .background(Color(0xB8000000), RoundedCornerShape(topEnd = 7.dp))
                .padding(horizontal = 7.dp, vertical = 4.dp)
        ) {
            Text(ratio, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
            Text(label, color = Color.White.copy(alpha = 0.85f), fontSize = 7.sp, letterSpacing = 0.8.sp)
        }
    }
}

private fun formatTime(ms: Long): String {
    val total = ms / 1000
    return String.format(Locale.US, "%02d:%02d", total / 60, total % 60)
}
