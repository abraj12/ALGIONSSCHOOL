package com.algions.schoolmanagement

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.algions.schoolmanagement.auth.TeacherSession
import com.algions.schoolmanagement.auth.TokenStore
import com.algions.schoolmanagement.dashboard.OfflineScreen
import com.algions.schoolmanagement.dashboard.TeacherDashboardScreen
import com.algions.schoolmanagement.dashboard.data.RemoteTeacherDashboardRepository
import com.algions.schoolmanagement.network.AlgionsApi
import com.algions.schoolmanagement.network.ApiClient
import com.algions.schoolmanagement.network.LoginRequest
import com.algions.schoolmanagement.network.NetworkResult
import com.algions.schoolmanagement.network.rememberConnectivityStatus
import com.algions.schoolmanagement.network.safeApiCall
import com.algions.schoolmanagement.notifications.FidRegistrationCoordinator
import com.algions.schoolmanagement.notifications.FidSyncResult
import com.algions.schoolmanagement.notifications.NotificationCenterStateHolder
import com.algions.schoolmanagement.notifications.NotificationChannelManager
import com.algions.schoolmanagement.notifications.NotificationDeepLink
import com.algions.schoolmanagement.notifications.NotificationDeepLinkTarget
import com.algions.schoolmanagement.notifications.NotificationSignalBus
import com.algions.schoolmanagement.notifications.RemoteNotificationRepository
import kotlinx.coroutines.launch

private val Navy = Color(0xFF2D1B69)
private val LightBlue = Color(0xFFF8F6FD)
private val BorderBlue = Color(0xFFE6E1F5)
private val Muted = Color(0xFF6B6480)
private val White = Color.White

class MainActivity : ComponentActivity() {

    private val pendingDeepLinkState = mutableStateOf<NotificationDeepLinkTarget?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        NotificationChannelManager.ensureChannel(applicationContext)
        FidRegistrationCoordinator.requestFcmRegistrationIfConfigured(applicationContext)
        pendingDeepLinkState.value = NotificationDeepLink.parse(intent)

        setContent {
            MaterialTheme {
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

    var session by remember { mutableStateOf(tokenStore.load()) }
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

    Surface(modifier = Modifier.fillMaxSize(), color = LightBlue) {
        if (!connectivity.isOnline) {
            OfflineScreen(onRetry = connectivity.refresh)
        } else if (session == null) {
            LoginScreen(
                tokenStore = tokenStore,
                api = api,
                onLogin = { loggedIn -> session = loggedIn },
            )
        } else {
            val repository = remember(session) { RemoteTeacherDashboardRepository(api, tokenStore) }
            val notificationHolder = remember(session) {
                NotificationCenterStateHolder(
                    repository = RemoteNotificationRepository(api),
                    scope = appScope,
                    onAuthExpired = {
                        tokenStore.clear()
                        session = null
                    },
                    onNoticePublished = {
                        appScope.launch { repository.refreshNotices() }
                    },
                )
            }

            LaunchedEffect(session?.teacherId) {
                FidRegistrationCoordinator.requestFcmRegistrationIfConfigured(appContext)
                if (fidCoordinator.syncPendingInstallation(BuildConfig.VERSION_NAME) == FidSyncResult.AUTH_EXPIRED) {
                    tokenStore.clear()
                    session = null
                    return@LaunchedEffect
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    isFcmClientConfigured &&
                    !hasNotificationPermission &&
                    !tokenStore.isNotificationPrePromptDismissed() &&
                    !hasPromptedPermissionInSession
                ) {
                    showPermissionPrePrompt = true
                }
            }

            LaunchedEffect(session?.teacherId) {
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
                pendingDeepLinkOpenNotifications = deepLinkTarget?.openNotifications == true,
                pendingDeepLinkNotificationId = deepLinkTarget?.notificationId,
                onDeepLinkConsumed = onDeepLinkConsumed,
                onRequestPermissionOrSettings = ::requestPermissionOrOpenSettings,
                onLogoutClick = {
                    appScope.launch {
                        fidCoordinator.unregisterCurrentInstallationBestEffort()
                        tokenStore.clear()
                        session = null
                    }
                },
            )
        }
    }

    if (showPermissionPrePrompt) {
        AlertDialog(
            onDismissRequest = {
                showPermissionPrePrompt = false
                tokenStore.setNotificationPrePromptDismissed(true)
            },
            containerColor = White,
            title = {
                Text(
                    text = "Enable School Alerts",
                    color = Navy,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Text(
                    text = "Allow notifications so ALGIONS SCHOOL can alert you when attendance summaries save or new school announcements are published.",
                    color = Muted,
                    fontSize = 13.5.sp,
                    lineHeight = 20.sp,
                )
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showPermissionPrePrompt = false
                        tokenStore.setNotificationPrePromptDismissed(true)
                    },
                ) {
                    Text("Not now", color = Muted)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showPermissionPrePrompt = false
                        tokenStore.setNotificationPrePromptDismissed(true)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Navy),
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Text("Enable notifications", fontWeight = FontWeight.Bold)
                }
            },
        )
    }
}

@Composable
fun LoginScreen(
    tokenStore: TokenStore,
    api: AlgionsApi,
    onLogin: (TeacherSession) -> Unit,
) {
    val coroutineScope = rememberCoroutineScope()

    var email by rememberSaveable {
        mutableStateOf(if (BuildConfig.DEBUG) "teacher@algions.edu" else "")
    }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun attemptLogin() {
        if (email.isBlank() || password.isBlank()) {
            errorMessage = "Please enter both email and password."
            return
        }
        isLoading = true
        errorMessage = null
        coroutineScope.launch {
            when (val result = safeApiCall { api.login(LoginRequest(email.trim(), password)) }) {
                is NetworkResult.Success -> {
                    val response = result.data
                    val session = TeacherSession(
                        token = response.token,
                        teacherId = response.teacherId,
                        fullName = response.fullName,
                        email = response.email,
                        role = response.role,
                    )
                    tokenStore.save(session)
                    isLoading = false
                    onLogin(session)
                }
                is NetworkResult.Error -> {
                    isLoading = false
                    errorMessage = result.message
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LightBlue)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(65.dp))

        Surface(
            shape = RoundedCornerShape(50.dp),
            color = White,
            border = BorderStroke(1.dp, BorderBlue),
        ) {
            Text(
                "◇  ALGIONS AI LABS  ·  TEACHER PORTAL",
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 13.dp),
                color = Navy,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
            )
        }

        Spacer(Modifier.height(28.dp))

        Text("Let's Get Started", fontSize = 27.sp, fontWeight = FontWeight.Bold, color = Navy)

        Spacer(Modifier.height(8.dp))

        Text("Algions AI Labs Pvt Ltd School", color = Muted, fontSize = 13.sp)

        Spacer(Modifier.height(36.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(containerColor = White),
        ) {
            Column(modifier = Modifier.padding(24.dp)) {
                Text("Hello, Teacher!", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Navy)

                Spacer(Modifier.height(8.dp))

                Text("Sign in to manage your classes and daily academic activities.", color = Muted)

                Spacer(Modifier.height(25.dp))

                Text("Email address", color = Navy, fontWeight = FontWeight.SemiBold)

                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = {
                        Text(if (BuildConfig.DEBUG) "teacher@algions.edu" else "name@school.edu")
                    },
                    shape = RoundedCornerShape(12.dp),
                )

                Spacer(Modifier.height(16.dp))

                Text("Password", color = Navy, fontWeight = FontWeight.SemiBold)

                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text("Enter password") },
                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        TextButton(onClick = { passwordVisible = !passwordVisible }) {
                            Text(if (passwordVisible) "Hide" else "Show")
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                )

                errorMessage?.let { message ->
                    Spacer(Modifier.height(12.dp))
                    Text(message, color = Color(0xFFE24A74), fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                }

                Spacer(Modifier.height(25.dp))

                Button(
                    onClick = { attemptLogin() },
                    enabled = !isLoading,
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Navy),
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(color = White, modifier = Modifier.height(20.dp))
                    } else {
                        Text("Sign in to School Portal")
                    }
                }

                if (BuildConfig.DEBUG) {
                    Spacer(Modifier.height(18.dp))

                    Text(
                        "Demo credentials: teacher@algions.edu / AlgionsDemo@2026",
                        fontSize = 10.sp,
                        color = Muted,
                    )
                }
            }
        }

        Spacer(Modifier.height(35.dp))

        Text("Algions AI Labs Pvt Ltd School · School Management", color = Muted, fontSize = 12.sp)

        Spacer(Modifier.height(24.dp))
    }
}
