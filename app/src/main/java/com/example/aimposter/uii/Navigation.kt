package com.example.aimposter.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.*

sealed class Screen(val route: String, val label: String) {
    data object Detector : Screen("detector", "Детектор")
    data object Trainer : Screen("trainer", "Тренажер")
    data object About : Screen("about", "О программе")
    // Новый экран, который не будет отображаться в нижней панели
    data object SwipeTest : Screen("swipe_test", "Тест")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppNav() {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route

    Scaffold(
        bottomBar = {
            // Скрываем нижнюю панель, когда пользователь проходит тест (опционально)
            if (currentRoute != Screen.SwipeTest.route) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    tonalElevation = 8.dp
                ) {
                    NavigationBarItem(
                        selected = currentRoute == Screen.Detector.route,
                        onClick = { nav.navigate(Screen.Detector.route) { launchSingleTop = true } },
                        icon = { Icon(Icons.Filled.Build, null) },
                        label = { Text(Screen.Detector.label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.background
                        )
                    )
                    NavigationBarItem(
                        selected = currentRoute == Screen.Trainer.route,
                        onClick = { nav.navigate(Screen.Trainer.route) { launchSingleTop = true } },
                        icon = { Icon(Icons.Filled.School, null) },
                        label = { Text(Screen.Trainer.label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.background
                        )
                    )
                    NavigationBarItem(
                        selected = currentRoute == Screen.About.route,
                        onClick = { nav.navigate(Screen.About.route) { launchSingleTop = true } },
                        icon = { Icon(Icons.Filled.Info, null) },
                        label = { Text(Screen.About.label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.background
                        )
                    )
                }
            }
        }
    ) { padding ->
        NavHost(nav, startDestination = Screen.Detector.route, Modifier.padding(padding)) {
            composable(Screen.Detector.route) { DetectorScreen() }
            composable(Screen.Trainer.route) {
                TrainerScreen(onStartSwipeTest = { nav.navigate(Screen.SwipeTest.route) })
            }
            composable(Screen.SwipeTest.route) {
                // По завершении теста возвращаемся назад (в тренажер)
                SwipeTestScreen(onFinish = { nav.popBackStack() })
            }
            composable(Screen.About.route) { AboutScreen() }
        }
    }
}