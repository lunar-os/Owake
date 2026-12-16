package com.owake.alarm.data

import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.ZonedDateTime
import java.time.format.TextStyle
import java.util.Locale
import kotlin.random.Random

object MissionLogic {

    private val WEEKDAYS = setOf(1, 2, 3, 4, 5)
    private val EVERY_DAY = setOf(1, 2, 3, 4, 5, 6, 7)
    private val WEEKEND = setOf(6, 7)

    fun nextTriggerMillis(
        alarm: Alarm,
        now: ZonedDateTime = ZonedDateTime.now(),
    ): Long {
        var candidate = now
            .withHour(alarm.hour)
            .withMinute(alarm.minute)
            .withSecond(0)
            .withNano(0)

        if (alarm.repeatDays.isEmpty()) {
            if (!candidate.isAfter(now)) {
                candidate = candidate.plusDays(1)
            }
            return candidate.toInstant().toEpochMilli()
        }

        for (offset in 0L..7L) {
            val dayCandidate = candidate.plusDays(offset)
            val isoDay = dayCandidate.dayOfWeek.value
            if (isoDay in alarm.repeatDays && dayCandidate.isAfter(now)) {
                return dayCandidate.toInstant().toEpochMilli()
            }
        }
        return candidate.plusDays(1).toInstant().toEpochMilli()
    }

    fun formatCountdown(
        targetMillis: Long,
        nowMillis: Long = System.currentTimeMillis(),
    ): String {
        val diffMs = (targetMillis - nowMillis).coerceAtLeast(0L)
        val totalMinutes = (diffMs + 59_999L) / 60_000L
        if (totalMinutes <= 1L) return "Next alarm in less than 1 minute"

        val days = totalMinutes / (24 * 60)
        val hours = (totalMinutes % (24 * 60)) / 60
        val minutes = totalMinutes % 60

        val parts = buildList {
            if (days > 0) add(if (days == 1L) "1 day" else "$days days")
            if (hours > 0) add(if (hours == 1L) "1 hour" else "$hours hours")
            if (minutes > 0 && days == 0L) add(if (minutes == 1L) "1 minute" else "$minutes minutes")
        }
        return "Next alarm in ${parts.joinToString(" ")}"
    }

    fun formatTimeParts(hour24: Int, minute: Int, is24Hour: Boolean): Pair<String, String?> {
        return if (is24Hour) {
            String.format(Locale.getDefault(), "%02d:%02d", hour24, minute) to null
        } else {
            val amPm = if (hour24 < 12) "AM" else "PM"
            val hour12 = when (val h = hour24 % 12) {
                0 -> 12
                else -> h
            }
            String.format(Locale.getDefault(), "%d:%02d", hour12, minute) to amPm
        }
    }

    fun formatRepeatDays(days: Set<Int>): String {
        return when {
            days.isEmpty() -> "Ring once"
            days == EVERY_DAY -> "Every day"
            days == WEEKDAYS -> "Weekdays"
            days == WEEKEND -> "Weekends"
            else -> days.sorted().joinToString(" ") { iso ->
                DayOfWeek.of(iso).getDisplayName(TextStyle.SHORT, Locale.getDefault())
            }
        }
    }

    fun missionShortLabel(type: MissionType): String = when (type) {
        MissionType.QR_CODE -> "QR"
        MissionType.SCAN_ITEM -> "Item"
        MissionType.MAKE_BED -> "Bed"
    }

    fun missionDisplayName(type: MissionType): String = when (type) {
        MissionType.QR_CODE -> "Scan QR code"
        MissionType.SCAN_ITEM -> "Scan item"
        MissionType.MAKE_BED -> "Make bed"
    }

    fun formatMissionSummary(alarm: Alarm): String {
        val sorted = listOf(MissionType.QR_CODE, MissionType.SCAN_ITEM, MissionType.MAKE_BED)
            .filter { it in alarm.missions }
        return when (sorted.size) {
            0 -> "Tap to dismiss"
            1 -> when (val only = sorted.first()) {
                MissionType.SCAN_ITEM -> alarm.scanItemName?.let { "Scan $it" } ?: "Scan random item"
                else -> missionDisplayName(only)
            }
            else -> "Random (${sorted.joinToString(", ") { missionShortLabel(it) }})"
        }
    }

    fun formatAlarmCardSubtitle(alarm: Alarm): String {
        val repeat = formatRepeatDays(alarm.repeatDays)
        val mission = formatMissionSummary(alarm)
        return buildList {
            add(repeat)
            if (alarm.label.isNotBlank()) add(alarm.label.trim())
            add(mission)
        }.joinToString(" · ")
    }

    fun resolveMissionPlan(
        alarm: Alarm,
        qrCodes: List<QrCodeEntry>,
        scanItems: List<ScanItemEntry>,
        snoozeCount: Int = 0,
        isTestRun: Boolean = false,
        random: Random = Random.Default,
    ): ActiveMissionPlan {
        val enabledMissions = alarm.missions.toList()
        val chosenMission: MissionType? = when {
            enabledMissions.isEmpty() -> null
            enabledMissions.size == 1 -> enabledMissions.first()
            else -> enabledMissions[random.nextInt(enabledMissions.size)]
        }

        val (qrValues, qrLabel) = if (chosenMission == MissionType.QR_CODE) {
            val specific = alarm.qrCodeId?.let { id -> qrCodes.firstOrNull { it.id == id } }
            if (specific != null) {
                setOf(specific.rawValue) to specific.label
            } else if (qrCodes.isNotEmpty()) {
                qrCodes.map { it.rawValue }.toSet() to "Any registered QR"
            } else {
                emptySet<String>() to "Any QR code"
            }
        } else {
            emptySet<String>() to null
        }

        val itemName = if (chosenMission == MissionType.SCAN_ITEM) {
            alarm.scanItemName?.takeIf { it.isNotBlank() }
                ?: scanItems.filter { it.enabled }.let { active ->
                    if (active.isNotEmpty()) active[random.nextInt(active.size)].name
                    else "Coffee mug"
                }
        } else null

        return ActiveMissionPlan(
            alarmId = alarm.id,
            alarmLabel = alarm.label,
            hour = alarm.hour,
            minute = alarm.minute,
            missionType = chosenMission,
            wasRandomized = enabledMissions.size > 1,
            targetQrValues = qrValues,
            targetQrLabel = qrLabel,
            targetItemName = itemName,
            snoozeEnabled = alarm.snoozeEnabled,
            snoozeMinutes = alarm.snoozeMinutes,
            snoozeCount = snoozeCount,
            maxSnoozes = alarm.maxSnoozes,
            vibrate = alarm.vibrate,
            ringtoneUri = alarm.ringtoneUri,
            isTestRun = isTestRun,
        )
    }

    /**
     * Parses terse JSON or short YES/NO responses from FastVLM / Gemma 4 into a structured verdict.
     */
    fun parseVisionVerdict(rawOutput: String, latencyMs: Long = 0L): VisionVerdict {
        val cleaned = rawOutput
            .replace("```json", "", ignoreCase = true)
            .replace("```", "")
            .trim()

        // 1. Try JSON-like pass/reason extraction
        val passMatch = Regex("\"pass\"\\s*:\\s*(true|false)", RegexOption.IGNORE_CASE).find(cleaned)
        val reasonMatch = Regex("\"reason\"\\s*:\\s*\"([^\"]{1,160})\"", RegexOption.IGNORE_CASE).find(cleaned)
        if (passMatch != null) {
            val passed = passMatch.groupValues[1].equals("true", ignoreCase = true)
            val reason = reasonMatch?.groupValues?.get(1)?.trim()
                ?: if (passed) "Verified!" else "Doesn't match yet — try again."
            return VisionVerdict(passed = passed, reason = reason, rawOutput = rawOutput, latencyMs = latencyMs)
        }

        // 2. Fallback for terse YES / NO replies (e.g. FastVLM answers "Yes, a keyboard is visible.")
        val firstWord = Regex("^\\s*(yes|no|true|false)\\b", RegexOption.IGNORE_CASE).find(cleaned)
        if (firstWord != null) {
            val token = firstWord.groupValues[1].lowercase(Locale.US)
            var passed = token == "yes" || token == "true"
            val tail = cleaned.substring(firstWord.range.last + 1).trimStart(' ', '.', ',', ':', '-', '\n').trim()
            val tailLower = tail.lowercase(Locale.US)
            // Catch small-VLM self-contradictions like "Yes, there is a bed... The bed appears to be messy"
            if (passed && (
                    tailLower.contains("appears to be messy") ||
                        tailLower.contains("looks messy") ||
                        tailLower.contains("is messy") ||
                        tailLower.contains("is unmade") ||
                        tailLower.contains("appears unmade") ||
                        tailLower.contains("looks unmade") ||
                        tailLower.contains("not made")
                    )
            ) {
                passed = false
            }
            val firstSentence = tail.substringBefore('\n').let { line ->
                val dot = line.indexOf('.')
                if (dot in 8..110) line.substring(0, dot + 1) else line.take(100)
            }.trim().replaceFirstChar { it.titlecase(Locale.getDefault()) }
            val reason = when {
                !passed && token == "yes" -> "The bed still looks messy — straighten the blankets and try again."
                firstSentence.isNotBlank() -> firstSentence
                passed -> "Verified!"
                else -> "Not matched — adjust framing and try again."
            }
            return VisionVerdict(passed = passed, reason = reason, rawOutput = rawOutput, latencyMs = latencyMs)
        }

        // 3. Conservative fallback: require explicit positive confirmation
        val lower = cleaned.lowercase(Locale.US)
        val hasPositive = lower.contains("neatly made") || lower.contains("bed is made") ||
            lower.contains("clearly visible") || lower.contains("\"pass\":true")
        val hasNegative = lower.contains("not ") || lower.contains("messy") || lower.contains("unmade") ||
            lower.contains("no ") || lower.contains("cannot see") || lower.contains("false")

        val passed = hasPositive && !hasNegative
        val firstLine = cleaned.lines().firstOrNull { it.isNotBlank() }?.take(120)
        val reason = when {
            firstLine == null -> if (passed) "Verified!" else "Could not verify — try better lighting."
            firstLine.startsWith("The question", ignoreCase = true) ->
                if (passed) "Verified!" else "Could not spot a made bed — adjust angle and try again."
            else -> firstLine
        }
        return VisionVerdict(passed = passed, reason = reason, rawOutput = rawOutput, latencyMs = latencyMs)
    }

    fun generateFailsafeChallenges(count: Int = 3, random: Random = Random.Default): List<MathQuestion> {
        return List(count) {
            val a = random.nextInt(12, 48)
            val b = random.nextInt(7, 29)
            if (random.nextBoolean()) {
                MathQuestion("$a + $b", a + b)
            } else {
                val hi = maxOf(a, b) + 10
                val lo = minOf(a, b)
                MathQuestion("$hi − $lo", hi - lo)
            }
        }
    }

    fun findNextScheduledAlarm(
        alarms: List<Alarm>,
        now: ZonedDateTime = ZonedDateTime.now(),
    ): Pair<Alarm, Long>? {
        return alarms
            .filter { it.enabled }
            .map { it to nextTriggerMillis(it, now) }
            .minByOrNull { it.second }
    }

    fun durationUntil(targetMillis: Long, nowMillis: Long = System.currentTimeMillis()): Duration {
        return Duration.ofMillis((targetMillis - nowMillis).coerceAtLeast(0L))
    }

    fun sortAlarms(
        alarms: List<Alarm>,
        order: AlarmSortOrder,
        now: ZonedDateTime = ZonedDateTime.now(),
    ): List<Alarm> = when (order) {
        AlarmSortOrder.TIME_ASC -> alarms.sortedWith(
            compareBy<Alarm>({ it.hour }, { it.minute }, { it.id }),
        )
        AlarmSortOrder.NEXT_RING -> alarms.sortedWith(
            compareBy<Alarm>(
                { !it.enabled },
                { nextTriggerMillis(it, now) },
                { it.id },
            ),
        )
        AlarmSortOrder.NEWEST_FIRST -> alarms.sortedWith(
            compareByDescending<Alarm> { if (it.createdAtMillis > 0L) it.createdAtMillis else it.id },
        )
        AlarmSortOrder.ENABLED_FIRST -> alarms.sortedWith(
            compareBy<Alarm>({ !it.enabled }, { it.hour }, { it.minute }, { it.id }),
        )
    }

    fun sortOrderLabel(order: AlarmSortOrder): String = when (order) {
        AlarmSortOrder.TIME_ASC -> "Time (earliest)"
        AlarmSortOrder.NEXT_RING -> "Soonest to ring"
        AlarmSortOrder.NEWEST_FIRST -> "Newest added"
        AlarmSortOrder.ENABLED_FIRST -> "Enabled first"
    }
}
