package com.example.feature.ai

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AtharContainer
import com.example.data.local.entity.AiAssistantMode
import com.example.data.local.entity.AiConversationEntity
import com.example.data.local.entity.AiMessageEntity
import com.example.data.local.entity.AiSettingsEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class AiChatUiState(
    val conversations: List<AiConversationEntity> = emptyList(),
    val activeConversation: AiConversationEntity? = null,
    val activeMode: AiAssistantMode = AiAssistantMode.SPECIALIST,
    val messages: List<AiMessageEntity> = emptyList(),
    val settings: AiSettingsEntity = AiSettingsEntity(),
    val isStreaming: Boolean = false,
    val streamingBuffer: String = "",
    val streamingModel: String = "",
    val lastFailedPrompt: String? = null,
    val statusLabel: String = "جاهز (سحابي آمن عبر App Check)"
)

class AIAssistantViewModel(
    private val aiRepository: AIRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(AiChatUiState())
    val uiState: StateFlow<AiChatUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private var messagesJob: Job? = null
    private var streamJob: Job? = null

    init {
        viewModelScope.launch {
            aiRepository.settingsFlow.collect { settings ->
                val remaining = (settings.dailyQuotaLimit - settings.dailyUsedCount).coerceAtLeast(0)
                val status = when {
                    !settings.aiEnabled -> "المساعد معطّل"
                    remaining == 0 -> "انتهت الحصة اليومية"
                    else -> "متاح • متبقي $remaining/${settings.dailyQuotaLimit}"
                }
                _uiState.update { it.copy(settings = settings, statusLabel = status) }
            }
        }
        viewModelScope.launch {
            aiRepository.conversationsFlow.collect { convs ->
                _uiState.update { state ->
                    val current = state.activeConversation?.let { act -> convs.find { it.id == act.id } }
                    val nextActive = current ?: convs.firstOrNull { it.mode == state.activeMode.name }
                    state.copy(conversations = convs, activeConversation = nextActive)
                }
                val activeId = _uiState.value.activeConversation?.id
                if (activeId != null && messagesJob == null) {
                    subscribeMessages(activeId)
                }
            }
        }
    }

    private fun subscribeMessages(conversationId: String) {
        messagesJob?.cancel()
        messagesJob = viewModelScope.launch {
            aiRepository.messagesFlow(conversationId).collect { list ->
                _uiState.update { it.copy(messages = list) }
            }
        }
    }

    fun switchMode(mode: AiAssistantMode) {
        stopGeneration()
        val matching = _uiState.value.conversations.firstOrNull { it.mode == mode.name }
        _uiState.update {
            it.copy(
                activeMode = mode,
                activeConversation = matching,
                messages = emptyList(),
                lastFailedPrompt = null
            )
        }
        if (matching != null) {
            subscribeMessages(matching.id)
        } else {
            messagesJob?.cancel()
            messagesJob = null
        }
    }

    fun startNewConversation(mode: AiAssistantMode = _uiState.value.activeMode, scopeType: String? = null, scopeId: String? = null) {
        stopGeneration()
        viewModelScope.launch {
            val conv = aiRepository.createConversation(
                mode = mode,
                title = mode.arabicLabel,
                scopeType = scopeType,
                scopeId = scopeId
            )
            _uiState.update {
                it.copy(
                    activeMode = mode,
                    activeConversation = conv,
                    messages = emptyList(),
                    lastFailedPrompt = null
                )
            }
            subscribeMessages(conv.id)
        }
    }

    fun selectConversation(conv: AiConversationEntity) {
        stopGeneration()
        val mode = runCatching { AiAssistantMode.valueOf(conv.mode) }.getOrDefault(AiAssistantMode.SPECIALIST)
        _uiState.update { it.copy(activeMode = mode, activeConversation = conv, lastFailedPrompt = null) }
        subscribeMessages(conv.id)
    }

    fun deleteConversation(conversationId: String) {
        viewModelScope.launch {
            aiRepository.deleteConversation(conversationId)
            if (_uiState.value.activeConversation?.id == conversationId) {
                messagesJob?.cancel()
                messagesJob = null
                _uiState.update { it.copy(activeConversation = null, messages = emptyList()) }
            }
            _events.emit("تم حذف المحادثة")
        }
    }

    fun clearAllConversations() {
        stopGeneration()
        viewModelScope.launch {
            aiRepository.clearAllConversations()
            messagesJob?.cancel()
            messagesJob = null
            _uiState.update { it.copy(activeConversation = null, messages = emptyList()) }
            _events.emit("تم مسح جميع المحادثات")
        }
    }

    fun sendMessage(
        prompt: String,
        attachedBitmap: Bitmap? = null,
        attachmentLabel: String? = null
    ) {
        val clean = prompt.trim()
        if (clean.isEmpty() || _uiState.value.isStreaming) return

        streamJob?.cancel()
        streamJob = viewModelScope.launch {
            val activeConv = _uiState.value.activeConversation ?: aiRepository.createConversation(
                mode = _uiState.value.activeMode,
                title = clean.take(36)
            ).also { created ->
                _uiState.update { it.copy(activeConversation = created) }
                subscribeMessages(created.id)
            }

            _uiState.update {
                it.copy(isStreaming = true, streamingBuffer = "", streamingModel = "", lastFailedPrompt = null)
            }

            val accumulated = StringBuilder()
            var modelUsed = ""

            try {
                val (_, flow) = aiRepository.prepareAndStream(
                    conversation = activeConv,
                    userPrompt = clean,
                    attachedBitmap = attachedBitmap,
                    attachmentLabel = attachmentLabel
                )
                aiRepository.usageManager.recordRequestUsed()

                flow.catch { err ->
                    throw err
                }.collect { chunk ->
                    accumulated.append(chunk.deltaText)
                    if (chunk.modelUsed.isNotBlank()) modelUsed = chunk.modelUsed
                    _uiState.update {
                        it.copy(
                            streamingBuffer = aiRepository.toolExecutor.stripProposalTag(accumulated.toString()),
                            streamingModel = modelUsed
                        )
                    }
                }

                val rawText = accumulated.toString().trim()
                val proposal = if (activeConv.mode == AiAssistantMode.SPECIALIST.name) {
                    aiRepository.toolExecutor.extractProposalIfPresent(rawText)
                } else null
                val cleanDisplayText = aiRepository.toolExecutor.stripProposalTag(rawText)
                    .ifBlank { "تم تجهيز اقتراح عملية لك أدناه للمراجعة." }

                aiRepository.saveMessage(
                    AiMessageEntity(
                        id = "msg_${UUID.randomUUID().toString().take(10)}",
                        conversationId = activeConv.id,
                        role = "ASSISTANT",
                        content = cleanDisplayText,
                        modelUsed = modelUsed,
                        proposalJson = proposal?.encode(),
                        proposalStatus = if (proposal != null) "PENDING" else null
                    )
                )
            } catch (e: CancellationException) {
                val partial = accumulated.toString().trim()
                if (partial.isNotEmpty()) {
                    aiRepository.saveMessage(
                        AiMessageEntity(
                            id = "msg_${UUID.randomUUID().toString().take(10)}",
                            conversationId = activeConv.id,
                            role = "ASSISTANT",
                            content = "${aiRepository.toolExecutor.stripProposalTag(partial)}\n\n(تم إيقاف التوليد بناءً على طلبك)",
                            modelUsed = modelUsed
                        )
                    )
                }
            } catch (t: Throwable) {
                val mapped = AIErrorHandler.map(t)
                _uiState.update { it.copy(lastFailedPrompt = clean) }
                aiRepository.saveMessage(
                    AiMessageEntity(
                        id = "msg_${UUID.randomUUID().toString().take(10)}",
                        conversationId = activeConv.id,
                        role = "ASSISTANT",
                        content = "${mapped.errorType.arabicTitle}\n${mapped.message}",
                        isError = true
                    )
                )
            } finally {
                _uiState.update { it.copy(isStreaming = false, streamingBuffer = "", streamingModel = "") }
            }
        }
    }

    fun stopGeneration() {
        streamJob?.cancel()
        streamJob = null
        _uiState.update { it.copy(isStreaming = false, streamingBuffer = "") }
    }

    fun retryLastMessage() {
        val last = _uiState.value.lastFailedPrompt ?: return
        sendMessage(last)
    }

    fun approveProposal(messageId: String) {
        viewModelScope.launch {
            runCatching { aiRepository.approveProposal(messageId) }
                .onSuccess { msg -> _events.emit(msg) }
                .onFailure { err -> _events.emit(err.message ?: "تعذّر تنفيذ الاقتراح") }
        }
    }

    fun rejectProposal(messageId: String) {
        viewModelScope.launch {
            aiRepository.rejectProposal(messageId)
            _events.emit("تم رفض الاقتراح ولم يُعدّل أي بيان")
        }
    }

    fun setAiEnabled(enabled: Boolean) = viewModelScope.launch {
        aiRepository.updateSettings { it.copy(aiEnabled = enabled) }
    }

    fun setAllowImageAttachments(allow: Boolean) = viewModelScope.launch {
        aiRepository.updateSettings { it.copy(allowImageAttachments = allow) }
    }

    fun setAllowDocumentAttachments(allow: Boolean) = viewModelScope.launch {
        aiRepository.updateSettings { it.copy(allowDocumentAttachments = allow) }
    }

    fun setAllowLocalDataContext(allow: Boolean) = viewModelScope.launch {
        aiRepository.updateSettings { it.copy(allowLocalDataContext = allow) }
    }

    class Factory(private val container: AtharContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AIAssistantViewModel(container.aiRepository) as T
        }
    }
}
