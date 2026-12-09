package com.mskaraoglu.passwordvault.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * Tip-güvenli navigasyon rotaları.
 */
sealed class Screen(val route: String) {

    data object Auth : Screen("auth")
    data object Home : Screen("home")
    data object PasswordGenerator : Screen("password_generator")
    data object SecurityAudit : Screen("security_audit")
    data object Settings : Screen("settings")

    data object PlatformDetail : Screen("platform_detail/{platformId}") {
        fun createRoute(platformId: Long) = "platform_detail/$platformId"
        const val ARG_PLATFORM_ID = "platformId"
    }

    data object AddEntry : Screen("add_entry")

    data object EditEntry : Screen("edit_entry/{platformId}") {
        fun createRoute(platformId: Long) = "edit_entry/$platformId"
        const val ARG_PLATFORM_ID = "platformId"
    }

    data object Trash : Screen("trash")
    data object Statistics : Screen("statistics")
    data object Backup : Screen("backup")
    data object TrustCenter : Screen("trust_center")
}

/**
 * 4 sekmeli modern alt gezinme öğeleri.
 */
sealed class BottomNavTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    data object Vault : BottomNavTab(
        route = Screen.Home.route,
        label = "Kasa",
        selectedIcon = Icons.Filled.Lock,
        unselectedIcon = Icons.Outlined.Lock
    )

    data object Generator : BottomNavTab(
        route = Screen.PasswordGenerator.route,
        label = "Üretici",
        selectedIcon = Icons.Filled.AutoAwesome,
        unselectedIcon = Icons.Outlined.AutoAwesome
    )

    data object Security : BottomNavTab(
        route = Screen.SecurityAudit.route,
        label = "Güvenlik",
        selectedIcon = Icons.Filled.Shield,
        unselectedIcon = Icons.Outlined.Shield
    )

    data object Settings : BottomNavTab(
        route = Screen.Settings.route,
        label = "Ayarlar",
        selectedIcon = Icons.Filled.Settings,
        unselectedIcon = Icons.Outlined.Settings
    )

    companion object {
        val tabs = listOf(Vault, Generator, Security, Settings)
        val topLevelRoutes = tabs.map { it.route }.toSet()
    }
}
