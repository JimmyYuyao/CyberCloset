package com.wardrobe.shared.ui

import com.tencent.kuikly.core.base.PagerScope
import com.tencent.kuikly.core.reactive.handler.observable
import com.wardrobe.shared.catalog.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal data class GroupDraft(val id: Long? = null, val name: String = "", val kind: GroupKind = GroupKind.COLLECTION)
internal enum class SelectFor { MEMBERS, SPENDING }

/** 分组和金额页共用衣物选取草稿，确认后才修改成员或统计范围。 */
internal class WardrobeCollections(
    private val backend: WardrobeBackend,
    pager: PagerScope,
    private val scope: CoroutineScope,
    private val go: (Screen) -> Unit,
    private val work: (Boolean, suspend () -> Unit) -> Unit,
) {
    var groups by pager.observable(emptyList<WardrobeGroup>())
        private set
    var groupId by pager.observable<Long?>(null)
        private set
    val currentGroup get() = groups.firstOrNull { it.id == groupId }
    var draft by pager.observable(GroupDraft())
    var slotMember by pager.observable<GroupMember?>(null)
        private set
    var slotText by pager.observable("")
    var confirmGroupDelete by pager.observable(false)
        private set
    var purpose by pager.observable(SelectFor.MEMBERS)
        private set
    var selection by pager.observable(emptySet<Long>())
        private set
    private var selectionBefore = emptySet<Long>()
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

    fun openGroups() = work(true) { groups = backend.groups(); go(Screen.GROUPS) }

    fun openGroup(id: Long) {
        groupId = id
        go(Screen.GROUP_DETAIL)
    }

    fun editGroup(group: WardrobeGroup? = null) {
        draft = if (group == null) GroupDraft() else GroupDraft(group.id, group.name, group.kind)
        go(Screen.GROUP_EDIT)
    }

    fun saveGroup() = work(true) {
        val id = backend.saveGroup(draft.id, draft.name, draft.kind)
        groups = backend.groups()
        openGroup(id)
    }

    fun backFromGroupEdit() = go(if (draft.id == null) Screen.GROUPS else Screen.GROUP_DETAIL)

    fun requestGroupDelete() { confirmGroupDelete = true }

    fun cancelGroupDelete() { confirmGroupDelete = false }

    fun deleteGroup() = work(true) {
        val id = groupId ?: return@work
        confirmGroupDelete = false
        backend.deleteGroup(id)
        groupId = null
        groups = backend.groups()
        go(Screen.GROUPS)
    }

    fun editSlot(member: GroupMember) {
        slotMember = member
        slotText = member.slot
        go(Screen.GROUP_SLOT)
    }

    fun saveSlot() = work(true) {
        val id = groupId ?: return@work
        val member = slotMember ?: return@work
        backend.updateOutfitSlot(id, member.garmentId, slotText)
        groups = backend.groups()
        go(Screen.GROUP_DETAIL)
    }

    fun chooseItems(forAction: SelectFor) {
        purpose = forAction
        selectionBefore = if (forAction == SelectFor.MEMBERS) currentGroup?.members.orEmpty().mapTo(mutableSetOf()) { it.garmentId }
        else (spendingScope as? SpendingScope.Items)?.ids.orEmpty()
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
                val page = backend.search(CatalogFilter(keyword = value), if (more) choices.size else 0, 40)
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
        go(if (purpose == SelectFor.MEMBERS) Screen.GROUP_DETAIL else Screen.SPENDING)
    }

    fun confirmSelection() = work(true) {
        if (purpose == SelectFor.MEMBERS) {
            val id = groupId ?: return@work
            backend.changeGroupMembers(id, selection - selectionBefore, selectionBefore - selection)
            groups = backend.groups()
            leaveSelection()
        } else {
            showReport(SpendingScope.Items(selection))
        }
    }

    fun editSpendingGroups() = work(true) {
        groups = backend.groups()
        selectedGroups = (spendingScope as? SpendingScope.Groups)?.ids.orEmpty()
        go(Screen.SPENDING_GROUPS)
    }

    fun toggleSpendingGroup(id: Long) {
        selectedGroups = if (id in selectedGroups) selectedGroups - id else selectedGroups + id
    }

    fun openSpending() = work(true) { showReport(SpendingScope.All) }

    fun confirmSpendingGroups() = work(true) { showReport(SpendingScope.Groups(selectedGroups)) }

    fun scopeTitle(): String = when (val filter = spendingScope) {
        SpendingScope.All -> "全衣柜"
        is SpendingScope.Groups -> "已选 ${filter.ids.size} 个分组"
        is SpendingScope.Items -> "手选 ${filter.ids.size} 件衣物"
    }

    suspend fun refreshAfterGarment(screen: Screen) {
        if (screen == Screen.GROUP_DETAIL) groups = backend.groups()
        if (screen == Screen.SPENDING) report = backend.spending(spendingScope)
    }

    private suspend fun showReport(filter: SpendingScope) {
        report = backend.spending(filter)
        spendingScope = filter
        lookup?.cancel()
        go(Screen.SPENDING)
    }
}
