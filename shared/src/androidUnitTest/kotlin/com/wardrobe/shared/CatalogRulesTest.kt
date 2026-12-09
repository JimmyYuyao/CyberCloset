package com.wardrobe.shared

import com.wardrobe.shared.catalog.*
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CatalogRulesTest {
    /** 空值可以清除风格。保存的名称不能与未标注统计行混淆。 */
    @Test
    fun validatesOptionalMainStyleLabels() {
        assertNull(validatedMainStyle("  "))
        assertEquals("通勤", validatedMainStyle(" 通勤 "))
        assertEquals("复".repeat(40), validatedMainStyle("复".repeat(40)))
        for (invalid in listOf("未标注", "通勤\n休闲", "复".repeat(41))) {
            assertFailsWith<WardrobeError> { validatedMainStyle(invalid) }
        }
    }

    @Test
    fun validatesWearCountAndKeepsZeroOnDecrement() {
        assertEquals(0L, WearCountChange.Decrement.applyTo(0))
        assertEquals(4L, WearCountChange.Increment.applyTo(3))
        assertEquals(2L, WearCountChange.Decrement.applyTo(3))
        assertEquals(12L, WearCountChange.Set(parseWearCount(" 0012 ")).applyTo(3))
        assertEquals(Long.MAX_VALUE, parseWearCount("9223372036854775807"))
        for (value in listOf("", "-1", "2.5", "a", "+3", "9223372036854775808")) {
            assertFailsWith<WardrobeError> { parseWearCount(value) }
        }
        assertFailsWith<WardrobeError> { WearCountChange.Set(-1).applyTo(3) }
        assertFailsWith<WardrobeError> { WearCountChange.Increment.applyTo(Long.MAX_VALUE) }
    }

    @Test
    fun moneyRetainsUnknownAndChecksOverflow() {
        assertEquals(0L, parseMoney("0.00"))
        assertEquals(12_030L, parseMoney("120.3"))
        assertEquals(Long.MAX_VALUE, parseMoney("92233720368547758.07"))
        assertNull(parseMoney(" "))
        assertFailsWith<WardrobeError> { parseMoney("0.001") }
        assertFailsWith<WardrobeError> { parseMoney("-1.00") }
        assertFailsWith<WardrobeError> { parseMoney("92233720368547758.08") }
        assertFailsWith<WardrobeError> { makePrice(PriceMode.SPLIT, "", "92233720368547758.07", "0.01", false) }
        assertNull(makePrice(PriceMode.SPLIT, "", "80.00", "", true).total)
        assertEquals(30_000L, makePrice(PriceMode.SPLIT, "", "80", "220.00", false).total)
        assertEquals(8000L, makePrice(PriceMode.SPLIT, "", "80", "0", false).total)
        assertFailsWith<WardrobeError> { makePrice(PriceMode.SPLIT, "", "", "220", false) }
    }

    @Test
    fun validatesDaysAndInclusiveRanges() {
        assertEquals("2024-02-29", validateDate("2024-02-29"))
        assertNull(validateDate(""))
        for (day in listOf("1900-02-29", "2026-11-31", "2026-00-01", "0000-01-01", "2026-2-01")) {
            assertFailsWith<WardrobeError> { validateDate(day) }
        }
        checkRange("2026-01-01", "2026-01-01", "日期区间")
        checkRange(null, 100L, "价格区间")
        assertFailsWith<WardrobeError> { checkRange(101L, 100L, "价格区间") }
    }

    @Test
    fun normalizesSearchAndKeepsWildcardsLiteral() {
        assertEquals(listOf("衬衣", "oxford"), keywords(" 衬衣   OXFORD 衬衣 "))
        assertEquals("\\%\\_\\\\", escapeSearchToken("%_\\"))
    }

    @Test
    fun recognizesCentralBlueAndDoesNotAutofillDarkFrame() {
        val width = 20
        val blue = 0xFF3475B8.toInt()
        val white = 0xFFFFFFFF.toInt()
        val photo = IntArray(width * width) { index ->
            val x = index % width
            val y = index / width
            if (x in 4..15 && y in 4..15) blue else white
        }
        val recognized = analyzeColors(photo, width, width)
        assertTrue(recognized.reliable)
        assertEquals(ClothingColor.BLUE, recognized.colors.first())
        assertFalse(analyzeColors(IntArray(width * width) { 0xFF090909.toInt() }, width, width).reliable)
        assertFalse(analyzeColors(intArrayOf(), 8, 8).reliable)
    }
}
