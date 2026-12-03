package com.example.hybridai.engine

import com.example.hybridai.domain.AssistantEvent
import com.example.hybridai.domain.Availability
import com.example.hybridai.domain.Source
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow

/**
 * Policy:
 * 1. Prefer Gemini Nano when ready.
 * 2. If the prompt looks sensitive OR the user enabled "local only", never use the cloud.
 * 3. Otherwise fall back to cloud streaming when Nano is unavailable or fails.
 */
@Singleton
class HybridRouter @Inject constructor(
    private val onDevice: OnDeviceEngine,
    private val cloud: CloudEngine,
    private val settings: PrivacySettings,
    private val classifier: SensitivityClassifier,
) {
    fun run(prompt: String): Flow<AssistantEvent> = flow {
        val sensitive = classifier.isSensitive(prompt)
        val cloudAllowed = !sensitive && !settings.localOnly.first()

        if (onDevice.availability() == Availability.READY) {
            emit(AssistantEvent.Routed(Source.ON_DEVICE, if (sensitive) "Sensitive content kept local" else "On-device"))
            try {
                onDevice.generate(prompt).collect { emit(AssistantEvent.Delta(it)) }
                return@flow
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!cloudAllowed) {
                    emit(AssistantEvent.Failed("On-device generation failed: ${e.message}"))
                    return@flow
                }
                emit(AssistantEvent.Reset)
            }
        } else if (!cloudAllowed) {
            emit(AssistantEvent.Failed("On-device model isn't available, and cloud is disabled for this request."))
            return@flow
        }

        emit(AssistantEvent.Routed(Source.CLOUD, "Cloud (Gemini)"))
        try {
            cloud.generate(prompt).collect { emit(AssistantEvent.Delta(it)) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            emit(AssistantEvent.Failed("Cloud request failed: ${e.message}"))
        }
    }

    suspend fun onDeviceStatus() = onDevice.availability()
    fun downloadOnDeviceModel() = onDevice.download()
}
