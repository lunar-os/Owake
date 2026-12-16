package com.owake.alarm

import com.owake.alarm.data.Alarm
import com.owake.alarm.data.AlarmSortOrder
import com.owake.alarm.data.MissionLogic
import com.owake.alarm.data.MissionType
import com.owake.alarm.data.QrCodeEntry
import com.owake.alarm.data.ScanItemEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.random.Random

class MissionLogicTest {

    @Test
    fun nextTrigger_onceLaterToday_schedulesSameDay() {
        val now = ZonedDateTime.of(2026, 12, 16, 6, 0, 0, 0, ZoneId.of("UTC"))
        val alarm = Alarm(id = 1L, hour = 7, minute = 30, repeatDays = emptySet())
        val expected = ZonedDateTime.of(2026, 12, 16, 7, 30, 0, 0, ZoneId.of("UTC")).toInstant().toEpochMilli()
        assertEquals(expected, MissionLogic.nextTriggerMillis(alarm, now))
    }

    @Test
    fun nextTrigger_oncePassedToday_schedulesTomorrow() {
        val now = ZonedDateTime.of(2026, 12, 16, 8, 0, 0, 0, ZoneId.of("UTC"))
        val alarm = Alarm(id = 1L, hour = 7, minute = 30, repeatDays = emptySet())
        val expected = ZonedDateTime.of(2026, 12, 17, 7, 30, 0, 0, ZoneId.of("UTC")).toInstant().toEpochMilli()
        assertEquals(expected, MissionLogic.nextTriggerMillis(alarm, now))
    }

    @Test
    fun nextTrigger_weekdaysFromFridayEvening_skipsToMonday() {
        // 2026-12-18 is Friday
        val fridayNight = ZonedDateTime.of(2026, 12, 18, 22, 0, 0, 0, ZoneId.of("UTC"))
        val alarm = Alarm(id = 2L, hour = 7, minute = 0, repeatDays = setOf(1, 2, 3, 4, 5))
        val expectedMonday = ZonedDateTime.of(2026, 12, 21, 7, 0, 0, 0, ZoneId.of("UTC")).toInstant().toEpochMilli()
        assertEquals(expectedMonday, MissionLogic.nextTriggerMillis(alarm, fridayNight))
    }

    @Test
    fun multiMissionRandomizer_selectsAcrossAllEnabledMissions() {
        val alarm = Alarm(
            id = 3L,
            hour = 7,
            minute = 0,
            missions = setOf(MissionType.QR_CODE, MissionType.SCAN_ITEM, MissionType.MAKE_BED),
        )
        val qrs = listOf(QrCodeEntry("q1", "Bathroom", "abc123"))
        val items = listOf(ScanItemEntry("i1", "Sink"), ScanItemEntry("i2", "Keyboard"))

        val rng = Random(42)
        val seen = mutableSetOf<MissionType?>()
        repeat(60) {
            val plan = MissionLogic.resolveMissionPlan(alarm, qrs, items, random = rng)
            assertTrue(plan.wasRandomized)
            seen.add(plan.missionType)
        }
        assertEquals(setOf(MissionType.QR_CODE, MissionType.SCAN_ITEM, MissionType.MAKE_BED), seen)
    }

    @Test
    fun parseVisionVerdict_handlesJsonFencesAndPlainYesNo() {
        val v1 = MissionLogic.parseVisionVerdict("""```json {"pass": true, "reason": "Bed is neatly made"} ```""", 850L)
        assertTrue(v1.passed)
        assertEquals("Bed is neatly made", v1.reason)
        assertEquals(850L, v1.latencyMs)

        val v2 = MissionLogic.parseVisionVerdict("""{"pass":false,"reason":"Blanket is bunched on left"}""")
        assertFalse(v2.passed)
        assertEquals("Blanket is bunched on left", v2.reason)

        val v3 = MissionLogic.parseVisionVerdict("YES. A stainless steel kitchen sink is visible.")
        assertTrue(v3.passed)
        assertTrue(v3.reason.contains("sink", ignoreCase = true))

        val v4 = MissionLogic.parseVisionVerdict("No, there is no keyboard in this photo.")
        assertFalse(v4.passed)

        val v5 = MissionLogic.parseVisionVerdict("Yes, there is a bed with a blanket laid over it. The bed appears to be messy")
        assertFalse(v5.passed)

        val v6 = MissionLogic.parseVisionVerdict("Yes, there is a bed with a blanket laid over it. The bed appears to be made")
        assertTrue(v6.passed)
    }

    @Test
    fun failsafeChallenges_validArithmetic() {
        val list = MissionLogic.generateFailsafeChallenges(3, Random(7))
        assertEquals(3, list.size)
        list.forEach { q ->
            assertTrue(q.answer > 0)
            assertTrue(q.prompt.isNotBlank())
        }
    }

    @Test
    fun sortAlarms_respectsAllOrders() {
        val now = ZonedDateTime.of(2026, 12, 16, 8, 0, 0, 0, ZoneId.of("UTC"))
        val aEarlyOff = Alarm(id = 1L, hour = 6, minute = 30, enabled = false, createdAtMillis = 100L)
        val aMidOn = Alarm(id = 2L, hour = 9, minute = 0, enabled = true, createdAtMillis = 300L)
        val aLateOn = Alarm(id = 3L, hour = 7, minute = 0, enabled = true, createdAtMillis = 200L)
        val input = listOf(aMidOn, aLateOn, aEarlyOff)

        assertEquals(listOf(1L, 3L, 2L), MissionLogic.sortAlarms(input, AlarmSortOrder.TIME_ASC, now).map { it.id })
        assertEquals(listOf(2L, 3L, 1L), MissionLogic.sortAlarms(input, AlarmSortOrder.NEWEST_FIRST, now).map { it.id })
        assertEquals(listOf(3L, 2L, 1L), MissionLogic.sortAlarms(input, AlarmSortOrder.ENABLED_FIRST, now).map { it.id })
        // At 8:00 AM, 9:00 AM rings in 1h while 7:00 AM rings tomorrow (23h), so 9:00 AM (id=2) is soonest
        assertEquals(listOf(2L, 3L, 1L), MissionLogic.sortAlarms(input, AlarmSortOrder.NEXT_RING, now).map { it.id })
    }
}
