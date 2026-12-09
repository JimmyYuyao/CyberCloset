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

/** 验证从单件反查两种来源和历史复用的事务语义。 */
@RunWith(AndroidJUnit4::class)
class OutfitLookupTest {
    /** 不同路径的同名套装各保留一条，同日已穿用游标翻页。 */
    @Test
    fun pagesSameNamesAndSameDaySourcesWithoutPlans() = runBlocking {
        withStore { store, wear ->
            val shirt = store.save(Garment(name = "衬衫", categoryId = store.categories().first().id)).first
            val work = store.saveGroup(null, "工作", GroupKind.COLLECTION)
            val travel = store.saveGroup(null, "出游", GroupKind.COLLECTION)
            val a = store.saveGroup(null, "通勤搭配", GroupKind.OUTFIT, work)
            val b = store.saveGroup(null, "通勤搭配", GroupKind.OUTFIT, travel)
            store.changeGarmentGroups(shirt, setOf(work, a, b), emptySet())
            val first = wear.outfitMatches(shirt, null, 1).single()
            val second = wear.outfitMatches(shirt, first.id, 1).single()
            assertEquals(setOf("工作 / 通勤搭配", "出游 / 通勤搭配"), setOf(first.path, second.path))
            assertTrue(wear.outfitMatches(shirt, second.id, 1).isEmpty())
            val earlier = wear.save(draft("2026-12-07", shirt)).saved
            val later = listOf(wear.save(draft("2026-12-08", shirt)), wear.save(draft("2026-12-08", shirt)))
            wear.save(draft("2026-12-09", shirt).copy(status = WearStatus.PLANNED))
            val h1 = wear.wornMatches(shirt, null, 1).single()
            val h2 = wear.wornMatches(shirt, h1.position, 1).single()
            val h3 = wear.wornMatches(shirt, h2.position, 1).single()
            assertEquals(later.map { it.saved.id }.toSet(), setOf(h1.position.id, h2.position.id))
            assertEquals(earlier.id, h3.position.id)
            assertTrue(wear.wornMatches(shirt, h3.position, 1).isEmpty())
            store.changeGroupMembers(a, emptySet(), setOf(shirt))
            assertEquals(b, wear.outfitMatches(shirt, null, 1).single().id)
            assertEquals(3, wear.wornMatches(shirt, null, 20).size)
        }
    }

    /** 已删除的成员仍可读原名，再记一次使用可用成员和新记录 ID。 */
    @Test
    fun reusesLiveSnapshotAndLeavesOriginalAndSameDayCount() = runBlocking {
        withStore { store, wear ->
            val category = store.categories().first().id
            val shirt = store.save(Garment(name = "衬衫", categoryId = category)).first
            val trousers = store.save(Garment(name = "旧长裤", categoryId = category)).first
            val original = wear.save(draft("2026-12-07", shirt, trousers)).saved
            store.delete(trousers)
            val snapshot = requireNotNull(wear.record(original.id))
            assertEquals(listOf("衬衫", "旧长裤"), snapshot.items.map { it.name })
            assertEquals(listOf(shirt, null), snapshot.items.map { it.garmentId })
            val existingToday = wear.save(draft("2026-12-09", shirt)).saved
            val reused = wear.save(draft("2026-12-09", *snapshot.items.mapNotNull { it.garmentId }.toLongArray()))
            assertNotEquals(original.id, reused.saved.id)
            assertEquals(2L, store.read(shirt)?.wearCount)
            wear.undo(reused)
            assertEquals(snapshot, wear.record(original.id))
            assertEquals(listOf(existingToday.id), wear.calendar("2026-12-09").entries.map { it.id })
            assertEquals(2L, store.read(shirt)?.wearCount)
        }
    }

    /** 推荐历史保留完整快照，套装成员和位置一起保存，失效成员回滚创建。 */
    @Test
    fun preservesSuggestionSourcesAndSavesOutfitAtomically() = runBlocking {
        withStore { store, wear ->
            val type = store.categories().first().id
            val shirt = store.save(Garment(name = "推荐衬衫", categoryId = type)).first
            val trousers = store.save(Garment(name = "推荐长裤", categoryId = type)).first
            wear.save(draft("2026-12-06", shirt, trousers))
            wear.save(draft("2026-12-07", shirt, trousers))
            wear.save(draft("2026-12-08", shirt))
            wear.save(draft("2026-12-09", shirt, trousers).copy(status = WearStatus.PLANNED))
            val expected = setOf(SuggestionWear("2026-12-07", setOf(shirt, trousers)), SuggestionWear("2026-12-08", setOf(shirt)))
            assertEquals(expected, wear.suggestionWear(shirt, "2026-12-07", "2026-12-09").toSet())
            val id = store.saveGroup(null, "离线推荐套装", GroupKind.OUTFIT, initialSlots = mapOf(shirt to "上装", trousers to "下装"))
            assertEquals(mapOf(shirt to "上装", trousers to "下装"),
                store.groupMembers(id, true, 0, 10).items.associate { it.garmentId to it.slot })
            store.delete(trousers)
            assertEquals(expected, wear.suggestionWear(shirt, "2026-12-07", "2026-12-09").toSet())
            val failure = runCatching {
                store.saveGroup(null, "失效套装", GroupKind.OUTFIT, initialSlots = mapOf(shirt to "上装", trousers to "下装"))
            }.exceptionOrNull()
            assertTrue(failure is WardrobeError)
            assertFalse(store.groups().any { it.name == "失效套装" })
        }
    }

    /** 生成独立的已穿来源。 */
    private fun draft(day: String, vararg ids: Long) = WearDraft(UUID.randomUUID().toString(), day, WearStatus.WORN, ids.toList())

    /** 在独立数据库运行分页及历史查询。 */
    private suspend fun withStore(run: suspend (WardrobeStore, WearStore) -> Unit) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, WardrobeDatabase::class.java).build()
        try { run(WardrobeStore(db), WearStore(db) { "2026-12-09" }) } finally { db.close() }
    }
}
