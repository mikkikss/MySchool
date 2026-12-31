package ru.mikkikss.myschool.data

import android.content.Context
import androidx.core.content.edit
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.io.File

enum class ThemeMode { SYSTEM, DARK, LIGHT }
enum class FestiveThemeMode { AUTO, ON, OFF }

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val amoledBlack: Boolean = false,
    val dynamicColor: Boolean = false,
    val showLessonNumbers: Boolean = true,
    val showBreaks: Boolean = true,
    val roundingThreshold: Float = 0.55f,
    val subjectCardScale: Float = 1.0f,
    val notificationsEnabled: Boolean = true,
    val notifyIntervalMinutes: Int = 15,
    val notifyWifiOnly: Boolean = false,
    val aiApiKey: String = "",
    val aiBaseUrl: String = "",
    val aiModel: String = "",
    val useCustomScheduleByDefault: Boolean = true,
    val marksDateSortByPlaced: Boolean = true,
    val preferLocalPhotoOcr: Boolean = true,
    val localOcrProfileId: String = LocalOcrProfile.BALANCED.id,
    val autoCheckUpdates: Boolean = true,
    val autoDownloadUpdates: Boolean = true,
    val festiveThemeMode: FestiveThemeMode = FestiveThemeMode.AUTO,
    val festiveSnowEnabled: Boolean = true,
)

data class AuthSession(
    val regionId: String,
    val token: String,
    val isDemo: Boolean = false,
    val childIndex: Int = 0,
) {
    val region: Region get() = Region.byId(regionId)
}

class LocalStore(context: Context) {
    private val appContext = context.applicationContext
    private val authPrefs = appContext.getSharedPreferences("myschool_auth", Context.MODE_PRIVATE)
    private val settingsPrefs = appContext.getSharedPreferences("myschool_settings", Context.MODE_PRIVATE)
    private val snapshotFile = File(appContext.filesDir, "diary_snapshot_v1.json")
    private val customSchedulesFile = File(appContext.filesDir, "custom_schedules_v1.json")
    val schedulePhotosDir = File(appContext.filesDir, "schedule_photos").apply { mkdirs() }
    val avatarsDir = File(appContext.filesDir, "avatars").apply { mkdirs() }
    private val gson = Gson()

    // --- Auth session ---

    fun getSession(): AuthSession? {
        val token = authPrefs.getString("token", null)
        if (token.isNullOrBlank()) return null
        return AuthSession(
            regionId = authPrefs.getString("region_id", Region.TATARSTAN.id) ?: Region.TATARSTAN.id,
            token = token,
            isDemo = authPrefs.getBoolean("is_demo", false),
            childIndex = authPrefs.getInt("child_index", 0),
        )
    }

    fun saveSession(session: AuthSession) {
        authPrefs.edit {
            putString("region_id", session.regionId)
            putString("token", session.token)
            putBoolean("is_demo", session.isDemo)
            putInt("child_index", session.childIndex)
        }
    }

    fun saveChildIndex(index: Int) {
        authPrefs.edit { putInt("child_index", index) }
    }

    fun savePendingOAuth(regionId: String, state: String) {
        authPrefs.edit {
            putString("pending_region_id", regionId)
            putString("pending_state", state)
        }
    }

    fun getPendingRegion(): Region = Region.byId(authPrefs.getString("pending_region_id", null))
    fun getPendingState(): String = authPrefs.getString("pending_state", "") ?: ""

    fun clearSession() {
        authPrefs.edit { clear() }
        runCatching { if (snapshotFile.exists()) snapshotFile.delete() }
        settingsPrefs.edit {
            remove("known_mark_ids")
            settingsPrefs.all.keys.filter { it.startsWith("known_mark_ids_") }.forEach { remove(it) }
        }
    }

    // --- Offline snapshot cache ---

    fun saveSnapshot(snapshot: AppSnapshot) {
        runCatching {
            val tmp = File(appContext.filesDir, "diary_snapshot_v1.tmp")
            tmp.writeText(gson.toJson(snapshot), Charsets.UTF_8)
            tmp.renameTo(snapshotFile)
        }
    }

    fun loadSnapshot(expectedRegionId: String): AppSnapshot? {
        if (!snapshotFile.exists()) return null
        return runCatching {
            val snap = gson.fromJson(snapshotFile.readText(Charsets.UTF_8), AppSnapshot::class.java)
            if (snap != null && snap.regionId == expectedRegionId && snap.profile.children.isNotEmpty()) snap
            else null
        }.getOrNull()
    }

    // --- Settings ---

    fun loadSettings(): AppSettings {
        val modeName = settingsPrefs.getString("theme_mode", ThemeMode.DARK.name)
        val themeMode = runCatching { ThemeMode.valueOf(modeName ?: ThemeMode.DARK.name) }
            .getOrDefault(ThemeMode.DARK)
        val festiveName = settingsPrefs.getString("festive_theme_mode", FestiveThemeMode.AUTO.name)
        val festiveMode = runCatching { FestiveThemeMode.valueOf(festiveName ?: FestiveThemeMode.AUTO.name) }
            .getOrDefault(FestiveThemeMode.AUTO)
        return AppSettings(
            themeMode = themeMode,
            amoledBlack = settingsPrefs.getBoolean("amoled_black", false),
            dynamicColor = settingsPrefs.getBoolean("dynamic_color", false),
            showLessonNumbers = settingsPrefs.getBoolean("show_lesson_numbers", true),
            showBreaks = settingsPrefs.getBoolean("show_breaks", true),
            roundingThreshold = settingsPrefs.getFloat("rounding_threshold", 0.55f).coerceIn(0.45f, 0.75f),
            subjectCardScale = settingsPrefs.getFloat("subject_card_scale", 1.0f).coerceIn(0.75f, 1.25f),
            notificationsEnabled = settingsPrefs.getBoolean("notify_enabled", true),
            notifyIntervalMinutes = settingsPrefs.getInt("notify_interval", 15).coerceIn(10, 120),
            notifyWifiOnly = settingsPrefs.getBoolean("notify_wifi_only", false),
            aiApiKey = settingsPrefs.getString("ai_api_key", "") ?: "",
            aiBaseUrl = settingsPrefs.getString("ai_base_url", "") ?: "",
            aiModel = settingsPrefs.getString("ai_model", "") ?: "",
            useCustomScheduleByDefault = settingsPrefs.getBoolean("use_custom_schedule_default", true),
            marksDateSortByPlaced = settingsPrefs.getBoolean("marks_date_sort_by_placed", true),
            preferLocalPhotoOcr = settingsPrefs.getBoolean("prefer_local_photo_ocr", true),
            localOcrProfileId = settingsPrefs.getString("local_ocr_profile", LocalOcrProfile.BALANCED.id) ?: LocalOcrProfile.BALANCED.id,
            autoCheckUpdates = settingsPrefs.getBoolean("auto_check_updates", true),
            autoDownloadUpdates = settingsPrefs.getBoolean("auto_download_updates", true),
            festiveThemeMode = festiveMode,
            festiveSnowEnabled = settingsPrefs.getBoolean("festive_snow_enabled", true),
        )
    }

    fun saveSettings(s: AppSettings) {
        settingsPrefs.edit {
            putString("theme_mode", s.themeMode.name)
            putBoolean("amoled_black", s.amoledBlack)
            putBoolean("dynamic_color", s.dynamicColor)
            putBoolean("show_lesson_numbers", s.showLessonNumbers)
            putBoolean("show_breaks", s.showBreaks)
            putFloat("rounding_threshold", s.roundingThreshold)
            putFloat("subject_card_scale", s.subjectCardScale)
            putBoolean("notify_enabled", s.notificationsEnabled)
            putInt("notify_interval", s.notifyIntervalMinutes)
            putBoolean("notify_wifi_only", s.notifyWifiOnly)
            putString("ai_api_key", s.aiApiKey.trim())
            putString("ai_base_url", s.aiBaseUrl.trim())
            putString("ai_model", s.aiModel.trim())
            putBoolean("use_custom_schedule_default", s.useCustomScheduleByDefault)
            putBoolean("marks_date_sort_by_placed", s.marksDateSortByPlaced)
            putBoolean("prefer_local_photo_ocr", s.preferLocalPhotoOcr)
            putString("local_ocr_profile", s.localOcrProfileId)
            putBoolean("auto_check_updates", s.autoCheckUpdates)
            putBoolean("auto_download_updates", s.autoDownloadUpdates)
            putString("festive_theme_mode", s.festiveThemeMode.name)
            putBoolean("festive_snow_enabled", s.festiveSnowEnabled)
        }
    }

    // --- Custom / Photo Schedules ---

    fun loadCustomSchedules(): Map<String, CustomDaySchedule> {
        if (!customSchedulesFile.exists()) return emptyMap()
        return runCatching {
            val type = object : TypeToken<Map<String, CustomDaySchedule>>() {}.type
            gson.fromJson<Map<String, CustomDaySchedule>>(customSchedulesFile.readText(Charsets.UTF_8), type)
                ?: emptyMap()
        }.getOrDefault(emptyMap())
    }

    fun saveCustomSchedule(schedule: CustomDaySchedule): Map<String, CustomDaySchedule> {
        val map = loadCustomSchedules().toMutableMap()
        map[schedule.dateIso] = schedule.copy(updatedAtMs = System.currentTimeMillis())
        runCatching {
            val tmp = File(appContext.filesDir, "custom_schedules_v1.tmp")
            tmp.writeText(gson.toJson(map), Charsets.UTF_8)
            tmp.renameTo(customSchedulesFile)
        }
        return map
    }

    fun deleteCustomSchedule(dateIso: String): Map<String, CustomDaySchedule> {
        val map = loadCustomSchedules().toMutableMap()
        val removed = map.remove(dateIso)
        removed?.photoPath?.let { path -> runCatching { File(path).delete() } }
        runCatching {
            val tmp = File(appContext.filesDir, "custom_schedules_v1.tmp")
            tmp.writeText(gson.toJson(map), Charsets.UTF_8)
            tmp.renameTo(customSchedulesFile)
        }
        return map
    }

    // --- Classmate custom names ---

    fun loadClassmateNames(): Map<String, String> {
        val raw = settingsPrefs.getString("classmate_names_json", null) ?: return emptyMap()
        return runCatching {
            val type = object : TypeToken<Map<String, String>>() {}.type
            gson.fromJson<Map<String, String>>(raw, type) ?: emptyMap()
        }.getOrDefault(emptyMap())
    }

    fun saveClassmateName(personId: String, name: String): Map<String, String> {
        val map = loadClassmateNames().toMutableMap()
        val clean = name.trim()
        if (clean.isBlank()) map.remove(personId) else map[personId] = clean
        settingsPrefs.edit { putString("classmate_names_json", gson.toJson(map)) }
        return map
    }

    fun clearClassmateNames(): Map<String, String> {
        settingsPrefs.edit { remove("classmate_names_json") }
        return emptyMap()
    }

    // --- Custom user avatars ---

    fun loadCustomAvatars(): Map<String, String> {
        val raw = settingsPrefs.getString("custom_avatars_json", null) ?: return emptyMap()
        return runCatching {
            val type = object : TypeToken<Map<String, String>>() {}.type
            gson.fromJson<Map<String, String>>(raw, type) ?: emptyMap()
        }.getOrDefault(emptyMap())
    }

    fun saveCustomAvatar(personId: String, path: String?): Map<String, String> {
        val map = loadCustomAvatars().toMutableMap()
        val prev = map[personId]
        if (!prev.isNullOrBlank() && prev != path) {
            runCatching { File(prev).delete() }
        }
        if (path.isNullOrBlank()) map.remove(personId) else map[personId] = path
        settingsPrefs.edit { putString("custom_avatars_json", gson.toJson(map)) }
        return map
    }

    // --- Known marks for notifications (scoped by region + student) ---

    private fun knownMarksKey(regionId: String?, studentId: Long?): String =
        if (!regionId.isNullOrBlank() && studentId != null && studentId > 0L) {
            "known_mark_ids_${regionId}_$studentId"
        } else {
            "known_mark_ids"
        }

    fun getKnownMarkIds(regionId: String? = null, studentId: Long? = null): Set<Long> {
        val key = knownMarksKey(regionId, studentId)
        val raw = settingsPrefs.getStringSet(key, null)
            ?: if (key != "known_mark_ids") settingsPrefs.getStringSet("known_mark_ids", emptySet()) else emptySet()
        return raw.orEmpty().mapNotNull { it.toLongOrNull() }.toSet()
    }

    fun saveKnownMarkIds(ids: Set<Long>, regionId: String? = null, studentId: Long? = null) {
        val key = knownMarksKey(regionId, studentId)
        settingsPrefs.edit {
            putStringSet(key, ids.map { it.toString() }.toSet())
        }
    }

    // --- Storage usage helpers ---

    private fun dirSizeBytes(dir: File): Long {
        if (!dir.exists()) return 0L
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    fun schedulePhotosSizeBytes(): Long = dirSizeBytes(schedulePhotosDir)
    fun avatarsSizeBytes(): Long = dirSizeBytes(avatarsDir)
    fun snapshotSizeBytes(): Long = if (snapshotFile.exists()) snapshotFile.length() else 0L

    fun clearSchedulePhotosCache(): Map<String, CustomDaySchedule> {
        runCatching {
            schedulePhotosDir.listFiles()?.forEach { it.delete() }
            if (customSchedulesFile.exists()) customSchedulesFile.delete()
        }
        return emptyMap()
    }

    fun clearSnapshotFile() {
        runCatching { if (snapshotFile.exists()) snapshotFile.delete() }
    }

    // --- Update check timestamp ---

    fun getLastUpdateCheckMs(): Long =
        settingsPrefs.getLong("last_update_check_ms", 0L)

    fun saveLastUpdateCheckMs(ms: Long) {
        settingsPrefs.edit { putLong("last_update_check_ms", ms) }
    }

    // --- Festive New Year state ---

    fun getDismissedNewYearYear(): Int =
        settingsPrefs.getInt("dismissed_new_year_banner", 0)

    fun saveDismissedNewYearYear(year: Int) {
        settingsPrefs.edit { putInt("dismissed_new_year_banner", year) }
    }

    fun getCelebratedNewYear(): Int =
        settingsPrefs.getInt("celebrated_new_year_fireworks", 0)

    fun saveCelebratedNewYear(year: Int) {
        settingsPrefs.edit { putInt("celebrated_new_year_fireworks", year) }
    }
}
