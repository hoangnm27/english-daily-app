package com.hoangnm27.englishdaily.core

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.getAndUpdate

/** A boolean that several threads may set and read at once (the common replacement of java.util.concurrent AtomicBoolean). */
class AtomicFlag(initial: Boolean = false) {
    private val state = MutableStateFlow(initial)

    fun get(): Boolean = state.value

    fun set(value: Boolean) { state.value = value }

    /** Sets [value] and returns what the flag held before. */
    fun getAndSet(value: Boolean): Boolean = state.getAndUpdate { value }
}
