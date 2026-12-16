package com.owake.alarm.ui.missions

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bed
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.itos.coui.scroll.rememberCouiOverscrollEffect
import com.itos.coui.text.CouiTextKind
import com.itos.coui.text.Text as CouiText
import com.itos.coui.theme.CouiTheme
import com.owake.alarm.data.AppSettings
import com.owake.alarm.data.MissionLogic
import com.owake.alarm.data.QrCodeEntry
import com.owake.alarm.data.ScanItemEntry
import com.owake.alarm.data.WakeStreakStats
import com.owake.alarm.ui.components.OwakeGroup
import com.owake.alarm.ui.components.OwakeIcons
import com.owake.alarm.ui.theme.OwakeColors
import com.owake.alarm.vision.ModelDownloadState
import com.owake.alarm.vision.VisionModelCatalog
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun MissionsTabContent(
    listState: LazyListState,
    contentPadding: PaddingValues,
    insetsToConsume: PaddingValues,
    settings: AppSettings,
    qrCodes: List<QrCodeEntry>,
    scanItems: List<ScanItemEntry>,
    modelStates: Map<String, ModelDownloadState>,
    wakeStats: WakeStreakStats,
    onOpenVisionBench: () -> Unit,
    onOpenQrManager: () -> Unit,
    onOpenScanItems: () -> Unit,
    onTestRingAlarm: () -> Unit,
    onClearWakeStats: () -> Unit,
) {
    val dark = CouiTheme.isDark
    val pageColors = CouiPageDefaults.themeColors()
    val accent = CouiTheme.colorScheme.controlAccent
    val overscroll = rememberCouiOverscrollEffect()
    var logExpanded by remember { mutableStateOf(false) }

    val selectedSpec = VisionModelCatalog.byId(settings.selectedVisionModelId)
    val selectedState = modelStates[selectedSpec.id]
    val anyReadySpec = VisionModelCatalog.ALL.firstOrNull { modelStates[it.id] is ModelDownloadState.Ready }
    val modelReady = selectedState is ModelDownloadState.Ready || anyReadySpec != null

    val modelStatusText = when (selectedState) {
        is ModelDownloadState.Ready -> "${selectedSpec.displayName} · Ready"
        is ModelDownloadState.Downloading -> "Downloading ${(selectedState.progress * 100).toInt()}%"
        is ModelDownloadState.Failed -> "Download failed — tap to retry"
        else -> anyReadySpec?.let { "${it.displayName} · Ready" } ?: "Not downloaded"
    }

    val logFormatter = remember {
        DateTimeFormatter.ofPattern("EEE, MMM d · h:mm a", Locale.getDefault())
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .consumeWindowInsets(insetsToConsume),
        state = listState,
        overscrollEffect = overscroll,
        contentPadding = contentPadding,
    ) {
        // 1. Minimal 100% Local Streak & Morning Log
        item(key = "streak_group") {
            OwakeGroup(title = "Morning log", colors = pageColors) {
                val hasLogs = wakeStats.totalCompletions > 0
                val streakSummary = if (hasLogs) {
                    val avgText = formatDurationShort(wakeStats.averageDismissSeconds)
                    val bestText = if (wakeStats.bestStreakDays > wakeStats.currentStreakDays) {
                        " · Best ${wakeStats.bestStreakDays}d"
                    } else ""
                    val countWord = if (wakeStats.totalCompletions == 1) "wake-up" else "wake-ups"
                    "${wakeStats.totalCompletions} $countWord · Avg $avgText$bestText"
                } else {
                    "Complete an alarm mission to start your streak"
                }
                val titleText = if (wakeStats.currentStreakDays > 0) {
                    "${wakeStats.currentStreakDays}-day streak"
                } else {
                    "No streak yet"
                }
                val rowSource = remember { MutableInteractionSource() }
                Item(
                    modifier = if (hasLogs) {
                        Modifier
                            .couiButtonFeedback(dark, rowSource, enabled = true, list = true)
                            .clickable(rowSource, indication = null) { logExpanded = !logExpanded }
                    } else Modifier,
                    icon = {
                        Icon(
                            imageVector = Icons.Outlined.LocalFireDepartment,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(22.dp),
                        )
                    },
                    title = {
                        CouiText(
                            text = titleText,
                            kind = CouiTextKind.ItemTitle,
                            color = pageColors.title,
                        )
                    },
                    summary = {
                        CouiText(
                            text = streakSummary,
                            kind = CouiTextKind.ItemSummary,
                            color = pageColors.summary,
                        )
                    },
                    trailing = {
                        if (hasLogs) {
                            Icon(
                                imageVector = if (logExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                contentDescription = if (logExpanded) "Collapse log" else "Expand log",
                                tint = pageColors.summary,
                            )
                        }
                    },
                )
                AnimatedVisibility(visible = logExpanded && wakeStats.recentLogs.isNotEmpty()) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        wakeStats.recentLogs.take(5).forEach { entry ->
                            Divider(startIndent = 56.dp)
                            val dateLabel = remember(entry.timestampMillis) {
                                Instant.ofEpochMilli(entry.timestampMillis)
                                    .atZone(ZoneId.systemDefault())
                                    .format(logFormatter)
                            }
                            val missionName = entry.missionType?.let(MissionLogic::missionDisplayName) ?: "Alarm dismissed"
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 56.dp, end = 20.dp, top = 10.dp, bottom = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = missionName,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = pageColors.title,
                                    )
                                    Text(
                                        text = dateLabel,
                                        fontSize = 12.sp,
                                        color = pageColors.summary,
                                    )
                                }
                                Text(
                                    text = formatDurationShort(entry.dismissDurationSeconds),
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = accent,
                                )
                            }
                        }
                        Divider(startIndent = 56.dp)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            CouiButton(
                                onClick = {
                                    logExpanded = false
                                    onClearWakeStats()
                                },
                                style = CouiButtonStyle.Transparent,
                            ) {
                                Text("Clear log")
                            }
                        }
                    }
                }
            }
        }

        // 2. Local Vision Status Card
        item(key = "vision_group") {
            OwakeGroup(
                title = "Local vision",
                footer = "Loads only when a vision alarm rings and unloads right after.",
                colors = pageColors,
            ) {
                Item(
                    onClick = onOpenVisionBench,
                    icon = {
                        Icon(
                            imageVector = CouiIcons.Outlined.WandSpark,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(22.dp),
                        )
                    },
                    title = {
                        CouiText(
                            text = "Vision model",
                            kind = CouiTextKind.ItemTitle,
                            color = pageColors.title,
                        )
                    },
                    summary = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            if (modelReady) {
                                Icon(
                                    imageVector = Icons.Outlined.CheckCircle,
                                    contentDescription = null,
                                    tint = if (dark) OwakeColors.SuccessDark else OwakeColors.SuccessLight,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                            CouiText(
                                text = modelStatusText,
                                kind = CouiTextKind.ItemSummary,
                                color = if (modelReady) {
                                    if (dark) OwakeColors.SuccessDark else OwakeColors.SuccessLight
                                } else {
                                    pageColors.summary
                                },
                            )
                        }
                    },
                    trailing = {
                        Icon(
                            imageVector = CouiIcons.Outlined.Next,
                            contentDescription = null,
                            tint = pageColors.summary,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                )
            }
        }

        // 3. Targets
        item(key = "targets_group") {
            OwakeGroup(title = "Targets", colors = pageColors) {
                Item(
                    onClick = onOpenQrManager,
                    icon = {
                        Icon(
                            imageVector = OwakeIcons.QrCode,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(22.dp),
                        )
                    },
                    title = {
                        CouiText(
                            text = "QR & barcodes",
                            kind = CouiTextKind.ItemTitle,
                            color = pageColors.title,
                        )
                    },
                    summary = {
                        CouiText(
                            text = if (qrCodes.isEmpty()) "No saved codes" else "${qrCodes.size} saved",
                            kind = CouiTextKind.ItemSummary,
                            color = pageColors.summary,
                        )
                    },
                    trailing = {
                        Icon(
                            imageVector = CouiIcons.Outlined.Next,
                            contentDescription = null,
                            tint = pageColors.summary,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                )
                Divider(startIndent = 56.dp)
                Item(
                    onClick = onOpenScanItems,
                    icon = {
                        Icon(
                            imageVector = OwakeIcons.RecogniseObject,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(22.dp),
                        )
                    },
                    title = {
                        CouiText(
                            text = "Scan items",
                            kind = CouiTextKind.ItemTitle,
                            color = pageColors.title,
                        )
                    },
                    summary = {
                        val preview = scanItems.filter { it.enabled }.take(3).joinToString(", ") { it.name }
                        CouiText(
                            text = "${scanItems.count { it.enabled }} active · $preview",
                            kind = CouiTextKind.ItemSummary,
                            color = pageColors.summary,
                        )
                    },
                    trailing = {
                        Icon(
                            imageVector = CouiIcons.Outlined.Next,
                            contentDescription = null,
                            tint = pageColors.summary,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                )
                Divider(startIndent = 56.dp)
                Item(
                    onClick = onOpenVisionBench,
                    icon = {
                        Icon(
                            imageVector = Icons.Outlined.Bed,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(22.dp),
                        )
                    },
                    title = {
                        CouiText(
                            text = "Make bed",
                            kind = CouiTextKind.ItemTitle,
                            color = pageColors.title,
                        )
                    },
                    summary = {
                        CouiText(
                            text = "Verifies a neatly made bed",
                            kind = CouiTextKind.ItemSummary,
                            color = pageColors.summary,
                        )
                    },
                    trailing = {
                        Icon(
                            imageVector = CouiIcons.Outlined.Next,
                            contentDescription = null,
                            tint = pageColors.summary,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                )
            }
        }

        // 4. Quick Preview Card
        item(key = "quick_test_card") {
            OwakeGroup(title = "Preview", colors = pageColors) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                ) {
                    CouiText(
                        text = "Test photo recognition or preview the ringing screen anytime.",
                        kind = CouiTextKind.ItemSummary,
                        color = pageColors.summary,
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CouiButton(
                            modifier = Modifier.weight(1f),
                            onClick = onOpenVisionBench,
                            style = CouiButtonStyle.Secondary,
                        ) {
                            Text("Test photo")
                        }
                        CouiButton(
                            modifier = Modifier.weight(1f),
                            onClick = onTestRingAlarm,
                            style = CouiButtonStyle.Primary,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("Test alarm")
                        }
                    }
                }
            }
        }
    }
}

private fun formatDurationShort(totalSeconds: Int): String {
    val s = totalSeconds.coerceAtLeast(0)
    val mins = s / 60
    val rem = s % 60
    return if (mins > 0) "${mins}m ${rem}s" else "${rem}s"
}
