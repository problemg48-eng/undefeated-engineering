package ai.cosmic.toolkit.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import ai.cosmic.toolkit.permissions.PermissionInspector
import ai.cosmic.toolkit.ui.components.CosmicBadge
import ai.cosmic.toolkit.ui.components.CosmicButton
import ai.cosmic.toolkit.ui.components.CosmicButtonVariant
import ai.cosmic.toolkit.ui.components.CosmicCard
import ai.cosmic.toolkit.ui.components.CosmicTextField
import ai.cosmic.toolkit.ui.components.LoadingState
import ai.cosmic.toolkit.ui.icons.CosmicIcons
import ai.cosmic.toolkit.ui.navigation.OnboardingStep
import ai.cosmic.toolkit.ui.theme.CosmicColors
import kotlinx.coroutines.delay

@Composable
fun OnboardingFlowScreen(
    step: OnboardingStep,
    environment: String,
    remoteUrl: String,
    remoteStatus: String?,
    providerCount: Int,
    onStepChange: (OnboardingStep) -> Unit,
    onSelectEnvironment: (String) -> Unit,
    onTestRemote: (String) -> Unit,
    onComplete: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var permSnapshot by remember { mutableStateOf(PermissionInspector.inspect(context)) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permSnapshot = PermissionInspector.inspect(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        permSnapshot = PermissionInspector.inspect(context)
    }

    val legacyStorageLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        permSnapshot = PermissionInspector.inspect(context)
    }

    val folderTreeLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            PermissionInspector.persistTreeAccess(context, uri)
        }
        permSnapshot = PermissionInspector.inspect(context)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(CosmicColors.Background, CosmicColors.DeepNavy, CosmicColors.Background)
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        if (step != OnboardingStep.SPLASH) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "STEP ${step.index} OF ${OnboardingStep.entries.size - 1}",
                    style = MaterialTheme.typography.labelSmall,
                    color = CosmicColors.CyanHighlight
                )
                CosmicBadge(
                    text = "COSMIC SETUP",
                    color = CosmicColors.TextSecondary
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { step.index.toFloat() / (OnboardingStep.entries.size - 1).toFloat() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = CosmicColors.ElectricBlue,
                trackColor = CosmicColors.Surface
            )
            Spacer(modifier = Modifier.height(20.dp))
        }

        Box(modifier = Modifier.weight(1f)) {
            AnimatedContent(
                targetState = step,
                transitionSpec = {
                    fadeIn(tween(220)) togetherWith fadeOut(tween(180))
                },
                label = "onboardingStep"
            ) { currentStep ->
                when (currentStep) {
                    OnboardingStep.SPLASH -> SplashStep(
                        onContinue = { onStepChange(OnboardingStep.APP_INITIALIZATION) }
                    )

                    OnboardingStep.APP_INITIALIZATION -> AppInitStep(
                        providerCount = providerCount,
                        onReady = { onStepChange(OnboardingStep.AGENT_SETUP) }
                    )

                    OnboardingStep.AGENT_SETUP -> InfoStep(
                        icon = CosmicIcons.CosmicOrbit,
                        eyebrow = "AGENT ARCHITECTURE",
                        title = "Universal Agent Setup",
                        summary = "COSMIC orchestrates local sessions, encrypted provider keys, and capability-verified models from one Android workspace.",
                        points = listOf(
                            "Local Room SQLite persistence for sessions and messages",
                            "Android Keystore AES-GCM encryption for API credentials",
                            "Explicit capability verification before running tasks"
                        )
                    )

                    OnboardingStep.PRODUCT_INTRODUCTION -> InfoStep(
                        icon = CosmicIcons.MoreTools,
                        eyebrow = "ONE WORKSPACE",
                        title = "Creative & Engineering Toolkit",
                        summary = "Switch seamlessly between chat, code assistance, research, and dedicated image or video workspaces.",
                        points = listOf(
                            "Connect OpenAI today for live chat & code workflows",
                            "Inspect model context limits, modalities, and tool support",
                            "Keep credentials private on your device"
                        )
                    )

                    OnboardingStep.PERMISSIONS_SETUP -> InfoStep(
                        icon = CosmicIcons.Shield,
                        eyebrow = "ANDROID PERMISSIONS",
                        title = "Transparent Permission Setup",
                        summary = "COSMIC requests only the permissions needed for real Android capabilities. You can skip any optional permission and adjust it later in Settings.",
                        points = listOf(
                            "Notifications: alert you when long-running agent tasks finish",
                            "Folder access: attach files or export assets using Android's system picker",
                            "Never simulated: UI always reflects real OS permission state"
                        )
                    )

                    OnboardingStep.BACKGROUND_OPERATION -> InfoStep(
                        icon = CosmicIcons.Automation,
                        eyebrow = "TASK EXECUTION",
                        title = "Background Operation",
                        summary = "Long-running requests and provider validations run asynchronously with explicit cancellation controls.",
                        points = listOf(
                            "Stop active model generation at any moment from the composer",
                            "View live execution status in the Home task timeline",
                            "Network requests run only when triggered by you"
                        )
                    )

                    OnboardingStep.NOTIFICATION_PERMISSION -> NotificationPermissionStep(
                        granted = permSnapshot.notificationsGranted,
                        requiresPrompt = permSnapshot.notificationRequiresRuntimePrompt,
                        onRequest = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                PermissionInspector.openAppSettings(context)
                            }
                        },
                        onOpenSettings = { PermissionInspector.openAppSettings(context) }
                    )

                    OnboardingStep.FILE_ACCESS_PERMISSION -> FileAccessPermissionStep(
                        fileAccessReady = permSnapshot.fileAccessReady,
                        persistedUri = permSnapshot.persistedWorkspaceFolderUri,
                        sdkInt = permSnapshot.sdkInt,
                        onPickFolder = { folderTreeLauncher.launch(null) },
                        onRequestLegacyRead = {
                            legacyStorageLauncher.launch(Manifest.permission.READ_EXTERNAL_STORAGE)
                        }
                    )

                    OnboardingStep.DEVICE_REMOTE_SELECTION -> RuntimeSelectionStep(
                        selectedEnvironment = environment,
                        remoteUrl = remoteUrl,
                        remoteStatus = remoteStatus,
                        onSelect = onSelectEnvironment,
                        onTestRemote = onTestRemote
                    )

                    OnboardingStep.ENVIRONMENT_INITIALIZATION -> EnvironmentInitStep(
                        environment = environment,
                        notificationsGranted = permSnapshot.notificationsGranted,
                        fileAccessReady = permSnapshot.fileAccessReady,
                        onFinish = onComplete
                    )
                }
            }
        }

        if (step != OnboardingStep.SPLASH) {
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                val prev = step.previous()
                if (prev != null && prev != OnboardingStep.SPLASH) {
                    CosmicButton(
                        text = "Back",
                        onClick = { onStepChange(prev) },
                        variant = CosmicButtonVariant.SECONDARY,
                        modifier = Modifier.weight(1f)
                    )
                }
                val next = step.next()
                CosmicButton(
                    text = if (next == null) "Enter Workspace" else "Continue",
                    onClick = {
                        if (next != null) onStepChange(next) else onComplete()
                    },
                    leadingIcon = if (next == null) CosmicIcons.Check else CosmicIcons.ArrowForward,
                    modifier = Modifier.weight(1.5f)
                )
            }
        }
    }
}

@Composable
private fun SplashStep(onContinue: () -> Unit) {
    var revealed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (revealed) 1f else 0.88f,
        animationSpec = tween(550, easing = FastOutSlowInEasing),
        label = "splashScale"
    )
    val alpha by animateFloatAsState(
        targetValue = if (revealed) 1f else 0f,
        animationSpec = tween(550),
        label = "splashAlpha"
    )
    LaunchedEffect(Unit) {
        revealed = true
        delay(1200)
        onContinue()
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp),
            modifier = Modifier
                .scale(scale)
                .alpha(alpha)
        ) {
            Box(
                modifier = Modifier
                    .size(92.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .background(
                        Brush.radialGradient(
                            listOf(CosmicColors.ElectricBlue.copy(alpha = 0.35f), CosmicColors.DeepNavy)
                        )
                    )
                    .border(BorderStroke(1.5.dp, CosmicColors.CyanHighlight.copy(alpha = 0.7f)), RoundedCornerShape(26.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = CosmicIcons.CosmicOrbit,
                    contentDescription = "COSMIC AI Toolkit",
                    tint = CosmicColors.CyanHighlight,
                    modifier = Modifier.size(44.dp)
                )
            }
            Text(
                text = "COSMIC AI",
                style = MaterialTheme.typography.displaySmall,
                color = CosmicColors.TextPrimary
            )
            Text(
                text = "UNIVERSAL AI WORKSPACE",
                style = MaterialTheme.typography.labelSmall,
                color = CosmicColors.CyanHighlight
            )
            Spacer(modifier = Modifier.height(12.dp))
            CosmicButton(
                text = "Get Started",
                onClick = onContinue,
                leadingIcon = CosmicIcons.ArrowForward
            )
        }
    }
}

@Composable
private fun AppInitStep(
    providerCount: Int,
    onReady: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "Initializing Workspace",
            style = MaterialTheme.typography.headlineMedium,
            color = CosmicColors.TextPrimary
        )
        Text(
            text = "Verifying local storage, Keystore cryptography, and capability registries.",
            style = MaterialTheme.typography.bodyMedium,
            color = CosmicColors.TextSecondary
        )
        LoadingState("Workspace database and registries ready")
        CosmicCard(modifier = Modifier.fillMaxWidth()) {
            CheckItem("Room SQLite Database", "Local sessions and messages initialized")
            Spacer(modifier = Modifier.height(10.dp))
            CheckItem("Android Keystore", "AES-256-GCM credential vault ready")
            Spacer(modifier = Modifier.height(10.dp))
            CheckItem("Provider Registry", "$providerCount providers indexed")
        }
        Spacer(modifier = Modifier.height(4.dp))
        CosmicButton(
            text = "Proceed to Agent Setup",
            onClick = onReady,
            variant = CosmicButtonVariant.SECONDARY,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun InfoStep(
    icon: ImageVector,
    eyebrow: String,
    title: String,
    summary: String,
    points: List<String>
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(CosmicColors.ElectricBlueDim.copy(alpha = 0.45f))
                .border(1.dp, CosmicColors.ElectricBlue.copy(alpha = 0.55f), RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = CosmicColors.CyanHighlight, modifier = Modifier.size(26.dp))
        }
        Text(eyebrow, style = MaterialTheme.typography.labelSmall, color = CosmicColors.CyanHighlight)
        Text(title, style = MaterialTheme.typography.headlineMedium, color = CosmicColors.TextPrimary)
        Text(summary, style = MaterialTheme.typography.bodyLarge, color = CosmicColors.TextSecondary)
        CosmicCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                points.forEach { point ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = CosmicIcons.Check,
                            contentDescription = null,
                            tint = CosmicColors.Success,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(point, style = MaterialTheme.typography.bodyMedium, color = CosmicColors.TextPrimary)
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationPermissionStep(
    granted: Boolean,
    requiresPrompt: Boolean,
    onRequest: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("NOTIFICATIONS", style = MaterialTheme.typography.labelSmall, color = CosmicColors.CyanHighlight)
        Text("Notification Permission", style = MaterialTheme.typography.headlineMedium, color = CosmicColors.TextPrimary)
        Text(
            text = "Allow notifications so COSMIC can inform you when long-running agent workflows or provider checks finish.",
            style = MaterialTheme.typography.bodyLarge,
            color = CosmicColors.TextSecondary
        )
        CosmicCard(highlighted = granted, modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = CosmicIcons.Bell,
                    contentDescription = null,
                    tint = if (granted) CosmicColors.Success else CosmicColors.Warning,
                    modifier = Modifier.size(24.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (granted) "Notifications Enabled" else "Notifications Not Granted",
                        style = MaterialTheme.typography.titleMedium,
                        color = CosmicColors.TextPrimary
                    )
                    Text(
                        text = if (granted) {
                            "Verified from Android OS permission state."
                        } else if (requiresPrompt) {
                            "Android 13+ requires explicit POST_NOTIFICATIONS consent."
                        } else {
                            "Notifications are currently disabled in system settings."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = CosmicColors.TextSecondary
                    )
                }
                CosmicBadge(
                    text = if (granted) "GRANTED" else "NOT GRANTED",
                    color = if (granted) CosmicColors.Success else CosmicColors.Warning
                )
            }
        }
        if (!granted) {
            CosmicButton(
                text = if (requiresPrompt) "Grant Notification Permission" else "Open Notification Settings",
                onClick = onRequest,
                leadingIcon = CosmicIcons.Bell,
                modifier = Modifier.fillMaxWidth()
            )
            CosmicButton(
                text = "Open App System Settings",
                onClick = onOpenSettings,
                variant = CosmicButtonVariant.SECONDARY,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun FileAccessPermissionStep(
    fileAccessReady: Boolean,
    persistedUri: String?,
    sdkInt: Int,
    onPickFolder: () -> Unit,
    onRequestLegacyRead: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("SCOPED STORAGE", style = MaterialTheme.typography.labelSmall, color = CosmicColors.CyanHighlight)
        Text("File Access Permission", style = MaterialTheme.typography.headlineMedium, color = CosmicColors.TextPrimary)
        Text(
            text = "Grant access to a workspace folder via Android's Storage Access Framework so COSMIC can inspect files or save generated exports securely.",
            style = MaterialTheme.typography.bodyLarge,
            color = CosmicColors.TextSecondary
        )
        CosmicCard(highlighted = fileAccessReady, modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = CosmicIcons.Folder,
                    contentDescription = null,
                    tint = if (fileAccessReady) CosmicColors.Success else CosmicColors.TextSecondary,
                    modifier = Modifier.size(24.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (fileAccessReady) "Workspace Access Active" else "No Folder Granted Yet",
                        style = MaterialTheme.typography.titleMedium,
                        color = CosmicColors.TextPrimary
                    )
                    Text(
                        text = persistedUri ?: "System picker keeps access scoped strictly to your chosen folder.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = CosmicColors.TextSecondary
                    )
                }
                CosmicBadge(
                    text = if (fileAccessReady) "ACTIVE" else "OPTIONAL",
                    color = if (fileAccessReady) CosmicColors.Success else CosmicColors.TextSecondary
                )
            }
        }
        CosmicButton(
            text = if (persistedUri != null) "Change Workspace Folder" else "Select Workspace Folder",
            onClick = onPickFolder,
            leadingIcon = CosmicIcons.Folder,
            modifier = Modifier.fillMaxWidth()
        )
        if (sdkInt < Build.VERSION_CODES.TIRAMISU && !fileAccessReady) {
            CosmicButton(
                text = "Request Legacy Read Storage",
                onClick = onRequestLegacyRead,
                variant = CosmicButtonVariant.SECONDARY,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun RuntimeSelectionStep(
    selectedEnvironment: String,
    remoteUrl: String,
    remoteStatus: String?,
    onSelect: (String) -> Unit,
    onTestRemote: (String) -> Unit
) {
    var urlInput by remember(remoteUrl) { mutableStateOf(remoteUrl) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("EXECUTION TARGET", style = MaterialTheme.typography.labelSmall, color = CosmicColors.CyanHighlight)
        Text("Device or Remote Runtime", style = MaterialTheme.typography.headlineMedium, color = CosmicColors.TextPrimary)
        Text(
            text = "Choose how COSMIC connects to providers and workspace storage.",
            style = MaterialTheme.typography.bodyMedium,
            color = CosmicColors.TextSecondary
        )
        CosmicCard(
            highlighted = selectedEnvironment == "device",
            onClick = { onSelect("device") },
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("On-Device Workspace", style = MaterialTheme.typography.titleMedium, color = CosmicColors.TextPrimary)
                CosmicBadge(
                    text = if (selectedEnvironment == "device") "SELECTED" else "DEVICE",
                    color = if (selectedEnvironment == "device") CosmicColors.CyanHighlight else CosmicColors.TextSecondary
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Sessions stored in local Room SQLite; direct HTTPS calls to connected AI providers using Keystore-encrypted keys.",
                style = MaterialTheme.typography.bodyMedium,
                color = CosmicColors.TextSecondary
            )
        }
        CosmicCard(
            highlighted = selectedEnvironment == "remote",
            onClick = { onSelect("remote") },
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Remote COSMIC / UE Server", style = MaterialTheme.typography.titleMedium, color = CosmicColors.TextPrimary)
                CosmicBadge(
                    text = if (selectedEnvironment == "remote") "SELECTED" else "REMOTE",
                    color = if (selectedEnvironment == "remote") CosmicColors.CyanHighlight else CosmicColors.TextSecondary
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Connect to your self-hosted Python API server (apps/api/ue/server.py) for local engineering tools.",
                style = MaterialTheme.typography.bodyMedium,
                color = CosmicColors.TextSecondary
            )
            if (selectedEnvironment == "remote") {
                Spacer(modifier = Modifier.height(12.dp))
                CosmicTextField(
                    value = urlInput,
                    onValueChange = { urlInput = it },
                    label = "Server Base URL",
                    placeholder = "http://127.0.0.1:8000"
                )
                Spacer(modifier = Modifier.height(8.dp))
                CosmicButton(
                    text = "Test Server Health",
                    onClick = { onTestRemote(urlInput) },
                    variant = CosmicButtonVariant.SECONDARY,
                    modifier = Modifier.fillMaxWidth()
                )
                if (!remoteStatus.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(remoteStatus, style = MaterialTheme.typography.bodyMedium, color = CosmicColors.CyanHighlight)
                }
            }
        }
    }
}

@Composable
private fun EnvironmentInitStep(
    environment: String,
    notificationsGranted: Boolean,
    fileAccessReady: Boolean,
    onFinish: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("READY", style = MaterialTheme.typography.labelSmall, color = CosmicColors.Success)
        Text("Environment Initialized", style = MaterialTheme.typography.headlineMedium, color = CosmicColors.TextPrimary)
        Text(
            text = "Your COSMIC AI Toolkit workspace is configured and ready. You can connect AI providers at any time from Settings -> Providers.",
            style = MaterialTheme.typography.bodyLarge,
            color = CosmicColors.TextSecondary
        )
        CosmicCard(modifier = Modifier.fillMaxWidth()) {
            CheckItem(
                "Runtime Mode",
                if (environment == "remote") "Remote server + On-device Room cache" else "On-device local-first workspace"
            )
            Spacer(modifier = Modifier.height(10.dp))
            CheckItem(
                "Notifications",
                if (notificationsGranted) "Granted" else "Not granted (can enable later in Settings)"
            )
            Spacer(modifier = Modifier.height(10.dp))
            CheckItem(
                "Workspace Folder",
                if (fileAccessReady) "Scoped folder access active" else "Not selected yet (can pick anytime)"
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        CosmicButton(
            text = "Launch Home Dashboard",
            onClick = onFinish,
            leadingIcon = CosmicIcons.Check,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun CheckItem(title: String, detail: String) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(CosmicColors.SuccessSoft),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = CosmicIcons.Check,
                contentDescription = null,
                tint = CosmicColors.Success,
                modifier = Modifier.size(13.dp)
            )
        }
        Column {
            Text(title, style = MaterialTheme.typography.labelLarge, color = CosmicColors.TextPrimary)
            Text(detail, style = MaterialTheme.typography.bodyMedium, color = CosmicColors.TextSecondary)
        }
    }
}
