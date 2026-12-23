package com.aistudio.aihotelos.ui

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.aistudio.aihotelos.HotelOsApp
import com.aistudio.aihotelos.data.AiInsightEntity
import com.aistudio.aihotelos.data.AuditLogEntity
import com.aistudio.aihotelos.data.ChatMessageEntity
import com.aistudio.aihotelos.data.CityEventEntity
import com.aistudio.aihotelos.data.DiningOrderEntity
import com.aistudio.aihotelos.data.GuestEntity
import com.aistudio.aihotelos.data.HousekeepingTaskEntity
import com.aistudio.aihotelos.data.InvoiceEntity
import com.aistudio.aihotelos.data.MaintenanceTicketEntity
import com.aistudio.aihotelos.data.MenuItemEntity
import com.aistudio.aihotelos.data.NearbyAttractionEntity
import com.aistudio.aihotelos.data.PropertyConfigEntity
import com.aistudio.aihotelos.data.ReservationEntity
import com.aistudio.aihotelos.data.RevenueRecommendationEntity
import com.aistudio.aihotelos.data.RoomEntity
import com.aistudio.aihotelos.data.StaffRole
import com.aistudio.aihotelos.data.ThemeMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "HotelViewModel"

sealed interface AiTaskState {
    data object Idle : AiTaskState
    data object Loading : AiTaskState
    data class Streaming(val partialText: String) : AiTaskState
    data class Error(val message: String) : AiTaskState
}

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class HotelViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as HotelOsApp
    private val repo = app.repository
    private val prefs = app.preferences

    val activeRole: StateFlow<StaffRole> = prefs.activeRole
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StaffRole.GENERAL_MANAGER)

    val isDemoMode: StateFlow<Boolean> = prefs.isDemoMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val themeMode: StateFlow<ThemeMode> = prefs.themeMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ThemeMode.SYSTEM)

    val rooms: StateFlow<List<RoomEntity>> = repo.rooms
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val guests: StateFlow<List<GuestEntity>> = repo.guests
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val reservations: StateFlow<List<ReservationEntity>> = repo.reservations
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val invoices: StateFlow<List<InvoiceEntity>> = repo.invoices
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val housekeepingTasks: StateFlow<List<HousekeepingTaskEntity>> = repo.housekeepingTasks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val maintenanceTickets: StateFlow<List<MaintenanceTicketEntity>> = repo.maintenanceTickets
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val menuItems: StateFlow<List<MenuItemEntity>> = repo.menuItems
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val diningOrders: StateFlow<List<DiningOrderEntity>> = repo.diningOrders
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val cityEvents: StateFlow<List<CityEventEntity>> = repo.cityEvents
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val revenueRecommendations: StateFlow<List<RevenueRecommendationEntity>> = repo.revenueRecommendations
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val aiInsights: StateFlow<List<AiInsightEntity>> = repo.aiInsights
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val propertyConfig: StateFlow<PropertyConfigEntity?> = repo.propertyConfig
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val nearbyAttractions: StateFlow<List<NearbyAttractionEntity>> = repo.nearbyAttractions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val auditLogs: StateFlow<List<AuditLogEntity>> = repo.auditLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _chatMode = MutableStateFlow("manager")
    val chatMode: StateFlow<String> = _chatMode.asStateFlow()

    val chatMessages: StateFlow<List<ChatMessageEntity>> = _chatMode
        .flatMapLatest { mode -> repo.observeChat(mode) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _chatState = MutableStateFlow<AiTaskState>(AiTaskState.Idle)
    val chatState: StateFlow<AiTaskState> = _chatState.asStateFlow()

    private val _insightsState = MutableStateFlow<AiTaskState>(AiTaskState.Idle)
    val insightsState: StateFlow<AiTaskState> = _insightsState.asStateFlow()

    private val _toast = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toast: SharedFlow<String> = _toast.asSharedFlow()

    private fun guardWrite(action: suspend (String) -> Unit) {
        if (isDemoMode.value) {
            _toast.tryEmit("View-only demo mode is active. Switch off in Suite settings to edit.")
            return
        }
        viewModelScope.launch {
            try {
                action(activeRole.value.displayLabel)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Write action failed", e)
                _toast.tryEmit(e.localizedMessage ?: "Action failed.")
            }
        }
    }

    fun setRole(role: StaffRole) = viewModelScope.launch {
        prefs.setRole(role)
        _toast.tryEmit("Switched workspace view to ${role.displayLabel}")
    }

    fun setDemoMode(enabled: Boolean) = viewModelScope.launch {
        prefs.setDemoMode(enabled)
        _toast.tryEmit(if (enabled) "View-only demo mode enabled" else "Full workspace editing enabled")
    }

    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch {
        prefs.setThemeMode(mode)
    }

    fun setChatMode(mode: String) {
        _chatMode.value = mode
        _chatState.value = AiTaskState.Idle
    }

    // --- Reservations ---
    fun createReservation(
        guest: GuestEntity,
        room: RoomEntity,
        checkIn: String,
        checkOut: String,
        adults: Int,
        children: Int,
        source: String,
        notes: String
    ) = guardWrite { role ->
        repo.createReservation(guest, room, checkIn, checkOut, adults, children, source, notes, role)
        _toast.tryEmit("Booking confirmed for ${guest.fullName} · Room ${room.number}")
    }

    fun updateReservationStatus(reservation: ReservationEntity, status: String) = guardWrite { role ->
        repo.updateReservationStatus(reservation, status, role)
        _toast.tryEmit("${reservation.reference} updated to ${status.replace('_', ' ')}")
    }

    // --- Guests ---
    fun saveGuest(guest: GuestEntity) = guardWrite { role ->
        repo.saveGuest(guest, role)
        _toast.tryEmit("Saved guest profile for ${guest.fullName}")
    }

    // --- Rooms & Ops ---
    fun updateRoomStatus(room: RoomEntity, status: String, cleanliness: String) = guardWrite { role ->
        repo.updateRoomStatus(room, status, cleanliness, role)
        _toast.tryEmit("Room ${room.number} updated")
    }

    fun addHousekeepingTask(roomNumber: String, taskType: String, priority: String, assignee: String, notes: String) = guardWrite { role ->
        repo.addHousekeepingTask(roomNumber, taskType, priority, assignee, notes, role)
        _toast.tryEmit("Housekeeping task created for Room $roomNumber")
    }

    fun advanceHousekeepingTask(task: HousekeepingTaskEntity) = guardWrite { role ->
        repo.advanceHousekeepingTask(task, role)
        _toast.tryEmit("Room ${task.roomNumber} task updated")
    }

    fun addMaintenanceTicket(title: String, roomNumber: String, category: String, priority: String, notes: String) = guardWrite { role ->
        repo.addMaintenanceTicket(title, roomNumber, category, priority, notes, role)
        _toast.tryEmit("Maintenance ticket logged for Room $roomNumber")
    }

    fun advanceMaintenanceTicket(ticket: MaintenanceTicketEntity) = guardWrite { role ->
        repo.advanceMaintenanceTicket(ticket, role)
        _toast.tryEmit("Ticket for Room ${ticket.roomNumber} advanced")
    }

    // --- Billing ---
    fun markInvoicePaid(invoice: InvoiceEntity, method: String) = guardWrite { role ->
        repo.markInvoicePaid(invoice, method, role)
        _toast.tryEmit("${invoice.invoiceNumber} marked paid via ${method.uppercase()}")
    }

    // --- Dining & KDS ---
    fun placeDiningOrder(roomNumber: String, guestName: String, summary: String, total: Double) = guardWrite { role ->
        repo.placeDiningOrder(roomNumber, guestName, summary, total, role)
        _toast.tryEmit("Order sent to Kitchen KDS for Room $roomNumber")
    }

    fun advanceDiningOrder(order: DiningOrderEntity) = guardWrite { role ->
        repo.advanceDiningOrder(order, role)
        _toast.tryEmit("Room ${order.roomNumber} kitchen order updated")
    }

    // --- Market & Revenue ---
    fun updateRecommendationStatus(rec: RevenueRecommendationEntity, status: String) = guardWrite { role ->
        repo.updateRecommendationStatus(rec, status, role)
        _toast.tryEmit(if (status == "approved") "Rate applied across ${rec.roomType} rooms" else "Recommendation dismissed")
    }

    fun dismissCityEvent(event: CityEventEntity) = guardWrite { role ->
        repo.dismissCityEvent(event, role)
        _toast.tryEmit("Event dismissed")
    }

    // --- Property Config ---
    fun savePropertyConfig(config: PropertyConfigEntity) = guardWrite { role ->
        repo.savePropertyConfig(config, role)
        _toast.tryEmit("Property & Wi-Fi configuration saved")
    }

    // --- Gemini AI Features (Firebase AI Logic) ---
    fun generateDailyInsights() {
        viewModelScope.launch {
            _insightsState.value = AiTaskState.Loading
            try {
                val count = repo.refreshAiInsights()
                _insightsState.value = AiTaskState.Idle
                _toast.tryEmit("Generated $count live Gemini insights")
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Insights generation timed out", e)
                _insightsState.value = AiTaskState.Error("Gemini timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Insights generation failed", e)
                _insightsState.value = AiTaskState.Error(
                    e.localizedMessage ?: "Unable to reach Gemini AI. Check connection and try again."
                )
            }
        }
    }

    fun sendAiMessage(rawPrompt: String) {
        val text = rawPrompt.trim()
        if (text.isEmpty() || _chatState.value is AiTaskState.Loading || _chatState.value is AiTaskState.Streaming) return

        val mode = _chatMode.value
        viewModelScope.launch {
            _chatState.value = AiTaskState.Loading
            try {
                repo.sendChatMessage(mode, text) { partial ->
                    if (partial.isNotEmpty()) {
                        _chatState.value = AiTaskState.Streaming(partial)
                    }
                }
                _chatState.value = AiTaskState.Idle
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI chat timed out", e)
                _chatState.value = AiTaskState.Error("Request timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI chat failed", e)
                _chatState.value = AiTaskState.Error(
                    e.localizedMessage ?: "Gemini could not respond right now. Please retry."
                )
            }
        }
    }

    fun clearAiChat() = viewModelScope.launch {
        repo.clearChat(_chatMode.value)
        _chatState.value = AiTaskState.Idle
        _toast.tryEmit("Conversation cleared")
    }

    fun dismissChatError() {
        _chatState.value = AiTaskState.Idle
    }

    fun dismissInsightsError() {
        _insightsState.value = AiTaskState.Idle
    }
}
