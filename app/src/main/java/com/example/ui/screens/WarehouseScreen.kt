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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Warehouse
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.AppPermission
import com.example.data.model.DeliveryOrder
import com.example.data.model.Driver
import com.example.data.model.DriverRoleType
import com.example.data.model.DriverStatus
import com.example.data.model.LogisticsGeoPresets
import com.example.data.model.OrderStatus
import com.example.data.model.WarehouseHub
import com.example.ui.components.EmptyStateBanner
import com.example.ui.components.OrderSummaryCard
import com.example.ui.components.QrScannerDialog
import com.example.ui.components.SectionHeader
import com.example.ui.theme.ExpressAmber
import com.example.ui.theme.TelemetryCyan
import com.example.ui.theme.WarehouseViolet
import com.example.ui.viewmodel.LogisticsWorkspaceData

@Composable
fun WarehouseScreen(
    data: LogisticsWorkspaceData,
    onSelectOrder: (DeliveryOrder) -> Unit,
    onVerifyOrderQr: (DeliveryOrder) -> Unit,
    onCreateWarehouse: (String, String, String, String, Long, Double, Double) -> Unit,
    onReceiveAtWarehouse: (DeliveryOrder, WarehouseHub, Driver?) -> Unit,
    onSortOrderByZone: (DeliveryOrder, WarehouseHub?) -> Unit,
    onAssignDeliveryDriver: (DeliveryOrder, Driver) -> Unit,
    modifier: Modifier = Modifier
) {
    var showAddWarehouse by remember { mutableStateOf(false) }
    var showQrScanner by remember { mutableStateOf(false) }
    var selectedGovFilter by remember { mutableStateOf("ALL") }
    var orderToAssignDriver by remember { mutableStateOf<DeliveryOrder?>(null) }
    var orderToReceiveWarehouse by remember { mutableStateOf<DeliveryOrder?>(null) }

    val canScanQr = data.hasPermission(AppPermission.SCAN_QR)

    val warehouseQueue = remember(data.orders, selectedGovFilter) {
        data.orders.filter { order ->
            val st = order.statusEnum()
            val relevantStatus = st in listOf(
                OrderStatus.PICKED_UP_FROM_MERCHANT,
                OrderStatus.AT_WAREHOUSE,
                OrderStatus.SORTED_BY_ZONE
            )
            val govMatch = selectedGovFilter == "ALL" || order.governorate == selectedGovFilter
            relevantStatus && govMatch
        }
    }

    val groupedByGovernorate = remember(warehouseQueue) {
        warehouseQueue.groupBy { "${it.governorate} • ${it.region}" }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(
                title = "المستودع والفرز حسب محافظات الأردن",
                subtitle = "استقبال شحنات المرحلة الأولى، مسح QR، فرزها جغرافياً، وتوزيعها على سائقي التوصيل",
                trailing = {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (canScanQr) {
                            OutlinedButton(
                                onClick = { showQrScanner = true },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("warehouse_scan_qr_button")
                            ) {
                                Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, tint = ExpressAmber, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("مسح QR", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        Button(
                            onClick = { showAddWarehouse = true },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = WarehouseViolet),
                            modifier = Modifier.testTag("add_warehouse_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("مستودع")
                        }
                    }
                }
            )
        }

        if (data.warehouses.isEmpty()) {
            item {
                EmptyStateBanner(
                    icon = Icons.Rounded.Warehouse,
                    title = "لا توجد مستودعات مسجلة",
                    subtitle = "أضف مستودع الفرز المركزي أو الإقليمي لاستلام الطرود من سائقي المرحلة الأولى.",
                    actionButton = {
                        Button(
                            onClick = { showAddWarehouse = true },
                            colors = ButtonDefaults.buttonColors(containerColor = WarehouseViolet)
                        ) {
                            Text("إضافة مستودع جديد")
                        }
                    }
                )
            }
        } else {
            item {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    data.warehouses.forEach { hub ->
                        WarehouseHubCard(hub = hub)
                    }
                }
            }
        }

        // Governorate sorting filter
        item {
            SectionHeader(
                title = "طابور الفرز والتوزيع (${warehouseQueue.size})",
                subtitle = "فرز الطرود الواصلة وتوزيعها على سائق كل محافظة ومنطقة"
            )
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedGovFilter == "ALL",
                    onClick = { selectedGovFilter = "ALL" },
                    label = { Text("كل المحافظات") }
                )
                LogisticsGeoPresets.governorates.keys.forEach { gov ->
                    FilterChip(
                        selected = selectedGovFilter == gov,
                        onClick = { selectedGovFilter = gov },
                        label = { Text(gov) }
                    )
                }
            }
        }

        if (warehouseQueue.isEmpty()) {
            item {
                EmptyStateBanner(
                    icon = Icons.Rounded.Category,
                    title = "لا توجد طرود حالياً في المستودع",
                    subtitle = "ستظهر هنا الشحنات المستلمة من التجار (المرحلة 1) لفرزها وتوزيعها على سائقي المحافظات."
                )
            }
        } else {
            groupedByGovernorate.forEach { (zoneTitle, ordersInZone) ->
                item(key = "zone_hdr_$zoneTitle") {
                    Text(
                        text = "$zoneTitle (${ordersInZone.size} طرد)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = WarehouseViolet
                    )
                }
                items(ordersInZone, key = { it.id }) { order ->
                    OrderSummaryCard(
                        order = order,
                        onClick = { onSelectOrder(order) },
                        actionContent = {
                            when (order.statusEnum()) {
                                OrderStatus.PICKED_UP_FROM_MERCHANT -> {
                                    Button(
                                        onClick = {
                                            if (data.warehouses.size == 1) {
                                                val pickupDrv = data.drivers.firstOrNull { it.id == order.pickupDriverId }
                                                onReceiveAtWarehouse(order, data.warehouses.first(), pickupDrv)
                                            } else {
                                                orderToReceiveWarehouse = order
                                            }
                                        },
                                        enabled = data.warehouses.isNotEmpty(),
                                        colors = ButtonDefaults.buttonColors(containerColor = WarehouseViolet),
                                        modifier = Modifier.fillMaxWidth().height(44.dp),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text(
                                            if (data.warehouses.isEmpty()) "أضف مستودعاً أولاً لاستلام الطرد"
                                            else "تأكيد استلام الطرد في المستودع"
                                        )
                                    }
                                }
                                OrderStatus.AT_WAREHOUSE -> {
                                    val wh = data.warehouses.firstOrNull { it.id == order.warehouseId }
                                        ?: data.warehouses.firstOrNull()
                                    Button(
                                        onClick = { onSortOrderByZone(order, wh) },
                                        colors = ButtonDefaults.buttonColors(containerColor = WarehouseViolet),
                                        modifier = Modifier.fillMaxWidth().height(44.dp),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text("فرز الطرد: ${order.governorate} - ${order.region}")
                                    }
                                }
                                OrderStatus.SORTED_BY_ZONE -> {
                                    Button(
                                        onClick = { orderToAssignDriver = order },
                                        colors = ButtonDefaults.buttonColors(containerColor = TelemetryCyan),
                                        modifier = Modifier.fillMaxWidth().height(44.dp),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Icon(Icons.Rounded.LocalShipping, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("توزيع على سائق ${order.governorate} (المرحلة 2)")
                                    }
                                }
                                else -> {}
                            }
                        }
                    )
                }
            }
        }
    }

    if (showQrScanner) {
        QrScannerDialog(
            title = "مسح QR طرد في المستودع",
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

    orderToReceiveWarehouse?.let { targetOrder ->
        AlertDialog(
            onDismissRequest = { orderToReceiveWarehouse = null },
            title = { Text("اختر المستودع المستلم", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    data.warehouses.forEach { wh ->
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            onClick = {
                                val pickupDrv = data.drivers.firstOrNull { it.id == targetOrder.pickupDriverId }
                                onReceiveAtWarehouse(targetOrder, wh, pickupDrv)
                                orderToReceiveWarehouse = null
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
            confirmButton = {
                TextButton(onClick = { orderToReceiveWarehouse = null }) { Text("إغلاق") }
            }
        )
    }

    orderToAssignDriver?.let { targetOrder ->
        val matchingDrivers = data.drivers.filter {
            it.roleTypeEnum() in listOf(DriverRoleType.DELIVERY, DriverRoleType.BOTH) &&
                it.statusEnum() != DriverStatus.OFF_DUTY
        }.sortedByDescending {
            (it.governorate == targetOrder.governorate) && (it.assignedZone == targetOrder.region)
        }
        AssignDriverPickerDialog(
            title = "توزيع على سائق التوصيل",
            subtitle = "الطلب ${targetOrder.trackingCode} • ${targetOrder.governorate} - ${targetOrder.region}",
            drivers = matchingDrivers,
            emptyHint = "لا يوجد سائقو توصيل متاحون. أضف سائق توصيل من لوحة الإدارة.",
            onDismiss = { orderToAssignDriver = null },
            onSelect = { drv ->
                onAssignDeliveryDriver(targetOrder, drv)
                orderToAssignDriver = null
            }
        )
    }

    if (showAddWarehouse) {
        AddWarehouseDialog(
            onDismiss = { showAddWarehouse = false },
            onSave = { name, gov, addr, supervisor, cap, lat, lng ->
                onCreateWarehouse(name, gov, addr, supervisor, cap, lat, lng)
                showAddWarehouse = false
            }
        )
    }
}

@Composable
private fun WarehouseHubCard(hub: WarehouseHub) {
    val ratio = if (hub.capacity > 0) (hub.currentParcels.toFloat() / hub.capacity.toFloat()).coerceIn(0f, 1f) else 0f
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.width(235.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Warehouse, contentDescription = null, tint = WarehouseViolet)
                Spacer(Modifier.width(8.dp))
                Text(hub.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(4.dp))
            Text("${hub.governorate} • ${hub.address}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("المشرف: ${hub.supervisorName}", style = MaterialTheme.typography.labelSmall)
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { ratio },
                color = WarehouseViolet,
                modifier = Modifier.fillMaxWidth().height(7.dp)
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "السعة: ${hub.currentParcels} / ${hub.capacity} طرد",
                style = MaterialTheme.typography.labelSmall,
                color = WarehouseViolet
            )
        }
    }
}

@Composable
private fun AddWarehouseDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, Long, Double, Double) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var gov by remember { mutableStateOf(LogisticsGeoPresets.governorates.keys.first()) }
    var address by remember { mutableStateOf("") }
    var supervisor by remember { mutableStateOf("") }
    var capacityText by remember { mutableStateOf("1000") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إنشاء مستودع فرز", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("اسم المستودع") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("المحافظة:", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LogisticsGeoPresets.governorates.keys.forEach { g ->
                        FilterChip(selected = gov == g, onClick = { gov = g }, label = { Text(g) })
                    }
                }
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("العنوان") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = supervisor,
                    onValueChange = { supervisor = it },
                    label = { Text("اسم مشرف المستودع") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = capacityText,
                    onValueChange = { capacityText = it },
                    label = { Text("السعة الاستيعابية (طرد)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val preset = LogisticsGeoPresets.governorates[gov]?.first() ?: LogisticsGeoPresets.allZones.first()
                    onSave(
                        name,
                        gov,
                        address,
                        supervisor,
                        capacityText.toLongOrNull()?.coerceAtLeast(1L) ?: 1000L,
                        preset.lat,
                        preset.lng
                    )
                },
                enabled = name.isNotBlank() && address.isNotBlank() && supervisor.isNotBlank()
            ) {
                Text("حفظ المستودع")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}
