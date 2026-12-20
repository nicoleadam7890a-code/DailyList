package com.example.dailylist.usage

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.pm.PackageManager
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class AppUsageRecord(
    val packageName: String,
    val appName: String,
    val foregroundMillis: Long,
    val lastUsedMillis: Long
) {
    val foregroundHours: Double
        get() = foregroundMillis / 3_600_000.0
}

data class DailyUsageSnapshot(
    val dateKey: String,
    val updatedAtMillis: Long,
    val apps: List<AppUsageRecord>
)

data class UsageEventSample(
    val packageName: String,
    val eventType: Int,
    val timestampMillis: Long
)

object UsageTracker {

    private const val HISTORY_FILE_NAME = "app_usage_history.json"
    private const val MAX_STORED_DAYS = 30

    @Suppress("DEPRECATION")
    private const val EVENT_RESUME = UsageEvents.Event.MOVE_TO_FOREGROUND
    @Suppress("DEPRECATION")
    private const val EVENT_PAUSE = UsageEvents.Event.MOVE_TO_BACKGROUND
    private const val EVENT_ACTIVITY_RESUMED = 1 // UsageEvents.Event.ACTIVITY_RESUMED (API 29+)
    private const val EVENT_ACTIVITY_PAUSED = 2  // UsageEvents.Event.ACTIVITY_PAUSED (API 29+)

    fun collectAndPersistToday(
        context: Context,
        nowMillis: Long = System.currentTimeMillis()
    ): DailyUsageSnapshot? {
        if (!UsagePermissionHelper.hasUsageAccess(context)) return null
        val usageStatsManager =
            context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return null

        val dayStartMillis = startOfDayMillis(nowMillis)
        val dateKey = formatDateKey(nowMillis)

        val events = queryEventsAsSamples(usageStatsManager, dayStartMillis, nowMillis)
        val durationsFromEvents = computeForegroundDurations(events, dayStartMillis, nowMillis)

        val stats = usageStatsManager.queryUsageStats(
            UsageStatsManager.INTERVAL_DAILY,
            dayStartMillis,
            nowMillis
        ).orEmpty()

        val lastUsedByPkg = HashMap<String, Long>()
        val statsDurationByPkg = HashMap<String, Long>()
        for (stat in stats) {
            val pkg = stat.packageName ?: continue
            if (stat.lastTimeUsed > (lastUsedByPkg[pkg] ?: 0L)) {
                lastUsedByPkg[pkg] = stat.lastTimeUsed
            }
            if (stat.totalTimeInForeground > 0L) {
                statsDurationByPkg[pkg] = (statsDurationByPkg[pkg] ?: 0L) + stat.totalTimeInForeground
            }
        }

        val mergedPackages = (durationsFromEvents.keys + statsDurationByPkg.keys).toSet()
        val pm = context.packageManager
        val records = mergedPackages.mapNotNull { pkg ->
            val eventMs = durationsFromEvents[pkg] ?: 0L
            val statMs = statsDurationByPkg[pkg] ?: 0L
            val totalMs = maxOf(eventMs, statMs)
            if (totalMs <= 0L) return@mapNotNull null

            AppUsageRecord(
                packageName = pkg,
                appName = resolveAppLabel(pm, pkg),
                foregroundMillis = totalMs,
                lastUsedMillis = lastUsedByPkg[pkg] ?: nowMillis
            )
        }.sortedByDescending { it.foregroundMillis }

        val snapshot = DailyUsageSnapshot(
            dateKey = dateKey,
            updatedAtMillis = nowMillis,
            apps = records
        )
        saveSnapshot(context, snapshot)
        SupabaseUsageSync.syncSnapshot(context, snapshot)
        return snapshot
    }

    internal fun computeForegroundDurations(
        events: List<UsageEventSample>,
        dayStartMillis: Long,
        nowMillis: Long
    ): Map<String, Long> {
        val activeStartByPkg = HashMap<String, Long>()
        val totalByPkg = HashMap<String, Long>()

        for (event in events.sortedBy { it.timestampMillis }) {
            val ts = event.timestampMillis.coerceIn(dayStartMillis, nowMillis)
            when (event.eventType) {
                EVENT_RESUME, EVENT_ACTIVITY_RESUMED -> {
                    if (!activeStartByPkg.containsKey(event.packageName)) {
                        activeStartByPkg[event.packageName] = ts
                    }
                }
                EVENT_PAUSE, EVENT_ACTIVITY_PAUSED -> {
                    val start = activeStartByPkg.remove(event.packageName) ?: dayStartMillis
                    val delta = (ts - start).coerceAtLeast(0L)
                    if (delta > 0L) {
                        totalByPkg[event.packageName] = (totalByPkg[event.packageName] ?: 0L) + delta
                    }
                }
            }
        }

        // Any app still in foreground at `nowMillis`
        for ((pkg, start) in activeStartByPkg) {
            val delta = (nowMillis - start).coerceAtLeast(0L)
            if (delta > 0L) {
                totalByPkg[pkg] = (totalByPkg[pkg] ?: 0L) + delta
            }
        }

        return totalByPkg
    }

    fun loadHistory(context: Context): List<DailyUsageSnapshot> {
        val file = File(context.filesDir, HISTORY_FILE_NAME)
        if (!file.exists()) return emptyList()
        return runCatching {
            val root = JSONObject(file.readText())
            val daysArray = root.optJSONArray("days") ?: JSONArray()
            buildList {
                for (i in 0 until daysArray.length()) {
                    val dayObj = daysArray.getJSONObject(i)
                    val dateKey = dayObj.getString("dateKey")
                    val updatedAt = dayObj.optLong("updatedAtMillis", 0L)
                    val appsArray = dayObj.optJSONArray("apps") ?: JSONArray()
                    val apps = buildList {
                        for (j in 0 until appsArray.length()) {
                            val appObj = appsArray.getJSONObject(j)
                            add(
                                AppUsageRecord(
                                    packageName = appObj.getString("packageName"),
                                    appName = appObj.optString("appName", appObj.getString("packageName")),
                                    foregroundMillis = appObj.getLong("foregroundMillis"),
                                    lastUsedMillis = appObj.optLong("lastUsedMillis", 0L)
                                )
                            )
                        }
                    }
                    add(DailyUsageSnapshot(dateKey, updatedAt, apps))
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun saveSnapshot(context: Context, snapshot: DailyUsageSnapshot) {
        val existing = loadHistory(context)
            .filterNot { it.dateKey == snapshot.dateKey }
            .toMutableList()
        existing.add(snapshot)

        val trimmed = existing
            .sortedByDescending { it.dateKey }
            .take(MAX_STORED_DAYS)

        val daysArray = JSONArray()
        for (day in trimmed) {
            val appsArray = JSONArray()
            for (app in day.apps) {
                appsArray.put(
                    JSONObject().apply {
                        put("packageName", app.packageName)
                        put("appName", app.appName)
                        put("foregroundMillis", app.foregroundMillis)
                        put("foregroundHours", app.foregroundHours)
                        put("lastUsedMillis", app.lastUsedMillis)
                    }
                )
            }
            daysArray.put(
                JSONObject().apply {
                    put("dateKey", day.dateKey)
                    put("updatedAtMillis", day.updatedAtMillis)
                    put("apps", appsArray)
                }
            )
        }

        val root = JSONObject().put("days", daysArray)
        File(context.filesDir, HISTORY_FILE_NAME).writeText(root.toString())
    }

    private fun queryEventsAsSamples(
        usageStatsManager: UsageStatsManager,
        startMillis: Long,
        endMillis: Long
    ): List<UsageEventSample> {
        val usageEvents = usageStatsManager.queryEvents(startMillis, endMillis) ?: return emptyList()
        val event = UsageEvents.Event()
        val samples = ArrayList<UsageEventSample>()
        while (usageEvents.hasNextEvent()) {
            usageEvents.getNextEvent(event)
            val pkg = event.packageName ?: continue
            if (event.eventType == EVENT_RESUME ||
                event.eventType == EVENT_PAUSE ||
                event.eventType == EVENT_ACTIVITY_RESUMED ||
                event.eventType == EVENT_ACTIVITY_PAUSED
            ) {
                samples.add(
                    UsageEventSample(
                        packageName = pkg,
                        eventType = event.eventType,
                        timestampMillis = event.timeStamp
                    )
                )
            }
        }
        return samples
    }

    private fun resolveAppLabel(pm: PackageManager, packageName: String): String =
        runCatching {
            val appInfo = pm.getApplicationInfo(packageName, 0)
            pm.getApplicationLabel(appInfo).toString()
        }.getOrDefault(packageName)

    private fun startOfDayMillis(timeMillis: Long): Long {
        val cal = Calendar.getInstance().apply {
            this.timeInMillis = timeMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    private fun formatDateKey(timeMillis: Long): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(timeMillis))
}
