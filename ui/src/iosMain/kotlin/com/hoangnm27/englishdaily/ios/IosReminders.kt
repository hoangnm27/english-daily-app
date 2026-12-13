package com.hoangnm27.englishdaily.ios

import com.hoangnm27.englishdaily.data.DayLog
import com.hoangnm27.englishdaily.data.dayStartMillis
import com.hoangnm27.englishdaily.data.nowMillis
import com.hoangnm27.englishdaily.data.today
import com.hoangnm27.englishdaily.ui.NotifStatus
import com.hoangnm27.englishdaily.ui.ReminderAction
import com.hoangnm27.englishdaily.ui.reminderAction
import com.hoangnm27.englishdaily.ui.reminderBody
import com.hoangnm27.englishdaily.ui.reminderDays
import com.hoangnm27.englishdaily.ui.reminderStreak
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime
import platform.Foundation.NSCalendar
import platform.Foundation.NSCalendarIdentifierGregorian
import platform.Foundation.NSDateComponents
import platform.UserNotifications.UNAuthorizationOptionAlert
import platform.UserNotifications.UNAuthorizationOptionSound
import platform.UserNotifications.UNAuthorizationStatusAuthorized
import platform.UserNotifications.UNAuthorizationStatusDenied
import platform.UserNotifications.UNAuthorizationStatusEphemeral
import platform.UserNotifications.UNAuthorizationStatusProvisional
import platform.UserNotifications.UNCalendarNotificationTrigger
import platform.UserNotifications.UNMutableNotificationContent
import platform.UserNotifications.UNNotification
import platform.UserNotifications.UNNotificationPresentationOptionBanner
import platform.UserNotifications.UNNotificationPresentationOptionSound
import platform.UserNotifications.UNNotificationPresentationOptions
import platform.UserNotifications.UNNotificationRequest
import platform.UserNotifications.UNNotificationSound
import platform.UserNotifications.UNUserNotificationCenter
import platform.UserNotifications.UNUserNotificationCenterDelegateProtocol
import platform.darwin.NSObject
import kotlin.coroutines.resume
import kotlin.time.Instant

/**
 * Shows a reminder while the app is in front, as a banner with sound: without this delegate iOS shows nothing for a
 * notification that arrives while its own app is open. The object is the strong reference; the center holds it weakly.
 */
class IosNotificationDelegate : NSObject(), UNUserNotificationCenterDelegateProtocol {
    override fun userNotificationCenter(
        center: UNUserNotificationCenter,
        willPresentNotification: UNNotification,
        withCompletionHandler: (UNNotificationPresentationOptions) -> Unit,
    ) {
        withCompletionHandler(UNNotificationPresentationOptionBanner or UNNotificationPresentationOptionSound)
    }
}

/**
 * The daily reminder on iOS (docs/plans/v3.19.0-ios-parity-1.md). iOS cannot run code when a notification is due, so the
 * next [com.hoangnm27.englishdaily.ui.REMINDER_DAYS] days get one one-shot request each, replaced on every change.
 */
object IosReminders {
    private const val PREFIX = "bikid.reminder."
    private val center get() = UNUserNotificationCenter.currentNotificationCenter()

    // A class, not an object: Kotlin/Native cannot generate code for an object that subclasses NSObject.
    // The center holds its delegate weakly, so this strong reference keeps it alive for the app's lifetime.
    private val delegate = IosNotificationDelegate()

    /** Called once at start: banners while the app is in front. */
    fun install() { center.delegate = delegate }

    suspend fun status(): NotifStatus = suspendCancellableCoroutine { c ->
        center.getNotificationSettingsWithCompletionHandler { s ->
            val st = s?.authorizationStatus
            c.resume(
                when (st) {
                    UNAuthorizationStatusAuthorized, UNAuthorizationStatusProvisional, UNAuthorizationStatusEphemeral -> NotifStatus.Authorized
                    UNAuthorizationStatusDenied -> NotifStatus.Denied
                    else -> NotifStatus.NotDetermined
                },
            )
        }
    }

    /** Asks for alerts and sounds; iOS shows its prompt only the first time, later it answers with the current choice. */
    suspend fun requestAuthorization(): Boolean = suspendCancellableCoroutine { c ->
        center.requestAuthorizationWithOptions(UNAuthorizationOptionAlert or UNAuthorizationOptionSound) { granted, _ -> c.resume(granted) }
    }

    /** The same ask for the reminder card, answered on the main queue with the grant. */
    fun requestAuthorization(done: (granted: Boolean) -> Unit) {
        center.requestAuthorizationWithOptions(UNAuthorizationOptionAlert or UNAuthorizationOptionSound) { granted, _ -> onMain { done(granted) } }
    }

    private suspend fun pendingIds(): List<String> = suspendCancellableCoroutine { c ->
        center.getPendingNotificationRequestsWithCompletionHandler { list ->
            c.resume(list.orEmpty().mapNotNull { (it as? UNNotificationRequest)?.identifier }.filter { it.startsWith(PREFIX) })
        }
    }

    private suspend fun add(request: UNNotificationRequest) = suspendCancellableCoroutine { c ->
        center.addNotificationRequest(request) { _ -> c.resume(Unit) }
    }

    /** Removes the reminders this app scheduled. */
    suspend fun cancelAll() {
        val ids = pendingIds()
        if (ids.isNotEmpty()) center.removePendingNotificationRequestsWithIdentifiers(ids)
    }

    /** Replaces the scheduled reminders with one at [hour]:[minute] on each of [days]; the first carries [streak]. */
    suspend fun replace(days: List<Long>, hour: Int, minute: Int, streak: Int) {
        cancelAll()
        days.forEachIndexed { i, epochDay ->
            val date = LocalDate.fromEpochDays(epochDay)
            val parts = NSDateComponents().apply {
                // The date is the Gregorian one whatever calendar the phone uses (Buddhist, Japanese, ...).
                calendar = NSCalendar.calendarWithIdentifier(NSCalendarIdentifierGregorian)
                year = date.year.toLong(); month = date.month.number.toLong(); day = date.day.toLong()
                this.hour = hour.toLong(); this.minute = minute.toLong()
            }
            val content = UNMutableNotificationContent().apply {
                setTitle("BiKid's English")
                setBody(reminderBody(streak, first = i == 0))
                setSound(UNNotificationSound.defaultSound)
            }
            val trigger = UNCalendarNotificationTrigger.triggerWithDateMatchingComponents(parts, repeats = false)
            add(UNNotificationRequest.requestWithIdentifier(PREFIX + epochDay, content, trigger))
        }
    }
}

/** What the scheduler needs from the learner's profile and today's log. */
data class ReminderInputs(
    val on: Boolean,
    val hour: Int,
    val minute: Int,
    val onboarded: Boolean,
    val isKid: Boolean,
    val xpToday: Int,
    /** All days studied, newest first, read when a run needs the streak. */
    val loadDays: suspend () -> List<DayLog>,
)

/**
 * Turns changes into scheduled reminders. Every trigger (a setting, today's XP, the app becoming active, midnight) only
 * stores the latest inputs and pokes one conflated channel; one coroutine consumes it, so runs never overlap and only
 * the latest inputs are ever scheduled.
 */
class IosReminderScheduler(scope: CoroutineScope) {
    private var inputs: ReminderInputs? = null
    private val kick = Channel<Unit>(Channel.CONFLATED)

    init {
        scope.launch {
            for (u in kick) {
                val i = inputs ?: continue
                runCatching { run(i) }.onFailure {
                    println("BIKID reminder failed: $it")
                    runCatching { CrashHook.record("reminder", it) }
                }
            }
        }
    }

    fun update(i: ReminderInputs) { inputs = i; kick.trySend(Unit) }

    private suspend fun run(i: ReminderInputs) {
        when (reminderAction(IosReminders.status(), i.on, i.onboarded, i.isKid)) {
            ReminderAction.Nothing -> {}
            ReminderAction.Cancel -> IosReminders.cancelAll()
            ReminderAction.AskThenSchedule -> if (IosReminders.requestAuthorization()) schedule(i)
            ReminderAction.Schedule -> schedule(i)
        }
    }

    private suspend fun schedule(i: ReminderInputs) {
        val now = nowMillis()
        val day = today(now = now)
        val clock = Instant.fromEpochMilliseconds(now).toLocalDateTime(TimeZone.currentSystemDefault())
        val days = reminderDays(day, clock.hour * 60 + clock.minute, i.hour, i.minute, i.xpToday)
        val first = days.firstOrNull() ?: return IosReminders.cancelAll()
        IosReminders.replace(days, i.hour, i.minute, reminderStreak(i.loadDays(), first))
    }
}

/** Milliseconds from now to the next local midnight, at least a second. */
fun millisToNextMidnight(): Long = (dayStartMillis(today() + 1) - nowMillis()).coerceAtLeast(1000L)
