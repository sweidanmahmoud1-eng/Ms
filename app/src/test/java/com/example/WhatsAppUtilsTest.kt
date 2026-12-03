package com.example

import com.example.data.model.DeliveryOrder
import com.example.data.model.OrderStatus
import com.example.data.util.WhatsAppUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WhatsAppUtilsTest {

    private val order = DeliveryOrder(
        id = "o1",
        trackingCode = "MSD-1001",
        merchantName = "متجر النور",
        merchantPhone = "0781112233",
        customerName = "أحمد",
        customerPhone = "0791234567",
        governorate = "إربد",
        region = "الرمثا",
        address = "شارع البلدية",
        codAmount = 25.0,
        deliveryFee = 4.0
    )

    @Test
    fun normalizePhone_handlesJordanFormats() {
        assertEquals("962791234567", WhatsAppUtils.normalizePhone("0791234567"))
        assertEquals("962791234567", WhatsAppUtils.normalizePhone("+962 79 123 4567"))
        assertEquals("962791234567", WhatsAppUtils.normalizePhone("00962791234567"))
        assertEquals("962791234567", WhatsAppUtils.normalizePhone("791234567"))
        assertEquals("962771234567", WhatsAppUtils.normalizePhone("077-123-4567"))
        assertEquals("962781234567", WhatsAppUtils.normalizePhone("٠٧٨١٢٣٤٥٦٧"))
    }

    @Test
    fun normalizePhone_rejectsInvalidNumbers() {
        assertNull(WhatsAppUtils.normalizePhone(null))
        assertNull(WhatsAppUtils.normalizePhone(""))
        assertNull(WhatsAppUtils.normalizePhone("abc"))
        assertNull(WhatsAppUtils.normalizePhone("064651234")) // أرضي
        assertNull(WhatsAppUtils.normalizePhone("0761234567")) // بادئة غير موجودة
        assertNull(WhatsAppUtils.normalizePhone("07912345"))   // قصير
        assertFalse(WhatsAppUtils.isValidWhatsAppNumber("123"))
    }

    @Test
    fun normalizePhone_keepsOtherInternationalNumbers() {
        assertEquals("966501234567", WhatsAppUtils.normalizePhone("+966501234567"))
    }

    @Test
    fun buildChatUrl_encodesArabicMessage() {
        val url = WhatsAppUtils.buildChatUrl("0791234567", "مرحبا بك")!!
        assertTrue(url.startsWith("https://wa.me/962791234567?text="))
        assertFalse(url.contains(" "))
        assertFalse(url.contains("+"))
        assertEquals("https://wa.me/962791234567", WhatsAppUtils.buildChatUrl("0791234567"))
        assertNull(WhatsAppUtils.buildChatUrl("bad"))
    }

    @Test
    fun customerMessage_reflectsStatus() {
        val out = WhatsAppUtils.customerStatusMessage(order.copy(status = OrderStatus.OUT_FOR_DELIVERY.name))
        assertTrue(out.contains("أحمد"))
        assertTrue(out.contains("في الطريق"))
        assertTrue(out.contains("MSD-1001"))
        assertTrue(out.contains("25.00"))

        val delivered = WhatsAppUtils.customerStatusMessage(order.copy(status = OrderStatus.DELIVERED.name))
        assertTrue(delivered.contains("تم تسليم"))
        assertFalse(delivered.contains("المبلغ المطلوب"))
    }

    @Test
    fun merchantMessage_showsNetPayoutWhenDelivered() {
        val out = WhatsAppUtils.merchantStatusMessage(order.copy(status = OrderStatus.DELIVERED.name))
        assertTrue(out.contains("متجر النور"))
        assertTrue(out.contains("21.00")) // 25 - 4
    }

    @Test
    fun recipientRouting_picksCorrectPhone() {
        assertEquals("0791234567", WhatsAppUtils.phoneFor(WhatsAppUtils.Recipient.CUSTOMER, order))
        assertEquals("0781112233", WhatsAppUtils.phoneFor(WhatsAppUtils.Recipient.MERCHANT, order))
        assertEquals("0770000000", WhatsAppUtils.phoneFor(WhatsAppUtils.Recipient.DRIVER, order, "0770000000"))
    }
}
