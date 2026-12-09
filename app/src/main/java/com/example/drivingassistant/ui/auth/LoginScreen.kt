package com.example.drivingassistant.ui.auth

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

@Composable
fun LoginScreen(
    onLoggedIn: () -> Unit,
    onOpenRegister: () -> Unit,
    onForgotPassword: () -> Unit,
    modifier: Modifier = Modifier,
    notice: String? = null,
    viewModel: LoginViewModel = viewModel(factory = LoginViewModel.Factory)
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    // Đăng nhập xong thì chuyển màn, một lần
    LaunchedEffect(uiState.loggedIn) {
        if (uiState.loggedIn) {
            onLoggedIn()
            viewModel.onNavigated()
        }
    }

    LoginContent(
        uiState = uiState,
        notice = notice,
        onEmailChange = viewModel::onEmailChange,
        onPasswordChange = viewModel::onPasswordChange,
        onSubmit = viewModel::submit,
        onForgotPassword = onForgotPassword,
        onOpenRegister = onOpenRegister,
        modifier = modifier
    )
}


/** [onSubmit] trả true khi đã bắt đầu đăng nhập. */
@Composable
private fun LoginContent(
    uiState: LoginUiState,
    notice: String?,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onSubmit: () -> Boolean,
    onForgotPassword: () -> Unit,
    onOpenRegister: () -> Unit,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current

    fun submit() {
        if (onSubmit()) {
            focusManager.clearFocus()
        }
    }

    AuthLayout(
        title = "Đăng nhập",
        subtitle = "Đăng nhập để lưu và xem lại hành trình của bạn",
        modifier = modifier
    ) {
        if (notice != null && uiState.errorMessage == null) {
            Text(
                text = notice,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }

        OutlinedTextField(
            value = uiState.email,
            onValueChange = onEmailChange,
            label = { Text("Email") },
            singleLine = true,
            enabled = !uiState.isLoading,
            keyboardOptions = emailKeyboard,
            keyboardActions = KeyboardActions(
                onNext = { focusManager.moveFocus(FocusDirection.Down) }
            ),
            modifier = Modifier.fillMaxWidth()
        )

        PasswordField(
            value = uiState.password,
            onValueChange = onPasswordChange,
            label = "Mật khẩu",
            enabled = !uiState.isLoading,
            imeAction = ImeAction.Done,
            onImeAction = ::submit
        )

        TextButton(
            onClick = onForgotPassword,
            enabled = !uiState.isLoading,
            modifier = Modifier.align(Alignment.End)
        ) {
            Text("Quên mật khẩu?")
        }

        ErrorText(uiState.errorMessage)

        SubmitButton(
            text = "Đăng nhập",
            isLoading = uiState.isLoading,
            onClick = ::submit
        )

        SwitchScreenRow(
            question = "Chưa có tài khoản?",
            action = "Đăng ký",
            enabled = !uiState.isLoading,
            onClick = onOpenRegister
        )
    }
}
