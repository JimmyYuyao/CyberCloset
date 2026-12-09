package com.wardrobe.app.storage

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.wardrobe.shared.catalog.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

/** 使用 Room 数据核对统计的分档、日期、分组和主风格。 */
@RunWith(AndroidJUnit4::class)
class WardrobeStatisticsTest {
    /** 检查四个价格的边界、金额缺失及去重后的两种时间范围。 */
    @Test
    fun pricesAndDatedWearUseIndependentDenominators() = runBlocking {
        withStore { store, statistics ->
            val category = store.categories().first().id
            suspend fun add(name: String, price: Price) = store.save(Garment(name = name, categoryId = category, price = price)).first
            val free = add("零元", Price(PriceMode.FULL, full = 0))
            val shirt = add("衬衫", Price(PriceMode.FULL, full = 10_000))
            add("三百", Price(PriceMode.FULL, full = 30_000))
            add("六百", Price(PriceMode.FULL, full = 60_000))
            add("待尾款", Price(PriceMode.SPLIT, deposit = 3_000))
            add("未记录金额", Price(PriceMode.NONE))

            val prices = statistics.report(StatisticsQuery(dimension = StatisticsDimension.PRICE))
            assertEquals(6, prices.buckets.size)
            assertTrue(prices.buckets.all { it.value == "1 件" })
            assertEquals(listOf(free), prices.buckets.first().items)
            val amounts = statistics.report(StatisticsQuery(measure = StatisticsMeasure.AMOUNT))
            assertEquals("¥1030.00", amounts.total)
            assertEquals(1, amounts.missingPrice)
            assertEquals(1, amounts.incompletePrice)

            store.updateWearCount(shirt, WearCountChange.Set(3))
            val wear = WearStore(store.db) { today }
            for (offset in listOf(0, 0, -29, -30, -90)) {
                wear.save(WearDraft(UUID.randomUUID().toString(), stepWearDay(today, offset), WearStatus.WORN, listOf(shirt)))
            }
            wear.save(WearDraft(UUID.randomUUID().toString(), stepWearDay(today, 1), WearStatus.PLANNED, listOf(shirt)))

            assertEquals("2 件次", statistics.report(StatisticsQuery(measure = StatisticsMeasure.RECENT_30)).total)
            assertEquals("3 件次", statistics.report(StatisticsQuery(measure = StatisticsMeasure.RECENT_90)).total)
            assertEquals("7 件次", statistics.report(StatisticsQuery(measure = StatisticsMeasure.ALL_WEAR)).total)
            val frequency = statistics.report(StatisticsQuery(dimension = StatisticsDimension.WEAR))
            assertEquals(listOf(shirt), frequency.buckets.single { it.label == "5–9 次" }.items)
            assertEquals("5 件", frequency.buckets.single { it.label == "0 次" }.value)
        }
    }

    /** 检查父组去重、仅套装的分组口径、品牌下钻及风格批量保存回滚。 */
    @Test
    fun branchAndBrandDrillDownWithAtomicStyles() = runBlocking {
        withStore { store, statistics ->
            val category = store.categories().first().id
            val brand = store.brands().first()
            val series = store.saveBrand(null, brand.id, "基础", "", "")
            val shirt = store.save(Garment(name = "衬衫", categoryId = category, brandId = brand.id, seriesId = series)).first
            val shoe = store.save(Garment(name = "鞋", categoryId = category, brandId = brand.id)).first
            val parent = store.saveGroup(null, "通勤", GroupKind.COLLECTION)
            val child = store.saveGroup(null, "夏季", GroupKind.COLLECTION, parent)
            val travel = store.saveGroup(null, "出游", GroupKind.COLLECTION)
            val outfit = store.saveGroup(null, "周末", GroupKind.OUTFIT)
            store.changeGarmentGroups(shirt, setOf(parent, child, travel), emptySet())
            store.changeGarmentGroups(shoe, setOf(outfit), emptySet())

            val result = statistics.report(StatisticsQuery(dimension = StatisticsDimension.GROUP))
            assertEquals(listOf(shirt), result.buckets.single { it.target == parent }.items)
            assertEquals(listOf(shirt), result.buckets.single { it.target == travel }.items)
            val coverage = statistics.report(StatisticsQuery(dimension = StatisticsDimension.GROUP_COVERAGE))
            assertEquals(listOf(shoe), coverage.buckets.single { it.label == "未入普通组" }.items)
            assertEquals(listOf(shirt), coverage.buckets.single { it.label == "加入多组" }.items)
            val brandDetails = statistics.report(StatisticsQuery(brand = brand.id))
            assertEquals(listOf(shirt), brandDetails.buckets.single { it.target == series }.items)
            assertEquals(listOf(shoe), brandDetails.buckets.single { it.label == "未填品牌分类" }.items)

            assertNull(store.read(shirt)?.mainStyle)
            store.saveMainStyle(setOf(shirt, shoe), " 通勤 ")
            assertTrue(runCatching { store.saveMainStyle(setOf(shirt, Long.MAX_VALUE), "休闲") }.isFailure)
            assertEquals("通勤", store.read(shirt)?.mainStyle)
            assertEquals("通勤", store.read(shoe)?.mainStyle)
            val style = statistics.report(StatisticsQuery(group = parent, dimension = StatisticsDimension.STYLE))
            assertEquals(listOf(shirt), style.buckets.single { it.label == "通勤" }.items)
            store.saveMainStyle(setOf(shirt), null)
            assertEquals("未标注", statistics.report(StatisticsQuery(group = parent, dimension = StatisticsDimension.STYLE)).buckets.single().label)
        }
    }

    /** 每个用例独立创建数据库和固定的统计日。 */
    private suspend fun withStore(verify: suspend (WardrobeStore, WardrobeStatisticsStore) -> Unit) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, WardrobeDatabase::class.java).build()
        try { verify(WardrobeStore(db), WardrobeStatisticsStore(db) { today }) } finally { db.close() }
    }

    private val today = "2026-12-09"
}
