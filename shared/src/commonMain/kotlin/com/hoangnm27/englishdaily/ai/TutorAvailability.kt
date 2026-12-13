package com.hoangnm27.englishdaily.ai

/**
 * Why a system-provided tutor model cannot answer right now (iOS, Apple Foundation Models). Android's tutor is a
 * downloaded file and never reports one of these.
 */
enum class TutorAvailability { DeviceNotEligible, AppleIntelligenceNotEnabled, ModelNotReady, UnsupportedLanguage, Other }
