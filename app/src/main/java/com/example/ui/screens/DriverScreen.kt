package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Warehouse
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AppPermission
import com.example.data.model.DeliveryOrder
import com.example.data.model.Driver
import com.example.data.model.DriverStatus
import com.example.data.model.OrderStatus
import com.example.data.model.WarehouseHub
import com.example.data.util.WhatsAppUtils
import com.example.ui.components.WhatsAppButton
import com.example.ui.components.EmptyStateBanner
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.OrderSummaryCard
import com.example.ui.components.QrScannerDialog
import com.example.ui.components.SectionHeader
import com.example.ui.components.formatCurrency
import com.example.ui.theme.AlertRose
import com.example.ui.theme.DeliveredEmerald
import com.example.ui.theme.ExpressAmber
import com.example.ui.theme.TelemetryCyan
import com.example.ui.theme.WarehouseViolet
import com.example.ui.viewmodel.LogisticsWorkspaceData

@Composable
fun DriverScreen(
    data: LogisticsWorkspaceData,
    onSelectOrder: (DeliveryOrder) -> Unit,
    onVerifyOrderQr: (DeliveryOrder) -> Unit,
    onMarkPickedUpFromMerchant: (DeliveryOrder, Driver?) -> Unit,
    onDeliverToWarehouse: (DeliveryOrder, WarehouseHub, Driver?) -> Unit,
    onMarkOutForDelivery: (DeliveryOrder, Driver?) -> Unit,
    onMarkDeliveredToCustomer: (DeliveryOrder, Driver?, WarehouseHub?) -> Unit,
    onMarkOrderReturned: (DeliveryOrder, Driver?, String) -> Unit,
    onUpdateDriverStatus: (String, DriverStatus) -> Unit,
    onAdvanceLocationStep: (DeliveryOrder, Driver?, Double, Double) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedDriverId by remember(data.drivers) {
        mutableStateOf(data.drivers.firstOrNull()?.id)
    }
    var stageTab by remember { mutableStateOf("ALL") } // ALL, STAGE1, STAGE2
    var orderToReturn by remember { mutableStateOf<DeliveryOrder?>(null) }
    var orderForWarehouseDrop by remember { mutableStateOf<DeliveryOrder?>(null) }
    var showQrScanner by remember { mutableStateOf(false) }

    val canScanQr = data.hasPermission(AppPermission.SCAN_QR)
    val activeDriver = data.drivers.firstOrNull { it.id == selectedDriverId }

    val driverOrders = remember(data.orders, activeDriver, stageTab) {
        val base = if (activeDriver == null) {
            data.orders.filter {
                it.statusEnum() in listOf(
                    OrderStatus.PICKUP_ASSIGNED,
                    OrderStatus.PICKED_UP_FROM_MERCHANT,
                    OrderStatus.DELIVERY_ASSIGNED,
                    OrderStatus.OUT_FOR_DELIVERY
                )
            }
        } else {
            data.orders.filter {
                (it.pickupDriverId == activeDriver.id && it.statusEnum() in listOf(OrderStatus.PICKUP_ASSIGNED, OrderStatus.PICKED_UP_FROM_MERCHANT)) ||
                    (it.driverId == activeDriver.id && it.statusEnum() in listOf(OrderStatus.DELIVERY_ASSIGNED, OrderStatus.OUT_FOR_DELIVERY))
            }
        }
        when (stageTab) {
            "STAGE1" -> base.filter { it.statusEnum() in listOf(OrderStatus.PICKUP_ASSIGNED, OrderStatus.PICKED_UP_FROM_MERCHANT) }
            "STAGE2" -> base.filter { it.statusEnum() in listOf(OrderStatus.DELIVERY_ASSIGNED, OrderStatus.OUT_FOR_DELIVERY) }
            else -> base
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(
                title = "تطبيق السائق (المرحلة 1 والمرحلة 2)",
                subtitle = "استلام من التاجر للمستودع • توصيل للعميل ومسح QR",
                trailing = if (canScanQr) {
                    {
                        OutlinedButton(
                            onClick = { showQrScanner = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("driver_scan_qr_button")
                        ) {
                            Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, tint = ExpressAmber, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("مسح QR", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                } else null
            )
            if (data.drivers.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    data.drivers.forEach { drv ->
                        FilterChip(
                            selected = selectedDriverId == drv.id,
                            onClick = { selectedDriverId = drv.id },
                            label = { Text("${drv.name} (${drv.governorate})") }
                        )
                    }
                }
            }
        }

        if (activeDriver != null) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiMetricCard(
                        title = "محفظة السائق",
                        value = formatCurrency(activeDriver.walletBalance),
                        subtitle = "${activeDriver.completedOrdersCount} مهمة منجزة",
                        icon = Icons.Rounded.AccountBalanceWallet,
                        accent = DeliveredEmerald,
                        modifier = Modifier.weight(1f)
                    )
                    KpiMetricCard(
                        title = "المهام النشطة",
                        value = "${driverOrders.size}",
                        subtitle = activeDriver.statusEnum().titleAr,
                        icon = Icons.Rounded.LocalShipping,
                        accent = TelemetryCyan,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("حالة التواجد:", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            DriverStatus.entries.forEach { st ->
                                FilterChip(
                                    selected = activeDriver.statusEnum() == st,
                                    onClick = { onUpdateDriverStatus(activeDriver.id, st) },
                                    label = { Text(st.titleAr, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(selected = stageTab == "ALL", onClick = { stageTab = "ALL" }, label = { Text("كل المهام") })
                FilterChip(selected = stageTab == "STAGE1", onClick = { stageTab = "STAGE1" }, label = { Text("مرحلة 1: استلام للمستودع") })
                FilterChip(selected = stageTab == "STAGE2", onClick = { stageTab = "STAGE2" }, label = { Text("مرحلة 2: توصيل للعميل") })
            }
        }

        if (driverOrders.isEmpty()) {
            item {
                EmptyStateBanner(
                    icon = Icons.Rounded.LocalShipping,
                    title = "لا توجد مهام توصيل مسندة حالياً",
                    subtitle = "عندما تقوم الإدارة بتعيين طرود للاستلام (م1) أو يقوم المستودع بتوزيعها للمحافظة (م2) ستظهر هنا فوراً."
                )
            }
        } else {
            items(driverOrders, key = { it.id }) { order ->
                val drv = activeDriver ?: data.drivers.firstOrNull {
                    it.id == order.driverId || it.id == order.pickupDriverId
                }
                OrderSummaryCard(
                    order = order,
                    onClick = { onSelectOrder(order) },
                    actionContent = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            when (order.statusEnum()) {
                                OrderStatus.PICKUP_ASSIGNED -> {
                                    Button(
                                        onClick = { onMarkPickedUpFromMerchant(order, drv) },
                                        colors = ButtonDefaults.buttonColors(containerColor = ExpressAmber, contentColor = MaterialTheme.colorScheme.primary),
                                        modifier = Modifier.fillMaxWidth().height(46.dp),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text("تأكيد الاستلام من التاجر", fontWeight = FontWeight.Bold)
                                    }
                                }
                                OrderStatus.PICKED_UP_FROM_MERCHANT -> {
                                    Button(
                                        onClick = {
                                            if (data.warehouses.size == 1) {
                                                onDeliverToWarehouse(order, data.warehouses.first(), drv)
                                            } else {
                                                orderForWarehouseDrop = order
                                            }
                                        },
                                        enabled = data.warehouses.isNotEmpty(),
                                        colors = ButtonDefaults.buttonColors(containerColor = WarehouseViolet),
                                        modifier = Modifier.fillMaxWidth().height(46.dp),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Icon(Icons.Rounded.Warehouse, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            if (data.warehouses.isEmpty()) "أنشئ مستودعاً في تبويب المستودع"
                                            else "تسليم الطرد للمستودع للفرز"
                                        )
                                    }
                                }
                                OrderStatus.DELIVERY_ASSIGNED -> {
                                    WhatsAppButton(
                                        label = "إبلاغ العميل عبر واتساب",
                                        phone = order.customerPhone,
                                        message = WhatsAppUtils.customerStatusMessage(order),
                                        outlined = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Button(
                                        onClick = { onMarkOutForDelivery(order, drv) },
                                        colors = ButtonDefaults.buttonColors(containerColor = TelemetryCyan),
                                        modifier = Modifier.fillMaxWidth().height(46.dp),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text("بدء التوصيل للعميل (${order.customerName})", fontWeight = FontWeight.Bold)
                                    }
                                }
                                OrderStatus.OUT_FOR_DELIVERY -> {
                                    WhatsAppButton(
                                        label = "مراسلة العميل: الطرد في الطريق",
                                        phone = order.customerPhone,
                                        message = WhatsAppUtils.customerStatusMessage(order),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = {
                                                val wh = data.warehouses.firstOrNull { it.id == order.warehouseId }
                                                onMarkDeliveredToCustomer(order, drv, wh)
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = DeliveredEmerald),
                                            modifier = Modifier.weight(1f).height(46.dp),
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("تم التسليم والتحصيل")
                                        }
                                        OutlinedButton(
                                            onClick = { orderToReturn = order },
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = AlertRose),
                                            modifier = Modifier.height(46.dp),
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Icon(Icons.AutoMirrored.Rounded.Reply, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("مرتجع")
                                        }
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            val nextLat = (order.currentLat + order.dropoffLat) / 2.0
                                            val nextLng = (order.currentLng + order.dropoffLng) / 2.0
                                            onAdvanceLocationStep(order, drv, nextLat, nextLng)
                                        },
                                        modifier = Modifier.fillMaxWidth().height(42.dp),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Icon(Icons.Rounded.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("تحديث الموقع باتجاه العميل على الخريطة")
                                    }
                                }
                                else -> {}
                            }
                        }
                    }
                )
            }
        }
    }

    if (showQrScanner) {
        QrScannerDialog(
            title = "مسح QR طرد السائق",
            expectedOrder = null,
            allOrders = data.orders,
            onMatchedOrder = { matched ->
                if (!matched.qrVerified) onVerifyOrderQr(matched)
                showQrScanner = false
                onSelectOrder(matched)
            },
            onDismiss = { showQrScanner = false }
        )
    }

    orderForWarehouseDrop?.let { targetOrder ->
        AlertDialog(
            onDismissRequest = { orderForWarehouseDrop = null },
            title = { Text("اختر المستودع للتسليم", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    data.warehouses.forEach { wh ->
                        Card(
                            onClick = {
                                val drv = activeDriver ?: data.drivers.firstOrNull { it.id == targetOrder.pickupDriverId }
                                onDeliverToWarehouse(targetOrder, wh, drv)
                                orderForWarehouseDrop = null
                            }
                        ) {
                            Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                                Text(wh.name, fontWeight = FontWeight.Bold)
                                Text("${wh.governorate} • ${wh.address}", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { orderForWarehouseDrop = null }) { Text("إغلاق") } }
        )
    }

    orderToReturn?.let { targetOrder ->
        var reason by remember { mutableStateOf("العميل لم يرد على الهاتف") }
        AlertDialog(
            onDismissRequest = { orderToReturn = null },
            title = { Text("تسجيل طرد مرتجع", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("سبب الإرجاع") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val drv = activeDriver ?: data.drivers.firstOrNull { it.id == targetOrder.driverId }
                        onMarkOrderReturned(targetOrder, drv, reason)
                        orderToReturn = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AlertRose)
                ) {
                    Text("تأكيد المرتجع")
                }
            },
            dismissButton = {
                TextButton(onClick = { orderToReturn = null }) { Text("إلغاء") }
            }
        )
    }
}
