package com.wardrobe.app.storage

import com.ibm.icu.text.Collator
import com.ibm.icu.text.RuleBasedCollator
import com.ibm.icu.util.ULocale
import com.wardrobe.shared.catalog.GROUP_DEPTH_LIMIT
import com.wardrobe.shared.catalog.GroupKind
import com.wardrobe.shared.catalog.WardrobeError

/** 在同一目录快照中解析路径、校验父级和比较完整分组路径。 */
internal class GroupHierarchy(rows: List<GroupRow>) {
    private val indexed = rows.associateBy(GroupRow::id)
    private val children = rows.groupBy(GroupRow::parentId)

    /** 取得从顶层到节点的路径。缺失父级、循环、套装子节点或越界会拒绝该树。 */
    fun path(id: Long): List<GroupRow> {
        val chain = mutableListOf<GroupRow>()
        var cursor: Long? = id
        while (cursor != null) {
            val node = indexed[cursor] ?: throw WardrobeError("分组的上级不存在。")
            if (chain.any { it.id == node.id }) throw WardrobeError("分组不能包含自己的上级。")
            if (chain.size >= GROUP_DEPTH_LIMIT) throw WardrobeError("分组最多支持四层。")
            if (chain.isNotEmpty() && node.kind != GroupKind.COLLECTION.name) {
                throw WardrobeError("套装不能包含子分组。")
            }
            chain += node
            cursor = node.parentId
        }
        return chain.asReversed()
    }

    /** 当前节点的直属子组个数。 */
    fun childCount(id: Long) = children[id].orEmpty().size

    /** 当前分支的高度，按包含自身的层数计算。 */
    fun height(id: Long): Int = 1 + (children[id]?.maxOfOrNull { height(it.id) } ?: 0)

    /** 在事务内拒绝不可移动的父级，并让根节点移动保留现有映射。 */
    fun requirePlacement(id: Long?, parentId: Long?) {
        val parents = parentId?.let(::path).orEmpty()
        if (parents.lastOrNull()?.kind == GroupKind.OUTFIT.name) throw WardrobeError("套装不能包含子分组。")
        if (id != null && parents.any { it.id == id }) throw WardrobeError("不能移到本组或它的后代。")
        if (parents.size + (id?.let(::height) ?: 1) > GROUP_DEPTH_LIMIT) throw WardrobeError("分组最多支持四层。")
    }

    /** 遍历已校验树并为完整路径分配升序名次，名称相同以稳定节点 ID 决胜。 */
    fun pathRanks(): Map<Long, Int> {
        val comparator = wardrobeNameCollator()
        val paths = indexed.keys.associateWith(::path)
        return indexed.keys.sortedWith { left, right ->
            val a = paths.getValue(left)
            val b = paths.getValue(right)
            val firstDifference = (0 until minOf(a.size, b.size))
                .firstNotNullOfOrNull { index ->
                    comparator.compare(a[index].name, b[index].name).takeIf { it != 0 }
                }
            firstDifference ?: a.size.compareTo(b.size).takeIf { it != 0 } ?: left.compareTo(right)
        }.mapIndexed { rank, id -> id to rank }.toMap()
    }
}

/** 在本次查询内使用中文拼音顺序，支持数字名称。 */
internal fun wardrobeNameCollator(): Collator = Collator.getInstance(ULocale("zh@collation=pinyin")).apply {
    strength = Collator.SECONDARY
    (this as? RuleBasedCollator)?.setNumericCollation(true)
}
