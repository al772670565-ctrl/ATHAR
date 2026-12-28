package com.example.feature.ai

import android.graphics.Bitmap
import com.example.data.local.AtharDatabase
import com.example.data.local.entity.AiAssistantMode
import com.example.data.local.entity.AiConversationEntity
import com.example.data.local.entity.AiMessageEntity
import com.example.data.local.entity.AiSettingsEntity
import com.example.data.repository.AtharRepository
import com.example.data.repository.OperationsRepository
import com.example.data.repository.WarehouseRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

class AIRepository(
    private val database: AtharDatabase,
    private val provider: AIProvider,
    atharRepository: AtharRepository,
    warehouseRepository: WarehouseRepository,
    operationsRepository: OperationsRepository
) {
    private val aiDao = database.aiDao()
    val toolExecutor = AIToolExecutor(atharRepository, warehouseRepository, operationsRepository)
    val usageManager = AIUsageManager(database)

    val conversationsFlow: Flow<List<AiConversationEntity>> = aiDao.observeAllConversations()
    val settingsFlow: Flow<AiSettingsEntity> = aiDao.observeSettings().map { it ?: AiSettingsEntity() }

    fun messagesFlow(conversationId: String): Flow<List<AiMessageEntity>> =
        aiDao.observeMessagesForConversation(conversationId)

    suspend fun createConversation(
        mode: AiAssistantMode,
        title: String,
        scopeType: String? = null,
        scopeId: String? = null
    ): AiConversationEntity {
        val now = System.currentTimeMillis()
        val conv = AiConversationEntity(
            id = "conv_${UUID.randomUUID().toString().take(10)}",
            title = title.trim().ifBlank { mode.arabicLabel },
            mode = mode.name,
            scopeType = scopeType,
            scopeId = scopeId,
            createdAt = now,
            updatedAt = now
        )
        aiDao.upsertConversation(conv)
        return conv
    }

    suspend fun deleteConversation(conversationId: String) {
        aiDao.deleteConversationById(conversationId)
    }

    suspend fun clearAllConversations() {
        aiDao.clearAllConversations()
    }

    suspend fun updateSettings(transform: (AiSettingsEntity) -> AiSettingsEntity) {
        val current = usageManager.getOrInitSettings()
        aiDao.upsertSettings(transform(current).copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun saveMessage(message: AiMessageEntity) {
        aiDao.upsertMessage(message)
        val conv = aiDao.getConversationById(message.conversationId)
        if (conv != null) {
            aiDao.upsertConversation(conv.copy(updatedAt = System.currentTimeMillis()))
        }
    }

    suspend fun approveProposal(messageId: String): String {
        val message = aiDao.getMessageById(messageId)
            ?: throw IllegalArgumentException("الرسالة غير موجودة")
        val raw = message.proposalJson ?: throw IllegalArgumentException("لا يوجد اقتراح قابل للتنفيذ")
        val proposal = AIActionProposal.decode(raw)
            ?: throw IllegalArgumentException("تعذّر قراءة بيانات الاقتراح")
        val resultText = toolExecutor.executeConfirmedProposal(proposal)
        aiDao.updateProposalStatus(messageId, "APPROVED")
        return resultText
    }

    suspend fun rejectProposal(messageId: String) {
        aiDao.updateProposalStatus(messageId, "REJECTED")
    }

    suspend fun prepareAndStream(
        conversation: AiConversationEntity,
        userPrompt: String,
        attachedBitmap: Bitmap? = null,
        attachmentLabel: String? = null
    ): Pair<AiRequest, Flow<AiStreamChunk>> {
        val (allowed, failure) = usageManager.checkCanSend()
        if (!allowed && failure != null) throw failure

        val settings = usageManager.getOrInitSettings()
        if (attachedBitmap != null && !settings.allowImageAttachments) {
            throw AiFailureException(
                AiErrorType.PrivacyBlocked,
                "إرسال الصور إلى الذكاء الاصطناعي معطّل. يمكنك تفعيله من إعدادات الخصوصية داخل شاشة المساعد."
            )
        }

        val modeEnum = runCatching { AiAssistantMode.valueOf(conversation.mode) }
            .getOrDefault(AiAssistantMode.SPECIALIST)

        val systemInstruction = if (modeEnum == AiAssistantMode.GENERAL) {
            buildGeneralSystemPrompt()
        } else {
            val localContext = toolExecutor.buildMinimalContext(
                scopeType = conversation.scopeType,
                scopeId = conversation.scopeId,
                userQuery = userPrompt,
                allowLocalDataContext = settings.allowLocalDataContext
            )
            buildSpecialistSystemPrompt(localContext)
        }

        val history = aiDao.getMessagesForConversationOnce(conversation.id)
            .filterNot { it.isError }
            .takeLast(10)
            .map { AiHistoryMessage(role = if (it.role == "ASSISTANT") "model" else "user", text = it.content) }

        val userMsg = AiMessageEntity(
            id = "msg_${UUID.randomUUID().toString().take(10)}",
            conversationId = conversation.id,
            role = "USER",
            content = userPrompt.trim(),
            hasAttachment = attachedBitmap != null || !attachmentLabel.isNullOrBlank(),
            attachmentLabel = attachmentLabel
        )
        saveMessage(userMsg)
        if (conversation.title == AiAssistantMode.GENERAL.arabicLabel || conversation.title == AiAssistantMode.SPECIALIST.arabicLabel) {
            aiDao.upsertConversation(
                conversation.copy(
                    title = userPrompt.trim().take(36),
                    updatedAt = System.currentTimeMillis()
                )
            )
        }

        val request = AiRequest(
            mode = conversation.mode,
            prompt = userPrompt.trim(),
            systemInstruction = systemInstruction,
            history = history,
            attachedBitmap = attachedBitmap
        )
        return request to provider.streamResponse(request)
    }

    private fun buildGeneralSystemPrompt(): String = """
        أنت «أثَر AI»، مساعد ذكاء اصطناعي عام متقدم باللغتين العربية والإنجليزية داخل تطبيق أثَر.
        - أجب بوضوح واحترافية واختصار منظم باللغة التي يكتب بها المستخدم.
        - ساعد في الشرح والتلخيص والكتابة وتنظيم الأفكار وتحليل الصور والمستندات التي يشاركها المستخدم فقط.
        - لا تخترع حقائق أو أرقامًا، وإذا لم تتأكد وضّح ذلك بأمانة.
    """.trimIndent()

    private fun buildSpecialistSystemPrompt(localContext: String): String = """
        أنت «مساعد أثَر المتخصص» (ATHAR Space & Management AI).
        مهمتك فهم كامل نطاق تطبيق أثَر: العقارات والمنازل والغرف والقياسات، المخازن المنزلية والمستودعات التجارية، المخزون والحركات والجرد، الأصول الثابتة، الصيانة والأعطال، المستندات، المشاريع والمهام، والتقارير.
        قواعد صارمة لا يجوز مخالفتها:
        1. استخدم فقط الأرقام والأسماء والقياسات الموجودة في سياق بيانات أثَر المرفق أدناه. لا تخترع أي قياسات أو أرصدة أو أسعار أو توقعات بلا بيانات.
        2. وضّح أي نقص في البيانات المسجلة (مثل غرف بدون أبعاد).
        3. اقتراحات الصيانة هي فحص أولي آمن فقط ولا تحل محل فحص المختص.
        4. لا تدّعِ أنك عدّلت قاعدة البيانات أو نفذت حذفًا أو حركة مخزون. أي تعديل يتطلب موافقة المستخدم عبر بطاقة اقتراح.
        5. إذا طلب المستخدم إنشاء مخزن أو إضافة صنف أو مشروع أو مهمة أو طلب صيانة، يمكنك إرفاق كتلة واحدة اختيارية في نهاية إجابتك بهذا التنسيق الدقيق:
        <ATHAR_PROPOSAL>{"action":"CREATE_PROJECT","title":"...","currentValueSummary":"غير موجود","proposedValueSummary":"...","reason":"...","payloadJson":"{\"name\":\"...\",\"description\":\"...\"}"}</ATHAR_PROPOSAL>
        القيم المسموحة لـ action هي: CREATE_WAREHOUSE, ADD_INVENTORY_ITEM, RECORD_STOCK_TX, CREATE_PROJECT, ADD_PROJECT_TASK, CREATE_MAINTENANCE.

        $localContext
    """.trimIndent()
}
