package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.auth.signOutUser
import com.example.data.model.UserAccount
import com.example.data.model.UserRole
import com.example.data.repository.NursingRepository
import com.example.ui.components.ActionBannerHost
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ClientDashboardScreen
import com.example.ui.screens.NurseDashboardScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.theme.RiaayatiTheme
import com.example.ui.viewmodel.NursingViewModel
import com.example.ui.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            RiaayatiTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background
                    ) {
                        RiaayatiAppRoot()
                    }
                }
            }
        }
    }
}

@Composable
fun RiaayatiAppRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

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
        val email = user.email.orEmpty()
        val isVerified = user.isEmailVerified
        key(uid) {
            AuthenticatedNursingWorkspace(
                currentUserId = uid,
                userEmail = email,
                isEmailVerified = isVerified
            )
        }
    }
}

@Composable
private fun AuthenticatedNursingWorkspace(
    currentUserId: String,
    userEmail: String,
    isEmailVerified: Boolean
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: NursingViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                NursingViewModel(
                    repository = NursingRepository(db),
                    currentUserId = currentUserId,
                    userEmail = userEmail,
                    isEmailVerified = isEmailVerified
                )
            }
        }
    )

    val profileState by viewModel.userProfileState.collectAsStateWithLifecycle()
    val isAdminEligible by viewModel.isAdminEligible.collectAsStateWithLifecycle()
    val isSubmitting by viewModel.isSubmitting.collectAsStateWithLifecycle()
    val banner by viewModel.banner.collectAsStateWithLifecycle()

    val performSignOut: () -> Unit = {
        signOutUser(
            credentialManager = credentialManager,
            scope = scope
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        when (val state = profileState) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }

            is UiState.Error -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = state.message,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Button(
                            onClick = performSignOut,
                            modifier = Modifier.padding(top = 16.dp)
                        ) {
                            Text("تسجيل الخروج")
                        }
                    }
                }
            }

            is UiState.Success -> {
                val account: UserAccount? = state.data
                when {
                    account == null -> {
                        OnboardingScreen(
                            viewModel = viewModel,
                            isAdminEligible = isAdminEligible,
                            isSubmitting = isSubmitting,
                            onSignOutClick = performSignOut
                        )
                    }

                    account.parsedRole() == UserRole.ADMIN || (isAdminEligible && account.parsedRole() == UserRole.ADMIN) -> {
                        AdminDashboardScreen(
                            adminEmail = userEmail,
                            viewModel = viewModel,
                            isSubmitting = isSubmitting,
                            onSignOutClick = performSignOut
                        )
                    }

                    account.parsedRole() == UserRole.NURSE -> {
                        NurseDashboardScreen(
                            nurse = account,
                            viewModel = viewModel,
                            isSubmitting = isSubmitting,
                            onSignOutClick = performSignOut
                        )
                    }

                    else -> {
                        ClientDashboardScreen(
                            client = account,
                            viewModel = viewModel,
                            isSubmitting = isSubmitting,
                            onSignOutClick = performSignOut
                        )
                    }
                }
            }
        }

        ActionBannerHost(
            banner = banner,
            onDismiss = viewModel::clearBanner,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
        )
    }
}
