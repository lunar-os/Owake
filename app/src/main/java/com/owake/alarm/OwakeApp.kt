package com.owake.alarm

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import com.itos.coui.theme.Coui
import com.itos.coui.material3.CouiMaterial3Style
import com.owake.alarm.alarm.AlarmScheduler
import com.owake.alarm.alarm.AlarmService
import com.owake.alarm.data.OwakeRepository
import com.owake.alarm.vision.LocalVisionEngine
import com.owake.alarm.vision.ModelDownloadManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class OwakeApp : Application() {

    lateinit var repository: OwakeRepository
        private set
    lateinit var scheduler: AlarmScheduler
        private set
    lateinit var modelDownloadManager: ModelDownloadManager
        private set
    lateinit var visionEngine: LocalVisionEngine
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        // Initialize COUI-Kit Material 3 dynamic color bridge with useHctColors = false so
        // ColorOS pastel Monet accent tones (like OPPO Clock's #DCAFAE) are preserved without darkening.
        Coui.initialize(defaultStyle = CouiMaterial3Style(useHctColors = false))

        repository = OwakeRepository(this)
        scheduler = AlarmScheduler(this)
        modelDownloadManager = ModelDownloadManager(this)
        visionEngine = LocalVisionEngine(this, modelDownloadManager)

        createNotificationChannels()
        appScope.launch {
            repository.ensureSeeded()
        }
    }

    private fun createNotificationChannels() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            AlarmService.CHANNEL_ALARM,
            "Owake Alarms",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "Full-screen wake-up alarms"
            setBypassDnd(true)
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            setSound(null, AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build())
            enableVibration(false)
        }
        nm.createNotificationChannel(channel)
    }

    companion object {
        fun get(context: Context): OwakeApp = context.applicationContext as OwakeApp
    }
}
