package com.owake.alarm.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.owake.alarm.MainActivity
import com.owake.alarm.data.Alarm
import com.owake.alarm.data.MissionLogic

class AlarmScheduler(private val context: Context) {

    private val alarmManager: AlarmManager =
        context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    companion object {
        private const val TAG = "OwakeAlarmScheduler"
        const val ACTION_ALARM_TRIGGER = "com.owake.alarm.ACTION_ALARM_TRIGGER"
        const val ACTION_TEST_TRIGGER = "com.owake.alarm.ACTION_TEST_TRIGGER"
        const val EXTRA_ALARM_ID = "extra_alarm_id"
        const val EXTRA_SNOOZE_COUNT = "extra_snooze_count"
        const val EXTRA_IS_TEST = "extra_is_test"
    }

    fun canScheduleExactAlarms(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }
    }

    fun schedule(alarm: Alarm): Long? {
        if (!alarm.enabled) {
            cancel(alarm.id)
            return null
        }
        val triggerAtMillis = MissionLogic.nextTriggerMillis(alarm)
        scheduleExactAt(alarm.id, triggerAtMillis, snoozeCount = 0)
        return triggerAtMillis
    }

    fun scheduleSnooze(alarmId: Long, snoozeMinutes: Int, nextSnoozeCount: Int): Long {
        val triggerAtMillis = System.currentTimeMillis() + snoozeMinutes * 60_000L
        scheduleExactAt(alarmId, triggerAtMillis, snoozeCount = nextSnoozeCount)
        return triggerAtMillis
    }

    fun scheduleExactAt(alarmId: Long, triggerAtMillis: Long, snoozeCount: Int = 0) {
        val triggerIntent = Intent(context, AlarmReceiver::class.java).apply {
            action = ACTION_ALARM_TRIGGER
            putExtra(EXTRA_ALARM_ID, alarmId)
            putExtra(EXTRA_SNOOZE_COUNT, snoozeCount)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCodeFor(alarmId),
            triggerIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val showIntent = PendingIntent.getActivity(
            context,
            requestCodeFor(alarmId) + 10_000,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val info = AlarmManager.AlarmClockInfo(triggerAtMillis, showIntent)
        try {
            alarmManager.setAlarmClock(info, pendingIntent)
            Log.i(TAG, "Scheduled alarm $alarmId for $triggerAtMillis (snoozeCount=$snoozeCount)")
        } catch (se: SecurityException) {
            Log.e(TAG, "Exact alarm permission missing while scheduling alarm $alarmId", se)
        }
    }

    fun cancel(alarmId: Long) {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = ACTION_ALARM_TRIGGER
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCodeFor(alarmId),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }

    fun rescheduleAll(alarms: List<Alarm>) {
        alarms.forEach { alarm ->
            if (alarm.enabled) schedule(alarm) else cancel(alarm.id)
        }
    }

    private fun requestCodeFor(alarmId: Long): Int = (alarmId and 0x7FFF_FFFFL).toInt()
}
