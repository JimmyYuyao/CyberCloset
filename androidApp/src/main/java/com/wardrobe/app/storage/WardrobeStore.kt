package com.wardrobe.app.storage

import androidx.room.withTransaction
import androidx.sqlite.db.SimpleSQLiteQuery
import com.wardrobe.shared.catalog.*

internal class WardrobeStore(internal val db: WardrobeDatabase) {
    private val dao = db.wardrobe()

    /** 读取分组目录及去重件数，避免首页加载全部照片。 */
    suspend fun groups(): List<WardrobeGroup> = db.withTransaction {
        val rows = dao.groups()
        val tree = GroupHierarchy(rows)
        val counts = dao.groupMemberCounts().associate { it.groupId to it.memberCount }
        rows.map { group ->
            WardrobeGroup(group.id, group.name, GroupKind.valueOf(group.kind), group.parentId,
                tree.path(group.id).map { GroupPathPart(it.id, it.name) }, counts[group.id] ?: 0,
                tree.childCount(group.id), tree.height(group.id))
        }
    }

    /** 保存组名与新套装的初始成员。初始成员失效时回滚整次创建，改名时保留原有关系。 */
    suspend fun saveGroup(
        id: Long?, name: String, kind: GroupKind, parentId: Long? = null,
        initialSlots: Map<Long, String> = emptyMap(),
    ): Long = db.withTransaction {
        val label = name.trim().ifEmpty { throw WardrobeError("请填写分组名称。") }
        if (initialSlots.isNotEmpty() && (id != null || kind != GroupKind.OUTFIT)) {
            throw WardrobeError("只能为新套装预填搭配位置。")
        }
        for (garmentId in initialSlots.keys) {
            if (dao.garment(garmentId) == null) throw WardrobeError("搭配中的衣物已删除，请返回重新选择。")
        }
        val previous = id?.let { requireGroup(it) }
        val actualKind = previous?.kind ?: kind.name
        val parent = if (previous == null) parentId else previous.parentId
        if (previous == null) GroupHierarchy(dao.groups()).requirePlacement(null, parent)
        val key = normalizedName(label)
        val duplicate = dao.sameGroup(parent, actualKind, key)
        if (duplicate != null && duplicate != id) throw WardrobeError("已有同名分组。")
        val row = GroupRow(id ?: 0, label, key, actualKind, parent)
        if (id == null) dao.addGroup(row).also { groupId ->
            if (initialSlots.isNotEmpty()) dao.addMembers(initialSlots.map { (garmentId, slot) ->
                GroupMemberRow(groupId, garmentId, slot.trim())
            })
        } else id.also { dao.updateGroup(row) }
    }

    /** 移动分支根节点，保持其稳定 ID、子组和成员映射。 */
    suspend fun moveGroup(id: Long, parentId: Long?) = db.withTransaction {
        val row = requireGroup(id)
        GroupHierarchy(dao.groups()).requirePlacement(id, parentId)
        val duplicate = dao.sameGroup(parentId, row.kind, row.nameKey)
        if (duplicate != null && duplicate != id) throw WardrobeError("目标下已有同名分组。")
        dao.updateGroup(row.copy(parentId = parentId))
    }

    /** 只有叶节点能删除；外键删除组的直接关联并保留衣物。 */
    suspend fun deleteGroup(id: Long) = db.withTransaction {
        requireGroup(id)
        if (dao.groups().any { it.parentId == id }) throw WardrobeError("请先移动或删除子分组。")
        dao.deleteGroup(id)
    }

    /** 按唯一衣物分页，并读取当页封面和所有有效来源。 */
    suspend fun groupMembers(id: Long, directOnly: Boolean, offset: Int, limit: Int): GroupMemberPage = db.withTransaction {
        requireGroup(id)
        val links = scopeLinks(setOf(id)).groupBy { it.garmentId }
        val visible = if (directOnly) links.filterValues { rows -> rows.any { it.groupId == id } } else links
        val ids = visible.keys.sortedDescending().drop(offset).take(limit)
        val covers = ids.chunked(400).flatMap { dao.memberCovers(it) }.associateBy { it.garmentId }
        GroupMemberPage(ids.map { garmentId ->
            val cover = covers.getValue(garmentId)
            val sources = visible.getValue(garmentId)
            val direct = sources.firstOrNull { it.groupId == id }
            GroupMember(garmentId, cover.name, cover.photoKey?.let(::GarmentPhoto), direct?.slot.orEmpty(),
                direct != null, sources.map { it.groupId }.sorted())
        }, visible.size)
    }

    /** 读取整个分支的有效来源，供直接成员选择器复用。 */
    suspend fun groupSources(id: Long): Map<Long, List<Long>> = db.withTransaction {
        requireGroup(id)
        scopeLinks(setOf(id)).groupBy({ it.garmentId }, { it.groupId })
    }

    /** 返回衣物保存的直接归属。 */
    suspend fun garmentGroups(id: Long): Set<Long> = dao.garmentGroups(id).toSet()

    /** 一次提交跨组差量；失效档案或失效分组拒绝全部变更。 */
    suspend fun changeGarmentGroups(id: Long, added: Set<Long>, removed: Set<Long>) = db.withTransaction {
        if (dao.garment(id) == null) throw WardrobeError("这件衣物已删除。")
        for (groupId in added) requireGroup(groupId)
        for (groupId in removed - added) dao.removeMember(groupId, id)
        dao.addMembers(added.map { GroupMemberRow(it, id, "") })
    }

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
            is SpendingScope.Groups -> scopeLinks(scope.ids).mapTo(mutableSetOf()) { it.garmentId }
            is SpendingScope.Items -> scope.ids
        }
        summarizeSpending(dao.garmentAmounts().filter { ids == null || it.id in ids }.map {
            SpendingLine(it.id, it.name, Price(PriceMode.valueOf(it.priceMode), it.full, it.deposit, it.balance))
        })
    }

    /** 以索引向下解析所选分支；分批绑定参数并去除重叠的直接边。 */
    private suspend fun scopeLinks(roots: Set<Long>): List<GroupMemberRow> =
        roots.chunked(400).flatMap { ids ->
            val placeholders = ids.joinToString { "?" }
            dao.scopeMemberships(SimpleSQLiteQuery("""
                WITH RECURSIVE branch(id) AS (
                    SELECT id FROM wardrobe_group WHERE id IN ($placeholders)
                    UNION SELECT g.id FROM wardrobe_group g JOIN branch b ON g.parentId = b.id
                )
                SELECT m.* FROM group_member m JOIN branch b ON b.id = m.groupId
            """.trimIndent(), ids.toTypedArray()))
        }.distinct()

    /** 返回稳定 ID 对应的分组，删除后提示用户刷新。 */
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
        val column = when (filter.sort) {
            CatalogSort.RECENT -> "g.updatedAt"
            CatalogSort.PURCHASE -> "g.purchasedOn"
            CatalogSort.PRICE -> "g.total"
            CatalogSort.WEAR -> "g.wearCount"
            else -> null
        }
        if (column == null || filter.groups.isNotEmpty()) return@withTransaction orderFiltered(filter, clause, args, offset, limit)
        val direction = if (filter.sortDescending) "DESC" else "ASC"
        val order = "$column IS NULL, $column $direction, g.id DESC"
        val total = dao.count(SimpleSQLiteQuery("SELECT count(*) FROM garment g $clause", args.toTypedArray()))
        val result = dao.search(SimpleSQLiteQuery("SELECT g.* FROM garment g $clause ORDER BY $order LIMIT ? OFFSET ?", (args + limit + offset).toTypedArray()))
        CatalogPage(result.map { it.toDomain() }, total)
    }

    /** 排序复杂范围的轻量行，再按稳定顺序加载当前页的完整衣物。 */
    private suspend fun orderFiltered(filter: CatalogFilter, clause: String, args: List<Any>, offset: Int, limit: Int): CatalogPage {
        val scopedLinks = filter.groups.takeIf { it.isNotEmpty() }?.let { scopeLinks(it) }
        val scopedIds = scopedLinks?.mapTo(mutableSetOf()) { it.garmentId }
        val rows = dao.orderRows(SimpleSQLiteQuery(
            "SELECT g.id,g.updatedAt,g.purchasedOn,g.total,g.wearCount,g.seriesId FROM garment g $clause",
            args.toTypedArray()
        )).filter { scopedIds == null || it.id in scopedIds }
        val ranksBySeries = if (filter.sort == CatalogSort.SERIES) seriesRanks() else emptyMap()
        val tree = if (filter.sort == CatalogSort.GROUP) GroupHierarchy(dao.groups()) else null
        val groupRanks = tree?.pathRanks().orEmpty()
        val representative = if (tree != null) {
            (scopedLinks ?: dao.memberships()).groupBy({ it.garmentId }, { it.groupId })
                .mapValues { (_, groups) -> groups.minBy { groupRanks.getValue(it) } }
        } else emptyMap()
        val keyed = rows.map { row ->
            val key = when (filter.sort) {
                CatalogSort.RECENT -> row.updatedAt
                CatalogSort.PURCHASE -> row.purchasedOn?.replace("-", "")?.toLongOrNull()
                CatalogSort.PRICE -> row.total
                CatalogSort.WEAR -> row.wearCount
                CatalogSort.SERIES -> row.seriesId?.let(ranksBySeries::get)?.toLong()
                CatalogSort.GROUP -> representative[row.id]?.let(groupRanks::get)?.toLong()
                CatalogSort.COST -> costPerWear(row.total, row.wearCount)
            }
            row.id to key
        }
        val comparator = compareBy<Pair<Long, Long?>> { it.second == null }.let {
            (if (filter.sortDescending) it.thenByDescending { row -> row.second } else it.thenBy { row -> row.second })
                .thenByDescending { row -> row.first }
        }
        val ids = keyed.sortedWith(comparator).drop(offset).take(limit).map { it.first }
        val page = ids.chunked(400).flatMap { dao.garmentPage(it) }.associateBy { it.garment.id }
        val paths = if (tree == null) emptyMap() else ids.mapNotNull { id ->
            representative[id]?.let { node -> id to tree.path(node).joinToString(" / ") { it.name } }
        }.toMap()
        return CatalogPage(ids.map { page.getValue(it).toDomain() }, rows.size, paths)
    }

    /** 以系列名、所属品牌及稳定目录 ID 构造当前查询所用的目录名次。 */
    private suspend fun seriesRanks(): Map<Long, Int> {
        val directory = dao.brands()
        val names = directory.associate { it.id to it.name }
        val collator = wardrobeNameCollator()
        return directory.filter { it.parentId != null }.sortedWith { a, b ->
            collator.compare(a.name, b.name).takeIf { it != 0 }
                ?: collator.compare(names[a.parentId].orEmpty(), names[b.parentId].orEmpty()).takeIf { it != 0 }
                ?: compareValues(a.parentId, b.parentId).takeIf { it != 0 }
                ?: a.id.compareTo(b.id)
        }.mapIndexed { rank, row -> row.id to rank }.toMap()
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
            old?.garment?.wearCount ?: 0, item.manualColors, item.brandId, item.seriesId,
            old?.garment?.undatedWearCount ?: 0, styleName(item.mainStyle))
        val id = if (old == null) dao.addGarment(row) else {
            if (dao.updateGarment(row) != 1) throw WardrobeError("这件衣物已删除。")
            row.id
        }
        id to writeMedia(id, old?.photos.orEmpty(), item.photos, item.colors)
    }

    /** 列出使用中的主风格。 */
    suspend fun mainStyles(): List<String> = dao.mainStyles()

    /** 批量应用一个规范名称。若查询到失效 ID，则撤回本次所有写入。 */
    suspend fun saveMainStyle(ids: Set<Long>, style: String?) = db.withTransaction {
        if (ids.isEmpty()) throw WardrobeError("请至少选择一件衣物。")
        val name = styleName(style)
        val time = System.currentTimeMillis()
        val updated = ids.chunked(400).sumOf { dao.updateMainStyle(it, name, time) }
        if (updated != ids.size) throw WardrobeError("选中的衣物有变化，请重新选择。")
    }

    /** 复用规范化后同名的既有风格，保留首个保存的显示名称。 */
    private suspend fun styleName(value: String?): String? {
        val style = validatedMainStyle(value) ?: return null
        val key = normalizedName(style)
        return dao.mainStyles().firstOrNull { normalizedName(it) == key } ?: style
    }

    suspend fun saveAlbum(id: Long, photos: List<GarmentPhoto>, colors: List<GarmentColor>, manualColors: Boolean): Pair<Garment, List<GarmentPhoto>> =
        db.withTransaction {
            val old = dao.garment(id) ?: throw WardrobeError("这件衣物已删除。")
            val removed = writeMedia(id, old.photos, photos, colors)
            dao.updateAlbumMetadata(id, System.currentTimeMillis(), manualColors)
            old.toDomain().copy(photos = photos, colors = colors, manualColors = manualColors) to removed
        }

    /** 修正无日期累计并返回总次数，已有日期限定最小值。 */
    suspend fun updateWearCount(id: Long, change: WearCountChange): Long = db.withTransaction {
        val row = dao.garment(id)?.garment ?: throw WardrobeError("这件衣物已删除。")
        val dated = db.wear().dateCount(id)
        val total = if (change == WearCountChange.Decrement && row.undatedWearCount == 0L) row.wearCount
            else change.applyTo(row.wearCount)
        if (total < dated) throw WardrobeError("已有 $dated 个穿着日期。请先更正对应日期记录。")
        if (total != row.wearCount) dao.updateWearCount(id, total, total - dated)
        total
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
            size, wearCount, manualColors, brandId, seriesId, mainStyle)
    }
}
