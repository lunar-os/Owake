package com.owake.alarm.ui.settings

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ImageSearch
import androidx.compose.material.icons.outlined.StopCircle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.itos.coui.button.Button as CouiButton
import com.itos.coui.button.CouiButtonStyle
import com.itos.coui.effect.couiButtonFeedback
import com.itos.coui.icons.CouiIcons
import com.itos.coui.layout.CouiPageDefaults
import com.itos.coui.layout.Divider
import com.itos.coui.layout.Item
import com.itos.coui.radiobutton.RadioButton
import com.itos.coui.segmentbutton.SegmentedControl
import com.itos.coui.shape.CouiCapsuleShape
import com.itos.coui.shape.CouiShape
import com.itos.coui.sheet.BottomSheet
import com.itos.coui.sheet.CouiSheetButton
import com.itos.coui.switch.Switch
import com.itos.coui.text.CouiTextKind
import com.itos.coui.text.Text as CouiText
import com.itos.coui.textfield.TextField as CouiTextField
import com.itos.coui.theme.CouiTheme
import com.owake.alarm.data.AppSettings
import com.owake.alarm.data.MissionType
import com.owake.alarm.data.VisionVerdict
import com.owake.alarm.ui.components.OwakeGroup
import com.owake.alarm.ui.components.OwakeShapes
import com.owake.alarm.ui.theme.OwakeColors
import com.owake.alarm.vision.LocalVisionEngine
import com.owake.alarm.vision.ModelDownloadManager
import com.owake.alarm.vision.ModelDownloadState
import com.owake.alarm.vision.VisionEngineStatus
import com.owake.alarm.vision.VisionModelCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

@Composable
fun VisionTestBenchSheet(
    visible: MutableState<Boolean>,
    settings: AppSettings,
    modelStates: Map<String, ModelDownloadState>,
    engineStatus: VisionEngineStatus,
    downloadManager: ModelDownloadManager,
    visionEngine: LocalVisionEngine,
    onSelectModel: (String) -> Unit,
    onToggleGpu: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val dark = CouiTheme.isDark
    val scope = rememberCoroutineScope()
    val pageColors = CouiPageDefaults.themeColors().copy(
        card = if (dark) Color(0xFF242424) else Color.White,
    )

    var testMissionIdx by remember { mutableIntStateOf(0) } // 0 = Make Bed, 1 = Scan Item
    var testItemQuery by remember { mutableStateOf("Keyboard") }
    var runningCheck by remember { mutableStateOf(false) }
    var lastVerdict by remember { mutableStateOf<VisionVerdict?>(null) }

    val hasAnyReady = VisionModelCatalog.ALL.any { modelStates[it.id] is ModelDownloadState.Ready }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                runningCheck = true
                lastVerdict = null
                val bitmap = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream)
                    }
                }
                if (bitmap != null) {
                    val mission = if (testMissionIdx == 0) MissionType.MAKE_BED else MissionType.SCAN_ITEM
                    lastVerdict = visionEngine.verifyMissionImage(
                        bitmap = bitmap,
                        missionType = mission,
                        targetItemName = testItemQuery.trim().ifBlank { "Keyboard" },
                        modelId = settings.selectedVisionModelId,
                        preferGpu = settings.preferGpuInference,
                    )
                    bitmap.recycle()
                }
                runningCheck = false
            }
        }
    }

    BottomSheet(
        visible = visible,
        titleContent = { CouiText(text = "Vision model", kind = CouiTextKind.SheetTitle) },
        leadingButton = CouiSheetButton(
            onClick = { visible.value = false },
            label = "Done",
            enabled = visible.value,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 28.dp),
        ) {
            OwakeGroup(
                title = "On-device models",
                footer = "Loads only when an alarm rings and unloads right after.",
                colors = pageColors,
            ) {
                VisionModelCatalog.ALL.forEachIndexed { idx, spec ->
                    if (idx > 0) Divider()
                    val dlState = modelStates[spec.id] ?: ModelDownloadState.NotDownloaded
                    val selected = settings.selectedVisionModelId == spec.id
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CouiText(
                                        text = spec.displayName,
                                        kind = CouiTextKind.ItemTitle,
                                        color = pageColors.title,
                                    )
                                    if (spec.recommended) {
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = "Fastest",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = CouiTheme.colorScheme.controlAccent,
                                            modifier = Modifier
                                                .clip(CouiCapsuleShape)
                                                .background(CouiTheme.colorScheme.controlAccent.copy(alpha = 0.16f))
                                                .padding(horizontal = 8.dp, vertical = 2.dp),
                                        )
                                    }
                                }
                                Spacer(Modifier.height(2.dp))
                                CouiText(
                                    text = spec.subtitle,
                                    kind = CouiTextKind.ItemSummary,
                                    color = pageColors.summary,
                                )
                            }

                            Spacer(Modifier.width(8.dp))

                            when (dlState) {
                                is ModelDownloadState.Ready -> {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(onClick = { onSelectModel(spec.id) }) {
                                            RadioButton(selected = selected, enabled = true)
                                        }
                                        IconButton(
                                            onClick = {
                                                visionEngine.unloadAsync()
                                                downloadManager.deleteModel(spec.id)
                                            },
                                        ) {
                                            Icon(
                                                imageVector = CouiIcons.Outlined.Delete,
                                                contentDescription = "Delete ${spec.displayName}",
                                                tint = pageColors.summary,
                                            )
                                        }
                                    }
                                }
                                is ModelDownloadState.Downloading -> {
                                    IconButton(onClick = { downloadManager.cancelDownload(spec.id) }) {
                                        Icon(
                                            imageVector = Icons.Outlined.StopCircle,
                                            contentDescription = "Cancel download",
                                            tint = MaterialTheme.colorScheme.error,
                                        )
                                    }
                                }
                                else -> {
                                    CouiButton(
                                        onClick = {
                                            onSelectModel(spec.id)
                                            downloadManager.startDownload(spec.id)
                                        },
                                        style = CouiButtonStyle.Primary,
                                    ) {
                                        Icon(
                                            imageVector = CouiIcons.Outlined.CloudData,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text("Get")
                                    }
                                }
                            }
                        }

                        if (dlState is ModelDownloadState.Downloading) {
                            Spacer(Modifier.height(10.dp))
                            LinearProgressIndicator(
                                progress = { dlState.progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(CouiShape(4.dp, 2f)),
                                color = CouiTheme.colorScheme.controlAccent,
                            )
                            Spacer(Modifier.height(4.dp))
                            val mbDone = dlState.bytesDownloaded / (1024.0 * 1024.0)
                            val mbTotal = dlState.totalBytes / (1024.0 * 1024.0)
                            val speedMb = dlState.bytesPerSecond / (1024.0 * 1024.0)
                            Text(
                                text = String.format(
                                    Locale.US,
                                    "%.0f / %.0f MB · %.1f MB/s",
                                    mbDone,
                                    mbTotal,
                                    speedMb,
                                ),
                                fontSize = 12.sp,
                                color = pageColors.summary,
                            )
                        } else if (dlState is ModelDownloadState.Ready) {
                            Spacer(Modifier.height(4.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Outlined.CheckCircle,
                                    contentDescription = null,
                                    tint = if (dark) OwakeColors.SuccessDark else OwakeColors.SuccessLight,
                                    modifier = Modifier.size(14.dp),
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = String.format(
                                        Locale.US,
                                        "Ready offline (%.2f GB)%s",
                                        dlState.sizeBytes / (1024.0 * 1024.0 * 1024.0),
                                        if (selected) " · Active" else "",
                                    ),
                                    fontSize = 12.sp,
                                    color = if (dark) OwakeColors.SuccessDark else OwakeColors.SuccessLight,
                                )
                            }
                        } else if (dlState is ModelDownloadState.Failed) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = dlState.message,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }

            // Hardware acceleration toggle
            OwakeGroup(title = "Acceleration", colors = pageColors) {
                val gpuSource = remember { MutableInteractionSource() }
                Item(
                    modifier = Modifier
                        .couiButtonFeedback(dark, gpuSource, enabled = true, list = true)
                        .toggleable(
                            value = settings.preferGpuInference,
                            interactionSource = gpuSource,
                            indication = null,
                            role = Role.Switch,
                            onValueChange = onToggleGpu,
                        ),
                    title = { CouiText(text = "GPU acceleration", kind = CouiTextKind.ItemTitle, color = pageColors.title) },
                    summary = {
                        val statusNote = when (engineStatus) {
                            is VisionEngineStatus.Ready -> "${engineStatus.modelName} on ${engineStatus.backendLabel} (${engineStatus.loadMs} ms)"
                            is VisionEngineStatus.Warming -> "Loading ${engineStatus.modelName}..."
                            is VisionEngineStatus.Error -> engineStatus.message
                            VisionEngineStatus.Idle -> "Falls back to CPU automatically if needed"
                        }
                        CouiText(text = statusNote, kind = CouiTextKind.ItemSummary, color = pageColors.summary)
                    },
                    trailing = {
                        Switch(
                            checked = settings.preferGpuInference,
                            onCheckedChange = null,
                            onDragCheckedChange = onToggleGpu,
                            interactionSource = gpuSource,
                        )
                    },
                )
            }

            // Live Test Bench (verify any gallery photo for Make Bed or Scan Item!)
            OwakeGroup(title = "Test with a photo", colors = pageColors) {
                Column(modifier = Modifier.padding(16.dp)) {
                    SegmentedControl(
                        modifier = Modifier.fillMaxWidth(),
                        labels = listOf("Make bed", "Scan item"),
                        selectedIndex = testMissionIdx,
                        onSelected = { testMissionIdx = it },
                    )
                    if (testMissionIdx == 1) {
                        Spacer(Modifier.height(10.dp))
                        CouiTextField(
                            value = testItemQuery,
                            onValueChange = { testItemQuery = it },
                            placeholder = "Item name (e.g. Sink, Keyboard)",
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    CouiButton(
                        modifier = Modifier.fillMaxWidth(),
                        enabled = hasAnyReady && !runningCheck,
                        onClick = {
                            imagePicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        },
                        style = CouiButtonStyle.Primary,
                    ) {
                        if (runningCheck) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = Color.White,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Checking photo...")
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.ImageSearch,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(if (hasAnyReady) "Pick photo" else "Download a model first")
                        }
                    }

                    lastVerdict?.let { v ->
                        Spacer(Modifier.height(12.dp))
                        val passColor = if (dark) OwakeColors.SuccessDark else OwakeColors.SuccessLight
                        val failColor = MaterialTheme.colorScheme.error
                        val accent = if (v.passed) passColor else failColor
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(OwakeShapes.InnerCard)
                                .background(accent.copy(alpha = 0.14f))
                                .padding(14.dp),
                        ) {
                            Column {
                                Text(
                                    text = "${if (v.passed) "PASSED" else "NOT MATCHED"}  ·  ${v.latencyMs} ms",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = accent,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = v.reason,
                                    fontSize = 13.5.sp,
                                    color = pageColors.title,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
