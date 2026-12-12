package com.example

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Rule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Rule
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.model.RoleMode
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.remote.FocusWallRepository
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOutUser
import com.example.ui.components.PinDialog
import com.example.ui.screens.ActivityMonitorScreen
import com.example.ui.screens.BlockRulesScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.FocusWallTheme
import com.example.ui.viewmodel.FocusWallViewModel
import com.example.util.DeviceMonitorUtils
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            FocusWallTheme {
                FocusWallAppRoot()
            }
        }
    }
}

private enum class FocusTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    DASHBOARD("Home", Icons.Filled.Dashboard, Icons.Outlined.Dashboard, "nav_home"),
    RULES("Block", Icons.Filled.Rule, Icons.Outlined.Rule, "nav_block"),
    ACTIVITY("Activity", Icons.Filled.BarChart, Icons.Outlined.BarChart, "nav_activity"),
    PROFILE("Profile", Icons.Filled.Person, Icons.Outlined.Person, "nav_profile"),
    SETTINGS("Settings", Icons.Filled.Settings, Icons.Outlined.Settings, "nav_settings")
}

@Composable
private fun FocusWallAppRoot() {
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
            AuthenticatedFocusWallShell(
                currentUserId = user.uid,
                userEmail = user.email.orEmpty(),
                userDisplayName = user.displayName.orEmpty()
            )
        }
    }
}

@Composable
private fun AuthenticatedFocusWallShell(
    currentUserId: String,
    userEmail: String,
    userDisplayName: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: FocusWallViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) as FocusWallApplication
                val dbId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(dbId)
                FocusWallViewModel(
                    repository = FocusWallRepository(db),
                    policyCache = app.policyCache,
                    currentUserId = currentUserId,
                    userEmail = userEmail,
                    userDisplayName = userDisplayName
                )
            }
        }
    )

    val profileUi by viewModel.profileState.collectAsStateWithLifecycle()
    val appRulesUi by viewModel.appRulesState.collectAsStateWithLifecycle()
    val sitesUi by viewModel.blockedSitesState.collectAsStateWithLifecycle()
    val keywordsUi by viewModel.blockedKeywordsState.collectAsStateWithLifecycle()
    val timetablesUi by viewModel.timetablesState.collectAsStateWithLifecycle()
    val logsUi by viewModel.activityLogsState.collectAsStateWithLifecycle()
    val backupsUi by viewModel.backupsState.collectAsStateWithLifecycle()

    val localCache by viewModel.localCacheSnapshot.collectAsStateWithLifecycle()
    val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
    val selectedDayOffset by viewModel.selectedDayOffset.collectAsStateWithLifecycle()
    val deviceUsageStats by viewModel.deviceUsageStats.collectAsStateWithLifecycle()
    val protectionStatus by viewModel.protectionStatus.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(FocusTab.DASHBOARD) }
    var pendingPinAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var showPinSetupDialog by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        viewModel.refreshDeviceTelemetry(context)
    }

    val screenMirrorLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        viewModel.handleScreenMirrorPermissionResult(context, result.resultCode, result.data)
    }

    val deviceAdminLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { _ ->
        viewModel.refreshDeviceTelemetry(context)
    }

    // Request POST_NOTIFICATIONS politely on Android 13+
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        viewModel.refreshDeviceTelemetry(context)
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshDeviceTelemetry(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(statusMessage) {
        val msg = statusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessage()
        }
    }

    BackHandler(enabled = currentTab != FocusTab.DASHBOARD) {
        currentTab = FocusTab.DASHBOARD
    }

    val profile = (profileUi as? UiState.Success)?.data ?: localCache.profile
    val appRules = (appRulesUi as? UiState.Success)?.data.orEmpty()
    val blockedSites = (sitesUi as? UiState.Success)?.data.orEmpty()
    val blockedKeywords = (keywordsUi as? UiState.Success)?.data.orEmpty()
    val timetables = (timetablesUi as? UiState.Success)?.data.orEmpty()
    val activityLogs = (logsUi as? UiState.Success)?.data.orEmpty()
    val backups = (backupsUi as? UiState.Success)?.data.orEmpty()

    val requestParentAction: (() -> Unit) -> Unit = { action ->
        val hasPin = viewModel.hasPinConfigured()
        val isChildMode = profile.roleEnum() == RoleMode.CHILD
        if (hasPin && (isChildMode || currentTab == FocusTab.SETTINGS)) {
            pendingPinAction = action
        } else {
            action()
        }
    }

    val requestMirrorConsent: () -> Unit = {
        val mpm = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as? MediaProjectionManager
        if (mpm != null) {
            screenMirrorLauncher.launch(mpm.createScreenCaptureIntent())
        }
    }

    val requestDeviceAdmin: () -> Unit = {
        deviceAdminLauncher.launch(DeviceMonitorUtils.buildDeviceAdminIntent(context))
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(modifier = Modifier.navigationBarsPadding()) {
                        FocusTab.entries.forEach { tab ->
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
                                label = { Text(tab.label, maxLines = 1) },
                                modifier = Modifier.testTag(tab.testTag)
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
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        FocusTab.entries.forEach { tab ->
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
                                label = { Text(tab.label, maxLines = 1) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    val errorState = listOf(profileUi, appRulesUi, sitesUi, keywordsUi, timetablesUi)
                        .filterIsInstance<UiState.Error>()
                        .firstOrNull()

                    if (profileUi is UiState.Loading && localCache.activeUserId.isBlank()) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            CircularProgressIndicator()
                            Spacer(modifier = Modifier.height(12.dp))
                            Text("Syncing FocusWall rules...", style = MaterialTheme.typography.bodyMedium)
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 760.dp)
                        ) {
                            if (errorState != null) {
                                Surface(
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = errorState.message,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                                    )
                                }
                            }

                            when (currentTab) {
                                FocusTab.DASHBOARD -> DashboardScreen(
                                    profile = profile,
                                    protectionStatus = protectionStatus,
                                    activeAppRulesCount = appRules.count { it.enabled },
                                    activeSitesCount = blockedSites.count { it.enabled },
                                    activeKeywordsCount = blockedKeywords.count { it.enabled },
                                    activeTimetablesCount = timetables.count { it.enabled },
                                    recentLogs = activityLogs,
                                    todayCalls = localCache.todayCallCount,
                                    todayMessages = localCache.todayMessageCount,
                                    onRequestParentAction = requestParentAction,
                                    onSwitchRole = { viewModel.switchRoleMode(it) },
                                    onToggleScrollLock = { viewModel.toggleScrollLock(it) },
                                    onToggleAdultFilter = { viewModel.toggleAdultFilter(it) },
                                    onToggleSchoolMode = { viewModel.toggleSchoolMode(it) },
                                    onToggleRemoteLock = { viewModel.toggleRemoteLock(context, it) },
                                    onToggleMirroring = { viewModel.toggleMirroring(context, it) },
                                    onTriggerSensitiveTest = {
                                        viewModel.triggerSensitiveContentIncident(
                                            context = context,
                                            keyword = blockedKeywords.firstOrNull()?.keyword ?: "sensitive phrase",
                                            sourceApp = "Browser Safety Test"
                                        )
                                    },
                                    onRequestScreenMirrorConsent = requestMirrorConsent,
                                    onRequestDeviceAdmin = requestDeviceAdmin,
                                    onOpenWallpaperProfile = { currentTab = FocusTab.PROFILE }
                                )

                                FocusTab.RULES -> BlockRulesScreen(
                                    profile = profile,
                                    appRules = appRules,
                                    blockedSites = blockedSites,
                                    blockedKeywords = blockedKeywords,
                                    timetables = timetables,
                                    installedApps = installedApps,
                                    onRequestParentAction = requestParentAction,
                                    onSaveAppRule = { viewModel.saveAppRule(it) },
                                    onDeleteAppRule = { viewModel.deleteAppRule(it) },
                                    onAddBlockedSite = { domain, cat -> viewModel.addBlockedSite(domain, cat) },
                                    onToggleBlockedSite = { id, en -> viewModel.toggleBlockedSite(id, en) },
                                    onDeleteBlockedSite = { viewModel.deleteBlockedSite(it) },
                                    onAddBlockedKeyword = { word, sev -> viewModel.addBlockedKeyword(word, sev) },
                                    onToggleBlockedKeyword = { id, en -> viewModel.toggleBlockedKeyword(id, en) },
                                    onDeleteBlockedKeyword = { viewModel.deleteBlockedKeyword(it) },
                                    onSaveTimetable = { viewModel.saveTimetable(it) },
                                    onDeleteTimetable = { viewModel.deleteTimetable(it) },
                                    onToggleAdultFilter = { viewModel.toggleAdultFilter(it) },
                                    onToggleSchoolMode = { viewModel.toggleSchoolMode(it) }
                                )

                                FocusTab.ACTIVITY -> ActivityMonitorScreen(
                                    selectedDayOffset = selectedDayOffset,
                                    deviceUsageStats = deviceUsageStats,
                                    activityLogs = activityLogs,
                                    todayCalls = localCache.todayCallCount,
                                    todayMessages = localCache.todayMessageCount,
                                    protectionStatus = protectionStatus,
                                    onSelectDayOffset = { viewModel.selectDayOffset(context, it) },
                                    onSyncActivityToCloud = { viewModel.syncDailyActivitySnapshotToCloud() }
                                )

                                FocusTab.PROFILE -> ProfileScreen(
                                    profile = profile,
                                    hasPinConfigured = viewModel.hasPinConfigured(),
                                    onRequestParentAction = requestParentAction,
                                    onOpenPinSetup = { showPinSetupDialog = true },
                                    onSwitchRole = { viewModel.switchRoleMode(it) },
                                    onSaveProfile = { child, parent, preset, customUri, quote ->
                                        viewModel.updateProfileCustomization(child, parent, preset, customUri, quote)
                                    }
                                )

                                FocusTab.SETTINGS -> SettingsScreen(
                                    profile = profile,
                                    userEmail = userEmail,
                                    protectionStatus = protectionStatus,
                                    backups = backups,
                                    hasPinConfigured = viewModel.hasPinConfigured(),
                                    onRequestParentAction = requestParentAction,
                                    onOpenPinSetup = { showPinSetupDialog = true },
                                    onRequestDeviceAdmin = requestDeviceAdmin,
                                    onToggleUninstallGuard = { viewModel.toggleUninstallGuard(it) },
                                    onToggleBackgroundGuard = { viewModel.toggleBackgroundGuard(context, it) },
                                    onToggleDiscreetMode = { viewModel.toggleDiscreetMode(context, it) },
                                    onToggleAutoSensitive = { mirror, lock ->
                                        viewModel.toggleAutoSensitiveResponse(mirror, lock)
                                    },
                                    onRequestScreenMirrorConsent = requestMirrorConsent,
                                    onCreateCloudBackup = { viewModel.createCloudBackup(it) },
                                    onRestoreCloudBackup = { viewModel.restoreCloudBackup(it) },
                                    onDeleteCloudBackup = { viewModel.deleteCloudBackup(it) },
                                    onExportBackupUri = { viewModel.exportBackupToUri(context, it) },
                                    onImportBackupUri = { viewModel.importBackupFromUri(context, it) },
                                    onSignOut = {
                                        signOutUser(credentialManager, scope)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (pendingPinAction != null) {
        PinDialog(
            title = "Parent PIN Required",
            subtitle = "Enter your Parent PIN to unlock parental controls.",
            isSettingNewPin = false,
            onDismiss = { pendingPinAction = null },
            onPinSubmitted = { pin ->
                if (viewModel.verifyParentPin(pin)) {
                    val action = pendingPinAction
                    pendingPinAction = null
                    action?.invoke()
                    true
                } else {
                    false
                }
            }
        )
    }

    if (showPinSetupDialog) {
        PinDialog(
            title = "Set Parent PIN",
            subtitle = "This PIN protects settings, timetables, mode switching, and app removal.",
            isSettingNewPin = true,
            onDismiss = { showPinSetupDialog = false },
            onPinSubmitted = { newPin ->
                viewModel.setParentPin(newPin)
                showPinSetupDialog = false
                true
            }
        )
    }
}
