package com.example.ui.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.DeliveryOrder
import com.example.data.model.Driver
import com.example.data.model.DriverStatus
import com.example.data.model.LogisticsGeoPresets
import com.example.data.model.OrderStatus
import com.example.data.model.WarehouseHub
import com.example.ui.theme.DeliveredEmerald
import com.example.ui.theme.ExpressAmber
import com.example.ui.theme.SlateMidnight
import com.example.ui.theme.TelemetryCyan
import com.example.ui.theme.WarehouseViolet
import kotlin.math.hypot

@Composable
fun InteractiveLogisticsMap(
    orders: List<DeliveryOrder>,
    drivers: List<Driver>,
    warehouses: List<WarehouseHub>,
    selectedOrderId: String?,
    selectedDriverId: String?,
    pinnedDropoffLatLng: Pair<Double, Double>? = null,
    isTapMoveMode: Boolean = false,
    showControls: Boolean = true,
    onSelectOrder: (DeliveryOrder) -> Unit = {},
    onSelectDriver: (Driver) -> Unit = {},
    onSelectWarehouse: (WarehouseHub) -> Unit = {},
    onMapTapCoordinates: (Double, Double) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }
    var canvasSize by remember { mutableStateOf(IntSize(1, 1)) }
    val textMeasurer: TextMeasurer = rememberTextMeasurer()

    val pulseTransition = rememberInfiniteTransition(label = "map_pulse")
    val pulseRadius by pulseTransition.animateFloat(
        initialValue = 12f,
        targetValue = 30f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_radius"
    )
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.65f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_alpha"
    )

    fun geoToScreen(lat: Double, lng: Double, size: IntSize): Offset {
        val pad = 42f
        val w = (size.width - pad * 2f).coerceAtLeast(1f)
        val h = (size.height - pad * 2f).coerceAtLeast(1f)
        val normX = ((lng - LogisticsGeoPresets.MIN_LNG) / (LogisticsGeoPresets.MAX_LNG - LogisticsGeoPresets.MIN_LNG))
            .toFloat().coerceIn(-0.2f, 1.2f)
        val normY = (1.0 - (lat - LogisticsGeoPresets.MIN_LAT) / (LogisticsGeoPresets.MAX_LAT - LogisticsGeoPresets.MIN_LAT))
            .toFloat().coerceIn(-0.2f, 1.2f)
        val baseX = pad + normX * w
        val baseY = pad + normY * h
        val center = Offset(size.width / 2f, size.height / 2f)
        return Offset(
            x = center.x + (baseX - center.x) * scale + panOffset.x,
            y = center.y + (baseY - center.y) * scale + panOffset.y
        )
    }

    fun screenToGeo(point: Offset, size: IntSize): Pair<Double, Double> {
        val pad = 42f
        val w = (size.width - pad * 2f).coerceAtLeast(1f)
        val h = (size.height - pad * 2f).coerceAtLeast(1f)
        val center = Offset(size.width / 2f, size.height / 2f)
        val baseX = (point.x - panOffset.x - center.x) / scale + center.x
        val baseY = (point.y - panOffset.y - center.y) / scale + center.y
        val normX = ((baseX - pad) / w).coerceIn(0.0f, 1.0f)
        val normY = ((baseY - pad) / h).coerceIn(0.0f, 1.0f)
        val lng = LogisticsGeoPresets.MIN_LNG + normX * (LogisticsGeoPresets.MAX_LNG - LogisticsGeoPresets.MIN_LNG)
        val lat = LogisticsGeoPresets.MIN_LAT + (1.0 - normY) * (LogisticsGeoPresets.MAX_LAT - LogisticsGeoPresets.MIN_LAT)
        return lat to lng
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF0B1324), SlateMidnight, Color(0xFF102038))
                )
            )
            .onSizeChanged { canvasSize = it }
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .testTag("interactive_live_map_canvas")
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        scale = (scale * zoom).coerceIn(0.8f, 3.6f)
                        panOffset = Offset(
                            x = (panOffset.x + pan.x).coerceIn(-600f, 600f),
                            y = (panOffset.y + pan.y).coerceIn(-600f, 600f)
                        )
                    }
                }
                .pointerInput(orders, drivers, warehouses, isTapMoveMode, scale, panOffset) {
                    detectTapGestures { tapOffset ->
                        if (isTapMoveMode) {
                            val (lat, lng) = screenToGeo(tapOffset, canvasSize)
                            onMapTapCoordinates(lat, lng)
                            return@detectTapGestures
                        }
                        // Hit-test drivers first, then warehouses, then active orders
                        val hitThreshold = 40f
                        val hitDriver = drivers.minByOrNull { drv ->
                            val pos = geoToScreen(drv.currentLat, drv.currentLng, canvasSize)
                            hypot(pos.x - tapOffset.x, pos.y - tapOffset.y)
                        }?.takeIf { drv ->
                            val pos = geoToScreen(drv.currentLat, drv.currentLng, canvasSize)
                            hypot(pos.x - tapOffset.x, pos.y - tapOffset.y) <= hitThreshold
                        }
                        if (hitDriver != null) {
                            onSelectDriver(hitDriver)
                            return@detectTapGestures
                        }
                        val hitWh = warehouses.minByOrNull { wh ->
                            val pos = geoToScreen(wh.lat, wh.lng, canvasSize)
                            hypot(pos.x - tapOffset.x, pos.y - tapOffset.y)
                        }?.takeIf { wh ->
                            val pos = geoToScreen(wh.lat, wh.lng, canvasSize)
                            hypot(pos.x - tapOffset.x, pos.y - tapOffset.y) <= hitThreshold
                        }
                        if (hitWh != null) {
                            onSelectWarehouse(hitWh)
                            return@detectTapGestures
                        }
                        val hitOrder = orders.minByOrNull { ord ->
                            val pos = geoToScreen(ord.currentLat, ord.currentLng, canvasSize)
                            hypot(pos.x - tapOffset.x, pos.y - tapOffset.y)
                        }?.takeIf { ord ->
                            val pos = geoToScreen(ord.currentLat, ord.currentLng, canvasSize)
                            hypot(pos.x - tapOffset.x, pos.y - tapOffset.y) <= hitThreshold
                        }
                        if (hitOrder != null) {
                            onSelectOrder(hitOrder)
                            return@detectTapGestures
                        }
                        val (lat, lng) = screenToGeo(tapOffset, canvasSize)
                        onMapTapCoordinates(lat, lng)
                    }
                }
        ) {
            val sizeInt = IntSize(size.width.toInt(), size.height.toInt())

            // Coordinate grid lines
            val gridStep = 70f * scale.coerceAtMost(1.8f)
            var gx = (panOffset.x % gridStep)
            while (gx < size.width) {
                drawLine(
                    color = Color(0xFF1E293B),
                    start = Offset(gx, 0f),
                    end = Offset(gx, size.height),
                    strokeWidth = 1f
                )
                gx += gridStep
            }
            var gy = (panOffset.y % gridStep)
            while (gy < size.height) {
                drawLine(
                    color = Color(0xFF1E293B),
                    start = Offset(0f, gy),
                    end = Offset(size.width, gy),
                    strokeWidth = 1f
                )
                gy += gridStep
            }

            // Regional arterial corridor connecting all 12 Jordan governorate anchors to Amman hub
            val ammanCenter = geoToScreen(31.9539, 35.9106, sizeInt)
            val govLabels = listOf(
                "عمّان" to (31.9539 to 35.9106),
                "الزرقاء" to (32.0830 to 36.0940),
                "إربد" to (32.5568 to 35.8469),
                "البلقاء" to (32.0392 to 35.7272),
                "مادبا" to (31.7195 to 35.7939),
                "جرش" to (32.2769 to 35.8914),
                "عجلون" to (32.3326 to 35.7518),
                "المفرق" to (32.3429 to 36.2080),
                "الكرك" to (31.1853 to 35.7048),
                "الطفيلة" to (30.8337 to 35.6044),
                "معان" to (30.1927 to 35.7342),
                "العقبة" to (29.5321 to 35.0063)
            )
            govLabels.drop(1).forEach { (_, coords) ->
                val pt = geoToScreen(coords.first, coords.second, sizeInt)
                drawLine(
                    color = Color(0xFF334155),
                    start = ammanCenter,
                    end = pt,
                    strokeWidth = 3f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                )
            }

            govLabels.forEach { (label, coords) ->
                val pt = geoToScreen(coords.first, coords.second, sizeInt)
                drawCircle(
                    color = Color(0xFF475569),
                    radius = 5f,
                    center = pt
                )
                drawText(
                    textMeasurer = textMeasurer,
                    text = label,
                    topLeft = Offset(pt.x + 8f, pt.y - 14f),
                    style = TextStyle(
                        color = Color(0xFF94A3B8),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium
                    )
                )
            }

            // Draw active order routes (Merchant Pickup -> Warehouse / Current -> Customer Dropoff)
            orders.filter { it.statusEnum() != OrderStatus.CANCELLED }.forEach { order ->
                val isSelected = order.id == selectedOrderId
                val pickupPt = geoToScreen(order.pickupLat, order.pickupLng, sizeInt)
                val currentPt = geoToScreen(order.currentLat, order.currentLng, sizeInt)
                val dropoffPt = geoToScreen(order.dropoffLat, order.dropoffLng, sizeInt)

                val routeColor = when {
                    isSelected -> ExpressAmber
                    order.statusEnum() == OrderStatus.DELIVERED -> DeliveredEmerald.copy(alpha = 0.45f)
                    else -> TelemetryCyan.copy(alpha = 0.65f)
                }

                // Pickup to current
                drawLine(
                    color = routeColor,
                    start = pickupPt,
                    end = currentPt,
                    strokeWidth = if (isSelected) 4.5f else 2.2f
                )
                // Current to dropoff (dashed pending leg)
                if (order.statusEnum() != OrderStatus.DELIVERED) {
                    drawLine(
                        color = routeColor.copy(alpha = 0.7f),
                        start = currentPt,
                        end = dropoffPt,
                        strokeWidth = if (isSelected) 3.5f else 1.8f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                    )
                }

                // Pickup & Dropoff markers
                drawCircle(color = ExpressAmber, radius = if (isSelected) 8f else 5f, center = pickupPt)
                drawCircle(color = DeliveredEmerald, radius = if (isSelected) 9f else 5.5f, center = dropoffPt)

                // Active parcel pulsing beacon
                if (order.statusEnum() !in listOf(OrderStatus.DELIVERED, OrderStatus.RETURNED)) {
                    drawCircle(
                        color = TelemetryCyan.copy(alpha = pulseAlpha),
                        radius = pulseRadius,
                        center = currentPt
                    )
                }
                drawCircle(
                    color = Color.White,
                    radius = if (isSelected) 11f else 7.5f,
                    center = currentPt
                )
                drawCircle(
                    color = if (order.statusEnum() == OrderStatus.DELIVERED) DeliveredEmerald else ExpressAmber,
                    radius = if (isSelected) 7.5f else 5f,
                    center = currentPt
                )
                if (isSelected) {
                    drawText(
                        textMeasurer = textMeasurer,
                        text = order.trackingCode,
                        topLeft = Offset(currentPt.x + 12f, currentPt.y - 16f),
                        style = TextStyle(
                            color = ExpressAmber,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }

            // Draw Warehouse Hubs (violet diamonds/squares)
            warehouses.forEach { wh ->
                val pt = geoToScreen(wh.lat, wh.lng, sizeInt)
                drawCircle(
                    color = WarehouseViolet.copy(alpha = 0.25f),
                    radius = 20f,
                    center = pt
                )
                drawCircle(
                    color = WarehouseViolet,
                    radius = 10f,
                    center = pt
                )
                drawCircle(
                    color = Color.White,
                    radius = 10f,
                    center = pt,
                    style = Stroke(width = 2.5f)
                )
                drawText(
                    textMeasurer = textMeasurer,
                    text = wh.name,
                    topLeft = Offset(pt.x + 12f, pt.y - 8f),
                    style = TextStyle(
                        color = Color(0xFFDDD6FE),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
            }

            // Draw Fleet Drivers
            drivers.forEach { drv ->
                val pt = geoToScreen(drv.currentLat, drv.currentLng, sizeInt)
                val isSelected = drv.id == selectedDriverId
                val drvColor = when (drv.statusEnum()) {
                    DriverStatus.AVAILABLE -> DeliveredEmerald
                    DriverStatus.ON_ROUTE -> TelemetryCyan
                    DriverStatus.OFF_DUTY -> Color(0xFF64748B)
                }
                if (drv.statusEnum() == DriverStatus.ON_ROUTE) {
                    drawCircle(
                        color = drvColor.copy(alpha = pulseAlpha),
                        radius = pulseRadius * 1.15f,
                        center = pt
                    )
                }
                drawCircle(
                    color = Color.White,
                    radius = if (isSelected) 13f else 10f,
                    center = pt
                )
                drawCircle(
                    color = drvColor,
                    radius = if (isSelected) 9.5f else 7f,
                    center = pt
                )
                drawText(
                    textMeasurer = textMeasurer,
                    text = drv.name.substringBefore(" "),
                    topLeft = Offset(pt.x + 12f, pt.y + 4f),
                    style = TextStyle(
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                )
            }

            // Optional pinned dropoff coordinate in Picker mode
            if (pinnedDropoffLatLng != null) {
                val pinPt = geoToScreen(pinnedDropoffLatLng.first, pinnedDropoffLatLng.second, sizeInt)
                drawCircle(
                    color = ExpressAmber.copy(alpha = pulseAlpha),
                    radius = pulseRadius,
                    center = pinPt
                )
                drawCircle(color = ExpressAmber, radius = 10f, center = pinPt)
                drawCircle(color = Color.White, radius = 10f, center = pinPt, style = Stroke(width = 3f))
            }
        }

        // Map Legend overlay
        Surface(
            color = Color(0xCC0F172A),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LegendDot("طرد", ExpressAmber)
                LegendDot("مستودع", WarehouseViolet)
                LegendDot("سائق", TelemetryCyan)
                LegendDot("عميل", DeliveredEmerald)
            }
        }

        // Zoom / Reset Controls
        if (showControls) {
            Surface(
                color = Color(0xCC0F172A),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(10.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    IconButton(
                        onClick = { scale = (scale * 1.25f).coerceAtMost(3.6f) },
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "تكبير", tint = Color.White)
                    }
                    IconButton(
                        onClick = { scale = (scale / 1.25f).coerceAtLeast(0.8f) },
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(Icons.Rounded.Remove, contentDescription = "تصغير", tint = Color.White)
                    }
                    IconButton(
                        onClick = {
                            scale = 1f
                            panOffset = Offset.Zero
                        },
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(Icons.Rounded.MyLocation, contentDescription = "إعادة ضبط الخريطة", tint = ExpressAmber)
                    }
                }
            }
        }

        if (isTapMoveMode) {
            Surface(
                color = ExpressAmber,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(10.dp)
            ) {
                Text(
                    text = "اضغط على أي نقطة بالخريطة لتحديد الموقع",
                    style = MaterialTheme.typography.labelSmall,
                    color = SlateMidnight,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White
        )
    }
}
