package com.owake.alarm.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import android.util.Log
import com.owake.alarm.OwakeApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class AlarmReceiver : BroadcastReceiver() {

    companion object {
        private const val TAG = "OwakeAlarmReceiver"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        Log.i(TAG, "Received broadcast: $action")

        when (action) {
            AlarmScheduler.ACTION_ALARM_TRIGGER,
            AlarmScheduler.ACTION_TEST_TRIGGER,
            -> {
                val alarmId = intent.getLongExtra(AlarmScheduler.EXTRA_ALARM_ID, -1L)
                val snoozeCount = intent.getIntExtra(AlarmScheduler.EXTRA_SNOOZE_COUNT, 0)
                val isTest = action == AlarmScheduler.ACTION_TEST_TRIGGER ||
                    intent.getBooleanExtra(AlarmScheduler.EXTRA_IS_TEST, false)

                // Acquire brief wake lock until AlarmService acquires its own
                val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
                val wl = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "owake:receiver_handoff")
                wl.acquire(10_000L)

                try {
                    AlarmService.startForAlarm(
                        context = context,
                        alarmId = alarmId,
                        snoozeCount = snoozeCount,
                        isTest = isTest,
                    )
                } finally {
                    if (wl.isHeld) wl.release()
                }
            }

            Intent.ACTION_LOCKED_BOOT_COMPLETED -> {
                val repo = OwakeApp.get(context).repository
                val scheduler = AlarmScheduler(context)
                scheduler.rescheduleAll(repo.getDirectBootAlarms())
            }

            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            -> {
                val pending = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val app = OwakeApp.get(context)
                        val alarms = app.repository.getAlarmsSnapshot()
                        app.scheduler.rescheduleAll(alarms)
                    } catch (t: Throwable) {
                        Log.e(TAG, "Failed to reschedule alarms after $action", t)
                    } finally {
                        pending.finish()
                    }
                }
            }
        }
    }
}
