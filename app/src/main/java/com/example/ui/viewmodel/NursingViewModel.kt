package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.toFriendlyArabicMessage
import com.example.data.model.BOOTSTRAP_ADMIN_EMAIL
import com.example.data.model.NursePresence
import com.example.data.model.RequestContactDetails
import com.example.data.model.RequestStatus
import com.example.data.model.RequestUrgency
import com.example.data.model.ServiceRequest
import com.example.data.model.SubscriptionPayment
import com.example.data.model.SubscriptionStatus
import com.example.data.model.UserAccount
import com.example.data.model.UserRole
import com.example.data.repository.NursingRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class ActionBanner(
    val message: String,
    val isError: Boolean
)

@OptIn(ExperimentalCoroutinesApi::class)
class NursingViewModel(
    private val repository: NursingRepository,
    val currentUserId: String,
    val userEmail: String,
    val isEmailVerified: Boolean
) : ViewModel() {

    private companion object {
        const val TAG = "NursingVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }

    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting.asStateFlow()

    private val _banner = MutableStateFlow<ActionBanner?>(null)
    val banner: StateFlow<ActionBanner?> = _banner.asStateFlow()

    // Emits current epoch millis every 15s so subscription expiry locks the Nurse UI immediately at expiration time.
    val currentTimeMillis: StateFlow<Long> = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(15_000L)
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = System.currentTimeMillis()
    )

    private fun <T> Flow<T>.toUiStateFlow(tagLabel: String): Flow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing $tagLabel", rootError)
                emit(UiState.Error(rootError.toFriendlyArabicMessage()))
            }

    val isAdminEligible: StateFlow<Boolean> = repository.observeIsAdminDoc(currentUserId)
        .map { hasAdminDoc ->
            hasAdminDoc || (isEmailVerified && userEmail.equals(BOOTSTRAP_ADMIN_EMAIL, ignoreCase = true))
        }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(isEmailVerified && userEmail.equals(BOOTSTRAP_ADMIN_EMAIL, ignoreCase = true))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = isEmailVerified && userEmail.equals(BOOTSTRAP_ADMIN_EMAIL, ignoreCase = true)
        )

    val userProfileState: StateFlow<UiState<UserAccount?>> =
        repository.observeUserAccount(currentUserId)
            .toUiStateFlow("userProfile")
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val onlineNursesState: StateFlow<UiState<List<NursePresence>>> =
        repository.observeOnlineNurses(currentUserId)
            .toUiStateFlow("onlineNurses")
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val clientRequestsState: StateFlow<UiState<List<ServiceRequest>>> =
        userProfileState.flatMapLatest { profileUi ->
            val profile = (profileUi as? UiState.Success)?.data
            if (profile?.parsedRole() == UserRole.CLIENT) {
                repository.observeClientRequests(currentUserId).toUiStateFlow("clientRequests")
            } else {
                flowOf(UiState.Success(emptyList()))
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    // Only observe open dispatch requests when Nurse is actively subscribed AND online!
    val openRequestsForNurseState: StateFlow<UiState<List<ServiceRequest>>> =
        combine(userProfileState, currentTimeMillis) { profileUi, nowMs ->
            val profile = (profileUi as? UiState.Success)?.data
            profile != null &&
                profile.parsedRole() == UserRole.NURSE &&
                profile.hasActiveSubscription(nowMs) &&
                profile.online
        }.flatMapLatest { canDispatch ->
            if (canDispatch) {
                repository.observeOpenRequests(currentUserId).toUiStateFlow("openRequests")
            } else {
                flowOf(UiState.Success(emptyList()))
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val nurseAssignedRequestsState: StateFlow<UiState<List<ServiceRequest>>> =
        combine(userProfileState, currentTimeMillis) { profileUi, nowMs ->
            val profile = (profileUi as? UiState.Success)?.data
            profile != null &&
                profile.parsedRole() == UserRole.NURSE &&
                profile.hasActiveSubscription(nowMs)
        }.flatMapLatest { isActiveNurse ->
            if (isActiveNurse) {
                repository.observeNurseAssignedRequests(currentUserId).toUiStateFlow("nurseAssigned")
            } else {
                flowOf(UiState.Success(emptyList()))
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val nursePaymentsState: StateFlow<UiState<List<SubscriptionPayment>>> =
        userProfileState.flatMapLatest { profileUi ->
            val profile = (profileUi as? UiState.Success)?.data
            if (profile?.parsedRole() == UserRole.NURSE) {
                repository.observeNursePayments(currentUserId).toUiStateFlow("nursePayments")
            } else {
                flowOf(UiState.Success(emptyList()))
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    // Real-time contact details for accepted requests (Requirement 4: unlocked immediately upon acceptance)
    private val _selectedRequestIdForContact = MutableStateFlow<String?>(null)
    val selectedRequestContactState: StateFlow<UiState<RequestContactDetails?>> =
        _selectedRequestIdForContact.flatMapLatest { requestId ->
            if (requestId.isNullOrBlank()) {
                flowOf(UiState.Success(null))
            } else {
                repository.observeRequestContactDetails(requestId, currentUserId)
                    .toUiStateFlow("contactDetails")
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Success(null)
        )

    // Admin streams (strictly gated behind isAdminEligible)
    val adminAllUsersState: StateFlow<UiState<List<UserAccount>>> =
        isAdminEligible.flatMapLatest { isAdmin ->
            if (isAdmin) repository.observeAllUsersAdmin(currentUserId).toUiStateFlow("adminUsers")
            else flowOf(UiState.Success(emptyList()))
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val adminAllRequestsState: StateFlow<UiState<List<ServiceRequest>>> =
        isAdminEligible.flatMapLatest { isAdmin ->
            if (isAdmin) repository.observeAllRequestsAdmin(currentUserId).toUiStateFlow("adminRequests")
            else flowOf(UiState.Success(emptyList()))
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val adminAllPaymentsState: StateFlow<UiState<List<SubscriptionPayment>>> =
        isAdminEligible.flatMapLatest { isAdmin ->
            if (isAdmin) repository.observeAllPaymentsAdmin(currentUserId).toUiStateFlow("adminPayments")
            else flowOf(UiState.Success(emptyList()))
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    fun selectRequestForContactDetails(requestId: String?) {
        _selectedRequestIdForContact.value = requestId
    }

    fun clearBanner() {
        _banner.value = null
    }

    fun showErrorBanner(message: String) {
        _banner.value = ActionBanner(message = message, isError = true)
    }

    private fun launchMutation(
        successMessage: String,
        onSuccess: () -> Unit = {},
        block: suspend () -> Result<*>
    ) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = block()
            _isSubmitting.value = false
            result.fold(
                onSuccess = {
                    if (successMessage.isNotBlank()) {
                        _banner.value = ActionBanner(message = successMessage, isError = false)
                    }
                    onSuccess()
                },
                onFailure = { error ->
                    _banner.value = ActionBanner(
                        message = error.toFriendlyArabicMessage(),
                        isError = true
                    )
                }
            )
        }
    }

    fun registerClient(
        fullName: String,
        exactAddress: String,
        primaryPhone: String,
        whatsappNumber: String
    ) = launchMutation("تم تسجيل حساب الزبون بنجاح") {
        repository.registerClient(fullName, exactAddress, primaryPhone, whatsappNumber)
    }

    fun updateClientProfile(
        fullName: String,
        exactAddress: String,
        primaryPhone: String,
        whatsappNumber: String,
        onDone: () -> Unit = {}
    ) = launchMutation("تم تحديث بيانات الزبون بنجاح", onSuccess = onDone) {
        repository.updateClientProfile(fullName, exactAddress, primaryPhone, whatsappNumber)
    }

    fun registerNurse(
        fullName: String,
        qualifications: String,
        experienceYears: Int,
        experienceSummary: String,
        serviceArea: String,
        certificateNote: String?
    ) = launchMutation("تم تسجيل بيانات الممرض بنجاح، يرجى تقديم إثبات الاشتراك للتفعيل") {
        repository.registerNurse(
            fullName = fullName,
            qualifications = qualifications,
            experienceYears = experienceYears,
            experienceSummary = experienceSummary,
            serviceArea = serviceArea,
            certificateNote = certificateNote
        )
    }

    fun updateNurseProfile(
        nurse: UserAccount,
        fullName: String,
        qualifications: String,
        experienceYears: Int,
        experienceSummary: String,
        serviceArea: String,
        certificateNote: String?,
        onDone: () -> Unit = {}
    ) = launchMutation("تم تحديث بيانات الممرض بنجاح", onSuccess = onDone) {
        repository.updateNurseProfile(
            nurse = nurse,
            fullName = fullName,
            qualifications = qualifications,
            experienceYears = experienceYears,
            experienceSummary = experienceSummary,
            serviceArea = serviceArea,
            certificateNote = certificateNote
        )
    }

    fun registerAdminProfile(fullName: String) = launchMutation("تم تفعيل ملف مدير النظام") {
        repository.registerAdminProfile(fullName)
    }

    fun toggleNurseOnline(nurse: UserAccount, online: Boolean) = launchMutation(
        if (online) "أنت الآن متصل (أونلاين) لاستقبال الطلبات الفورية"
        else "تم تحويل حالتك إلى غير متصل"
    ) {
        repository.setNurseOnlineStatus(nurse, online)
    }

    fun createServiceRequest(
        client: UserAccount,
        serviceType: String,
        areaDistrict: String,
        urgency: RequestUrgency,
        notes: String,
        onDone: () -> Unit = {}
    ) = launchMutation("تم إرسال الطلب لجميع الممرضين المتصلين الآن", onSuccess = onDone) {
        repository.createServiceRequest(client, serviceType, areaDistrict, urgency, notes)
    }

    fun acceptServiceRequest(requestId: String, nurse: UserAccount) = launchMutation(
        successMessage = "تم قبول الحالة! تم إظهار بيانات التواصل والعنوان الدقيق للزبون",
        onSuccess = { _selectedRequestIdForContact.value = requestId }
    ) {
        repository.acceptServiceRequestRace(requestId, nurse)
    }

    fun advanceRequestStatus(requestId: String, nextStatus: RequestStatus) {
        val msg = when (nextStatus) {
            RequestStatus.IN_PROGRESS -> "تم بدء الزيارة المنزلية"
            RequestStatus.COMPLETED -> "تم إكمال خدمة التمريض بنجاح"
            RequestStatus.CANCELLED -> "تم إلغاء الطلب"
            else -> ""
        }
        launchMutation(msg) {
            repository.updateRequestStatus(requestId, nextStatus)
        }
    }

    fun submitSubscriptionPayment(
        nurse: UserAccount,
        planLabel: String,
        requestedDays: Int,
        amountLabel: String,
        paymentMethod: String,
        referenceNumber: String,
        onDone: () -> Unit = {}
    ) = launchMutation(
        "تم إرسال إثبات الدفع للمدير، سيتم فتح الواجهة فور التأكيد",
        onSuccess = onDone
    ) {
        repository.submitSubscriptionPayment(
            nurse = nurse,
            planLabel = planLabel,
            requestedDays = requestedDays,
            amountLabel = amountLabel,
            paymentMethod = paymentMethod,
            referenceNumber = referenceNumber
        )
    }

    fun adminActivateNurse(
        nurse: UserAccount,
        days: Int,
        paymentId: String? = null,
        note: String = "تم استلام الدفع وتفعيل الاشتراك يدوياً"
    ) = launchMutation("تم تفعيل اشتراك ${nurse.fullName} لمدة $days يوماً") {
        repository.adminActivateNurseSubscription(nurse, days, paymentId, note)
    }

    fun adminSuspendOrExpireNurse(
        nurse: UserAccount,
        newStatus: SubscriptionStatus,
        reason: String
    ) = launchMutation("تم إغلاق واجهة الممرض وإيقاف استقبال الطلبات") {
        repository.adminDeactivateNurseSubscription(nurse, newStatus, reason)
    }

    fun adminRejectPayment(paymentId: String, reason: String) =
        launchMutation("تم رفض إثبات الدفع") {
            repository.adminRejectPayment(paymentId, reason)
        }
}
