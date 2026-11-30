package com.example.jualanku

import com.example.jualanku.storage.LocalStorageManager
import com.example.jualanku.model.InventoryException
import com.example.jualanku.model.MovementType
import com.example.jualanku.utils.parseQuantity
import com.example.jualanku.utils.quantity
import com.example.jualanku.utils.stockText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class InventoryNumbersTest {
    @Test
    fun quantityPreservesThreeDecimalPlacesWithoutFloatingPoint() {
        assertEquals(50_125L, parseQuantity("50,125"))
        assertEquals("50,125", quantity(50_125))
        assertEquals("0", quantity(0))
        assertThrows(InventoryException::class.java) { parseQuantity("1,0001") }
        assertThrows(InventoryException::class.java) { parseQuantity("9223372036854776") }
    }

    @Test
    fun stockCannotBecomeNegativeOrOverflow() {
        assertEquals(70_000L, LocalStorageManager.stockAfter(50_000, 20_000, MovementType.IN))
        assertEquals(55_000L, LocalStorageManager.stockAfter(70_000, 15_000, MovementType.OUT))
        assertThrows(InventoryException::class.java) { LocalStorageManager.stockAfter(3, 4, MovementType.OUT) }
        assertThrows(InventoryException::class.java) { LocalStorageManager.stockAfter(Long.MAX_VALUE, 1, MovementType.IN) }
    }
    @Test
    fun stockLabelUsesOneAmountAndIdentifiesLegacyNumericUnits() {
        assertEquals("20\u00a0pcs", stockText(20_000, "pcs"))
        assertEquals("12,5\u00a0kg", stockText(12_500, "kg"))
        assertEquals("0 (satuan: 12)", stockText(0, "12"))
    }
}
