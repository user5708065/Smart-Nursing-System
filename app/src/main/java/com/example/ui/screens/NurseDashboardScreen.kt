package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Payment
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.PaymentStatus
import com.example.data.model.RequestContactDetails
import com.example.data.model.RequestStatus
import com.example.data.model.RequestUrgency
import com.example.data.model.ServiceRequest
import com.example.data.model.SubscriptionPayment
import com.example.data.model.SubscriptionStatus
import com.example.data.model.UserAccount
import com.example.ui.components.RiaayatiTopBar
import com.example.ui.components.StatusPill
import com.example.ui.components.formatArabicTimestamp
import com.example.ui.viewmodel.NursingViewModel
import com.example.ui.viewmodel.UiState

private data class SubscriptionPlanOption(
    val label: String,
    val days: Int,
    val amount: String
)

private val SUBSCRIPTION_PLANS = listOf(
    SubscriptionPlanOption("اشتراك شهري (30 يوم)", 30, "150 د.ل"),
    SubscriptionPlanOption("اشتراك ربع سنوي (90 يوم)", 90, "400 د.ل"),
    SubscriptionPlanOption("اشتراك سنوي (365 يوم)", 365, "1400 د.ل")
)

@Composable
fun NurseDashboardScreen(
    nurse: UserAccount,
    viewModel: NursingViewModel,
    isSubmitting: Boolean,
    onSignOutClick: () -> Unit
) {
    val nowMs by viewModel.currentTimeMillis.collectAsStateWithLifecycle()
    val hasActiveSubscription = nurse.hasActiveSubscription(nowMs)

    val openRequestsState by viewModel.openRequestsForNurseState.collectAsStateWithLifecycle()
    val assignedRequestsState by viewModel.nurseAssignedRequestsState.collectAsStateWithLifecycle()
    val nursePaymentsState by viewModel.nursePaymentsState.collectAsStateWithLifecycle()
    val selectedContactState by viewModel.selectedRequestContactState.collectAsStateWithLifecycle()

    var showEditDialog by remember { mutableStateOf(false) }

    val openRequests = (openRequestsState as? UiState.Success)?.data ?: emptyList()
    val assignedRequests = (assignedRequestsState as? UiState.Success)?.data ?: emptyList()
    val activeAssigned = assignedRequests.firstOrNull {
        it.parsedStatus() == RequestStatus.ACCEPTED || it.parsedStatus() == RequestStatus.IN_PROGRESS
    }

    // Automatically observe PII contact details as soon as nurse has an active accepted case!
    LaunchedEffect(activeAssigned?.id) {
        viewModel.selectRequestForContactDetails(activeAssigned?.id)
    }

    // Trigger subtle haptic alert whenever new OPEN requests broadcast while online
    val haptics = LocalHapticFeedback.current
    var previousOpenCount by remember { mutableIntStateOf(0) }
    LaunchedEffect(openRequests.size, nurse.online, hasActiveSubscription) {
        if (hasActiveSubscription && nurse.online && openRequests.size > previousOpenCount) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        previousOpenCount = openRequests.size
    }

    Scaffold(
        topBar = {
            RiaayatiTopBar(
                title = nurse.fullName,
                subtitle = "${nurse.serviceArea} • خبرة ${nurse.experienceYears} سنوات",
                roleBadge = "الممرض",
                onSignOutClick = onSignOutClick
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            if (!hasActiveSubscription) {
                // Requirement 2: Interface locked & stops receiving requests until Admin manually reactivates after payment!
                SubscriptionLockedWorkspace(
                    nurse = nurse,
                    payments = (nursePaymentsState as? UiState.Success)?.data ?: emptyList(),
                    isSubmitting = isSubmitting,
                    onSubmitPayment = { plan, method, reference ->
                        viewModel.submitSubscriptionPayment(
                            nurse = nurse,
                            planLabel = plan.label,
                            requestedDays = plan.days,
                            amountLabel = plan.amount,
                            paymentMethod = method,
                            referenceNumber = reference
                        )
                    }
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 640.dp)
                ) {
                    item {
                        NurseStatusAndOnlineCard(
                            nurse = nurse,
                            remainingDays = nurse.remainingSubscriptionDays(nowMs),
                            isSubmitting = isSubmitting,
                            onToggleOnline = { online ->
                                viewModel.toggleNurseOnline(nurse, online)
                            },
                            onEditProfile = { showEditDialog = true }
                        )
                    }

                    // Active accepted case + immediate PII exchange (Requirement 4)
                    if (activeAssigned != null) {
                        item {
                            ActiveAcceptedCaseCard(
                                request = activeAssigned,
                                contactDetailsState = selectedContactState,
                                isSubmitting = isSubmitting,
                                onStartVisit = {
                                    viewModel.advanceRequestStatus(activeAssigned.id, RequestStatus.IN_PROGRESS)
                                },
                                onCompleteVisit = {
                                    viewModel.advanceRequestStatus(activeAssigned.id, RequestStatus.COMPLETED)
                                }
                            )
                        }
                    }

                    // Requirement 3: Live race broadcast only when online
                    item {
                        AnimatedVisibility(visible = nurse.online && openRequests.isNotEmpty()) {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.NotificationsActive,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary
                                    )
                                    Text(
                                        text = "إشعار فوري: يوجد ${openRequests.size} طلب متاح الآن! أول ممرض يضغط على القبول يتولى الحالة فوراً.",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                            }
                        }
                    }

                    item {
                        Text(
                            text = "ساحة السباق الفوري — الطلبات المتاحة",
                            style = MaterialTheme.typography.titleLarge
                        )
                    }

                    if (!nurse.online) {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "حالتك الآن: غير متصل (أوفلاين)",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = "الخدمة متاحة للممرضين المتصلين (أونلاين) فقط. فعّل زر الاتصال بالأعلى لتلقي إشعارات الطلبات الفورية.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Button(
                                        onClick = { viewModel.toggleNurseOnline(nurse, true) },
                                        enabled = !isSubmitting,
                                        modifier = Modifier.testTag("go_online_button")
                                    ) {
                                        Text("تحويل إلى متصل (أونلاين)")
                                    }
                                }
                            }
                        }
                    } else {
                        when (val state = openRequestsState) {
                            is UiState.Loading -> {
                                item {
                                    Box(Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                                        CircularProgressIndicator()
                                    }
                                }
                            }

                            is UiState.Error -> {
                                item {
                                    Text(state.message, color = MaterialTheme.colorScheme.error)
                                }
                            }

                            is UiState.Success -> {
                                if (state.data.isEmpty()) {
                                    item {
                                        Card(
                                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier.fillMaxWidth().padding(24.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Bolt,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(36.dp)
                                                )
                                                Text("بانتظار طلبات جديدة...", style = MaterialTheme.typography.titleMedium)
                                                Text(
                                                    "أنت متصل الآن. فور إرسال أي زبون لطلب خدمة سيظهر هنا فوراً.",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    items(state.data, key = { it.id }) { req ->
                                        OpenRaceRequestCard(
                                            request = req,
                                            isSubmitting = isSubmitting,
                                            onAcceptRace = {
                                                viewModel.acceptServiceRequest(req.id, nurse)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    val completedCases = assignedRequests.filter { it.parsedStatus() == RequestStatus.COMPLETED }
                    if (completedCases.isNotEmpty()) {
                        item {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "سجل الحالات المكتملة (${completedCases.size})",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        items(completedCases.take(5), key = { "done_${it.id}" }) { doneReq ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(doneReq.serviceType, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            "${doneReq.areaDistrict} • ${formatArabicTimestamp(doneReq.completedAt)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    StatusPill(
                                        text = "مكتملة",
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditDialog) {
        EditNurseProfileDialog(
            nurse = nurse,
            isSubmitting = isSubmitting,
            onDismiss = { showEditDialog = false },
            onSave = { name, qual, years, summary, area, cert ->
                viewModel.updateNurseProfile(nurse, name, qual, years, summary, area, cert) {
                    showEditDialog = false
                }
            }
        )
    }
}

@Composable
private fun SubscriptionLockedWorkspace(
    nurse: UserAccount,
    payments: List<SubscriptionPayment>,
    isSubmitting: Boolean,
    onSubmitPayment: (SubscriptionPlanOption, String, String) -> Unit
) {
    var selectedPlan by remember { mutableStateOf(SUBSCRIPTION_PLANS.first()) }
    var paymentMethod by remember { mutableStateOf("تحويل مصرفي / محفظة") }
    var referenceNumber by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }

    val status = nurse.parsedSubscriptionStatus()
    val lockHeadline = when (status) {
        SubscriptionStatus.PENDING_PAYMENT -> "الواجهة مغلقة — بانتظار تفعيل الاشتراك"
        SubscriptionStatus.EXPIRED -> "الواجهة مغلقة — انتهت فترة الاشتراك"
        SubscriptionStatus.SUSPENDED -> "الواجهة مغلقة — تم إيقاف الحساب من الإدارة"
        SubscriptionStatus.ACTIVE -> "الواجهة مغلقة — انتهت صلاحية الاشتراك"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .widthIn(max = 600.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
            shape = MaterialTheme.shapes.large,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(28.dp)
                    )
                    Text(
                        text = lockHeadline,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "تم إيقاف استقبال الطلبات وإغلاق واجهة السباق تلقائياً. لا يُعاد تفعيل حسابك إلا يدوياً بواسطة المدير بعد التأكد من استلام الدفع.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (!nurse.lastPaymentNote.isNullOrBlank()) {
                    Text(
                        text = "ملاحظة الإدارة: ${nurse.lastPaymentNote}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = MaterialTheme.shapes.large,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Payment, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("إرسال تأكيد دفع الاشتراك للمدير", style = MaterialTheme.typography.titleMedium)
                }

                Text("اختر باقة الاشتراك:", style = MaterialTheme.typography.titleSmall)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SUBSCRIPTION_PLANS.forEach { plan ->
                        val selected = selectedPlan == plan
                        Surface(
                            onClick = { selectedPlan = plan },
                            shape = MaterialTheme.shapes.medium,
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            border = BorderStroke(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(plan.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                Text(plan.amount, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = paymentMethod,
                    onValueChange = { paymentMethod = it },
                    label = { Text("طريقة الدفع (تحويل مصرفي / محفظة / نقدي) *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = referenceNumber,
                    onValueChange = { referenceNumber = it },
                    label = { Text("رقم الإيصال أو رمز الحوالة المالية *") },
                    leadingIcon = { Icon(Icons.Default.ReceiptLong, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("payment_reference_input")
                )

                if (!localError.isNullOrBlank()) {
                    Text(localError ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }

                Button(
                    onClick = {
                        when {
                            paymentMethod.trim().length < 2 -> localError = "يرجى إدخال طريقة الدفع."
                            referenceNumber.trim().length < 2 -> localError = "يرجى إدخال رقم الإيصال أو المرجع المالي."
                            else -> {
                                localError = null
                                onSubmitPayment(selectedPlan, paymentMethod, referenceNumber)
                                referenceNumber = ""
                            }
                        }
                    },
                    enabled = !isSubmitting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("submit_payment_claim_button")
                ) {
                    if (isSubmitting) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                    } else {
                        Text("إرسال إثبات الدفع للمدير")
                    }
                }
            }
        }

        if (payments.isNotEmpty()) {
            Text("طلبات التفعيل المرسلة", style = MaterialTheme.typography.titleMedium)
            payments.forEach { pay ->
                val pStatus = pay.parsedStatus()
                val (bg, fg) = when (pStatus) {
                    PaymentStatus.PENDING -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
                    PaymentStatus.CONFIRMED -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
                    PaymentStatus.REJECTED -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.error
                }
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(pay.planLabel, style = MaterialTheme.typography.titleSmall)
                            StatusPill(text = pStatus.arabicLabel, containerColor = bg, contentColor = fg)
                        }
                        Text("المرجع: ${pay.referenceNumber} • ${pay.paymentMethod}", style = MaterialTheme.typography.bodySmall)
                        if (!pay.adminNote.isNullOrBlank()) {
                            Text("رد المدير: ${pay.adminNote}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NurseStatusAndOnlineCard(
    nurse: UserAccount,
    remainingDays: Long,
    isSubmitting: Boolean,
    onToggleOnline: (Boolean) -> Unit,
    onEditProfile: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (nurse.online) {
                MaterialTheme.colorScheme.tertiaryContainer
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Verified, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                    Column {
                        Text(
                            text = "اشتراك نشط (متبقي $remainingDays يوم)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "البريد الموثق: ${nurse.email}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(
                    onClick = onEditProfile,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Default.Edit, contentDescription = "تعديل ملف الممرض")
                }
            }

            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (nurse.online) "متصل (أونلاين)" else "غير متصل",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (nurse.online) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (nurse.online) "تستقبل إشعارات الطلبات الفورية الآن" else "فعّل الاتصال للدخول في سباق الطلبات",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = nurse.online,
                        onCheckedChange = onToggleOnline,
                        enabled = !isSubmitting,
                        modifier = Modifier.testTag("nurse_online_switch")
                    )
                }
            }
        }
    }
}

@Composable
private fun OpenRaceRequestCard(
    request: ServiceRequest,
    isSubmitting: Boolean,
    onAcceptRace: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        shape = MaterialTheme.shapes.medium,
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = request.serviceType,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                if (request.parsedUrgency() == RequestUrgency.URGENT) {
                    StatusPill(
                        text = "طلب عاجل",
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.error
                    )
                } else {
                    StatusPill(
                        text = "متاح للسباق",
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                Text("النطاق / الحي: ${request.areaDistrict}", style = MaterialTheme.typography.bodyMedium)
            }

            if (request.notes.isNotBlank()) {
                Text(
                    text = "التفاصيل: ${request.notes}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                text = "العميل: ${request.clientFirstName} • تظهر بيانات العنوان والهاتف فور القبول",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Button(
                onClick = onAcceptRace,
                enabled = !isSubmitting,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("accept_request_button_${request.id}")
            ) {
                Icon(Icons.Default.Bolt, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("قبول الحالة فوراً", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun ActiveAcceptedCaseCard(
    request: ServiceRequest,
    contactDetailsState: UiState<RequestContactDetails?>,
    isSubmitting: Boolean,
    onStartVisit: () -> Unit,
    onCompleteVisit: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "حالتك النشطة حالياً",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                StatusPill(
                    text = request.parsedStatus().arabicLabel,
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.primary
                )
            }

            Text(
                text = "${request.serviceType} — ${request.areaDistrict}",
                style = MaterialTheme.typography.titleSmall
            )
            if (request.notes.isNotBlank()) {
                Text(text = request.notes, style = MaterialTheme.typography.bodySmall)
            }

            // Requirement 4: Client PII immediately displayed upon acceptance
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "بيانات الزبون للتواصل المباشر",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )

                    when (contactDetailsState) {
                        is UiState.Loading -> {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp))
                        }

                        is UiState.Error -> {
                            Text(contactDetailsState.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        }

                        is UiState.Success -> {
                            val details = contactDetailsState.data
                            if (details == null) {
                                Text("جاري جلب بيانات التواصل...", style = MaterialTheme.typography.bodySmall)
                            } else {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                                    Text(details.fullName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.Home, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                                        Text(details.exactAddress, style = MaterialTheme.typography.bodyMedium)
                                    }
                                    IconButton(
                                        onClick = { clipboard.setText(AnnotatedString(details.exactAddress)) },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(Icons.Default.ContentCopy, contentDescription = "نسخ العنوان")
                                    }
                                }

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Button(
                                        onClick = {
                                            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${details.primaryPhone}"))
                                            context.startActivity(intent)
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("call_client_button")
                                    ) {
                                        Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("اتصال: ${details.primaryPhone}", maxLines = 1)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            val digits = details.whatsappNumber.filter { it.isDigit() }
                                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$digits"))
                                            context.startActivity(intent)
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("whatsapp_client_button")
                                    ) {
                                        Icon(Icons.Default.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("واتساب: ${details.whatsappNumber}", maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                if (request.parsedStatus() == RequestStatus.ACCEPTED) {
                    Button(
                        onClick = onStartVisit,
                        enabled = !isSubmitting,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("start_visit_button")
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("بدء الزيارة")
                    }
                }
                Button(
                    onClick = onCompleteVisit,
                    enabled = !isSubmitting,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("complete_visit_button")
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("إنهاء الخدمة")
                }
            }
        }
    }
}

@Composable
private fun EditNurseProfileDialog(
    nurse: UserAccount,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, Int, String, String, String?) -> Unit
) {
    var name by remember { mutableStateOf(nurse.fullName) }
    var qualifications by remember { mutableStateOf(nurse.qualifications) }
    var expYears by remember { mutableStateOf(nurse.experienceYears.toString()) }
    var expSummary by remember { mutableStateOf(nurse.experienceSummary) }
    var area by remember { mutableStateOf(nurse.serviceArea) }
    var certNote by remember { mutableStateOf(nurse.certificateNote.orEmpty()) }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تحديث بيانات الممرض") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("الاسم الكامل") }, singleLine = true)
                OutlinedTextField(value = qualifications, onValueChange = { qualifications = it }, label = { Text("الشهادات والمؤهلات") }, minLines = 2)
                OutlinedTextField(
                    value = expYears,
                    onValueChange = { expYears = it.filter { c -> c.isDigit() }.take(2) },
                    label = { Text("سنوات الخبرة") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
                OutlinedTextField(value = expSummary, onValueChange = { expSummary = it }, label = { Text("ملخص الخبرات") }, minLines = 2)
                OutlinedTextField(value = area, onValueChange = { area = it }, label = { Text("النطاق الجغرافي") }, singleLine = true)
                OutlinedTextField(value = certNote, onValueChange = { certNote = it }, label = { Text("مرجع الشهادة (اختياري)") }, singleLine = true)
                if (!err.isNullOrBlank()) {
                    Text(err ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val yrs = expYears.toIntOrNull()
                    when {
                        name.trim().length < 2 -> err = "الاسم قصير جداً."
                        qualifications.trim().length < 3 -> err = "الشهادات مطلوبة."
                        yrs == null || yrs !in 0..60 -> err = "سنوات خبرة غير صالحة."
                        expSummary.trim().length < 3 -> err = "ملخص الخبرات مطلوب."
                        area.trim().length < 2 -> err = "النطاق الجغرافي مطلوب."
                        else -> onSave(name, qualifications, yrs, expSummary, area, certNote.ifBlank { null })
                    }
                },
                enabled = !isSubmitting
            ) { Text("حفظ") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}
