package com.wardrobe.app.storage

import androidx.room.withTransaction
import androidx.sqlite.db.SimpleSQLiteQuery
import com.wardrobe.shared.catalog.*

internal class WardrobeStore(internal val db: WardrobeDatabase) {
    private val dao = db.wardrobe()

    /** 读取一致的分组与成员封面快照。 */
    suspend fun groups(): List<WardrobeGroup> = db.withTransaction {
        val members = dao.memberCovers().groupBy { it.groupId }
        dao.groups().map { group ->
            WardrobeGroup(group.id, group.name, GroupKind.valueOf(group.kind), members[group.id].orEmpty().map {
                GroupMember(it.garmentId, it.name, it.photoKey?.let(::GarmentPhoto), it.slot)
            })
        }
    }

    /** 新建或重命名分组，同类型不允许规范化后重名。 */
    suspend fun saveGroup(id: Long?, name: String, kind: GroupKind): Long = db.withTransaction {
        val label = name.trim().ifEmpty { throw WardrobeError("请填写分组名称。") }
        val actualKind = id?.let { requireGroup(it).kind } ?: kind.name
        val key = normalizedName(label)
        val duplicate = dao.sameGroup(actualKind, key)
        if (duplicate != null && duplicate != id) throw WardrobeError("已有同名分组。")
        val row = GroupRow(id ?: 0, label, key, actualKind)
        if (id == null) dao.addGroup(row) else id.also { dao.updateGroup(row) }
    }

    /** 删除分组及成员关联，外键方向保证单品保留。 */
    suspend fun deleteGroup(id: Long) = dao.deleteGroup(id)

    /** 按差量保存，重复加入不覆盖原有套装位置。 */
    suspend fun changeGroupMembers(id: Long, added: Set<Long>, removed: Set<Long>) = db.withTransaction {
        requireGroup(id)
        for (garment in removed - added) dao.removeMember(id, garment)
        dao.addMembers(added.map { GroupMemberRow(id, it, "") })
    }

    /** 只允许套装中的现有成员保存搭配位置。 */
    suspend fun updateOutfitSlot(id: Long, garmentId: Long, slot: String) = db.withTransaction {
        if (requireGroup(id).kind != GroupKind.OUTFIT.name) throw WardrobeError("只有套装可设置搭配位置。")
        if (dao.updateSlot(id, garmentId, slot.trim()) != 1) throw WardrobeError("这件衣物已移出套装。")
    }

    /** 从同一快照确定范围与金额，完整读取所有匹配档案。 */
    suspend fun spending(scope: SpendingScope): SpendingSummary = db.withTransaction {
        val ids = when (scope) {
            SpendingScope.All -> null
            is SpendingScope.Groups -> dao.memberships().filter { it.groupId in scope.ids }.mapTo(mutableSetOf()) { it.garmentId }
            is SpendingScope.Items -> scope.ids
        }
        summarizeSpending(dao.garmentAmounts().filter { ids == null || it.id in ids }.map {
            SpendingLine(it.id, it.name, Price(PriceMode.valueOf(it.priceMode), it.full, it.deposit, it.balance))
        })
    }

    private suspend fun requireGroup(id: Long) = dao.group(id) ?: throw WardrobeError("这个分组已不存在。")

    /** 首次安装时写入预置目录，随后读取品牌、系列及各自的引用数量。 */
    suspend fun brands(): List<BrandEntry> = db.withTransaction {
        if (!dao.hasMarker("brand-seed")) {
            for ((name, alias) in presetBrands) {
                dao.addBrand(brandRow(0, null, name, alias, ""))
            }
            dao.markSeeded(CatalogMetadata("brand-seed"))
        }
        dao.brands().map { BrandEntry(it.id, it.parentId, it.name, it.alias, it.pronunciation, it.initials, dao.brandUses(it.id), it.spelling) }
    }

    /** 新建或改名并返回条目编号，现有系列保留所属品牌。 */
    suspend fun saveBrand(id: Long?, parentId: Long?, name: String, alias: String, spelling: String): Long =
        db.withTransaction {
            val original = id?.let { dao.brand(it) ?: throw WardrobeError("此品牌或品牌分类已不存在。") }
            val parent = if (original == null) parentId else original.parentId
            if (parent != null && dao.brand(parent)?.let { it.parentId == null } != true) throw WardrobeError("请选择有效品牌。")
            val row = brandRow(id ?: 0, parent, name, alias, spelling)
            val duplicate = dao.sameBrand(parent, row.nameKey)
            if (duplicate != null && duplicate.id != id) throw WardrobeError("已有同名条目。")
            if (id == null) dao.addBrand(row) else id.also { dao.updateBrand(row) }
        }

    /** 删除无子系列且没有关联衣物的条目，其余情况返回可展示的原因。 */
    suspend fun deleteBrand(id: Long) = db.withTransaction {
        if (dao.brands().any { it.parentId == id }) throw WardrobeError("请先处理该品牌下的分类。")
        if (dao.brandUses(id) > 0) throw WardrobeError("请先调整引用此条目的衣物。")
        dao.deleteBrand(id)
    }

    private fun brandRow(id: Long, parent: Long?, name: String, alias: String, spelling: String): BrandRow {
        val display = name.trim().ifEmpty { throw WardrobeError("请填写名称。") }
        val (full, initials) = brandSpelling(display, spelling)
        return BrandRow(id, parent, display, normalizedName(display), alias.trim(), full, initials, spelling.trim())
    }

    /** 首次打开 Room 3 时迁移旧版主题与列数，之后以备份可携带的表为准。 */
    suspend fun migrateAppearance(theme: String?, grid: Int?) = db.withTransaction {
        if (!dao.hasMarker("appearance-migrated")) {
            theme?.let { dao.putPreference(AppearancePreference("theme", it)) }
            grid?.let { dao.putPreference(AppearancePreference("grid-columns", it.toString())) }
            dao.markSeeded(CatalogMetadata("appearance-migrated"))
        }
    }

    /** 读取已保存的外观偏好，未设定时由调用方提供默认值。 */
    suspend fun preference(key: String) = dao.preference(key)

    /** 按偏好键保存主题或列数，覆盖相同键的原值。 */
    suspend fun setPreference(key: String, value: String) = dao.putPreference(AppearancePreference(key, value))

    suspend fun categories(): List<Category> = db.withTransaction {
        if (!dao.seeded()) {
            for (name in defaultCategories) {
                dao.addCategory(CategoryRow(parentId = null, name = name, nameKey = normalizedName(name)))
            }
            dao.markSeeded(CatalogMetadata("category-seed"))
        }
        dao.categories().map { Category(it.id, it.name) }
    }

    /** 在单层目录新增或改名，保留已有种类 ID。 */
    suspend fun saveCategory(id: Long?, name: String): Long = db.withTransaction {
        val value = name.trim().ifEmpty { throw WardrobeError("请填写种类名称。") }
        val key = normalizedName(value)
        if (id != null && dao.category(id) == null) throw WardrobeError("该种类已删除。")
        val duplicate = dao.sameName(key)
        if (duplicate != null && duplicate.id != id) throw WardrobeError("已有同名种类。")
        val row = CategoryRow(id ?: 0, null, value, key)
        if (id == null) dao.addCategory(row) else id.also { dao.updateCategory(row) }
    }

    suspend fun deleteCategory(id: Long, replacementId: Long?) = db.withTransaction {
        if (dao.category(id) == null) throw WardrobeError("该分类已删除。")
        if (dao.categoryCount(id) > 0) {
            val replacement = replacementId?.let { dao.category(it) }
            if (replacement == null || replacement.id == id) throw WardrobeError("请先选择接收衣物的其他种类。")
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
            where += "g.categoryId IN ($marks)"
            args.addAll(filter.categories)
        }
        val brandScopes = arrayListOf<String>()
        for ((column, ids) in listOf("g.brandId" to filter.brands, "g.seriesId" to filter.series)) {
            if (ids.isNotEmpty()) {
                brandScopes += "$column IN (${ids.joinToString { "?" }})"
                args.addAll(ids)
            }
        }
        if (brandScopes.isNotEmpty()) where += brandScopes.joinToString(" OR ", "(", ")")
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
        if (dao.category(item.categoryId) == null) throw WardrobeError("请选择有效的衣物种类。")
        if (item.brandId?.let { dao.brand(it)?.let { brand -> brand.parentId == null } != true } == true) {
            throw WardrobeError("请选择有效品牌。")
        }
        if (item.seriesId?.let { item.brandId == null || dao.brand(it)?.parentId != item.brandId } == true) {
            throw WardrobeError("该分类不属于所选品牌。")
        }
        val old = if (item.id == 0L) null else dao.garment(item.id) ?: throw WardrobeError("这件衣物已删除。")
        val now = System.currentTimeMillis()
        val row = GarmentRow(item.id, item.categoryId, item.name.trim(), normalizedName(item.name), item.purchasedOn,
            item.price.mode.name, item.price.full, item.price.deposit, item.price.balance, item.price.total, item.rating, item.notes,
            old?.garment?.createdAt ?: now, now, item.size?.trim()?.ifEmpty { null },
            old?.garment?.wearCount ?: 0, item.manualColors, item.brandId, item.seriesId)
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
            colors.sortedBy { it.position }.map { GarmentColor(ClothingColor.valueOf(it.color), it.manual) },
            size, wearCount, manualColors, brandId, seriesId)
    }
}
