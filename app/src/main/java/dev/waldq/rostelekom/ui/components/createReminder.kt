package dev.waldq.rostelekom.ui.components

import android.content.Context
import dev.waldq.rostelekom.notifications.ScheduleResult
import dev.waldq.rostelekom.notifications.scheduleNotification
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

fun createReminder(
    context: Context,
    date: LocalDate?,
    time: LocalTime?,
    text: String,
): ScheduleResult {

    if (date == null || time == null) {
        return ScheduleResult.INVALID_DATE
    }

    val dateTime = LocalDateTime.of(date, time)

    val triggerAtMillis = dateTime
        .atZone(ZoneId.systemDefault())
        .toInstant()
        .toEpochMilli()

    return scheduleNotification(
        context = context,
        triggerAtMillis = triggerAtMillis,
        text = text,
    )
}