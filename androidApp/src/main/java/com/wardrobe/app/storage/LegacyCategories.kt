package com.wardrobe.app.storage

import com.wardrobe.shared.catalog.normalizedName

/** 保留旧具体种类和所有实际引用的 ID，按旧父级处理同名项。 */
internal fun flattenLegacyCategories(rows: List<CategoryRow>, used: Set<Long>): List<CategoryRow> {
    val byId = rows.associateBy { it.id }
    require(byId.size == rows.size && rows.all { it.id > 0 && it.name.isNotBlank() })
    require(rows.all { it.parentId == null || byId[it.parentId]?.let { parent -> parent.parentId == null } == true })
    require(used.all(byId::containsKey))
    val retained = rows.filter { it.parentId != null || it.id in used }.sortedBy { it.id }
    val counts = retained.groupingBy { normalizedName(it.name) }.eachCount()
    val reserved = counts.filterValues { it == 1 }.keys.toMutableSet()
    return retained.map { row ->
        val base = row.name.trim()
        if (counts[normalizedName(base)] == 1) {
            row.copy(parentId = null, name = base, nameKey = normalizedName(base))
        } else {
            val parent = byId[row.parentId]?.name ?: "原种类"
            val label = "$base（$parent）"
            var name = label
            var index = 2
            while (!reserved.add(normalizedName(name))) name = "$label $index".also { index++ }
            row.copy(parentId = null, name = name, nameKey = normalizedName(name))
        }
    }
}
