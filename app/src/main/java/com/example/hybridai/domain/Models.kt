package com.example.hybridai.domain

enum class PrivacyMode { PRIVATE_ONLY, AUTO, CLOUD_PREFERRED }

enum class Route { ON_DEVICE, CLOUD }

enum class Availability { READY, DOWNLOADABLE, DOWNLOADING, UNAVAILABLE }

enum class SensitiveType { PHONE, EMAIL, AADHAAR, PAN, CARD }

data class Classification(val findings: Set<SensitiveType>) {
    val isSensitive: Boolean get() = findings.isNotEmpty()
}

data class RoutingPolicy(
    val mode: PrivacyMode,
    val cloudConsent: Boolean,
    val onDeviceMaxChars: Int = 2_000,
)

data class PrivacyLogEntry(
    val timestampMillis: Long,
    val route: Route?,
    val reason: String,
    val findings: Set<SensitiveType>,
    val blocked: Boolean,
)

/** What the UI renders: chunks of text, plus the route and reason. */
sealed interface AiEvent {
    data class Started(val route: Route, val reason: String) : AiEvent
    data class Chunk(val text: String) : AiEvent
    data class Blocked(val reason: String) : AiEvent
    data class Failed(val message: String) : AiEvent
}
