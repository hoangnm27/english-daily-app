package com.hoangnm27.englishdaily.ui

import com.hoangnm27.englishdaily.data.DayLog
import com.hoangnm27.englishdaily.data.Profile

// The rules of the daily reminder that do not depend on the platform. Android's worker (notify/Reminder.kt) applies the
// same rules at fire time; iOS cannot run code at fire time, so it schedules a week of one-shot notifications ahead.

/** A day with this much XP counts as studied: no reminder that day, and it extends the streak. */
const val REMINDER_XP = 20

/** How many days ahead iOS schedules (today and the six after). */
const val REMINDER_DAYS = 7

/** The system's notification permission, as the reminder needs it (provisional counts as authorized). */
enum class NotifStatus { NotDetermined, Denied, Authorized }

/** What the iOS reminder does on a change. */
enum class ReminderAction {
    /** Leave everything as it is: not onboarded, a kid profile, or the permission was refused. */
    Nothing,
    /** The learner turned the reminder off: remove the scheduled ones. */
    Cancel,
    /** Never asked: ask once, then schedule if it is granted. */
    AskThenSchedule,
    Schedule,
}

/**
 * Reminders belong to the adult who finished onboarding, as on Android; a kid profile or an unfinished onboarding
 * changes nothing. Turning the reminder off cancels without needing the permission. A refusal schedules nothing.
 */
fun reminderAction(status: NotifStatus, on: Boolean, onboarded: Boolean, isKid: Boolean): ReminderAction = when {
    !onboarded || isKid -> ReminderAction.Nothing
    !on -> ReminderAction.Cancel
    else -> when (status) {
        NotifStatus.NotDetermined -> ReminderAction.AskThenSchedule
        NotifStatus.Denied -> ReminderAction.Nothing
        NotifStatus.Authorized -> ReminderAction.Schedule
    }
}

/**
 * What decides the scheduled reminders. Today's XP matters only as "reached [REMINDER_XP] or not", so earning more XP
 * (or the minute passing) does not change the key and nothing is rescheduled.
 */
data class ReminderKey(
    val on: Boolean,
    val hour: Int,
    val minute: Int,
    val onboarded: Boolean,
    val isKid: Boolean,
    val studiedToday: Boolean,
)

fun reminderKey(p: Profile, isKid: Boolean, xpToday: Int) =
    ReminderKey(p.reminderOn, p.reminderHour, p.reminderMinute, p.onboarded, isKid, xpToday >= REMINDER_XP)

/**
 * The epoch days to schedule: [today] and the six after it, but not [today] when the learner already earned
 * [REMINDER_XP] or when the time [hour]:[minute] is not later than [nowMinutes] (minutes since local midnight).
 */
fun reminderDays(today: Long, nowMinutes: Int, hour: Int, minute: Int, xpToday: Int): List<Long> {
    val skipToday = xpToday >= REMINDER_XP || nowMinutes >= hour * 60 + minute
    return (0 until REMINDER_DAYS).map { today + it }.filter { !(it == today && skipToday) }
}

/** Days in a row with at least [REMINDER_XP] XP, counted back from the day before [today]: the Android worker's rule. */
fun reminderStreak(days: List<DayLog>, today: Long): Int {
    val active = days.filter { it.xp >= REMINDER_XP }.map { it.day }.toSet()
    var streak = 0
    var d = today - 1
    while (d in active) { streak++; d-- }
    return streak
}

/** The text of the notification for the first scheduled day (the streak) and for the others. */
fun reminderBody(streak: Int, first: Boolean): String =
    if (first && streak > 0) "Giữ chuỗi $streak ngày nhé - 30 phút hôm nay đang chờ." else "Đến giờ luyện tiếng Anh 30 phút rồi."
