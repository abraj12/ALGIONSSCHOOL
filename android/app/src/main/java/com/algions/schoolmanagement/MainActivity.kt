package com.algions.schoolmanagement

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.algions.schoolmanagement.auth.LoginScreen
import com.algions.schoolmanagement.auth.TeacherSession
import com.algions.schoolmanagement.auth.TokenStore
import com.algions.schoolmanagement.dashboard.OfflineScreen
import com.algions.schoolmanagement.dashboard.TeacherDashboardScreen
import com.algions.schoolmanagement.dashboard.data.RemoteTeacherDashboardRepository
import com.algions.schoolmanagement.network.ApiClient
import com.algions.schoolmanagement.network.rememberConnectivityStatus
import com.algions.schoolmanagement.notifications.FidRegistrationCoordinator
import com.algions.schoolmanagement.notifications.FidSyncResult
import com.algions.schoolmanagement.notifications.NotificationCenterStateHolder
import com.algions.schoolmanagement.notifications.NotificationChannelManager
import com.algions.schoolmanagement.notifications.NotificationDeepLink
import com.algions.schoolmanagement.notifications.NotificationDeepLinkTarget
import com.algions.schoolmanagement.notifications.NotificationSignalBus
import com.algions.schoolmanagement.notifications.RemoteNotificationRepository
import com.algions.schoolmanagement.ui.components.AlgionsLoadingState
import com.algions.schoolmanagement.ui.components.AlgionsPrimaryButton
import com.algions.schoolmanagement.ui.theme.AlgionsColors
import com.algions.schoolmanagement.ui.theme.AlgionsSchoolManagementTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {

    private val pendingDeepLinkState = mutableStateOf<NotificationDeepLinkTarget?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                Color.Transparent.toArgb(),
                Color.Transparent.toArgb(),
            ),
            navigationBarStyle = SystemBarStyle.light(
                Color.Transparent.toArgb(),
                Color.Transparent.toArgb(),
            ),
        )

        NotificationChannelManager.ensureChannel(applicationContext)
        FidRegistrationCoordinator.requestFcmRegistrationIfConfigured(applicationContext)

        val launchedFromHistory = (intent?.flags ?: 0) and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (!launchedFromHistory) {
            pendingDeepLinkState.value = NotificationDeepLink.parse(intent)
        }

        setContent {
            AlgionsSchoolManagementTheme {
                AlgionsApp(
                    deepLinkTarget = pendingDeepLinkState.value,
                    onDeepLinkConsumed = { pendingDeepLinkState.value = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        NotificationDeepLink.parse(intent)?.let { target ->
            pendingDeepLinkState.value = target
        }
    }
}

@Composable
fun AlgionsApp(
    deepLinkTarget: NotificationDeepLinkTarget? = null,
    onDeepLinkConsumed: () -> Unit = {},
) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val tokenStore = remember { TokenStore(appContext) }
    val api = remember { ApiClient.create(tokenStore) }
    val appScope = rememberCoroutineScope()

    val fidCoordinator = remember {
        FidRegistrationCoordinator(
            store = tokenStore,
            api = api,
            scheduleBackgroundSync = { FidRegistrationCoordinator.enqueueSyncWorker(appContext) },
        )
    }

    var isSessionInitialized by remember { mutableStateOf(false) }
    var session by remember { mutableStateOf<TeacherSession?>(null) }
    var sessionNotice by rememberSaveable { mutableStateOf<String?>(null) }
    var isSigningOut by remember { mutableStateOf(false) }

    LaunchedEffect(tokenStore) {
        val loaded = withContext(Dispatchers.IO) { tokenStore.load() }
        session = loaded
        isSessionInitialized = true
    }

    fun handleAuthExpired() {
        appScope.launch {
            withContext(Dispatchers.IO) { tokenStore.clear() }
            sessionNotice = "Your session expired. Please sign in again."
            session = null
        }
    }

    fun handleExplicitLogout() {
        if (isSigningOut) return
        isSigningOut = true
        appScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    fidCoordinator.unregisterCurrentInstallationBestEffort()
                    tokenStore.clear()
                }
            } finally {
                sessionNotice = null
                session = null
                isSigningOut = false
            }
        }
    }

    val connectivity = rememberConnectivityStatus()
    var hasNotificationPermission by remember {
        mutableStateOf(NotificationChannelManager.hasNotificationPermission(appContext))
    }
    var hasPromptedPermissionInSession by rememberSaveable { mutableStateOf(false) }
    var showPermissionPrePrompt by rememberSaveable { mutableStateOf(false) }
    val isFcmClientConfigured = remember { FidRegistrationCoordinator.isFirebaseClientConfigured(appContext) }
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasNotificationPermission = NotificationChannelManager.hasNotificationPermission(appContext)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasNotificationPermission = granted
        hasPromptedPermissionInSession = true
        if (granted) {
            FidRegistrationCoordinator.requestFcmRegistrationIfConfigured(appContext)
        }
    }

    fun requestPermissionOrOpenSettings() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            NotificationChannelManager.openAppNotificationSettings(appContext)
            return
        }
        if (hasNotificationPermission) return
        val activity = context as? Activity
        val shouldShowRationale = activity != null &&
            ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.POST_NOTIFICATIONS)
        if (!hasPromptedPermissionInSession || shouldShowRationale) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            NotificationChannelManager.openAppNotificationSettings(appContext)
        }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = AlgionsColors.Background) {
        when {
            !isSessionInitialized -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    AlgionsLoadingState(message = "Starting...")
                }
            }

            !connectivity.isOnline -> {
                OfflineScreen(onRetry = connectivity.refresh)
            }

            session == null -> {
                LoginScreen(
                    tokenStore = tokenStore,
                    api = api,
                    sessionNotice = sessionNotice,
                    onLogin = { loggedIn ->
                        sessionNotice = null
                        session = loggedIn
                    },
                )
            }

            else -> {
                val teacherKey = session?.teacherId ?: ""
                val repository = remember(teacherKey) { RemoteTeacherDashboardRepository(api, tokenStore) }
                val notificationHolder = remember(teacherKey) {
                    NotificationCenterStateHolder(
                        repository = RemoteNotificationRepository(api),
                        scope = appScope,
                        onAuthExpired = ::handleAuthExpired,
                        onNoticePublished = {
                            appScope.launch { repository.refreshNotices() }
                        },
                    )
                }

                LaunchedEffect(teacherKey) {
                    FidRegistrationCoordinator.requestFcmRegistrationIfConfigured(appContext)
                    if (fidCoordinator.syncPendingInstallation(BuildConfig.VERSION_NAME) == FidSyncResult.AUTH_EXPIRED) {
                        handleAuthExpired()
                        return@LaunchedEffect
                    }
                    val dismissed = withContext(Dispatchers.IO) { tokenStore.isNotificationPrePromptDismissed() }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        isFcmClientConfigured &&
                        !hasNotificationPermission &&
                        !dismissed &&
                        !hasPromptedPermissionInSession
                    ) {
                        showPermissionPrePrompt = true
                    }
                }

                LaunchedEffect(teacherKey) {
                    NotificationSignalBus.signals.collect {
                        notificationHolder.refreshUnreadCount()
                        notificationHolder.loadInbox(showLoading = false)
                        repository.refreshNotices()
                    }
                }

                TeacherDashboardScreen(
                    repository = repository,
                    notificationStateHolder = notificationHolder,
                    hasNotificationPermission = hasNotificationPermission,
                    isFcmClientConfigured = isFcmClientConfigured,
                    isSigningOut = isSigningOut,
                    pendingDeepLinkOpenNotifications = deepLinkTarget?.openNotifications == true,
                    pendingDeepLinkNotificationId = deepLinkTarget?.notificationId,
                    onDeepLinkConsumed = onDeepLinkConsumed,
                    onRequestPermissionOrSettings = ::requestPermissionOrOpenSettings,
                    onAuthExpired = ::handleAuthExpired,
                    onLogoutClick = ::handleExplicitLogout,
                )
            }
        }
    }

    if (showPermissionPrePrompt) {
        AlertDialog(
            onDismissRequest = {
                showPermissionPrePrompt = false
                appScope.launch(Dispatchers.IO) { tokenStore.setNotificationPrePromptDismissed(true) }
            },
            containerColor = AlgionsColors.Surface,
            title = {
                Text(
                    text = "Enable school notifications",
                    color = AlgionsColors.TextPrimary,
                    style = MaterialTheme.typography.titleMedium,
                )
            },
            text = {
                Text(
                    text = "Receive alerts when attendance is recorded or school announcements are published.",
                    color = AlgionsColors.TextSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showPermissionPrePrompt = false
                        appScope.launch(Dispatchers.IO) { tokenStore.setNotificationPrePromptDismissed(true) }
                    },
                ) {
                    Text("Not now", color = AlgionsColors.TextSecondary)
                }
            },
            confirmButton = {
                AlgionsPrimaryButton(
                    text = "Allow",
                    onClick = {
                        showPermissionPrePrompt = false
                        appScope.launch(Dispatchers.IO) { tokenStore.setNotificationPrePromptDismissed(true) }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                )
            },
        )
    }
}
