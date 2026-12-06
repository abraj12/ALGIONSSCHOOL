package com.algions.schoolmanagement.dashboard.scanner

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.util.Size
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview as CameraPreview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.VideocamOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.algions.schoolmanagement.ui.components.AlgionsCard
import com.algions.schoolmanagement.ui.components.AlgionsPrimaryButton
import com.algions.schoolmanagement.ui.components.AlgionsSecondaryButton
import com.algions.schoolmanagement.ui.theme.AlgionsColors
import com.algions.schoolmanagement.ui.theme.AlgionsRadius
import com.algions.schoolmanagement.ui.theme.AlgionsSpacing
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

internal class QrScanCooldownTracker(
    private val cooldownMillis: Long = 2500L,
    private val clock: () -> Long = { System.currentTimeMillis() },
) {
    private var lastValue: String? = null
    private var lastTimestamp: Long = 0L

    fun shouldProcess(rawCode: String): Boolean {
        val code = rawCode.trim()
        if (code.isEmpty()) return false
        val now = clock()
        if (code == lastValue && (now - lastTimestamp) <= cooldownMillis) {
            return false
        }
        lastValue = code
        lastTimestamp = now
        return true
    }
}

@Composable
fun QrScannerScreen(
    onCodeScanned: (String) -> Unit,
    statusMessage: String?,
    isErrorStatus: Boolean = false,
    onSwitchToManual: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    var hasRequestedPermission by rememberSaveable { mutableStateOf(false) }
    var cameraErrorMessage by remember { mutableStateOf<String?>(null) }

    val hasCameraHardware = remember {
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasCameraPermission = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.CAMERA,
                ) == PackageManager.PERMISSION_GRANTED
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasCameraPermission = granted
        hasRequestedPermission = true
    }

    LaunchedEffect(hasCameraHardware) {
        if (hasCameraHardware && !hasCameraPermission && !hasRequestedPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val activity = context as? Activity
    val shouldShowRationale = activity != null &&
        ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.CAMERA)
    val isPermanentlyDenied = !hasCameraPermission && hasRequestedPermission && !shouldShowRationale

    fun openAppSettings() {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    when {
        !hasCameraHardware || cameraErrorMessage != null -> {
            QrScannerFallbackCard(
                icon = Icons.Outlined.VideocamOff,
                title = "Camera unavailable",
                message = cameraErrorMessage
                    ?: "This device does not expose a compatible camera for QR scanning.",
                primaryLabel = null,
                onPrimaryClick = null,
                onSwitchToManual = onSwitchToManual,
                modifier = modifier,
            )
        }

        !hasCameraPermission -> {
            QrScannerFallbackCard(
                icon = Icons.Outlined.CameraAlt,
                title = "Camera permission needed",
                message = if (isPermanentlyDenied) {
                    "Camera access is disabled in system settings. Enable camera permission for ALGIONS SCHOOL to scan student ID QR codes, or switch to manual roll-call."
                } else {
                    "Allow camera access to scan student ID card QR codes for instant check-in."
                },
                primaryLabel = if (isPermanentlyDenied) "Open settings" else "Allow camera",
                primaryIcon = if (isPermanentlyDenied) Icons.Outlined.Settings else Icons.Outlined.CameraAlt,
                onPrimaryClick = {
                    if (isPermanentlyDenied) {
                        openAppSettings()
                    } else {
                        permissionLauncher.launch(Manifest.permission.CAMERA)
                    }
                },
                onSwitchToManual = onSwitchToManual,
                modifier = modifier,
            )
        }

        else -> {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .background(Color.Black),
                contentAlignment = Alignment.Center,
            ) {
                CameraPreviewWithAnalyzer(
                    onCodeScanned = onCodeScanned,
                    onCameraError = { err -> cameraErrorMessage = err },
                )

                Box(
                    modifier = Modifier
                        .size(230.dp)
                        .border(2.5.dp, Color.White, RoundedCornerShape(AlgionsRadius.dialog)),
                )

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(AlgionsSpacing.lg),
                    verticalArrangement = Arrangement.spacedBy(AlgionsSpacing.sm),
                ) {
                    val bannerBg = when {
                        isErrorStatus -> AlgionsColors.Error
                        statusMessage != null -> AlgionsColors.Success
                        else -> Color.Black.copy(alpha = 0.72f)
                    }
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(AlgionsRadius.md),
                        color = bannerBg,
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                    ) {
                        Text(
                            text = statusMessage ?: "Align a student ID QR code inside the frame",
                            color = Color.White,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(AlgionsSpacing.md),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QrScannerFallbackCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    message: String,
    primaryLabel: String?,
    primaryIcon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    onPrimaryClick: (() -> Unit)?,
    onSwitchToManual: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(AlgionsColors.Background)
            .padding(AlgionsSpacing.xl),
        contentAlignment = Alignment.Center,
    ) {
        AlgionsCard(
            modifier = Modifier.widthIn(max = 420.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .background(AlgionsColors.SurfaceSubtle, RoundedCornerShape(AlgionsRadius.md)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = AlgionsColors.Primary,
                        modifier = Modifier.size(26.dp),
                    )
                }
                Spacer(modifier = Modifier.height(AlgionsSpacing.md))
                Text(
                    text = title,
                    color = AlgionsColors.TextPrimary,
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(AlgionsSpacing.xs))
                Text(
                    text = message,
                    color = AlgionsColors.TextSecondary,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(AlgionsSpacing.lg))
                if (primaryLabel != null && onPrimaryClick != null) {
                    AlgionsPrimaryButton(
                        text = primaryLabel,
                        onClick = onPrimaryClick,
                        icon = primaryIcon,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(modifier = Modifier.height(AlgionsSpacing.sm))
                }
                AlgionsSecondaryButton(
                    text = "Switch to manual roll-call",
                    onClick = onSwitchToManual,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@OptIn(ExperimentalGetImage::class)
@Composable
private fun CameraPreviewWithAnalyzer(
    onCodeScanned: (String) -> Unit,
    onCameraError: (String) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val onCodeScannedState = rememberUpdatedState(onCodeScanned)
    val onCameraErrorState = rememberUpdatedState(onCameraError)
    val cooldownTracker = remember { QrScanCooldownTracker() }

    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }
    val cameraExecutor = remember { Executors.newSingleThreadExecutor() }
    val scanner = remember { BarcodeScanning.getClient() }
    val isDisposed = remember { AtomicBoolean(false) }

    DisposableEffect(lifecycleOwner) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        var boundProvider: ProcessCameraProvider? = null

        cameraProviderFuture.addListener(
            {
                if (isDisposed.get()) return@addListener
                val cameraProvider = try {
                    cameraProviderFuture.get()
                } catch (_: Exception) {
                    onCameraErrorState.value("Unable to initialize the camera. Switch to manual roll-call.")
                    return@addListener
                }
                boundProvider = cameraProvider

                val preview = CameraPreview.Builder().build().also {
                    it.setSurfaceProvider(previewView.surfaceProvider)
                }

                val analysis = ImageAnalysis.Builder()
                    .setResolutionSelector(
                        ResolutionSelector.Builder()
                            .setResolutionStrategy(
                                ResolutionStrategy(
                                    Size(1280, 720),
                                    ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER,
                                ),
                            )
                            .build(),
                    )
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()

                analysis.setAnalyzer(cameraExecutor) { imageProxy ->
                    val mediaImage = imageProxy.image
                    if (mediaImage != null && !isDisposed.get()) {
                        val inputImage = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
                        scanner.process(inputImage)
                            .addOnSuccessListener { barcodes ->
                                if (isDisposed.get()) return@addOnSuccessListener
                                val value = barcodes.firstNotNullOfOrNull { it.rawValue }
                                if (value != null && cooldownTracker.shouldProcess(value)) {
                                    onCodeScannedState.value(value)
                                }
                            }
                            .addOnCompleteListener { imageProxy.close() }
                    } else {
                        imageProxy.close()
                    }
                }

                try {
                    cameraProvider.unbindAll()
                    cameraProvider.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        preview,
                        analysis,
                    )
                } catch (_: Exception) {
                    onCameraErrorState.value("Back camera is busy or unavailable on this device.")
                }
            },
            ContextCompat.getMainExecutor(context),
        )

        onDispose {
            isDisposed.set(true)
            runCatching { boundProvider?.unbindAll() }
            cameraExecutor.shutdown()
            runCatching { scanner.close() }
        }
    }

    AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
}
