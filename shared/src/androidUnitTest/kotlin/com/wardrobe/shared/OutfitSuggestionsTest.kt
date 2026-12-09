package com.wardrobe.shared

import com.wardrobe.shared.catalog.*
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** 验证离线排序和锁定的可重复规则。 */
class OutfitSuggestionsTest {
    private val today = "2026-12-09"
    private val top = item(10, OutfitPosition.TOP, ClothingColor.WHITE, "通勤")
    private val pants = item(20, OutfitPosition.BOTTOM, ClothingColor.BLACK, "通勤", 5, 6)
    private val jeans = item(21, OutfitPosition.BOTTOM, ClothingColor.BLUE, "通勤", 4, 4)
    private val skirt = item(22, OutfitPosition.BOTTOM, ClothingColor.WHITE, "复古", 3, 0)
    private val shoes = item(30, OutfitPosition.SHOES, ClothingColor.WHITE, wears = 8)
    private val boots = item(31, OutfitPosition.SHOES, ClothingColor.BLACK, "通勤", 4, 7)

    /** 实穿只计不同自然日，窗口两端包含，缺字段不加分。 */
    @Test
    fun calculatesExactPairScores() {
        val unknown = item(90, OutfitPosition.BOTTOM)
        val start = stepWearDay(today, -179)
        val records = listOf(SuggestionWear(start, setOf(10, 20)), SuggestionWear(today, setOf(10, 20)),
            SuggestionWear(today, setOf(10, 20, 22)), SuggestionWear(today, setOf(90)),
            SuggestionWear(stepWearDay(start, -1), setOf(10, 20)))
        val engine = OutfitSuggestions(top, listOf(top, pants, skirt, unknown), records, today)
        assertEquals(15, engine.pairScore(pants.garment))
        assertEquals(7, engine.pairScore(skirt.garment))
        assertEquals(0, engine.pairScore(unknown.garment))
    }

    /** 三类推荐去重、较新历史优先，锁定成员和位置决定推荐与替换。 */
    @Test
    fun ordersRecommendationsAndRestrictsReplacement() {
        val sameAsJeans = jeans.copy(garment = jeans.garment.copy(id = 23L, name = "备用牛仔裤"))
        val records = listOf(SuggestionWear("2026-12-07", setOf(10, 20, 31)),
            SuggestionWear("2026-12-08", setOf(10, 20, 30)), SuggestionWear("2026-12-08", setOf(10, 22, 91)))
        val items = listOf(top, sameAsJeans, skirt, boots, shoes, jeans, pants)
        val engine = OutfitSuggestions(top, items, records, today)
        val options = engine.recommend(listOf(shoes))
        assertEquals(listOf("穿过的搭配", "试试新搭法", "带上少穿款"), options.map { it.label })
        assertEquals(listOf(setOf(10L, 20L, 30L), setOf(10L, 21L, 30L), setOf(10L, 22L, 30L)),
            options.map { it.look.ids })
        assertEquals(options, OutfitSuggestions(top, items.reversed(), records.reversed(), today).recommend(listOf(shoes)))
        val look = options.first().look
        assertEquals(listOf(sameAsJeans), engine.replacements(look, OutfitPosition.BOTTOM, "备用 牛仔"))
        assertEquals(listOf(boots), engine.replacements(look, OutfitPosition.SHOES, ""))
        assertEquals(1, engine.recommend(listOf(pants, shoes)).size)
    }

    /** 连体与上下装互斥，缺少下装时保留起点由页面提示。 */
    @Test
    fun keepsBodyTypesCompatible() {
        val dress = item(11, OutfitPosition.ONE_PIECE)
        val items = listOf(top, dress, pants, shoes)
        val withShoes = OutfitSuggestions(shoes, items, emptyList(), today).recommend(emptyList())
        assertEquals(setOf(setOf(10L, 20L, 30L), setOf(11L, 30L)), withShoes.map { it.look.ids }.toSet())
        val withDress = OutfitSuggestions(dress, items, emptyList(), today).recommend(emptyList()).single()
        assertEquals(setOf(11L, 30L), withDress.look.ids)
        assertTrue(OutfitSuggestions(top, listOf(top, shoes), emptyList(), today).recommend(emptyList()).isEmpty())
    }

    /** 构造不依赖持久化存储的衣物与位置。 */
    private fun item(id: Long, part: OutfitPosition, color: ClothingColor? = null, style: String? = null,
        rating: Int? = null, wears: Long = 0) = SuggestionPiece(Garment(id = id, name = "样衣$id",
        colors = listOfNotNull(color?.let { GarmentColor(it, true) }), mainStyle = style, rating = rating, wearCount = wears), part)
}
