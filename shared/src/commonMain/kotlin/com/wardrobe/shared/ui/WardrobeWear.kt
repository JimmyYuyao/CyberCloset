package com.wardrobe.shared.ui

import com.tencent.kuikly.core.base.PagerScope
import com.tencent.kuikly.core.reactive.handler.observable
import com.wardrobe.shared.catalog.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** 承载日历、编辑草稿、衣物搜索和可撤销的当前写入。 */
internal class WardrobeWear(
    private val backend: WardrobeBackend, pager: PagerScope, private val scope: CoroutineScope,
    private val go: (Screen) -> Unit, private val work: (Boolean, suspend () -> Unit) -> Unit,
    private val changed: suspend () -> Unit,
) {
    var day by pager.observable(backend.wearToday())
        private set
    var page by pager.observable(WearCalendarPage(emptyMap(), emptyList()))
        private set
    var current by pager.observable<WearEntry?>(null)
        private set
    var history by pager.observable(WearHistory(0, emptyList()))
        private set
    var draft by pager.observable<WearDraft?>(null)
        private set
    var title by pager.observable("")
        private set
    var effects by pager.observable(emptyMap<Long, WearEffect>())
        private set
    var query by pager.observable("")
        private set
    var candidates by pager.observable(emptyList<WearItem>())
        private set
    var more by pager.observable(false)
        private set
    var notice by pager.observable("")
        private set
    var receipt by pager.observable<WearReceipt?>(null)
        private set
    var matchSubject by pager.observable<Garment?>(null)
        private set
    var matchOutfits by pager.observable(emptyList<OutfitMatch>())
        private set
    var matchHistory by pager.observable(emptyList<WornMatch>())
        private set
    var moreOutfits by pager.observable(false)
        private set
    var moreWorn by pager.observable(false)
        private set
    var matchLoading by pager.observable(false)
        private set
    var unavailable by pager.observable(emptyList<String>())
        private set
    var matchOffset = 0f
    private var recordBack = Screen.WEAR_CALENDAR
    private var matchDirty = false
    private val matchPageSize = 20
    private var original: WearDraft? = null
    private var origin = Screen.WEAR_CALENDAR
    private var confirming = false
    private var fixedSuggestionStatus: WearStatus? = null
    private var searchOffset = 0
    private var known = emptyMap<Long, WearItem>()
    private var undoTimeout: Job? = null

    /** 读取当前日期，用于将今天与计划分开。 */
    fun today() = backend.wearToday()

    /** 进入指定自然日，默认使用 Android 当地今天。 */
    fun open(date: String = today()) = work(true) { load(date); go(Screen.WEAR_CALENDAR) }

    /** 加载与所选日属于同月的状态标记和来源。 */
    private suspend fun load(date: String) { page = backend.wearCalendar(date); day = date }

    /** 跳到相邻月份的首日。 */
    fun month(offset: Int) = open(moveWearMonth(day, offset))

    /** 从宿主日历选择任意日期。取消时保留原值。 */
    fun chooseDay() = work(true) { backend.chooseDate(day)?.let { load(it) } }

    /** 打开衣物详情时同步读入历史。 */
    suspend fun loadHistory(id: Long) { history = backend.wearHistory(id) }

    /** 打开已有记录的详情。 */
    fun inspect(entry: WearEntry) { recordBack = Screen.WEAR_CALENDAR; current = entry; go(Screen.WEAR_RECORD) }

    /** 在衣物详情打开反查页。查询失败时留在结果页供重试。 */
    fun openMatches(item: Garment) {
        matchSubject = item
        matchOffset = 0f
        matchOutfits = emptyList()
        matchHistory = emptyList()
        moreOutfits = false
        moreWorn = false
        matchLoading = true
        matchDirty = false
        go(Screen.WEAR_MATCHES)
        retryMatches()
    }

    /** 重新读已加载的范围，保留滚动位置并刷新游标。 */
    fun retryMatches() = work(true) { loadMatches() }

    /** 从同一查询主体更新两个区段，丢弃已离开的主体结果。 */
    private suspend fun loadMatches() {
        val id = matchSubject?.id ?: return
        val outfitLimit = maxOf(matchPageSize, matchOutfits.size)
        val wornLimit = maxOf(matchPageSize, matchHistory.size)
        matchLoading = true
        try {
            val outfits = backend.outfitMatches(id, null, outfitLimit + 1)
            val worn = backend.wornMatches(id, null, wornLimit + 1)
            if (matchSubject?.id != id) return
            matchOutfits = outfits.take(outfitLimit)
            matchHistory = worn.take(wornLimit)
            moreOutfits = outfits.size > outfitLimit
            moreWorn = worn.size > wornLimit
            matchDirty = false
        } finally {
            if (matchSubject?.id == id) matchLoading = false
        }
    }

    /** 按各区段的最后一条结果继续读取，其他区段保持原列表。 */
    fun appendMatches(outfits: Boolean) = work(true) {
        val id = matchSubject?.id ?: return@work
        if (outfits && moreOutfits) {
            val next = backend.outfitMatches(id, matchOutfits.lastOrNull()?.id, matchPageSize + 1)
            matchOutfits = (matchOutfits + next.take(matchPageSize)).distinctBy { it.id }
            moreOutfits = next.size > matchPageSize
        } else if (!outfits && moreWorn) {
            val next = backend.wornMatches(id, matchHistory.lastOrNull()?.position, matchPageSize + 1)
            matchHistory = (matchHistory + next.take(matchPageSize)).distinctBy { it.position.id }
            moreWorn = next.size > matchPageSize
        }
    }

    /** 选中历史结果时读取最新快照，并记住返回区段的滚动位置。 */
    fun inspectMatch(match: WornMatch) = work(true) {
        val entry = backend.wearRecord(match.position.id) ?: throw WardrobeError("这条已穿记录已删除，请刷新结果。")
        recordBack = Screen.WEAR_MATCHES
        current = entry
        go(Screen.WEAR_RECORD)
    }

    /** 此次历史详情返回来源页，复用编辑器的返回仍回到这条记录。 */
    fun backFromRecord() = go(recordBack)

    /** 判断当前详情是否由搭配结果打开。 */
    fun recordOpenedFromMatches() = recordBack == Screen.WEAR_MATCHES

    /** 由普通日历记录打开的衣物结束查询时，恢复原记录目标。 */
    fun restoreCalendarRecord(entry: WearEntry) {
        current = entry
        recordBack = Screen.WEAR_CALENDAR
    }

    /** 下次回到反查页时重读可能变更过的成员或历史。 */
    fun invalidateMatches() { matchDirty = true }

    /** 只在存储写入改变过结果时重新读取。 */
    fun refreshMatchesIfNeeded() {
        if (matchDirty && !matchLoading) work(false) { loadMatches() }
    }

    /** 用今日和旧实穿的可用成员开启新草稿，失效项保留说明。 */
    fun reuse() = work(true) {
        val id = current?.id ?: return@work
        val source = backend.wearRecord(id)?.takeIf { it.status == WearStatus.WORN }
            ?: throw WardrobeError("这条已穿记录已删除，请返回后重试。")
        current = source
        val live = source.items.filter { it.garmentId != null }
        begin(Screen.WEAR_RECORD, WearDraft(backend.newWearId(), today(), WearStatus.WORN, live.map { it.key }),
            live, "来自「${source.title}」", unavailableNames = source.items.filter { it.garmentId == null }.map { it.name })
    }

    /** 从日历、衣物或套装开始预填草稿。 */
    fun start(from: Screen, item: Garment? = null, outfit: WardrobeGroup? = null) = work(true) {
        val items = when {
            item != null -> listOf(WearItem(item.id, item.id, item.name, item.photos.firstOrNull()))
            outfit != null -> outfitItems(outfit.id)
            else -> emptyList()
        }
        val source = when {
            item != null -> WearSource.GARMENT
            outfit != null -> WearSource.OUTFIT
            else -> WearSource.MANUAL
        }
        val date = if (source == WearSource.MANUAL) day else today()
        begin(from, WearDraft(backend.newWearId(), date, if (date > today()) WearStatus.PLANNED else WearStatus.WORN,
            items.map { it.key }, source, outfit?.id), items, outfit?.name ?: item?.name.orEmpty())
    }

    /** 用已完成的搭配和用户选定的用途初始化独立的日历确认。 */
    fun startSuggestion(look: SuggestedLook, status: WearStatus) = work(true) {
        if (!look.complete()) return@work
        val items = look.pieces.map { piece ->
            val item = backend.read(piece.garment.id) ?: throw WardrobeError("搭配中的衣物已删除，请返回重新选择。")
            WearItem(item.id, item.id, item.name, item.photos.firstOrNull())
        }
        begin(Screen.SUGGESTION_FINISH, WearDraft(backend.newWearId(), today(), status, items.map { it.key }),
            items, "", requestedStatus = status)
    }

    /** 取套装的所有当前直接成员，将顺序固定到草稿中。 */
    private suspend fun outfitItems(id: Long): List<WearItem> = buildList {
        do {
            val result = backend.groupMembers(id, true, size, 40)
            addAll(result.items.map { WearItem(it.garmentId, it.garmentId, it.name, it.cover) })
        } while (result.items.isNotEmpty() && size < result.total)
    }

    /** 编辑或确认一条计划，保留它的版本和成员快照。 */
    fun edit(confirm: Boolean = false) = work(true) {
        val entry = current ?: return@work
        if (confirm && entry.day > today()) throw WardrobeError("到当天后才可以确认已穿。")
        val value = WearDraft(entry.id, entry.day, if (confirm) WearStatus.WORN else entry.status,
            entry.items.map { it.key }, entry.source, entry.outfitId, entry.revision)
        begin(Screen.WEAR_RECORD, value, entry.items, entry.title, confirm)
    }

    /** 初始化页面后保留独立的原草稿供退出判断。 */
    private suspend fun begin(
        from: Screen, value: WearDraft, items: List<WearItem>, name: String,
        confirm: Boolean = false, unavailableNames: List<String> = emptyList(),
        requestedStatus: WearStatus? = null,
    ) {
        known = items.associateBy { it.key }
        original = value
        origin = from
        confirming = confirm
        fixedSuggestionStatus = requestedStatus
        title = name
        unavailable = unavailableNames
        query = ""
        candidates = emptyList()
        draft = value
        reloadCandidates(false)
        update(value)
        go(Screen.WEAR_EDIT)
    }

    /** 在同一草稿中替换日期并清除旧日使用的计数选项。 */
    fun chooseDraftDay() = work(true) {
        val value = draft ?: return@work
        val date = backend.chooseDate(value.day) ?: return@work
        val status = fixedSuggestionStatus ?: if (value.revision != null) value.status
            else if (date > today()) WearStatus.PLANNED else WearStatus.WORN
        update(value.copy(day = date, status = status, fromUndated = emptySet()))
    }

    /** 仅通用的新建今日入口可在同一草稿中切换用途。 */
    fun canTogglePlan(): Boolean = fixedSuggestionStatus == null &&
        draft?.let { it.day == today() && it.revision == null } == true

    /** 新建今日穿搭时，在实际穿着与计划之间切换。 */
    fun togglePlan() = work(true) {
        val value = draft ?: return@work
        if (!canTogglePlan()) return@work
        update(value.copy(status = if (value.status == WearStatus.PLANNED) WearStatus.WORN else WearStatus.PLANNED,
            fromUndated = emptySet()))
    }

    /** 翻转勾选并更新预览。 */
    fun toggleItem(id: Long) = work(true) {
        val value = draft ?: return@work
        val keys = if (id in value.keys) value.keys - id else value.keys + id
        update(value.copy(keys = keys, fromUndated = value.fromUndated.intersect(keys.toSet())))
    }

    /** 仅可用的过去日期允许把一笔无日期累计转入。 */
    fun toggleCredit(id: Long) = work(true) {
        val value = draft ?: return@work
        if (effects[id]?.allowsUndated != true) return@work
        update(value.copy(fromUndated = if (id in value.fromUndated) value.fromUndated - id else value.fromUndated + id))
    }

    /** 使预览与草稿一起更新，失败时保留上一个可恢复状态。 */
    private suspend fun update(value: WearDraft) { effects = backend.previewWear(value); draft = value }

    /** 搜索候选，跨页保留已选及仍在原记录中的失效项。 */
    fun search(value: String, append: Boolean = false) {
        query = value
        work(false) { reloadCandidates(append) }
    }

    /** 读取一页衣柜候选，丢弃已被新关键词取代的结果。 */
    private suspend fun reloadCandidates(append: Boolean) {
        val term = query
        val offset = if (append) searchOffset else 0
        val results = backend.search(CatalogFilter(keyword = term), offset, 30)
        if (term != query) return
        val added = results.items.map { WearItem(it.id, it.id, it.name, it.photos.firstOrNull()) }
        known = added.associateBy { it.key } + known
        candidates = if (append) (candidates + added).distinctBy { it.key } else added
        searchOffset = offset + results.items.size
        more = searchOffset < results.total
    }

    /** 先展示已选和原成员，再展示可添加的查询结果。 */
    fun choices() = ((draft?.keys.orEmpty() + original?.keys.orEmpty()).mapNotNull(known::get) + candidates)
        .distinctBy { it.key }

    /** 供返回按钮判断是否提示放弃草稿。 */
    fun dirty() = draft != original

    /** 释放编辑草稿并返回入口。 */
    fun leave() { draft = null; go(origin) }

    /** 提交后刷新日历和列表，用当前回执绑定撤销。 */
    fun save() = work(true) {
        val value = draft ?: return@work
        if (value.keys.isEmpty()) throw WardrobeError("请至少选择一件衣物。")
        val saved = backend.saveWear(value)
        val undoable = value.status == WearStatus.WORN && (value.revision == null || confirming)
        flash(if (value.status == WearStatus.PLANNED) "已保存计划，次数未变。" else "已保存穿着记录。",
            saved.takeIf { undoable })
        draft = null
        load(value.day); go(Screen.WEAR_CALENDAR); changed()
    }

    /** 用户确认删除后，按当前记录版本提交。 */
    fun delete() = work(true) {
        val entry = current ?: return@work
        backend.deleteWear(entry)
        flash("已删除这条记录。"); load(entry.day); go(Screen.WEAR_CALENDAR); changed()
    }

    /** 撤回最后一次成功的新建或计划确认。 */
    fun undo() = work(true) {
        val saved = receipt ?: return@work
        backend.undoWear(saved)
        flash("已撤销本次记穿。"); load(day); changed()
    }

    /** 为成功写入保留短时间撤销入口。 */
    private fun flash(message: String, saved: WearReceipt? = null) {
        undoTimeout?.cancel()
        notice = message
        receipt = saved
        undoTimeout = scope.launch { delay(10_000); notice = ""; receipt = null }
    }
}
