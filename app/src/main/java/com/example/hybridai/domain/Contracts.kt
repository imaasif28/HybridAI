package com.example.hybridai.domain

import kotlinx.coroutines.flow.Flow

interface AiProvider {
    suspend fun isAvailable(): Boolean
    fun generate(prompt: String): Flow<String>
}

interface OnDeviceModelManager {
    suspend fun availability(): Availability
    fun download(): Flow<Long>
}

interface PromptClassifier {
    fun classify(text: String): Classification
}

interface PrivacyLog {
    val entries: Flow<List<PrivacyLogEntry>>

    /** Metadata only. Never the prompt text. */
    suspend fun record(route: Route?, reason: String, findings: Set<SensitiveType>, blocked: Boolean)

    suspend fun clear()
}

interface PrivacyPolicyStore {
    val policy: Flow<RoutingPolicy>
    suspend fun setPrivacyMode(mode: PrivacyMode)
    suspend fun setCloudConsent(allowed: Boolean)
}

/** Role wrappers so Hilt can distinguish on-device and cloud providers without qualifier boilerplate. */
class OnDeviceAi(val provider: AiProvider)
class CloudAi(val provider: AiProvider)
