package com.example.data

import android.util.Log
import com.example.model.FeedbackTicket
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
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

private const val AI_TAG = "GeminiThinkingRepo"
private const val PRIMARY_TIMEOUT_MS = 45_000L
private const val FALLBACK_TIMEOUT_MS = 15_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

interface AdminAiAssistant {
    fun draftFeedbackReplyStream(ticket: FeedbackTicket): Flow<String>
    fun draftReleaseNotesStream(versionName: String, roughSummary: String): Flow<String>
}

class GeminiThinkingRepository : AdminAiAssistant {

    private val systemPrompt = content {
        text(
            "You are the senior operations & support specialist for Turbo X Game Space, " +
                "an Android game booster and performance manager with CPU modes " +
                "(ENERGY_SAVING, BALANCED, ACCELERATION), Turbo time rewards, Device IDs (TX-XXXX-XXXX), " +
                "and promo gift codes. Write concise, empathetic, technically accurate admin replies " +
                "and release notes without fluff or placeholder brackets."
        )
    }

    // Required: gemini-4-carbon with ThinkingLevel.HIGH and NO maxOutputTokens
    private val primaryHighThinkingModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-carbon",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.HIGH
                }
            },
            systemInstruction = systemPrompt,
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            },
            systemInstruction = systemPrompt,
        )
    }

    override fun draftFeedbackReplyStream(ticket: FeedbackTicket): Flow<String> = streamWithFallback(
        buildString {
            appendLine("Draft a helpful, concise support reply from the Turbo X team for this ticket.")
            appendLine("Player Name: ${ticket.displayName.ifBlank { "Player" }}")
            appendLine("Category: ${ticket.category.ifBlank { "General" }}")
            appendLine("App Version: ${ticket.appVersion.ifBlank { "Unknown" }}")
            appendLine("Current Status: ${ticket.status}")
            appendLine("Player Message:")
            appendLine(ticket.message)
            appendLine()
            appendLine("Provide only the ready-to-send reply text (2-4 sentences, actionable and polite).")
        }
    )

    override fun draftReleaseNotesStream(versionName: String, roughSummary: String): Flow<String> = streamWithFallback(
        buildString {
            appendLine("Polish these Turbo X app update notes for version $versionName into 3 crisp bullet points for gamers:")
            appendLine(roughSummary.ifBlank { "Performance optimizations, Turbo mode stability, and bug fixes." })
        }
    )

    private fun streamWithFallback(prompt: String): Flow<String> = flow {
        val accumulated = StringBuilder()
        try {
            withTimeout(PRIMARY_TIMEOUT_MS) {
                primaryHighThinkingModel.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        accumulated.append(delta)
                        emit(accumulated.toString())
                    }
                }
            }
            if (accumulated.isBlank()) {
                throw IllegalStateException("Gemini returned an empty response.")
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(AI_TAG, "Primary gemini-4-carbon timed out; failing over to gemini-3.5-flash-lite", e)
            emitFallback(prompt, accumulated)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                Log.e(AI_TAG, "AI generation failed (non-transient)", e)
                throw e
            }
            Log.w(AI_TAG, "Primary gemini-4-carbon hit transient error; failing over", e)
            emitFallback(prompt, accumulated)
        }
    }

    private suspend fun kotlinx.coroutines.flow.FlowCollector<String>.emitFallback(
        prompt: String,
        accumulated: StringBuilder,
    ) {
        accumulated.clear()
        withTimeout(FALLBACK_TIMEOUT_MS) {
            fallbackModel.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    emit(accumulated.toString())
                }
            }
        }
        if (accumulated.isBlank()) {
            throw IllegalStateException("Fallback model returned an empty response.")
        }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }
}
