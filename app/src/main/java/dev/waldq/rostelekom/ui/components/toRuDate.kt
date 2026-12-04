package dev.waldq.rostelekom.ui.components

import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

fun toRuDate(date: String): String {
    return ZonedDateTime.parse(date)
        .withZoneSameInstant(java.time.ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss", Locale("ru")))
}