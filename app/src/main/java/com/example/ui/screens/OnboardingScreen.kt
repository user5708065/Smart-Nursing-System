package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WorkHistory
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.UserRole
import com.example.ui.components.RiaayatiTopBar
import com.example.ui.components.StatusPill
import com.example.ui.viewmodel.NursingViewModel

@Composable
fun OnboardingScreen(
    viewModel: NursingViewModel,
    isAdminEligible: Boolean,
    isSubmitting: Boolean,
    onSignOutClick: () -> Unit
) {
    var selectedRole by remember { mutableStateOf(UserRole.CLIENT) }

    // Client mandatory registration fields
    var clientFullName by remember { mutableStateOf("") }
    var clientAddress by remember { mutableStateOf("") }
    var clientPrimaryPhone by remember { mutableStateOf("") }
    var clientWhatsapp by remember { mutableStateOf("") }

    // Nurse registration fields
    var nurseFullName by remember { mutableStateOf("") }
    var nurseQualifications by remember { mutableStateOf("") }
    var nurseExpYearsText by remember { mutableStateOf("") }
    var nurseExpSummary by remember { mutableStateOf("") }
    var nurseServiceArea by remember { mutableStateOf("") }
    var nurseCertNote by remember { mutableStateOf("") }

    var validationError by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            RiaayatiTopBar(
                title = "إتمام التسجيل",
                subtitle = viewModel.userEmail,
                roleBadge = "حساب جديد",
                onSignOutClick = onSignOutClick
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
                .widthIn(max = 600.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (isAdminEligible) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer
                    ),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AdminPanelSettings,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary
                            )
                            Text(
                                text = "تم التعرف على حساب المدير الرئيسي",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                        Text(
                            text = "يمكنك الدخول مباشرة إلى لوحة الإدارة لتفعيل اشتراكات الممرضين ومراقبة الطلبات.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Button(
                            onClick = { viewModel.registerAdminProfile("مدير النظام") },
                            enabled = !isSubmitting,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("register_admin_button")
                        ) {
                            Text("الدخول بصلاحية مدير النظام")
                        }
                    }
                }
            }

            Text(
                text = "اختر دورك في النظام",
                style = MaterialTheme.typography.titleLarge
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                RoleChoiceCard(
                    title = "زبون",
                    subtitle = "طلب رعاية منزلية",
                    icon = Icons.Default.Person,
                    selected = selectedRole == UserRole.CLIENT,
                    onClick = {
                        selectedRole = UserRole.CLIENT
                        validationError = null
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("select_role_client")
                )
                RoleChoiceCard(
                    title = "ممرض",
                    subtitle = "تقديم خدمات تمريض",
                    icon = Icons.Default.MedicalServices,
                    selected = selectedRole == UserRole.NURSE,
                    onClick = {
                        selectedRole = UserRole.NURSE
                        validationError = null
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("select_role_nurse")
                )
            }

            if (!validationError.isNullOrBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = validationError ?: "",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            if (selectedRole == UserRole.CLIENT) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "بيانات تسجيل الزبون (إلزامية)",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "تُحفظ بياناتك بسرية تامة ولا تظهر إلا للممرض الذي يقبل طلبك فور القبول.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        OutlinedTextField(
                            value = clientFullName,
                            onValueChange = { clientFullName = it },
                            label = { Text("الاسم الكامل *") },
                            leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("client_full_name_input")
                        )
                        OutlinedTextField(
                            value = clientAddress,
                            onValueChange = { clientAddress = it },
                            label = { Text("العنوان السكني الدقيق (الحي، الشارع، رقم المنزل) *") },
                            leadingIcon = { Icon(Icons.Default.Home, contentDescription = null) },
                            minLines = 2,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("client_address_input")
                        )
                        OutlinedTextField(
                            value = clientPrimaryPhone,
                            onValueChange = { clientPrimaryPhone = it },
                            label = { Text("رقم الهاتف الأساسي *") },
                            leadingIcon = { Icon(Icons.Default.Call, contentDescription = null) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("client_phone_input")
                        )
                        OutlinedTextField(
                            value = clientWhatsapp,
                            onValueChange = { clientWhatsapp = it },
                            label = { Text("رقم الواتساب *") },
                            leadingIcon = { Icon(Icons.Default.Call, contentDescription = null) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("client_whatsapp_input")
                        )

                        OutlinedButton(
                            onClick = {
                                if (clientPrimaryPhone.isNotBlank()) {
                                    clientWhatsapp = clientPrimaryPhone
                                }
                            },
                            modifier = Modifier.align(Alignment.End)
                        ) {
                            Text("نسخ رقم الهاتف إلى الواتساب")
                        }

                        Button(
                            onClick = {
                                when {
                                    clientFullName.trim().length < 2 ->
                                        validationError = "يرجى إدخال الاسم الكامل (حرفين على الأقل)."
                                    clientAddress.trim().length < 5 ->
                                        validationError = "يرجى إدخال عنوان سكني دقيق (5 أحرف على الأقل)."
                                    clientPrimaryPhone.trim().length < 7 ->
                                        validationError = "يرجى إدخال رقم هاتف أساسي صحيح (7 أرقام على الأقل)."
                                    clientWhatsapp.trim().length < 7 ->
                                        validationError = "يرجى إدخال رقم واتساب صحيح (7 أرقام على الأقل)."
                                    else -> {
                                        validationError = null
                                        viewModel.registerClient(
                                            fullName = clientFullName,
                                            exactAddress = clientAddress,
                                            primaryPhone = clientPrimaryPhone,
                                            whatsappNumber = clientWhatsapp
                                        )
                                    }
                                }
                            },
                            enabled = !isSubmitting,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("submit_client_registration")
                        ) {
                            if (isSubmitting) {
                                CircularProgressIndicator(
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(20.dp)
                                )
                            } else {
                                Text("إتمام تسجيل الزبون", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            } else {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "توثيق وبيانات تسجيل الممرض",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )

                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Verified,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.tertiary
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (viewModel.isEmailVerified) "البريد الإلكتروني موثق عبر Google" else "البريد الإلكتروني غير موثق",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                    Text(
                                        text = viewModel.userEmail,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                }
                                StatusPill(
                                    text = if (viewModel.isEmailVerified) "موثق ✓" else "مطلوب التوثيق",
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    contentColor = MaterialTheme.colorScheme.tertiary
                                )
                            }
                        }

                        OutlinedTextField(
                            value = nurseFullName,
                            onValueChange = { nurseFullName = it },
                            label = { Text("الاسم الكامل *") },
                            leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("nurse_full_name_input")
                        )
                        OutlinedTextField(
                            value = nurseQualifications,
                            onValueChange = { nurseQualifications = it },
                            label = { Text("الشهادات والمؤهلات العلمية *") },
                            leadingIcon = { Icon(Icons.Default.School, contentDescription = null) },
                            minLines = 2,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("nurse_qualifications_input")
                        )
                        OutlinedTextField(
                            value = nurseExpYearsText,
                            onValueChange = { input ->
                                nurseExpYearsText = input.filter { it.isDigit() }.take(2)
                            },
                            label = { Text("سنوات الخبرة *") },
                            leadingIcon = { Icon(Icons.Default.WorkHistory, contentDescription = null) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("nurse_experience_years_input")
                        )
                        OutlinedTextField(
                            value = nurseExpSummary,
                            onValueChange = { nurseExpSummary = it },
                            label = { Text("تفاصيل الخبرات والمهارات التمريضية *") },
                            leadingIcon = { Icon(Icons.Default.Badge, contentDescription = null) },
                            minLines = 2,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("nurse_experience_summary_input")
                        )
                        OutlinedTextField(
                            value = nurseServiceArea,
                            onValueChange = { nurseServiceArea = it },
                            label = { Text("النطاق الجغرافي (المدينة / الأحياء المغطاة) *") },
                            leadingIcon = { Icon(Icons.Default.LocationOn, contentDescription = null) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("nurse_service_area_input")
                        )
                        OutlinedTextField(
                            value = nurseCertNote,
                            onValueChange = { nurseCertNote = it },
                            label = { Text("رقم الترخيص الطبي / مرجع الشهادة (اختياري)") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("nurse_cert_note_input")
                        )

                        Button(
                            onClick = {
                                val years = nurseExpYearsText.toIntOrNull()
                                when {
                                    !viewModel.isEmailVerified ->
                                        validationError = "يجب أن يكون البريد الإلكتروني موثقاً."
                                    nurseFullName.trim().length < 2 ->
                                        validationError = "يرجى إدخال الاسم الكامل."
                                    nurseQualifications.trim().length < 3 ->
                                        validationError = "يرجى إدخال الشهادات العلمية."
                                    years == null || years !in 0..60 ->
                                        validationError = "يرجى إدخال سنوات خبرة صحيحة (0 - 60)."
                                    nurseExpSummary.trim().length < 3 ->
                                        validationError = "يرجى إدخال ملخص الخبرات العملية."
                                    nurseServiceArea.trim().length < 2 ->
                                        validationError = "يرجى تحديد النطاق الجغرافي."
                                    else -> {
                                        validationError = null
                                        viewModel.registerNurse(
                                            fullName = nurseFullName,
                                            qualifications = nurseQualifications,
                                            experienceYears = years,
                                            experienceSummary = nurseExpSummary,
                                            serviceArea = nurseServiceArea,
                                            certificateNote = nurseCertNote
                                        )
                                    }
                                }
                            },
                            enabled = !isSubmitting,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("submit_nurse_registration")
                        ) {
                            if (isSubmitting) {
                                CircularProgressIndicator(
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(20.dp)
                                )
                            } else {
                                Text("تسجيل حساب الممرض", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RoleChoiceCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = if (selected) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
        ),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(30.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
