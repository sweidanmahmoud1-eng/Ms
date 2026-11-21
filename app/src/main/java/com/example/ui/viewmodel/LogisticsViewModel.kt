package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AppPermission
import com.example.data.model.CommissionMode
import com.example.data.model.DeliveryOrder
import com.example.data.model.Driver
import com.example.data.model.DriverRoleType
import com.example.data.model.DriverStatus
import com.example.data.model.FinancialTransaction
import com.example.data.model.JoinRequest
import com.example.data.model.OrderStatus
import com.example.data.model.TrackingEvent
import com.example.data.model.TransactionDirection
import com.example.data.model.TransactionStatus
import com.example.data.model.TransactionType
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.data.model.VehicleType
import com.example.data.model.WarehouseHub
import com.example.data.model.Workspace
import com.example.data.model.WorkspaceMember
import com.example.data.repository.LogisticsRepository
import com.example.data.repository.SessionResolution
import com.example.data.repository.WorkspaceAdminRepository
import com.example.data.util.ExcelOrderDraft
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface SessionAccessState {
    data object Loading : SessionAccessState
    data class NeedsAccess(
        val userEmail: String,
        val displayName: String,
        val pendingRequest: JoinRequest?
    ) : SessionAccessState
    data class Active(val workspaceId: String, val userEmail: String) : SessionAccessState
    data class Error(val message: String) : SessionAccessState
}

enum class AppDestination(val labelAr: String) {
    DASHBOARD("الداشبوورد"),
    MERCHANT("التاجر"),
    WAREHOUSE("المستودع"),
    DRIVER("السائق"),
    ACCOUNTANT("المالية"),
    LIVE_MAP("الخريطة")
}

data class DashboardMetrics(
    val totalOrders: Int = 0,
    val awaitingPickup: Int = 0,
    val inTransitToWarehouse: Int = 0,
    val atWarehouseSorting: Int = 0,
    val outForCustomerDelivery: Int = 0,
    val deliveredCount: Int = 0,
    val returnedOrCancelled: Int = 0,
    val totalCodCollected: Double = 0.0,
    val totalDeliveryRevenue: Double = 0.0,
    val totalDriverCommissions: Double = 0.0,
    val totalOperatingExpenses: Double = 0.0,
    val customInflowTotal: Double = 0.0,
    val customOutflowTotal: Double = 0.0,
    val pendingMerchantPayouts: Double = 0.0,
    val settledMerchantPayouts: Double = 0.0,
    val netCompanyProfit: Double = 0.0,
    val availableDrivers: Int = 0,
    val onRouteDrivers: Int = 0,
    val totalDrivers: Int = 0,
    val totalWarehouseCapacity: Long = 0L,
    val totalWarehouseOccupancy: Long = 0L,
    val ordersByGovernorate: Map<String, Int> = emptyMap(),
    val unverifiedQrOrdersCount: Int = 0
)

data class LogisticsWorkspaceData(
    val profile: UserProfile? = null,
    val workspace: Workspace = Workspace(),
    val currentMember: WorkspaceMember? = null,
    val members: List<WorkspaceMember> = emptyList(),
    val joinRequests: List<JoinRequest> = emptyList(),
    val orders: List<DeliveryOrder> = emptyList(),
    val drivers: List<Driver> = emptyList(),
    val warehouses: List<WarehouseHub> = emptyList(),
    val transactions: List<FinancialTransaction> = emptyList(),
    val metrics: DashboardMetrics = DashboardMetrics(),
    val currentUserEmail: String = "",
    val previewRoleOverride: UserRole? = null
) {
    val isWorkspaceAdmin: Boolean
        get() = currentUserEmail.equals(UserProfile.ADMIN_EMAIL, ignoreCase = true) ||
            currentUserEmail.equals(workspace.ownerEmail, ignoreCase = true) ||
            currentMember?.roleEnum() == UserRole.ADMIN ||
            currentMember?.hasPermission(AppPermission.MANAGE_PERMISSIONS) == true

    fun hasPermission(perm: AppPermission): Boolean =
        isWorkspaceAdmin || (currentMember?.hasPermission(perm) == true)

    fun effectiveRole(): UserRole =
        previewRoleOverride ?: currentMember?.roleEnum() ?: if (isWorkspaceAdmin) UserRole.ADMIN else UserRole.MERCHANT

    fun allowedDestinations(): List<AppDestination> {
        if (isWorkspaceAdmin && previewRoleOverride == null) return AppDestination.entries
        if (isWorkspaceAdmin && previewRoleOverride != null) return AppDestination.entries
        val list = mutableListOf<AppDestination>()
        if (hasPermission(AppPermission.VIEW_DASHBOARD)) list.add(AppDestination.DASHBOARD)
        if (hasPermission(AppPermission.CREATE_ORDERS) || hasPermission(AppPermission.IMPORT_EXCEL)) {
            list.add(AppDestination.MERCHANT)
        }
        if (hasPermission(AppPermission.MANAGE_WAREHOUSE)) list.add(AppDestination.WAREHOUSE)
        if (hasPermission(AppPermission.DELIVER_ORDERS)) list.add(AppDestination.DRIVER)
        if (hasPermission(AppPermission.MANAGE_FINANCE)) list.add(AppDestination.ACCOUNTANT)
        if (hasPermission(AppPermission.VIEW_LIVE_MAP)) list.add(AppDestination.LIVE_MAP)
        return list.ifEmpty { listOf(AppDestination.MERCHANT) }
    }
}

class LogisticsViewModel(
    private val repository: LogisticsRepository,
    private val adminRepository: WorkspaceAdminRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _sessionAccess = MutableStateFlow<SessionAccessState>(SessionAccessState.Loading)
    val sessionAccess: StateFlow<SessionAccessState> = _sessionAccess.asStateFlow()

    private val _selectedDestination = MutableStateFlow(AppDestination.DASHBOARD)
    val selectedDestination: StateFlow<AppDestination> = _selectedDestination.asStateFlow()

    private val _previewRoleOverride = MutableStateFlow<UserRole?>(null)

    private val _selectedOrderId = MutableStateFlow<String?>(null)
    val selectedOrderId: StateFlow<String?> = _selectedOrderId.asStateFlow()

    private val _pendingExcelQrQueueIds = MutableStateFlow<List<String>>(emptyList())
    val pendingExcelQrQueueIds: StateFlow<List<String>> = _pendingExcelQrQueueIds.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _isMutating = MutableStateFlow(false)
    val isMutating: StateFlow<Boolean> = _isMutating.asStateFlow()

    private fun <T> Flow<T>.toSafeUiFlow(tag: String): Flow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "$tag stream error", rootError)
                emit(UiState.Error(rootError.message ?: "حدث خطأ أثناء مزامنة البيانات"))
            }

    @OptIn(ExperimentalCoroutinesApi::class)
    val workspaceState: StateFlow<UiState<LogisticsWorkspaceData>> = _sessionAccess
        .flatMapLatest { access ->
            when (access) {
                is SessionAccessState.Active -> {
                    val wsId = access.workspaceId
                    val emailLower = access.userEmail
                    val baseStreams = combine(
                        adminRepository.observeUserProfile(currentUserId),
                        adminRepository.observeWorkspace(wsId, currentUserId),
                        adminRepository.observeMembers(wsId, emailLower, currentUserId),
                        adminRepository.observeJoinRequests(wsId, emailLower, currentUserId)
                    ) { profile, ws, members, joinRequests ->
                        Quad(profile, ws, members, joinRequests)
                    }
                    val opsStreams = combine(
                        repository.observeOrders(wsId, emailLower, currentUserId),
                        repository.observeDrivers(wsId, emailLower, currentUserId),
                        repository.observeWarehouses(wsId, emailLower, currentUserId),
                        repository.observeTransactions(wsId, emailLower, currentUserId)
                    ) { orders, drivers, warehouses, transactions ->
                        Quad(orders, drivers, warehouses, transactions)
                    }
                    combine(baseStreams, opsStreams, _previewRoleOverride) { base, ops, roleOverride ->
                        val ws = base.second ?: Workspace(workspaceId = wsId, ownerEmail = emailLower)
                        val member = base.third.firstOrNull { it.memberEmail.equals(emailLower, ignoreCase = true) }
                        val metrics = computeMetrics(ops.first, ops.second, ops.third, ops.fourth)
                        val data = LogisticsWorkspaceData(
                            profile = base.first,
                            workspace = ws,
                            currentMember = member,
                            members = base.third,
                            joinRequests = base.fourth,
                            orders = ops.first,
                            drivers = ops.second,
                            warehouses = ops.third,
                            transactions = ops.fourth,
                            metrics = metrics,
                            currentUserEmail = emailLower,
                            previewRoleOverride = roleOverride
                        )
                        val allowed = data.allowedDestinations()
                        if (_selectedDestination.value !in allowed && allowed.isNotEmpty()) {
                            _selectedDestination.value = allowed.first()
                        }
                        data
                    }.toSafeUiFlow("workspace")
                }
                else -> flowOf(UiState.Loading)
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    val selectedOrderTimeline: StateFlow<UiState<List<TrackingEvent>>> = combine(
        _sessionAccess,
        _selectedOrderId
    ) { access, orderId -> access to orderId }
        .flatMapLatest { (access, orderId) ->
            if (access is SessionAccessState.Active && !orderId.isNullOrBlank()) {
                repository.observeOrderTimeline(access.workspaceId, orderId, access.userEmail, currentUserId)
                    .toSafeUiFlow("timeline")
            } else {
                flowOf(UiState.Success(emptyList()))
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Success(emptyList())
        )

    fun resolveSession(user: FirebaseUser) {
        viewModelScope.launch {
            _sessionAccess.value = SessionAccessState.Loading
            val res = adminRepository.resolveUserSession(user)
            res.onSuccess { resolution ->
                _sessionAccess.value = when (resolution) {
                    is SessionResolution.Active -> {
                        SessionAccessState.Active(resolution.workspaceId, resolution.userEmail)
                    }
                    is SessionResolution.NeedsAccess -> {
                        SessionAccessState.NeedsAccess(
                            userEmail = resolution.userEmail,
                            displayName = resolution.displayName,
                            pendingRequest = resolution.pendingRequest
                        )
                    }
                }
            }.onFailure { err ->
                _sessionAccess.value = SessionAccessState.Error(err.localizedMessage ?: "تعذر الاتصال بقاعدة البيانات")
            }
        }
    }

    fun submitJoinRequest(role: UserRole, note: String) {
        viewModelScope.launch {
            _isMutating.value = true
            val res = adminRepository.submitJoinRequest(role, note)
            _isMutating.value = false
            res.onSuccess { req ->
                val cur = _sessionAccess.value
                if (cur is SessionAccessState.NeedsAccess) {
                    _sessionAccess.value = cur.copy(pendingRequest = req)
                }
                _statusMessage.value = "تم إرسال طلب الصلاحية للإدارة بنجاح"
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "تعذر إرسال طلب الصلاحية"
            }
        }
    }

    fun createOwnWorkspace(companyName: String, user: FirebaseUser) {
        viewModelScope.launch {
            _isMutating.value = true
            val res = adminRepository.createOwnWorkspace(companyName)
            _isMutating.value = false
            res.onSuccess {
                resolveSession(user)
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "تعذر إنشاء مساحة العمل"
            }
        }
    }

    private fun currentWorkspace(): Workspace? =
        (workspaceState.value as? UiState.Success)?.data?.workspace

    fun navigateTo(destination: AppDestination) {
        _selectedDestination.value = destination
    }

    fun selectOrderForDetails(orderId: String?) {
        _selectedOrderId.value = orderId
    }

    fun openExcelQrQueueForOrders(orderIds: List<String>) {
        _pendingExcelQrQueueIds.value = orderIds
    }

    fun dismissExcelQrQueue() {
        _pendingExcelQrQueueIds.value = emptyList()
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun switchRole(role: UserRole) {
        _previewRoleOverride.value = role
        _selectedDestination.value = when (role) {
            UserRole.ADMIN -> AppDestination.DASHBOARD
            UserRole.MERCHANT -> AppDestination.MERCHANT
            UserRole.WAREHOUSE -> AppDestination.WAREHOUSE
            UserRole.DRIVER -> AppDestination.DRIVER
            UserRole.ACCOUNTANT -> AppDestination.ACCOUNTANT
        }
    }

    fun createOrder(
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
        onSuccess: (DeliveryOrder) -> Unit = {}
    ) {
        val ws = currentWorkspace() ?: return
        viewModelScope.launch {
            _isMutating.value = true
            val result = repository.createOrder(
                workspace = ws,
                merchantName = merchantName,
                merchantPhone = merchantPhone,
                customerName = customerName,
                customerPhone = customerPhone,
                governorate = governorate,
                region = region,
                address = address,
                parcelDetails = parcelDetails,
                weightKg = weightKg,
                codAmount = codAmount,
                deliveryFee = deliveryFee,
                pickupCommission = pickupCommission,
                driverCommission = driverCommission,
                pickupLat = pickupLat,
                pickupLng = pickupLng,
                dropoffLat = dropoffLat,
                dropoffLng = dropoffLng,
                notes = notes
            )
            _isMutating.value = false
            result.onSuccess { order ->
                _statusMessage.value = "تم إنشاء الطلب • رمز التتبع و QR: ${order.trackingCode}"
                onSuccess(order)
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "تعذر إنشاء الطلب"
            }
        }
    }

    fun importExcelOrders(
        drafts: List<ExcelOrderDraft>,
        onImported: (List<DeliveryOrder>) -> Unit
    ) {
        val ws = currentWorkspace() ?: return
        viewModelScope.launch {
            _isMutating.value = true
            val result = repository.createOrdersFromExcelBatch(ws, drafts)
            _isMutating.value = false
            result.onSuccess { orders ->
                _statusMessage.value = "تم استيراد ${orders.size} طلب من الشيت • يرجى مسح رموز QR الآن"
                _pendingExcelQrQueueIds.value = orders.map { it.id }
                onImported(orders)
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "تعذر استيراد شيت الإكسل"
            }
        }
    }

    fun verifyOrderQr(order: DeliveryOrder, actorRole: String = "MERCHANT", onVerified: () -> Unit = {}) {
        val ws = currentWorkspace() ?: return
        viewModelScope.launch {
            _isMutating.value = true
            val result = repository.verifyOrderQr(ws, order, actorRole)
            _isMutating.value = false
            result.onSuccess {
                _pendingExcelQrQueueIds.value = _pendingExcelQrQueueIds.value - order.id
                _statusMessage.value = "تمت مطابقة QR للطلب ${order.trackingCode} (${order.customerName})"
                onVerified()
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "تعذر توثيق رمز QR"
            }
        }
    }

    fun updateOrderFinancials(
        order: DeliveryOrder,
        codAmount: Double,
        deliveryFee: Double,
        pickupCommission: Double,
        driverCommission: Double
    ) {
        val ws = currentWorkspace() ?: return
        runMutation("تم تحديث القيم والعمولات للطلب ${order.trackingCode}") {
            repository.updateOrderFinancials(ws, order, codAmount, deliveryFee, pickupCommission, driverCommission)
        }
    }

    fun updatePricingSettings(
        commissionMode: CommissionMode,
        defaultDeliveryFee: Double,
        defaultPickupCommission: Double,
        defaultDriverCommission: Double,
        pickupRatePercent: Double,
        deliveryRatePercent: Double
    ) {
        val ws = currentWorkspace() ?: return
        runMutation("تم حفظ إعدادات العمولات والأسعار بنجاح") {
            adminRepository.updatePricingSettings(
                workspaceId = ws.workspaceId,
                commissionMode = commissionMode,
                defaultDeliveryFee = defaultDeliveryFee,
                defaultPickupCommission = defaultPickupCommission,
                defaultDriverCommission = defaultDriverCommission,
                pickupRatePercent = pickupRatePercent,
                deliveryRatePercent = deliveryRatePercent
            )
        }
    }

    fun upsertMember(
        memberEmail: String,
        displayName: String,
        phone: String,
        role: UserRole,
        permissions: List<String>,
        assignedGovernorate: String?,
        active: Boolean
    ) {
        val ws = currentWorkspace() ?: return
        runMutation("تم حفظ صلاحيات المستخدم $displayName") {
            adminRepository.upsertWorkspaceMember(
                workspace = ws,
                memberEmail = memberEmail,
                displayName = displayName,
                phone = phone,
                role = role,
                permissions = permissions,
                assignedGovernorate = assignedGovernorate,
                active = active
            )
        }
    }

    fun removeMember(memberEmail: String) {
        val ws = currentWorkspace() ?: return
        runMutation("تم سحب صلاحية المستخدم $memberEmail") {
            adminRepository.removeWorkspaceMember(ws, memberEmail)
        }
    }

    fun approveJoinRequest(
        request: JoinRequest,
        role: UserRole,
        permissions: List<String>,
        assignedGovernorate: String?
    ) {
        val ws = currentWorkspace() ?: return
        runMutation("تم قبول ${request.displayName} ومنحه الصلاحيات") {
            adminRepository.approveJoinRequest(ws, request, role, permissions, assignedGovernorate)
        }
    }

    fun rejectJoinRequest(requestId: String) {
        val ws = currentWorkspace() ?: return
        runMutation("تم رفض طلب الانضمام") {
            adminRepository.rejectJoinRequest(ws.workspaceId, requestId)
        }
    }

    fun assignPickupDriver(order: DeliveryOrder, driver: Driver) {
        val ws = currentWorkspace() ?: return
        runMutation("تم تعيين سائق الاستلام ${driver.name}") {
            repository.assignPickupDriver(ws, order, driver)
        }
    }

    fun markPickedUpFromMerchant(order: DeliveryOrder, driver: Driver?) {
        val ws = currentWorkspace() ?: return
        runMutation("تم استلام الطرد من التاجر وهو في الطريق للمستودع") {
            repository.markPickedUpFromMerchant(ws, order, driver)
        }
    }

    fun deliverToWarehouse(order: DeliveryOrder, warehouse: WarehouseHub, pickupDriver: Driver?) {
        val ws = currentWorkspace() ?: return
        runMutation("تم تسليم الطرد إلى ${warehouse.name} بنجاح") {
            repository.deliverToWarehouse(ws, order, warehouse, pickupDriver)
        }
    }

    fun sortOrderByZone(order: DeliveryOrder, warehouse: WarehouseHub?) {
        val ws = currentWorkspace() ?: return
        runMutation("تم فرز الطرد لمحافظة ${order.governorate} - ${order.region}") {
            repository.sortOrderByZone(ws, order, warehouse)
        }
    }

    fun assignDeliveryDriver(order: DeliveryOrder, driver: Driver) {
        val ws = currentWorkspace() ?: return
        runMutation("تم توزيع الطرد على سائق المنطقة ${driver.name}") {
            repository.assignDeliveryDriver(ws, order, driver)
        }
    }

    fun markOutForDelivery(order: DeliveryOrder, driver: Driver?) {
        val ws = currentWorkspace() ?: return
        runMutation("الطرد الآن في الطريق إلى العميل ${order.customerName}") {
            repository.markOutForDelivery(ws, order, driver)
        }
    }

    fun markDeliveredToCustomer(order: DeliveryOrder, driver: Driver?, warehouse: WarehouseHub?) {
        val ws = currentWorkspace() ?: return
        runMutation("تم تسليم الطرد للعميل وتحديث السجل المالي") {
            repository.markDeliveredToCustomer(ws, order, driver, warehouse)
        }
    }

    fun markOrderReturned(order: DeliveryOrder, driver: Driver?, reason: String) {
        val ws = currentWorkspace() ?: return
        runMutation("تم تسجيل الطرد كمرتجع") {
            repository.markOrderReturned(ws, order, driver, reason)
        }
    }

    fun cancelOrder(order: DeliveryOrder, reason: String) {
        val ws = currentWorkspace() ?: return
        runMutation("تم إلغاء الطلب") {
            repository.cancelOrder(ws, order, reason)
        }
    }

    fun updateLiveLocation(order: DeliveryOrder?, driver: Driver?, lat: Double, lng: Double) {
        val ws = currentWorkspace() ?: return
        runMutation("تم تحديث الموقع الحي على الخريطة") {
            repository.updateLiveLocation(ws, order, driver, lat, lng)
        }
    }

    fun createDriver(
        name: String,
        phone: String,
        driverType: DriverRoleType,
        governorate: String,
        assignedZone: String,
        vehicleType: VehicleType,
        vehiclePlate: String,
        lat: Double,
        lng: Double
    ) {
        val ws = currentWorkspace() ?: return
        runMutation("تمت إضافة السائق $name") {
            repository.createDriver(ws, name, phone, driverType, governorate, assignedZone, vehicleType, vehiclePlate, lat, lng)
        }
    }

    fun updateDriverStatus(driverId: String, status: DriverStatus) {
        val ws = currentWorkspace() ?: return
        runMutation("تم تحديث حالة السائق إلى ${status.titleAr}") {
            repository.updateDriverStatus(ws.workspaceId, driverId, status)
        }
    }

    fun createWarehouse(
        name: String,
        governorate: String,
        address: String,
        supervisorName: String,
        capacity: Long,
        lat: Double,
        lng: Double
    ) {
        val ws = currentWorkspace() ?: return
        runMutation("تم إنشاء المستودع $name") {
            repository.createWarehouse(ws, name, governorate, address, supervisorName, capacity, lat, lng)
        }
    }

    fun settleMerchantOrder(order: DeliveryOrder) {
        val ws = currentWorkspace() ?: return
        runMutation("تمت تسوية مستحقات التاجر للطلب ${order.trackingCode}") {
            repository.settleMerchantOrder(ws, order)
        }
    }

    fun settleTransaction(transactionId: String) {
        val ws = currentWorkspace() ?: return
        runMutation("تمت تسوية القيد المالي") {
            repository.settleTransaction(ws.workspaceId, transactionId)
        }
    }

    fun addCustomFinancialEntry(
        type: TransactionType,
        customCategory: String,
        direction: TransactionDirection,
        partyName: String,
        description: String,
        amount: Double,
        status: TransactionStatus
    ) {
        val ws = currentWorkspace() ?: return
        runMutation("تم تسجيل القيد المالي بنجاح") {
            repository.addCustomFinancialEntry(ws, type, customCategory, direction, partyName, description, amount, status)
        }
    }

    fun deleteCustomTransaction(transactionId: String) {
        val ws = currentWorkspace() ?: return
        runMutation("تم حذف القيد المالي") {
            repository.deleteCustomTransaction(ws.workspaceId, transactionId)
        }
    }

    private fun runMutation(successMessage: String, block: suspend () -> Result<Unit>) {
        viewModelScope.launch {
            _isMutating.value = true
            val result = block()
            _isMutating.value = false
            result.onSuccess {
                _statusMessage.value = successMessage
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "تعذر تنفيذ العملية"
            }
        }
    }

    private fun computeMetrics(
        orders: List<DeliveryOrder>,
        drivers: List<Driver>,
        warehouses: List<WarehouseHub>,
        transactions: List<FinancialTransaction>
    ): DashboardMetrics {
        val awaitingPickup = orders.count {
            it.statusEnum() == OrderStatus.CREATED || it.statusEnum() == OrderStatus.PICKUP_ASSIGNED
        }
        val inTransitToWarehouse = orders.count { it.statusEnum() == OrderStatus.PICKED_UP_FROM_MERCHANT }
        val atWarehouseSorting = orders.count {
            it.statusEnum() == OrderStatus.AT_WAREHOUSE || it.statusEnum() == OrderStatus.SORTED_BY_ZONE
        }
        val outForDelivery = orders.count {
            it.statusEnum() == OrderStatus.DELIVERY_ASSIGNED || it.statusEnum() == OrderStatus.OUT_FOR_DELIVERY
        }
        val delivered = orders.count { it.statusEnum() == OrderStatus.DELIVERED }
        val returnedOrCancelled = orders.count {
            it.statusEnum() == OrderStatus.RETURNED || it.statusEnum() == OrderStatus.CANCELLED
        }

        val codCollected = transactions
            .filter { it.typeEnum() == TransactionType.COD_COLLECTION }
            .sumOf { it.amount }
        val deliveryRevenue = transactions
            .filter { it.typeEnum() == TransactionType.DELIVERY_REVENUE }
            .sumOf { it.amount }
        val driverCommissions = transactions
            .filter { it.typeEnum() == TransactionType.DRIVER_PAYOUT }
            .sumOf { it.amount }
        val operatingExpenses = transactions
            .filter { it.typeEnum() == TransactionType.OPERATING_EXPENSE }
            .sumOf { it.amount }
        val customInflow = transactions
            .filter { it.typeEnum() == TransactionType.CUSTOM_ENTRY && it.directionEnum() == TransactionDirection.INFLOW }
            .sumOf { it.amount }
        val customOutflow = transactions
            .filter { it.typeEnum() == TransactionType.CUSTOM_ENTRY && it.directionEnum() == TransactionDirection.OUTFLOW }
            .sumOf { it.amount }
        val settledMerchantPayouts = transactions
            .filter { it.typeEnum() == TransactionType.MERCHANT_PAYOUT && it.directionEnum() == TransactionDirection.OUTFLOW }
            .sumOf { it.amount }

        val pendingMerchantPayouts = orders
            .filter { it.statusEnum() == OrderStatus.DELIVERED && !it.merchantSettled }
            .sumOf { it.netMerchantPayout() }

        val govBreakdown = orders.groupingBy { it.governorate.ifBlank { "غير محدد" } }.eachCount()

        return DashboardMetrics(
            totalOrders = orders.size,
            awaitingPickup = awaitingPickup,
            inTransitToWarehouse = inTransitToWarehouse,
            atWarehouseSorting = atWarehouseSorting,
            outForCustomerDelivery = outForDelivery,
            deliveredCount = delivered,
            returnedOrCancelled = returnedOrCancelled,
            totalCodCollected = codCollected,
            totalDeliveryRevenue = deliveryRevenue,
            totalDriverCommissions = driverCommissions,
            totalOperatingExpenses = operatingExpenses,
            customInflowTotal = customInflow,
            customOutflowTotal = customOutflow,
            pendingMerchantPayouts = pendingMerchantPayouts,
            settledMerchantPayouts = settledMerchantPayouts,
            netCompanyProfit = (deliveryRevenue + customInflow) - (driverCommissions + operatingExpenses + customOutflow),
            availableDrivers = drivers.count { it.statusEnum() == DriverStatus.AVAILABLE },
            onRouteDrivers = drivers.count { it.statusEnum() == DriverStatus.ON_ROUTE },
            totalDrivers = drivers.size,
            totalWarehouseCapacity = warehouses.sumOf { it.capacity },
            totalWarehouseOccupancy = warehouses.sumOf { it.currentParcels },
            ordersByGovernorate = govBreakdown,
            unverifiedQrOrdersCount = orders.count { !it.qrVerified }
        )
    }

    private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

    private companion object {
        const val TAG = "LogisticsVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
