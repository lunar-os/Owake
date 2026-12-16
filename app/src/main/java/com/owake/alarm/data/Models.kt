package com.owake.alarm.data

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Serializable
enum class MissionType {
    QR_CODE,
    SCAN_ITEM,
    MAKE_BED,
}

@Serializable
enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

@Serializable
enum class VisualEffectsLevel {
    FULL,
    REDUCED,
    OFF,
}

@Serializable
enum class AccentOption {
    SYSTEM,
    CUSTOM,
}

@Serializable
enum class AlarmSortOrder {
    TIME_ASC,
    NEXT_RING,
    NEWEST_FIRST,
    ENABLED_FIRST,
}

@Serializable
enum class AppIconStyle {
    CORAL_LIGHT,
    PRISM_LIGHT,
    AQUA_LIGHT,
    DUAL_LIGHT,
    CORAL_DARK,
    PRISM_DARK,
    AQUA_DARK,
    DUAL_DARK,
}

@Immutable
@Serializable
data class Alarm(
    val id: Long,
    val hour: Int,
    val minute: Int,
    val enabled: Boolean = true,
    val label: String = "",
    /** ISO day numbers: 1 = Monday .. 7 = Sunday. Empty = ring once. */
    val repeatDays: Set<Int> = emptySet(),
    /** Selected wake-up missions. If > 1 selected, one is picked at random when ringing. */
    val missions: Set<MissionType> = setOf(MissionType.MAKE_BED),
    /** Specific QrCodeEntry.id or null to accept any registered QR code. */
    val qrCodeId: String? = null,
    /** Specific item name or null to randomly pick from enabled ScanItemEntry items. */
    val scanItemName: String? = null,
    val ringtoneUri: String? = null,
    val ringtoneTitle: String = "Default alarm sound",
    val vibrate: Boolean = true,
    val snoozeEnabled: Boolean = true,
    val snoozeMinutes: Int = 5,
    val maxSnoozes: Int = 3,
    val createdAtMillis: Long = 0L,
)

@Immutable
@Serializable
data class QrCodeEntry(
    val id: String,
    val label: String,
    val rawValue: String,
)

@Immutable
@Serializable
data class ScanItemEntry(
    val id: String,
    val name: String,
    val enabled: Boolean = true,
)

@Immutable
@Serializable
data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val accentOption: AccentOption = AccentOption.SYSTEM,
    val customAccentArgb: Long = 0xFFDCAFAEL,
    val visualEffects: VisualEffectsLevel = VisualEffectsLevel.FULL,
    val gradualVolumeSeconds: Int = 20,
    val ringDurationMinutes: Int = 10,
    val blockVolumeMute: Boolean = true,
    val failsafeEnabled: Boolean = true,
    val selectedVisionModelId: String = "fastvlm-0.5b",
    val preferGpuInference: Boolean = true,
    val use24HourFormat: Boolean? = null,
    val alarmSortOrder: AlarmSortOrder = AlarmSortOrder.TIME_ASC,
    val appIcon: AppIconStyle = AppIconStyle.CORAL_LIGHT,
)

@Immutable
@Serializable
data class WakeLogEntry(
    val timestampMillis: Long,
    val missionType: MissionType? = null,
    val dismissDurationSeconds: Int = 0,
)

@Immutable
@Serializable
data class WakeStreakStats(
    val currentStreakDays: Int = 0,
    val bestStreakDays: Int = 0,
    val lastWakeEpochDay: Long = -1L,
    val totalCompletions: Int = 0,
    val totalDismissSeconds: Long = 0L,
    val recentLogs: List<WakeLogEntry> = emptyList(),
) {
    val averageDismissSeconds: Int
        get() = if (totalCompletions > 0) (totalDismissSeconds / totalCompletions).toInt() else 0
}

@Immutable
data class ActiveMissionPlan(
    val alarmId: Long,
    val alarmLabel: String,
    val hour: Int,
    val minute: Int,
    val missionType: MissionType?,
    val wasRandomized: Boolean,
    val targetQrValues: Set<String>,
    val targetQrLabel: String?,
    val targetItemName: String?,
    val snoozeEnabled: Boolean,
    val snoozeMinutes: Int,
    val snoozeCount: Int,
    val maxSnoozes: Int,
    val vibrate: Boolean,
    val ringtoneUri: String?,
    val isTestRun: Boolean = false,
)

@Immutable
data class VisionVerdict(
    val passed: Boolean,
    val reason: String,
    val rawOutput: String,
    val latencyMs: Long = 0L,
)

data class MathQuestion(
    val prompt: String,
    val answer: Int,
)
