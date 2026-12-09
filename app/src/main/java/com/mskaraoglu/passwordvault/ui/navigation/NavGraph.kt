package com.mskaraoglu.passwordvault.ui.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.navArgument
import com.mskaraoglu.passwordvault.ui.screens.addentry.AddEditEntryScreen
import com.mskaraoglu.passwordvault.ui.screens.auth.AuthScreen
import com.mskaraoglu.passwordvault.ui.screens.backup.BackupScreen
import com.mskaraoglu.passwordvault.ui.screens.detail.PlatformDetailScreen
import com.mskaraoglu.passwordvault.ui.screens.home.HomeScreen
import com.mskaraoglu.passwordvault.ui.screens.passwordgenerator.PasswordGeneratorScreen
import com.mskaraoglu.passwordvault.ui.screens.security.SecurityAuditScreen
import com.mskaraoglu.passwordvault.ui.screens.settings.SettingsScreen
import com.mskaraoglu.passwordvault.ui.screens.statistics.StatisticsScreen
import com.mskaraoglu.passwordvault.ui.screens.trash.TrashScreen
import com.mskaraoglu.passwordvault.ui.screens.trust.TrustCenterScreen

@Composable
fun PasswordVaultNavGraph(
    navController: NavHostController,
    startDestination: String = Screen.Auth.route,
    lockVersion: Long = 0L,
    onVaultUnlocked: () -> Unit = {},
    onVaultLocked: () -> Unit = {}
) {
    // Otomatik kilit tetiklendiğinde tüm geçmişi temizleyip Auth ekranına dön
    LaunchedEffect(lockVersion) {
        if (lockVersion > 0L) {
            onVaultLocked()
            navController.navigate(Screen.Auth.route) {
                popUpTo(0) { inclusive = true }
                launchSingleTop = true
            }
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val showBottomBar = currentRoute in BottomNavTab.topLevelRoutes

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp
                ) {
                    BottomNavTab.tabs.forEach { tab ->
                        val selected = currentRoute == tab.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                if (!selected) {
                                    navController.navigate(tab.route) {
                                        popUpTo(Screen.Home.route) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = tab.label
                                )
                            },
                            label = {
                                Text(
                                    text = tab.label,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                )
                            }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = startDestination,
            modifier = Modifier.padding(bottom = if (showBottomBar) innerPadding.calculateBottomPadding() else 0.dp),
            enterTransition = {
                fadeIn(animationSpec = tween(220)) + slideInHorizontally(
                    animationSpec = tween(220),
                    initialOffsetX = { it / 6 }
                )
            },
            exitTransition = {
                fadeOut(animationSpec = tween(200))
            },
            popEnterTransition = {
                fadeIn(animationSpec = tween(220))
            },
            popExitTransition = {
                fadeOut(animationSpec = tween(200)) + slideOutHorizontally(
                    animationSpec = tween(200),
                    targetOffsetX = { it / 6 }
                )
            }
        ) {
            composable(Screen.Auth.route) {
                AuthScreen(
                    onAuthSuccess = {
                        onVaultUnlocked()
                        navController.navigate(Screen.Home.route) {
                            popUpTo(Screen.Auth.route) { inclusive = true }
                        }
                    }
                )
            }

            composable(Screen.Home.route) {
                HomeScreen(
                    onNavigateToDetail = { platformId ->
                        navController.navigate(Screen.PlatformDetail.createRoute(platformId))
                    },
                    onNavigateToAddEntry = {
                        navController.navigate(Screen.AddEntry.route)
                    },
                    onNavigateToEdit = { platformId ->
                        navController.navigate(Screen.EditEntry.createRoute(platformId))
                    },
                    onNavigateToTrash = {
                        navController.navigate(Screen.Trash.route)
                    },
                    onNavigateToStatistics = {
                        navController.navigate(Screen.Statistics.route)
                    },
                    onNavigateToTrustCenter = {
                        navController.navigate(Screen.TrustCenter.route)
                    }
                )
            }

            composable(Screen.PasswordGenerator.route) {
                PasswordGeneratorScreen()
            }

            composable(Screen.SecurityAudit.route) {
                SecurityAuditScreen(
                    onNavigateToDetail = { platformId ->
                        navController.navigate(Screen.PlatformDetail.createRoute(platformId))
                    },
                    onNavigateToStatistics = {
                        navController.navigate(Screen.Statistics.route)
                    },
                    onNavigateToTrustCenter = {
                        navController.navigate(Screen.TrustCenter.route)
                    }
                )
            }

            composable(Screen.Settings.route) {
                SettingsScreen(
                    onNavigateToBackup = { navController.navigate(Screen.Backup.route) },
                    onNavigateToTrustCenter = { navController.navigate(Screen.TrustCenter.route) },
                    onNavigateToTrash = { navController.navigate(Screen.Trash.route) },
                    onNavigateToStatistics = { navController.navigate(Screen.Statistics.route) },
                    onLockVaultNow = {
                        onVaultLocked()
                        navController.navigate(Screen.Auth.route) {
                            popUpTo(0) { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                )
            }

            composable(
                route = Screen.PlatformDetail.route,
                arguments = listOf(
                    navArgument(Screen.PlatformDetail.ARG_PLATFORM_ID) {
                        type = NavType.LongType
                    }
                )
            ) { backStackEntry ->
                val platformId = backStackEntry.arguments?.getLong(
                    Screen.PlatformDetail.ARG_PLATFORM_ID
                ) ?: return@composable

                PlatformDetailScreen(
                    platformId = platformId,
                    onNavigateBack = { navController.popBackStack() },
                    onNavigateToEdit = {
                        navController.navigate(Screen.EditEntry.createRoute(platformId))
                    }
                )
            }

            composable(Screen.AddEntry.route) {
                AddEditEntryScreen(
                    platformId = null,
                    onNavigateBack = { navController.popBackStack() },
                    onSaved = { navController.popBackStack() }
                )
            }

            composable(
                route = Screen.EditEntry.route,
                arguments = listOf(
                    navArgument(Screen.EditEntry.ARG_PLATFORM_ID) {
                        type = NavType.LongType
                    }
                )
            ) { backStackEntry ->
                val platformId = backStackEntry.arguments?.getLong(
                    Screen.EditEntry.ARG_PLATFORM_ID
                )
                AddEditEntryScreen(
                    platformId = platformId,
                    onNavigateBack = { navController.popBackStack() },
                    onSaved = { navController.popBackStack() }
                )
            }

            composable(Screen.Trash.route) {
                TrashScreen(
                    onNavigateBack = { navController.popBackStack() }
                )
            }

            composable(Screen.Statistics.route) {
                StatisticsScreen(
                    onNavigateBack = { navController.popBackStack() }
                )
            }

            composable(Screen.Backup.route) {
                BackupScreen(
                    onNavigateBack = { navController.popBackStack() }
                )
            }

            composable(Screen.TrustCenter.route) {
                TrustCenterScreen(
                    onNavigateBack = { navController.popBackStack() },
                    onNavigateToBackup = { navController.navigate(Screen.Backup.route) }
                )
            }
        }
    }
}
