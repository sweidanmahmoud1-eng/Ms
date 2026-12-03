package com.example.data.util

import com.example.data.model.DeliveryOrder
import com.example.data.model.OrderStatus
import java.net.URLEncoder
import java.util.Locale

/**
 * أدوات واتساب لنظام MS Delivery.
 *
 * كل ما في هذا الملف Kotlin خالص (بدون Android) حتى يمكن اختباره بسهولة.
 * فتح التطبيق نفسه يتم من خلال [com.example.ui.components.openWhatsAppChat].
 */
object WhatsAppUtils {

    /** رمز الأردن الدولي. */
    const val JORDAN_COUNTRY_CODE = "962"

    /** الطرف الذي ستُرسل له الرسالة. */
    enum class Recipient(val titleAr: String) {
        CUSTOMER("العميل"),
        MERCHANT("التاجر"),
        DRIVER("السائق")
    }

    /**
     * يحوّل رقم الهاتف إلى الصيغة الدولية بدون "+" كما يتطلبها wa.me.
     *
     * أمثلة: "0791234567" -> "962791234567"، "+962 79 123 4567" -> "962791234567"،
     * "00962791234567" -> "962791234567"، "791234567" -> "962791234567".
     *
     * يعيد null إذا لم يكن الرقم صالحاً كرقم موبايل.
     */
    fun normalizePhone(raw: String?, defaultCountryCode: String = JORDAN_COUNTRY_CODE): String? {
        if (raw.isNullOrBlank()) return null
        val westernDigits = raw.map { ch ->
            when (ch) {
                in '٠'..'٩' -> '0' + (ch - '٠')
                in '۰'..'۹' -> '0' + (ch - '۰')
                else -> ch
            }
        }.joinToString("")
        var digits = westernDigits.filter { it.isDigit() }
        if (digits.isEmpty()) return null

        digits = when {
            digits.startsWith("00") -> digits.drop(2)
            digits.startsWith(defaultCountryCode) -> digits
            digits.startsWith("0") -> defaultCountryCode + digits.drop(1)
            defaultCountryCode == JORDAN_COUNTRY_CODE && digits.length == 9 && digits.startsWith("7") ->
                defaultCountryCode + digits
            else -> digits
        }

        if (digits.startsWith(JORDAN_COUNTRY_CODE)) {
            // موبايل أردني: 962 + 7(7|8|9) + 7 أرقام
            val local = digits.removePrefix(JORDAN_COUNTRY_CODE)
            return if (local.length == 9 && local.startsWith("7") && local[1] in "789") digits else null
        }
        // أرقام دولية أخرى: E.164 بين 8 و 15 رقماً
        return if (digits.length in 8..15) digits else null
    }

    fun isValidWhatsAppNumber(raw: String?): Boolean = normalizePhone(raw) != null

    /** رابط wa.me مع نص الرسالة مُرمّزاً. */
    fun buildChatUrl(phone: String?, message: String = ""): String? {
        val normalized = normalizePhone(phone) ?: return null
        return if (message.isBlank()) {
            "https://wa.me/$normalized"
        } else {
            "https://wa.me/$normalized?text=${encode(message)}"
        }
    }

    /** رابط مشاركة بدون رقم محدد (يختار المستخدم جهة الاتصال داخل واتساب). */
    fun buildShareUrl(message: String): String = "https://wa.me/?text=${encode(message)}"

    private fun encode(text: String): String =
        URLEncoder.encode(text, Charsets.UTF_8.name()).replace("+", "%20")

    private fun money(amount: Double): String = String.format(Locale.US, "%.2f د.أ", amount)

    /** رسالة للعميل حسب حالة الطلب الحالية. */
    fun customerStatusMessage(order: DeliveryOrder, companyName: String = "MS Delivery"): String {
        val greeting = "مرحباً ${order.customerName.ifBlank { "عميلنا العزيز" }} 👋"
        val tracking = "رقم التتبع: ${order.trackingCode.ifBlank { order.id }}"
        val cod = if (order.codAmount > 0.0) "المبلغ المطلوب عند الاستلام: ${money(order.codAmount)}" else null
        val from = order.merchantName.takeIf { it.isNotBlank() }?.let { "من المتجر: $it" }

        val body = when (order.statusEnum()) {
            OrderStatus.CREATED, OrderStatus.PICKUP_ASSIGNED ->
                "تم تسجيل طلبك لدى $companyName وسيتم استلامه من التاجر قريباً."
            OrderStatus.PICKED_UP_FROM_MERCHANT ->
                "تم استلام طردك من التاجر وهو في طريقه إلى مستودع الفرز."
            OrderStatus.AT_WAREHOUSE, OrderStatus.SORTED_BY_ZONE ->
                "وصل طردك إلى المستودع ويتم تجهيزه للتوصيل إلى ${order.governorate.ifBlank { "منطقتك" }}."
            OrderStatus.DELIVERY_ASSIGNED ->
                "تم تعيين سائق${order.driverName?.let { " ($it)" } ?: ""} لتوصيل طردك. سنتواصل معك قبل الوصول."
            OrderStatus.OUT_FOR_DELIVERY ->
                "طردك الآن في الطريق إليك 🚚\nالعنوان: ${order.region} - ${order.address}\nيرجى إبقاء الهاتف متاحاً."
            OrderStatus.DELIVERED ->
                "تم تسليم طردك بنجاح ✅ شكراً لاختيارك $companyName."
            OrderStatus.RETURNED ->
                "تعذّر تسليم طردك وتم تحويله كمرتجع. للتنسيق يرجى الرد على هذه الرسالة."
            OrderStatus.CANCELLED ->
                "تم إلغاء طلبك. لأي استفسار يرجى الرد على هذه الرسالة."
        }

        val showCod = order.statusEnum() !in listOf(OrderStatus.DELIVERED, OrderStatus.RETURNED, OrderStatus.CANCELLED)
        return listOfNotNull(greeting, body, from, tracking, cod?.takeIf { showCod }, "— $companyName")
            .joinToString("\n")
    }

    /** رسالة للتاجر لإبلاغه بحالة طلبه. */
    fun merchantStatusMessage(order: DeliveryOrder, companyName: String = "MS Delivery"): String {
        val lines = mutableListOf(
            "مرحباً ${order.merchantName.ifBlank { "شريكنا" }}",
            "تحديث الطلب ${order.trackingCode.ifBlank { order.id }}:",
            "الحالة: ${order.statusEnum().titleAr}",
            "العميل: ${order.customerName} • ${order.governorate} - ${order.region}"
        )
        when (order.statusEnum()) {
            OrderStatus.DELIVERED -> {
                lines += "المبلغ المحصّل: ${money(order.codAmount)}"
                lines += "رسوم التوصيل: ${money(order.deliveryFee)}"
                lines += "صافي مستحقاتك: ${money(order.netMerchantPayout())}"
            }
            OrderStatus.RETURNED -> lines += "سيتم إرجاع الطرد إليك. السبب: ${order.notes?.ifBlank { null } ?: "غير محدد"}"
            else -> if (order.codAmount > 0.0) lines += "قيمة التحصيل: ${money(order.codAmount)}"
        }
        lines += "— $companyName"
        return lines.joinToString("\n")
    }

    /** رسالة داخلية للسائق بتفاصيل المهمة. */
    fun driverTaskMessage(order: DeliveryOrder): String = listOf(
        "مهمة توصيل: ${order.trackingCode.ifBlank { order.id }}",
        "العميل: ${order.customerName} • ${order.customerPhone}",
        "العنوان: ${order.governorate} - ${order.region} - ${order.address}",
        "الطرد: ${order.parcelDetails} (${order.weightKg} كغم)",
        "التحصيل: ${money(order.codAmount)}",
        "الموقع: https://maps.google.com/?q=${order.dropoffLat},${order.dropoffLng}"
    ).joinToString("\n")

    fun messageFor(recipient: Recipient, order: DeliveryOrder, companyName: String = "MS Delivery"): String =
        when (recipient) {
            Recipient.CUSTOMER -> customerStatusMessage(order, companyName)
            Recipient.MERCHANT -> merchantStatusMessage(order, companyName)
            Recipient.DRIVER -> driverTaskMessage(order)
        }

    fun phoneFor(recipient: Recipient, order: DeliveryOrder, driverPhone: String? = null): String? =
        when (recipient) {
            Recipient.CUSTOMER -> order.customerPhone
            Recipient.MERCHANT -> order.merchantPhone
            Recipient.DRIVER -> driverPhone
        }
}
