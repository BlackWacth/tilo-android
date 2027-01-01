package vip.sowhat.tilo.app.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import vip.sowhat.tilo.core.data.session.SessionState

/**
 * 登录守卫：
 * - Checking → Splash（启动检查中）
 * - LoggedOut → 只显示登录/注册图（无游客）
 * - LoggedIn  → 带底部三栏的主壳（学习 / 复习 / 我的）
 */
@Composable
fun TiloApp(viewModel: AppViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        when (state) {
            SessionState.Checking -> SplashScreen()
            SessionState.LoggedOut -> AuthNavHost()
            is SessionState.LoggedIn -> MainNavHost()
        }
    }
}
