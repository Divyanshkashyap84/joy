package com.aistudio.aihotelos.data

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Data models & JSON persistence codec for the WhatsApp Business Integration Hub.
 *
 * Security note: Meta Cloud API access tokens and app secrets are intentionally NEVER
 * stored on the Android device. They belong exclusively on the backend webhook server.
 */
data class WhatsAppAuthorizedContact(
    val id: String = UUID.randomUUID().toString(),
    val label: String,
    val phoneE164Digits: String,
    val role: StaffRole,
    val receiveBriefings: Boolean = true,
    val active: Boolean = true
)

data class WhatsAppConfig(
    val businessDisplayName: String = "Horizon Grand Heritage Hotel",
    val businessPhoneDigits: String = "",
    val phoneNumberId: String = "",
    val wabaId: String = "",
    val webhookEndpointUrl: String = "",
    val guestAutoReplyEnabled: Boolean = true,
    val notifyNewBooking: Boolean = true,
    val notifyCheckInOut: Boolean = true,
    val notifyOtaAlerts: Boolean = true,
    val notifyDailyBriefing: Boolean = true,
    val briefingTimeLabel: String = "08:30",
    val authorizedContacts: List<WhatsAppAuthorizedContact> = emptyList()
) {
    /** True only when core Meta Business identifiers are entered (still requires external webhook server). */
    val hasMetaIdentifiers: Boolean
        get() = phoneNumberId.isNotBlank() && wabaId.isNotBlank() && webhookEndpointUrl.startsWith("https://")
}

data class WhatsAppChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val direction: String,          // inbound | outbound
    val senderPhone: String,
    val senderLabel: String,
    val channelMode: String,        // owner | guest
    val text: String,
    val timestampMs: Long = System.currentTimeMillis(),
    val actionTag: String = "",
    val deliveryStatus: String = "Sandbox" // Sandbox | Launched | Logged | Denied
)

data class WhatsAppHubState(
    val config: WhatsAppConfig = WhatsAppConfig(),
    val messages: List<WhatsAppChatMessage> = emptyList(),
    val lastUpdatedMs: Long = System.currentTimeMillis()
) {
    fun toJsonString(): String {
        val root = JSONObject()
        root.put("lastUpdatedMs", lastUpdatedMs)

        val cfg = JSONObject().apply {
            put("businessDisplayName", config.businessDisplayName)
            put("businessPhoneDigits", config.businessPhoneDigits)
            put("phoneNumberId", config.phoneNumberId)
            put("wabaId", config.wabaId)
            put("webhookEndpointUrl", config.webhookEndpointUrl)
            put("guestAutoReplyEnabled", config.guestAutoReplyEnabled)
            put("notifyNewBooking", config.notifyNewBooking)
            put("notifyCheckInOut", config.notifyCheckInOut)
            put("notifyOtaAlerts", config.notifyOtaAlerts)
            put("notifyDailyBriefing", config.notifyDailyBriefing)
            put("briefingTimeLabel", config.briefingTimeLabel)
            put("authorizedContacts", JSONArray().apply {
                config.authorizedContacts.forEach { c ->
                    put(
                        JSONObject().apply {
                            put("id", c.id)
                            put("label", c.label)
                            put("phoneE164Digits", c.phoneE164Digits)
                            put("role", c.role.name)
                            put("receiveBriefings", c.receiveBriefings)
                            put("active", c.active)
                        }
                    )
                }
            })
        }
        root.put("config", cfg)

        root.put("messages", JSONArray().apply {
            messages.takeLast(120).forEach { m ->
                put(
                    JSONObject().apply {
                        put("id", m.id)
                        put("direction", m.direction)
                        put("senderPhone", m.senderPhone)
                        put("senderLabel", m.senderLabel)
                        put("channelMode", m.channelMode)
                        put("text", m.text)
                        put("timestampMs", m.timestampMs)
                        put("actionTag", m.actionTag)
                        put("deliveryStatus", m.deliveryStatus)
                    }
                )
            }
        })
        return root.toString()
    }

    companion object {
        fun createDefaultState(): WhatsAppHubState {
            val now = System.currentTimeMillis()
            val welcome = WhatsAppChatMessage(
                direction = "outbound",
                senderPhone = "",
                senderLabel = "Hotel AI OS Bot",
                channelMode = "owner",
                text = buildString {
                    appendLine("WhatsApp Hub Ready (Sandbox + Live wa.me Launch)")
                    appendLine()
                    appendLine("• Owner/Staff numbers can query: status, revenue, arrivals, departures, housekeeping, maintenance, ota, insights, or type any natural question.")
                    appendLine("• Authorized ops commands: book <Guest Name> <RoomNo> <YYYY-MM-DD> <YYYY-MM-DD>, clean <RoomNo>, ticket <RoomNo> <Issue>")
                    appendLine("• Guest numbers stay privacy-isolated: availability, menu, wifi <RoomNo>, request <RoomNo> <Need>, book <Name> <RoomNo> <CheckIn> <CheckOut>")
                    appendLine()
                    append("Note: Automated 24/7 inbound Meta webhooks require a backend server + Meta Business credentials. Outbound 'Open in WhatsApp' works immediately.")
                },
                timestampMs = now,
                actionTag = "SYSTEM",
                deliveryStatus = "Sandbox"
            )
            return WhatsAppHubState(
                config = WhatsAppConfig(
                    authorizedContacts = listOf(
                        WhatsAppAuthorizedContact(
                            id = "wa-owner-default",
                            label = "Property Owner (Update #)",
                            phoneE164Digits = "",
                            role = StaffRole.HOTEL_OWNER,
                            receiveBriefings = true,
                            active = false
                        )
                    )
                ),
                messages = listOf(welcome),
                lastUpdatedMs = now
            )
        }

        fun fromJsonString(raw: String?): WhatsAppHubState {
            if (raw.isNullOrBlank()) return createDefaultState()
            return try {
                val root = JSONObject(raw)
                val cfgObj = root.optJSONObject("config") ?: JSONObject()
                val contacts = mutableListOf<WhatsAppAuthorizedContact>()
                val cArr = cfgObj.optJSONArray("authorizedContacts") ?: JSONArray()
                for (i in 0 until cArr.length()) {
                    val o = cArr.optJSONObject(i) ?: continue
                    val roleName = o.optString("role", StaffRole.GENERAL_MANAGER.name)
                    val role = StaffRole.entries.firstOrNull { it.name == roleName } ?: StaffRole.GENERAL_MANAGER
                    contacts.add(
                        WhatsAppAuthorizedContact(
                            id = o.optString("id", UUID.randomUUID().toString()),
                            label = o.optString("label", "Staff"),
                            phoneE164Digits = o.optString("phoneE164Digits", ""),
                            role = role,
                            receiveBriefings = o.optBoolean("receiveBriefings", true),
                            active = o.optBoolean("active", true)
                        )
                    )
                }

                val config = WhatsAppConfig(
                    businessDisplayName = cfgObj.optString("businessDisplayName", "Horizon Grand Heritage Hotel"),
                    businessPhoneDigits = cfgObj.optString("businessPhoneDigits", ""),
                    phoneNumberId = cfgObj.optString("phoneNumberId", ""),
                    wabaId = cfgObj.optString("wabaId", ""),
                    webhookEndpointUrl = cfgObj.optString("webhookEndpointUrl", ""),
                    guestAutoReplyEnabled = cfgObj.optBoolean("guestAutoReplyEnabled", true),
                    notifyNewBooking = cfgObj.optBoolean("notifyNewBooking", true),
                    notifyCheckInOut = cfgObj.optBoolean("notifyCheckInOut", true),
                    notifyOtaAlerts = cfgObj.optBoolean("notifyOtaAlerts", true),
                    notifyDailyBriefing = cfgObj.optBoolean("notifyDailyBriefing", true),
                    briefingTimeLabel = cfgObj.optString("briefingTimeLabel", "08:30"),
                    authorizedContacts = contacts
                )

                val msgs = mutableListOf<WhatsAppChatMessage>()
                val mArr = root.optJSONArray("messages") ?: JSONArray()
                for (i in 0 until mArr.length()) {
                    val o = mArr.optJSONObject(i) ?: continue
                    msgs.add(
                        WhatsAppChatMessage(
                            id = o.optString("id", UUID.randomUUID().toString()),
                            direction = o.optString("direction", "outbound"),
                            senderPhone = o.optString("senderPhone", ""),
                            senderLabel = o.optString("senderLabel", ""),
                            channelMode = o.optString("channelMode", "owner"),
                            text = o.optString("text", ""),
                            timestampMs = o.optLong("timestampMs", System.currentTimeMillis()),
                            actionTag = o.optString("actionTag", ""),
                            deliveryStatus = o.optString("deliveryStatus", "Sandbox")
                        )
                    )
                }

                WhatsAppHubState(
                    config = config,
                    messages = msgs.ifEmpty { createDefaultState().messages },
                    lastUpdatedMs = root.optLong("lastUpdatedMs", System.currentTimeMillis())
                )
            } catch (_: Exception) {
                createDefaultState()
            }
        }
    }
}
