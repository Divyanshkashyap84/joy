package com.aistudio.aihotelos.data

import com.aistudio.aihotelos.util.isValidIsoDate

/**
 * Filter categories for the Front Desk Reservations tracker.
 */
enum class ReservationFilter(val id: String, val label: String) {
    ALL("all", "All"),
    ARRIVALS("arrivals", "Arrivals"),
    DUE_OUT("due_out", "Due Out"),
    OVERDUE("overdue", "Overdue"),
    PENDING("pending", "Pending"),
    CONFIRMED("confirmed", "Confirmed"),
    IN_HOUSE("checked_in", "In-House"),
    DEPARTED("checked_out", "Departed"),
    NO_SHOW("no_show", "No-Show"),
    CANCELLED("cancelled", "Cancelled")
}

/**
 * Live status snapshot computed from Room reservations for a given business date.
 */
data class ReservationTrackingSummary(
    val total: Int = 0,
    val arrivalsToday: Int = 0,
    val dueOutToday: Int = 0,
    val inHouse: Int = 0,
    val overdueCheckout: Int = 0,
    val overdueArrival: Int = 0,
    val pending: Int = 0,
    val confirmed: Int = 0,
    val departed: Int = 0,
    val cancelled: Int = 0,
    val noShow: Int = 0
) {
    val totalOverdue: Int get() = overdueCheckout + overdueArrival

    fun countFor(filter: ReservationFilter): Int = when (filter) {
        ReservationFilter.ALL -> total
        ReservationFilter.ARRIVALS -> arrivalsToday
        ReservationFilter.DUE_OUT -> dueOutToday
        ReservationFilter.OVERDUE -> totalOverdue
        ReservationFilter.PENDING -> pending
        ReservationFilter.CONFIRMED -> confirmed
        ReservationFilter.IN_HOUSE -> inHouse
        ReservationFilter.DEPARTED -> departed
        ReservationFilter.NO_SHOW -> noShow
        ReservationFilter.CANCELLED -> cancelled
    }
}

/**
 * Pure-Kotlin helpers for guest reservation lifecycle tracking, check-in/check-out
 * prioritization, and room-date conflict detection. Shared by Room repository logic,
 * Compose UI, and JVM unit tests.
 */
object ReservationTracker {
    val activeStatuses: Set<String> = setOf("pending", "confirmed", "checked_in")
    val preArrivalStatuses: Set<String> = setOf("pending", "confirmed")

    fun allowedNextStatuses(currentStatus: String): Set<String> = when (currentStatus) {
        "pending" -> setOf("confirmed", "cancelled", "no_show")
        "confirmed" -> setOf("checked_in", "cancelled", "no_show")
        "checked_in" -> setOf("checked_out", "cancelled")
        else -> emptySet()
    }

    fun isArrivalToday(r: ReservationEntity, todayIso: String): Boolean =
        r.status in preArrivalStatuses && r.checkIn == todayIso

    fun isDueOutToday(r: ReservationEntity, todayIso: String): Boolean =
        r.status == "checked_in" && r.checkOut == todayIso

    fun isOverdueCheckout(r: ReservationEntity, todayIso: String): Boolean =
        r.status == "checked_in" && isValidIsoDate(r.checkOut) && r.checkOut < todayIso

    fun isOverdueArrival(r: ReservationEntity, todayIso: String): Boolean =
        r.status in preArrivalStatuses && isValidIsoDate(r.checkIn) && r.checkIn < todayIso

    fun isOverdue(r: ReservationEntity, todayIso: String): Boolean =
        isOverdueCheckout(r, todayIso) || isOverdueArrival(r, todayIso)

    /**
     * Step index along the 4-stage stay lifecycle:
     * 0 = Booked/Pending, 1 = Confirmed, 2 = Checked In, 3 = Checked Out, -1 = Cancelled / No-Show.
     */
    fun progressStep(status: String): Int = when (status.lowercase()) {
        "pending" -> 0
        "confirmed" -> 1
        "checked_in" -> 2
        "checked_out" -> 3
        else -> -1
    }

    fun statusDisplayLabel(status: String): String = when (status.lowercase()) {
        "pending" -> "Pending"
        "confirmed" -> "Confirmed"
        "checked_in" -> "Checked In"
        "checked_out" -> "Checked Out"
        "cancelled" -> "Cancelled"
        "no_show" -> "No-Show"
        else -> status.replace('_', ' ').replaceFirstChar { it.uppercase() }
    }

    fun urgencyBadgeLabel(r: ReservationEntity, todayIso: String): String? = when {
        isOverdueCheckout(r, todayIso) -> "Overdue Check-Out"
        isOverdueArrival(r, todayIso) -> "Late Arrival"
        isDueOutToday(r, todayIso) -> "Due Out Today"
        isArrivalToday(r, todayIso) -> "Arriving Today"
        else -> null
    }

    fun summarize(reservations: List<ReservationEntity>, todayIso: String): ReservationTrackingSummary =
        ReservationTrackingSummary(
            total = reservations.size,
            arrivalsToday = reservations.count { isArrivalToday(it, todayIso) },
            dueOutToday = reservations.count { isDueOutToday(it, todayIso) },
            inHouse = reservations.count { it.status == "checked_in" },
            overdueCheckout = reservations.count { isOverdueCheckout(it, todayIso) },
            overdueArrival = reservations.count { isOverdueArrival(it, todayIso) },
            pending = reservations.count { it.status == "pending" },
            confirmed = reservations.count { it.status == "confirmed" },
            departed = reservations.count { it.status == "checked_out" },
            cancelled = reservations.count { it.status == "cancelled" },
            noShow = reservations.count { it.status == "no_show" }
        )

    /**
     * Checks whether [roomId] already has an active reservation overlapping [[checkIn], [checkOut]).
     * Uses half-open date intervals so same-day check-out -> check-in turnarounds do not conflict.
     */
    fun findOverlapping(
        reservations: List<ReservationEntity>,
        roomId: String,
        checkIn: String,
        checkOut: String,
        excludeReservationId: String? = null
    ): ReservationEntity? {
        if (!isValidIsoDate(checkIn) || !isValidIsoDate(checkOut) || checkOut <= checkIn) return null
        return reservations.firstOrNull { r ->
            r.id != excludeReservationId &&
                r.roomId == roomId &&
                r.status in activeStatuses &&
                r.checkIn < checkOut &&
                r.checkOut > checkIn
        }
    }

    fun filterAndSort(
        reservations: List<ReservationEntity>,
        filter: ReservationFilter,
        query: String,
        todayIso: String
    ): List<ReservationEntity> {
        val q = query.trim().lowercase()
        return reservations.filter { r ->
            val matchesFilter = when (filter) {
                ReservationFilter.ALL -> true
                ReservationFilter.ARRIVALS -> isArrivalToday(r, todayIso)
                ReservationFilter.DUE_OUT -> isDueOutToday(r, todayIso)
                ReservationFilter.OVERDUE -> isOverdue(r, todayIso)
                ReservationFilter.PENDING -> r.status == "pending"
                ReservationFilter.CONFIRMED -> r.status == "confirmed"
                ReservationFilter.IN_HOUSE -> r.status == "checked_in"
                ReservationFilter.DEPARTED -> r.status == "checked_out"
                ReservationFilter.NO_SHOW -> r.status == "no_show"
                ReservationFilter.CANCELLED -> r.status == "cancelled"
            }
            val matchesQuery = q.isEmpty() ||
                r.guestName.lowercase().contains(q) ||
                r.reference.lowercase().contains(q) ||
                r.roomType.lowercase().contains(q) ||
                r.source.lowercase().contains(q) ||
                r.notes.lowercase().contains(q) ||
                (r.roomNumber?.lowercase()?.contains(q) == true)
            matchesFilter && matchesQuery
        }.sortedWith(
            compareBy<ReservationEntity>(
                { priorityRank(it, todayIso) },
                { it.checkIn },
                { -it.createdAt }
            )
        )
    }

    private fun priorityRank(r: ReservationEntity, todayIso: String): Int = when {
        isOverdueCheckout(r, todayIso) -> 0
        isOverdueArrival(r, todayIso) -> 1
        isDueOutToday(r, todayIso) -> 2
        isArrivalToday(r, todayIso) -> 3
        r.status == "checked_in" -> 4
        r.status == "confirmed" -> 5
        r.status == "pending" -> 6
        r.status == "checked_out" -> 7
        r.status == "no_show" -> 8
        else -> 9
    }
}
