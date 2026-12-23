package com.aistudio.aihotelos.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "HotelAiService"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

data class GeneratedInsight(
    val category: String,
    val title: String,
    val body: String,
    val severity: String
)

/**
 * Gemini AI service powered by Firebase AI Logic with explicit thinkingConfig
 * and split-timeout failover from gemini-4-hydrogen to gemini-3.5-flash-lite.
 */
class HotelAiService {

    private val insightsSchema = Schema.obj(
        properties = mapOf(
            "insights" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "category" to Schema.enumeration(
                            listOf("revenue", "occupancy", "staff", "operations", "guest", "general"),
                            description = "Operational focus category"
                        ),
                        "title" to Schema.string(description = "Short punchy headline, 3 to 6 words"),
                        "body" to Schema.string(description = "1 to 2 actionable sentences referencing live hotel data"),
                        "severity" to Schema.enumeration(
                            listOf("info", "positive", "warning", "critical"),
                            description = "Alert priority tone"
                        )
                    )
                ),
                description = "3 to 4 executive hotel insights for today"
            )
        )
    )

    private fun createChatModel(modelName: String, level: ThinkingLevel, systemPrompt: String): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = content { text(systemPrompt) }
        )

    private fun createInsightsModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = insightsSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryInsightsModel by lazy {
        createInsightsModel(PRIMARY_MODEL, ThinkingLevel.LOW)
    }

    private val fallbackInsightsModel by lazy {
        createInsightsModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient failure; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun streamChatReply(
        systemPrompt: String,
        history: List<ChatMessageEntity>,
        userPrompt: String,
        onDelta: (String) -> Unit
    ): String {
        val primary = createChatModel(PRIMARY_MODEL, ThinkingLevel.LOW, systemPrompt)
        val fallback = createChatModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, systemPrompt)

        val formattedHistory: List<Content> = history.takeLast(14).map { msg ->
            content(role = if (msg.role == "user") "user" else "model") {
                text(msg.text)
            }
        }

        return runWithFallback(primary, fallback) { model ->
            val chat = model.startChat(history = formattedHistory)
            val accumulated = StringBuilder()
            chat.sendMessageStream(userPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    onDelta(accumulated.toString())
                }
            }
            accumulated.toString().trim()
        }
    }

    suspend fun generateDailyInsights(contextSnapshot: String): List<GeneratedInsight> {
        val prompt = """
            You are the AI Hotel Manager for a luxury Indian boutique heritage hotel.
            Generate exactly 4 concise, data-driven executive insights based strictly on today's live hotel metrics below.
            Include specific rupee amounts (₹), room numbers, or event names from the snapshot.

            Live Snapshot:
            $contextSnapshot
        """.trimIndent()

        val jsonText = runWithFallback(primaryInsightsModel, fallbackInsightsModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        if (jsonText.isBlank()) {
            throw IllegalStateException("Model returned an empty insights response.")
        }

        val root = JSONObject(jsonText)
        val arr = root.getJSONArray("insights")
        val results = mutableListOf<GeneratedInsight>()
        for (i in 0 until arr.length()) {
            val item = arr.getJSONObject(i)
            results.add(
                GeneratedInsight(
                    category = item.optString("category", "general"),
                    title = item.optString("title", "Operational Insight"),
                    body = item.optString("body", ""),
                    severity = item.optString("severity", "info")
                )
            )
        }
        return results
    }
}
