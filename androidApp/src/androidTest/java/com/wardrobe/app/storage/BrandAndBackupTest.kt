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
import com.wardrobe.shared.catalog.GroupKind
import com.wardrobe.shared.catalog.Price
import com.wardrobe.shared.catalog.PriceMode
import com.wardrobe.shared.catalog.SpendingScope
import com.wardrobe.shared.catalog.WardrobeError
import com.wardrobe.shared.catalog.WearCountChange
import com.wardrobe.shared.catalog.matchingBrands
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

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
            val category = store.categories().first().id
            val catalog = store.brands()
            assertTrue(catalog.all { it.parentId == null })
            val uniqlo = matchingBrands(catalog, "yk").single { it.name == "优衣库" }
            assertEquals(uniqlo, matchingBrands(catalog, "youyiku").single())
            val series = store.saveBrand(null, uniqlo.id, "通勤", "", "")
            val second = store.saveBrand(null, null, "小鹿", "", "xiao lu")
            val duplicateName = store.saveBrand(null, second, "通勤", "", "")
            val otherSeries = store.saveBrand(null, second, "休闲", "", "")
            val item = Garment(name = "衬衣", categoryId = category, brandId = uniqlo.id, seriesId = series)
            val id = store.save(item).first
            val noSeries = store.save(item.copy(name = "未填系列", seriesId = null)).first
            val selected = store.save(item.copy(name = "另一件", brandId = second, seriesId = duplicateName)).first
            store.save(item.copy(name = "不同系列", brandId = second, seriesId = otherSeries))
            val differentCategory = store.categories().first { it.id != category }.id
            store.save(item.copy(name = "不同种类", categoryId = differentCategory))
            val filter = CatalogFilter(categories = setOf(category), brands = setOf(uniqlo.id), series = setOf(duplicateName))
            assertEquals(setOf(id, noSeries, selected), store.search(filter, 0, 20).items.map { it.id }.toSet())
            assertEquals(listOf(selected), store.search(filter.copy(brands = emptySet()), 0, 20).items.map { it.id })
            assertTrue(runCatching { store.saveBrand(null, uniqlo.id, "通勤", "", "") }.exceptionOrNull() is WardrobeError)
            store.saveBrand(series, uniqlo.id, "轻透系列", "", "")
            assertEquals(series, store.read(id)?.seriesId)
            assertTrue(runCatching { store.deleteBrand(series) }.exceptionOrNull() is WardrobeError)
            val wrongBrand = runCatching { store.save(item.copy(brandId = second)) }.exceptionOrNull()
            assertTrue(wrongBrand is WardrobeError)
            assertEquals("该分类不属于所选品牌。", wrongBrand?.message)
            val parentInUse = runCatching { store.deleteBrand(uniqlo.id) }.exceptionOrNull()
            assertTrue(parentInUse is WardrobeError)
            assertEquals("请先处理该品牌下的分类。", parentInUse?.message)
            val unused = store.saveBrand(null, second, "临时系列", "", "")
            store.deleteBrand(unused)
            assertFalse(store.brands().any { it.id == unused })
            assertTrue(store.brands().any { it.id == duplicateName && it.parentId == second })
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
                    val category = store.categories().first().id
                    val brand = store.brands().first()
                    val series = store.saveBrand(null, brand.id, "通勤", "", "")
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
                    val id = store.save(Garment(name = "换机样衣", categoryId = category, brandId = brand.id,
                        seriesId = series, notes = "测试备注", price = Price(PriceMode.FULL, full = 10000),
                        size = "M", photos = photos, mainStyle = "复古")).first
                    store.updateWearCount(id, WearCountChange.Set(3))
                    val wear = WearStore(source) { "2026-12-08" }
                    val dated = com.wardrobe.shared.catalog.WearDraft(java.util.UUID.randomUUID().toString(), "2026-12-07",
                        com.wardrobe.shared.catalog.WearStatus.WORN, listOf(id), fromUndated = setOf(id))
                    wear.save(dated)
                    val group = store.saveGroup(null, "出行", GroupKind.COLLECTION)
                    val outfit = store.saveGroup(null, "周末搭配", GroupKind.OUTFIT, group)
                    store.changeGroupMembers(group, setOf(id), emptySet())
                    store.changeGroupMembers(outfit, setOf(id), emptySet())
                    store.updateOutfitSlot(outfit, id, "上衣")
                    store.setPreference("theme", "cute")
                    store.setPreference("grid-columns", "2")
                    val archive = File(workspace, "wardrobe.zip")
                    assertEquals(5, WardrobeBackup(sourceContext, store).export(Uri.fromFile(archive)).photos)
                    val service = WardrobeBackup(targetContext, restored)
                    val pending = service.prepare(Uri.fromFile(archive))
                    assertEquals(1, pending.summary.garments)
                    assertEquals(2, pending.summary.groups)
                    service.restore(pending)
                    val after = restored.read(id)!!
                    assertEquals("复古", after.mainStyle)
                    val restoredWear = WearStore(target) { "2026-12-08" }
                    assertEquals(listOf("2026-12-07"), restoredWear.history(id).dates)
                    assertEquals(2L, restoredWear.history(id).undated)
                    assertEquals(store.read(id)?.copy(photos = after.photos), after)
                    assertEquals("cute", restored.preference("theme"))
                    assertEquals("2", restored.preference("grid-columns"))
                    assertEquals(listOf(id), restored.groupMembers(group, false, 0, 10).items.map { it.garmentId })
                    assertEquals("上衣", restored.groupMembers(outfit, true, 0, 10).items.single().slot)
                    assertEquals(group, restored.groups().single { it.id == outfit }.parentId)
                    val total = restored.spending(SpendingScope.Groups(setOf(group, outfit)))
                    assertEquals(1, total.lines.size)
                    assertEquals("¥100.00", total.total)
                    restored.changeGroupMembers(group, emptySet(), setOf(id))
                    restored.deleteGroup(outfit)
                    assertEquals(after, restored.read(id))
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
                    val cyclic = File(workspace, "cyclic.zip")
                    rewriteArchive(archive, cyclic, 4) { records ->
                        records.getJSONArray("wardrobe_group").getJSONObject(0).put("parentId", group)
                    }
                    assertTrue(runCatching { service.prepare(Uri.fromFile(cyclic)) }.isFailure)
                    assertEquals(after, restored.read(id))
                    val contradictory = File(workspace, "contradictory.zip")
                    rewriteArchive(archive, contradictory, 4) { it.put("wear_day", org.json.JSONArray()) }
                    assertTrue(runCatching { service.prepare(Uri.fromFile(contradictory)) }.isFailure)
                    val invalidStyle = File(workspace, "invalid-style.zip")
                    rewriteArchive(archive, invalidStyle, 5) {
                        it.getJSONArray("garment").getJSONObject(0).put("mainStyle", " ")
                    }
                    assertTrue(runCatching { service.prepare(Uri.fromFile(invalidStyle)) }.isFailure)
                    val previousStyle = File(workspace, "v4.zip")
                    rewriteArchive(archive, previousStyle, 4) {}
                    service.restore(service.prepare(Uri.fromFile(previousStyle)))
                    assertNull(restored.read(id)?.mainStyle)
                    assertEquals(2L, restoredWear.history(id).undated)
                    restoredWear.delete(restoredWear.calendar("2026-12-07").entries.single())
                    assertEquals(3L, restoredWear.history(id).undated)
                    assertEquals(3L, restored.read(id)?.wearCount)
                    val previous = File(workspace, "v3.zip")
                    rewriteArchive(archive, previous, 3) {}
                    service.restore(service.prepare(Uri.fromFile(previous)))
                    assertTrue(restoredWear.history(id).dates.isEmpty())
                    assertEquals(3L, restoredWear.history(id).undated)
                    val flat = File(workspace, "flat.zip")
                    rewriteArchive(archive, flat, 2) { records ->
                        val groups = records.getJSONArray("wardrobe_group")
                        for (index in 0 until groups.length()) groups.getJSONObject(index).remove("parentId")
                    }
                    service.restore(service.prepare(Uri.fromFile(flat)))
                    assertTrue(restored.groups().all { it.parentId == null })
                    assertEquals("上衣", restored.groupMembers(outfit, true, 0, 10).items.single().slot)
                    val legacy = File(workspace, "legacy.zip")
                    writeLegacyArchive(archive, legacy)
                    val old = service.prepare(Uri.fromFile(legacy))
                    service.restore(old)
                    assertEquals(5, restored.read(id)?.photos?.size)
                    assertEquals(category, restored.read(id)?.categoryId)
                    assertEquals(series, restored.read(id)?.seriesId)
                    assertTrue(restored.groups().isEmpty())
                }
            }
        } finally {
            workspace.deleteRecursively()
        }
    }

    /** 将当前备份转换为缺少分组的早期格式。 */
    private fun writeLegacyArchive(current: File, legacy: File) =
        rewriteArchive(current, legacy, 1) { records ->
            records.remove("wardrobe_group")
            records.remove("group_member")
            val categories = records.getJSONArray("category")
            val parent = 10_000L
            for (index in 0 until categories.length()) categories.getJSONObject(index).put("parentId", parent)
            categories.put(JSONObject().put("id", parent).put("parentId", JSONObject.NULL).put("name", "旧分组").put("nameKey", "旧分组"))
        }

    /** 重写备份记录并计算对应摘要，使测试能抵达关系校验。 */
    private fun rewriteArchive(current: File, outputFile: File, version: Int, transform: (JSONObject) -> Unit) {
        ZipFile(current).use { input ->
            val records = JSONObject(input.getInputStream(input.getEntry("wardrobe.json")).bufferedReader().use { it.readText() })
            val garments = records.getJSONArray("garment")
            if (version < 5) {
                for (index in 0 until garments.length()) garments.getJSONObject(index).remove("mainStyle")
            }
            if (version < 4) {
                for (table in listOf("wear_entry", "wear_entry_item", "wear_day")) records.remove(table)
                for (index in 0 until garments.length()) garments.getJSONObject(index).remove("undatedWearCount")
            }
            transform(records)
            val json = records.toString().toByteArray(Charsets.UTF_8)
            val checksum = MessageDigest.getInstance("SHA-256").digest(json).joinToString("") { "%02x".format(it) }
            val manifest = JSONObject(input.getInputStream(input.getEntry("manifest.json")).bufferedReader().use { it.readText() })
                .put("version", version).put("records", checksum).toString().toByteArray(Charsets.UTF_8)
            ZipOutputStream(outputFile.outputStream()).use { output ->
                for (entry in input.entries().asSequence()) {
                    output.putNextEntry(ZipEntry(entry.name))
                    when (entry.name) {
                        "wardrobe.json" -> output.write(json)
                        "manifest.json" -> output.write(manifest)
                        else -> input.getInputStream(entry).use { it.copyTo(output) }
                    }
                    output.closeEntry()
                }
            }
        }
    }
}
