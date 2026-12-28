package com.example

import android.content.Context
import android.graphics.Bitmap
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AtharDatabase
import com.example.data.local.entity.AiAssistantMode
import com.example.data.local.entity.PropertyType
import com.example.data.local.entity.WarehouseMode
import com.example.data.repository.AtharRepository
import com.example.data.repository.OperationsRepository
import com.example.data.repository.WarehouseRepository
import com.example.feature.ai.AIActionProposal
import com.example.feature.ai.AIErrorHandler
import com.example.feature.ai.AIProvider
import com.example.feature.ai.AIRepository
import com.example.feature.ai.AiErrorType
import com.example.feature.ai.AiFailureException
import com.example.feature.ai.AiProposalAction
import com.example.feature.ai.AiRequest
import com.example.feature.ai.AiStreamChunk
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Strictly test-only fake AIProvider so production code never embeds mock AI responses.
 */
private class FakeAIProvider(
    private val responder: (AiRequest) -> List<String>
) : AIProvider {
    override val providerName: String = "fake-test-provider"
    var lastRequest: AiRequest? = null

    override fun streamResponse(request: AiRequest): Flow<AiStreamChunk> = flow {
        lastRequest = request
        responder(request).forEach { part ->
            emit(AiStreamChunk(deltaText = part, modelUsed = "test-model"))
        }
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AtharAiRobolectricTest {
    private lateinit var context: Context
    private lateinit var db: AtharDatabase
    private lateinit var atharRepo: AtharRepository
    private lateinit var warehouseRepo: WarehouseRepository
    private lateinit var opsRepo: OperationsRepository
    private lateinit var fakeProvider: FakeAIProvider
    private lateinit var aiRepo: AIRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AtharDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        atharRepo = AtharRepository(db)
        warehouseRepo = WarehouseRepository(db)
        opsRepo = OperationsRepository(db, warehouseRepo)
        fakeProvider = FakeAIProvider { req ->
            if (req.mode == AiAssistantMode.GENERAL.name) {
                listOf("Hello ", "from ATHAR AI.")
            } else {
                listOf(
                    "بناءً على بياناتك الفعلية. ",
                    "<ATHAR_PROPOSAL>{\"action\":\"CREATE_PROJECT\",\"title\":\"مشروع تنظيم المخزن\",\"currentValueSummary\":\"غير موجود\",\"proposedValueSummary\":\"مشروع جديد باسم تنظيم المخزن\",\"reason\":\"تنظيم الرفوف\",\"payloadJson\":\"{\\\"name\\\":\\\"تنظيم المخزن\\\",\\\"description\\\":\\\"خطة جرد\\\"}\"}</ATHAR_PROPOSAL>"
                )
            }
        }
        aiRepo = AIRepository(db, fakeProvider, atharRepo, warehouseRepo, opsRepo)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun dualMode_streamsArabicAndEnglishAndIsolatesConversations() = runBlocking {
        val general = aiRepo.createConversation(AiAssistantMode.GENERAL, "محادثة عامة")
        val specialist = aiRepo.createConversation(AiAssistantMode.SPECIALIST, "محادثة متخصصة")

        val (_, genFlow) = aiRepo.prepareAndStream(general, "Explain inventory turnover")
        val genOutput = genFlow.toList().joinToString("") { it.deltaText }
        assertEquals("Hello from ATHAR AI.", genOutput)

        // Specialist prompt must NOT receive General conversation history
        aiRepo.prepareAndStream(specialist, "كم عدد المخازن لدي؟")
        assertTrue(fakeProvider.lastRequest!!.history.isEmpty())

        // Deleting one conversation leaves the other intact
        aiRepo.deleteConversation(general.id)
        val remaining = aiRepo.conversationsFlow.first()
        assertEquals(1, remaining.size)
        assertEquals(specialist.id, remaining.first().id)
    }

    @Test
    fun specialist_readsRealDatabaseContextAndExecutesProposalOnlyAfterApproval() = runBlocking {
        atharRepo.createProperty("شقة العمل", PropertyType.OFFICE)
        val wh = warehouseRepo.createWarehouse("مستودع التوريد", WarehouseMode.COMMERCIAL)
        warehouseRepo.createInventoryItemWithInitialStock("ورق A4", wh.id, initialQty = 12.0, minStock = 15.0)

        val conv = aiRepo.createConversation(AiAssistantMode.SPECIALIST, "تحليل")
        val (_, stream) = aiRepo.prepareAndStream(conv, "ما حالة مخزون ورق A4؟")
        val fullText = stream.toList().joinToString("") { it.deltaText }

        // Context injected into systemInstruction MUST contain real Room numbers
        val sys = fakeProvider.lastRequest!!.systemInstruction
        assertTrue("Expected real warehouse name in AI context", sys.contains("مستودع التوريد"))
        assertTrue("Expected real low-stock item in AI context", sys.contains("ورق A4"))
        assertTrue("Expected real quantity 12.0 in AI context", sys.contains("12.0"))

        // Extract proposal — project MUST NOT exist yet before user confirms
        val proposal = aiRepo.toolExecutor.extractProposalIfPresent(fullText)
        assertNotNull(proposal)
        assertEquals(AiProposalAction.CREATE_PROJECT, proposal!!.action)
        assertEquals(0, opsRepo.projectsFlow.first().size)

        // Save proposal message & approve explicitly
        val msgId = "msg_prop_1"
        aiRepo.saveMessage(
            com.example.data.local.entity.AiMessageEntity(
                id = msgId,
                conversationId = conv.id,
                role = "ASSISTANT",
                content = aiRepo.toolExecutor.stripProposalTag(fullText),
                proposalJson = proposal.encode(),
                proposalStatus = "PENDING"
            )
        )
        val resultMsg = aiRepo.approveProposal(msgId)
        assertTrue(resultMsg.contains("تنظيم المخزن"))
        assertEquals(1, opsRepo.projectsFlow.first().size)
        assertEquals("تنظيم المخزن", opsRepo.projectsFlow.first().first().name)
        assertEquals("APPROVED", db.aiDao().getMessageById(msgId)!!.proposalStatus)
    }

    @Test
    fun privacyAndQuota_blockImagesWhenDisabledAndStopAtDailyLimit() = runBlocking {
        val conv = aiRepo.createConversation(AiAssistantMode.GENERAL, "خصوصية")
        val bmp = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888)

        // Image attachments default to false -> MUST throw PrivacyBlocked
        try {
            aiRepo.prepareAndStream(conv, "حلل الصورة", attachedBitmap = bmp, attachmentLabel = "صورة")
            fail("Expected PrivacyBlocked when allowImageAttachments is false")
        } catch (e: AiFailureException) {
            assertEquals(AiErrorType.PrivacyBlocked, e.errorType)
        }

        // Daily fair-use quota enforcement
        aiRepo.updateSettings { it.copy(dailyQuotaLimit = 1, dailyUsedCount = 1) }
        try {
            aiRepo.prepareAndStream(conv, "طلب بعد انتهاء الحصة")
            fail("Expected QuotaExhausted when daily limit reached")
        } catch (e: AiFailureException) {
            assertEquals(AiErrorType.QuotaExhausted, e.errorType)
        }

        // Disabling AI blocks sending cleanly
        aiRepo.updateSettings { it.copy(dailyQuotaLimit = 40, dailyUsedCount = 0, aiEnabled = false) }
        try {
            aiRepo.prepareAndStream(conv, "طلب والذكاء معطل")
            fail("Expected DisabledByUser when aiEnabled is false")
        } catch (e: AiFailureException) {
            assertEquals(AiErrorType.DisabledByUser, e.errorType)
        }
    }

    @Test
    fun errorHandler_mapsCommonFailuresSafely() {
        assertEquals(AiErrorType.NetworkUnavailable, AIErrorHandler.map(RuntimeException("Unable to resolve host")).errorType)
        assertEquals(AiErrorType.Timeout, AIErrorHandler.map(RuntimeException("Deadline exceeded timeout")).errorType)
        assertEquals(AiErrorType.RateLimited, AIErrorHandler.map(RuntimeException("HTTP 429 Too Many Requests")).errorType)
        assertEquals(AiErrorType.QuotaExhausted, AIErrorHandler.map(RuntimeException("RESOURCE_EXHAUSTED quota")).errorType)
        assertEquals(AiErrorType.ServiceUnavailable, AIErrorHandler.map(RuntimeException("503 service unavailable")).errorType)
        assertEquals(AiErrorType.AppCheckOrAuthError, AIErrorHandler.map(RuntimeException("403 App Check token invalid")).errorType)
        assertEquals(AiErrorType.InvalidRequest, AIErrorHandler.map(RuntimeException("400 bad request")).errorType)
    }

    @Test
    fun proposalJson_roundTripsSafely() {
        val original = AIActionProposal(
            action = AiProposalAction.CREATE_WAREHOUSE,
            title = "إنشاء مخزن",
            currentValueSummary = "لا يوجد",
            proposedValueSummary = "مخزن قطع غيار",
            reason = "تنظيم القطع",
            payloadJson = """{"name":"مخزن قطع غيار","mode":"PERSONAL"}"""
        )
        val decoded = AIActionProposal.decode(original.encode())
        assertEquals(original, decoded)
    }
}
