package ai.cosmic.toolkit.ui.screens

import android.Manifest
import android.content.Context
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import ai.cosmic.toolkit.permissions.PermissionInspector
import ai.cosmic.toolkit.provider.ProviderRegistry
import ai.cosmic.toolkit.ui.navigation.CosmicNavController
import ai.cosmic.toolkit.ui.navigation.CosmicRoute
import ai.cosmic.toolkit.ui.navigation.OnboardingStep
import ai.cosmic.toolkit.ui.navigation.SettingsSection
import ai.cosmic.toolkit.ui.state.CosmicViewModel

@Composable
fun CosmicRoot(nav: CosmicNavController, viewModel: CosmicViewModel, onLaunchSystemSettings: () -> Unit) {
    val context = LocalContext.current
    val state by viewModel.dashboardState.collectAsState()
    val busy by viewModel.isGeneratingChat.collectAsState()
    val permission by viewModel.permissionSnapshot.collectAsState()
    val providerStates = state.providers
    val lifecycleOwner = LocalLifecycleOwner.current
    var newSessionSeed by remember { mutableStateOf("") }
    var searchMode by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var pendingProviderId by remember { mutableStateOf<String?>(null) }
    var pendingProviderError by remember { mutableStateOf<String?>(null) }
    var modelRouteBack by remember { mutableStateOf<CosmicRoute?>(null) }
    var fileNotice by remember { mutableStateOf<String?>(null) }

    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        viewModel.refreshPermissions(context)
    }
    val workspaceFolderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri: Uri? ->
        if (uri != null) PermissionInspector.persistTreeAccess(context, uri)
        viewModel.refreshPermissions(context)
    }
    val attachmentPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            val name = queryDisplayName(context, uri)
            viewModel.addChatAttachment(ai.cosmic.toolkit.data.ChatAttachment(
                displayName = name, mimeType = context.contentResolver.getType(uri) ?: "application/octet-stream",
                sizeBytes = null, uriString = uri.toString()
            ))
            viewModel.showToast("File selected. The current provider adapter accepts text only; the file will not be uploaded.")
        }
    }
    val importedFilePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) fileNotice = runCatching { importToWorkspace(context, uri) }
            .fold({ "Imported $it into the app workspace." }, { "Import failed: ${it.message}" })
    }

    LaunchedEffect(Unit) { viewModel.refreshPermissions(context) }
    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.refreshPermissions(context)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    when (val route = nav.currentRoute) {
        is CosmicRoute.Onboarding -> OnboardingFlowScreen(
            step = route.step,
            environment = state.environment,
            remoteUrl = viewModel.remoteEndpointUrl.collectAsState().value,
            remoteStatus = viewModel.remoteCheckStatus.collectAsState().value,
            providerCount = state.providers.size,
            onStepChange = { step ->
                viewModel.setOnboardingStage(step.index)
                nav.navigate(CosmicRoute.Onboarding(step))
            },
            onSelectEnvironment = { viewModel.setEnvironment(it) },
            onTestRemote = viewModel::testRemoteEndpoint,
            onComplete = {
                viewModel.setOnboardingStage(OnboardingStep.entries.size)
                nav.replaceRoot(CosmicRoute.Home)
            }
        )

        CosmicRoute.Home -> HomeDashboardScreen(
            state = state,
            isChatBusy = busy,
            onOpenSearch = { searchMode = true; nav.navigate(CosmicRoute.Sessions) },
            onOpenSettings = { nav.navigate(CosmicRoute.SettingsHub) },
            onOpenProviders = { nav.navigate(CosmicRoute.ProviderDirectory) },
            onOpenModels = { modelRouteBack = CosmicRoute.Home; nav.navigate(CosmicRoute.Models) },
            onNewSession = { newSessionSeed = it; nav.navigate(CosmicRoute.NewSession(it)) },
            onOpenSession = { id, mode -> nav.navigate(CosmicRoute.Chat(id, mode)) },
            onOpenAllSessions = { searchMode = false; nav.navigate(CosmicRoute.Sessions) },
            onOpenImageWorkspace = { nav.navigate(CosmicRoute.ImageWorkspace(it)) },
            onOpenVideoWorkspace = { nav.navigate(CosmicRoute.VideoWorkspace(it)) },
            onOpenToolsSettings = { nav.navigate(CosmicRoute.SettingsDetail(SettingsSection.TOOLS)) }
        )

        CosmicRoute.Sessions -> SessionsScreen(
            sessions = state.sessions,
            searchInitiallyOpen = searchMode,
            onBack = { nav.popBack() },
            onNew = { newSessionSeed = ""; nav.navigate(CosmicRoute.NewSession()) },
            onOpen = { nav.navigate(CosmicRoute.Chat(it, "Auto")) },
            onDelete = { viewModel.deleteSession(it) },
            onRename = viewModel::renameSession
        )

        is CosmicRoute.NewSession -> NewSessionDialog(
            seed = route.seedName,
            folders = viewModel.customFolders.collectAsState().value,
            onDismiss = { nav.popBack() },
            onCreate = { name, folder -> viewModel.createSession(name, folder) { session -> nav.replaceRoot(CosmicRoute.Chat(session.id, "Auto")) } }
        )

        is CosmicRoute.Chat -> ChatScreen(
            sessionId = route.sessionId,
            mode = route.initialMode,
            defaultModelId = state.defaultModelId,
            isBusy = busy,
            messages = viewModel.observeMessages(route.sessionId).collectAsState(initial = emptyList()).value,
            attachments = viewModel.chatAttachments.collectAsState().value,
            onBack = { nav.popBack() },
            onSend = { prompt, provider, model, mode -> viewModel.sendChatMessage(route.sessionId, prompt, provider, model, mode) },
            onStop = viewModel::stopChatGeneration,
            onAttach = { attachmentPicker.launch(arrayOf("image/*", "video/*", "audio/*", "application/pdf", "text/*")) },
            onRemoveAttachment = viewModel::removeChatAttachment,
            onModels = { modelRouteBack = route; nav.navigate(CosmicRoute.Models) }
        )

        CosmicRoute.SettingsHub -> SettingsHubScreen(
            state = state,
            onBack = { nav.popBack() },
            onSection = { nav.navigate(CosmicRoute.SettingsDetail(it)) },
            onProviders = { nav.navigate(CosmicRoute.ProviderDirectory) },
            onModels = { modelRouteBack = CosmicRoute.SettingsHub; nav.navigate(CosmicRoute.Models) }
        )

        is CosmicRoute.SettingsDetail -> SettingsDetailScreen(
            section = route.section,
            state = state,
            onBack = { nav.popBack() },
            onProviders = { nav.navigate(CosmicRoute.ProviderDirectory) },
            onModels = { modelRouteBack = route; nav.navigate(CosmicRoute.Models) },
            onEnvironment = viewModel::setEnvironment,
            onRemoteTest = { url, token -> viewModel.testRemoteEndpoint(url, token) },
            remoteUrl = viewModel.remoteEndpointUrl.collectAsState().value,
            remoteStatus = viewModel.remoteCheckStatus.collectAsState().value,
            permissions = permission,
            onPickFolder = { workspaceFolderPicker.launch(null) },
            onRequestNotifications = {
                if (Build.VERSION.SDK_INT >= 33) notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                else onLaunchSystemSettings()
            },
            onLaunchSystemSettings = onLaunchSystemSettings,
            onImportFile = { importedFilePicker.launch(arrayOf("*/*")) },
            onClearCredentials = viewModel::clearAllCredentials
        )

        CosmicRoute.Models -> ModelManagementScreen(
            models = viewModel.models,
            defaultModelId = state.defaultModelId,
            autoSelection = state.autoModelSelection,
            onToggleAutoSelection = viewModel::setAutoModelSelection,
            onSetDefaultModel = viewModel::setDefaultModel,
            onBack = { nav.popBack() }
        )

        CosmicRoute.ProviderDirectory -> ProviderDirectoryScreen(
            providers = providerStates, onBack = { nav.popBack() },
            onSelectProvider = { nav.navigate(CosmicRoute.ProviderDetail(it)) }
        )

        is CosmicRoute.ProviderDetail -> providerStates.firstOrNull { it.entry.id == route.providerId }?.let { provider ->
            ProviderDetailScreen(provider, viewModel.providerAuthBusy.collectAsState().value,
                onBack = { nav.popBack() },
                onAddOrUpdateAuth = { nav.navigate(CosmicRoute.ProviderAuthMethod(route.providerId)) },
                onValidateStored = { viewModel.revalidateProvider(route.providerId) },
                onDisconnect = { viewModel.disconnectProvider(route.providerId) })
        } ?: MissingProviderScreen { nav.popBack() }

        is CosmicRoute.ProviderAuthMethod -> providerStates.firstOrNull { it.entry.id == route.providerId }?.let { provider ->
            ProviderAuthMethodScreen(provider, onBack = { nav.popBack() },
                onSelectApiKey = { nav.navigate(CosmicRoute.ProviderApiKeyEntry(route.providerId)) },
                onSelectOAuthUnsupported = { nav.navigate(CosmicRoute.ProviderOAuthHandoff(route.providerId)) })
        } ?: MissingProviderScreen { nav.popBack() }

        is CosmicRoute.ProviderApiKeyEntry -> providerStates.firstOrNull { it.entry.id == route.providerId }?.let { provider ->
            ProviderApiKeyEntryScreen(provider, onBack = { nav.popBack() }) { key, baseUrl ->
                pendingProviderId = route.providerId
                pendingProviderError = null
                viewModel.saveAndValidateProvider(route.providerId, key, baseUrl,
                    onNavigateWaiting = { nav.navigate(CosmicRoute.ProviderAuthWaiting(route.providerId)) },
                    onValidated = { nav.navigate(CosmicRoute.ProviderConnected(route.providerId)) },
                    onFailed = { error -> pendingProviderError = error; nav.navigate(CosmicRoute.ProviderValidation(route.providerId)) })
            }
        } ?: MissingProviderScreen { nav.popBack() }

        is CosmicRoute.ProviderOAuthHandoff -> providerStates.firstOrNull { it.entry.id == route.providerId }?.let { provider ->
            ProviderOAuthHandoffScreen(provider, onBack = { nav.popBack() }, onUseApiKeyInstead = { nav.navigate(CosmicRoute.ProviderApiKeyEntry(route.providerId)) })
        } ?: MissingProviderScreen { nav.popBack() }

        is CosmicRoute.ProviderAuthWaiting -> providerStates.firstOrNull { it.entry.id == route.providerId }?.let { provider ->
            ProviderAuthWaitingScreen(provider, viewModel.providerAuthMessage.collectAsState().value, onCancel = { viewModel.cancelProviderAuth(); nav.popBack() })
        } ?: MissingProviderScreen { nav.popBack() }

        is CosmicRoute.ProviderValidation -> providerStates.firstOrNull { it.entry.id == route.providerId }?.let { provider ->
            ProviderValidationScreen(provider, pendingProviderError, onBack = { nav.popBack() },
                onRetry = { nav.navigate(CosmicRoute.ProviderApiKeyEntry(route.providerId)) },
                onDone = { nav.navigate(CosmicRoute.ProviderDetail(route.providerId)) })
        } ?: MissingProviderScreen { nav.popBack() }

        is CosmicRoute.ProviderConnected -> providerStates.firstOrNull { it.entry.id == route.providerId }?.let { provider ->
            ProviderConnectedScreen(provider,
                onManageProviders = { nav.replaceRoot(CosmicRoute.ProviderDirectory) },
                onStartChat = { newSessionSeed = ""; nav.navigate(CosmicRoute.NewSession()) })
        } ?: MissingProviderScreen { nav.popBack() }

        is CosmicRoute.ImageWorkspace -> MediaWorkspaceScreen(
            title = if (route.editMode) "Image Editor" else "Image Generator", kind = "image",
            models = viewModel.models, isBusy = viewModel.imageWorkspaceState.collectAsState().value.isRunning,
            status = viewModel.imageWorkspaceState.collectAsState().value.statusMessage,
            error = viewModel.imageWorkspaceState.collectAsState().value.lastError,
            onBack = { nav.popBack() }, onGenerate = viewModel::requestImageGeneration
        )

        is CosmicRoute.VideoWorkspace -> MediaWorkspaceScreen(
            title = if (route.editMode) "Video Editor" else "Video Generator", kind = "video",
            models = viewModel.models, isBusy = viewModel.videoWorkspaceState.collectAsState().value.isRunning,
            status = viewModel.videoWorkspaceState.collectAsState().value.statusMessage,
            error = viewModel.videoWorkspaceState.collectAsState().value.lastError,
            onBack = { nav.popBack() }, onGenerate = viewModel::requestVideoGeneration
        )
    }

    val toast by viewModel.toastMessage.collectAsState()
    LaunchedEffect(toast) {
        if (toast != null) {
            android.widget.Toast.makeText(context, toast, android.widget.Toast.LENGTH_LONG).show()
            viewModel.clearToast()
        }
    }
}

private fun queryDisplayName(context: Context, uri: Uri): String {
    val projection = arrayOf(android.provider.OpenableColumns.DISPLAY_NAME)
    context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) return cursor.getString(0) ?: "Selected file"
    }
    return uri.lastPathSegment?.substringAfterLast('/') ?: "Selected file"
}

private fun importToWorkspace(context: Context, uri: Uri): String {
    val name = queryDisplayName(context, uri).replace(Regex("[^A-Za-z0-9._-]"), "_").take(100).ifBlank { "import.bin" }
    val root = java.io.File(context.filesDir, "workspace/imports").apply { mkdirs() }
    val dest = java.io.File(root, "${System.currentTimeMillis()}_$name")
    try {
        context.contentResolver.openInputStream(uri).use { input ->
            requireNotNull(input) { "Android could not open the selected file." }
            dest.outputStream().buffered().use { output ->
                val buffer = ByteArray(64 * 1024)
                var total = 0L
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    total += count
                    require(total <= 20L * 1024 * 1024) { "Selected file exceeds the 20 MiB import limit." }
                    output.write(buffer, 0, count)
                }
            }
        }
    } catch (error: Throwable) {
        dest.delete()
        throw error
    }
    return name
}
