package com.example.data.repository

import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.AppPermission
import com.example.data.model.CommissionMode
import com.example.data.model.JoinRequest
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.data.model.Workspace
import com.example.data.model.WorkspaceMember
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentReference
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

sealed interface SessionResolution {
    data class Active(val workspaceId: String, val userEmail: String) : SessionResolution
    data class NeedsAccess(
        val userEmail: String,
        val displayName: String,
        val pendingRequest: JoinRequest?
    ) : SessionResolution
}

class WorkspaceAdminRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUser(): FirebaseUser =
        auth.currentUser ?: throw IllegalStateException("يجب تسجيل الدخول بحساب Google أولاً")

    private fun userDoc(uid: String) = db.collection("users").document(uid)
    private fun workspaceDoc(wsId: String) = db.collection("workspaces").document(wsId)
    private fun membersCol(wsId: String) = workspaceDoc(wsId).collection("members")
    private fun joinRequestsCol(wsId: String) = workspaceDoc(wsId).collection("joinRequests")

    private fun <T> Flow<T>.wrapErrors(uid: String, path: String): Flow<T> =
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

    fun observeUserProfile(uid: String): Flow<UserProfile?> = flow {
        emitAll(
            userDoc(uid).snapshots()
                .map { it.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .wrapErrors(uid, "users/$uid")
        )
    }

    fun observeWorkspace(wsId: String, uid: String): Flow<Workspace?> = flow {
        emitAll(
            workspaceDoc(wsId).snapshots()
                .map { it.toObject(Workspace::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .wrapErrors(uid, "workspaces/$wsId")
        )
    }

    fun observeMembers(wsId: String, emailLower: String, uid: String): Flow<List<WorkspaceMember>> = flow {
        emitAll(
            membersCol(wsId)
                .whereArrayContains("authorizedEmails", emailLower)
                .snapshots()
                .map { snap ->
                    snap.toObjects(WorkspaceMember::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.displayName }
                }
                .wrapErrors(uid, "workspaces/$wsId/members")
        )
    }

    fun observeJoinRequests(wsId: String, emailLower: String, uid: String): Flow<List<JoinRequest>> = flow {
        emitAll(
            joinRequestsCol(wsId)
                .whereArrayContains("authorizedEmails", emailLower)
                .snapshots()
                .map { snap ->
                    snap.toObjects(JoinRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: Long.MAX_VALUE }
                }
                .wrapErrors(uid, "workspaces/$wsId/joinRequests")
        )
    }

    suspend fun resolveUserSession(user: FirebaseUser): Result<SessionResolution> {
        val uid = user.uid
        val emailLower = (user.email ?: "").trim().lowercase()
        val displayName = (user.displayName?.takeIf { it.isNotBlank() } ?: emailLower.substringBefore("@").ifBlank { "مستخدم" }).take(100)
        return try {
            if (emailLower.isBlank()) {
                return Result.failure(IllegalStateException("البريد الإلكتروني غير متوفر في حساب Google"))
            }

            // 1. Admin bootstrap for primary MS Delivery HQ workspace
            if (emailLower == UserProfile.ADMIN_EMAIL.lowercase()) {
                bootstrapDefaultAdminWorkspace(uid, emailLower, displayName)
                ensureUserProfileDoc(uid, displayName, emailLower, UserProfile.DEFAULT_WORKSPACE_ID)
                return Result.success(SessionResolution.Active(UserProfile.DEFAULT_WORKSPACE_ID, emailLower))
            }

            // 2. Check existing user profile or authorized workspaces via authorizedEmails
            val profileSnap = userDoc(uid).get().await()
            val savedWsId = profileSnap.getString("activeWorkspaceId")

            val matchingWorkspaces = db.collection("workspaces")
                .whereArrayContains("authorizedEmails", emailLower)
                .get()
                .await()
                .toObjects(Workspace::class.java)

            val activeWs = matchingWorkspaces.firstOrNull { it.workspaceId == savedWsId }
                ?: matchingWorkspaces.firstOrNull()

            if (activeWs != null) {
                ensureUserProfileDoc(uid, displayName, emailLower, activeWs.workspaceId)
                // Bind memberUid on the user's membership doc if not bound yet
                val memberRef = membersCol(activeWs.workspaceId).document(emailLower)
                val memberSnap = memberRef.get().await()
                if (memberSnap.exists() && memberSnap.getString("memberUid") != uid) {
                    memberRef.update(
                        mapOf(
                            "memberUid" to uid,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
                return Result.success(SessionResolution.Active(activeWs.workspaceId, emailLower))
            }

            // 3. Not authorized in any workspace yet -> check if user has a pending join request
            ensureUserProfileDoc(uid, displayName, emailLower, UserProfile.DEFAULT_WORKSPACE_ID)
            val reqSnap = joinRequestsCol(UserProfile.DEFAULT_WORKSPACE_ID).document(uid).get().await()
            val existingReq = if (reqSnap.exists()) {
                reqSnap.toObject(JoinRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } else null

            Result.success(SessionResolution.NeedsAccess(emailLower, displayName, existingReq))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "users/$uid")
            Result.failure(e)
        }
    }

    private suspend fun bootstrapDefaultAdminWorkspace(uid: String, emailLower: String, displayName: String) {
        val wsRef = workspaceDoc(UserProfile.DEFAULT_WORKSPACE_ID)
        val wsSnap = wsRef.get().await()
        if (!wsSnap.exists()) {
            wsRef.set(
                mapOf(
                    "workspaceId" to UserProfile.DEFAULT_WORKSPACE_ID,
                    "companyName" to "MS Delivery",
                    "ownerUid" to uid,
                    "ownerEmail" to emailLower,
                    "authorizedEmails" to listOf(emailLower),
                    "commissionMode" to CommissionMode.FIXED.name,
                    "defaultDeliveryFee" to 3.5,
                    "defaultPickupCommission" to 1.0,
                    "defaultDriverCommission" to 2.0,
                    "pickupRatePercent" to 25.0,
                    "deliveryRatePercent" to 45.0,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
        val adminMemberRef = membersCol(UserProfile.DEFAULT_WORKSPACE_ID).document(emailLower)
        if (!adminMemberRef.get().await().exists()) {
            val authEmails = (wsRef.get().await().get("authorizedEmails") as? List<*>)
                ?.filterIsInstance<String>()?.ifEmpty { listOf(emailLower) } ?: listOf(emailLower)
            adminMemberRef.set(
                mapOf(
                    "workspaceId" to UserProfile.DEFAULT_WORKSPACE_ID,
                    "ownerUid" to uid,
                    "authorizedEmails" to authEmails,
                    "memberEmail" to emailLower,
                    "memberUid" to uid,
                    "displayName" to displayName,
                    "phone" to "0790000000",
                    "role" to UserRole.ADMIN.name,
                    "permissions" to AppPermission.allNames(),
                    "active" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    private suspend fun ensureUserProfileDoc(
        uid: String,
        displayName: String,
        emailLower: String,
        activeWorkspaceId: String
    ) {
        val ref = userDoc(uid)
        val snap = ref.get().await()
        if (!snap.exists()) {
            ref.set(
                mapOf(
                    "userId" to uid,
                    "displayName" to displayName,
                    "email" to emailLower.take(150),
                    "activeWorkspaceId" to activeWorkspaceId,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else if (snap.getString("activeWorkspaceId") != activeWorkspaceId) {
            ref.update(
                mapOf(
                    "activeWorkspaceId" to activeWorkspaceId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    suspend fun createOwnWorkspace(companyName: String): Result<String> {
        val user = requireUser()
        val uid = user.uid
        val emailLower = (user.email ?: "").trim().lowercase()
        val wsId = "ws_$uid"
        val displayName = (user.displayName?.takeIf { it.isNotBlank() } ?: "مدير الشركة").take(100)
        return try {
            require(emailLower.isNotBlank()) { "البريد الإلكتروني مطلوب" }
            val cleanCompany = companyName.trim().ifBlank { "MS Delivery" }.take(100)
            val wsRef = workspaceDoc(wsId)
            if (!wsRef.get().await().exists()) {
                wsRef.set(
                    mapOf(
                        "workspaceId" to wsId,
                        "companyName" to cleanCompany,
                        "ownerUid" to uid,
                        "ownerEmail" to emailLower,
                        "authorizedEmails" to listOf(emailLower),
                        "commissionMode" to CommissionMode.FIXED.name,
                        "defaultDeliveryFee" to 3.5,
                        "defaultPickupCommission" to 1.0,
                        "defaultDriverCommission" to 2.0,
                        "pickupRatePercent" to 25.0,
                        "deliveryRatePercent" to 45.0,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            val memberRef = membersCol(wsId).document(emailLower)
            if (!memberRef.get().await().exists()) {
                memberRef.set(
                    mapOf(
                        "workspaceId" to wsId,
                        "ownerUid" to uid,
                        "authorizedEmails" to listOf(emailLower),
                        "memberEmail" to emailLower,
                        "memberUid" to uid,
                        "displayName" to displayName,
                        "phone" to "0790000000",
                        "role" to UserRole.ADMIN.name,
                        "permissions" to AppPermission.allNames(),
                        "active" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            ensureUserProfileDoc(uid, displayName, emailLower, wsId)
            Result.success(wsId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "workspaces/$wsId")
            Result.failure(e)
        }
    }

    suspend fun submitJoinRequest(requestedRole: UserRole, note: String): Result<JoinRequest> {
        val user = requireUser()
        val uid = user.uid
        val emailLower = (user.email ?: "").trim().lowercase()
        val displayName = (user.displayName?.takeIf { it.isNotBlank() } ?: emailLower.substringBefore("@")).take(100)
        val wsId = UserProfile.DEFAULT_WORKSPACE_ID
        return try {
            require(emailLower.isNotBlank()) { "البريد الإلكتروني غير صالح" }
            val reqRef = joinRequestsCol(wsId).document(uid)
            val authEmails = listOf(UserProfile.ADMIN_EMAIL.lowercase(), emailLower).distinct()
            val payload = mapOf(
                "workspaceId" to wsId,
                "requesterUid" to uid,
                "requesterEmail" to emailLower,
                "displayName" to displayName,
                "requestedRole" to requestedRole.name,
                "note" to note.trim().take(250),
                "status" to "PENDING",
                "authorizedEmails" to authEmails,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            reqRef.set(payload).await()
            val saved = reqRef.get().await()
                .toObject(JoinRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: JoinRequest(
                    id = uid,
                    workspaceId = wsId,
                    requesterUid = uid,
                    requesterEmail = emailLower,
                    displayName = displayName,
                    requestedRole = requestedRole.name,
                    note = note.trim(),
                    status = "PENDING",
                    authorizedEmails = authEmails
                )
            Result.success(saved)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "workspaces/$wsId/joinRequests/$uid")
            Result.failure(e)
        }
    }

    suspend fun updatePricingSettings(
        workspaceId: String,
        commissionMode: CommissionMode,
        defaultDeliveryFee: Double,
        defaultPickupCommission: Double,
        defaultDriverCommission: Double,
        pickupRatePercent: Double,
        deliveryRatePercent: Double
    ): Result<Unit> {
        requireUser()
        return try {
            workspaceDoc(workspaceId).update(
                mapOf(
                    "commissionMode" to commissionMode.name,
                    "defaultDeliveryFee" to defaultDeliveryFee.coerceIn(0.0, 100_000.0),
                    "defaultPickupCommission" to defaultPickupCommission.coerceIn(0.0, 100_000.0),
                    "defaultDriverCommission" to defaultDriverCommission.coerceIn(0.0, 100_000.0),
                    "pickupRatePercent" to pickupRatePercent.coerceIn(0.0, 100.0),
                    "deliveryRatePercent" to deliveryRatePercent.coerceIn(0.0, 100.0),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "workspaces/$workspaceId")
            Result.failure(e)
        }
    }

    suspend fun upsertWorkspaceMember(
        workspace: Workspace,
        memberEmail: String,
        displayName: String,
        phone: String,
        role: UserRole,
        permissions: List<String>,
        assignedGovernorate: String?,
        active: Boolean,
        memberUid: String? = null
    ): Result<Unit> {
        requireUser()
        val emailLower = memberEmail.trim().lowercase()
        val wsId = workspace.workspaceId
        return try {
            require(emailLower.contains("@") && emailLower.length >= 5) { "يرجى إدخال بريد إلكتروني صحيح" }
            require(displayName.trim().isNotEmpty()) { "اسم المستخدم مطلوب" }

            val updatedEmails = if (active) {
                (workspace.authorizedEmails + workspace.ownerEmail.lowercase() + emailLower).distinct().take(50)
            } else {
                (workspace.authorizedEmails - emailLower).ifEmpty { listOf(workspace.ownerEmail.lowercase()) }
            }

            val memberRef = membersCol(wsId).document(emailLower)
            val existing = memberRef.get().await()
            if (existing.exists()) {
                val updates = mutableMapOf<String, Any>(
                    "authorizedEmails" to updatedEmails,
                    "displayName" to displayName.trim().take(100),
                    "phone" to phone.trim().take(30),
                    "role" to role.name,
                    "permissions" to permissions.distinct(),
                    "active" to active,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!assignedGovernorate.isNullOrBlank()) {
                    updates["assignedGovernorate"] = assignedGovernorate.trim().take(60)
                }
                if (!memberUid.isNullOrBlank()) {
                    updates["memberUid"] = memberUid
                }
                memberRef.update(updates).await()
            } else {
                val payload = mutableMapOf<String, Any>(
                    "workspaceId" to wsId,
                    "ownerUid" to workspace.ownerUid,
                    "authorizedEmails" to updatedEmails,
                    "memberEmail" to emailLower,
                    "displayName" to displayName.trim().take(100),
                    "phone" to phone.trim().take(30),
                    "role" to role.name,
                    "permissions" to permissions.distinct(),
                    "active" to active,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!assignedGovernorate.isNullOrBlank()) {
                    payload["assignedGovernorate"] = assignedGovernorate.trim().take(60)
                }
                if (!memberUid.isNullOrBlank()) {
                    payload["memberUid"] = memberUid
                }
                memberRef.set(payload).await()
            }

            syncAuthorizedEmailsAcrossWorkspace(wsId, updatedEmails)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "workspaces/$wsId/members/$emailLower")
            Result.failure(e)
        }
    }

    suspend fun removeWorkspaceMember(workspace: Workspace, memberEmail: String): Result<Unit> {
        requireUser()
        val emailLower = memberEmail.trim().lowercase()
        val wsId = workspace.workspaceId
        return try {
            require(emailLower != workspace.ownerEmail.lowercase()) { "لا يمكن إزالة مالك النظام الأساسي" }
            membersCol(wsId).document(emailLower).delete().await()
            val updatedEmails = (workspace.authorizedEmails - emailLower).ifEmpty { listOf(workspace.ownerEmail.lowercase()) }
            syncAuthorizedEmailsAcrossWorkspace(wsId, updatedEmails)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "workspaces/$wsId/members/$emailLower")
            Result.failure(e)
        }
    }

    suspend fun approveJoinRequest(
        workspace: Workspace,
        request: JoinRequest,
        assignedRole: UserRole,
        assignedPermissions: List<String>,
        assignedGovernorate: String?
    ): Result<Unit> {
        requireUser()
        val wsId = workspace.workspaceId
        return try {
            val res = upsertWorkspaceMember(
                workspace = workspace,
                memberEmail = request.requesterEmail,
                displayName = request.displayName,
                phone = "0790000000",
                role = assignedRole,
                permissions = assignedPermissions,
                assignedGovernorate = assignedGovernorate,
                active = true,
                memberUid = request.requesterUid
            )
            if (res.isFailure) return res
            joinRequestsCol(wsId).document(request.id).update(
                mapOf(
                    "status" to "APPROVED",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "workspaces/$wsId/joinRequests/${request.id}")
            Result.failure(e)
        }
    }

    suspend fun rejectJoinRequest(workspaceId: String, requestId: String): Result<Unit> {
        requireUser()
        return try {
            joinRequestsCol(workspaceId).document(requestId).update(
                mapOf(
                    "status" to "REJECTED",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "workspaces/$workspaceId/joinRequests/$requestId")
            Result.failure(e)
        }
    }

    private suspend fun syncAuthorizedEmailsAcrossWorkspace(wsId: String, updatedEmails: List<String>) {
        val callerEmail = (auth.currentUser?.email ?: "").trim().lowercase()
        val refs = mutableListOf<DocumentReference>()
        refs.add(workspaceDoc(wsId))

        val wsRef = workspaceDoc(wsId)
        for (colName in listOf("members", "drivers", "warehouses", "transactions")) {
            val snap = wsRef.collection(colName).whereArrayContains("authorizedEmails", callerEmail).get().await()
            snap.documents.forEach { refs.add(it.reference) }
        }
        val ordersSnap = wsRef.collection("orders").whereArrayContains("authorizedEmails", callerEmail).get().await()
        ordersSnap.documents.forEach { orderDoc ->
            refs.add(orderDoc.reference)
            val tlSnap = orderDoc.reference.collection("timeline")
                .whereArrayContains("authorizedEmails", callerEmail)
                .get()
                .await()
            tlSnap.documents.forEach { refs.add(it.reference) }
        }

        refs.chunked(400).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { ref ->
                batch.update(
                    ref,
                    mapOf(
                        "authorizedEmails" to updatedEmails,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
        }
    }
}
