package com.example.models

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Thread-safe wrapper around [SimpleDateFormat] backed by a per-thread [ThreadLocal] cache.
 * Eliminates NumberFormatException and corrupted timestamp races when formatting/parsing
 * concurrently across Main and Dispatchers.IO without adding external date libraries or lock contention.
 */
class ThreadSafeDateFormat(
    private val pattern: String,
    private val locale: Locale = Locale.US
) {
    private val local = ThreadLocal<SimpleDateFormat>()

    private fun formatter(): SimpleDateFormat {
        val existing = local.get()
        if (existing != null) return existing
        val created = SimpleDateFormat(pattern, locale)
        local.set(created)
        return created
    }

    fun format(date: Date = Date()): String = formatter().format(date)

    fun formatMillis(millis: Long): String = format(Date(millis))

    fun parse(source: String): Date? = runCatching { formatter().parse(source) }.getOrNull()
}

/**
 * Centralized, thread-safe date & timestamp formatters shared across DEVEN.
 */
object DevenDateFormats {
    val time: ThreadSafeDateFormat = ThreadSafeDateFormat("HH:mm:ss", Locale.US)
    val timeMillis: ThreadSafeDateFormat = ThreadSafeDateFormat("HH:mm:ss.SSS", Locale.US)
    val timeMinute: ThreadSafeDateFormat = ThreadSafeDateFormat("HH:mm", Locale.US)
    val dateTimeMinute: ThreadSafeDateFormat = ThreadSafeDateFormat("yyyy-MM-dd HH:mm", Locale.US)
    val isoDateTime: ThreadSafeDateFormat = ThreadSafeDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
    val dayKey: ThreadSafeDateFormat = ThreadSafeDateFormat("yyyy-MM-dd", Locale.US)
    val shortWeekdayEn: ThreadSafeDateFormat = ThreadSafeDateFormat("EEE", Locale.US)
    val compactFileStamp: ThreadSafeDateFormat = ThreadSafeDateFormat("yyyyMMdd_HHmmss", Locale.US)
    val compactTime: ThreadSafeDateFormat = ThreadSafeDateFormat("HHmmss", Locale.US)

    fun nowTime(): String = time.format(Date())
    fun nowTimeMinute(): String = timeMinute.format(Date())
    fun nowDateTimeMinute(): String = dateTimeMinute.format(Date())
    fun nowIsoDateTime(): String = isoDateTime.format(Date())
    fun nowCompactFileStamp(): String = compactFileStamp.format(Date())
    fun nowCompactTime(): String = compactTime.format(Date())
    fun todayDayKey(nowMillis: Long = System.currentTimeMillis()): String = dayKey.formatMillis(nowMillis)
}
