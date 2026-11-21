package com.example.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EditLocationAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import com.example.data.model.DeliveryOrder
import com.example.data.model.Driver
import com.example.ui.components.EmptyStateBanner
import com.example.ui.components.OrderSummaryCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.ExpressAmber
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.TelemetryCyan
import com.example.ui.viewmodel.LogisticsWorkspaceData

@Composable
fun LiveMapTrackingScreen(
    data: LogisticsWorkspaceData,
    focusedOrderId: String?,
    onSelectOrder: (DeliveryOrder) -> Unit,
    onUpdateLiveCoordinates: (DeliveryOrder?, Driver?, Double, Double) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var activeMapOrderId by remember(focusedOrderId) { mutableStateOf(focusedOrderId) }
    var activeMapDriverId by remember { mutableStateOf<String?>(null) }
    var isMoveMode by remember { mutableStateOf(false) }

    val filteredOrders = remember(data.orders, searchQuery) {
        if (searchQuery.isBlank()) data.orders
        else {
            val q = searchQuery.trim().lowercase()
            data.orders.filter {
                it.trackingCode.lowercase().contains(q) ||
                    it.customerName.lowercase().contains(q) ||
                    it.merchantName.lowercase().contains(q) ||
                    it.governorate.lowercase().contains(q) ||
                    it.region.lowercase().contains(q)
            }
        }
    }

    val selectedMapOrder = data.orders.firstOrNull { it.id == activeMapOrderId }
    val selectedMapDriver = data.drivers.firstOrNull { it.id == activeMapDriverId }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "الخريطة الحية وتتبع الطرود",
                subtitle = "تتبع الطلب من لحظة إنشائه عند التاجر وحتى استلام العميل"
            )
        }

        // Tracking Search bar
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                label = { Text("ابحث برمز التتبع (MSR-...) أو المحافظة أو العميل") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tracking_search_input")
            )
        }

        // Interactive Map
        item {
            InteractiveLogisticsMap(
                orders = filteredOrders,
                drivers = data.drivers,
                warehouses = data.warehouses,
                selectedOrderId = activeMapOrderId,
                selectedDriverId = activeMapDriverId,
                isTapMoveMode = isMoveMode,
                onSelectOrder = { ord ->
                    activeMapOrderId = ord.id
                    activeMapDriverId = ord.driverId ?: ord.pickupDriverId
                },
                onSelectDriver = { drv ->
                    activeMapDriverId = drv.id
                },
                onMapTapCoordinates = { lat, lng ->
                    if (isMoveMode && (selectedMapOrder != null || selectedMapDriver != null)) {
                        onUpdateLiveCoordinates(selectedMapOrder, selectedMapDriver, lat, lng)
                        isMoveMode = false
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(290.dp)
            )
        }

        // Active Map Selection Controls
        if (selectedMapOrder != null || selectedMapDriver != null) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (selectedMapOrder != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = selectedMapOrder.trackingCode,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = ExpressAmber
                                )
                                StatusPill(selectedMapOrder.statusEnum())
                            }
                            Text(
                                text = "المسار: ${selectedMapOrder.merchantName} -> ${selectedMapOrder.warehouseName ?: "مستودع الفرز"} -> ${selectedMapOrder.governorate} (${selectedMapOrder.region})",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        if (selectedMapDriver != null) {
                            Text(
                                text = "السائق المحدد: ${selectedMapDriver.name} • ${selectedMapDriver.governorate}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TelemetryCyan
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.EditLocationAlt, contentDescription = null, tint = ExpressAmber, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("وضع تحريك الموقع بالضغط على الخريطة", style = MaterialTheme.typography.bodySmall)
                            }
                            Switch(
                                checked = isMoveMode,
                                onCheckedChange = { isMoveMode = it }
                            )
                        }
                        if (selectedMapOrder != null) {
                            Button(
                                onClick = { onSelectOrder(selectedMapOrder) },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = TelemetryCyan),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Rounded.Timeline, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("فتح سجل التتبع الكامل لهذا الطرد")
                            }
                        }
                    }
                }
            }
        }

        item {
            SectionHeader(
                title = "نتائج التتبع (${filteredOrders.size})",
                subtitle = "اضغط على أي طرد لتحديده على الخريطة أو عرض رحلته"
            )
        }

        if (filteredOrders.isEmpty()) {
            item {
                EmptyStateBanner(
                    icon = Icons.Rounded.Timeline,
                    title = "لا توجد شحنات مطابقة للبحث",
                    subtitle = "أدخل رمز تتبع صحيح أو أنشئ طلباً جديداً من واجهة التاجر."
                )
            }
        } else {
            items(filteredOrders, key = { it.id }) { order ->
                OrderSummaryCard(
                    order = order,
                    onClick = { onSelectOrder(order) },
                    actionContent = {
                        OutlinedButton(
                            onClick = {
                                activeMapOrderId = order.id
                                activeMapDriverId = order.driverId ?: order.pickupDriverId
                            },
                            modifier = Modifier.fillMaxWidth().height(40.dp),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("تتبع على الخريطة الحية أعلاه")
                        }
                    }
                )
            }
        }
    }
}
