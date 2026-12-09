package com.wardrobe.shared.catalog

/** 日期窗口内、包含起点的一次已穿记录，键包含已删除的历史成员。 */
data class SuggestionWear(val day: String, val keys: Set<Long>)

/** 安排衣物时的位置，枚举顺序也是同分的稳定比较顺序。 */
internal enum class OutfitPosition(val label: String) {
    TOP("上装"), BOTTOM("下装"), ONE_PIECE("连体"), OUTER("外套"), SHOES("鞋履"), ACCESSORY("配饰"),
}

/** 一件仍在衣柜中的衣物及其在当前轮选定的位置。 */
internal data class SuggestionPiece(val garment: Garment, val position: OutfitPosition)

/** 同一推荐中的成员，按位置顺序呈现。 */
internal data class SuggestedLook(val pieces: List<SuggestionPiece>) {
    /** 精确对照单条实际穿着记录使用的完整档案键。 */
    val ids = pieces.mapTo(mutableSetOf()) { it.garment.id }

    /** 判断是否具备主体、有效位置和至少两件不同的衣物。 */
    fun complete(): Boolean {
        val positions = pieces.mapTo(mutableSetOf()) { it.position }
        return pieces.size >= 2 && positions.size == pieces.size && ids.size == pieces.size &&
            if (OutfitPosition.ONE_PIECE in positions) OutfitPosition.TOP !in positions && OutfitPosition.BOTTOM !in positions
            else OutfitPosition.TOP in positions && OutfitPosition.BOTTOM in positions
    }
}

/** 完整方案的来源类别和真实的数据依据。 */
internal data class OutfitRecommendation(val look: SuggestedLook, val label: String, val reason: String)

/** 按与现有衣柜建议互通的种类名称选位置，多义和自定义种类留待用户确认。 */
internal fun defaultOutfitPosition(category: String?): OutfitPosition? = when (category?.trim()) {
    "衬衣", "T 恤", "背心", "针织衫", "卫衣", "长袖打底衫" -> OutfitPosition.TOP
    "短裤", "牛仔裤", "西装裤", "运动裤", "阔腿裤", "打底裤", "短裙", "及膝裙", "长裙", "百褶裙", "牛仔裙" -> OutfitPosition.BOTTOM
    "连衣裙", "洛丽塔", "连体裤", "礼服" -> OutfitPosition.ONE_PIECE
    "西装外套", "夹克", "牛仔外套", "风衣", "大衣", "羽绒服" -> OutfitPosition.OUTER
    "运动鞋", "跑鞋", "帆布鞋", "板鞋", "皮鞋", "高跟鞋", "凉鞋", "短靴", "长靴" -> OutfitPosition.SHOES
    "帽子", "棒球帽", "贝雷帽", "渔夫帽", "针织帽", "礼帽", "围巾", "披肩", "手套", "腰带", "袜子", "包袋", "发饰" -> OutfitPosition.ACCESSORY
    else -> null
}

/** 使用同一个起点与衣柜快照计算推荐，历史窗口由 [today] 及本地自然日确定。 */
internal class OutfitSuggestions(
    private val anchor: SuggestionPiece,
    pieces: List<SuggestionPiece>,
    history: List<SuggestionWear>,
    today: String,
) {
    private val start = stepWearDay(today, -179)
    private val records = history.filter { it.day in start..today && anchor.garment.id in it.keys }
    private val daysBySet = records.groupBy({ it.keys }, { it.day }).mapValues { it.value.toSet() }
    private val wornDays = records.flatMap { record -> record.keys.map { it to record.day } }
        .groupBy({ it.first }, { it.second }).mapValues { it.value.toSet().size }
    private val byId = pieces.associateBy { it.garment.id }
    private val neutral = setOf(ClothingColor.BLACK, ClothingColor.WHITE, ClothingColor.GRAY, ClothingColor.BEIGE)
    private val points = pieces.associate { it.garment.id to pairScore(it.garment) }
    private val byPosition = pieces.groupBy { it.position }.mapValues { (_, items) ->
        items.sortedWith(compareByDescending<SuggestionPiece> { points.getValue(it.garment.id) }.thenBy { it.garment.id })
    }
    private val historyLooks = daysBySet.keys.mapNotNull { keys ->
        keys.mapNotNull(byId::get).takeIf { it.size == keys.size }?.let(::ordered)?.takeIf(SuggestedLook::complete)
    }

    /** 返回候选与起点的分数。空颜色、空风格和空星级分值为零。 */
    fun pairScore(candidate: Garment): Int {
        val subject = anchor.garment
        val count = wornDays[candidate.id].orZero().coerceAtMost(3)
        val style = if (sameStyle(subject, candidate)) 4 else 0
        return count * 4 + style + colorPoints(subject, candidate) + if ((candidate.rating ?: 0) >= 4) 1 else 0
    }

    /** 返回最多三套按实穿、新搭法、少穿款与补位排列的推荐，始终包含 [locked]。 */
    fun recommend(locked: List<SuggestionPiece>): List<OutfitRecommendation> {
        val fixed = locked.associateBy { it.position } + (anchor.position to anchor)
        val used = historyLooks.filter { look -> fixed.values.all { it in look.pieces } }
        val pools = candidatePools(fixed)
        val chosen = mutableListOf<OutfitRecommendation>()
        val seen = mutableSetOf<SuggestedLook>()

        fun add(look: SuggestedLook?, label: String, reason: (SuggestedLook) -> String = ::explain) {
            if (look != null && seen.add(look)) chosen += OutfitRecommendation(look, label, reason(look))
        }

        val newest = used.minWithOrNull { a, b ->
            daysBySet.getValue(b.ids).max().compareTo(daysBySet.getValue(a.ids).max()).takeIf { it != 0 } ?: compare(a, b)
        }
        add(newest, "穿过的搭配") { "这套搭配在近 180 天内穿过 ${daysBySet.getValue(it.ids).size} 天。" }
        add(best(pools) { it.ids !in daysBySet && it !in seen }, "试试新搭法")
        val lockedIds = fixed.values.mapTo(mutableSetOf()) { it.garment.id }
        val rare = (0L..2L).firstNotNullOfOrNull { count ->
            val constrained = pools.flatMap { pool ->
                pool.indices.mapNotNull { index ->
                    val items = pool[index].filter { it.garment.id !in lockedIds && it.garment.wearCount == count }
                    if (items.isEmpty()) null else pool.mapIndexed { i, slot -> if (i == index) items else slot }
                }
            }
            (listOfNotNull(best(constrained) { it !in seen }) + used.filter { look ->
                look !in seen && look.pieces.any { it.garment.id !in lockedIds && it.garment.wearCount == count }
            }).minWithOrNull(::compare)
        }
        add(rare, "带上少穿款") { look ->
            val item = look.pieces.filter { it.garment.id !in lockedIds }.minBy { it.garment.wearCount }.garment
            "${item.name}累计穿着 ${item.wearCount} 次。"
        }
        while (chosen.size < 3) {
            val next = (listOfNotNull(best(pools) { it !in seen }) + used.filter { it !in seen }).minWithOrNull(::compare)
            if (next == null) break
            add(next, "另一个搭配")
        }
        return chosen
    }

    /** 根据同一评分列出选定位置的候选。其余成员原样参加成套约束。 */
    fun replacements(look: SuggestedLook, position: OutfitPosition, keyword: String): List<SuggestionPiece> {
        val terms = keyword.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        return byPosition[position].orEmpty().filter { candidate ->
            candidate.garment.id !in look.ids && terms.all {
                candidate.garment.name.contains(it, ignoreCase = true)
            } && ordered(look.pieces.filterNot { it.position == position } + candidate).complete()
        }
    }

    /** 只引用当前搭配确实存在的历史、风格、颜色或评分。 */
    fun explain(look: SuggestedLook): String {
        val other = look.pieces.map { it.garment }.filterNot { it.id == anchor.garment.id }
            .maxByOrNull { points.getValue(it.id) } ?: return "按衣物位置搭配。"
        val days = wornDays[other.id].orZero().coerceAtMost(3)
        val color = colorPoints(anchor.garment, other)
        return when {
            days > 0 -> "${other.name}与起点在近 180 天共穿 ${days}${if (wornDays[other.id].orZero() > 3) "+" else ""} 天。"
            sameStyle(anchor.garment, other) -> "${other.name}与起点都标了「${other.mainStyle}」。"
            color == 3 -> "${other.name}和起点有相同的颜色。"
            color == 2 -> "${other.name}和起点可以用中性色搭配。"
            (other.rating ?: 0) >= 4 -> "${other.name}的喜爱程度为 ${other.rating} 星。"
            else -> "按衣物位置搭配。"
        }
    }

    /** 为固定位置生成两种主体的可用候选序列。鞋履可省略，外套与配饰由固定成员带入。 */
    private fun candidatePools(fixed: Map<OutfitPosition, SuggestionPiece>): List<List<List<SuggestionPiece>>> =
        listOf(setOf(OutfitPosition.TOP, OutfitPosition.BOTTOM), setOf(OutfitPosition.ONE_PIECE)).mapNotNull { body ->
            val conflicting = fixed.keys.any { it in bodyPositions && it !in body }
            if (conflicting) return@mapNotNull null
            val positions = (body + fixed.keys + listOfNotNull(OutfitPosition.SHOES.takeIf {
                byPosition[it].orEmpty().isNotEmpty()
            })).sorted()
            val pool = positions.map { position -> fixed[position]?.let(::listOf) ?: byPosition[position].orEmpty() }
            pool.takeIf { pool.size >= 2 && pool.none { it.isEmpty() } }
        }

    /** 在所有候选模板里取最优的有效组合。 */
    private fun best(pools: List<List<List<SuggestionPiece>>>, accept: (SuggestedLook) -> Boolean): SuggestedLook? =
        pools.mapNotNull { firstAllowed(it, accept) }.minWithOrNull(::compare)

    /** 按有序位置的相邻索引探索，跳过被前一类别取走的方案，无需枚举整个衣柜笛卡尔积。 */
    private fun firstAllowed(pool: List<List<SuggestionPiece>>, accept: (SuggestedLook) -> Boolean): SuggestedLook? {
        val frontier = mutableMapOf<List<Int>, SuggestedLook>()
        val visited = mutableSetOf<List<Int>>()
        fun enqueue(indices: List<Int>) {
            if (visited.add(indices)) frontier[indices] = ordered(indices.mapIndexed { slot, index -> pool[slot][index] })
        }
        enqueue(List(pool.size) { 0 })
        while (frontier.isNotEmpty()) {
            val next = frontier.entries.minWith { a, b -> compare(a.value, b.value) }
            val indices = next.key
            val look = next.value
            if (look.complete() && accept(look)) return look
            frontier.remove(indices)
            indices.forEachIndexed { slot, value ->
                if (value + 1 < pool[slot].size) enqueue(indices.mapIndexed { i, index -> if (i == slot) index + 1 else index })
            }
        }
        return null
    }

    /** 按平均分降序与位置 ID 升序比较，不舍入平均分。 */
    private fun compare(a: SuggestedLook, b: SuggestedLook): Int {
        fun total(look: SuggestedLook) = look.pieces.filterNot { it.garment.id == anchor.garment.id }.sumOf { points.getValue(it.garment.id) }
        val scores = (total(b) * (a.pieces.size - 1)).compareTo(total(a) * (b.pieces.size - 1))
        if (scores != 0) return scores
        for (position in OutfitPosition.entries) {
            val first = a.pieces.firstOrNull { it.position == position }?.garment?.id
            val second = b.pieces.firstOrNull { it.position == position }?.garment?.id
            if (first == second) continue
            return if (first == null) 1 else if (second == null) -1 else first.compareTo(second)
        }
        return 0
    }

    /** 颜色信号只计算一次，同色优先于中性色。 */
    private fun colorPoints(a: Garment, b: Garment): Int {
        val first = a.colors.map { it.color }
        val second = b.colors.map { it.color }
        return when {
            first.isEmpty() || second.isEmpty() -> 0
            first.any { it in second } -> 3
            (first + second).any { it in neutral } -> 2
            else -> 0
        }
    }

    /** 空风格不给分，比较时去除首尾空白并忽略英文字母大小写。 */
    private fun sameStyle(a: Garment, b: Garment): Boolean = a.mainStyle?.trim()?.takeIf { it.isNotEmpty() }
        ?.equals(b.mainStyle?.trim(), ignoreCase = true) == true

    /** 用统一位置顺序构建可去重的方案。 */
    private fun ordered(items: List<SuggestionPiece>) = SuggestedLook(items.sortedBy { it.position })

    /** 缺少合穿历史等价于零个日期。 */
    private fun Int?.orZero() = this ?: 0

    private companion object {
        /** 两种互斥穿法共同使用的主体位置。 */
        val bodyPositions = setOf(OutfitPosition.TOP, OutfitPosition.BOTTOM, OutfitPosition.ONE_PIECE)
    }
}
