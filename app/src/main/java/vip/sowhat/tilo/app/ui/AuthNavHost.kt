package vip.sowhat.tilo.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import vip.sowhat.tilo.feature.auth.LoginRoute
import vip.sowhat.tilo.feature.auth.RegisterRoute

private object AuthRoutes {
    const val LOGIN = "login"
    const val REGISTER = "register"
}

/** 未登录时的 auth 图（无游客）。登录/注册成功后 SessionState 切换，整个图被主壳替换。 */
@Composable
fun AuthNavHost(modifier: Modifier = Modifier) {
    val navController = rememberNavController()
    NavHost(
        navController = navController,
        startDestination = AuthRoutes.LOGIN,
        modifier = modifier,
    ) {
        composable(AuthRoutes.LOGIN) {
            LoginRoute(
                onNavigateToRegister = {
                    navController.navigate(AuthRoutes.REGISTER) { launchSingleTop = true }
                },
            )
        }
        composable(AuthRoutes.REGISTER) {
            RegisterRoute(
                onBack = { navController.popBackStack() },
                onNavigateToLogin = { navController.popBackStack(AuthRoutes.LOGIN, inclusive = false) },
            )
        }
    }
}
