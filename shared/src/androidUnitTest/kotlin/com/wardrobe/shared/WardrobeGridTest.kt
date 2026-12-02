package com.wardrobe.shared

import com.wardrobe.shared.ui.WardrobeGrid
import kotlin.test.Test
import kotlin.test.assertEquals

/** 验证常规、窄屏和无障碍场景的网格列数。 */
class WardrobeGridTest {
    /** 默认三列、用户切换两列和无效偏好的回退均可预测。 */
    @Test
    fun usesPreferredColumnsAtPhoneWidths() {
        assertEquals(3, WardrobeGrid.columns(360f, 1f, WardrobeGrid.DEFAULT_COLUMNS))
        assertEquals(2, WardrobeGrid.columns(390f, 1f, 2))
        assertEquals(3, WardrobeGrid.columns(450f, 1f, 0))
        assertEquals(104f, WardrobeGrid.cardWidth(360f, 3), 0.01f)
        assertEquals(134f, WardrobeGrid.cardWidth(450f, 3), 0.01f)
    }

    /** 临时减列不会影响视口与字号恢复后的用户选择。 */
    @Test
    fun reducesColumnsForWidthAndFontScale() {
        val preferred = 3
        assertEquals(2, WardrobeGrid.columns(359f, 1f, preferred))
        assertEquals(1, WardrobeGrid.columns(315f, 1f, preferred))
        assertEquals(2, WardrobeGrid.columns(450f, 1.3f, preferred))
        assertEquals(1, WardrobeGrid.columns(450f, 1.6f, preferred))
        assertEquals(3, WardrobeGrid.columns(450f, 1f, preferred))
    }
}
