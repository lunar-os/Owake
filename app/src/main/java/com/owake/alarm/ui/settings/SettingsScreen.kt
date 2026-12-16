package com.owake.alarm.ui.settings

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.itos.coui.effect.couiButtonFeedback
import com.itos.coui.input.CouiHapticFeedback
import com.itos.coui.input.performCouiHapticFeedback
import com.itos.coui.layout.CouiPageColors
import com.itos.coui.layout.CouiPageDefaults
import com.itos.coui.layout.Divider
import com.itos.coui.layout.Item
import com.itos.coui.scroll.rememberCouiOverscrollEffect
import com.itos.coui.switch.Switch
import com.itos.coui.text.CouiTextKind
import com.itos.coui.text.Text as CouiText
import com.itos.coui.theme.CouiTheme
import com.owake.alarm.BuildConfig
import com.owake.alarm.alarm.AlarmScheduler
import com.owake.alarm.data.AccentOption
import com.owake.alarm.data.AppIconStyle
import com.owake.alarm.data.AppSettings
import com.owake.alarm.data.ThemeMode
import com.owake.alarm.data.VisualEffectsLevel
import com.owake.alarm.ui.components.OwakeDropdownRow
import com.owake.alarm.ui.components.OwakeGroup
import com.owake.alarm.ui.theme.OwakeColors

private val RING_DURATION_OPTIONS = listOf(
    1 to "1 minute",
    5 to "5 minutes",
    10 to "10 minutes",
    15 to "15 minutes",
    20 to "20 minutes",
    30 to "30 minutes",
)

private val GRADUAL_VOLUME_OPTIONS = listOf(
    0 to "Off",
    10 to "10 seconds",
    20 to "20 seconds",
    30 to "30 seconds",
    60 to "60 seconds",
)

private val THEME_OPTIONS = listOf(
    ThemeMode.SYSTEM to "System",
    ThemeMode.LIGHT to "Light",
    ThemeMode.DARK to "Dark",
)

private val ACCENT_OPTIONS = listOf(
    AccentOption.SYSTEM to "System",
    AccentOption.CUSTOM to "Custom",
)

private val EFFECTS_OPTIONS = listOf(
    VisualEffectsLevel.FULL to "Full",
    VisualEffectsLevel.REDUCED to "Reduced",
    VisualEffectsLevel.OFF to "Off",
)

@Composable
fun SettingsTabContent(
    listState: LazyListState,
    contentPadding: PaddingValues,
    insetsToConsume: PaddingValues,
    settings: AppSettings,
    scheduler: AlarmScheduler,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
) {
    val context = LocalContext.current
    val dark = CouiTheme.isDark
    val pageColors = CouiPageDefaults.themeColors()
    val overscroll = rememberCouiOverscrollEffect()

    var permissionRefreshTick by remember { mutableIntStateOf(0) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) permissionRefreshTick++
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    val cameraPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { permissionRefreshTick++ }

    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { permissionRefreshTick++ }

    val exactAlarmOk = remember(permissionRefreshTick) { scheduler.canScheduleExactAlarms() }
    val fullScreenOk = remember(permissionRefreshTick) {
        if (Build.VERSION.SDK_INT >= 34) {
            (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).canUseFullScreenIntent()
        } else true
    }
    val batteryOk = remember(permissionRefreshTick) {
        (context.getSystemService(Context.POWER_SERVICE) as PowerManager)
            .isIgnoringBatteryOptimizations(context.packageName)
    }
    val overlayOk = remember(permissionRefreshTick) {
        Settings.canDrawOverlays(context)
    }
    val cameraOk = remember(permissionRefreshTick) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    }
    val notifOk = remember(permissionRefreshTick) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else true
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .consumeWindowInsets(insetsToConsume),
        state = listState,
        overscrollEffect = overscroll,
        contentPadding = contentPadding,
    ) {
        // 1. Alarms
        item(key = "alarms_group") {
            OwakeGroup(title = "Alarms", colors = pageColors) {
                OwakeDropdownRow(
                    title = "Ring duration",
                    options = RING_DURATION_OPTIONS,
                    selectedValue = settings.ringDurationMinutes,
                    onSelect = { minutes -> onUpdateSettings { it.copy(ringDurationMinutes = minutes) } },
                    dark = dark,
                    colors = pageColors,
                )
                Divider()
                OwakeDropdownRow(
                    title = "Gradual volume",
                    summary = "Slowly raises volume while ringing",
                    options = GRADUAL_VOLUME_OPTIONS,
                    selectedValue = settings.gradualVolumeSeconds,
                    onSelect = { secs -> onUpdateSettings { it.copy(gradualVolumeSeconds = secs) } },
                    dark = dark,
                    colors = pageColors,
                )
                Divider()
                SwitchRow(
                    title = "Block volume buttons",
                    summary = "Ignore volume keys while ringing",
                    checked = settings.blockVolumeMute,
                    onCheckedChange = { on -> onUpdateSettings { it.copy(blockVolumeMute = on) } },
                    dark = dark,
                    colors = pageColors,
                )
                Divider()
                SwitchRow(
                    title = "Math failsafe",
                    summary = "Solve 3 math problems if a mission fails",
                    checked = settings.failsafeEnabled,
                    onCheckedChange = { on -> onUpdateSettings { it.copy(failsafeEnabled = on) } },
                    dark = dark,
                    colors = pageColors,
                )
            }
        }

        // 2. Appearance (All native OPPO dropdown menus!)
        item(key = "appearance_group") {
            OwakeGroup(title = "Appearance", colors = pageColors) {
                OwakeDropdownRow(
                    title = "Theme",
                    options = THEME_OPTIONS,
                    selectedValue = settings.themeMode,
                    onSelect = { mode -> onUpdateSettings { it.copy(themeMode = mode) } },
                    dark = dark,
                    colors = pageColors,
                )
                Divider()
                OwakeDropdownRow(
                    title = "Accent color",
                    options = ACCENT_OPTIONS,
                    selectedValue = settings.accentOption,
                    onSelect = { option -> onUpdateSettings { it.copy(accentOption = option) } },
                    dark = dark,
                    colors = pageColors,
                    trailingPrefix = {
                        Box(
                            modifier = Modifier
                                .size(15.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                                .border(
                                    width = 0.75.dp,
                                    color = if (dark) Color(0x38FFFFFF) else Color(0x26000000),
                                    shape = CircleShape,
                                ),
                        )
                    },
                )
                AnimatedVisibility(
                    visible = settings.accentOption == AccentOption.CUSTOM,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut(),
                ) {
                    Column(
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 14.dp),
                    ) {
                        AccentColorPickerPanel(
                            colorArgb = settings.customAccentArgb,
                            colors = pageColors,
                            onColorChange = { argb ->
                                onUpdateSettings {
                                    it.copy(
                                        accentOption = AccentOption.CUSTOM,
                                        customAccentArgb = argb,
                                    )
                                }
                            },
                        )
                    }
                }
                Divider()
                OwakeDropdownRow(
                    title = "Visual effects",
                    summary = "Frosted blur and luminous highlights",
                    options = EFFECTS_OPTIONS,
                    selectedValue = settings.visualEffects,
                    onSelect = { level -> onUpdateSettings { it.copy(visualEffects = level) } },
                    dark = dark,
                    colors = pageColors,
                )
                Divider()
                AppIconPickerSection(
                    selectedIcon = settings.appIcon,
                    dark = dark,
                    colors = pageColors,
                    onSelectIcon = { style ->
                        if (style != settings.appIcon) {
                            onUpdateSettings { it.copy(appIcon = style) }
                            AppIconManager.applyIcon(context, style)
                        }
                    },
                )
            }
        }

        // 3. Alarm Reliability
        item(key = "reliability_group") {
            OwakeGroup(
                title = "Alarm reliability",
                footer = "Keep these allowed so ColorOS doesn't delay or silence alarms overnight.",
                colors = pageColors,
            ) {
                PermissionRow(
                    title = "Exact alarms",
                    summary = if (exactAlarmOk) "Allowed" else "Tap to allow exact scheduling",
                    granted = exactAlarmOk,
                    dark = dark,
                    colors = pageColors,
                    onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            context.startActivity(
                                Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                    data = Uri.parse("package:${context.packageName}")
                                },
                            )
                        }
                    },
                )
                Divider()
                PermissionRow(
                    title = "Lock-screen alerts",
                    summary = if (fullScreenOk) "Allowed" else "Tap to allow full-screen alarms",
                    granted = fullScreenOk,
                    dark = dark,
                    colors = pageColors,
                    onClick = {
                        if (Build.VERSION.SDK_INT >= 34) {
                            context.startActivity(
                                Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT).apply {
                                    data = Uri.parse("package:${context.packageName}")
                                },
                            )
                        }
                    },
                )
                Divider()
                PermissionRow(
                    title = "Unrestricted battery",
                    summary = if (batteryOk) "Allowed" else "Tap to prevent background freeze",
                    granted = batteryOk,
                    dark = dark,
                    colors = pageColors,
                    onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                                    data = Uri.parse("package:${context.packageName}")
                                },
                            )
                        }.onFailure {
                            context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                        }
                    },
                )
                Divider()
                PermissionRow(
                    title = "Keep alarm on top",
                    summary = if (overlayOk) "Allowed" else "Tap to block swiping away alarms",
                    granted = overlayOk,
                    dark = dark,
                    colors = pageColors,
                    onClick = {
                        context.startActivity(
                            Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION).apply {
                                data = Uri.parse("package:${context.packageName}")
                            },
                        )
                    },
                )
                Divider()
                PermissionRow(
                    title = "Camera",
                    summary = if (cameraOk) "Allowed" else "Tap to allow mission scanning",
                    granted = cameraOk,
                    dark = dark,
                    colors = pageColors,
                    onClick = { cameraPermLauncher.launch(Manifest.permission.CAMERA) },
                )
                Divider()
                PermissionRow(
                    title = "Notifications",
                    summary = if (notifOk) "Allowed" else "Tap to allow alarm alerts",
                    granted = notifOk,
                    dark = dark,
                    colors = pageColors,
                    onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                )
            }
        }

        // 4. About
        item(key = "about_group") {
            OwakeGroup(title = "About", colors = pageColors) {
                Item(
                    title = { CouiText(text = "Version", kind = CouiTextKind.ItemTitle, color = pageColors.title) },
                    summary = {
                        CouiText(
                            text = BuildConfig.VERSION_NAME,
                            kind = CouiTextKind.ItemSummary,
                            color = pageColors.summary,
                        )
                    },
                )
                Divider()
                Item(
                    title = { CouiText(text = "Privacy", kind = CouiTextKind.ItemTitle, color = pageColors.title) },
                    summary = {
                        CouiText(
                            text = "100% offline · No ads or tracking",
                            kind = CouiTextKind.ItemSummary,
                            color = pageColors.summary,
                        )
                    },
                )
            }
        }
    }
}

@Composable
private fun SwitchRow(
    title: String,
    summary: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    dark: Boolean,
    colors: CouiPageColors,
) {
    val view = LocalView.current
    val source = remember { MutableInteractionSource() }
    Item(
        modifier = Modifier
            .couiButtonFeedback(dark, source, enabled = true, list = true)
            .toggleable(
                value = checked,
                interactionSource = source,
                indication = null,
                role = Role.Switch,
            ) { next ->
                view.performCouiHapticFeedback(CouiHapticFeedback.Switch)
                onCheckedChange(next)
            },
        title = { CouiText(text = title, kind = CouiTextKind.ItemTitle, color = colors.title) },
        summary = { CouiText(text = summary, kind = CouiTextKind.ItemSummary, color = colors.summary) },
        trailing = {
            Switch(
                checked = checked,
                onCheckedChange = null,
                onDragCheckedChange = onCheckedChange,
                interactionSource = source,
            )
        },
    )
}

@Composable
private fun PermissionRow(
    title: String,
    summary: String,
    granted: Boolean,
    dark: Boolean,
    colors: CouiPageColors,
    onClick: () -> Unit,
) {
    val tint = if (granted) {
        if (dark) OwakeColors.SuccessDark else OwakeColors.SuccessLight
    } else {
        if (dark) OwakeColors.AccentAmberDark else OwakeColors.AccentAmberLight
    }
    Item(
        onClick = onClick,
        title = { CouiText(text = title, kind = CouiTextKind.ItemTitle, color = colors.title) },
        summary = { CouiText(text = summary, kind = CouiTextKind.ItemSummary, color = colors.summary) },
        trailing = {
            Icon(
                imageVector = if (granted) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline,
                contentDescription = if (granted) "Allowed" else "Needs attention",
                tint = tint,
                modifier = Modifier.size(22.dp),
            )
        },
    )
}

@Composable
private fun AppIconPickerSection(
    selectedIcon: AppIconStyle,
    dark: Boolean,
    colors: CouiPageColors,
    onSelectIcon: (AppIconStyle) -> Unit,
) {
    val activeOption = remember(selectedIcon) { AppIconManager.optionFor(selectedIcon) }
    val lightOptions = remember { AppIconManager.options.filter { !it.isDark } }
    val darkOptions = remember { AppIconManager.options.filter { it.isDark } }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            CouiText(
                text = "App icon",
                kind = CouiTextKind.ItemTitle,
                color = colors.title,
            )
            Text(
                text = activeOption.displayName,
                fontSize = 13.sp,
                color = colors.summary,
            )
        }

        Spacer(Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            lightOptions.forEach { option ->
                AppIconTile(
                    option = option,
                    selected = option.style == selectedIcon,
                    dark = dark,
                    colors = colors,
                    onClick = { onSelectIcon(option.style) },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            darkOptions.forEach { option ->
                AppIconTile(
                    option = option,
                    selected = option.style == selectedIcon,
                    dark = dark,
                    colors = colors,
                    onClick = { onSelectIcon(option.style) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun AppIconTile(
    option: AppIconOption,
    selected: Boolean,
    dark: Boolean,
    colors: CouiPageColors,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val source = remember { MutableInteractionSource() }
    val accent = CouiTheme.colorScheme.controlAccent
    val ringColor by animateColorAsState(
        targetValue = if (selected) accent else Color.Transparent,
        animationSpec = tween(180),
        label = "icon_ring",
    )
    val tileBg by animateColorAsState(
        targetValue = if (selected) accent.copy(alpha = if (dark) 0.14f else 0.12f) else Color.Transparent,
        animationSpec = tween(180),
        label = "icon_tile_bg",
    )
    val hairline = if (option.isDark) {
        if (dark) Color(0x28FFFFFF) else Color(0x1F000000)
    } else {
        if (dark) Color(0x18FFFFFF) else Color(0x1C000000)
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .couiButtonFeedback(dark, source, enabled = true, list = false)
            .clickable(
                interactionSource = source,
                indication = null,
                onClick = {
                    view.performCouiHapticFeedback(CouiHapticFeedback.Switch)
                    onClick()
                },
            )
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(17.dp))
                .background(tileBg)
                .border(width = 2.dp, color = ringColor, shape = RoundedCornerShape(17.dp))
                .padding(4.dp),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(id = option.previewRes),
                contentDescription = option.displayName,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(50.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .border(width = 0.5.dp, color = hairline, shape = RoundedCornerShape(13.dp)),
            )
        }
        Spacer(Modifier.height(5.dp))
        Text(
            text = option.shortName,
            fontSize = 11.5.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) colors.title else colors.summary,
            maxLines = 1,
        )
    }
}
