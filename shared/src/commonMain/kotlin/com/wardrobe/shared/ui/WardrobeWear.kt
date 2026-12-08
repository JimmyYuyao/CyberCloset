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
    private var original: WearDraft? = null
    private var origin = Screen.WEAR_CALENDAR
    private var confirming = false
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
    fun inspect(entry: WearEntry) { current = entry; go(Screen.WEAR_RECORD) }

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
    private suspend fun begin(from: Screen, value: WearDraft, items: List<WearItem>, name: String, confirm: Boolean = false) {
        known = items.associateBy { it.key }
        original = value
        origin = from
        confirming = confirm
        title = name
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
        val status = if (value.revision != null) value.status else if (date > today()) WearStatus.PLANNED else WearStatus.WORN
        update(value.copy(day = date, status = status, fromUndated = emptySet()))
    }

    /** 新建今日穿搭时，在实际穿着与计划之间切换。 */
    fun togglePlan() = work(true) {
        val value = draft ?: return@work
        if (value.day != today() || value.revision != null) return@work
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
