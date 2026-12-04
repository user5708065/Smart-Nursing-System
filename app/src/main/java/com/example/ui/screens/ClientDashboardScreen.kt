package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.NursePresence
import com.example.data.model.RequestStatus
import com.example.data.model.RequestUrgency
import com.example.data.model.ServiceRequest
import com.example.data.model.UserAccount
import com.example.ui.components.HeroBannerCard
import com.example.ui.components.RiaayatiTopBar
import com.example.ui.components.StatusPill
import com.example.ui.components.formatArabicTimestamp
import com.example.ui.viewmodel.NursingViewModel
import com.example.ui.viewmodel.UiState

private val NURSING_SERVICE_TYPES = listOf(
    "تضميد جروح وغيار طبي",
    "حقن عضلي / وريدي ومحاليل",
    "قياس علامات حيوية وسكر",
    "رعاية مسنين منزلية",
    "عناية ما بعد العمليات",
    "سحب عينات مخبرية"
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ClientDashboardScreen(
    client: UserAccount,
    viewModel: NursingViewModel,
    isSubmitting: Boolean,
    onSignOutClick: () -> Unit
) {
    val onlineNursesState by viewModel.onlineNursesState.collectAsStateWithLifecycle()
    val clientRequestsState by viewModel.clientRequestsState.collectAsStateWithLifecycle()

    var showNewRequestSheet by remember { mutableStateOf(false) }
    var showEditProfileDialog by remember { mutableStateOf(false) }

    val onlineNurses = (onlineNursesState as? UiState.Success)?.data ?: emptyList()

    Scaffold(
        topBar = {
            RiaayatiTopBar(
                title = client.fullName,
                subtitle = client.exactAddress,
                roleBadge = "الزبون",
                onSignOutClick = onSignOutClick
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showNewRequestSheet = true },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("طلب خدمة تمريض") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("new_request_fab")
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp)
            ) {
                item {
                    HeroBannerCard(
                        headline = "رعاية تمريضية تصلك إلى منزلك",
                        caption = "يصل طلبك فوراً لجميع الممرضين المتصلين وأول من يقبله يتولى زيارتك مباشرة."
                    )
                }

                item {
                    OnlineAvailabilityCard(
                        onlineNurses = onlineNurses,
                        isLoading = onlineNursesState is UiState.Loading
                    )
                }

                item {
                    ClientContactSummaryCard(
                        client = client,
                        onEditClick = { showEditProfileDialog = true }
                    )
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "طلباتي وحالة الاستجابة",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Button(
                            onClick = { showNewRequestSheet = true },
                            modifier = Modifier.testTag("quick_new_request_button")
                        ) {
                            Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("طلب جديد")
                        }
                    }
                }

                when (val state = clientRequestsState) {
                    is UiState.Loading -> {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator()
                            }
                        }
                    }

                    is UiState.Error -> {
                        item {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = state.message,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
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
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(24.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.MedicalServices,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(40.dp)
                                        )
                                        Text(
                                            text = "لا توجد طلبات تمريض حالياً",
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        Text(
                                            text = "اضغط على زر «طلب خدمة تمريض» لإرسال إشعار فوري للممرضين المتصلين.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        } else {
                            items(state.data, key = { it.id }) { request ->
                                ClientRequestCard(
                                    request = request,
                                    isSubmitting = isSubmitting,
                                    onCancel = {
                                        viewModel.advanceRequestStatus(request.id, RequestStatus.CANCELLED)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewRequestSheet) {
        NewRequestBottomSheet(
            client = client,
            onlineCount = onlineNurses.size,
            isSubmitting = isSubmitting,
            onDismiss = { showNewRequestSheet = false },
            onSubmit = { serviceType, areaDistrict, urgency, notes ->
                viewModel.createServiceRequest(
                    client = client,
                    serviceType = serviceType,
                    areaDistrict = areaDistrict,
                    urgency = urgency,
                    notes = notes,
                    onDone = { showNewRequestSheet = false }
                )
            }
        )
    }

    if (showEditProfileDialog) {
        EditClientProfileDialog(
            client = client,
            isSubmitting = isSubmitting,
            onDismiss = { showEditProfileDialog = false },
            onSave = { name, address, phone, wa ->
                viewModel.updateClientProfile(name, address, phone, wa) {
                    showEditProfileDialog = false
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OnlineAvailabilityCard(
    onlineNurses: List<NursePresence>,
    isLoading: Boolean
) {
    val activeAreas = remember(onlineNurses) {
        onlineNurses.map { it.serviceArea }.filter { it.isNotBlank() }.distinct().take(4)
    }
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (onlineNurses.isNotEmpty()) {
                MaterialTheme.colorScheme.tertiaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            }
        ),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (onlineNurses.isNotEmpty()) Icons.Default.CheckCircle else Icons.Default.Warning,
                        contentDescription = null,
                        tint = if (onlineNurses.isNotEmpty()) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = if (isLoading) {
                            "جاري فحص الممرضين المتصلين..."
                        } else if (onlineNurses.isNotEmpty()) {
                            "متاح الآن: ${onlineNurses.size} ممرض متصل (أونلاين)"
                        } else {
                            "لا يوجد ممرضون متصلون حالياً"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            if (activeAreas.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    activeAreas.forEach { area ->
                        StatusPill(
                            text = area,
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ClientContactSummaryCard(
    client: UserAccount,
    onEditClick: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "بيانات التواصل المسجلة",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                IconButton(
                    onClick = onEditClick,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("edit_client_profile_button")
                ) {
                    Icon(Icons.Default.Edit, contentDescription = "تعديل بياناتي")
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Default.Home, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(text = client.exactAddress, style = MaterialTheme.typography.bodyMedium)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(text = "هاتف: ${client.primaryPhone}", style = MaterialTheme.typography.bodySmall)
                }
                Text(text = "واتساب: ${client.whatsappNumber}", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun ClientRequestCard(
    request: ServiceRequest,
    isSubmitting: Boolean,
    onCancel: () -> Unit
) {
    val status = request.parsedStatus()
    val urgency = request.parsedUrgency()

    val (pillBg, pillFg) = when (status) {
        RequestStatus.OPEN -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        RequestStatus.ACCEPTED, RequestStatus.IN_PROGRESS -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        RequestStatus.COMPLETED -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        RequestStatus.CANCELLED -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = MaterialTheme.shapes.medium,
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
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
                StatusPill(text = status.arabicLabel, containerColor = pillBg, contentColor = pillFg)
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                    Text(text = request.areaDistrict, style = MaterialTheme.typography.bodySmall)
                }
                if (urgency == RequestUrgency.URGENT) {
                    StatusPill(
                        text = "عاجل",
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.error
                    )
                }
            }

            if (request.notes.isNotBlank()) {
                Text(
                    text = request.notes,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (!request.assignedNurseName.isNullOrBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text(
                                text = "الممرض المسؤول: ${request.assignedNurseName}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            if (!request.assignedNurseArea.isNullOrBlank()) {
                                Text(
                                    text = "نطاق الخدمة: ${request.assignedNurseArea} • تم مشاركة عنوانك وأرقامك للتواصل المباشر",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = formatArabicTimestamp(request.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (status == RequestStatus.OPEN || status == RequestStatus.ACCEPTED) {
                    OutlinedButton(
                        onClick = onCancel,
                        enabled = !isSubmitting,
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Icon(Icons.Default.Cancel, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("إلغاء الطلب")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun NewRequestBottomSheet(
    client: UserAccount,
    onlineCount: Int,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (String, String, RequestUrgency, String) -> Unit
) {
    var selectedService by remember { mutableStateOf(NURSING_SERVICE_TYPES.first()) }
    var areaDistrict by remember { mutableStateOf(client.exactAddress.split("،").firstOrNull()?.trim().orEmpty()) }
    var urgency by remember { mutableStateOf(RequestUrgency.NORMAL) }
    var notes by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "طلب خدمة تمريض منزلية",
                style = MaterialTheme.typography.headlineSmall
            )
            Text(
                text = "سيُرسل إشعار فوري الآن إلى ($onlineCount) ممرض متصل. لن تظهر بياناتك الشخصية إلا للممرض الذي يقبل الحالة أولاً.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Text(text = "نوع الخدمة المطلوبة", style = MaterialTheme.typography.titleSmall)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                NURSING_SERVICE_TYPES.forEach { service ->
                    FilterChip(
                        selected = selectedService == service,
                        onClick = { selectedService = service },
                        label = { Text(service) }
                    )
                }
            }

            OutlinedTextField(
                value = areaDistrict,
                onValueChange = { areaDistrict = it },
                label = { Text("المنطقة / الحي العام (يظهر للممرضين في السباق) *") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("request_area_input")
            )

            Text(text = "مستوى الاستعجال", style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                RequestUrgency.entries.forEach { level ->
                    FilterChip(
                        selected = urgency == level,
                        onClick = { urgency = level },
                        label = { Text(level.arabicLabel) }
                    )
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it.take(500) },
                label = { Text("وصف مختصر للحالة أو الأدوات المطلوبة") },
                minLines = 2,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("request_notes_input")
            )

            if (!localError.isNullOrBlank()) {
                Text(
                    text = localError ?: "",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Button(
                onClick = {
                    if (areaDistrict.trim().length < 2) {
                        localError = "يرجى كتابة اسم الحي أو المنطقة."
                    } else {
                        localError = null
                        onSubmit(selectedService, areaDistrict, urgency, notes)
                    }
                },
                enabled = !isSubmitting,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("submit_service_request_button")
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp)
                    )
                } else {
                    Text("إرسال الطلب الفوري الآن", style = MaterialTheme.typography.labelLarge)
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun EditClientProfileDialog(
    client: UserAccount,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String) -> Unit
) {
    var fullName by remember { mutableStateOf(client.fullName) }
    var address by remember { mutableStateOf(client.exactAddress) }
    var phone by remember { mutableStateOf(client.primaryPhone) }
    var whatsapp by remember { mutableStateOf(client.whatsappNumber) }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تحديث بيانات الزبون") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it },
                    label = { Text("الاسم الكامل") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("العنوان السكني الدقيق") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("رقم الهاتف الأساسي") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = whatsapp,
                    onValueChange = { whatsapp = it },
                    label = { Text("رقم الواتساب") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (!err.isNullOrBlank()) {
                    Text(text = err ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when {
                        fullName.trim().length < 2 -> err = "الاسم قصير جداً."
                        address.trim().length < 5 -> err = "العنوان الدقيق مطلوب."
                        phone.trim().length < 7 -> err = "رقم الهاتف غير صالح."
                        whatsapp.trim().length < 7 -> err = "رقم الواتساب غير صالح."
                        else -> onSave(fullName, address, phone, whatsapp)
                    }
                },
                enabled = !isSubmitting
            ) {
                Text("حفظ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}
