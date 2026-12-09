package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.DirectionsBoat
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.GangaSailAdminRepository
import com.example.data.GangaSailRepository
import com.example.domain.UserProfile
import com.example.domain.UserRole
import com.example.ui.AgentDashboard
import com.example.ui.AuthScreen
import com.example.ui.BoatOwnerDashboard
import com.example.ui.CustomerBookingsTab
import com.example.ui.CustomerExploreTab
import com.example.ui.MainViewModel
import com.example.ui.RoleOnboardingScreen
import com.example.ui.StatusBadge
import com.example.ui.SuperAdminDashboard
import com.example.ui.SupportAndNotificationsTab
import com.example.ui.UiState
import com.example.ui.signOutUser
import com.example.ui.theme.GangaNavy
import com.example.ui.theme.GangaSailTheme
import com.example.ui.theme.KashiGold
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
            GangaSailTheme {
                GangaSailAppRoot()
            }
        }
    }
}

@Composable
fun GangaSailAppRoot() {
    var currentUser by remember { mutableStateOf<FirebaseUser?>(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            AuthenticatedGangaSailShell(
                uid = user.uid,
                email = user.email.orEmpty(),
                defaultName = user.displayName.orEmpty(),
                isEmailVerified = user.isEmailVerified
            )
        }
    }
}

private data class NavDestination(
    val title: String,
    val icon: ImageVector
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuthenticatedGangaSailShell(
    uid: String,
    email: String,
    defaultName: String,
    isEmailVerified: Boolean
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val viewModel: MainViewModel = viewModel(
        key = uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                val repo = GangaSailRepository(db)
                val adminRepo = GangaSailAdminRepository(db, repo)
                MainViewModel(repo, adminRepo, uid, email, isEmailVerified)
            }
        }
    )

    val profileState by viewModel.userProfileState.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()
    val actionError by viewModel.actionError.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(actionMessage, actionError) {
        val msg = actionError ?: actionMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedback()
        }
    }

    when (val state = profileState) {
        is UiState.Loading -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    Spacer(modifier = Modifier.size(12.dp))
                    Text("Loading GangaSail Varanasi...", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        is UiState.Error -> {
            Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(state.message, color = MaterialTheme.colorScheme.error)
                    Spacer(modifier = Modifier.size(12.dp))
                    androidx.compose.material3.Button(onClick = { signOutUser(credentialManager, scope) }) {
                        Text("Sign Out & Retry")
                    }
                }
            }
        }

        is UiState.Success -> {
            val profile: UserProfile? = state.data
            if (profile == null) {
                RoleOnboardingScreen(
                    email = email,
                    defaultName = defaultName,
                    isEmailVerified = isEmailVerified,
                    isSaving = isBusy,
                    errorMessage = actionError,
                    onCompleteRegistration = { role, name, phone, permit ->
                        viewModel.registerProfile(role, name, phone, permit)
                    },
                    onSignOut = { signOutUser(credentialManager, scope) }
                )
            } else if (!profile.active && profile.roleEnum() != UserRole.SUPER_ADMIN) {
                Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Account Suspended", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.error)
                        Spacer(modifier = Modifier.size(8.dp))
                        Text("Please contact GangaSail Varanasi Super Admin for account reinstatement.")
                        Spacer(modifier = Modifier.size(16.dp))
                        androidx.compose.material3.Button(onClick = { signOutUser(credentialManager, scope) }) {
                            Text("Sign Out")
                        }
                    }
                }
            } else {
                val role = profile.roleEnum()
                val destinations = remember(role, viewModel.isSuperAdminAccount) {
                    when {
                        role == UserRole.SUPER_ADMIN && viewModel.isSuperAdminAccount -> listOf(
                            NavDestination("Command", Icons.Default.AdminPanelSettings),
                            NavDestination("Explore", Icons.Default.Explore),
                            NavDestination("Support", Icons.Default.SupportAgent)
                        )
                        role == UserRole.BOAT_OWNER -> listOf(
                            NavDestination("Owner", Icons.Default.DirectionsBoat),
                            NavDestination("Explore", Icons.Default.Explore),
                            NavDestination("Support", Icons.Default.SupportAgent)
                        )
                        role == UserRole.AGENT -> listOf(
                            NavDestination("Agent", Icons.Default.Handshake),
                            NavDestination("Explore", Icons.Default.Explore),
                            NavDestination("Support", Icons.Default.SupportAgent)
                        )
                        else -> listOf(
                            NavDestination("Explore", Icons.Default.Explore),
                            NavDestination("Bookings", Icons.Default.ConfirmationNumber),
                            NavDestination("Support", Icons.Default.SupportAgent)
                        )
                    }
                }

                var selectedTab by remember(role) { mutableIntStateOf(0) }

                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val isWideScreen = maxWidth >= 840.dp

                    Scaffold(
                        contentWindowInsets = WindowInsets.safeDrawing,
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        topBar = {
                            TopAppBar(
                                colors = TopAppBarDefaults.topAppBarColors(
                                    containerColor = GangaNavy,
                                    titleContentColor = Color.White,
                                    actionIconContentColor = Color.White
                                ),
                                title = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.DirectionsBoat, contentDescription = null, tint = KashiGold)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("GangaSail", style = MaterialTheme.typography.titleLarge)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        StatusBadge(role.label, Color.White.copy(alpha = 0.14f), KashiGold)
                                    }
                                },
                                actions = {
                                    IconButton(
                                        onClick = { signOutUser(credentialManager, scope) },
                                        modifier = Modifier.testTag("sign_out_button")
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sign out")
                                    }
                                }
                            )
                        },
                        bottomBar = {
                            if (!isWideScreen) {
                                NavigationBar {
                                    destinations.forEachIndexed { idx, dest ->
                                        NavigationBarItem(
                                            selected = selectedTab == idx,
                                            onClick = { selectedTab = idx },
                                            icon = { Icon(dest.icon, contentDescription = dest.title) },
                                            label = { Text(dest.title) }
                                        )
                                    }
                                }
                            }
                        }
                    ) { innerPadding ->
                        Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                            if (isWideScreen) {
                                NavigationRail {
                                    destinations.forEachIndexed { idx, dest ->
                                        NavigationRailItem(
                                            selected = selectedTab == idx,
                                            onClick = { selectedTab = idx },
                                            icon = { Icon(dest.icon, contentDescription = dest.title) },
                                            label = { Text(dest.title) }
                                        )
                                    }
                                }
                            }

                            Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                                when {
                                    role == UserRole.SUPER_ADMIN && viewModel.isSuperAdminAccount -> {
                                        when (selectedTab) {
                                            0 -> SuperAdminDashboard(viewModel)
                                            1 -> CustomerExploreTab(viewModel, profile, onNavigateToBookings = { selectedTab = 0 })
                                            else -> SupportAndNotificationsTab(viewModel, profile)
                                        }
                                    }
                                    role == UserRole.BOAT_OWNER -> {
                                        when (selectedTab) {
                                            0 -> BoatOwnerDashboard(viewModel, profile)
                                            1 -> CustomerExploreTab(viewModel, profile, onNavigateToBookings = { selectedTab = 0 })
                                            else -> SupportAndNotificationsTab(viewModel, profile)
                                        }
                                    }
                                    role == UserRole.AGENT -> {
                                        when (selectedTab) {
                                            0 -> AgentDashboard(viewModel, profile)
                                            1 -> CustomerExploreTab(viewModel, profile, onNavigateToBookings = { selectedTab = 0 })
                                            else -> SupportAndNotificationsTab(viewModel, profile)
                                        }
                                    }
                                    else -> {
                                        when (selectedTab) {
                                            0 -> CustomerExploreTab(viewModel, profile, onNavigateToBookings = { selectedTab = 1 })
                                            1 -> CustomerBookingsTab(viewModel)
                                            else -> SupportAndNotificationsTab(viewModel, profile)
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
