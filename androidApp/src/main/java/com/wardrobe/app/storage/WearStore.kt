package com.wardrobe.app.storage

import androidx.room.withTransaction
import com.wardrobe.shared.catalog.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/** 在写事务内保存来源、成员、唯一日期和衣柜读取的总次数。 */
internal class WearStore(private val db: WardrobeDatabase, private val today: () -> String = ::localWearToday) {
    private val dates = db.wear()
    private val wardrobe = db.wardrobe()

    /** 返回指定月的标记和选中日的记录。 */
    suspend fun calendar(day: String): WearCalendarPage = db.withTransaction {
        requireDay(day)
        WearCalendarPage(dates.marks(day.take(7) + "-%").groupBy({ it.day }, { WearStatus.valueOf(it.status) })
            .mapValues { it.value.toSet() }, dates.entries(day).map { entry(it) })
    }

    /** 返回现用衣物的无日期累计和实际穿过的日期。 */
    suspend fun history(id: Long): WearHistory = db.withTransaction {
        WearHistory(garment(id).undatedWearCount, dates.dates(id))
    }

    /** 在同一目录快照内读取一页套装及祖先路径。 */
    suspend fun outfitMatches(id: Long, before: Long?, limit: Int): List<OutfitMatch> = db.withTransaction {
        val rows = dates.outfitMatches(id, before, limit)
        if (rows.isEmpty()) return@withTransaction emptyList()
        val tree = GroupHierarchy(wardrobe.groups())
        rows.map { OutfitMatch(it.id, it.name, tree.path(it.id).joinToString(" / ") { part -> part.name }) }
    }

    /** 读取可打开的历史记录摘要，不加载成员照片。 */
    suspend fun wornMatches(id: Long, before: WornCursor?, limit: Int): List<WornMatch> =
        dates.wornMatches(id, before?.day, before?.createdAt, before?.id, limit).map {
            WornMatch(WornCursor(it.day, it.createdAt, it.id), it.title)
        }

    /** 按来源重组完整实穿，保留同日的不同来源供配对去重和整套比对。 */
    suspend fun suggestionWear(id: Long, firstDay: String, lastDay: String): List<SuggestionWear> {
        requireDay(firstDay); requireDay(lastDay)
        return dates.suggestionWear(id, firstDay, lastDay).groupBy { it.entryId }.values.map { rows ->
            SuggestionWear(rows.first().day, rows.mapTo(mutableSetOf()) { it.garmentKey })
        }
    }

    /** 按 ID 获取最新记录和有效成员，供结果跳转和历史复用。 */
    suspend fun record(id: String): WearEntry? = db.withTransaction { dates.entry(id)?.let { entry(it) } }

    /** 提供净次数预览。实际保存还会重新验证旧累计和版本。 */
    suspend fun preview(draft: WearDraft): Map<Long, WearEffect> = db.withTransaction {
        requireDay(draft.day)
        val old = dates.entry(draft.id)
        val current = old?.let { dates.items(it.id) }.orEmpty()
        val live = picked(draft, current).mapNotNull { it.garmentId }.toSet()
        changes(old, current, draft.day, draft.status, live, draft.fromUndated).associate { it.id to it.effect }
    }

    /** 以草稿 UUID 去重新建，并对现有来源实施版本检查。 */
    suspend fun save(draft: WearDraft): WearReceipt = db.withTransaction {
        requireDay(draft.day)
        val uuid = runCatching { UUID.fromString(draft.id).toString() }.getOrNull()
        if (uuid != draft.id) throw WardrobeError("无法识别穿搭草稿。")
        val old = dates.entry(draft.id)
        val before = old?.let { dates.items(it.id) }.orEmpty()
        if (old != null && draft.revision == null && old.revision == 1L &&
            old.day == draft.day && old.status == draft.status.name && old.source == draft.source.name &&
            old.outfitId == draft.outfitId && before.map { it.garmentKey } == draft.keys) {
            return@withTransaction WearReceipt(entry(old), null)
        }
        if (old?.revision != draft.revision) conflict()
        if (old?.revision == Long.MAX_VALUE) conflict()
        val now = today()
        if (draft.status == WearStatus.WORN && draft.day > now) throw WardrobeError("到当天后才可以确认已穿。")
        if (draft.status == WearStatus.PLANNED && draft.day < now && old?.day != draft.day) {
            throw WardrobeError("请选择今天或未来的日期安排计划。")
        }
        if (old?.status == WearStatus.WORN.name && draft.status != WearStatus.WORN) conflict()
        val items = picked(draft, before)
        if (items.isEmpty()) throw WardrobeError("请至少选择一件衣物。")
        if (draft.status == WearStatus.WORN && old?.status != WearStatus.WORN.name && items.any { it.garmentId == null }) {
            throw WardrobeError("有衣物已删除，请移除该项或换一件。")
        }
        val outfit = if (old == null) draft.outfitId?.let {
            wardrobe.group(it)?.takeIf { row -> row.kind == GroupKind.OUTFIT.name }
                ?: throw WardrobeError("原套装已删除。")
        } else null
        if (old == null && (draft.source == WearSource.OUTFIT) != (outfit != null)) {
            throw WardrobeError("请选择有效的套装来源。")
        }
        val title = old?.title ?: outfit?.name ?: items.singleOrNull()?.name ?: "手动选择"
        val row = WearEntryRow(draft.id, draft.day, draft.status.name, old?.source ?: draft.source.name,
            old?.outfitId ?: outfit?.id, title, old?.createdAt ?: System.currentTimeMillis(), (old?.revision ?: 0) + 1)
        val priorPlan = old?.takeIf { it.status == WearStatus.PLANNED.name && draft.status == WearStatus.WORN }
            ?.let { entry(it) }
        val live = items.mapNotNull { it.garmentId }.toSet()
        val updates = changes(old, before, row.day, draft.status, live, draft.fromUndated)
        if (draft.fromUndated.any { id -> updates.none { it.id == id && it.effect.allowsUndated } }) {
            throw WardrobeError("旧次数或当天记录有变化，请重新选择补记方式。")
        }
        if (old == null) dates.insert(row) else dates.update(row)
        dates.clearItems(row.id)
        dates.addItems(items)
        apply(updates)
        WearReceipt(entry(row), priorPlan)
    }

    /** 删除一个版本匹配的来源。 */
    suspend fun delete(entry: WearEntry) = db.withTransaction {
        eraseOrRestore(entry, null)
    }

    /** 移除刚建的来源或恢复计划。只影响该版本，其他记录保持。 */
    suspend fun undo(receipt: WearReceipt) = db.withTransaction {
        eraseOrRestore(receipt.saved, receipt.originalPlan)
    }

    /** 校验版本后用和保存相同的日期规则处理撤回。 */
    private suspend fun eraseOrRestore(expected: WearEntry, prior: WearEntry?) {
        val row = dates.entry(expected.id)?.takeIf { it.revision == expected.revision } ?: conflict()
        if (prior != null && row.revision == Long.MAX_VALUE) conflict()
        val updates = changes(row, dates.items(row.id), row.day, WearStatus.PLANNED, emptySet(), emptySet())
        if (prior == null) {
            dates.remove(row.id)
        } else {
            dates.update(row.copy(day = prior.day, status = WearStatus.PLANNED.name, revision = row.revision + 1))
            dates.clearItems(row.id)
            dates.addItems(prior.items.mapIndexed { index, item ->
                WearItemRow(row.id, item.key, item.garmentId?.takeIf { wardrobe.garment(it) != null }, item.name, index)
            })
        }
        apply(updates)
    }

    private data class DayChange(val id: Long, val removed: WearDayRow?, val added: WearDayRow?, val effect: WearEffect)

    /** 计算旧日撤除和新日加入，保留其他来源支撑的日期行。 */
    private suspend fun changes(
        old: WearEntryRow?, before: List<WearItemRow>, day: String, status: WearStatus,
        picked: Set<Long>, fromUndated: Set<Long>,
    ): List<DayChange> {
        val previous = if (old?.status == WearStatus.WORN.name) before.mapNotNull { it.garmentId }.toSet() else emptySet()
        val next = if (status == WearStatus.WORN) picked else emptySet()
        val excluded = old?.id.orEmpty()
        return (previous + next).map { id ->
            val same = id in previous && id in next && old?.day == day
            val removed = if (!same && id in previous && old != null && !dates.hasSource(id, old.day, excluded))
                dates.dated(id, old.day) else null
            val existing = id in next && dates.dated(id, day) != null
            val adds = id in next && !existing
            val allows = adds && day < today() && (garment(id).undatedWearCount > 0 || removed?.fromUndated == true)
            val added = if (adds) WearDayRow(id, day, allows && id in fromUndated) else null
            val delta = (if (added?.fromUndated == false) 1 else 0) - (if (removed?.fromUndated == false) 1 else 0)
            DayChange(id, removed, added, WearEffect(delta, allows, existing))
        }
    }

    /** 应用影响并用唯一日期行重算总数，超界则回滚。 */
    private suspend fun apply(updates: List<DayChange>) {
        for ((id, removed, added) in updates) {
            if (removed == null && added == null) continue
            val row = garment(id)
            val addCredit = if (removed?.fromUndated == true) 1 else 0
            val useCredit = if (added?.fromUndated == true) 1 else 0
            val undated = row.undatedWearCount + (addCredit - useCredit)
            removed?.let { dates.removeDay(id, it.day) }
            added?.let { dates.addDay(it) }
            val dated = dates.dateCount(id)
            if (undated < 0 || Long.MAX_VALUE - undated < dated) throw WardrobeError("穿着次数超出范围。")
            wardrobe.updateWearCount(id, undated + dated, undated)
        }
    }

    /** 原成员沿用文字快照，新成员在本次保存取当前档案名称。 */
    private suspend fun picked(draft: WearDraft, before: List<WearItemRow>): List<WearItemRow> {
        val saved = before.associateBy { it.garmentKey }
        return draft.keys.distinct().mapIndexed { index, key ->
            saved[key]?.copy(position = index) ?: WearItemRow(draft.id, key, key, garment(key).name, index)
        }
    }

    /** 将记录与尚可访问的封面组合成日历卡片。 */
    private suspend fun entry(row: WearEntryRow): WearEntry = WearEntry(
        row.id, row.day, WearStatus.valueOf(row.status), WearSource.valueOf(row.source),
        row.outfitId, row.title, row.revision, dates.items(row.id).map { item ->
            val photo = item.garmentId?.let { wardrobe.garment(it)?.photos?.firstOrNull()?.photoKey }
            WearItem(item.garmentKey, item.garmentId, item.name, photo?.let(::GarmentPhoto))
        },
    )

    /** 读取写入目标的档案，已删除时抛出可展示错误。 */
    private suspend fun garment(id: Long): GarmentRow = wardrobe.garment(id)?.garment
        ?: throw WardrobeError("这件衣物已删除。")

    /** 以可读错误拒绝非公历日期。 */
    private fun requireDay(day: String) {
        if (!validWearDay(day)) throw WardrobeError("请选择有效日期。")
    }

    /** 阻止旧草稿覆盖较新的记录。 */
    private fun conflict(): Nothing = throw WardrobeError("穿搭记录已变更，请返回日历后重试。")
}

/** 每次读取当前时区的日期，只用于选中日和日期上限。 */
internal fun localWearToday(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
