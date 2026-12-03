package com.example.hybridai.engine

import com.example.hybridai.domain.AssistantEngine
import com.example.hybridai.domain.Availability
import com.example.hybridai.domain.Source
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.mapNotNull

@Singleton
class CloudEngine @Inject constructor() : AssistantEngine {
    override val source = Source.CLOUD

    // Swap for the current Flash-class model name; ideally drive it from Remote Config.
    private val model by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(MODEL_NAME)
    }

    override suspend fun availability() = Availability.READY

    override fun generate(prompt: String): Flow<String> =
        model.generateContentStream(prompt).mapNotNull { it.text }

    private companion object { const val MODEL_NAME = "gemini-2.5-flash" }
}
