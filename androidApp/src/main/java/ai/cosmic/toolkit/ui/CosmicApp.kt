package ai.cosmic.toolkit.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import ai.cosmic.toolkit.data.ToolkitRepository
import ai.cosmic.toolkit.provider.ProviderRegistry
import ai.cosmic.toolkit.ui.components.CosmicBottomBar
import ai.cosmic.toolkit.ui.components.CosmicBottomTab
import ai.cosmic.toolkit.ui.icons.CosmicIcons
import ai.cosmic.toolkit.ui.navigation.CosmicNavController
import ai.cosmic.toolkit.ui.navigation.CosmicRoute
import ai.cosmic.toolkit.ui.navigation.OnboardingStep
import ai.cosmic.toolkit.ui.navigation.SettingsSection
import ai.cosmic.toolkit.ui.screens.ChatWorkspaceScreen
import ai.cosmic.toolkit.ui.screens.HomeDashboardScreen
import ai.cosmic.toolkit.ui.screens.ImageGeneratorScreen
import ai.cosmic.toolkit.ui.screens.ModelManagementScreen
import ai.cosmic.toolkit.ui.screens.NewSessionScreen
import ai.cosmic.toolkit.ui.screens.OnboardingFlowScreen
import ai.cosmic.toolkit.ui.screens.ProviderApiKeyEntryScreen
import ai.cosmic.toolkit.ui.screens.ProviderAuthMethodScreen
import ai.cosmic.toolkit.ui.screens.ProviderAuthWaitingScreen
import ai.cosmic.toolkit.ui.screens.ProviderConnectedScreen
import ai.cosmic.toolkit.ui.screens.ProviderDetailScreen
import ai.cosmic.toolkit.ui.screens.ProviderDirectoryScreen
import ai.cosmic.toolkit.ui.screens.ProviderOAuthHandoffScreen
import ai.cosmic.toolkit.ui.screens.ProviderValidationScreen
import ai.cosmic.toolkit.ui.screens.SessionsDirectoryScreen
import ai.cosmic.toolkit.ui.screens.SettingsDetailScreen
import ai.cosmic.toolkit.ui.screens.SettingsHubScreen
import ai.cosmic.toolkit.ui.screens.VideoGeneratorScreen
import ai.cosmic.toolkit.ui.state.CosmicViewModel
import ai.cosmic.toolkit.ui.theme.CosmicColors

private val ONBOARDING_COMPLETE_STAGE = OnboardingStep.entries.size

@Composable
fun CosmicApp(
    repository: ToolkitRepository,
    initialRoute: CosmicRoute? = null,
    viewModel: CosmicViewModel = viewModel(factory = CosmicViewModel.Factory(repository))
) {
    val dashboardState by viewModel.dashboardState.collectAsState()
    val isChatGenerating by viewModel.isGeneratingChat.collectAsState()
    val attachments by viewModel.chatAttachments.collectAsState()
    val providerAuthMessage by viewModel.providerAuthMessage.collectAsState()
    val remoteUrl by viewModel.remoteEndpointUrl.collectAsState()
    val remoteStatus by viewModel.remoteCheckStatus.collectAsState()
    val imageUiState by viewModel.imageWorkspaceState.collectAsState()
    val videoUiState by viewModel.videoWorkspaceState.collectAsState()
    val customFolders by viewModel.customFolders.collectAsState()
    val toastMessage by viewModel.toastMessage.collectAsState()

    val navController = remember {
        CosmicNavController(initialRoute ?: CosmicRoute.Onboarding(OnboardingStep.SPLASH))
    }
    var hydratedOnboarding by remember { mutableStateOf(initialRoute != null) }

    LaunchedEffect(dashboardState.onboardingStage) {
        if (!hydratedOnboarding && dashboardState.onboardingStage >= 0) {
            hydratedOnboarding = true
            when {
                dashboardState.onboardingStage >= ONBOARDING_COMPLETE_STAGE -> navController.replaceRoot(CosmicRoute.Home)
                dashboardState.onboardingStage > 0 -> {
                    val step = OnboardingStep.entries.firstOrNull { it.index == dashboardState.onboardingStage }
                    if (step != null) navController.replaceRoot(CosmicRoute.Onboarding(step))
                }
            }
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(toastMessage) {
        val msg = toastMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearToast()
        }
    }

    BackHandler(enabled = navController.canGoBack) {
        navController.popBack()
    }

    val route = navController.currentRoute
    val showBottomBar = route is CosmicRoute.Home ||
        route is CosmicRoute.Sessions ||
        route is CosmicRoute.Models ||
        route is CosmicRoute.SettingsHub

    val bottomTabs = remember {
        listOf(
            CosmicBottomTab("home", "Home", CosmicIcons.Home),
            CosmicBottomTab("sessions", "Sessions", CosmicIcons.Sessions),
            CosmicBottomTab("models", "Models", CosmicIcons.Models),
            CosmicBottomTab("settings", "Settings", CosmicIcons.Settings)
        )
    }

    val selectedTabId = when (route) {
        is CosmicRoute.Home -> "home"
        is CosmicRoute.Sessions -> "sessions"
        is CosmicRoute.Models -> "models"
        is CosmicRoute.SettingsHub -> "settings"
        else -> "home"
    }

    Scaffold(
        containerColor = CosmicColors.Background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (showBottomBar) {
                CosmicBottomBar(
                    tabs = bottomTabs,
                    selectedTabId = selectedTabId,
                    onSelectTab = { tabId -> navController.switchTopLevelTab(tabId) }
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            AnimatedContent(
                targetState = route,
                transitionSpec = {
                    (fadeIn(tween(200)) + slideInHorizontally(tween(220)) { it / 14 }) togetherWith
                        (fadeOut(tween(150)) + slideOutHorizontally(tween(180)) { -it / 18 })
                },
                label = "cosmicRoute"
            ) { current ->
                when (current) {
                    is CosmicRoute.Onboarding -> {
                        OnboardingFlowScreen(
                            step = current.step,
                            environment = dashboardState.environment,
                            remoteUrl = remoteUrl,
                            remoteStatus = remoteStatus,
                            providerCount = dashboardState.providers.size,
                            onStepChange = { nextStep ->
                                viewModel.setOnboardingStage(nextStep.index)
                                navController.replaceRoot(CosmicRoute.Onboarding(nextStep))
                            },
                            onSelectEnvironment = viewModel::setEnvironment,
                            onTestRemote = viewModel::testRemoteEndpoint,
                            onComplete = {
                                hydratedOnboarding = true
                                viewModel.setOnboardingStage(ONBOARDING_COMPLETE_STAGE)
                                navController.replaceRoot(CosmicRoute.Home)
                            }
                        )
                    }

                    is CosmicRoute.Home -> {
                        HomeDashboardScreen(
                            state = dashboardState,
                            isChatBusy = isChatGenerating,
                            onOpenSearch = { navController.navigate(CosmicRoute.Sessions) },
                            onOpenSettings = { navController.navigate(CosmicRoute.SettingsHub) },
                            onOpenProviders = { navController.navigate(CosmicRoute.ProviderDirectory) },
                            onOpenModels = { navController.navigate(CosmicRoute.Models) },
                            onNewSession = { seed -> navController.navigate(CosmicRoute.NewSession(seed)) },
                            onOpenSession = { id, mode -> navController.navigate(CosmicRoute.Chat(id, mode)) },
                            onOpenAllSessions = { navController.navigate(CosmicRoute.Sessions) },
                            onOpenImageWorkspace = { editMode -> navController.navigate(CosmicRoute.ImageWorkspace(editMode)) },
                            onOpenVideoWorkspace = { editMode -> navController.navigate(CosmicRoute.VideoWorkspace(editMode)) },
                            onOpenToolsSettings = { navController.navigate(CosmicRoute.SettingsDetail(SettingsSection.TOOLS)) }
                        )
                    }

                    is CosmicRoute.Sessions -> {
                        SessionsDirectoryScreen(
                            sessions = dashboardState.sessions,
                            onBack = if (navController.canGoBack) { { navController.popBack() } } else null,
                            onNewSession = { navController.navigate(CosmicRoute.NewSession("")) },
                            onOpenSession = { id -> navController.navigate(CosmicRoute.Chat(id, "Auto")) },
                            onRename = viewModel::renameSession,
                            onDelete = { id -> viewModel.deleteSession(id) }
                        )
                    }

                    is CosmicRoute.NewSession -> {
                        val allFolders = remember(customFolders, dashboardState.sessions) {
                            (customFolders + dashboardState.sessions.map { it.folder }).distinct()
                        }
                        NewSessionScreen(
                            seedName = current.seedName,
                            existingFolders = allFolders,
                            onCancel = { navController.popBack() },
                            onCreateFolder = viewModel::addFolderOption,
                            onCreateSession = { name, folder ->
                                viewModel.createSession(name, folder) { created ->
                                    navController.popBack()
                                    val initialMode = when (current.seedName) {
                                        "Coding" -> "Code"
                                        "Research" -> "Research"
                                        else -> "Auto"
                                    }
                                    navController.navigate(CosmicRoute.Chat(created.id, initialMode))
                                }
                            }
                        )
                    }

                    is CosmicRoute.Chat -> {
                        val session = dashboardState.sessions.firstOrNull { it.id == current.sessionId }
                        val messages by viewModel.observeMessages(current.sessionId).collectAsState(initial = emptyList())
                        ChatWorkspaceScreen(
                            session = session,
                            messages = messages,
                            providers = dashboardState.providers,
                            models = viewModel.models,
                            defaultModelId = dashboardState.defaultModelId,
                            initialMode = current.initialMode,
                            isGenerating = isChatGenerating,
                            attachments = attachments,
                            onBack = { navController.popBack() },
                            onAddAttachment = viewModel::addChatAttachment,
                            onRemoveAttachment = viewModel::removeChatAttachment,
                            onSendMessage = { prompt, providerId, modelId, mode ->
                                viewModel.sendChatMessage(
                                    sessionId = current.sessionId,
                                    prompt = prompt,
                                    providerId = providerId,
                                    modelId = modelId,
                                    modeLabel = mode
                                )
                            },
                            onStopGeneration = viewModel::stopChatGeneration,
                            onDeleteSession = {
                                viewModel.deleteSession(current.sessionId) {
                                    navController.popBack()
                                }
                            },
                            onShowToast = viewModel::showToast
                        )
                    }

                    is CosmicRoute.ImageWorkspace -> {
                        ImageGeneratorScreen(
                            editMode = current.editMode,
                            models = viewModel.models,
                            uiState = imageUiState,
                            onBack = { navController.popBack() },
                            onGenerate = viewModel::requestImageGeneration,
                            onShowToast = viewModel::showToast
                        )
                    }

                    is CosmicRoute.VideoWorkspace -> {
                        VideoGeneratorScreen(
                            editMode = current.editMode,
                            models = viewModel.models,
                            uiState = videoUiState,
                            tasks = dashboardState.backgroundTasks,
                            onBack = { navController.popBack() },
                            onGenerate = viewModel::requestVideoGeneration,
                            onShowToast = viewModel::showToast
                        )
                    }

                    is CosmicRoute.Models -> {
                        ModelManagementScreen(
                            models = viewModel.models,
                            defaultModelId = dashboardState.defaultModelId,
                            autoSelection = dashboardState.autoModelSelection,
                            onToggleAutoSelection = viewModel::setAutoModelSelection,
                            onSetDefaultModel = viewModel::setDefaultModel,
                            onBack = if (navController.canGoBack) { { navController.popBack() } } else null
                        )
                    }

                    is CosmicRoute.ProviderDirectory -> {
                        ProviderDirectoryScreen(
                            providers = dashboardState.providers,
                            onBack = { navController.popBack() },
                            onSelectProvider = { id -> navController.navigate(CosmicRoute.ProviderDetail(id)) }
                        )
                    }

                    is CosmicRoute.ProviderDetail -> {
                        val state = dashboardState.providers.firstOrNull { it.entry.id == current.providerId }
                            ?: dashboardState.providers.firstOrNull()
                        val busy by viewModel.providerAuthBusy.collectAsState()
                        if (state != null) {
                            ProviderDetailScreen(
                                state = state,
                                isBusy = busy,
                                onBack = { navController.popBack() },
                                onAddOrUpdateAuth = {
                                    navController.navigate(CosmicRoute.ProviderAuthMethod(current.providerId))
                                },
                                onValidateStored = { viewModel.revalidateProvider(current.providerId) },
                                onDisconnect = { viewModel.disconnectProvider(current.providerId) }
                            )
                        }
                    }

                    is CosmicRoute.ProviderAuthMethod -> {
                        val state = dashboardState.providers.firstOrNull { it.entry.id == current.providerId }
                        if (state != null) {
                            ProviderAuthMethodScreen(
                                state = state,
                                onBack = { navController.popBack() },
                                onSelectApiKey = {
                                    navController.navigate(CosmicRoute.ProviderApiKeyEntry(current.providerId))
                                },
                                onSelectOAuthUnsupported = {
                                    navController.navigate(CosmicRoute.ProviderOAuthHandoff(current.providerId))
                                }
                            )
                        }
                    }

                    is CosmicRoute.ProviderApiKeyEntry -> {
                        val state = dashboardState.providers.firstOrNull { it.entry.id == current.providerId }
                        if (state != null) {
                            ProviderApiKeyEntryScreen(
                                state = state,
                                onBack = { navController.popBack() },
                                onSubmit = { key, baseUrl ->
                                    viewModel.saveAndValidateProvider(
                                        providerId = current.providerId,
                                        apiKey = key,
                                        customBaseUrl = baseUrl,
                                        onNavigateWaiting = {
                                            navController.navigate(CosmicRoute.ProviderAuthWaiting(current.providerId))
                                        },
                                        onValidated = {
                                            navController.popBack()
                                            navController.navigate(CosmicRoute.ProviderConnected(current.providerId))
                                        },
                                        onFailed = {
                                            navController.popBack()
                                            navController.navigate(CosmicRoute.ProviderValidation(current.providerId))
                                        }
                                    )
                                }
                            )
                        }
                    }

                    is CosmicRoute.ProviderOAuthHandoff -> {
                        val state = dashboardState.providers.firstOrNull { it.entry.id == current.providerId }
                        if (state != null) {
                            ProviderOAuthHandoffScreen(
                                state = state,
                                onBack = { navController.popBack() },
                                onUseApiKeyInstead = {
                                    navController.popBack()
                                    navController.navigate(CosmicRoute.ProviderApiKeyEntry(current.providerId))
                                }
                            )
                        }
                    }

                    is CosmicRoute.ProviderAuthWaiting -> {
                        val state = dashboardState.providers.firstOrNull { it.entry.id == current.providerId }
                        if (state != null) {
                            ProviderAuthWaitingScreen(
                                state = state,
                                statusMessage = providerAuthMessage,
                                onCancel = {
                                    viewModel.cancelProviderAuth()
                                    navController.popBack()
                                }
                            )
                        }
                    }

                    is CosmicRoute.ProviderValidation -> {
                        val state = dashboardState.providers.firstOrNull { it.entry.id == current.providerId }
                        if (state != null) {
                            ProviderValidationScreen(
                                state = state,
                                errorMessage = providerAuthMessage,
                                onBack = { navController.popBack() },
                                onRetry = {
                                    navController.popBack()
                                    navController.navigate(CosmicRoute.ProviderApiKeyEntry(current.providerId))
                                },
                                onDone = { navController.popBack() }
                            )
                        }
                    }

                    is CosmicRoute.ProviderConnected -> {
                        val state = dashboardState.providers.firstOrNull { it.entry.id == current.providerId }
                        if (state != null) {
                            ProviderConnectedScreen(
                                state = state,
                                onManageProviders = {
                                    navController.popUpToHome()
                                    navController.navigate(CosmicRoute.ProviderDirectory)
                                },
                                onStartChat = {
                                    navController.popUpToHome()
                                    navController.navigate(CosmicRoute.NewSession(""))
                                }
                            )
                        }
                    }

                    is CosmicRoute.SettingsHub -> {
                        SettingsHubScreen(
                            dashboardState = dashboardState,
                            onSelectSection = { section -> navController.navigate(CosmicRoute.SettingsDetail(section)) },
                            onOpenProviders = { navController.navigate(CosmicRoute.ProviderDirectory) },
                            onOpenModels = { navController.navigate(CosmicRoute.Models) }
                        )
                    }

                    is CosmicRoute.SettingsDetail -> {
                        SettingsDetailScreen(
                            section = current.section,
                            dashboardState = dashboardState,
                            tools = viewModel.tools,
                            remoteUrl = remoteUrl,
                            remoteStatus = remoteStatus,
                            onBack = { navController.popBack() },
                            onSetEnvironment = viewModel::setEnvironment,
                            onTestRemote = viewModel::testRemoteEndpoint,
                            onToggleAutoModel = viewModel::setAutoModelSelection,
                            onResetOnboarding = {
                                hydratedOnboarding = false
                                viewModel.setOnboardingStage(0)
                                navController.replaceRoot(CosmicRoute.Onboarding(OnboardingStep.SPLASH))
                            },
                            onClearAllCredentials = viewModel::clearAllCredentials,
                            onShowToast = viewModel::showToast
                        )
                    }
                }
            }
        }
    }
}
