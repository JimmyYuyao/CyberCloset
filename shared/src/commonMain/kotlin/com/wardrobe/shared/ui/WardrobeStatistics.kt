package com.wardrobe.shared.ui

import com.tencent.kuikly.core.base.PagerScope
import com.tencent.kuikly.core.reactive.handler.observable
import com.wardrobe.shared.catalog.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** 统计页三个选择器共用一个返回目标。 */
internal enum class StatisticsPicker(val label: String) { SCOPE("统计范围"), DIMENSION("统计类别"), MEASURE("统计指标") }

/** 明细页支持识别低频与高单次成本的衣物。 */
internal enum class StatisticsOrder(val label: String) {
    NAME("默认顺序"), WEAR("穿着次数从少到多"), COST("单次穿着成本从高到低"),
}

/** 维护统计选择、读取和从明细返回所需的上下文。 */
internal class WardrobeStatistics(
    private val backend: WardrobeBackend,
    pager: PagerScope,
    private val scope: CoroutineScope,
    private val go: (Screen) -> Unit,
) {
    var query by pager.observable(StatisticsQuery())
        private set
    var report by pager.observable<StatisticsReport?>(null)
        private set
    var directory by pager.observable(emptyList<WardrobeGroup>())
        private set
    var loading by pager.observable(false)
        private set
    var problem by pager.observable("")
        private set
    var picker by pager.observable(StatisticsPicker.SCOPE)
        private set
    var selected by pager.observable<StatisticsBucket?>(null)
        private set
    var order by pager.observable(StatisticsOrder.NAME)
        private set
    var detailLimit by pager.observable(30)
        private set
    var chartOffset = 0f
    var detailOffset = 0f
    private val ancestors = ArrayDeque<StatisticsQuery>()
    private var request: Job? = null
    private var generation = 0L

    /** 从衣柜打开统计。再次进入时重新读取此前的选择。 */
    fun open() {
        selected = null
        go(Screen.STATISTICS)
        load()
    }

    /** 显示当前要修改的一种选项。 */
    fun choose(kind: StatisticsPicker) {
        picker = kind
        go(Screen.STATISTICS_PICKER)
    }

    /** 提交选择并读取页面，清除只适用于旧分类的品牌条件。 */
    fun chooseDimension(dimension: StatisticsDimension) = apply(query.copy(
        dimension = dimension, brand = null, measure = if (dimension.countsOnly) StatisticsMeasure.COUNT else query.measure,
    ))

    /** 切换指标，保留范围和分类。 */
    fun chooseMeasure(measure: StatisticsMeasure) = apply(query.copy(measure = measure))

    /** 切换范围后从该范围的全体开始查看。 */
    fun chooseGroup(id: Long?) {
        ancestors.clear()
        apply(query.copy(group = id, brand = null))
    }

    /** 进入有子组的分支，或直接查看叶节点的种类分布。 */
    fun openBranch(id: Long) {
        val hasChildren = directory.any { it.parentId == id }
        ancestors.addLast(query)
        apply(query.copy(group = id, dimension = if (hasChildren) StatisticsDimension.GROUP else StatisticsDimension.CATEGORY))
    }

    /** 进入该品牌的分类，返回时可恢复品牌总览。 */
    fun openBrand(id: Long) {
        ancestors.addLast(query)
        apply(query.copy(brand = id))
    }

    /** 返回前一层统计或衣柜。 */
    fun back() {
        val previous = ancestors.removeLastOrNull()
        if (previous == null) go(Screen.HOME) else apply(previous)
    }

    /** 读取当前查询并替换响应。过期请求不覆盖后续选择。 */
    fun load() {
        request?.cancel()
        val version = ++generation
        val current = query
        loading = true
        problem = ""
        request = scope.launch {
            try {
                val result = backend.statistics(current)
                if (generation != version) return@launch
                report = result
                directory = result.groups
                selected = selected?.let { chosen ->
                    result.buckets.firstOrNull { it.label == chosen.label && it.target == chosen.target }
                        ?: chosen.copy(items = emptyList())
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: WardrobeError) {
                report = null
                problem = failure.message.orEmpty()
            } catch (_: Exception) {
                report = null
                problem = "统计读取失败。"
            } finally {
                if (generation == version) loading = false
            }
        }
    }

    /** 打开已读取图例中的衣物，先显示一页。 */
    fun openDetails(bucket: StatisticsBucket) {
        selected = bucket
        order = StatisticsOrder.NAME
        detailLimit = 30
        detailOffset = 0f
        go(Screen.STATISTICS_ITEMS)
    }

    /** 更新明细排序，回到新顺序的首屏。 */
    fun orderBy(value: StatisticsOrder) {
        order = value
        detailLimit = 30
    }

    /** 继续展示明细，无需重复查询。 */
    fun more() { detailLimit += 30 }

    /** 从同一次快照中按选择的规则排序。未知单次成本放在末尾。 */
    fun details(): List<StatisticsItem> {
        val map = report?.items.orEmpty()
        val items = selected?.items.orEmpty().mapNotNull(map::get)
        return when (order) {
            StatisticsOrder.NAME -> items.sortedWith(compareBy<StatisticsItem> { it.name }.thenBy { it.id })
            StatisticsOrder.WEAR -> items.sortedWith(compareBy<StatisticsItem> { it.wear }.thenBy { it.id })
            StatisticsOrder.COST -> items.sortedWith(
                compareByDescending<StatisticsItem> { costPerWear(it.price.total, it.wear) }.thenBy { it.id }
            )
        }
    }

    /** 选择范围按钮保留完整分组路径。 */
    fun scopeLabel() = directory.firstOrNull { it.id == query.group }?.pathLabel ?: if (query.group == null) "全衣柜" else "所选分组"

    /** 提交新查询，切换到图表首屏。 */
    private fun apply(next: StatisticsQuery) {
        query = next
        selected = null
        chartOffset = 0f
        report = null
        go(Screen.STATISTICS)
        load()
    }
}
