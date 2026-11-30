package com.example.navigation

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.AppContainer
import com.example.R
import com.example.ui.screens.chats.ChatsScreen
import com.example.ui.screens.chats.ChatsViewModel
import com.example.ui.screens.privacy.PrivacyDashboardScreen
import com.example.ui.screens.privacy.PrivacyViewModel
import com.example.ui.screens.settings.SettingsScreen
import com.example.ui.screens.settings.SettingsViewModel
import com.example.ui.screens.splash.SplashScreen
import com.example.ui.screens.vault.MessageVaultScreen
import com.example.ui.screens.vault.VaultViewModel

object NexagramRoute {
    const val SPLASH = "splash"
    const val CHATS = "chats"
    const val VAULT = "vault"
    const val PRIVACY = "privacy"
    const val SETTINGS = "settings"
}

enum class TopLevelDestination(
    val route: String,
    @StringRes val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
) {
    CHATS(
        route = NexagramRoute.CHATS,
        labelRes = R.string.nav_chats,
        selectedIcon = Icons.Filled.ChatBubble,
        unselectedIcon = Icons.Outlined.ChatBubbleOutline,
        testTag = "nav_item_chats",
    ),
    VAULT(
        route = NexagramRoute.VAULT,
        labelRes = R.string.nav_vault,
        selectedIcon = Icons.Filled.Lock,
        unselectedIcon = Icons.Outlined.Lock,
        testTag = "nav_item_vault",
    ),
    PRIVACY(
        route = NexagramRoute.PRIVACY,
        labelRes = R.string.nav_privacy,
        selectedIcon = Icons.Filled.Shield,
        unselectedIcon = Icons.Outlined.Shield,
        testTag = "nav_item_privacy",
    ),
    SETTINGS(
        route = NexagramRoute.SETTINGS,
        labelRes = R.string.nav_settings,
        selectedIcon = Icons.Filled.Settings,
        unselectedIcon = Icons.Outlined.Settings,
        testTag = "nav_item_settings",
    ),
}

@Composable
fun NexagramApp(
    appContainer: AppContainer,
    navController: NavHostController = rememberNavController(),
) {
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val isSplash = currentDestination?.route == null || currentDestination.route == NexagramRoute.SPLASH

    fun navigateTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        if (isSplash) {
            NexagramNavHost(
                appContainer = appContainer,
                navController = navController,
                onNavigateTopLevel = ::navigateTopLevel,
                modifier = Modifier.fillMaxSize(),
            )
        } else if (useNavigationRail) {
            Row(modifier = Modifier.fillMaxSize()) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxHeight(),
                ) {
                    TopLevelDestination.entries.forEach { dest ->
                        val selected = currentDestination?.hierarchy?.any { it.route == dest.route } == true
                        NavigationRailItem(
                            selected = selected,
                            onClick = { navigateTopLevel(dest.route) },
                            icon = {
                                Icon(
                                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                    contentDescription = stringResource(dest.labelRes),
                                )
                            },
                            label = { Text(stringResource(dest.labelRes)) },
                            colors = NavigationRailItemDefaults.colors(
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                            ),
                            modifier = Modifier.testTag(dest.testTag),
                        )
                    }
                }
                Scaffold(
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    containerColor = MaterialTheme.colorScheme.background,
                    modifier = Modifier.weight(1f),
                ) { innerPadding ->
                    NexagramNavHost(
                        appContainer = appContainer,
                        navController = navController,
                        onNavigateTopLevel = ::navigateTopLevel,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                    )
                }
            }
        } else {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                bottomBar = {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp,
                    ) {
                        TopLevelDestination.entries.forEach { dest ->
                            val selected = currentDestination?.hierarchy?.any { it.route == dest.route } == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTopLevel(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes),
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                colors = NavigationBarItemDefaults.colors(
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                ),
                                modifier = Modifier.testTag(dest.testTag),
                            )
                        }
                    }
                },
            ) { innerPadding ->
                NexagramNavHost(
                    appContainer = appContainer,
                    navController = navController,
                    onNavigateTopLevel = ::navigateTopLevel,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = innerPadding.calculateBottomPadding()),
                )
            }
        }
    }
}

@Composable
private fun NexagramNavHost(
    appContainer: AppContainer,
    navController: NavHostController,
    onNavigateTopLevel: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    NavHost(
        navController = navController,
        startDestination = NexagramRoute.SPLASH,
        modifier = modifier,
    ) {
        composable(NexagramRoute.SPLASH) {
            SplashScreen(
                onSplashComplete = {
                    navController.navigate(NexagramRoute.CHATS) {
                        popUpTo(NexagramRoute.SPLASH) { inclusive = true }
                        launchSingleTop = true
                    }
                },
            )
        }

        composable(NexagramRoute.CHATS) {
            val chatsViewModel: ChatsViewModel = viewModel(
                factory = ChatsViewModel.factory(
                    chatFolderRepository = appContainer.chatFolderRepository,
                    vaultRepository = appContainer.vaultRepository,
                    tdLibGateway = appContainer.tdLibGateway,
                )
            )
            ChatsScreen(
                viewModel = chatsViewModel,
                onNavigateToVault = { onNavigateTopLevel(NexagramRoute.VAULT) },
                onNavigateToPrivacy = { onNavigateTopLevel(NexagramRoute.PRIVACY) },
            )
        }

        composable(NexagramRoute.VAULT) {
            val vaultViewModel: VaultViewModel = viewModel(
                factory = VaultViewModel.factory(appContainer.vaultRepository)
            )
            MessageVaultScreen(viewModel = vaultViewModel)
        }

        composable(NexagramRoute.PRIVACY) {
            val privacyViewModel: PrivacyViewModel = viewModel(
                factory = PrivacyViewModel.factory(appContainer.preferencesRepository)
            )
            PrivacyDashboardScreen(viewModel = privacyViewModel)
        }

        composable(NexagramRoute.SETTINGS) {
            val settingsViewModel: SettingsViewModel = viewModel(
                factory = SettingsViewModel.factory(
                    preferencesRepository = appContainer.preferencesRepository,
                    storageInspector = appContainer.localStorageInspector,
                    tdLibGateway = appContainer.tdLibGateway,
                )
            )
            SettingsScreen(viewModel = settingsViewModel)
        }
    }
}
