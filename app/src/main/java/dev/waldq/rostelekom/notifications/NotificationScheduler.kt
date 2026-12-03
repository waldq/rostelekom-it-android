package dev.waldq.rostelekom.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Base64
import androidx.core.content.edit

data class Reminder(
    val id: Int,
    val time: Long,
    val text: String = ""
)

enum class ScheduleResult {
    SUCCESS,
    LIMIT_REACHED,
    INVALID_DATE,
    EXACT_ALARM_PERMISSION_REQUIRED
}

private const val PREFS = "reminder_prefs"
private const val KEY_REMINDERS = "reminders"
private const val KEY_NEXT_ID = "next_id"

// Кодирование текста для безопасного хранения в SharedPreferences.
private fun encodeText(text: String): String {
    return Base64.encodeToString(
        text.toByteArray(Charsets.UTF_8),
        Base64.NO_WRAP
    )
}

private fun decodeText(value: String): String {
    return try {
        String(
            Base64.decode(value, Base64.NO_WRAP),
            Charsets.UTF_8
        )
    } catch (e: IllegalArgumentException) {
        ""
    }
}

private fun serializeReminder(reminder: Reminder): String {
    return "${reminder.id}:${reminder.time}:${encodeText(reminder.text)}"
}

private fun parseReminder(value: String): Reminder? {
    val parts = value.split(":", limit = 3)

    if (parts.size < 2) return null

    val id = parts[0].toIntOrNull() ?: return null
    val time = parts[1].toLongOrNull() ?: return null

    // Поддержка старого формата: id:time
    val text = if (parts.size >= 3) {
        decodeText(parts[2])
    } else {
        ""
    }

    return Reminder(id, time, text)
}

fun getReminders(context: Context): List<Reminder> {
    val prefs = context.getSharedPreferences(
        PREFS,
        Context.MODE_PRIVATE
    )

    return prefs.getStringSet(KEY_REMINDERS, emptySet())
        .orEmpty()
        .mapNotNull { parseReminder(it) }
        .sortedBy { it.time }
}

// Сохранение списка используется также при срабатывании напоминания.
fun saveReminders(context: Context, reminders: List<Reminder>) {
    val prefs = context.getSharedPreferences(
        PREFS,
        Context.MODE_PRIVATE
    )

    prefs.edit {
        putStringSet(
            KEY_REMINDERS,
            reminders.map { serializeReminder(it) }.toSet()
        )
    }
}

fun scheduleNotification(
    context: Context,
    triggerAtMillis: Long,
    text: String
): ScheduleResult {

    if (triggerAtMillis <= System.currentTimeMillis()) {
        return ScheduleResult.INVALID_DATE
    }

    val prefs = context.getSharedPreferences(
        PREFS,
        Context.MODE_PRIVATE
    )

    val reminders = getReminders(context)

    if (reminders.size >= 3) {
        return ScheduleResult.LIMIT_REACHED
    }

    val alarmManager = context.getSystemService(
        Context.ALARM_SERVICE
    ) as AlarmManager

    if (
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        !alarmManager.canScheduleExactAlarms()
    ) {
        return ScheduleResult.EXACT_ALARM_PERMISSION_REQUIRED
    }

    val id = prefs.getInt(KEY_NEXT_ID, 1)

    val intent = Intent(
        context,
        NotificationReceiver::class.java
    ).apply {
        putExtra(NotificationReceiver.EXTRA_REMINDER_ID, id)
        putExtra(NotificationReceiver.EXTRA_REMINDER_TEXT, text)
    }

    val pendingIntent = PendingIntent.getBroadcast(
        context,
        id,
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or
                PendingIntent.FLAG_IMMUTABLE
    )

    alarmManager.setExactAndAllowWhileIdle(
        AlarmManager.RTC_WAKEUP,
        triggerAtMillis,
        pendingIntent
    )

    val updated = reminders + Reminder(
        id = id,
        time = triggerAtMillis,
        text = text
    )

    saveReminders(context, updated)

    prefs.edit{
        putInt(KEY_NEXT_ID, id + 1)
    }

    return ScheduleResult.SUCCESS
}

// Удаление напоминания вместе с будильником
fun deleteReminder(context: Context, id: Int) {
    val intent = Intent(context, NotificationReceiver::class.java)

    val pendingIntent = PendingIntent.getBroadcast(
        context,
        id,
        intent,
        PendingIntent.FLAG_NO_CREATE or
                PendingIntent.FLAG_IMMUTABLE
    )

    if (pendingIntent != null) {
        val alarmManager = context.getSystemService(
            Context.ALARM_SERVICE
        ) as AlarmManager

        alarmManager.cancel(pendingIntent)
        pendingIntent.cancel()
    }

    val updatedReminders = getReminders(context)
        .filterNot { it.id == id }

    saveReminders(context, updatedReminders)
}