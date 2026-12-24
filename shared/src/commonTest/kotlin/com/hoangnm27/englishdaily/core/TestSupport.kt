package com.hoangnm27.englishdaily.core

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

/**
 * Runs [block] on a real multi-threaded dispatcher (the model manager is about concurrency, so virtual time would hide
 * what the tests check) with a timeout.
 */
fun realRun(timeoutMs: Long = 10_000, block: suspend CoroutineScope.() -> Unit): TestResult = runTest {
    withContext(Dispatchers.Default) { withTimeout(timeoutMs) { block() } }
}

/** A thread-safe counter for tests (no java.util.concurrent in common code). */
class Counter {
    private val n = MutableStateFlow(0)
    fun incrementAndGet(): Int = n.updateAndGet { it + 1 }
    fun get(): Int = n.value
}
