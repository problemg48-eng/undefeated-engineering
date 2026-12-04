package ai.cosmic.toolkit.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ai.cosmic.toolkit.data.TaskStatus
import ai.cosmic.toolkit.ui.components.AgentStatusIndicator
import ai.cosmic.toolkit.ui.components.CosmicBadge
import ai.cosmic.toolkit.ui.components.CosmicButton
import ai.cosmic.toolkit.ui.components.CosmicButtonVariant
import ai.cosmic.toolkit.ui.components.CosmicCard
import ai.cosmic.toolkit.ui.components.CosmicIconButton
import ai.cosmic.toolkit.ui.components.EmptyState
import ai.cosmic.toolkit.ui.components.SessionCard
import ai.cosmic.toolkit.ui.components.TaskTimeline
import ai.cosmic.toolkit.ui.icons.CosmicIcons
import ai.cosmic.toolkit.ui.state.DashboardUiState
import ai.cosmic.toolkit.ui.theme.CosmicColors

private data class CapabilityLauncherItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: Color
)

@Composable
fun HomeDashboardScreen(
    state: DashboardUiState,
    isChatBusy: Boolean,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenProviders: () -> Unit,
    onOpenModels: () -> Unit,
    onNewSession: (String) -> Unit,
    onOpenSession: (String, String) -> Unit,
    onOpenAllSessions: () -> Unit,
    onOpenImageWorkspace: (Boolean) -> Unit,
    onOpenVideoWorkspace: (Boolean) -> Unit,
    onOpenToolsSettings: () -> Unit
) {
    val capabilities = listOf(
        CapabilityLauncherItem("image_gen", "Image Generator", "Text to image", CosmicIcons.Image, CosmicColors.ElectricBlue),
        CapabilityLauncherItem("video_gen", "Video Generator", "Motion & scenes", CosmicIcons.Video, CosmicColors.VioletAccent),
        CapabilityLauncherItem("image_edit", "Image Editor", "Mask & refine", CosmicIcons.Edit, CosmicColors.CyanHighlight),
        CapabilityLauncherItem("video_edit", "Video Editor", "Clip & export", CosmicIcons.Play, CosmicColors.VioletAccent),
        CapabilityLauncherItem("coding", "Coding", "Build & debug", CosmicIcons.Code, CosmicColors.CyanHighlight),
        CapabilityLauncherItem("research", "Research", "Deep synthesis", CosmicIcons.Search, CosmicColors.Success),
        CapabilityLauncherItem("documents", "Documents", "Analyze & draft", CosmicIcons.Document, CosmicColors.ElectricBlue),
        CapabilityLauncherItem("automation", "Automation", "Agent workflows", CosmicIcons.Automation, CosmicColors.Warning),
        CapabilityLauncherItem("more_tools", "More Tools", "Engine registry", CosmicIcons.MoreTools, CosmicColors.TextSecondary)
    )

    val runningTaskCount = state.backgroundTasks.count { it.status == TaskStatus.RUNNING }
    val agentHealthy = state.connectedProviderCount > 0 || state.configuredProviderCount > 0

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(CosmicColors.Background)
            .statusBarsPadding(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header: COSMIC branding + Agent status + Search + Settings
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            Brush.radialGradient(
                                listOf(CosmicColors.ElectricBlue.copy(alpha = 0.38f), CosmicColors.DeepNavy)
                            )
                        )
                        .border(1.dp, CosmicColors.ElectricBlue.copy(alpha = 0.65f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = CosmicIcons.CosmicOrbit,
                        contentDescription = "COSMIC logo",
                        tint = CosmicColors.CyanHighlight,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "COSMIC AI",
                        style = MaterialTheme.typography.titleLarge,
                        color = CosmicColors.TextPrimary
                    )
                    AgentStatusIndicator(
                        label = when {
                            isChatBusy || runningTaskCount > 0 -> "AGENT ACTIVE"
                            state.connectedProviderCount > 0 -> "READY · ${state.connectedProviderCount} CONNECTED"
                            state.configuredProviderCount > 0 -> "KEY SAVED · VALIDATE"
                            else -> "CONNECT PROVIDER"
                        },
                        isActive = isChatBusy || runningTaskCount > 0,
                        isHealthy = agentHealthy
                    )
                }
                CosmicIconButton(
                    icon = CosmicIcons.Search,
                    contentDescription = "Search sessions",
                    onClick = onOpenSearch
                )
                CosmicIconButton(
                    icon = CosmicIcons.Settings,
                    contentDescription = "Open settings",
                    onClick = onOpenSettings
                )
            }
        }

        // Primary Workspace Card + New Session CTA
        item {
            CosmicCard(highlighted = true, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "UNIVERSAL WORKSPACE",
                    style = MaterialTheme.typography.labelSmall,
                    color = CosmicColors.CyanHighlight
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "One workspace for your models, code, and creative tools.",
                    style = MaterialTheme.typography.headlineMedium,
                    color = CosmicColors.TextPrimary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Default model: ${state.defaultModelId} · Runtime: ${state.environment}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = CosmicColors.TextSecondary
                )
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    CosmicButton(
                        text = "New Session",
                        onClick = { onNewSession("") },
                        leadingIcon = CosmicIcons.Add,
                        modifier = Modifier.weight(1.2f)
                    )
                    CosmicButton(
                        text = "Models",
                        onClick = onOpenModels,
                        variant = CosmicButtonVariant.SECONDARY,
                        leadingIcon = CosmicIcons.Models,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Capability Launcher (9 clean compact tiles in 3-column rows)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "CAPABILITY LAUNCHER",
                    style = MaterialTheme.typography.labelSmall,
                    color = CosmicColors.TextSecondary
                )
                capabilities.chunked(3).forEach { rowItems ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        rowItems.forEach { item ->
                            CapabilityTile(
                                item = item,
                                onClick = {
                                    when (item.id) {
                                        "image_gen" -> onOpenImageWorkspace(false)
                                        "video_gen" -> onOpenVideoWorkspace(false)
                                        "image_edit" -> onOpenImageWorkspace(true)
                                        "video_edit" -> onOpenVideoWorkspace(true)
                                        "coding" -> onNewSession("Coding")
                                        "research" -> onNewSession("Research")
                                        "documents" -> onNewSession("Documents")
                                        "automation" -> onNewSession("Automation")
                                        "more_tools" -> onOpenToolsSettings()
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // Connected Provider Summary
        item {
            CosmicCard(onClick = onOpenProviders, modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(CosmicColors.CyanSoft),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = CosmicIcons.Provider,
                            contentDescription = null,
                            tint = CosmicColors.CyanHighlight,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (state.connectedProviderCount > 0) {
                                "${state.connectedProviderCount} provider validated"
                            } else {
                                "Connect an AI provider"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = CosmicColors.TextPrimary
                        )
                        Text(
                            text = "${state.providers.size} providers in directory · Tap to manage keys & validation",
                            style = MaterialTheme.typography.bodyMedium,
                            color = CosmicColors.TextSecondary
                        )
                    }
                    CosmicBadge(
                        text = if (state.connectedProviderCount > 0) "LIVE" else "SETUP",
                        color = if (state.connectedProviderCount > 0) CosmicColors.Success else CosmicColors.Warning
                    )
                }
            }
        }

        // Recent Sessions
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "RECENT SESSIONS",
                    style = MaterialTheme.typography.labelSmall,
                    color = CosmicColors.TextSecondary
                )
                if (state.sessions.isNotEmpty()) {
                    CosmicButton(
                        text = "See all (${state.sessions.size})",
                        onClick = onOpenAllSessions,
                        variant = CosmicButtonVariant.SECONDARY
                    )
                }
            }
        }

        if (state.sessions.isEmpty()) {
            item {
                EmptyState(
                    icon = CosmicIcons.Sessions,
                    title = "No sessions yet",
                    description = "Start a session to chat with a connected model and persist conversation history on this device.",
                    actionLabel = "Create First Session",
                    onAction = { onNewSession("") }
                )
            }
        } else {
            items(state.sessions.take(4).size) { index ->
                val session = state.sessions[index]
                SessionCard(
                    session = session,
                    onClick = { onOpenSession(session.id, "Auto") }
                )
            }
        }

        // Background Task Summary
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "BACKGROUND TASK SUMMARY",
                    style = MaterialTheme.typography.labelSmall,
                    color = CosmicColors.TextSecondary
                )
                TaskTimeline(tasks = state.backgroundTasks.take(3))
            }
        }
    }
}

@Composable
private fun CapabilityTile(
    item: CapabilityLauncherItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    CosmicCard(
        onClick = onClick,
        contentPadding = PaddingValues(12.dp),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(item.accent.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = item.icon,
                contentDescription = item.title,
                tint = item.accent,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = item.title,
            style = MaterialTheme.typography.labelLarge,
            color = CosmicColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = item.subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = CosmicColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
