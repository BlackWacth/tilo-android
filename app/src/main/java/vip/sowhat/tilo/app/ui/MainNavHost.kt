package vip.sowhat.tilo.app.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import vip.sowhat.tilo.feature.flow.FlowScreen
import vip.sowhat.tilo.feature.profile.ProfileRoute
import vip.sowhat.tilo.feature.review.ReviewScreen

private enum class MainTab(val route: String, val label: String) {
    Flow("flow", "学习"),
    Review("review", "复习"),
    Profile("profile", "我的"),
}

private val MainTab.icon: ImageVector
    get() = when (this) {
        MainTab.Flow -> Icons.Filled.Home
        MainTab.Review -> Icons.Filled.Star
        MainTab.Profile -> Icons.Filled.Person
    }

/** 已登录主壳：底部三栏（学习 / 复习 / 我的）+ 三个顶层路由。 */
@Composable
fun MainNavHost(modifier: Modifier = Modifier) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: MainTab.Flow.route

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surface,
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                tonalElevation = androidx.compose.ui.unit.Dp.Hairline,
            ) {
                MainTab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = currentRoute == tab.route,
                        onClick = {
                            if (currentRoute != tab.route) {
                                navController.navigate(tab.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        },
                        icon = { Icon(imageVector = tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label) },
                    )
                }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = MainTab.Flow.route,
            modifier = Modifier.padding(innerPadding),
        ) {
            composable(MainTab.Flow.route) { FlowScreen() }
            composable(MainTab.Review.route) { ReviewScreen() }
            composable(MainTab.Profile.route) { ProfileRoute() }
        }
    }
}
