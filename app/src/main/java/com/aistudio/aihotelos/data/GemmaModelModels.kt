package com.aistudio.aihotelos.data

import org.json.JSONObject

/**
 * Execution backend mode for the AI Hotel Manager chat workspace.
 */
enum class AiEngineMode(val displayLabel: String, val shortLabel: String) {
    AUTO_HYBRID("Auto Hybrid (Local + Cloud)", "Hybrid"),
    GEMMA_LOCAL("Gemma 3 270M (On-Device)", "Gemma 270M"),
    CLOUD_GEMINI("Cloud Gemini (Firebase AI)", "Cloud AI")
}

/**
 * Persisted metadata describing an imported user-supplied Gemma 3 270M model file
 * stored inside app-private `filesDir/models/` (zero broad storage permissions).
 */
data class GemmaModelMeta(
    val fileName: String,
    val absolutePath: String,
    val sizeBytes: Long,
    val sha256Prefix: String,
    val importedAt: Long,
    val formatLabel: String,
    val recommendedVariant: String = "gemma-3-270m-it",
    val huggingFaceRepo: String = "google/gemma-3-270m"
) {
    val sizeMb: Double get() = sizeBytes / (1024.0 * 1024.0)

    fun toJsonString(): String = JSONObject().apply {
        put("fileName", fileName)
        put("absolutePath", absolutePath)
        put("sizeBytes", sizeBytes)
        put("sha256Prefix", sha256Prefix)
        put("importedAt", importedAt)
        put("formatLabel", formatLabel)
        put("recommendedVariant", recommendedVariant)
        put("huggingFaceRepo", huggingFaceRepo)
    }.toString()

    companion object {
        const val HUGGING_FACE_URL = "https://huggingface.co/google/gemma-3-270m"
        const val MIN_VALID_MODEL_BYTES = 10L * 1024L * 1024L // 10 MB sanity guard against error HTML downloads
        val SUPPORTED_EXTENSIONS = setOf("litertlm", "task")

        fun fromJsonString(raw: String?): GemmaModelMeta? {
            if (raw.isNullOrBlank()) return null
            return runCatching {
                val o = JSONObject(raw)
                val path = o.optString("absolutePath")
                val name = o.optString("fileName")
                if (path.isBlank() || name.isBlank()) return null
                GemmaModelMeta(
                    fileName = name,
                    absolutePath = path,
                    sizeBytes = o.optLong("sizeBytes", 0L),
                    sha256Prefix = o.optString("sha256Prefix", ""),
                    importedAt = o.optLong("importedAt", 0L),
                    formatLabel = o.optString("formatLabel", "LiteRT-LM"),
                    recommendedVariant = o.optString("recommendedVariant", "gemma-3-270m-it"),
                    huggingFaceRepo = o.optString("huggingFaceRepo", "google/gemma-3-270m")
                )
            }.getOrNull()
        }
    }
}

/**
 * Runtime lifecycle state for the on-device Gemma 3 270M engine.
 */
sealed interface GemmaLoadState {
    data object NotInstalled : GemmaLoadState
    data class Importing(val progressLabel: String, val progressFraction: Float? = null) : GemmaLoadState
    data class Initializing(val fileName: String) : GemmaLoadState
    data class Ready(val meta: GemmaModelMeta, val backendLabel: String) : GemmaLoadState
    data class Error(val message: String, val meta: GemmaModelMeta? = null) : GemmaLoadState
}

/**
 * Structured hotel operations intent parsed from natural language or Gemma 3 270M output.
 * Mutating intents MUST ALWAYS go through preview confirmation + RBAC + Room transactions.
 */
sealed class LocalOpsActionProposal(
    val isMutation: Boolean,
    val actionLabel: String
) {
    // --- Read-only instant operations (safe for zero-latency execution) ---
    data object Help : LocalOpsActionProposal(false, "Operations Guide")
    data object QueryBriefing : LocalOpsActionProposal(false, "Executive Briefing")
    data object QueryRevenue : LocalOpsActionProposal(false, "Revenue & GST Summary")
    data object QueryArrivals : LocalOpsActionProposal(false, "Today's Arrivals")
    data object QueryDepartures : LocalOpsActionProposal(false, "Today's Departures")
    data object QueryHousekeeping : LocalOpsActionProposal(false, "Housekeeping Queue")
    data object QueryMaintenance : LocalOpsActionProposal(false, "Maintenance Tickets")
    data object QueryRooms : LocalOpsActionProposal(false, "Room Inventory")
    data object QueryOtaHealth : LocalOpsActionProposal(false, "OTA Channel Health")
    data object QueryInsights : LocalOpsActionProposal(false, "Active AI Insights")

    // --- Mutating operations (ALWAYS require explicit confirmation + RBAC) ---
    data class BookRoom(
        val guestName: String,
        val roomNumber: String,
        val checkInIso: String,
        val checkOutIso: String
    ) : LocalOpsActionProposal(true, "Create Reservation")

    data class CheckInRoom(
        val roomNumber: String
    ) : LocalOpsActionProposal(true, "Guest Check-In")

    data class CheckOutRoom(
        val roomNumber: String
    ) : LocalOpsActionProposal(true, "Guest Check-Out")

    data class MarkRoomClean(
        val roomNumber: String
    ) : LocalOpsActionProposal(true, "Mark Room Clean")

    data class CreateHousekeepingTask(
        val roomNumber: String,
        val taskType: String,
        val priority: String,
        val notes: String
    ) : LocalOpsActionProposal(true, "Assign Housekeeping Task")

    data class CreateMaintenanceTicket(
        val roomNumber: String,
        val issue: String,
        val priority: String,
        val holdRoom: Boolean
    ) : LocalOpsActionProposal(true, "Open Maintenance Ticket")

    data class ShiftRoomRates(
        val pctChange: Float
    ) : LocalOpsActionProposal(true, "Bulk Rate Adjustment")

    data object None : LocalOpsActionProposal(false, "Conversational")
}

/**
 * UI-ready confirmation card shown in AI Manager before executing any mutating operation.
 */
data class PendingLocalOpsProposal(
    val id: String,
    val proposal: LocalOpsActionProposal,
    val title: String,
    val details: String,
    val impactLine: String,
    val requiredRoles: Set<StaffRole>,
    val requiredRoleSummary: String,
    val sourceBadge: String
)
