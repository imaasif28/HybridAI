package com.example.hybridai.domain

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import javax.inject.Inject

class AiRouter @Inject constructor(
    private val classifier: PromptClassifier,
    private val onDevice: OnDeviceAi,
    private val cloud: CloudAi,
    private val log: PrivacyLog,
) {
    fun run(prompt: String, policy: RoutingPolicy): Flow<AiEvent> = flow {
        val c = classifier.classify(prompt)
        val localOk = onDevice.provider.isAvailable()

        // 1. HARD RULE: sensitive data never reaches the cloud.
        if (c.isSensitive) {
            if (!localOk) {
                val why = "Prompt contains personal data and on-device AI isn't available on this device."
                log.record(null, why, c.findings, blocked = true)
                emit(AiEvent.Blocked(why))
                return@flow
            }
            emitAll(stream(Route.ON_DEVICE, "Contained ${c.findings.joinToString()}", prompt, c))
            return@flow
        }

        // 2. Non-sensitive: choose by mode.
        val decision: Pair<Route, String>? = when (policy.mode) {
            PrivacyMode.PRIVATE_ONLY ->
                if (localOk) Route.ON_DEVICE to "Private-only mode" else null

            PrivacyMode.AUTO -> when {
                localOk && prompt.length <= policy.onDeviceMaxChars ->
                    Route.ON_DEVICE to "Short prompt, handled locally"
                policy.cloudConsent -> Route.CLOUD to "Too complex for on-device or unsupported"
                else -> null
            }

            PrivacyMode.CLOUD_PREFERRED ->
                if (policy.cloudConsent) Route.CLOUD to "Cloud preferred"
                else if (localOk) Route.ON_DEVICE to "No cloud consent"
                else null
        }

        if (decision == null) {
            val why = "No allowed route available (check privacy mode, consent, or device support)."
            log.record(null, why, c.findings, blocked = true)
            emit(AiEvent.Blocked(why))
            return@flow
        }

        emitAll(stream(decision.first, decision.second, prompt, c, canFallbackLocal = localOk))
    }

    private fun stream(
        route: Route,
        reason: String,
        prompt: String,
        c: Classification,
        canFallbackLocal: Boolean = false,
    ): Flow<AiEvent> = flow {
        val provider = if (route == Route.ON_DEVICE) onDevice.provider else cloud.provider
        emit(AiEvent.Started(route, reason))
        log.record(route, reason, c.findings, blocked = false)

        var failure: Throwable? = null
        provider.generate(prompt)
            .catch { e ->
                if (e is CancellationException) throw e
                failure = e
            }
            .collect { emit(AiEvent.Chunk(it)) }

        // 3. Cloud failure: safe to retry locally (prompt is non-sensitive anyway).
        if (failure != null && route == Route.CLOUD && canFallbackLocal) {
            val why = "Cloud failed, fell back to on-device"
            emit(AiEvent.Started(Route.ON_DEVICE, why))
            log.record(Route.ON_DEVICE, why, c.findings, blocked = false)
            onDevice.provider.generate(prompt)
                .catch { e ->
                    if (e is CancellationException) throw e
                    emit(AiEvent.Failed("${e::class.simpleName}: ${e.message ?: "On-device generation failed"}"))
                }
                .collect { emit(AiEvent.Chunk(it)) }
        } else if (failure != null) {
            val e = failure!!
            emit(AiEvent.Failed("${e::class.simpleName}: ${e.message ?: "Generation failed"}"))
        }
    }

    private suspend fun FlowCollector<AiEvent>.emitAll(f: Flow<AiEvent>) =
        f.collect { emit(it) }
}
