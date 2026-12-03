package com.example.hybridai.domain

import kotlinx.coroutines.flow.Flow

enum class Source { ON_DEVICE, CLOUD }

enum class Availability { READY, DOWNLOADABLE, DOWNLOADING, UNAVAILABLE }

interface AssistantEngine {
    val source: Source
    suspend fun availability(): Availability
    fun generate(prompt: String): Flow<String>   // emits text chunks
}

/** What the UI observes while a request runs. */
sealed interface AssistantEvent {
    data class Routed(val source: Source, val reason: String) : AssistantEvent
    data object Reset : AssistantEvent                      // discard partial output (fallback)
    data class Delta(val text: String) : AssistantEvent
    data class Failed(val message: String) : AssistantEvent
}
