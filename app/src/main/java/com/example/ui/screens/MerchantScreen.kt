package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AddBox
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Storefront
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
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
import com.example.data.model.LogisticsGeoPresets
import com.example.data.model.OrderStatus
import com.example.data.util.ExcelOrderDraft
import com.example.ui.components.EmptyStateBanner
import com.example.ui.components.ExcelImportSheetDialog
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.OrderSummaryCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.formatCurrency
import com.example.ui.theme.DeliveredEmerald
import com.example.ui.theme.ExpressAmber
import com.example.ui.theme.TelemetryCyan
import com.example.ui.viewmodel.LogisticsWorkspaceData

@Composable
fun MerchantScreen(
    data: LogisticsWorkspaceData,
    isMutating: Boolean,
    onSelectOrder: (DeliveryOrder) -> Unit,
    onImportExcelOrders: (List<ExcelOrderDraft>, (List<DeliveryOrder>) -> Unit) -> Unit,
    onOpenQrQueue: (List<String>) -> Unit,
    onCreateOrder: (
        merchantName: String,
        merchantPhone: String,
        customerName: String,
        customerPhone: String,
        governorate: String,
        region: String,
        address: String,
        parcelDetails: String,
        weightKg: Double,
        codAmount: Double,
        deliveryFee: Double,
        pickupCommission: Double,
        driverCommission: Double,
        pickupLat: Double,
        pickupLng: Double,
        dropoffLat: Double,
        dropoffLng: Double,
        notes: String?,
        onDone: () -> Unit
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    var showCreateForm by remember { mutableStateOf(false) }
    var showExcelDialog by remember { mutableStateOf(false) }

    val canCreateOrders = data.hasPermission(AppPermission.CREATE_ORDERS)
    val canImportExcel = data.hasPermission(AppPermission.IMPORT_EXCEL)
    val canScanQr = data.hasPermission(AppPermission.SCAN_QR)

    if (showCreateForm) {
        BackHandler { showCreateForm = false }
        MerchantCreateOrderForm(
            data = data,
            isMutating = isMutating,
            onCancel = { showCreateForm = false },
            onSubmit = { mName, mPhone, cName, cPhone, gov, reg, addr, details, weight, cod, fee, pickupComm, driverComm, pLat, pLng, dLat, dLng, notes ->
                onCreateOrder(
                    mName, mPhone, cName, cPhone, gov, reg, addr, details, weight, cod, fee,
                    pickupComm, driverComm, pLat, pLng, dLat, dLng, notes
                ) { showCreateForm = false }
            }
        )
        return
    }

    val deliveredOrders = data.orders.filter { it.statusEnum() == OrderStatus.DELIVERED }
    val pendingWallet = deliveredOrders.filter { !it.merchantSettled }.sumOf { it.netMerchantPayout() }
    val settledWallet = deliveredOrders.filter { it.merchantSettled }.sumOf { it.netMerchantPayout() }
    val unverifiedOrders = remember(data.orders) { data.orders.filter { !it.qrVerified } }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "بوابة التاجر • MS Delivery",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "إدخال طلب فردي أو استيراد شيت إكسل وتوليد/مسح QR لكل طرد بالأردن",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            color = ExpressAmber.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Storefront,
                                contentDescription = null,
                                tint = ExpressAmber,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (canCreateOrders) {
                            Button(
                                onClick = { showCreateForm = true },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ExpressAmber,
                                    contentColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("merchant_new_order_button")
                            ) {
                                Icon(Icons.Rounded.AddBox, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("طلب جديد", fontWeight = FontWeight.Bold)
                            }
                        }
                        if (canImportExcel) {
                            OutlinedButton(
                                onClick = { showExcelDialog = true },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("merchant_import_excel_button")
                            ) {
                                Icon(Icons.Rounded.Description, contentDescription = null, tint = ExpressAmber, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("شيت إكسل", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        if (unverifiedOrders.isNotEmpty() && canScanQr) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = ExpressAmber.copy(alpha = 0.14f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${unverifiedOrders.size} طلب بانتظار مسح رمز QR",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = ExpressAmber
                            )
                            Text(
                                text = "امسح رموز QR الخاصة بطرود الشيت لتوثيقها قبل التسليم.",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = { onOpenQrQueue(unverifiedOrders.map { it.id }) },
                            colors = ButtonDefaults.buttonColors(containerColor = ExpressAmber),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("open_pending_qr_queue_button")
                        ) {
                            Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("مسح QR")
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                KpiMetricCard(
                    title = "مستحقات بانتظار التحويل",
                    value = formatCurrency(pendingWallet),
                    subtitle = "${deliveredOrders.count { !it.merchantSettled }} شحنة مسلمة",
                    icon = Icons.Rounded.AccountBalanceWallet,
                    accent = ExpressAmber,
                    modifier = Modifier.weight(1f)
                )
                KpiMetricCard(
                    title = "تم تحويله للتاجر",
                    value = formatCurrency(settledWallet),
                    subtitle = "صافي بعد خصم التوصيل",
                    icon = Icons.Rounded.CheckCircle,
                    accent = DeliveredEmerald,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            SectionHeader(
                title = "طرود التاجر (${data.orders.size})",
                subtitle = "اضغط على أي طلب لعرض بطاقة QR وتتبع رحلته خطوة بخطوة"
            )
        }

        if (data.orders.isEmpty()) {
            item {
                EmptyStateBanner(
                    icon = Icons.Rounded.Inventory2,
                    title = "لا توجد طلبات مدخلة بعد",
                    subtitle = "ابدأ بإدخال أول طرد أو استيراد شيت إكسل من الأزرار أعلاه.",
                    actionButton = if (canCreateOrders) {
                        {
                            Button(onClick = { showCreateForm = true }) {
                                Text("إنشاء أول طلب")
                            }
                        }
                    } else null
                )
            }
        } else {
            items(data.orders, key = { it.id }) { order ->
                OrderSummaryCard(
                    order = order,
                    onClick = { onSelectOrder(order) }
                )
            }
        }
    }

    if (showExcelDialog) {
        ExcelImportSheetDialog(
            workspace = data.workspace,
            defaultMerchantName = data.profile?.displayName?.ifBlank { "متجر التاجر" } ?: "متجر التاجر",
            defaultMerchantPhone = data.currentMember?.phone ?: "0790000000",
            isMutating = isMutating,
            onImportDrafts = { drafts ->
                onImportExcelOrders(drafts) {
                    showExcelDialog = false
                }
            },
            onDismiss = { showExcelDialog = false }
        )
    }
}

@Composable
private fun MerchantCreateOrderForm(
    data: LogisticsWorkspaceData,
    isMutating: Boolean,
    onCancel: () -> Unit,
    onSubmit: (
        String, String, String, String, String, String, String, String,
        Double, Double, Double, Double, Double, Double, Double, Double, Double, String?
    ) -> Unit
) {
    var merchantName by remember { mutableStateOf(data.profile?.displayName ?: "") }
    var merchantPhone by remember { mutableStateOf(data.currentMember?.phone ?: "") }
    var customerName by remember { mutableStateOf("") }
    var customerPhone by remember { mutableStateOf("") }
    var selectedGov by remember { mutableStateOf(LogisticsGeoPresets.governorates.keys.first()) }
    var selectedZone by remember { mutableStateOf(LogisticsGeoPresets.governorates[selectedGov]?.first()!!) }
    var address by remember { mutableStateOf("") }
    var parcelDetails by remember { mutableStateOf("") }
    var weightText by remember { mutableStateOf("1.5") }
    var codText by remember { mutableStateOf("25.0") }
    var feeText by remember { mutableStateOf(selectedZone.defaultDeliveryFee.toString()) }
    var pickupCommText by remember {
        mutableStateOf(data.workspace.resolvePickupCommission(selectedZone.defaultDeliveryFee).toString())
    }
    var driverCommText by remember {
        mutableStateOf(data.workspace.resolveDriverCommission(selectedZone.defaultDeliveryFee).toString())
    }
    var customCommEdited by remember { mutableStateOf(false) }
    var notes by remember { mutableStateOf("") }

    var dropoffLat by remember { mutableDoubleStateOf(selectedZone.lat) }
    var dropoffLng by remember { mutableDoubleStateOf(selectedZone.lng) }
    var showMapPinPicker by remember { mutableStateOf(false) }

    val pickupLat = 31.9539
    val pickupLng = 35.9106

    fun refreshDefaultRatesForFee(fee: Double) {
        if (!customCommEdited) {
            pickupCommText = data.workspace.resolvePickupCommission(fee).toString()
            driverCommText = data.workspace.resolveDriverCommission(fee).toString()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "إدخال طلب توصيل جديد",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            OutlinedButton(onClick = onCancel) {
                Text("إلغاء")
            }
        }

        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("1. بيانات التاجر (نقطة الاستلام)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = merchantName,
                    onValueChange = { merchantName = it },
                    label = { Text("اسم المتجر / التاجر") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("input_merchant_name")
                )
                OutlinedTextField(
                    value = merchantPhone,
                    onValueChange = { merchantPhone = it },
                    label = { Text("هاتف التاجر") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("input_merchant_phone")
                )
            }
        }

        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "2. معلومات العميل المستلم بالأردن (بدون حساب تطبيق)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                OutlinedTextField(
                    value = customerName,
                    onValueChange = { customerName = it },
                    label = { Text("اسم العميل المستلم") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("input_customer_name")
                )
                OutlinedTextField(
                    value = customerPhone,
                    onValueChange = { customerPhone = it },
                    label = { Text("رقم هاتف العميل") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("input_customer_phone")
                )

                Text("المحافظة:", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LogisticsGeoPresets.governorates.keys.forEach { gov ->
                        FilterChip(
                            selected = selectedGov == gov,
                            onClick = {
                                selectedGov = gov
                                val firstZone = LogisticsGeoPresets.governorates[gov]!!.first()
                                selectedZone = firstZone
                                feeText = firstZone.defaultDeliveryFee.toString()
                                refreshDefaultRatesForFee(firstZone.defaultDeliveryFee)
                                dropoffLat = firstZone.lat
                                dropoffLng = firstZone.lng
                            },
                            label = { Text(gov) }
                        )
                    }
                }

                Text("المنطقة / اللواء:", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LogisticsGeoPresets.governorates[selectedGov].orEmpty().forEach { zone ->
                        FilterChip(
                            selected = selectedZone.region == zone.region,
                            onClick = {
                                selectedZone = zone
                                feeText = zone.defaultDeliveryFee.toString()
                                refreshDefaultRatesForFee(zone.defaultDeliveryFee)
                                dropoffLat = zone.lat
                                dropoffLng = zone.lng
                            },
                            label = { Text(zone.region) }
                        )
                    }
                }

                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("العنوان التفصيلي للعميل") },
                    modifier = Modifier.fillMaxWidth().testTag("input_customer_address")
                )

                OutlinedButton(
                    onClick = { showMapPinPicker = !showMapPinPicker },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = TelemetryCyan)
                    Spacer(Modifier.width(6.dp))
                    Text(if (showMapPinPicker) "إخفاء محدد الخريطة" else "تحديد موقع التسليم يدوياً على خريطة الأردن")
                }

                if (showMapPinPicker) {
                    InteractiveLogisticsMap(
                        orders = emptyList(),
                        drivers = emptyList(),
                        warehouses = data.warehouses,
                        selectedOrderId = null,
                        selectedDriverId = null,
                        pinnedDropoffLatLng = dropoffLat to dropoffLng,
                        isTapMoveMode = true,
                        onMapTapCoordinates = { lat, lng ->
                            dropoffLat = lat
                            dropoffLng = lng
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                    )
                }
            }
        }

        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("3. تفاصيل الطرد، القيم والعمولات (قابلة للتعديل)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = parcelDetails,
                    onValueChange = { parcelDetails = it },
                    label = { Text("محتوى الطرد (مثال: ملابس / إلكترونيات)") },
                    modifier = Modifier.fillMaxWidth().testTag("input_parcel_details")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = codText,
                        onValueChange = { codText = it },
                        label = { Text("التحصيل COD") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("input_cod_amount")
                    )
                    OutlinedTextField(
                        value = feeText,
                        onValueChange = {
                            feeText = it
                            it.toDoubleOrNull()?.let { f -> refreshDefaultRatesForFee(f) }
                        },
                        label = { Text("أجرة التوصيل") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("input_delivery_fee")
                    )
                    OutlinedTextField(
                        value = weightText,
                        onValueChange = { weightText = it },
                        label = { Text("الوزن كغم") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(0.8f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = pickupCommText,
                        onValueChange = {
                            pickupCommText = it
                            customCommEdited = true
                        },
                        label = { Text("عمولة الاستلام م1 (د.أ)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("input_pickup_commission")
                    )
                    OutlinedTextField(
                        value = driverCommText,
                        onValueChange = {
                            driverCommText = it
                            customCommEdited = true
                        },
                        label = { Text("عمولة التوصيل م2 (د.أ)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("input_driver_commission")
                    )
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("ملاحظات إضافية (اختياري)") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        val codVal = codText.toDoubleOrNull() ?: 0.0
        val feeVal = feeText.toDoubleOrNull() ?: 0.0
        val pickupVal = pickupCommText.toDoubleOrNull() ?: data.workspace.resolvePickupCommission(feeVal)
        val driverVal = driverCommText.toDoubleOrNull() ?: data.workspace.resolveDriverCommission(feeVal)
        val netMerchant = (codVal - feeVal).coerceAtLeast(0.0)
        Surface(
            color = DeliveredEmerald.copy(alpha = 0.12f),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("صافي مستحقات التاجر المتوقع:", style = MaterialTheme.typography.bodyMedium)
                Text(formatCurrency(netMerchant), fontWeight = FontWeight.Bold, color = DeliveredEmerald)
            }
        }

        val canSubmit = merchantName.isNotBlank() &&
            merchantPhone.trim().length >= 4 &&
            customerName.isNotBlank() &&
            customerPhone.trim().length >= 4 &&
            address.isNotBlank() &&
            parcelDetails.isNotBlank() &&
            !isMutating

        Button(
            onClick = {
                onSubmit(
                    merchantName,
                    merchantPhone,
                    customerName,
                    customerPhone,
                    selectedGov,
                    selectedZone.region,
                    address,
                    parcelDetails,
                    weightText.toDoubleOrNull() ?: 1.0,
                    codVal,
                    feeVal,
                    pickupVal,
                    driverVal,
                    pickupLat,
                    pickupLng,
                    dropoffLat,
                    dropoffLng,
                    notes.ifBlank { null }
                )
            },
            enabled = canSubmit,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("submit_merchant_order_button")
        ) {
            Text(
                text = if (isMutating) "جاري حفظ وإرسال الطلب..." else "اعتماد وإرسال الطلب مع توليد QR",
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(Modifier.height(16.dp))
    }
}
