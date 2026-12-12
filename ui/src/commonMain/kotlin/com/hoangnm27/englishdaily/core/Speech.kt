package com.hoangnm27.englishdaily.core

/** One recognised answer. latencyMs = time from the start of listening to the first sound of the learner's voice. */
data class SpeechResult(val text: String, val alternatives: List<String>, val latencyMs: Long)

enum class ListenState { IDLE, LISTENING, HEARING, ERROR }

/** An installed text-to-speech voice: its engine name and the label shown to the learner. */
data class VoiceOption(val name: String, val label: String)
