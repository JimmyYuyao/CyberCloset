package com.wardrobe.shared.ui

import com.tencent.kuikly.core.base.PagerScope
import com.tencent.kuikly.core.reactive.handler.observable
import com.wardrobe.shared.catalog.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 管理一轮本地搭配。推荐及试选属于页面草稿，保存由套装和日历处理。 */
internal class WardrobeSuggestions(
    private val backend: WardrobeBackend,
    pager: PagerScope,
    private val scope: CoroutineScope,
    private val go: (Screen) -> Unit,
) {
    private var readJob: Job? = null
    private var rankJob: Job? = null
    private var calendarDay = ""
    private var history = emptyList<SuggestionWear>()
    private var wardrobe = emptyList<Garment>()
    private var categories = emptyMap<Long, String>()
    private var assigned = emptyMap<Long, OutfitPosition>()
    private var engine: OutfitSuggestions? = null
    private var roleOrigin = Screen.SUGGESTIONS
    private var unknownOrigin = Screen.SUGGESTIONS

    /** 本轮固定起点。档案被删除时保留名称供显示与重试。 */
    var anchor by pager.observable<Garment?>(null)
        private set
    /** 页面取数或重算时显示可回退的加载状态。 */
    var loading by pager.observable(false)
        private set
    /** 本地读取或替换校验失败时显示的提示。 */
    var issue by pager.observable("")
        private set
    /** 当前已经确认的选品，替换取消时保持。 */
    var look by pager.observable(SuggestedLook(emptyList()))
        private set
    /** 本轮全部锁定的 ID，包含固定起点。 */
    var locked by pager.observable(emptySet<Long>())
        private set
    /** 按规格排列的推荐，暂无候选时为空。 */
    var options by pager.observable(emptyList<OutfitRecommendation>())
        private set
    /** 当前搭配的真实推荐理由或手动调整后的解释。 */
    var reason by pager.observable("")
        private set
    /** 尚需人工确认位置的衣物。 */
    var unassigned by pager.observable(emptyList<Garment>())
        private set
    /** 正等待确认位置的单品。 */
    var roleTarget by pager.observable<Garment?>(null)
        private set
    /** 替换目标位置，离开替换页面时释放。 */
    var replacement by pager.observable<OutfitPosition?>(null)
        private set
    /** 同位置的名称查询。 */
    var query by pager.observable("")
        private set
    /** 清除查询时令原生输入框重新绑定初值。 */
    var queryRevision by pager.observable(0)
        private set
    /** 当前关键词命中并符合约束的替换候选。 */
    var candidates by pager.observable(emptyList<SuggestionPiece>())
        private set
    /** 当前试选衣物，确认前不写入草稿。 */
    var candidateId by pager.observable<Long?>(null)
        private set
    /** 此页展示的候选上限，避免长衣柜为每件衣物立即创建一个视图。 */
    var candidateLimit by pager.observable(40)
        private set
    /** 暂无搭配时给出应补齐的主体位置。 */
    var emptyHint by pager.observable("")
        private set

    /** 切入新草稿后读衣柜，弃用上一轮计算。 */
    fun open(item: Garment) {
        readJob?.cancel()
        rankJob?.cancel()
        anchor = item
        assigned = emptyMap()
        engine = null
        look = SuggestedLook(emptyList())
        locked = setOf(item.id)
        options = emptyList()
        candidates = emptyList()
        unassigned = emptyList()
        emptyHint = ""
        replacement = null
        issue = ""
        go(Screen.SUGGESTIONS)
        reload(first = true)
    }

    /** 重新读取档案、类别和实穿来源，保留仍有效的锁、位置确认和草稿。 */
    fun reload(first: Boolean = false) {
        val subject = anchor ?: return
        readJob?.cancel()
        rankJob?.cancel()
        loading = true
        issue = ""
        readJob = scope.launch {
            try {
                val names = backend.categories().associate { it.id to it.name }
                val rows = buildList {
                    do {
                        val page = backend.search(CatalogFilter(), size, 250)
                        addAll(page.items)
                    } while (page.items.isNotEmpty() && size < page.total)
                }.distinctBy { it.id }
                val refreshed = rows.find { it.id == subject.id } ?: throw WardrobeError("固定起点已删除，请返回衣柜选择其他衣物。")
                val today = backend.wearToday()
                val records = backend.suggestionWear(refreshed.id, stepWearDay(today, -179), today)
                anchor = refreshed
                wardrobe = rows
                categories = names
                calendarDay = today
                history = records
                val missingRole = piece(refreshed) == null
                if (missingRole && first) {
                    unassigned = wardrobe.filter { piece(it) == null }
                    emptyHint = "请先为固定起点选择搭配位置。"
                    loading = false
                    chooseRole(refreshed, Screen.SUGGESTIONS)
                } else calculate(pickFirst = look.pieces.isEmpty())
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (expected: WardrobeError) {
                issue = expected.message.orEmpty()
                loading = false
            } catch (_: Exception) {
                issue = "衣柜暂时读取失败，请重试。"
                loading = false
            }
        }
    }

    /** 暂时打开待分类列表，完成后返回发起页面。 */
    fun openUnknown(from: Screen) { unknownOrigin = from; go(Screen.SUGGESTION_UNKNOWN) }

    /** 返回打开待分类列表前的页面，保留替换查询及草稿。 */
    fun leaveUnknown() = go(unknownOrigin)

    /** 选择一件需指定搭配位置的衣物；返回时保留打开位置页的来源。 */
    fun chooseRole(item: Garment, from: Screen) {
        roleTarget = item
        roleOrigin = from
        go(Screen.SUGGESTION_POSITION)
    }

    /** 暂不标注未知位置，并回到原列表或推荐。 */
    fun leaveRole() { roleTarget = null; go(roleOrigin) }

    /** 为选中衣物设置本轮位置，档案种类保持原值。 */
    fun assign(position: OutfitPosition) {
        val item = roleTarget ?: return
        assigned = assigned + (item.id to position)
        leaveRole()
        calculate(pickFirst = look.pieces.isEmpty())
    }

    /** 切换额外锁后重排，当前搭配的成员保持。 */
    fun toggleLock(item: SuggestionPiece) {
        val id = item.garment.id
        if (id == anchor?.id || item !in look.pieces) return
        locked = if (id in locked) locked - id else locked + id
        calculate(pickFirst = false)
    }

    /** 应用仍包含全部锁的推荐，过时按钮的点击无效。 */
    fun select(option: OutfitRecommendation) {
        if (option !in options || !option.look.ids.containsAll(locked)) return
        look = option.look
        reason = option.reason
    }

    /** 打开未锁定位置的候选列表。 */
    fun openReplacement(item: SuggestionPiece) {
        if (item.garment.id in locked || item !in look.pieces) return
        replacement = item.position
        candidateId = null
        candidateLimit = 40
        query = ""
        refreshCandidates()
        go(Screen.SUGGESTION_REPLACE)
    }

    /** 更新候选结果并撤销不再可见的试选。 */
    fun search(value: String) { query = value; candidateLimit = 40; refreshCandidates() }

    /** 保留当前搜索和试选，显示下一页的本地候选。 */
    fun showMoreCandidates() { candidateLimit += 40 }

    /** 清空查询及原生输入框绑定。 */
    fun clearSearch() { queryRevision++; search("") }

    /** 只更新待确认的单品。 */
    fun preview(item: SuggestionPiece) { if (item in candidates) candidateId = item.garment.id }

    /** 取消当前试选并返回先前已经确认的搭配。 */
    fun leaveReplacement() { replacement = null; candidateId = null; go(Screen.SUGGESTIONS) }

    /** 重新核对待选衣物仍存在且位置相容，再只替换当前目标位置。 */
    suspend fun confirmReplacement() {
        val position = replacement ?: return
        val id = candidateId ?: return
        val current = look.pieces.firstOrNull { it.position == position } ?: return
        if (current.garment.id in locked || id in look.ids) return
        val updated = backend.read(id)
        val latestPosition = updated?.let { garment ->
            assigned[id] ?: defaultOutfitPosition(backend.categories().find { it.id == garment.categoryId }?.name)
        }
        if (updated == null || latestPosition != position || candidates.none { it.garment.id == id }) {
            candidateId = null
            reload()
            throw WardrobeError("这件衣物已失效，请从刷新后的候选重新选择。")
        }
        wardrobe = wardrobe.map { if (it.id == id) updated else it }
        look = SuggestedLook(look.pieces.map { if (it.position == position) SuggestionPiece(updated, position) else it })
        leaveReplacement()
        calculate(pickFirst = false)
    }

    /** 成套后展示可承接的保存流程。 */
    fun finish() { if (look.complete() && issue.isEmpty() && !loading) go(Screen.SUGGESTION_FINISH) }

    /** 返回单品详情或衣柜，同时取消未完成的本轮读取。 */
    fun leave(target: Screen = Screen.DETAIL) {
        readJob?.cancel()
        rankJob?.cancel()
        go(target)
    }

    /** 从当前轮选择或衣柜种类得到位置，未知种类返回空。 */
    private fun piece(item: Garment): SuggestionPiece? =
        (assigned[item.id] ?: defaultOutfitPosition(categories[item.categoryId]))?.let { SuggestionPiece(item, it) }

    /** 在后台重算候选并在页面调度线程发布，保留仍有效的确认选品。 */
    private fun calculate(pickFirst: Boolean) {
        val subject = anchor ?: return
        rankJob?.cancel()
        val available = wardrobe.mapNotNull(::piece)
        val start = piece(subject)
        unassigned = wardrobe.filter { piece(it) == null }
        if (start == null) {
            emptyHint = "请先为固定起点选择搭配位置。"
            options = emptyList()
            look = SuggestedLook(emptyList())
            loading = false
            return
        }
        val byId = available.associateBy { it.garment.id }
        val companions = look.pieces.filterNot { it.garment.id == start.garment.id }.mapNotNull { prior ->
            byId[prior.garment.id]?.takeIf { it.position == prior.position && fitsStart(it.position, start.position) }
        }
        val preserved = (companions + start).sortedBy { it.position }
        locked = locked.intersect(preserved.mapTo(mutableSetOf()) { it.garment.id }) + start.garment.id
        val fixed = preserved.filter { it.garment.id in locked }
        val today = calendarDay
        val samples = history
        loading = true
        rankJob = scope.launch {
            try {
                val (rules, recommendations) = withContext(Dispatchers.Default) {
                    val rules = OutfitSuggestions(start, available, samples, today)
                    rules to rules.recommend(fixed)
                }
                engine = rules
                options = recommendations
                val previous = SuggestedLook(preserved)
                look = if (pickFirst) recommendations.firstOrNull()?.look ?: previous else previous
                val label = recommendations.firstOrNull { it.look == look }?.reason
                reason = label ?: rules.explain(look)
                emptyHint = missingFor(start, available)
                refreshCandidates()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                issue = "暂时无法计算搭配，请重新读取衣柜。"
            } finally {
                if (currentCoroutineContext().isActive) loading = false
            }
        }
    }

    /** 更新当前替换列表并清除已经不在搜索结果的试选。 */
    private fun refreshCandidates() {
        candidates = replacement?.let { engine?.replacements(look, it, query) }.orEmpty()
        if (candidates.none { it.garment.id == candidateId }) candidateId = null
    }

    /** 重新读取时用起点的现时位置排除重复位置与互斥主体。 */
    private fun fitsStart(position: OutfitPosition, start: OutfitPosition): Boolean = when (start) {
        OutfitPosition.ONE_PIECE -> position != start && position != OutfitPosition.TOP && position != OutfitPosition.BOTTOM
        OutfitPosition.TOP, OutfitPosition.BOTTOM -> position != start && position != OutfitPosition.ONE_PIECE
        else -> position != start
    }

    /** 提示最直接的缺件或锁定冲突原因。 */
    private fun missingFor(start: SuggestionPiece, available: List<SuggestionPiece>): String = when {
        start.position == OutfitPosition.TOP && available.none { it.position == OutfitPosition.BOTTOM } -> "还缺一件下装。"
        start.position == OutfitPosition.BOTTOM && available.none { it.position == OutfitPosition.TOP } -> "还缺一件上装。"
        locked.size > 1 -> "目前没有符合全部锁定的推荐。可解锁一件再试。"
        else -> "还缺可组成整套的衣物。"
    }
}
