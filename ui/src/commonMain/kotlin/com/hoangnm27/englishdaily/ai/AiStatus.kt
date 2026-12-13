package com.hoangnm27.englishdaily.ai

/** Where the on-device AI comes from. */
enum class AiSource { NONE, GEMINI_NANO, LOCAL_MODEL }

sealed interface AiStatus {
    data object Checking : AiStatus
    data object NeedDownload : AiStatus
    data class Downloading(val percent: Int) : AiStatus
    /** The SHA-256 of the model file is being checked (after a download, or once for a file with no marker). */
    data object Verifying : AiStatus
    data object Loading : AiStatus
    data class Ready(val source: AiSource) : AiStatus
    data class Failed(val message: String) : AiStatus
}
