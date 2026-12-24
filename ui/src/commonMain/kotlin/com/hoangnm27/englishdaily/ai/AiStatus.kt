package com.hoangnm27.englishdaily.ai

/** Where the on-device AI comes from. */
/** [SYSTEM_MODEL] is Apple's on-device model on iOS. */
enum class AiSource { NONE, GEMINI_NANO, LOCAL_MODEL, SYSTEM_MODEL }

sealed interface AiStatus {
    data object Checking : AiStatus
    data object NeedDownload : AiStatus
    data class Downloading(val percent: Int) : AiStatus
    /** The SHA-256 of the model file is being checked (after a download, or once for a file with no marker). */
    data object Verifying : AiStatus
    data object Loading : AiStatus
    data class Ready(val source: AiSource) : AiStatus
    data class Failed(val message: String) : AiStatus
    /** The system's own model cannot answer now (iOS); [unavailableLine] says why. Android never reports it. */
    data class Unavailable(val reason: TutorAvailability) : AiStatus
}

/** The status of the system model: [AiStatus.Ready] when it can answer, else [AiStatus.Unavailable] with the reason. */
fun systemModelStatus(availability: TutorAvailability?): AiStatus =
    if (availability == null) AiStatus.Ready(AiSource.SYSTEM_MODEL) else AiStatus.Unavailable(availability)

/** A reason that can change without the learner leaving the app, so the screen offers a retry. */
fun isTransient(reason: TutorAvailability): Boolean =
    reason == TutorAvailability.ModelNotReady || reason == TutorAvailability.AppleIntelligenceNotEnabled || reason == TutorAvailability.Other

/** The line shown for [AiStatus.Unavailable]. */
fun unavailableLine(reason: TutorAvailability): String = when (reason) {
    TutorAvailability.DeviceNotEligible -> "Máy này không hỗ trợ Apple Intelligence, nên AI tutor không dùng được."
    TutorAvailability.AppleIntelligenceNotEnabled -> "Bật Apple Intelligence trong Cài đặt để dùng AI tutor."
    TutorAvailability.ModelNotReady -> "Model AI của máy đang tải, thử lại sau ít phút."
    TutorAvailability.UnsupportedLanguage -> "Ngôn ngữ của máy chưa được Apple Intelligence hỗ trợ."
    TutorAvailability.Other -> "AI tutor chưa dùng được lúc này, thử lại sau."
}
