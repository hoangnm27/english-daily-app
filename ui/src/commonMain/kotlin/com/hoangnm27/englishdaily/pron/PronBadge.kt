package com.hoangnm27.englishdaily.pron

/**
 * The badge under the "Phòng phát âm" tile of the Practice tab on a platform whose model state is the status alone
 * (iOS: a download, a marker, no part file to measure). "Đang tải" while a download or its hash check runs, "Sẵn sàng"
 * when the model has passed its check, else "Cần tải 357 MB". Android's own badge (ModelBadge.kt) also reads file sizes.
 */
fun pronPracticeBadge(status: PronStatus, labReady: Boolean): String = when {
    status is PronStatus.Downloading || status == PronStatus.Verifying -> "Đang tải"
    status == PronStatus.Ready || labReady -> "Sẵn sàng"
    else -> "Cần tải 357 MB"
}
