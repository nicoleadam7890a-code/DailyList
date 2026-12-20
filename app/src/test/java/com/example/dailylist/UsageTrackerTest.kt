package com.example.dailylist

import com.example.dailylist.usage.AppUsageRecord
import com.example.dailylist.usage.DailyUsageSnapshot
import com.example.dailylist.usage.SupabaseUsageSync
import com.example.dailylist.usage.UsageEventSample
import com.example.dailylist.usage.UsageTracker
import org.junit.Assert.assertEquals
import org.junit.Test

class UsageTrackerTest {

    @Test
    fun `computeForegroundDurations accumulates paired resume and pause events`() {
        val dayStart = 1_000_000L
        val now = 1_000_000L + 3_600_000L // +1 hour

        val events = listOf(
            UsageEventSample("com.app.one", 1, dayStart + 60_000L),
            UsageEventSample("com.app.one", 2, dayStart + 1_860_000L), // 30 min
            UsageEventSample("com.app.two", 1, dayStart + 2_000_000L),
            UsageEventSample("com.app.two", 2, dayStart + 2_900_000L)  // 15 min
        )

        val result = UsageTracker.computeForegroundDurations(events, dayStart, now)

        assertEquals(1_800_000L, result["com.app.one"])
        assertEquals(900_000L, result["com.app.two"])
    }

    @Test
    fun `computeForegroundDurations counts active app until nowMillis`() {
        val dayStart = 0L
        val now = 7_200_000L // 2 hours

        val events = listOf(
            UsageEventSample("com.app.active", 1, 3_600_000L) // opened 1 hour ago, still open
        )

        val result = UsageTracker.computeForegroundDurations(events, dayStart, now)

        assertEquals(3_600_000L, result["com.app.active"])
    }

    @Test
    fun `buildUpsertPayload formats Supabase columns accurately`() {
        val snapshot = DailyUsageSnapshot(
            dateKey = "2026-12-20",
            updatedAtMillis = 1_700_000_000_000L,
            apps = listOf(
                AppUsageRecord(
                    packageName = "com.example.dailylist",
                    appName = "DailyList",
                    foregroundMillis = 5_400_000L,
                    lastUsedMillis = 1_700_000_000_000L
                )
            )
        )

        val rows = SupabaseUsageSync.buildUpsertRows("dev-123", "Pixel 8", snapshot)
        assertEquals(1, rows.size)
        val row = rows.first()
        assertEquals("dev-123", row.deviceId)
        assertEquals("Pixel 8", row.deviceModel)
        assertEquals("2026-12-20", row.dateKey)
        assertEquals("com.example.dailylist", row.packageName)
        assertEquals("DailyList", row.appName)
        assertEquals(5_400_000L, row.foregroundMillis)
        assertEquals(1.5, row.foregroundHours, 0.001)

        val json = SupabaseUsageSync.serializeRowsToJson(rows)
        assert(json.contains("\"device_id\":\"dev-123\""))
        assert(json.contains("\"foreground_hours\":1.5"))
    }
}
