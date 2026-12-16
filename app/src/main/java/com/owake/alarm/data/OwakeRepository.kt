package com.owake.alarm.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.util.UUID

private val Context.owakeDataStore: DataStore<Preferences> by preferencesDataStore(name = "owake_store")

class OwakeRepository(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val deviceProtectedPrefs by lazy {
        context.createDeviceProtectedStorageContext()
            .getSharedPreferences("owake_direct_boot", Context.MODE_PRIVATE)
    }

    companion object {
        private val KEY_ALARMS = stringPreferencesKey("alarms_json")
        private val KEY_QR_CODES = stringPreferencesKey("qr_codes_json")
        private val KEY_SCAN_ITEMS = stringPreferencesKey("scan_items_json")
        private val KEY_SETTINGS = stringPreferencesKey("settings_json")
        private val KEY_WAKE_STATS = stringPreferencesKey("wake_stats_json")
        private val KEY_SEEDED = booleanPreferencesKey("seeded_v1")

        private const val DP_KEY_ALARMS = "dp_alarms_json"

        val DEFAULT_SCAN_ITEMS = listOf(
            ScanItemEntry("item-toothbrush", "Toothbrush"),
            ScanItemEntry("item-sink", "Sink"),
            ScanItemEntry("item-mug", "Coffee mug"),
            ScanItemEntry("item-keyboard", "Keyboard"),
            ScanItemEntry("item-bottle", "Water bottle"),
            ScanItemEntry("item-shoes", "Shoes"),
            ScanItemEntry("item-book", "Book"),
            ScanItemEntry("item-kettle", "Kettle"),
        )

        val STARTER_ALARMS = listOf(
            Alarm(
                id = 1001L,
                hour = 7,
                minute = 0,
                enabled = false,
                label = "Wake up",
                repeatDays = setOf(1, 2, 3, 4, 5),
                missions = setOf(MissionType.MAKE_BED, MissionType.SCAN_ITEM),
            ),
            Alarm(
                id = 1002L,
                hour = 8,
                minute = 30,
                enabled = false,
                label = "Weekend",
                repeatDays = setOf(6, 7),
                missions = setOf(MissionType.MAKE_BED),
            ),
        )
    }

    val alarmsFlow: Flow<List<Alarm>> = context.owakeDataStore.data.map { prefs ->
        decodeAlarms(prefs[KEY_ALARMS])
    }

    val qrCodesFlow: Flow<List<QrCodeEntry>> = context.owakeDataStore.data.map { prefs ->
        decodeQrCodes(prefs[KEY_QR_CODES])
    }

    val scanItemsFlow: Flow<List<ScanItemEntry>> = context.owakeDataStore.data.map { prefs ->
        prefs[KEY_SCAN_ITEMS]?.let(::decodeScanItems) ?: DEFAULT_SCAN_ITEMS
    }

    val settingsFlow: Flow<AppSettings> = context.owakeDataStore.data.map { prefs ->
        decodeSettings(prefs[KEY_SETTINGS])
    }

    val wakeStatsFlow: Flow<WakeStreakStats> = context.owakeDataStore.data.map { prefs ->
        decodeWakeStats(prefs[KEY_WAKE_STATS])
    }

    suspend fun ensureSeeded() {
        val prefs = context.owakeDataStore.data.first()
        if (prefs[KEY_SEEDED] == true) return
        context.owakeDataStore.edit { edit ->
            if (edit[KEY_ALARMS] == null) {
                val encoded = json.encodeToString(STARTER_ALARMS)
                edit[KEY_ALARMS] = encoded
                mirrorAlarmsToDirectBoot(encoded)
            }
            if (edit[KEY_SCAN_ITEMS] == null) {
                edit[KEY_SCAN_ITEMS] = json.encodeToString(DEFAULT_SCAN_ITEMS)
            }
            if (edit[KEY_SETTINGS] == null) {
                edit[KEY_SETTINGS] = json.encodeToString(AppSettings())
            }
            edit[KEY_SEEDED] = true
        }
    }

    suspend fun getAlarmsSnapshot(): List<Alarm> = alarmsFlow.first()

    fun getDirectBootAlarms(): List<Alarm> {
        val raw = deviceProtectedPrefs.getString(DP_KEY_ALARMS, null)
        return decodeAlarms(raw)
    }

    suspend fun getAlarmById(id: Long): Alarm? = getAlarmsSnapshot().firstOrNull { it.id == id }

    suspend fun upsertAlarm(alarm: Alarm): Alarm {
        var saved = alarm
        context.owakeDataStore.edit { edit ->
            val current = decodeAlarms(edit[KEY_ALARMS]).toMutableList()
            val idx = current.indexOfFirst { it.id == alarm.id }
            if (idx >= 0) {
                val existing = current[idx]
                saved = alarm.copy(
                    createdAtMillis = if (alarm.createdAtMillis > 0L) alarm.createdAtMillis else existing.createdAtMillis,
                )
                current[idx] = saved
            } else {
                val nowMs = System.currentTimeMillis()
                val nextId = if (alarm.id > 0) alarm.id else nowMs
                saved = alarm.copy(
                    id = nextId,
                    createdAtMillis = if (alarm.createdAtMillis > 0L) alarm.createdAtMillis else nowMs,
                )
                current.add(saved)
            }
            val sorted = current.sortedWith(compareBy<Alarm>({ it.hour }, { it.minute }, { it.id }))
            val encoded = json.encodeToString(sorted)
            edit[KEY_ALARMS] = encoded
            mirrorAlarmsToDirectBoot(encoded)
        }
        return saved
    }

    suspend fun setAlarmEnabled(id: Long, enabled: Boolean): Alarm? {
        var updated: Alarm? = null
        context.owakeDataStore.edit { edit ->
            val current = decodeAlarms(edit[KEY_ALARMS]).map { alarm ->
                if (alarm.id == id) {
                    alarm.copy(enabled = enabled).also { updated = it }
                } else alarm
            }
            val encoded = json.encodeToString(current)
            edit[KEY_ALARMS] = encoded
            mirrorAlarmsToDirectBoot(encoded)
        }
        return updated
    }

    suspend fun deleteAlarms(ids: Set<Long>) {
        context.owakeDataStore.edit { edit ->
            val remaining = decodeAlarms(edit[KEY_ALARMS]).filterNot { it.id in ids }
            val encoded = json.encodeToString(remaining)
            edit[KEY_ALARMS] = encoded
            mirrorAlarmsToDirectBoot(encoded)
        }
    }

    suspend fun getQrCodesSnapshot(): List<QrCodeEntry> = qrCodesFlow.first()

    suspend fun addQrCode(label: String, rawValue: String): QrCodeEntry {
        val entry = QrCodeEntry(
            id = "qr-${UUID.randomUUID().toString().take(8)}",
            label = label.trim().ifBlank { "QR Code" },
            rawValue = rawValue,
        )
        context.owakeDataStore.edit { edit ->
            val current = decodeQrCodes(edit[KEY_QR_CODES]).toMutableList()
            current.add(0, entry)
            edit[KEY_QR_CODES] = json.encodeToString(current)
        }
        return entry
    }

    suspend fun deleteQrCode(id: String) {
        context.owakeDataStore.edit { edit ->
            val current = decodeQrCodes(edit[KEY_QR_CODES]).filterNot { it.id == id }
            edit[KEY_QR_CODES] = json.encodeToString(current)
        }
    }

    suspend fun getScanItemsSnapshot(): List<ScanItemEntry> = scanItemsFlow.first()

    suspend fun addScanItem(name: String) {
        val trimmed = name.trim()
        if (trimmed.isBlank()) return
        context.owakeDataStore.edit { edit ->
            val current = (edit[KEY_SCAN_ITEMS]?.let(::decodeScanItems) ?: DEFAULT_SCAN_ITEMS).toMutableList()
            if (current.none { it.name.equals(trimmed, ignoreCase = true) }) {
                current.add(
                    0,
                    ScanItemEntry(
                        id = "item-${UUID.randomUUID().toString().take(8)}",
                        name = trimmed,
                        enabled = true,
                    ),
                )
            }
            edit[KEY_SCAN_ITEMS] = json.encodeToString(current)
        }
    }

    suspend fun toggleScanItem(id: String, enabled: Boolean) {
        context.owakeDataStore.edit { edit ->
            val current = (edit[KEY_SCAN_ITEMS]?.let(::decodeScanItems) ?: DEFAULT_SCAN_ITEMS).map {
                if (it.id == id) it.copy(enabled = enabled) else it
            }
            edit[KEY_SCAN_ITEMS] = json.encodeToString(current)
        }
    }

    suspend fun deleteScanItem(id: String) {
        context.owakeDataStore.edit { edit ->
            val current = (edit[KEY_SCAN_ITEMS]?.let(::decodeScanItems) ?: DEFAULT_SCAN_ITEMS)
                .filterNot { it.id == id }
            edit[KEY_SCAN_ITEMS] = json.encodeToString(current)
        }
    }

    suspend fun getSettingsSnapshot(): AppSettings = settingsFlow.first()

    suspend fun updateSettings(transform: (AppSettings) -> AppSettings) {
        context.owakeDataStore.edit { edit ->
            val current = decodeSettings(edit[KEY_SETTINGS])
            edit[KEY_SETTINGS] = json.encodeToString(transform(current))
        }
    }

    suspend fun recordWakeCompletion(
        missionType: MissionType?,
        dismissDurationSeconds: Int,
        nowMillis: Long = System.currentTimeMillis(),
        todayEpochDay: Long = LocalDate.now().toEpochDay(),
    ) {
        context.owakeDataStore.edit { edit ->
            val current = decodeWakeStats(edit[KEY_WAKE_STATS])
            val nextStreak = when {
                current.lastWakeEpochDay == todayEpochDay -> current.currentStreakDays.coerceAtLeast(1)
                current.lastWakeEpochDay == todayEpochDay - 1L -> current.currentStreakDays + 1
                else -> 1
            }
            val safeSecs = dismissDurationSeconds.coerceIn(0, 3600)
            val entry = WakeLogEntry(
                timestampMillis = nowMillis,
                missionType = missionType,
                dismissDurationSeconds = safeSecs,
            )
            val updated = current.copy(
                currentStreakDays = nextStreak,
                bestStreakDays = maxOf(current.bestStreakDays, nextStreak),
                lastWakeEpochDay = todayEpochDay,
                totalCompletions = current.totalCompletions + 1,
                totalDismissSeconds = current.totalDismissSeconds + safeSecs,
                recentLogs = (listOf(entry) + current.recentLogs).take(14),
            )
            edit[KEY_WAKE_STATS] = json.encodeToString(updated)
        }
    }

    suspend fun clearWakeStats() {
        context.owakeDataStore.edit { edit ->
            edit[KEY_WAKE_STATS] = json.encodeToString(WakeStreakStats())
        }
    }

    private fun mirrorAlarmsToDirectBoot(encoded: String) {
        runCatching {
            deviceProtectedPrefs.edit().putString(DP_KEY_ALARMS, encoded).apply()
        }
    }

    private fun decodeAlarms(raw: String?): List<Alarm> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching { json.decodeFromString<List<Alarm>>(raw) }.getOrDefault(emptyList())
    }

    private fun decodeQrCodes(raw: String?): List<QrCodeEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching { json.decodeFromString<List<QrCodeEntry>>(raw) }.getOrDefault(emptyList())
    }

    private fun decodeScanItems(raw: String?): List<ScanItemEntry> {
        if (raw.isNullOrBlank()) return DEFAULT_SCAN_ITEMS
        return runCatching { json.decodeFromString<List<ScanItemEntry>>(raw) }.getOrDefault(DEFAULT_SCAN_ITEMS)
    }

    private fun decodeSettings(raw: String?): AppSettings {
        if (raw.isNullOrBlank()) return AppSettings()
        // Migrate legacy accent enum values ("DYNAMIC", "ROSE", "BLUE", "GREEN", "AMBER") cleanly
        val migrated = raw
            .replace("\"accentOption\":\"DYNAMIC\"", "\"accentOption\":\"SYSTEM\"")
            .replace("\"accentOption\":\"ROSE\"", "\"accentOption\":\"CUSTOM\",\"customAccentArgb\":4292652974")
            .replace("\"accentOption\":\"BLUE\"", "\"accentOption\":\"CUSTOM\",\"customAccentArgb\":4281570815")
            .replace("\"accentOption\":\"GREEN\"", "\"accentOption\":\"CUSTOM\",\"customAccentArgb\":4281256266")
            .replace("\"accentOption\":\"AMBER\"", "\"accentOption\":\"CUSTOM\",\"customAccentArgb\":4294286914")
        return runCatching { json.decodeFromString<AppSettings>(migrated) }.getOrDefault(AppSettings())
    }

    private fun decodeWakeStats(raw: String?): WakeStreakStats {
        if (raw.isNullOrBlank()) return WakeStreakStats()
        return runCatching { json.decodeFromString<WakeStreakStats>(raw) }.getOrDefault(WakeStreakStats())
    }
}
