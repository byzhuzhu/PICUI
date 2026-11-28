package com.picui.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.picui.app.data.AuthLink
import com.picui.app.ui.LoadingBox
import com.picui.app.ui.MainScreen
import com.picui.app.ui.UpdateChecker
import com.picui.app.ui.login.LoginScreen
import com.picui.app.ui.theme.PicuiTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleAuthLink(intent)
        setContent {
            PicuiTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    // 更新检查放在最外层：登录页也能收到提示，不再只在登录后检查
                    UpdateChecker()
                    PicuiRoot()
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleAuthLink(intent)
    }

    /** 处理 picui://auth?code=xxx 回跳 */
    private fun handleAuthLink(intent: Intent?) {
        val data = intent?.data ?: return
        if (data.scheme != "picui" || data.host != "auth") return
        AuthLink.offer(data.getQueryParameter("code"))
        // 清掉 data，避免配置变更后重复处理同一个 code
        intent.data = null
    }
}

@Composable
private fun PicuiRoot() {
    val context = LocalContext.current
    val app = context.applicationContext as PicuiApplication

    var ready by remember { mutableStateOf(false) }
    var loggedIn by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        app.tokenStore.loadCache()
        loggedIn = !app.tokenStore.cachedToken.isNullOrBlank()
        ready = true
    }

    when {
        !ready -> LoadingBox(skeleton = false)
        !loggedIn -> LoginScreen(onLoggedIn = { loggedIn = true })
        else -> MainScreen(onLoggedOut = { loggedIn = false })
    }
}
