package com.hoangnm27.englishdaily.core

/** One downloadable model: where it comes from and what the finished file must be. */
data class ModelPin(val key: String, val fileName: String, val url: String, val bytes: Long, val sha256: String)

/**
 * The pinned models, one table per platform. Every URL is pinned to one commit of its repository, so the file cannot
 * change under the SHA-256. The values are the ones 3.22.0 shipped; iOS has the pronunciation model only (the tutor
 * there is Apple's own model and has no file).
 */
object ModelPins {
    object TutorTask {
        const val FILE = "qwen2.5-1.5b-instruct-q8.task"
        const val URL = "https://huggingface.co/litert-community/Qwen2.5-1.5B-Instruct/resolve/60257f9f1d00ca1f24cc5ce3b829b4139be1ca2b/Qwen2.5-1.5B-Instruct_multi-prefill-seq_q8_ekv1280.task"
        const val BYTES = 1_597_913_616L
        const val SHA256 = "8d867a7c93a6acf2892f08e0174e2f6f351ad256b7e3cfb6d6cd9c89794b42e0"
    }

    object PronOnnx {
        const val FILE = "phoneme-en-v1.int8.onnx"
        const val URL = "https://huggingface.co/asingingbird/buddy-pronunciation-onnx/resolve/bbc37113ff91fdda6b2b1a79f44fbb78bdc4c588/en/v1/model.int8.onnx"
        const val BYTES = 357_382_272L
        const val SHA256 = "616794bd723a99e00ed9d1ce5360e7fad9bf66a539ff2d843d4a58c0e5125e70"
    }

    private val tutor = ModelPin("tutor", TutorTask.FILE, TutorTask.URL, TutorTask.BYTES, TutorTask.SHA256)
    private val pron = ModelPin("pron", PronOnnx.FILE, PronOnnx.URL, PronOnnx.BYTES, PronOnnx.SHA256)

    val android: List<ModelPin> = listOf(tutor, pron)
    val ios: List<ModelPin> = listOf(pron)
}
