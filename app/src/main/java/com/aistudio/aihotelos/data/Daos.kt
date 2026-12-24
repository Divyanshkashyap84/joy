package com.aistudio.aihotelos.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface RoomDao {
    @Query("SELECT * FROM rooms ORDER BY floor ASC, number ASC")
    fun observeAll(): Flow<List<RoomEntity>>

    @Query("SELECT * FROM rooms WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): RoomEntity?

    @Query("SELECT * FROM rooms WHERE number = :number LIMIT 1")
    suspend fun getByNumber(number: String): RoomEntity?

    @Query("SELECT COUNT(*) FROM rooms")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(rooms: List<RoomEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(room: RoomEntity)

    @Update
    suspend fun update(room: RoomEntity)
}

@Dao
interface GuestDao {
    @Query("SELECT * FROM guests ORDER BY isVip DESC, fullName ASC")
    fun observeAll(): Flow<List<GuestEntity>>

    @Query("SELECT * FROM guests WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): GuestEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(guest: GuestEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(guests: List<GuestEntity>)

    @Query("DELETE FROM guests WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface ReservationDao {
    @Query("SELECT * FROM reservations ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<ReservationEntity>>

    @Query("SELECT * FROM reservations WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ReservationEntity?

    @Query("SELECT * FROM reservations WHERE roomId = :roomId AND status IN ('pending', 'confirmed', 'checked_in') AND checkIn < :checkOut AND checkOut > :checkIn")
    suspend fun getOverlappingForRoom(roomId: String, checkIn: String, checkOut: String): List<ReservationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(reservation: ReservationEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(reservations: List<ReservationEntity>)
}

@Dao
interface InvoiceDao {
    @Query("SELECT * FROM invoices ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<InvoiceEntity>>

    @Query("SELECT * FROM invoices WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): InvoiceEntity?

    @Query("SELECT * FROM invoices WHERE reservationId = :reservationId ORDER BY createdAt DESC")
    suspend fun getByReservationId(reservationId: String): List<InvoiceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(invoice: InvoiceEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(invoices: List<InvoiceEntity>)
}

@Dao
interface HousekeepingDao {
    @Query("SELECT * FROM housekeeping_tasks ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<HousekeepingTaskEntity>>

    @Query("SELECT * FROM housekeeping_tasks WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): HousekeepingTaskEntity?

    @Query("SELECT * FROM housekeeping_tasks")
    suspend fun getAll(): List<HousekeepingTaskEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(task: HousekeepingTaskEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(tasks: List<HousekeepingTaskEntity>)

    @Query("DELETE FROM housekeeping_tasks WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("SELECT * FROM housekeeping_checklist_items ORDER BY sortOrder ASC")
    fun observeAllChecklistItems(): Flow<List<HousekeepingChecklistItemEntity>>

    @Query("SELECT * FROM housekeeping_checklist_items WHERE taskId = :taskId ORDER BY sortOrder ASC")
    suspend fun getChecklistItemsForTask(taskId: String): List<HousekeepingChecklistItemEntity>

    @Query("SELECT COUNT(*) FROM housekeeping_checklist_items WHERE taskId = :taskId")
    suspend fun countChecklistItemsForTask(taskId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChecklistItem(item: HousekeepingChecklistItemEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChecklistItems(items: List<HousekeepingChecklistItemEntity>)

    @Query("DELETE FROM housekeeping_checklist_items WHERE taskId = :taskId")
    suspend fun deleteChecklistItemsForTask(taskId: String)

    @Query("DELETE FROM housekeeping_checklist_items WHERE id = :id")
    suspend fun deleteChecklistItemById(id: String)
}

@Dao
interface MaintenanceDao {
    @Query("SELECT * FROM maintenance_tickets ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<MaintenanceTicketEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(ticket: MaintenanceTicketEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(tickets: List<MaintenanceTicketEntity>)

    @Query("DELETE FROM maintenance_tickets WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface DiningDao {
    @Query("SELECT * FROM menu_items ORDER BY category ASC, name ASC")
    fun observeMenu(): Flow<List<MenuItemEntity>>

    @Query("SELECT * FROM dining_orders ORDER BY createdAt DESC")
    fun observeOrders(): Flow<List<DiningOrderEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMenu(items: List<MenuItemEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMenuItem(item: MenuItemEntity)

    @Query("DELETE FROM menu_items WHERE id = :id")
    suspend fun deleteMenuItemById(id: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOrder(order: DiningOrderEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOrders(orders: List<DiningOrderEntity>)
}

@Dao
interface MarketDao {
    @Query("SELECT * FROM city_events ORDER BY impactScore DESC")
    fun observeEvents(): Flow<List<CityEventEntity>>

    @Query("SELECT * FROM revenue_recommendations ORDER BY projectedUpliftInr DESC")
    fun observeRecommendations(): Flow<List<RevenueRecommendationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEvent(event: CityEventEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEvents(events: List<CityEventEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecommendation(rec: RevenueRecommendationEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecommendations(recs: List<RevenueRecommendationEntity>)
}

@Dao
interface InsightDao {
    @Query("SELECT * FROM ai_insights ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<AiInsightEntity>>

    @Query("DELETE FROM ai_insights")
    suspend fun clearAll()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<AiInsightEntity>)
}

@Dao
interface ChatDao {
    @Query("SELECT * FROM chat_messages WHERE mode = :mode ORDER BY createdAt ASC")
    fun observeByMode(mode: String): Flow<List<ChatMessageEntity>>

    @Query("SELECT * FROM chat_messages WHERE mode = :mode ORDER BY createdAt ASC")
    suspend fun getByMode(mode: String): List<ChatMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(message: ChatMessageEntity)

    @Query("DELETE FROM chat_messages WHERE mode = :mode")
    suspend fun clearMode(mode: String)
}

@Dao
interface PropertyDao {
    @Query("SELECT * FROM property_config WHERE id = 1 LIMIT 1")
    fun observeConfig(): Flow<PropertyConfigEntity?>

    @Query("SELECT * FROM property_config WHERE id = 1 LIMIT 1")
    suspend fun getConfig(): PropertyConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertConfig(config: PropertyConfigEntity)

    @Query("SELECT * FROM nearby_attractions ORDER BY distanceKm ASC")
    fun observeAttractions(): Flow<List<NearbyAttractionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAttractions(items: List<NearbyAttractionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAttraction(item: NearbyAttractionEntity)

    @Query("DELETE FROM nearby_attractions WHERE id = :id")
    suspend fun deleteAttractionById(id: String)
}

@Dao
interface AuditDao {
    @Query("SELECT * FROM audit_logs ORDER BY createdAt DESC LIMIT 200")
    fun observeRecent(): Flow<List<AuditLogEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(log: AuditLogEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(logs: List<AuditLogEntity>)
}

@Dao
interface LoyaltyDao {
    @Query("SELECT * FROM loyalty_vouchers ORDER BY redeemedAt DESC")
    fun observeAll(): Flow<List<LoyaltyVoucherEntity>>

    @Query("SELECT * FROM loyalty_vouchers WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): LoyaltyVoucherEntity?

    @Query("SELECT * FROM loyalty_vouchers WHERE guestId = :guestId ORDER BY redeemedAt DESC")
    suspend fun getByGuestId(guestId: String): List<LoyaltyVoucherEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(voucher: LoyaltyVoucherEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(vouchers: List<LoyaltyVoucherEntity>)
}

@Dao
interface SmartRoomDao {
    @Query("SELECT * FROM smart_room_controls ORDER BY roomNumber ASC")
    fun observeAll(): Flow<List<SmartRoomControlEntity>>

    @Query("SELECT * FROM smart_room_controls WHERE roomNumber = :roomNumber LIMIT 1")
    suspend fun getByRoomNumber(roomNumber: String): SmartRoomControlEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(control: SmartRoomControlEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(controls: List<SmartRoomControlEntity>)
}
