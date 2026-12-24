package com.hoangnm27.englishdaily.ai

/**
 * Why a system-provided tutor model cannot answer right now (iOS, Apple Foundation Models). Android's tutor is a
 * downloaded file and never reports one of these.
 */
enum class TutorAvailability { DeviceNotEligible, AppleIntelligenceNotEnabled, ModelNotReady, UnsupportedLanguage, Other }

/** Reads the bridge's availability string: null means available; an unknown string is [TutorAvailability.Other]. */
fun parseAvailability(raw: String): TutorAvailability? = when (raw) {
    "available" -> null
    "deviceNotEligible" -> TutorAvailability.DeviceNotEligible
    "appleIntelligenceNotEnabled" -> TutorAvailability.AppleIntelligenceNotEnabled
    "modelNotReady" -> TutorAvailability.ModelNotReady
    "unsupportedLanguage" -> TutorAvailability.UnsupportedLanguage
    else -> TutorAvailability.Other
}

/**
 * The `BIKID ai ...` line the app prints at start, which the CI smoke reads: `fm` is "available" or "unavailable:<raw
 * availability string of the bridge>" ("unavailable:nobridge" without one), `ort` is whether the pronunciation bridge is linked.
 */
fun aiSmokeLine(rawAvailability: String?, ortPresent: Boolean): String {
    val fm = when (rawAvailability) {
        null -> "unavailable:nobridge"
        "available" -> "available"
        else -> "unavailable:$rawAvailability"
    }
    return "BIKID ai fm=$fm ort=${if (ortPresent) "present" else "absent"}"
}

/**
 * The static `Features.tutor` rule, decided once at start: a device that can never run the model (not eligible, or no
 * English and Vietnamese) hides the entry; a transient reason (not enabled, not ready, other) keeps it and the screen
 * shows the reason with a retry.
 */
fun tutorFeatureOn(availability: TutorAvailability?): Boolean =
    availability != TutorAvailability.DeviceNotEligible && availability != TutorAvailability.UnsupportedLanguage
