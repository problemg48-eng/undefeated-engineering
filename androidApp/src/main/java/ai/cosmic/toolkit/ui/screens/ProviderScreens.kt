package ai.cosmic.toolkit.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import ai.cosmic.toolkit.provider.ProviderConnectionState
import ai.cosmic.toolkit.provider.ProviderConnectionStatus
import ai.cosmic.toolkit.ui.components.ConfirmationSheet
import ai.cosmic.toolkit.ui.components.CosmicBadge
import ai.cosmic.toolkit.ui.components.CosmicButton
import ai.cosmic.toolkit.ui.components.CosmicButtonVariant
import ai.cosmic.toolkit.ui.components.CosmicCard
import ai.cosmic.toolkit.ui.components.CosmicSearchBar
import ai.cosmic.toolkit.ui.components.CosmicTextField
import ai.cosmic.toolkit.ui.components.CosmicTopBar
import ai.cosmic.toolkit.ui.components.EmptyState
import ai.cosmic.toolkit.ui.components.ErrorState
import ai.cosmic.toolkit.ui.components.LoadingState
import ai.cosmic.toolkit.ui.components.ProviderCard
import ai.cosmic.toolkit.ui.icons.CosmicIcons
import ai.cosmic.toolkit.ui.theme.CosmicColors

@Composable
fun ProviderDirectoryScreen(
    providers: List<ProviderConnectionState>,
    onBack: () -> Unit,
    onSelectProvider: (String) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(providers, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) {
            providers
        } else {
            providers.filter { state ->
                state.entry.displayName.lowercase().contains(q) ||
                    state.entry.id.lowercase().contains(q) ||
                    state.entry.summary.lowercase().contains(q) ||
                    state.entry.declaredCapabilities.any { it.label.lowercase().contains(q) }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CosmicColors.Background)
    ) {
        CosmicTopBar(
            title = "Providers",
            subtitle = "Settings -> Providers -> Add Provider",
            onBack = onBack
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                CosmicSearchBar(
                    query = query,
                    onQueryChange = { query = it },
                    placeholder = "Search OpenAI, DeepSeek, Anthropic, Gemini…"
                )
            }
            item {
                CosmicCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Keystore Security & Adapter Status",
                        style = MaterialTheme.typography.titleMedium,
                        color = CosmicColors.TextPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Keys are encrypted on-device using Android Keystore AES-GCM. Only OpenAI has a live chat-completions adapter in this build; other entries show directory status honestly.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = CosmicColors.TextSecondary
                    )
                }
            }
            if (filtered.isEmpty()) {
                item {
                    EmptyState(
                        icon = CosmicIcons.Search,
                        title = "No matching providers",
                        description = "Try another provider name or capability keyword."
                    )
                }
            } else {
                items(filtered, key = { it.entry.id }) { state ->
                    ProviderCard(
                        state = state,
                        onClick = { onSelectProvider(state.entry.id) }
                    )
                }
            }
        }
    }
}

@Composable
fun MissingProviderScreen(onBack: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        CosmicTopBar(title = "Provider unavailable", onBack = onBack)
        EmptyState(
            icon = CosmicIcons.Provider,
            title = "Provider not found",
            description = "This provider may have been removed or is no longer available.",
            actionLabel = "Back to providers",
            onAction = onBack
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProviderDetailScreen(
    state: ProviderConnectionState,
    isBusy: Boolean,
    onBack: () -> Unit,
    onAddOrUpdateAuth: () -> Unit,
    onValidateStored: () -> Unit,
    onDisconnect: () -> Unit
) {
    var showDisconnectConfirm by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CosmicColors.Background)
    ) {
        CosmicTopBar(
            title = state.entry.displayName,
            subtitle = "Provider details & management",
            onBack = onBack
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            CosmicCard(highlighted = state.hasStoredCredential, modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(state.entry.displayName, style = MaterialTheme.typography.headlineMedium, color = CosmicColors.TextPrimary)
                    CosmicBadge(
                        text = state.status.label,
                        color = when (state.status) {
                            ProviderConnectionStatus.CONNECTED_VALIDATED -> CosmicColors.Success
                            ProviderConnectionStatus.VALIDATION_FAILED -> CosmicColors.Error
                            ProviderConnectionStatus.ADAPTER_NOT_IMPLEMENTED -> CosmicColors.Warning
                            else -> CosmicColors.CyanHighlight
                        }
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(state.entry.summary, style = MaterialTheme.typography.bodyLarge, color = CosmicColors.TextSecondary)
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = if (state.entry.adapterImplemented) {
                        "Adapter: Live OpenAI HTTP adapter active"
                    } else {
                        "Adapter: Not yet implemented in Android client"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (state.entry.adapterImplemented) CosmicColors.Success else CosmicColors.Warning
                )
                state.validatedModelCount?.let { count ->
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Validated models accessible with current key: $count",
                        style = MaterialTheme.typography.bodyMedium,
                        color = CosmicColors.CyanHighlight
                    )
                }
            }

            CosmicCard(modifier = Modifier.fillMaxWidth()) {
                Text("Declared Capabilities", style = MaterialTheme.typography.titleMedium, color = CosmicColors.TextPrimary)
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    state.entry.declaredCapabilities.forEach { cap ->
                        CosmicBadge(text = cap.label, color = CosmicColors.CyanHighlight)
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(state.entry.docsHint, style = MaterialTheme.typography.bodyMedium, color = CosmicColors.TextSecondary)
            }

            if (!state.lastError.isNullOrBlank()) {
                ErrorState(
                    title = "Provider status note",
                    message = state.lastError
                )
            }

            CosmicButton(
                text = if (state.hasStoredCredential) "Update Credentials" else "Add Provider Credentials",
                onClick = onAddOrUpdateAuth,
                leadingIcon = CosmicIcons.Key,
                modifier = Modifier.fillMaxWidth()
            )

            if (state.hasStoredCredential && state.entry.adapterImplemented) {
                CosmicButton(
                    text = "Validate Connection",
                    onClick = onValidateStored,
                    loading = isBusy,
                    variant = CosmicButtonVariant.SECONDARY,
                    leadingIcon = CosmicIcons.Refresh,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (state.hasStoredCredential) {
                CosmicButton(
                    text = "Disconnect & Delete Key",
                    onClick = { showDisconnectConfirm = true },
                    variant = CosmicButtonVariant.DANGER,
                    leadingIcon = CosmicIcons.Delete,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    if (showDisconnectConfirm) {
        ConfirmationSheet(
            title = "Disconnect ${state.entry.displayName}?",
            message = "This removes the encrypted credential from Android Keystore storage on this device.",
            confirmLabel = "Disconnect",
            isDestructive = true,
            onConfirm = {
                showDisconnectConfirm = false
                onDisconnect()
            },
            onDismiss = { showDisconnectConfirm = false }
        )
    }
}

@Composable
fun ProviderAuthMethodScreen(
    state: ProviderConnectionState,
    onBack: () -> Unit,
    onSelectApiKey: () -> Unit,
    onSelectOAuthUnsupported: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CosmicColors.Background)
    ) {
        CosmicTopBar(
            title = "Authentication Method",
            subtitle = state.entry.displayName,
            onBack = onBack
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Select how you want to authenticate with ${state.entry.displayName}.",
                style = MaterialTheme.typography.bodyLarge,
                color = CosmicColors.TextSecondary
            )
            CosmicCard(
                highlighted = true,
                onClick = onSelectApiKey,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("API Key", style = MaterialTheme.typography.titleMedium, color = CosmicColors.TextPrimary)
                    CosmicBadge(text = "SUPPORTED", color = CosmicColors.Success)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Enter your provider secret key. Encrypted immediately with Android Keystore AES-GCM.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = CosmicColors.TextSecondary
                )
            }

            CosmicCard(
                onClick = onSelectOAuthUnsupported,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("OAuth Authorization", style = MaterialTheme.typography.titleMedium, color = CosmicColors.TextPrimary)
                    CosmicBadge(
                        text = if (state.entry.oauthConfigured) "CONFIGURED" else "NOT CONFIGURED",
                        color = if (state.entry.oauthConfigured) CosmicColors.Success else CosmicColors.TextTertiary
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (state.entry.oauthConfigured) {
                        "Authorize via external browser handoff."
                    } else {
                        "OAuth client integration is not configured for ${state.entry.displayName} in this build."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = CosmicColors.TextSecondary
                )
            }
        }
    }
}

@Composable
fun ProviderApiKeyEntryScreen(
    state: ProviderConnectionState,
    onBack: () -> Unit,
    onSubmit: (apiKey: String, baseUrl: String?) -> Unit
) {
    var apiKey by remember { mutableStateOf("") }
    var baseUrl by remember(state.customBaseUrl) { mutableStateOf(state.customBaseUrl.orEmpty()) }
    var showSecret by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CosmicColors.Background)
    ) {
        CosmicTopBar(
            title = "Enter API Key",
            subtitle = state.entry.displayName,
            onBack = onBack
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            CosmicCard(modifier = Modifier.fillMaxWidth()) {
                Text(state.entry.docsHint, style = MaterialTheme.typography.bodyMedium, color = CosmicColors.TextSecondary)
                Spacer(modifier = Modifier.height(12.dp))
                if (state.entry.requiresBaseUrl) {
                    CosmicTextField(
                        value = baseUrl,
                        onValueChange = { baseUrl = it },
                        label = "Endpoint Base URL",
                        placeholder = "https://your-endpoint.example/v1"
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }
                CosmicTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = "${state.entry.displayName} API Key",
                    placeholder = "sk-...",
                    leadingIcon = CosmicIcons.Key,
                    visualTransformation = if (showSecret) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingContent = {
                        IconButton(onClick = { showSecret = !showSecret }) {
                            Icon(
                                imageVector = CosmicIcons.Eye,
                                contentDescription = if (showSecret) "Hide API key" else "Show API key",
                                tint = if (showSecret) CosmicColors.CyanHighlight else CosmicColors.TextSecondary
                            )
                        }
                    }
                )
            }
            CosmicButton(
                text = if (state.entry.adapterImplemented) "Save & Validate Connection" else "Save Encrypted Key",
                onClick = { onSubmit(apiKey, baseUrl.takeIf { state.entry.requiresBaseUrl }) },
                enabled = apiKey.isNotBlank() && (!state.entry.requiresBaseUrl || baseUrl.isNotBlank()),
                leadingIcon = CosmicIcons.Shield,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
fun ProviderOAuthHandoffScreen(
    state: ProviderConnectionState,
    onBack: () -> Unit,
    onUseApiKeyInstead: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CosmicColors.Background)
    ) {
        CosmicTopBar(
            title = "OAuth Authorization",
            subtitle = state.entry.displayName,
            onBack = onBack
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            ErrorState(
                title = "OAuth Not Configured",
                message = "${state.entry.displayName} does not have an OAuth client ID or redirect handoff configured in this build. Use API Key authentication instead."
            )
            CosmicButton(
                text = "Use API Key Instead",
                onClick = onUseApiKeyInstead,
                leadingIcon = CosmicIcons.Key,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
fun ProviderAuthWaitingScreen(
    state: ProviderConnectionState,
    statusMessage: String?,
    onCancel: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CosmicColors.Background)
    ) {
        CosmicTopBar(
            title = "Validating Connection",
            subtitle = state.entry.displayName
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            LoadingState(statusMessage ?: "Contacting ${state.entry.displayName}…")
            CosmicButton(
                text = "Cancel Validation",
                onClick = onCancel,
                variant = CosmicButtonVariant.SECONDARY,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
fun ProviderValidationScreen(
    state: ProviderConnectionState,
    errorMessage: String?,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onDone: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CosmicColors.Background)
    ) {
        CosmicTopBar(
            title = "Connection Validation",
            subtitle = state.entry.displayName,
            onBack = onBack
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            ErrorState(
                title = state.status.label,
                message = errorMessage ?: state.lastError ?: "Could not validate ${state.entry.displayName}.",
                retryLabel = "Edit Credentials",
                onRetry = onRetry
            )
            CosmicButton(
                text = "Back to Provider",
                onClick = onDone,
                variant = CosmicButtonVariant.SECONDARY,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
fun ProviderConnectedScreen(
    state: ProviderConnectionState,
    onManageProviders: () -> Unit,
    onStartChat: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CosmicColors.Background)
    ) {
        CosmicTopBar(
            title = if (state.status == ProviderConnectionStatus.CONNECTED_VALIDATED) {
                "Provider Connected"
            } else {
                "Credential Saved"
            },
            subtitle = state.entry.displayName
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            CosmicCard(highlighted = true, modifier = Modifier.fillMaxWidth()) {
                CosmicBadge(
                    text = state.status.label,
                    color = if (state.status == ProviderConnectionStatus.CONNECTED_VALIDATED) CosmicColors.Success else CosmicColors.Warning
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = if (state.status == ProviderConnectionStatus.CONNECTED_VALIDATED) {
                        "${state.entry.displayName} validated successfully"
                    } else {
                        "${state.entry.displayName} key encrypted locally"
                    },
                    style = MaterialTheme.typography.headlineMedium,
                    color = CosmicColors.TextPrimary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = state.lastError ?: "Validated ${state.validatedModelCount ?: 0} models from provider endpoint.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = CosmicColors.TextSecondary
                )
            }
            if (state.status == ProviderConnectionStatus.CONNECTED_VALIDATED) {
                CosmicButton(
                    text = "Start New Session",
                    onClick = onStartChat,
                    leadingIcon = CosmicIcons.Add,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            CosmicButton(
                text = "Back to Provider Directory",
                onClick = onManageProviders,
                variant = CosmicButtonVariant.SECONDARY,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
