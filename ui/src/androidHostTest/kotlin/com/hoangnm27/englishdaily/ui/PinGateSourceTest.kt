package com.hoangnm27.englishdaily.ui

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Source checks on the parent gate (3.22.0): its throttle lives in the device prefs, and every kind of answer uses it. */
class PinGateSourceTest {
    private val src = File("src/commonMain/kotlin/com/hoangnm27/englishdaily/ui/screens/Profiles.kt").readText()
    private val dialog = src.substringAfter("fun PinDialog(").substringBefore("private fun RecoveryCodeDialog")

    @Test fun theThrottleIsStoredNotKeptInMemory() {
        assertTrue("no in-process counter", "object PinThrottle" !in src)
        assertTrue("reads the device prefs", "app.device" in dialog && "device.gateState(" in dialog)
        assertTrue("a miss is stored", "device.gateMiss(" in dialog)
        assertTrue("a right answer clears it", "device.gateOk()" in dialog)
    }

    @Test fun theConfirmButtonWaitsForTheStoredState() {
        assertTrue("off until the state is loaded", "enabled = gate != null &&" in dialog)
    }

    @Test fun theSumGateCountsMissesToo() {
        // One pass/fail path for the recovery code, the PIN and the sum: no separate `else -> ... else wrong = true`.
        assertTrue("one shared pass value", "val pass = when" in dialog && "pin.toIntOrNull() == x + y" in dialog)
        assertTrue("no bare wrong = true branch for the sum", "else wrong = true" !in dialog)
    }

    @Test fun anUnreadableStoreNeverLeavesTheConfirmButtonOff() {
        assertTrue("the first read falls back to an open gate", "runCatching { device.gateState(nowMillis()) }.getOrDefault(GateState())" in dialog)
        assertTrue("the read at the tap too", dialog.split("runCatching { device.gateState(").size >= 3)
    }
}
