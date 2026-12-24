package com.aistudio.aihotelos.data

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class StaffRole(
    val displayLabel: String,
    val rank: Int,
    val accessLevel: String,
    val directoryEmail: String,
    val permissionsSummary: String
) {
    SUPER_ADMIN("Super Admin", 8, "super_admin", "admin@dscyber.in", "Platform & multi-property admin, security, users & full controls"),
    HOTEL_OWNER("Hotel Owner", 7, "hotel_owner", "owner@dscyber.in", "Full property, GST, branding, revenue & operations"),
    GENERAL_MANAGER("General Manager", 6, "general_manager", "manager@dscyber.in", "All operations, AI Manager, revenue & staff"),
    RECEPTIONIST("Receptionist", 4, "receptionist", "frontdesk@dscyber.in", "Reservations, check-in/out, guests & concierge"),
    ACCOUNTANT("Accountant", 4, "accountant", "accountant@dscyber.in", "Invoices, GST slabs, folios & reports"),
    HOUSEKEEPING("Housekeeping", 2, "housekeeping", "housekeeping@dscyber.in", "Rooms status, cleaning tasks & checklists"),
    RESTAURANT_STAFF("Restaurant & KDS", 2, "restaurant_staff", "restaurant@dscyber.in", "In-room dining menu & kitchen queue"),
    MAINTENANCE("Maintenance", 1, "maintenance", "maintenance@dscyber.in", "Maintenance tickets & asset health");

    companion object {
        fun fromEmail(email: String): StaffRole? {
            val normalized = email.trim().lowercase()
            return entries.firstOrNull { it.directoryEmail.lowercase() == normalized }
        }
    }
}

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark")
}

@Entity(tableName = "rooms")
data class RoomEntity(
    @PrimaryKey val id: String,
    val number: String,
    val floor: Int,
    val roomType: String,
    val capacity: Int,
    val nightlyRate: Double,
    val status: String,         // available | occupied | cleaning | maintenance | out_of_service
    val cleanliness: String,    // clean | dirty | in_progress | inspected
    val qrToken: String,
    val activeGuestName: String? = null,
    val notes: String = ""
)

@Entity(tableName = "guests")
data class GuestEntity(
    @PrimaryKey val id: String,
    val fullName: String,
    val email: String = "",
    val phone: String = "",
    val nationality: String = "Indian",
    val idDocument: String = "",
    val loyaltyTier: String = "standard", // standard | silver | gold | platinum
    val loyaltyPoints: Int = 0,
    val isVip: Boolean = false,
    val isBlacklisted: Boolean = false,
    val companyName: String = "",
    val bedPreference: String = "",
    val dietary: String = "",
    val allergies: String = "",
    val floorPreference: String = "",
    val smoking: Boolean = false,
    val notes: String = "",
    val staysCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "reservations")
data class ReservationEntity(
    @PrimaryKey val id: String,
    val reference: String,
    val guestId: String,
    val guestName: String,
    val roomId: String?,
    val roomNumber: String?,
    val roomType: String,
    val checkIn: String,
    val checkOut: String,
    val adults: Int = 2,
    val children: Int = 0,
    val status: String,         // pending | confirmed | checked_in | checked_out | cancelled
    val source: String,         // front_desk | walk_in | phone | direct_web | ota_booking
    val nightlyRate: Double,
    val totalBase: Double,
    val gstPercent: Int,
    val gstAmount: Double,
    val totalWithTax: Double,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "invoices")
data class InvoiceEntity(
    @PrimaryKey val id: String,
    val invoiceNumber: String,
    val reservationId: String?,
    val guestName: String,
    val description: String,
    val baseAmount: Double,
    val gstPercent: Int,
    val gstAmount: Double,
    val totalAmount: Double,
    val status: String,         // open | paid | refunded
    val paymentMethod: String,  // upi | card | cash | bank_transfer
    val createdDate: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "housekeeping_tasks")
data class HousekeepingTaskEntity(
    @PrimaryKey val id: String,
    val roomNumber: String,
    val taskType: String,       // Turnover | Stayover | Deep Clean | Inspection | VIP Turndown
    val priority: String,       // Urgent | High | Normal | Low
    val status: String,         // Pending | In Progress | Completed | Inspected
    val assignee: String,
    val notes: String = "",
    val checklistCompleted: Int = 0,
    val checklistTotal: Int = 5,
    val updatedAt: Long = System.currentTimeMillis(),
    val scheduledDate: String = "",
    val shift: String = "Morning",       // Morning | Afternoon | Evening | Night
    val scheduledTime: String = "09:30",
    val estimatedMinutes: Int = 30,
    val inspectorName: String = "",
    val inspectionNotes: String = ""
)

@Entity(tableName = "housekeeping_checklist_items")
data class HousekeepingChecklistItemEntity(
    @PrimaryKey val id: String,
    val taskId: String,
    val category: String,       // Bedroom | Bathroom | Amenities | Minibar | Safety & QR
    val label: String,
    val isCompleted: Boolean = false,
    val passedInspection: Boolean? = null, // null = pending review, true = pass, false = fail
    val sortOrder: Int = 0
)

@Entity(tableName = "maintenance_tickets")
data class MaintenanceTicketEntity(
    @PrimaryKey val id: String,
    val title: String,
    val roomNumber: String,
    val category: String,       // HVAC | Plumbing | Electrical | Lock/QR | Furniture
    val priority: String,       // Urgent | High | Normal | Low
    val status: String,         // Open | In Progress | Resolved
    val assignedTo: String = "Engineering Desk",
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "menu_items")
data class MenuItemEntity(
    @PrimaryKey val id: String,
    val name: String,
    val category: String,       // Breakfast | Mains | Signature | Beverages
    val dietaryTag: String,     // Veg | Jain | Non-Veg | Vegan
    val price: Double,
    val prepMinutes: Int,
    val description: String,
    val isAvailable: Boolean = true
)

@Entity(tableName = "dining_orders")
data class DiningOrderEntity(
    @PrimaryKey val id: String,
    val roomNumber: String,
    val guestName: String,
    val itemsSummary: String,
    val totalAmount: Double,
    val status: String,         // New | Preparing | Ready | Served
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "city_events")
data class CityEventEntity(
    @PrimaryKey val id: String,
    val title: String,
    val city: String,
    val category: String,
    val startDate: String,
    val endDate: String,
    val daysOut: Int,
    val demandLevel: String,    // extreme | high | moderate | low
    val impactScore: Int,
    val avgOccupancyPct: Int,
    val marketGapPct: Int,
    val upliftPotentialInr: Double,
    val venue: String,
    val distanceKm: Double,
    val status: String = "active" // active | dismissed
)

@Entity(tableName = "revenue_recommendations")
data class RevenueRecommendationEntity(
    @PrimaryKey val id: String,
    val title: String,
    val roomType: String,
    val dateWindow: String,
    val currentRate: Double,
    val suggestedRate: Double,
    val projectedUpliftInr: Double,
    val confidencePct: Int,
    val rationale: String,
    val status: String = "pending" // pending | approved | dismissed
)

@Entity(tableName = "ai_insights")
data class AiInsightEntity(
    @PrimaryKey val id: String,
    val forDate: String,
    val category: String,       // revenue | occupancy | staff | operations | guest | general
    val title: String,
    val body: String,
    val severity: String,       // info | positive | warning | critical
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
    @PrimaryKey val id: String,
    val mode: String,           // manager | concierge
    val role: String,           // user | model
    val text: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "property_config")
data class PropertyConfigEntity(
    @PrimaryKey val id: Int = 1,
    val propertyName: String,
    val city: String,
    val state: String,
    val address: String,
    val phone: String,
    val checkInTime: String,
    val checkOutTime: String,
    val wifiSsid: String,
    val wifiSecurity: String,
    val wifiPassword: String,
    val wifiBandwidthMbps: Int,
    val welcomeTitle: String,
    val gstNumber: String
)

@Entity(tableName = "nearby_attractions")
data class NearbyAttractionEntity(
    @PrimaryKey val id: String,
    val name: String,
    val category: String,
    val distanceKm: Double,
    val driveMinutes: Int,
    val openingHours: String,
    val conciergeTip: String
)

@Entity(tableName = "audit_logs")
data class AuditLogEntity(
    @PrimaryKey val id: String,
    val action: String,
    val entityType: String,
    val summary: String,
    val actorRole: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "loyalty_vouchers")
data class LoyaltyVoucherEntity(
    @PrimaryKey val id: String,
    val guestId: String,
    val guestName: String,
    val rewardId: String,
    val title: String,
    val category: String,       // Dining | Upgrade | Wellness | Stay Credit
    val voucherCode: String,
    val pointsSpent: Int,
    val monetaryValueInr: Double,
    val status: String,         // active | used | expired
    val redeemedAt: Long = System.currentTimeMillis(),
    val expiresDate: String,
    val usedAt: Long? = null,
    val notes: String = ""
)

@Entity(tableName = "smart_room_controls")
data class SmartRoomControlEntity(
    @PrimaryKey val roomNumber: String,
    val targetTempC: Double = 22.5,
    val currentTempC: Double = 23.0,
    val hvacMode: String = "cool",         // cool | auto | heat | fan | eco | off
    val fanSpeed: String = "auto",         // auto | low | medium | high
    val lightingMood: String = "welcome",  // welcome | relax | reading | bright | sleep | off
    val lightBrightnessPct: Int = 70,
    val lightWarmthKelvin: Int = 3000,
    val blackoutCurtainPct: Int = 100,     // 0 = closed, 100 = fully open
    val sheerCurtainPct: Int = 100,        // 0 = closed, 100 = fully open
    val doNotDisturb: Boolean = false,
    val makeUpRoom: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)
