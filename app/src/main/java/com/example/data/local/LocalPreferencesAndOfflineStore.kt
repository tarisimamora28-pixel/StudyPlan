package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.LectureNote
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

private val Context.kuliahKuDataStore: DataStore<Preferences> by preferencesDataStore(name = "kuliahku_prefs")

data class LocalAppPreferences(
    val darkMode: Boolean = false,
    val offlineMode: Boolean = false,
    val dailyReminderEnabled: Boolean = true,
    val dailyReminderHour: Int = 19,
    val dailyReminderMinute: Int = 0,
    val greetingOverride: String = "",
    val connectedLink: String = ""
)

class LocalPreferencesAndOfflineStore(private val context: Context) {

    private object Keys {
        val DARK_MODE = booleanPreferencesKey("dark_mode")
        val OFFLINE_MODE = booleanPreferencesKey("offline_mode")
        val DAILY_REMINDER_ENABLED = booleanPreferencesKey("daily_reminder_enabled")
        val DAILY_REMINDER_HOUR = intPreferencesKey("daily_reminder_hour")
        val DAILY_REMINDER_MINUTE = intPreferencesKey("daily_reminder_minute")
        val GREETING_OVERRIDE = stringPreferencesKey("greeting_override")
        val CONNECTED_LINK = stringPreferencesKey("connected_link")
    }

    val preferencesFlow: Flow<LocalAppPreferences> = context.kuliahKuDataStore.data.map { prefs ->
        LocalAppPreferences(
            darkMode = prefs[Keys.DARK_MODE] ?: false,
            offlineMode = prefs[Keys.OFFLINE_MODE] ?: false,
            dailyReminderEnabled = prefs[Keys.DAILY_REMINDER_ENABLED] ?: true,
            dailyReminderHour = prefs[Keys.DAILY_REMINDER_HOUR] ?: 19,
            dailyReminderMinute = prefs[Keys.DAILY_REMINDER_MINUTE] ?: 0,
            greetingOverride = prefs[Keys.GREETING_OVERRIDE] ?: "",
            connectedLink = prefs[Keys.CONNECTED_LINK] ?: ""
        )
    }

    suspend fun setDarkMode(enabled: Boolean) {
        context.kuliahKuDataStore.edit { it[Keys.DARK_MODE] = enabled }
    }

    suspend fun setOfflineMode(enabled: Boolean) {
        context.kuliahKuDataStore.edit { it[Keys.OFFLINE_MODE] = enabled }
    }

    suspend fun setDailyReminder(enabled: Boolean, hour: Int, minute: Int) {
        context.kuliahKuDataStore.edit {
            it[Keys.DAILY_REMINDER_ENABLED] = enabled
            it[Keys.DAILY_REMINDER_HOUR] = hour.coerceIn(0, 23)
            it[Keys.DAILY_REMINDER_MINUTE] = minute.coerceIn(0, 59)
        }
    }

    suspend fun setGreetingOverride(greeting: String) {
        context.kuliahKuDataStore.edit { it[Keys.GREETING_OVERRIDE] = greeting }
    }

    suspend fun setConnectedLink(url: String) {
        context.kuliahKuDataStore.edit { it[Keys.CONNECTED_LINK] = url }
    }

    /**
     * Persists notes marked with offlineCached = true into internal app storage
     * so study materials remain directly readable even without connectivity.
     */
    suspend fun syncOfflineMaterials(notes: List<LectureNote>) = withContext(Dispatchers.IO) {
        val dir = File(context.filesDir, "offline")
        if (!dir.exists()) dir.mkdirs()
        val outFile = File(dir, "offline_notes.json")
        val arr = JSONArray()
        notes.filter { it.offlineCached }.forEach { note ->
            arr.put(
                JSONObject().apply {
                    put("id", note.id)
                    put("title", note.title)
                    put("courseName", note.courseName)
                    put("content", note.content)
                    put("materialUrl", note.materialUrl)
                }
            )
        }
        outFile.writeText(arr.toString())
    }

    suspend fun readOfflineMaterials(): List<LectureNote> = withContext(Dispatchers.IO) {
        val outFile = File(File(context.filesDir, "offline"), "offline_notes.json")
        if (!outFile.exists()) return@withContext emptyList()
        val raw = runCatching { outFile.readText() }.getOrNull() ?: return@withContext emptyList()
        val arr = runCatching { JSONArray(raw) }.getOrNull() ?: return@withContext emptyList()
        buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                add(
                    LectureNote(
                        id = obj.optString("id"),
                        title = obj.optString("title"),
                        courseName = obj.optString("courseName"),
                        content = obj.optString("content"),
                        offlineCached = true,
                        materialUrl = obj.optString("materialUrl")
                    )
                )
            }
        }
    }
}
