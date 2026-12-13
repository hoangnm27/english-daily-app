package com.hoangnm27.englishdaily.pron

sealed interface PronStatus {
    data object NeedDownload : PronStatus
    data class Downloading(val percent: Int) : PronStatus
    data object Verifying : PronStatus
    data object Loading : PronStatus
    data object Ready : PronStatus
    data class Failed(val message: String) : PronStatus
}
