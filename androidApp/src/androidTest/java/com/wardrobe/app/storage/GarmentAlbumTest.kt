package com.wardrobe.app.storage

import android.content.Context
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.wardrobe.shared.catalog.*
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class GarmentAlbumTest {
    @Test
    fun updatesFullAlbumAtomicallyAndKeepsLatestWearCount() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, WardrobeDatabase::class.java).build()
        try {
            val store = WardrobeStore(db)
            val shirts = store.categories().single { it.name == "衬衣" }
            val photos = (1..5).map { GarmentPhoto("photo-$it") }
            val colors = listOf(GarmentColor(ClothingColor.BLUE, true))
            val (id) = store.save(Garment(name = "蓝色衬衣", categoryId = shirts.id, size = " 165/84A ",
                notes = "保留备注", photos = photos, colors = colors))
            val original = requireNotNull(store.read(id))
            assertEquals("165/84A", original.size)
            assertEquals(0L, store.updateWearCount(id, WearCountChange.Decrement))
            coroutineScope {
                List(20) { async { store.updateWearCount(id, WearCountChange.Increment) } }.awaitAll()
            }
            val withReplacements = listOf(GarmentPhoto("new-cover"), photos[1], GarmentPhoto("new-third"), photos[3], photos[4])
            val (item, removed) = store.saveAlbum(id, withReplacements, colors, manualColors = true)
            assertEquals(setOf(photos[0], photos[2]), removed.toSet())
            assertEquals(withReplacements, item.photos)
            assertEquals(colors, item.colors)
            assertEquals(20L, item.wearCount)
            assertFalse(store.photoReferenced(photos[0].key))
            assertTrue(store.photoReferenced(photos[4].key))
            assertTrue(runCatching {
                store.saveAlbum(id, withReplacements + GarmentPhoto("extra"), emptyList(), manualColors = false)
            }.exceptionOrNull() is WardrobeError)
            assertEquals(item, store.read(id))
            assertEquals(19L, store.updateWearCount(id, WearCountChange.Decrement))
            store.save(item.copy(size = " ", colors = emptyList()))
            val updated = requireNotNull(store.read(id))
            assertNull(updated.size)
            assertEquals(19L, updated.wearCount)
            assertEquals("保留备注", updated.notes)
            assertEquals(withReplacements, updated.photos)
            assertTrue(updated.manualColors)
        } finally {
            db.close()
        }
    }

    @Test
    fun migratesVersionOneWithPhotosColorsAndDefaultFields() = runBlocking {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val filename = "migration-${UUID.randomUUID()}.db"
        val schema = instrumentation.context.assets.open("com.wardrobe.app.storage.WardrobeDatabase/1.json")
            .bufferedReader().use { JSONObject(it.readText()).getJSONObject("database") }
        try {
            context.openOrCreateDatabase(filename, Context.MODE_PRIVATE, null).use { legacy ->
                val entities = schema.getJSONArray("entities")
                for (index in 0 until entities.length()) {
                    val entity = entities.getJSONObject(index)
                    val table = entity.getString("tableName")
                    legacy.execSQL(entity.getString("createSql").replace("\${TABLE_NAME}", table))
                    val indices = entity.optJSONArray("indices") ?: continue
                    for (position in 0 until indices.length()) {
                        legacy.execSQL(indices.getJSONObject(position).getString("createSql").replace("\${TABLE_NAME}", table))
                    }
                }
                val setup = schema.getJSONArray("setupQueries")
                for (index in 0 until setup.length()) legacy.execSQL(setup.getString(index))
                legacy.execSQL("INSERT INTO category VALUES (1, NULL, '上装', '上装'), (2, 1, '衬衣', '衬衣'), (3, NULL, '舞台', '舞台'), (4, 3, '衬衣', '衬衣')")
                legacy.execSQL("INSERT INTO garment VALUES (1, 2, '旧衣物', '旧衣物', '2025-06-01', 'FULL', 2990, NULL, NULL, 2990, 4, '原有备注', 100, 200)")
                legacy.execSQL("INSERT INTO photo VALUES ('detail', 1, 1), ('cover', 1, 0)")
                legacy.execSQL("INSERT INTO garment_color VALUES (1, 'BLUE', 0, 1)")
                legacy.version = 1
            }
            fun open() = Room.databaseBuilder(context, WardrobeDatabase::class.java, filename)
                .addMigrations(WardrobeDatabase.MIGRATION_1_2, WardrobeDatabase.MIGRATION_2_3, WardrobeDatabase.MIGRATION_3_4).build()
            val upgraded = open()
            try {
                val store = WardrobeStore(upgraded)
                val item = requireNotNull(store.read(1))
                assertEquals("旧衣物", item.name)
                assertEquals(2L, item.categoryId)
                assertEquals(mapOf(2L to "衬衣（上装）", 4L to "衬衣（舞台）"), store.categories().associate { it.id to it.name })
                assertEquals("2025-06-01", item.purchasedOn)
                assertEquals(2990L, item.price.total)
                assertEquals("原有备注", item.notes)
                assertEquals(listOf(GarmentPhoto("cover"), GarmentPhoto("detail")), item.photos)
                assertEquals(listOf(GarmentColor(ClothingColor.BLUE, true)), item.colors)
                assertTrue(item.manualColors)
                assertNull(item.size)
                assertEquals(0L, item.wearCount)
                store.save(item.copy(size = "38"))
                store.updateWearCount(item.id, WearCountChange.Set(7))
            } finally {
                upgraded.close()
            }
            val reopened = open()
            try {
                val saved = requireNotNull(WardrobeStore(reopened).read(1))
                assertEquals("38", saved.size)
                assertEquals(7L, saved.wearCount)
                assertEquals(listOf(GarmentPhoto("cover"), GarmentPhoto("detail")), saved.photos)
            } finally {
                reopened.close()
            }
        } finally {
            context.deleteDatabase(filename)
        }
        Unit
    }
}
