package com.wardrobe.app.storage

import androidx.room.withTransaction
import androidx.sqlite.db.SimpleSQLiteQuery
import com.wardrobe.shared.catalog.*

internal class WardrobeStore(private val db: WardrobeDatabase) {
    private val dao = db.wardrobe()

    suspend fun categories(): List<Category> = db.withTransaction {
        if (!dao.seeded()) {
            for ((name, children) in defaultCategories) {
                val root = dao.addCategory(CategoryRow(parentId = null, name = name, nameKey = normalizedName(name)))
                for (child in children) dao.addCategory(CategoryRow(parentId = root, name = child, nameKey = normalizedName(child)))
            }
            dao.markSeeded(CatalogMetadata("category-seed"))
        }
        dao.categories().map { Category(it.id, it.parentId, it.name) }
    }

    suspend fun saveCategory(id: Long?, parentId: Long?, name: String): Long = db.withTransaction {
        val value = name.trim().ifEmpty { throw WardrobeError("请填写分类名称。") }
        val key = normalizedName(value)
        val original = id?.let { dao.category(it) ?: throw WardrobeError("该分类已删除。") }
        val parent = if (original == null) parentId else original.parentId
        if (parent != null && dao.category(parent)?.let { it.parentId == null } != true) throw WardrobeError("请选择有效的一级分组。")
        val duplicate = dao.sameName(parent, key)
        if (duplicate != null && duplicate.id != id) throw WardrobeError("该分组已有同名分类。")
        val row = CategoryRow(id ?: 0, parent, value, key)
        if (id == null) dao.addCategory(row) else id.also { dao.updateCategory(row) }
    }

    suspend fun deleteCategory(id: Long, replacementId: Long?) = db.withTransaction {
        if (dao.category(id) == null) throw WardrobeError("该分类已删除。")
        if (dao.hasChildren(id)) throw WardrobeError("请先处理此分组下的二级种类。")
        if (dao.categoryCount(id) > 0) {
            val replacement = replacementId?.let { dao.category(it) }
            if (replacement?.parentId == null || replacement.id == id) throw WardrobeError("请先选择接收衣物的其他种类。")
            dao.moveCategory(id, replacement.id)
        }
        dao.deleteCategory(id)
    }

    suspend fun categoryCount(id: Long): Int = dao.categoryCount(id)

    suspend fun read(id: Long): Garment? = dao.garment(id)?.toDomain()

    suspend fun search(filter: CatalogFilter, offset: Int, limit: Int): CatalogPage = db.withTransaction {
        val where = arrayListOf<String>()
        val args = arrayListOf<Any>()
        for (token in keywords(filter.keyword)) {
            where += "g.nameKey LIKE ? ESCAPE '\\'"
            args += "%${escapeSearchToken(token)}%"
        }
        if (filter.categories.isNotEmpty()) {
            val marks = filter.categories.joinToString { "?" }
            where += "(g.categoryId IN ($marks) OR g.categoryId IN (SELECT id FROM category WHERE parentId IN ($marks)))"
            args.addAll(filter.categories)
            args.addAll(filter.categories)
        }
        for ((column, value) in listOf("g.purchasedOn >=" to filter.dateFrom, "g.purchasedOn <=" to filter.dateTo,
            "g.total >=" to filter.priceFrom, "g.total <=" to filter.priceTo)) {
            if (value != null) {
                where += "$column ?"
                args += value
            }
        }
        if (filter.colors.isNotEmpty()) {
            where += "EXISTS(SELECT 1 FROM garment_color c WHERE c.garmentId = g.id AND c.color IN (${filter.colors.joinToString { "?" }}))"
            args.addAll(filter.colors.map { it.name })
        }
        val clause = if (where.isEmpty()) "" else where.joinToString(separator = " AND ", prefix = "WHERE ")
        val order = when (filter.sort) {
            CatalogSort.RECENT -> "g.updatedAt DESC, g.id DESC"
            CatalogSort.PURCHASE -> "g.purchasedOn IS NULL, g.purchasedOn DESC, g.id DESC"
            CatalogSort.PRICE -> "g.total IS NULL, g.total ASC, g.id ASC"
        }
        val total = dao.count(SimpleSQLiteQuery("SELECT count(*) FROM garment g $clause", args.toTypedArray()))
        val result = dao.search(SimpleSQLiteQuery("SELECT g.* FROM garment g $clause ORDER BY $order LIMIT ? OFFSET ?", (args + limit + offset).toTypedArray()))
        CatalogPage(result.map { it.toDomain() }, total)
    }

    suspend fun save(item: Garment): Pair<Long, List<GarmentPhoto>> = db.withTransaction {
        if (item.name.isBlank()) throw WardrobeError("请填写衣物名称。")
        if (dao.category(item.categoryId)?.parentId == null) throw WardrobeError("请选择有效的衣物种类。")
        val old = if (item.id == 0L) null else dao.garment(item.id) ?: throw WardrobeError("这件衣物已删除。")
        val now = System.currentTimeMillis()
        val row = GarmentRow(item.id, item.categoryId, item.name.trim(), normalizedName(item.name), item.purchasedOn,
            item.price.mode.name, item.price.full, item.price.deposit, item.price.balance, item.price.total, item.rating, item.notes,
            old?.garment?.createdAt ?: now, now, item.size?.trim()?.ifEmpty { null },
            old?.garment?.wearCount ?: 0, item.manualColors)
        val id = if (old == null) dao.addGarment(row) else {
            if (dao.updateGarment(row) != 1) throw WardrobeError("这件衣物已删除。")
            row.id
        }
        id to writeMedia(id, old?.photos.orEmpty(), item.photos, item.colors)
    }

    suspend fun saveAlbum(id: Long, photos: List<GarmentPhoto>, colors: List<GarmentColor>, manualColors: Boolean): Pair<Garment, List<GarmentPhoto>> =
        db.withTransaction {
            val old = dao.garment(id) ?: throw WardrobeError("这件衣物已删除。")
            val removed = writeMedia(id, old.photos, photos, colors)
            dao.updateAlbumMetadata(id, System.currentTimeMillis(), manualColors)
            old.toDomain().copy(photos = photos, colors = colors, manualColors = manualColors) to removed
        }

    suspend fun updateWearCount(id: Long, change: WearCountChange): Long = db.withTransaction {
        val current = dao.wearCount(id) ?: throw WardrobeError("这件衣物已删除。")
        change.applyTo(current).also { updated ->
            if (updated != current) dao.updateWearCount(id, updated)
        }
    }

    private suspend fun writeMedia(
        id: Long,
        oldPhotos: List<PhotoRow>,
        photos: List<GarmentPhoto>,
        colors: List<GarmentColor>,
    ): List<GarmentPhoto> {
        if (photos.size > GARMENT_PHOTO_LIMIT) throw WardrobeError("每件衣物最多保存五张照片。")
        dao.clearPhotos(id)
        dao.clearColors(id)
        dao.addPhotos(photos.mapIndexed { index, photo -> PhotoRow(photo.key, id, index) })
        dao.addColors(colors.mapIndexed { index, color -> ColorRow(id, color.color.name, index, color.manual) })
        return oldPhotos.map { GarmentPhoto(it.photoKey) }.filterNot { it in photos }
    }

    suspend fun delete(id: Long): List<GarmentPhoto> = db.withTransaction {
        val previous = dao.garment(id) ?: return@withTransaction emptyList()
        dao.deleteGarment(id)
        previous.photos.map { GarmentPhoto(it.photoKey) }
    }

    suspend fun photoReferenced(key: String): Boolean = dao.photoReferenced(key)

    suspend fun photoKeys(): Set<String> = dao.photoKeys().toSet()

    private fun GarmentWithParts.toDomain(): Garment = with(garment) {
        Garment(id, name, categoryId, purchasedOn, Price(PriceMode.valueOf(priceMode), full, deposit, balance), rating, notes,
            photos.sortedBy { it.position }.map { GarmentPhoto(it.photoKey) },
            colors.sortedBy { it.position }.map { GarmentColor(ClothingColor.valueOf(it.color), it.manual) }, size, wearCount, manualColors)
    }
}
