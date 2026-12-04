package ai.cosmic.toolkit.ui.screens

import android.content.Context
import android.Manifest
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ai.cosmic.toolkit.permissions.AndroidPermissionSnapshot
import ai.cosmic.toolkit.provider.ModelCapability
import ai.cosmic.toolkit.provider.ProviderRegistry
import ai.cosmic.toolkit.ui.components.CosmicCard
import ai.cosmic.toolkit.ui.components.CosmicTopBar
import ai.cosmic.toolkit.ui.navigation.SettingsSection
import ai.cosmic.toolkit.ui.state.DashboardUiState
import ai.cosmic.toolkit.ui.theme.CosmicColors
import java.io.File

@Composable
fun SettingsHubScreen(
    state: DashboardUiState, onBack: () -> Unit,
    onSection: (SettingsSection) -> Unit, onProviders: () -> Unit, onModels: () -> Unit
) {
    Column(Modifier.fillMaxSize().background(CosmicColors.Background)) {
        CosmicTopBar("Settings", "Manage your COSMIC workspace", onBack)
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            items(SettingsSection.entries, key = { it.name }) { section ->
                CosmicCard(modifier = Modifier.fillMaxWidth(), onClick = {
                    when (section) {
                        SettingsSection.PROVIDERS -> onProviders()
                        SettingsSection.MODELS -> onModels()
                        else -> onSection(section)
                    }
                }) {
                    Text(section.title, fontWeight = FontWeight.SemiBold, color = CosmicColors.TextPrimary)
                    Text(section.subtitle, color = CosmicColors.TextSecondary, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                    when (section) {
                        SettingsSection.PROVIDERS -> Text("${state.connectedProviderCount} validated · ${state.configuredProviderCount} keys", color = CosmicColors.CyanHighlight, fontSize = 11.sp, modifier = Modifier.padding(top = 7.dp))
                        SettingsSection.WORKSPACE -> Text("${state.environment.replaceFirstChar { it.uppercase() }} execution", color = CosmicColors.CyanHighlight, fontSize = 11.sp, modifier = Modifier.padding(top = 7.dp))
                        else -> Unit
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsHubScreen(
    dashboardState: DashboardUiState,
    onSelectSection: (SettingsSection) -> Unit,
    onOpenProviders: () -> Unit,
    onOpenModels: () -> Unit
) = SettingsHubScreen(
    state = dashboardState,
    onBack = {},
    onSection = onSelectSection,
    onProviders = onOpenProviders,
    onModels = onOpenModels
)

@Composable
fun SettingsDetailScreen(
    section: SettingsSection, state: DashboardUiState,
    onBack: () -> Unit, onProviders: () -> Unit, onModels: () -> Unit,
    onEnvironment: (String) -> Unit, onRemoteTest: (String, String) -> Unit,
    remoteUrl: String, remoteStatus: String?, permissions: AndroidPermissionSnapshot?,
    onPickFolder: () -> Unit, onRequestNotifications: () -> Unit,
    onLaunchSystemSettings: () -> Unit, onImportFile: () -> Unit,
    onClearCredentials: () -> Unit
) {
    val context = LocalContext.current
    var url by remember(remoteUrl) { mutableStateOf(remoteUrl) }
    var agentToken by remember { mutableStateOf("") }
    var confirmClear by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().background(CosmicColors.Background)) {
        CosmicTopBar(section.title, section.subtitle, onBack)
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            when (section) {
                SettingsSection.GENERAL -> {
                    item { InfoCard("Local-first storage", "Sessions and messages use the app's private Room database. The browser prototype remains a separate development surface.") }
                    item { InfoCard("Theme", "COSMIC dark theme is active. Appearance preferences are not currently configurable.") }
                }
                SettingsSection.AGENT -> {
                    item { InfoCard("Agent mode", "Automatic routing is selected. Each provider and tool is checked against its implemented capability before use.") }
                    item { InfoCard("Safety", "Provider prompts are sent only after you submit them in Remote mode. Generated shell commands are never run by this Android app.") }
                    item { InfoCard("Background operations", "Background generation and foreground task services are not connected yet. Current provider requests run while the chat screen is active.") }
                }
                SettingsSection.PROVIDERS -> item { InfoCard("Provider adapters", "Use the provider directory to add keys. OpenAI is the only provider with a working direct chat adapter in this build.", onProviders) }
                SettingsSection.MODELS -> item { InfoCard("Model registry", "Profiles separate native model features from tools and execution engines. Select which verified request model is the default.", onModels) }
                SettingsSection.TOOLS -> {
                    item { InfoCard("Connected tools", "No image, video, research, or code-execution tool backend is connected.") }
                    items(ProviderRegistry.tools) { tool ->
                        InfoCard(tool.displayName, "${tool.engineName} · ${if (tool.connectedInCurrentBuild) "Connected" else "Not connected"}\n${tool.description}")
                    }
                }
                SettingsSection.PERMISSIONS -> {
                    item {
                        InfoCard("Notifications", if (permissions?.notificationsGranted == true) "Granted by Android." else "Not granted. This permission is optional until background notifications are available.")
                        Button(onClick = onRequestNotifications, modifier = Modifier.fillMaxWidth()) { Text(if (permissions?.notificationsGranted == true) "Notification Settings" else "Enable Notifications") }
                        TextButton(onClick = onLaunchSystemSettings) { Text("Open app settings") }
                    }
                    item {
                        InfoCard("Files", if (permissions?.persistedWorkspaceFolderUri != null) "Selected folder access is persisted by Android." else "No broad storage permission is requested. Use Android's system picker to select a folder or file.")
                        Button(onClick = onPickFolder, modifier = Modifier.fillMaxWidth()) { Text("Select workspace folder") }
                    }
                }
                SettingsSection.WORKSPACE -> {
                    item { InfoCard("Execution Environment", "Device runs local workspace operations. No local model runtime is installed in this build. Remote sends prompts to a provider or configured server.") }
                    item { Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(onClick = { onEnvironment("device") }, modifier = Modifier.weight(1f)) { Text(if (state.environment == "device") "✓ Device" else "Device") }
                        Button(onClick = { onEnvironment("remote") }, modifier = Modifier.weight(1f)) { Text(if (state.environment == "remote") "✓ Remote" else "Remote") }
                    } }
                    item { OutlinedTextField(url, { url = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Remote agent server URL") }, singleLine = true) }
                    item { OutlinedTextField(agentToken, { agentToken = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Remote agent access token (optional on localhost)") }, singleLine = true, visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation()) }
                    item { Button(onClick = { onRemoteTest(url, agentToken) }, modifier = Modifier.fillMaxWidth()) { Text("Test agent connection") } }
                    remoteStatus?.let { status -> item { Text(status, color = CosmicColors.TextSecondary) } }
                }
                SettingsSection.STORAGE -> {
                    item { InfoCard("App workspace", "Imported files are copied into app-private storage. Select a file to import it.") }
                    item { Button(onClick = onImportFile, modifier = Modifier.fillMaxWidth()) { Text("Import a file") } }
                }
                SettingsSection.SECURITY -> {
                    item { InfoCard("Provider credentials", "API keys are encrypted with a non-exportable Android Keystore AES-GCM key. OAuth is not configured. Clear saved credentials from this device.") }
                    item { Button(onClick = { confirmClear = true }, modifier = Modifier.fillMaxWidth()) { Text("Clear all saved keys") } }
                }
                SettingsSection.ABOUT -> {
                    item { InfoCard("COSMIC AI Toolkit", "Android app 0.1.0 · Kotlin + Jetpack Compose + Room\nAI provider requests use direct HTTPS from the device. Rust/JNI and Python agent bridge are integration boundaries under development.") }
                    item { InfoCard("Integrations", "The connected browser prototype remains under apps/web and apps/api. It is not required by the native Android application.") }
                }
            }
        }
    }
    if (confirmClear) AlertDialog(onDismissRequest = { confirmClear = false },
        title = { Text("Remove all provider keys?") },
        text = { Text("Encrypted provider credentials will be deleted from this device.") },
        confirmButton = { TextButton(onClick = { onClearCredentials(); confirmClear = false }) { Text("Remove keys") } },
        dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel") } })
}

@Composable
fun SettingsDetailScreen(
    section: SettingsSection,
    dashboardState: DashboardUiState,
    tools: List<ai.cosmic.toolkit.provider.ToolProfile>,
    remoteUrl: String,
    remoteStatus: String?,
    onBack: () -> Unit,
    onSetEnvironment: (String) -> Unit,
    onTestRemote: (String, String) -> Unit,
    onToggleAutoModel: (Boolean) -> Unit,
    onResetOnboarding: () -> Unit,
    onClearAllCredentials: () -> Unit,
    onShowToast: (String) -> Unit
) {
    val context = LocalContext.current
    val permission = remember { mutableStateOf(ai.cosmic.toolkit.permissions.PermissionInspector.inspect(context)) }
    val notificationPicker = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        permission.value = ai.cosmic.toolkit.permissions.PermissionInspector.inspect(context)
    }
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri: Uri? ->
        if (uri != null) ai.cosmic.toolkit.permissions.PermissionInspector.persistTreeAccess(context, uri)
        permission.value = ai.cosmic.toolkit.permissions.PermissionInspector.inspect(context)
    }
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                val name = uri.lastPathSegment?.substringAfterLast('/')?.replace(Regex("[^A-Za-z0-9._-]"), "_")?.take(100) ?: "import.bin"
                val directory = File(context.filesDir, "workspace/imports").apply { mkdirs() }
                val output = File(directory, "${System.currentTimeMillis()}_$name")
                context.contentResolver.openInputStream(uri).use { input ->
                    requireNotNull(input) { "Could not open selected file." }
                    output.outputStream().buffered().use { out ->
                        val buffer = ByteArray(32 * 1024)
                        var total = 0L
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            total += count
                            require(total <= 20L * 1024 * 1024) { "File exceeds 20 MiB import limit." }
                            out.write(buffer, 0, count)
                        }
                    }
                }
                output.name
            }.onSuccess { onShowToast("Imported $it to app-private workspace.") }
                .onFailure { onShowToast("Import failed: ${it.message}") }
        }
    }
    val currentPermissions = permission.value
    SettingsDetailScreen(
        section = section,
        state = dashboardState,
        onBack = onBack,
        onProviders = { onShowToast("Open Settings → Providers to manage provider connections.") },
        onModels = { onShowToast("Open Models to choose a default model.") },
        onEnvironment = onSetEnvironment,
        onRemoteTest = onTestRemote,
        remoteUrl = remoteUrl,
        remoteStatus = remoteStatus,
        permissions = currentPermissions,
        onPickFolder = { folderPicker.launch(null) },
        onRequestNotifications = {
            if (Build.VERSION.SDK_INT >= 33) notificationPicker.launch(Manifest.permission.POST_NOTIFICATIONS)
            else ai.cosmic.toolkit.permissions.PermissionInspector.openAppSettings(context)
        },
        onLaunchSystemSettings = { ai.cosmic.toolkit.permissions.PermissionInspector.openAppSettings(context) },
        onImportFile = { filePicker.launch(arrayOf("*/*")) },
        onClearCredentials = onClearAllCredentials
    )
    if (section == SettingsSection.AGENT) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = {},
            title = { Text("Agent selection") },
            text = { Row { Text("Automatic routing", modifier = Modifier.weight(1f)); Switch(dashboardState.autoModelSelection, onToggleAutoModel) } },
            confirmButton = { TextButton(onClick = onBack) { Text("Done") } }
        )
    }
    if (section == SettingsSection.GENERAL) {
        TextButton(onClick = onResetOnboarding) { Text("Run first-launch setup again") }
    }
    if (section == SettingsSection.TOOLS) {
        tools.forEach { tool -> Text("${tool.displayName}: ${if (tool.connectedInCurrentBuild) "connected" else "not connected"}") }
    }
}

@Composable
private fun InfoCard(title: String, description: String, onClick: (() -> Unit)? = null) {
    CosmicCard(modifier = Modifier.fillMaxWidth(), onClick = onClick) {
        Text(title, fontWeight = FontWeight.SemiBold, color = CosmicColors.TextPrimary)
        Text(description, color = CosmicColors.TextSecondary, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
    }
}

@Composable
fun MediaWorkspaceScreen(
    title: String, kind: String, models: List<ai.cosmic.toolkit.provider.ModelProfile>,
    isBusy: Boolean, status: String, error: String?, onBack: () -> Unit,
    onGenerate: (String, String) -> Unit
) {
    var prompt by remember { mutableStateOf("") }
    val capability = if (kind == "image") ModelCapability.IMAGE else ModelCapability.VIDEO
    val target = models.firstOrNull { capability in it.capabilities }
    Column(Modifier.fillMaxSize().background(CosmicColors.Background)) {
        CosmicTopBar(title, "Agent-routed creative workspace", onBack)
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item { OutlinedTextField(prompt, { prompt = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Prompt") }, minLines = 3) }
            item { InfoCard("Generation engine", if (target == null) "No model advertises $kind capability in the current registry." else "${target.displayName} has a directory profile, but no $kind request adapter or engine is connected.") }
            item { InfoCard("Execution status", if (error != null) "$status\n$error" else status) }
            item { Button(onClick = { if (target != null) onGenerate(prompt, target.modelId) }, enabled = !isBusy && prompt.isNotBlank() && target != null, modifier = Modifier.fillMaxWidth()) { Text(if (isBusy) "Checking engine…" else "Generate") } }
            if (error != null) item { TextButton(onClick = { if (target != null) onGenerate(prompt, target.modelId) }) { Text("Retry engine check") } }
            item { Text("The workspace displays only engine-supported generation options. No synthetic preview or fake output is created.", color = CosmicColors.TextSecondary, style = MaterialTheme.typography.bodySmall) }
        }
    }
}
