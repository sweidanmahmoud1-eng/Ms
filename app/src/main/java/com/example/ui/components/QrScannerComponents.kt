package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.model.DeliveryOrder
import com.example.data.util.QrBitmapGenerator
import com.example.ui.theme.AlertRose
import com.example.ui.theme.DeliveredEmerald
import com.example.ui.theme.ExpressAmber
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SlateMidnight
import com.example.ui.theme.TelemetryCyan
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.Executors

@Composable
fun QrCodeBitmapImage(
    code: String,
    sizeDp: Dp = 140.dp,
    modifier: Modifier = Modifier
) {
    val bitmap = remember(code) { QrBitmapGenerator.generateQrBitmap(code, 360) }
    Surface(
        color = Color.White,
        shape = RoundedCornerShape(14.dp),
        shadowElevation = 2.dp,
        modifier = modifier.size(sizeDp)
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = "رمز QR للطلب $code",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(8.dp)
            )
        } else {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                Text(
                    text = code,
                    fontFamily = JetBrainsMonoFontFamily,
                    color = Color.Black,
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
    }
}

@Composable
fun QrScannerDialog(
    title: String,
    expectedOrder: DeliveryOrder?,
    allOrders: List<DeliveryOrder>,
    onMatchedOrder: (DeliveryOrder) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    var manualCode by remember { mutableStateOf("") }
    var scanFeedback by remember { mutableStateOf<String?>(null) }
    var isMismatchError by remember { mutableStateOf(false) }

    fun handleDetectedCode(rawCode: String) {
        val code = rawCode.trim()
        if (code.isEmpty()) return
        if (expectedOrder != null) {
            val matches = code.equals(expectedOrder.effectiveQrCode(), ignoreCase = true) ||
                code.equals(expectedOrder.trackingCode, ignoreCase = true)
            if (matches) {
                onMatchedOrder(expectedOrder)
            } else {
                isMismatchError = true
                scanFeedback = "الرمز الممسوح ($code) لا يطابق طلب ${expectedOrder.customerName} (${expectedOrder.effectiveQrCode()})"
            }
        } else {
            val matched = allOrders.firstOrNull {
                it.effectiveQrCode().equals(code, ignoreCase = true) ||
                    it.trackingCode.equals(code, ignoreCase = true)
            }
            if (matched != null) {
                onMatchedOrder(matched)
            } else {
                isMismatchError = true
                scanFeedback = "لم يتم العثور على طرد مطابق للرمز: $code"
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, tint = ExpressAmber)
                Spacer(Modifier.width(8.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (expectedOrder != null) {
                    Surface(
                        color = ExpressAmber.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "المطلوب مسح QR للطلب: ${expectedOrder.effectiveQrCode()}",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = ExpressAmber,
                                style = MaterialTheme.typography.labelLarge
                            )
                            Text(
                                text = "العميل: ${expectedOrder.customerName} • ${expectedOrder.governorate}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                text = "الطرد: ${expectedOrder.parcelDetails} • التحصيل: ${formatCurrency(expectedOrder.codAmount)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(SlateMidnight),
                    contentAlignment = Alignment.Center
                ) {
                    if (hasCameraPermission) {
                        CameraQrPreviewBox(
                            onCodeDetected = { detected -> handleDetectedCode(detected) },
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Icon(
                                Icons.Rounded.CameraAlt,
                                contentDescription = null,
                                tint = ExpressAmber,
                                modifier = Modifier.size(34.dp)
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "يرجى منح إذن الكاميرا لمسح QR مباشرة",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White
                            )
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }) {
                                Text("تفعيل الكاميرا", color = ExpressAmber)
                            }
                        }
                    }
                }

                if (scanFeedback != null) {
                    Surface(
                        color = if (isMismatchError) AlertRose.copy(alpha = 0.14f) else DeliveredEmerald.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = scanFeedback.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isMismatchError) AlertRose else DeliveredEmerald,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }

                OutlinedTextField(
                    value = manualCode,
                    onValueChange = {
                        manualCode = it
                        isMismatchError = false
                    },
                    label = { Text("أو أدخل رمز QR / التتبع يدوياً") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("manual_qr_code_input")
                )

                if (expectedOrder != null) {
                    OutlinedButton(
                        onClick = { handleDetectedCode(expectedOrder.effectiveQrCode()) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("quick_verify_expected_qr_button")
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = DeliveredEmerald, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("مطابقة سريعة للرمز (${expectedOrder.effectiveQrCode()})")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { handleDetectedCode(manualCode) },
                enabled = manualCode.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = TelemetryCyan),
                modifier = Modifier.testTag("verify_manual_qr_button")
            ) {
                Text("تحقق من الرمز")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إغلاق") }
        }
    )
}

@OptIn(ExperimentalGetImage::class)
@Composable
private fun CameraQrPreviewBox(
    onCodeDetected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember { PreviewView(context) }
    val cameraExecutor = remember { Executors.newSingleThreadExecutor() }
    val scanner = remember {
        BarcodeScanning.getClient(
            BarcodeScannerOptions.Builder()
                .setBarcodeFormats(Barcode.FORMAT_QR_CODE, Barcode.FORMAT_CODE_128)
                .build()
        )
    }
    var lastHandledCode by remember { mutableStateOf("") }

    DisposableEffect(lifecycleOwner) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        val listener = Runnable {
            try {
                val cameraProvider = cameraProviderFuture.get()
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                analysis.setAnalyzer(cameraExecutor) { imageProxy ->
                    val mediaImage = imageProxy.image
                    if (mediaImage != null) {
                        val image = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
                        scanner.process(image)
                            .addOnSuccessListener { barcodes ->
                                val raw = barcodes.firstOrNull { !it.rawValue.isNullOrBlank() }?.rawValue
                                if (!raw.isNullOrBlank() && raw != lastHandledCode) {
                                    lastHandledCode = raw
                                    onCodeDetected(raw)
                                }
                            }
                            .addOnCompleteListener {
                                imageProxy.close()
                            }
                    } else {
                        imageProxy.close()
                    }
                }
                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(
                    lifecycleOwner,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    analysis
                )
            } catch (e: Exception) {
                Log.w("QrScanner", "Camera preview unavailable on device/emulator", e)
            }
        }
        cameraProviderFuture.addListener(listener, ContextCompat.getMainExecutor(context))

        onDispose {
            runCatching { cameraProviderFuture.get().unbindAll() }
            runCatching { scanner.close() }
            cameraExecutor.shutdown()
        }
    }

    AndroidView(
        factory = { previewView },
        modifier = modifier
    )
}
