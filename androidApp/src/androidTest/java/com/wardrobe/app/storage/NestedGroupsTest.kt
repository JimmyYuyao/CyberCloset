package com.wardrobe.app.storage

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.wardrobe.shared.catalog.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** 验证真实 Room 查询中的层级关系、排序和兼容边界。 */
@RunWith(AndroidJUnit4::class)
class NestedGroupsTest {
    /** 祖先重叠只计一次，移动与删除受树约束保护。 */
    @Test
    fun descendantsAreDeduplicatedAndMovesPreserveDirectMembership() = runBlocking {
        inMemory { store ->
            val category = store.categories().first().id
            val shirt = store.save(Garment(name = "白衬衫", categoryId = category, price = Price(PriceMode.FULL, full = 10_000))).first
            val shoes = store.save(Garment(name = "运动鞋", categoryId = category, price = Price(PriceMode.FULL, full = 20_000))).first
            val root = store.saveGroup(null, "通勤", GroupKind.COLLECTION)
            val summer = store.saveGroup(null, "夏季", GroupKind.COLLECTION, root)
            val office = store.saveGroup(null, "办公室", GroupKind.COLLECTION, summer)
            val light = store.saveGroup(null, "轻便", GroupKind.COLLECTION, office)
            val outfit = store.saveGroup(null, "出行搭配", GroupKind.OUTFIT, root)
            val trip = store.saveGroup(null, "旅行", GroupKind.COLLECTION)
            val otherSummer = store.saveGroup(null, "夏季", GroupKind.COLLECTION, trip)
            assertNotEquals(summer, otherSummer)
            for (parent in listOf(light, outfit)) {
                assertTrue(runCatching { store.saveGroup(null, "不允许", GroupKind.COLLECTION, parent) }.exceptionOrNull() is WardrobeError)
            }
            assertTrue(runCatching { store.saveGroup(null, "夏季 ", GroupKind.COLLECTION, root) }.exceptionOrNull() is WardrobeError)

            store.changeGarmentGroups(shirt, setOf(root, office, light), emptySet())
            store.changeGarmentGroups(shoes, setOf(root, outfit), emptySet())
            store.updateOutfitSlot(outfit, shoes, "鞋")
            assertEquals(setOf(root, office, light), store.garmentGroups(shirt))
            assertEquals(2, store.groups().first { it.id == root }.memberCount)
            assertEquals(setOf(root, office, light), store.groupMembers(root, false, 0, 10).items.last().sources.toSet())
            assertEquals(listOf(root, summer, office, light), store.groups().first { it.id == light }.path.map { it.id })
            assertEquals(listOf(shirt), store.search(CatalogFilter(keyword = "衬衫", groups = setOf(root, office)), 0, 10).items.map { it.id })
            assertEquals("¥300.00", store.spending(SpendingScope.Groups(setOf(root, office, outfit))).known)
            assertTrue(runCatching { store.moveGroup(root, light) }.exceptionOrNull() is WardrobeError)
            assertTrue(runCatching { store.moveGroup(summer, office) }.exceptionOrNull() is WardrobeError)
            assertTrue(runCatching { store.moveGroup(summer, trip) }.exceptionOrNull() is WardrobeError)
            assertTrue(runCatching { store.deleteGroup(root) }.exceptionOrNull() is WardrobeError)

            store.changeGarmentGroups(shirt, emptySet(), setOf(root))
            assertEquals(listOf(shoes), store.groupMembers(root, true, 0, 10).items.map { it.garmentId })
            assertFalse(store.groupMembers(root, false, 0, 10).items.last().direct)
            store.saveGroup(summer, "夏天", GroupKind.COLLECTION)
            store.moveGroup(summer, trip)
            assertEquals(listOf(shoes), store.groupMembers(root, false, 0, 10).items.map { it.garmentId })
            assertEquals(listOf(shirt), store.groupMembers(trip, false, 0, 10).items.map { it.garmentId })
            assertEquals("鞋", store.groupMembers(outfit, true, 0, 10).items.single().slot)
            assertEquals(setOf(office, light), store.garmentGroups(shirt))
            store.deleteGroup(light)
            assertEquals(setOf(office), store.garmentGroups(shirt))
            assertNotNull(store.read(shirt))
        }
    }

    /** 对各类排序验证方向、缺失值、同键分页及代表分组路径。 */
    @Test
    fun sortingKeepsUnknownAtEndAndUsesStableKeys() = runBlocking {
        inMemory { store ->
            val category = store.categories().first().id
            val brandA = store.saveBrand(null, null, "Alpha", "", "")
            val brandB = store.saveBrand(null, null, "Bravo", "", "")
            val seriesA = store.saveBrand(null, brandA, "Daily", "", "")
            val seriesB = store.saveBrand(null, brandB, "Daily", "", "")
            val zero = store.save(Garment(name = "零元", categoryId = category, purchasedOn = "2025-04-03",
                price = Price(PriceMode.FULL, full = 0), brandId = brandB, seriesId = seriesB)).first
            val regular = store.save(Garment(name = "已知总价", categoryId = category, purchasedOn = "2025-06-03",
                price = Price(PriceMode.FULL, full = 10_000), brandId = brandA, seriesId = seriesA)).first
            val unknown = store.save(Garment(name = "尾款待补", categoryId = category,
                price = Price(PriceMode.SPLIT, deposit = 1_000))).first
            val another = store.save(Garment(name = "同价", categoryId = category, purchasedOn = "2025-06-03",
                price = Price(PriceMode.FULL, full = 10_000))).first
            store.updateWearCount(zero, WearCountChange.Set(1))
            store.updateWearCount(regular, WearCountChange.Set(3))
            store.updateWearCount(another, WearCountChange.Set(2))
            val alpha = store.saveGroup(null, "Alpha", GroupKind.COLLECTION)
            val beta = store.saveGroup(null, "Beta", GroupKind.COLLECTION)
            store.changeGarmentGroups(regular, setOf(alpha, beta), emptySet())
            store.changeGarmentGroups(zero, setOf(beta), emptySet())
            suspend fun order(sort: CatalogSort, descending: Boolean): List<Long> =
                store.search(CatalogFilter(sort = sort, sortDescending = descending), 0, 20).items.map { it.id }

            assertEquals(listOf(zero, another, regular, unknown), order(CatalogSort.PRICE, false))
            assertEquals(listOf(another, regular, zero, unknown), order(CatalogSort.PRICE, true))
            assertEquals(listOf(zero, another, regular, unknown), order(CatalogSort.PURCHASE, false))
            assertEquals(listOf(another, regular, zero, unknown), order(CatalogSort.PURCHASE, true))
            assertEquals(listOf(unknown, zero, another, regular), order(CatalogSort.WEAR, false))
            assertEquals(listOf(regular, another, zero, unknown), order(CatalogSort.WEAR, true))
            assertEquals(listOf(zero, regular, another, unknown), order(CatalogSort.COST, false))
            assertEquals(listOf(another, regular, zero, unknown), order(CatalogSort.COST, true))
            assertEquals(listOf(regular, zero, another, unknown), order(CatalogSort.SERIES, false))
            assertEquals(listOf(zero, regular, another, unknown), order(CatalogSort.SERIES, true))
            assertEquals(listOf(regular, zero, another, unknown), order(CatalogSort.GROUP, false))
            assertEquals(listOf(zero, regular, another, unknown), order(CatalogSort.GROUP, true))

            val filter = CatalogFilter(sort = CatalogSort.GROUP, groups = setOf(beta))
            val page = store.search(filter, 0, 1)
            assertEquals(2, page.total)
            assertEquals("Beta", page.groupPaths[regular])
            assertEquals(listOf(regular), page.items.map { it.id })
            assertEquals(listOf(zero), store.search(filter, 1, 1).items.map { it.id })
        }
    }

    /** 将每个场景隔离在独立的 Room 数据库中并在结束时关闭。 */
    private suspend fun inMemory(action: suspend (WardrobeStore) -> Unit) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, WardrobeDatabase::class.java).build()
        try {
            action(WardrobeStore(db))
        } finally {
            db.close()
        }
    }
}
