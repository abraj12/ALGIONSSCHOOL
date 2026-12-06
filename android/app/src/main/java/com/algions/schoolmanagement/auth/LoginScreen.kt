package com.algions.schoolmanagement.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.algions.schoolmanagement.network.AlgionsApi
import com.algions.schoolmanagement.network.LoginRequest
import com.algions.schoolmanagement.network.NetworkResult
import com.algions.schoolmanagement.network.safeApiCall
import com.algions.schoolmanagement.ui.components.AlgionsBrandMark
import com.algions.schoolmanagement.ui.components.AlgionsErrorBanner
import com.algions.schoolmanagement.ui.components.AlgionsPrimaryButton
import com.algions.schoolmanagement.ui.theme.AlgionsColors
import com.algions.schoolmanagement.ui.theme.AlgionsRadius
import com.algions.schoolmanagement.ui.theme.AlgionsSpacing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val BASIC_EMAIL_REGEX = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")

internal data class LoginValidationErrors(
    val emailError: String? = null,
    val passwordError: String? = null,
) {
    val hasErrors: Boolean get() = emailError != null || passwordError != null
}

internal fun validateLoginFields(email: String, password: String): LoginValidationErrors {
    val trimmedEmail = email.trim()
    val emailErr = when {
        trimmedEmail.isEmpty() -> "Enter your school email address."
        !BASIC_EMAIL_REGEX.matches(trimmedEmail) -> "Enter a valid email address."
        else -> null
    }
    val passwordErr = when {
        password.isEmpty() -> "Enter your password."
        password.length < 8 -> "Password must be at least 8 characters."
        else -> null
    }
    return LoginValidationErrors(emailError = emailErr, passwordError = passwordErr)
}

@Composable
fun LoginScreen(
    tokenStore: TokenStore,
    api: AlgionsApi,
    sessionNotice: String? = null,
    onLogin: (TeacherSession) -> Unit,
) {
    val coroutineScope = rememberCoroutineScope()
    var isLoading by remember { mutableStateOf(false) }
    var serverError by remember { mutableStateOf<String?>(null) }

    LoginScreenContent(
        isLoading = isLoading,
        serverError = serverError,
        sessionNotice = sessionNotice,
        onClearServerError = { serverError = null },
        onSubmit = { email, password ->
            if (isLoading) return@LoginScreenContent
            isLoading = true
            serverError = null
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
                        withContext(Dispatchers.IO) {
                            tokenStore.save(session)
                        }
                        isLoading = false
                        onLogin(session)
                    }
                    is NetworkResult.Error -> {
                        isLoading = false
                        serverError = result.message
                    }
                }
            }
        },
    )
}

@Composable
fun LoginScreenContent(
    isLoading: Boolean,
    serverError: String?,
    sessionNotice: String? = null,
    onClearServerError: () -> Unit = {},
    onSubmit: (email: String, password: String) -> Unit,
) {
    val focusManager = LocalFocusManager.current
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    var emailError by remember { mutableStateOf<String?>(null) }
    var passwordError by remember { mutableStateOf<String?>(null) }

    fun attemptSubmit() {
        if (isLoading) return
        val validation = validateLoginFields(email, password)
        emailError = validation.emailError
        passwordError = validation.passwordError
        if (!validation.hasErrors) {
            focusManager.clearFocus(force = true)
            onSubmit(email.trim(), password)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AlgionsColors.Background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 440.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = AlgionsSpacing.xxl, vertical = AlgionsSpacing.xl),
            verticalArrangement = Arrangement.Center,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                AlgionsBrandMark(size = 42.dp)
                Spacer(modifier = Modifier.width(AlgionsSpacing.md))
                Text(
                    text = "ALGIONS SCHOOL",
                    color = AlgionsColors.Primary,
                    style = MaterialTheme.typography.titleMedium,
                )
            }

            Spacer(modifier = Modifier.height(AlgionsSpacing.xxl))

            Text(
                text = "Teacher sign in",
                color = AlgionsColors.TextPrimary,
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.semantics { heading() },
            )
            Spacer(modifier = Modifier.height(AlgionsSpacing.xs))
            Text(
                text = "Sign in with your faculty account to manage classes and attendance.",
                color = AlgionsColors.TextSecondary,
                style = MaterialTheme.typography.bodyMedium,
            )

            if (!sessionNotice.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(AlgionsSpacing.lg))
                AlgionsErrorBanner(
                    message = sessionNotice,
                    isWarning = true,
                )
            }

            Spacer(modifier = Modifier.height(AlgionsSpacing.xl))

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(AlgionsRadius.lg),
                color = AlgionsColors.Surface,
                border = BorderStroke(1.dp, AlgionsColors.Outline),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(AlgionsSpacing.xl),
                ) {
                    OutlinedTextField(
                        value = email,
                        onValueChange = {
                            email = it
                            emailError = null
                            onClearServerError()
                        },
                        label = { Text("Email address") },
                        placeholder = { Text("name@school.edu") },
                        enabled = !isLoading,
                        singleLine = true,
                        isError = emailError != null,
                        supportingText = emailError?.let { err ->
                            { Text(text = err, color = AlgionsColors.Error) }
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Email,
                            imeAction = ImeAction.Next,
                        ),
                        keyboardActions = KeyboardActions(
                            onNext = { focusManager.moveFocus(FocusDirection.Down) },
                        ),
                        shape = RoundedCornerShape(AlgionsRadius.md),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = AlgionsColors.Primary,
                            unfocusedBorderColor = AlgionsColors.OutlineStrong,
                            focusedLabelColor = AlgionsColors.Primary,
                            cursorColor = AlgionsColors.Primary,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics { contentType = ContentType.EmailAddress },
                    )

                    Spacer(modifier = Modifier.height(AlgionsSpacing.md))

                    OutlinedTextField(
                        value = password,
                        onValueChange = {
                            password = it
                            passwordError = null
                            onClearServerError()
                        },
                        label = { Text("Password") },
                        placeholder = { Text("Enter your password") },
                        enabled = !isLoading,
                        singleLine = true,
                        isError = passwordError != null,
                        supportingText = passwordError?.let { err ->
                            { Text(text = err, color = AlgionsColors.Error) }
                        },
                        visualTransformation = if (passwordVisible) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        trailingIcon = {
                            IconButton(
                                onClick = { passwordVisible = !passwordVisible },
                                enabled = !isLoading,
                            ) {
                                Icon(
                                    imageVector = if (passwordVisible) {
                                        Icons.Outlined.VisibilityOff
                                    } else {
                                        Icons.Outlined.Visibility
                                    },
                                    contentDescription = if (passwordVisible) {
                                        "Hide password"
                                    } else {
                                        "Show password"
                                    },
                                    tint = AlgionsColors.TextSecondary,
                                )
                            }
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = { attemptSubmit() },
                        ),
                        shape = RoundedCornerShape(AlgionsRadius.md),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = AlgionsColors.Primary,
                            unfocusedBorderColor = AlgionsColors.OutlineStrong,
                            focusedLabelColor = AlgionsColors.Primary,
                            cursorColor = AlgionsColors.Primary,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics { contentType = ContentType.Password },
                    )

                    if (!serverError.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(AlgionsSpacing.md))
                        AlgionsErrorBanner(message = serverError)
                    }

                    Spacer(modifier = Modifier.height(AlgionsSpacing.lg))

                    AlgionsPrimaryButton(
                        text = if (isLoading) "Signing in..." else "Sign in",
                        onClick = { attemptSubmit() },
                        enabled = !isLoading,
                        isLoading = isLoading,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}
