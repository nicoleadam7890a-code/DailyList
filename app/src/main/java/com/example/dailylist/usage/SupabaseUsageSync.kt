package com.example.dailylist.usage

import android.content.Context
import android.os.Build
import android.provider.Settings
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

data class UsageSyncRow(
    val deviceId: String,
    val deviceModel: String,
    val dateKey: String,
    val packageName: String,
    val appName: String,
    val foregroundMillis: Long,
    val foregroundHours: Double,
    val lastUsedMillis: Long,
    val updatedAtIso: String
)

object SupabaseUsageSync {

    private const val SUPABASE_URL = "https://nrgqiwropgsoovrlojmg.supabase.co"
    private const val SUPABASE_KEY = "sb_publishable_TEqSqW0iRGF7bjvG0ZRqjQ_LmKbgHtR"
    private const val TABLE_NAME = "app_usage_daily"
    private const val PREFS_NAME = "dailylist_sync_prefs"
    private const val KEY_DEVICE_ID = "device_id"
    private const val TIMEOUT_MS = 15_000

    fun syncSnapshot(context: Context, snapshot: DailyUsageSnapshot): Boolean {
        if (snapshot.apps.isEmpty()) return true
        val deviceId = getOrCreateDeviceId(context)
        val deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}".trim()
        val rows = buildUpsertRows(deviceId, deviceModel, snapshot)
        val payload = serializeRowsToJson(rows)

        val endpoint = "$SUPABASE_URL/rest/v1/$TABLE_NAME?on_conflict=device_id,date_key,package_name"
        return runCatching {
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                doOutput = true
                setRequestProperty("apikey", SUPABASE_KEY)
                setRequestProperty("Authorization", "Bearer $SUPABASE_KEY")
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Prefer", "resolution=merge-duplicates,return=minimal")
            }
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(payload)
            }
            val code = conn.responseCode
            conn.disconnect()
            code in 200..299
        }.getOrDefault(false)
    }

    internal fun buildUpsertRows(
        deviceId: String,
        deviceModel: String,
        snapshot: DailyUsageSnapshot
    ): List<UsageSyncRow> {
        val updatedIso = formatIsoUtc(snapshot.updatedAtMillis)
        return snapshot.apps.map { app ->
            UsageSyncRow(
                deviceId = deviceId,
                deviceModel = deviceModel,
                dateKey = snapshot.dateKey,
                packageName = app.packageName,
                appName = app.appName,
                foregroundMillis = app.foregroundMillis,
                foregroundHours = Math.round(app.foregroundHours * 1000.0) / 1000.0,
                lastUsedMillis = app.lastUsedMillis,
                updatedAtIso = updatedIso
            )
        }
    }

    internal fun serializeRowsToJson(rows: List<UsageSyncRow>): String =
        rows.joinToString(prefix = "[", postfix = "]", separator = ",") { row ->
            buildString {
                append('{')
                append("\"device_id\":\"").append(escapeJson(row.deviceId)).append("\",")
                append("\"device_model\":\"").append(escapeJson(row.deviceModel)).append("\",")
                append("\"date_key\":\"").append(escapeJson(row.dateKey)).append("\",")
                append("\"package_name\":\"").append(escapeJson(row.packageName)).append("\",")
                append("\"app_name\":\"").append(escapeJson(row.appName)).append("\",")
                append("\"foreground_millis\":").append(row.foregroundMillis).append(',')
                append("\"foreground_hours\":").append(row.foregroundHours).append(',')
                append("\"last_used_millis\":").append(row.lastUsedMillis).append(',')
                append("\"updated_at\":\"").append(escapeJson(row.updatedAtIso)).append('"')
                append('}')
            }
        }

    private fun escapeJson(value: String): String = buildString(value.length) {
        for (ch in value) {
            when (ch) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> append(ch)
            }
        }
    }

    private fun getOrCreateDeviceId(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val cached = prefs.getString(KEY_DEVICE_ID, null)
        if (!cached.isNullOrBlank()) return cached

        val androidId = runCatching {
            Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
        }.getOrNull()
        val id = if (!androidId.isNullOrBlank()) androidId else UUID.randomUUID().toString()
        prefs.edit().putString(KEY_DEVICE_ID, id).apply()
        return id
    }

    private fun formatIsoUtc(timeMillis: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("UTC")
        return sdf.format(Date(timeMillis))
    }
}
