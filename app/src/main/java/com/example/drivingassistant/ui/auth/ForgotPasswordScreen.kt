package com.example.drivingassistant.ui.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

/**
 * Quên mật khẩu, 2 bước (xem [ForgotPasswordViewModel]). Đặt lại xong thì gọi [onPasswordReset].
 */
@Composable
fun ForgotPasswordScreen(
    onPasswordReset: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ForgotPasswordViewModel = viewModel(factory = ForgotPasswordViewModel.Factory)
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    // Đặt lại mật khẩu xong thì quay về Đăng nhập, một lần
    LaunchedEffect(uiState.passwordReset) {
        if (uiState.passwordReset) {
            onPasswordReset()
            viewModel.onNavigated()
        }
    }

    ForgotPasswordContent(
        uiState = uiState,
        onEmailChange = viewModel::onEmailChange,
        onCodeChange = viewModel::onCodeChange,
        onNewPasswordChange = viewModel::onNewPasswordChange,
        onConfirmPasswordChange = viewModel::onConfirmPasswordChange,
        onSendCode = viewModel::sendCode,
        onResetPassword = viewModel::resetPassword,
        onChangeEmail = viewModel::changeEmail,
        onBack = onBack,
        modifier = modifier
    )
}


/** [onSendCode], [onResetPassword] trả true khi đã bắt đầu gọi máy chủ. */
@Composable
private fun ForgotPasswordContent(
    uiState: ForgotPasswordUiState,
    onEmailChange: (String) -> Unit,
    onCodeChange: (String) -> Unit,
    onNewPasswordChange: (String) -> Unit,
    onConfirmPasswordChange: (String) -> Unit,
    onSendCode: () -> Boolean,
    onResetPassword: () -> Boolean,
    onChangeEmail: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current

    fun sendCode() {
        if (onSendCode()) {
            focusManager.clearFocus()
        }
    }

    fun resetPassword() {
        if (onResetPassword()) {
            focusManager.clearFocus()
        }
    }

    AuthLayout(
        title = "Quên mật khẩu",
        subtitle =
            if (uiState.isCodeSent) "Nhập mã 6 số trong email và mật khẩu mới"
            else "Nhập Gmail đã đăng ký để nhận mã khôi phục",
        modifier = modifier
    ) {
        OutlinedTextField(
            value = uiState.email,
            onValueChange = onEmailChange,
            label = { Text("Gmail") },
            singleLine = true,
            // Đã gửi mã thì khoá email, muốn đổi thì bấm "Đổi email"
            enabled = !uiState.isLoading && !uiState.isCodeSent,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Email,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(onDone = { sendCode() }),
            modifier = Modifier.fillMaxWidth()
        )

        if (!uiState.isCodeSent) {
            ErrorText(uiState.errorMessage)

            SubmitButton(
                text = "Gửi mã",
                isLoading = uiState.isLoading,
                onClick = ::sendCode
            )
        } else {
            if (uiState.infoMessage != null) {
                Text(
                    text = uiState.infoMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            OutlinedTextField(
                value = uiState.code,
                onValueChange = onCodeChange,
                label = { Text("Mã khôi phục") },
                singleLine = true,
                enabled = !uiState.isLoading,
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
                value = uiState.newPassword,
                onValueChange = onNewPasswordChange,
                label = "Mật khẩu mới (ít nhất $MIN_PASSWORD_LENGTH ký tự)",
                enabled = !uiState.isLoading,
                imeAction = ImeAction.Next,
                onImeAction = { focusManager.moveFocus(FocusDirection.Down) }
            )

            PasswordField(
                value = uiState.confirmPassword,
                onValueChange = onConfirmPasswordChange,
                label = "Nhập lại mật khẩu mới",
                enabled = !uiState.isLoading,
                imeAction = ImeAction.Done,
                onImeAction = ::resetPassword
            )

            ErrorText(uiState.errorMessage)

            SubmitButton(
                text = "Đặt lại mật khẩu",
                isLoading = uiState.isLoading,
                onClick = ::resetPassword
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TextButton(
                    onClick = onChangeEmail,
                    enabled = !uiState.isLoading
                ) {
                    Text("Đổi email")
                }

                TextButton(
                    onClick = ::sendCode,
                    enabled = !uiState.isLoading && uiState.resendSeconds == 0
                ) {
                    Text(
                        if (uiState.resendSeconds > 0) "Gửi lại mã (${uiState.resendSeconds}s)"
                        else "Gửi lại mã"
                    )
                }
            }
        }

        TextButton(
            onClick = onBack,
            enabled = !uiState.isLoading,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        ) {
            Text("Quay lại đăng nhập")
        }
    }
}
