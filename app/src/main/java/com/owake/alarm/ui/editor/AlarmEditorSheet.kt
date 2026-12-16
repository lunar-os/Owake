package com.owake.alarm.ui.editor

import android.app.Activity
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bed
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.itos.coui.button.Button as CouiButton
import com.itos.coui.button.CouiButtonDefaults
import com.itos.coui.button.CouiButtonStyle
import com.itos.coui.checkbox.Checkbox
import com.itos.coui.dialog.CouiSingleChoiceItem
import com.itos.coui.dialog.SingleChoiceDialog
import com.itos.coui.effect.couiButtonFeedback
import com.itos.coui.icons.CouiIcons
import com.itos.coui.input.CouiHapticFeedback
import com.itos.coui.input.performCouiHapticFeedback
import com.itos.coui.layout.CouiPageDefaults
import com.itos.coui.layout.Divider
import com.itos.coui.layout.Item
import com.itos.coui.menu.ProvideCouiMenuBackdrop
import com.itos.coui.picker.CouiPickerDefaults
import com.itos.coui.picker.WheelPicker
import com.itos.coui.picker.couiPickerSelectionLines
import com.itos.coui.shape.CouiCapsuleShape
import com.itos.coui.sheet.BottomSheet
import com.itos.coui.sheet.CouiSheetButton
import com.itos.coui.switch.Switch
import com.itos.coui.text.CouiTextKind
import com.itos.coui.text.Text as CouiText
import com.itos.coui.textfield.TextField as CouiTextField
import com.itos.coui.theme.CouiTheme
import com.owake.alarm.data.Alarm
import com.owake.alarm.data.AppSettings
import com.owake.alarm.data.MissionLogic
import com.owake.alarm.data.MissionType
import com.owake.alarm.data.QrCodeEntry
import com.owake.alarm.data.ScanItemEntry
import com.owake.alarm.ui.components.OwakeDropdownRow
import com.owake.alarm.ui.components.OwakeGroup
import com.owake.alarm.ui.components.OwakeIcons
import com.owake.alarm.ui.components.OwakeShapes
import java.time.LocalTime
import java.util.Locale

private val DAY_LABELS = listOf("M", "T", "W", "T", "F", "S", "S")
private val WEEKDAYS = setOf(1, 2, 3, 4, 5)
private val EVERY_DAY = setOf(1, 2, 3, 4, 5, 6, 7)

private val SNOOZE_OPTIONS = listOf(
    0 to "Off",
    5 to "5 min, 3×",
    10 to "10 min, 3×",
    15 to "15 min, 2×",
)

@Composable
fun AlarmEditorSheet(
    visible: MutableState<Boolean>,
    editingAlarm: Alarm?,
    settings: AppSettings,
    qrCodes: List<QrCodeEntry>,
    scanItems: List<ScanItemEntry>,
    onSave: (Alarm) -> Unit,
    onDelete: (Long) -> Unit,
    onOpenQrManager: () -> Unit,
) {
    val context = LocalContext.current
    val is24Hour = settings.use24HourFormat ?: DateFormat.is24HourFormat(context)
    val dark = CouiTheme.isDark
    val pageColors = CouiPageDefaults.themeColors()
    val accent = CouiTheme.colorScheme.controlAccent

    var hour24 by remember { mutableIntStateOf(7) }
    var minute by remember { mutableIntStateOf(0) }
    var repeatDays by remember { mutableStateOf(emptySet<Int>()) }
    var showCustomDays by remember { mutableStateOf(false) }
    var missions by remember { mutableStateOf(setOf(MissionType.MAKE_BED)) }
    var qrCodeId by remember { mutableStateOf<String?>(null) }
    var scanItemName by remember { mutableStateOf<String?>(null) }
    var label by remember { mutableStateOf("") }
    var ringtoneUri by remember { mutableStateOf<String?>(null) }
    var ringtoneTitle by remember { mutableStateOf("Default alarm sound") }
    var vibrate by remember { mutableStateOf(true) }
    var snoozeEnabled by remember { mutableStateOf(true) }
    var snoozeMinutes by remember { mutableIntStateOf(5) }
    var maxSnoozes by remember { mutableIntStateOf(3) }

    var showScanItemDialog by remember { mutableStateOf(false) }
    var showQrPickerDialog by remember { mutableStateOf(false) }

    // Hydrate draft state whenever sheet opens
    LaunchedEffect(visible.value, editingAlarm) {
        if (visible.value) {
            val src = editingAlarm
            if (src != null) {
                hour24 = src.hour
                minute = src.minute
                repeatDays = src.repeatDays
                showCustomDays = src.repeatDays.isNotEmpty() && src.repeatDays != WEEKDAYS && src.repeatDays != EVERY_DAY
                missions = src.missions
                qrCodeId = src.qrCodeId
                scanItemName = src.scanItemName
                label = src.label
                ringtoneUri = src.ringtoneUri
                ringtoneTitle = src.ringtoneTitle
                vibrate = src.vibrate
                snoozeEnabled = src.snoozeEnabled
                snoozeMinutes = src.snoozeMinutes
                maxSnoozes = src.maxSnoozes
            } else {
                val now = LocalTime.now().plusMinutes(1)
                hour24 = now.hour
                minute = now.minute
                repeatDays = emptySet()
                showCustomDays = false
                missions = setOf(MissionType.MAKE_BED)
                qrCodeId = null
                scanItemName = null
                label = ""
                ringtoneUri = null
                ringtoneTitle = "Default alarm sound"
                vibrate = true
                snoozeEnabled = true
                snoozeMinutes = 5
                maxSnoozes = 3
            }
        }
    }

    val ringtoneLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val uri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            }
            ringtoneUri = uri?.toString()
            ringtoneTitle = if (uri == null) {
                "Silent"
            } else {
                RingtoneManager.getRingtone(context, uri)?.getTitle(context) ?: "Alarm tone"
            }
        }
    }

    val draftPreviewAlarm = remember(hour24, minute, repeatDays) {
        Alarm(id = 0L, hour = hour24, minute = minute, repeatDays = repeatDays)
    }
    val nextText = remember(draftPreviewAlarm) {
        MissionLogic.formatCountdown(MissionLogic.nextTriggerMillis(draftPreviewAlarm))
    }

    val cardFill = if (dark) Color(0xFF242424) else Color.White
    val sheetPageColors = pageColors.copy(card = cardFill)

    // Keep BottomSheet mounted at all times so COUI exit spring animations stay intact!
    BottomSheet(
        visible = visible,
        titleContent = {
            CouiText(
                text = if (editingAlarm == null) "New alarm" else "Edit alarm",
                kind = CouiTextKind.SheetTitle,
            )
        },
        leadingButton = CouiSheetButton(
            onClick = { visible.value = false },
            label = "Cancel",
            enabled = visible.value,
        ),
        trailingButton = CouiSheetButton(
            onClick = {
                val saved = Alarm(
                    id = editingAlarm?.id ?: 0L,
                    hour = hour24,
                    minute = minute,
                    enabled = true,
                    label = label.trim(),
                    repeatDays = repeatDays,
                    missions = missions,
                    qrCodeId = qrCodeId,
                    scanItemName = scanItemName,
                    ringtoneUri = ringtoneUri,
                    ringtoneTitle = ringtoneTitle,
                    vibrate = vibrate,
                    snoozeEnabled = snoozeEnabled,
                    snoozeMinutes = snoozeMinutes,
                    maxSnoozes = maxSnoozes,
                )
                onSave(saved)
                visible.value = false
            },
            label = "Done",
            enabled = visible.value,
        ),
    ) {
        ProvideCouiMenuBackdrop { sheetSource ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(sheetSource)
                .padding(bottom = 24.dp),
        ) {
            Text(
                text = nextText,
                fontSize = 13.sp,
                color = pageColors.summary,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 14.dp),
            )

            // 1. Time Wheel Picker Card (matches OPPO Clock New Alarm card with unified 28 dp corners)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clip(OwakeShapes.Card)
                    .background(cardFill)
                    .padding(vertical = 8.dp),
            ) {
                TimeWheelPickerRow(
                    hour24 = hour24,
                    minute = minute,
                    is24Hour = is24Hour,
                    onTimeChange = { h, m ->
                        hour24 = h
                        minute = m
                    },
                )
            }

            Spacer(Modifier.height(16.dp))

            // 2. Repeat Mode Capsule Pills
            val activePreset = when {
                showCustomDays -> "custom"
                repeatDays.isEmpty() -> "once"
                repeatDays == WEEKDAYS -> "weekdays"
                repeatDays == EVERY_DAY -> "everyday"
                else -> "custom"
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                RepeatChip("Ring once", activePreset == "once", accent, dark) {
                    repeatDays = emptySet()
                    showCustomDays = false
                }
                RepeatChip("Weekdays", activePreset == "weekdays", accent, dark) {
                    repeatDays = WEEKDAYS
                    showCustomDays = false
                }
                RepeatChip("Every day", activePreset == "everyday", accent, dark) {
                    repeatDays = EVERY_DAY
                    showCustomDays = false
                }
                RepeatChip("Custom", activePreset == "custom", accent, dark) {
                    showCustomDays = true
                    if (repeatDays.isEmpty()) repeatDays = WEEKDAYS
                }
            }

            AnimatedVisibility(visible = showCustomDays) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    DAY_LABELS.forEachIndexed { idx, dayText ->
                        val isoDay = idx + 1
                        val checked = isoDay in repeatDays
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(
                                    if (checked) accent else if (dark) Color(0xFF323232) else Color(0xFFE5E6E8),
                                )
                                .clickable {
                                    repeatDays = if (checked) repeatDays - isoDay else repeatDays + isoDay
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = dayText,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (checked) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    pageColors.title
                                },
                            )
                        }
                    }
                }
            }

            // 3. Wake-Up Missions Multi-Select Group
            OwakeGroup(
                title = "Wake-up missions",
                footer = if (missions.size > 1) {
                    "Randomly picks one selected mission when the alarm rings."
                } else if (missions.isEmpty()) {
                    "No mission selected — tap to dismiss."
                } else {
                    "Select 2 or more missions to randomize each morning."
                },
                colors = sheetPageColors,
            ) {
                AnimatedVisibility(visible = missions.size > 1) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp)
                            .clip(CouiCapsuleShape)
                            .background(accent.copy(alpha = if (dark) 0.18f else 0.14f))
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Shuffle,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = "Randomly picks from ${missions.size} missions",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = accent,
                        )
                    }
                }

                val selectedQrLabel = qrCodeId?.let { id ->
                    qrCodes.firstOrNull { it.id == id }?.label
                } ?: if (qrCodes.isEmpty()) "Any QR code · Add in Missions" else "Any saved code (${qrCodes.size})"

                MissionToggleRow(
                    icon = OwakeIcons.QrCode,
                    title = "Scan QR code",
                    summary = selectedQrLabel,
                    checked = MissionType.QR_CODE in missions,
                    onCheckedChange = { on ->
                        missions = if (on) missions + MissionType.QR_CODE else missions - MissionType.QR_CODE
                    },
                    onConfigureClick = if (MissionType.QR_CODE in missions) {
                        { showQrPickerDialog = true }
                    } else null,
                    colors = sheetPageColors,
                    dark = dark,
                )

                Divider(startIndent = 56.dp)

                val itemSummary = scanItemName?.let { "Target: $it" }
                    ?: "Random (${scanItems.count { it.enabled }} items)"

                MissionToggleRow(
                    icon = if (MissionType.SCAN_ITEM in missions) OwakeIcons.RecogniseObjectFilled else OwakeIcons.RecogniseObject,
                    title = "Scan item",
                    summary = itemSummary,
                    checked = MissionType.SCAN_ITEM in missions,
                    onCheckedChange = { on ->
                        missions = if (on) missions + MissionType.SCAN_ITEM else missions - MissionType.SCAN_ITEM
                    },
                    onConfigureClick = if (MissionType.SCAN_ITEM in missions) {
                        { showScanItemDialog = true }
                    } else null,
                    colors = sheetPageColors,
                    dark = dark,
                )

                Divider(startIndent = 56.dp)

                MissionToggleRow(
                    icon = Icons.Outlined.Bed,
                    title = "Make bed",
                    summary = "Checks that your bed is made",
                    checked = MissionType.MAKE_BED in missions,
                    onCheckedChange = { on ->
                        missions = if (on) missions + MissionType.MAKE_BED else missions - MissionType.MAKE_BED
                    },
                    onConfigureClick = null,
                    colors = sheetPageColors,
                    dark = dark,
                )
            }

            // 4. Alarm Details Group (matches OPPO Clock New Alarm card)
            OwakeGroup(colors = sheetPageColors) {
                CouiTextField(
                    modifier = Modifier.padding(vertical = 2.dp),
                    value = label,
                    onValueChange = { label = it },
                    placeholder = "Alarm name",
                )
                Divider()
                Item(
                    onClick = {
                        val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                            putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
                            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, true)
                            putExtra(
                                RingtoneManager.EXTRA_RINGTONE_EXISTING_URI,
                                ringtoneUri?.let(Uri::parse)
                                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
                            )
                        }
                        ringtoneLauncher.launch(intent)
                    },
                    title = { CouiText(text = "Sound", kind = CouiTextKind.ItemTitle, color = sheetPageColors.title) },
                    summary = { CouiText(text = ringtoneTitle, kind = CouiTextKind.ItemSummary, color = sheetPageColors.summary) },
                    trailing = {
                        Icon(
                            imageVector = CouiIcons.Outlined.Next,
                            contentDescription = null,
                            tint = sheetPageColors.summary,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                )
                Divider()
                val view = LocalView.current
                val vibSource = remember { MutableInteractionSource() }
                Item(
                    modifier = Modifier
                        .couiButtonFeedback(dark, vibSource, enabled = true, list = true)
                        .toggleable(
                            value = vibrate,
                            interactionSource = vibSource,
                            indication = null,
                            role = Role.Switch,
                        ) {
                            view.performCouiHapticFeedback(CouiHapticFeedback.Switch)
                            vibrate = it
                        },
                    title = { CouiText(text = "Vibrate", kind = CouiTextKind.ItemTitle, color = sheetPageColors.title) },
                    trailing = {
                        Switch(
                            checked = vibrate,
                            onCheckedChange = null,
                            onDragCheckedChange = { vibrate = it },
                            interactionSource = vibSource,
                        )
                    },
                )
                Divider()
                OwakeDropdownRow(
                    title = "Snooze",
                    options = SNOOZE_OPTIONS,
                    selectedValue = if (!snoozeEnabled) 0 else snoozeMinutes,
                    onSelect = { picked ->
                        if (picked == 0) {
                            snoozeEnabled = false
                        } else {
                            snoozeEnabled = true
                            snoozeMinutes = picked
                            maxSnoozes = if (picked == 15) 2 else 3
                        }
                    },
                    dark = dark,
                    colors = sheetPageColors,
                )
            }

            if (editingAlarm != null) {
                Spacer(Modifier.height(18.dp))
                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                    CouiButton(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            onDelete(editingAlarm.id)
                            visible.value = false
                        },
                        style = CouiButtonStyle.Secondary,
                        colors = CouiButtonDefaults.secondaryColors().copy(
                            content = MaterialTheme.colorScheme.error,
                        ),
                    ) {
                        Icon(
                            imageVector = CouiIcons.Outlined.Delete,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Delete alarm")
                    }
                }
            }
        }
        }
    }

    // Scan Item picker SingleChoiceDialog
    val itemChoices = remember(scanItems) {
        buildList {
            add(CouiSingleChoiceItem(value = "", text = "Random from list"))
            scanItems.filter { it.enabled }.forEach { entry ->
                add(CouiSingleChoiceItem(value = entry.name, text = entry.name))
            }
        }
    }
    SingleChoiceDialog(
        visible = showScanItemDialog,
        title = "Scan item target",
        items = itemChoices,
        selectedValue = scanItemName.orEmpty(),
        onItemSelected = { picked ->
            scanItemName = picked.takeIf { it.isNotBlank() }
            showScanItemDialog = false
        },
        onDismissRequest = { showScanItemDialog = false },
    )

    // QR Code target SingleChoiceDialog
    val qrChoices = remember(qrCodes) {
        buildList {
            add(CouiSingleChoiceItem(value = "__any__", text = "Any saved code"))
            qrCodes.forEach { entry ->
                add(CouiSingleChoiceItem(value = entry.id, text = entry.label))
            }
            add(CouiSingleChoiceItem(value = "__manage__", text = "Add new code..."))
        }
    }
    SingleChoiceDialog(
        visible = showQrPickerDialog,
        title = "QR code target",
        items = qrChoices,
        selectedValue = qrCodeId ?: "__any__",
        onItemSelected = { picked ->
            showQrPickerDialog = false
            when (picked) {
                "__any__" -> qrCodeId = null
                "__manage__" -> {
                    visible.value = false
                    onOpenQrManager()
                }
                else -> qrCodeId = picked
            }
        },
        onDismissRequest = { showQrPickerDialog = false },
    )
}

@Composable
private fun TimeWheelPickerRow(
    hour24: Int,
    minute: Int,
    is24Hour: Boolean,
    onTimeChange: (Int, Int) -> Unit,
) {
    val twoDigits: (Int) -> String = { String.format(Locale.getDefault(), "%02d", it) }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .couiPickerSelectionLines(CouiTheme.colorScheme.outlineVariant)
                .padding(vertical = CouiPickerDefaults.padding),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (is24Hour) {
                WheelPicker(
                    modifier = Modifier.weight(1f),
                    value = hour24,
                    onValueChange = { onTimeChange(it, minute) },
                    valueRange = 0..23,
                    label = "Hour",
                    formatter = twoDigits,
                    clockTypeface = true,
                    visualWidth = 84.dp,
                    visualAlignment = Alignment.End,
                )
                WheelPicker(
                    modifier = Modifier.weight(1f),
                    value = minute,
                    onValueChange = { onTimeChange(hour24, it) },
                    valueRange = 0..59,
                    label = "Minute",
                    repeatIntervalMillis = 100,
                    formatter = twoDigits,
                    clockTypeface = true,
                    visualWidth = 84.dp,
                    visualAlignment = Alignment.Start,
                )
            } else {
                val isPm = hour24 >= 12
                val hour12 = when (val h = hour24 % 12) {
                    0 -> 12
                    else -> h
                }
                WheelPicker(
                    modifier = Modifier.weight(1f),
                    value = hour12,
                    onValueChange = { newH12 ->
                        val h24 = (newH12 % 12) + if (isPm) 12 else 0
                        onTimeChange(h24, minute)
                    },
                    valueRange = 1..12,
                    label = "Hour",
                    formatter = { it.toString() },
                    clockTypeface = true,
                )
                WheelPicker(
                    modifier = Modifier.weight(1f),
                    value = minute,
                    onValueChange = { onTimeChange(hour24, it) },
                    valueRange = 0..59,
                    label = "Minute",
                    repeatIntervalMillis = 100,
                    formatter = twoDigits,
                    clockTypeface = true,
                )
                WheelPicker(
                    modifier = Modifier.weight(1f),
                    value = if (isPm) 1 else 0,
                    onValueChange = { newPeriod ->
                        val newH24 = (hour12 % 12) + if (newPeriod == 1) 12 else 0
                        onTimeChange(newH24, minute)
                    },
                    valueRange = 0..1,
                    wrap = false,
                    label = "AM or PM",
                    formatter = { if (it == 0) "AM" else "PM" },
                )
            }
        }
    }
}

@Composable
private fun RepeatChip(
    label: String,
    selected: Boolean,
    accent: Color,
    dark: Boolean,
    onClick: () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val bg = when {
        selected -> accent
        dark -> Color(0xFF282828)
        else -> Color(0xFFE5E6E8)
    }
    val fg = when {
        selected -> MaterialTheme.colorScheme.onPrimary
        dark -> Color(0xD9FFFFFF)
        else -> Color(0xD9000000)
    }
    Box(
        modifier = Modifier
            .clip(CouiCapsuleShape)
            .background(bg)
            .couiButtonFeedback(dark, source, enabled = true)
            .clickable(source, indication = null, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontSize = 13.5.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = fg,
        )
    }
}

@Composable
private fun MissionToggleRow(
    icon: ImageVector,
    title: String,
    summary: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    onConfigureClick: (() -> Unit)?,
    colors: com.itos.coui.layout.CouiPageColors,
    dark: Boolean,
) {
    val source = remember { MutableInteractionSource() }
    val accent = CouiTheme.colorScheme.controlAccent
    Item(
        modifier = Modifier
            .couiButtonFeedback(dark, source, enabled = true, list = true)
            .toggleable(
                value = checked,
                interactionSource = source,
                indication = null,
                role = Role.Checkbox,
                onValueChange = onCheckedChange,
            ),
        icon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (checked) accent else colors.summary,
                modifier = Modifier.size(22.dp),
            )
        },
        title = {
            CouiText(
                text = title,
                kind = CouiTextKind.ItemTitle,
                color = colors.title,
            )
        },
        summary = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CouiText(
                    text = summary,
                    kind = CouiTextKind.ItemSummary,
                    color = if (onConfigureClick != null) accent else colors.summary,
                    modifier = if (onConfigureClick != null) {
                        Modifier.clickable(onClick = onConfigureClick)
                    } else Modifier,
                )
            }
        },
        trailing = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (onConfigureClick != null) {
                    Text(
                        text = "Pick",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = accent,
                        modifier = Modifier
                            .clip(CouiCapsuleShape)
                            .background(accent.copy(alpha = if (dark) 0.16f else 0.12f))
                            .clickable(onClick = onConfigureClick)
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                }
                Checkbox(checked = checked, enabled = true)
            }
        },
    )
}
