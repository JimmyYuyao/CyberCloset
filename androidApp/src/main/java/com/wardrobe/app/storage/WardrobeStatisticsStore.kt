package com.wardrobe.app.storage

import androidx.room.withTransaction
import com.wardrobe.shared.catalog.*
import java.math.BigInteger

/** 用单次联接读取统计所需的档案字段和封面。金额字段单位为分。 */
internal data class StatisticsGarmentRow(
    val id: Long, val name: String, val categoryId: Long, val brandId: Long?, val seriesId: Long?,
    val mainStyle: String?, val priceMode: String, val full: Long?, val deposit: Long?, val balance: Long?,
    val wearCount: Long, val photoKey: String?,
) {
    /** 复用购入统计和衣物详情的价格数据结构。 */
    val price get() = Price(PriceMode.valueOf(priceMode), full, deposit, balance)
}

/** 一次查询同时返回衣物的两个近期记穿件次。 */
internal data class StatisticsWearRow(val garmentId: Long, val days30: Long, val days90: Long)

/** 用一致的本地快照聚合统计，避免将历史计划当成实际穿着。 */
internal class WardrobeStatisticsStore(private val db: WardrobeDatabase, private val today: () -> String = ::localWearToday) {
    /** 查询统计范围及其图例对应的衣物。分组或品牌已删除时返回可显示的错误。 */
    suspend fun report(query: StatisticsQuery): StatisticsReport = db.withTransaction {
        val dao = db.wardrobe()
        val groups = dao.groups()
        val tree = GroupHierarchy(groups)
        val paths = groups.associate { it.id to tree.path(it.id) }
        val groupKinds = groups.associate { it.id to it.kind }
        val branchItems = mutableMapOf<Long, MutableSet<Long>>()
        val ordinaryLinks = mutableMapOf<Long, Int>()
        for (link in dao.memberships()) {
            for (ancestor in paths.getValue(link.groupId)) {
                branchItems.getOrPut(ancestor.id) { mutableSetOf() }.add(link.garmentId)
            }
            if (groupKinds[link.groupId] == GroupKind.COLLECTION.name) {
                ordinaryLinks[link.garmentId] = ordinaryLinks.getOrElse(link.garmentId) { 0 } + 1
            }
        }
        val ranks = tree.pathRanks()
        val directory = groups.sortedBy { ranks.getValue(it.id) }.map { group ->
            WardrobeGroup(group.id, group.name, GroupKind.valueOf(group.kind), group.parentId,
                paths.getValue(group.id).map { GroupPathPart(it.id, it.name) },
                branchItems[group.id]?.size ?: 0, tree.childCount(group.id), tree.height(group.id))
        }
        if (query.group != null && query.group !in paths) throw WardrobeError("这个分组已删除，请重新选择统计范围。")
        val brands = dao.brands().associate { it.id to it.name }
        val brandName = query.brand?.let { brands[it] ?: throw WardrobeError("这个品牌已删除，请返回品牌统计。") }
        val selected = query.group?.let { branchItems[it].orEmpty() }
        val garments = dao.statisticsGarments().filter { row ->
            (selected == null || row.id in selected) && (query.brand == null || row.brandId == query.brand)
        }
        val categories = dao.categories().associate { it.id to it.name }
        val measure = if (query.dimension.countsOnly) StatisticsMeasure.COUNT else query.measure
        val dates = when (measure) {
            StatisticsMeasure.RECENT_30, StatisticsMeasure.RECENT_90 -> {
                val end = today()
                db.wear().statisticsDates(stepWearDay(end, -29), stepWearDay(end, -89), end).associateBy { it.garmentId }
            }
            else -> emptyMap()
        }
        val metrics = garments.associate { it.id to value(it, measure, dates[it.id]) }
        val total = sum(metrics.values)
        val subdivisions = when (query.dimension) {
            StatisticsDimension.GROUP -> directory.filter { it.parentId == query.group }.map { group ->
                Grouping(group.pathLabel, group.id) to branchItems[group.id].orEmpty().filter(metrics::containsKey)
            }
            else -> garments.groupBy { garment ->
                when (query.dimension) {
                    StatisticsDimension.BRAND -> if (query.brand == null) {
                        Grouping(brands[garment.brandId] ?: "未填品牌", garment.brandId)
                    } else {
                        Grouping(brands[garment.seriesId] ?: "未填品牌分类", garment.seriesId)
                    }
                    StatisticsDimension.CATEGORY -> Grouping(categories.getValue(garment.categoryId), garment.categoryId)
                    StatisticsDimension.STYLE -> Grouping(garment.mainStyle ?: "未标注", missing = garment.mainStyle == null)
                    StatisticsDimension.GROUP_COVERAGE -> groupCoverage(ordinaryLinks[garment.id] ?: 0)
                    StatisticsDimension.WEAR -> wearBucket(garment.wearCount)
                    StatisticsDimension.PRICE -> priceBucket(garment.price)
                    StatisticsDimension.GROUP -> error("分支从分组目录中计算。")
                }
            }.map { (grouping, rows) -> grouping to rows.map { it.id } }
        }
        val measured = subdivisions.map { (group, items) ->
            Measured(group, items, sum(items.map(metrics::getValue)))
        }
        val ordered = measured.sortedWith(compareBy<Measured> { it.group.order }.thenByDescending { it.value })
        val isComparison = query.dimension == StatisticsDimension.GROUP
        val denominator = if (isComparison) measured.maxOfOrNull { it.value } ?: BigInteger.ZERO else total
        val items = garments.associate { garment ->
            garment.id to StatisticsItem(garment.id, garment.name, garment.price, garment.wearCount,
                garment.photoKey?.let(::GarmentPhoto))
        }
        val buckets = ordered.map { row ->
            val share = if (denominator.signum() > 0) (row.value.toDouble() / denominator.toDouble()).toFloat() else 0f
            StatisticsBucket(row.group.label, measure.format(row.value), share,
                if (isComparison || denominator.signum() == 0) "" else percent(row.value, denominator),
                row.ids, row.group.id)
        }
        val hasAmount = garments.any { it.price.mode != PriceMode.NONE }
        StatisticsReport(directory, items, buckets,
            if (measure == StatisticsMeasure.AMOUNT && !hasAmount) "—" else measure.format(total),
            denominator.signum() > 0, garments.count { it.price.mode == PriceMode.SPLIT && it.balance == null },
            garments.count { it.price.mode == PriceMode.NONE }, brandName)
    }

    /** 分档和名称归类共用一个身份，排序号仅用于有固定顺序的分档。 */
    private data class Grouping(
        val label: String, val id: Long? = null, val order: Int = 0, val missing: Boolean = false,
    )

    /** 一组的确切值及可访问的衣物编号。 */
    private data class Measured(val group: Grouping, val ids: List<Long>, val value: BigInteger)

    /** 普通分组的直接关联数用于互斥的归组比例。 */
    private fun groupCoverage(count: Int) = when (count) {
        0 -> Grouping("未入普通组", order = 0)
        1 -> Grouping("只入一组", order = 1)
        else -> Grouping("加入多组", order = 2)
    }

    /** 以累计次数分类，包含无日期累计。 */
    private fun wearBucket(count: Long) = when {
        count == 0L -> Grouping("0 次", order = 0)
        count < 5L -> Grouping("1–4 次", order = 1)
        count < 10L -> Grouping("5–9 次", order = 2)
        count < 20L -> Grouping("10–19 次", order = 3)
        else -> Grouping("20 次及以上", order = 4)
    }

    /** 已知总价按人民币分档，未填价格和部分付款各有一类。 */
    private fun priceBucket(price: Price): Grouping {
        val total = price.total ?: return if (price.mode == PriceMode.SPLIT) {
            Grouping("尾款待补录", order = 4)
        } else Grouping("未填价格", order = 5)
        return when {
            total < 10_000 -> Grouping("低于 ¥100", order = 0)
            total < 30_000 -> Grouping("¥100 至低于 ¥300", order = 1)
            total < 60_000 -> Grouping("¥300 至低于 ¥600", order = 2)
            else -> Grouping("¥600 及以上", order = 3)
        }
    }

    /** 在确定的单位内取单件贡献，合计使用大整数以承载极端合法数据。 */
    private fun value(row: StatisticsGarmentRow, measure: StatisticsMeasure, dates: StatisticsWearRow?) = BigInteger.valueOf(
        when (measure) {
            StatisticsMeasure.COUNT -> 1L
            StatisticsMeasure.AMOUNT -> row.price.total ?: row.deposit?.takeIf { row.price.mode == PriceMode.SPLIT } ?: 0L
            StatisticsMeasure.ALL_WEAR -> row.wearCount
            StatisticsMeasure.RECENT_30 -> dates?.days30 ?: 0L
            StatisticsMeasure.RECENT_90 -> dates?.days90 ?: 0L
        }
    )

    /** 同时支持衣物件数和多个日期加总后的记穿件次。 */
    private fun StatisticsMeasure.format(amount: BigInteger) = when (this) {
        StatisticsMeasure.COUNT -> "${amount} 件"
        StatisticsMeasure.AMOUNT -> amount.asYuan()
        else -> "${amount} 件次"
    }

    /** 保留相同分母下的一位小数百分比。 */
    private fun percent(value: BigInteger, total: BigInteger): String =
        value.toBigDecimal().movePointRight(2).divide(total.toBigDecimal(), 1, java.math.RoundingMode.HALF_UP).toPlainString() + "%"

    /** 在同一单位内精确加总。 */
    private fun sum(values: Iterable<BigInteger>) = values.fold(BigInteger.ZERO, BigInteger::add)
}
