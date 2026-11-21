package com.example.data.repository

import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.DeliveryOrder
import com.example.data.model.Driver
import com.example.data.model.DriverRoleType
import com.example.data.model.DriverStatus
import com.example.data.model.FinancialTransaction
import com.example.data.model.ImportSource
import com.example.data.model.OrderStatus
import com.example.data.model.TrackingEvent
import com.example.data.model.TransactionDirection
import com.example.data.model.TransactionStatus
import com.example.data.model.TransactionType
import com.example.data.model.VehicleType
import com.example.data.model.WarehouseHub
import com.example.data.model.Workspace
import com.example.data.util.ExcelOrderDraft
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.coroutines.cancellation.CancellationException

class LogisticsRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("يجب تسجيل الدخول بحساب Google أولاً")

    private fun callerEmailLower(): String =
        (auth.currentUser?.email ?: "").trim().lowercase()

    private fun workspaceDoc(wsId: String) = db.collection("workspaces").document(wsId)
    private fun ordersCol(wsId: String) = workspaceDoc(wsId).collection("orders")
    private fun driversCol(wsId: String) = workspaceDoc(wsId).collection("drivers")
    private fun warehousesCol(wsId: String) = workspaceDoc(wsId).collection("warehouses")
    private fun transactionsCol(wsId: String) = workspaceDoc(wsId).collection("transactions")

    private fun <T> Flow<T>.wrapStreamErrors(uid: String, path: String): Flow<T> =
        this.catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val toLog = firestoreError ?: (error as? Exception)
            if (toLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(toLog, OperationType.LIST, path)
            }
            throw error
        }

    fun observeOrders(wsId: String, emailLower: String, uid: String): Flow<List<DeliveryOrder>> = flow {
        val path = "workspaces/$wsId/orders"
        emitAll(
            ordersCol(wsId)
                .whereArrayContains("authorizedEmails", emailLower)
                .snapshots()
                .map { snap ->
                    snap.toObjects(DeliveryOrder::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: Long.MAX_VALUE }
                }
                .wrapStreamErrors(uid, path)
        )
    }

    fun observeOrderTimeline(wsId: String, orderId: String, emailLower: String, uid: String): Flow<List<TrackingEvent>> = flow {
        val path = "workspaces/$wsId/orders/$orderId/timeline"
        emitAll(
            ordersCol(wsId).document(orderId).collection("timeline")
                .whereArrayContains("authorizedEmails", emailLower)
                .snapshots()
                .map { snap ->
                    snap.toObjects(TrackingEvent::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.seconds ?: Long.MAX_VALUE }
                }
                .wrapStreamErrors(uid, path)
        )
    }

    fun observeDrivers(wsId: String, emailLower: String, uid: String): Flow<List<Driver>> = flow {
        val path = "workspaces/$wsId/drivers"
        emitAll(
            driversCol(wsId)
                .whereArrayContains("authorizedEmails", emailLower)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Driver::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: Long.MAX_VALUE }
                }
                .wrapStreamErrors(uid, path)
        )
    }

    fun observeWarehouses(wsId: String, emailLower: String, uid: String): Flow<List<WarehouseHub>> = flow {
        val path = "workspaces/$wsId/warehouses"
        emitAll(
            warehousesCol(wsId)
                .whereArrayContains("authorizedEmails", emailLower)
                .snapshots()
                .map { snap ->
                    snap.toObjects(WarehouseHub::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: Long.MAX_VALUE }
                }
                .wrapStreamErrors(uid, path)
        )
    }

    fun observeTransactions(wsId: String, emailLower: String, uid: String): Flow<List<FinancialTransaction>> = flow {
        val path = "workspaces/$wsId/transactions"
        emitAll(
            transactionsCol(wsId)
                .whereArrayContains("authorizedEmails", emailLower)
                .snapshots()
                .map { snap ->
                    snap.toObjects(FinancialTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: Long.MAX_VALUE }
                }
                .wrapStreamErrors(uid, path)
        )
    }

    private suspend fun appendTimelineEvent(
        workspace: Workspace,
        orderId: String,
        status: OrderStatus,
        title: String,
        description: String,
        actorRole: String,
        locationLabel: String,
        lat: Double,
        lng: Double
    ) {
        val eventRef = ordersCol(workspace.workspaceId).document(orderId).collection("timeline").document()
        val payload = mapOf(
            "workspaceId" to workspace.workspaceId,
            "ownerUid" to workspace.ownerUid,
            "authorizedEmails" to workspace.authorizedEmails,
            "orderId" to orderId,
            "status" to status.name,
            "title" to title.take(120),
            "description" to description.take(300),
            "actorRole" to actorRole,
            "locationLabel" to locationLabel.take(120),
            "lat" to lat.coerceIn(-90.0, 90.0),
            "lng" to lng.coerceIn(-180.0, 180.0),
            "createdAt" to FieldValue.serverTimestamp()
        )
        eventRef.set(payload).await()
    }

    private suspend fun addTransactionRecord(
        workspace: Workspace,
        orderId: String?,
        trackingCode: String?,
        type: TransactionType,
        customCategory: String?,
        amount: Double,
        direction: TransactionDirection,
        partyName: String,
        description: String,
        status: TransactionStatus
    ) {
        val txRef = transactionsCol(workspace.workspaceId).document()
        val payload = mapOf(
            "workspaceId" to workspace.workspaceId,
            "ownerUid" to workspace.ownerUid,
            "authorizedEmails" to workspace.authorizedEmails,
            "orderId" to orderId?.take(128),
            "trackingCode" to trackingCode?.take(32),
            "type" to type.name,
            "customCategory" to customCategory?.trim()?.takeIf { it.isNotEmpty() }?.take(80),
            "amount" to amount.coerceIn(0.0, 10_000_000.0),
            "direction" to direction.name,
            "partyName" to partyName.ifBlank { "غير محدد" }.take(120),
            "description" to description.ifBlank { type.titleAr }.take(300),
            "status" to status.name,
            "createdByEmail" to callerEmailLower().takeIf { it.isNotBlank() },
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }
        txRef.set(payload).await()
    }

    suspend fun createOrder(
        workspace: Workspace,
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
        importSource: ImportSource = ImportSource.MANUAL,
        importBatchId: String? = null,
        customTrackingCode: String? = null,
        customQrCode: String? = null
    ): Result<DeliveryOrder> {
        val wsId = workspace.workspaceId
        var docPath = "workspaces/$wsId/orders"
        return try {
            val uid = requireUserId()
            require(merchantName.trim().isNotEmpty()) { "اسم التاجر مطلوب" }
            require(merchantPhone.trim().length >= 4) { "رقم هاتف التاجر غير صالح" }
            require(customerName.trim().isNotEmpty()) { "اسم العميل المستلم مطلوب" }
            require(customerPhone.trim().length >= 4) { "رقم هاتف العميل غير صالح" }
            require(governorate.trim().isNotEmpty()) { "المحافظة مطلوبة" }
            require(region.trim().isNotEmpty()) { "المنطقة مطلوبة" }
            require(address.trim().isNotEmpty()) { "العنوان التفصيلي مطلوب" }
            require(parcelDetails.trim().isNotEmpty()) { "وصف الطرد مطلوب" }

            val docRef = ordersCol(wsId).document()
            docPath = docRef.path
            val trackingCode = customTrackingCode?.trim()?.takeIf { it.length >= 3 }?.take(32)
                ?: "MSD-${(1000..9999).random()}"
            val qrCode = customQrCode?.trim()?.takeIf { it.length >= 3 }?.take(64)
                ?: trackingCode
            val cleanedNotes = notes?.trim()?.takeIf { it.isNotEmpty() }?.take(300)

            val payload = mapOf(
                "workspaceId" to wsId,
                "ownerUid" to workspace.ownerUid,
                "authorizedEmails" to workspace.authorizedEmails,
                "createdByUid" to uid,
                "trackingCode" to trackingCode,
                "qrCode" to qrCode,
                "qrVerified" to (importSource == ImportSource.MANUAL),
                "importSource" to importSource.name,
                "importBatchId" to importBatchId?.take(64),
                "merchantName" to merchantName.trim().take(100),
                "merchantPhone" to merchantPhone.trim().take(30),
                "customerName" to customerName.trim().take(100),
                "customerPhone" to customerPhone.trim().take(30),
                "governorate" to governorate.trim().take(60),
                "region" to region.trim().take(80),
                "address" to address.trim().take(200),
                "parcelDetails" to parcelDetails.trim().take(240),
                "weightKg" to weightKg.coerceIn(0.1, 5000.0),
                "codAmount" to codAmount.coerceIn(0.0, 1_000_000.0),
                "deliveryFee" to deliveryFee.coerceIn(0.0, 100_000.0),
                "pickupCommission" to pickupCommission.coerceIn(0.0, 100_000.0),
                "driverCommission" to driverCommission.coerceIn(0.0, 100_000.0),
                "status" to OrderStatus.CREATED.name,
                "pickupLat" to pickupLat.coerceIn(-90.0, 90.0),
                "pickupLng" to pickupLng.coerceIn(-180.0, 180.0),
                "dropoffLat" to dropoffLat.coerceIn(-90.0, 90.0),
                "dropoffLng" to dropoffLng.coerceIn(-180.0, 180.0),
                "currentLat" to pickupLat.coerceIn(-90.0, 90.0),
                "currentLng" to pickupLng.coerceIn(-180.0, 180.0),
                "codCollected" to false,
                "merchantSettled" to false,
                "notes" to cleanedNotes,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            docRef.set(payload).await()
            appendTimelineEvent(
                workspace = workspace,
                orderId = docRef.id,
                status = OrderStatus.CREATED,
                title = if (importSource == ImportSource.EXCEL_SHEET) "تم استيراد الطلب من شيت إكسل" else "تم إدخال الطلب من التاجر",
                description = "العميل: $customerName ($governorate - $region) • QR: $qrCode",
                actorRole = "MERCHANT",
                locationLabel = merchantName.trim(),
                lat = pickupLat,
                lng = pickupLng
            )
            val created = DeliveryOrder(
                id = docRef.id,
                workspaceId = wsId,
                ownerUid = workspace.ownerUid,
                authorizedEmails = workspace.authorizedEmails,
                createdByUid = uid,
                trackingCode = trackingCode,
                qrCode = qrCode,
                qrVerified = (importSource == ImportSource.MANUAL),
                importSource = importSource.name,
                importBatchId = importBatchId,
                merchantName = merchantName.trim(),
                merchantPhone = merchantPhone.trim(),
                customerName = customerName.trim(),
                customerPhone = customerPhone.trim(),
                governorate = governorate.trim(),
                region = region.trim(),
                address = address.trim(),
                parcelDetails = parcelDetails.trim(),
                weightKg = weightKg,
                codAmount = codAmount,
                deliveryFee = deliveryFee,
                pickupCommission = pickupCommission,
                driverCommission = driverCommission,
                status = OrderStatus.CREATED.name,
                pickupLat = pickupLat,
                pickupLng = pickupLng,
                dropoffLat = dropoffLat,
                dropoffLng = dropoffLng,
                currentLat = pickupLat,
                currentLng = pickupLng,
                notes = cleanedNotes
            )
            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun createOrdersFromExcelBatch(
        workspace: Workspace,
        drafts: List<ExcelOrderDraft>
    ): Result<List<DeliveryOrder>> {
        val batchId = "excel_${System.currentTimeMillis()}"
        val createdOrders = mutableListOf<DeliveryOrder>()
        return try {
            require(drafts.isNotEmpty()) { "شيت الإكسل فارغ ولا يحتوي على طلبات" }
            for (draft in drafts) {
                val res = createOrder(
                    workspace = workspace,
                    merchantName = draft.merchantName,
                    merchantPhone = draft.merchantPhone,
                    customerName = draft.customerName,
                    customerPhone = draft.customerPhone,
                    governorate = draft.governorate,
                    region = draft.region,
                    address = draft.address,
                    parcelDetails = draft.parcelDetails,
                    weightKg = draft.weightKg,
                    codAmount = draft.codAmount,
                    deliveryFee = draft.deliveryFee,
                    pickupCommission = draft.pickupCommission,
                    driverCommission = draft.driverCommission,
                    pickupLat = 31.9539,
                    pickupLng = 35.9106,
                    dropoffLat = draft.dropoffLat,
                    dropoffLng = draft.dropoffLng,
                    notes = draft.notes,
                    importSource = ImportSource.EXCEL_SHEET,
                    importBatchId = batchId,
                    customTrackingCode = draft.trackingCode,
                    customQrCode = draft.qrCode
                )
                if (res.isFailure) return Result.failure(res.exceptionOrNull()!!)
                createdOrders.add(res.getOrThrow())
            }
            Result.success(createdOrders)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun verifyOrderQr(workspace: Workspace, order: DeliveryOrder, actorRole: String = "MERCHANT"): Result<Unit> {
        val wsId = workspace.workspaceId
        val path = "workspaces/$wsId/orders/${order.id}"
        return try {
            requireUserId()
            ordersCol(wsId).document(order.id).update(
                mapOf(
                    "qrVerified" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            appendTimelineEvent(
                workspace = workspace,
                orderId = order.id,
                status = order.statusEnum(),
                title = "تم مسح وتوثيق رمز QR للطرد",
                description = "طوبق الرمز ${order.effectiveQrCode()} مع بيانات العميل ${order.customerName} (${order.governorate})",
                actorRole = actorRole,
                locationLabel = "${order.governorate} - ${order.region}",
                lat = order.currentLat,
                lng = order.currentLng
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateOrderFinancials(
        workspace: Workspace,
        order: DeliveryOrder,
        codAmount: Double,
        deliveryFee: Double,
        pickupCommission: Double,
        driverCommission: Double
    ): Result<Unit> {
        val wsId = workspace.workspaceId
        val path = "workspaces/$wsId/orders/${order.id}"
        return try {
            requireUserId()
            ordersCol(wsId).document(order.id).update(
                mapOf(
                    "codAmount" to codAmount.coerceIn(0.0, 1_000_000.0),
                    "deliveryFee" to deliveryFee.coerceIn(0.0, 100_000.0),
                    "pickupCommission" to pickupCommission.coerceIn(0.0, 100_000.0),
                    "driverCommission" to driverCommission.coerceIn(0.0, 100_000.0),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun assignPickupDriver(workspace: Workspace, order: DeliveryOrder, driver: Driver): Result<Unit> {
        val wsId = workspace.workspaceId
        val docPath = "workspaces/$wsId/orders/${order.id}"
        return try {
            requireUserId()
            ordersCol(wsId).document(order.id).update(
                mapOf(
                    "status" to OrderStatus.PICKUP_ASSIGNED.name,
                    "pickupDriverId" to driver.id,
                    "pickupDriverName" to driver.name.take(100),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            driversCol(wsId).document(driver.id).update(
                mapOf(
                    "status" to DriverStatus.ON_ROUTE.name,
                    "activeOrdersCount" to FieldValue.increment(1),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            appendTimelineEvent(
                workspace = workspace,
                orderId = order.id,
                status = OrderStatus.PICKUP_ASSIGNED,
                title = "تعيين سائق الاستلام (المرحلة 1)",
                description = "تم تكليف السائق ${driver.name} باستلام الطرد من التاجر ${order.merchantName} وتوصيله للمستودع",
                actorRole = "ADMIN",
                locationLabel = order.merchantName,
                lat = order.currentLat,
                lng = order.currentLng
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun markPickedUpFromMerchant(workspace: Workspace, order: DeliveryOrder, driver: Driver?): Result<Unit> {
        val wsId = workspace.workspaceId
        val docPath = "workspaces/$wsId/orders/${order.id}"
        return try {
            requireUserId()
            val lat = order.pickupLat
            val lng = order.pickupLng
            ordersCol(wsId).document(order.id).update(
                mapOf(
                    "status" to OrderStatus.PICKED_UP_FROM_MERCHANT.name,
                    "currentLat" to lat,
                    "currentLng" to lng,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (driver != null) {
                driversCol(wsId).document(driver.id).update(
                    mapOf(
                        "currentLat" to lat,
                        "currentLng" to lng,
                        "status" to DriverStatus.ON_ROUTE.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            appendTimelineEvent(
                workspace = workspace,
                orderId = order.id,
                status = OrderStatus.PICKED_UP_FROM_MERCHANT,
                title = "تم استلام الطرد من التاجر",
                description = "استلم السائق ${order.pickupDriverName ?: "سائق الاستلام"} الطرد وهو متجه إلى مستودع الفرز",
                actorRole = "DRIVER",
                locationLabel = "متجر ${order.merchantName}",
                lat = lat,
                lng = lng
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deliverToWarehouse(
        workspace: Workspace,
        order: DeliveryOrder,
        warehouse: WarehouseHub,
        pickupDriver: Driver?
    ): Result<Unit> {
        val wsId = workspace.workspaceId
        val docPath = "workspaces/$wsId/orders/${order.id}"
        return try {
            requireUserId()
            ordersCol(wsId).document(order.id).update(
                mapOf(
                    "status" to OrderStatus.AT_WAREHOUSE.name,
                    "warehouseId" to warehouse.id,
                    "warehouseName" to warehouse.name.take(100),
                    "currentLat" to warehouse.lat,
                    "currentLng" to warehouse.lng,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            warehousesCol(wsId).document(warehouse.id).update(
                mapOf(
                    "currentParcels" to FieldValue.increment(1),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (pickupDriver != null) {
                val nextActive = (pickupDriver.activeOrdersCount - 1L).coerceAtLeast(0L)
                driversCol(wsId).document(pickupDriver.id).update(
                    mapOf(
                        "activeOrdersCount" to nextActive,
                        "completedOrdersCount" to FieldValue.increment(1),
                        "walletBalance" to FieldValue.increment(order.pickupCommission),
                        "currentLat" to warehouse.lat,
                        "currentLng" to warehouse.lng,
                        "status" to if (nextActive == 0L) DriverStatus.AVAILABLE.name else DriverStatus.ON_ROUTE.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            if (order.pickupCommission > 0.0) {
                addTransactionRecord(
                    workspace = workspace,
                    orderId = order.id,
                    trackingCode = order.trackingCode,
                    type = TransactionType.DRIVER_PAYOUT,
                    customCategory = null,
                    amount = order.pickupCommission,
                    direction = TransactionDirection.OUTFLOW,
                    partyName = order.pickupDriverName ?: pickupDriver?.name ?: "سائق الاستلام",
                    description = "عمولة المرحلة 1 (استلام للمستودع) - ${order.trackingCode}",
                    status = TransactionStatus.PENDING
                )
            }
            appendTimelineEvent(
                workspace = workspace,
                orderId = order.id,
                status = OrderStatus.AT_WAREHOUSE,
                title = "وصل الطرد إلى المستودع",
                description = "تم تسليم الطرد في ${warehouse.name} (${warehouse.governorate}) وبانتظار الفرز حسب المنطقة",
                actorRole = "WAREHOUSE",
                locationLabel = warehouse.name,
                lat = warehouse.lat,
                lng = warehouse.lng
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun sortOrderByZone(workspace: Workspace, order: DeliveryOrder, warehouse: WarehouseHub?): Result<Unit> {
        val wsId = workspace.workspaceId
        val docPath = "workspaces/$wsId/orders/${order.id}"
        return try {
            requireUserId()
            val lat = warehouse?.lat ?: order.currentLat
            val lng = warehouse?.lng ?: order.currentLng
            val whName = warehouse?.name ?: order.warehouseName ?: "مستودع الفرز"
            val whId = warehouse?.id ?: order.warehouseId
            val updates = mutableMapOf<String, Any>(
                "status" to OrderStatus.SORTED_BY_ZONE.name,
                "currentLat" to lat,
                "currentLng" to lng,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (whId != null) {
                updates["warehouseId"] = whId
                updates["warehouseName"] = whName.take(100)
            }
            ordersCol(wsId).document(order.id).update(updates).await()
            appendTimelineEvent(
                workspace = workspace,
                orderId = order.id,
                status = OrderStatus.SORTED_BY_ZONE,
                title = "تم الفرز حسب المحافظة والمنطقة",
                description = "تم تصنيف الطرد لمحافظة ${order.governorate} - منطقة ${order.region}",
                actorRole = "WAREHOUSE",
                locationLabel = "$whName • ${order.governorate}",
                lat = lat,
                lng = lng
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun assignDeliveryDriver(workspace: Workspace, order: DeliveryOrder, driver: Driver): Result<Unit> {
        val wsId = workspace.workspaceId
        val docPath = "workspaces/$wsId/orders/${order.id}"
        return try {
            requireUserId()
            ordersCol(wsId).document(order.id).update(
                mapOf(
                    "status" to OrderStatus.DELIVERY_ASSIGNED.name,
                    "driverId" to driver.id,
                    "driverName" to driver.name.take(100),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            driversCol(wsId).document(driver.id).update(
                mapOf(
                    "status" to DriverStatus.ON_ROUTE.name,
                    "activeOrdersCount" to FieldValue.increment(1),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            appendTimelineEvent(
                workspace = workspace,
                orderId = order.id,
                status = OrderStatus.DELIVERY_ASSIGNED,
                title = "توزيع الطرد على سائق المنطقة (المرحلة 2)",
                description = "تم توزيع الشحنة على السائق ${driver.name} (${driver.governorate} - ${driver.assignedZone})",
                actorRole = "WAREHOUSE",
                locationLabel = "${order.governorate} • ${order.region}",
                lat = order.currentLat,
                lng = order.currentLng
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun markOutForDelivery(workspace: Workspace, order: DeliveryOrder, driver: Driver?): Result<Unit> {
        val wsId = workspace.workspaceId
        val docPath = "workspaces/$wsId/orders/${order.id}"
        return try {
            requireUserId()
            val midLat = (order.currentLat + order.dropoffLat) / 2.0
            val midLng = (order.currentLng + order.dropoffLng) / 2.0
            ordersCol(wsId).document(order.id).update(
                mapOf(
                    "status" to OrderStatus.OUT_FOR_DELIVERY.name,
                    "currentLat" to midLat,
                    "currentLng" to midLng,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (driver != null) {
                driversCol(wsId).document(driver.id).update(
                    mapOf(
                        "currentLat" to midLat,
                        "currentLng" to midLng,
                        "status" to DriverStatus.ON_ROUTE.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            appendTimelineEvent(
                workspace = workspace,
                orderId = order.id,
                status = OrderStatus.OUT_FOR_DELIVERY,
                title = "في الطريق لتسليم العميل",
                description = "السائق ${order.driverName ?: "سائق التوصيل"} متجه إلى ${order.customerName} (${order.address})",
                actorRole = "DRIVER",
                locationLabel = "${order.governorate} - ${order.region}",
                lat = midLat,
                lng = midLng
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun markDeliveredToCustomer(
        workspace: Workspace,
        order: DeliveryOrder,
        driver: Driver?,
        warehouse: WarehouseHub?
    ): Result<Unit> {
        val wsId = workspace.workspaceId
        val docPath = "workspaces/$wsId/orders/${order.id}"
        return try {
            requireUserId()
            val codCollected = order.codAmount > 0.0
            ordersCol(wsId).document(order.id).update(
                mapOf(
                    "status" to OrderStatus.DELIVERED.name,
                    "currentLat" to order.dropoffLat,
                    "currentLng" to order.dropoffLng,
                    "codCollected" to codCollected,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (driver != null) {
                val nextActive = (driver.activeOrdersCount - 1L).coerceAtLeast(0L)
                driversCol(wsId).document(driver.id).update(
                    mapOf(
                        "activeOrdersCount" to nextActive,
                        "completedOrdersCount" to FieldValue.increment(1),
                        "walletBalance" to FieldValue.increment(order.driverCommission),
                        "currentLat" to order.dropoffLat,
                        "currentLng" to order.dropoffLng,
                        "status" to if (nextActive == 0L) DriverStatus.AVAILABLE.name else DriverStatus.ON_ROUTE.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            if (warehouse != null && warehouse.currentParcels > 0L) {
                warehousesCol(wsId).document(warehouse.id).update(
                    mapOf(
                        "currentParcels" to (warehouse.currentParcels - 1L).coerceAtLeast(0L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            if (order.codAmount > 0.0) {
                addTransactionRecord(
                    workspace = workspace,
                    orderId = order.id,
                    trackingCode = order.trackingCode,
                    type = TransactionType.COD_COLLECTION,
                    customCategory = null,
                    amount = order.codAmount,
                    direction = TransactionDirection.INFLOW,
                    partyName = order.customerName,
                    description = "تحصيل قيمة الطرد من العميل عند الاستلام - ${order.trackingCode}",
                    status = TransactionStatus.SETTLED
                )
            }
            if (order.deliveryFee > 0.0) {
                addTransactionRecord(
                    workspace = workspace,
                    orderId = order.id,
                    trackingCode = order.trackingCode,
                    type = TransactionType.DELIVERY_REVENUE,
                    customCategory = null,
                    amount = order.deliveryFee,
                    direction = TransactionDirection.INFLOW,
                    partyName = order.merchantName,
                    description = "رسوم توصيل (${order.governorate} - ${order.region}) - ${order.trackingCode}",
                    status = TransactionStatus.SETTLED
                )
            }
            if (order.driverCommission > 0.0) {
                addTransactionRecord(
                    workspace = workspace,
                    orderId = order.id,
                    trackingCode = order.trackingCode,
                    type = TransactionType.DRIVER_PAYOUT,
                    customCategory = null,
                    amount = order.driverCommission,
                    direction = TransactionDirection.OUTFLOW,
                    partyName = order.driverName ?: driver?.name ?: "سائق التوصيل",
                    description = "عمولة المرحلة 2 (توصيل للعميل) - ${order.trackingCode}",
                    status = TransactionStatus.PENDING
                )
            }
            appendTimelineEvent(
                workspace = workspace,
                orderId = order.id,
                status = OrderStatus.DELIVERED,
                title = "تم تسليم الطرد للعميل بنجاح",
                description = "استلم العميل ${order.customerName} الطرد${if (codCollected) " وتم تحصيل ${order.codAmount} د.أ" else ""}",
                actorRole = "DRIVER",
                locationLabel = "${order.governorate} - ${order.region}",
                lat = order.dropoffLat,
                lng = order.dropoffLng
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun markOrderReturned(workspace: Workspace, order: DeliveryOrder, driver: Driver?, reason: String): Result<Unit> {
        val wsId = workspace.workspaceId
        val docPath = "workspaces/$wsId/orders/${order.id}"
        return try {
            requireUserId()
            val cleanReason = reason.trim().ifBlank { "تعذر التسليم للعميل" }.take(300)
            ordersCol(wsId).document(order.id).update(
                mapOf(
                    "status" to OrderStatus.RETURNED.name,
                    "notes" to cleanReason,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (driver != null) {
                val nextActive = (driver.activeOrdersCount - 1L).coerceAtLeast(0L)
                driversCol(wsId).document(driver.id).update(
                    mapOf(
                        "activeOrdersCount" to nextActive,
                        "status" to if (nextActive == 0L) DriverStatus.AVAILABLE.name else DriverStatus.ON_ROUTE.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            appendTimelineEvent(
                workspace = workspace,
                orderId = order.id,
                status = OrderStatus.RETURNED,
                title = "تم إرجاع الطرد",
                description = cleanReason,
                actorRole = "DRIVER",
                locationLabel = "${order.governorate} - ${order.region}",
                lat = order.currentLat,
                lng = order.currentLng
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun cancelOrder(workspace: Workspace, order: DeliveryOrder, reason: String): Result<Unit> {
        val wsId = workspace.workspaceId
        val docPath = "workspaces/$wsId/orders/${order.id}"
        return try {
            requireUserId()
            val cleanReason = reason.trim().ifBlank { "إلغاء الطلب" }.take(300)
            ordersCol(wsId).document(order.id).update(
                mapOf(
                    "status" to OrderStatus.CANCELLED.name,
                    "notes" to cleanReason,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            appendTimelineEvent(
                workspace = workspace,
                orderId = order.id,
                status = OrderStatus.CANCELLED,
                title = "تم إلغاء الطلب",
                description = cleanReason,
                actorRole = "ADMIN",
                locationLabel = order.governorate,
                lat = order.currentLat,
                lng = order.currentLng
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateLiveLocation(
        workspace: Workspace,
        order: DeliveryOrder?,
        driver: Driver?,
        lat: Double,
        lng: Double
    ): Result<Unit> {
        val wsId = workspace.workspaceId
        return try {
            requireUserId()
            val safeLat = lat.coerceIn(-90.0, 90.0)
            val safeLng = lng.coerceIn(-180.0, 180.0)
            if (order != null && order.statusEnum() !in listOf(OrderStatus.DELIVERED, OrderStatus.CANCELLED)) {
                ordersCol(wsId).document(order.id).update(
                    mapOf(
                        "currentLat" to safeLat,
                        "currentLng" to safeLng,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            if (driver != null) {
                driversCol(wsId).document(driver.id).update(
                    mapOf(
                        "currentLat" to safeLat,
                        "currentLng" to safeLng,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "workspaces/$wsId/live_location")
            Result.failure(e)
        }
    }

    suspend fun settleMerchantOrder(workspace: Workspace, order: DeliveryOrder): Result<Unit> {
        val wsId = workspace.workspaceId
        val docPath = "workspaces/$wsId/orders/${order.id}"
        return try {
            requireUserId()
            ordersCol(wsId).document(order.id).update(
                mapOf(
                    "merchantSettled" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            val payout = order.netMerchantPayout()
            if (payout > 0.0) {
                addTransactionRecord(
                    workspace = workspace,
                    orderId = order.id,
                    trackingCode = order.trackingCode,
                    type = TransactionType.MERCHANT_PAYOUT,
                    customCategory = null,
                    amount = payout,
                    direction = TransactionDirection.OUTFLOW,
                    partyName = order.merchantName,
                    description = "تسوية صافي التاجر (COD ${order.codAmount} - رسوم ${order.deliveryFee}) - ${order.trackingCode}",
                    status = TransactionStatus.SETTLED
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun settleTransaction(workspaceId: String, transactionId: String): Result<Unit> {
        val docPath = "workspaces/$workspaceId/transactions/$transactionId"
        return try {
            requireUserId()
            transactionsCol(workspaceId).document(transactionId).update(
                mapOf(
                    "status" to TransactionStatus.SETTLED.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addCustomFinancialEntry(
        workspace: Workspace,
        type: TransactionType,
        customCategory: String,
        direction: TransactionDirection,
        partyName: String,
        description: String,
        amount: Double,
        status: TransactionStatus
    ): Result<Unit> {
        val docPath = "workspaces/${workspace.workspaceId}/transactions"
        return try {
            requireUserId()
            require(amount >= 0.0) { "المبلغ غير صالح" }
            require(partyName.trim().isNotEmpty()) { "اسم الجهة مطلوب" }
            require(description.trim().isNotEmpty()) { "البيان / الوصف مطلوب" }
            addTransactionRecord(
                workspace = workspace,
                orderId = null,
                trackingCode = null,
                type = type,
                customCategory = customCategory.ifBlank { null },
                amount = amount,
                direction = direction,
                partyName = partyName.trim(),
                description = description.trim(),
                status = status
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteCustomTransaction(workspaceId: String, transactionId: String): Result<Unit> {
        val docPath = "workspaces/$workspaceId/transactions/$transactionId"
        return try {
            requireUserId()
            transactionsCol(workspaceId).document(transactionId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun createDriver(
        workspace: Workspace,
        name: String,
        phone: String,
        driverType: DriverRoleType,
        governorate: String,
        assignedZone: String,
        vehicleType: VehicleType,
        vehiclePlate: String,
        lat: Double,
        lng: Double
    ): Result<Unit> {
        val wsId = workspace.workspaceId
        val docPath = "workspaces/$wsId/drivers"
        return try {
            requireUserId()
            require(name.trim().isNotEmpty()) { "اسم السائق مطلوب" }
            require(phone.trim().length >= 4) { "رقم الهاتف غير صالح" }
            require(governorate.trim().isNotEmpty()) { "المحافظة مطلوبة" }
            require(assignedZone.trim().isNotEmpty()) { "المنطقة مطلوبة" }
            require(vehiclePlate.trim().isNotEmpty()) { "رقم اللوحة مطلوب" }

            val docRef = driversCol(wsId).document()
            val payload = mapOf(
                "workspaceId" to wsId,
                "ownerUid" to workspace.ownerUid,
                "authorizedEmails" to workspace.authorizedEmails,
                "name" to name.trim().take(100),
                "phone" to phone.trim().take(30),
                "driverType" to driverType.name,
                "governorate" to governorate.trim().take(60),
                "assignedZone" to assignedZone.trim().take(80),
                "vehicleType" to vehicleType.name,
                "vehiclePlate" to vehiclePlate.trim().take(30),
                "status" to DriverStatus.AVAILABLE.name,
                "currentLat" to lat.coerceIn(-90.0, 90.0),
                "currentLng" to lng.coerceIn(-180.0, 180.0),
                "activeOrdersCount" to 0L,
                "completedOrdersCount" to 0L,
                "walletBalance" to 0.0,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateDriverStatus(workspaceId: String, driverId: String, status: DriverStatus): Result<Unit> {
        val docPath = "workspaces/$workspaceId/drivers/$driverId"
        return try {
            requireUserId()
            driversCol(workspaceId).document(driverId).update(
                mapOf(
                    "status" to status.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun createWarehouse(
        workspace: Workspace,
        name: String,
        governorate: String,
        address: String,
        supervisorName: String,
        capacity: Long,
        lat: Double,
        lng: Double
    ): Result<Unit> {
        val wsId = workspace.workspaceId
        val docPath = "workspaces/$wsId/warehouses"
        return try {
            requireUserId()
            require(name.trim().isNotEmpty()) { "اسم المستودع مطلوب" }
            require(governorate.trim().isNotEmpty()) { "المحافظة مطلوبة" }
            require(address.trim().isNotEmpty()) { "عنوان المستودع مطلوب" }
            require(supervisorName.trim().isNotEmpty()) { "اسم المشرف مطلوب" }

            val docRef = warehousesCol(wsId).document()
            val payload = mapOf(
                "workspaceId" to wsId,
                "ownerUid" to workspace.ownerUid,
                "authorizedEmails" to workspace.authorizedEmails,
                "name" to name.trim().take(100),
                "governorate" to governorate.trim().take(60),
                "address" to address.trim().take(200),
                "lat" to lat.coerceIn(-90.0, 90.0),
                "lng" to lng.coerceIn(-180.0, 180.0),
                "capacity" to capacity.coerceIn(1L, 1_000_000L),
                "currentParcels" to 0L,
                "supervisorName" to supervisorName.trim().take(100),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }
}
