package com.owake.alarm.alarm

import android.app.KeyguardManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.itos.coui.menu.ProvideCouiMenuBackdrop
import com.owake.alarm.OwakeApp
import com.owake.alarm.data.AppSettings
import com.owake.alarm.ui.mission.EmergencyFailsafeDialog
import com.owake.alarm.ui.mission.MissionCameraScreen
import com.owake.alarm.ui.mission.RingingScreen
import com.owake.alarm.ui.theme.OwakeTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AlarmRingActivity : ComponentActivity() {

    @Volatile
    private var blockVolumeKeys: Boolean = true

    @Volatile
    private var finishingLegitimately: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setShowWhenLocked(true)
        setTurnScreenOn(true)
        window.addFlags(
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_ALLOW_LOCK_WHILE_SCREEN_ON,
        )

        // Sticky immersive navigation bar makes accidental swipe-home gestures much harder
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.navigationBars())
        }

        val app = OwakeApp.get(this)

        setContent {
            val ringingState by AlarmService.ringingState.collectAsState()
            val settings by app.repository.settingsFlow.collectAsState(initial = AppSettings())
            val visionStatus by app.visionEngine.status.collectAsState()

            LaunchedEffect(settings.blockVolumeMute) {
                blockVolumeKeys = settings.blockVolumeMute
            }

            LaunchedEffect(ringingState) {
                if (ringingState == null) {
                    finishingLegitimately = true
                    finish()
                }
            }

            var inMissionCamera by remember { mutableStateOf(false) }
            var showFailsafe by remember { mutableStateOf(false) }
            val ringStartMs = remember { System.currentTimeMillis() }

            fun recordDismissIfReal(plan: com.owake.alarm.data.ActiveMissionPlan) {
                if (!plan.isTestRun) {
                    val elapsedSec = ((System.currentTimeMillis() - ringStartMs) / 1000L).toInt().coerceAtLeast(1)
                    CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                        app.repository.recordWakeCompletion(
                            missionType = plan.missionType,
                            dismissDurationSeconds = elapsedSec,
                        )
                    }
                }
            }

            // Block back gesture from escaping a ringing alarm
            BackHandler(enabled = true) {
                if (inMissionCamera) {
                    inMissionCamera = false
                }
            }

            OwakeTheme(settings = settings, forceDark = true) {
                ProvideCouiMenuBackdrop(isolateContent = false) { windowSource ->
                    Box(modifier = Modifier.fillMaxSize().then(windowSource)) {
                        val active = ringingState
                        if (active != null) {
                            if (inMissionCamera && active.plan.missionType != null) {
                                MissionCameraScreen(
                                    plan = active.plan,
                                    settings = settings,
                                    isAudioPaused = active.isAudioPausedForCheck,
                                    pauseSecondsLeft = active.checkPauseSecondsLeft,
                                    visionEngine = app.visionEngine,
                                    onBackToRing = { inMissionCamera = false },
                                    onMissionPassed = {
                                        recordDismissIfReal(active.plan)
                                        finishingLegitimately = true
                                        AlarmService.dismiss(this@AlarmRingActivity)
                                        finish()
                                    },
                                    onOpenFailsafe = { showFailsafe = true },
                                )
                            } else {
                                RingingScreen(
                                    plan = active.plan,
                                    visionStatus = visionStatus,
                                    failsafeEnabled = settings.failsafeEnabled,
                                    onStartMission = {
                                        requestKeyguardUnlockIfNeeded()
                                        inMissionCamera = true
                                    },
                                    onDismissDirect = {
                                        recordDismissIfReal(active.plan)
                                        finishingLegitimately = true
                                        AlarmService.dismiss(this@AlarmRingActivity)
                                        finish()
                                    },
                                    onSnooze = {
                                        finishingLegitimately = true
                                        AlarmService.snooze(this@AlarmRingActivity)
                                        finish()
                                    },
                                    onOpenFailsafe = { showFailsafe = true },
                                )
                            }
                        }

                        EmergencyFailsafeDialog(
                            visible = showFailsafe,
                            onDismissRequest = { showFailsafe = false },
                            onSolved = {
                                showFailsafe = false
                                finishingLegitimately = true
                                AlarmService.dismiss(this@AlarmRingActivity)
                                finish()
                            },
                        )
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        AlarmService.isRingActivityVisible = true
    }

    override fun onPause() {
        super.onPause()
        AlarmService.isRingActivityVisible = false
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        // If user swipes Home / Recents while alarm is still ringing, bounce right back!
        if (!finishingLegitimately && AlarmService.ringingState.value != null) {
            val bounce = Intent(this, AlarmRingActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            runCatching { startActivity(bounce) }
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (blockVolumeKeys && (
                keyCode == KeyEvent.KEYCODE_VOLUME_DOWN ||
                    keyCode == KeyEvent.KEYCODE_VOLUME_UP ||
                    keyCode == KeyEvent.KEYCODE_VOLUME_MUTE
                )
        ) {
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    private fun requestKeyguardUnlockIfNeeded() {
        val km = getSystemService(KEYGUARD_SERVICE) as KeyguardManager
        if (km.isKeyguardLocked && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching { km.requestDismissKeyguard(this, null) }
        }
    }
}
