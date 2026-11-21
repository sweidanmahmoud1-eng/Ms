package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class UserRole(val titleAr: String, val subtitleAr: String) {
    ADMIN("لوحة الإدارة", "تحكم كامل بالصلاحيات، الطلبات، السائقين، المستودع والمالية"),
    MERCHANT("التاجر", "إدخال الطلبات، استيراد شيت إكسل، QR والمتابعة المالية"),
    WAREHOUSE("المستودع والفرز", "استلام الطرود، مسح QR، الفرز والتوزيع حسب محافظات الأردن"),
    DRIVER("السائق", "المرحلة 1: استلام للمستودع • المرحلة 2: توصيل للعميل"),
    ACCOUNTANT("المحاسب", "النظام المالي حسب إدخالك، العمولات والتسويات");

    companion object {
        fun fromRaw(raw: String): UserRole =
            entries.firstOrNull { it.name == raw } ?: MERCHANT
    }
}

enum class AppPermission(val titleAr: String) {
    VIEW_DASHBOARD("عرض الداشبوورد"),
    CREATE_ORDERS("إدخال طلبات"),
    IMPORT_EXCEL("استيراد شيت إكسل"),
    SCAN_QR("مسح QR للطرود"),
    MANAGE_WAREHOUSE("إدارة المستودع والفرز"),
    DELIVER_ORDERS("تنفيذ مهام السائق"),
    MANAGE_FINANCE("النظام المالي والمحاسبة"),
    VIEW_LIVE_MAP("عرض الخريطة الحية"),
    EDIT_PRICING("تعديل العمولات والأسعار"),
    MANAGE_PERMISSIONS("إدارة صلاحيات المستخدمين");

    companion object {
        fun allNames(): List<String> = entries.map { it.name }

        fun defaultsForRole(role: UserRole): List<String> = when (role) {
            UserRole.ADMIN -> allNames()
            UserRole.MERCHANT -> listOf(
                CREATE_ORDERS.name,
                IMPORT_EXCEL.name,
                SCAN_QR.name,
                VIEW_LIVE_MAP.name
            )
            UserRole.WAREHOUSE -> listOf(
                MANAGE_WAREHOUSE.name,
                SCAN_QR.name,
                VIEW_LIVE_MAP.name
            )
            UserRole.DRIVER -> listOf(
                DELIVER_ORDERS.name,
                SCAN_QR.name,
                VIEW_LIVE_MAP.name
            )
            UserRole.ACCOUNTANT -> listOf(
                VIEW_DASHBOARD.name,
                MANAGE_FINANCE.name,
                EDIT_PRICING.name
            )
        }
    }
}

enum class CommissionMode(val titleAr: String) {
    FIXED("قيمة ثابتة (د.أ)"),
    PERCENTAGE("نسبة مئوية (%)");

    companion object {
        fun fromRaw(raw: String): CommissionMode =
            entries.firstOrNull { it.name == raw } ?: FIXED
    }
}

enum class ImportSource(val titleAr: String) {
    MANUAL("إدخال يدوي"),
    EXCEL_SHEET("شيت إكسل / CSV");

    companion object {
        fun fromRaw(raw: String): ImportSource =
            entries.firstOrNull { it.name == raw } ?: MANUAL
    }
}

enum class OrderStatus(val titleAr: String, val stepIndex: Int) {
    CREATED("تم إدخال الطلب من التاجر", 0),
    PICKUP_ASSIGNED("مُعيّن لسائق الاستلام (م1)", 1),
    PICKED_UP_FROM_MERCHANT("تم الاستلام من التاجر نحو المستودع", 2),
    AT_WAREHOUSE("وصل المستودع للفرز", 3),
    SORTED_BY_ZONE("تم الفرز حسب المحافظة والمنطقة", 4),
    DELIVERY_ASSIGNED("مُوزّع على سائق المنطقة (م2)", 5),
    OUT_FOR_DELIVERY("في الطريق لتسليم العميل", 6),
    DELIVERED("تم التسليم للعميل", 7),
    RETURNED("مرتجع", 7),
    CANCELLED("ملغي", 7);

    companion object {
        fun fromRaw(raw: String): OrderStatus =
            entries.firstOrNull { it.name == raw } ?: CREATED
    }
}

enum class DriverRoleType(val titleAr: String) {
    PICKUP("سائق استلام من التجار (م1)"),
    DELIVERY("سائق توصيل للعملاء (م2)"),
    BOTH("استلام وتوصيل (المرحلتان)");

    companion object {
        fun fromRaw(raw: String): DriverRoleType =
            entries.firstOrNull { it.name == raw } ?: BOTH
    }
}

enum class VehicleType(val titleAr: String) {
    VAN("فان توصيل"),
    MOTORCYCLE("دراجة نارية"),
    CAR("سيارة سريعة"),
    TRUCK("شاحنة نقل");

    companion object {
        fun fromRaw(raw: String): VehicleType =
            entries.firstOrNull { it.name == raw } ?: VAN
    }
}

enum class DriverStatus(val titleAr: String) {
    AVAILABLE("متاح للعمل"),
    ON_ROUTE("في مهمة حالياً"),
    OFF_DUTY("خارج الدوام");

    companion object {
        fun fromRaw(raw: String): DriverStatus =
            entries.firstOrNull { it.name == raw } ?: AVAILABLE
    }
}

enum class TransactionType(val titleAr: String) {
    COD_COLLECTION("تحصيل الدفع عند الاستلام (COD)"),
    DELIVERY_REVENUE("إيراد رسوم التوصيل"),
    MERCHANT_PAYOUT("تسوية مستحقات التاجر"),
    DRIVER_PAYOUT("عمولة / مستحقات سائق"),
    OPERATING_EXPENSE("مصروف تشغيلي"),
    CUSTOM_ENTRY("قيد مالي مخصص");

    companion object {
        fun fromRaw(raw: String): TransactionType =
            entries.firstOrNull { it.name == raw } ?: CUSTOM_ENTRY
    }
}

enum class TransactionDirection(val titleAr: String) {
    INFLOW("وارد"),
    OUTFLOW("صادر");

    companion object {
        fun fromRaw(raw: String): TransactionDirection =
            entries.firstOrNull { it.name == raw } ?: INFLOW
    }
}

enum class TransactionStatus(val titleAr: String) {
    PENDING("معلق"),
    SETTLED("مسوّى");

    companion object {
        fun fromRaw(raw: String): TransactionStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val activeWorkspaceId: String = DEFAULT_WORKSPACE_ID,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    companion object {
        const val DEFAULT_WORKSPACE_ID = "ms_delivery_hq"
        const val ADMIN_EMAIL = "sweidanmahmoud1@gmail.com"
    }
}

@Keep
@IgnoreExtraProperties
data class Workspace(
    @DocumentId val id: String = "",
    val workspaceId: String = UserProfile.DEFAULT_WORKSPACE_ID,
    val companyName: String = "MS Delivery",
    val ownerUid: String = "",
    val ownerEmail: String = "",
    val authorizedEmails: List<String> = emptyList(),
    val commissionMode: String = CommissionMode.FIXED.name,
    val defaultDeliveryFee: Double = 3.5,
    val defaultPickupCommission: Double = 1.0,
    val defaultDriverCommission: Double = 2.0,
    val pickupRatePercent: Double = 25.0,
    val deliveryRatePercent: Double = 45.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun commissionModeEnum(): CommissionMode = CommissionMode.fromRaw(commissionMode)

    fun resolvePickupCommission(deliveryFee: Double): Double =
        when (commissionModeEnum()) {
            CommissionMode.FIXED -> defaultPickupCommission.coerceAtLeast(0.0)
            CommissionMode.PERCENTAGE -> ((deliveryFee * pickupRatePercent) / 100.0).coerceAtLeast(0.0)
        }

    fun resolveDriverCommission(deliveryFee: Double): Double =
        when (commissionModeEnum()) {
            CommissionMode.FIXED -> defaultDriverCommission.coerceAtLeast(0.0)
            CommissionMode.PERCENTAGE -> ((deliveryFee * deliveryRatePercent) / 100.0).coerceAtLeast(0.0)
        }
}

@Keep
@IgnoreExtraProperties
data class WorkspaceMember(
    @DocumentId val id: String = "",
    val workspaceId: String = "",
    val ownerUid: String = "",
    val authorizedEmails: List<String> = emptyList(),
    val memberEmail: String = "",
    val memberUid: String? = null,
    val displayName: String = "",
    val phone: String = "",
    val role: String = UserRole.MERCHANT.name,
    val permissions: List<String> = emptyList(),
    val assignedGovernorate: String? = null,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun roleEnum(): UserRole = UserRole.fromRaw(role)

    fun hasPermission(perm: AppPermission): Boolean =
        active && (roleEnum() == UserRole.ADMIN || permissions.contains(perm.name))
}

@Keep
@IgnoreExtraProperties
data class JoinRequest(
    @DocumentId val id: String = "",
    val workspaceId: String = "",
    val requesterUid: String = "",
    val requesterEmail: String = "",
    val displayName: String = "",
    val requestedRole: String = UserRole.MERCHANT.name,
    val note: String = "",
    val status: String = "PENDING",
    val authorizedEmails: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun requestedRoleEnum(): UserRole = UserRole.fromRaw(requestedRole)
}

@Keep
@IgnoreExtraProperties
data class DeliveryOrder(
    @DocumentId val id: String = "",
    val workspaceId: String = UserProfile.DEFAULT_WORKSPACE_ID,
    val ownerUid: String = "",
    val authorizedEmails: List<String> = emptyList(),
    val createdByUid: String = "",
    val trackingCode: String = "",
    val qrCode: String = "",
    val qrVerified: Boolean = false,
    val importSource: String = ImportSource.MANUAL.name,
    val importBatchId: String? = null,
    val merchantName: String = "",
    val merchantPhone: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val governorate: String = "",
    val region: String = "",
    val address: String = "",
    val parcelDetails: String = "",
    val weightKg: Double = 1.0,
    val codAmount: Double = 0.0,
    val deliveryFee: Double = 3.5,
    val pickupCommission: Double = 1.0,
    val driverCommission: Double = 2.0,
    val status: String = OrderStatus.CREATED.name,
    val pickupDriverId: String? = null,
    val pickupDriverName: String? = null,
    val driverId: String? = null,
    val driverName: String? = null,
    val warehouseId: String? = null,
    val warehouseName: String? = null,
    val pickupLat: Double = 31.9539,
    val pickupLng: Double = 35.9106,
    val dropoffLat: Double = 31.9850,
    val dropoffLng: Double = 35.8600,
    val currentLat: Double = 31.9539,
    val currentLng: Double = 35.9106,
    val codCollected: Boolean = false,
    val merchantSettled: Boolean = false,
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun statusEnum(): OrderStatus = OrderStatus.fromRaw(status)
    fun importSourceEnum(): ImportSource = ImportSource.fromRaw(importSource)
    fun effectiveQrCode(): String = qrCode.ifBlank { trackingCode }
    fun netMerchantPayout(): Double = (codAmount - deliveryFee).coerceAtLeast(0.0)
}

@Keep
@IgnoreExtraProperties
data class TrackingEvent(
    @DocumentId val id: String = "",
    val workspaceId: String = UserProfile.DEFAULT_WORKSPACE_ID,
    val ownerUid: String = "",
    val authorizedEmails: List<String> = emptyList(),
    val orderId: String = "",
    val status: String = OrderStatus.CREATED.name,
    val title: String = "",
    val description: String = "",
    val actorRole: String = "MERCHANT",
    val locationLabel: String = "",
    val lat: Double = 31.9539,
    val lng: Double = 35.9106,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun statusEnum(): OrderStatus = OrderStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class Driver(
    @DocumentId val id: String = "",
    val workspaceId: String = UserProfile.DEFAULT_WORKSPACE_ID,
    val ownerUid: String = "",
    val authorizedEmails: List<String> = emptyList(),
    val name: String = "",
    val phone: String = "",
    val driverType: String = DriverRoleType.BOTH.name,
    val governorate: String = "",
    val assignedZone: String = "",
    val vehicleType: String = VehicleType.VAN.name,
    val vehiclePlate: String = "",
    val status: String = DriverStatus.AVAILABLE.name,
    val currentLat: Double = 31.9539,
    val currentLng: Double = 35.9106,
    val activeOrdersCount: Long = 0L,
    val completedOrdersCount: Long = 0L,
    val walletBalance: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun roleTypeEnum(): DriverRoleType = DriverRoleType.fromRaw(driverType)
    fun vehicleEnum(): VehicleType = VehicleType.fromRaw(vehicleType)
    fun statusEnum(): DriverStatus = DriverStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class WarehouseHub(
    @DocumentId val id: String = "",
    val workspaceId: String = UserProfile.DEFAULT_WORKSPACE_ID,
    val ownerUid: String = "",
    val authorizedEmails: List<String> = emptyList(),
    val name: String = "",
    val governorate: String = "",
    val address: String = "",
    val lat: Double = 31.9200,
    val lng: Double = 35.9400,
    val capacity: Long = 1000L,
    val currentParcels: Long = 0L,
    val supervisorName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FinancialTransaction(
    @DocumentId val id: String = "",
    val workspaceId: String = UserProfile.DEFAULT_WORKSPACE_ID,
    val ownerUid: String = "",
    val authorizedEmails: List<String> = emptyList(),
    val orderId: String? = null,
    val trackingCode: String? = null,
    val type: String = TransactionType.DELIVERY_REVENUE.name,
    val customCategory: String? = null,
    val amount: Double = 0.0,
    val direction: String = TransactionDirection.INFLOW.name,
    val partyName: String = "",
    val description: String = "",
    val status: String = TransactionStatus.PENDING.name,
    val createdByEmail: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun typeEnum(): TransactionType = TransactionType.fromRaw(type)
    fun directionEnum(): TransactionDirection = TransactionDirection.fromRaw(direction)
    fun statusEnum(): TransactionStatus = TransactionStatus.fromRaw(status)
    fun displayTitle(): String = customCategory?.takeIf { it.isNotBlank() } ?: typeEnum().titleAr
}

data class GovernorateZonePreset(
    val governorate: String,
    val region: String,
    val lat: Double,
    val lng: Double,
    val defaultDeliveryFee: Double
)

object LogisticsGeoPresets {
    // Bounding box covering all 12 Jordan governorates
    const val MIN_LAT = 29.30
    const val MAX_LAT = 32.80
    const val MIN_LNG = 34.88
    const val MAX_LNG = 36.55

    val governorates: Map<String, List<GovernorateZonePreset>> = linkedMapOf(
        "العاصمة عمّان" to listOf(
            GovernorateZonePreset("العاصمة عمّان", "العبدلي / وسط البلد", 31.9634, 35.9080, 2.5),
            GovernorateZonePreset("العاصمة عمّان", "خلدا / دابوق", 31.9950, 35.8380, 3.0),
            GovernorateZonePreset("العاصمة عمّان", "تلاع العلي / الجبيهة", 32.0180, 35.8720, 3.0),
            GovernorateZonePreset("العاصمة عمّان", "مرج الحمام / ناعور", 31.8940, 35.8450, 3.5),
            GovernorateZonePreset("العاصمة عمّان", "المقابلين / القويسمة (مستودعات)", 31.9080, 35.9480, 2.5),
            GovernorateZonePreset("العاصمة عمّان", "ماركا / طارق", 31.9860, 35.9820, 3.0)
        ),
        "الزرقاء" to listOf(
            GovernorateZonePreset("الزرقاء", "الزرقاء الجديدة", 32.0830, 36.0940, 3.5),
            GovernorateZonePreset("الزرقاء", "الرصيفة", 32.0180, 36.0460, 3.5),
            GovernorateZonePreset("الزرقاء", "الهاشمية / الضليل", 32.1320, 36.1150, 4.0)
        ),
        "إربد" to listOf(
            GovernorateZonePreset("إربد", "وسط إربد / الحي الشرقي", 32.5568, 35.8469, 4.5),
            GovernorateZonePreset("إربد", "الرمثا", 32.5590, 36.0080, 5.0),
            GovernorateZonePreset("إربد", "الحصن / بني عبيد", 32.4820, 35.8820, 4.5),
            GovernorateZonePreset("إربد", "كفرسوم / لواء بني كنانة", 32.6810, 35.8050, 5.0)
        ),
        "البلقاء" to listOf(
            GovernorateZonePreset("البلقاء", "السلط", 32.0392, 35.7272, 3.5),
            GovernorateZonePreset("البلقاء", "الفحيص / ماحص", 32.0080, 35.7780, 3.5),
            GovernorateZonePreset("البلقاء", "عين الباشا / البقعة", 32.0810, 35.8410, 3.5)
        ),
        "مادبا" to listOf(
            GovernorateZonePreset("مادبا", "وسط مادبا", 31.7195, 35.7939, 4.0),
            GovernorateZonePreset("مادبا", "ذيبان / لب", 31.4980, 35.7820, 4.5)
        ),
        "جرش" to listOf(
            GovernorateZonePreset("جرش", "وسط جرش", 32.2769, 35.8914, 4.5),
            GovernorateZonePreset("جرش", "ساكب / سوف", 32.2880, 35.8220, 4.5)
        ),
        "عجلون" to listOf(
            GovernorateZonePreset("عجلون", "عجلون / عنجرة", 32.3326, 35.7518, 4.5),
            GovernorateZonePreset("عجلون", "كفرنجة", 32.2970, 35.7020, 5.0)
        ),
        "المفرق" to listOf(
            GovernorateZonePreset("المفرق", "وسط المفرق", 32.3429, 36.2080, 4.5),
            GovernorateZonePreset("المفرق", "البادية الشمالية", 32.3150, 36.3850, 5.5)
        ),
        "الكرك" to listOf(
            GovernorateZonePreset("الكرك", "وسط الكرك / المرج", 31.1853, 35.7048, 5.5),
            GovernorateZonePreset("الكرك", "مؤتة / المزار الجنوبي", 31.0950, 35.6980, 5.5),
            GovernorateZonePreset("الكرك", "غور الصافي", 31.0360, 35.4750, 6.0)
        ),
        "الطفيلة" to listOf(
            GovernorateZonePreset("الطفيلة", "وسط الطفيلة", 30.8337, 35.6044, 6.0),
            GovernorateZonePreset("الطفيلة", "بصيرا / القادسية", 30.7350, 35.6090, 6.5)
        ),
        "معان" to listOf(
            GovernorateZonePreset("معان", "وسط معان", 30.1927, 35.7342, 6.5),
            GovernorateZonePreset("معان", "وادي موسى / البتراء", 30.3210, 35.4800, 7.0)
        ),
        "العقبة" to listOf(
            GovernorateZonePreset("العقبة", "وسط العقبة / الشاطئ", 29.5321, 35.0063, 7.0),
            GovernorateZonePreset("العقبة", "المنطقة الاقتصادية / القويرة", 29.5950, 35.0450, 7.0)
        )
    )

    val allZones: List<GovernorateZonePreset> = governorates.values.flatten()

    fun findZone(governorateQuery: String?, regionQuery: String?): GovernorateZonePreset {
        val govClean = governorateQuery?.trim().orEmpty()
        val regClean = regionQuery?.trim().orEmpty()
        val matchedGovKey = governorates.keys.firstOrNull {
            it == govClean || it.contains(govClean) || govClean.contains(it.removePrefix("العاصمة "))
        }
        val zones = matchedGovKey?.let { governorates[it] }.orEmpty()
        if (zones.isNotEmpty()) {
            return zones.firstOrNull {
                regClean.isNotBlank() && (it.region.contains(regClean) || regClean.contains(it.region))
            } ?: zones.first()
        }
        return allZones.first()
    }
}
