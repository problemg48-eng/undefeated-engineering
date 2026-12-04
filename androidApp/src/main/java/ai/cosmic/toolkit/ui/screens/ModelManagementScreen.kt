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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ai.cosmic.toolkit.provider.ModelCapability
import ai.cosmic.toolkit.provider.ModelProfile
import ai.cosmic.toolkit.provider.ProviderRegistry
import ai.cosmic.toolkit.ui.components.CosmicBadge
import ai.cosmic.toolkit.ui.components.CosmicButton
import ai.cosmic.toolkit.ui.components.CosmicCard
import ai.cosmic.toolkit.ui.components.CosmicSearchBar
import ai.cosmic.toolkit.ui.components.CosmicTopBar
import ai.cosmic.toolkit.ui.components.EmptyState
import ai.cosmic.toolkit.ui.components.ModelCard
import ai.cosmic.toolkit.ui.icons.CosmicIcons
import ai.cosmic.toolkit.ui.theme.CosmicColors

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ModelManagementScreen(
    models: List<ModelProfile>,
    defaultModelId: String,
    autoSelection: Boolean,
    onToggleAutoSelection: (Boolean) -> Unit,
    onSetDefaultModel: (String) -> Unit,
    onBack: (() -> Unit)? = null
) {
    var query by remember { mutableStateOf("") }
    var selectedProviderId by remember { mutableStateOf<String?>(null) }
    var selectedCapability by remember { mutableStateOf<ModelCapability?>(null) }
    var inspectedModel by remember { mutableStateOf<ModelProfile?>(null) }

    val filteredModels = remember(models, query, selectedProviderId, selectedCapability) {
        val q = query.trim().lowercase()
        models.filter { model ->
            val okProvider = selectedProviderId == null || model.providerId == selectedProviderId
            val okCap = selectedCapability == null || selectedCapability in model.capabilities
            val okQuery = q.isEmpty() ||
                model.displayName.lowercase().contains(q) ||
                model.modelId.lowercase().contains(q) ||
                model.providerId.lowercase().contains(q)
            okProvider && okCap && okQuery
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CosmicColors.Background)
    ) {
        CosmicTopBar(
            title = "Models",
            subtitle = "Registry & capability filters",
            onBack = onBack
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                CosmicCard(highlighted = autoSelection, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (autoSelection) "Automatic Model Selection" else "Manual Model Selection",
                                style = MaterialTheme.typography.titleMedium,
                                color = CosmicColors.TextPrimary
                            )
                            Text(
                                text = "Default model: $defaultModelId",
                                style = MaterialTheme.typography.bodyMedium,
                                color = CosmicColors.TextSecondary
                            )
                        }
                        Switch(
                            checked = autoSelection,
                            onCheckedChange = onToggleAutoSelection
                        )
                    }
                }
            }

            item {
                CosmicSearchBar(
                    query = query,
                    onQueryChange = { query = it },
                    placeholder = "Search models by name, id, or provider"
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("PROVIDER FILTER", style = MaterialTheme.typography.labelSmall, color = CosmicColors.TextSecondary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = selectedProviderId == null,
                                onClick = { selectedProviderId = null },
                                label = { Text("All Providers") },
                                colors = filterChipColors()
                            )
                        }
                        items(ProviderRegistry.providers) { provider ->
                            FilterChip(
                                selected = selectedProviderId == provider.id,
                                onClick = {
                                    selectedProviderId = if (selectedProviderId == provider.id) null else provider.id
                                },
                                label = { Text(provider.displayName) },
                                colors = filterChipColors()
                            )
                        }
                    }

                    Text("CAPABILITY FILTER", style = MaterialTheme.typography.labelSmall, color = CosmicColors.TextSecondary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = selectedCapability == null,
                                onClick = { selectedCapability = null },
                                label = { Text("All Capabilities") },
                                colors = filterChipColors()
                            )
                        }
                        items(ModelCapability.entries) { cap ->
                            FilterChip(
                                selected = selectedCapability == cap,
                                onClick = {
                                    selectedCapability = if (selectedCapability == cap) null else cap
                                },
                                label = { Text(cap.label) },
                                colors = filterChipColors()
                            )
                        }
                    }
                }
            }

            if (filteredModels.isEmpty()) {
                item {
                    EmptyState(
                        icon = CosmicIcons.Models,
                        title = "No matching models",
                        description = "Clear one or more filters to view registered models."
                    )
                }
            } else {
                items(filteredModels, key = { "${it.providerId}:${it.modelId}" }) { model ->
                    val providerName = ProviderRegistry.findProvider(model.providerId)?.displayName ?: model.providerId
                    ModelCard(
                        model = model,
                        providerDisplayName = providerName,
                        isDefault = model.modelId == defaultModelId,
                        onClick = { inspectedModel = model }
                    )
                }
            }
        }
    }

    inspectedModel?.let { model ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val providerName = ProviderRegistry.findProvider(model.providerId)?.displayName ?: model.providerId
        ModalBottomSheet(
            onDismissRequest = { inspectedModel = null },
            sheetState = sheetState,
            containerColor = CosmicColors.DeepNavy,
            contentColor = CosmicColors.TextPrimary
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(model.displayName, style = MaterialTheme.typography.titleLarge, color = CosmicColors.TextPrimary)
                Text("$providerName · ${model.modelId}", style = MaterialTheme.typography.bodyMedium, color = CosmicColors.TextSecondary)

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    model.capabilities.forEach { cap ->
                        CosmicBadge(text = cap.label, color = CosmicColors.CyanHighlight)
                    }
                }

                CosmicCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Context: ${model.maxContextTokens?.let { "%,d tokens".format(it) } ?: "N/A"} · Max output: ${model.maxOutputTokens?.let { "%,d tokens".format(it) } ?: "N/A"}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = CosmicColors.TextPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Inputs: ${model.inputModalities.joinToString()} -> Outputs: ${model.outputModalities.joinToString()}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = CosmicColors.TextSecondary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Streaming: ${if (model.supportsStreaming) "Yes" else "No"} · JSON mode: ${if (model.supportsJsonMode) "Yes" else "No"} · Parallel tools: ${if (model.supportsParallelToolCalls) "Yes" else "No"}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = CosmicColors.TextSecondary
                    )
                    model.registryNote?.let { note ->
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(note, style = MaterialTheme.typography.bodyMedium, color = CosmicColors.CyanHighlight)
                    }
                }

                CosmicButton(
                    text = if (model.modelId == defaultModelId) "Selected as Default" else "Set as Default Model",
                    onClick = {
                        onSetDefaultModel(model.modelId)
                        inspectedModel = null
                    },
                    enabled = model.modelId != defaultModelId,
                    leadingIcon = CosmicIcons.Check,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun filterChipColors() = FilterChipDefaults.filterChipColors(
    containerColor = CosmicColors.Surface,
    labelColor = CosmicColors.TextSecondary,
    selectedContainerColor = CosmicColors.ElectricBlue.copy(alpha = 0.24f),
    selectedLabelColor = CosmicColors.CyanHighlight
)
