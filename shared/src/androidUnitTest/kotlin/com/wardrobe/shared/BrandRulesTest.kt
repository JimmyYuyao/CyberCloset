package com.wardrobe.shared

import com.wardrobe.shared.catalog.BrandEntry
import com.wardrobe.shared.catalog.costPerWear
import com.wardrobe.shared.catalog.matchingBrandGroups
import com.wardrobe.shared.catalog.matchingBrands
import com.wardrobe.shared.catalog.wearCostLabel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class BrandRulesTest {
    @Test
    fun sortsAndMatchesPinyinAliasesAndLetters() {
        val brands = listOf(
            BrandEntry(1, null, "优衣库", "UNIQLO", "youyiku", "yyk"),
            BrandEntry(2, null, "耐克", "Nike", "naike", "nk"),
            BrandEntry(3, null, "★潮牌", "", "chaopai", "cp"),
        )
        assertEquals(listOf(2L, 1L, 3L), matchingBrands(brands, "").map { it.id })
        for (query in listOf("优衣库", "UNIQLO", "youyiku", "YYK")) {
            assertEquals(listOf(1L), matchingBrands(brands, query).map { it.id })
        }
    }

    @Test
    fun keepsMatchingSeriesUnderTheirOwnBrand() {
        val entries = listOf(
            BrandEntry(1, null, "优衣库", "UNIQLO", "youyiku", "yyk"),
            BrandEntry(2, null, "耐克", "Nike", "naike", "nk"),
            BrandEntry(3, 1, "通勤", "", "tongqin", "tq"),
            BrandEntry(4, 2, "通勤", "", "tongqin", "tq"),
            BrandEntry(5, 1, "家居", "", "jiaju", "jj"),
        )
        val sameName = matchingBrandGroups(entries, "tq")
        assertEquals(listOf(2L, 1L), sameName.map { it.brand.id })
        assertEquals(listOf(listOf(4L), listOf(3L)), sameName.map { group -> group.series.map { it.id } })
        val brand = matchingBrandGroups(entries, "yyk").single()
        assertEquals(listOf(5L, 3L), brand.series.map { it.id })
    }

    @Test
    fun roundsMoneyInIntegerCents() {
        assertEquals(3333L, costPerWear(10_000, 3))
        assertEquals(2500L, costPerWear(10_000, 4))
        assertEquals(1L, costPerWear(1, 2))
        assertEquals(0L, costPerWear(0, 3))
        assertEquals(1L, costPerWear(Long.MAX_VALUE, Long.MAX_VALUE))
        assertNull(costPerWear(null, 4))
        assertNull(costPerWear(1250, 0))
        assertEquals("总价未知 · 尚未穿着", wearCostLabel(null, 0))
    }
}
