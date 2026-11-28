package com.picui.app.ui.login

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.picui.app.PicuiApplication
import com.picui.app.data.AuthLink
import com.picui.app.data.RegisterOptions
import com.picui.app.data.RegisterRequest
import com.picui.app.ui.AppCard
import com.picui.app.ui.PrimaryButton
import com.picui.app.ui.theme.AppMotion
import com.picui.app.ui.theme.AppShapes
import com.picui.app.ui.theme.AppType
import com.picui.app.ui.theme.Dimens
import kotlinx.coroutines.launch

class LoginViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = (app as PicuiApplication).repository

    var loading by mutableStateOf(false)
        private set

    var error by mutableStateOf<String?>(null)
        private set

    /** 浏览器快捷登录：用一次性 code 换 token */
    fun exchange(code: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            loading = true
            error = null
            try {
                val res = repo.exchange(code)
                if (res.status) onSuccess() else error = res.message.ifBlank { "快捷登录失败，请重试" }
            } catch (e: Exception) {
                error = e.message ?: "网络异常，请检查网络后重试"
            } finally {
                loading = false
            }
        }
    }

    /** 注册配置：null 表示还没取到 */
    var options by mutableStateOf<RegisterOptions?>(null)
        private set

    var captcha by mutableStateOf<String?>(null)
        private set

    var captchaId by mutableStateOf("")
        private set

    var captchaLoading by mutableStateOf(false)
        private set

    init {
        loadOptions()
    }

    private fun loadOptions() {
        viewModelScope.launch {
            options = repo.registerOptions() ?: RegisterOptions(enabled = false)
        }
    }

    fun clearError() {
        error = null
    }

    fun refreshCaptcha() {
        viewModelScope.launch {
            captchaLoading = true
            runCatching { repo.captcha() }
                .onSuccess {
                    captchaId = it.id
                    captcha = it.question
                }
                .onFailure {
                    captchaId = ""
                    captcha = null
                }
            captchaLoading = false
        }
    }

    fun login(account: String, password: String, onSuccess: () -> Unit) {
        if (account.isBlank() || password.isBlank()) {
            error = "请输入账号和密码"
            return
        }
        viewModelScope.launch {
            loading = true
            error = null
            try {
                val res = repo.login(account, password)
                if (res.status) onSuccess() else error = res.message.ifBlank { "登录失败" }
            } catch (e: Exception) {
                error = e.message ?: "网络异常，请检查网络后重试"
            } finally {
                loading = false
            }
        }
    }

    /**
     * 注册。客户端先做一遍与网页端一致的校验，避免一次无谓的请求；
     * 服务端返回失败时，验证码已被消费，需要重新获取。
     */
    fun register(
        username: String,
        name: String,
        email: String,
        password: String,
        confirm: String,
        answer: String,
        onSuccess: (needVerify: Boolean) -> Unit,
    ) {
        val min = options?.passwordMin ?: 8
        val u = username.trim()
        val n = name.trim()
        val e = email.trim()

        error = when {
            u.isBlank() -> "请输入用户名"
            u.length > 30 -> "用户名最多 30 个字符"
            n.isBlank() -> "请输入昵称"
            e.isBlank() -> "请输入邮箱"
            !e.matches(Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) -> "邮箱格式不正确"
            password.length < min -> "密码至少 $min 位"
            password != confirm -> "两次输入的密码不一致"
            answer.isBlank() -> "请输入验证码计算结果"
            captchaId.isBlank() -> "验证码已失效，请刷新"
            else -> null
        }
        if (error != null) return

        viewModelScope.launch {
            loading = true
            try {
                val res = repo.register(
                    RegisterRequest(
                        username = u,
                        name = n,
                        email = e,
                        password = password,
                        passwordConfirmation = confirm,
                        captchaId = captchaId,
                        captchaAnswer = answer.trim(),
                    )
                )
                if (res.status) {
                    onSuccess(options?.needVerify == true)
                } else {
                    error = res.message.ifBlank { "注册失败" }
                    refreshCaptcha()
                }
            } catch (e: Exception) {
                error = e.message ?: "网络异常，请检查网络后重试"
                refreshCaptcha()
            } finally {
                loading = false
            }
        }
    }
}

/** 顶部品牌带高度：保持原有比例，靠平涂 + 品牌色低透明度分层 */
private val BrandBandHeight = 320.dp

/** 输入行高度：与 Material3 OutlinedTextField 的默认高度对齐，验证码块要跟输入框齐平 */
private val FieldHeight = 56.dp

@Composable
fun LoginScreen(onLoggedIn: () -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext as PicuiApplication
    val vm: LoginViewModel = viewModel()

    var tab by rememberSaveable { mutableStateOf(0) } // 0 登录 / 1 注册
    val focusManager = LocalFocusManager.current

    // 登录态
    var account by rememberSaveable { mutableStateOf(app.tokenStore.cachedAccount ?: "") }
    var password by rememberSaveable { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    // 注册态
    var username by rememberSaveable { mutableStateOf("") }
    var nickname by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var regPassword by rememberSaveable { mutableStateOf("") }
    var regConfirm by rememberSaveable { mutableStateOf("") }
    var regPasswordVisible by remember { mutableStateOf(false) }
    var captchaAnswer by rememberSaveable { mutableStateOf("") }

    val registerEnabled = vm.options?.enabled ?: false

    // 切到注册页时拉一次验证码
    LaunchedEffect(tab) {
        if (tab == 1) {
            vm.clearError()
            if (vm.captchaId.isBlank()) vm.refreshCaptcha()
        }
    }

    // 浏览器回跳：picui://auth?code=xxx → 直接换 token 登录
    val pendingCode = AuthLink.pendingCode
    LaunchedEffect(pendingCode) {
        if (!pendingCode.isNullOrBlank()) {
            AuthLink.clear()
            vm.exchange(pendingCode, onLoggedIn)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        // 顶部品牌带：品牌色 + 底部渐隐辉光，圆角下沿像一块透光玻璃板
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(BrandBandHeight)
                .clip(RoundedCornerShape(bottomStart = Dimens.RadiusXl, bottomEnd = Dimens.RadiusXl))
                .background(MaterialTheme.colorScheme.primary),
        )
        // 辉光层：品牌色向下渐隐 24dp，让登录卡有"浮在光上"的层次
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(BrandBandHeight)
                .padding(top = BrandBandHeight - 28.dp)
                .background(
                    androidx.compose.ui.graphics.Brush.verticalGradient(
                        listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                            MaterialTheme.colorScheme.primary.copy(alpha = 0f),
                        ),
                    ),
                ),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = Dimens.PagePadding),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(Dimens.TopBarHeight))

            // LOGO
            Box(
                modifier = Modifier
                    .size(Dimens.Avatar)
                    .clip(AppShapes.Card)
                    .background(MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Default.Bolt,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(Dimens.IconXl),
                )
            }
            Spacer(Modifier.height(Dimens.Space3))
            Text(
                "PICUI 图床",
                style = AppType.Display,
                color = MaterialTheme.colorScheme.onPrimary,
            )
            Spacer(Modifier.height(Dimens.Space1))
            Text(
                "随时上传、管理与外链你的图片",
                style = AppType.Caption,
                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.82f),
            )

            Spacer(Modifier.height(Dimens.Space5))

            // 主卡片：iOS 26 悬浮玻璃卡（微透底 + 顶部镜面高光 + 大圆角 + 投影）
            AppCard(
                modifier = Modifier
                    .shadow(24.dp, AppShapes.Card, ambientColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
            ) {
                Column(Modifier.fillMaxWidth()) {
                    if (registerEnabled) {
                        SegmentedTabs(selected = tab, onSelect = { tab = it })
                        Spacer(Modifier.height(Dimens.Space4))
                    } else {
                        Text(
                            "账号登录",
                            style = AppType.Title,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(Modifier.height(Dimens.Space3))
                    }

                    Crossfade(targetState = tab, animationSpec = tween(AppMotion.Fast), label = "auth") { current ->
                        if (current == 0) {
                            LoginForm(
                                account = account,
                                onAccountChange = { account = it; vm.clearError() },
                                password = password,
                                onPasswordChange = { password = it; vm.clearError() },
                                passwordVisible = passwordVisible,
                                onToggleVisible = { passwordVisible = !passwordVisible },
                                focusManager = focusManager,
                                onSubmit = {
                                    focusManager.clearFocus()
                                    vm.login(account, password, onLoggedIn)
                                },
                            )
                        } else {
                            RegisterForm(
                                username = username,
                                onUsername = { username = it; vm.clearError() },
                                nickname = nickname,
                                onNickname = { nickname = it; vm.clearError() },
                                email = email,
                                onEmail = { email = it; vm.clearError() },
                                password = regPassword,
                                onPassword = { regPassword = it; vm.clearError() },
                                confirm = regConfirm,
                                onConfirm = { regConfirm = it; vm.clearError() },
                                passwordVisible = regPasswordVisible,
                                onToggleVisible = { regPasswordVisible = !regPasswordVisible },
                                captchaQuestion = vm.captcha,
                                captchaLoading = vm.captchaLoading,
                                answer = captchaAnswer,
                                onAnswer = { captchaAnswer = it; vm.clearError() },
                                onRefreshCaptcha = { vm.refreshCaptcha() },
                                emailHint = emailHint(vm.options),
                                focusManager = focusManager,
                                onSubmit = {
                                    focusManager.clearFocus()
                                    vm.register(
                                        username = username,
                                        name = nickname,
                                        email = email,
                                        password = regPassword,
                                        confirm = regConfirm,
                                        answer = captchaAnswer,
                                    ) { needVerify ->
                                        captchaAnswer = ""
                                        vm.refreshCaptcha()
                                        val tip = if (needVerify) {
                                            "注册成功，验证邮件已发送到你的邮箱"
                                        } else {
                                            "注册成功，已自动登录"
                                        }
                                        Toast.makeText(context, tip, Toast.LENGTH_LONG).show()
                                        onLoggedIn()
                                    }
                                },
                            )
                        }
                    }

                    AnimatedError(vm.error)

                    Spacer(Modifier.height(Dimens.Space4))

                    PrimaryButton(
                        text = if (tab == 0) "登 录" else "注 册并登录",
                        loading = vm.loading,
                        onClick = {
                            focusManager.clearFocus()
                            if (tab == 0) {
                                vm.login(account, password, onLoggedIn)
                            } else {
                                vm.register(
                                    username = username,
                                    name = nickname,
                                    email = email,
                                    password = regPassword,
                                    confirm = regConfirm,
                                    answer = captchaAnswer,
                                ) { needVerify ->
                                    captchaAnswer = ""
                                    vm.refreshCaptcha()
                                    val tip = if (needVerify) {
                                        "注册成功，验证邮件已发送到你的邮箱"
                                    } else {
                                        "注册成功，已自动登录"
                                    }
                                    Toast.makeText(context, tip, Toast.LENGTH_LONG).show()
                                    onLoggedIn()
                                }
                            }
                        },
                    )

                    Spacer(Modifier.height(Dimens.Space4))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        HorizontalDivider(Modifier.weight(1f), color = MaterialTheme.colorScheme.outlineVariant)
                        Text(
                            "或",
                            style = AppType.Micro,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = Dimens.Space2),
                        )
                        HorizontalDivider(Modifier.weight(1f), color = MaterialTheme.colorScheme.outlineVariant)
                    }
                    Spacer(Modifier.height(Dimens.Space3))
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse("https://picui.cn/app-auth"))
                                )
                            }.onFailure {
                                Toast.makeText(context, "没有可用的浏览器", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(Dimens.ButtonHeight),
                        shape = AppShapes.Button,
                    ) {
                        Icon(
                            Icons.Default.OpenInBrowser,
                            contentDescription = null,
                            modifier = Modifier.size(Dimens.IconSm),
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(Modifier.width(Dimens.Space2))
                        Text(
                            "浏览器快捷登录",
                            style = AppType.BodyStrong,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Spacer(Modifier.height(Dimens.Space2))
                    Text(
                        "已在浏览器登录过？点这里免密码进入",
                        style = AppType.Micro,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center,
                    )

                    if (tab == 0) {
                        Spacer(Modifier.height(Dimens.Space1))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            TextButton(onClick = {
                                runCatching {
                                    context.startActivity(
                                        Intent(
                                            Intent.ACTION_VIEW,
                                            Uri.parse("https://picui.cn/forgot-password"),
                                        )
                                    )
                                }
                            }) {
                                Text(
                                    "忘记密码？",
                                    style = AppType.Caption,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(Dimens.Space4))
            Text(
                if (tab == 0) "使用你在 picui.cn 的账号密码登录"
                else "注册后自动登录，账号与网页端通用",
                style = AppType.Caption,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(Dimens.Space6))
        }
    }
}

private fun emailHint(options: RegisterOptions?): String {
    val domains = options?.emailDomains ?: emptyList()
    return when {
        domains.isEmpty() -> ""
        options?.emailWhitelist == true -> "支持邮箱：" + domains.take(4).joinToString(" / ") +
            if (domains.size > 4) " 等" else ""
        else -> ""
    }
}

@Composable
private fun SegmentedTabs(selected: Int, onSelect: (Int) -> Unit) {
    val track = MaterialTheme.colorScheme.surfaceVariant
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(AppShapes.Field)
            .background(track)
            .padding(Dimens.Space1),
    ) {
        listOf("登录", "注册").forEachIndexed { index, label ->
            val active = selected == index
            // 胶囊底色用透明度淡入淡出，不做位移/缩放
            val pillAlpha by animateFloatAsState(
                targetValue = if (active) 1f else 0f,
                animationSpec = tween(AppMotion.Fast),
                label = "tab-alpha",
            )
            val labelColor by animateColorAsState(
                targetValue = if (active) MaterialTheme.colorScheme.onPrimary
                else MaterialTheme.colorScheme.onSurfaceVariant,
                animationSpec = tween(AppMotion.Fast),
                label = "tab-label",
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(AppShapes.ButtonSmall)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = pillAlpha))
                    .clickable { onSelect(index) }
                    .padding(vertical = Dimens.Space2),
                contentAlignment = Alignment.Center,
            ) {
                Text(label, style = AppType.BodyStrong, color = labelColor)
            }
        }
    }
}

@Composable
private fun LoginForm(
    account: String,
    onAccountChange: (String) -> Unit,
    password: String,
    onPasswordChange: (String) -> Unit,
    passwordVisible: Boolean,
    onToggleVisible: () -> Unit,
    focusManager: androidx.compose.ui.focus.FocusManager,
    onSubmit: () -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
    AuthField(
        value = account,
        onValueChange = onAccountChange,
        label = "邮箱或用户名",
        icon = Icons.Default.Person,
        keyboardType = KeyboardType.Email,
        imeAction = ImeAction.Next,
        onNext = { focusManager.moveFocus(FocusDirection.Down) },
    )
    Spacer(Modifier.height(Dimens.Space3))
    AuthField(
        value = password,
        onValueChange = onPasswordChange,
        label = "密码",
        icon = Icons.Default.Lock,
        password = true,
        passwordVisible = passwordVisible,
        onToggleVisible = onToggleVisible,
        imeAction = ImeAction.Done,
        onDone = onSubmit,
    )
    }
}

@Composable
private fun RegisterForm(
    username: String,
    onUsername: (String) -> Unit,
    nickname: String,
    onNickname: (String) -> Unit,
    email: String,
    onEmail: (String) -> Unit,
    password: String,
    onPassword: (String) -> Unit,
    confirm: String,
    onConfirm: (String) -> Unit,
    passwordVisible: Boolean,
    onToggleVisible: () -> Unit,
    captchaQuestion: String?,
    captchaLoading: Boolean,
    answer: String,
    onAnswer: (String) -> Unit,
    onRefreshCaptcha: () -> Unit,
    emailHint: String,
    focusManager: androidx.compose.ui.focus.FocusManager,
    onSubmit: () -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
    AuthField(
        value = username,
        onValueChange = onUsername,
        label = "用户名",
        icon = Icons.Default.Person,
        imeAction = ImeAction.Next,
        onNext = { focusManager.moveFocus(FocusDirection.Down) },
    )
    Spacer(Modifier.height(Dimens.Space3))
    AuthField(
        value = nickname,
        onValueChange = onNickname,
        label = "昵称",
        icon = Icons.Default.Badge,
        imeAction = ImeAction.Next,
        onNext = { focusManager.moveFocus(FocusDirection.Down) },
    )
    Spacer(Modifier.height(Dimens.Space3))
    AuthField(
        value = email,
        onValueChange = onEmail,
        label = "邮箱",
        icon = Icons.Default.AlternateEmail,
        keyboardType = KeyboardType.Email,
        imeAction = ImeAction.Next,
        onNext = { focusManager.moveFocus(FocusDirection.Down) },
        supporting = emailHint.takeIf { it.isNotBlank() },
    )
    Spacer(Modifier.height(Dimens.Space3))
    AuthField(
        value = password,
        onValueChange = onPassword,
        label = "密码（至少 8 位）",
        icon = Icons.Default.Lock,
        password = true,
        passwordVisible = passwordVisible,
        onToggleVisible = onToggleVisible,
        imeAction = ImeAction.Next,
        onNext = { focusManager.moveFocus(FocusDirection.Down) },
    )
    Spacer(Modifier.height(Dimens.Space3))
    AuthField(
        value = confirm,
        onValueChange = onConfirm,
        label = "确认密码",
        icon = Icons.Default.Lock,
        password = true,
        passwordVisible = passwordVisible,
        onToggleVisible = onToggleVisible,
        imeAction = ImeAction.Next,
        onNext = { focusManager.moveFocus(FocusDirection.Down) },
    )
    Spacer(Modifier.height(Dimens.Space3))

    // 算式验证码
    Row(verticalAlignment = Alignment.CenterVertically) {
        Row(
            modifier = Modifier
                .height(FieldHeight)
                .clip(AppShapes.Field)
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .clickable { onRefreshCaptcha() }
                .padding(horizontal = Dimens.Space3),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (captchaLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(Dimens.IconXs),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.primary,
                )
            } else {
                Icon(
                    Icons.Default.Calculate,
                    contentDescription = null,
                    modifier = Modifier.size(Dimens.IconXs),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(Dimens.Space2))
            Text(
                captchaQuestion ?: "点此获取",
                style = AppType.BodyStrong,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        Spacer(Modifier.width(Dimens.Space2))
        OutlinedTextField(
            value = answer,
            onValueChange = { if (it.length <= 4) onAnswer(it.filter { c -> c.isDigit() || c == '-' }) },
            label = { Text("结果", style = AppType.Caption) },
            singleLine = true,
            modifier = Modifier.weight(1f),
            shape = AppShapes.Field,
            textStyle = AppType.Body,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Number,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(onDone = { onSubmit() }),
        )
        Spacer(Modifier.width(Dimens.Space1))
        IconButton(onClick = onRefreshCaptcha, enabled = !captchaLoading) {
            Icon(
                Icons.Default.Refresh,
                contentDescription = "换一题",
                modifier = Modifier.size(Dimens.IconMd),
                tint = MaterialTheme.colorScheme.primary,
            )
        }
    }
    }
}

@Composable
private fun AuthField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Next,
    onNext: (() -> Unit)? = null,
    onDone: (() -> Unit)? = null,
    password: Boolean = false,
    passwordVisible: Boolean = false,
    onToggleVisible: (() -> Unit)? = null,
    supporting: String? = null,
) {
    val supportingContent: (@Composable () -> Unit)? = if (supporting != null) {
        { Text(supporting, style = AppType.Micro, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    } else null

    val trailing: (@Composable () -> Unit)? = if (password && onToggleVisible != null) {
        {
            IconButton(onClick = onToggleVisible) {
                Icon(
                    if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                    contentDescription = if (passwordVisible) "隐藏密码" else "显示密码",
                    modifier = Modifier.size(Dimens.IconSm),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    } else null

    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, style = AppType.Caption) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        shape = AppShapes.Field,
        textStyle = AppType.Body,
        leadingIcon = {
            Icon(
                icon,
                contentDescription = null,
                modifier = Modifier.size(Dimens.IconSm),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        supportingText = supportingContent,
        visualTransformation = when {
            !password -> VisualTransformation.None
            passwordVisible -> VisualTransformation.None
            else -> PasswordVisualTransformation()
        },
        keyboardOptions = KeyboardOptions(
            keyboardType = if (password) KeyboardType.Password else keyboardType,
            imeAction = imeAction,
        ),
        keyboardActions = KeyboardActions(
            onNext = { onNext?.invoke() },
            onDone = { onDone?.invoke() },
        ),
        trailingIcon = trailing,
    )
}

@Composable
private fun AnimatedError(message: String?) {
    AnimatedVisibility(visible = message != null) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = Dimens.Space2)
                .clip(AppShapes.CardSmall)
                .background(MaterialTheme.colorScheme.errorContainer)
                .padding(horizontal = Dimens.Space3, vertical = Dimens.Space2),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Default.ErrorOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(Dimens.IconXs),
            )
            Spacer(Modifier.width(Dimens.Space2))
            Text(
                message ?: "",
                style = AppType.Caption,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
        }
    }
}
