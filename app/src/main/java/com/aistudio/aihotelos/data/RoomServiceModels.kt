package com.aistudio.aihotelos.data

import java.math.BigDecimal
import java.math.RoundingMode
import java.util.UUID

enum class RoomServiceTab(val label: String) {
    MENU("Order Menu"),
    ORDERS("Order Status")
}

enum class DiningOrderStage(
    val stepIndex: Int,
    val label: String,
    val shortNote: String
) {
    NEW(0, "Received", "Sent to kitchen queue"),
    PREPARING(1, "Preparing", "Chef is crafting your order"),
    READY(2, "Ready", "Plated · en route to room"),
    SERVED(3, "Delivered", "Delivered to your room")
}

data class RoomServiceAddOn(
    val id: String,
    val label: String,
    val priceInr: Double
)

data class ItemCustomizationConfig(
    val spiceLabel: String?,
    val spiceOptions: List<String>,
    val portionOptions: List<Pair<String, Double>>,
    val addOns: List<RoomServiceAddOn>,
    val dietaryModifiers: List<String>
)

data class RoomServiceCartLine(
    val lineId: String = UUID.randomUUID().toString(),
    val item: MenuItemEntity,
    val quantity: Int,
    val spiceOrStyle: String,
    val portion: String,
    val portionDeltaInr: Double,
    val selectedAddOns: List<RoomServiceAddOn>,
    val dietaryMods: List<String>,
    val specialNotes: String
) {
    val unitPrice: Double
        get() = RoomServiceHelper.computeCustomizedUnitPrice(
            basePrice = item.price,
            portionDeltaInr = portionDeltaInr,
            addOns = selectedAddOns
        )

    val lineTotal: Double
        get() = RoomServiceHelper.computeLineTotal(unitPrice, quantity)

    fun formatLineSummary(): String {
        val qtyPrefix = "${quantity.coerceIn(1, 10)}× ${item.name}"
        val details = buildList {
            if (portion.isNotBlank() && !portion.equals("Regular", ignoreCase = true) && !portion.equals("Standard", ignoreCase = true)) {
                add(portion)
            }
            if (spiceOrStyle.isNotBlank()) add(spiceOrStyle)
            selectedAddOns.forEach { add("+${it.label}") }
            dietaryMods.forEach { add(it) }
        }
        val customBlock = if (details.isNotEmpty()) " [${details.joinToString(", ")}]" else ""
        val notesBlock = specialNotes.trim().takeIf { it.isNotEmpty() }?.let { " (Note: $it)" }.orEmpty()
        return "$qtyPrefix$customBlock$notesBlock"
    }
}

/**
 * Pure-Kotlin helper powering Digital Room Service categories, item customizers,
 * exact INR cart totals, and live order status tracking.
 */
object RoomServiceHelper {

    private val preferredCategoryOrder = listOf("Signature", "Mains", "Breakfast", "Beverages")

    fun extractCategories(menu: List<MenuItemEntity>): List<String> {
        val available = menu.filter { it.isAvailable }.map { it.category.trim() }.filter { it.isNotEmpty() }.distinct()
        val ordered = preferredCategoryOrder.filter { pref -> available.any { it.equals(pref, ignoreCase = true) } }
        val extras = available.filter { cat -> preferredCategoryOrder.none { it.equals(cat, ignoreCase = true) } }.sorted()
        return listOf("All") + ordered + extras
    }

    fun customizationConfigFor(item: MenuItemEntity): ItemCustomizationConfig {
        return when (item.category.trim().lowercase()) {
            "beverages" -> ItemCustomizationConfig(
                spiceLabel = "Temperature / Strength",
                spiceOptions = listOf("Classic Hot", "Extra Strong", "Iced"),
                portionOptions = listOf("Regular" to 0.0, "Large Pot" to 140.0),
                addOns = listOf(
                    RoomServiceAddOn("oat_milk", "Oat Milk", 60.0),
                    RoomServiceAddOn("ginger_cardamom", "Fresh Ginger & Cardamom", 40.0),
                    RoomServiceAddOn("honey_side", "Forest Honey Side", 35.0),
                    RoomServiceAddOn("biscotti", "Almond Biscotti Pair", 120.0)
                ),
                dietaryModifiers = listOf("Less Sugar", "Sugar-Free", "Served with Straws")
            )
            "breakfast" -> ItemCustomizationConfig(
                spiceLabel = "Preparation Style",
                spiceOptions = listOf("Classic", "Herb Infused", "Extra Crisp"),
                portionOptions = listOf("Standard" to 0.0, "Sharing Plate" to 220.0),
                addOns = listOf(
                    RoomServiceAddOn("fruit_bowl", "Seasonal Fruit Bowl", 180.0),
                    RoomServiceAddOn("sourdough", "Toasted Sourdough", 90.0),
                    RoomServiceAddOn("avocado_side", "Smashed Avocado", 140.0),
                    RoomServiceAddOn("chai_shot", "Mini Masala Chai", 110.0)
                ),
                dietaryModifiers = listOf("No Onion", "Butter on Side", "Extra Napkins")
            )
            else -> ItemCustomizationConfig(
                spiceLabel = "Spice Level",
                spiceOptions = listOf("Mild", "Medium", "Chef Spicy"),
                portionOptions = listOf("Regular" to 0.0, "Large" to 240.0),
                addOns = listOf(
                    RoomServiceAddOn("phulka", "Artisan Phulka Basket", 110.0),
                    RoomServiceAddOn("rice", "Saffron Steamed Rice", 160.0),
                    RoomServiceAddOn("raita", "House Raita & Papad", 95.0),
                    RoomServiceAddOn("chutney", "Extra Chutney Trio", 60.0)
                ),
                dietaryModifiers = listOf("Jain Style", "No Onion/Garlic", "Less Oil", "Cutlery for Two")
            )
        }
    }

    fun computeCustomizedUnitPrice(
        basePrice: Double,
        portionDeltaInr: Double,
        addOns: List<RoomServiceAddOn>
    ): Double {
        var total = BigDecimal.valueOf(basePrice.coerceAtLeast(0.0))
            .add(BigDecimal.valueOf(portionDeltaInr.coerceAtLeast(0.0)))
        addOns.forEach { addOn ->
            total = total.add(BigDecimal.valueOf(addOn.priceInr.coerceAtLeast(0.0)))
        }
        return total.setScale(2, RoundingMode.HALF_UP).toDouble()
    }

    fun computeLineTotal(unitPrice: Double, quantity: Int): Double {
        return BigDecimal.valueOf(unitPrice.coerceAtLeast(0.0))
            .multiply(BigDecimal.valueOf(quantity.coerceIn(1, 10).toLong()))
            .setScale(2, RoundingMode.HALF_UP)
            .toDouble()
    }

    fun computeCartSubtotal(lines: List<RoomServiceCartLine>): Double {
        return lines.fold(BigDecimal.ZERO) { acc, line ->
            acc.add(BigDecimal.valueOf(line.lineTotal))
        }.setScale(2, RoundingMode.HALF_UP).toDouble()
    }

    fun buildCartSummary(lines: List<RoomServiceCartLine>): String =
        lines.joinToString("; ") { it.formatLineSummary() }

    fun stageForStatus(status: String): DiningOrderStage = when (status.trim().lowercase()) {
        "new", "received", "pending" -> DiningOrderStage.NEW
        "preparing", "in progress", "cooking" -> DiningOrderStage.PREPARING
        "ready", "out for delivery" -> DiningOrderStage.READY
        "served", "delivered", "completed" -> DiningOrderStage.SERVED
        else -> DiningOrderStage.NEW
    }

    fun nextStatusActionLabel(status: String): String? = when (stageForStatus(status)) {
        DiningOrderStage.NEW -> "Start Prep"
        DiningOrderStage.PREPARING -> "Mark Ready"
        DiningOrderStage.READY -> "Mark Delivered"
        DiningOrderStage.SERVED -> null
    }

    fun ordersForRoom(orders: List<DiningOrderEntity>, roomNumber: String?): List<DiningOrderEntity> {
        val scoped = if (roomNumber.isNullOrBlank()) {
            orders
        } else {
            orders.filter { it.roomNumber == roomNumber }
        }
        return scoped.sortedWith(
            compareBy<DiningOrderEntity> { stageForStatus(it.status) == DiningOrderStage.SERVED }
                .thenByDescending { it.createdAt }
        )
    }

    fun activeOrdersForRoom(orders: List<DiningOrderEntity>, roomNumber: String?): List<DiningOrderEntity> =
        ordersForRoom(orders, roomNumber).filter { stageForStatus(it.status) != DiningOrderStage.SERVED }

    fun estimateMinutesRemaining(
        order: DiningOrderEntity,
        nowMs: Long,
        defaultPrepMinutes: Int = 20
    ): Int {
        return when (stageForStatus(order.status)) {
            DiningOrderStage.SERVED -> 0
            DiningOrderStage.READY -> 3
            DiningOrderStage.PREPARING -> {
                val elapsedMin = ((nowMs - order.createdAt).coerceAtLeast(0L) / 60_000L).toInt()
                (defaultPrepMinutes - elapsedMin).coerceIn(4, 25)
            }
            DiningOrderStage.NEW -> {
                val elapsedMin = ((nowMs - order.createdAt).coerceAtLeast(0L) / 60_000L).toInt()
                (defaultPrepMinutes + 5 - elapsedMin).coerceIn(8, 30)
            }
        }
    }
}
