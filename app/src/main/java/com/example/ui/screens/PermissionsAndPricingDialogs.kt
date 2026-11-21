package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import com.example.data.model.JoinRequest
import com.example.data.model.LogisticsGeoPresets
import com.example.data.model.UserRole
import com.example.data.model.Workspace
import com.example.data.model.WorkspaceMember
import com.example.ui.theme.AlertRose
import com.example.ui.theme.DeliveredEmerald
import com.example.ui.theme.ExpressAmber
import com.example.ui.theme.TelemetryCyan
import com.example.ui.theme.WarehouseViolet

@Composable
fun PricingSettingsDialog(
    workspace: Workspace,
    onSave: (
        mode: CommissionMode,
        defaultFee: Double,
        defaultPickupComm: Double,
        defaultDriverComm: Double,
        pickupPercent: Double,
        deliveryPercent: Double
    ) -> Unit,
    onDismiss: () -> Unit
) {
    var mode by remember { mutableStateOf(workspace.commissionModeEnum()) }
    var feeText by remember { mutableStateOf(workspace.defaultDeliveryFee.toString()) }
    var pickupCommText by remember { mutableStateOf(workspace.defaultPickupCommission.toString()) }
    var driverCommText by remember { mutableStateOf(workspace.defaultDriverCommission.toString()) }
    var pickupPctText by remember { mutableStateOf(workspace.pickupRatePercent.toString()) }
    var driverPctText by remember { mutableStateOf(workspace.deliveryRatePercent.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Tune, contentDescription = null, tint = ExpressAmber)
                Spacer(Modifier.width(8.dp))
                Text("تخصيص العمولات والقيم", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "حدد طريقة احتساب عمولات السائقين والقيم الافتراضية، مع إمكانية تعديلها يدوياً لكل طلب:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CommissionMode.entries.forEach { m ->
                        FilterChip(
                            selected = mode == m,
                            onClick = { mode = m },
                            label = { Text(m.titleAr, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                OutlinedTextField(
                    value = feeText,
                    onValueChange = { feeText = it },
                    label = { Text("رسوم التوصيل الافتراضية (د.أ)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (mode == CommissionMode.FIXED) {
                    OutlinedTextField(
                        value = pickupCommText,
                        onValueChange = { pickupCommText = it },
                        label = { Text("عمولة سائق الاستلام م1 (د.أ)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = driverCommText,
                        onValueChange = { driverCommText = it },
                        label = { Text("عمولة سائق التوصيل م2 (د.أ)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    OutlinedTextField(
                        value = pickupPctText,
                        onValueChange = { pickupPctText = it },
                        label = { Text("نسبة عمولة سائق الاستلام م1 (%)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = driverPctText,
                        onValueChange = { driverPctText = it },
                        label = { Text("نسبة عمولة سائق التوصيل م2 (%)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        mode,
                        feeText.toDoubleOrNull() ?: workspace.defaultDeliveryFee,
                        pickupCommText.toDoubleOrNull() ?: workspace.defaultPickupCommission,
                        driverCommText.toDoubleOrNull() ?: workspace.defaultDriverCommission,
                        pickupPctText.toDoubleOrNull() ?: workspace.pickupRatePercent,
                        driverPctText.toDoubleOrNull() ?: workspace.deliveryRatePercent
                    )
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = ExpressAmber)
            ) {
                Text("حفظ الإعدادات")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@Composable
fun PermissionsManagementDialog(
    workspace: Workspace,
    members: List<WorkspaceMember>,
    joinRequests: List<JoinRequest>,
    onUpsertMember: (String, String, String, UserRole, List<String>, String?, Boolean) -> Unit,
    onRemoveMember: (String) -> Unit,
    onApproveRequest: (JoinRequest, UserRole, List<String>, String?) -> Unit,
    onRejectRequest: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var editingMember by remember { mutableStateOf<WorkspaceMember?>(null) }
    var showAddMember by remember { mutableStateOf(false) }
    var approvingRequest by remember { mutableStateOf<JoinRequest?>(null) }

    val pendingRequests = joinRequests.filter { it.status == "PENDING" }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, tint = ExpressAmber)
                Spacer(Modifier.width(8.dp))
                Text("إدارة صلاحيات المستخدمين", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "تحدد الإدارة من هنا دور وصلاحيات كل مستخدم بالبريد الإلكتروني (التاجر، المستودع، السائق، المحاسب، الإدارة).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Button(
                    onClick = { showAddMember = true },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_member_permission_button")
                ) {
                    Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("إضافة / منح صلاحية لمستخدم جديد")
                }

                if (pendingRequests.isNotEmpty()) {
                    HorizontalDivider()
                    Text(
                        text = "طلبات انضمام بانتظار موافقة الإدارة (${pendingRequests.size})",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = ExpressAmber
                    )
                    pendingRequests.forEach { req ->
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = ExpressAmber.copy(alpha = 0.10f))
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(req.displayName, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                                Text(req.requesterEmail, style = MaterialTheme.typography.bodySmall)
                                Text(
                                    text = "الدور المطلوب: ${req.requestedRoleEnum().titleAr} ${if (req.note.isNotBlank()) "• ${req.note}" else ""}",
                                    style = MaterialTheme.typography.labelSmall
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { approvingRequest = req },
                                        colors = ButtonDefaults.buttonColors(containerColor = DeliveredEmerald),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("قبول وتحديد الصلاحيات", style = MaterialTheme.typography.labelSmall)
                                    }
                                    OutlinedButton(
                                        onClick = { onRejectRequest(req.id) },
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = AlertRose)
                                    ) {
                                        Text("رفض", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider()
                Text(
                    text = "المستخدمون المصرّح لهم (${members.size})",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                members.forEach { member ->
                    val isOwner = member.memberEmail.equals(workspace.ownerEmail, ignoreCase = true)
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = member.displayName + if (!member.active) " (معطّل)" else "",
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(member.memberEmail, style = MaterialTheme.typography.labelSmall)
                                Text(
                                    text = "${member.roleEnum().titleAr} • ${member.permissions.size} صلاحية" +
                                        (member.assignedGovernorate?.let { " • $it" } ?: ""),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TelemetryCyan
                                )
                            }
                            IconButton(onClick = { editingMember = member }) {
                                Icon(Icons.Rounded.Edit, contentDescription = "تعديل الصلاحيات", tint = ExpressAmber)
                            }
                            if (!isOwner) {
                                IconButton(onClick = { onRemoveMember(member.memberEmail) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "إزالة المستخدم", tint = AlertRose)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("إغلاق") }
        }
    )

    if (showAddMember || editingMember != null) {
        EditMemberPermissionsDialog(
            initialMember = editingMember,
            initialEmail = editingMember?.memberEmail ?: "",
            initialName = editingMember?.displayName ?: "",
            initialPhone = editingMember?.phone ?: "",
            initialRole = editingMember?.roleEnum() ?: UserRole.MERCHANT,
            initialPermissions = editingMember?.permissions ?: AppPermission.defaultsForRole(UserRole.MERCHANT),
            initialGovernorate = editingMember?.assignedGovernorate,
            initialActive = editingMember?.active ?: true,
            title = if (editingMember != null) "تعديل صلاحيات المستخدم" else "إضافة مستخدم ومنحه الصلاحيات",
            onSave = { email, name, phone, role, perms, gov, active ->
                onUpsertMember(email, name, phone, role, perms, gov, active)
                showAddMember = false
                editingMember = null
            },
            onDismiss = {
                showAddMember = false
                editingMember = null
            }
        )
    }

    approvingRequest?.let { req ->
        EditMemberPermissionsDialog(
            initialMember = null,
            initialEmail = req.requesterEmail,
            initialName = req.displayName,
            initialPhone = "0790000000",
            initialRole = req.requestedRoleEnum(),
            initialPermissions = AppPermission.defaultsForRole(req.requestedRoleEnum()),
            initialGovernorate = null,
            initialActive = true,
            title = "قبول وتحديد صلاحيات ${req.displayName}",
            onSave = { _, _, _, role, perms, gov, _ ->
                onApproveRequest(req, role, perms, gov)
                approvingRequest = null
            },
            onDismiss = { approvingRequest = null }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditMemberPermissionsDialog(
    initialMember: WorkspaceMember?,
    initialEmail: String,
    initialName: String,
    initialPhone: String,
    initialRole: UserRole,
    initialPermissions: List<String>,
    initialGovernorate: String?,
    initialActive: Boolean,
    title: String,
    onSave: (String, String, String, UserRole, List<String>, String?, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var email by remember { mutableStateOf(initialEmail) }
    var name by remember { mutableStateOf(initialName) }
    var phone by remember { mutableStateOf(initialPhone) }
    var role by remember { mutableStateOf(initialRole) }
    var selectedPerms by remember { mutableStateOf(initialPermissions.toSet()) }
    var governorate by remember { mutableStateOf(initialGovernorate ?: "") }
    var active by remember { mutableStateOf(initialActive) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    enabled = initialMember == null && initialEmail.isBlank(),
                    label = { Text("بريد Google للمستخدم") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("الاسم") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("رقم الهاتف") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth()
                )
                Text("الدور الوظيفي:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    UserRole.entries.forEach { r ->
                        FilterChip(
                            selected = role == r,
                            onClick = {
                                role = r
                                selectedPerms = AppPermission.defaultsForRole(r).toSet()
                            },
                            label = { Text(r.titleAr, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                Text("الصلاحيات الدقيقة (تحددها الإدارة):", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    AppPermission.entries.forEach { perm ->
                        val checked = perm.name in selectedPerms
                        FilterChip(
                            selected = checked,
                            onClick = {
                                selectedPerms = if (checked) selectedPerms - perm.name else selectedPerms + perm.name
                            },
                            label = { Text(perm.titleAr, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                Text("المحافظة المخصصة (اختياري):", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = governorate.isBlank(),
                        onClick = { governorate = "" },
                        label = { Text("كل المحافظات") }
                    )
                    LogisticsGeoPresets.governorates.keys.forEach { gov ->
                        FilterChip(
                            selected = governorate == gov,
                            onClick = { governorate = gov },
                            label = { Text(gov) }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("حساب نشط", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = active, onCheckedChange = { active = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        email.trim().lowercase(),
                        name.trim(),
                        phone.trim(),
                        role,
                        selectedPerms.toList(),
                        governorate.ifBlank { null },
                        active
                    )
                },
                enabled = email.trim().contains("@") && name.isNotBlank()
            ) {
                Text("حفظ الصلاحيات")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@Composable
fun PendingAccessScreen(
    userEmail: String,
    displayName: String,
    pendingRequest: JoinRequest?,
    isMutating: Boolean,
    onSubmitJoinRequest: (UserRole, String) -> Unit,
    onCreateOwnWorkspace: (String) -> Unit,
    onRefreshSession: () -> Unit,
    modifier: Modifier = Modifier
) {
    var requestedRole by remember { mutableStateOf(UserRole.MERCHANT) }
    var note by remember { mutableStateOf("") }
    var companyName by remember { mutableStateOf("MS Delivery") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.HourglassTop, contentDescription = null, tint = ExpressAmber)
                    Spacer(Modifier.width(8.dp))
                    Text("بانتظار تحديد الصلاحيات من الإدارة", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Text(
                    text = "مرحباً $displayName ($userEmail). في MS Delivery يتم منح الصلاحيات من قسم الإدارة فقط.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (pendingRequest != null) {
                    Surface(
                        color = if (pendingRequest.status == "REJECTED") AlertRose.copy(alpha = 0.12f) else DeliveredEmerald.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = DeliveredEmerald, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = when (pendingRequest.status) {
                                        "APPROVED" -> "تمت الموافقة! اضغط تحديث الدخول"
                                        "REJECTED" -> "تم رفض الطلب السابق"
                                        else -> "طلبك قيد مراجعة الإدارة (${pendingRequest.requestedRoleEnum().titleAr})"
                                    },
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                            if (pendingRequest.note.isNotBlank()) {
                                Text(pendingRequest.note, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }

                OutlinedButton(
                    onClick = onRefreshSession,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("تحديث والتحقق من الصلاحيات الممنوحة")
                }
            }
        }

        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("إرسال طلب صلاحية لإدارة MS Delivery", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(UserRole.MERCHANT, UserRole.WAREHOUSE, UserRole.DRIVER, UserRole.ACCOUNTANT).forEach { r ->
                        FilterChip(
                            selected = requestedRole == r,
                            onClick = { requestedRole = r },
                            label = { Text(r.titleAr, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("ملاحظة للإدارة (مثال: اسم المتجر أو المنطقة بالأردن)") },
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = { onSubmitJoinRequest(requestedRole, note) },
                    enabled = !isMutating,
                    colors = ButtonDefaults.buttonColors(containerColor = ExpressAmber),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("إرسال طلب الصلاحية")
                }
            }
        }

        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Business, contentDescription = null, tint = WarehouseViolet)
                    Spacer(Modifier.width(8.dp))
                    Text("أو إنشاء مساحة عمل مستقلة كمدير", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
                OutlinedTextField(
                    value = companyName,
                    onValueChange = { companyName = it },
                    label = { Text("اسم الشركة / الفرع") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = { onCreateOwnWorkspace(companyName) },
                    enabled = !isMutating && companyName.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("فتح لوحة إدارة مستقلة")
                }
            }
        }
    }
}
