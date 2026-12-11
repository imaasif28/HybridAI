package com.example.hybridai.data

import com.example.hybridai.domain.AiProvider
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.mapNotNull
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CloudProvider @Inject constructor() : AiProvider {

    // Swap for the current Flash-class model name; ideally drive it from Remote Config.
    private val model by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(MODEL_NAME)
    }

    override suspend fun isAvailable(): Boolean = true

    override fun generate(prompt: String): Flow<String> =
        model.generateContentStream(prompt).mapNotNull { it.text }

    private companion object {
        const val MODEL_NAME = "gemini-2.5-flash"
    }
}
