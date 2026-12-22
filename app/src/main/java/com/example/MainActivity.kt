package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Face
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.SocialHub
import com.example.data.UiState
import com.example.data.VibeSpotRepository
import com.example.data.signOutUser
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.AvatarStudioScreen
import com.example.ui.screens.PhotoAvatarCreatorScreen
import com.example.ui.screens.RoomScreen
import com.example.ui.screens.SocialScreen
import com.example.ui.screens.WorldMapScreen
import com.example.ui.theme.DeepIndigo
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.MidnightVoid
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VibeSpotTheme
import com.example.viewmodel.VibeSpotViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class AppTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    WORLD("World", Icons.Rounded.Map, Icons.Outlined.Map),
    STUDIO("Studio", Icons.Rounded.Face, Icons.Outlined.Face),
    SOCIAL("Social", Icons.Rounded.Groups, Icons.Outlined.Groups)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Configure Firebase App Check with launch intent before any UI or Firebase operations
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            VibeSpotTheme {
                VibeSpotRoot()
            }
        }
    }
}

@Composable
private fun VibeSpotRoot() {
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
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            VibeSpotAuthenticatedShell(
                currentUserId = user.uid,
                initialDisplayName = user.displayName ?: "VibeTraveler"
            )
        }
    }
}

@Composable
private fun VibeSpotAuthenticatedShell(
    currentUserId: String,
    initialDisplayName: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: VibeSpotViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                VibeSpotViewModel(
                    repository = VibeSpotRepository(db),
                    currentUserId = currentUserId,
                    initialDisplayName = initialDisplayName
                )
            }
        }
    )

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val hubsState by viewModel.hubsState.collectAsStateWithLifecycle()
    val geoState by viewModel.geoState.collectAsStateWithLifecycle()
    val friendsState by viewModel.friendsState.collectAsStateWithLifecycle()
    val checkinsState by viewModel.checkinsState.collectAsStateWithLifecycle()
    val occupantsState by viewModel.occupantsState.collectAsStateWithLifecycle()
    val messagesState by viewModel.messagesState.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()
    val photoGenState by viewModel.photoGenState.collectAsStateWithLifecycle()
    val savedPhotoAvatar by viewModel.savedPhotoAvatar.collectAsStateWithLifecycle()

    val profile = (profileState as? UiState.Success)?.data
    var currentTab by remember { mutableStateOf(AppTab.WORLD) }
    var activeRoomHub by remember { mutableStateOf<SocialHub?>(null) }
    var showPhotoCreator by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(currentUserId) {
        viewModel.loadSavedPhotoAvatar(context)
    }

    LaunchedEffect(toastMessage) {
        val msg = toastMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearToast()
        }
    }

    val roomHub = activeRoomHub
    if (showPhotoCreator) {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            containerColor = MidnightVoid,
            contentWindowInsets = WindowInsets(0, 0, 0, 0)
        ) { innerPadding ->
            Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                PhotoAvatarCreatorScreen(
                    genState = photoGenState,
                    onBack = {
                        showPhotoCreator = false
                        viewModel.resetPhotoAvatarState()
                    },
                    onGenerate = { photos, stylePrompt ->
                        viewModel.generateAvatarFromPhotos(photos, stylePrompt)
                    },
                    onAcceptGenerated = { bitmap, analysis ->
                        viewModel.acceptGeneratedPhotoAvatar(context, bitmap, analysis) {
                            showPhotoCreator = false
                        }
                    },
                    onApplyTraitsOnly = { analysis ->
                        viewModel.applyMatchedTraitsOnly(analysis) {
                            showPhotoCreator = false
                        }
                    },
                    onResetState = { viewModel.resetPhotoAvatarState() }
                )
            }
        }
    } else if (roomHub != null) {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            containerColor = MidnightVoid,
            contentWindowInsets = WindowInsets(0, 0, 0, 0)
        ) { innerPadding ->
            Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                RoomScreen(
                    hub = roomHub,
                    currentUserId = currentUserId,
                    occupantsState = occupantsState,
                    messagesState = messagesState,
                    onBack = {
                        activeRoomHub = null
                        viewModel.leaveActiveRoom()
                    },
                    onTapFloor = { x, y -> viewModel.moveInActiveRoom(x, y) },
                    onSendEmote = { viewModel.sendEmote(it) },
                    onSendMessage = { viewModel.sendChatMessage(it) },
                    onSendKudos = { viewModel.sendKudos(it) },
                    onAddFriend = { viewModel.addFriend(it, roomHub.name) }
                )
            }
        }
    } else {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                containerColor = MidnightVoid,
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    if (!useRail) {
                        NavigationBar(
                            containerColor = DeepIndigo,
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            AppTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { currentTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = { Text(tab.label, style = MaterialTheme.typography.labelLarge) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MidnightVoid,
                                        selectedTextColor = ElectricCyan,
                                        indicatorColor = ElectricCyan,
                                        unselectedIconColor = TextSecondary,
                                        unselectedTextColor = TextSecondary
                                    )
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail) {
                        NavigationRail(
                            containerColor = DeepIndigo,
                            modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                        ) {
                            AppTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { currentTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = { Text(tab.label) }
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                        when (currentTab) {
                            AppTab.WORLD -> WorldMapScreen(
                                profile = profile,
                                hubsState = hubsState,
                                geoState = geoState,
                                onUpdateLocation = { lat, lon, hasFix, label ->
                                    viewModel.updateGeoLocation(lat, lon, hasFix, label)
                                },
                                onEnterHub = { hub ->
                                    activeRoomHub = hub
                                    viewModel.enterHubRoom(hub)
                                },
                                onCreateHub = { name, desc, cat, vibe, onDone ->
                                    viewModel.createHubAtCurrentLocation(name, desc, cat, vibe, onDone)
                                }
                            )

                            AppTab.STUDIO -> AvatarStudioScreen(
                                profile = profile,
                                savedPhotoAvatar = savedPhotoAvatar,
                                onOpenPhotoCreator = { showPhotoCreator = true },
                                onSaveAppearance = { viewModel.saveAppearance(it) },
                                onBuyOrEquipItem = { viewModel.buyOrEquipItem(it) }
                            )

                            AppTab.SOCIAL -> SocialScreen(
                                profile = profile,
                                savedPhotoAvatar = savedPhotoAvatar,
                                friendsState = friendsState,
                                checkinsState = checkinsState,
                                onEditProfile = { name, bio -> viewModel.updateProfileDetails(name, bio) },
                                onRemoveFriend = { viewModel.removeFriend(it) },
                                onSignOut = {
                                    signOutUser(
                                        credentialManager = credentialManager,
                                        scope = scope,
                                        onBeforeSignOut = { viewModel.cleanupBeforeSignOut() }
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
