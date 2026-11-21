package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.DeliveryOrder
import com.example.data.model.OrderStatus
import com.example.ui.theme.AlertRose
import com.example.ui.theme.DeliveredEmerald
import com.example.ui.theme.DispatchIndigo
import com.example.ui.theme.ExpressAmber
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.TelemetryCyan
import com.example.ui.theme.WarehouseViolet
import java.util.Locale

fun formatCurrency(amount: Double): String =
    String.format(Locale.US, "%.2f د.أ", amount)

fun statusColor(status: OrderStatus): Color = when (status) {
    OrderStatus.CREATED -> ExpressAmber
    OrderStatus.PICKUP_ASSIGNED -> DispatchIndigo
    OrderStatus.PICKED_UP_FROM_MERCHANT -> TelemetryCyan
    OrderStatus.AT_WAREHOUSE -> WarehouseViolet
    OrderStatus.SORTED_BY_ZONE -> Color(0xFF7C3AED)
    OrderStatus.DELIVERY_ASSIGNED -> DispatchIndigo
    OrderStatus.OUT_FOR_DELIVERY -> TelemetryCyan
    OrderStatus.DELIVERED -> DeliveredEmerald
    OrderStatus.RETURNED -> AlertRose
    OrderStatus.CANCELLED -> Color(0xFF64748B)
}

@Composable
fun StatusPill(status: OrderStatus, modifier: Modifier = Modifier) {
    val color = statusColor(status)
    Surface(
        color = color.copy(alpha = 0.14f),
        shape = RoundedCornerShape(50),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(color)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = status.titleAr,
                style = MaterialTheme.typography.labelSmall,
                color = color,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun KpiMetricCard(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    color = accent.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = title,
                            tint = accent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun OrderSummaryCard(
    order: DeliveryOrder,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    actionContent: @Composable (() -> Unit)? = null
) {
    val status = order.statusEnum()
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("order_card_${order.trackingCode}")
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.QrCode2,
                        contentDescription = null,
                        tint = if (order.qrVerified) DeliveredEmerald else ExpressAmber,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = order.trackingCode,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.width(6.dp))
                    Surface(
                        color = if (order.qrVerified) DeliveredEmerald.copy(alpha = 0.14f) else ExpressAmber.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = if (order.qrVerified) "QR موثّق" else "بانتظار QR",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (order.qrVerified) DeliveredEmerald else ExpressAmber,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                StatusPill(status = status)
            }

            Spacer(Modifier.height(10.dp))

            // Journey stepper bar (8 steps: 0..7)
            OrderMiniProgressBar(status = status)

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    InfoIconRow(
                        icon = Icons.Rounded.Storefront,
                        text = "التاجر: ${order.merchantName}"
                    )
                    Spacer(Modifier.height(4.dp))
                    InfoIconRow(
                        icon = Icons.Rounded.Person,
                        text = "العميل المستلم: ${order.customerName}"
                    )
                    Spacer(Modifier.height(4.dp))
                    InfoIconRow(
                        icon = Icons.Rounded.Phone,
                        text = order.customerPhone
                    )
                    Spacer(Modifier.height(4.dp))
                    InfoIconRow(
                        icon = Icons.Rounded.LocationOn,
                        text = "${order.governorate} • ${order.region}"
                    )
                }

                Spacer(Modifier.width(10.dp))

                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.End
                    ) {
                        Text(
                            text = "التحصيل (COD)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = formatCurrency(order.codAmount),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (order.codCollected) DeliveredEmerald else MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "توصيل: ${formatCurrency(order.deliveryFee)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (!order.pickupDriverName.isNullOrBlank() || !order.driverName.isNullOrBlank() || !order.warehouseName.isNullOrBlank()) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!order.pickupDriverName.isNullOrBlank()) {
                        AssignmentTag("م1 استلام: ${order.pickupDriverName}", TelemetryCyan)
                    }
                    if (!order.warehouseName.isNullOrBlank()) {
                        AssignmentTag(order.warehouseName, WarehouseViolet)
                    }
                    if (!order.driverName.isNullOrBlank()) {
                        AssignmentTag("م2 توصيل: ${order.driverName}", DeliveredEmerald)
                    }
                }
            }

            if (actionContent != null) {
                Spacer(Modifier.height(10.dp))
                actionContent()
            }
        }
    }
}

@Composable
private fun AssignmentTag(label: String, color: Color) {
    Surface(
        color = color.copy(alpha = 0.12f),
        shape = RoundedCornerShape(8.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun InfoIconRow(icon: ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(15.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun OrderMiniProgressBar(status: OrderStatus) {
    val activeStep = status.stepIndex
    val color = statusColor(status)
    val totalSteps = 7
    val trackBg = MaterialTheme.colorScheme.surfaceVariant
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(10.dp)
    ) {
        val y = size.height / 2f
        val stepWidth = size.width / totalSteps
        // Draw background line
        drawLine(
            color = trackBg,
            start = Offset(0f, y),
            end = Offset(size.width, y),
            strokeWidth = 5f
        )
        val progressEnd = (activeStep.toFloat() / totalSteps) * size.width
        drawLine(
            color = color,
            start = Offset(0f, y),
            end = Offset(progressEnd, y),
            strokeWidth = 5f
        )
        for (i in 0..totalSteps) {
            val x = i * stepWidth
            val filled = i <= activeStep
            drawCircle(
                color = if (filled) color else trackBg,
                radius = if (i == activeStep) 7f else 4.5f,
                center = Offset(x.coerceIn(6f, size.width - 6f), y)
            )
        }
    }
}

@Composable
fun EmptyStateBanner(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    actionButton: (@Composable () -> Unit)? = null
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                color = ExpressAmber.copy(alpha = 0.14f),
                shape = CircleShape,
                modifier = Modifier.size(56.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = ExpressAmber,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (actionButton != null) {
                Spacer(Modifier.height(14.dp))
                actionButton()
            }
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (trailing != null) trailing()
    }
}

@Composable
fun VerifiedCheckBadge(text: String) {
    Surface(
        color = DeliveredEmerald.copy(alpha = 0.14f),
        shape = RoundedCornerShape(8.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = DeliveredEmerald,
                modifier = Modifier.size(14.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = DeliveredEmerald,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
