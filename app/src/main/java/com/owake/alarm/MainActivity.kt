package com.owake.alarm

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar as M3NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.itos.coui.effect.CouiFloatingRenderer
import com.itos.coui.effect.couiButtonFeedback
import com.itos.coui.effect.couiGlassPanel
import com.itos.coui.floatingactionbutton.Fab
import com.itos.coui.icons.CouiIcons
import com.itos.coui.layout.CouiPageDefaults
import com.itos.coui.layout.Scaffold
import com.itos.coui.menu.CouiMenuItem
import com.itos.coui.menu.Menu
import com.itos.coui.menu.ProvideCouiMenuBackdrop
import com.itos.coui.navigation.CouiNavigationBarDefaults
import com.itos.coui.navigation.CouiNavigationItem
import com.itos.coui.navigation.NavigationBar
import com.itos.coui.shape.CouiShape
import com.itos.coui.theme.CouiTheme
import com.itos.coui.topappbar.CouiTopAppBarDefaults
import com.itos.coui.topappbar.LargeTopAppBar
import com.itos.coui.topappbar.TopAppBarButton
import com.owake.alarm.alarm.AlarmService
import com.owake.alarm.data.Alarm
import com.owake.alarm.data.AlarmSortOrder
import com.owake.alarm.data.AppSettings
import com.owake.alarm.data.MissionLogic
import com.owake.alarm.data.WakeStreakStats
import com.owake.alarm.ui.components.OwakeIcons
import com.owake.alarm.ui.editor.AlarmEditorSheet
import com.owake.alarm.ui.home.AlarmListTabContent
import com.owake.alarm.ui.missions.MissionsTabContent
import com.owake.alarm.ui.settings.QrManagerSheet
import com.owake.alarm.ui.settings.ScanItemsSheet
import com.owake.alarm.ui.settings.SettingsTabContent
import com.owake.alarm.ui.settings.VisionTestBenchSheet
import com.owake.alarm.ui.theme.OwakeTheme
import com.owake.alarm.ui.theme.resolveIsDark
import com.owake.alarm.vision.ModelDownloadState
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = OwakeApp.get(this)

        setContent {
            val alarms by app.repository.alarmsFlow.collectAsState(initial = emptyList())
            val qrCodes by app.repository.qrCodesFlow.collectAsState(initial = emptyList())
            val scanItems by app.repository.scanItemsFlow.collectAsState(initial = emptyList())
            val settings by app.repository.settingsFlow.collectAsState(initial = AppSettings())
            val wakeStats by app.repository.wakeStatsFlow.collectAsState(initial = WakeStreakStats())
            val modelStates by app.modelDownloadManager.states.collectAsState()
            val engineStatus by app.visionEngine.status.collectAsState()

            val isDark = resolveIsDark(settings.themeMode)
            LaunchedEffect(isDark) {
                enableEdgeToEdge(
                    statusBarStyle = if (isDark) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                    },
                    navigationBarStyle = if (isDark) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                    },
                )
            }

            val scope = rememberCoroutineScope()
            // HorizontalPager supports interactive swiping; tapping tabs jumps + crisp-fades directly!
            val pagerState = rememberPagerState(initialPage = 0, pageCount = { 3 })
            val currentTab = pagerState.currentPage
            val targetTab = pagerState.targetPage
            val tabJumpAlpha = remember { Animatable(1f) }

            fun jumpToTab(idx: Int) {
                if (idx == pagerState.currentPage) return
                scope.launch {
                    tabJumpAlpha.snapTo(0.82f)
                    pagerState.scrollToPage(idx)
                    tabJumpAlpha.animateTo(1f, tween(130))
                }
            }

            var editMode by remember { mutableStateOf(false) }
            var selectedIds by remember { mutableStateOf(emptySet<Long>()) }
            var sortMenuExpanded by remember { mutableStateOf(false) }

            val editorSheetVisible = remember { mutableStateOf(false) }
            var editingAlarm by remember { mutableStateOf<Alarm?>(null) }
            val qrSheetVisible = remember { mutableStateOf(false) }
            val scanItemsSheetVisible = remember { mutableStateOf(false) }
            val visionBenchVisible = remember { mutableStateOf(false) }

            val hasVisionModel = remember(modelStates) {
                modelStates.values.any { it is ModelDownloadState.Ready }
            }

            LaunchedEffect(currentTab) {
                if (currentTab != 0 && editMode) {
                    editMode = false
                    selectedIds = emptySet()
                }
                if (currentTab != 0 && sortMenuExpanded) {
                    sortMenuExpanded = false
                }
            }

            BackHandler(enabled = editMode || currentTab != 0) {
                if (editMode) {
                    editMode = false
                    selectedIds = emptySet()
                } else {
                    jumpToTab(0)
                }
            }

            val wandOutlined = CouiIcons.Outlined.WandSpark
            val wandFilled = CouiIcons.Filled.WandSpark
            val settingOutlined = CouiIcons.Outlined.Setting
            val settingFilled = CouiIcons.Filled.Setting
            val navItems = remember(wandOutlined, wandFilled, settingOutlined, settingFilled) {
                listOf(
                    CouiNavigationItem("Alarm", OwakeIcons.AlarmOutlined, OwakeIcons.AlarmFilled),
                    CouiNavigationItem("Missions", wandOutlined, wandFilled),
                    CouiNavigationItem("Settings", settingOutlined, settingFilled),
                )
            }

            val sortMenuItems = remember(settings.alarmSortOrder) {
                AlarmSortOrder.entries.map { order ->
                    CouiMenuItem(
                        value = order,
                        text = MissionLogic.sortOrderLabel(order),
                        selected = order == settings.alarmSortOrder,
                    )
                }
            }

            fun triggerTestAlarm() {
                val sampleId = alarms.firstOrNull { it.enabled }?.id
                    ?: alarms.firstOrNull()?.id
                    ?: -1L
                AlarmService.startForAlarm(
                    context = this@MainActivity,
                    alarmId = sampleId,
                    snoozeCount = 0,
                    isTest = true,
                )
            }

            OwakeTheme(settings = settings) {
                ProvideCouiMenuBackdrop(isolateContent = false) { windowSource ->
                    Box(modifier = Modifier.fillMaxSize().then(windowSource)) {
                        val pageColors = CouiPageDefaults.themeColors()
                        val density = LocalDensity.current

                        val alarmListState = rememberLazyListState()
                        val missionsListState = rememberLazyListState()
                        val settingsListState = rememberLazyListState()

                        val activeListState = when (currentTab) {
                            0 -> alarmListState
                            1 -> missionsListState
                            else -> settingsListState
                        }
                        val scrollBehavior = CouiTopAppBarDefaults.exitUntilCollapsedScrollBehavior(activeListState)

                        val allSelected = alarms.isNotEmpty() && selectedIds.size == alarms.size

                        // Stable independent CouiFloatingRenderers for NavigationBar and Edit Mode Delete pill
                        val navRenderer = remember {
                            if (Build.VERSION.SDK_INT >= 34) {
                                runCatching { CouiFloatingRenderer() }.getOrNull()
                            } else null
                        }
                        val deletePillRenderer = remember {
                            if (Build.VERSION.SDK_INT >= 34) {
                                runCatching { CouiFloatingRenderer.standalone() }.getOrNull()
                            } else null
                        }

                        Scaffold(
                            modifier = Modifier
                                .fillMaxSize()
                                .nestedScroll(scrollBehavior.nestedScrollConnection),
                            containerColor = pageColors.background,
                            topBar = {
                                val titleText = when {
                                    targetTab == 0 && editMode -> {
                                        if (selectedIds.isEmpty()) "Select alarms" else "${selectedIds.size} selected"
                                    }
                                    targetTab == 0 -> "Owake"
                                    targetTab == 1 -> "Missions"
                                    else -> "Settings"
                                }
                                LargeTopAppBar(
                                    title = {
                                        // Sequential crossfade with clip=false: zero overlap & zero letter clipping!
                                        AnimatedContent(
                                            targetState = titleText,
                                            modifier = Modifier.fillMaxWidth(),
                                            transitionSpec = {
                                                (fadeIn(tween(170, delayMillis = 70)) togetherWith fadeOut(tween(65)))
                                                    .using(SizeTransform(clip = false))
                                            },
                                            label = "top_bar_title",
                                        ) { label ->
                                            Text(
                                                text = label,
                                                fontWeight = FontWeight.SemiBold,
                                                letterSpacing = (-0.4).sp,
                                                maxLines = 1,
                                            )
                                        }
                                    },
                                    navigationIcon = {
                                        AnimatedVisibility(
                                            visible = targetTab == 0 && editMode,
                                            enter = fadeIn(tween(170, delayMillis = 70)) + scaleIn(spring(dampingRatio = 0.80f, stiffness = 440f), initialScale = 0.88f),
                                            exit = fadeOut(tween(75)) + scaleOut(tween(80), targetScale = 0.88f),
                                        ) {
                                            TopTextPill(
                                                label = "Done",
                                                onClick = {
                                                    editMode = false
                                                    selectedIds = emptySet()
                                                },
                                            )
                                        }
                                    },
                                    scrollBehavior = scrollBehavior,
                                    actions = {
                                        AnimatedVisibility(
                                            visible = targetTab == 0 && alarms.isNotEmpty(),
                                            enter = fadeIn(tween(150)),
                                            exit = fadeOut(tween(90)),
                                        ) {
                                            AnimatedContent(
                                                targetState = editMode,
                                                transitionSpec = {
                                                    ((fadeIn(tween(170, delayMillis = 70)) + scaleIn(spring(dampingRatio = 0.80f, stiffness = 440f), initialScale = 0.88f)) togetherWith
                                                        (fadeOut(tween(65)) + scaleOut(tween(75), targetScale = 0.88f)))
                                                        .using(SizeTransform(clip = false))
                                                },
                                                contentAlignment = Alignment.CenterEnd,
                                                label = "top_bar_actions",
                                            ) { isEditing ->
                                                if (isEditing) {
                                                    TopTextPill(
                                                        label = if (allSelected) "Deselect all" else "Select all",
                                                        enabled = alarms.isNotEmpty(),
                                                        onClick = {
                                                            selectedIds = if (allSelected) {
                                                                emptySet()
                                                            } else {
                                                                alarms.map { it.id }.toSet()
                                                            }
                                                        },
                                                    )
                                                } else {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                    ) {
                                                        // Sort dropdown button next to Edit
                                                        Box {
                                                            TopActionCircle(
                                                                onClick = { sortMenuExpanded = true },
                                                            ) {
                                                                Icon(
                                                                    imageVector = if (sortMenuExpanded) CouiIcons.Filled.ListFilter else CouiIcons.Outlined.ListFilter,
                                                                    contentDescription = "Sort alarms",
                                                                )
                                                            }
                                                            Menu(
                                                                expanded = sortMenuExpanded,
                                                                onDismissRequest = { sortMenuExpanded = false },
                                                                items = sortMenuItems,
                                                                showSelectionCheckmark = true,
                                                                offset = DpOffset(0.dp, 6.dp),
                                                                onItemClick = { item ->
                                                                    sortMenuExpanded = false
                                                                    scope.launch {
                                                                        app.repository.updateSettings {
                                                                            it.copy(alarmSortOrder = item.value)
                                                                        }
                                                                    }
                                                                },
                                                            )
                                                        }

                                                        TopActionCircle(
                                                            onClick = {
                                                                sortMenuExpanded = false
                                                                editMode = true
                                                                selectedIds = emptySet()
                                                            },
                                                        ) {
                                                            Icon(
                                                                imageVector = CouiIcons.Outlined.Pen,
                                                                contentDescription = "Edit alarms",
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    },
                                )
                            },
                            floatingActionButton = {
                                AnimatedVisibility(
                                    visible = targetTab == 0 && !editMode,
                                    enter = fadeIn(tween(180)) + scaleIn(spring(dampingRatio = 0.75f, stiffness = 400f), initialScale = 0.82f),
                                    exit = fadeOut(tween(140)) + scaleOut(tween(160), targetScale = 0.82f),
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(bottom = 14.dp),
                                ) {
                                    if (Build.VERSION.SDK_INT >= 34) {
                                        Fab(
                                            onClick = {
                                                editingAlarm = null
                                                editorSheetVisible.value = true
                                            },
                                        ) {
                                            Icon(
                                                imageVector = CouiIcons.Filled.Add,
                                                contentDescription = "Add alarm",
                                                modifier = Modifier.size(26.dp),
                                            )
                                        }
                                    } else {
                                        FloatingActionButton(
                                            onClick = {
                                                editingAlarm = null
                                                editorSheetVisible.value = true
                                            },
                                            shape = CircleShape,
                                            containerColor = MaterialTheme.colorScheme.primary,
                                            contentColor = MaterialTheme.colorScheme.onPrimary,
                                        ) {
                                            Icon(
                                                imageVector = CouiIcons.Filled.Add,
                                                contentDescription = "Add alarm",
                                                modifier = Modifier.size(26.dp),
                                            )
                                        }
                                    }
                                }
                            },
                            bottomBar = {
                                Box(
                                    modifier = Modifier.fillMaxWidth(),
                                    contentAlignment = Alignment.BottomCenter,
                                ) {
                                    // Authentic ColorOS 17 floating frosted glass NavigationBar
                                    // Swiping pager slides smoothly; tapping tabs jumps/fades straight there!
                                    if (Build.VERSION.SDK_INT >= 34 && navRenderer != null) {
                                        NavigationBar(
                                            renderer = navRenderer,
                                            items = navItems,
                                            selectedIndex = targetTab,
                                            visible = !editMode,
                                            onSelection = ::jumpToTab,
                                        )
                                    } else if (!editMode) {
                                        M3NavigationBar {
                                            navItems.forEachIndexed { idx, item ->
                                                NavigationBarItem(
                                                    selected = targetTab == idx,
                                                    onClick = { jumpToTab(idx) },
                                                    icon = {
                                                        Icon(
                                                            imageVector = if (targetTab == idx) item.selectedIcon else item.icon,
                                                            contentDescription = item.title,
                                                        )
                                                    },
                                                    label = { Text(item.title) },
                                                )
                                            }
                                        }
                                    }

                                    // Exact OPPO Clock Edit Mode floating frosted glass Delete pill
                                    // Pure scale+fade with slight stagger (no slide clipping, no nav-bar collision!)
                                    AnimatedVisibility(
                                        visible = editMode,
                                        enter = fadeIn(tween(180, delayMillis = 75)) + scaleIn(spring(dampingRatio = 0.80f, stiffness = 440f), initialScale = 0.88f),
                                        exit = fadeOut(tween(90)) + scaleOut(tween(100), targetScale = 0.88f),
                                        modifier = Modifier.align(Alignment.BottomCenter),
                                    ) {
                                        val dark = CouiTheme.isDark
                                        val hasSelection = selectedIds.isNotEmpty()
                                        val pillShape = remember { CouiShape(31.dp, 2f) }
                                        val deleteSource = remember { MutableInteractionSource() }
                                        val contentColor = if (hasSelection) {
                                            CouiTheme.colorScheme.onSurface
                                        } else {
                                            CouiTheme.colorScheme.onSurface.copy(alpha = 0.36f)
                                        }
                                        val glassMaterial = if (Build.VERSION.SDK_INT >= 34) {
                                            CouiNavigationBarDefaults.material(dark = dark)
                                        } else null
                                        val glassSurfaceModifier = if (Build.VERSION.SDK_INT >= 34 && deletePillRenderer != null && glassMaterial != null) {
                                            Modifier
                                                .width(178.dp)
                                                .height(62.dp)
                                                .couiGlassPanel(
                                                    renderer = deletePillRenderer,
                                                    dark = dark,
                                                    shape = pillShape,
                                                    material = glassMaterial,
                                                )
                                                .clip(pillShape)
                                        } else {
                                            Modifier
                                                .width(178.dp)
                                                .height(62.dp)
                                                .clip(pillShape)
                                                .background(if (dark) Color(0xE6222222) else Color(0xF2FFFFFF))
                                        }

                                        Box(
                                            modifier = Modifier
                                                .navigationBarsPadding()
                                                .padding(horizontal = 24.dp, vertical = 14.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Box(
                                                modifier = glassSurfaceModifier
                                                    .couiButtonFeedback(
                                                        dark = dark,
                                                        interactionSource = deleteSource,
                                                        enabled = hasSelection,
                                                    )
                                                    .clickable(
                                                        interactionSource = deleteSource,
                                                        indication = null,
                                                        enabled = hasSelection,
                                                        role = Role.Button,
                                                    ) {
                                                        val toDelete = selectedIds
                                                        scope.launch {
                                                            toDelete.forEach { app.scheduler.cancel(it) }
                                                            app.repository.deleteAlarms(toDelete)
                                                        }
                                                        selectedIds = emptySet()
                                                        editMode = false
                                                    },
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Column(
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    verticalArrangement = Arrangement.Center,
                                                ) {
                                                    Icon(
                                                        imageVector = if (hasSelection) CouiIcons.Filled.Delete else CouiIcons.Outlined.Delete,
                                                        contentDescription = null,
                                                        tint = contentColor,
                                                        modifier = Modifier.size(22.dp),
                                                    )
                                                    Spacer(Modifier.height(2.dp))
                                                    Text(
                                                        text = "Delete",
                                                        fontSize = 11.5.sp,
                                                        lineHeight = 14.sp,
                                                        fontWeight = FontWeight.Medium,
                                                        color = contentColor,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            },
                        ) { insets ->
                            val topAdjusted = remember(scrollBehavior.state, insets, density) {
                                scrollBehavior.state.contentPadding(insets, density)
                            }
                            val alarmPadding = PaddingValues(
                                top = topAdjusted.calculateTopPadding(),
                                bottom = topAdjusted.calculateBottomPadding() + 96.dp,
                            )
                            val secondaryPadding = PaddingValues(
                                top = topAdjusted.calculateTopPadding(),
                                bottom = topAdjusted.calculateBottomPadding() + 28.dp,
                            )

                            HorizontalPager(
                                state = pagerState,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer { alpha = tabJumpAlpha.value },
                                userScrollEnabled = !editMode,
                                beyondViewportPageCount = 0,
                            ) { page ->
                                when (page) {
                                    0 -> AlarmListTabContent(
                                        listState = alarmListState,
                                        contentPadding = alarmPadding,
                                        insetsToConsume = insets,
                                        alarms = alarms,
                                        settings = settings,
                                        hasVisionModel = hasVisionModel,
                                        editMode = editMode,
                                        selectedIds = selectedIds,
                                        onEditAlarm = { alarm ->
                                            editingAlarm = alarm
                                            editorSheetVisible.value = true
                                        },
                                        onToggleAlarm = { alarm, enabled ->
                                            scope.launch {
                                                val updated = app.repository.setAlarmEnabled(alarm.id, enabled)
                                                if (updated != null) app.scheduler.schedule(updated)
                                            }
                                        },
                                        onEnterEditWith = { id ->
                                            editMode = true
                                            selectedIds = setOf(id)
                                        },
                                        onToggleSelect = { id ->
                                            selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id
                                        },
                                        onOpenVisionSetup = { visionBenchVisible.value = true },
                                    )

                                    1 -> MissionsTabContent(
                                        listState = missionsListState,
                                        contentPadding = secondaryPadding,
                                        insetsToConsume = insets,
                                        settings = settings,
                                        qrCodes = qrCodes,
                                        scanItems = scanItems,
                                        modelStates = modelStates,
                                        wakeStats = wakeStats,
                                        onOpenVisionBench = { visionBenchVisible.value = true },
                                        onOpenQrManager = { qrSheetVisible.value = true },
                                        onOpenScanItems = { scanItemsSheetVisible.value = true },
                                        onTestRingAlarm = ::triggerTestAlarm,
                                        onClearWakeStats = {
                                            scope.launch { app.repository.clearWakeStats() }
                                        },
                                    )

                                    else -> SettingsTabContent(
                                        listState = settingsListState,
                                        contentPadding = secondaryPadding,
                                        insetsToConsume = insets,
                                        settings = settings,
                                        scheduler = app.scheduler,
                                        onUpdateSettings = { transform ->
                                            scope.launch { app.repository.updateSettings(transform) }
                                        },
                                    )
                                }
                            }
                        }

                        // Persistent COUI frosted bottom sheets
                        AlarmEditorSheet(
                            visible = editorSheetVisible,
                            editingAlarm = editingAlarm,
                            settings = settings,
                            qrCodes = qrCodes,
                            scanItems = scanItems,
                            onSave = { saved ->
                                scope.launch {
                                    val persisted = app.repository.upsertAlarm(saved)
                                    app.scheduler.schedule(persisted)
                                }
                            },
                            onDelete = { id ->
                                scope.launch {
                                    app.scheduler.cancel(id)
                                    app.repository.deleteAlarms(setOf(id))
                                }
                            },
                            onOpenQrManager = { qrSheetVisible.value = true },
                        )

                        QrManagerSheet(
                            visible = qrSheetVisible,
                            qrCodes = qrCodes,
                            onAddQr = { label, value ->
                                scope.launch { app.repository.addQrCode(label, value) }
                            },
                            onDeleteQr = { id ->
                                scope.launch { app.repository.deleteQrCode(id) }
                            },
                        )

                        ScanItemsSheet(
                            visible = scanItemsSheetVisible,
                            items = scanItems,
                            onAddItem = { name ->
                                scope.launch { app.repository.addScanItem(name) }
                            },
                            onToggleItem = { id, enabled ->
                                scope.launch { app.repository.toggleScanItem(id, enabled) }
                            },
                            onDeleteItem = { id ->
                                scope.launch { app.repository.deleteScanItem(id) }
                            },
                        )

                        VisionTestBenchSheet(
                            visible = visionBenchVisible,
                            settings = settings,
                            modelStates = modelStates,
                            engineStatus = engineStatus,
                            downloadManager = app.modelDownloadManager,
                            visionEngine = app.visionEngine,
                            onSelectModel = { modelId ->
                                scope.launch {
                                    app.repository.updateSettings { it.copy(selectedVisionModelId = modelId) }
                                }
                            },
                            onToggleGpu = { gpu ->
                                scope.launch {
                                    app.repository.updateSettings { it.copy(preferGpuInference = gpu) }
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

@androidx.compose.runtime.Composable
private fun TopActionCircle(
    onClick: () -> Unit,
    content: @androidx.compose.runtime.Composable () -> Unit,
) {
    if (Build.VERSION.SDK_INT >= 34) {
        TopAppBarButton(onClick = onClick) { content() }
    } else {
        IconButton(onClick = onClick, content = content)
    }
}

@androidx.compose.runtime.Composable
private fun TopTextPill(
    label: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    if (Build.VERSION.SDK_INT >= 34) {
        TopAppBarButton(onClick = onClick, enabled = enabled, text = true) {
            Text(text = label, maxLines = 1)
        }
    } else {
        TextButton(onClick = onClick, enabled = enabled) {
            Text(text = label, maxLines = 1)
        }
    }
}
