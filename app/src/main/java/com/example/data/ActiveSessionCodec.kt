package com.example.data

import org.json.JSONArray
import org.json.JSONObject

object ActiveSessionCodec {
    fun encodeEntries(entries: List<ActiveTimerEntry>): String {
        val arr = JSONArray()
        for (entry in entries) {
            val obj = JSONObject().apply {
                put("timerId", entry.timerId)
                put("bookName", entry.bookName)
                put("baseDurationMinutes", entry.baseDurationMinutes)
                put("totalPlannedMs", entry.totalPlannedMs)
                put("remainingMs", entry.remainingMs)
                put("actualReadMs", entry.actualReadMs)
                put("extensionsUsed", entry.extensionsUsed)
                put("status", entry.status.name)
            }
            arr.put(obj)
        }
        return arr.toString()
    }

    fun decodeEntries(json: String): List<ActiveTimerEntry> {
        return try {
            val arr = JSONArray(json)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val statusName = obj.optString("status", TimerItemStatus.PENDING.name)
                    val status = runCatching { TimerItemStatus.valueOf(statusName) }
                        .getOrDefault(TimerItemStatus.PENDING)
                    add(
                        ActiveTimerEntry(
                            timerId = obj.optLong("timerId", 0L),
                            bookName = obj.optString("bookName", ""),
                            baseDurationMinutes = obj.optInt("baseDurationMinutes", 1),
                            totalPlannedMs = obj.optLong("totalPlannedMs", 60_000L),
                            remainingMs = obj.optLong("remainingMs", 0L),
                            actualReadMs = obj.optLong("actualReadMs", 0L),
                            extensionsUsed = obj.optInt("extensionsUsed", 0),
                            status = status,
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
