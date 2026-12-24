package com.aistudio.aihotelos

import com.aistudio.aihotelos.data.DiningOrderEntity
import com.aistudio.aihotelos.data.DiningOrderStage
import com.aistudio.aihotelos.data.MenuItemEntity
import com.aistudio.aihotelos.data.RoomServiceAddOn
import com.aistudio.aihotelos.data.RoomServiceCartLine
import com.aistudio.aihotelos.data.RoomServiceHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RoomServiceModelsTest {

    private val risotto = MenuItemEntity(
        id = "m1",
        name = "Saffron Heritage Risotto",
        category = "Signature",
        dietaryTag = "Veg",
        price = 1150.0,
        prepMinutes = 22,
        description = "Carnaroli rice with Kashmiri saffron",
        isAvailable = true
    )

    private val chai = MenuItemEntity(
        id = "m4",
        name = "Cardamom Masala Chai Pot",
        category = "Beverages",
        dietaryTag = "Veg",
        price = 380.0,
        prepMinutes = 8,
        description = "Freshly brewed Assam tea",
        isAvailable = true
    )

    private val toast = MenuItemEntity(
        id = "m6",
        name = "Avocado & Millet Toast",
        category = "Breakfast",
        dietaryTag = "Vegan",
        price = 720.0,
        prepMinutes = 12,
        description = "Heirloom multigrain loaf",
        isAvailable = true
    )

    private val soldOut = MenuItemEntity(
        id = "m9",
        name = "Seasonal Mango Souffle",
        category = "Desserts",
        dietaryTag = "Veg",
        price = 520.0,
        prepMinutes = 18,
        description = "Out of stock",
        isAvailable = false
    )

    @Test
    fun extractCategories_ordersPreferredFirstAndOmitsUnavailableOnlyCategories() {
        val cats = RoomServiceHelper.extractCategories(listOf(chai, soldOut, toast, risotto))
        assertEquals(listOf("All", "Signature", "Breakfast", "Beverages"), cats)
    }

    @Test
    fun customizationConfigFor_returnsCategorySpecificOptions() {
        val bevCfg = RoomServiceHelper.customizationConfigFor(chai)
        assertTrue(bevCfg.spiceOptions.contains("Iced"))
        assertTrue(bevCfg.portionOptions.any { it.first == "Large Pot" })

        val mainCfg = RoomServiceHelper.customizationConfigFor(risotto)
        assertEquals("Spice Level", mainCfg.spiceLabel)
        assertTrue(mainCfg.spiceOptions.contains("Chef Spicy"))

        val brkCfg = RoomServiceHelper.customizationConfigFor(toast)
        assertTrue(brkCfg.addOns.any { it.label == "Seasonal Fruit Bowl" })
    }

    @Test
    fun cartLinePricingAndSummary_computeExactTotalsAndFormatCustomizations() {
        val line = RoomServiceCartLine(
            item = risotto,
            quantity = 2,
            spiceOrStyle = "Medium",
            portion = "Large",
            portionDeltaInr = 240.0,
            selectedAddOns = listOf(
                RoomServiceAddOn("phulka", "Artisan Phulka Basket", 110.0),
                RoomServiceAddOn("raita", "House Raita & Papad", 95.0)
            ),
            dietaryMods = listOf("No Onion/Garlic"),
            specialNotes = "Ring doorbell once"
        )

        // 1150 + 240 + 110 + 95 = 1595 per unit -> * 2 = 3190
        assertEquals(1595.0, line.unitPrice, 0.001)
        assertEquals(3190.0, line.lineTotal, 0.001)

        val summary = line.formatLineSummary()
        assertTrue(summary.contains("2× Saffron Heritage Risotto"))
        assertTrue(summary.contains("Large"))
        assertTrue(summary.contains("Medium"))
        assertTrue(summary.contains("+Artisan Phulka Basket"))
        assertTrue(summary.contains("No Onion/Garlic"))
        assertTrue(summary.contains("Ring doorbell once"))

        val chaiLine = RoomServiceCartLine(
            item = chai,
            quantity = 1,
            spiceOrStyle = "Classic Hot",
            portion = "Regular",
            portionDeltaInr = 0.0,
            selectedAddOns = emptyList(),
            dietaryMods = emptyList(),
            specialNotes = ""
        )
        assertEquals(3570.0, RoomServiceHelper.computeCartSubtotal(listOf(line, chaiLine)), 0.001)
        assertTrue(RoomServiceHelper.buildCartSummary(listOf(line, chaiLine)).contains("; "))
    }

    @Test
    fun stageForStatus_andNextActionLabelsMapAccurately() {
        assertEquals(DiningOrderStage.NEW, RoomServiceHelper.stageForStatus("New"))
        assertEquals(DiningOrderStage.PREPARING, RoomServiceHelper.stageForStatus("Preparing"))
        assertEquals(DiningOrderStage.READY, RoomServiceHelper.stageForStatus("Ready"))
        assertEquals(DiningOrderStage.SERVED, RoomServiceHelper.stageForStatus("Served"))

        assertEquals("Start Prep", RoomServiceHelper.nextStatusActionLabel("New"))
        assertEquals("Mark Ready", RoomServiceHelper.nextStatusActionLabel("Preparing"))
        assertEquals("Mark Delivered", RoomServiceHelper.nextStatusActionLabel("Ready"))
        assertNull(RoomServiceHelper.nextStatusActionLabel("Served"))
    }

    @Test
    fun ordersForRoom_filtersScopesAndSortsActiveBeforeServed() {
        val orders = listOf(
            DiningOrderEntity("o1", "101", "Aarav", "Item A", 500.0, "Served", 5_000L),
            DiningOrderEntity("o2", "101", "Aarav", "Item B", 700.0, "Preparing", 3_000L),
            DiningOrderEntity("o3", "202", "Meera", "Item C", 900.0, "Ready", 4_000L),
            DiningOrderEntity("o4", "101", "Aarav", "Item D", 400.0, "New", 4_500L)
        )

        val room101All = RoomServiceHelper.ordersForRoom(orders, "101")
        assertEquals(listOf("o4", "o2", "o1"), room101All.map { it.id })

        val room101Active = RoomServiceHelper.activeOrdersForRoom(orders, "101")
        assertEquals(listOf("o4", "o2"), room101Active.map { it.id })
    }

    @Test
    fun estimateMinutesRemaining_respectsStageAndElapsedTime() {
        val now = 1_000_000L
        val freshNew = DiningOrderEntity("o1", "101", "Aarav", "A", 400.0, "New", now - 60_000L)
        val prep = DiningOrderEntity("o2", "101", "Aarav", "B", 400.0, "Preparing", now - 600_000L)
        val ready = DiningOrderEntity("o3", "101", "Aarav", "C", 400.0, "Ready", now - 900_000L)
        val served = DiningOrderEntity("o4", "101", "Aarav", "D", 400.0, "Served", now - 1_200_000L)

        assertEquals(24, RoomServiceHelper.estimateMinutesRemaining(freshNew, now, defaultPrepMinutes = 20))
        assertEquals(10, RoomServiceHelper.estimateMinutesRemaining(prep, now, defaultPrepMinutes = 20))
        assertEquals(3, RoomServiceHelper.estimateMinutesRemaining(ready, now))
        assertEquals(0, RoomServiceHelper.estimateMinutesRemaining(served, now))
    }
}
