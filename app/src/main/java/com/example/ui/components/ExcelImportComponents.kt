package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.DeliveryOrder
import com.example.data.model.Workspace
import com.example.data.util.ExcelOrderDraft
import com.example.data.util.ExcelSheetParser
import com.example.ui.theme.AlertRose
import com.example.ui.theme.DeliveredEmerald
import com.example.ui.theme.ExpressAmber
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.TelemetryCyan

@Composable
fun ExcelImportSheetDialog(
    workspace: Workspace,
    defaultMerchantName: String,
    defaultMerchantPhone: String,
    isMutating: Boolean,
    onImportDrafts: (List<ExcelOrderDraft>) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current

    var merchantName by remember { mutableStateOf(defaultMerchantName) }
    var merchantPhone by remember { mutableStateOf(defaultMerchantPhone.ifBlank { "0790000000" }) }
    var pastedText by remember { mutableStateOf("") }
    var parsedDrafts by remember { mutableStateOf<List<ExcelOrderDraft>>(emptyList()) }
    var parseError by remember { mutableStateOf<String?>(null) }
    var statusNote by remember { mutableStateOf<String?>(null) }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                ExcelSheetParser.parseUri(
                    context = context,
                    uri = uri,
                    workspace = workspace,
                    defaultMerchantName = merchantName,
                    defaultMerchantPhone = merchantPhone
                )
            }.onSuccess { drafts ->
                parsedDrafts = drafts
                parseError = if (drafts.isEmpty()) "لم يتم العثور على صفوف طلبات صالحة داخل الملف." else null
                statusNote = "تمت قراءة ${drafts.size} طلب من الملف"
            }.onFailure { err ->
                parseError = err.localizedMessage ?: "تعذر قراءة ملف Excel / CSV"
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Description, contentDescription = null, tint = ExpressAmber)
                Spacer(Modifier.width(8.dp))
                Text("استيراد شيت إكسل للتاجر", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "اختر ملف Excel (.xlsx) أو CSV، أو الصق الصفوف مباشرة. بعد الإدخال سيطلب التطبيق مسح رمز QR لكل طلب ومطابقة بياناته.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = merchantName,
                        onValueChange = { merchantName = it },
                        label = { Text("اسم المتجر") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = merchantPhone,
                        onValueChange = { merchantPhone = it },
                        label = { Text("هاتف التاجر") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.weight(1f)
                    )
                }

                Button(
                    onClick = {
                        filePicker.launch(
                            arrayOf(
                                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                "text/csv",
                                "text/comma-separated-values",
                                "application/vnd.ms-excel",
                                "*/*"
                            )
                        )
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pick_excel_file_button")
                ) {
                    Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("اختيار ملف Excel / CSV من الجهاز")
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val tpl = ExcelSheetParser.sampleJordanCsvTemplate()
                            pastedText = tpl
                            parsedDrafts = ExcelSheetParser.parseDelimitedText(
                                rawText = tpl,
                                workspace = workspace,
                                defaultMerchantName = merchantName,
                                defaultMerchantPhone = merchantPhone
                            )
                            parseError = null
                            statusNote = "تم تحميل نموذج شيت الأردن (${parsedDrafts.size} طلبات)"
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("load_sample_excel_button")
                    ) {
                        Text("نموذج الأردن", style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(ExcelSheetParser.sampleJordanCsvTemplate()))
                            statusNote = "تم نسخ الأعمدة الجاهزة للحافظة"
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("نسخ القالب", style = MaterialTheme.typography.labelSmall)
                    }
                }

                OutlinedTextField(
                    value = pastedText,
                    onValueChange = {
                        pastedText = it
                        parseError = null
                    },
                    label = { Text("أو الصق صفوف Excel / CSV هنا") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("paste_excel_rows_input")
                )

                if (pastedText.isNotBlank()) {
                    OutlinedButton(
                        onClick = {
                            val drafts = ExcelSheetParser.parseDelimitedText(
                                rawText = pastedText,
                                workspace = workspace,
                                defaultMerchantName = merchantName,
                                defaultMerchantPhone = merchantPhone
                            )
                            parsedDrafts = drafts
                            parseError = if (drafts.isEmpty()) "تعذر استخراج طلبات من النص الملصق" else null
                            statusNote = "تم تحليل ${drafts.size} طلب"
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("تحليل ومعاينة الصفوف")
                    }
                }

                if (parseError != null) {
                    Text(parseError.orEmpty(), color = AlertRose, style = MaterialTheme.typography.bodySmall)
                }
                if (statusNote != null && parseError == null) {
                    Text(statusNote.orEmpty(), color = DeliveredEmerald, style = MaterialTheme.typography.labelMedium)
                }

                if (parsedDrafts.isNotEmpty()) {
                    HorizontalDivider()
                    Text(
                        text = "معاينة الطلبات (${parsedDrafts.size}) - يمكنك تعديل القيم والعمولات:",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    parsedDrafts.forEachIndexed { index, draft ->
                        ExcelDraftPreviewRow(
                            draft = draft,
                            onUpdateRates = { newFee, newPickup, newDelivery ->
                                parsedDrafts = parsedDrafts.toMutableList().apply {
                                    this[index] = draft.copy(
                                        deliveryFee = newFee,
                                        pickupCommission = newPickup,
                                        driverCommission = newDelivery
                                    )
                                }
                            }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onImportDrafts(parsedDrafts) },
                enabled = parsedDrafts.isNotEmpty() && !isMutating,
                colors = ButtonDefaults.buttonColors(containerColor = ExpressAmber),
                modifier = Modifier.testTag("confirm_excel_import_button")
            ) {
                Text(if (isMutating) "جاري الاستيراد..." else "اعتماد (${parsedDrafts.size}) والانتقال لمسح QR")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@Composable
private fun ExcelDraftPreviewRow(
    draft: ExcelOrderDraft,
    onUpdateRates: (Double, Double, Double) -> Unit
) {
    var feeText by remember(draft.rowNumber, draft.deliveryFee) { mutableStateOf(draft.deliveryFee.toString()) }
    var pickupText by remember(draft.rowNumber, draft.pickupCommission) { mutableStateOf(draft.pickupCommission.toString()) }
    var deliveryText by remember(draft.rowNumber, draft.driverCommission) { mutableStateOf(draft.driverCommission.toString()) }

    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${draft.rowNumber}. ${draft.customerName}",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = "QR: ${draft.qrCode}",
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = ExpressAmber
                )
            }
            Text(
                text = "${draft.governorate} - ${draft.region} • ${draft.parcelDetails} • COD: ${formatCurrency(draft.codAmount)}",
                style = MaterialTheme.typography.bodySmall
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    value = feeText,
                    onValueChange = {
                        feeText = it
                        onUpdateRates(
                            it.toDoubleOrNull() ?: draft.deliveryFee,
                            pickupText.toDoubleOrNull() ?: draft.pickupCommission,
                            deliveryText.toDoubleOrNull() ?: draft.driverCommission
                        )
                    },
                    label = { Text("توصيل") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = pickupText,
                    onValueChange = {
                        pickupText = it
                        onUpdateRates(
                            feeText.toDoubleOrNull() ?: draft.deliveryFee,
                            it.toDoubleOrNull() ?: draft.pickupCommission,
                            deliveryText.toDoubleOrNull() ?: draft.driverCommission
                        )
                    },
                    label = { Text("عمولة م1") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = deliveryText,
                    onValueChange = {
                        deliveryText = it
                        onUpdateRates(
                            feeText.toDoubleOrNull() ?: draft.deliveryFee,
                            pickupText.toDoubleOrNull() ?: draft.pickupCommission,
                            it.toDoubleOrNull() ?: draft.driverCommission
                        )
                    },
                    label = { Text("عمولة م2") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
fun ExcelQrVerificationQueueDialog(
    queueOrders: List<DeliveryOrder>,
    onVerifyOrderQr: (DeliveryOrder) -> Unit,
    onDismiss: () -> Unit
) {
    var scanningOrder by remember { mutableStateOf<DeliveryOrder?>(null) }
    val nextPending = queueOrders.firstOrNull { !it.qrVerified }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, tint = ExpressAmber)
                Spacer(Modifier.width(8.dp))
                Text("مسح QR لطلبات شيت الإكسل", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (nextPending == null) {
                    Surface(
                        color = DeliveredEmerald.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = DeliveredEmerald)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "تم مسح وتوثيق جميع رموز QR لطلبات الشيت بنجاح!",
                                fontWeight = FontWeight.Bold,
                                color = DeliveredEmerald
                            )
                        }
                    }
                } else {
                    Text(
                        text = "متبقي ${queueOrders.count { !it.qrVerified }} من أصل ${queueOrders.size} طرد بحاجة لمسح رمز QR حسب معطيات الشيت:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            QrCodeBitmapImage(code = nextPending.effectiveQrCode(), sizeDp = 128.dp)
                            Text(
                                text = nextPending.effectiveQrCode(),
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = ExpressAmber
                            )
                            Text(
                                text = "${nextPending.customerName} • ${nextPending.customerPhone}",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "${nextPending.governorate} - ${nextPending.region} (${nextPending.address})",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                text = "الطرد: ${nextPending.parcelDetails} • COD: ${formatCurrency(nextPending.codAmount)} • توصيل: ${formatCurrency(nextPending.deliveryFee)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TelemetryCyan
                            )
                            Button(
                                onClick = { scanningOrder = nextPending },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = ExpressAmber),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("scan_next_excel_qr_button")
                            ) {
                                Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("مسح ومطابقة QR لهذا الطلب")
                            }
                        }
                    }
                }

                queueOrders.forEach { order ->
                    Surface(
                        color = if (order.qrVerified) DeliveredEmerald.copy(alpha = 0.10f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${order.customerName} (${order.trackingCode})", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                Text("${order.governorate} - ${order.region}", style = MaterialTheme.typography.labelSmall)
                            }
                            if (order.qrVerified) {
                                VerifiedCheckBadge("تم المسح")
                            } else {
                                TextButton(onClick = { scanningOrder = order }) {
                                    Text("مسح QR")
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(if (nextPending == null) "إنهاء" else "متابعة لاحقاً")
            }
        }
    )

    scanningOrder?.let { target ->
        QrScannerDialog(
            title = "مسح ومطابقة QR للطلب",
            expectedOrder = target,
            allOrders = queueOrders,
            onMatchedOrder = { matched ->
                onVerifyOrderQr(matched)
                scanningOrder = null
            },
            onDismiss = { scanningOrder = null }
        )
    }
}
