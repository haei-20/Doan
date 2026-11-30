package com.example.drivingassistant.screen.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.drivingassistant.preview.PortraitPreviews
import com.example.drivingassistant.preview.PreviewApp
import com.example.drivingassistant.ui.components.CardShape
import com.example.drivingassistant.ui.theme.BrandBlue

private val emailKeyboard = KeyboardOptions(
    keyboardType = KeyboardType.Email,
    imeAction = ImeAction.Next
)


@Composable
fun LoginScreen(
    onLoggedIn: () -> Unit,
    onOpenRegister: () -> Unit,
    onForgotPassword: () -> Unit,
    modifier: Modifier = Modifier,
    notice: String? = null,
    viewModel: LoginViewModel = viewModel { LoginViewModel() }
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(state.isLoggedIn) {
        if (state.isLoggedIn) {
            onLoggedIn()
        }
    }

    LoginContent(
        state = state,
        notice = notice,
        onInputChanged = viewModel::clearError,
        onSubmit = viewModel::login,
        onOpenRegister = onOpenRegister,
        onForgotPassword = onForgotPassword,
        modifier = modifier
    )
}


/** onSubmit trả về true khi dữ liệu nhập hợp lệ và đã bắt đầu đăng nhập. */
@Composable
private fun LoginContent(
    state: LoginUiState,
    onInputChanged: () -> Unit,
    onSubmit: (email: String, password: String) -> Boolean,
    onOpenRegister: () -> Unit,
    onForgotPassword: () -> Unit,
    modifier: Modifier = Modifier,
    notice: String? = null
) {
    val focusManager = LocalFocusManager.current

    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }

    fun submit() {
        if (onSubmit(email, password)) {
            focusManager.clearFocus()
        }
    }

    AuthLayout(
        title = "Đăng nhập",
        subtitle = "Đăng nhập để lưu và xem lại hành trình của bạn",
        modifier = modifier
    ) {
        if (notice != null && state.errorMessage == null) {
            Text(
                text = notice,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }

        OutlinedTextField(
            value = email,
            onValueChange = { email = it; onInputChanged() },
            label = { Text("Email") },
            singleLine = true,
            enabled = !state.isLoading,
            keyboardOptions = emailKeyboard,
            keyboardActions = KeyboardActions(
                onNext = { focusManager.moveFocus(FocusDirection.Down) }
            ),
            modifier = Modifier.fillMaxWidth()
        )

        PasswordField(
            value = password,
            onValueChange = { password = it; onInputChanged() },
            label = "Mật khẩu",
            enabled = !state.isLoading,
            imeAction = ImeAction.Done,
            onImeAction = ::submit
        )

        TextButton(
            onClick = onForgotPassword,
            enabled = !state.isLoading,
            modifier = Modifier.align(Alignment.End)
        ) {
            Text("Quên mật khẩu?")
        }

        ErrorText(state.errorMessage)

        SubmitButton(
            text = "Đăng nhập",
            isLoading = state.isLoading,
            onClick = ::submit
        )

        SwitchScreenRow(
            question = "Chưa có tài khoản?",
            action = "Đăng ký",
            enabled = !state.isLoading,
            onClick = onOpenRegister
        )
    }
}


@Composable
fun RegisterScreen(
    onRegistered: () -> Unit,
    onOpenLogin: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: RegisterViewModel = viewModel { RegisterViewModel() }
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(state.isRegistered) {
        if (state.isRegistered) {
            onRegistered()
        }
    }

    RegisterContent(
        state = state,
        onInputChanged = viewModel::clearError,
        onSubmit = viewModel::register,
        onOpenLogin = onOpenLogin,
        modifier = modifier
    )
}


/** onSubmit trả về true khi dữ liệu nhập hợp lệ và đã bắt đầu đăng ký. */
@Composable
private fun RegisterContent(
    state: RegisterUiState,
    onInputChanged: () -> Unit,
    onSubmit: (fullName: String, email: String, password: String, confirmPassword: String) -> Boolean,
    onOpenLogin: () -> Unit,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current

    var fullName by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var confirmPassword by rememberSaveable { mutableStateOf("") }

    fun submit() {
        if (onSubmit(fullName, email, password, confirmPassword)) {
            focusManager.clearFocus()
        }
    }

    val nextField = KeyboardActions(
        onNext = { focusManager.moveFocus(FocusDirection.Down) }
    )

    AuthLayout(
        title = "Tạo tài khoản",
        subtitle = "Dùng Gmail để lấy lại mật khẩu khi quên",
        modifier = modifier
    ) {
        OutlinedTextField(
            value = fullName,
            onValueChange = { fullName = it; onInputChanged() },
            label = { Text("Họ và tên") },
            singleLine = true,
            enabled = !state.isLoading,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            keyboardActions = nextField,
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = email,
            onValueChange = { email = it; onInputChanged() },
            label = { Text("Gmail") },
            placeholder = { Text("ten@gmail.com") },
            supportingText = { Text("Mã khôi phục mật khẩu sẽ gửi tới địa chỉ này") },
            singleLine = true,
            enabled = !state.isLoading,
            keyboardOptions = emailKeyboard,
            keyboardActions = nextField,
            modifier = Modifier.fillMaxWidth()
        )

        PasswordField(
            value = password,
            onValueChange = { password = it; onInputChanged() },
            label = "Mật khẩu (ít nhất $MIN_PASSWORD_LENGTH ký tự)",
            enabled = !state.isLoading,
            imeAction = ImeAction.Next,
            onImeAction = { focusManager.moveFocus(FocusDirection.Down) }
        )

        PasswordField(
            value = confirmPassword,
            onValueChange = { confirmPassword = it; onInputChanged() },
            label = "Nhập lại mật khẩu",
            enabled = !state.isLoading,
            imeAction = ImeAction.Done,
            onImeAction = ::submit
        )

        ErrorText(state.errorMessage)

        SubmitButton(
            text = "Đăng ký",
            isLoading = state.isLoading,
            onClick = ::submit
        )

        SwitchScreenRow(
            question = "Đã có tài khoản?",
            action = "Đăng nhập",
            enabled = !state.isLoading,
            onClick = onOpenLogin
        )
    }
}


/**
 * Quên mật khẩu, 2 bước:
 * 1. Nhập email -> backend gửi mã 6 số qua email.
 * 2. Nhập mã + mật khẩu mới -> xong thì quay về màn Đăng nhập.
 */
@Composable
fun ForgotPasswordScreen(
    onPasswordReset: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ForgotPasswordViewModel =
        viewModel { ForgotPasswordViewModel(createSavedStateHandle()) }
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(state.isReset) {
        if (state.isReset) {
            onPasswordReset()
        }
    }

    ForgotPasswordContent(
        state = state,
        onInputChanged = viewModel::clearError,
        onSendCode = viewModel::sendCode,
        onResetPassword = viewModel::resetPassword,
        onChangeEmail = viewModel::changeEmail,
        onBack = onBack,
        modifier = modifier
    )
}


/** onSendCode, onResetPassword trả về true khi dữ liệu nhập hợp lệ và đã bắt đầu gửi. */
@Composable
private fun ForgotPasswordContent(
    state: ForgotPasswordUiState,
    onInputChanged: () -> Unit,
    onSendCode: (email: String) -> Boolean,
    onResetPassword: (email: String, code: String, newPassword: String, confirmPassword: String) -> Boolean,
    onChangeEmail: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current

    var email by rememberSaveable { mutableStateOf("") }
    var code by rememberSaveable { mutableStateOf("") }
    var newPassword by rememberSaveable { mutableStateOf("") }
    var confirmPassword by rememberSaveable { mutableStateOf("") }

    fun sendCode() {
        if (onSendCode(email)) {
            focusManager.clearFocus()
        }
    }

    fun resetPassword() {
        if (onResetPassword(email, code, newPassword, confirmPassword)) {
            focusManager.clearFocus()
        }
    }

    AuthLayout(
        title = "Quên mật khẩu",
        subtitle =
            if (state.isCodeSent) "Nhập mã 6 số trong email và mật khẩu mới"
            else "Nhập Gmail đã đăng ký để nhận mã khôi phục",
        modifier = modifier
    ) {
        OutlinedTextField(
            value = email,
            onValueChange = { email = it; onInputChanged() },
            label = { Text("Gmail") },
            singleLine = true,
            // Đã gửi mã thì khoá email, muốn đổi thì bấm "Đổi email"
            enabled = !state.isLoading && !state.isCodeSent,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Email,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(onDone = { sendCode() }),
            modifier = Modifier.fillMaxWidth()
        )

        if (!state.isCodeSent) {
            ErrorText(state.errorMessage)

            SubmitButton(
                text = "Gửi mã",
                isLoading = state.isLoading,
                onClick = ::sendCode
            )
        } else {
            state.infoMessage?.let { message ->
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            OutlinedTextField(
                value = code,
                onValueChange = { value ->
                    code = value.filter { it.isDigit() }.take(6)
                    onInputChanged()
                },
                label = { Text("Mã khôi phục") },
                singleLine = true,
                enabled = !state.isLoading,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.NumberPassword,
                    imeAction = ImeAction.Next
                ),
                keyboardActions = KeyboardActions(
                    onNext = { focusManager.moveFocus(FocusDirection.Down) }
                ),
                modifier = Modifier.fillMaxWidth()
            )

            PasswordField(
                value = newPassword,
                onValueChange = { newPassword = it; onInputChanged() },
                label = "Mật khẩu mới (ít nhất $MIN_PASSWORD_LENGTH ký tự)",
                enabled = !state.isLoading,
                imeAction = ImeAction.Next,
                onImeAction = { focusManager.moveFocus(FocusDirection.Down) }
            )

            PasswordField(
                value = confirmPassword,
                onValueChange = { confirmPassword = it; onInputChanged() },
                label = "Nhập lại mật khẩu mới",
                enabled = !state.isLoading,
                imeAction = ImeAction.Done,
                onImeAction = ::resetPassword
            )

            ErrorText(state.errorMessage)

            SubmitButton(
                text = "Đặt lại mật khẩu",
                isLoading = state.isLoading,
                onClick = ::resetPassword
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TextButton(
                    onClick = {
                        code = ""
                        onChangeEmail()
                    },
                    enabled = !state.isLoading
                ) {
                    Text("Đổi email")
                }

                TextButton(
                    onClick = ::sendCode,
                    enabled = !state.isLoading && state.resendSeconds == 0
                ) {
                    Text(
                        if (state.resendSeconds > 0) "Gửi lại mã (${state.resendSeconds}s)"
                        else "Gửi lại mã"
                    )
                }
            }
        }

        TextButton(
            onClick = onBack,
            enabled = !state.isLoading,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        ) {
            Text("Quay lại đăng nhập")
        }
    }
}


/**
 * Khung chung: logo + tiêu đề, form ở giữa, cuộn được khi bàn phím mở.
 */
@Composable
private fun AuthLayout(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState()),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 440.dp)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CardShape)
                    .background(BrandBlue)
                    .align(Alignment.CenterHorizontally),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(40.dp)
                )
            }

            Text(
                text = "Driving Assistant",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )

            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )

            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
            )

            content()
        }
    }
}


@Composable
internal fun PasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    enabled: Boolean,
    imeAction: ImeAction,
    onImeAction: () -> Unit,
    modifier: Modifier = Modifier
) {
    var visible by remember { mutableStateOf(false) }

    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        enabled = enabled,
        visualTransformation =
            if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Password,
            imeAction = imeAction
        ),
        keyboardActions = KeyboardActions(
            onNext = { onImeAction() },
            onDone = { onImeAction() }
        ),
        trailingIcon = {
            TextButton(onClick = { visible = !visible }) {
                Text(if (visible) "Ẩn" else "Hiện")
            }
        },
        modifier = modifier.fillMaxWidth()
    )
}


@Composable
internal fun ErrorText(message: String?) {
    if (message != null) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error
        )
    }
}


@Composable
private fun SubmitButton(
    text: String,
    isLoading: Boolean,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        enabled = !isLoading,
        shape = CardShape,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                strokeWidth = 2.dp,
                modifier = Modifier.size(24.dp)
            )
        } else {
            Text(text, style = MaterialTheme.typography.titleMedium)
        }
    }
}


@Composable
private fun SwitchScreenRow(
    question: String,
    action: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = question,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        TextButton(
            onClick = onClick,
            enabled = enabled
        ) {
            Text(action)
        }
    }
}

// ----- Xem trước trong Android Studio (bấm Split) -----

@PortraitPreviews
@Composable
private fun LoginPreview() = PreviewApp {
    LoginContent(
        state = LoginUiState(),
        onInputChanged = {},
        onSubmit = { _, _ -> true },
        onOpenRegister = {},
        onForgotPassword = {}
    )
}

@PortraitPreviews
@Composable
private fun RegisterPreview() = PreviewApp {
    RegisterContent(
        state = RegisterUiState(),
        onInputChanged = {},
        onSubmit = { _, _, _, _ -> true },
        onOpenLogin = {}
    )
}

@PortraitPreviews
@Composable
private fun ForgotPasswordPreview() = PreviewApp {
    ForgotPasswordPreviewContent(ForgotPasswordUiState())
}

/** Bước 2: đã gửi mã, nhập mã và mật khẩu mới. */
@PortraitPreviews
@Composable
private fun ForgotPasswordCodePreview() = PreviewApp {
    ForgotPasswordPreviewContent(
        ForgotPasswordUiState(
            isCodeSent = true,
            infoMessage = "Nếu email đã đăng ký, mã khôi phục sẽ được gửi tới hộp thư.",
            resendSeconds = 42
        )
    )
}

@Composable
private fun ForgotPasswordPreviewContent(state: ForgotPasswordUiState) =
    ForgotPasswordContent(
        state = state,
        onInputChanged = {},
        onSendCode = { true },
        onResetPassword = { _, _, _, _ -> true },
        onChangeEmail = {},
        onBack = {}
    )
