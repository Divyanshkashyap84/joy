package com.aistudio.aihotelos.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.aistudio.aihotelos.util.dayOffsetIso
import com.aistudio.aihotelos.util.todayIso

@Database(
    entities = [
        RoomEntity::class,
        GuestEntity::class,
        ReservationEntity::class,
        InvoiceEntity::class,
        HousekeepingTaskEntity::class,
        HousekeepingChecklistItemEntity::class,
        MaintenanceTicketEntity::class,
        MenuItemEntity::class,
        DiningOrderEntity::class,
        CityEventEntity::class,
        RevenueRecommendationEntity::class,
        AiInsightEntity::class,
        ChatMessageEntity::class,
        PropertyConfigEntity::class,
        NearbyAttractionEntity::class,
        AuditLogEntity::class,
        LoyaltyVoucherEntity::class,
        SmartRoomControlEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun roomDao(): RoomDao
    abstract fun guestDao(): GuestDao
    abstract fun reservationDao(): ReservationDao
    abstract fun invoiceDao(): InvoiceDao
    abstract fun housekeepingDao(): HousekeepingDao
    abstract fun maintenanceDao(): MaintenanceDao
    abstract fun diningDao(): DiningDao
    abstract fun marketDao(): MarketDao
    abstract fun insightDao(): InsightDao
    abstract fun chatDao(): ChatDao
    abstract fun propertyDao(): PropertyDao
    abstract fun auditDao(): AuditDao
    abstract fun loyaltyDao(): LoyaltyDao
    abstract fun smartRoomDao(): SmartRoomDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE housekeeping_tasks ADD COLUMN scheduledDate TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE housekeeping_tasks ADD COLUMN shift TEXT NOT NULL DEFAULT 'Morning'")
                db.execSQL("ALTER TABLE housekeeping_tasks ADD COLUMN scheduledTime TEXT NOT NULL DEFAULT '09:30'")
                db.execSQL("ALTER TABLE housekeeping_tasks ADD COLUMN estimatedMinutes INTEGER NOT NULL DEFAULT 30")
                db.execSQL("ALTER TABLE housekeeping_tasks ADD COLUMN inspectorName TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE housekeeping_tasks ADD COLUMN inspectionNotes TEXT NOT NULL DEFAULT ''")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS housekeeping_checklist_items (
                        id TEXT NOT NULL PRIMARY KEY,
                        taskId TEXT NOT NULL,
                        category TEXT NOT NULL,
                        label TEXT NOT NULL,
                        isCompleted INTEGER NOT NULL,
                        passedInspection INTEGER,
                        sortOrder INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS loyalty_vouchers (
                        id TEXT NOT NULL PRIMARY KEY,
                        guestId TEXT NOT NULL,
                        guestName TEXT NOT NULL,
                        rewardId TEXT NOT NULL,
                        title TEXT NOT NULL,
                        category TEXT NOT NULL,
                        voucherCode TEXT NOT NULL,
                        pointsSpent INTEGER NOT NULL,
                        monetaryValueInr REAL NOT NULL,
                        status TEXT NOT NULL,
                        redeemedAt INTEGER NOT NULL,
                        expiresDate TEXT NOT NULL,
                        usedAt INTEGER,
                        notes TEXT NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS smart_room_controls (
                        roomNumber TEXT NOT NULL PRIMARY KEY,
                        targetTempC REAL NOT NULL,
                        currentTempC REAL NOT NULL,
                        hvacMode TEXT NOT NULL,
                        fanSpeed TEXT NOT NULL,
                        lightingMood TEXT NOT NULL,
                        lightBrightnessPct INTEGER NOT NULL,
                        lightWarmthKelvin INTEGER NOT NULL,
                        blackoutCurtainPct INTEGER NOT NULL,
                        sheerCurtainPct INTEGER NOT NULL,
                        doNotDisturb INTEGER NOT NULL,
                        makeUpRoom INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "ai_hotel_os.db"
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .fallbackToDestructiveMigration(true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

object HotelSeedData {
    suspend fun seedIfEmpty(db: AppDatabase) {
        if (db.roomDao().count() > 0) return
        val now = System.currentTimeMillis()
        val today = todayIso()

        db.propertyDao().upsertConfig(
            PropertyConfigEntity(
                id = 1,
                propertyName = "Horizon Grand Heritage Hotel",
                city = "Ahmedabad",
                state = "Gujarat",
                address = "14 Heritage Promenade, Navrangpura, Ahmedabad 380009",
                phone = "+91 79 4012 8800",
                checkInTime = "14:00",
                checkOutTime = "11:00",
                wifiSsid = "HorizonGrand-Guest-5G",
                wifiSecurity = "WPA3",
                wifiPassword = "HGH-Stay-2026!",
                wifiBandwidthMbps = 500,
                welcomeTitle = "Welcome to your heritage sanctuary",
                gstNumber = "24AABCH7120K1Z5"
            )
        )

        db.propertyDao().upsertAttractions(
            listOf(
                NearbyAttractionEntity("att1", "Sabarmati Ashram", "CULTURE", 3.4, 12, "08:30 – 18:30", "Visit around 09:00 for serene courtyard light."),
                NearbyAttractionEntity("att2", "Sidi Saiyyed Mosque", "LANDMARK", 2.1, 8, "07:00 – 19:00", "Famous stone latticework looks best at golden hour."),
                NearbyAttractionEntity("att3", "Agashiye Heritage Terrace", "DINING", 2.4, 10, "12:00 – 22:30", "Reserve rooftop seating for traditional Gujarati thali."),
                NearbyAttractionEntity("att4", "Riverfront Promenade", "NATURE", 1.8, 7, "05:00 – 22:00", "Ideal for morning walks and sunset boat rides."),
                NearbyAttractionEntity("att5", "Law Garden Night Market", "SHOPPING", 0.9, 4, "17:00 – 23:00", "Great for embroidered textiles and evening snacks.")
            )
        )

        val rooms = listOf(
            RoomEntity("r101", "101", 1, "Heritage King", 2, 5400.0, "occupied", "clean", "HGH-QR-101-A9X2", "Aarav Mehta", "High-speed desk lamp installed"),
            RoomEntity("r102", "102", 1, "Heritage King", 2, 5400.0, "available", "inspected", "HGH-QR-102-K4M7", null, "Courtyard facing"),
            RoomEntity("r103", "103", 1, "Courtyard Twin", 2, 4800.0, "cleaning", "dirty", "HGH-QR-103-P8L1", null, "Turnover in progress"),
            RoomEntity("r104", "104", 1, "Courtyard Twin", 2, 4800.0, "available", "clean", "HGH-QR-104-Q2N5", null, "Quiet garden wing"),
            RoomEntity("r201", "201", 2, "Emerald Suite", 3, 8600.0, "occupied", "clean", "HGH-QR-201-W6R9", "Meera Nair", "VIP welcome fruit basket"),
            RoomEntity("r202", "202", 2, "Emerald Suite", 3, 8600.0, "occupied", "clean", "HGH-QR-202-T3V4", "Vikramaditya Singh", "Late checkout requested"),
            RoomEntity("r203", "203", 2, "Heritage King", 2, 5600.0, "maintenance", "dirty", "HGH-QR-203-Y7B8", null, "AC thermostat recalibration"),
            RoomEntity("r204", "204", 2, "Heritage King", 2, 5600.0, "available", "inspected", "HGH-QR-204-C5D2", null, "Ready for early arrival"),
            RoomEntity("r301", "301", 3, "Emerald Suite", 3, 8900.0, "occupied", "clean", "HGH-QR-301-H1J6", "Claire Bennett", "Extra firm pillow provided"),
            RoomEntity("r302", "302", 3, "Royal Pavilion", 4, 14500.0, "occupied", "clean", "HGH-QR-302-F9G3", "Rohan Kulkarni", "Private terrace butler"),
            RoomEntity("r303", "303", 3, "Heritage King", 2, 5900.0, "cleaning", "in_progress", "HGH-QR-303-M4S8", null, "Fresh linen cycle"),
            RoomEntity("r304", "304", 3, "Courtyard Twin", 2, 5100.0, "available", "inspected", "HGH-QR-304-Z2K9", null, "Connecting room option"),
            RoomEntity("r401", "401", 4, "Royal Pavilion", 4, 15200.0, "available", "inspected", "HGH-QR-401-L8N4", null, "Panoramic skyline view"),
            RoomEntity("r402", "402", 4, "Emerald Suite", 3, 9200.0, "occupied", "clean", "HGH-QR-402-E7P2", "Ananya Sharma", "Honeymoon setup completed"),
            RoomEntity("r403", "403", 4, "Heritage King", 2, 6200.0, "occupied", "clean", "HGH-QR-403-R5W1", "Siddharth Joshi", "Corporate folio billed"),
            RoomEntity("r404", "404", 4, "Heritage King", 2, 6200.0, "available", "clean", "HGH-QR-404-U3X6", null, "Sunset veranda")
        )
        db.roomDao().upsertAll(rooms)

        val guests = listOf(
            GuestEntity("g1", "Aarav Mehta", "aarav.mehta@example.com", "+91 98250 11201", "Indian", "IND-PAS-8821", "platinum", 14200, true, false, "Arvind Textiles Ltd", "King", "Veg", "", "High floor", false, "Prefers morning masala chai at 07:30.", 9),
            GuestEntity("g2", "Meera Nair", "meera.nair@example.com", "+91 98401 44519", "Indian", "AAD-9032-4411", "gold", 8650, true, false, "Kala Design Studio", "King", "Vegan", "Tree nuts", "Quiet wing", false, "VIP return guest — loves courtyard view.", 6),
            GuestEntity("g3", "Vikramaditya Singh", "v.singh@example.com", "+91 98111 77400", "Indian", "IND-PAS-3410", "gold", 7100, false, false, "Deccan Ventures", "King", "Jain", "", "2nd floor", false, "Requests late checkout when travelling.", 4),
            GuestEntity("g4", "Claire Bennett", "claire.b@example.co.uk", "+44 7700 900421", "British", "UK-GBR-55219", "silver", 3400, false, false, "", "Queen", "Vegetarian", "Gluten", "High floor", false, "Architectural photographer visiting Ahmedabad.", 2),
            GuestEntity("g5", "Rohan Kulkarni", "rohan.k@example.com", "+91 98200 66341", "Indian", "AAD-5521-1190", "platinum", 18400, true, false, "Bharat Capital", "King", "Standard", "", "Top floor", false, "Private airport transfer booked.", 11),
            GuestEntity("g6", "Ananya Sharma", "ananya.s@example.com", "+91 99100 22814", "Indian", "AAD-7741-9920", "silver", 4150, true, false, "", "King", "Veg", "", "High floor", false, "Celebrating anniversary this weekend.", 2),
            GuestEntity("g7", "Siddharth Joshi", "siddharth.j@example.com", "+91 98980 51023", "Indian", "AAD-1198-3342", "standard", 1250, false, false, "Meridian Infra", "Twin", "Veg", "", "Any", false, "Monthly business traveller.", 3),
            GuestEntity("g8", "Priya Deshmukh", "priya.d@example.com", "+91 97654 88109", "Indian", "AAD-4410-2219", "gold", 6900, false, false, "Apex Consulting", "King", "Veg", "Dairy", "High floor", false, "Arriving this afternoon from Mumbai.", 5)
        )
        db.guestDao().upsertAll(guests)

        val reservations = listOf(
            ReservationEntity("res1", "HGH-4821", "g1", "Aarav Mehta", "r101", "101", "Heritage King", dayOffsetIso(-1), dayOffsetIso(2), 1, 0, "checked_in", "front_desk", 5400.0, 16200.0, 12, 1944.0, 18144.0, "Early check-in granted", now - 86_400_000L),
            ReservationEntity("res2", "HGH-4822", "g2", "Meera Nair", "r201", "201", "Emerald Suite", dayOffsetIso(-1), dayOffsetIso(1), 2, 0, "checked_in", "direct_web", 8600.0, 17200.0, 18, 3096.0, 20296.0, "VIP fruit welcome", now - 72_000_000L),
            ReservationEntity("res3", "HGH-4823", "g3", "Vikramaditya Singh", "r202", "202", "Emerald Suite", dayOffsetIso(-2), today, 1, 0, "checked_in", "ota_booking", 8600.0, 17200.0, 18, 3096.0, 20296.0, "Checking out today at 13:00", now - 160_000_000L),
            ReservationEntity("res4", "HGH-4824", "g4", "Claire Bennett", "r301", "301", "Emerald Suite", today, dayOffsetIso(3), 1, 0, "checked_in", "direct_web", 8900.0, 26700.0, 18, 4806.0, 31506.0, "Gluten-free breakfast", now - 14_400_000L),
            ReservationEntity("res5", "HGH-4825", "g5", "Rohan Kulkarni", "r302", "302", "Royal Pavilion", dayOffsetIso(-1), dayOffsetIso(2), 2, 1, "checked_in", "phone", 14500.0, 43500.0, 18, 7830.0, 51330.0, "Chauffeur requested", now - 80_000_000L),
            ReservationEntity("res6", "HGH-4826", "g8", "Priya Deshmukh", "r102", "102", "Heritage King", today, dayOffsetIso(2), 2, 0, "confirmed", "direct_web", 5400.0, 10800.0, 12, 1296.0, 12096.0, "Arriving 15:30", now - 28_800_000L),
            ReservationEntity("res7", "HGH-4827", "g6", "Ananya Sharma", "r402", "402", "Emerald Suite", dayOffsetIso(-1), dayOffsetIso(1), 2, 0, "checked_in", "direct_web", 9200.0, 18400.0, 18, 3312.0, 21712.0, "Anniversary floral turndown", now - 50_000_000L),
            ReservationEntity("res8", "HGH-4828", "g7", "Siddharth Joshi", "r403", "403", "Heritage King", today, dayOffsetIso(1), 1, 0, "checked_in", "front_desk", 6200.0, 6200.0, 12, 744.0, 6944.0, "GST invoice to Meridian Infra", now - 10_000_000L)
        )
        db.reservationDao().upsertAll(reservations)

        db.invoiceDao().upsertAll(
            listOf(
                InvoiceEntity("inv1", "INV-2026-1001", "res1", "Aarav Mehta", "Room 101 · 3 Nights Heritage King", 16200.0, 12, 1944.0, 18144.0, "open", "upi", today, now - 40_000_000L),
                InvoiceEntity("inv2", "INV-2026-1002", "res2", "Meera Nair", "Room 201 · 2 Nights Emerald Suite", 17200.0, 18, 3096.0, 20296.0, "paid", "card", today, now - 30_000_000L),
                InvoiceEntity("inv3", "INV-2026-1003", "res5", "Rohan Kulkarni", "Room 302 · 3 Nights Royal Pavilion", 43500.0, 18, 7830.0, 51330.0, "paid", "bank_transfer", dayOffsetIso(-1), now - 90_000_000L),
                InvoiceEntity("inv4", "INV-2026-1004", "res3", "Vikramaditya Singh", "Room 202 · 2 Nights Emerald Suite", 17200.0, 18, 3096.0, 20296.0, "open", "card", today, now - 18_000_000L),
                InvoiceEntity("inv5", "INV-2026-1005", null, "Aarav Mehta", "In-Room Dining · Saffron Risotto & Chai", 1650.0, 5, 82.5, 1732.5, "paid", "upi", today, now - 6_000_000L)
            )
        )

        val seedTasks = listOf(
            HousekeepingTaskEntity(
                id = "hk1", roomNumber = "103", taskType = "Turnover", priority = "Urgent", status = "Pending",
                assignee = "Kavita R.", notes = "Guest departed 09:45; next arrival at 14:30",
                checklistCompleted = 1, checklistTotal = 6, updatedAt = now - 3_600_000L,
                scheduledDate = today, shift = "Morning", scheduledTime = "10:00", estimatedMinutes = 40
            ),
            HousekeepingTaskEntity(
                id = "hk2", roomNumber = "303", taskType = "Turnover", priority = "High", status = "In Progress",
                assignee = "Deepak M.", notes = "Replace emerald throws & restock minibar",
                checklistCompleted = 3, checklistTotal = 6, updatedAt = now - 2_400_000L,
                scheduledDate = today, shift = "Morning", scheduledTime = "11:00", estimatedMinutes = 40
            ),
            HousekeepingTaskEntity(
                id = "hk3", roomNumber = "201", taskType = "VIP Turndown", priority = "Normal", status = "Pending",
                assignee = "Sunita P.", notes = "VIP turndown & fresh jasmine",
                checklistCompleted = 0, checklistTotal = 5, updatedAt = now - 1_800_000L,
                scheduledDate = today, shift = "Evening", scheduledTime = "18:30", estimatedMinutes = 25
            ),
            HousekeepingTaskEntity(
                id = "hk4", roomNumber = "102", taskType = "Inspection", priority = "High", status = "Inspected",
                assignee = "Neha K.", notes = "Ready for Priya Deshmukh arrival",
                checklistCompleted = 5, checklistTotal = 5, updatedAt = now - 5_400_000L,
                scheduledDate = today, shift = "Afternoon", scheduledTime = "13:00", estimatedMinutes = 20,
                inspectorName = "Neha K.", inspectionNotes = "Approved — spotless & AC at 22°C"
            ),
            HousekeepingTaskEntity(
                id = "hk5", roomNumber = "401", taskType = "Deep Clean", priority = "Low", status = "Completed",
                assignee = "Ramesh T.", notes = "Veranda glass polish completed",
                checklistCompleted = 7, checklistTotal = 7, updatedAt = now - 9_000_000L,
                scheduledDate = dayOffsetIso(1), shift = "Afternoon", scheduledTime = "14:00", estimatedMinutes = 60
            )
        )
        db.housekeepingDao().upsertAll(seedTasks)
        val seedChecklists = seedTasks.flatMap { task ->
            HousekeepingTracker.buildChecklistEntities(
                taskId = task.id,
                taskType = task.taskType,
                completedCount = task.checklistCompleted,
                markPassed = task.status == "Inspected"
            )
        }
        db.housekeepingDao().upsertChecklistItems(seedChecklists)

        db.maintenanceDao().upsertAll(
            listOf(
                MaintenanceTicketEntity("mt1", "AC thermostat recalibration", "203", "HVAC", "Urgent", "In Progress", "Arjun Patel", "Holding room out of inventory until cooled to 21°C.", now - 14_400_000L),
                MaintenanceTicketEntity("mt2", "Smart door lock battery low", "301", "Lock/QR", "High", "Open", "Suresh V.", "Battery at 14% — swap before evening.", now - 7_200_000L),
                MaintenanceTicketEntity("mt3", "Brass reading lamp dimmer flicker", "402", "Electrical", "Normal", "Open", "Engineering Desk", "Replace warm LED dimmer cartridge.", now - 3_600_000L),
                MaintenanceTicketEntity("mt4", "Slow rain-shower drain", "104", "Plumbing", "Low", "Resolved", "Manoj D.", "Cleared and tested.", now - 86_400_000L)
            )
        )

        db.diningDao().upsertMenu(
            listOf(
                MenuItemEntity("m1", "Saffron Heritage Risotto", "Signature", "Veg", 1150.0, 22, "Carnaroli rice infused with Kashmiri saffron, toasted pistachios, aged parmesan."),
                MenuItemEntity("m2", "Rosemary Stone Flatbread", "Mains", "Vegan", 680.0, 14, "Wood-fired sourdough flatbread with cultured herb butter and balsamic oil."),
                MenuItemEntity("m3", "Royal Gujarati Thali", "Signature", "Jain", 1450.0, 25, "Curated seasonal sabzis, dal, phulka, khichdi, farsan, and saffron shrikhand."),
                MenuItemEntity("m4", "Cardamom Masala Chai Pot", "Beverages", "Veg", 380.0, 8, "Freshly brewed Assam tea simmered with crushed green cardamom & ginger."),
                MenuItemEntity("m5", "Courtyard Cold-Pressed Citrus", "Beverages", "Vegan", 340.0, 5, "Valencia orange, sweet lime, and garden mint pressed to order."),
                MenuItemEntity("m6", "Avocado & Millet Toast", "Breakfast", "Vegan", 720.0, 12, "Heirloom multigrain loaf, smashed avocado, toasted sesame, microgreens."),
                MenuItemEntity("m7", "Smoked Paneer Tikka Platter", "Mains", "Veg", 890.0, 18, "Charcoal-grilled cottage cheese with mint chutney and pickled shallots."),
                MenuItemEntity("m8", "Belgian Dark Cocoa Tart", "Signature", "Veg", 590.0, 10, "Warm 70% dark chocolate ganache tart with roasted hazelnut crumble.")
            )
        )

        db.diningDao().upsertOrders(
            listOf(
                DiningOrderEntity("ord1", "302", "Rohan Kulkarni", "2× Saffron Heritage Risotto, 1× Rosemary Flatbread", 2980.0, "Preparing", now - 900_000L),
                DiningOrderEntity("ord2", "201", "Meera Nair", "1× Cardamom Masala Chai Pot, 1× Avocado Toast", 1100.0, "Ready", now - 1_500_000L),
                DiningOrderEntity("ord3", "101", "Aarav Mehta", "1× Royal Gujarati Thali, 1× Citrus Juice", 1790.0, "Served", now - 7_200_000L)
            )
        )

        db.marketDao().upsertEvents(
            listOf(
                CityEventEntity("ev1", "International Kite & Heritage Festival", "Ahmedabad", "Festival", dayOffsetIso(4), dayOffsetIso(7), 4, "extreme", 96, 94, 24, 185000.0, "Sabarmati Riverfront", 2.1),
                CityEventEntity("ev2", "Vibrant Textile Design Expo", "Ahmedabad", "Conference", dayOffsetIso(9), dayOffsetIso(11), 9, "high", 84, 88, 16, 112000.0, "Mahatma Mandir Convention Centre", 18.4),
                CityEventEntity("ev3", "Gujarat Symphony Evening", "Ahmedabad", "Culture", dayOffsetIso(2), dayOffsetIso(2), 2, "moderate", 68, 76, 11, 46000.0, "Tagore Memorial Hall", 3.2),
                CityEventEntity("ev4", "West India FinTech Summit", "Ahmedabad", "Corporate", dayOffsetIso(15), dayOffsetIso(16), 15, "high", 79, 82, 14, 94000.0, "GIFT City Pavilion", 24.0)
            )
        )

        db.marketDao().upsertRecommendations(
            listOf(
                RevenueRecommendationEntity("rec1", "Lift Emerald Suite BAR +18%", "Emerald Suite", "${dayOffsetIso(4)} – ${dayOffsetIso(7)}", 8600.0, 10150.0, 68200.0, 92, "International Kite Festival drives 94% comp-set occupancy; room pace is +24% YoY."),
                RevenueRecommendationEntity("rec2", "Enforce 2-Night Min Stay", "Royal Pavilion", "${dayOffsetIso(4)} – ${dayOffsetIso(6)}", 14500.0, 16900.0, 54000.0, 88, "Prevents single-night shoulder gaps across peak festival weekend."),
                RevenueRecommendationEntity("rec3", "Corporate Weekday Bundle", "Heritage King", "${dayOffsetIso(9)} – ${dayOffsetIso(11)}", 5600.0, 6450.0, 38400.0, 81, "Textile Expo attendees convert strongly on breakfast + airport transfer packages.")
            )
        )

        db.insightDao().upsertAll(
            listOf(
                AiInsightEntity("in1", today, "revenue", "Festival Peak Pricing Window", "Emerald Suite demand for the upcoming Heritage Festival is tracking 24% above market pace. Review the +18% BAR adjustment in Revenue Studio to capture ₹68K+ uplift.", "positive", now - 3_600_000L),
                AiInsightEntity("in2", today, "operations", "Urgent HVAC Hold on Room 203", "Room 203 is offline during thermostat recalibration while 2 turnovers remain pending. Prioritise Room 103 turnover to preserve afternoon check-in buffer.", "warning", now - 2_700_000L),
                AiInsightEntity("in3", today, "guest", "VIP Arrivals & Personalisation", "Priya Deshmukh (Gold) checks into Room 102 at 15:30 and Ananya Sharma is celebrating an anniversary in Room 402.", "info", now - 1_800_000L)
            )
        )

        db.auditDao().insertAll(
            listOf(
                AuditLogEntity("a1", "reservation.checkin", "Reservation", "Checked in Claire Bennett to Room 301", "Receptionist", now - 14_400_000L),
                AuditLogEntity("a2", "dining.order.create", "Dining", "Room 302 ordered 2× Saffron Risotto (₹2,980)", "Restaurant & KDS", now - 900_000L),
                AuditLogEntity("a3", "maintenance.update", "Maintenance", "Marked Room 203 HVAC ticket In Progress", "Maintenance", now - 7_200_000L),
                AuditLogEntity("a4", "housekeeping.inspect", "Housekeeping", "Room 102 passed inspection and cleared for arrival", "Housekeeping", now - 5_400_000L)
            )
        )

        db.loyaltyDao().upsertAll(
            listOf(
                LoyaltyVoucherEntity(
                    id = "lv1",
                    guestId = "g1",
                    guestName = "Aarav Mehta",
                    rewardId = "rwd_dining_1k",
                    title = "₹1,000 Heritage Dining Credit",
                    category = "Dining",
                    voucherCode = "HGH-RWD-8A4P2K",
                    pointsSpent = 1200,
                    monetaryValueInr = 1000.0,
                    status = "active",
                    redeemedAt = now - 86_400_000L * 2,
                    expiresDate = dayOffsetIso(88),
                    notes = "Valid for in-room dining or Agashiye Terrace"
                ),
                LoyaltyVoucherEntity(
                    id = "lv2",
                    guestId = "g2",
                    guestName = "Meera Nair",
                    rewardId = "rwd_chai",
                    title = "Royal Chai & High Tea for Two",
                    category = "Dining",
                    voucherCode = "HGH-RWD-5M9Q7T",
                    pointsSpent = 450,
                    monetaryValueInr = 750.0,
                    status = "active",
                    redeemedAt = now - 86_400_000L,
                    expiresDate = dayOffsetIso(89),
                    notes = "Served in the courtyard veranda 16:00–18:30"
                )
            )
        )

        db.smartRoomDao().upsertAll(
            listOf(
                SmartRoomControlEntity("101", 22.0, 22.5, "cool", "auto", "relax", 45, 2700, 100, 40, false, false, now - 1_200_000L),
                SmartRoomControlEntity("201", 21.5, 22.0, "auto", "low", "welcome", 70, 3000, 100, 100, false, false, now - 2_400_000L),
                SmartRoomControlEntity("202", 23.0, 23.0, "eco", "auto", "reading", 85, 4000, 60, 100, true, false, now - 1_800_000L),
                SmartRoomControlEntity("301", 22.5, 23.0, "cool", "medium", "bright", 95, 4600, 100, 100, false, true, now - 900_000L),
                SmartRoomControlEntity("302", 21.0, 21.5, "cool", "auto", "relax", 50, 2600, 0, 50, false, false, now - 600_000L),
                SmartRoomControlEntity("402", 22.0, 22.0, "auto", "low", "sleep", 15, 2400, 0, 0, true, false, now - 300_000L)
            )
        )
    }
}
