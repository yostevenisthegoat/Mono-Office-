package com.example.monooffice.features.lens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.RotateRight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.monooffice.core.designsystem.LocalMonoColors
import com.example.monooffice.core.designsystem.MonoEmptyState
import com.example.monooffice.core.designsystem.MonoSurfaceCard
import com.example.monooffice.features.suite.SuiteTopBar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

@Composable
fun MonoLensScreen(
    onNavigateBack: () -> Unit
) {
    val colors = LocalMonoColors.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    BackHandler(onBack = onNavigateBack)

    val scans = remember { mutableStateListOf<ScannedPageItem>() }
    var activeIndex by remember { mutableIntStateOf(0) }
    var cameraMode by remember { mutableStateOf(false) }
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var statusNotice by remember { mutableStateOf<String?>(null) }

    val activeScan = scans.getOrNull(activeIndex)

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        if (granted) {
            cameraMode = true
        } else {
            statusNotice = "Camera permission denied — you can still pick photos locally below."
        }
    }

    val pickImagesLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(10)
    ) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                val added = withContext(Dispatchers.IO) {
                    val dir = LensProcessor.lensDir(context)
                    uris.mapNotNull { uri ->
                        runCatching {
                            val outFile = File(dir, "scan_${UUID.randomUUID()}.jpg")
                            context.contentResolver.openInputStream(uri)?.use { input ->
                                outFile.outputStream().use { out -> input.copyTo(out) }
                            }
                            ScannedPageItem(id = UUID.randomUUID().toString(), filePath = outFile.absolutePath)
                        }.getOrNull()
                    }
                }
                scans.addAll(added)
                if (added.isNotEmpty()) {
                    activeIndex = (scans.size - 1).coerceAtLeast(0)
                    cameraMode = false
                    statusNotice = "Added ${added.size} scan page(s) locally."
                }
            }
        }
    }

    val exportPdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { outUri ->
        if (outUri == null || scans.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            statusNotice = "Building multi-page scan PDF..."
            val res = withContext(Dispatchers.IO) {
                context.contentResolver.openOutputStream(outUri)?.use { os ->
                    LensProcessor.exportScansToPdf(scans.toList(), os)
                } ?: Result.failure(IllegalStateException("Unable to open output stream"))
            }
            statusNotice = res.fold(
                onSuccess = { count -> "Exported $count scanned page(s) to PDF." },
                onFailure = { err -> "Export failed: ${err.message}" }
            )
        }
    }

    LaunchedEffect(activeScan) {
        val item = activeScan
        if (item == null) {
            previewBitmap = null
        } else {
            previewBitmap = withContext(Dispatchers.IO) {
                LensProcessor.processPageBitmap(item, previewMaxDim = 1000)
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(colors.background)) {
        SuiteTopBar(
            title = "Mono Lens",
            subtitle = if (scans.isEmpty()) "Document & Whiteboard Scanner" else "${scans.size} scanned page(s)",
            onNavigateBack = onNavigateBack,
            backTestTag = "lens_back_button"
        ) {
            IconButton(
                onClick = {
                    if (hasCameraPermission) {
                        cameraMode = !cameraMode
                    } else {
                        cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                    }
                },
                modifier = Modifier.testTag("lens_camera_button")
            ) {
                Icon(Icons.Outlined.CameraAlt, "Live Camera Scan", tint = if (cameraMode) colors.accent else colors.primaryText)
            }
            IconButton(
                onClick = {
                    pickImagesLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                modifier = Modifier.testTag("lens_gallery_button")
            ) {
                Icon(Icons.Outlined.PhotoLibrary, "Pick Photos", tint = colors.primaryText)
            }
            if (scans.isNotEmpty()) {
                IconButton(
                    onClick = { exportPdfLauncher.launch("MonoLens_Scan.pdf") },
                    modifier = Modifier.testTag("lens_export_pdf_button")
                ) {
                    Icon(Icons.Outlined.PictureAsPdf, "Export PDF", tint = colors.pdfAccent)
                }
            }
        }

        statusNotice?.let { msg ->
            Surface(color = colors.accent.copy(alpha = 0.14f), modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(msg, style = MaterialTheme.typography.labelSmall, color = colors.primaryText, modifier = Modifier.weight(1f))
                    Text("Dismiss", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold), color = colors.accent, modifier = Modifier.clickable { statusNotice = null })
                }
            }
        }

        if (cameraMode && hasCameraPermission) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                AndroidView(
                    factory = { ctx ->
                        val previewView = PreviewView(ctx)
                        val providerFuture = ProcessCameraProvider.getInstance(ctx)
                        providerFuture.addListener({
                            runCatching {
                                val provider = providerFuture.get()
                                val preview = Preview.Builder().build().also {
                                    it.surfaceProvider = previewView.surfaceProvider
                                }
                                val cap = ImageCapture.Builder()
                                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                                    .build()
                                provider.unbindAll()
                                provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, cap)
                                imageCapture = cap
                            }.onFailure { err ->
                                statusNotice = "Camera preview unavailable: ${err.message}"
                                cameraMode = false
                            }
                        }, ContextCompat.getMainExecutor(ctx))
                        previewView
                    },
                    modifier = Modifier.fillMaxSize()
                )
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(colors.background.copy(alpha = 0.78f))
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(onClick = { cameraMode = false }) { Text("Done") }
                    Button(
                        onClick = {
                            val cap = imageCapture ?: return@Button
                            val outFile = File(LensProcessor.lensDir(context), "scan_${UUID.randomUUID()}.jpg")
                            val opts = ImageCapture.OutputFileOptions.Builder(outFile).build()
                            cap.takePicture(
                                opts,
                                ContextCompat.getMainExecutor(context),
                                object : ImageCapture.OnImageSavedCallback {
                                    override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                                        scans.add(ScannedPageItem(id = UUID.randomUUID().toString(), filePath = outFile.absolutePath))
                                        activeIndex = scans.lastIndex
                                        cameraMode = false
                                        statusNotice = "Captured scan #${scans.size}"
                                    }

                                    override fun onError(exception: ImageCaptureException) {
                                        statusNotice = "Capture error: ${exception.message}"
                                    }
                                }
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
                        modifier = Modifier.testTag("lens_capture_button")
                    ) {
                        Icon(Icons.Outlined.CameraAlt, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Capture Page")
                    }
                }
            }
        } else if (activeScan == null) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                MonoEmptyState(
                    icon = Icons.Outlined.CameraAlt,
                    title = "Mono Lens Offline Scanner",
                    subtitle = "Scan documents, receipts, or whiteboards via live CameraX or pick photos locally to apply crisp enhancement filters and bundle into a multi-page PDF.",
                    actionLabel = "Scan with Camera",
                    onAction = {
                        if (hasCameraPermission) cameraMode = true
                        else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                    },
                    actionTestTag = "lens_empty_camera_button"
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Page switcher strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "Page ${activeIndex + 1} of ${scans.size}",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.primaryText
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { if (activeIndex > 0) activeIndex-- }, enabled = activeIndex > 0) {
                            Icon(Icons.Outlined.ChevronLeft, "Previous scan")
                        }
                        IconButton(onClick = { if (activeIndex < scans.lastIndex) activeIndex++ }, enabled = activeIndex < scans.lastIndex) {
                            Icon(Icons.Outlined.ChevronRight, "Next scan")
                        }
                        IconButton(onClick = {
                            scans[activeIndex] = activeScan.copy(rotationDeg = (activeScan.rotationDeg + 90f) % 360f)
                        }) {
                            Icon(Icons.Outlined.RotateRight, "Rotate 90°")
                        }
                        IconButton(onClick = {
                            runCatching { File(activeScan.filePath).delete() }
                            scans.removeAt(activeIndex)
                            activeIndex = activeIndex.coerceAtMost(scans.lastIndex.coerceAtLeast(0))
                        }) {
                            Icon(Icons.Outlined.Delete, "Delete scan", tint = colors.danger)
                        }
                    }
                }

                // Enhanced scan preview
                val bmp = previewBitmap
                if (bmp != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio((bmp.width.toFloat() / bmp.height.coerceAtLeast(1)).coerceIn(0.55f, 1.8f))
                            .clip(RoundedCornerShape(10.dp))
                            .border(1.dp, colors.border, RoundedCornerShape(10.dp))
                            .background(colors.surface),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Scanned page ${activeIndex + 1}",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                // Filter strip
                MonoSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("ENHANCEMENT FILTER", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ScanFilter.entries.forEach { f ->
                                FilterChip(
                                    selected = activeScan.filter == f,
                                    onClick = { scans[activeIndex] = activeScan.copy(filter = f) },
                                    label = { Text(f.label) }
                                )
                            }
                        }

                        Text("EDGE CROP MARGIN: ${activeScan.cropMarginPercent}%", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                        Slider(
                            value = activeScan.cropMarginPercent.toFloat(),
                            onValueChange = { v -> scans[activeIndex] = activeScan.copy(cropMarginPercent = v.toInt()) },
                            valueRange = 0f..20f
                        )
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = {
                            pickImagesLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("+ Pick Photos")
                    }
                    Button(
                        onClick = { exportPdfLauncher.launch("MonoLens_Scan.pdf") },
                        colors = ButtonDefaults.buttonColors(containerColor = colors.pdfAccent),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Save PDF (${scans.size})")
                    }
                }
            }
        }
    }
}
