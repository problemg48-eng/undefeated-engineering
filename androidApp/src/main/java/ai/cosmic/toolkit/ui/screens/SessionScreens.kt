package ai.cosmic.toolkit.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.weight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ai.cosmic.toolkit.data.ChatAttachment
import ai.cosmic.toolkit.data.MessageEntity
import ai.cosmic.toolkit.data.SessionEntity
import ai.cosmic.toolkit.provider.ProviderRegistry
import ai.cosmic.toolkit.ui.components.CosmicButton
import ai.cosmic.toolkit.ui.components.CosmicButtonVariant
import ai.cosmic.toolkit.ui.components.CosmicCard
import ai.cosmic.toolkit.ui.components.CosmicTopBar
import ai.cosmic.toolkit.ui.theme.CosmicColors

@Composable
fun NewSessionDialog(
    seed: String,
    folders: List<String>,
    onDismiss: () -> Unit,
    onCreate: (String, String) -> Unit
) {
    var name by remember(seed) { mutableStateOf(seed) }
    var folder by remember { mutableStateOf("My Projects") }
    var folderMenu by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CosmicColors.Surface,
        title = { Text("New Session", color = CosmicColors.TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Create a persistent workspace for this task.", color = CosmicColors.TextSecondary)
                OutlinedTextField(name, { name = it; error = null }, label = { Text("Session name") }, singleLine = true)
                Box {
                    OutlinedTextField(folder, { folder = it }, label = { Text("Folder") }, singleLine = true,
                        trailingIcon = { TextButton(onClick = { folderMenu = true }) { Text("⌄") } })
                    DropdownMenu(expanded = folderMenu, onDismissRequest = { folderMenu = false }) {
                        (folders + "Create new folder…").distinct().forEach { option ->
                            DropdownMenuItem(text = { Text(option) }, onClick = {
                                folderMenu = false
                                if (option == "Create new folder…") folder = ""
                                else folder = option
                            })
                        }
                    }
                }
                if (folder.isEmpty()) OutlinedTextField(folder, { folder = it }, label = { Text("New folder name") }, singleLine = true)
                error?.let { Text(it, color = CosmicColors.Error) }
            }
        },
        confirmButton = { TextButton(onClick = { if (name.isBlank()) error = "Enter a session name." else if (folder.isBlank()) error = "Enter or choose a folder." else onCreate(name, folder) }) { Text("Create") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun SessionsScreen(
    sessions: List<SessionEntity>, searchInitiallyOpen: Boolean,
    onBack: () -> Unit, onNew: () -> Unit, onOpen: (String) -> Unit,
    onDelete: (String) -> Unit, onRename: (String, String, String) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var renameTarget by remember { mutableStateOf<SessionEntity?>(null) }
    var deleteTarget by remember { mutableStateOf<SessionEntity?>(null) }
    LaunchedEffect(searchInitiallyOpen) { if (!searchInitiallyOpen) query = "" }
    val filtered = sessions.filter { it.name.contains(query, true) || it.folder.contains(query, true) }
    Column(Modifier.fillMaxSize().background(CosmicColors.Background)) {
        CosmicTopBar("Sessions", "Persistent conversations and work", onBack,
            actions = { TextButton(onClick = onNew) { Text("＋ New") } })
        OutlinedTextField(query, { query = it }, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            label = { Text("Search sessions") }, singleLine = true)
        if (filtered.isEmpty()) {
            EmptySessions(onNew)
        } else LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(filtered, key = { it.id }) { session ->
                CosmicCard(modifier = Modifier.fillMaxWidth(), onClick = { onOpen(session.id) }) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(session.name, color = CosmicColors.TextPrimary, fontWeight = FontWeight.SemiBold)
                            Text("${session.folder} · ${java.text.DateFormat.getDateTimeInstance().format(java.util.Date(session.updatedAt))}", color = CosmicColors.TextSecondary, fontSize = 11.sp)
                        }
                        TextButton(onClick = { renameTarget = session }) { Text("Rename") }
                        TextButton(onClick = { deleteTarget = session }) { Text("Delete", color = CosmicColors.Error) }
                    }
                }
            }
        }
    }
    renameTarget?.let { item ->
        var name by remember(item.id) { mutableStateOf(item.name) }
        var folder by remember(item.id) { mutableStateOf(item.folder) }
        AlertDialog(onDismissRequest = { renameTarget = null }, containerColor = CosmicColors.Surface,
            title = { Text("Rename session") }, text = { Column {
                OutlinedTextField(name, { name = it }, label = { Text("Session name") })
                OutlinedTextField(folder, { folder = it }, label = { Text("Folder") })
            } }, confirmButton = { TextButton(onClick = { onRename(item.id, name, folder); renameTarget = null }) { Text("Save") } },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("Cancel") } })
    }
    deleteTarget?.let { item -> AlertDialog(onDismissRequest = { deleteTarget = null }, containerColor = CosmicColors.Surface,
        title = { Text("Delete session?") }, text = { Text("${item.name} and its conversation history will be removed from this device.") },
        confirmButton = { TextButton(onClick = { onDelete(item.id); deleteTarget = null }) { Text("Delete", color = CosmicColors.Error) } },
        dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Cancel") } }) }
}

@Composable
fun SessionsDirectoryScreen(
    sessions: List<SessionEntity>,
    onBack: (() -> Unit)?,
    onNewSession: () -> Unit,
    onOpenSession: (String) -> Unit,
    onRename: (String, String, String) -> Unit = { _, _, _ -> },
    onDelete: (String) -> Unit = {}
) {
    SessionsScreen(
        sessions = sessions,
        searchInitiallyOpen = true,
        onBack = onBack ?: {},
        onNew = onNewSession,
        onOpen = onOpenSession,
        onDelete = onDelete,
        onRename = onRename
    )
}

@Composable
fun NewSessionScreen(
    seedName: String,
    existingFolders: List<String>,
    onCancel: () -> Unit,
    onCreateFolder: (String) -> Unit,
    onCreateSession: (String, String) -> Unit
) {
    var name by remember(seedName) { mutableStateOf(seedName) }
    var folder by remember(existingFolders) { mutableStateOf(existingFolders.firstOrNull() ?: "My Projects") }
    var folderMenu by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize().background(CosmicColors.Background)) {
        CosmicTopBar("New Session", "Create a persistent workspace", onCancel)
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            OutlinedTextField(name, { name = it; error = null }, modifier = Modifier.fillMaxWidth(), label = { Text("Session name") }, singleLine = true)
            Box {
                OutlinedTextField(folder, {}, modifier = Modifier.fillMaxWidth(), label = { Text("Folder") }, readOnly = true,
                    trailingIcon = { TextButton(onClick = { folderMenu = true }) { Text("Choose") } })
                DropdownMenu(folderMenu, { folderMenu = false }) {
                    (existingFolders + "Create new folder…").distinct().forEach { candidate ->
                        DropdownMenuItem(text = { Text(candidate) }, onClick = {
                            folderMenu = false
                            if (candidate == "Create new folder…") folder = "" else folder = candidate
                        })
                    }
                }
            }
            if (folder.isEmpty()) OutlinedTextField(folder, { folder = it }, modifier = Modifier.fillMaxWidth(), label = { Text("New folder name") }, singleLine = true)
            error?.let { Text(it, color = CosmicColors.Error) }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TextButton(onClick = onCancel, modifier = Modifier.weight(1f)) { Text("Cancel") }
                Button(onClick = {
                    val cleanName = name.trim()
                    val cleanFolder = folder.trim()
                    if (cleanName.isEmpty()) error = "Enter a session name."
                    else if (cleanFolder.isEmpty()) error = "Choose or enter a folder."
                    else {
                        onCreateFolder(cleanFolder)
                        onCreateSession(cleanName, cleanFolder)
                    }
                }, modifier = Modifier.weight(1f)) { Text("Create Session") }
            }
        }
    }
}

@Composable
private fun EmptySessions(onNew: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text("No sessions yet", style = MaterialTheme.typography.headlineSmall, color = CosmicColors.TextPrimary)
        Text("Create a workspace to keep a task and its conversation together.", color = CosmicColors.TextSecondary, modifier = Modifier.padding(12.dp))
        CosmicButton("New Session", onNew)
    }
}

@Composable
fun ChatScreen(
    sessionId: String, mode: String, defaultModelId: String, isBusy: Boolean,
    messages: List<MessageEntity>, attachments: List<ChatAttachment>, onBack: () -> Unit,
    onSend: (String, String, String, String) -> Unit, onStop: () -> Unit,
    onAttach: () -> Unit, onRemoveAttachment: (String) -> Unit, onModels: () -> Unit
) {
    var prompt by remember { mutableStateOf("") }
    var selectedModel by remember { mutableStateOf(defaultModelId) }
    var selectedProvider by remember { mutableStateOf("auto") }
    var modeLabel by remember { mutableStateOf(mode) }
    var modelMenu by remember { mutableStateOf(false) }
    var providerMenu by remember { mutableStateOf(false) }
    var modeMenu by remember { mutableStateOf(false) }
    val keyboard = LocalSoftwareKeyboardController.current
    val models = ProviderRegistry.models.filter { it.requestAdapterAvailable && it.providerId == "openai" }
    Column(Modifier.fillMaxSize().background(CosmicColors.Background)) {
        CosmicTopBar("COSMIC Agent", "Session ${sessionId.take(8)}", onBack, actions = {
            TextButton(onClick = onModels) { Text("Models") }
        })
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            Box {
                TextButton(onClick = { providerMenu = true }) { Text(if (selectedProvider == "auto") "Provider · Auto⌄" else "OpenAI⌄") }
                DropdownMenu(providerMenu, { providerMenu = false }) {
                    DropdownMenuItem(text = { Text("Automatic") }, onClick = { selectedProvider = "auto"; providerMenu = false })
                    ProviderRegistry.providers.forEach { entry -> DropdownMenuItem(
                        text = { Text("${entry.displayName}${if (entry.adapterImplemented) "" else " · unavailable"}") },
                        onClick = { selectedProvider = entry.id; providerMenu = false }) }
                }
            }
            Box {
                TextButton(onClick = { modelMenu = true }) { Text("${selectedModel}⌄") }
                DropdownMenu(modelMenu, { modelMenu = false }) {
                    models.forEach { item -> DropdownMenuItem(text = { Text(item.displayName) }, onClick = { selectedModel = item.modelId; modelMenu = false }) }
                }
            }
            Box {
                TextButton(onClick = { modeMenu = true }) { Text("$modeLabel⌄") }
                DropdownMenu(modeMenu, { modeMenu = false }) {
                    listOf("Auto", "Creative", "Code", "Research").forEach { item -> DropdownMenuItem(text = { Text(item) }, onClick = { modeLabel = item; modeMenu = false }) }
                }
            }
        }
        if (messages.isEmpty()) {
            Column(Modifier.weight(1f).fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Text("What can I help you with?", style = MaterialTheme.typography.headlineSmall, color = CosmicColors.TextPrimary)
                Text("Text and coding requests use connected providers. Creative output needs a compatible generation engine.", color = CosmicColors.TextSecondary, modifier = Modifier.padding(top = 10.dp))
            }
        } else LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(messages, key = { it.id }) { message ->
                val user = message.role == "user"
                Surface(color = if (user) CosmicColors.ElectricBlueDim else CosmicColors.CharcoalCard,
                    shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(13.dp)) {
                        Text(if (user) "YOU" else "${message.providerId ?: "AGENT"}${message.modelId?.let { " · $it" } ?: ""}",
                            style = MaterialTheme.typography.labelSmall, color = if (message.error) CosmicColors.Error else CosmicColors.CyanHighlight)
                        Text(message.content, modifier = Modifier.padding(top = 5.dp), color = if (message.error) CosmicColors.Error else CosmicColors.TextPrimary)
                    }
                }
            }
        }
        if (attachments.isNotEmpty()) Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            attachments.forEach { a -> TextButton(onClick = { onRemoveAttachment(a.id) }) { Text("${a.displayName} ×", maxLines = 1) } }
        }
        Surface(color = CosmicColors.Surface, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(10.dp)) {
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = onAttach) { Text("＋") }
                    OutlinedTextField(value = prompt, onValueChange = { prompt = it }, modifier = Modifier.weight(1f),
                        placeholder = { Text("Message your agent…") }, maxLines = 5,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { if (!isBusy && prompt.isNotBlank()) { onSend(prompt, selectedProvider, selectedModel, modeLabel); prompt = ""; keyboard?.hide() } }))
                    if (isBusy) TextButton(onClick = onStop) { Text("Stop", color = CosmicColors.Error) }
                    else Button(onClick = { if (prompt.isNotBlank()) { onSend(prompt, selectedProvider, selectedModel, modeLabel); prompt = ""; keyboard?.hide() } }) { Text("↑") }
                }
                Text("Provider requests send message text to the selected service. Attachments are selected locally but not uploaded by the current adapter.",
                    style = MaterialTheme.typography.labelSmall, color = CosmicColors.TextTertiary, modifier = Modifier.padding(start = 8.dp, top = 5.dp))
            }
        }
    }
}
