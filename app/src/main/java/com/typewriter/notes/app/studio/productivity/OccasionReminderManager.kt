package com.typewriter.notes.app.studio.productivity

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Immutable
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.typewriter.notes.app.MainActivity
import com.typewriter.notes.app.R
import com.typewriter.notes.app.data.repository.BackupSerializer
import com.typewriter.notes.app.notifications.PinnedNoteNotificationManager
import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.occasionRemindersDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "typecraft_occasion_reminders"
)

enum class OccasionType(val id: String, val label: String) {
    BIRTHDAY("birthday", "Birthday"),
    ANNIVERSARY("anniversary", "Anniversary"),
    OTHER("other", "Special Date");

    companion object {
        fun fromId(id: String?): OccasionType =
            entries.firstOrNull { it.id == id } ?: BIRTHDAY
    }
}

@Immutable
data class OccasionReminder(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val type: OccasionType = OccasionType.BIRTHDAY,
    val month: Int,
    val day: Int,
    val noteHint: String = "",
    val enabled: Boolean = true,
    val lastNotifiedYear: Int? = null
)

/**
 * Pure-Kotlin yearly occasion date calculator handling month bounds and Feb 29 leap years safely.
 */
object OccasionDateCalculator {

    fun clampDayForMonth(year: Int, month: Int, day: Int): Int {
        val safeMonth = month.coerceIn(1, 12)
        val maxDay = YearMonth.of(year, safeMonth).lengthOfMonth()
        return day.coerceIn(1, maxDay)
    }

    fun nextOccurrenceDate(
        month: Int,
        day: Int,
        fromDate: LocalDate = LocalDate.now(),
        lastNotifiedYear: Int? = null
    ): LocalDate {
        val safeMonth = month.coerceIn(1, 12)
        var targetYear = fromDate.year
        var targetDay = clampDayForMonth(targetYear, safeMonth, day)
        var candidate = LocalDate.of(targetYear, safeMonth, targetDay)

        if (candidate.isBefore(fromDate) || (lastNotifiedYear != null && lastNotifiedYear >= targetYear)) {
            targetYear += 1
            targetDay = clampDayForMonth(targetYear, safeMonth, day)
            candidate = LocalDate.of(targetYear, safeMonth, targetDay)
        }
        return candidate
    }

    fun daysUntilNext(
        month: Int,
        day: Int,
        fromDate: LocalDate = LocalDate.now(),
        lastNotifiedYear: Int? = null
    ): Int {
        val next = nextOccurrenceDate(month, day, fromDate, lastNotifiedYear)
        return ChronoUnit.DAYS.between(fromDate, next).toInt().coerceAtLeast(0)
    }

    fun nextTriggerEpochMillis(
        month: Int,
        day: Int,
        nowEpochMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
        hourOfDay: Int = 9,
        lastNotifiedYear: Int? = null
    ): Long {
        val nowZdt = Instant.ofEpochMilli(nowEpochMs).atZone(zoneId)
        val today = nowZdt.toLocalDate()
        var nextDate = nextOccurrenceDate(month, day, today, lastNotifiedYear)
        var triggerZdt = nextDate.atTime(hourOfDay.coerceIn(0, 23), 0).atZone(zoneId)
        if (!triggerZdt.isAfter(nowZdt)) {
            val nextYear = nextDate.year + 1
            nextDate = LocalDate.of(
                nextYear,
                month.coerceIn(1, 12),
                clampDayForMonth(nextYear, month, day)
            )
            triggerZdt = nextDate.atTime(hourOfDay.coerceIn(0, 23), 0).atZone(zoneId)
        }
        return triggerZdt.toInstant().toEpochMilli()
    }

    fun formatMonthDay(month: Int, day: Int): String {
        val safeMonth = month.coerceIn(1, 12)
        val safeDay = clampDayForMonth(2024, safeMonth, day)
        val monthName = YearMonth.of(2024, safeMonth).month.getDisplayName(TextStyle.SHORT, Locale.US)
        return "$monthName $safeDay"
    }
}

object OccasionReminderCodec {

    fun serialize(reminders: List<OccasionReminder>): String {
        val sb = StringBuilder(reminders.size * 96 + 16)
        sb.append('[')
        reminders.forEachIndexed { i, item ->
            if (i > 0) sb.append(',')
            sb.append("{\"id\":"); BackupSerializer.appendJsonString(sb, item.id)
            sb.append(",\"title\":"); BackupSerializer.appendJsonString(sb, item.title)
            sb.append(",\"type\":"); BackupSerializer.appendJsonString(sb, item.type.id)
            sb.append(",\"month\":").append(item.month)
            sb.append(",\"day\":").append(item.day)
            sb.append(",\"noteHint\":"); BackupSerializer.appendJsonString(sb, item.noteHint)
            sb.append(",\"enabled\":").append(item.enabled)
            if (item.lastNotifiedYear != null) {
                sb.append(",\"lastNotifiedYear\":").append(item.lastNotifiedYear)
            }
            sb.append('}')
        }
        sb.append(']')
        return sb.toString()
    }

    fun deserialize(raw: String?): List<OccasionReminder> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = BackupSerializer.parseJsonArray(raw)
            array.mapNotNull { entry ->
                val obj = entry as? Map<*, *> ?: return@mapNotNull null
                val id = (obj["id"] as? String)?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val title = (obj["title"] as? String)?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                val month = ((obj["month"] as? Number)?.toInt() ?: 1).coerceIn(1, 12)
                val day = ((obj["day"] as? Number)?.toInt() ?: 1).coerceIn(1, 31)
                OccasionReminder(
                    id = id,
                    title = title,
                    type = OccasionType.fromId(obj["type"] as? String),
                    month = month,
                    day = day,
                    noteHint = obj["noteHint"] as? String ?: "",
                    enabled = obj["enabled"] as? Boolean ?: true,
                    lastNotifiedYear = (obj["lastNotifiedYear"] as? Number)?.toInt()
                )
            }
        }.getOrDefault(emptyList())
    }
}

class OccasionReminderStore(private val context: Context) {

    private object Keys {
        val REMINDERS_JSON = stringPreferencesKey("reminders_json")
    }

    val remindersFlow: Flow<List<OccasionReminder>> = context.occasionRemindersDataStore.data
        .catch { ex ->
            if (ex is IOException) emit(emptyPreferences()) else throw ex
        }
        .map { prefs -> OccasionReminderCodec.deserialize(prefs[Keys.REMINDERS_JSON]) }

    suspend fun getRemindersOnce(): List<OccasionReminder> = remindersFlow.first()

    suspend fun upsertReminder(reminder: OccasionReminder) {
        val cleanTitle = reminder.title.trim()
        if (cleanTitle.isEmpty()) return
        val normalized = reminder.copy(
            title = cleanTitle,
            month = reminder.month.coerceIn(1, 12),
            day = reminder.day.coerceIn(1, 31),
            noteHint = reminder.noteHint.trim()
        )
        context.occasionRemindersDataStore.edit { prefs ->
            val current = OccasionReminderCodec.deserialize(prefs[Keys.REMINDERS_JSON]).toMutableList()
            val idx = current.indexOfFirst { it.id == normalized.id }
            if (idx >= 0) current[idx] = normalized else current.add(normalized)
            prefs[Keys.REMINDERS_JSON] = OccasionReminderCodec.serialize(current)
        }
    }

    suspend fun toggleEnabled(id: String) {
        context.occasionRemindersDataStore.edit { prefs ->
            val current = OccasionReminderCodec.deserialize(prefs[Keys.REMINDERS_JSON]).map {
                if (it.id == id) it.copy(enabled = !it.enabled) else it
            }
            prefs[Keys.REMINDERS_JSON] = OccasionReminderCodec.serialize(current)
        }
    }

    suspend fun markNotifiedForYear(ids: Set<String>, year: Int) {
        if (ids.isEmpty()) return
        context.occasionRemindersDataStore.edit { prefs ->
            val current = OccasionReminderCodec.deserialize(prefs[Keys.REMINDERS_JSON]).map {
                if (it.id in ids) it.copy(lastNotifiedYear = year) else it
            }
            prefs[Keys.REMINDERS_JSON] = OccasionReminderCodec.serialize(current)
        }
    }

    suspend fun deleteReminder(id: String) {
        context.occasionRemindersDataStore.edit { prefs ->
            val current = OccasionReminderCodec.deserialize(prefs[Keys.REMINDERS_JSON])
                .filterNot { it.id == id }
            prefs[Keys.REMINDERS_JSON] = OccasionReminderCodec.serialize(current)
        }
    }
}

object OccasionReminderManager {

    const val CHANNEL_ID = "typecraft_occasion_reminders"
    const val CHANNEL_NAME = "Occasion Reminders"
    private const val UNIQUE_WORK_NAME = "typecraft_occasion_reminder_next"

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            CHANNEL_NAME,
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Yearly reminders for birthdays, anniversaries, and handwritten letters."
        }
        manager.createNotificationChannel(channel)
    }

    fun scheduleNextCheck(
        context: Context,
        reminders: List<OccasionReminder>,
        nowEpochMs: Long = System.currentTimeMillis()
    ) {
        val enabled = reminders.filter { it.enabled }
        val workManager = runCatching { WorkManager.getInstance(context.applicationContext) }.getOrNull()
            ?: return
        if (enabled.isEmpty()) {
            workManager.cancelUniqueWork(UNIQUE_WORK_NAME)
            return
        }

        val earliestTriggerMs = enabled.minOf {
            OccasionDateCalculator.nextTriggerEpochMillis(
                month = it.month,
                day = it.day,
                nowEpochMs = nowEpochMs,
                lastNotifiedYear = it.lastNotifiedYear
            )
        }
        val delayMs = (earliestTriggerMs - nowEpochMs).coerceAtLeast(5_000L)
        val request = OneTimeWorkRequestBuilder<OccasionReminderWorker>()
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .build()

        workManager.enqueueUniqueWork(
            UNIQUE_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    suspend fun syncScheduleFromStore(context: Context) {
        val store = OccasionReminderStore(context.applicationContext)
        val reminders = store.getRemindersOnce()
        scheduleNextCheck(context, reminders)
    }

    fun postOccasionNotification(context: Context, reminder: OccasionReminder) {
        if (!PinnedNoteNotificationManager.hasNotificationPermission(context)) return
        ensureChannel(context)

        val openIntent = PendingIntent.getActivity(
            context,
            reminder.id.hashCode(),
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val dateLabel = OccasionDateCalculator.formatMonthDay(reminder.month, reminder.day)
        val body = reminder.noteHint.ifBlank {
            "Tap to write a ${reminder.type.label.lowercase(Locale.US)} card or wax-sealed envelope."
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_typewriter_notification)
            .setContentTitle("${reminder.type.label}: ${reminder.title} ($dateLabel)")
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(openIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        NotificationManagerCompat.from(context).notify(
            0x6B00_0000 xor (reminder.id.hashCode() and 0x00FF_FFFF),
            notification
        )
    }
}

class OccasionReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val store = OccasionReminderStore(applicationContext)
        val reminders = store.getRemindersOnce()
        val today = LocalDate.now()
        val notifiedIds = HashSet<String>()

        for (reminder in reminders) {
            if (!reminder.enabled) continue
            if (reminder.lastNotifiedYear == today.year) continue
            val clampedDay = OccasionDateCalculator.clampDayForMonth(today.year, reminder.month, reminder.day)
            if (reminder.month == today.monthValue && clampedDay == today.dayOfMonth) {
                OccasionReminderManager.postOccasionNotification(applicationContext, reminder)
                notifiedIds.add(reminder.id)
            }
        }

        if (notifiedIds.isNotEmpty()) {
            store.markNotifiedForYear(notifiedIds, today.year)
        }
        val refreshed = store.getRemindersOnce()
        OccasionReminderManager.scheduleNextCheck(applicationContext, refreshed)
        return Result.success()
    }
}
