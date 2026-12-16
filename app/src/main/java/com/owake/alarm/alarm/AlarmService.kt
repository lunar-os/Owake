package com.owake.alarm.alarm

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.owake.alarm.OwakeApp
import com.owake.alarm.R
import com.owake.alarm.data.ActiveMissionPlan
import com.owake.alarm.data.Alarm
import com.owake.alarm.data.MissionLogic
import com.owake.alarm.data.MissionType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class RingingState(
    val plan: ActiveMissionPlan,
    val isAudioPausedForCheck: Boolean = false,
    val checkPauseSecondsLeft: Int = 0,
    val startedAtMillis: Long = System.currentTimeMillis(),
)

class AlarmService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var mediaPlayer: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var audioFocusRequest: AudioFocusRequest? = null
    private var rampJob: Job? = null
    private var autoStopJob: Job? = null
    private var pauseCheckJob: Job? = null
    private var watchdogJob: Job? = null

    private var currentVolume: Float = 0.25f
    private var currentPlan: ActiveMissionPlan? = null
    private var lastNotificationTitle: String = "Owake Alarm"
    private var lastNotificationBody: String = "Complete your wake-up mission"

    companion object {
        private const val TAG = "OwakeAlarmService"
        const val CHANNEL_ALARM = "owake_alarm_ringing"
        const val NOTIFICATION_ID = 4201

        private const val PREF_ACTIVE = "owake_active_alarm_guard"
        private const val KEY_ACTIVE_ID = "active_alarm_id"
        private const val KEY_ACTIVE_SNOOZE = "active_snooze_count"
        private const val KEY_ACTIVE_TEST = "active_is_test"

        private const val ACTION_START = "com.owake.alarm.service.START"
        private const val ACTION_DISMISS = "com.owake.alarm.service.DISMISS"
        private const val ACTION_SNOOZE = "com.owake.alarm.service.SNOOZE"
        private const val ACTION_PAUSE_CHECK = "com.owake.alarm.service.PAUSE_CHECK"
        private const val ACTION_RESUME_AUDIO = "com.owake.alarm.service.RESUME_AUDIO"
        private const val EXTRA_PAUSE_SECONDS = "extra_pause_seconds"

        private val _ringingState = MutableStateFlow<RingingState?>(null)
        val ringingState: StateFlow<RingingState?> = _ringingState.asStateFlow()

        @Volatile
        var isRingActivityVisible: Boolean = false

        fun startForAlarm(context: Context, alarmId: Long, snoozeCount: Int = 0, isTest: Boolean = false) {
            val intent = Intent(context, AlarmService::class.java).apply {
                action = ACTION_START
                putExtra(AlarmScheduler.EXTRA_ALARM_ID, alarmId)
                putExtra(AlarmScheduler.EXTRA_SNOOZE_COUNT, snoozeCount)
                putExtra(AlarmScheduler.EXTRA_IS_TEST, isTest)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun dismiss(context: Context) {
            context.startService(Intent(context, AlarmService::class.java).apply { action = ACTION_DISMISS })
        }

        fun snooze(context: Context) {
            context.startService(Intent(context, AlarmService::class.java).apply { action = ACTION_SNOOZE })
        }

        /** Temporarily silences the alarm siren while on-device AI checks the frozen photo. */
        fun pauseAudioForVerification(context: Context, maxSeconds: Int = 12) {
            context.startService(
                Intent(context, AlarmService::class.java).apply {
                    action = ACTION_PAUSE_CHECK
                    putExtra(EXTRA_PAUSE_SECONDS, maxSeconds)
                },
            )
        }

        fun resumeAudioAfterVerification(context: Context) {
            context.startService(Intent(context, AlarmService::class.java).apply { action = ACTION_RESUME_AUDIO })
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        when (action) {
            ACTION_START -> {
                val alarmId = intent.getLongExtra(AlarmScheduler.EXTRA_ALARM_ID, -1L)
                val snoozeCount = intent.getIntExtra(AlarmScheduler.EXTRA_SNOOZE_COUNT, 0)
                val isTest = intent.getBooleanExtra(AlarmScheduler.EXTRA_IS_TEST, false)
                persistActiveGuard(alarmId, snoozeCount, isTest)
                handleStart(alarmId, snoozeCount, isTest)
            }
            ACTION_PAUSE_CHECK -> {
                val maxSec = intent.getIntExtra(EXTRA_PAUSE_SECONDS, 12).coerceIn(5, 20)
                handlePauseForVerification(maxSec)
            }
            ACTION_RESUME_AUDIO -> handleResumeAudio()
            ACTION_SNOOZE -> handleSnooze()
            ACTION_DISMISS -> handleDismiss()
            null -> {
                // Restarted by Android after system kill while alarm was still active!
                val prefs = activeGuardPrefs()
                val savedId = prefs.getLong(KEY_ACTIVE_ID, -1L)
                val savedSnooze = prefs.getInt(KEY_ACTIVE_SNOOZE, 0)
                val savedTest = prefs.getBoolean(KEY_ACTIVE_TEST, false)
                if (savedId != -1L || savedTest) {
                    Log.w(TAG, "Service restarted while alarm $savedId still active — resuming ring!")
                    handleStart(savedId, savedSnooze, savedTest)
                } else {
                    stopSelf()
                }
            }
        }
        // START_STICKY prevents swipe-from-recents or OS reclaim from silently ending an active alarm
        return if (_ringingState.value != null || action == ACTION_START) START_STICKY else START_NOT_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        val state = _ringingState.value
        if (state != null) {
            Log.w(TAG, "Task swiped away while alarm ${state.plan.alarmId} is ringing — pulling back to foreground!")
            repostFullScreenNotification()
            launchRingActivity()
        }
    }

    private fun handleStart(alarmId: Long, snoozeCount: Int, isTest: Boolean) {
        acquireWakeLock()
        val placeholderNotification = buildNotification("Alarm", "Complete your wake-up mission")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, placeholderNotification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        } else {
            startForeground(NOTIFICATION_ID, placeholderNotification)
        }

        scope.launch {
            val app = OwakeApp.get(this@AlarmService)
            val alarm = app.repository.getAlarmById(alarmId)
                ?: Alarm(
                    id = alarmId.takeIf { it > 0 } ?: 9999L,
                    hour = java.time.LocalTime.now().hour,
                    minute = java.time.LocalTime.now().minute,
                    label = if (isTest) "Test Alarm" else "Alarm",
                    missions = setOf(MissionType.MAKE_BED),
                )

            val qrCodes = app.repository.getQrCodesSnapshot()
            val scanItems = app.repository.getScanItemsSnapshot()
            val settings = app.repository.getSettingsSnapshot()

            val plan = MissionLogic.resolveMissionPlan(
                alarm = alarm,
                qrCodes = qrCodes,
                scanItems = scanItems,
                snoozeCount = snoozeCount,
                isTestRun = isTest,
            )
            currentPlan = plan
            _ringingState.value = RingingState(plan = plan)

            if (!isTest && alarm.repeatDays.isNotEmpty()) {
                app.scheduler.schedule(alarm)
            }

            // Pre-warm local vision engine in background the instant a vision alarm begins ringing
            if (plan.missionType == MissionType.MAKE_BED || plan.missionType == MissionType.SCAN_ITEM) {
                app.visionEngine.preWarmAsync(
                    modelId = settings.selectedVisionModelId,
                    preferGpu = settings.preferGpuInference,
                )
            }

            lastNotificationTitle = plan.alarmLabel.ifBlank { "Owake Alarm" }
            lastNotificationBody = when (plan.missionType) {
                MissionType.QR_CODE -> "Mission: Scan ${plan.targetQrLabel ?: "QR code"}"
                MissionType.SCAN_ITEM -> "Mission: Scan ${plan.targetItemName ?: "item"}"
                MissionType.MAKE_BED -> "Mission: Make your bed"
                null -> "Tap to dismiss"
            }
            repostFullScreenNotification()

            startAlarmAudio(
                ringtoneUriStr = plan.ringtoneUri,
                gradualSeconds = settings.gradualVolumeSeconds,
            )
            if (plan.vibrate) startVibration()

            launchRingActivity()
            startForegroundWatchdog()

            autoStopJob?.cancel()
            autoStopJob = scope.launch {
                delay(settings.ringDurationMinutes.coerceAtLeast(1) * 60_000L)
                Log.i(TAG, "Auto-stopping alarm after ${settings.ringDurationMinutes}m")
                handleDismiss()
            }
        }
    }

    /**
     * Prevents swiping Home or switching apps from escaping an active alarm:
     * if the ringing activity leaves foreground while the alarm has not been dismissed/snoozed,
     * brings it straight back to the front and ensures audio stays playing.
     */
    private fun startForegroundWatchdog() {
        watchdogJob?.cancel()
        watchdogJob = scope.launch {
            delay(2_000L)
            while (isActive && _ringingState.value != null) {
                delay(1_200L)
                val state = _ringingState.value ?: break
                if (!isRingActivityVisible) {
                    Log.w(TAG, "AlarmRingActivity not visible while ringing — restoring foreground!")
                    repostFullScreenNotification()
                    launchRingActivity()
                    if (!state.isAudioPausedForCheck && mediaPlayer?.isPlaying == false) {
                        runCatching { mediaPlayer?.start() }
                    }
                }
            }
        }
    }

    private fun handlePauseForVerification(maxSeconds: Int) {
        pauseCheckJob?.cancel()
        mediaPlayer?.setVolume(0.0f, 0.0f)
        vibrator?.cancel()
        val state = _ringingState.value ?: return
        _ringingState.value = state.copy(isAudioPausedForCheck = true, checkPauseSecondsLeft = maxSeconds)

        pauseCheckJob = scope.launch {
            var remaining = maxSeconds
            while (remaining > 0 && isActive) {
                _ringingState.value = _ringingState.value?.copy(
                    isAudioPausedForCheck = true,
                    checkPauseSecondsLeft = remaining,
                )
                delay(1_000L)
                remaining--
            }
            handleResumeAudio()
        }
    }

    private fun handleResumeAudio() {
        pauseCheckJob?.cancel()
        val state = _ringingState.value ?: return
        _ringingState.value = state.copy(isAudioPausedForCheck = false, checkPauseSecondsLeft = 0)
        mediaPlayer?.setVolume(currentVolume, currentVolume)
        if (mediaPlayer?.isPlaying == false) {
            runCatching { mediaPlayer?.start() }
        }
        if (state.plan.vibrate) startVibration()
    }

    private fun handleSnooze() {
        clearActiveGuard()
        val plan = currentPlan
        if (plan != null && !plan.isTestRun && plan.snoozeEnabled && plan.snoozeCount < plan.maxSnoozes) {
            OwakeApp.get(this).scheduler.scheduleSnooze(
                alarmId = plan.alarmId,
                snoozeMinutes = plan.snoozeMinutes,
                nextSnoozeCount = plan.snoozeCount + 1,
            )
        }
        stopEverything()
    }

    private fun handleDismiss() {
        clearActiveGuard()
        val plan = currentPlan
        scope.launch {
            val app = OwakeApp.get(this@AlarmService)
            if (plan != null && !plan.isTestRun) {
                val alarm = app.repository.getAlarmById(plan.alarmId)
                if (alarm != null && alarm.repeatDays.isEmpty()) {
                    app.repository.setAlarmEnabled(alarm.id, false)
                    app.scheduler.cancel(alarm.id)
                }
            }
            app.visionEngine.unloadAsync()
            stopEverything()
        }
    }

    private fun stopEverything() {
        watchdogJob?.cancel()
        rampJob?.cancel()
        autoStopJob?.cancel()
        pauseCheckJob?.cancel()
        stopAlarmAudio()
        stopVibration()
        releaseWakeLock()
        currentPlan = null
        _ringingState.value = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun repostFullScreenNotification() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIFICATION_ID, buildNotification(lastNotificationTitle, lastNotificationBody))
    }

    private fun launchRingActivity() {
        val intent = Intent(this, AlarmRingActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        runCatching { startActivity(intent) }
            .onFailure { Log.w(TAG, "Direct startActivity blocked; relying on full-screen notification", it) }
    }

    private fun buildNotification(title: String, body: String): Notification {
        val fullScreenIntent = Intent(this, AlarmRingActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val fullScreenPendingIntent = PendingIntent.getActivity(
            this,
            9901,
            fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        return NotificationCompat.Builder(this, CHANNEL_ALARM)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setFullScreenIntent(fullScreenPendingIntent, true)
            .setContentIntent(fullScreenPendingIntent)
            .build()
    }

    private fun startAlarmAudio(ringtoneUriStr: String?, gradualSeconds: Int) {
        stopAlarmAudio()
        val audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val focusReq = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            .setAudioAttributes(attrs)
            .build()
        audioFocusRequest = focusReq
        audioManager.requestAudioFocus(focusReq)

        val uri: Uri = ringtoneUriStr?.let(Uri::parse)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)

        runCatching {
            val mp = MediaPlayer().apply {
                setAudioAttributes(attrs)
                setDataSource(this@AlarmService, uri)
                isLooping = true
                prepare()
                currentVolume = if (gradualSeconds > 0) 0.18f else 1.0f
                setVolume(currentVolume, currentVolume)
                start()
            }
            mediaPlayer = mp

            if (gradualSeconds > 0) {
                rampJob?.cancel()
                rampJob = scope.launch {
                    val steps = gradualSeconds.coerceIn(5, 60) * 2
                    for (i in 1..steps) {
                        delay(500L)
                        val v = (0.18f + (0.82f * i / steps)).coerceAtMost(1.0f)
                        currentVolume = v
                        if (_ringingState.value?.isAudioPausedForCheck != true) {
                            mediaPlayer?.setVolume(v, v)
                        }
                    }
                }
            }
        }.onFailure {
            Log.e(TAG, "Failed to start alarm MediaPlayer for $uri", it)
        }
    }

    private fun stopAlarmAudio() {
        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        }
        mediaPlayer = null
        audioFocusRequest?.let { req ->
            val audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
            audioManager.abandonAudioFocusRequest(req)
        }
        audioFocusRequest = null
    }

    private fun startVibration() {
        val vib = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
        vibrator = vib
        val pattern = longArrayOf(0L, 450L, 350L, 450L, 800L)
        vib.vibrate(VibrationEffect.createWaveform(pattern, 0))
    }

    private fun stopVibration() {
        runCatching { vibrator?.cancel() }
        vibrator = null
    }

    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "owake:alarm_service").apply {
            acquire(15 * 60_000L)
        }
    }

    private fun releaseWakeLock() {
        runCatching {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        }
        wakeLock = null
    }

    private fun activeGuardPrefs() =
        createDeviceProtectedStorageContext().getSharedPreferences(PREF_ACTIVE, Context.MODE_PRIVATE)

    private fun persistActiveGuard(alarmId: Long, snoozeCount: Int, isTest: Boolean) {
        activeGuardPrefs().edit()
            .putLong(KEY_ACTIVE_ID, alarmId)
            .putInt(KEY_ACTIVE_SNOOZE, snoozeCount)
            .putBoolean(KEY_ACTIVE_TEST, isTest)
            .apply()
    }

    private fun clearActiveGuard() {
        activeGuardPrefs().edit().clear().apply()
    }

    override fun onDestroy() {
        watchdogJob?.cancel()
        stopAlarmAudio()
        stopVibration()
        releaseWakeLock()
        scope.cancel()
        super.onDestroy()
    }
}
