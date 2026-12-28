package com.example.feature.ai

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout

private const val TAG = "FirebaseAiProvider"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

/**
 * Production zero-API-key AI provider backed by Firebase AI Logic (`Firebase.ai`) and App Check.
 * Accessible to all official APK users without requiring a developer key or mandatory sign-in.
 */
class FirebaseAiProvider : AIProvider {
    override val providerName: String = "Firebase AI Logic (Gemini)"

    private fun buildModel(
        modelName: String,
        level: ThinkingLevel,
        systemInstruction: String
    ): GenerativeModel {
        return Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = content { text(systemInstruction) }
        )
    }

    private fun isTransient(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    override fun streamResponse(request: AiRequest): Flow<AiStreamChunk> = flow {
        val promptContent: Content = content("user") {
            if (request.attachedBitmap != null) {
                image(request.attachedBitmap)
            }
            text(request.prompt)
        }
        val historyContent = request.history.takeLast(12).map { msg ->
            content(if (msg.role == "model") "model" else "user") {
                text(msg.text)
            }
        }

        val primary = buildModel(PRIMARY_MODEL, ThinkingLevel.LOW, request.systemInstruction)
        val fallback = buildModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, request.systemInstruction)

        var emittedAny = false
        try {
            withTimeout(PRIMARY_TIMEOUT_MS) {
                val chat = primary.startChat(history = historyContent)
                chat.sendMessageStream(promptContent).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        emittedAny = true
                        emit(AiStreamChunk(deltaText = delta, modelUsed = PRIMARY_MODEL))
                    }
                }
            }
            return@flow
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            if (emittedAny) throw AIErrorHandler.map(e)
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (emittedAny || !isTransient(e)) {
                Log.e(TAG, "Primary model non-transient error", e)
                throw AIErrorHandler.map(e)
            }
            Log.w(TAG, "Primary model transient failure; falling back to $FALLBACK_MODEL", e)
        }

        try {
            withTimeout(FALLBACK_TIMEOUT_MS) {
                val chat = fallback.startChat(history = historyContent)
                chat.sendMessageStream(promptContent).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        emittedAny = true
                        emit(AiStreamChunk(deltaText = delta, modelUsed = FALLBACK_MODEL))
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Fallback model failed", e)
            throw AIErrorHandler.map(e)
        }
    }
}
