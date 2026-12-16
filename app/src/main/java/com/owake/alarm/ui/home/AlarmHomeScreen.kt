package com.owake.alarm.ui.home

import android.text.format.DateFormat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AlarmOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.itos.coui.effect.couiButtonFeedback
import com.itos.coui.icons.CouiIcons
import com.itos.coui.layout.CouiPageDefaults
import com.itos.coui.scroll.rememberCouiOverscrollEffect
import com.itos.coui.theme.CouiTheme
import com.owake.alarm.data.Alarm
import com.owake.alarm.data.AlarmSortOrder
import com.owake.alarm.data.AppSettings
import com.owake.alarm.data.MissionLogic
import com.owake.alarm.data.MissionType
import com.owake.alarm.ui.components.AlarmCard
import com.owake.alarm.ui.components.OwakeShapes
import kotlinx.coroutines.delay

@Composable
fun AlarmListTabContent(
    listState: LazyListState,
    contentPadding: PaddingValues,
    insetsToConsume: PaddingValues,
    alarms: List<Alarm>,
    settings: AppSettings,
    hasVisionModel: Boolean,
    editMode: Boolean,
    selectedIds: Set<Long>,
    onEditAlarm: (Alarm) -> Unit,
    onToggleAlarm: (Alarm, Boolean) -> Unit,
    onEnterEditWith: (Long) -> Unit,
    onToggleSelect: (Long) -> Unit,
    onOpenVisionSetup: () -> Unit,
) {
    val context = LocalContext.current
    val is24Hour = settings.use24HourFormat ?: DateFormat.is24HourFormat(context)
    val dark = CouiTheme.isDark
    val pageColors = CouiPageDefaults.themeColors()
    val overscroll = rememberCouiOverscrollEffect()

    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(15_000L)
            nowMillis = System.currentTimeMillis()
        }
    }

    val sortTick = if (settings.alarmSortOrder == AlarmSortOrder.NEXT_RING) nowMillis else 0L
    val sortedAlarms = remember(alarms, settings.alarmSortOrder, sortTick) {
        MissionLogic.sortAlarms(alarms, settings.alarmSortOrder)
    }

    val nextScheduled = remember(alarms, nowMillis) {
        MissionLogic.findNextScheduledAlarm(alarms)
    }
    val countdownText = remember(nextScheduled, nowMillis) {
        if (nextScheduled != null) {
            MissionLogic.formatCountdown(nextScheduled.second, nowMillis)
        } else {
            "No upcoming alarms"
        }
    }

    val needsVisionModelBanner = remember(alarms, hasVisionModel) {
        !hasVisionModel && alarms.any { alarm ->
            alarm.enabled && (MissionType.MAKE_BED in alarm.missions || MissionType.SCAN_ITEM in alarm.missions)
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .consumeWindowInsets(insetsToConsume),
        state = listState,
        overscrollEffect = overscroll,
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Keep header mounted and animate smoothly so entering/exiting Edit Mode glides cleanly
        item(key = "countdown_subtitle") {
            AnimatedVisibility(
                visible = !editMode,
                enter = expandVertically(tween(220, easing = FastOutSlowInEasing)) + fadeIn(tween(170, delayMillis = 55)),
                exit = shrinkVertically(tween(210, easing = FastOutSlowInEasing)) + fadeOut(tween(80)),
            ) {
                Text(
                    text = countdownText,
                    fontSize = 13.5.sp,
                    color = pageColors.summary,
                    modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 2.dp, bottom = 4.dp),
                )
            }
        }

        if (needsVisionModelBanner) {
            item(key = "vision_model_prompt") {
                AnimatedVisibility(
                    visible = !editMode,
                    enter = expandVertically(tween(220, easing = FastOutSlowInEasing)) + fadeIn(tween(170, delayMillis = 55)),
                    exit = shrinkVertically(tween(210, easing = FastOutSlowInEasing)) + fadeOut(tween(80)),
                ) {
                    val bannerSource = remember { MutableInteractionSource() }
                    val accent = CouiTheme.colorScheme.controlAccent
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .clip(OwakeShapes.Card)
                            .background(accent.copy(alpha = if (dark) 0.16f else 0.14f))
                            .couiButtonFeedback(dark, bannerSource, enabled = true, list = true)
                            .clickable(bannerSource, indication = null, onClick = onOpenVisionSetup)
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = CouiIcons.Outlined.WandSpark,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(21.dp),
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Download vision model",
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = pageColors.title,
                            )
                            Text(
                                text = "Required once for offline Make Bed & Scan Item",
                                fontSize = 12.5.sp,
                                color = pageColors.summary,
                            )
                        }
                    }
                }
            }
        }

        if (sortedAlarms.isEmpty()) {
            item(key = "empty_state") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 110.dp, start = 32.dp, end = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AlarmOff,
                        contentDescription = null,
                        tint = pageColors.summary.copy(alpha = 0.55f),
                        modifier = Modifier.size(54.dp),
                    )
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "No alarms",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Medium,
                        color = pageColors.title,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Tap + to add an alarm",
                        fontSize = 14.sp,
                        color = pageColors.summary,
                    )
                }
            }
        } else {
            items(sortedAlarms, key = { it.id }) { alarm ->
                AlarmCard(
                    alarm = alarm,
                    is24Hour = is24Hour,
                    editMode = editMode,
                    selected = alarm.id in selectedIds,
                    onClick = {
                        if (editMode) onToggleSelect(alarm.id) else onEditAlarm(alarm)
                    },
                    onLongClick = {
                        if (!editMode) onEnterEditWith(alarm.id)
                    },
                    onToggleEnabled = { enabled -> onToggleAlarm(alarm, enabled) },
                    modifier = Modifier.animateItem(
                        fadeInSpec = tween(220),
                        fadeOutSpec = tween(180),
                        placementSpec = spring(dampingRatio = 0.82f, stiffness = 360f),
                    ),
                )
            }
        }
    }
}
