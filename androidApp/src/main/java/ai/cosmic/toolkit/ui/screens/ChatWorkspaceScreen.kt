package ai.cosmic.toolkit.ui.screens

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ai.cosmic.toolkit.data.ChatAttachment
import ai.cosmic.toolkit.data.MessageEntity
import ai.cosmic.toolkit.data.SessionEntity
import ai.cosmic.toolkit.provider.ModelProfile
import ai.cosmic.toolkit.provider.ProviderConnectionState
import ai.cosmic.toolkit.provider.ProviderConnectionStatus
import ai.cosmic.toolkit.ui.components.AgentStatusIndicator
import ai.cosmic.toolkit.ui.components.ConfirmationSheet
import ai.cosmic.toolkit.ui.components.CosmicBadge
import ai.cosmic.toolkit.ui.components.CosmicCard
import ai.cosmic.toolkit.ui.components.CosmicIconButton
import ai.cosmic.toolkit.ui.components.CosmicTextField
import ai.cosmic.toolkit.ui.components.CosmicTopBar
import ai.cosmic.toolkit.ui.components.EmptyState
import ai.cosmic.toolkit.ui.icons.CosmicIcons
import ai.cosmic.toolkit.ui.theme.CosmicColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChatWorkspaceScreen(
    session: SessionEntity?,
    messages: List<MessageEntity>,
    providers: List<ProviderConnectionState>,
    models: List<ModelProfile>,
    defaultModelId: String,
    initialMode: String,
    isGenerating: Boolean,
    attachments: List<ChatAttachment>,
    onBack: () -> Unit,
    onAddAttachment: (ChatAttachment) -> Unit,
    onRemoveAttachment: (String) -> Unit,
    onSendMessage: (prompt: String, providerId: String, modelId: String, mode: String) -> Unit,
    onStopGeneration: () -> Unit,
    onDeleteSession: () -> Unit,
    onShowToast: (String) -> Unit
) {
    val context = LocalContext.current
    val listState = rememberLazyListState()
    var prompt by remember { mutableStateOf("") }
    var selectedProviderId by remember { mutableStateOf("auto") }
    var selectedModelId by remember(defaultModelId) { mutableStateOf(defaultModelId) }
    var selectedMode by remember(initialMode) { mutableStateOf(initialMode) }
    var showModelMenu by remember { mutableStateOf(false) }
    var showModeMenu by remember { mutableStateOf(false) }
    var showDeleteSheet by remember { mutableStateOf(false) }

    val activeOpenAi = providers.firstOrNull { it.entry.id == "openai" }
    val agentHealthy = activeOpenAi?.status == ProviderConnectionStatus.CONNECTED_VALIDATED ||
        activeOpenAi?.hasStoredCredential == true

    val filePickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        uris.forEach { uri ->
            onAddAttachment(resolveAttachment(context, uri))
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CosmicColors.Background)
            .imePadding()
    ) {
        CosmicTopBar(
            title = session?.name ?: "Session",
            subtitle = "${if (selectedProviderId == "auto") "Auto · OpenAI" else selectedProviderId} · $selectedModelId",
            onBack = onBack,
            actions = {
                AgentStatusIndicator(
                    label = if (isGenerating) "RUNNING" else if (agentHealthy) "READY" else "UNLINKED",
                    isActive = isGenerating,
                    isHealthy = agentHealthy
                )
                CosmicIconButton(
                    icon = CosmicIcons.Delete,
                    contentDescription = "Delete session",
                    onClick = { showDeleteSheet = true }
                )
            }
        )

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (messages.isEmpty()) {
                item {
                    EmptyState(
                        icon = CosmicIcons.CosmicOrbit,
                        title = "Ready when you are",
                        description = "Ask a question, draft documents, or write code. Supported media attachments and image/video endpoints surface clear capability status."
                    )
                }
            } else {
                items(messages, key = { it.id }) { message ->
                    ChatBubble(
                        message = message,
                        onCopied = { onShowToast("Code copied to clipboard") }
                    )
                }
            }
        }

        // Composer
        Surface(
            color = CosmicColors.DeepNavy,
            border = BorderStroke(1.dp, CosmicColors.Border),
            shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (attachments.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        attachments.forEach { item ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = CosmicColors.Surface,
                                border = BorderStroke(1.dp, CosmicColors.BorderFocused.copy(alpha = 0.5f))
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                ) {
                                    Text(
                                        text = item.displayName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CosmicColors.CyanHighlight,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Icon(
                                        imageVector = CosmicIcons.Close,
                                        contentDescription = "Remove ${item.displayName}",
                                        tint = CosmicColors.TextSecondary,
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clickable { onRemoveAttachment(item.id) }
                                    )
                                }
                            }
                        }
                    }
                }

                // Selector row: Model + Mode
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box {
                        SelectorPill(
                            label = "Model: $selectedModelId",
                            onClick = { showModelMenu = true }
                        )
                        DropdownMenu(
                            expanded = showModelMenu,
                            onDismissRequest = { showModelMenu = false }
                        ) {
                            models.forEach { model ->
                                DropdownMenuItem(
                                    text = {
                                        Text("${model.displayName} (${if (model.requestAdapterAvailable) "Live" else "Registry"})")
                                    },
                                    onClick = {
                                        selectedModelId = model.modelId
                                        selectedProviderId = if (model.providerId == "openai") "openai" else model.providerId
                                        showModelMenu = false
                                    }
                                )
                            }
                        }
                    }

                    Box {
                        SelectorPill(
                            label = "Mode: $selectedMode",
                            onClick = { showModeMenu = true }
                        )
                        DropdownMenu(
                            expanded = showModeMenu,
                            onDismissRequest = { showModeMenu = false }
                        ) {
                            listOf("Auto", "Chat", "Code", "Research").forEach { mode ->
                                DropdownMenuItem(
                                    text = { Text(mode) },
                                    onClick = {
                                        selectedMode = mode
                                        showModeMenu = false
                                    }
                                )
                            }
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    CosmicIconButton(
                        icon = CosmicIcons.Attach,
                        contentDescription = "Attach file, image, video, audio, or document",
                        onClick = {
                            filePickerLauncher.launch(
                                arrayOf("image/*", "video/*", "audio/*", "application/pdf", "text/*", "*/*")
                            )
                        }
                    )
                    CosmicTextField(
                        value = prompt,
                        onValueChange = { prompt = it },
                        placeholder = "Message COSMIC Agent…",
                        singleLine = false,
                        minLines = 1,
                        maxLines = 5,
                        modifier = Modifier.weight(1f)
                    )
                    if (isGenerating) {
                        CosmicIconButton(
                            icon = CosmicIcons.Stop,
                            contentDescription = "Stop generation",
                            tint = Color.White,
                            containerColor = CosmicColors.Error,
                            onClick = onStopGeneration
                        )
                    } else {
                        CosmicIconButton(
                            icon = CosmicIcons.Send,
                            contentDescription = "Send message",
                            tint = Color.White,
                            containerColor = if (prompt.isNotBlank()) CosmicColors.ElectricBlue else CosmicColors.CharcoalCard,
                            enabled = prompt.isNotBlank(),
                            onClick = {
                                val text = prompt
                                prompt = ""
                                onSendMessage(text, selectedProviderId, selectedModelId, selectedMode)
                            }
                        )
                    }
                }
            }
        }
    }

    if (showDeleteSheet) {
        ConfirmationSheet(
            title = "Delete Session?",
            message = "This removes '${session?.name ?: "Session"}' and all persisted messages from this device.",
            confirmLabel = "Delete",
            isDestructive = true,
            onConfirm = {
                showDeleteSheet = false
                onDeleteSession()
            },
            onDismiss = { showDeleteSheet = false }
        )
    }
}

@Composable
private fun SelectorPill(
    label: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = CosmicColors.Surface,
        border = BorderStroke(1.dp, CosmicColors.Border)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = CosmicColors.CyanHighlight,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
        )
    }
}

@Composable
private fun ChatBubble(
    message: MessageEntity,
    onCopied: () -> Unit
) {
    val isUser = message.role == "user"
    val alignment = if (isUser) Alignment.End else Alignment.Start
    val bubbleBg = when {
        message.error -> CosmicColors.ErrorSoft
        isUser -> CosmicColors.ElectricBlueDim
        else -> CosmicColors.CharcoalCard
    }
    val bubbleBorder = when {
        message.error -> CosmicColors.Error.copy(alpha = 0.6f)
        isUser -> CosmicColors.ElectricBlue.copy(alpha = 0.6f)
        else -> CosmicColors.Border
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = alignment
    ) {
        Surface(
            color = bubbleBg,
            border = BorderStroke(1.dp, bubbleBorder),
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = if (isUser) 16.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 16.dp
            ),
            modifier = Modifier.widthIn(max = 340.dp)
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!isUser) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CosmicBadge(
                            text = "${message.providerId ?: "AGENT"}${message.modelId?.let { " · $it" } ?: ""}",
                            color = if (message.error) CosmicColors.Error else CosmicColors.CyanHighlight
                        )
                    }
                }
                MessageContentWithCodeBlocks(
                    content = message.content,
                    onCopied = onCopied
                )
            }
        }
    }
}

private sealed interface MessageSegment {
    data class Plain(val text: String) : MessageSegment
    data class Code(val language: String, val code: String) : MessageSegment
}

@Composable
private fun MessageContentWithCodeBlocks(
    content: String,
    onCopied: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val segments = remember(content) { parseMessageSegments(content) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        segments.forEach { segment ->
            when (segment) {
                is MessageSegment.Plain -> {
                    SelectionContainer {
                        Text(
                            text = segment.text,
                            style = MaterialTheme.typography.bodyLarge,
                            color = CosmicColors.TextPrimary
                        )
                    }
                }

                is MessageSegment.Code -> {
                    CosmicCard(
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(CosmicColors.DeepNavy)
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = segment.language.ifBlank { "code" }.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = CosmicColors.CyanHighlight
                            )
                            Text(
                                text = "COPY",
                                style = MaterialTheme.typography.labelSmall,
                                color = CosmicColors.ElectricBlue,
                                modifier = Modifier.clickable {
                                    clipboard.setText(AnnotatedString(segment.code))
                                    onCopied()
                                }
                            )
                        }
                        HorizontalDivider(color = CosmicColors.Border)
                        SelectionContainer {
                            Text(
                                text = segment.code,
                                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                                color = CosmicColors.TextPrimary,
                                modifier = Modifier
                                    .horizontalScroll(rememberScrollState())
                                    .padding(12.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun parseMessageSegments(raw: String): List<MessageSegment> {
    val regex = Regex("```([a-zA-Z0-9_+-]*)\n([\\s\\S]*?)```")
    val segments = mutableListOf<MessageSegment>()
    var cursor = 0
    for (match in regex.findAll(raw)) {
        if (match.range.first > cursor) {
            val plain = raw.substring(cursor, match.range.first).trim()
            if (plain.isNotEmpty()) segments.add(MessageSegment.Plain(plain))
        }
        val lang = match.groupValues[1]
        val code = match.groupValues[2].trimEnd()
        segments.add(MessageSegment.Code(lang, code))
        cursor = match.range.last + 1
    }
    if (cursor < raw.length) {
        val tail = raw.substring(cursor).trim()
        if (tail.isNotEmpty()) segments.add(MessageSegment.Plain(tail))
    }
    return if (segments.isEmpty()) listOf(MessageSegment.Plain(raw)) else segments
}

private fun resolveAttachment(context: Context, uri: Uri): ChatAttachment {
    var name = uri.lastPathSegment ?: "attachment"
    var size: Long? = null
    runCatching {
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
            if (cursor.moveToFirst()) {
                if (nameIdx >= 0) name = cursor.getString(nameIdx) ?: name
                if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) size = cursor.getLong(sizeIdx)
            }
        }
    }
    val mime = context.contentResolver.getType(uri) ?: "application/octet-stream"
    return ChatAttachment(
        displayName = name,
        mimeType = mime,
        sizeBytes = size,
        uriString = uri.toString()
    )
}
