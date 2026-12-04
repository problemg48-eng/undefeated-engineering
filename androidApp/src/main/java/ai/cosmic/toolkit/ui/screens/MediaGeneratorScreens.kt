package ai.cosmic.toolkit.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ai.cosmic.toolkit.data.BackgroundTaskItem
import ai.cosmic.toolkit.provider.ModelCapability
import ai.cosmic.toolkit.provider.ModelProfile
import ai.cosmic.toolkit.ui.components.CosmicBadge
import ai.cosmic.toolkit.ui.components.CosmicButton
import ai.cosmic.toolkit.ui.components.CosmicButtonVariant
import ai.cosmic.toolkit.ui.components.CosmicCard
import ai.cosmic.toolkit.ui.components.CosmicTextField
import ai.cosmic.toolkit.ui.components.CosmicTopBar
import ai.cosmic.toolkit.ui.components.ErrorState
import ai.cosmic.toolkit.ui.components.GenerationProgress
import ai.cosmic.toolkit.ui.components.ImageResultCard
import ai.cosmic.toolkit.ui.components.TaskTimeline
import ai.cosmic.toolkit.ui.components.VideoResultCard
import ai.cosmic.toolkit.ui.icons.CosmicIcons
import ai.cosmic.toolkit.ui.state.MediaWorkspaceUiState
import ai.cosmic.toolkit.ui.theme.CosmicColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ImageGeneratorScreen(
    editMode: Boolean,
    models: List<ModelProfile>,
    uiState: MediaWorkspaceUiState,
    onBack: () -> Unit,
    onGenerate: (prompt: String, modelId: String) -> Unit,
    onShowToast: (String) -> Unit
) {
    val imageModels = remember(models) {
        models.filter { ModelCapability.IMAGE in it.capabilities }.ifEmpty { models.take(2) }
    }
    var prompt by remember { mutableStateOf("") }
    var selectedModelId by remember(imageModels) { mutableStateOf(imageModels.first().modelId) }
    var aspectRatio by remember { mutableStateOf("1:1") }
    var quality by remember { mutableStateOf("Standard") }
    var sourceImageUri by remember { mutableStateOf<String?>(null) }

    val dimensions = when (aspectRatio) {
        "16:9" -> "1792 × 1024"
        "9:16" -> "1024 × 1792"
        "4:3" -> "1365 × 1024"
        "3:4" -> "1024 × 1365"
        else -> "1024 × 1024"
    }

    val sourcePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        sourceImageUri = uri?.toString()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CosmicColors.Background)
    ) {
        CosmicTopBar(
            title = if (editMode) "Image Editor" else "Image Generator",
            subtitle = "Dedicated visual synthesis workspace",
            onBack = onBack
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (editMode) {
                CosmicCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Source Image", style = MaterialTheme.typography.titleMedium, color = CosmicColors.TextPrimary)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = sourceImageUri ?: "Select an image from device storage to edit.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = CosmicColors.TextSecondary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    CosmicButton(
                        text = if (sourceImageUri == null) "Pick Source Image" else "Change Source Image",
                        onClick = { sourcePicker.launch(arrayOf("image/*")) },
                        variant = CosmicButtonVariant.SECONDARY,
                        leadingIcon = CosmicIcons.Image,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            CosmicCard(modifier = Modifier.fillMaxWidth()) {
                CosmicTextField(
                    value = prompt,
                    onValueChange = { prompt = it },
                    label = if (editMode) "Edit Instructions" else "Prompt",
                    placeholder = if (editMode) "Describe lighting, mask, or composition edits…" else "Describe the image you want to create…",
                    singleLine = false,
                    minLines = 3,
                    maxLines = 6
                )
            }

            CosmicCard(modifier = Modifier.fillMaxWidth()) {
                Text("Model", style = MaterialTheme.typography.titleMedium, color = CosmicColors.TextPrimary)
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    imageModels.forEach { model ->
                        FilterChip(
                            selected = selectedModelId == model.modelId,
                            onClick = { selectedModelId = model.modelId },
                            label = { Text(model.displayName) },
                            colors = mediaChipColors()
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Text("Aspect Ratio ($dimensions)", style = MaterialTheme.typography.titleMedium, color = CosmicColors.TextPrimary)
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("1:1", "16:9", "9:16", "4:3", "3:4").forEach { ratio ->
                        FilterChip(
                            selected = aspectRatio == ratio,
                            onClick = { aspectRatio = ratio },
                            label = { Text(ratio) },
                            colors = mediaChipColors()
                        )
                    }
                }

                if (selectedModelId == "dall-e-3") {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Quality", style = MaterialTheme.typography.titleMedium, color = CosmicColors.TextPrimary)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Standard", "HD").forEach { tier ->
                            FilterChip(
                                selected = quality == tier,
                                onClick = { quality = tier },
                                label = { Text(tier) },
                                colors = mediaChipColors()
                            )
                        }
                    }
                }
            }

            CosmicButton(
                text = if (editMode) "Apply Image Edit" else "Generate Image",
                onClick = { onGenerate(prompt, selectedModelId) },
                loading = uiState.isRunning,
                leadingIcon = CosmicIcons.Image,
                modifier = Modifier.fillMaxWidth()
            )

            if (uiState.isRunning) {
                GenerationProgress(
                    title = "Checking image adapter",
                    detail = uiState.statusMessage
                )
            }

            uiState.lastError?.let { err ->
                ErrorState(
                    title = "Image Backend Unavailable",
                    message = err
                )
            }

            ImageResultCard(
                modelName = selectedModelId,
                aspectRatioLabel = aspectRatio,
                dimensionsLabel = dimensions,
                statusMessage = uiState.statusMessage,
                hasRenderableResult = uiState.hasResult,
                onSave = { onShowToast("No generated image available to save yet.") },
                onEdit = { onShowToast("No generated image available to edit yet.") },
                onRegenerate = { onGenerate(prompt, selectedModelId) }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VideoGeneratorScreen(
    editMode: Boolean,
    models: List<ModelProfile>,
    uiState: MediaWorkspaceUiState,
    tasks: List<BackgroundTaskItem>,
    onBack: () -> Unit,
    onGenerate: (prompt: String, modelId: String) -> Unit,
    onShowToast: (String) -> Unit
) {
    val videoModels = remember(models) {
        models.filter { ModelCapability.VIDEO in it.capabilities }.ifEmpty { models.take(2) }
    }
    var prompt by remember { mutableStateOf("") }
    var sourceUri by remember { mutableStateOf<String?>(null) }
    var selectedModelId by remember(videoModels) { mutableStateOf(videoModels.first().modelId) }
    var duration by remember { mutableStateOf("4s") }
    var aspectRatio by remember { mutableStateOf("16:9") }
    var resolution by remember { mutableStateOf("1080p") }

    val mediaPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        sourceUri = uri?.toString()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CosmicColors.Background)
    ) {
        CosmicTopBar(
            title = if (editMode) "Video Editor" else "Video Generator",
            subtitle = "Dedicated motion synthesis workspace",
            onBack = onBack
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            CosmicCard(modifier = Modifier.fillMaxWidth()) {
                CosmicTextField(
                    value = prompt,
                    onValueChange = { prompt = it },
                    label = if (editMode) "Edit Timeline Instructions" else "Scene Prompt",
                    placeholder = "Describe motion, camera movement, and atmosphere…",
                    singleLine = false,
                    minLines = 3,
                    maxLines = 6
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = sourceUri ?: "Optional source image or video clip",
                        style = MaterialTheme.typography.bodyMedium,
                        color = CosmicColors.TextSecondary,
                        modifier = Modifier.weight(1f)
                    )
                    CosmicBadge(
                        text = if (sourceUri != null) "ATTACHED" else "OPTIONAL",
                        color = if (sourceUri != null) CosmicColors.CyanHighlight else CosmicColors.TextTertiary
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                CosmicButton(
                    text = if (sourceUri == null) "Attach Source Image / Video" else "Change Source Media",
                    onClick = { mediaPicker.launch(arrayOf("image/*", "video/*")) },
                    variant = CosmicButtonVariant.SECONDARY,
                    leadingIcon = CosmicIcons.Video,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            CosmicCard(modifier = Modifier.fillMaxWidth()) {
                Text("Model", style = MaterialTheme.typography.titleMedium, color = CosmicColors.TextPrimary)
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    videoModels.forEach { model ->
                        FilterChip(
                            selected = selectedModelId == model.modelId,
                            onClick = { selectedModelId = model.modelId },
                            label = { Text(model.displayName) },
                            colors = mediaChipColors()
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Text("Duration", style = MaterialTheme.typography.titleMedium, color = CosmicColors.TextPrimary)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("4s", "8s", "16s").forEach { d ->
                        FilterChip(
                            selected = duration == d,
                            onClick = { duration = d },
                            label = { Text(d) },
                            colors = mediaChipColors()
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Text("Aspect Ratio & Resolution", style = MaterialTheme.typography.titleMedium, color = CosmicColors.TextPrimary)
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("16:9", "9:16", "1:1").forEach { ratio ->
                        FilterChip(
                            selected = aspectRatio == ratio,
                            onClick = { aspectRatio = ratio },
                            label = { Text(ratio) },
                            colors = mediaChipColors()
                        )
                    }
                    listOf("720p", "1080p").forEach { res ->
                        FilterChip(
                            selected = resolution == res,
                            onClick = { resolution = res },
                            label = { Text(res) },
                            colors = mediaChipColors()
                        )
                    }
                }
            }

            CosmicButton(
                text = if (editMode) "Process Video" else "Generate Video",
                onClick = { onGenerate(prompt, selectedModelId) },
                loading = uiState.isRunning,
                leadingIcon = CosmicIcons.Video,
                modifier = Modifier.fillMaxWidth()
            )

            if (uiState.isRunning) {
                GenerationProgress(
                    title = "Checking video job engine",
                    detail = uiState.statusMessage
                )
            }

            uiState.lastError?.let { err ->
                ErrorState(
                    title = "Video Backend Unavailable",
                    message = err
                )
            }

            VideoResultCard(
                modelName = selectedModelId,
                durationLabel = duration,
                resolutionLabel = "$aspectRatio · $resolution",
                statusMessage = uiState.statusMessage,
                hasRenderableVideo = uiState.hasResult,
                onPlay = { onShowToast("No rendered video clip available.") },
                onExport = { onShowToast("No rendered video clip available to export.") },
                onRetry = { onGenerate(prompt, selectedModelId) }
            )

            Text("JOB STATUS", style = MaterialTheme.typography.labelSmall, color = CosmicColors.TextSecondary)
            TaskTimeline(tasks = tasks.take(3))
        }
    }
}

@Composable
private fun mediaChipColors() = FilterChipDefaults.filterChipColors(
    containerColor = CosmicColors.Surface,
    labelColor = CosmicColors.TextSecondary,
    selectedContainerColor = CosmicColors.ElectricBlue.copy(alpha = 0.24f),
    selectedLabelColor = CosmicColors.CyanHighlight
)
