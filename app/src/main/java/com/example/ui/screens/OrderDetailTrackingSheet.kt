package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material.icons.rounded.Warehouse
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.DeliveryOrder
import com.example.data.model.OrderStatus
import com.example.data.model.TrackingEvent
import com.example.ui.components.OrderMiniProgressBar
import com.example.ui.components.QrCodeBitmapImage
import com.example.ui.components.QrScannerDialog
import com.example.ui.components.StatusPill
import com.example.ui.components.VerifiedCheckBadge
import com.example.ui.components.WhatsAppOrderContactSection
import com.example.ui.components.formatCurrency
import com.example.ui.components.statusColor
import com.example.ui.theme.AlertRose
import com.example.ui.theme.DeliveredEmerald
import com.example.ui.theme.ExpressAmber
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.TelemetryCyan
import com.example.ui.theme.WarehouseViolet
import com.example.ui.viewmodel.UiState
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun OrderDetailTrackingOverlay(
    order: DeliveryOrder,
    timelineState: UiState<List<TrackingEvent>>,
    canEditPricing: Boolean,
    canScanQr: Boolean,
    onClose: () -> Unit,
    onVerifyQr: (DeliveryOrder) -> Unit,
    onUpdateFinancials: (DeliveryOrder, Double, Double, Double, Double) -> Unit,
    onOpenOnLiveMap: (DeliveryOrder) -> Unit,
    onCancelOrder: (DeliveryOrder) -> Unit
) {
    BackHandler(onBack = onClose)

    val status = order.statusEnum()
    val dateFormatter = SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.US)
    var showQrScanner by remember { mutableStateOf(false) }
    var showEditRatesDialog by remember { mutableStateOf(false) }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 2.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onClose,
                            modifier = Modifier.testTag("close_order_detail_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "رجوع"
                            )
                        }
                        Column {
                            Text(
                                text = "تتبع الطرد وبطاقة QR",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = order.trackingCode,
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.bodySmall,
                                color = ExpressAmber,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    StatusPill(status = status)
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // QR Code Verification Card
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        QrCodeBitmapImage(code = order.effectiveQrCode(), sizeDp = 112.dp)
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "رمز QR الخاص بالطلب",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = order.effectiveQrCode(),
                                fontFamily = JetBrainsMonoFontFamily,
                                color = ExpressAmber,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "مصدر الإدخال: ${order.importSourceEnum().titleAr}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (order.qrVerified) {
                                VerifiedCheckBadge("تم مسح وتوثيق QR")
                            } else if (canScanQr) {
                                Button(
                                    onClick = { showQrScanner = true },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = ExpressAmber),
                                    modifier = Modifier.testTag("detail_scan_qr_button")
                                ) {
                                    Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("مسح QR الآن", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }

                // Progress card
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "حالة الرحلة اللوجستية",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(10.dp))
                        OrderMiniProgressBar(status = status)
                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            StageBadge("1. التاجر", status.stepIndex >= 0, ExpressAmber)
                            StageBadge("2. المستودع", status.stepIndex >= 3, WarehouseViolet)
                            StageBadge("3. سائق المنطقة", status.stepIndex >= 5, TelemetryCyan)
                            StageBadge("4. العميل", status == OrderStatus.DELIVERED, DeliveredEmerald)
                        }
                    }
                }

                // Parties info
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "أطراف الشحنة والمعلومات",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        DetailRow(Icons.Rounded.Storefront, "التاجر (المرسل)", "${order.merchantName} • ${order.merchantPhone}")
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                        DetailRow(Icons.Rounded.Person, "العميل المستلم (غير مستخدم للتطبيق)", order.customerName)
                        DetailRow(Icons.Rounded.Phone, "هاتف العميل", order.customerPhone)
                        DetailRow(Icons.Rounded.LocationOn, "المحافظة والمنطقة", "${order.governorate} - ${order.region}")
                        DetailRow(Icons.Rounded.LocationOn, "العنوان التفصيلي", order.address)
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                        DetailRow(Icons.Rounded.Inventory2, "وصف الطرد والوزن", "${order.parcelDetails} (${order.weightKg} كغم)")
                        if (!order.pickupDriverName.isNullOrBlank()) {
                            DetailRow(Icons.Rounded.LocalShipping, "سائق الاستلام (المرحلة 1)", order.pickupDriverName)
                        }
                        if (!order.warehouseName.isNullOrBlank()) {
                            DetailRow(Icons.Rounded.Warehouse, "مستودع الفرز", order.warehouseName)
                        }
                        if (!order.driverName.isNullOrBlank()) {
                            DetailRow(Icons.Rounded.LocalShipping, "سائق التوصيل (المرحلة 2)", order.driverName)
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                        WhatsAppOrderContactSection(order = order)
                    }
                }

                // Financial card with edit option
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "التفاصيل المالية والعمولات",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            if (canEditPricing && status !in listOf(OrderStatus.DELIVERED, OrderStatus.CANCELLED)) {
                                OutlinedButton(onClick = { showEditRatesDialog = true }) {
                                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("تعديل القيم", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                        FinanceLine("المبلغ المطلوب تحصيله (COD)", formatCurrency(order.codAmount))
                        FinanceLine("رسوم التوصيل", formatCurrency(order.deliveryFee))
                        FinanceLine("عمولة الاستلام (م1)", formatCurrency(order.pickupCommission))
                        FinanceLine("عمولة التوصيل (م2)", formatCurrency(order.driverCommission))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                        FinanceLine(
                            "صافي مستحقات التاجر",
                            formatCurrency(order.netMerchantPayout()),
                            highlight = DeliveredEmerald
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                color = if (order.codCollected) DeliveredEmerald.copy(0.14f) else ExpressAmber.copy(0.14f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = if (order.codCollected) "تم تحصيل COD" else "بانتظار التحصيل",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (order.codCollected) DeliveredEmerald else ExpressAmber,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                            Surface(
                                color = if (order.merchantSettled) DeliveredEmerald.copy(0.14f) else MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = if (order.merchantSettled) "تمت تسوية التاجر" else "تسوية التاجر معلقة",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (order.merchantSettled) DeliveredEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }

                // Tracking timeline events
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Timeline,
                                contentDescription = null,
                                tint = TelemetryCyan
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "سجل التتبع اللحظي",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        when (timelineState) {
                            is UiState.Loading -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(26.dp))
                                }
                            }
                            is UiState.Error -> {
                                Text(
                                    text = timelineState.message,
                                    color = AlertRose,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            is UiState.Success -> {
                                val events = timelineState.data
                                if (events.isEmpty()) {
                                    Text(
                                        text = "لا توجد أحداث تتبع مسجلة بعد.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    events.forEachIndexed { index, event ->
                                        val isLast = index == events.lastIndex
                                        val dotColor = statusColor(event.statusEnum())
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.Top
                                        ) {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(14.dp)
                                                        .clip(CircleShape)
                                                        .background(dotColor)
                                                )
                                                if (!isLast) {
                                                    Box(
                                                        modifier = Modifier
                                                            .width(2.dp)
                                                            .height(48.dp)
                                                            .background(dotColor.copy(alpha = 0.3f))
                                                    )
                                                }
                                            }
                                            Spacer(Modifier.width(12.dp))
                                            Column(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .padding(bottom = if (isLast) 0.dp else 14.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Text(
                                                        text = event.title,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                    val timeStr = event.createdAt?.toDate()?.let { dateFormatter.format(it) } ?: "الآن"
                                                    Text(
                                                        text = timeStr,
                                                        fontFamily = JetBrainsMonoFontFamily,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                Text(
                                                    text = event.description,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Text(
                                                    text = "${event.locationLabel} • (${event.actorRole})",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = dotColor
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Bottom quick actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { onOpenOnLiveMap(order) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("view_order_on_map_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.Map, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("عرض على الخريطة الحية")
                    }
                    if (status !in listOf(OrderStatus.DELIVERED, OrderStatus.CANCELLED)) {
                        OutlinedButton(
                            onClick = { onCancelOrder(order) },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = AlertRose),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("cancel_order_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.Cancel, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("إلغاء")
                        }
                    }
                }
            }
        }
    }

    if (showQrScanner) {
        QrScannerDialog(
            title = "مسح ومطابقة QR للطلب",
            expectedOrder = order,
            allOrders = listOf(order),
            onMatchedOrder = {
                onVerifyQr(it)
                showQrScanner = false
            },
            onDismiss = { showQrScanner = false }
        )
    }

    if (showEditRatesDialog) {
        var codText by remember { mutableStateOf(order.codAmount.toString()) }
        var feeText by remember { mutableStateOf(order.deliveryFee.toString()) }
        var pickupText by remember { mutableStateOf(order.pickupCommission.toString()) }
        var driverText by remember { mutableStateOf(order.driverCommission.toString()) }
        AlertDialog(
            onDismissRequest = { showEditRatesDialog = false },
            title = { Text("تعديل القيم والعمولات", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = codText,
                        onValueChange = { codText = it },
                        label = { Text("مبلغ التحصيل COD (د.أ)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = feeText,
                        onValueChange = { feeText = it },
                        label = { Text("رسوم التوصيل (د.أ)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = pickupText,
                        onValueChange = { pickupText = it },
                        label = { Text("عمولة الاستلام م1 (د.أ)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = driverText,
                        onValueChange = { driverText = it },
                        label = { Text("عمولة التوصيل م2 (د.أ)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateFinancials(
                            order,
                            codText.toDoubleOrNull() ?: order.codAmount,
                            feeText.toDoubleOrNull() ?: order.deliveryFee,
                            pickupText.toDoubleOrNull() ?: order.pickupCommission,
                            driverText.toDoubleOrNull() ?: order.driverCommission
                        )
                        showEditRatesDialog = false
                    }
                ) {
                    Text("حفظ التعديلات")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditRatesDialog = false }) { Text("إلغاء") }
            }
        )
    }
}

@Composable
private fun StageBadge(label: String, active: Boolean, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = Icons.Rounded.CheckCircle,
            contentDescription = null,
            tint = if (active) color else MaterialTheme.colorScheme.outline,
            modifier = Modifier.size(14.dp)
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) color else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal
        )
    }
}

@Composable
private fun DetailRow(icon: ImageVector, label: String, value: String) {
    Row(verticalAlignment = Alignment.Top) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = ExpressAmber,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(18.dp)
        )
        Spacer(Modifier.width(10.dp))
        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun FinanceLine(label: String, value: String, highlight: Color? = null) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            fontFamily = JetBrainsMonoFontFamily,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            color = highlight ?: MaterialTheme.colorScheme.onSurface
        )
    }
}
