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

data class DailyExecutiveBriefing(
    val forDate: String,
    val headline: String,
    val occupancySummary: String,
    val revenueSummary: String,
    val housekeepingSummary: String,
    val priorityAction: String,
    val alertLevel: String = "normal",
    val modelUsed: String = PRIMARY_MODEL,
    val generatedAtMs: Long = System.currentTimeMillis()
) {
    fun toJsonString(): String = JSONObject().apply {
        put("forDate", forDate)
        put("headline", headline)
        put("occupancySummary", occupancySummary)
        put("revenueSummary", revenueSummary)
        put("housekeepingSummary", housekeepingSummary)
        put("priorityAction", priorityAction)
        put("alertLevel", alertLevel)
        put("modelUsed", modelUsed)
        put("generatedAtMs", generatedAtMs)
    }.toString()

    fun toShareText(propertyName: String): String = buildString {
        appendLine("$propertyName — AI Daily Briefing ($forDate)")
        appendLine(headline)
        appendLine()
        appendLine("Occupancy: $occupancySummary")
        appendLine("Revenue: $revenueSummary")
        appendLine("Housekeeping Alerts: $housekeepingSummary")
        appendLine()
        appendLine("Priority Action: $priorityAction")
        appendLine("Generated via Firebase AI Logic ($modelUsed)")
    }

    companion object {
        fun normalizeAlertLevel(raw: String?): String {
            val normalized = raw?.trim()?.lowercase().orEmpty()
            return if (normalized in setOf("normal", "attention", "urgent")) normalized else "normal"
        }

        fun buildValidated(
            forDate: String,
            headline: String,
            occupancySummary: String,
            revenueSummary: String,
            housekeepingSummary: String,
            priorityAction: String,
            alertLevel: String?,
            modelUsed: String? = null,
            generatedAtMs: Long = System.currentTimeMillis()
        ): DailyExecutiveBriefing? {
            val cleanHeadline = headline.trim()
            val cleanOcc = occupancySummary.trim()
            val cleanRev = revenueSummary.trim()
            val cleanHk = housekeepingSummary.trim()
            if (cleanHeadline.isEmpty() || (cleanOcc.isEmpty() && cleanRev.isEmpty() && cleanHk.isEmpty())) {
                return null
            }
            return DailyExecutiveBriefing(
                forDate = forDate.trim(),
                headline = cleanHeadline,
                occupancySummary = cleanOcc,
                revenueSummary = cleanRev,
                housekeepingSummary = cleanHk,
                priorityAction = priorityAction.trim(),
                alertLevel = normalizeAlertLevel(alertLevel),
                modelUsed = modelUsed?.trim().orEmpty().ifBlank { PRIMARY_MODEL },
                generatedAtMs = generatedAtMs
            )
        }

        fun fromJsonString(raw: String?): DailyExecutiveBriefing? {
            if (raw.isNullOrBlank()) return null
            return runCatching {
                val o = JSONObject(raw)
                buildValidated(
                    forDate = o.optString("forDate", ""),
                    headline = o.optString("headline", ""),
                    occupancySummary = o.optString("occupancySummary", ""),
                    revenueSummary = o.optString("revenueSummary", ""),
                    housekeepingSummary = o.optString("housekeepingSummary", ""),
                    priorityAction = o.optString("priorityAction", ""),
                    alertLevel = o.optString("alertLevel", "normal"),
                    modelUsed = o.optString("modelUsed", PRIMARY_MODEL),
                    generatedAtMs = o.optLong("generatedAtMs", System.currentTimeMillis())
                )
            }.getOrNull()
        }
    }
}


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

    private val dailyBriefingSchema = Schema.obj(
        properties = mapOf(
            "headline" to Schema.string(description = "One crisp executive headline summarizing today's hotel pulse (6 to 12 words)"),
            "occupancySummary" to Schema.string(description = "2 concise natural-language sentences covering current occupancy %, occupied/available rooms, arrivals, and departures"),
            "revenueSummary" to Schema.string(description = "2 concise natural-language sentences covering paid revenue, open folios, Avg BAR, and RevPAR in INR (₹)"),
            "housekeepingSummary" to Schema.string(description = "2 concise natural-language sentences highlighting pending/urgent housekeeping turnovers, room numbers, and open maintenance alerts"),
            "priorityAction" to Schema.string(description = "Single highest-impact action for the team right now (1 short sentence)"),
            "alertLevel" to Schema.enumeration(
                listOf("normal", "attention", "urgent"),
                description = "Overall operational urgency based strictly on live alerts"
            )
        )
    )

    private val pricingMoveSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Concise pricing rule title, 3 to 6 words"),
            "roomType" to Schema.string(description = "Exact room type from live inventory"),
            "dateWindow" to Schema.string(description = "Target date window e.g. Next 5 Days or Fri-Sun"),
            "currentRateInr" to Schema.double(description = "Current nightly rate in INR"),
            "suggestedRateInr" to Schema.double(description = "Recommended nightly rate in INR rounded to nearest 50"),
            "projectedUpliftInr" to Schema.double(description = "Estimated total incremental revenue uplift in INR"),
            "confidencePct" to Schema.integer(description = "Confidence score from 50 to 96"),
            "rationale" to Schema.string(description = "1 to 2 sentences explaining demand drivers and elasticity")
        )
    )

    private val marketIntelSchema = Schema.obj(
        properties = mapOf(
            "marketRegime" to Schema.enumeration(
                listOf("surging", "compressed", "balanced", "soft"),
                description = "Overall short-term city demand regime"
            ),
            "executiveSummary" to Schema.string(description = "2 to 3 sharp sentences summarizing demand, rate positioning, and revenue priority in INR"),
            "mpiIndex" to Schema.integer(description = "Estimated Market Penetration Index vs comp-set, 70 to 135 (100 = fair share)"),
            "ariIndex" to Schema.integer(description = "Estimated Average Rate Index vs comp-set, 70 to 135 (100 = parity)"),
            "rgiIndex" to Schema.integer(description = "Estimated RevPAR Generation Index vs comp-set, 70 to 140 (100 = parity)"),
            "adrGapPct" to Schema.integer(description = "Percentage gap of our BAR vs comp-set avg; negative means underpriced"),
            "recommendedMinStay" to Schema.integer(description = "Recommended minimum length of stay (1 to 3 nights)"),
            "directShareTargetPct" to Schema.integer(description = "Target direct booking share percentage (30 to 75)"),
            "forecastDays" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "dayLabel" to Schema.string(description = "Short label like Mon 12 or D1"),
                        "isoDate" to Schema.string(description = "YYYY-MM-DD date string"),
                        "occupancyPct" to Schema.integer(description = "Projected occupancy percentage 25 to 99"),
                        "forecastAdrInr" to Schema.double(description = "Projected ADR in INR"),
                        "revParInr" to Schema.double(description = "Projected RevPAR in INR"),
                        "demandLevel" to Schema.enumeration(listOf("extreme", "high", "moderate", "low")),
                        "driverNote" to Schema.string(description = "Brief 3 to 7 word demand driver note")
                    )
                ),
                description = "Daily demand forecast points covering the requested horizon (7 to 14 points max)"
            ),
            "compSet" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "hotelName" to Schema.string(description = "Realistic nearby peer hotel name in the city"),
                        "tier" to Schema.string(description = "Tier e.g. Heritage Luxury, Upper Upscale, Boutique"),
                        "avgRateInr" to Schema.double(description = "Estimated peer nightly BAR in INR"),
                        "occupancyPct" to Schema.integer(description = "Estimated peer occupancy percentage"),
                        "rating" to Schema.double(description = "Estimated guest rating between 3.8 and 4.9"),
                        "distanceKm" to Schema.double(description = "Approximate distance from property in km"),
                        "positioningNote" to Schema.string(description = "Short 4 to 8 word competitive positioning note")
                    )
                ),
                description = "4 realistic peer comp-set hotels for benchmarking"
            ),
            "audienceSegments" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "segmentName" to Schema.string(description = "Guest segment name e.g. Heritage Leisure Couples"),
                        "sharePct" to Schema.integer(description = "Expected share percentage"),
                        "avgLeadDays" to Schema.integer(description = "Average booking lead time in days"),
                        "willingnessToPay" to Schema.enumeration(listOf("High", "Medium-High", "Medium", "Value")),
                        "bookingChannel" to Schema.string(description = "Primary channel e.g. Direct Web, OTA, Corporate"),
                        "recommendedOffer" to Schema.string(description = "Actionable package or rate strategy in 6 to 12 words")
                    )
                ),
                description = "4 actionable hospitality demand segments"
            ),
            "generatedEvents" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "title" to Schema.string(description = "Plausible upcoming city demand event or seasonal driver"),
                        "category" to Schema.enumeration(listOf("Festival", "Conference", "Corporate", "Culture", "Sports")),
                        "venue" to Schema.string(description = "Realistic venue or district in the city"),
                        "daysOut" to Schema.integer(description = "Days from today until start (1 to 30)"),
                        "durationDays" to Schema.integer(description = "Duration in days (1 to 5)"),
                        "demandLevel" to Schema.enumeration(listOf("extreme", "high", "moderate", "low")),
                        "impactScore" to Schema.integer(description = "Impact score 45 to 96"),
                        "avgOccupancyPct" to Schema.integer(description = "Projected city occupancy 55 to 97"),
                        "marketGapPct" to Schema.integer(description = "Estimated rate gap percentage"),
                        "upliftPotentialInr" to Schema.double(description = "Potential revenue uplift in INR"),
                        "distanceKm" to Schema.double(description = "Approximate distance in km")
                    )
                ),
                description = "3 high-signal upcoming city demand drivers"
            ),
            "pricingMoves" to Schema.array(
                items = pricingMoveSchema,
                description = "3 concrete room-type rate recommendations"
            ),
            "actionChecklist" to Schema.array(
                items = Schema.string(description = "One concrete, time-bound revenue action"),
                description = "4 prioritized execution steps for the GM and revenue desk"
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

    private fun createMarketIntelModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = marketIntelSchema
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = content {
                text(
                    "You are a senior Hospitality Revenue Director and Market Intelligence analyst for boutique heritage hotels in India. " +
                        "Output realistic, internally consistent structured market intelligence in JSON using INR (₹). " +
                        "Respect the exact room types and current rates in the snapshot."
                )
            }
        )

    private fun createEventPricingModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = pricingMoveSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = content {
                text("You are an Indian hospitality yield management expert. Return a single disciplined JSON pricing move grounded in the property's live rates.")
            }
        )

    private val primaryInsightsModel by lazy {
        createInsightsModel(PRIMARY_MODEL, ThinkingLevel.LOW)
    }

    private val fallbackInsightsModel by lazy {
        createInsightsModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL)
    }

    private val primaryMarketIntelModel by lazy {
        createMarketIntelModel(PRIMARY_MODEL, ThinkingLevel.LOW)
    }

    private val fallbackMarketIntelModel by lazy {
        createMarketIntelModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL)
    }

    private val primaryEventPricingModel by lazy {
        createEventPricingModel(PRIMARY_MODEL, ThinkingLevel.LOW)
    }

    private val fallbackEventPricingModel by lazy {
        createEventPricingModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL)
    }

    private val mappingAuditSchema = Schema.obj(
        properties = mapOf(
            "audits" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "mappingId" to Schema.string(description = "Exact mapping id from prompt"),
                        "confidencePct" to Schema.integer(description = "Match confidence 40 to 99"),
                        "capacityMatch" to Schema.boolean(description = "Whether capacity and bedding safely align"),
                        "status" to Schema.enumeration(listOf("Approved", "Pending", "Conflict")),
                        "aiNote" to Schema.string(description = "Short 6 to 14 word rationale flagging risks or confirming alignment")
                    )
                ),
                description = "Audited room mapping verdicts"
            )
        )
    )

    private val opsCommandSchema = Schema.obj(
        properties = mapOf(
            "detectedLanguage" to Schema.string(description = "Detected language e.g. English, Hindi, Gujarati, Hinglish"),
            "actionType" to Schema.enumeration(
                listOf("RATE_ADJUST", "STOP_SELL", "OPEN_SELL", "UNDO_RATE", "DIAGNOSE_CHANNEL", "PROFIT_REPORT", "ARRIVALS_REPORT", "RECONCILE", "INFO"),
                description = "Validated backend tool type to invoke"
            ),
            "title" to Schema.string(description = "Short crisp preview headline, 3 to 6 words"),
            "summary" to Schema.string(description = "Clear explanation of what will happen, in English plus concise user-language cue if non-English"),
            "roomType" to Schema.string(description = "Room type from hotel inventory, or 'All'"),
            "dayOffset" to Schema.integer(description = "Starting day offset from today (0=today, 1=tomorrow, up to 6)"),
            "daysCount" to Schema.integer(description = "Number of days to affect (1 to 7)"),
            "rateDeltaPct" to Schema.double(description = "Percent rate adjustment e.g. 10.0 or -10.0 for RATE_ADJUST"),
            "targetChannelName" to Schema.string(description = "Target OTA channel name if relevant e.g. Agoda, Booking.com, MakeMyTrip")
        )
    )

    private fun createJsonModel(modelName: String, level: ThinkingLevel, schema: Schema, maxTokens: Int, instruction: String): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
                maxOutputTokens = maxTokens
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = content { text(instruction) }
        )

    private val primaryMappingAuditModel by lazy {
        createJsonModel(
            PRIMARY_MODEL, ThinkingLevel.LOW, mappingAuditSchema, 4096,
            "You are a hotel distribution mapping validator. Audit internal vs OTA room names for bedding, capacity, and meal-plan mismatches. Flag ambiguous pairs as Conflict or Pending."
        )
    }

    private val fallbackMappingAuditModel by lazy {
        createJsonModel(
            FALLBACK_MODEL, ThinkingLevel.MINIMAL, mappingAuditSchema, 4096,
            "You are a hotel distribution mapping validator. Audit internal vs OTA room names for bedding, capacity, and meal-plan mismatches. Flag ambiguous pairs as Conflict or Pending."
        )
    }

    private val primaryOpsCommandModel by lazy {
        createJsonModel(
            PRIMARY_MODEL, ThinkingLevel.LOW, opsCommandSchema, 4096,
            "You are the multilingual AI Hotel Operations Command Interpreter supporting English, Hindi, Gujarati, and mixed commands. Translate user intent into ONE validated tool call JSON using exact room types and channel names."
        )
    }

    private val fallbackOpsCommandModel by lazy {
        createJsonModel(
            FALLBACK_MODEL, ThinkingLevel.MINIMAL, opsCommandSchema, 4096,
            "You are the multilingual AI Hotel Operations Command Interpreter supporting English, Hindi, Gujarati, and mixed commands. Translate user intent into ONE validated tool call JSON using exact room types and channel names."
        )
    }

    private val primaryDailyBriefingModel by lazy {
        createJsonModel(
            PRIMARY_MODEL, ThinkingLevel.LOW, dailyBriefingSchema, 4096,
            "You are an executive hospitality operations analyst writing a crisp daily morning briefing for a hotel GM and front desk. " +
                "Use clear, warm, natural language with exact figures (₹), percentages, and room numbers strictly from the live snapshot. " +
                "Never invent rooms, guests, revenue, or alerts missing from the snapshot."
        )
    }

    private val fallbackDailyBriefingModel by lazy {
        createJsonModel(
            FALLBACK_MODEL, ThinkingLevel.MINIMAL, dailyBriefingSchema, 4096,
            "You are an executive hospitality operations analyst writing a crisp daily morning briefing for a hotel GM and front desk. " +
                "Use clear, warm, natural language with exact figures (₹), percentages, and room numbers strictly from the live snapshot. " +
                "Never invent rooms, guests, revenue, or alerts missing from the snapshot."
        )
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
        val cleanPrompt = userPrompt.trim()
        require(cleanPrompt.isNotEmpty()) { "Prompt cannot be empty." }

        val primary = createChatModel(PRIMARY_MODEL, ThinkingLevel.LOW, systemPrompt)
        val fallback = createChatModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, systemPrompt)

        // Gemini Chat API requires history to start with a "user" turn and alternate cleanly.
        val normalized = mutableListOf<ChatMessageEntity>()
        history.takeLast(14).forEach { msg ->
            if (msg.text.isBlank()) return@forEach
            val role = if (msg.role == "user") "user" else "model"
            if (normalized.isEmpty() && role != "user") return@forEach
            if (normalized.isNotEmpty() && normalized.last().role == role) {
                val prev = normalized.removeAt(normalized.lastIndex)
                normalized.add(prev.copy(text = "${prev.text}\n\n${msg.text}"))
            } else {
                normalized.add(msg.copy(role = role))
            }
        }
        // Also drop trailing unmatched "user" turn because userPrompt is about to be sent as the next user turn.
        if (normalized.isNotEmpty() && normalized.last().role == "user") {
            normalized.removeAt(normalized.lastIndex)
        }

        val formattedHistory: List<Content> = normalized.map { msg ->
            content(role = msg.role) {
                text(msg.text)
            }
        }

        return runWithFallback(primary, fallback) { model ->
            val chat = model.startChat(history = formattedHistory)
            val accumulated = StringBuilder()
            chat.sendMessageStream(cleanPrompt).collect { chunk ->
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

    suspend fun generateDailyExecutiveBriefing(
        contextSnapshot: String,
        forDate: String
    ): DailyExecutiveBriefing {
        val prompt = """
            Write today's ($forDate) automated natural-language executive briefing summarizing:
            1) Hotel occupancy, available vs occupied rooms, and today's arrivals/departures.
            2) Collected revenue, open folio balances, Avg BAR, and RevPAR in INR (₹).
            3) Housekeeping turnover alerts (specific pending/urgent room numbers) and any open maintenance issues.

            Keep each section crisp, natural, and immediately actionable for the front desk and general manager.
            Base every number strictly on the LIVE SNAPSHOT below.

            LIVE SNAPSHOT:
            $contextSnapshot
        """.trimIndent()

        var usedModel = PRIMARY_MODEL
        val jsonText = runWithFallback(primaryDailyBriefingModel, fallbackDailyBriefingModel) { model ->
            usedModel = if (model === fallbackDailyBriefingModel) FALLBACK_MODEL else PRIMARY_MODEL
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        if (jsonText.isBlank()) {
            throw IllegalStateException("Gemini returned an empty daily briefing response.")
        }

        val o = JSONObject(jsonText)
        val alertLevel = o.optString("alertLevel", "normal").lowercase().let {
            if (it in setOf("normal", "attention", "urgent")) it else "normal"
        }
        return DailyExecutiveBriefing(
            forDate = forDate,
            headline = o.optString("headline", "Daily Operations Briefing").trim(),
            occupancySummary = o.optString("occupancySummary", "").trim(),
            revenueSummary = o.optString("revenueSummary", "").trim(),
            housekeepingSummary = o.optString("housekeepingSummary", "").trim(),
            priorityAction = o.optString("priorityAction", "").trim(),
            alertLevel = alertLevel,
            modelUsed = usedModel,
            generatedAtMs = System.currentTimeMillis()
        )
    }

    suspend fun generateMarketIntelligence(
        contextSnapshot: String,
        city: String,
        horizonDays: Int,
        scenarioNote: String,
        baseAdr: Double,
        roomTypes: List<String>
    ): MarketIntelReport {
        val safeHorizon = horizonDays.coerceIn(7, 30)
        val chartPoints = if (safeHorizon <= 7) 7 else if (safeHorizon <= 14) 10 else 12
        val scenarioLine = scenarioNote.trim().ifBlank { "Baseline operating outlook with upcoming local events and weekend compression." }
        val roomTypeLine = roomTypes.distinct().joinToString(", ").ifBlank { "Heritage King, Deluxe Suite" }
        val today = java.time.LocalDate.now()

        val prompt = """
            Generate a comprehensive Market Intelligence & Revenue Strategy JSON report for the next $safeHorizon days.
            City: $city
            Today's Date: $today
            Available Room Types: $roomTypeLine
            Current Property Average BAR: ₹${baseAdr.toInt()}
            Active Scenario Focus: $scenarioLine

            Requirements:
            - Produce exactly $chartPoints forecastDays entries evenly spanning the next $safeHorizon days starting from $today (realistic weekday vs weekend curves and event spikes).
            - Ensure revParInr approximately equals forecastAdrInr * occupancyPct / 100.
            - Include 4 realistic nearby comp-set peer hotels in $city inside compSet with plausible INR BARs relative to ₹${baseAdr.toInt()}.
            - Include 4 distinct audienceSegments whose sharePct sum roughly to 100.
            - Include 3 high-signal generatedEvents (upcoming plausible demand drivers in $city over the next $safeHorizon days, avoiding exact duplicates of already tracked events).
            - Include 3 actionable pricingMoves using ONLY room types from: $roomTypeLine. Round suggestedRateInr to the nearest ₹50.
            - Include 4 crisp, time-bound actionChecklist items referencing INR amounts or channel actions.

            LIVE HOTEL SNAPSHOT:
            $contextSnapshot
        """.trimIndent()

        val jsonText = runWithFallback(primaryMarketIntelModel, fallbackMarketIntelModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        if (jsonText.isBlank()) {
            throw IllegalStateException("Gemini returned an empty market intelligence response.")
        }

        val rawRoot = JSONObject(jsonText)
        rawRoot.put("horizonDays", safeHorizon)
        rawRoot.put("scenarioNote", scenarioNote.trim())
        rawRoot.put("generatedAtEpochMs", System.currentTimeMillis())

        return MarketIntelReport.fromJsonString(rawRoot.toString())
            ?: throw IllegalStateException("Could not parse structured market intelligence report from Gemini.")
    }

    suspend fun generatePricingRuleForEvent(
        event: CityEventEntity,
        baseAdr: Double,
        roomTypes: List<String>,
        contextSnapshot: String
    ): GeneratedPricingMove {
        val roomTypeLine = roomTypes.distinct().joinToString(", ").ifBlank { "Heritage King, Deluxe Suite" }
        val prompt = """
            Generate a single disciplined dynamic pricing rule JSON for this tracked city event.
            Event: ${event.title} (${event.category})
            Venue: ${event.venue} (${event.distanceKm} km away)
            Dates: ${event.startDate} to ${event.endDate} (starts in ${event.daysOut} days)
            Demand Level: ${event.demandLevel} | Impact Score: ${event.impactScore}/100 | Market Occ: ${event.avgOccupancyPct}% | Rate Gap: +${event.marketGapPct}%
            Estimated Event Uplift Potential: ₹${event.upliftPotentialInr.toInt()}
            Current Average BAR: ₹${baseAdr.toInt()}
            Available Room Types (pick ONE exact name): $roomTypeLine

            Round suggestedRateInr to the nearest ₹50. Ground projectedUpliftInr and rationale strictly in live capacity and demand elasticity.

            LIVE HOTEL SNAPSHOT:
            $contextSnapshot
        """.trimIndent()

        val jsonText = runWithFallback(primaryEventPricingModel, fallbackEventPricingModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        if (jsonText.isBlank()) {
            throw IllegalStateException("Gemini returned an empty pricing recommendation.")
        }

        val o = JSONObject(jsonText)
        val fallbackType = roomTypes.firstOrNull() ?: "Heritage King"
        val suggested = ((o.optDouble("suggestedRateInr", baseAdr * 1.15) / 50.0).toInt() * 50.0).coerceAtLeast(1000.0)
        return GeneratedPricingMove(
            title = o.optString("title", "AI Rate · ${event.title.take(22)}"),
            roomType = o.optString("roomType", fallbackType).ifBlank { fallbackType },
            dateWindow = o.optString("dateWindow", "${event.startDate} – ${event.endDate}"),
            currentRateInr = o.optDouble("currentRateInr", baseAdr).coerceAtLeast(500.0),
            suggestedRateInr = suggested,
            projectedUpliftInr = o.optDouble("projectedUpliftInr", event.upliftPotentialInr * 0.35).coerceAtLeast(0.0),
            confidencePct = o.optInt("confidencePct", event.impactScore.coerceIn(55, 95)).coerceIn(45, 98),
            rationale = o.optString("rationale", "Generated from ${event.title} (${event.demandLevel} demand).")
        )
    }

    suspend fun streamMarketAnalystReply(
        systemPrompt: String,
        question: String,
        onDelta: (String) -> Unit
    ): String {
        val cleanQuestion = question.trim()
        require(cleanQuestion.isNotEmpty()) { "Question cannot be empty." }

        val primary = createChatModel(PRIMARY_MODEL, ThinkingLevel.LOW, systemPrompt)
        val fallback = createChatModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, systemPrompt)

        return runWithFallback(primary, fallback) { model ->
            val accumulated = StringBuilder()
            model.generateContentStream(cleanQuestion).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    onDelta(accumulated.toString())
                }
            }
            accumulated.toString().trim()
        }
    }

    suspend fun auditOtaRoomMappings(
        mappings: List<RoomMappingEntry>,
        internalRoomTypes: List<String>
    ): Map<String, RoomMappingEntry> {
        val listing = mappings.joinToString("\n") { m ->
            "- id=${m.id} | channel=${m.channelName} | internal='${m.internalRoomType}' | external='${m.externalRoomName}' | ratePlan='${m.ratePlan}' | currentStatus=${m.status}"
        }
        val prompt = """
            Audit these OTA room mappings for a boutique heritage hotel.
            Valid internal room types: ${internalRoomTypes.joinToString(", ")}

            Mappings to inspect:
            $listing

            Return one verdict per mappingId in audits. Flag meal-plan or naming/capacity mismatches as Conflict.
        """.trimIndent()

        val jsonText = runWithFallback(primaryMappingAuditModel, fallbackMappingAuditModel) { model ->
            val buf = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buf.append(chunk.text.orEmpty())
            }
            buf.toString()
        }

        if (jsonText.isBlank()) throw IllegalStateException("Gemini returned an empty mapping audit.")
        val arr = JSONObject(jsonText).optJSONArray("audits") ?: return emptyMap()
        val byId = mappings.associateBy { it.id }
        val result = mutableMapOf<String, RoomMappingEntry>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val id = o.optString("mappingId")
            val original = byId[id] ?: continue
            result[id] = original.copy(
                confidencePct = o.optInt("confidencePct", original.confidencePct).coerceIn(40, 99),
                capacityMatch = o.optBoolean("capacityMatch", original.capacityMatch),
                status = o.optString("status", original.status).ifBlank { original.status },
                aiNote = o.optString("aiNote", original.aiNote)
            )
        }
        return result
    }

    suspend fun diagnoseChannelHealth(
        connector: OtaChannelConnector,
        recentEvents: List<SyncQueueEvent>,
        onDelta: (String) -> Unit
    ): String {
        val eventLines = recentEvents.take(5).joinToString("\n") {
            "- [${it.status}] ${it.eventType} v${it.version} (attempts=${it.attempts}): ${it.summary} ${it.errorCategory} ${it.diagnosticNote}"
        }.ifBlank { "No recent error events." }

        val systemPrompt = "You are a principal OTA Channel Manager Site Reliability Engineer. Diagnose connector failures crisply with Root Cause, Automated Recovery, and Next Hotel Action in 3 short bullet points."
        val prompt = """
            Inspect connector: ${connector.name} (${connector.category})
            Health: ${connector.health.label} | Latency: ${connector.latencyMs}ms | Queue Depth: ${connector.queueDepth}
            Note: ${connector.diagnosticNote.ifBlank { "None" }}
            Recent Events:
            $eventLines
        """.trimIndent()

        val primary = createChatModel(PRIMARY_MODEL, ThinkingLevel.LOW, systemPrompt)
        val fallback = createChatModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, systemPrompt)
        return runWithFallback(primary, fallback) { model ->
            val buf = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val d = chunk.text
                if (!d.isNullOrEmpty()) {
                    buf.append(d)
                    onDelta(buf.toString())
                }
            }
            buf.toString().trim()
        }
    }

    suspend fun interpretMultilingualOpsCommand(
        commandText: String,
        roomTypes: List<String>,
        channelNames: List<String>,
        contextSnapshot: String
    ): OpsCommandPreview {
        val prompt = """
            Interpret this hotel owner command (may be English, Hindi, Gujarati, or mixed) into ONE validated tool call JSON:
            "$commandText"

            Valid room types: ${roomTypes.joinToString(", ")} (or "All")
            Valid channel names: ${channelNames.joinToString(", ")}
            Rules:
            - "Increase weekend prices by 10%" -> RATE_ADJUST, dayOffset=4, daysCount=2, rateDeltaPct=10
            - "Close deluxe rooms tomorrow" -> STOP_SELL, dayOffset=1, daysCount=1, matching roomType
            - "Open / reopen rooms" -> OPEN_SELL
            - "Undo last rate change" -> UNDO_RATE
            - "Why is Agoda not updating?" -> DIAGNOSE_CHANNEL, targetChannelName="Agoda"
            - "Which OTA made the most profit?" -> PROFIT_REPORT
            - "Show tomorrow's arrivals" -> ARRIVALS_REPORT
            - "Find missing OTA payments / reconcile" -> RECONCILE

            Snapshot:
            $contextSnapshot
        """.trimIndent()

        val jsonText = runWithFallback(primaryOpsCommandModel, fallbackOpsCommandModel) { model ->
            val buf = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buf.append(chunk.text.orEmpty())
            }
            buf.toString()
        }

        if (jsonText.isBlank()) throw IllegalStateException("Gemini returned an empty command interpretation.")
        val o = JSONObject(jsonText)
        return OpsCommandPreview(
            originalCommand = commandText,
            detectedLanguage = o.optString("detectedLanguage", "English"),
            actionType = o.optString("actionType", "INFO"),
            title = o.optString("title", "AI Action Preview"),
            summary = o.optString("summary", ""),
            roomType = o.optString("roomType", "All").ifBlank { "All" },
            dayOffset = o.optInt("dayOffset", 0).coerceIn(0, 6),
            daysCount = o.optInt("daysCount", 1).coerceIn(1, 7),
            rateDeltaPct = o.optDouble("rateDeltaPct", 0.0).coerceIn(-40.0, 50.0),
            targetChannelName = o.optString("targetChannelName", ""),
            requiresConfirmation = true
        )
    }
}
