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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.AppPermission
import com.example.data.model.CommissionMode
import com.example.data.model.DeliveryOrder
import com.example.data.model.FinancialTransaction
import com.example.data.model.OrderStatus
import com.example.data.model.TransactionDirection
import com.example.data.model.TransactionStatus
import com.example.data.model.TransactionType
import com.example.ui.components.EmptyStateBanner
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.VerifiedCheckBadge
import com.example.ui.components.formatCurrency
import com.example.ui.theme.AlertRose
import com.example.ui.theme.DeliveredEmerald
import com.example.ui.theme.ExpressAmber
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.TelemetryCyan
import com.example.ui.viewmodel.LogisticsWorkspaceData

@Composable
fun AccountantScreen(
    data: LogisticsWorkspaceData,
    onSelectOrder: (DeliveryOrder) -> Unit,
    onSettleMerchantOrder: (DeliveryOrder) -> Unit,
    onSettleTransaction: (String) -> Unit,
    onAddCustomFinancialEntry: (
        type: TransactionType,
        customCategory: String,
        direction: TransactionDirection,
        partyName: String,
        description: String,
        amount: Double,
        status: TransactionStatus
    ) -> Unit,
    onDeleteCustomTransaction: (String) -> Unit,
    onUpdatePricingSettings: (CommissionMode, Double, Double, Double, Double, Double) -> Unit,
    modifier: Modifier = Modifier
) {
    var txFilter by remember { mutableStateOf("ALL") }
    var showCustomEntryDialog by remember { mutableStateOf(false) }
    var showPricingDialog by remember { mutableStateOf(false) }

    val canEditPricing = data.hasPermission(AppPermission.EDIT_PRICING)
    val metrics = data.metrics
    val pendingMerchantOrders = remember(data.orders) {
        data.orders.filter { it.statusEnum() == OrderStatus.DELIVERED && !it.merchantSettled }
    }

    val filteredTx = remember(data.transactions, txFilter) {
        when (txFilter) {
            "INFLOW" -> data.transactions.filter { it.directionEnum() == TransactionDirection.INFLOW }
            "OUTFLOW" -> data.transactions.filter { it.directionEnum() == TransactionDirection.OUTFLOW }
            "CUSTOM" -> data.transactions.filter { it.typeEnum() == TransactionType.CUSTOM_ENTRY }
            "PENDING" -> data.transactions.filter { it.statusEnum() == TransactionStatus.PENDING }
            else -> data.transactions
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(
                title = "المحاسب والنظام المالي المرن",
                subtitle = "قيود تلقائية + كتابة قيود مالية مخصصة وتعديل القيم والعمولات (د.أ)",
                trailing = {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (canEditPricing) {
                            OutlinedButton(
                                onClick = { showPricingDialog = true },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("accountant_pricing_button")
                            ) {
                                Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("العمولات", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        Button(
                            onClick = { showCustomEntryDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("add_custom_entry_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("قيد مالي")
                        }
                    }
                }
            )
        }

        // Financial KPIs
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                KpiMetricCard(
                    title = "إجمالي تحصيل COD",
                    value = formatCurrency(metrics.totalCodCollected),
                    subtitle = "قيود واردة مخصصة: ${formatCurrency(metrics.customInflowTotal)}",
                    icon = Icons.Rounded.Payments,
                    accent = TelemetryCyan,
                    modifier = Modifier.weight(1f)
                )
                KpiMetricCard(
                    title = "صافي أرباح الشركة",
                    value = formatCurrency(metrics.netCompanyProfit),
                    subtitle = "إيرادات وقيود واردة - عمولات وصادرات",
                    icon = Icons.AutoMirrored.Rounded.TrendingUp,
                    accent = DeliveredEmerald,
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
                    title = "مستحقات التجار المعلقة",
                    value = formatCurrency(metrics.pendingMerchantPayouts),
                    subtitle = "${pendingMerchantOrders.size} شحنة للتسوية",
                    icon = Icons.Rounded.AccountBalance,
                    accent = ExpressAmber,
                    modifier = Modifier.weight(1f)
                )
                KpiMetricCard(
                    title = "عمولات ومصاريف وقيود صادرة",
                    value = formatCurrency(metrics.totalDriverCommissions + metrics.totalOperatingExpenses + metrics.customOutflowTotal),
                    subtitle = "عمولات: ${formatCurrency(metrics.totalDriverCommissions)} • قيود صادرة: ${formatCurrency(metrics.customOutflowTotal)}",
                    icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                    accent = AlertRose,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Pending Merchant Settlements
        if (pendingMerchantOrders.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "تسويات التجار المستحقة (${pendingMerchantOrders.size})",
                    subtitle = "شحنات مسلمة للعملاء وبانتظار تحويل صافي المبلغ للتاجر"
                )
            }
            items(pendingMerchantOrders, key = { "settle_${it.id}" }) { order ->
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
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
                                text = "${order.merchantName} • ${order.trackingCode}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "COD ${formatCurrency(order.codAmount)} - توصيل ${formatCurrency(order.deliveryFee)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "الصافي المستحق: ${formatCurrency(order.netMerchantPayout())}",
                                style = MaterialTheme.typography.labelLarge,
                                color = DeliveredEmerald,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Button(
                                onClick = { onSettleMerchantOrder(order) },
                                colors = ButtonDefaults.buttonColors(containerColor = DeliveredEmerald),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("تسوية الآن")
                            }
                            TextButton(onClick = { onSelectOrder(order) }) {
                                Text("عرض القيم", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }

        // Ledger Filter
        item {
            SectionHeader(
                title = "دفتر القيود المالية (${filteredTx.size})",
                subtitle = "جميع الحركات التلقائية والقيود المكتوبة يدوياً"
            )
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "ALL" to "الكل",
                    "CUSTOM" to "قيود مكتوبة يدوياً",
                    "INFLOW" to "الواردات",
                    "OUTFLOW" to "الصادرات والعمولات",
                    "PENDING" to "معلقة للتسوية"
                ).forEach { (k, label) ->
                    FilterChip(
                        selected = txFilter == k,
                        onClick = { txFilter = k },
                        label = { Text(label) }
                    )
                }
            }
        }

        if (filteredTx.isEmpty()) {
            item {
                EmptyStateBanner(
                    icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                    title = "لا توجد قيود مالية ضمن هذا التصنيف",
                    subtitle = "أضف قيداً مالياً بطريقتك من زر (قيد مالي) أو ستظهر القيود تلقائياً عند تسليم الطرود."
                )
            }
        } else {
            items(filteredTx, key = { it.id }) { tx ->
                TransactionRowCard(
                    tx = tx,
                    onSettle = { onSettleTransaction(tx.id) },
                    onDeleteCustom = { onDeleteCustomTransaction(tx.id) }
                )
            }
        }
    }

    if (showCustomEntryDialog) {
        CustomAccountingEntryDialog(
            onDismiss = { showCustomEntryDialog = false },
            onSave = { type, category, direction, party, desc, amt, status ->
                onAddCustomFinancialEntry(type, category, direction, party, desc, amt, status)
                showCustomEntryDialog = false
            }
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
private fun CustomAccountingEntryDialog(
    onDismiss: () -> Unit,
    onSave: (
        type: TransactionType,
        customCategory: String,
        direction: TransactionDirection,
        partyName: String,
        description: String,
        amount: Double,
        status: TransactionStatus
    ) -> Unit
) {
    var selectedType by remember { mutableStateOf(TransactionType.CUSTOM_ENTRY) }
    var customCategory by remember { mutableStateOf("") }
    var direction by remember { mutableStateOf(TransactionDirection.OUTFLOW) }
    var party by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var status by remember { mutableStateOf(TransactionStatus.SETTLED) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إضافة قيد مالي (حسب كتابتك)", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("نوع القيد:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        TransactionType.CUSTOM_ENTRY to "قيد حر مخصص",
                        TransactionType.OPERATING_EXPENSE to "مصروف تشغيلي",
                        TransactionType.DELIVERY_REVENUE to "إيراد إضافي",
                        TransactionType.DRIVER_PAYOUT to "دفعة/عمولة سائق",
                        TransactionType.MERCHANT_PAYOUT to "دفعة لتاجر",
                        TransactionType.COD_COLLECTION to "تحصيل نقدي"
                    ).forEach { (t, label) ->
                        FilterChip(
                            selected = selectedType == t,
                            onClick = {
                                selectedType = t
                                direction = when (t) {
                                    TransactionType.DELIVERY_REVENUE, TransactionType.COD_COLLECTION -> TransactionDirection.INFLOW
                                    TransactionType.OPERATING_EXPENSE, TransactionType.DRIVER_PAYOUT, TransactionType.MERCHANT_PAYOUT -> TransactionDirection.OUTFLOW
                                    TransactionType.CUSTOM_ENTRY -> direction
                                }
                            },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                OutlinedTextField(
                    value = customCategory,
                    onValueChange = { customCategory = it },
                    label = { Text("اسم البند / التصنيف (اكتبه بطريقتك)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("custom_tx_category_input")
                )

                Text("اتجاه الحركة:", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = direction == TransactionDirection.INFLOW,
                        onClick = { direction = TransactionDirection.INFLOW },
                        label = { Text("وارد (+) للصندوق") }
                    )
                    FilterChip(
                        selected = direction == TransactionDirection.OUTFLOW,
                        onClick = { direction = TransactionDirection.OUTFLOW },
                        label = { Text("صادر (-) مصروف/دفعة") }
                    )
                }

                OutlinedTextField(
                    value = party,
                    onValueChange = { party = it },
                    label = { Text("الجهة / المستفيد (مثال: اسم التاجر، السائق، محطة وقود)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("custom_tx_party_input")
                )
                OutlinedTextField(
                    value = desc,
                    onValueChange = { desc = it },
                    label = { Text("البيان / الوصف التفصيلي") },
                    modifier = Modifier.fillMaxWidth().testTag("custom_tx_desc_input")
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("المبلغ (د.أ)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("custom_tx_amount_input")
                )

                Text("حالة التسوية:", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = status == TransactionStatus.SETTLED,
                        onClick = { status = TransactionStatus.SETTLED },
                        label = { Text("تمت التسوية") }
                    )
                    FilterChip(
                        selected = status == TransactionStatus.PENDING,
                        onClick = { status = TransactionStatus.PENDING },
                        label = { Text("ذمة معلقة") }
                    )
                }
            }
        },
        confirmButton = {
            val amt = amountText.toDoubleOrNull() ?: 0.0
            Button(
                onClick = {
                    onSave(selectedType, customCategory.trim(), direction, party.trim(), desc.trim(), amt, status)
                },
                enabled = party.isNotBlank() && amt > 0.0 && (customCategory.isNotBlank() || desc.isNotBlank()),
                modifier = Modifier.testTag("save_custom_tx_button")
            ) {
                Text("حفظ القيد المالي")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@Composable
private fun TransactionRowCard(
    tx: FinancialTransaction,
    onSettle: () -> Unit,
    onDeleteCustom: () -> Unit
) {
    val isInflow = tx.directionEnum() == TransactionDirection.INFLOW
    val color = if (isInflow) DeliveredEmerald else AlertRose
    val isPending = tx.statusEnum() == TransactionStatus.PENDING
    val isCustom = tx.typeEnum() == TransactionType.CUSTOM_ENTRY

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = color.copy(alpha = 0.14f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = if (isInflow) Icons.Rounded.ArrowDownward else Icons.Rounded.ArrowUpward,
                    contentDescription = tx.directionEnum().titleAr,
                    tint = color,
                    modifier = Modifier.padding(9.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tx.displayTitle(),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${tx.partyName} • ${tx.description}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!tx.trackingCode.isNullOrBlank()) {
                    Text(
                        text = tx.trackingCode,
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = ExpressAmber
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = (if (isInflow) "+" else "-") + formatCurrency(tx.amount),
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = color
                )
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isPending) {
                        OutlinedButton(
                            onClick = onSettle,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                            modifier = Modifier.height(30.dp)
                        ) {
                            Text("تسوية", style = MaterialTheme.typography.labelSmall)
                        }
                    } else {
                        VerifiedCheckBadge("مسوّى")
                    }
                    if (isCustom) {
                        IconButton(
                            onClick = onDeleteCustom,
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Delete,
                                contentDescription = "حذف القيد المخصص",
                                tint = AlertRose,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
