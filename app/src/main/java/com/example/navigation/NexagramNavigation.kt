package com.example.navigation

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.AppContainer
import com.example.R
import com.example.data.preferences.NavigationAppearance
import com.example.data.telegram.TelegramClientAuthState
import com.example.ui.screens.auth.AuthPasswordScreen
import com.example.ui.screens.auth.LoginScreen
import com.example.ui.screens.auth.OtpEntryScreen
import com.example.ui.screens.auth.TelegramAuthViewModel
import com.example.ui.screens.chats.ChatDetailScreen
import com.example.ui.screens.chats.ChatDetailViewModel
import com.example.ui.screens.chats.ChatListScreen
import com.example.ui.screens.chats.ChatsScreen
import com.example.ui.screens.chats.ChatsViewModel
import com.example.ui.screens.media.MediaManagerScreen
import com.example.ui.screens.media.MediaManagerViewModel
import com.example.ui.screens.privacy.PrivacyDashboardScreen
import com.example.ui.screens.privacy.PrivacyViewModel
import com.example.ui.screens.settings.AppearanceSettingsScreen
import com.example.ui.screens.settings.SettingsScreen
import com.example.ui.screens.settings.SettingsViewModel
import com.example.ui.screens.splash.SplashScreen
import com.example.ui.screens.vault.MessageVaultScreen
import com.example.ui.screens.vault.VaultViewModel
import kotlinx.coroutines.launch

object NexagramRoute {
    const val SPLASH = "splash"
    const val CHATS = "chats"
    const val CHAT_LIST = "chat_list"
    const val AUTH = "auth"
    const val OTP_ENTRY = "auth/otp"
    const val AUTH_PASSWORD = "auth/password"
    const val CHAT_DETAIL = "chat_detail/{chatId}"
    const val VAULT = "vault"
    const val PRIVACY = "privacy"
    const val SETTINGS = "settings"
    const val APPEARANCE = "appearance"
    const val MEDIA_MANAGER = "media_manager"

    val authFlowRoutes: Set<String> = setOf(AUTH, OTP_ENTRY, AUTH_PASSWORD)

    fun chatDetail(chatId: Long): String = "chat_detail/$chatId"
}

/**
 * Resolves the target navigation route for a given [TelegramClientAuthState].
 * Returns `null` for transient [TelegramClientAuthState.Initializing] or [TelegramClientAuthState.Error]
 * states so the current auth screen remains visible for progress or inline error recovery.
 */
fun resolveAuthRoute(state: TelegramClientAuthState): String? = when (state) {
    is TelegramClientAuthState.WaitingForPhone,
    is TelegramClientAuthState.WaitingForRegistration -> NexagramRoute.AUTH
    is TelegramClientAuthState.WaitingForCode -> NexagramRoute.OTP_ENTRY
    is TelegramClientAuthState.WaitingForPassword -> NexagramRoute.AUTH_PASSWORD
    is TelegramClientAuthState.Authenticated -> NexagramRoute.CHATS
    is TelegramClientAuthState.Initializing,
    is TelegramClientAuthState.Error -> null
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
    navigationAppearance: NavigationAppearance = NavigationAppearance.LABELED,
    navController: NavHostController = rememberNavController(),
) {
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val topLevelRoutes = setOf(
        NexagramRoute.CHATS,
        NexagramRoute.VAULT,
        NexagramRoute.PRIVACY,
        NexagramRoute.SETTINGS,
    )
    val showTopLevelChrome = currentDestination?.route in topLevelRoutes
    val showLabels = navigationAppearance == NavigationAppearance.LABELED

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

        if (!showTopLevelChrome) {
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
                            label = if (showLabels) {
                                { Text(stringResource(dest.labelRes)) }
                            } else null,
                            alwaysShowLabel = showLabels,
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
                                label = if (showLabels) {
                                    { Text(stringResource(dest.labelRes)) }
                                } else null,
                                alwaysShowLabel = showLabels,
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
    val telegramAuthState by appContainer.telegramClient.authState.collectAsStateWithLifecycle()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    var lastRoutedStep by remember { mutableStateOf<TelegramClientAuthState?>(null) }

    // Immediately redirect UI back to LoginScreen whenever TelegramClient.logout() completes
    LaunchedEffect(appContainer.telegramClient) {
        appContainer.telegramClient.logoutEvents.collect {
            lastRoutedStep = null
            navController.navigate(NexagramRoute.AUTH) {
                popUpTo(NexagramRoute.CHATS) { inclusive = false }
                launchSingleTop = true
            }
        }
    }

    // Main navigation observer reacting to TelegramClient.authState to route automatically
    // between LoginScreen, OtpEntryScreen, AuthPasswordScreen, and ChatsScreen.
    LaunchedEffect(telegramAuthState, currentRoute) {
        if (currentRoute !in NexagramRoute.authFlowRoutes) {
            lastRoutedStep = null
            return@LaunchedEffect
        }
        val targetRoute = resolveAuthRoute(telegramAuthState) ?: return@LaunchedEffect
        if (lastRoutedStep == telegramAuthState) return@LaunchedEffect
        lastRoutedStep = telegramAuthState

        if (currentRoute == targetRoute) return@LaunchedEffect
        when (targetRoute) {
            NexagramRoute.AUTH -> {
                val popped = navController.popBackStack(NexagramRoute.AUTH, inclusive = false)
                if (!popped) {
                    navController.navigate(NexagramRoute.AUTH) {
                        launchSingleTop = true
                    }
                }
            }
            NexagramRoute.OTP_ENTRY -> {
                navController.navigate(NexagramRoute.OTP_ENTRY) {
                    launchSingleTop = true
                }
            }
            NexagramRoute.AUTH_PASSWORD -> {
                navController.navigate(NexagramRoute.AUTH_PASSWORD) {
                    launchSingleTop = true
                }
            }
            NexagramRoute.CHATS -> {
                navController.navigate(NexagramRoute.CHATS) {
                    popUpTo(NexagramRoute.AUTH) { inclusive = true }
                    launchSingleTop = true
                }
            }
        }
    }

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
                    preferencesRepository = appContainer.preferencesRepository,
                    tdLibGateway = appContainer.tdLibGateway,
                    tdLibEngine = appContainer.tdLibEngine,
                )
            )
            ChatsScreen(
                viewModel = chatsViewModel,
                onNavigateToAuth = { navController.navigate(NexagramRoute.AUTH) },
                onOpenChat = { chatId -> navController.navigate(NexagramRoute.chatDetail(chatId)) },
                onNavigateToVault = { onNavigateTopLevel(NexagramRoute.VAULT) },
                onNavigateToPrivacy = { onNavigateTopLevel(NexagramRoute.PRIVACY) },
            )
        }

        composable(NexagramRoute.CHAT_LIST) {
            ChatListScreen(
                telegramClient = appContainer.telegramClient,
                onChatClick = { chatId -> navController.navigate(NexagramRoute.chatDetail(chatId)) },
                onNavigateToLogin = { navController.navigate(NexagramRoute.AUTH) },
            )
        }

        composable(NexagramRoute.AUTH) {
            val authViewModel: TelegramAuthViewModel = viewModel(
                factory = TelegramAuthViewModel.factory(appContainer.tdLibEngine)
            )
            LoginScreen(
                viewModel = authViewModel,
                onAuthenticated = {
                    navController.navigate(NexagramRoute.CHATS) {
                        popUpTo(NexagramRoute.AUTH) { inclusive = true }
                        launchSingleTop = true
                    }
                },
                onNavigateBack = { navController.popBackStack() },
                onNavigateToOtp = {
                    navController.navigate(NexagramRoute.OTP_ENTRY) {
                        launchSingleTop = true
                    }
                },
                onNavigateToPassword = {
                    navController.navigate(NexagramRoute.AUTH_PASSWORD) {
                        launchSingleTop = true
                    }
                },
            )
        }

        composable(NexagramRoute.OTP_ENTRY) {
            val scope = rememberCoroutineScope()
            OtpEntryScreen(
                telegramClient = appContainer.telegramClient,
                onChangePhoneNumber = {
                    scope.launch { appContainer.tdLibEngine.resetToPhoneEntry() }
                    navController.popBackStack(NexagramRoute.AUTH, inclusive = false)
                },
                onNavigateBack = { navController.popBackStack() },
            )
        }

        composable(NexagramRoute.AUTH_PASSWORD) {
            val scope = rememberCoroutineScope()
            AuthPasswordScreen(
                telegramClient = appContainer.telegramClient,
                onChangePhoneNumber = {
                    scope.launch { appContainer.tdLibEngine.resetToPhoneEntry() }
                    navController.popBackStack(NexagramRoute.AUTH, inclusive = false)
                },
                onNavigateBack = { navController.popBackStack() },
            )
        }

        composable(
            route = NexagramRoute.CHAT_DETAIL,
            arguments = listOf(navArgument("chatId") { type = NavType.LongType }),
        ) { backStackEntry ->
            val chatId = backStackEntry.arguments?.getLong("chatId") ?: 0L
            val detailViewModel: ChatDetailViewModel = viewModel(
                factory = ChatDetailViewModel.factory(
                    chatId = chatId,
                    tdLibEngine = appContainer.tdLibEngine,
                    vaultRepository = appContainer.vaultRepository,
                    preferencesRepository = appContainer.preferencesRepository,
                )
            )
            ChatDetailScreen(
                viewModel = detailViewModel,
                onNavigateBack = { navController.popBackStack() },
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
                factory = PrivacyViewModel.factory(
                    preferencesRepository = appContainer.preferencesRepository,
                    tdLibEngine = appContainer.tdLibEngine,
                )
            )
            PrivacyDashboardScreen(viewModel = privacyViewModel)
        }

        composable(NexagramRoute.SETTINGS) {
            val settingsViewModel: SettingsViewModel = viewModel(
                factory = SettingsViewModel.factory(
                    preferencesRepository = appContainer.preferencesRepository,
                    storageInspector = appContainer.localStorageInspector,
                    tdLibGateway = appContainer.tdLibGateway,
                    tdLibEngine = appContainer.tdLibEngine,
                    vaultRepository = appContainer.vaultRepository,
                )
            )
            SettingsScreen(
                viewModel = settingsViewModel,
                onNavigateToAuth = { navController.navigate(NexagramRoute.AUTH) },
                onNavigateToAppearance = { navController.navigate(NexagramRoute.APPEARANCE) },
                onNavigateToMediaManager = { navController.navigate(NexagramRoute.MEDIA_MANAGER) },
            )
        }

        composable(NexagramRoute.APPEARANCE) {
            val settingsViewModel: SettingsViewModel = viewModel(
                factory = SettingsViewModel.factory(
                    preferencesRepository = appContainer.preferencesRepository,
                    storageInspector = appContainer.localStorageInspector,
                    tdLibGateway = appContainer.tdLibGateway,
                    tdLibEngine = appContainer.tdLibEngine,
                    vaultRepository = appContainer.vaultRepository,
                )
            )
            AppearanceSettingsScreen(
                viewModel = settingsViewModel,
                onNavigateBack = { navController.popBackStack() },
            )
        }

        composable(NexagramRoute.MEDIA_MANAGER) {
            val appContext = LocalContext.current.applicationContext
            val mediaViewModel: MediaManagerViewModel = viewModel(
                factory = MediaManagerViewModel.factory(
                    appContext = appContext,
                    tdLibEngine = appContainer.tdLibEngine,
                    storageInspector = appContainer.localStorageInspector,
                )
            )
            MediaManagerScreen(
                viewModel = mediaViewModel,
                onNavigateBack = { navController.popBackStack() },
            )
        }
    }
}
