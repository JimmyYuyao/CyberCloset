package com.wardrobe.shared.ui

import com.tencent.kuikly.core.base.PagerScope
import com.tencent.kuikly.core.reactive.handler.observable
import com.wardrobe.shared.catalog.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** 新建时指定父组；编辑时保留原父组和类型。 */
internal data class GroupDraft(
    val id: Long? = null, val name: String = "", val kind: GroupKind = GroupKind.COLLECTION, val parentId: Long? = null,
)
internal enum class SelectFor { MEMBERS, SPENDING, STYLE }
/** 分组选择器的四种调用场景。 */
internal enum class GroupPickFor { SPENDING, FILTER, GARMENT, MOVE }

/** 分组和金额页共用衣物选取草稿，确认后才修改成员或统计范围。 */
internal class WardrobeCollections(
    private val backend: WardrobeBackend,
    pager: PagerScope,
    private val scope: CoroutineScope,
    private val go: (Screen) -> Unit,
    private val work: (Boolean, suspend () -> Unit) -> Unit,
    private val onChange: (Long?) -> Unit,
) {
    var groups by pager.observable(emptyList<WardrobeGroup>())
        private set
    var groupId by pager.observable<Long?>(null)
        private set
    val currentGroup get() = groups.firstOrNull { it.id == groupId }
    var members by pager.observable(emptyList<GroupMember>())
        private set
    var memberTotal by pager.observable(0)
        private set
    var directOnly by pager.observable(false)
        private set
    var sourceMember by pager.observable<GroupMember?>(null)
        private set
    var inheritedSources by pager.observable(emptyMap<Long, List<Long>>())
        private set
    private val groupOffsets = mutableMapOf<Long, Float>()
    var draft by pager.observable(GroupDraft())
    /** 从搭配带入的有效成员及位置，普通编辑为空。 */
    var suggestedPieces by pager.observable(emptyList<SuggestionPiece>())
        private set
    var slotMember by pager.observable<GroupMember?>(null)
        private set
    var slotText by pager.observable("")
    var confirmGroupDelete by pager.observable(false)
        private set
    /** 是否显示当前分组的管理菜单。 */
    var groupMenu by pager.observable(false)
        private set
    /** 当前打开操作菜单的衣物，关闭后为空。 */
    var memberMenuItem by pager.observable<GroupMember?>(null)
        private set
    var purpose by pager.observable(SelectFor.MEMBERS)
        private set
    var selection by pager.observable(emptySet<Long>())
        private set
    private var selectionBefore = emptySet<Long>()
    private var selectionScope: Long? = null
    var query by pager.observable("")
        private set
    var choices by pager.observable(emptyList<Garment>())
        private set
    var choiceCount by pager.observable(0)
        private set
    var choicesLoading by pager.observable(false)
        private set
    var choicesFailed by pager.observable(false)
        private set
    private var lookup: Job? = null
    var report by pager.observable<SpendingSummary?>(null)
        private set
    var spendingScope by pager.observable<SpendingScope>(SpendingScope.All)
        private set
    var selectedGroups by pager.observable(emptySet<Long>())
        private set
    var pickFor by pager.observable(GroupPickFor.SPENDING)
        private set
    var groupQuery by pager.observable("")
    var moveParent by pager.observable<Long?>(null)
        private set
    private var garmentGroupId = 0L
    private var groupSelectionBefore = emptySet<Long>()
    /** 从查询打开套装前的分组位置，避免覆盖调用方原来的详情。 */
    private data class GroupLocation(val id: Long?, val items: List<GroupMember>, val total: Int, val direct: Boolean)
    private var beforeWearMatch: GroupLocation? = null

    /** 刷新顶层目录并开始一次组导航。 */
    fun openGroups() = work(true) {
        beforeWearMatch = null
        groups = backend.groups()
        groupOffsets.clear()
        go(Screen.GROUPS)
    }

    /** 显示指定节点及整个分支的第一页。 */
    fun openGroup(id: Long) = work(true) { showGroup(id) }

    /** 从衣物的搭配结果直接打开套装，并保留该结果页作为返回目标。 */
    fun openMatch(id: Long) = work(true) {
        val directory = backend.groups()
        if (directory.none { it.id == id && it.kind == GroupKind.OUTFIT }) throw WardrobeError("这个套装已删除，请刷新结果。")
        groups = directory
        beforeWearMatch = GroupLocation(groupId, members, memberTotal, directOnly)
        showGroup(id)
    }

    /** 当前套装是否由搭配查询打开。 */
    fun openedFromWearMatches() = beforeWearMatch != null

    /** 返回结果前还原其它调用入口原有的分组位置。 */
    private fun returnToWearMatches() {
        val before = beforeWearMatch ?: return
        beforeWearMatch = null
        groupId = before.id?.takeIf { id -> groups.any { it.id == id } }
        members = if (groupId == null) emptyList() else before.items
        memberTotal = if (groupId == null) 0 else before.total
        directOnly = before.direct
        go(Screen.WEAR_MATCHES)
    }

    /** 从已进入页面的任务中加载节点，保留有意义的返回位置。 */
    private suspend fun showGroup(id: Long) {
        val page = backend.groupMembers(id, false, 0, 40)
        groupId = id
        directOnly = false
        members = page.items
        memberTotal = page.total
        go(Screen.GROUP_DETAIL)
    }

    /** 按当前的直接模式加载下一页，或重新读取指定模式的第一页。 */
    fun displayMembers(onlyDirect: Boolean = directOnly, more: Boolean = false) = work(true) {
        val id = groupId ?: return@work
        val page = backend.groupMembers(id, onlyDirect, if (more) members.size else 0, 40)
        directOnly = onlyDirect
        members = if (more) (members + page.items).distinctBy { it.garmentId } else page.items
        memberTotal = page.total
    }

    /** 返回父组。顶层节点返回分组首页。 */
    fun backFromGroup() {
        if (openedFromWearMatches()) {
            returnToWearMatches()
            return
        }
        val parent = currentGroup?.parentId
        if (parent == null) go(Screen.GROUPS) else openGroup(parent)
    }

    /** 返回或记录指定节点的滚动位置。 */
    fun offset(id: Long?) = id?.let(groupOffsets::get) ?: 0f

    /** 分页和下钻期间按稳定 ID 保留各节点位置。 */
    fun recordOffset(id: Long?, value: Float) { if (id != null) groupOffsets[id] = value }

    /** 定位同一目录快照中的节点及其完整路径。 */
    fun groupPath(id: Long) = groups.firstOrNull { it.id == id }?.pathLabel.orEmpty()

    /** 显示该衣物在当前分支内的来源列表。 */
    fun showSources(item: GroupMember) { sourceMember = item; go(Screen.GROUP_SOURCES) }

    /** 关闭成员来源弹层。 */
    fun closeSources() { sourceMember = null; go(Screen.GROUP_DETAIL) }

    /** 移除当前节点上的直接关联，保留其他来源与衣物。 */
    fun removeDirect(item: GroupMember) = work(true) {
        val id = groupId ?: return@work
        backend.changeGroupMembers(id, emptySet(), setOf(item.garmentId))
        groups = backend.groups()
        reloadMembers()
        onChange(null)
    }

    /** 按当前节点编辑，或创建指定父级下的新组。 */
    fun editGroup(group: WardrobeGroup? = null, parentId: Long? = null) {
        suggestedPieces = emptyList()
        draft = if (group == null) GroupDraft(parentId = parentId) else GroupDraft(group.id, group.name, group.kind, group.parentId)
        go(Screen.GROUP_EDIT)
    }

    /** 用当前完整搭配预填新套装，其成员和位置在保存时一起写入。 */
    fun editSuggestedOutfit(look: SuggestedLook) {
        if (!look.complete()) return
        suggestedPieces = look.pieces
        draft = GroupDraft(kind = GroupKind.OUTFIT)
        go(Screen.GROUP_EDIT)
    }

    /** 保存名称并刷新目录和当前节点。 */
    fun saveGroup() = work(true) {
        val slots = suggestedPieces.associate { it.garment.id to it.position.label }
        val id = backend.saveGroup(draft.id, draft.name, draft.kind, draft.parentId, slots)
        if (slots.isNotEmpty()) {
            draft = draft.copy(id = id)
            suggestedPieces = emptyList()
        }
        groups = backend.groups()
        onChange(null)
        showGroup(id)
    }

    /** 退出创建时回到发起创建的层级。 */
    fun backFromGroupEdit() {
        if (suggestedPieces.isNotEmpty()) {
            suggestedPieces = emptyList()
            go(Screen.SUGGESTION_FINISH)
        } else go(if (draft.id == null && draft.parentId == null) Screen.GROUPS else Screen.GROUP_DETAIL)
    }

    fun requestGroupDelete() { confirmGroupDelete = true }

    fun cancelGroupDelete() { confirmGroupDelete = false }

    /** 打开或收起当前分组的次要操作。 */
    fun showGroupMenu(visible: Boolean) { groupMenu = visible }

    /** 为一件衣物打开操作菜单，传空收起菜单。 */
    fun showMemberMenu(item: GroupMember?) { memberMenuItem = item }

    /** 删除已确认的叶节点，随后返回原父组并清理失效筛选。 */
    fun deleteGroup() = work(true) {
        val id = groupId ?: return@work
        val parent = currentGroup?.parentId
        confirmGroupDelete = false
        backend.deleteGroup(id)
        groups = backend.groups()
        groupOffsets.remove(id)
        onChange(id)
        if (openedFromWearMatches()) {
            returnToWearMatches()
        } else if (parent == null) {
            groupId = null
            go(Screen.GROUPS)
        } else showGroup(parent)
    }

    fun editSlot(member: GroupMember) {
        slotMember = member
        slotText = member.slot
        go(Screen.GROUP_SLOT)
    }

    /** 写入直接套装成员的位置并保留当前成员视图。 */
    fun saveSlot() = work(true) {
        val id = groupId ?: return@work
        val member = slotMember ?: return@work
        backend.updateOutfitSlot(id, member.garmentId, slotText)
        reloadMembers()
        go(Screen.GROUP_DETAIL)
    }

    /** 创建衣物选择草稿。批量设置主风格时沿用当前统计分支。 */
    fun chooseItems(forAction: SelectFor, scopeGroup: Long? = null) = work(true) {
        purpose = forAction
        selectionScope = scopeGroup
        val id = groupId
        inheritedSources = if (forAction == SelectFor.MEMBERS && id != null) backend.groupSources(id) else emptyMap()
        selectionBefore = when (forAction) {
            SelectFor.MEMBERS -> inheritedSources.filterValues { id != null && id in it }.keys
            SelectFor.SPENDING -> (spendingScope as? SpendingScope.Items)?.ids.orEmpty()
            SelectFor.STYLE -> emptySet()
        }
        selection = selectionBefore
        query = ""
        choices = emptyList()
        go(Screen.GARMENT_SELECTION)
        loadChoices()
    }

    fun toggleChoice(id: Long) {
        selection = if (id in selection) selection - id else selection + id
    }

    fun searchChoices(value: String) {
        if (value == query) return
        query = value
        loadChoices(debounce = true)
    }

    fun loadChoices(more: Boolean = false, debounce: Boolean = false) {
        if (more && choicesLoading) return
        lookup?.cancel()
        val value = query
        choicesLoading = true
        choicesFailed = false
        lookup = scope.launch {
            try {
                if (debounce) delay(180)
                val filter = CatalogFilter(keyword = value, groups = selectionScope?.let(::setOf).orEmpty())
                val page = backend.search(filter, if (more) choices.size else 0, 40)
                choices = if (more) (choices + page.items).distinctBy { it.id } else page.items
                choiceCount = page.total
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                choicesFailed = true
            } finally {
                if (query == value) choicesLoading = false
            }
        }
    }

    fun leaveSelection() {
        lookup?.cancel()
        go(when (purpose) {
            SelectFor.MEMBERS -> Screen.GROUP_DETAIL
            SelectFor.SPENDING -> Screen.SPENDING
            SelectFor.STYLE -> Screen.STATISTICS
        })
    }

    /** 提交直接成员差量，或以所选档案刷新手选统计。 */
    fun confirmSelection() = work(true) {
        if (purpose == SelectFor.MEMBERS) {
            val id = groupId ?: return@work
            backend.changeGroupMembers(id, selection - selectionBefore, selectionBefore - selection)
            groups = backend.groups()
            reloadMembers()
            onChange(null)
            leaveSelection()
        } else if (purpose == SelectFor.SPENDING) {
            showReport(SpendingScope.Items(selection))
        }
    }

    /** 打开带完整路径的统计范围草稿。 */
    fun editSpendingGroups() = work(true) { openPicker(GroupPickFor.SPENDING, (spendingScope as? SpendingScope.Groups)?.ids.orEmpty()) }

    /** 打开筛选范围草稿，关闭后保留筛选表单的其他条件。 */
    fun editFilterGroups(ids: Set<Long>) = work(true) { openPicker(GroupPickFor.FILTER, ids) }

    /** 查看和编辑衣物已有的直接节点，确认时只提交差量。 */
    fun editGarmentGroups(id: Long) = work(true) {
        garmentGroupId = id
        openPicker(GroupPickFor.GARMENT, backend.garmentGroups(id))
    }

    /** 选择新的父级，初始选中现有父级或顶层。 */
    fun editParent() = work(true) {
        moveParent = currentGroup?.parentId
        openPicker(GroupPickFor.MOVE, emptySet())
    }

    /** 重新载入目录并初始化独立的分组选择草稿。 */
    private suspend fun openPicker(mode: GroupPickFor, ids: Set<Long>) {
        groups = backend.groups()
        pickFor = mode
        selectedGroups = ids.intersect(groups.mapTo(mutableSetOf()) { it.id })
        groupSelectionBefore = selectedGroups
        groupQuery = ""
        go(Screen.GROUP_PICKER)
    }

    /** 查询完整路径，保证不同分支里的同名节点可辨。 */
    fun matchingGroups(): List<WardrobeGroup> {
        val terms = keywords(groupQuery.replace('/', ' ').replace('／', ' '))
        return groups.filter { group -> terms.all { group.pathLabel.contains(it, ignoreCase = true) } }
            .sortedBy { normalizedName(it.pathLabel) }
    }

    /** 切换组的直接勾选状态。 */
    fun toggleGroup(id: Long) {
        selectedGroups = if (id in selectedGroups) selectedGroups - id else selectedGroups + id
    }

    /** 返回目标不可用的原因，包含当前分支、套装和层级限制。 */
    fun moveProblem(target: WardrobeGroup): String? {
        val current = currentGroup ?: return "分组已不存在"
        return when {
            target.kind == GroupKind.OUTFIT -> "套装不能包含子分组"
            target.path.any { it.id == current.id } -> "属于当前分支"
            target.path.size + current.branchHeight > GROUP_DEPTH_LIMIT -> "超过四层"
            else -> null
        }
    }

    /** 在移动草稿中选择父级。空值代表顶层。 */
    fun chooseParent(id: Long?) { moveParent = id }

    /** 按发起场景离开组选择器，取消不提交草稿。 */
    fun leaveGroupPicker() = go(when (pickFor) {
        GroupPickFor.FILTER -> Screen.FILTER
        GroupPickFor.SPENDING -> Screen.SPENDING
        GroupPickFor.GARMENT -> Screen.DETAIL
        GroupPickFor.MOVE -> Screen.GROUP_DETAIL
    })

    /** 分别应用筛选草稿、金额范围、衣物直接归属或分支父级。 */
    fun confirmGroupPicker(filterGroups: (Set<Long>) -> Unit) = work(true) {
        when (pickFor) {
            GroupPickFor.FILTER -> { filterGroups(selectedGroups); leaveGroupPicker() }
            GroupPickFor.SPENDING -> showReport(SpendingScope.Groups(selectedGroups))
            GroupPickFor.GARMENT -> {
                backend.changeGarmentGroups(garmentGroupId, selectedGroups - groupSelectionBefore, groupSelectionBefore - selectedGroups)
                groups = backend.groups()
                if (groupId != null) reloadMembers()
                val scope = spendingScope
                if (scope is SpendingScope.Groups) report = backend.spending(scope)
                onChange(null)
                leaveGroupPicker()
            }
            GroupPickFor.MOVE -> {
                val id = groupId ?: return@work
                backend.moveGroup(id, moveParent)
                groups = backend.groups()
                onChange(null)
                showGroup(id)
            }
        }
    }

    fun openSpending() = work(true) { showReport(SpendingScope.All) }

    fun scopeTitle(): String = when (val filter = spendingScope) {
        SpendingScope.All -> "全衣柜"
        is SpendingScope.Groups -> "已选 ${filter.ids.size} 个分组"
        is SpendingScope.Items -> "手选 ${filter.ids.size} 件衣物"
    }

    /** 档案变更后更新源页面的照片、去重件数或购入金额。 */
    suspend fun refreshAfterGarment(screen: Screen) {
        if (screen == Screen.GROUP_DETAIL) { groups = backend.groups(); reloadMembers() }
        if (screen == Screen.SPENDING) report = backend.spending(spendingScope)
    }

    /** 数据变更后保留显示模式和已加载的页数。 */
    private suspend fun reloadMembers() {
        val id = groupId ?: return
        val page = backend.groupMembers(id, directOnly, 0, maxOf(40, members.size))
        members = page.items
        memberTotal = page.total
    }

    private suspend fun showReport(filter: SpendingScope) {
        report = backend.spending(filter)
        spendingScope = filter
        lookup?.cancel()
        go(Screen.SPENDING)
    }
}
