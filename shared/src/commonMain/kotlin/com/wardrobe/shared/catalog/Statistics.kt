package com.wardrobe.shared.catalog

/** 可查看的分布和对比维度。 */
enum class StatisticsDimension(val label: String, val countsOnly: Boolean = false) {
    BRAND("品牌"), CATEGORY("衣物种类"), STYLE("主风格"), GROUP("分组对比"),
    GROUP_COVERAGE("归组情况", true), WEAR("穿着次数分布", true), PRICE("购入价格分布", true),
}

/** 图例和圆心使用的同一计量口径。 */
enum class StatisticsMeasure(val label: String) {
    COUNT("衣物件数"), AMOUNT("已记录金额"), ALL_WEAR("累计穿着"),
    RECENT_30("近 30 天记穿"), RECENT_90("近 90 天记穿"),
}

/** 统计范围及显示条件。空分组表示全衣柜，空品牌表示品牌总览。 */
data class StatisticsQuery(
    val group: Long? = null,
    val dimension: StatisticsDimension = StatisticsDimension.BRAND,
    val measure: StatisticsMeasure = StatisticsMeasure.COUNT,
    val brand: Long? = null,
)

/** 图例行及其对应的真实明细。比例对于环形图以总量为基准，对于条形图以最大行值为基准。 */
data class StatisticsBucket(
    val label: String, val value: String, val fraction: Float, val share: String,
    val items: List<Long>, val target: Long? = null,
)

/** 明细使用轻量字段。金额已知时可套用单件详情的成本规则。 */
data class StatisticsItem(val id: Long, val name: String, val price: Price, val wear: Long, val cover: GarmentPhoto?)

/** 查询时点的一致结果和范围目录。统计与明细共享同一批衣物。 */
data class StatisticsReport(
    val groups: List<WardrobeGroup>, val items: Map<Long, StatisticsItem>,
    val buckets: List<StatisticsBucket>, val total: String, val hasValue: Boolean,
    val incompletePrice: Int, val missingPrice: Int, val brandName: String? = null,
)

/** 清理主风格的首尾空白。空文本清除标注，未通过规则时可向用户显示错误。 */
fun validatedMainStyle(value: String?): String? {
    val label = value?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    if (label.length > 40 || label.any { it.isISOControl() }) {
        throw WardrobeError("主风格请填写 40 字以内的单行名称。")
    }
    if (label == "未标注") throw WardrobeError("请使用「清除主风格」将衣物设为未标注。")
    return label
}
