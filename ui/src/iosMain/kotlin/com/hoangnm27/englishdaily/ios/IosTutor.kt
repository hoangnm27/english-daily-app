package com.hoangnm27.englishdaily.ios

import com.hoangnm27.englishdaily.ai.AiStatus
import com.hoangnm27.englishdaily.ai.ChatMsg
import com.hoangnm27.englishdaily.ai.TutorAvailability
import com.hoangnm27.englishdaily.ai.TutorEngine
import com.hoangnm27.englishdaily.ai.systemModelStatus
import com.hoangnm27.englishdaily.ios.bridge.BridgeTransport
import com.hoangnm27.englishdaily.ios.bridge.IosTutorBridge
import com.hoangnm27.englishdaily.ui.platform.AiPort
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.UIKit.UIApplicationDidBecomeActiveNotification

/**
 * The AI tutor on iPhone and iPad: a thin adapter from [AiPort] to the shared [TutorEngine] over the Swift Foundation
 * Models bridge. There is no model file: [AiStatus] is Ready or Unavailable(reason), and it is read again when the
 * app becomes active, so a model that was still downloading becomes usable without a restart.
 */
class IosTutor(bridge: IosTutorBridge, private val scope: CoroutineScope, log: ((String) -> Unit)?, stream: Boolean = TutorEngine.STREAM_DEFAULT) : AiPort {
    private val engine = TutorEngine(BridgeTransport(bridge), stream, { line -> log?.invoke(line) })
    private val _status = MutableStateFlow<AiStatus>(systemModelStatus(engine.availability()))
    override val status: StateFlow<AiStatus> = _status.asStateFlow()

    init {
        NSNotificationCenter.defaultCenter.addObserverForName(UIApplicationDidBecomeActiveNotification, null, NSOperationQueue.mainQueue) { _ ->
            scope.launch { refresh() }
        }
    }

    /** The availability now, for the static `Features.tutor` decision at start. */
    fun availability(): TutorAvailability? = engine.availability()

    override suspend fun refresh() { _status.value = systemModelStatus(engine.availability()) }

    override suspend fun reload() = refresh()

    override suspend fun deleteModel() {}

    override fun modelPresent(): Boolean = false

    // `sample` is not sent: the screen shows it anyway, and a model answer in the prompt made the earlier probes easy.
    override suspend fun feedback(question: String, answer: String, sample: String, level: String): String =
        engine.feedback(question, answer, level)

    override suspend fun emailFeedback(situation: String, email: String, level: String): String =
        engine.emailFeedback(situation, email, level)

    override suspend fun chat(
        topic: String, level: String, history: List<ChatMsg>, persona: String?, jobs: String?, onPartial: (String) -> Unit,
    ): ChatMsg = engine.chat(topic, level, history, persona, jobs, onPartial)

    override fun prewarmChat(topic: String, level: String, persona: String?, jobs: String?) {
        engine.prewarmChat(topic, level, persona, jobs)
    }

    override fun prewarmFeedback(level: String) { engine.prewarmFeedback(level) }

    override fun prewarmEmail(level: String) { engine.prewarmEmail(level) }

    override fun wakeChat(level: String) { engine.wakeChat(level) }

    override fun wakeFeedback(level: String) { engine.wakeFeedback(level) }

    override fun wakeEmail(level: String) { engine.wakeEmail(level) }
}
