package com.example.ui.spatial

import android.Manifest
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.view.Display
import android.view.Surface
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.EditLocationAlt
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Sensors
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.spatial.scan.ArCoreSupportStatus
import com.example.spatial.scan.DeviceScanCapability
import com.example.spatial.scan.ScanSectorSample
import com.example.ui.viewmodel.AtharUiState
import kotlin.math.roundToInt

private enum class ScanStep {
    PRE_CHECK,
    SCANNING
}

@Composable
fun CameraScanScreen(
    roomId: String,
    uiState: AtharUiState,
    capability: DeviceScanCapability,
    onBack: () -> Unit,
    onFinishScanAndMerge: (roomId: String, samples: List<ScanSectorSample>, capability: DeviceScanCapability) -> Unit,
    onOpenManualEditor: (roomId: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val room = uiState.rooms.find { it.id == roomId }

    var step by remember { mutableStateOf(ScanStep.PRE_CHECK) }
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var currentAzimuthDeg by remember { mutableFloatStateOf(0f) }
    var currentPitchDeg by remember { mutableFloatStateOf(0f) }
    var currentSector by remember { mutableIntStateOf(0) }
    val samples = remember { mutableStateListOf<ScanSectorSample>() }
    val coveredSectors = remember(samples.size) { samples.map { it.sectorIndex }.distinct().toSet() }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        if (granted) {
            step = ScanStep.SCANNING
        }
    }

    if (step == ScanStep.SCANNING && hasCameraPermission) {
        DisposableEffect(Unit) {
            val sensorManager = context.getSystemService(SensorManager::class.java)
            val displayManager = context.getSystemService(DisplayManager::class.java)
            val rotSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)

            val listener = object : SensorEventListener {
                private val rotMatrix = FloatArray(9)
                private val remapped = FloatArray(9)
                private val orientation = FloatArray(3)

                override fun onSensorChanged(event: SensorEvent?) {
                    if (event?.sensor?.type != Sensor.TYPE_ROTATION_VECTOR) return
                    SensorManager.getRotationMatrixFromVector(rotMatrix, event.values)
                    val rotation = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: Surface.ROTATION_0
                    when (rotation) {
                        Surface.ROTATION_90 -> SensorManager.remapCoordinateSystem(
                            rotMatrix, SensorManager.AXIS_Y, SensorManager.AXIS_MINUS_X, remapped
                        )
                        Surface.ROTATION_180 -> SensorManager.remapCoordinateSystem(
                            rotMatrix, SensorManager.AXIS_MINUS_X, SensorManager.AXIS_MINUS_Y, remapped
                        )
                        Surface.ROTATION_270 -> SensorManager.remapCoordinateSystem(
                            rotMatrix, SensorManager.AXIS_MINUS_Y, SensorManager.AXIS_X, remapped
                        )
                        else -> System.arraycopy(rotMatrix, 0, remapped, 0, 9)
                    }
                    SensorManager.getOrientation(remapped, orientation)
                    val deg = ((Math.toDegrees(orientation[0].toDouble()).toFloat() + 360f) % 360f)
                    val pitch = Math.toDegrees(orientation[1].toDouble()).toFloat()
                    currentAzimuthDeg = deg
                    currentPitchDeg = pitch
                    val sector = ((deg / 45f).toInt()) % 8
                    currentSector = sector

                    if (samples.none { it.sectorIndex == sector }) {
                        samples.add(
                            ScanSectorSample(
                                sectorIndex = sector,
                                pitchDeg = pitch,
                                estimatedWallDistanceMeters = if (capability.depthApiSupported) 2.2f else null,
                                hasArPlaneOrDepth = capability.canUseFullArCore && capability.depthApiSupported
                            )
                        )
                    }
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
            }

            if (rotSensor != null) {
                sensorManager.registerListener(listener, rotSensor, SensorManager.SENSOR_DELAY_UI)
            }
            onDispose {
                sensorManager?.unregisterListener(listener)
            }
        }
    }

    if (step == ScanStep.PRE_CHECK) {
        LazyColumn(
            modifier = modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                    Column {
                        Text("المسح المكاني الموجه", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            room?.name ?: "الغرفة",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Explanation Card
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("كيف يعمل المسح المكاني؟", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            "قف في منتصف الغرفة وحرّك الهاتف ببطء عبر الزوايا والجدران الثماني لتجميع بيانات التغطية المكانية والاتجاه.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                text = "تنبيه الدقة: صور الغرفة وحدها لا تثبت دقة هندسية كاملة. عند نقص بيانات العمق أو عدم اكتمال التغطية سيُفتح المحرر اليدوي لإكمال الجدران الناقصة دون حذف الأجزاء السليمة.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            }

            // Device Compatibility Diagnostic Card
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("فحص توافق الجهاز", style = MaterialTheme.typography.titleMedium)
                        CapabilityRow("كاميرا الهاتف", if (capability.hasCamera) "متوفرة" else "غير متوفرة", capability.hasCamera)
                        CapabilityRow(
                            "تتبع ARCore",
                            capability.arCoreStatus.arabicLabel,
                            capability.arCoreStatus == ArCoreSupportStatus.SUPPORTED_INSTALLED
                        )
                        CapabilityRow(
                            "استشعار العمق Depth API",
                            if (capability.depthApiSupported) "مدعوم" else "غير مدعوم — سيتم استخدام التغطية الموجهة + الإكمال اليدوي",
                            capability.depthApiSupported
                        )
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            if (hasCameraPermission) {
                                step = ScanStep.SCANNING
                            } else {
                                permissionLauncher.launch(Manifest.permission.CAMERA)
                            }
                        },
                        enabled = capability.hasCamera,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("start_camera_scan_button")
                    ) {
                        Icon(Icons.Outlined.CameraAlt, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            if (capability.canUseFullArCore) "بدء المسح المكاني الموجه"
                            else "بدء المسح المساعد (مع إكمال يدوي)"
                        )
                    }

                    OutlinedButton(
                        onClick = { onOpenManualEditor(roomId) },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("fallback_manual_editor_button")
                    ) {
                        Icon(Icons.Outlined.EditLocationAlt, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("بناء أو تعديل الغرفة يدويًا مباشرة")
                    }
                }
            }
        }
    } else {
        // Active Guided CameraX + Sensor/ARCore Sweep View
        Box(modifier = modifier.fillMaxSize()) {
            if (hasCameraPermission) {
                AndroidView(
                    factory = { ctx ->
                        val previewView = PreviewView(ctx)
                        val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                        cameraProviderFuture.addListener({
                            runCatching {
                                val cameraProvider = cameraProviderFuture.get()
                                val preview = Preview.Builder().build().also {
                                    it.surfaceProvider = previewView.surfaceProvider
                                }
                                cameraProvider.unbindAll()
                                cameraProvider.bindToLifecycle(
                                    lifecycleOwner,
                                    CameraSelector.DEFAULT_BACK_CAMERA,
                                    preview
                                )
                            }
                        }, ContextCompat.getMainExecutor(ctx))
                        previewView
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Top HUD
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(14.dp)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { step = ScanStep.PRE_CHECK }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "إيقاف المسح")
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "التغطية المكانية: ${(coveredSectors.size * 100 / 8)}%",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                "زاوية الاتجاه: ${currentAzimuthDeg.roundToInt()}° • قطاع ${currentSector + 1} من 8",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = Icons.Outlined.Sensors,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    LinearProgressIndicator(
                        progress = { coveredSectors.size / 8f },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Center 8-Sector Spatial Coverage Ring
            Canvas(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(180.dp)
            ) {
                val radius = size.minDimension * 0.42f
                val topLeft = Offset((size.width - radius * 2f) * 0.5f, (size.height - radius * 2f) * 0.5f)
                val arcSize = Size(radius * 2f, radius * 2f)
                for (sector in 0 until 8) {
                    val startAngle = sector * 45f - 90f
                    val isCovered = sector in coveredSectors
                    val isCurrent = sector == currentSector
                    drawArc(
                        color = when {
                            isCovered -> Color(0xFF82966B)
                            isCurrent -> Color(0xFFB69B65)
                            else -> Color.White.copy(alpha = 0.4f)
                        },
                        startAngle = startAngle + 3f,
                        sweepAngle = 39f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = if (isCurrent) 16f else 10f)
                    )
                }
            }

            // Bottom Controls
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(14.dp)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = {
                                val nextSector = (0 until 8).firstOrNull { it !in coveredSectors } ?: currentSector
                                samples.add(
                                    ScanSectorSample(
                                        sectorIndex = nextSector,
                                        pitchDeg = currentPitchDeg,
                                        estimatedWallDistanceMeters = if (capability.depthApiSupported) 2.1f else null,
                                        hasArPlaneOrDepth = capability.canUseFullArCore && capability.depthApiSupported
                                    )
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("capture_sector_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("التقاط زاوية (${coveredSectors.size}/8)")
                        }
                        Button(
                            onClick = {
                                onFinishScanAndMerge(roomId, samples.toList(), capability)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("finish_scan_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("معالجة النموذج")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CapabilityRow(
    title: String,
    value: String,
    ok: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(
                        if (ok) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.tertiaryContainer
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (ok) Icons.Outlined.CheckCircle else Icons.Outlined.WarningAmber,
                    contentDescription = null,
                    tint = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.size(16.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(
                    value,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
