package com.example

import com.example.data.model.AppPermission
import com.example.data.model.CommissionMode
import com.example.data.model.DeliveryOrder
import com.example.data.model.LogisticsGeoPresets
import com.example.data.model.OrderStatus
import com.example.data.model.UserRole
import com.example.data.model.Workspace
import com.example.data.util.ExcelSheetParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun netMerchantPayout_calculatesCorrectly() {
        val order = DeliveryOrder(
            codAmount = 50.0,
            deliveryFee = 3.5
        )
        assertEquals(46.5, order.netMerchantPayout(), 0.001)
    }

    @Test
    fun orderStatus_fallbackIsSafe() {
        assertEquals(OrderStatus.CREATED, OrderStatus.fromRaw("UNKNOWN_STATUS"))
        assertEquals(OrderStatus.SORTED_BY_ZONE, OrderStatus.fromRaw("SORTED_BY_ZONE"))
    }

    @Test
    fun allTwelveJordanGovernorates_populated() {
        assertEquals(12, LogisticsGeoPresets.governorates.size)
        assertTrue(LogisticsGeoPresets.governorates.containsKey("العاصمة عمّان"))
        assertTrue(LogisticsGeoPresets.governorates.containsKey("العقبة"))
        assertTrue(LogisticsGeoPresets.governorates.containsKey("إربد"))
        assertTrue(LogisticsGeoPresets.allZones.size >= 24)
    }

    @Test
    fun workspaceCommissionCalculation_supportsFixedAndPercentage() {
        val fixedWs = Workspace(
            commissionMode = CommissionMode.FIXED.name,
            defaultPickupCommission = 0.75,
            defaultDriverCommission = 1.85
        )
        assertEquals(0.75, fixedWs.resolvePickupCommission(4.0), 0.001)
        assertEquals(1.85, fixedWs.resolveDriverCommission(4.0), 0.001)

        val pctWs = Workspace(
            commissionMode = CommissionMode.PERCENTAGE.name,
            pickupRatePercent = 20.0,
            deliveryRatePercent = 50.0
        )
        assertEquals(1.0, pctWs.resolvePickupCommission(5.0), 0.001)
        assertEquals(2.5, pctWs.resolveDriverCommission(5.0), 0.001)
    }

    @Test
    fun excelSheetParser_parsesJordanCsvTemplate() {
        val ws = Workspace()
        val csv = ExcelSheetParser.sampleJordanCsvTemplate()
        val drafts = ExcelSheetParser.parseDelimitedText(
            rawText = csv,
            workspace = ws,
            defaultMerchantName = "متجر الأردن",
            defaultMerchantPhone = "0791234567"
        )
        assertEquals(3, drafts.size)
        assertEquals("العاصمة عمّان", drafts[0].governorate)
        assertEquals("إربد", drafts[1].governorate)
        assertEquals("الكرك", drafts[2].governorate)
        assertTrue(drafts.all { it.qrCode.startsWith("MSD-QR-") })
    }

    @Test
    fun permissionsDefaults_grantAllToAdminAndScopedToRoles() {
        val adminPerms = AppPermission.defaultsForRole(UserRole.ADMIN)
        assertEquals(AppPermission.entries.size, adminPerms.size)

        val merchantPerms = AppPermission.defaultsForRole(UserRole.MERCHANT)
        assertTrue(AppPermission.CREATE_ORDERS.name in merchantPerms)
        assertTrue(AppPermission.IMPORT_EXCEL.name in merchantPerms)
        assertTrue(AppPermission.MANAGE_PERMISSIONS.name !in merchantPerms)
    }
}
