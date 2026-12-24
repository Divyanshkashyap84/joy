package com.aistudio.aihotelos.ui

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.aistudio.aihotelos.HotelOsApp
import com.aistudio.aihotelos.data.AiEngineMode
import com.aistudio.aihotelos.data.AiInsightEntity
import com.aistudio.aihotelos.data.AuditLogEntity
import com.aistudio.aihotelos.data.AuthResult
import com.aistudio.aihotelos.data.ChannelManagerEngine
import com.aistudio.aihotelos.data.ChannelManagerState
import com.aistudio.aihotelos.data.ChatMessageEntity
import com.aistudio.aihotelos.data.CityEventEntity
import com.aistudio.aihotelos.data.DailyExecutiveBriefing
import com.aistudio.aihotelos.data.RoleAuthManager
import com.aistudio.aihotelos.data.RoleAuthStoreState
import com.aistudio.aihotelos.data.DiningOrderEntity
import com.aistudio.aihotelos.data.GemmaLoadState
import com.aistudio.aihotelos.data.GemmaLocalOpsRouter
import com.aistudio.aihotelos.data.GuestEntity
import com.aistudio.aihotelos.data.HousekeepingChecklistItemEntity
import com.aistudio.aihotelos.data.HousekeepingShift
import com.aistudio.aihotelos.data.HousekeepingTaskEntity
import com.aistudio.aihotelos.data.InventoryProtectionConfig
import com.aistudio.aihotelos.data.LocalOpsActionProposal
import com.aistudio.aihotelos.data.LoyaltyRewardItem
import com.aistudio.aihotelos.data.LoyaltyVoucherEntity
import com.aistudio.aihotelos.data.PendingLocalOpsProposal
import com.aistudio.aihotelos.data.InvoiceEntity
import com.aistudio.aihotelos.data.MaintenanceTicketEntity
import com.aistudio.aihotelos.data.MarketIntelReport
import com.aistudio.aihotelos.data.MenuItemEntity
import com.aistudio.aihotelos.data.NearbyAttractionEntity
import com.aistudio.aihotelos.data.OpsCommandPreview
import com.aistudio.aihotelos.data.PromotionRule
import com.aistudio.aihotelos.data.PropertyConfigEntity
import com.aistudio.aihotelos.data.ReservationEntity
import com.aistudio.aihotelos.data.ReservationTracker
import com.aistudio.aihotelos.data.RevenueRecommendationEntity
import com.aistudio.aihotelos.data.RoomEntity
import com.aistudio.aihotelos.data.ScannedGuestDraft
import com.aistudio.aihotelos.data.SmartRoomControlEntity
import com.aistudio.aihotelos.data.StaffRole
import com.aistudio.aihotelos.data.ThemeMode
import com.aistudio.aihotelos.data.WhatsAppAuthorizedContact
import com.aistudio.aihotelos.data.WhatsAppBotEngine
import com.aistudio.aihotelos.data.WhatsAppChatMessage
import com.aistudio.aihotelos.data.WhatsAppConfig
import com.aistudio.aihotelos.data.WhatsAppHubState
import com.aistudio.aihotelos.data.WhatsAppIntent
import com.aistudio.aihotelos.util.calculateHospitalityGst
import com.aistudio.aihotelos.util.dayOffsetIso
import com.aistudio.aihotelos.util.formatInr
import com.aistudio.aihotelos.util.nightsBetween
import com.aistudio.aihotelos.util.todayIso
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID

private const val TAG = "HotelViewModel"

sealed interface AiTaskState {
    data object Idle : AiTaskState
    data object Loading : AiTaskState
    data class Streaming(val partialText: String) : AiTaskState
    data class Error(val message: String) : AiTaskState
}

sealed interface DailyBriefingState {
    data object Idle : DailyBriefingState
    data object Loading : DailyBriefingState
    data class Ready(val briefing: DailyExecutiveBriefing) : DailyBriefingState
    data class Error(val message: String, val cached: DailyExecutiveBriefing? = null) : DailyBriefingState
}

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class HotelViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as HotelOsApp
    private val repo = app.repository
    private val prefs = app.preferences
    private val gemmaManager = app.gemmaRuntimeManager

    val activeRole: StateFlow<StaffRole> = prefs.activeRole
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StaffRole.GENERAL_MANAGER)

    val isDemoMode: StateFlow<Boolean> = prefs.isDemoMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val themeMode: StateFlow<ThemeMode> = prefs.themeMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ThemeMode.SYSTEM)

    val aiEngineMode: StateFlow<AiEngineMode> = prefs.aiEngineMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AiEngineMode.AUTO_HYBRID)

    // Null until DataStore emits so first-launch guide never flashes for returning users
    val guideCompleted: StateFlow<Boolean?> = prefs.guideCompleted
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val dashboardFullPulse: StateFlow<Boolean> = prefs.dashboardFullPulse
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val roleAuthState: StateFlow<RoleAuthStoreState> = prefs.roleAuthJson
        .map { RoleAuthStoreState.fromJsonString(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), RoleAuthStoreState())

    private val _authBusy = MutableStateFlow(false)
    val authBusy: StateFlow<Boolean> = _authBusy.asStateFlow()

    private val _authError = MutableStateFlow<String?>(null)
    val authError: StateFlow<String?> = _authError.asStateFlow()

    val gemmaState: StateFlow<GemmaLoadState> = gemmaManager.state

    private val _pendingLocalOpsProposal = MutableStateFlow<PendingLocalOpsProposal?>(null)
    val pendingLocalOpsProposal: StateFlow<PendingLocalOpsProposal?> = _pendingLocalOpsProposal.asStateFlow()

    val rooms: StateFlow<List<RoomEntity>> = repo.rooms
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val guests: StateFlow<List<GuestEntity>> = repo.guests
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val reservations: StateFlow<List<ReservationEntity>> = repo.reservations
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val invoices: StateFlow<List<InvoiceEntity>> = repo.invoices
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val loyaltyVouchers: StateFlow<List<LoyaltyVoucherEntity>> = repo.loyaltyVouchers
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val smartRoomControls: StateFlow<List<SmartRoomControlEntity>> = repo.smartRoomControls
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val housekeepingTasks: StateFlow<List<HousekeepingTaskEntity>> = repo.housekeepingTasks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val housekeepingChecklistItems: StateFlow<List<HousekeepingChecklistItemEntity>> = repo.housekeepingChecklistItems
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

    private val _conciergeRoomNumber = MutableStateFlow<String?>(null)
    val conciergeRoomNumber: StateFlow<String?> = _conciergeRoomNumber.asStateFlow()

    val chatMessages: StateFlow<List<ChatMessageEntity>> = _chatMode
        .flatMapLatest { mode -> repo.observeChat(mode) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val marketIntelReport: StateFlow<MarketIntelReport?> = prefs.marketIntelJson
        .map { raw -> raw?.let { MarketIntelReport.fromJsonString(it) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _chatState = MutableStateFlow<AiTaskState>(AiTaskState.Idle)
    val chatState: StateFlow<AiTaskState> = _chatState.asStateFlow()

    private val _insightsState = MutableStateFlow<AiTaskState>(AiTaskState.Idle)
    val insightsState: StateFlow<AiTaskState> = _insightsState.asStateFlow()

    val cachedDailyBriefing: StateFlow<DailyExecutiveBriefing?> = prefs.dailyBriefingJson
        .map { DailyExecutiveBriefing.fromJsonString(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _dailyBriefingState = MutableStateFlow<DailyBriefingState>(DailyBriefingState.Idle)
    val dailyBriefingState: StateFlow<DailyBriefingState> = _dailyBriefingState.asStateFlow()

    private var autoBriefingAttemptedDate: String? = null

    private val _marketScanState = MutableStateFlow<AiTaskState>(AiTaskState.Idle)
    val marketScanState: StateFlow<AiTaskState> = _marketScanState.asStateFlow()

    private val _marketAnalystState = MutableStateFlow<AiTaskState>(AiTaskState.Idle)
    val marketAnalystState: StateFlow<AiTaskState> = _marketAnalystState.asStateFlow()

    private val _marketAnalystQuestion = MutableStateFlow("")
    val marketAnalystQuestion: StateFlow<String> = _marketAnalystQuestion.asStateFlow()

    private val _marketAnalystReply = MutableStateFlow("")
    val marketAnalystReply: StateFlow<String> = _marketAnalystReply.asStateFlow()

    private val _pricingEventId = MutableStateFlow<String?>(null)
    val pricingEventId: StateFlow<String?> = _pricingEventId.asStateFlow()

    val channelState: StateFlow<ChannelManagerState> = combine(prefs.channelManagerJson, rooms) { raw, liveRooms ->
        raw?.let { ChannelManagerState.fromJsonString(it) } ?: ChannelManagerState.createInitialSandboxState(liveRooms)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ChannelManagerState.createInitialSandboxState(emptyList()))

    private val _mappingAuditBusy = MutableStateFlow(false)
    val mappingAuditBusy: StateFlow<Boolean> = _mappingAuditBusy.asStateFlow()

    private val _channelDiagState = MutableStateFlow<AiTaskState>(AiTaskState.Idle)
    val channelDiagState: StateFlow<AiTaskState> = _channelDiagState.asStateFlow()

    private val _channelDiagTitle = MutableStateFlow("")
    val channelDiagTitle: StateFlow<String> = _channelDiagTitle.asStateFlow()

    private val _channelDiagBody = MutableStateFlow("")
    val channelDiagBody: StateFlow<String> = _channelDiagBody.asStateFlow()

    private val _opsCommandState = MutableStateFlow<AiTaskState>(AiTaskState.Idle)
    val opsCommandState: StateFlow<AiTaskState> = _opsCommandState.asStateFlow()

    private val _opsPreview = MutableStateFlow<OpsCommandPreview?>(null)
    val opsPreview: StateFlow<OpsCommandPreview?> = _opsPreview.asStateFlow()

    private val _opsExecutionOutput = MutableStateFlow("")
    val opsExecutionOutput: StateFlow<String> = _opsExecutionOutput.asStateFlow()

    private var lastFailedPrompt: String? = null
    private var lastFailedMode: String? = null

    private val _toast = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toast: SharedFlow<String> = _toast.asSharedFlow()

    val whatsAppState: StateFlow<WhatsAppHubState> = prefs.whatsAppHubJson
        .map { WhatsAppHubState.fromJsonString(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), WhatsAppHubState.createDefaultState())

    private val _whatsAppBusy = MutableStateFlow(false)
    val whatsAppBusy: StateFlow<Boolean> = _whatsAppBusy.asStateFlow()

    private val channelStateMutex = Mutex()
    private val whatsAppMutex = Mutex()

    private suspend fun updateChannelState(transform: (ChannelManagerState) -> ChannelManagerState) {
        channelStateMutex.withLock {
            val current = channelState.value
            val next = transform(current)
            prefs.saveChannelManagerJson(next.toJsonString())
        }
    }

    private val managementRoles = setOf(StaffRole.SUPER_ADMIN, StaffRole.HOTEL_OWNER, StaffRole.GENERAL_MANAGER)
    private val frontDeskRoles = setOf(StaffRole.SUPER_ADMIN, StaffRole.HOTEL_OWNER, StaffRole.GENERAL_MANAGER, StaffRole.RECEPTIONIST)
    private val financeRoles = setOf(StaffRole.SUPER_ADMIN, StaffRole.HOTEL_OWNER, StaffRole.GENERAL_MANAGER, StaffRole.ACCOUNTANT)
    private val billingCreateRoles = financeRoles + StaffRole.RECEPTIONIST
    private val roomOpsRoles = setOf(StaffRole.SUPER_ADMIN, StaffRole.HOTEL_OWNER, StaffRole.GENERAL_MANAGER, StaffRole.RECEPTIONIST, StaffRole.HOUSEKEEPING)
    private val maintRoles = setOf(StaffRole.SUPER_ADMIN, StaffRole.HOTEL_OWNER, StaffRole.GENERAL_MANAGER, StaffRole.MAINTENANCE, StaffRole.HOUSEKEEPING)
    private val diningRoles = setOf(StaffRole.SUPER_ADMIN, StaffRole.HOTEL_OWNER, StaffRole.GENERAL_MANAGER, StaffRole.RESTAURANT_STAFF, StaffRole.RECEPTIONIST)

    private fun guardWrite(
        allowedRoles: Set<StaffRole>? = null,
        action: suspend (String) -> Unit
    ) {
        if (isDemoMode.value) {
            _toast.tryEmit("View-only demo mode is active. Switch off in Suite settings to edit.")
            return
        }
        val currentRole = activeRole.value
        if (allowedRoles != null && currentRole !in allowedRoles) {
            _toast.tryEmit("Permission denied: ${currentRole.displayLabel} cannot perform this action.")
            return
        }
        viewModelScope.launch {
            try {
                action(currentRole.displayLabel)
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

    fun setGuideCompleted(completed: Boolean) = viewModelScope.launch {
        prefs.setGuideCompleted(completed)
    }

    fun setDashboardFullPulse(fullPulse: Boolean) = viewModelScope.launch {
        prefs.setDashboardFullPulse(fullPulse)
    }

    fun setChatMode(mode: String) {
        _chatMode.value = mode
        _chatState.value = AiTaskState.Idle
    }

    fun setConciergeRoom(roomNumber: String?) {
        _conciergeRoomNumber.value = roomNumber
    }

    fun clearAuthError() {
        _authError.value = null
    }

    fun signInWithEmail(email: String, password: String, onSuccess: () -> Unit) {
        if (_authBusy.value) return
        _authBusy.value = true
        _authError.value = null
        viewModelScope.launch {
            try {
                val (next, result) = withContext(Dispatchers.Default) {
                    RoleAuthManager.signIn(roleAuthState.value, email, password)
                }
                prefs.saveRoleAuthJson(next.toJsonString())
                when (result) {
                    is AuthResult.Success -> {
                        prefs.setRole(result.role)
                        _toast.tryEmit("Signed in as ${result.role.displayLabel}")
                        onSuccess()
                    }
                    is AuthResult.NeedsFirstTimeSetup ->
                        _authError.value = "Set a password for ${result.email} first."
                    is AuthResult.LockedOut ->
                        _authError.value = "Too many failed attempts. Wait ${result.remainingSeconds}s and try again."
                    is AuthResult.Error ->
                        _authError.value = result.message
                }
            } finally {
                _authBusy.value = false
            }
        }
    }

    fun claimRolePassword(email: String, newPassword: String, confirmPassword: String, onSuccess: () -> Unit) {
        if (_authBusy.value) return
        _authBusy.value = true
        _authError.value = null
        viewModelScope.launch {
            try {
                val (next, result) = withContext(Dispatchers.Default) {
                    RoleAuthManager.claimInitialPassword(roleAuthState.value, email, newPassword, confirmPassword)
                }
                if (result is AuthResult.Success) {
                    prefs.saveRoleAuthJson(next.toJsonString())
                    prefs.setRole(result.role)
                    _toast.tryEmit("Password set & signed in as ${result.role.displayLabel}")
                    onSuccess()
                } else if (result is AuthResult.Error) {
                    _authError.value = result.message
                }
            } finally {
                _authBusy.value = false
            }
        }
    }

    fun signOutSession() = viewModelScope.launch {
        val next = roleAuthState.value.copy(signedInEmail = null, signedInRole = null)
        prefs.saveRoleAuthJson(next.toJsonString())
        _toast.tryEmit("Signed out & session locked")
    }

    fun adminResetStaffPassword(targetEmail: String, newPassword: String) =
        guardWrite(setOf(StaffRole.SUPER_ADMIN, StaffRole.HOTEL_OWNER)) { actor ->
            val (next, result) = withContext(Dispatchers.Default) {
                RoleAuthManager.adminResetPassword(roleAuthState.value, activeRole.value, targetEmail, newPassword)
            }
            if (result is AuthResult.Success) {
                prefs.saveRoleAuthJson(next.toJsonString())
                _toast.tryEmit("Password updated for ${result.role.displayLabel} by $actor")
            } else if (result is AuthResult.Error) {
                _toast.tryEmit(result.message)
            }
        }

    fun resetDemoData() = guardWrite(setOf(StaffRole.SUPER_ADMIN, StaffRole.HOTEL_OWNER)) { role ->
        repo.resetDemoData(role)
        _toast.tryEmit("Demo property data restored")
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
        notes: String,
        checkInImmediately: Boolean = true
    ) = guardWrite(frontDeskRoles) { role ->
        val created = repo.createReservation(
            guest = guest,
            room = room,
            checkIn = checkIn,
            checkOut = checkOut,
            adults = adults,
            children = children,
            source = source,
            notes = notes,
            actorRole = role,
            checkInImmediately = checkInImmediately
        )
        val freshRooms = repo.getAllRoomsSnapshot()
        updateChannelState { st ->
            ChannelManagerEngine.publishReservationInventoryEvent(st, created.reference, "New Booking", freshRooms)
        }
        val statusLabel = ReservationTracker.statusDisplayLabel(created.status)
        _toast.tryEmit("Booking ${created.reference} ($statusLabel) for ${guest.fullName} · Room ${room.number}")
    }

    fun updateReservationStatus(reservation: ReservationEntity, status: String) = guardWrite(frontDeskRoles) { role ->
        repo.updateReservationStatus(reservation, status, role)
        val freshRooms = repo.getAllRoomsSnapshot()
        updateChannelState { st ->
            ChannelManagerEngine.publishReservationInventoryEvent(st, reservation.reference, status.replace('_', ' '), freshRooms)
        }
        _toast.tryEmit("${reservation.reference} updated to ${ReservationTracker.statusDisplayLabel(status)}")
    }

    fun extendReservationStay(reservation: ReservationEntity, additionalNights: Int) = guardWrite(frontDeskRoles) { role ->
        val updated = repo.extendReservationStay(reservation, additionalNights, role)
        _toast.tryEmit("${updated.reference} extended +${additionalNights}N · check-out ${updated.checkOut}")
    }

    fun reassignReservationRoom(reservation: ReservationEntity, newRoom: RoomEntity) = guardWrite(frontDeskRoles) { role ->
        repo.reassignReservationRoom(reservation, newRoom, role)
        val freshRooms = repo.getAllRoomsSnapshot()
        updateChannelState { st ->
            ChannelManagerEngine.publishReservationInventoryEvent(st, reservation.reference, "Room Move", freshRooms)
        }
        _toast.tryEmit("${reservation.reference} moved to Room ${newRoom.number}")
    }

    // --- Guests ---
    fun saveGuest(guest: GuestEntity) = guardWrite(frontDeskRoles) { role ->
        repo.saveGuest(guest, role)
        _toast.tryEmit("Saved guest profile for ${guest.fullName}")
    }

    fun deleteGuest(guest: GuestEntity) = guardWrite(managementRoles) { role ->
        repo.deleteGuest(guest, role)
        _toast.tryEmit("Deleted ${guest.fullName}")
    }

    // --- Rooms & Ops ---
    fun updateRoomStatus(room: RoomEntity, status: String, cleanliness: String) = guardWrite(roomOpsRoles) { role ->
        repo.updateRoomStatus(room, status, cleanliness, role)
        _toast.tryEmit("Room ${room.number} updated")
    }

    fun updateRoomDetails(room: RoomEntity, nightlyRate: Double, notes: String) = guardWrite(managementRoles) { role ->
        repo.updateRoomDetails(room, nightlyRate, notes, role)
        _toast.tryEmit("Room ${room.number} tariff & notes saved")
    }

    fun addHousekeepingTask(
        roomNumber: String,
        taskType: String,
        priority: String,
        assignee: String,
        notes: String,
        scheduledDate: String = todayIso(),
        shift: String = HousekeepingShift.defaultForTaskType(taskType).id,
        scheduledTime: String = HousekeepingShift.defaultTimeFor(HousekeepingShift.fromId(shift)),
        estimatedMinutes: Int = HousekeepingShift.defaultDurationMinutes(taskType)
    ) = guardWrite(roomOpsRoles) { role ->
        repo.addHousekeepingTask(
            roomNumber = roomNumber,
            taskType = taskType,
            priority = priority,
            assignee = assignee,
            notes = notes,
            actorRole = role,
            scheduledDate = scheduledDate,
            shift = shift,
            scheduledTime = scheduledTime,
            estimatedMinutes = estimatedMinutes
        )
        _toast.tryEmit("Scheduled $taskType for Room $roomNumber ($shift $scheduledTime)")
    }

    fun updateHousekeepingScheduleAndAssignment(
        task: HousekeepingTaskEntity,
        assignee: String,
        shift: String,
        scheduledDate: String,
        scheduledTime: String,
        estimatedMinutes: Int,
        priority: String,
        notes: String
    ) = guardWrite(roomOpsRoles) { role ->
        repo.updateHousekeepingScheduleAndAssignment(
            task = task,
            assignee = assignee,
            shift = shift,
            scheduledDate = scheduledDate,
            scheduledTime = scheduledTime,
            estimatedMinutes = estimatedMinutes,
            priority = priority,
            notes = notes,
            actorRole = role
        )
        _toast.tryEmit("Updated schedule & assignment for Room ${task.roomNumber}")
    }

    fun toggleHousekeepingChecklistItem(item: HousekeepingChecklistItemEntity, isCompleted: Boolean) = guardWrite(roomOpsRoles) { role ->
        repo.toggleHousekeepingChecklistItem(item, isCompleted, role)
    }

    fun setHousekeepingItemInspection(item: HousekeepingChecklistItemEntity, passed: Boolean?) = guardWrite(roomOpsRoles) { role ->
        repo.setHousekeepingItemInspection(item, passed, role)
    }

    fun addHousekeepingChecklistItem(task: HousekeepingTaskEntity, category: String, label: String) = guardWrite(roomOpsRoles) { role ->
        repo.addHousekeepingChecklistItem(task, category, label, role)
        _toast.tryEmit("Checklist item added to Room ${task.roomNumber}")
    }

    fun deleteHousekeepingChecklistItem(item: HousekeepingChecklistItemEntity) = guardWrite(roomOpsRoles) { role ->
        repo.deleteHousekeepingChecklistItem(item, role)
    }

    fun completeHousekeepingInspection(
        task: HousekeepingTaskEntity,
        inspectorName: String,
        notes: String,
        approve: Boolean
    ) = guardWrite(roomOpsRoles) { role ->
        repo.completeHousekeepingInspection(task, inspectorName, notes, approve, role)
        _toast.tryEmit(
            if (approve) "Room ${task.roomNumber} approved & marked Inspected"
            else "Room ${task.roomNumber} flagged for rework"
        )
    }

    fun updateHousekeepingChecklist(task: HousekeepingTaskEntity, completed: Int) = guardWrite(roomOpsRoles) { role ->
        repo.updateHousekeepingChecklist(task, completed, role)
    }

    fun advanceHousekeepingTask(task: HousekeepingTaskEntity) = guardWrite(roomOpsRoles) { role ->
        repo.advanceHousekeepingTask(task, role)
        _toast.tryEmit("Room ${task.roomNumber} task updated")
    }

    fun deleteHousekeepingTask(task: HousekeepingTaskEntity) = guardWrite(managementRoles) { role ->
        repo.deleteHousekeepingTask(task, role)
        _toast.tryEmit("Housekeeping task removed")
    }

    fun addMaintenanceTicket(
        title: String,
        roomNumber: String,
        category: String,
        priority: String,
        assignedTo: String,
        holdRoom: Boolean,
        notes: String
    ) = guardWrite(maintRoles + StaffRole.RECEPTIONIST) { role ->
        repo.addMaintenanceTicket(title, roomNumber, category, priority, assignedTo, holdRoom, notes, role)
        _toast.tryEmit("Maintenance ticket logged for Room $roomNumber")
    }

    fun advanceMaintenanceTicket(ticket: MaintenanceTicketEntity) = guardWrite(maintRoles) { role ->
        repo.advanceMaintenanceTicket(ticket, role)
        _toast.tryEmit("Ticket for Room ${ticket.roomNumber} -> ${if (ticket.status == "Resolved") "reopened" else "updated"}")
    }

    fun deleteMaintenanceTicket(ticket: MaintenanceTicketEntity) = guardWrite(managementRoles) { role ->
        repo.deleteMaintenanceTicket(ticket, role)
        _toast.tryEmit("Maintenance ticket removed")
    }

    // --- Billing ---
    fun createManualInvoice(
        guestName: String,
        description: String,
        baseAmount: Double,
        gstPercent: Int,
        paymentMethod: String,
        markPaid: Boolean
    ) = guardWrite(billingCreateRoles) { role ->
        repo.createManualInvoice(guestName, description, baseAmount, gstPercent, paymentMethod, markPaid, role)
        _toast.tryEmit("Invoice issued for $guestName")
    }

    fun markInvoicePaid(invoice: InvoiceEntity, method: String) = guardWrite(billingCreateRoles) { role ->
        repo.markInvoicePaid(invoice, method, role)
        _toast.tryEmit("${invoice.invoiceNumber} marked paid via ${method.uppercase()}")
    }

    fun settleGuestFolio(invoiceIds: List<String>, method: String) = guardWrite(billingCreateRoles) { role ->
        val (count, total) = repo.settleGuestFolio(invoiceIds, method, role)
        if (count > 0) {
            _toast.tryEmit("Settled $count bill(s) · ${formatInr(total)} via ${method.replace('_', ' ').uppercase()}")
        } else {
            _toast.tryEmit("No open bills remained to settle")
        }
    }

    fun refundInvoice(invoice: InvoiceEntity) = guardWrite(financeRoles) { role ->
        repo.refundInvoice(invoice, role)
        _toast.tryEmit("${invoice.invoiceNumber} refunded")
    }

    // --- Loyalty Rewards & Vouchers ---
    fun redeemLoyaltyVoucher(guestId: String, reward: LoyaltyRewardItem) = guardWrite(frontDeskRoles) { role ->
        val voucher = repo.redeemLoyaltyVoucher(guestId, reward, role)
        _toast.tryEmit("Voucher issued: ${voucher.voucherCode} (${reward.title})")
    }

    fun markLoyaltyVoucherUsed(voucher: LoyaltyVoucherEntity) = guardWrite(frontDeskRoles) { role ->
        repo.markLoyaltyVoucherUsed(voucher, role)
        _toast.tryEmit("Marked ${voucher.voucherCode} as redeemed")
    }

    // --- IoT Smart Room Controls ---
    fun updateSmartRoomControl(control: SmartRoomControlEntity, summaryNote: String? = null) =
        guardWrite(roomOpsRoles) { role ->
            val saved = repo.saveSmartRoomControl(control, role, summaryNote)
            if (summaryNote != null) {
                _toast.tryEmit("Room ${saved.roomNumber}: $summaryNote")
            }
        }

    // --- Dining & KDS ---
    fun placeDiningOrder(roomNumber: String, guestName: String, summary: String, total: Double) = guardWrite(diningRoles) { role ->
        repo.placeDiningOrder(roomNumber, guestName, summary, total, role)
        _toast.tryEmit("Order sent to Kitchen KDS for Room $roomNumber")
    }

    fun advanceDiningOrder(order: DiningOrderEntity) = guardWrite(diningRoles) { role ->
        repo.advanceDiningOrder(order, role)
        _toast.tryEmit("Room ${order.roomNumber} kitchen order updated")
    }

    fun toggleMenuItemAvailability(item: MenuItemEntity) = guardWrite(diningRoles) { role ->
        repo.toggleMenuItemAvailability(item, role)
        _toast.tryEmit("${item.name} marked ${if (item.isAvailable) "unavailable" else "available"}")
    }

    fun saveMenuItem(item: MenuItemEntity) = guardWrite(managementRoles + StaffRole.RESTAURANT_STAFF) { role ->
        repo.saveMenuItem(item, role)
        _toast.tryEmit("Saved ${item.name} to menu")
    }

    // --- Market & Revenue ---
    fun updateRecommendationStatus(rec: RevenueRecommendationEntity, status: String) = guardWrite(managementRoles) { role ->
        repo.updateRecommendationStatus(rec, status, role)
        _toast.tryEmit(
            when (status) {
                "approved" -> "Rate applied across ${rec.roomType} rooms"
                "pending" -> "Recommendation restored"
                else -> "Recommendation dismissed"
            }
        )
    }

    fun addCustomRecommendation(rec: RevenueRecommendationEntity) = guardWrite(managementRoles) { role ->
        repo.addCustomRecommendation(rec, role)
        _toast.tryEmit("Pricing rule created for ${rec.roomType}")
    }

    fun applySimulatedRate(pctChange: Float) = guardWrite(managementRoles) { role ->
        repo.applySimulatedRate(pctChange, role)
        _toast.tryEmit("Applied ${if (pctChange >= 0) "+" else ""}${pctChange.toInt()}% rate shift across all rooms")
    }

    fun addCityEvent(event: CityEventEntity) = guardWrite(managementRoles) { role ->
        repo.addCityEvent(event, role)
        _toast.tryEmit("Tracking city event: ${event.title}")
    }

    fun updateCityEventStatus(event: CityEventEntity, status: String) = guardWrite(managementRoles) { role ->
        repo.updateCityEventStatus(event, status, role)
        _toast.tryEmit(if (status == "active") "Event restored" else "Event dismissed")
    }

    // --- Property Config & Attractions ---
    fun savePropertyConfig(config: PropertyConfigEntity) = guardWrite(managementRoles) { role ->
        repo.savePropertyConfig(config, role)
        _toast.tryEmit("Property & Wi-Fi configuration saved")
    }

    fun saveAttraction(item: NearbyAttractionEntity) = guardWrite(managementRoles) { role ->
        repo.saveAttraction(item, role)
        _toast.tryEmit("Saved ${item.name} to nearby guide")
    }

    fun deleteAttraction(item: NearbyAttractionEntity) = guardWrite(managementRoles) { role ->
        repo.deleteAttraction(item, role)
        _toast.tryEmit("Removed ${item.name}")
    }

    // --- Gemini AI Features (Firebase AI Logic) ---
    fun generateDailyInsights() {
        if (isDemoMode.value) {
            _toast.tryEmit("View-only demo mode is active. Switch off to refresh insights.")
            return
        }
        viewModelScope.launch {
            _insightsState.value = AiTaskState.Loading
            try {
                val (count, source) = repo.refreshAiInsights(
                    engineMode = aiEngineMode.value,
                    channelState = channelState.value
                )
                _insightsState.value = AiTaskState.Idle
                _toast.tryEmit("Generated $count insights ($source)")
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

    fun sendAiMessage(rawPrompt: String, skipInsertUserMessage: Boolean = false) {
        val text = rawPrompt.trim()
        if (text.isEmpty() || _chatState.value is AiTaskState.Loading || _chatState.value is AiTaskState.Streaming) return

        val mode = _chatMode.value
        val roomCtx = if (mode == "concierge") _conciergeRoomNumber.value else null
        val engineMode = aiEngineMode.value
        lastFailedPrompt = null
        lastFailedMode = null

        viewModelScope.launch {
            _chatState.value = AiTaskState.Loading
            try {
                // Manager mode supports local ops router + on-device Gemma 3 270M + Cloud Gemini hybrid
                if (mode == "manager" && engineMode != AiEngineMode.CLOUD_GEMINI) {
                    val directProposal = GemmaLocalOpsRouter.parseNaturalLanguage(text)
                    if (directProposal !is LocalOpsActionProposal.None) {
                        if (!skipInsertUserMessage) {
                            repo.appendChatMessage(mode, "user", text)
                        }
                        if (directProposal.isMutation) {
                            queueLocalOpsProposal(directProposal, sourceBadge = "Local Ops Engine")
                        } else {
                            val reply = runLocalReadQuery(directProposal)
                            repo.appendChatMessage(mode, "model", reply)
                        }
                        _chatState.value = AiTaskState.Idle
                        return@launch
                    }

                    val shouldRunLocalGemma = engineMode == AiEngineMode.GEMMA_LOCAL ||
                        (engineMode == AiEngineMode.AUTO_HYBRID &&
                            gemmaState.value is GemmaLoadState.Ready &&
                            !GemmaLocalOpsRouter.isLikelyStrategicQuery(text))

                    if (shouldRunLocalGemma) {
                        if (!skipInsertUserMessage) {
                            repo.appendChatMessage(mode, "user", text)
                        }
                        if (gemmaState.value !is GemmaLoadState.Ready) {
                            val statusNote = when (val gs = gemmaState.value) {
                                is GemmaLoadState.Importing -> "Model import is still in progress (${gs.progressLabel})."
                                is GemmaLoadState.Initializing -> "Gemma 3 270M (${gs.fileName}) is still initializing."
                                is GemmaLoadState.Error -> "On-device Gemma 3 270M error: ${gs.message}"
                                else -> "No on-device **Gemma 3 270M** `.litertlm` model file is imported yet.\n\n• Instant offline commands (`status`, `revenue`, `arrivals`, `housekeeping`, `book ...`, `clean ...`, `ticket ...`, `increase rates by 10%`) already work right now.\n• Tap **Model Setup** above to import your licensed `.litertlm` file from Hugging Face (`google/gemma-3-270m`), or switch to **Hybrid** / **Cloud AI**."
                            }
                            repo.appendChatMessage(mode, "model", statusNote)
                            _chatState.value = AiTaskState.Idle
                            return@launch
                        }

                        runOnDeviceGemmaTurn(mode, text)
                        _chatState.value = AiTaskState.Idle
                        return@launch
                    }
                }

                // Zero-API offline Concierge support (Gemma Local mode)
                if (mode == "concierge" && engineMode == AiEngineMode.GEMMA_LOCAL) {
                    if (!skipInsertUserMessage) {
                        repo.appendChatMessage(mode, "user", text)
                    }
                    val conciergeReply = repo.answerLocalConcierge(text, roomCtx)
                    repo.appendChatMessage(mode, "model", conciergeReply)
                    _chatState.value = AiTaskState.Idle
                    return@launch
                }

                // Cloud Gemini (Firebase AI Logic) with automatic fallback to local Gemma / Local Data Engine in Hybrid mode
                try {
                    repo.sendChatMessage(
                        mode = mode,
                        userText = text,
                        conciergeRoomNumber = roomCtx,
                        skipInsertUserMessage = skipInsertUserMessage
                    ) { partial ->
                        if (partial.isNotEmpty()) {
                            _chatState.value = AiTaskState.Streaming(partial)
                        }
                    }
                    _chatState.value = AiTaskState.Idle
                } catch (cloudError: Exception) {
                    if (cloudError is CancellationException && cloudError !is TimeoutCancellationException) {
                        throw cloudError
                    }
                    if (engineMode == AiEngineMode.AUTO_HYBRID) {
                        if (mode == "concierge") {
                            val localConcierge = repo.answerLocalConcierge(text, roomCtx)
                            repo.appendChatMessage(mode, "model", "_Cloud unavailable — answered locally._\n\n$localConcierge")
                            _chatState.value = AiTaskState.Idle
                        } else if (gemmaState.value is GemmaLoadState.Ready) {
                            Log.w(TAG, "Cloud Gemini unavailable, falling back to on-device Gemma 3 270M", cloudError)
                            runOnDeviceGemmaTurn(mode, text, fallbackNote = "_Cloud unavailable — answered locally via Gemma 3 270M._\n\n")
                            _chatState.value = AiTaskState.Idle
                        } else {
                            val fallbackQuery = GemmaLocalOpsRouter.parseNaturalLanguage(text)
                                .takeIf { it !is LocalOpsActionProposal.None }
                                ?: LocalOpsActionProposal.QueryBriefing
                            val localBrief = runLocalReadQuery(fallbackQuery)
                            repo.appendChatMessage(mode, "model", "_Cloud unavailable — live offline summary below._\n\n$localBrief")
                            _chatState.value = AiTaskState.Idle
                        }
                    } else {
                        throw cloudError
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI chat timed out", e)
                lastFailedPrompt = text
                lastFailedMode = mode
                _chatState.value = AiTaskState.Error("Request timed out. Tap Retry to send again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI chat failed", e)
                lastFailedPrompt = text
                lastFailedMode = mode
                _chatState.value = AiTaskState.Error(
                    e.localizedMessage ?: "AI could not respond right now. Please retry."
                )
            }
        }
    }

    fun retryLastAiMessage() {
        val prompt = lastFailedPrompt ?: return
        val mode = lastFailedMode ?: _chatMode.value
        _chatMode.value = mode
        sendAiMessage(prompt, skipInsertUserMessage = true)
    }

    fun clearAiChat() = guardWrite {
        repo.clearChat(_chatMode.value)
        lastFailedPrompt = null
        lastFailedMode = null
        _chatState.value = AiTaskState.Idle
        _toast.tryEmit("Conversation cleared")
    }

    fun dismissChatError() {
        _chatState.value = AiTaskState.Idle
    }

    fun dismissInsightsError() {
        _insightsState.value = AiTaskState.Idle
    }

    fun autoGenerateDailyBriefingIfNeeded() {
        if (isDemoMode.value || rooms.value.isEmpty()) return
        val today = todayIso()
        if (autoBriefingAttemptedDate == today || _dailyBriefingState.value is DailyBriefingState.Loading) return
        autoBriefingAttemptedDate = today
        viewModelScope.launch {
            val cached = DailyExecutiveBriefing.fromJsonString(prefs.dailyBriefingJson.first())
            if (cached != null && cached.forDate == today) {
                if (_dailyBriefingState.value is DailyBriefingState.Idle) {
                    _dailyBriefingState.value = DailyBriefingState.Ready(cached)
                }
                return@launch
            }
            refreshDailyBriefing(isAutomatic = true)
        }
    }

    fun refreshDailyBriefing(isAutomatic: Boolean = false) {
        if (isDemoMode.value) {
            if (!isAutomatic) {
                _toast.tryEmit("View-only demo mode is active. Switch off to refresh briefing.")
            }
            return
        }
        if (_dailyBriefingState.value is DailyBriefingState.Loading) return
        val previous = cachedDailyBriefing.value
        viewModelScope.launch {
            _dailyBriefingState.value = DailyBriefingState.Loading
            try {
                val briefing = repo.generateDailyExecutiveBriefing()
                prefs.saveDailyBriefingJson(briefing.toJsonString())
                _dailyBriefingState.value = DailyBriefingState.Ready(briefing)
                if (!isAutomatic) {
                    _toast.tryEmit("Daily summary updated (${briefing.modelUsed})")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Daily executive briefing timed out", e)
                _dailyBriefingState.value = DailyBriefingState.Error(
                    message = "Gemini timed out while summarizing today's hotel data. Please try again.",
                    cached = previous
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Daily executive briefing failed", e)
                _dailyBriefingState.value = DailyBriefingState.Error(
                    message = e.localizedMessage ?: "Unable to reach Firebase AI Gemini service.",
                    cached = previous
                )
            }
        }
    }

    fun dismissDailyBriefingError() {
        val cached = cachedDailyBriefing.value
        _dailyBriefingState.value = if (cached != null) {
            DailyBriefingState.Ready(cached)
        } else {
            DailyBriefingState.Idle
        }
    }

    // --- Market Intelligence AI Actions ---
    fun runMarketIntelScan(horizonDays: Int, scenarioNote: String, mergeIntoRadar: Boolean) {
        if (isDemoMode.value) {
            _toast.tryEmit("View-only demo mode is active. Switch off to run a live scan.")
            return
        }
        if (_marketScanState.value is AiTaskState.Loading) return

        viewModelScope.launch {
            _marketScanState.value = AiTaskState.Loading
            try {
                val report = repo.runMarketIntelScan(
                    horizonDays = horizonDays,
                    scenarioNote = scenarioNote,
                    mergeIntoRadar = mergeIntoRadar,
                    actorRole = activeRole.value.displayLabel,
                    engineMode = aiEngineMode.value
                )
                prefs.saveMarketIntelJson(report.toJsonString())
                _marketScanState.value = AiTaskState.Idle
                val scanSource = if (aiEngineMode.value == AiEngineMode.GEMMA_LOCAL) "Local Engine" else "Market AI"
                _toast.tryEmit("$scanSource ${report.horizonDays}d forecast updated")
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Market scan timed out", e)
                _marketScanState.value = AiTaskState.Error("Market scan timed out. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Market scan failed", e)
                _marketScanState.value = AiTaskState.Error(
                    e.localizedMessage ?: "Unable to complete Gemini market scan."
                )
            }
        }
    }

    fun generateAiRuleForEvent(event: CityEventEntity) {
        if (isDemoMode.value) {
            _toast.tryEmit("View-only demo mode is active. Switch off to generate AI rules.")
            return
        }
        if (_pricingEventId.value != null) return

        viewModelScope.launch {
            _pricingEventId.value = event.id
            try {
                val rec = repo.generateAiRuleForEvent(
                    event = event,
                    actorRole = activeRole.value.displayLabel,
                    engineMode = aiEngineMode.value
                )
                _toast.tryEmit("AI rule created: ${rec.title} (${rec.roomType})")
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Event pricing timed out", e)
                _toast.tryEmit("Gemini timed out while pricing ${event.title}.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Event pricing failed", e)
                _toast.tryEmit(e.localizedMessage ?: "Unable to generate AI pricing rule.")
            } finally {
                _pricingEventId.value = null
            }
        }
    }

    fun askMarketAnalyst(rawQuestion: String) {
        val question = rawQuestion.trim()
        if (question.isEmpty() || _marketAnalystState.value is AiTaskState.Loading || _marketAnalystState.value is AiTaskState.Streaming) return

        _marketAnalystQuestion.value = question
        _marketAnalystReply.value = ""
        viewModelScope.launch {
            _marketAnalystState.value = AiTaskState.Loading
            try {
                val finalReply = repo.streamMarketAnalystAnswer(
                    question = question,
                    activeReport = marketIntelReport.value,
                    engineMode = aiEngineMode.value
                ) { partial ->
                    _marketAnalystReply.value = partial
                    _marketAnalystState.value = AiTaskState.Streaming(partial)
                }
                _marketAnalystReply.value = finalReply
                _marketAnalystState.value = AiTaskState.Idle
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Market analyst timed out", e)
                _marketAnalystState.value = AiTaskState.Error("Analyst request timed out. Tap Retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Market analyst failed", e)
                _marketAnalystState.value = AiTaskState.Error(
                    e.localizedMessage ?: "Gemini could not answer right now."
                )
            }
        }
    }

    fun dismissMarketScanError() {
        _marketScanState.value = AiTaskState.Idle
    }

    fun dismissMarketAnalystError() {
        _marketAnalystState.value = AiTaskState.Idle
    }

    fun clearMarketIntelReport() = guardWrite {
        prefs.clearMarketIntelJson()
        _toast.tryEmit("Saved market intelligence report cleared")
    }

    // --- OTA Channel Manager Actions ---
    fun syncAllChannels() = guardWrite(managementRoles + StaffRole.RECEPTIONIST) { role ->
        var count = 0
        updateChannelState { st ->
            val (next, c) = ChannelManagerEngine.syncAllChannels(st)
            count = c
            next
        }
        repo.recordAudit("channel.sync_all", "ChannelManager", "Synchronized $count sandbox channel(s)", role)
        _toast.tryEmit("Synced $count sandbox channels cleanly")
    }

    fun syncSingleChannel(channelId: String) = guardWrite(managementRoles + StaffRole.RECEPTIONIST) { role ->
        val name = channelState.value.connectors.firstOrNull { it.id == channelId }?.name ?: channelId
        updateChannelState { ChannelManagerEngine.syncSingleChannel(it, channelId) }
        repo.recordAudit("channel.sync", "ChannelManager", "Manual sync dispatched for $name", role)
        _toast.tryEmit("Channel sync event processed for $name")
    }

    fun runSelfHealingCycle() = guardWrite(managementRoles) { role ->
        var healed = 0
        var escalated = 0
        updateChannelState { st ->
            val (next, res) = ChannelManagerEngine.runSelfHealingCycle(st)
            healed = res.first
            escalated = res.second
            next
        }
        repo.recordAudit("channel.self_heal", "ChannelManager", "Self-healing cycle: $healed healed, $escalated escalated", role)
        _toast.tryEmit("Self-healed $healed event(s) · $escalated need manual attention")
    }

    fun toggleChannelPause(channelId: String) = guardWrite(managementRoles) { role ->
        val name = channelState.value.connectors.firstOrNull { it.id == channelId }?.name ?: channelId
        updateChannelState { ChannelManagerEngine.toggleChannelPause(it, channelId) }
        repo.recordAudit("channel.pause_toggle", "ChannelManager", "Toggled pause state for $name", role)
    }

    fun refreshChannelAuth(channelId: String) = guardWrite(managementRoles) { role ->
        val name = channelState.value.connectors.firstOrNull { it.id == channelId }?.name ?: channelId
        updateChannelState { ChannelManagerEngine.refreshChannelAuth(it, channelId) }
        repo.recordAudit("channel.auth_renew", "ChannelManager", "Renewed sandbox token for $name", role)
        _toast.tryEmit("Sandbox credentials refreshed & queue replayed")
    }

    fun updateChannelCommercials(channelId: String, commPct: Double, markupPct: Double, promoPct: Double) = guardWrite(managementRoles) { role ->
        val name = channelState.value.connectors.firstOrNull { it.id == channelId }?.name ?: channelId
        updateChannelState { ChannelManagerEngine.updateChannelCommercials(it, channelId, commPct, markupPct, promoPct) }
        repo.recordAudit("channel.terms", "ChannelManager", "Updated $name terms: comm ${commPct.toInt()}%, markup ${markupPct.toInt()}%, promo ${promoPct.toInt()}%", role)
        _toast.tryEmit("Channel commercial terms updated")
    }

    fun updateInventoryProtection(config: InventoryProtectionConfig) = guardWrite(managementRoles) { role ->
        updateChannelState { ChannelManagerEngine.updateProtection(it, config) }
        repo.recordAudit(
            "inventory.protection",
            "ChannelManager",
            "Buffer=${config.safetyBufferRooms} rms, EmergencyStopSell=${config.emergencyStopSell}",
            role
        )
        if (config.emergencyStopSell) _toast.tryEmit("Emergency Stop-Sell activated across all channels")
    }

    fun bulkUpdateRates(
        roomType: String,
        dayIndices: Set<Int>,
        fixedRate: Double?,
        deltaPct: Double?,
        minStay: Int?,
        stopSell: Boolean?,
        cta: Boolean?,
        ctd: Boolean?,
        mealPlan: String?,
        summary: String
    ) = guardWrite(managementRoles) { role ->
        updateChannelState {
            ChannelManagerEngine.bulkUpdateRates(
                state = it,
                roomTypeFilter = roomType,
                dayIndices = dayIndices,
                newFixedRate = fixedRate,
                rateDeltaPct = deltaPct,
                minStay = minStay,
                stopSell = stopSell,
                cta = cta,
                ctd = ctd,
                mealPlan = mealPlan,
                actor = role,
                summary = summary
            )
        }
        repo.recordAudit("rate.bulk_update", "RateCalendar", summary, role)
        _toast.tryEmit("Rates updated & versioned outbox pushed")
    }

    fun undoLastRateChange() = guardWrite(managementRoles) { role ->
        var undone: String? = null
        updateChannelState { st ->
            val (next, label) = ChannelManagerEngine.undoLastRateChange(st)
            undone = label
            next
        }
        if (undone != null) {
            repo.recordAudit("rate.undo", "RateCalendar", "Reverted rate change: $undone", role)
        }
        _toast.tryEmit(if (undone != null) "Reverted: $undone" else "No rate history to undo")
    }

    fun approveMapping(mappingId: String, newStatus: String) = guardWrite(managementRoles) { role ->
        updateChannelState { ChannelManagerEngine.approveOrResolveMapping(it, mappingId, newStatus) }
        repo.recordAudit("mapping.$newStatus", "ChannelManager", "Room mapping $mappingId set to $newStatus", role)
        _toast.tryEmit("Mapping updated to $newStatus")
    }

    fun runAiMappingAudit() {
        if (isDemoMode.value) {
            _toast.tryEmit("View-only demo mode is active.")
            return
        }
        if (_mappingAuditBusy.value) return
        viewModelScope.launch {
            _mappingAuditBusy.value = true
            try {
                val updates = repo.auditOtaMappingsWithAi(channelState.value, aiEngineMode.value)
                if (updates.isNotEmpty()) {
                    updateChannelState { st ->
                        st.copy(mappings = st.mappings.map { updates[it.id] ?: it })
                    }
                    val auditSource = if (aiEngineMode.value == AiEngineMode.GEMMA_LOCAL) "Local Audit" else "AI Audit"
                    repo.recordAudit("mapping.ai_audit", "ChannelManager", "$auditSource checked ${updates.size} OTA room mapping(s)", activeRole.value.displayLabel)
                    _toast.tryEmit("$auditSource checked ${updates.size} room mapping(s)")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI mapping audit failed", e)
                _toast.tryEmit(e.localizedMessage ?: "AI mapping audit failed.")
            } finally {
                _mappingAuditBusy.value = false
            }
        }
    }

    fun retrySyncEvent(eventId: String) = guardWrite(managementRoles) { role ->
        updateChannelState { ChannelManagerEngine.retrySyncEvent(it, eventId) }
        repo.recordAudit("channel.retry_event", "ChannelManager", "Retried outbox event $eventId", role)
        _toast.tryEmit("Retry triggered for outbox event")
    }

    fun addPromotion(promo: PromotionRule) = guardWrite(managementRoles) { role ->
        updateChannelState { ChannelManagerEngine.addPromotion(it, promo) }
        repo.recordAudit("promo.create", "ChannelManager", "Created promo '${promo.title}' on ${promo.channelName} (${promo.discountPct}%)", role)
        _toast.tryEmit("Promotion '${promo.title}' saved")
    }

    fun togglePromotion(promoId: String) = guardWrite(managementRoles) { role ->
        updateChannelState { ChannelManagerEngine.togglePromotion(it, promoId) }
        repo.recordAudit("promo.toggle", "ChannelManager", "Toggled promotion $promoId", role)
    }

    fun resolveParityAlert(alertId: String) = guardWrite(managementRoles) { role ->
        updateChannelState { ChannelManagerEngine.resolveParityAlert(it, alertId) }
        repo.recordAudit("parity.resolve", "ChannelManager", "Resolved rate parity alert $alertId", role)
        _toast.tryEmit("Rate parity alert resolved")
    }

    fun reconcileSettlement(settlementId: String) = guardWrite(financeRoles) { role ->
        updateChannelState { ChannelManagerEngine.reconcileSettlement(it, settlementId) }
        repo.recordAudit("finance.reconcile", "ChannelManager", "Reconciled OTA settlement $settlementId", role)
        _toast.tryEmit("Settlement marked reconciled")
    }

    fun diagnoseChannelWithAi(channelId: String) {
        val state = channelState.value
        val connector = state.connectors.firstOrNull { it.id == channelId } ?: return
        val recent = state.syncQueue.filter { it.channelId == channelId }
        _channelDiagTitle.value = "${connector.name} · ${connector.health.label}"
        _channelDiagBody.value = ""
        viewModelScope.launch {
            _channelDiagState.value = AiTaskState.Loading
            try {
                val reply = repo.diagnoseChannelWithAi(connector, recent, aiEngineMode.value) { partial ->
                    _channelDiagBody.value = partial
                    _channelDiagState.value = AiTaskState.Streaming(partial)
                }
                _channelDiagBody.value = reply
                _channelDiagState.value = AiTaskState.Idle
            } catch (e: TimeoutCancellationException) {
                _channelDiagState.value = AiTaskState.Error("Diagnostic timed out. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _channelDiagState.value = AiTaskState.Error(e.localizedMessage ?: "Diagnosis failed.")
            }
        }
    }

    fun dismissChannelDiag() {
        _channelDiagTitle.value = ""
        _channelDiagBody.value = ""
        _channelDiagState.value = AiTaskState.Idle
    }

    fun interpretOpsCommand(rawText: String) {
        val text = rawText.trim()
        if (text.isEmpty() || _opsCommandState.value is AiTaskState.Loading) return
        _opsPreview.value = null
        _opsExecutionOutput.value = ""
        viewModelScope.launch {
            _opsCommandState.value = AiTaskState.Loading
            try {
                val names = channelState.value.connectors.map { it.name }
                val preview = repo.interpretOpsCommandWithAi(text, names, aiEngineMode.value)
                _opsPreview.value = preview
                _opsCommandState.value = AiTaskState.Idle
            } catch (e: TimeoutCancellationException) {
                _opsCommandState.value = AiTaskState.Error("Command analysis timed out. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _opsCommandState.value = AiTaskState.Error(e.localizedMessage ?: "Could not interpret command.")
            }
        }
    }

    fun confirmAndExecuteOpsPreview() {
        val preview = _opsPreview.value ?: return
        val isMutation = preview.actionType in setOf("RATE_ADJUST", "STOP_SELL", "OPEN_SELL", "UNDO_RATE")
        if (isMutation) {
            if (isDemoMode.value) {
                _toast.tryEmit("View-only demo mode is active. Switch off to execute AI changes.")
                return
            }
            if (activeRole.value !in managementRoles) {
                _toast.tryEmit("Permission denied: ${activeRole.value.displayLabel} cannot execute AI rate/inventory changes.")
                return
            }
        }
        _opsPreview.value = null
        val st = channelState.value
        val sampleBar = rooms.value.map { it.nightlyRate }.average().takeIf { !it.isNaN() } ?: 6800.0
        when (preview.actionType) {
            "RATE_ADJUST" -> {
                val days = (preview.dayOffset until (preview.dayOffset + preview.daysCount).coerceAtMost(7)).toSet().ifEmpty { setOf(4, 5) }
                bulkUpdateRates(
                    roomType = preview.roomType,
                    dayIndices = days,
                    fixedRate = null,
                    deltaPct = preview.rateDeltaPct,
                    minStay = null, stopSell = null, cta = null, ctd = null, mealPlan = null,
                    summary = "AI Ops: ${if (preview.rateDeltaPct >= 0) "+" else ""}${preview.rateDeltaPct.toInt()}% on ${preview.roomType}"
                )
                _opsExecutionOutput.value = "Executed rate adjustment (${if (preview.rateDeltaPct >= 0) "+" else ""}${preview.rateDeltaPct.toInt()}%) on ${preview.roomType}. Saved undo snapshot & broadcast to connected channels."
            }
            "STOP_SELL", "OPEN_SELL" -> {
                val isStop = preview.actionType == "STOP_SELL"
                val days = (preview.dayOffset until (preview.dayOffset + preview.daysCount).coerceAtMost(7)).toSet().ifEmpty { setOf(1) }
                bulkUpdateRates(
                    roomType = preview.roomType,
                    dayIndices = days,
                    fixedRate = null, deltaPct = null, minStay = null,
                    stopSell = isStop, cta = null, ctd = null, mealPlan = null,
                    summary = "AI Ops: ${if (isStop) "Stop-Sell" else "Open-Sell"} ${preview.roomType}"
                )
                _opsExecutionOutput.value = "${if (isStop) "Closed" else "Reopened"} ${preview.roomType} for selected day(s) & queued channel updates."
            }
            "UNDO_RATE" -> {
                undoLastRateChange()
                _opsExecutionOutput.value = "Triggered undo to previous rate calendar version."
            }
            "DIAGNOSE_CHANNEL" -> {
                val match = st.connectors.firstOrNull { it.name.equals(preview.targetChannelName, ignoreCase = true) }
                    ?: st.connectors.firstOrNull { it.health != com.aistudio.aihotelos.data.ConnectorHealth.SYNCHRONIZED }
                    ?: st.connectors.first()
                diagnoseChannelWithAi(match.id)
                _opsExecutionOutput.value = "Running live Gemini SRE diagnostics on ${match.name}..."
            }
            "PROFIT_REPORT" -> {
                _opsExecutionOutput.value = ChannelManagerEngine.buildChannelProfitSummary(st, sampleBar)
            }
            "ARRIVALS_REPORT" -> {
                val tomorrow = dayOffsetIso(1)
                val today = dayOffsetIso(0)
                val arrivals = reservations.value.filter { (it.checkIn == tomorrow || it.checkIn == today) && it.status != "cancelled" }
                _opsExecutionOutput.value = if (arrivals.isEmpty()) {
                    "No confirmed arrivals scheduled for today or tomorrow."
                } else {
                    "Upcoming Arrivals:\n" + arrivals.joinToString("\n") { "• ${it.guestName} — Rm ${it.roomNumber ?: "TBA"} (${it.checkIn}, ${it.status})" }
                }
            }
            "RECONCILE" -> {
                val open = st.settlements.filter { it.status != "Matched" }
                _opsExecutionOutput.value = if (open.isEmpty()) {
                    "All OTA settlements are cleanly reconciled."
                } else {
                    "Open Financial Discrepancies / Payouts:\n" + open.joinToString("\n") {
                        "• ${it.channelName} #${it.bookingRef}: Expected ${formatInr(it.expectedNetInr)} vs Settled ${formatInr(it.settledNetInr)} [${it.status}]"
                    }
                }
            }
            else -> {
                _opsExecutionOutput.value = preview.summary.ifBlank { "Command reviewed — no inventory changes applied." }
            }
        }
    }

    fun dismissOpsPreview() {
        _opsPreview.value = null
        _opsCommandState.value = AiTaskState.Idle
    }

    // --- WhatsApp Business Hub & Bot Engine ---
    private suspend fun updateWhatsAppState(transform: (WhatsAppHubState) -> WhatsAppHubState) {
        whatsAppMutex.withLock {
            val current = whatsAppState.value
            val next = transform(current).copy(lastUpdatedMs = System.currentTimeMillis())
            prefs.saveWhatsAppHubJson(next.toJsonString())
        }
    }

    fun saveWhatsAppConfig(config: WhatsAppConfig) = guardWrite(managementRoles) { role ->
        val cleanedPhone = WhatsAppBotEngine.normalizePhoneDigits(config.businessPhoneDigits)
        val cleanedUrl = config.webhookEndpointUrl.trim()
        require(cleanedUrl.isEmpty() || cleanedUrl.startsWith("https://")) {
            "Webhook URL must use HTTPS."
        }
        updateWhatsAppState {
            it.copy(
                config = config.copy(
                    businessDisplayName = config.businessDisplayName.trim().ifBlank { "Horizon Grand Heritage Hotel" },
                    businessPhoneDigits = cleanedPhone,
                    phoneNumberId = config.phoneNumberId.trim(),
                    wabaId = config.wabaId.trim(),
                    webhookEndpointUrl = cleanedUrl
                )
            )
        }
        repo.recordAudit("whatsapp.config", "WhatsApp", "Updated WhatsApp Business config & notification rules", role)
        _toast.tryEmit("WhatsApp settings saved")
    }

    fun addWhatsAppAuthorizedContact(label: String, phoneRaw: String, role: StaffRole) = guardWrite(managementRoles) { actor ->
        val cleanLabel = label.trim()
        require(cleanLabel.isNotEmpty()) { "Contact label is required." }
        val digits = WhatsAppBotEngine.normalizePhoneDigits(phoneRaw)
        require(digits.length in 8..15) { "Enter a valid phone number with country code (8–15 digits)." }
        updateWhatsAppState { st ->
            val filtered = st.config.authorizedContacts.filterNot {
                WhatsAppBotEngine.normalizePhoneDigits(it.phoneE164Digits) == digits || (!it.active && it.phoneE164Digits.isBlank())
            }
            val added = WhatsAppAuthorizedContact(
                label = cleanLabel,
                phoneE164Digits = digits,
                role = role,
                receiveBriefings = true,
                active = true
            )
            st.copy(config = st.config.copy(authorizedContacts = filtered + added))
        }
        repo.recordAudit("whatsapp.contact_add", "WhatsApp", "Authorized WhatsApp contact '$cleanLabel' ($role)", actor)
        _toast.tryEmit("Authorized $cleanLabel (${role.displayLabel})")
    }

    fun removeWhatsAppAuthorizedContact(contactId: String) = guardWrite(managementRoles) { actor ->
        updateWhatsAppState { st ->
            st.copy(
                config = st.config.copy(
                    authorizedContacts = st.config.authorizedContacts.filterNot { it.id == contactId }
                )
            )
        }
        repo.recordAudit("whatsapp.contact_remove", "WhatsApp", "Removed authorized WhatsApp contact $contactId", actor)
        _toast.tryEmit("Contact removed")
    }

    fun toggleWhatsAppContactBriefing(contactId: String) = guardWrite(managementRoles) { actor ->
        updateWhatsAppState { st ->
            st.copy(
                config = st.config.copy(
                    authorizedContacts = st.config.authorizedContacts.map {
                        if (it.id == contactId) it.copy(receiveBriefings = !it.receiveBriefings) else it
                    }
                )
            )
        }
        repo.recordAudit("whatsapp.briefing_toggle", "WhatsApp", "Toggled briefing preference for $contactId", actor)
    }

    fun logOutboundWhatsAppDispatch(
        targetPhone: String,
        targetLabel: String,
        message: String,
        actionTag: String
    ) {
        viewModelScope.launch {
            val digits = WhatsAppBotEngine.normalizePhoneDigits(targetPhone)
            updateWhatsAppState { st ->
                val msg = WhatsAppChatMessage(
                    direction = "outbound",
                    senderPhone = digits,
                    senderLabel = "To: ${targetLabel.ifBlank { if (digits.isNotBlank()) "+$digits" else "WhatsApp Recipient" }}",
                    channelMode = if (actionTag.contains("BRIEF", ignoreCase = true)) "owner" else "guest",
                    text = message,
                    actionTag = actionTag,
                    deliveryStatus = "Launched"
                )
                st.copy(messages = (st.messages + msg).takeLast(120))
            }
            repo.recordAudit("whatsapp.launch", "WhatsApp", "Opened WhatsApp ($actionTag) for ${targetLabel.ifBlank { digits }}", activeRole.value.displayLabel)
        }
    }

    fun clearWhatsAppHistory() = guardWrite(managementRoles) { actor ->
        updateWhatsAppState { st ->
            st.copy(messages = WhatsAppHubState.createDefaultState().messages)
        }
        repo.recordAudit("whatsapp.clear_history", "WhatsApp", "Cleared WhatsApp sandbox transcript", actor)
        _toast.tryEmit("WhatsApp chat log cleared")
    }

    fun sendWhatsAppBotMessage(
        senderPhoneRaw: String,
        requestedMode: String,
        rawText: String
    ) {
        val text = rawText.trim()
        if (text.isEmpty() || _whatsAppBusy.value) return

        val currentState = whatsAppState.value
        val digits = WhatsAppBotEngine.normalizePhoneDigits(senderPhoneRaw)
        val matchedContact = WhatsAppBotEngine.resolveAuthorizedContact(currentState.config, digits)
        val isOwnerVerified = requestedMode == "owner" && (matchedContact != null || activeRole.value in managementRoles)
        val effectiveRole = matchedContact?.role ?: if (isOwnerVerified) activeRole.value else null
        val senderLabel = when {
            matchedContact != null -> "${matchedContact.label} (${matchedContact.role.displayLabel})"
            isOwnerVerified -> "Owner Console (${activeRole.value.displayLabel})"
            digits.isNotBlank() -> "Guest (+$digits)"
            else -> "Guest Preview"
        }
        val effectiveMode = if (isOwnerVerified) "owner" else "guest"

        viewModelScope.launch {
            _whatsAppBusy.value = true
            try {
                val inbound = WhatsAppChatMessage(
                    direction = "inbound",
                    senderPhone = digits,
                    senderLabel = senderLabel,
                    channelMode = effectiveMode,
                    text = text,
                    actionTag = if (isOwnerVerified) "INBOUND_OWNER" else "INBOUND_GUEST",
                    deliveryStatus = "Sandbox"
                )
                updateWhatsAppState { it.copy(messages = (it.messages + inbound).takeLast(120)) }

                val today = dayOffsetIso(0)
                val prop = propertyConfig.value
                val propName = prop?.propertyName ?: "Horizon Grand Heritage Hotel"
                val liveRooms = repo.getAllRoomsSnapshot()
                val liveRes = reservations.value
                val liveInv = invoices.value
                val liveHk = housekeepingTasks.value
                val liveMaint = maintenanceTickets.value
                val liveDining = diningOrders.value
                val liveMenu = menuItems.value
                val liveInsights = aiInsights.value
                val liveChannels = channelState.value

                val intent = WhatsAppBotEngine.parseIntent(text, isOwnerMode = isOwnerVerified)
                var tag = intent::class.simpleName ?: "REPLY"
                var delivery = "Sandbox"

                val replyText: String = when (intent) {
                    WhatsAppIntent.Help -> WhatsAppBotEngine.ownerHelpText()
                    WhatsAppIntent.GuestHelp -> WhatsAppBotEngine.guestHelpText(propName)
                    is WhatsAppIntent.GuestPrivacyDenied -> {
                        delivery = "Denied"
                        "For guest privacy and hotel security, I cannot share internal data (${intent.topic}) over a guest WhatsApp chat. Ask about room *availability*, *menu*, *wifi <RoomNo>*, or your own *booking <REF>*."
                    }
                    WhatsAppIntent.StatusBriefing -> WhatsAppBotEngine.buildOwnerDailyBriefing(
                        propName, today, liveRooms, liveRes, liveInv, liveHk, liveMaint, liveDining, liveChannels, liveInsights
                    )
                    WhatsAppIntent.RevenueReport -> {
                        val paid = liveInv.filter { it.status == "paid" }.sumOf { it.totalAmount }
                        val open = liveInv.filter { it.status == "open" }.sumOf { it.totalAmount }
                        val gstTotal = liveInv.filter { it.status == "paid" || it.status == "open" }.sumOf { it.gstAmount }
                        buildString {
                            appendLine("*Revenue & GST Snapshot*")
                            appendLine("• Collected (Paid): *${formatInr(paid)}*")
                            appendLine("• Open Folios: ${formatInr(open)}")
                            appendLine("• Total GST (Paid + Open): ${formatInr(gstTotal)}")
                            append("• Invoices Count: ${liveInv.size} (${liveInv.count { it.status == "open" }} open)")
                        }
                    }
                    WhatsAppIntent.ArrivalsReport -> {
                        val arr = liveRes.filter { it.checkIn == today && it.status != "cancelled" }
                        if (arr.isEmpty()) "No arrivals scheduled for today ($today)."
                        else "*Today's Arrivals ($today)*\n" + arr.joinToString("\n") {
                            "• ${it.guestName} — Rm ${it.roomNumber ?: "TBA"} (${it.reference}, ${it.status})"
                        }
                    }
                    WhatsAppIntent.DeparturesReport -> {
                        val dep = liveRes.filter { it.checkOut == today && it.status != "cancelled" }
                        if (dep.isEmpty()) "No departures scheduled for today ($today)."
                        else "*Today's Departures ($today)*\n" + dep.joinToString("\n") {
                            "• ${it.guestName} — Rm ${it.roomNumber ?: "TBA"} (${it.reference}, ${it.status})"
                        }
                    }
                    WhatsAppIntent.HousekeepingReport -> {
                        val pending = liveHk.filter { it.status == "Pending" || it.status == "In Progress" }
                        if (pending.isEmpty()) "All housekeeping tasks are cleared!"
                        else "*Pending Housekeeping (${pending.size})*\n" + pending.take(8).joinToString("\n") {
                            "• Rm ${it.roomNumber} · ${it.taskType} [${it.priority}] — ${it.status}"
                        }
                    }
                    WhatsAppIntent.MaintenanceReport -> {
                        val open = liveMaint.filter { it.status != "Resolved" }
                        if (open.isEmpty()) "No open maintenance tickets."
                        else "*Open Maintenance (${open.size})*\n" + open.take(8).joinToString("\n") {
                            "• Rm ${it.roomNumber} · ${it.title} [${it.priority}] — ${it.status}"
                        }
                    }
                    WhatsAppIntent.RoomsReport -> {
                        val lines = liveRooms.sortedBy { it.number }.take(12).joinToString("\n") {
                            "• Rm ${it.number} (${it.roomType}): ${it.status} / ${it.cleanliness} — ${formatInr(it.nightlyRate)}"
                        }
                        "*Room Inventory (${liveRooms.size} total)*\n$lines"
                    }
                    WhatsAppIntent.OtaHealthReport -> {
                        val sync = liveChannels.connectors.count { it.health == com.aistudio.aihotelos.data.ConnectorHealth.SYNCHRONIZED }
                        val alerts = liveChannels.connectors.filter {
                            it.health != com.aistudio.aihotelos.data.ConnectorHealth.SYNCHRONIZED &&
                                it.health != com.aistudio.aihotelos.data.ConnectorHealth.PAUSED
                        }
                        buildString {
                            appendLine("*OTA Channel Manager (Sandbox)*")
                            appendLine("• Healthy: $sync / ${liveChannels.connectors.size} connectors")
                            if (alerts.isEmpty()) {
                                append("• Alerts: None")
                            } else {
                                appendLine("• Needs Attention (${alerts.size}):")
                                alerts.take(6).forEach { appendLine("  - ${it.name}: ${it.health.label}") }
                            }
                        }.trim()
                    }
                    WhatsAppIntent.InsightsReport -> {
                        if (liveInsights.isEmpty()) {
                            "No daily insights generated yet. Tap 'Refresh AI Insights' on Dashboard or ask me a natural question here."
                        } else {
                            "*Latest AI Executive Insights*\n" + liveInsights.take(4).joinToString("\n\n") {
                                "• *${it.title}* (${it.severity})\n  ${it.body}"
                            }
                        }
                    }
                    WhatsAppIntent.GuestAvailability -> WhatsAppBotEngine.formatGuestAvailability(liveRooms)
                    WhatsAppIntent.GuestMenuInfo -> {
                        val avail = liveMenu.filter { it.isAvailable }
                        if (avail.isEmpty()) "Dining menu is currently unavailable. Please contact Front Desk."
                        else "*In-Room Dining Menu*\n" + avail.take(10).joinToString("\n") {
                            "• ${it.name} [${it.dietaryTag}] — ${formatInr(it.price)}"
                        }
                    }
                    is WhatsAppIntent.GuestWifiInfo -> {
                        val rm = intent.roomNumber?.let { n -> liveRooms.firstOrNull { it.number == n } }
                        if (prop == null || prop.wifiSsid.isBlank()) {
                            "Wi-Fi credentials are not configured yet. Please contact Front Desk."
                        } else if (isOwnerVerified && rm != null) {
                            val pw = prop.wifiPassword.takeIf { it.isNotBlank() } ?: "Not configured"
                            "*Guest Wi-Fi (Room ${rm.number})*\n• Network: *${prop.wifiSsid}*\n• Password: $pw\n• Security: ${prop.wifiSecurity}"
                        } else {
                            "Guest Wi-Fi network is *${prop.wifiSsid}* (${prop.wifiSecurity}). For your security, please verify your stay at Front Desk to receive the password."
                        }
                    }
                    is WhatsAppIntent.GuestBookingLookup -> {
                        val match = liveRes.firstOrNull { it.reference.equals(intent.referenceOrHint, ignoreCase = true) }
                        if (match == null) {
                            "No reservation found for reference '${intent.referenceOrHint}'. Double-check your HGH code or call Front Desk."
                        } else {
                            buildString {
                                appendLine("*Reservation Status*")
                                appendLine("Ref: *${match.reference}*")
                                appendLine("Status: *${match.status.replace('_', ' ').uppercase()}*")
                                appendLine("Room: ${match.roomNumber ?: "TBA"} (${match.roomType})")
                                append("Stay: ${match.checkIn} to ${match.checkOut}")
                            }
                        }
                    }
                    is WhatsAppIntent.GuestHousekeepingRequest -> {
                        if (isDemoMode.value) {
                            delivery = "Denied"
                            "View-only demo mode is active. Disable it in Suite settings to dispatch housekeeping requests."
                        } else {
                            val rm = liveRooms.firstOrNull { it.number == intent.roomNumber }
                            if (rm == null) {
                                "Room ${intent.roomNumber} not found. Please verify your room number."
                            } else {
                                repo.addHousekeepingTask(rm.number, "Guest Request", "High", "Unassigned", "WhatsApp: ${intent.note}", "WhatsApp Guest")
                                "Housekeeping request logged for *Room ${rm.number}*: \"${intent.note}\". Our team will attend shortly!"
                            }
                        }
                    }
                    is WhatsAppIntent.MarkRoomClean -> {
                        if (isDemoMode.value || effectiveRole == null || effectiveRole !in roomOpsRoles) {
                            delivery = "Denied"
                            "Permission denied: Active role cannot update room housekeeping status."
                        } else {
                            val rm = liveRooms.firstOrNull { it.number == intent.roomNumber }
                            if (rm == null) "Room ${intent.roomNumber} was not found."
                            else {
                                val nextStatus = if (rm.status == "cleaning") "available" else rm.status
                                repo.updateRoomStatus(rm, nextStatus, "clean", "WhatsApp (${effectiveRole.displayLabel})")
                                "Updated *Room ${rm.number}* -> status *$nextStatus*, cleanliness *clean*."
                            }
                        }
                    }
                    is WhatsAppIntent.CreateMaintTicket -> {
                        if (isDemoMode.value || effectiveRole == null || effectiveRole !in maintRoles) {
                            delivery = "Denied"
                            "Permission denied: Active role cannot create maintenance tickets."
                        } else {
                            val rm = liveRooms.firstOrNull { it.number == intent.roomNumber }
                            if (rm == null) "Room ${intent.roomNumber} was not found."
                            else {
                                repo.addMaintenanceTicket(
                                    title = intent.issue.take(80),
                                    roomNumber = rm.number,
                                    category = "General",
                                    priority = "High",
                                    assignedTo = "Engineering Team",
                                    holdRoom = false,
                                    notes = "Created via WhatsApp by $senderLabel",
                                    actorRole = "WhatsApp (${effectiveRole.displayLabel})"
                                )
                                "Maintenance ticket raised for *Room ${rm.number}*: \"${intent.issue}\"."
                            }
                        }
                    }
                    is WhatsAppIntent.BookRoom -> {
                        if (isDemoMode.value) {
                            delivery = "Denied"
                            "View-only demo mode is active. Switch off in Suite settings to create WhatsApp bookings."
                        } else if (isOwnerVerified && (effectiveRole == null || effectiveRole !in frontDeskRoles)) {
                            delivery = "Denied"
                            "Permission denied: ${effectiveRole?.displayLabel ?: "This role"} cannot create bookings."
                        } else {
                            val rm = liveRooms.firstOrNull { it.number == intent.roomNumber }
                            if (rm == null) {
                                "Room ${intent.roomNumber} not found. Send *rooms* or *availability* to see valid room numbers."
                            } else {
                                val actor = if (isOwnerVerified) "WhatsApp (${effectiveRole?.displayLabel})" else "WhatsApp Guest"
                                val guest = repo.findOrCreateWhatsAppGuest(intent.guestName, digits, actor)
                                val created = repo.createReservation(
                                    guest = guest,
                                    room = rm,
                                    checkIn = intent.checkInIso,
                                    checkOut = intent.checkOutIso,
                                    adults = rm.capacity.coerceAtMost(2),
                                    children = 0,
                                    source = "whatsapp",
                                    notes = "Booked via WhatsApp chat ($senderLabel)",
                                    actorRole = actor
                                )
                                val refreshedRooms = repo.getAllRoomsSnapshot()
                                updateChannelState {
                                    ChannelManagerEngine.publishReservationInventoryEvent(it, created.reference, "WhatsApp Booking", refreshedRooms)
                                }
                                val nights = nightsBetween(created.checkIn, created.checkOut)
                                val gst = calculateHospitalityGst(rm.nightlyRate, nights)
                                tag = "BOOKING_CREATED"
                                buildString {
                                    appendLine("*Booking Confirmed via WhatsApp*")
                                    appendLine("Ref: *${created.reference}* (${created.status.replace('_', ' ').uppercase()})")
                                    appendLine("Guest: ${created.guestName}")
                                    appendLine("Room: ${rm.number} · ${rm.roomType}")
                                    appendLine("Dates: ${created.checkIn} -> ${created.checkOut} ($nights night(s))")
                                    appendLine("Total incl. ${gst.taxRatePercent}% GST: *${formatInr(gst.totalWithTax)}*")
                                    append("Inventory synced to local Channel Manager outbox.")
                                }
                            }
                        }
                    }
                    is WhatsAppIntent.AskGemini -> {
                        tag = if (aiEngineMode.value == AiEngineMode.GEMMA_LOCAL) {
                            if (isOwnerVerified) "LOCAL_OWNER" else "LOCAL_GUEST"
                        } else {
                            if (isOwnerVerified) "AI_OWNER" else "AI_GUEST"
                        }
                        repo.askWhatsAppGemini(
                            isOwnerVerified = isOwnerVerified,
                            senderLabel = senderLabel,
                            prompt = intent.prompt,
                            roomNumberHint = null,
                            engineMode = aiEngineMode.value,
                            channelState = channelState.value
                        )
                    }
                }

                val outbound = WhatsAppChatMessage(
                    direction = "outbound",
                    senderPhone = digits,
                    senderLabel = "Hotel AI OS Bot",
                    channelMode = effectiveMode,
                    text = replyText,
                    actionTag = tag,
                    deliveryStatus = delivery
                )
                updateWhatsAppState { it.copy(messages = (it.messages + outbound).takeLast(120)) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val errMsg = WhatsAppChatMessage(
                    direction = "outbound",
                    senderPhone = digits,
                    senderLabel = "Hotel AI OS Bot",
                    channelMode = effectiveMode,
                    text = "Could not complete request: ${e.localizedMessage ?: "Please retry or check inputs."}",
                    actionTag = "ERROR",
                    deliveryStatus = "Denied"
                )
                updateWhatsAppState { it.copy(messages = (it.messages + errMsg).takeLast(120)) }
            } finally {
                _whatsAppBusy.value = false
            }
        }
    }

    // --- On-Device Gemma 3 270M & Hybrid AI Manager Controls ---
    fun setAiEngineMode(mode: AiEngineMode) = viewModelScope.launch {
        prefs.setAiEngineMode(mode)
        _toast.tryEmit("AI Manager engine set to ${mode.displayLabel}")
    }

    fun importGemmaModel(uri: Uri) = viewModelScope.launch {
        val result = gemmaManager.importModelFromUri(uri)
        result.onSuccess { meta ->
            _toast.tryEmit("Imported ${meta.fileName} (${String.format("%.1f", meta.sizeMb)} MB)")
        }.onFailure { err ->
            _toast.tryEmit(err.localizedMessage ?: "Could not import model file.")
        }
    }

    fun reloadGemmaModel() = viewModelScope.launch {
        gemmaManager.reloadModel()
    }

    fun removeGemmaModel() = viewModelScope.launch {
        gemmaManager.removeModel()
        _toast.tryEmit("Removed local Gemma 3 270M model file")
    }

    fun dismissLocalOpsProposal() {
        _pendingLocalOpsProposal.value = null
    }

    fun confirmLocalOpsProposal() {
        val pending = _pendingLocalOpsProposal.value ?: return
        guardWrite(pending.requiredRoles) { actor ->
            _pendingLocalOpsProposal.value = null
            val freshRooms = repo.getAllRoomsSnapshot()
            val message = when (val p = pending.proposal) {
                is LocalOpsActionProposal.BookRoom -> {
                    val room = freshRooms.firstOrNull { it.number == p.roomNumber }
                        ?: error("Room ${p.roomNumber} not found.")
                    val guest = repo.findOrCreateWhatsAppGuest(p.guestName, "", actor)
                    val created = repo.createReservation(
                        guest = guest,
                        room = room,
                        checkIn = p.checkInIso,
                        checkOut = p.checkOutIso,
                        adults = 2,
                        children = 0,
                        source = "AI Manager",
                        notes = "Created via ${pending.sourceBadge} (confirmed by $actor)",
                        actorRole = actor
                    )
                    val afterRooms = repo.getAllRoomsSnapshot()
                    updateChannelState { st ->
                        ChannelManagerEngine.publishReservationInventoryEvent(st, created.reference, "AI Manager Booking", afterRooms)
                    }
                    val nights = nightsBetween(created.checkIn, created.checkOut)
                    val gst = calculateHospitalityGst(created.nightlyRate, nights)
                    "**Reservation Confirmed — ${created.reference}**\n• Guest: **${created.guestName}** · Rm ${created.roomNumber}\n• Stay: ${created.checkIn} → ${created.checkOut} ($nights night(s))\n• Total incl. ${gst.taxRatePercent}% GST: **${formatInr(gst.totalWithTax)}**"
                }
                is LocalOpsActionProposal.CheckInRoom -> {
                    val today = dayOffsetIso(0)
                    val res = reservations.value.firstOrNull {
                        it.roomNumber == p.roomNumber && it.status in setOf("confirmed", "pending") && it.checkIn <= today
                    } ?: reservations.value.firstOrNull {
                        it.roomNumber == p.roomNumber && it.status in setOf("confirmed", "pending")
                    } ?: error("No confirmed/pending reservation found for Room ${p.roomNumber}.")
                    repo.updateReservationStatus(res, "checked_in", actor)
                    val afterRooms = repo.getAllRoomsSnapshot()
                    updateChannelState { st ->
                        ChannelManagerEngine.publishReservationInventoryEvent(st, res.reference, "AI Check-In", afterRooms)
                    }
                    "**Checked In** — Rm ${res.roomNumber} · **${res.guestName}** (${res.reference})"
                }
                is LocalOpsActionProposal.CheckOutRoom -> {
                    val res = reservations.value.firstOrNull {
                        it.roomNumber == p.roomNumber && it.status == "checked_in"
                    } ?: error("No active checked-in stay found for Room ${p.roomNumber}.")
                    repo.updateReservationStatus(res, "checked_out", actor)
                    val afterRooms = repo.getAllRoomsSnapshot()
                    updateChannelState { st ->
                        ChannelManagerEngine.publishReservationInventoryEvent(st, res.reference, "AI Check-Out", afterRooms)
                    }
                    "**Checked Out** — Rm ${res.roomNumber} · **${res.guestName}** (${res.reference}). Room queued for turnover."
                }
                is LocalOpsActionProposal.MarkRoomClean -> {
                    val room = freshRooms.firstOrNull { it.number == p.roomNumber }
                        ?: error("Room ${p.roomNumber} not found.")
                    val targetStatus = if (room.status == "occupied") "occupied" else "available"
                    repo.updateRoomStatus(room, targetStatus, "clean", actor)
                    "**Room ${room.number} Marked Clean** · Status: **$targetStatus** (updated by $actor)"
                }
                is LocalOpsActionProposal.CreateHousekeepingTask -> {
                    val room = freshRooms.firstOrNull { it.number == p.roomNumber }
                        ?: error("Room ${p.roomNumber} not found.")
                    repo.addHousekeepingTask(
                        roomNumber = room.number,
                        taskType = p.taskType,
                        priority = p.priority,
                        assignee = "On-Duty Staff",
                        notes = "${p.notes} (via ${pending.sourceBadge})",
                        actorRole = actor
                    )
                    "**Housekeeping Task Created** · Rm ${room.number} · ${p.taskType} (**${p.priority}**)"
                }
                is LocalOpsActionProposal.CreateMaintenanceTicket -> {
                    val room = freshRooms.firstOrNull { it.number == p.roomNumber }
                        ?: error("Room ${p.roomNumber} not found.")
                    repo.addMaintenanceTicket(
                        title = p.issue.take(60),
                        roomNumber = room.number,
                        category = "General",
                        priority = p.priority,
                        assignedTo = "On-Duty Engineering",
                        holdRoom = p.holdRoom,
                        notes = "Reported via ${pending.sourceBadge} by $actor",
                        actorRole = actor
                    )
                    "**Maintenance Ticket Opened** · Rm ${room.number} · ${p.issue} (${p.priority}${if (p.holdRoom) " · Room Held OOS" else ""})"
                }
                is LocalOpsActionProposal.ShiftRoomRates -> {
                    repo.applySimulatedRate(p.pctChange, actor)
                    val sign = if (p.pctChange >= 0f) "+" else ""
                    "**Bulk Rate Shift Applied** · **$sign${p.pctChange.toInt()}%** across ${freshRooms.size} rooms (confirmed by $actor)"
                }
                else -> "No action executed."
            }
            repo.appendChatMessage("manager", "model", message)
            _toast.tryEmit("Executed: ${pending.title}")
        }
    }

    private suspend fun runOnDeviceGemmaTurn(mode: String, userText: String, fallbackNote: String = "") {
        val snapshot = repo.buildHotelContextSnapshot()
        val systemPrompt = GemmaLocalOpsRouter.buildGemmaSystemPrompt(snapshot)
        val rawReply = gemmaManager.generateReply(
            systemPrompt = systemPrompt,
            userPrompt = userText
        ) { partial ->
            _chatState.value = AiTaskState.Streaming("$fallbackNote$partial")
        }
        val toolCall = GemmaLocalOpsRouter.parseGemmaStructuredJson(rawReply)
        if (toolCall != null && toolCall !is LocalOpsActionProposal.None) {
            if (toolCall.isMutation) {
                queueLocalOpsProposal(toolCall, sourceBadge = "Gemma 3 270M Local")
            } else {
                val readOutput = runLocalReadQuery(toolCall)
                repo.appendChatMessage(mode, "model", "$fallbackNote$readOutput")
            }
        } else {
            val cleaned = rawReply.ifBlank { "Gemma 3 270M returned an empty reply. Try rephrasing or use a quick ops command (`status`, `revenue`, `arrivals`)." }
            repo.appendChatMessage(mode, "model", "$fallbackNote$cleaned")
        }
    }

    private suspend fun runLocalReadQuery(proposal: LocalOpsActionProposal): String {
        val propertyName = propertyConfig.value?.propertyName ?: "Horizon Grand Heritage Hotel"
        val today = dayOffsetIso(0)
        return GemmaLocalOpsRouter.executeReadQuery(
            proposal = proposal,
            propertyName = propertyName,
            todayIso = today,
            rooms = repo.getAllRoomsSnapshot(),
            reservations = reservations.value,
            invoices = invoices.value,
            hkTasks = housekeepingTasks.value,
            maintTickets = maintenanceTickets.value,
            diningOrders = diningOrders.value,
            channelState = channelState.value,
            insights = aiInsights.value
        )
    }

    private suspend fun queueLocalOpsProposal(proposal: LocalOpsActionProposal, sourceBadge: String) {
        val roles = GemmaLocalOpsRouter.requiredRolesFor(proposal)
        val roleSummary = GemmaLocalOpsRouter.roleSummary(roles)
        val liveRooms = repo.getAllRoomsSnapshot()

        val (title, details, impact) = when (proposal) {
            is LocalOpsActionProposal.BookRoom -> {
                val rm = liveRooms.firstOrNull { it.number == proposal.roomNumber }
                Triple(
                    "Create Booking · Rm ${proposal.roomNumber}",
                    "Guest: ${proposal.guestName} · ${proposal.checkInIso} → ${proposal.checkOutIso}",
                    GemmaLocalOpsRouter.describeBookingImpact(rm, proposal.checkInIso, proposal.checkOutIso)
                )
            }
            is LocalOpsActionProposal.CheckInRoom -> Triple(
                "Check In · Rm ${proposal.roomNumber}",
                "Moves active reservation for Room ${proposal.roomNumber} to checked-in",
                "Updates room occupancy & pushes inventory event to OTA outbox"
            )
            is LocalOpsActionProposal.CheckOutRoom -> Triple(
                "Check Out · Rm ${proposal.roomNumber}",
                "Completes stay in Room ${proposal.roomNumber} and marks room dirty for turnover",
                "Releases inventory & notifies OTA outbox"
            )
            is LocalOpsActionProposal.MarkRoomClean -> Triple(
                "Mark Clean · Rm ${proposal.roomNumber}",
                "Marks Room ${proposal.roomNumber} cleanliness as Clean",
                "Makes vacant room ready for check-in immediately"
            )
            is LocalOpsActionProposal.CreateHousekeepingTask -> Triple(
                "Housekeeping · Rm ${proposal.roomNumber}",
                "${proposal.taskType} (${proposal.priority}) — ${proposal.notes}",
                "Adds task to live Housekeeping queue"
            )
            is LocalOpsActionProposal.CreateMaintenanceTicket -> Triple(
                "Maintenance Ticket · Rm ${proposal.roomNumber}",
                "${proposal.issue} (${proposal.priority})",
                if (proposal.holdRoom) "Places Room ${proposal.roomNumber} Out of Service (held)" else "Room stays in inventory"
            )
            is LocalOpsActionProposal.ShiftRoomRates -> {
                val sign = if (proposal.pctChange >= 0f) "+" else ""
                Triple(
                    "Bulk Rate Shift · $sign${proposal.pctChange.toInt()}%",
                    "Applies $sign${proposal.pctChange.toInt()}% adjustment across ${liveRooms.size} rooms",
                    "Guarded by ±25%/+40% cap and Room DB transaction"
                )
            }
            else -> Triple("Proposed Action", "", "")
        }

        _pendingLocalOpsProposal.value = PendingLocalOpsProposal(
            id = UUID.randomUUID().toString(),
            proposal = proposal,
            title = title,
            details = details,
            impactLine = impact,
            requiredRoles = roles,
            requiredRoleSummary = roleSummary,
            sourceBadge = sourceBadge
        )
        repo.appendChatMessage(
            "manager",
            "model",
            "**Confirmation Required — $title**\n• $details\n• Impact: $impact\n• Review and tap **Confirm & Execute** below (allowed roles: $roleSummary)."
        )
    }

    // --- SmartScan Check-in (Privacy-Minimized On-Device ID Registration) ---
    fun completeSmartScanCheckIn(
        draft: ScannedGuestDraft,
        phone: String,
        email: String,
        existingGuest: GuestEntity?,
        matchedReservation: ReservationEntity?,
        walkInRoom: RoomEntity?,
        nights: Int,
        adults: Int,
        consentConfirmed: Boolean,
        onFinished: () -> Unit = {}
    ) {
        if (!consentConfirmed) {
            _toast.tryEmit("Please confirm guest privacy notice & verification before check-in.")
            return
        }
        guardWrite(frontDeskRoles) { actor ->
            val safeDocId = draft.safeStorageIdDocument
            val savedGuest = if (existingGuest != null) {
                existingGuest.copy(
                    phone = phone.ifBlank { existingGuest.phone },
                    email = email.ifBlank { existingGuest.email },
                    nationality = draft.nationality.ifBlank { existingGuest.nationality },
                    idDocument = safeDocId.ifBlank { existingGuest.idDocument }
                )
            } else {
                GuestEntity(
                    id = UUID.randomUUID().toString(),
                    fullName = draft.fullName.trim(),
                    email = email,
                    phone = phone,
                    nationality = draft.nationality.ifBlank { "Indian" },
                    idDocument = safeDocId,
                    notes = listOfNotNull(
                        draft.dobIso.takeIf { it.isNotBlank() }?.let { "DOB: $it" },
                        draft.documentExpiryIso.takeIf { it.isNotBlank() }?.let { "ID Exp: $it" },
                        draft.address.takeIf { it.isNotBlank() }?.let { "Addr: ${it.take(90)}" },
                        "Registered via SmartScan Check-in (${draft.documentType.displayLabel})"
                    ).joinToString(" · ")
                )
            }
            repo.saveGuest(savedGuest, actor)

            if (matchedReservation != null) {
                repo.updateReservationStatus(matchedReservation, "checked_in", actor)
                val afterRooms = repo.getAllRoomsSnapshot()
                updateChannelState { st ->
                    ChannelManagerEngine.publishReservationInventoryEvent(st, matchedReservation.reference, "SmartScan Check-In", afterRooms)
                }
                repo.recordAudit(
                    "smartscan.checkin",
                    "Guest",
                    "SmartScan check-in ${savedGuest.fullName} · ${matchedReservation.reference} · doc=${draft.documentType.shortCode}",
                    actor
                )
                _toast.tryEmit("Checked in ${savedGuest.fullName} · Room ${matchedReservation.roomNumber}")
            } else if (walkInRoom != null) {
                val safeNights = nights.coerceIn(1, 30)
                val checkIn = dayOffsetIso(0)
                val checkOut = dayOffsetIso(safeNights.toLong())
                val created = repo.createReservation(
                    guest = savedGuest,
                    room = walkInRoom,
                    checkIn = checkIn,
                    checkOut = checkOut,
                    adults = adults.coerceIn(1, 6),
                    children = 0,
                    source = "Walk-in",
                    notes = "SmartScan Check-in (${draft.documentType.displayLabel})",
                    actorRole = actor
                )
                repo.updateReservationStatus(created, "checked_in", actor)
                val afterRooms = repo.getAllRoomsSnapshot()
                updateChannelState { st ->
                    ChannelManagerEngine.publishReservationInventoryEvent(st, created.reference, "SmartScan Walk-In", afterRooms)
                }
                repo.recordAudit(
                    "smartscan.walkin_checkin",
                    "Guest",
                    "SmartScan walk-in ${savedGuest.fullName} · ${created.reference} · Rm ${walkInRoom.number} · doc=${draft.documentType.shortCode}",
                    actor
                )
                _toast.tryEmit("Walk-in checked in: ${savedGuest.fullName} · Room ${walkInRoom.number}")
            }
            onFinished()
        }
    }
}
