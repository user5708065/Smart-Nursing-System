package com.example.ui.screens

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.PaymentStatus
import com.example.data.model.RequestStatus
import com.example.data.model.ServiceRequest
import com.example.data.model.SubscriptionPayment
import com.example.data.model.SubscriptionStatus
import com.example.data.model.UserAccount
import com.example.data.model.UserRole
import com.example.ui.components.RiaayatiTopBar
import com.example.ui.components.StatusPill
import com.example.ui.components.formatArabicTimestamp
import com.example.ui.viewmodel.NursingViewModel
import com.example.ui.viewmodel.UiState

@Composable
fun AdminDashboardScreen(
    adminEmail: String,
    viewModel: NursingViewModel,
    isSubmitting: Boolean,
    onSignOutClick: () -> Unit
) {
    val usersState by viewModel.adminAllUsersState.collectAsStateWithLifecycle()
    val requestsState by viewModel.adminAllRequestsState.collectAsStateWithLifecycle()
    val paymentsState by viewModel.adminAllPaymentsState.collectAsStateWithLifecycle()
    val nowMs by viewModel.currentTimeMillis.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }

    val users = (usersState as? UiState.Success)?.data ?: emptyList()
    val nurses = remember(users) { users.filter { it.parsedRole() == UserRole.NURSE } }
    val requests = (requestsState as? UiState.Success)?.data ?: emptyList()
    val payments = (paymentsState as? UiState.Success)?.data ?: emptyList()

    val pendingPaymentsCount = payments.count { it.parsedStatus() == PaymentStatus.PENDING }
    val onlineNursesCount = nurses.count { it.online && it.hasActiveSubscription(nowMs) }
    val openOrActiveRequestsCount = requests.count {
        it.parsedStatus() == RequestStatus.OPEN ||
            it.parsedStatus() == RequestStatus.ACCEPTED ||
            it.parsedStatus() == RequestStatus.IN_PROGRESS
    }

    Scaffold(
        topBar = {
            RiaayatiTopBar(
                title = "لوحة تحكم المدير",
                subtitle = adminEmail,
                roleBadge = "المدير",
                onSignOutClick = onSignOutClick
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .widthIn(max = 720.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // KPI summary strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AdminKpiCard(
                    title = "ممرضون متصلون",
                    value = onlineNursesCount.toString(),
                    modifier = Modifier.weight(1f)
                )
                AdminKpiCard(
                    title = "مدفوعات معلقة",
                    value = pendingPaymentsCount.toString(),
                    highlight = pendingPaymentsCount > 0,
                    modifier = Modifier.weight(1f)
                )
                AdminKpiCard(
                    title = "طلبات نشطة",
                    value = openOrActiveRequestsCount.toString(),
                    modifier = Modifier.weight(1f)
                )
            }

            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("المدفوعات ($pendingPaymentsCount)") },
                    modifier = Modifier.testTag("admin_tab_payments")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("الممرضون (${nurses.size})") },
                    modifier = Modifier.testTag("admin_tab_nurses")
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("الطلبات (${requests.size})") },
                    modifier = Modifier.testTag("admin_tab_requests")
                )
            }

            when (selectedTab) {
                0 -> AdminPaymentsTab(
                    paymentsState = paymentsState,
                    nurses = nurses,
                    isSubmitting = isSubmitting,
                    onApprove = { payment, nurse ->
                        viewModel.adminActivateNurse(
                            nurse = nurse,
                            days = payment.requestedDays.toInt().coerceAtLeast(1),
                            paymentId = payment.id,
                            note = "تم التحقق من إيصال ${payment.referenceNumber} وتفعيل الاشتراك يدوياً"
                        )
                    },
                    onReject = { payment ->
                        viewModel.adminRejectPayment(payment.id, "تعذر التحقق من الحوالة المالية، يرجى إعادة الإرسال")
                    }
                )

                1 -> AdminNursesTab(
                    usersState = usersState,
                    nurses = nurses,
                    nowMs = nowMs,
                    isSubmitting = isSubmitting,
                    onActivate = { nurse, days ->
                        viewModel.adminActivateNurse(nurse, days)
                    },
                    onSuspendOrExpire = { nurse, targetStatus ->
                        viewModel.adminSuspendOrExpireNurse(
                            nurse = nurse,
                            newStatus = targetStatus,
                            reason = if (targetStatus == SubscriptionStatus.EXPIRED) {
                                "انتهت فترة الاشتراك وتم إغلاق الواجهة بواسطة المدير"
                            } else {
                                "تم إيقاف الحساب مؤقتاً بواسطة المدير"
                            }
                        )
                    }
                )

                2 -> AdminRequestsTab(requestsState = requestsState)
            }
        }
    }
}

@Composable
private fun AdminKpiCard(
    title: String,
    value: String,
    highlight: Boolean = false,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (highlight) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface
        ),
        shape = MaterialTheme.shapes.medium,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                color = if (highlight) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun AdminPaymentsTab(
    paymentsState: UiState<List<SubscriptionPayment>>,
    nurses: List<UserAccount>,
    isSubmitting: Boolean,
    onApprove: (SubscriptionPayment, UserAccount) -> Unit,
    onReject: (SubscriptionPayment) -> Unit
) {
    when (paymentsState) {
        is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        is UiState.Error -> Text(paymentsState.message, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(16.dp))
        is UiState.Success -> {
            if (paymentsState.data.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Payments, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(40.dp))
                        Text("لا توجد طلبات دفع اشتراك حالياً", style = MaterialTheme.typography.titleMedium)
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(paymentsState.data, key = { it.id }) { payment ->
                        val matchingNurse = nurses.firstOrNull { it.userId == payment.nurseId }
                        val pStatus = payment.parsedStatus()
                        val (bg, fg) = when (pStatus) {
                            PaymentStatus.PENDING -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
                            PaymentStatus.CONFIRMED -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
                            PaymentStatus.REJECTED -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.error
                        }
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(payment.nurseName, style = MaterialTheme.typography.titleMedium)
                                        Text(payment.nurseEmail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    StatusPill(text = pStatus.arabicLabel, containerColor = bg, contentColor = fg)
                                }

                                Text("${payment.planLabel} • ${payment.amountLabel}", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                                Text("الوسيلة: ${payment.paymentMethod} • رقم المرجع: ${payment.referenceNumber}", style = MaterialTheme.typography.bodyMedium)

                                if (matchingNurse != null) {
                                    Text(
                                        text = "النطاق: ${matchingNurse.serviceArea} • المؤهل: ${matchingNurse.qualifications}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                if (pStatus == PaymentStatus.PENDING && matchingNurse != null) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                        Button(
                                            onClick = { onApprove(payment, matchingNurse) },
                                            enabled = !isSubmitting,
                                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("admin_approve_payment_${payment.id}")
                                        ) {
                                            Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("تأكيد وتفعيل (${payment.requestedDays} يوم)")
                                        }
                                        OutlinedButton(
                                            onClick = { onReject(payment) },
                                            enabled = !isSubmitting,
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("رفض")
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

@Composable
private fun AdminNursesTab(
    usersState: UiState<List<UserAccount>>,
    nurses: List<UserAccount>,
    nowMs: Long,
    isSubmitting: Boolean,
    onActivate: (UserAccount, Int) -> Unit,
    onSuspendOrExpire: (UserAccount, SubscriptionStatus) -> Unit
) {
    when (usersState) {
        is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        is UiState.Error -> Text(usersState.message, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(16.dp))
        is UiState.Success -> {
            if (nurses.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text("لا يوجد ممرضون مسجلون بعد", style = MaterialTheme.typography.titleMedium)
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(nurses, key = { it.userId }) { nurse ->
                        val isActive = nurse.hasActiveSubscription(nowMs)
                        val remaining = nurse.remainingSubscriptionDays(nowMs)
                        val (bg, fg) = if (isActive) {
                            MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.error
                        }

                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(nurse.fullName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                            if (nurse.emailVerified) {
                                                Icon(Icons.Default.Verified, contentDescription = "موثق", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                            }
                                        }
                                        Text(nurse.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    StatusPill(
                                        text = if (isActive) "نشط ($remaining يوم)" else nurse.parsedSubscriptionStatus().arabicLabel,
                                        containerColor = bg,
                                        contentColor = fg
                                    )
                                }

                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Default.School, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                    Text("${nurse.qualifications} • خبرة ${nurse.experienceYears} سنوات", style = MaterialTheme.typography.bodySmall)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                    Text(
                                        "النطاق: ${nurse.serviceArea} • الحالة: ${if (nurse.online && isActive) "متصل (أونلاين)" else "غير متصل"}",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                if (!nurse.certificateNote.isNullOrBlank()) {
                                    Text("رقم الترخيص: ${nurse.certificateNote}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    Button(
                                        onClick = { onActivate(nurse, 30) },
                                        enabled = !isSubmitting,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("admin_activate_30_${nurse.userId}")
                                    ) {
                                        Text(if (isActive) "تمديد 30 يوم" else "تفعيل 30 يوم")
                                    }
                                    if (isActive) {
                                        OutlinedButton(
                                            onClick = { onSuspendOrExpire(nurse, SubscriptionStatus.EXPIRED) },
                                            enabled = !isSubmitting,
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("admin_expire_${nurse.userId}")
                                        ) {
                                            Icon(Icons.Default.Block, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("إنهاء وإغلاق")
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

@Composable
private fun AdminRequestsTab(requestsState: UiState<List<ServiceRequest>>) {
    when (requestsState) {
        is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        is UiState.Error -> Text(requestsState.message, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(16.dp))
        is UiState.Success -> {
            if (requestsState.data.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.MedicalServices, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(40.dp))
                        Text("لا توجد طلبات خدمة مسجلة بعد", style = MaterialTheme.typography.titleMedium)
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(requestsState.data, key = { it.id }) { req ->
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 1.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(req.serviceType, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    StatusPill(
                                        text = req.parsedStatus().arabicLabel,
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                                Text("الزبون: ${req.clientFirstName} • الحي: ${req.areaDistrict}", style = MaterialTheme.typography.bodySmall)
                                if (!req.assignedNurseName.isNullOrBlank()) {
                                    Text("الممرض: ${req.assignedNurseName}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                }
                                Text(formatArabicTimestamp(req.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}
