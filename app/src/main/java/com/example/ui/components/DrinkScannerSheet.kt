package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.DrinkCatalog
import com.example.data.DrinkScanDraft
import com.example.data.DrinkTextParser
import com.example.ui.theme.Amber400
import com.example.ui.theme.Emerald400
import com.example.ui.theme.Emerald500
import com.example.ui.theme.Emerald950
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.OledBlack
import com.example.ui.theme.OledSurface
import com.example.ui.theme.Slate700
import com.example.ui.theme.Slate800
import com.example.ui.theme.Slate900
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.util.concurrent.Executors

/**
 * In-memory CameraX + bundled ML Kit Text Recognition scanner (zero Google Play Services).
 * Strict privacy rule: NO ImageCapture, NO disk writes, NO frame caching.
 * Only parsed text fields leave the analyzer.
 */
@OptIn(ExperimentalGetImage::class)
@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DrinkScannerSheet(
    onDraftConfirmed: (DrinkScanDraft) -> Unit,
    onManualEntry: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted -> hasCameraPermission = granted }

    var detectedDraft by remember { mutableStateOf<DrinkScanDraft?>(null) }
    var lastOcrPreview by remember { mutableStateOf("") }
    var cameraError by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = OledSurface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("SCAN CAN LABEL", style = MaterialTheme.typography.titleLarge)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Default.Lock, contentDescription = null, tint = Emerald400, modifier = Modifier.size(13.dp))
                        Text(
                            text = "IN-MEMORY OCR • ZERO IMAGES SAVED",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 10.sp,
                            color = Emerald400
                        )
                    }
                }
                IconButton(onClick = onDismiss, modifier = Modifier.testTag("close_drink_scanner")) {
                    Icon(Icons.Default.Close, contentDescription = "Close scanner")
                }
            }

            // Camera Viewfinder
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(OledBlack)
                    .border(
                        1.5.dp,
                        if (detectedDraft != null) Emerald400 else Slate800,
                        RoundedCornerShape(18.dp)
                    )
            ) {
                if (!hasCameraPermission) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null, tint = Emerald400, modifier = Modifier.size(44.dp))
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Point at Predator, Monster, or Red Bull cans to read brand, variant & size locally.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                            modifier = Modifier.testTag("drink_grant_camera_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Emerald500,
                                contentColor = OledBlack
                            )
                        ) {
                            Text("Enable Camera")
                        }
                    }
                } else {
                    val executor = remember { Executors.newSingleThreadExecutor() }
                    val recognizer = remember {
                        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
                    }
                    val previewView = remember {
                        PreviewView(context).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            scaleType = PreviewView.ScaleType.FILL_CENTER
                            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                        }
                    }

                    DisposableEffect(Unit) {
                        onDispose {
                            recognizer.close()
                            executor.shutdown()
                        }
                    }

                    DisposableEffect(lifecycleOwner) {
                        val providerFuture = ProcessCameraProvider.getInstance(context)
                        var providerRef: ProcessCameraProvider? = null
                        val listener = Runnable {
                            try {
                                val provider = providerFuture.get()
                                providerRef = provider
                                provider.unbindAll()

                                val preview = Preview.Builder().build().also {
                                    it.surfaceProvider = previewView.surfaceProvider
                                }

                                val analysis = ImageAnalysis.Builder()
                                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                    .build()

                                var lastAnalyzeMs = 0L
                                analysis.setAnalyzer(executor) { imageProxy ->
                                    val now = System.currentTimeMillis()
                                    if (now - lastAnalyzeMs < 350L) {
                                        imageProxy.close()
                                        return@setAnalyzer
                                    }
                                    val mediaImage = imageProxy.image
                                    if (mediaImage == null) {
                                        imageProxy.close()
                                        return@setAnalyzer
                                    }
                                    lastAnalyzeMs = now
                                    val input = InputImage.fromMediaImage(
                                        mediaImage,
                                        imageProxy.imageInfo.rotationDegrees
                                    )
                                    recognizer.process(input)
                                        .addOnSuccessListener { result ->
                                            val rawText = result.text
                                            if (rawText.isNotBlank()) {
                                                lastOcrPreview = rawText.replace('\n', ' ').take(60)
                                                DrinkTextParser.parse(rawText)?.let { draft ->
                                                    detectedDraft = draft
                                                }
                                            }
                                        }
                                        .addOnCompleteListener {
                                            // Immediate release — frame is never stored or cached
                                            imageProxy.close()
                                        }
                                }

                                provider.bindToLifecycle(
                                    lifecycleOwner,
                                    CameraSelector.DEFAULT_BACK_CAMERA,
                                    preview,
                                    analysis
                                )
                                cameraError = null
                            } catch (e: Exception) {
                                cameraError = "Camera unavailable — use Manual Entry"
                            }
                        }
                        providerFuture.addListener(listener, ContextCompat.getMainExecutor(context))
                        onDispose { providerRef?.unbindAll() }
                    }

                    AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())

                    // Subtle center targeting frame
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .fillMaxWidth(0.76f)
                            .height(180.dp)
                            .border(
                                1.5.dp,
                                if (detectedDraft != null) Emerald400 else Amber400.copy(alpha = 0.65f),
                                RoundedCornerShape(14.dp)
                            )
                    )

                    // Live Match Pill
                    val draft = detectedDraft
                    Surface(
                        color = OledBlack.copy(alpha = 0.82f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(12.dp)
                            .border(
                                1.dp,
                                if (draft != null) Emerald400 else Slate800,
                                RoundedCornerShape(12.dp)
                            )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (draft != null) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Emerald400, modifier = Modifier.size(18.dp))
                                Text(
                                    text = "${draft.brand} • ${draft.variant} • ${draft.volumeMl} ml",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = Emerald400
                                )
                            } else {
                                Text(
                                    text = cameraError ?: if (lastOcrPreview.isBlank()) {
                                        "Align can logo or nutrition panel..."
                                    } else {
                                        "Reading: $lastOcrPreview"
                                    },
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 11.sp,
                                    color = Amber400,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            // Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onManualEntry,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("drink_manual_entry_button"),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Slate700)
                ) {
                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Manual")
                }
                Button(
                    onClick = {
                        val draft = detectedDraft ?: DrinkCatalog.presetFor("Monster", "Zero Ultra", 500).let {
                            DrinkScanDraft(
                                brand = it.brand,
                                variant = it.variant,
                                volumeMl = it.volumeMl,
                                caffeineMg = it.caffeineMg,
                                sugarGrams = it.sugarGrams,
                                caloriesKcal = it.caloriesKcal,
                                detectedLabel = "Manual preset",
                                source = "MANUAL"
                            )
                        }
                        onDraftConfirmed(draft)
                    },
                    enabled = detectedDraft != null,
                    modifier = Modifier
                        .weight(1.3f)
                        .height(50.dp)
                        .testTag("drink_use_match_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Emerald500,
                        contentColor = OledBlack
                    )
                ) {
                    Text(if (detectedDraft != null) "Confirm Match" else "Scanning...")
                }
            }
        }
    }
}
