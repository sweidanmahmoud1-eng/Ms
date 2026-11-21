package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Tune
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AppPermission
import com.example.data.model.CommissionMode
import com.example.data.model.DeliveryOrder
import com.example.data.model.Driver
import com.example.data.model.DriverRoleType
import com.example.data.model.DriverStatus
import com.example.data.model.JoinRequest
import com.example.data.model.LogisticsGeoPresets
import com.example.data.model.OrderStatus
import com.example.data.model.UserRole
import com.example.data.model.VehicleType
import com.example.ui.components.EmptyStateBanner
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.OrderSummaryCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.formatCurrency
import com.example.ui.theme.AlertRose
import com.example.ui.theme.DeliveredEmerald
import com.example.ui.theme.DispatchIndigo
import com.example.ui.theme.ExpressAmber
import com.example.ui.theme.SlateMidnight
import com.example.ui.theme.TelemetryCyan
import com.example.ui.theme.WarehouseViolet
import com.example.ui.viewmodel.AppDestination
import com.example.ui.viewmodel.LogisticsWorkspaceData

@Composable
fun DashboardScreen(
    data: LogisticsWorkspaceData,
    onSelectOrder: (DeliveryOrder) -> Unit,
    onNavigate: (AppDestination) -> Unit,
    onSwitchRole: (UserRole) -> Unit,
    onAssignPickupDriver: (DeliveryOrder, Driver) -> Unit,
    onAssignDeliveryDriver: (DeliveryOrder, Driver) -> Unit,
    onCreateDriver: (String, String, DriverRoleType, String, String, VehicleType, String, Double, Double) -> Unit,
    onUpdatePricingSettings: (CommissionMode, Double, Double, Double, Double, Double) -> Unit,
    onUpsertMember: (String, String, String, UserRole, List<String>, String?, Boolean) -> Unit,
    onRemoveMember: (String) -> Unit,
    onApproveJoinRequest: (JoinRequest, UserRole, List<String>, String?) -> Unit,
    onRejectJoinRequest: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val metrics = data.metrics
    var selectedFilter by remember { mutableStateOf("ALL") }
    var orderToAssignPickup by remember { mutableStateOf<DeliveryOrder?>(null) }
    var orderToAssignDelivery by remember { mutableStateOf<DeliveryOrder?>(null) }
    var showAddDriverDialog by remember { mutableStateOf(false) }
    var showPermissionsDialog by remember { mutableStateOf(false) }
    var showPricingDialog by remember { mutableStateOf(false) }

    val pendingRequestsCount = data.joinRequests.count { it.status == "PENDING" }
    val canManagePermissions = data.hasPermission(AppPermission.MANAGE_PERMISSIONS)
    val canEditPricing = data.hasPermission(AppPermission.EDIT_PRICING)

    val filteredOrders = remember(data.orders, selectedFilter) {
        when (selectedFilter) {
            "STAGE1" -> data.orders.filter {
                it.statusEnum() in listOf(OrderStatus.CREATED, OrderStatus.PICKUP_ASSIGNED, OrderStatus.PICKED_UP_FROM_MERCHANT)
            }
            "WAREHOUSE" -> data.orders.filter {
                it.statusEnum() in listOf(OrderStatus.AT_WAREHOUSE, OrderStatus.SORTED_BY_ZONE)
            }
            "STAGE2" -> data.orders.filter {
                it.statusEnum() in listOf(OrderStatus.DELIVERY_ASSIGNED, OrderStatus.OUT_FOR_DELIVERY)
            }
            "DELIVERED" -> data.orders.filter { it.statusEnum() == OrderStatus.DELIVERED }
            else -> data.orders
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Executive Command Banner
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(SlateMidnight, Color(0xFF1E293B))
                            )
                        )
                        .padding(18.dp)
                ) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "إدارة MS Delivery • الأردن",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "متابعة حية: التاجر -> الاستلام (م1) -> المستودع -> سائق المحافظة -> العميل",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFCBD5E1)
                                )
                            }
                            Surface(
                                color = ExpressAmber.copy(alpha = 0.2f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(
                                    text = "${metrics.onRouteDrivers}/${metrics.totalDrivers} سائق نشط",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ExpressAmber,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        // Quick Portal Role Jump Chips (Admin only)
                        if (data.isWorkspaceAdmin) {
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                QuickPortalButton("التاجر", Icons.Rounded.Storefront, ExpressAmber) {
                                    onSwitchRole(UserRole.MERCHANT)
                                }
                                QuickPortalButton("المستودع", Icons.Rounded.Warehouse, WarehouseViolet) {
                                    onSwitchRole(UserRole.WAREHOUSE)
                                }
                                QuickPortalButton("السائق", Icons.Rounded.LocalShipping, TelemetryCyan) {
                                    onSwitchRole(UserRole.DRIVER)
                                }
                                QuickPortalButton("المحاسب", Icons.Rounded.AccountBalanceWallet, DeliveredEmerald) {
                                    onSwitchRole(UserRole.ACCOUNTANT)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Admin Governance & Pricing Controls
        if (canManagePermissions || canEditPricing) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (canManagePermissions) {
                        Button(
                            onClick = { showPermissionsDialog = true },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (pendingRequestsCount > 0) ExpressAmber else DispatchIndigo
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("open_permissions_dialog_button")
                        ) {
                            Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (pendingRequestsCount > 0) "الصلاحيات (${data.members.size}) • $pendingRequestsCount طلب"
                                else "صلاحيات المستخدمين (${data.members.size})",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    if (canEditPricing) {
                        OutlinedButton(
                            onClick = { showPricingDialog = true },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("open_pricing_settings_button")
                        ) {
                            Icon(Icons.Rounded.Tune, contentDescription = null, tint = ExpressAmber, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("تخصيص العمولات والقيم", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // KPI Grid (2x2)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                KpiMetricCard(
                    title = "إجمالي الطرود",
                    value = "${metrics.totalOrders}",
                    subtitle = "${metrics.awaitingPickup} بانتظار الاستلام • ${metrics.unverifiedQrOrdersCount} QR معلق",
                    icon = Icons.Rounded.Inventory2,
                    accent = ExpressAmber,
                    modifier = Modifier.weight(1f)
                )
                KpiMetricCard(
                    title = "في المستودع / الفرز",
                    value = "${metrics.atWarehouseSorting}",
                    subtitle = "${metrics.outForCustomerDelivery} في طريقها للعميل",
                    icon = Icons.Rounded.Warehouse,
                    accent = WarehouseViolet,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                KpiMetricCard(
                    title = "تم التسليم للعملاء",
                    value = "${metrics.deliveredCount}",
                    subtitle = "تحصيل COD: ${formatCurrency(metrics.totalCodCollected)}",
                    icon = Icons.Rounded.CheckCircle,
                    accent = DeliveredEmerald,
                    modifier = Modifier.weight(1f)
                )
                KpiMetricCard(
                    title = "صافي الربح",
                    value = formatCurrency(metrics.netCompanyProfit),
                    subtitle = "إيراد التوصيل: ${formatCurrency(metrics.totalDeliveryRevenue)}",
                    icon = Icons.AutoMirrored.Rounded.TrendingUp,
                    accent = TelemetryCyan,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Pipeline Distribution Chart + Governorate Breakdown
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "تحليل مراحل الطرود والتوزيع الجغرافي في الأردن",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val segments = listOf(
                            Triple("استلام م1", metrics.awaitingPickup + metrics.inTransitToWarehouse, ExpressAmber),
                            Triple("المستودع والفرز", metrics.atWarehouseSorting, WarehouseViolet),
                            Triple("توصيل م2", metrics.outForCustomerDelivery, TelemetryCyan),
                            Triple("مسلّمة", metrics.deliveredCount, DeliveredEmerald),
                            Triple("مرتجع/ملغي", metrics.returnedOrCancelled, AlertRose)
                        )
                        PipelineDonutChart(
                            segments = segments,
                            total = metrics.totalOrders,
                            modifier = Modifier.size(116.dp)
                        )
                        Spacer(Modifier.width(16.dp))
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            segments.forEach { (label, count, color) ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(9.dp)
                                                .clip(CircleShape)
                                                .background(color)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(label, style = MaterialTheme.typography.bodySmall)
                                    }
                                    Text(
                                        text = "$count",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = color
                                    )
                                }
                            }
                        }
                    }

                    if (metrics.ordersByGovernorate.isNotEmpty()) {
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = "توزيع الشحنات حسب المحافظات",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        val maxGov = metrics.ordersByGovernorate.values.maxOrNull()?.coerceAtLeast(1) ?: 1
                        metrics.ordersByGovernorate.entries.take(6).forEach { (gov, count) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = gov,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.width(105.dp)
                                )
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(10.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(count.toFloat() / maxGov.toFloat())
                                            .height(10.dp)
                                            .clip(RoundedCornerShape(50))
                                            .background(TelemetryCyan)
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "$count",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }

        // Live Fleet Map Preview Card
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onNavigate(AppDestination.LIVE_MAP) }
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    SectionHeader(
                        title = "خريطة الأردن الحية للأسطول والطرود",
                        subtitle = "اضغط لتكبير الخريطة والتفاعل المباشر",
                        trailing = {
                            OutlinedButton(onClick = { onNavigate(AppDestination.LIVE_MAP) }) {
                                Icon(Icons.Rounded.Map, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("فتح الخريطة")
                            }
                        }
                    )
                    Spacer(Modifier.height(8.dp))
                    InteractiveLogisticsMap(
                        orders = data.orders,
                        drivers = data.drivers,
                        warehouses = data.warehouses,
                        selectedOrderId = null,
                        selectedDriverId = null,
                        showControls = false,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(190.dp)
                    )
                }
            }
        }

        // Fleet Management Section
        item {
            SectionHeader(
                title = "أسطول السائقين (${data.drivers.size})",
                subtitle = "سائقو الاستلام (م1) وسائقو المحافظات والمناطق (م2)",
                trailing = {
                    Button(
                        onClick = { showAddDriverDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("admin_add_driver_button")
                    ) {
                        Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("إضافة سائق")
                    }
                }
            )
        }

        if (data.drivers.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    data.drivers.forEach { driver ->
                        DriverMiniCard(driver = driver)
                    }
                }
            }
        } else {
            item {
                EmptyStateBanner(
                    icon = Icons.Rounded.DirectionsCar,
                    title = "لا يوجد سائقون مسجلون بعد",
                    subtitle = "أضف سائقي المرحلة الأولى (استلام من التجار) وسائقي المحافظات الـ12 في الأردن (المرحلة الثانية).",
                    actionButton = {
                        Button(onClick = { showAddDriverDialog = true }) {
                            Icon(Icons.Rounded.Add, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("تسجيل أول سائق")
                        }
                    }
                )
            }
        }

        // Orders Management & Assignment Section
        item {
            SectionHeader(
                title = "إدارة الطلبات والطرود (${filteredOrders.size})",
                subtitle = "اضغط على أي طرد لعرض رمز QR وسجل التتبع الكامل"
            )
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "ALL" to "الكل",
                    "STAGE1" to "المرحلة 1 (استلام)",
                    "WAREHOUSE" to "المستودع والفرز",
                    "STAGE2" to "المرحلة 2 (توصيل)",
                    "DELIVERED" to "تم التسليم"
                ).forEach { (key, label) ->
                    FilterChip(
                        selected = selectedFilter == key,
                        onClick = { selectedFilter = key },
                        label = { Text(label) }
                    )
                }
            }
        }

        if (filteredOrders.isEmpty()) {
            item {
                EmptyStateBanner(
                    icon = Icons.Rounded.Inventory2,
                    title = "لا توجد طلبات ضمن هذا الفلتر",
                    subtitle = "يمكن للتاجر إدخال طرود أو استيراد شيت إكسل من واجهة التاجر لتظهر هنا فوراً.",
                    actionButton = {
                        Button(onClick = { onSwitchRole(UserRole.MERCHANT) }) {
                            Text("الانتقال لواجهة التاجر")
                        }
                    }
                )
            }
        } else {
            items(filteredOrders, key = { it.id }) { order ->
                OrderSummaryCard(
                    order = order,
                    onClick = { onSelectOrder(order) },
                    actionContent = {
                        val st = order.statusEnum()
                        if (st == OrderStatus.CREATED) {
                            Button(
                                onClick = { orderToAssignPickup = order },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = DispatchIndigo),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp)
                            ) {
                                Text("تعيين سائق استلام (المرحلة 1)")
                            }
                        } else if (st == OrderStatus.SORTED_BY_ZONE) {
                            Button(
                                onClick = { orderToAssignDelivery = order },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = TelemetryCyan),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp)
                            ) {
                                Text("توزيع على سائق ${order.governorate} (المرحلة 2)")
                            }
                        }
                    }
                )
            }
        }
    }

    // Dialog: Assign Stage 1 Pickup Driver
    orderToAssignPickup?.let { targetOrder ->
        val pickupDrivers = data.drivers.filter {
            it.roleTypeEnum() in listOf(DriverRoleType.PICKUP, DriverRoleType.BOTH) &&
                it.statusEnum() != DriverStatus.OFF_DUTY
        }
        AssignDriverPickerDialog(
            title = "تعيين سائق استلام من التاجر",
            subtitle = "الطلب ${targetOrder.trackingCode} • ${targetOrder.merchantName}",
            drivers = pickupDrivers,
            emptyHint = "لا يوجد سائقو استلام متاحون. أضف سائق استلام من الأعلى.",
            onDismiss = { orderToAssignPickup = null },
            onSelect = { drv ->
                onAssignPickupDriver(targetOrder, drv)
                orderToAssignPickup = null
            }
        )
    }

    // Dialog: Assign Stage 2 Delivery Driver (Filtered/Prioritized by Governorate & Zone)
    orderToAssignDelivery?.let { targetOrder ->
        val deliveryDrivers = data.drivers.filter {
            it.roleTypeEnum() in listOf(DriverRoleType.DELIVERY, DriverRoleType.BOTH) &&
                it.statusEnum() != DriverStatus.OFF_DUTY
        }.sortedByDescending {
            (it.governorate == targetOrder.governorate) && (it.assignedZone == targetOrder.region)
        }
        AssignDriverPickerDialog(
            title = "توزيع على سائق التوصيل (${targetOrder.governorate})",
            subtitle = "المنطقة: ${targetOrder.region} • العميل: ${targetOrder.customerName}",
            drivers = deliveryDrivers,
            emptyHint = "لا يوجد سائقو توصيل متاحون. أضف سائق توصيل للمحافظة.",
            onDismiss = { orderToAssignDelivery = null },
            onSelect = { drv ->
                onAssignDeliveryDriver(targetOrder, drv)
                orderToAssignDelivery = null
            }
        )
    }

    if (showAddDriverDialog) {
        AddDriverDialog(
            onDismiss = { showAddDriverDialog = false },
            onSave = { name, phone, type, gov, zone, vehicle, plate, lat, lng ->
                onCreateDriver(name, phone, type, gov, zone, vehicle, plate, lat, lng)
                showAddDriverDialog = false
            }
        )
    }

    if (showPermissionsDialog) {
        PermissionsManagementDialog(
            workspace = data.workspace,
            members = data.members,
            joinRequests = data.joinRequests,
            onUpsertMember = onUpsertMember,
            onRemoveMember = onRemoveMember,
            onApproveRequest = onApproveJoinRequest,
            onRejectRequest = onRejectJoinRequest,
            onDismiss = { showPermissionsDialog = false }
        )
    }

    if (showPricingDialog) {
        PricingSettingsDialog(
            workspace = data.workspace,
            onSave = onUpdatePricingSettings,
            onDismiss = { showPricingDialog = false }
        )
    }
}

@Composable
private fun QuickPortalButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    color: Color,
    onClick: () -> Unit
) {
    Surface(
        color = color.copy(alpha = 0.16f),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = label, tint = color, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = Color.White)
        }
    }
}

@Composable
private fun PipelineDonutChart(
    segments: List<Triple<String, Int, Color>>,
    total: Int,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        val trackColor = MaterialTheme.colorScheme.surfaceVariant
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = 20f
            val diameter = size.minDimension - stroke
            val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
            val arcSize = Size(diameter, diameter)
            if (total <= 0) {
                drawArc(
                    color = trackColor,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
            } else {
                var startAngle = -90f
                segments.forEach { (_, count, color) ->
                    if (count > 0) {
                        val sweep = (count.toFloat() / total.toFloat()) * 360f
                        drawArc(
                            color = color,
                            startAngle = startAngle,
                            sweepAngle = (sweep - 3f).coerceAtLeast(2f),
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = stroke, cap = StrokeCap.Round)
                        )
                        startAngle += sweep
                    }
                }
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "$total",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "طرد",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun DriverMiniCard(driver: Driver) {
    val stColor = when (driver.statusEnum()) {
        DriverStatus.AVAILABLE -> DeliveredEmerald
        DriverStatus.ON_ROUTE -> TelemetryCyan
        DriverStatus.OFF_DUTY -> AlertRose
    }
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.width(220.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = driver.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(stColor)
                )
            }
            Text(
                text = driver.roleTypeEnum().titleAr,
                style = MaterialTheme.typography.labelSmall,
                color = ExpressAmber
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "${driver.governorate} • ${driver.assignedZone}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("نشطة: ${driver.activeOrdersCount}", style = MaterialTheme.typography.labelSmall)
                Text("مكتملة: ${driver.completedOrdersCount}", style = MaterialTheme.typography.labelSmall, color = DeliveredEmerald)
            }
        }
    }
}

@Composable
fun AssignDriverPickerDialog(
    title: String,
    subtitle: String,
    drivers: List<Driver>,
    emptyHint: String,
    onDismiss: () -> Unit,
    onSelect: (Driver) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (drivers.isEmpty()) {
                    Text(emptyHint, style = MaterialTheme.typography.bodySmall, color = AlertRose)
                } else {
                    drivers.forEach { drv ->
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(drv) }
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(drv.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "${drv.governorate} - ${drv.assignedZone} • ${drv.vehicleEnum().titleAr}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(
                                    text = "${drv.roleTypeEnum().titleAr} • مهام حالية: ${drv.activeOrdersCount}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TelemetryCyan
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("إغلاق") }
        }
    )
}

@Composable
fun AddDriverDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, DriverRoleType, String, String, VehicleType, String, Double, Double) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var roleType by remember { mutableStateOf(DriverRoleType.BOTH) }
    var selectedGov by remember { mutableStateOf(LogisticsGeoPresets.governorates.keys.first()) }
    var selectedZone by remember { mutableStateOf(LogisticsGeoPresets.governorates[selectedGov]?.first()) }
    var vehicleType by remember { mutableStateOf(VehicleType.VAN) }
    var plate by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إضافة سائق للأسطول", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("اسم السائق") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("رقم الهاتف") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = plate,
                    onValueChange = { plate = it },
                    label = { Text("رقم لوحة المركبة") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("دور السائق:", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DriverRoleType.entries.forEach { t ->
                        FilterChip(
                            selected = roleType == t,
                            onClick = { roleType = t },
                            label = { Text(t.titleAr, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                Text("المحافظة المخصصة:", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LogisticsGeoPresets.governorates.keys.forEach { gov ->
                        FilterChip(
                            selected = selectedGov == gov,
                            onClick = {
                                selectedGov = gov
                                selectedZone = LogisticsGeoPresets.governorates[gov]?.first()
                            },
                            label = { Text(gov, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                val zones = LogisticsGeoPresets.governorates[selectedGov].orEmpty()
                if (zones.isNotEmpty()) {
                    Text("المنطقة:", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        zones.forEach { z ->
                            FilterChip(
                                selected = selectedZone?.region == z.region,
                                onClick = { selectedZone = z },
                                label = { Text(z.region, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    VehicleType.entries.forEach { v ->
                        FilterChip(
                            selected = vehicleType == v,
                            onClick = { vehicleType = v },
                            label = { Text(v.titleAr, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val zone = selectedZone ?: LogisticsGeoPresets.allZones.first()
                    onSave(
                        name,
                        phone,
                        roleType,
                        selectedGov,
                        zone.region,
                        vehicleType,
                        plate,
                        zone.lat,
                        zone.lng
                    )
                },
                enabled = name.isNotBlank() && phone.trim().length >= 4 && plate.isNotBlank()
            ) {
                Text("حفظ السائق")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}
