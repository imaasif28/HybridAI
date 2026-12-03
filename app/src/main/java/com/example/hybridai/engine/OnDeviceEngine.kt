package com.example.hybridai.engine

import com.example.hybridai.domain.AssistantEngine
import com.example.hybridai.domain.Availability
import com.example.hybridai.domain.Source
import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.prompt.Generation
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.transform

/** Gemini Nano through AICore. Inference must run while the app is in the foreground. */
@Singleton
class OnDeviceEngine @Inject constructor() : AssistantEngine {
    override val source = Source.ON_DEVICE
    private val model by lazy { Generation.getClient() }

    override suspend fun availability(): Availability = try {
        when (model.checkStatus()) {
            FeatureStatus.AVAILABLE -> Availability.READY
            FeatureStatus.DOWNLOADABLE -> Availability.DOWNLOADABLE
            FeatureStatus.DOWNLOADING -> Availability.DOWNLOADING
            else -> Availability.UNAVAILABLE
        }
    } catch (e: Exception) {
        Availability.UNAVAILABLE
    }

    /** Emits bytes downloaded so far; completes on success, throws on failure. */
    fun download(): Flow<Long> = model.download().transform { status ->
        when (status) {
            is DownloadStatus.DownloadProgress -> emit(status.totalBytesDownloaded)
            is DownloadStatus.DownloadFailed -> throw status.e
            else -> Unit
        }
    }

    override fun generate(prompt: String): Flow<String> =
        model.generateContentStream(prompt).map { it.candidates.firstOrNull()?.text.orEmpty() }
}
