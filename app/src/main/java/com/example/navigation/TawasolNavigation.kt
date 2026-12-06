package com.example.navigation

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.authentication.AuthSessionState
import com.example.models.AppLanguage
import com.example.models.ThemePreference
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ProfileSetupScreen
import com.example.ui.state.AuthViewModel
import com.example.ui.state.ChatViewModel
import com.example.ui.state.MainViewModel
import com.example.ui.state.ProfileSetupViewModel
import com.example.ui.state.TawasolAppContainer
import kotlinx.coroutines.launch

object TawasolRoutes {
    const val HOME = "home"
    const val CHAT = "chat/{chatId}"

    fun chatRoute(chatId: String): String = "chat/${Uri.encode(chatId)}"
}

@Composable
fun TawasolRootNavigation(
    container: TawasolAppContainer,
    currentLanguage: AppLanguage,
    currentTheme: ThemePreference
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val authViewModel: AuthViewModel = viewModel(
        factory = viewModelFactory {
            initializer { AuthViewModel(container.authService) }
        }
    )

    val sessionState by authViewModel.sessionState.collectAsStateWithLifecycle()
    val authUiState by authViewModel.uiState.collectAsStateWithLifecycle()

    when (val session = sessionState) {
        AuthSessionState.Loading, AuthSessionState.Unauthenticated -> {
            AuthScreen(
                uiState = authUiState,
                currentLanguage = currentLanguage,
                currentTheme = currentTheme,
                onContinueWithGoogle = {
                    authViewModel.onContinueWithGoogleClicked(context)
                },
                onToggleLanguage = {
                    val next = if (currentLanguage == AppLanguage.ARABIC) {
                        AppLanguage.ENGLISH
                    } else {
                        AppLanguage.ARABIC
                    }
                    scope.launch { container.preferencesManager.setLanguage(next) }
                },
                onCycleTheme = {
                    val next = when (currentTheme) {
                        ThemePreference.SYSTEM -> ThemePreference.LIGHT
                        ThemePreference.LIGHT -> ThemePreference.DARK
                        ThemePreference.DARK -> ThemePreference.SYSTEM
                    }
                    scope.launch { container.preferencesManager.setTheme(next) }
                },
                onOpenSetupGuide = { authViewModel.setSetupGuideVisible(true) },
                onDismissSetupGuide = { authViewModel.setSetupGuideVisible(false) }
            )
        }

        is AuthSessionState.NeedsProfileSetup -> {
            key(session.uid) {
                val setupViewModel: ProfileSetupViewModel = viewModel(
                    key = "setup_${session.uid}",
                    factory = viewModelFactory {
                        initializer {
                            ProfileSetupViewModel(
                                uid = session.uid,
                                email = session.email,
                                initialDisplayName = session.suggestedDisplayName,
                                initialPhotoUrl = session.suggestedPhotoUrl,
                                userRepository = container.userRepository,
                                authService = container.authService
                            )
                        }
                    }
                )
                val setupState by setupViewModel.uiState.collectAsStateWithLifecycle()
                ProfileSetupScreen(
                    uiState = setupState,
                    onDisplayNameChanged = setupViewModel::onDisplayNameChanged,
                    onUsernameChanged = setupViewModel::onUsernameChanged,
                    onAvatarSelected = setupViewModel::onAvatarSelected,
                    onSubmit = { setupViewModel.submit {} }
                )
            }
        }

        is AuthSessionState.Authenticated -> {
            val uid = session.profile.uid
            key(uid) {
                val navController = rememberNavController()
                val mainViewModel: MainViewModel = viewModel(
                    key = "main_$uid",
                    factory = viewModelFactory {
                        initializer {
                            MainViewModel(
                                currentUid = uid,
                                userRepository = container.userRepository,
                                chatRepository = container.chatRepository,
                                authService = container.authService,
                                connectivityObserver = container.connectivityObserver
                            )
                        }
                    }
                )
                val homeUiState by mainViewModel.uiState.collectAsStateWithLifecycle()

                NavHost(
                    navController = navController,
                    startDestination = TawasolRoutes.HOME
                ) {
                    composable(TawasolRoutes.HOME) {
                        HomeScreen(
                            uiState = homeUiState,
                            currentLanguage = currentLanguage,
                            currentTheme = currentTheme,
                            onSearchQueryChanged = mainViewModel::onSearchQueryChanged,
                            onStartChatWithUser = { peer ->
                                mainViewModel.startDirectChat(peer) { chatId ->
                                    navController.navigate(TawasolRoutes.chatRoute(chatId))
                                }
                            },
                            onOpenConversation = { conversation ->
                                navController.navigate(TawasolRoutes.chatRoute(conversation.chatId))
                            },
                            onBlockUser = mainViewModel::blockUser,
                            onUnblockUser = mainViewModel::unblockUser,
                            onUpdateProfile = mainViewModel::updateProfile,
                            onChangeLanguage = { lang ->
                                scope.launch { container.preferencesManager.setLanguage(lang) }
                            },
                            onChangeTheme = { theme ->
                                scope.launch { container.preferencesManager.setTheme(theme) }
                            },
                            onSignOut = mainViewModel::signOut,
                            onDeleteAccount = { mainViewModel.deleteAccount {} },
                            onClearStatusMessage = mainViewModel::clearStatusMessage
                        )
                    }

                    composable(
                        route = TawasolRoutes.CHAT,
                        arguments = listOf(navArgument("chatId") { type = NavType.StringType })
                    ) { backStackEntry ->
                        val chatId = backStackEntry.arguments?.getString("chatId").orEmpty()
                        val chatViewModel: ChatViewModel = viewModel(
                            key = "chat_${uid}_$chatId",
                            factory = viewModelFactory {
                                initializer {
                                    ChatViewModel(
                                        chatId = chatId,
                                        currentUid = uid,
                                        chatRepository = container.chatRepository,
                                        userRepository = container.userRepository,
                                        connectivityObserver = container.connectivityObserver
                                    )
                                }
                            }
                        )
                        val chatUiState by chatViewModel.uiState.collectAsStateWithLifecycle()
                        ChatScreen(
                            uiState = chatUiState,
                            currentUid = uid,
                            language = currentLanguage,
                            onBack = { navController.popBackStack() },
                            onComposerTextChanged = chatViewModel::onComposerTextChanged,
                            onSendText = chatViewModel::sendTextMessage,
                            onRetryMessage = chatViewModel::retryMessage,
                            onLoadOlder = chatViewModel::loadOlderMessages,
                            onHideMessageForSelf = chatViewModel::hideMessageForSelf,
                            onBlockPeer = {
                                if (chatUiState.peerProfile.uid.isNotBlank()) {
                                    mainViewModel.blockUser(chatUiState.peerProfile)
                                    navController.popBackStack()
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}
