package com.wardrobe.shared.catalog

/** 普通分组和套装共用衣物引用，套装额外支持搭配位置。 */
enum class GroupKind(val label: String) { COLLECTION("普通分组"), OUTFIT("套装") }

/** 分组中的衣物引用及可显示的原档案封面。 */
data class GroupMember(val garmentId: Long, val name: String, val cover: GarmentPhoto?, val slot: String)

/** 可独立编辑的分组及当前成员。 */
data class WardrobeGroup(val id: Long, val name: String, val kind: GroupKind, val members: List<GroupMember>)

/** 一次查询的购入范围，组或衣物按稳定 ID 选择。 */
sealed interface SpendingScope {
    /** 统计整个衣柜。 */
    data object All : SpendingScope
    /** 统计所选分组及套装的成员并集。 */
    data class Groups(val ids: Set<Long>) : SpendingScope
    /** 统计临时选中的衣物。 */
    data class Items(val ids: Set<Long>) : SpendingScope
}

/** 金额明细使用原档案 ID，可以从统计进入衣物详情。 */
data class SpendingLine(val id: Long, val name: String, val price: Price)

/** 金额是已格式化的人民币字符串；没有任何对应记录时为空。 */
data class SpendingSummary(
    val lines: List<SpendingLine>,
    val total: String?,
    val known: String?,
    val pendingDeposits: String?,
    val pendingCount: Int,
    val missingCount: Int,
)
