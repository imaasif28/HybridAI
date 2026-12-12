package com.example.hybridai.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.hybridai.domain.AiEvent
import com.example.hybridai.domain.AiRouter
import com.example.hybridai.domain.Availability
import com.example.hybridai.domain.OnDeviceModelManager
import com.example.hybridai.domain.PrivacyLog
import com.example.hybridai.domain.PrivacyLogEntry
import com.example.hybridai.domain.PrivacyMode
import com.example.hybridai.domain.PrivacyPolicyStore
import com.example.hybridai.domain.Route
import com.example.hybridai.domain.RoutingPolicy
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ChatMessage(
    val fromUser: Boolean,
    val text: String,
    val route: Route? = null,
    val reason: String? = null,
    val blocked: Boolean = false,
    val streaming: Boolean = false,
)

data class ChatUiState(
    val messages: List<ChatMessage> = emptyList(),
    val nanoStatus: Availability = Availability.UNAVAILABLE,
    val downloadedBytes: Long? = null,
    val policy: RoutingPolicy = RoutingPolicy(PrivacyMode.AUTO, cloudConsent = false),
    val privacyLog: List<PrivacyLogEntry> = emptyList(),
    val busy: Boolean = false,
    val error: String? = null,
)

@HiltViewModel
class ChatViewModel @Inject constructor(
    private val router: AiRouter,
    private val onDeviceManager: OnDeviceModelManager,
    private val policyStore: PrivacyPolicyStore,
    private val privacyLog: PrivacyLog,
) : ViewModel() {

    private val _state = MutableStateFlow(ChatUiState())
    val state: StateFlow<ChatUiState> = _state.asStateFlow()
    private var job: Job? = null

    init {
        refreshStatus()
        viewModelScope.launch {
            policyStore.policy.collect { policy -> _state.update { it.copy(policy = policy) } }
        }
        viewModelScope.launch {
            privacyLog.entries.collect { entries -> _state.update { it.copy(privacyLog = entries) } }
        }
    }

    fun refreshStatus() {
        viewModelScope.launch {
            _state.update { it.copy(nanoStatus = onDeviceManager.availability()) }
        }
    }

    fun setPrivacyMode(mode: PrivacyMode) {
        viewModelScope.launch { policyStore.setPrivacyMode(mode) }
    }

    fun setCloudConsent(allowed: Boolean) {
        viewModelScope.launch { policyStore.setCloudConsent(allowed) }
    }

    fun clearPrivacyLog() {
        viewModelScope.launch { privacyLog.clear() }
    }

    fun downloadNano() {
        viewModelScope.launch {
            _state.update { it.copy(downloadedBytes = 0, error = null) }
            try {
                onDeviceManager.download().collect { b -> _state.update { it.copy(downloadedBytes = b) } }
            } catch (e: Exception) {
                _state.update { it.copy(error = "Download failed: ${e.message}") }
            }
            _state.update { it.copy(downloadedBytes = null) }
            refreshStatus()
        }
    }

    fun send(prompt: String) {
        if (prompt.isBlank() || _state.value.busy) return
        val currentPolicy = _state.value.policy
        _state.update {
            it.copy(
                messages = it.messages + ChatMessage(fromUser = true, text = prompt) +
                    ChatMessage(fromUser = false, text = "", streaming = true),
                busy = true,
                error = null,
            )
        }
        job = viewModelScope.launch {
            router.run(prompt, currentPolicy)
                .onCompletion {
                    _state.update { s ->
                        s.copy(busy = false, messages = s.messages.mapLast { m -> m.copy(streaming = false) })
                    }
                }
                .collect { ev ->
                    _state.update { s ->
                        when (ev) {
                            is AiEvent.Started -> s.copy(
                                messages = s.messages.mapLast {
                                    it.copy(text = "", route = ev.route, reason = ev.reason, blocked = false)
                                }
                            )
                            is AiEvent.Chunk -> s.copy(
                                messages = s.messages.mapLast { it.copy(text = it.text + ev.text) }
                            )
                            is AiEvent.Blocked -> s.copy(
                                messages = s.messages.mapLast {
                                    it.copy(
                                        text = ev.reason,
                                        route = null,
                                        reason = ev.reason,
                                        blocked = true,
                                        streaming = false,
                                    )
                                }
                            )
                            is AiEvent.Failed -> {
                                Log.e("HybridAI", "Generation failed: ${ev.message}")
                                s.copy(
                                    error = ev.message,
                                    messages = s.messages.dropLastWhile { m -> !m.fromUser && m.text.isEmpty() },
                                )
                            }
                        }
                    }
                }
        }
    }

    fun cancel() { job?.cancel() }

    private fun List<ChatMessage>.mapLast(f: (ChatMessage) -> ChatMessage) =
        if (isEmpty()) this else dropLast(1) + f(last())
}
