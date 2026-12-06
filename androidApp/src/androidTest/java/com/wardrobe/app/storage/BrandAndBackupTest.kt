package com.wardrobe.app.storage

import android.content.ContextWrapper
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.wardrobe.app.backup.WardrobeBackup
import com.wardrobe.app.media.PhotoFiles
import com.wardrobe.shared.catalog.CatalogFilter
import com.wardrobe.shared.catalog.Garment
import com.wardrobe.shared.catalog.Price
import com.wardrobe.shared.catalog.PriceMode
import com.wardrobe.shared.catalog.WardrobeError
import com.wardrobe.shared.catalog.WearCountChange
import com.wardrobe.shared.catalog.matchingBrands
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class BrandAndBackupTest {
    private suspend fun <T> withDatabase(context: Context, block: suspend (WardrobeDatabase) -> T): T {
        val database = Room.inMemoryDatabaseBuilder(context, WardrobeDatabase::class.java).build()
        return try {
            block(database)
        } finally {
            database.close()
        }
    }

    @Test
    fun brandSearchAndFilterRespectBrandIdentity(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        withDatabase(context) { database ->
            val store = WardrobeStore(database)
            val category = store.categories().first { it.parentId != null }.id
            val catalog = store.brands()
            val uniqlo = matchingBrands(catalog, "yk").single { it.name == "优衣库" }
            assertEquals(uniqlo, matchingBrands(catalog, "youyiku").single())
            val series = catalog.single { it.name == "AIRism" }
            val second = store.saveBrand(null, null, "小鹿", "", "xiao lu")
            val duplicateName = store.saveBrand(null, second, "AIRism", "", "")
            val item = Garment(name = "衬衣", categoryId = category, brandId = uniqlo.id, seriesId = series.id)
            val id = store.save(item).first
            store.save(item.copy(name = "另一件", brandId = second, seriesId = duplicateName))
            val filter = CatalogFilter(categories = setOf(category), brands = setOf(uniqlo.id), series = setOf(series.id))
            assertEquals(listOf(id), store.search(filter, 0, 20).items.map { it.id })
            store.saveBrand(series.id, uniqlo.id, "轻透系列", "", "")
            assertEquals(series.id, store.read(id)?.seriesId)
            assertTrue(runCatching { store.deleteBrand(series.id) }.exceptionOrNull() is WardrobeError)
            assertTrue(runCatching { store.save(item.copy(brandId = second, seriesId = series.id)) }.exceptionOrNull() is WardrobeError)
        }
    }

    @Test
    fun backupRoundTripKeepsFiveImagesAndFailureLeavesRestoredWardrobe(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val workspace = File(context.cacheDir, "backup-test-${java.util.UUID.randomUUID()}").apply { mkdir() }
        fun sandbox(name: String) = object : ContextWrapper(context) {
            private val folder = File(workspace, name).apply { mkdir() }
            override fun getFilesDir(): File = folder
            override fun getCacheDir(): File = folder
        }
        try {
            withDatabase(context) { source ->
                withDatabase(context) { target ->
                    val sourceContext = sandbox("source")
                    val targetContext = sandbox("target")
                    val store = WardrobeStore(source)
                    val restored = WardrobeStore(target)
                    val category = store.categories().first { it.parentId != null }.id
                    val series = store.brands().first { it.parentId != null }
                    val files = PhotoFiles(sourceContext)
                    val original = File(workspace, "original.jpg")
                    fun createPhoto(index: Int): com.wardrobe.shared.catalog.GarmentPhoto {
                        val bitmap = Bitmap.createBitmap(64, 48, Bitmap.Config.ARGB_8888)
                        bitmap.eraseColor(0xff881100.toInt() or (index * 40))
                        original.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
                        bitmap.recycle()
                        return files.import(Uri.fromFile(original))
                    }
                    val photos = (1..5).map(::createPhoto)
                    val id = store.save(Garment(name = "换机样衣", categoryId = category, brandId = series.parentId,
                        seriesId = series.id, notes = "测试备注", price = Price(PriceMode.FULL, full = 10000),
                        size = "M", photos = photos)).first
                    store.updateWearCount(id, WearCountChange.Set(3))
                    store.setPreference("theme", "cute")
                    store.setPreference("grid-columns", "2")
                    val archive = File(workspace, "wardrobe.zip")
                    assertEquals(5, WardrobeBackup(sourceContext, store).export(Uri.fromFile(archive)).photos)
                    val service = WardrobeBackup(targetContext, restored)
                    val pending = service.prepare(Uri.fromFile(archive))
                    assertEquals(1, pending.summary.garments)
                    service.restore(pending)
                    val after = restored.read(id)!!
                    assertEquals(store.read(id)?.copy(photos = after.photos), after)
                    assertEquals("cute", restored.preference("theme"))
                    assertEquals("2", restored.preference("grid-columns"))
                    val targetFiles = PhotoFiles(targetContext)
                    photos.zip(after.photos).forEach { (expected, converted) ->
                        for (thumb in listOf(false, true)) {
                            assertArrayEquals(File(Uri.parse(files.url(expected, thumb)).path!!).readBytes(),
                                File(Uri.parse(targetFiles.url(converted, thumb)).path!!).readBytes())
                        }
                    }
                    val failed = service.prepare(Uri.fromFile(archive))
                    File(failed.folder, "${photos[1].key}.jpg").delete()
                    assertTrue(runCatching { service.restore(failed) }.isFailure)
                    assertEquals(after, restored.read(id))
                    assertTrue(after.photos.all { File(Uri.parse(targetFiles.url(it, false)).path!!).isFile })
                    val damaged = File(workspace, "invalid.zip").apply { writeText("坏文件") }
                    assertTrue(runCatching { service.prepare(Uri.fromFile(damaged)) }.isFailure)
                    assertEquals(after, restored.read(id))
                }
            }
        } finally {
            workspace.deleteRecursively()
        }
    }
}
