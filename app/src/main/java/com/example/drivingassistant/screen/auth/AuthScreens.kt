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
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.runtime.rememberCoroutineScope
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
import com.example.drivingassistant.data.local.AuthSession
import com.example.drivingassistant.network.ForgotPasswordRequest
import com.example.drivingassistant.network.LoginRequest
import com.example.drivingassistant.network.RegisterRequest
import com.example.drivingassistant.network.ResetPasswordRequest
import com.example.drivingassistant.network.RetrofitClient
import com.example.drivingassistant.network.toUserMessage
import com.example.drivingassistant.ui.theme.BrandBlue
import com.example.drivingassistant.ui.theme.StatusDanger
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import retrofit2.HttpException

// Cùng quy tắc với backend (schemas.py)
private val EMAIL_REGEX = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")
private const val MIN_PASSWORD_LENGTH = 6

internal fun validatePassword(password: String): String? =
    if (password.length < MIN_PASSWORD_LENGTH) {
        "Mật khẩu cần ít nhất $MIN_PASSWORD_LENGTH ký tự"
    } else {
        null
    }

internal fun validateEmail(email: String): String? =
    when {
        email.isBlank() -> "Vui lòng nhập email"
        !EMAIL_REGEX.matches(email.trim()) -> "Email không hợp lệ"
        else -> null
    }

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
    notice: String? = null
) {
    val coroutineScope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current

    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun submit() {
        if (isLoading) return

        if (email.isBlank() || password.isEmpty()) {
            errorMessage = "Vui lòng nhập email và mật khẩu"
            return
        }

        focusManager.clearFocus()

        coroutineScope.launch {
            isLoading = true
            errorMessage = null

            try {
                val response =
                    RetrofitClient.api.login(
                        LoginRequest(
                            email = email.trim(),
                            password = password
                        )
                    )

                AuthSession.login(response.accessToken, response.user)
                onLoggedIn()

            } catch (e: Exception) {
                errorMessage = e.toUserMessage("Đăng nhập không thành công")
            } finally {
                isLoading = false
            }
        }
    }

    AuthLayout(
        title = "Đăng nhập",
        subtitle = "Đăng nhập để lưu và xem lại hành trình của bạn",
        modifier = modifier
    ) {
        if (notice != null && errorMessage == null) {
            Text(
                text = notice,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }

        OutlinedTextField(
            value = email,
            onValueChange = { email = it; errorMessage = null },
            label = { Text("Email") },
            singleLine = true,
            enabled = !isLoading,
            keyboardOptions = emailKeyboard,
            keyboardActions = KeyboardActions(
                onNext = { focusManager.moveFocus(FocusDirection.Down) }
            ),
            modifier = Modifier.fillMaxWidth()
        )

        PasswordField(
            value = password,
            onValueChange = { password = it; errorMessage = null },
            label = "Mật khẩu",
            enabled = !isLoading,
            imeAction = ImeAction.Done,
            onImeAction = ::submit
        )

        TextButton(
            onClick = onForgotPassword,
            enabled = !isLoading,
            modifier = Modifier.align(Alignment.End)
        ) {
            Text("Quên mật khẩu?")
        }

        ErrorText(errorMessage)

        SubmitButton(
            text = "Đăng nhập",
            isLoading = isLoading,
            onClick = ::submit
        )

        SwitchScreenRow(
            question = "Chưa có tài khoản?",
            action = "Đăng ký",
            enabled = !isLoading,
            onClick = onOpenRegister
        )
    }
}


@Composable
fun RegisterScreen(
    onRegistered: () -> Unit,
    onOpenLogin: () -> Unit,
    modifier: Modifier = Modifier
) {
    val coroutineScope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current

    var fullName by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var confirmPassword by rememberSaveable { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun validate(): String? = when {
        fullName.isBlank() -> "Vui lòng nhập họ tên"
        validateEmail(email) != null -> validateEmail(email)
        validatePassword(password) != null -> validatePassword(password)
        password != confirmPassword -> "Mật khẩu nhập lại không khớp"
        else -> null
    }

    fun submit() {
        if (isLoading) return

        val error = validate()
        if (error != null) {
            errorMessage = error
            return
        }

        focusManager.clearFocus()

        coroutineScope.launch {
            isLoading = true
            errorMessage = null

            try {
                val response =
                    RetrofitClient.api.register(
                        RegisterRequest(
                            email = email.trim(),
                            password = password,
                            fullName = fullName.trim()
                        )
                    )

                AuthSession.login(response.accessToken, response.user)
                onRegistered()

            } catch (e: Exception) {
                errorMessage = e.toUserMessage("Đăng ký không thành công")
            } finally {
                isLoading = false
            }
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
            onValueChange = { fullName = it; errorMessage = null },
            label = { Text("Họ và tên") },
            singleLine = true,
            enabled = !isLoading,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            keyboardActions = nextField,
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = email,
            onValueChange = { email = it; errorMessage = null },
            label = { Text("Gmail") },
            placeholder = { Text("ten@gmail.com") },
            supportingText = { Text("Mã khôi phục mật khẩu sẽ gửi tới địa chỉ này") },
            singleLine = true,
            enabled = !isLoading,
            keyboardOptions = emailKeyboard,
            keyboardActions = nextField,
            modifier = Modifier.fillMaxWidth()
        )

        PasswordField(
            value = password,
            onValueChange = { password = it; errorMessage = null },
            label = "Mật khẩu (ít nhất $MIN_PASSWORD_LENGTH ký tự)",
            enabled = !isLoading,
            imeAction = ImeAction.Next,
            onImeAction = { focusManager.moveFocus(FocusDirection.Down) }
        )

        PasswordField(
            value = confirmPassword,
            onValueChange = { confirmPassword = it; errorMessage = null },
            label = "Nhập lại mật khẩu",
            enabled = !isLoading,
            imeAction = ImeAction.Done,
            onImeAction = ::submit
        )

        ErrorText(errorMessage)

        SubmitButton(
            text = "Đăng ký",
            isLoading = isLoading,
            onClick = ::submit
        )

        SwitchScreenRow(
            question = "Đã có tài khoản?",
            action = "Đăng nhập",
            enabled = !isLoading,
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
    modifier: Modifier = Modifier
) {
    val coroutineScope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current

    var email by rememberSaveable { mutableStateOf("") }
    var code by rememberSaveable { mutableStateOf("") }
    var newPassword by rememberSaveable { mutableStateOf("") }
    var confirmPassword by rememberSaveable { mutableStateOf("") }
    var codeSent by rememberSaveable { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var infoMessage by remember { mutableStateOf<String?>(null) }

    // Đếm ngược trước khi cho gửi lại mã (backend giới hạn 60 giây)
    var resendSeconds by remember { mutableStateOf(0) }

    LaunchedEffect(resendSeconds) {
        if (resendSeconds > 0) {
            delay(1_000L)
            resendSeconds -= 1
        }
    }

    fun sendCode() {
        if (isLoading) return

        val error = validateEmail(email)
        if (error != null) {
            errorMessage = error
            return
        }

        focusManager.clearFocus()

        coroutineScope.launch {
            isLoading = true
            errorMessage = null

            try {
                val response =
                    RetrofitClient.api.forgotPassword(
                        ForgotPasswordRequest(email = email.trim())
                    )

                infoMessage = response.message
                codeSent = true
                resendSeconds = 60

            } catch (e: Exception) {
                errorMessage = e.toUserMessage("Không gửi được mã")
            } finally {
                isLoading = false
            }
        }
    }

    fun resetPassword() {
        if (isLoading) return

        val error = when {
            !Regex("^\\d{6}$").matches(code.trim()) -> "Mã khôi phục gồm 6 chữ số"
            validatePassword(newPassword) != null -> validatePassword(newPassword)
            newPassword != confirmPassword -> "Mật khẩu nhập lại không khớp"
            else -> null
        }
        if (error != null) {
            errorMessage = error
            return
        }

        focusManager.clearFocus()

        coroutineScope.launch {
            isLoading = true
            errorMessage = null

            try {
                val response =
                    RetrofitClient.api.resetPassword(
                        ResetPasswordRequest(
                            email = email.trim(),
                            code = code.trim(),
                            newPassword = newPassword
                        )
                    )

                if (response.isSuccessful) {
                    onPasswordReset()
                } else {
                    errorMessage = HttpException(response).toUserMessage("Không đặt lại được mật khẩu")
                }

            } catch (e: Exception) {
                errorMessage = e.toUserMessage("Không đặt lại được mật khẩu")
            } finally {
                isLoading = false
            }
        }
    }

    AuthLayout(
        title = "Quên mật khẩu",
        subtitle =
            if (codeSent) "Nhập mã 6 số trong email và mật khẩu mới"
            else "Nhập Gmail đã đăng ký để nhận mã khôi phục",
        modifier = modifier
    ) {
        OutlinedTextField(
            value = email,
            onValueChange = { email = it; errorMessage = null },
            label = { Text("Gmail") },
            singleLine = true,
            // Đã gửi mã thì khoá email, muốn đổi thì bấm "Đổi email"
            enabled = !isLoading && !codeSent,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Email,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(onDone = { sendCode() }),
            modifier = Modifier.fillMaxWidth()
        )

        if (!codeSent) {
            ErrorText(errorMessage)

            SubmitButton(
                text = "Gửi mã",
                isLoading = isLoading,
                onClick = ::sendCode
            )
        } else {
            if (infoMessage != null) {
                Text(
                    text = infoMessage!!,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            OutlinedTextField(
                value = code,
                onValueChange = { value ->
                    code = value.filter { it.isDigit() }.take(6)
                    errorMessage = null
                },
                label = { Text("Mã khôi phục") },
                singleLine = true,
                enabled = !isLoading,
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
                onValueChange = { newPassword = it; errorMessage = null },
                label = "Mật khẩu mới (ít nhất $MIN_PASSWORD_LENGTH ký tự)",
                enabled = !isLoading,
                imeAction = ImeAction.Next,
                onImeAction = { focusManager.moveFocus(FocusDirection.Down) }
            )

            PasswordField(
                value = confirmPassword,
                onValueChange = { confirmPassword = it; errorMessage = null },
                label = "Nhập lại mật khẩu mới",
                enabled = !isLoading,
                imeAction = ImeAction.Done,
                onImeAction = ::resetPassword
            )

            ErrorText(errorMessage)

            SubmitButton(
                text = "Đặt lại mật khẩu",
                isLoading = isLoading,
                onClick = ::resetPassword
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TextButton(
                    onClick = {
                        codeSent = false
                        code = ""
                        infoMessage = null
                        errorMessage = null
                    },
                    enabled = !isLoading
                ) {
                    Text("Đổi email")
                }

                TextButton(
                    onClick = ::sendCode,
                    enabled = !isLoading && resendSeconds == 0
                ) {
                    Text(if (resendSeconds > 0) "Gửi lại mã (${resendSeconds}s)" else "Gửi lại mã")
                }
            }
        }

        TextButton(
            onClick = onBack,
            enabled = !isLoading,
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
                .padding(horizontal = 24.dp, vertical = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(BrandBlue)
                    .align(Alignment.CenterHorizontally),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(36.dp)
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
            color = StatusDanger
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
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                strokeWidth = 2.dp,
                modifier = Modifier.size(22.dp)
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
