package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.NursePresence
import com.example.data.model.PaymentStatus
import com.example.data.model.RequestContactDetails
import com.example.data.model.RequestStatus
import com.example.data.model.RequestUrgency
import com.example.data.model.ServiceRequest
import com.example.data.model.SubscriptionPayment
import com.example.data.model.SubscriptionStatus
import com.example.data.model.UserAccount
import com.example.data.model.UserRole
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Date

class NursingRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("يجب تسجيل الدخول عبر Google قبل تنفيذ العملية.")
    }

    private fun <T> guardFlow(path: String, operation: OperationType, expectedUid: String, source: Flow<T>): Flow<T> =
        source.catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val toLog = firestoreError ?: (error as? Exception)
            if (toLog != null && auth.currentUser?.uid == expectedUid) {
                handleFirestoreError(toLog, operation, path)
            }
            throw error
        }

    fun observeUserAccount(uid: String): Flow<UserAccount?> = flow {
        require(uid.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$uid"
        emitAll(
            guardFlow(
                path = path,
                operation = OperationType.GET,
                expectedUid = uid,
                source = db.collection("users").document(uid)
                    .snapshots()
                    .map { snapshot ->
                        if (!snapshot.exists()) null
                        else snapshot.toObject(UserAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    }
            )
        )
    }

    fun observeIsAdminDoc(uid: String): Flow<Boolean> = flow {
        require(uid.isNotBlank()) { "User ID must not be blank" }
        val path = "admins/$uid"
        emitAll(
            guardFlow(
                path = path,
                operation = OperationType.GET,
                expectedUid = uid,
                source = db.collection("admins").document(uid)
                    .snapshots()
                    .map { it.exists() }
            )
        )
    }

    fun observeOnlineNurses(uid: String): Flow<List<NursePresence>> = flow {
        val path = "nurse_presence"
        emitAll(
            guardFlow(
                path = path,
                operation = OperationType.LIST,
                expectedUid = uid,
                source = db.collection("nurse_presence")
                    .whereEqualTo("online", true)
                    .whereEqualTo("subscriptionActive", true)
                    .snapshots()
                    .map { it.toObjects(NursePresence::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            )
        )
    }

    fun observeClientRequests(clientId: String): Flow<List<ServiceRequest>> = flow {
        val path = "service_requests"
        emitAll(
            guardFlow(
                path = path,
                operation = OperationType.LIST,
                expectedUid = clientId,
                source = db.collection("service_requests")
                    .whereEqualTo("clientId", clientId)
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(ServiceRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                    }
            )
        )
    }

    fun observeOpenRequests(nurseId: String): Flow<List<ServiceRequest>> = flow {
        val path = "service_requests"
        emitAll(
            guardFlow(
                path = path,
                operation = OperationType.LIST,
                expectedUid = nurseId,
                source = db.collection("service_requests")
                    .whereEqualTo("status", RequestStatus.OPEN.name)
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(ServiceRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                    }
            )
        )
    }

    fun observeNurseAssignedRequests(nurseId: String): Flow<List<ServiceRequest>> = flow {
        val path = "service_requests"
        emitAll(
            guardFlow(
                path = path,
                operation = OperationType.LIST,
                expectedUid = nurseId,
                source = db.collection("service_requests")
                    .whereEqualTo("assignedNurseId", nurseId)
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(ServiceRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            .sortedByDescending { it.acceptedAt ?: it.createdAt ?: Timestamp(0, 0) }
                    }
            )
        )
    }

    fun observeRequestContactDetails(requestId: String, uid: String): Flow<RequestContactDetails?> = flow {
        val path = "service_requests/$requestId/contact_details/private"
        emitAll(
            guardFlow(
                path = path,
                operation = OperationType.GET,
                expectedUid = uid,
                source = db.collection("service_requests")
                    .document(requestId)
                    .collection("contact_details")
                    .document("private")
                    .snapshots()
                    .map { snap ->
                        if (!snap.exists()) null
                        else snap.toObject(RequestContactDetails::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    }
            )
        )
    }

    fun observeNursePayments(nurseId: String): Flow<List<SubscriptionPayment>> = flow {
        val path = "subscription_payments"
        emitAll(
            guardFlow(
                path = path,
                operation = OperationType.LIST,
                expectedUid = nurseId,
                source = db.collection("subscription_payments")
                    .whereEqualTo("nurseId", nurseId)
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(SubscriptionPayment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                    }
            )
        )
    }

    fun observeAllUsersAdmin(adminUid: String): Flow<List<UserAccount>> = flow {
        val path = "users"
        emitAll(
            guardFlow(
                path = path,
                operation = OperationType.LIST,
                expectedUid = adminUid,
                source = db.collection("users")
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(UserAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                    }
            )
        )
    }

    fun observeAllRequestsAdmin(adminUid: String): Flow<List<ServiceRequest>> = flow {
        val path = "service_requests"
        emitAll(
            guardFlow(
                path = path,
                operation = OperationType.LIST,
                expectedUid = adminUid,
                source = db.collection("service_requests")
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(ServiceRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                    }
            )
        )
    }

    fun observeAllPaymentsAdmin(adminUid: String): Flow<List<SubscriptionPayment>> = flow {
        val path = "subscription_payments"
        emitAll(
            guardFlow(
                path = path,
                operation = OperationType.LIST,
                expectedUid = adminUid,
                source = db.collection("subscription_payments")
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(SubscriptionPayment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                    }
            )
        )
    }

    suspend fun registerClient(
        fullName: String,
        exactAddress: String,
        primaryPhone: String,
        whatsappNumber: String
    ): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val user = auth.currentUser ?: error("المستخدم غير مسجل")
            val trimmedName = fullName.trim()
            val trimmedAddress = exactAddress.trim()
            val trimmedPhone = primaryPhone.trim()
            val trimmedWa = whatsappNumber.trim()
            require(trimmedName.length in 2..100) { "الاسم الكامل يجب أن يكون بين 2 و100 حرف." }
            require(trimmedAddress.length in 5..300) { "يرجى إدخال عنوان سكني دقيق (5 أحرف على الأقل)." }
            require(trimmedPhone.length in 7..25) { "يرجى إدخال رقم هاتف أساسي صحيح." }
            require(trimmedWa.length in 7..25) { "يرجى إدخال رقم واتساب صحيح." }

            val docRef = db.collection("users").document(uid)
            path = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "role" to UserRole.CLIENT.name,
                "email" to (user.email ?: "user@example.com").take(150),
                "emailVerified" to user.isEmailVerified,
                "fullName" to trimmedName,
                "exactAddress" to trimmedAddress,
                "primaryPhone" to trimmedPhone,
                "whatsappNumber" to trimmedWa,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateClientProfile(
        fullName: String,
        exactAddress: String,
        primaryPhone: String,
        whatsappNumber: String
    ): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val trimmedName = fullName.trim()
            val trimmedAddress = exactAddress.trim()
            val trimmedPhone = primaryPhone.trim()
            val trimmedWa = whatsappNumber.trim()
            require(trimmedName.length in 2..100) { "الاسم الكامل يجب أن يكون بين 2 و100 حرف." }
            require(trimmedAddress.length in 5..300) { "يرجى إدخال عنوان سكني دقيق." }
            require(trimmedPhone.length in 7..25) { "يرجى إدخال رقم هاتف أساسي صحيح." }
            require(trimmedWa.length in 7..25) { "يرجى إدخال رقم واتساب صحيح." }

            val docRef = db.collection("users").document(uid)
            path = docRef.path
            docRef.update(
                mapOf(
                    "fullName" to trimmedName,
                    "exactAddress" to trimmedAddress,
                    "primaryPhone" to trimmedPhone,
                    "whatsappNumber" to trimmedWa,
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

    suspend fun registerNurse(
        fullName: String,
        qualifications: String,
        experienceYears: Int,
        experienceSummary: String,
        serviceArea: String,
        certificateNote: String?
    ): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val user = auth.currentUser ?: error("المستخدم غير مسجل")
            require(user.isEmailVerified && !user.email.isNullOrBlank()) {
                "يجب توثيق البريد الإلكتروني عبر Google لإتمام تسجيل الممرض."
            }
            val trimmedName = fullName.trim()
            val trimmedQual = qualifications.trim()
            val trimmedSummary = experienceSummary.trim()
            val trimmedArea = serviceArea.trim()
            val trimmedCert = certificateNote?.trim()?.takeIf { it.isNotBlank() }

            require(trimmedName.length in 2..100) { "الاسم الكامل يجب أن يكون بين 2 و100 حرف." }
            require(trimmedQual.length in 3..1000) { "يرجى إدخال الشهادات والمؤهلات العلمية." }
            require(experienceYears in 0..60) { "سنوات الخبرة يجب أن تكون بين 0 و60." }
            require(trimmedSummary.length in 3..1000) { "يرجى إدخال ملخص الخبرات العملية." }
            require(trimmedArea.length in 2..150) { "يرجى تحديد النطاق الجغرافي." }
            if (trimmedCert != null) {
                require(trimmedCert.length <= 300) { "مرجع الشهادة طويل جداً." }
            }

            val userRef = db.collection("users").document(uid)
            val presenceRef = db.collection("nurse_presence").document(uid)
            path = userRef.path

            val userPayload = mapOf(
                "userId" to uid,
                "role" to UserRole.NURSE.name,
                "email" to user.email!!.take(150),
                "emailVerified" to user.isEmailVerified,
                "fullName" to trimmedName,
                "qualifications" to trimmedQual,
                "experienceYears" to experienceYears.toLong(),
                "experienceSummary" to trimmedSummary,
                "serviceArea" to trimmedArea,
                "certificateNote" to trimmedCert,
                "subscriptionStatus" to SubscriptionStatus.PENDING_PAYMENT.name,
                "subscriptionPeriodDays" to 0L,
                "online" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            val presencePayload = mapOf(
                "nurseId" to uid,
                "displayName" to trimmedName,
                "serviceArea" to trimmedArea,
                "experienceYears" to experienceYears.toLong(),
                "online" to false,
                "subscriptionActive" to false,
                "updatedAt" to FieldValue.serverTimestamp()
            )

            db.runBatch { batch ->
                batch.set(userRef, userPayload)
                batch.set(presenceRef, presencePayload)
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateNurseProfile(
        nurse: UserAccount,
        fullName: String,
        qualifications: String,
        experienceYears: Int,
        experienceSummary: String,
        serviceArea: String,
        certificateNote: String?
    ): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val trimmedName = fullName.trim()
            val trimmedQual = qualifications.trim()
            val trimmedSummary = experienceSummary.trim()
            val trimmedArea = serviceArea.trim()
            val trimmedCert = certificateNote?.trim()?.takeIf { it.isNotBlank() }

            require(trimmedName.length in 2..100) { "الاسم الكامل يجب أن يكون بين 2 و100 حرف." }
            require(trimmedQual.length in 3..1000) { "يرجى إدخال الشهادات والمؤهلات." }
            require(experienceYears in 0..60) { "سنوات الخبرة يجب أن تكون بين 0 و60." }
            require(trimmedSummary.length in 3..1000) { "يرجى إدخال ملخص الخبرات." }
            require(trimmedArea.length in 2..150) { "يرجى تحديد النطاق الجغرافي." }

            val userRef = db.collection("users").document(uid)
            val presenceRef = db.collection("nurse_presence").document(uid)
            path = userRef.path

            val updateMap = mutableMapOf<String, Any>(
                "fullName" to trimmedName,
                "qualifications" to trimmedQual,
                "experienceYears" to experienceYears.toLong(),
                "experienceSummary" to trimmedSummary,
                "serviceArea" to trimmedArea,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (trimmedCert != null) {
                updateMap["certificateNote"] = trimmedCert
            }

            val subActive = nurse.hasActiveSubscription()
            val presenceMap = mapOf(
                "nurseId" to uid,
                "displayName" to trimmedName,
                "serviceArea" to trimmedArea,
                "experienceYears" to experienceYears.toLong(),
                "online" to (nurse.online && subActive),
                "subscriptionActive" to subActive,
                "subscriptionEndsAt" to nurse.subscriptionEndsAt,
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            db.runBatch { batch ->
                batch.update(userRef, updateMap)
                batch.set(presenceRef, presenceMap)
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun registerAdminProfile(fullName: String): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val user = auth.currentUser ?: error("المستخدم غير مسجل")
            val trimmedName = fullName.trim().ifBlank { "مدير النظام" }.take(100)
            val docRef = db.collection("users").document(uid)
            path = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "role" to UserRole.ADMIN.name,
                "email" to (user.email ?: "admin@example.com").take(150),
                "emailVerified" to user.isEmailVerified,
                "fullName" to trimmedName,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun setNurseOnlineStatus(nurse: UserAccount, online: Boolean): Result<Unit> {
        var path = "users/${nurse.userId}"
        return try {
            val uid = requireUserId()
            check(uid == nurse.userId) { "لا يمكنك تعديل حالة ممرض آخر." }
            if (online) {
                require(nurse.hasActiveSubscription()) {
                    "اشتراكك غير نشط أو منتهي الصلاحية. يرجى تجديد الاشتراك عبر الإدارة أولاً."
                }
            }
            val userRef = db.collection("users").document(uid)
            val presenceRef = db.collection("nurse_presence").document(uid)
            path = userRef.path

            val subActive = nurse.hasActiveSubscription()
            val presenceMap = mapOf(
                "nurseId" to uid,
                "displayName" to nurse.fullName,
                "serviceArea" to nurse.serviceArea,
                "experienceYears" to nurse.experienceYears,
                "online" to (online && subActive),
                "subscriptionActive" to subActive,
                "subscriptionEndsAt" to if (subActive) nurse.subscriptionEndsAt else null,
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            db.runBatch { batch ->
                batch.update(
                    userRef,
                    mapOf(
                        "online" to online,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.set(presenceRef, presenceMap)
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun createServiceRequest(
        client: UserAccount,
        serviceType: String,
        areaDistrict: String,
        urgency: RequestUrgency,
        notes: String
    ): Result<String> {
        var path = "service_requests"
        return try {
            val uid = requireUserId()
            check(uid == client.userId) { "تعارض في هوية المستخدم." }
            val trimmedType = serviceType.trim()
            val trimmedDistrict = areaDistrict.trim()
            val trimmedNotes = notes.trim()
            require(trimmedType.length in 2..100) { "يرجى اختيار نوع الخدمة التمريضية." }
            require(trimmedDistrict.length in 2..150) { "يرجى تحديد المنطقة أو الحي." }
            require(trimmedNotes.length <= 500) { "الملاحظات طويلة جداً (الحد الأقصى 500 حرف)." }

            val reqRef = db.collection("service_requests").document()
            val contactRef = reqRef.collection("contact_details").document("private")
            path = reqRef.path

            val firstName = client.fullName.trim().split(" ").firstOrNull()?.take(60)?.ifBlank { "عميل" } ?: "عميل"
            val reqPayload = mapOf(
                "clientId" to uid,
                "clientFirstName" to firstName,
                "serviceType" to trimmedType,
                "areaDistrict" to trimmedDistrict,
                "urgency" to urgency.name,
                "notes" to trimmedNotes,
                "status" to RequestStatus.OPEN.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val contactPayload = mapOf(
                "clientId" to uid,
                "fullName" to client.fullName,
                "exactAddress" to client.exactAddress,
                "primaryPhone" to client.primaryPhone,
                "whatsappNumber" to client.whatsappNumber,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            db.runBatch { batch ->
                batch.set(reqRef, reqPayload)
                batch.set(contactRef, contactPayload)
            }.await()
            Result.success(reqRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun acceptServiceRequestRace(requestId: String, nurse: UserAccount): Result<Unit> {
        val path = "service_requests/$requestId"
        return try {
            val uid = requireUserId()
            check(uid == nurse.userId) { "تعارض في هوية الممرض." }
            require(nurse.hasActiveSubscription() && nurse.online) {
                "يجب أن يكون اشتراكك نشطاً وحالتك متصل (أونلاين) لقبول الطلبات."
            }
            val reqRef = db.collection("service_requests").document(requestId)
            db.runTransaction { transaction ->
                val snapshot = transaction.get(reqRef)
                if (!snapshot.exists()) {
                    throw IllegalStateException("الطلب غير موجود.")
                }
                val currentStatus = snapshot.getString("status")
                val existingNurse = snapshot.getString("assignedNurseId")
                if (currentStatus != RequestStatus.OPEN.name || !existingNurse.isNullOrBlank()) {
                    throw IllegalStateException("تم قبول هذه الحالة من ممرض آخر للتو.")
                }
                transaction.update(
                    reqRef,
                    mapOf(
                        "status" to RequestStatus.ACCEPTED.name,
                        "assignedNurseId" to uid,
                        "assignedNurseName" to nurse.fullName.take(100),
                        "assignedNurseArea" to nurse.serviceArea.take(150),
                        "acceptedAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateRequestStatus(requestId: String, nextStatus: RequestStatus): Result<Unit> {
        val path = "service_requests/$requestId"
        return try {
            requireUserId()
            val reqRef = db.collection("service_requests").document(requestId)
            val updates = mutableMapOf<String, Any>(
                "status" to nextStatus.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (nextStatus == RequestStatus.COMPLETED) {
                updates["completedAt"] = FieldValue.serverTimestamp()
            }
            reqRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun submitSubscriptionPayment(
        nurse: UserAccount,
        planLabel: String,
        requestedDays: Int,
        amountLabel: String,
        paymentMethod: String,
        referenceNumber: String
    ): Result<Unit> {
        var path = "subscription_payments"
        return try {
            val uid = requireUserId()
            check(uid == nurse.userId) { "تعارض في هوية الممرض." }
            val trimmedPlan = planLabel.trim()
            val trimmedAmount = amountLabel.trim()
            val trimmedMethod = paymentMethod.trim()
            val trimmedRef = referenceNumber.trim()
            require(requestedDays in 1..3650) { "مدة الاشتراك غير صالحة." }
            require(trimmedMethod.length in 2..80) { "يرجى تحديد طريقة الدفع." }
            require(trimmedRef.length in 2..120) { "يرجى إدخال رقم الإيصال أو المرجع المالي." }

            val payRef = db.collection("subscription_payments").document()
            path = payRef.path
            val payload = mapOf(
                "nurseId" to uid,
                "nurseName" to nurse.fullName.take(100),
                "nurseEmail" to nurse.email.take(150),
                "planLabel" to trimmedPlan.take(80),
                "requestedDays" to requestedDays.toLong(),
                "amountLabel" to trimmedAmount.take(60),
                "paymentMethod" to trimmedMethod,
                "referenceNumber" to trimmedRef,
                "status" to PaymentStatus.PENDING.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            payRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminActivateNurseSubscription(
        nurse: UserAccount,
        days: Int,
        paymentId: String? = null,
        adminNote: String = "تم التحقق من استلام الدفع وتفعيل الاشتراك"
    ): Result<Unit> {
        var path = "users/${nurse.userId}"
        return try {
            val adminUid = requireUserId()
            require(days in 1..3650) { "عدد أيام الاشتراك غير صالح." }
            val nowMs = System.currentTimeMillis()
            val baseMs = maxOf(nowMs, nurse.subscriptionEndsAt?.toDate()?.time ?: 0L)
            val newEndTimestamp = Timestamp(Date(baseMs + days.toLong() * 86_400_000L))
            val trimmedNote = adminNote.trim().ifBlank { "تم التفعيل يدوياً بواسطة المدير" }.take(300)

            val nurseRef = db.collection("users").document(nurse.userId)
            val presenceRef = db.collection("nurse_presence").document(nurse.userId)
            path = nurseRef.path

            db.runBatch { batch ->
                batch.update(
                    nurseRef,
                    mapOf(
                        "subscriptionStatus" to SubscriptionStatus.ACTIVE.name,
                        "subscriptionPeriodDays" to days.toLong(),
                        "subscriptionEndsAt" to newEndTimestamp,
                        "lastPaymentNote" to trimmedNote,
                        "activatedByAdminId" to adminUid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.set(
                    presenceRef,
                    mapOf(
                        "nurseId" to nurse.userId,
                        "displayName" to nurse.fullName.ifBlank { "ممرض" },
                        "serviceArea" to nurse.serviceArea.ifBlank { "غير محدد" },
                        "experienceYears" to nurse.experienceYears,
                        "online" to nurse.online,
                        "subscriptionActive" to true,
                        "subscriptionEndsAt" to newEndTimestamp,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                if (!paymentId.isNullOrBlank()) {
                    val payRef = db.collection("subscription_payments").document(paymentId)
                    batch.update(
                        payRef,
                        mapOf(
                            "status" to PaymentStatus.CONFIRMED.name,
                            "adminNote" to trimmedNote,
                            "reviewedByAdminId" to adminUid,
                            "reviewedAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminDeactivateNurseSubscription(
        nurse: UserAccount,
        newStatus: SubscriptionStatus,
        reasonNote: String
    ): Result<Unit> {
        val path = "users/${nurse.userId}"
        return try {
            val adminUid = requireUserId()
            require(newStatus == SubscriptionStatus.EXPIRED || newStatus == SubscriptionStatus.SUSPENDED) {
                "حالة الإيقاف غير صالحة."
            }
            val nurseRef = db.collection("users").document(nurse.userId)
            val presenceRef = db.collection("nurse_presence").document(nurse.userId)
            val trimmedNote = reasonNote.trim().ifBlank { "تم إيقاف الاشتراك يدوياً بواسطة المدير" }.take(300)

            db.runBatch { batch ->
                batch.update(
                    nurseRef,
                    mapOf(
                        "subscriptionStatus" to newStatus.name,
                        "online" to false,
                        "lastPaymentNote" to trimmedNote,
                        "activatedByAdminId" to adminUid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.set(
                    presenceRef,
                    mapOf(
                        "nurseId" to nurse.userId,
                        "displayName" to nurse.fullName.ifBlank { "ممرض" },
                        "serviceArea" to nurse.serviceArea.ifBlank { "غير محدد" },
                        "experienceYears" to nurse.experienceYears,
                        "online" to false,
                        "subscriptionActive" to false,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminRejectPayment(paymentId: String, reason: String): Result<Unit> {
        val path = "subscription_payments/$paymentId"
        return try {
            val adminUid = requireUserId()
            val trimmedReason = reason.trim().ifBlank { "لم يتم التحقق من الحوالة المالية" }.take(300)
            db.collection("subscription_payments").document(paymentId)
                .update(
                    mapOf(
                        "status" to PaymentStatus.REJECTED.name,
                        "adminNote" to trimmedReason,
                        "reviewedByAdminId" to adminUid,
                        "reviewedAt" to FieldValue.serverTimestamp(),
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
}
