package com.wardrobe.app.storage

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.wardrobe.shared.catalog.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WardrobeStoreTest {
    @Test
    fun queriesCombinedFieldsAndMigratesWithoutDeletingGarments() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, WardrobeDatabase::class.java).build()
        try {
            val store = WardrobeStore(db)
            val initial = store.categories()
            val shoes = initial.single { it.name == "鞋履" }
            val boots = initial.single { it.name == "短靴" }
            val sport = initial.single { it.name == "运动鞋" }
            val priced = Garment(name = "蓝色 OXFORD 短靴 %", categoryId = boots.id, purchasedOn = "2025-12-31",
                price = Price(PriceMode.SPLIT, deposit = 8_000, balance = 22_000), rating = 4,
                photos = listOf(GarmentPhoto("photo-one")), colors = listOf(GarmentColor(ClothingColor.BLUE, true)))
            val (id) = store.save(priced)
            store.save(priced.copy(name = "蓝色 OXFORD 短靴 B", price = Price(PriceMode.SPLIT, deposit = 8_000), photos = emptyList()))
            val filter = CatalogFilter("oxford 蓝色", setOf(shoes.id), "2025-01-01", "2025-12-31", 30_000, 30_000, setOf(ClothingColor.BLUE, ClothingColor.BLACK))
            assertEquals(listOf(id), store.search(filter, 0, 10).items.map { it.id })
            assertEquals(listOf(id), store.search(CatalogFilter(keyword = "%"), 0, 10).items.map { it.id })
            assertEquals(2, store.search(CatalogFilter(sort = CatalogSort.PRICE), 0, 1).total)
            assertEquals(id, store.search(CatalogFilter(sort = CatalogSort.PRICE), 0, 1).items.single().id)
            assertTrue(runCatching { store.deleteCategory(boots.id, null) }.exceptionOrNull() is WardrobeError)
            assertTrue(runCatching { store.deleteCategory(shoes.id, null) }.exceptionOrNull() is WardrobeError)
            store.saveCategory(boots.id, shoes.id, "及踝靴")
            assertEquals("及踝靴", store.categories().single { it.id == boots.id }.name)
            store.deleteCategory(boots.id, sport.id)
            assertFalse(store.categories().any { it.id == boots.id })
            val moved = requireNotNull(store.read(id))
            assertEquals(sport.id, moved.categoryId)
            assertEquals(priced.photos, moved.photos)
            assertEquals(priced.colors, moved.colors)
            store.save(moved.copy(name = "新名称", rating = 5))
            assertEquals("新名称", store.read(id)?.name)
            assertEquals(5, store.read(id)?.rating)
            assertEquals(priced.photos, store.delete(id))
            assertNull(store.read(id))
            assertFalse(store.photoReferenced("photo-one"))
        } finally {
            db.close()
        }
    }
}
