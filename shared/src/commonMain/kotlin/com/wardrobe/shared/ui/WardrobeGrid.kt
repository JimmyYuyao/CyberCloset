package com.wardrobe.shared.ui

/** 依据可用宽度与系统字号计算衣柜网格，用户偏好独立于临时列数。 */
internal object WardrobeGrid {
    /** 每个页面边缘预留的宽度，单位为 DP。 */
    const val PAGE_INSET = 16f

    /** 相邻照片卡片之间的距离，单位为 DP。 */
    const val GUTTER = 8f

    /** 旧版本或无效设置使用常规屏幕的三列。 */
    const val DEFAULT_COLUMNS = 3

    /** 将宿主提供的值限定为两列或三列。 */
    fun preference(value: Int) = if (value == 2) 2 else DEFAULT_COLUMNS

    /** 采用可读的实际列数，同时保留原偏好。 */
    fun columns(width: Float, fontScale: Float, preferred: Int): Int = when {
        width < 320f || fontScale >= 1.6f -> 1
        width < 360f || fontScale >= 1.3f -> 2
        else -> preference(preferred)
    }

    /** 将扣除页面边距与列间距后的宽度等分给卡片，单位为 DP。 */
    fun cardWidth(width: Float, columns: Int): Float =
        ((width - PAGE_INSET * 2 - GUTTER * (columns - 1)) / columns).coerceAtLeast(0f)
}
