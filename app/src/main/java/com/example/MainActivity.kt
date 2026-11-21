package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Warehouse
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.model.AppPermission
import com.example.data.model.UserRole
import com.example.data.repository.LogisticsRepository
import com.example.data.repository.WorkspaceAdminRepository
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOut
import com.example.ui.components.ExcelQrVerificationQueueDialog
import com.example.ui.screens.AccountantScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DriverScreen
import com.example.ui.screens.LiveMapTrackingScreen
import com.example.ui.screens.MerchantScreen
import com.example.ui.screens.OrderDetailTrackingOverlay
import com.example.ui.screens.PendingAccessScreen
import com.example.ui.screens.WarehouseScreen
import com.example.ui.theme.ExpressAmber
import com.example.ui.theme.MasarExpressTheme
import com.example.ui.viewmodel.AppDestination
import com.example.ui.viewmodel.LogisticsViewModel
import com.example.ui.viewmodel.SessionAccessState
import com.example.ui.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MasarExpressTheme {
                AppContent()
            }
        }
    }
}

@Composable
fun AppContent() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
        )
    } else {
        val uid = user.uid
        key(uid) {
            MainWorkspaceScreen(
                currentUser = user,
                onSignOut = {
                    signOut(
                        credentialManager = credentialManager,
                        scope = scope,
                        onSignOutComplete = { currentUser = null }
                    )
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainWorkspaceScreen(
    currentUser: FirebaseUser,
    onSignOut: () -> Unit
) {
    val uid = currentUser.uid
    val viewModel: LogisticsViewModel = viewModel(
        key = uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                LogisticsViewModel(
                    repository = LogisticsRepository(db),
                    adminRepository = WorkspaceAdminRepository(db),
                    currentUserId = uid
                )
            }
        }
    )

    LaunchedEffect(uid) {
        viewModel.resolveSession(currentUser)
    }

    val sessionAccess by viewModel.sessionAccess.collectAsStateWithLifecycle()
    val workspaceState by viewModel.workspaceState.collectAsStateWithLifecycle()
    val selectedDestination by viewModel.selectedDestination.collectAsStateWithLifecycle()
    val selectedOrderId by viewModel.selectedOrderId.collectAsStateWithLifecycle()
    val pendingExcelQrQueueIds by viewModel.pendingExcelQrQueueIds.collectAsStateWithLifecycle()
    val timelineState by viewModel.selectedOrderTimeline.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val isMutating by viewModel.isMutating.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var focusedMapOrderId by remember { mutableStateOf<String?>(null) }
    var showRoleMenu by remember { mutableStateOf(false) }

    LaunchedEffect(statusMessage) {
        statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    val activeData = (workspaceState as? UiState.Success)?.data
    val allNavItems = remember {
        listOf(
            AppDestination.DASHBOARD to Icons.Rounded.Dashboard,
            AppDestination.MERCHANT to Icons.Rounded.Storefront,
            AppDestination.WAREHOUSE to Icons.Rounded.Warehouse,
            AppDestination.DRIVER to Icons.Rounded.LocalShipping,
            AppDestination.ACCOUNTANT to Icons.Rounded.AccountBalanceWallet,
            AppDestination.LIVE_MAP to Icons.Rounded.Map
        )
    }
    val visibleNavItems = remember(activeData) {
        val allowed = activeData?.allowedDestinations()?.toSet() ?: emptySet()
        allNavItems.filter { it.first in allowed }
    }

    if (activeData != null && visibleNavItems.isNotEmpty() && selectedDestination != visibleNavItems.first().first && selectedOrderId == null) {
        BackHandler { viewModel.navigateTo(visibleNavItems.first().first) }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideScreen = maxWidth >= 700.dp

        Scaffold(
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                TopAppBar(
                    windowInsets = WindowInsets.statusBars,
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    title = {
                        Column {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = when (sessionAccess) {
                                    is SessionAccessState.Active -> {
                                        val roleTitle = activeData?.effectiveRole()?.titleAr ?: selectedDestination.labelAr
                                        "${selectedDestination.labelAr} • $roleTitle"
                                    }
                                    is SessionAccessState.NeedsAccess -> "بانتظار الصلاحيات"
                                    else -> "الأردن"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = ExpressAmber
                            )
                        }
                    },
                    actions = {
                        if (activeData?.isWorkspaceAdmin == true) {
                            Box {
                                IconButton(
                                    onClick = { showRoleMenu = true },
                                    modifier = Modifier.testTag("role_switcher_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.SwapHoriz,
                                        contentDescription = "تبديل واجهة الدور"
                                    )
                                }
                                DropdownMenu(
                                    expanded = showRoleMenu,
                                    onDismissRequest = { showRoleMenu = false }
                                ) {
                                    UserRole.entries.forEach { role ->
                                        DropdownMenuItem(
                                            text = {
                                                Column {
                                                    Text(role.titleAr, fontWeight = FontWeight.Bold)
                                                    Text(role.subtitleAr, style = MaterialTheme.typography.labelSmall)
                                                }
                                            },
                                            onClick = {
                                                showRoleMenu = false
                                                viewModel.switchRole(role)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                        IconButton(
                            onClick = onSignOut,
                            modifier = Modifier.testTag("sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Logout,
                                contentDescription = "تسجيل الخروج"
                            )
                        }
                    }
                )
            },
            bottomBar = {
                if (!isWideScreen && sessionAccess is SessionAccessState.Active && visibleNavItems.isNotEmpty()) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        visibleNavItems.forEach { (dest, icon) ->
                            NavigationBarItem(
                                selected = selectedDestination == dest,
                                onClick = { viewModel.navigateTo(dest) },
                                icon = {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = dest.labelAr
                                    )
                                },
                                label = {
                                    Text(
                                        text = dest.labelAr,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1
                                    )
                                },
                                modifier = Modifier.testTag("nav_${dest.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isWideScreen && sessionAccess is SessionAccessState.Active && visibleNavItems.isNotEmpty()) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        Spacer(Modifier.height(8.dp))
                        visibleNavItems.forEach { (dest, icon) ->
                            NavigationRailItem(
                                selected = selectedDestination == dest,
                                onClick = { viewModel.navigateTo(dest) },
                                icon = { Icon(icon, contentDescription = dest.labelAr) },
                                label = { Text(dest.labelAr, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(
                        modifier = Modifier
                            .widthIn(max = 960.dp)
                            .fillMaxSize()
                    ) {
                        when (val access = sessionAccess) {
                            is SessionAccessState.Loading -> {
                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.Center,
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    CircularProgressIndicator(color = ExpressAmber)
                                    Spacer(Modifier.height(12.dp))
                                    Text("جاري التحقق من صلاحيات المستخدم...")
                                }
                            }
                            is SessionAccessState.Error -> {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(24.dp),
                                    verticalArrangement = Arrangement.Center,
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.errorContainer,
                                        shape = RoundedCornerShape(16.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(16.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                Icons.Rounded.ErrorOutline,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                            Spacer(Modifier.width(10.dp))
                                            Text(
                                                text = access.message,
                                                color = MaterialTheme.colorScheme.onErrorContainer
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(12.dp))
                                    Button(onClick = { viewModel.resolveSession(currentUser) }) {
                                        Text("إعادة المحاولة")
                                    }
                                }
                            }
                            is SessionAccessState.NeedsAccess -> {
                                PendingAccessScreen(
                                    userEmail = access.userEmail,
                                    displayName = access.displayName,
                                    pendingRequest = access.pendingRequest,
                                    isMutating = isMutating,
                                    onSubmitJoinRequest = { role, note ->
                                        viewModel.submitJoinRequest(role, note)
                                    },
                                    onCreateOwnWorkspace = { companyName ->
                                        viewModel.createOwnWorkspace(companyName, currentUser)
                                    },
                                    onRefreshSession = {
                                        viewModel.resolveSession(currentUser)
                                    }
                                )
                            }
                            is SessionAccessState.Active -> {
                                when (val state = workspaceState) {
                                    is UiState.Loading -> {
                                        Column(
                                            modifier = Modifier.fillMaxSize(),
                                            verticalArrangement = Arrangement.Center,
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            CircularProgressIndicator(color = ExpressAmber)
                                            Spacer(Modifier.height(12.dp))
                                            Text("جاري مزامنة بيانات MS Delivery...")
                                        }
                                    }
                                    is UiState.Error -> {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(24.dp),
                                            verticalArrangement = Arrangement.Center,
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Surface(
                                                color = MaterialTheme.colorScheme.errorContainer,
                                                shape = RoundedCornerShape(16.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(16.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Icon(
                                                        Icons.Rounded.ErrorOutline,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.error
                                                    )
                                                    Spacer(Modifier.width(10.dp))
                                                    Text(
                                                        text = state.message,
                                                        color = MaterialTheme.colorScheme.onErrorContainer
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    is UiState.Success -> {
                                        val data = state.data
                                        when (selectedDestination) {
                                            AppDestination.DASHBOARD -> DashboardScreen(
                                                data = data,
                                                onSelectOrder = { viewModel.selectOrderForDetails(it.id) },
                                                onNavigate = { viewModel.navigateTo(it) },
                                                onSwitchRole = { viewModel.switchRole(it) },
                                                onAssignPickupDriver = { ord, drv -> viewModel.assignPickupDriver(ord, drv) },
                                                onAssignDeliveryDriver = { ord, drv -> viewModel.assignDeliveryDriver(ord, drv) },
                                                onCreateDriver = { name, phone, type, gov, zone, veh, plate, lat, lng ->
                                                    viewModel.createDriver(name, phone, type, gov, zone, veh, plate, lat, lng)
                                                },
                                                onUpdatePricingSettings = { mode, fee, pComm, dComm, pPct, dPct ->
                                                    viewModel.updatePricingSettings(mode, fee, pComm, dComm, pPct, dPct)
                                                },
                                                onUpsertMember = { email, name, phone, role, perms, gov, active ->
                                                    viewModel.upsertMember(email, name, phone, role, perms, gov, active)
                                                },
                                                onRemoveMember = { email -> viewModel.removeMember(email) },
                                                onApproveJoinRequest = { req, role, perms, gov ->
                                                    viewModel.approveJoinRequest(req, role, perms, gov)
                                                },
                                                onRejectJoinRequest = { reqId -> viewModel.rejectJoinRequest(reqId) }
                                            )
                                            AppDestination.MERCHANT -> MerchantScreen(
                                                data = data,
                                                isMutating = isMutating,
                                                onSelectOrder = { viewModel.selectOrderForDetails(it.id) },
                                                onImportExcelOrders = { drafts, onImported ->
                                                    viewModel.importExcelOrders(drafts, onImported)
                                                },
                                                onOpenQrQueue = { ids -> viewModel.openExcelQrQueueForOrders(ids) },
                                                onCreateOrder = { mName, mPhone, cName, cPhone, gov, reg, addr, details, w, cod, fee, pComm, dComm, pLat, pLng, dLat, dLng, notes, done ->
                                                    viewModel.createOrder(
                                                        mName, mPhone, cName, cPhone, gov, reg, addr, details, w, cod, fee,
                                                        pComm, dComm, pLat, pLng, dLat, dLng, notes
                                                    ) { done() }
                                                }
                                            )
                                            AppDestination.WAREHOUSE -> WarehouseScreen(
                                                data = data,
                                                onSelectOrder = { viewModel.selectOrderForDetails(it.id) },
                                                onVerifyOrderQr = { ord -> viewModel.verifyOrderQr(ord, "WAREHOUSE") },
                                                onCreateWarehouse = { name, gov, addr, sup, cap, lat, lng ->
                                                    viewModel.createWarehouse(name, gov, addr, sup, cap, lat, lng)
                                                },
                                                onReceiveAtWarehouse = { ord, wh, drv ->
                                                    viewModel.deliverToWarehouse(ord, wh, drv)
                                                },
                                                onSortOrderByZone = { ord, wh ->
                                                    viewModel.sortOrderByZone(ord, wh)
                                                },
                                                onAssignDeliveryDriver = { ord, drv ->
                                                    viewModel.assignDeliveryDriver(ord, drv)
                                                }
                                            )
                                            AppDestination.DRIVER -> DriverScreen(
                                                data = data,
                                                onSelectOrder = { viewModel.selectOrderForDetails(it.id) },
                                                onVerifyOrderQr = { ord -> viewModel.verifyOrderQr(ord, "DRIVER") },
                                                onMarkPickedUpFromMerchant = { ord, drv ->
                                                    viewModel.markPickedUpFromMerchant(ord, drv)
                                                },
                                                onDeliverToWarehouse = { ord, wh, drv ->
                                                    viewModel.deliverToWarehouse(ord, wh, drv)
                                                },
                                                onMarkOutForDelivery = { ord, drv ->
                                                    viewModel.markOutForDelivery(ord, drv)
                                                },
                                                onMarkDeliveredToCustomer = { ord, drv, wh ->
                                                    viewModel.markDeliveredToCustomer(ord, drv, wh)
                                                },
                                                onMarkOrderReturned = { ord, drv, reason ->
                                                    viewModel.markOrderReturned(ord, drv, reason)
                                                },
                                                onUpdateDriverStatus = { id, st ->
                                                    viewModel.updateDriverStatus(id, st)
                                                },
                                                onAdvanceLocationStep = { ord, drv, lat, lng ->
                                                    viewModel.updateLiveLocation(ord, drv, lat, lng)
                                                }
                                            )
                                            AppDestination.ACCOUNTANT -> AccountantScreen(
                                                data = data,
                                                onSelectOrder = { viewModel.selectOrderForDetails(it.id) },
                                                onSettleMerchantOrder = { viewModel.settleMerchantOrder(it) },
                                                onSettleTransaction = { viewModel.settleTransaction(it) },
                                                onAddCustomFinancialEntry = { type, cat, dir, party, desc, amt, status ->
                                                    viewModel.addCustomFinancialEntry(type, cat, dir, party, desc, amt, status)
                                                },
                                                onDeleteCustomTransaction = { txId ->
                                                    viewModel.deleteCustomTransaction(txId)
                                                },
                                                onUpdatePricingSettings = { mode, fee, pComm, dComm, pPct, dPct ->
                                                    viewModel.updatePricingSettings(mode, fee, pComm, dComm, pPct, dPct)
                                                }
                                            )
                                            AppDestination.LIVE_MAP -> LiveMapTrackingScreen(
                                                data = data,
                                                focusedOrderId = focusedMapOrderId,
                                                onSelectOrder = { viewModel.selectOrderForDetails(it.id) },
                                                onUpdateLiveCoordinates = { ord, drv, lat, lng ->
                                                    viewModel.updateLiveLocation(ord, drv, lat, lng)
                                                }
                                            )
                                        }

                                        // Order detail tracking overlay
                                        val activeDetailOrder = selectedOrderId?.let { id ->
                                            data.orders.firstOrNull { it.id == id }
                                        }
                                        if (activeDetailOrder != null) {
                                            OrderDetailTrackingOverlay(
                                                order = activeDetailOrder,
                                                timelineState = timelineState,
                                                canEditPricing = data.hasPermission(AppPermission.EDIT_PRICING),
                                                canScanQr = data.hasPermission(AppPermission.SCAN_QR),
                                                onClose = { viewModel.selectOrderForDetails(null) },
                                                onVerifyQr = { ord ->
                                                    viewModel.verifyOrderQr(ord, data.effectiveRole().name)
                                                },
                                                onUpdateFinancials = { ord, cod, fee, pComm, dComm ->
                                                    viewModel.updateOrderFinancials(ord, cod, fee, pComm, dComm)
                                                },
                                                onOpenOnLiveMap = { ord ->
                                                    focusedMapOrderId = ord.id
                                                    viewModel.selectOrderForDetails(null)
                                                    viewModel.navigateTo(AppDestination.LIVE_MAP)
                                                },
                                                onCancelOrder = { ord ->
                                                    viewModel.cancelOrder(ord, "تم الإلغاء من إدارة العمليات")
                                                }
                                            )
                                        }

                                        // Mandatory Excel QR Verification Queue Dialog
                                        if (pendingExcelQrQueueIds.isNotEmpty()) {
                                            val queueOrders = data.orders.filter { it.id in pendingExcelQrQueueIds }
                                            if (queueOrders.isNotEmpty()) {
                                                ExcelQrVerificationQueueDialog(
                                                    queueOrders = queueOrders,
                                                    onVerifyOrderQr = { ord ->
                                                        viewModel.verifyOrderQr(ord, data.effectiveRole().name)
                                                    },
                                                    onDismiss = { viewModel.dismissExcelQrQueue() }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
