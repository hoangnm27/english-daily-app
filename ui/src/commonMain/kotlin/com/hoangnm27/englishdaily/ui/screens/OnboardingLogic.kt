package com.hoangnm27.englishdaily.ui.screens

import com.hoangnm27.englishdaily.ui.NotifStatus
import com.hoangnm27.englishdaily.ui.platform.Features

/** The pages of onboarding, in order. The three-slide intro is one page. */
enum class OnboardingStep(val title: String) {
    Intro("Giới thiệu"),
    About("Làm quen"),
    Tracks("Lĩnh vực"),
    Placement("Kiểm tra trình độ"),
}

/**
 * The steps this platform shows. Onboarding asks no permission, so every platform has the same four; what differs is
 * inside a step (the reminder hour is asked only where reminders exist, see [asksReminderHour]).
 */
@Suppress("UNUSED_PARAMETER")
fun onboardingSteps(features: Features): List<OnboardingStep> = OnboardingStep.entries.toList()

/** The "Nhắc học lúc mấy giờ?" question belongs to the second step only where the platform has reminders. */
fun asksReminderHour(features: Features): Boolean = features.reminders

/** The label of the dots' merged semantics: "Bước 2 trên 4". */
fun stepSemantics(page: Int, total: Int): String = "Bước ${page + 1} trên $total"

/**
 * Whether the one-time reminder card shows on the completion screen. It is for an adult who has not answered it, where the
 * platform has reminders, and only when the reminder is off or the system would not show a notification.
 */
fun notifyCardVisible(asked: Boolean, features: Features, isKid: Boolean, reminderOn: Boolean, status: NotifStatus?): Boolean =
    status != null && !asked && features.reminders && !isKid && (!reminderOn || status != NotifStatus.Authorized)

/** What the primary button of the progress level card does: its label and its route. */
data class LevelCardAction(val label: String, val route: String)

/** A learner can leave the placement test, so [tests] may be empty: the card then offers the placement test. */
fun levelCardAction(tests: List<com.hoangnm27.englishdaily.data.LevelTest>): LevelCardAction =
    if (tests.isEmpty()) LevelCardAction("Làm bài kiểm tra đầu vào", "test/placement")
    else LevelCardAction("Kiểm tra lại ngay", "test/weekly")
