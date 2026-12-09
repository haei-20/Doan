package com.example.drivingassistant.ui.auth

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

@Composable
fun RegisterScreen(
    onRegistered: () -> Unit,
    onOpenLogin: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: RegisterViewModel = viewModel(factory = RegisterViewModel.Factory)
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    // Đăng ký xong (đã đăng nhập) thì chuyển màn, một lần
    LaunchedEffect(uiState.registered) {
        if (uiState.registered) {
            onRegistered()
            viewModel.onNavigated()
        }
    }

    RegisterContent(
        uiState = uiState,
        onFullNameChange = viewModel::onFullNameChange,
        onEmailChange = viewModel::onEmailChange,
        onPasswordChange = viewModel::onPasswordChange,
        onConfirmPasswordChange = viewModel::onConfirmPasswordChange,
        onSubmit = viewModel::submit,
        onOpenLogin = onOpenLogin,
        modifier = modifier
    )
}


/** [onSubmit] trả true khi đã bắt đầu đăng ký. */
@Composable
private fun RegisterContent(
    uiState: RegisterUiState,
    onFullNameChange: (String) -> Unit,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onConfirmPasswordChange: (String) -> Unit,
    onSubmit: () -> Boolean,
    onOpenLogin: () -> Unit,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current

    fun submit() {
        if (onSubmit()) {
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
            value = uiState.fullName,
            onValueChange = onFullNameChange,
            label = { Text("Họ và tên") },
            singleLine = true,
            enabled = !uiState.isLoading,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            keyboardActions = nextField,
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = uiState.email,
            onValueChange = onEmailChange,
            label = { Text("Gmail") },
            placeholder = { Text("ten@gmail.com") },
            supportingText = { Text("Mã khôi phục mật khẩu sẽ gửi tới địa chỉ này") },
            singleLine = true,
            enabled = !uiState.isLoading,
            keyboardOptions = emailKeyboard,
            keyboardActions = nextField,
            modifier = Modifier.fillMaxWidth()
        )

        PasswordField(
            value = uiState.password,
            onValueChange = onPasswordChange,
            label = "Mật khẩu (ít nhất $MIN_PASSWORD_LENGTH ký tự)",
            enabled = !uiState.isLoading,
            imeAction = ImeAction.Next,
            onImeAction = { focusManager.moveFocus(FocusDirection.Down) }
        )

        PasswordField(
            value = uiState.confirmPassword,
            onValueChange = onConfirmPasswordChange,
            label = "Nhập lại mật khẩu",
            enabled = !uiState.isLoading,
            imeAction = ImeAction.Done,
            onImeAction = ::submit
        )

        ErrorText(uiState.errorMessage)

        SubmitButton(
            text = "Đăng ký",
            isLoading = uiState.isLoading,
            onClick = ::submit
        )

        SwitchScreenRow(
            question = "Đã có tài khoản?",
            action = "Đăng nhập",
            enabled = !uiState.isLoading,
            onClick = onOpenLogin
        )
    }
}
