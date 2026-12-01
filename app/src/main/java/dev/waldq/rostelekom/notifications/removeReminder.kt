package dev.waldq.rostelekom.ui.components

import android.content.Context
import dev.waldq.rostelekom.notifications.getReminders
import androidx.core.content.edit
import dev.waldq.rostelekom.notifications.saveReminders

fun removeReminder(context: Context, id: Int) {


    val updated = getReminders(context)
        .filterNot { it.id == id }

    saveReminders(context, updated)
}