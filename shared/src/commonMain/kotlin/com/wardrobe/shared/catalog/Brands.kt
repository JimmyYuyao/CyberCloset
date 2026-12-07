package com.wardrobe.shared.catalog

/** 一条品牌或其下的系列，根品牌的 [parentId] 为空。 */
data class BrandEntry(
    val id: Long, val parentId: Long?, val name: String,
    val alias: String, val pronunciation: String, val initials: String, val uses: Int = 0, val spelling: String = "",
) {
    /** 用于排序的全拼或拉丁字母名称，统一转成小写。 */
    val sortKey: String get() = pronunciation.ifBlank { name }.lowercase()

    /** 用于 A–Z 分组的首字母，数字、符号和无拼音条目归入井号。 */
    val letter: String get() = if (name.firstOrNull()?.isLetter() == true) {
        sortKey.firstOrNull()?.uppercaseChar()?.takeIf { it in 'A'..'Z' }?.toString() ?: "#"
    } else "#"
}

/** 在名称、别名、全拼及首字母中匹配，并按固定键排序。 */
fun matchingBrands(entries: List<BrandEntry>, query: String): List<BrandEntry> {
    val tokens = keywords(query)
    return entries.filter { item ->
        val fields = listOf(item.name, item.alias, item.pronunciation, item.initials).map(::normalizedName)
        tokens.all { token -> fields.any { token in it } }
    }.sortedWith(compareBy<BrandEntry> { it.letter == "#" }.thenBy { it.sortKey }.thenBy { it.name }.thenBy { it.id })
}

/** 品牌搜索结果、命中的所属分类及完整分类件数。 */
internal data class BrandGroup(
    val brand: BrandEntry,
    val matchedSeries: List<BrandEntry>,
    val seriesCount: Int,
)

/** 返回名称或分类命中的品牌，匹配的分类始终位于原品牌下。 */
internal fun matchingBrandGroups(entries: List<BrandEntry>, query: String): List<BrandGroup> {
    val sorted = matchingBrands(entries, "")
    val matched = matchingBrands(entries, query).mapTo(mutableSetOf()) { it.id }
    val byBrand = sorted.groupBy { it.parentId }
    return byBrand[null].orEmpty().mapNotNull { brand ->
        val children = byBrand[brand.id].orEmpty()
        val matching = children.filter { query.isNotBlank() && it.id in matched }
        if (brand.id in matched || matching.isNotEmpty()) {
            BrandGroup(brand, matching, children.size)
        } else null
    }
}

/** 只为显式查询标记匹配的品牌分类，空查询不需要匹配提示。 */
internal fun matchingBrandSeries(series: List<BrandEntry>, query: String): List<BrandEntry> =
    if (query.isBlank()) emptyList() else matchingBrands(series, query)

/** 计算四舍五入到分的单次成本。总价未知或还未穿着时返回空。 */
fun costPerWear(total: Long?, count: Long): Long? {
    if (total == null || count <= 0) return null
    val whole = total / count
    val roundUp = total % count >= count / 2 + count % 2
    return whole + if (roundUp) 1 else 0
}

/** 将单次成本或暂不可计算的原因转换成详情文案。 */
fun wearCostLabel(total: Long?, count: Long): String =
    costPerWear(total, count)?.let { "${moneyLabel(it)}/次" } ?: when {
        total == null && count <= 0 -> "总价未知 · 尚未穿着"
        total == null -> "总价未知"
        else -> "尚未穿着"
    }
