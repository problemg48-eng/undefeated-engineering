package ai.cosmic.toolkit.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ai.cosmic.toolkit.data.BackgroundTaskItem
import ai.cosmic.toolkit.data.SessionEntity
import ai.cosmic.toolkit.data.TaskStatus
import ai.cosmic.toolkit.provider.ModelProfile
import ai.cosmic.toolkit.provider.ProviderConnectionState
import ai.cosmic.toolkit.provider.ProviderConnectionStatus
import ai.cosmic.toolkit.ui.icons.CosmicIcons
import ai.cosmic.toolkit.ui.theme.CosmicColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun CosmicTopBar(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    Surface(
        color = CosmicColors.Background.copy(alpha = 0.96f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.statusBarsPadding()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 60.dp)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (onBack != null) {
                    CosmicIconButton(
                        icon = CosmicIcons.Back,
                        contentDescription = "Navigate back",
                        onClick = onBack
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        color = CosmicColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = CosmicColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    content = actions
                )
            }
            HorizontalDivider(color = CosmicColors.Border.copy(alpha = 0.65f))
        }
    }
}

data class CosmicBottomTab(
    val id: String,
    val label: String,
    val icon: ImageVector
)

@Composable
fun CosmicBottomBar(
    tabs: List<CosmicBottomTab>,
    selectedTabId: String,
    onSelectTab: (String) -> Unit
) {
    Surface(
        color = CosmicColors.DeepNavy,
        tonalElevation = 0.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.navigationBarsPadding()) {
            HorizontalDivider(color = CosmicColors.Border)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEach { tab ->
                    val selected = tab.id == selectedTabId
                    val tint by animateColorAsState(
                        targetValue = if (selected) CosmicColors.CyanHighlight else CosmicColors.TextSecondary,
                        animationSpec = tween(180),
                        label = "tabTint"
                    )
                    val bg by animateColorAsState(
                        targetValue = if (selected) CosmicColors.ElectricBlue.copy(alpha = 0.16f) else Color.Transparent,
                        animationSpec = tween(180),
                        label = "tabBg"
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(bg)
                            .clickable(
                                role = Role.Tab,
                                onClick = { onSelectTab(tab.id) }
                            )
                            .padding(vertical = 6.dp, horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tab.label,
                            tint = tint,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = tint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CosmicCard(
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && onClick != null) 0.985f else 1f,
        animationSpec = tween(110),
        label = "cardScale"
    )
    val borderColor = if (highlighted) CosmicColors.ElectricBlue.copy(alpha = 0.7f) else CosmicColors.Border
    val containerBrush = if (highlighted) {
        Brush.linearGradient(listOf(Color(0xFF10213D), CosmicColors.CharcoalCard))
    } else {
        Brush.linearGradient(listOf(CosmicColors.CharcoalCard, CosmicColors.DeepNavy))
    }

    Box(
        modifier = modifier
            .scale(scale)
            .clip(RoundedCornerShape(16.dp))
            .background(containerBrush)
            .border(BorderStroke(1.dp, borderColor), RoundedCornerShape(16.dp))
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        role = Role.Button,
                        onClick = onClick
                    )
                } else {
                    Modifier
                }
            )
            .padding(contentPadding)
    ) {
        Column(content = content)
    }
}

enum class CosmicButtonVariant {
    PRIMARY,
    SECONDARY,
    DANGER
}

@Composable
fun CosmicButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: CosmicButtonVariant = CosmicButtonVariant.PRIMARY,
    enabled: Boolean = true,
    loading: Boolean = false,
    leadingIcon: ImageVector? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled && !loading) 0.98f else 1f,
        animationSpec = tween(90),
        label = "btnScale"
    )

    if (variant == CosmicButtonVariant.SECONDARY) {
        OutlinedButton(
            onClick = { if (!loading) onClick() },
            enabled = enabled,
            interactionSource = interactionSource,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, if (enabled) CosmicColors.BorderFocused.copy(alpha = 0.6f) else CosmicColors.Border),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = CosmicColors.Surface,
                contentColor = CosmicColors.TextPrimary,
                disabledContentColor = CosmicColors.TextTertiary
            ),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            modifier = modifier
                .scale(scale)
                .defaultMinSize(minHeight = 48.dp)
        ) {
            ButtonInner(text, leadingIcon, loading, CosmicColors.TextPrimary)
        }
    } else {
        val bgColor = when (variant) {
            CosmicButtonVariant.PRIMARY -> CosmicColors.ElectricBlue
            CosmicButtonVariant.DANGER -> CosmicColors.Error
            CosmicButtonVariant.SECONDARY -> CosmicColors.Surface
        }
        Button(
            onClick = { if (!loading) onClick() },
            enabled = enabled,
            interactionSource = interactionSource,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = bgColor,
                contentColor = Color.White,
                disabledContainerColor = CosmicColors.CharcoalCard,
                disabledContentColor = CosmicColors.TextTertiary
            ),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            modifier = modifier
                .scale(scale)
                .defaultMinSize(minHeight = 48.dp)
        ) {
            ButtonInner(text, leadingIcon, loading, Color.White)
        }
    }
}

@Composable
private fun ButtonInner(
    text: String,
    leadingIcon: ImageVector?,
    loading: Boolean,
    tint: Color
) {
    if (loading) {
        CircularProgressIndicator(
            modifier = Modifier.size(16.dp),
            strokeWidth = 2.dp,
            color = tint
        )
        Spacer(modifier = Modifier.width(8.dp))
    } else if (leadingIcon != null) {
        Icon(
            imageVector = leadingIcon,
            contentDescription = null,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
    }
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
fun CosmicIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = CosmicColors.TextPrimary,
    containerColor: Color = CosmicColors.Surface,
    enabled: Boolean = true
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(12.dp),
        color = containerColor,
        border = BorderStroke(1.dp, CosmicColors.Border),
        modifier = modifier
            .size(48.dp)
            .semantics { this.contentDescription = contentDescription }
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (enabled) tint else CosmicColors.TextTertiary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
fun CosmicSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier
) {
    CosmicTextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = placeholder,
        leadingIcon = CosmicIcons.Search,
        trailingContent = {
            if (query.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .clickable(onClick = { onQueryChange("") }),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = CosmicIcons.Close,
                        contentDescription = "Clear search",
                        tint = CosmicColors.TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        },
        singleLine = true,
        modifier = modifier
    )
}

@Composable
fun CosmicTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    label: String? = null,
    leadingIcon: ImageVector? = null,
    trailingContent: (@Composable () -> Unit)? = null,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else 6,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    isError: Boolean = false
) {
    Column(modifier = modifier) {
        if (!label.isNullOrBlank()) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = CosmicColors.TextSecondary,
                modifier = Modifier.padding(bottom = 6.dp)
            )
        }
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = {
                Text(
                    text = placeholder,
                    color = CosmicColors.TextTertiary,
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            leadingIcon = leadingIcon?.let { icon ->
                {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = CosmicColors.TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            },
            trailingIcon = trailingContent,
            singleLine = singleLine,
            minLines = minLines,
            maxLines = maxLines,
            isError = isError,
            visualTransformation = visualTransformation,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = CosmicColors.DeepNavy,
                unfocusedContainerColor = CosmicColors.DeepNavy,
                focusedBorderColor = CosmicColors.ElectricBlue,
                unfocusedBorderColor = CosmicColors.Border,
                errorBorderColor = CosmicColors.Error,
                focusedTextColor = CosmicColors.TextPrimary,
                unfocusedTextColor = CosmicColors.TextPrimary,
                cursorColor = CosmicColors.CyanHighlight
            ),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
fun AgentStatusIndicator(
    label: String,
    isActive: Boolean,
    isHealthy: Boolean,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "agentPulse")
    val pulse by transition.animateFloat(
        initialValue = 0.55f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseAlpha"
    )
    val dotColor = when {
        isActive -> CosmicColors.CyanHighlight
        isHealthy -> CosmicColors.Success
        else -> CosmicColors.Warning
    }
    val pillBg = when {
        isActive -> CosmicColors.CyanSoft
        isHealthy -> CosmicColors.SuccessSoft
        else -> CosmicColors.WarningSoft
    }

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(pillBg)
            .border(1.dp, dotColor.copy(alpha = 0.45f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(dotColor.copy(alpha = if (isActive) pulse else 1f))
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = dotColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun CosmicBadge(
    text: String,
    color: Color = CosmicColors.TextSecondary,
    containerColor: Color = CosmicColors.Surface,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(containerColor)
            .border(1.dp, color.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProviderCard(
    state: ProviderConnectionState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val badgeColor = when (state.status) {
        ProviderConnectionStatus.CONNECTED_VALIDATED -> CosmicColors.Success
        ProviderConnectionStatus.CREDENTIAL_SAVED_UNVERIFIED -> CosmicColors.CyanHighlight
        ProviderConnectionStatus.VALIDATING -> CosmicColors.ElectricBlue
        ProviderConnectionStatus.VALIDATION_FAILED -> CosmicColors.Error
        ProviderConnectionStatus.ADAPTER_NOT_IMPLEMENTED -> CosmicColors.Warning
        ProviderConnectionStatus.NOT_CONFIGURED -> CosmicColors.TextSecondary
    }
    CosmicCard(
        onClick = onClick,
        highlighted = state.status == ProviderConnectionStatus.CONNECTED_VALIDATED,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(CosmicColors.Surface)
                    .border(1.dp, CosmicColors.BorderFocused.copy(alpha = 0.45f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = state.entry.shortCode,
                    style = MaterialTheme.typography.titleMedium,
                    color = CosmicColors.CyanHighlight,
                    fontWeight = FontWeight.Bold
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = state.entry.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    color = CosmicColors.TextPrimary
                )
                Text(
                    text = state.entry.summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = CosmicColors.TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = CosmicIcons.ArrowForward,
                contentDescription = "Open ${state.entry.displayName}",
                tint = CosmicColors.TextSecondary,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CosmicBadge(
                text = state.status.label,
                color = badgeColor,
                containerColor = badgeColor.copy(alpha = 0.12f)
            )
            CosmicBadge(
                text = if (state.entry.adapterImplemented) "Live Adapter" else "Directory Metadata",
                color = if (state.entry.adapterImplemented) CosmicColors.ElectricBlue else CosmicColors.TextTertiary
            )
            state.validatedModelCount?.let { count ->
                CosmicBadge(
                    text = "$count models",
                    color = CosmicColors.Success
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ModelCard(
    model: ModelProfile,
    providerDisplayName: String,
    isDefault: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    CosmicCard(
        onClick = onClick,
        highlighted = isDefault,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = model.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    color = CosmicColors.TextPrimary
                )
                Text(
                    text = "$providerDisplayName · ${model.modelId}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = CosmicColors.TextSecondary
                )
            }
            if (isDefault) {
                CosmicBadge(
                    text = "DEFAULT",
                    color = CosmicColors.CyanHighlight,
                    containerColor = CosmicColors.CyanSoft
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CosmicBadge(
                text = if (model.requestAdapterAvailable) "Adapter Active" else "Registry Only",
                color = if (model.requestAdapterAvailable) CosmicColors.Success else CosmicColors.Warning
            )
            model.capabilities.take(5).forEach { cap ->
                CosmicBadge(text = cap.label)
            }
        }
    }
}

@Composable
fun SessionCard(
    session: SessionEntity,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val formattedDate = remember(session.updatedAt) {
        SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(session.updatedAt))
    }
    CosmicCard(onClick = onClick, modifier = modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(CosmicColors.ElectricBlueDim.copy(alpha = 0.45f))
                    .border(1.dp, CosmicColors.ElectricBlue.copy(alpha = 0.4f), RoundedCornerShape(11.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = CosmicIcons.Sessions,
                    contentDescription = null,
                    tint = CosmicColors.CyanHighlight,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = session.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = CosmicColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${session.folder} · Updated $formattedDate",
                    style = MaterialTheme.typography.bodyMedium,
                    color = CosmicColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = CosmicIcons.ArrowForward,
                contentDescription = "Open session ${session.name}",
                tint = CosmicColors.TextSecondary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
fun TaskTimeline(
    tasks: List<BackgroundTaskItem>,
    modifier: Modifier = Modifier
) {
    if (tasks.isEmpty()) {
        CosmicCard(modifier = modifier.fillMaxWidth()) {
            Text(
                text = "No background tasks yet",
                style = MaterialTheme.typography.titleMedium,
                color = CosmicColors.TextPrimary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Provider validations and agent requests will appear here with live execution states.",
                style = MaterialTheme.typography.bodyMedium,
                color = CosmicColors.TextSecondary
            )
        }
        return
    }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        tasks.forEach { task ->
            val statusColor = when (task.status) {
                TaskStatus.RUNNING -> CosmicColors.CyanHighlight
                TaskStatus.COMPLETED -> CosmicColors.Success
                TaskStatus.FAILED -> CosmicColors.Error
                TaskStatus.CANCELLED -> CosmicColors.Warning
            }
            CosmicCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(statusColor)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = task.title,
                            style = MaterialTheme.typography.labelLarge,
                            color = CosmicColors.TextPrimary
                        )
                        Text(
                            text = task.subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = CosmicColors.TextSecondary
                        )
                    }
                    CosmicBadge(
                        text = task.status.name,
                        color = statusColor
                    )
                }
            }
        }
    }
}

@Composable
fun GenerationProgress(
    title: String,
    detail: String,
    indeterminate: Boolean = true,
    progress: Float = 0f,
    modifier: Modifier = Modifier
) {
    CosmicCard(highlighted = true, modifier = modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                strokeWidth = 2.5.dp,
                color = CosmicColors.CyanHighlight
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = CosmicColors.TextPrimary)
                Text(detail, style = MaterialTheme.typography.bodyMedium, color = CosmicColors.TextSecondary)
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        if (indeterminate) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = CosmicColors.ElectricBlue,
                trackColor = CosmicColors.Surface
            )
        } else {
            LinearProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = CosmicColors.ElectricBlue,
                trackColor = CosmicColors.Surface
            )
        }
    }
}

@Composable
fun ImageResultCard(
    modelName: String,
    aspectRatioLabel: String,
    dimensionsLabel: String,
    statusMessage: String,
    hasRenderableResult: Boolean,
    onSave: () -> Unit,
    onEdit: () -> Unit,
    onRegenerate: () -> Unit,
    modifier: Modifier = Modifier
) {
    CosmicCard(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(190.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(CosmicColors.DeepNavy)
                .border(1.dp, CosmicColors.Border, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(16.dp)
            ) {
                Icon(
                    imageVector = CosmicIcons.Image,
                    contentDescription = "Image workspace preview",
                    tint = if (hasRenderableResult) CosmicColors.CyanHighlight else CosmicColors.TextSecondary,
                    modifier = Modifier.size(34.dp)
                )
                Text(
                    text = statusMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = CosmicColors.TextSecondary
                )
                Text(
                    text = "$modelName · $aspectRatioLabel · $dimensionsLabel",
                    style = MaterialTheme.typography.labelSmall,
                    color = CosmicColors.TextTertiary
                )
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            CosmicButton(
                text = "Save",
                onClick = onSave,
                enabled = hasRenderableResult,
                variant = CosmicButtonVariant.SECONDARY,
                leadingIcon = CosmicIcons.Download,
                modifier = Modifier.weight(1f)
            )
            CosmicButton(
                text = "Edit",
                onClick = onEdit,
                enabled = hasRenderableResult,
                variant = CosmicButtonVariant.SECONDARY,
                leadingIcon = CosmicIcons.Edit,
                modifier = Modifier.weight(1f)
            )
            CosmicButton(
                text = "Retry",
                onClick = onRegenerate,
                variant = CosmicButtonVariant.PRIMARY,
                leadingIcon = CosmicIcons.Refresh,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
fun VideoResultCard(
    modelName: String,
    durationLabel: String,
    resolutionLabel: String,
    statusMessage: String,
    hasRenderableVideo: Boolean,
    onPlay: () -> Unit,
    onExport: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    CosmicCard(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(190.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(CosmicColors.DeepNavy)
                .border(1.dp, CosmicColors.Border, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(16.dp)
            ) {
                Icon(
                    imageVector = CosmicIcons.Video,
                    contentDescription = "Video workspace preview",
                    tint = if (hasRenderableVideo) CosmicColors.VioletAccent else CosmicColors.TextSecondary,
                    modifier = Modifier.size(34.dp)
                )
                Text(
                    text = statusMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = CosmicColors.TextSecondary
                )
                Text(
                    text = "$modelName · $durationLabel · $resolutionLabel",
                    style = MaterialTheme.typography.labelSmall,
                    color = CosmicColors.TextTertiary
                )
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            CosmicButton(
                text = "Play",
                onClick = onPlay,
                enabled = hasRenderableVideo,
                variant = CosmicButtonVariant.SECONDARY,
                leadingIcon = CosmicIcons.Play,
                modifier = Modifier.weight(1f)
            )
            CosmicButton(
                text = "Export",
                onClick = onExport,
                enabled = hasRenderableVideo,
                variant = CosmicButtonVariant.SECONDARY,
                leadingIcon = CosmicIcons.Download,
                modifier = Modifier.weight(1f)
            )
            CosmicButton(
                text = "Retry",
                onClick = onRetry,
                variant = CosmicButtonVariant.PRIMARY,
                leadingIcon = CosmicIcons.Refresh,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    description: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    CosmicCard(modifier = modifier.fillMaxWidth(), contentPadding = PaddingValues(24.dp)) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(CosmicColors.ElectricBlueDim.copy(alpha = 0.45f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = CosmicColors.CyanHighlight,
                    modifier = Modifier.size(24.dp)
                )
            }
            Text(title, style = MaterialTheme.typography.titleMedium, color = CosmicColors.TextPrimary)
            Text(description, style = MaterialTheme.typography.bodyMedium, color = CosmicColors.TextSecondary)
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(4.dp))
                CosmicButton(text = actionLabel, onClick = onAction)
            }
        }
    }
}

@Composable
fun ErrorState(
    title: String,
    message: String,
    retryLabel: String? = null,
    onRetry: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    CosmicCard(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(16.dp)
    ) {
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = CosmicIcons.Warning,
                contentDescription = "Error",
                tint = CosmicColors.Error,
                modifier = Modifier.size(22.dp)
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = CosmicColors.Error)
                Text(message, style = MaterialTheme.typography.bodyMedium, color = CosmicColors.TextPrimary)
                if (retryLabel != null && onRetry != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    CosmicButton(
                        text = retryLabel,
                        onClick = onRetry,
                        variant = CosmicButtonVariant.SECONDARY
                    )
                }
            }
        }
    }
}

@Composable
fun LoadingState(
    message: String,
    modifier: Modifier = Modifier
) {
    CosmicCard(modifier = modifier.fillMaxWidth(), contentPadding = PaddingValues(20.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(24.dp),
                strokeWidth = 2.5.dp,
                color = CosmicColors.CyanHighlight
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyLarge,
                color = CosmicColors.TextPrimary
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConfirmationSheet(
    title: String,
    message: String,
    confirmLabel: String,
    cancelLabel: String = "Cancel",
    isDestructive: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = CosmicColors.DeepNavy,
        contentColor = CosmicColors.TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = CosmicColors.TextPrimary)
            Text(message, style = MaterialTheme.typography.bodyMedium, color = CosmicColors.TextSecondary)
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                CosmicButton(
                    text = cancelLabel,
                    onClick = onDismiss,
                    variant = CosmicButtonVariant.SECONDARY,
                    modifier = Modifier.weight(1f)
                )
                CosmicButton(
                    text = confirmLabel,
                    onClick = onConfirm,
                    variant = if (isDestructive) CosmicButtonVariant.DANGER else CosmicButtonVariant.PRIMARY,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}
