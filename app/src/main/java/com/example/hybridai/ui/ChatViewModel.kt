package com.example.hybridai.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.hybridai.domain.Availability
import com.example.hybridai.domain.AssistantEvent
import com.example.hybridai.domain.Source
import com.example.hybridai.engine.HybridRouter
import com.example.hybridai.engine.PrivacySettings
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class ChatMessage(
    val fromUser: Boolean,
    val text: String,
    val source: Source? = null,
    val streaming: Boolean = false,
)

data class ChatUiState(
    val messages: List<ChatMessage> = emptyList(),
    val nanoStatus: Availability = Availability.UNAVAILABLE,
    val downloadedBytes: Long? = null,
    val localOnly: Boolean = false,
    val busy: Boolean = false,
    val error: String? = null,
)

@HiltViewModel
class ChatViewModel @Inject constructor(
    private val router: HybridRouter,
    private val privacy: PrivacySettings,
) : ViewModel() {

    private val _state = MutableStateFlow(ChatUiState())
    val state: StateFlow<ChatUiState> = _state.asStateFlow()
    private var job: Job? = null

    init {
        refreshStatus()
        viewModelScope.launch {
            privacy.localOnly.collect { v -> _state.update { it.copy(localOnly = v) } }
        }
    }

    fun refreshStatus() {
        viewModelScope.launch { _state.update { it.copy(nanoStatus = router.onDeviceStatus()) } }
    }

    fun setLocalOnly(v: Boolean) { viewModelScope.launch { privacy.setLocalOnly(v) } }

    fun downloadNano() {
        viewModelScope.launch {
            _state.update { it.copy(downloadedBytes = 0, error = null) }
            try {
                router.downloadOnDeviceModel().collect { b -> _state.update { it.copy(downloadedBytes = b) } }
            } catch (e: Exception) {
                _state.update { it.copy(error = "Download failed: ${e.message}") }
            }
            _state.update { it.copy(downloadedBytes = null) }
            refreshStatus()
        }
    }

    fun send(prompt: String) {
        if (prompt.isBlank() || _state.value.busy) return
        _state.update {
            it.copy(
                messages = it.messages + ChatMessage(true, prompt) + ChatMessage(false, "", streaming = true),
                busy = true, error = null,
            )
        }
        job = viewModelScope.launch {
            router.run(prompt)
                .onCompletion { _state.update { s -> s.copy(busy = false, messages = s.messages.mapLast { m -> m.copy(streaming = false) }) } }
                .collect { ev ->
                    _state.update { s ->
                        when (ev) {
                            is AssistantEvent.Routed -> s.copy(messages = s.messages.mapLast { it.copy(source = ev.source) })
                            AssistantEvent.Reset -> s.copy(messages = s.messages.mapLast { it.copy(text = "") })
                            is AssistantEvent.Delta -> s.copy(messages = s.messages.mapLast { it.copy(text = it.text + ev.text) })
                            is AssistantEvent.Failed -> s.copy(
                                error = ev.message,
                                messages = s.messages.dropLastWhile { m -> !m.fromUser && m.text.isEmpty() },
                            )
                        }
                    }
                }
        }
    }

    fun cancel() { job?.cancel() }

    private fun List<ChatMessage>.mapLast(f: (ChatMessage) -> ChatMessage) =
        if (isEmpty()) this else dropLast(1) + f(last())
}
