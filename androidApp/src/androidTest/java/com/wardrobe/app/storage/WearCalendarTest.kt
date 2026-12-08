package com.wardrobe.app.storage

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.wardrobe.shared.catalog.*
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** 验证同日去重和撤销在真实 SQLite 写事务中成立。 */
@RunWith(AndroidJUnit4::class)
class WearCalendarTest {
    /** 实穿重试、两条来源、带旧累计的补记及最后来源撤除。 */
    @Test
    fun countsDistinctDaysAndReturnsConvertedCredits() = runBlocking {
        room { store, wear ->
            val id = store.save(Garment(name = "衬衫", categoryId = store.categories().first().id,
                price = Price(PriceMode.FULL, full = 12000))).first
            store.updateWearCount(id, WearCountChange.Set(7))
            val draft = draft("2026-12-08", listOf(id))
            val first = wear.save(draft)
            assertEquals(first.saved, wear.save(draft).saved)
            val second = wear.save(draft.copy(id = UUID.randomUUID().toString()))
            assertEquals(8L, store.read(id)?.wearCount)
            assertEquals(listOf("2026-12-08"), wear.history(id).dates)
            assertEquals("¥15.00/次", wearCostLabel(12000, store.read(id)!!.wearCount))
            wear.undo(second)
            assertEquals(8L, store.read(id)?.wearCount)
            val backfill = wear.save(draft("2026-12-07", listOf(id)).copy(fromUndated = setOf(id)))
            val other = wear.save(draft("2026-12-07", listOf(id)))
            assertEquals(WearHistory(6L, listOf("2026-12-08", "2026-12-07")), wear.history(id))
            wear.delete(backfill.saved)
            assertEquals(6L, wear.history(id).undated)
            wear.delete(other.saved)
            assertEquals(WearHistory(7L, listOf("2026-12-08")), wear.history(id))
            wear.undo(first)
            assertEquals(7L, store.read(id)?.wearCount)
            assertTrue(wear.history(id).dates.isEmpty())
        }
    }

    /** 计划转实穿可撤销，旧版本不能覆盖或撤回较新的内容。 */
    @Test
    fun restoresPlanAndPreservesRemovedGarmentSnapshot() = runBlocking {
        room { store, wear ->
            val category = store.categories().first().id
            val shirt = store.save(Garment(name = "衬衫", categoryId = category)).first
            val trousers = store.save(Garment(name = "长裤", categoryId = category)).first
            val plan = wear.save(draft("2026-12-08", listOf(shirt, trousers)).copy(status = WearStatus.PLANNED)).saved
            val changes = WearDraft(plan.id, plan.day, WearStatus.WORN, listOf(shirt), revision = plan.revision)
            val confirmed = wear.save(changes)
            assertEquals(1L, store.read(shirt)?.wearCount)
            assertTrue(runCatching { store.updateWearCount(shirt, WearCountChange.Set(0)) }.exceptionOrNull() is WardrobeError)
            wear.undo(confirmed)
            assertEquals(0L, store.read(shirt)?.wearCount)
            val restored = wear.calendar(plan.day).entries.single()
            assertEquals(WearStatus.PLANNED, restored.status)
            assertEquals(listOf(shirt, trousers), restored.items.map { it.garmentId })
            assertTrue(runCatching { wear.save(changes) }.exceptionOrNull() is WardrobeError)
            assertTrue(runCatching { wear.save(draft("2026-12-09", listOf(shirt))) }.exceptionOrNull() is WardrobeError)
            val record = wear.save(changes.copy(revision = restored.revision))
            store.delete(shirt)
            assertEquals("衬衫", wear.calendar(plan.day).entries.single().items.single().name)
            assertNull(wear.calendar(plan.day).entries.single().items.single().garmentId)
            wear.undo(record)
            assertEquals(listOf(null, trousers), wear.calendar(plan.day).entries.single().items.map { it.garmentId })
        }
    }

    /** 生成互相独立的实穿草稿。 */
    private fun draft(day: String, ids: List<Long>) = WearDraft(UUID.randomUUID().toString(), day, WearStatus.WORN, ids)

    /** 每个测试通过独立内存数据库运行。 */
    private suspend fun room(block: suspend (WardrobeStore, WearStore) -> Unit) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, WardrobeDatabase::class.java).build()
        try { block(WardrobeStore(db), WearStore(db) { "2026-12-08" }) } finally { db.close() }
    }
}
