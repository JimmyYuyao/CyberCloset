package com.wardrobe.app.storage

import com.wardrobe.shared.catalog.Price
import com.wardrobe.shared.catalog.PriceMode
import com.wardrobe.shared.catalog.SpendingLine
import org.junit.Assert.*
import org.junit.Test

class SpendingTest {
    @Test
    fun summaryDeduplicatesAndReportsUnknownAmounts() {
        val full = SpendingLine(1, "上衣", Price(PriceMode.FULL, full = 10_000))
        val split = SpendingLine(2, "鞋", Price(PriceMode.SPLIT, deposit = 5_000, balance = 15_000))
        val deposit = SpendingLine(3, "裙子", Price(PriceMode.SPLIT, deposit = 3_000))
        val unknown = SpendingLine(4, "外套", Price(PriceMode.NONE))
        val result = summarizeSpending(listOf(full, split, deposit, unknown, full))
        assertEquals(4, result.lines.size)
        assertEquals("¥330.00", result.total)
        assertEquals("¥300.00", result.known)
        assertEquals("¥30.00", result.pendingDeposits)
        assertEquals(1, result.missingCount)
        assertEquals(1, result.pendingCount)
        assertNull(summarizeSpending(listOf(unknown)).total)
    }

    @Test
    fun summaryKeepsZeroAndAvoidsOverflow() {
        val zero = SpendingLine(1, "零元", Price(PriceMode.FULL, full = 0))
        assertEquals("¥0.00", summarizeSpending(listOf(zero)).total)
        val large = zero.copy(price = Price(PriceMode.FULL, full = Long.MAX_VALUE))
        assertEquals("¥184467440737095516.14", summarizeSpending(listOf(large, large.copy(id = 2))).total)
    }
}
