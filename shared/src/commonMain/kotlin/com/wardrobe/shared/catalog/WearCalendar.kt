package com.wardrobe.shared.catalog

/** 保存日期和状态的来源类型。套装消失后仍可识别原来的来源。 */
enum class WearSource { MANUAL, GARMENT, OUTFIT }

/** 已确认记录才进入穿着次数。 */
enum class WearStatus { PLANNED, WORN }

/** 日历卡片中确认时的衣物名称，以及仍可打开的当前档案。 */
data class WearItem(val key: Long, val garmentId: Long?, val name: String, val cover: GarmentPhoto?)

/** 选中日的一个完整来源，版本号用于条件更新。 */
data class WearEntry(
    val id: String, val day: String, val status: WearStatus, val source: WearSource,
    val outfitId: Long?, val title: String, val revision: Long, val items: List<WearItem>,
)

/** 保存草稿。新建沿用同一个 ID 重试，修改带原版本号。
 *  衣物用快照键表达，草稿可保留已不存在的历史项。
 */
data class WearDraft(
    val id: String, val day: String, val status: WearStatus, val keys: List<Long>,
    val source: WearSource = WearSource.MANUAL, val outfitId: Long? = null, val revision: Long? = null,
    val fromUndated: Set<Long> = emptySet(),
)

/** 月历的日期标记和选中日记录。 */
data class WearCalendarPage(val marks: Map<String, Set<WearStatus>>, val entries: List<WearEntry>)

/** 单件衣物的无日期累计和按日期倒序排列的去重历史。 */
data class WearHistory(val undated: Long, val dates: List<String>)

/** 直接包含衣物的套装及其完整目录路径。 */
data class OutfitMatch(val id: Long, val name: String, val path: String)

/** 当前历史页的排序位置，日期、创建时间和 ID 都按倒序比较。 */
data class WornCursor(val day: String, val createdAt: Long, val id: String)

/** 已穿结果行。成员照片在打开详情时加载。 */
data class WornMatch(val position: WornCursor, val title: String)

/** 一件衣物在保存前的净次数变动、旧次数转出是否可用及当前日是否已计。 */
data class WearEffect(val delta: Int, val allowsUndated: Boolean, val alreadyDated: Boolean)

/** 本次保存返回的版本与原计划。撤销仅能应用于返回的版本。 */
data class WearReceipt(val saved: WearEntry, val originalPlan: WearEntry?)

/** 判断是否为 ISO 格式的真实本地自然日，包含闰年的校验。 */
fun validWearDay(day: String): Boolean {
    if (day.length != 10 || day[4] != '-' || day[7] != '-' ||
        day.indices.any { it != 4 && it != 7 && day[it] !in '0'..'9' }) return false
    val year = day.take(4).toInt()
    val month = day.substring(5, 7).toInt()
    return year in 1..9999 && month in 1..12 && day.takeLast(2).toInt() in 1..wearMonthLength(year, month)
}

/** 日期按公历计算，月份使用 1 至 12。 */
internal fun wearMonthLength(year: Int, month: Int): Int = when (month) {
    2 -> if (year % 4 == 0 && (year % 100 != 0 || year % 400 == 0)) 29 else 28
    4, 6, 9, 11 -> 30
    else -> 31
}

/** 将公历年月日格式化成可按字典序排序的字符串。 */
internal fun wearDay(year: Int, month: Int, day: Int): String =
    "${year.toString().padStart(4, '0')}-${month.toString().padStart(2, '0')}-${day.toString().padStart(2, '0')}"

/** 在公历范围内移动月份并回到新月份的第一天。 */
internal fun moveWearMonth(day: String, offset: Int): String {
    val index = (day.take(4).toInt() * 12 + day.substring(5, 7).toInt() - 1 + offset).coerceIn(12, 119999)
    return wearDay(index / 12, index % 12 + 1, 1)
}

/** 在月底及闰年按顺序移动日期，越出支持范围时保留边界日期。 */
internal fun stepWearDay(day: String, offset: Int): String {
    var value = day
    repeat(kotlin.math.abs(offset)) {
        val year = value.take(4).toInt()
        val month = value.substring(5, 7).toInt()
        val date = value.takeLast(2).toInt()
        val last = wearMonthLength(year, month)
        value = when {
            offset > 0 && date < last -> wearDay(year, month, date + 1)
            offset > 0 -> moveWearMonth(value, 1).takeIf { it.take(7) != value.take(7) } ?: value
            date > 1 -> wearDay(year, month, date - 1)
            else -> {
                val before = moveWearMonth(value, -1)
                if (before.take(7) == value.take(7)) value else wearDay(before.take(4).toInt(),
                    before.substring(5, 7).toInt(), wearMonthLength(before.take(4).toInt(), before.substring(5, 7).toInt()))
            }
        }
    }
    return value
}

/** 返回当月各行的日期，星期一为第一列，空白格使用空字符串。 */
internal fun wearMonthRows(day: String): List<List<String>> {
    val year = day.take(4).toInt()
    val month = day.substring(5, 7).toInt()
    val elapsed = year - 1
    val beforeMonth = (1 until month).sumOf { wearMonthLength(year, it) }
    val prefix = (elapsed * 365 + elapsed / 4 - elapsed / 100 + elapsed / 400 + beforeMonth) % 7
    val days = List(prefix) { "" } + (1..wearMonthLength(year, month)).map { wearDay(year, month, it) }
    return (days + List((7 - days.size % 7) % 7) { "" }).chunked(7)
}
