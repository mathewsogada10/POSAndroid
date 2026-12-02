package com.mogada.pos.domain.model

import org.junit.Assert.*
import org.junit.Test

class CheckoutInputTest {
    @Test
    fun fractionalStockRetainsThreeDecimalPrecision() {
        assertEquals("0.125", quantity("0.125")?.toPlainString())
        assertNull(quantity("0.0001"))
        assertNull(quantity("0"))
        assertNull(quantity("-1"))
        assertNull(quantity("1000000"))
    }

    @Test
    fun tenderInputRejectsSubCentAndNonFiniteAmounts() {
        assertEquals("125.50", amount("125.50")?.toPlainString())
        assertNull(amount("1.001"))
        assertNull(amount("NaN"))
        assertNull(amount("Infinity"))
        assertNull(amount("0"))
        assertNotNull(amount("0", zeroAllowed = true))
        assertNotNull(amount("0.00", zeroAllowed = true))
    }
}
