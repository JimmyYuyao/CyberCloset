package com.wardrobe.shared.catalog

/** 普通分组和套装共用衣物引用，套装额外支持搭配位置。 */
enum class GroupKind(val label: String) { COLLECTION("普通分组"), OUTFIT("套装") }

/** 分组中的衣物引用及可显示的原档案封面。 */
data class GroupMember(
    val garmentId: Long, val name: String, val cover: GarmentPhoto?, val slot: String,
    val direct: Boolean, val sources: List<Long>,
)

/** 面包屑上的稳定节点 ID 与显示名称。 */
data class GroupPathPart(val id: Long, val name: String)

/** 分组目录元数据，成员照片由分组详情单独读取。 */
data class WardrobeGroup(
    val id: Long, val name: String, val kind: GroupKind, val parentId: Long?,
    val path: List<GroupPathPart>, val memberCount: Int, val childCount: Int, val branchHeight: Int,
) {
    /** 从顶层开始的完整显示路径。 */
    val pathLabel get() = path.joinToString(" / ") { it.name }
}

/** 分组成员分页及整个查询范围的唯一衣物数。 */
data class GroupMemberPage(val items: List<GroupMember>, val total: Int)

/** 普通分组与套装共用的最大层级，从顶层 1 开始。 */
const val GROUP_DEPTH_LIMIT = 4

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
