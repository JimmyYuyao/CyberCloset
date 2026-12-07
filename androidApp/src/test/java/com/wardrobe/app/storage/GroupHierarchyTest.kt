package com.wardrobe.app.storage

import com.wardrobe.shared.catalog.WardrobeError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 验证恢复和移动共用的树校验规则。 */
class GroupHierarchyTest {
    /** 旧根、中文及数字子组按完整路径确定顺序。 */
    @Test
    fun pathRanksStayStableAcrossGroupNames() {
        val tree = GroupHierarchy(listOf(
            GroupRow(5, "夏季 10", "夏季 10", "COLLECTION", 1),
            GroupRow(3, "夏季 2", "夏季 2", "COLLECTION", 1),
            GroupRow(1, "通勤", "通勤", "COLLECTION"),
        ))
        assertEquals(0, tree.pathRanks()[1])
        assertEquals(1, tree.pathRanks()[3])
        assertEquals(2, tree.pathRanks()[5])
        assertEquals(listOf(1L, 5L), tree.path(5).map { it.id })
        assertEquals(2, tree.height(1))
    }

    /** 缺失父组、循环、套装父组以及第五层必须失败。 */
    @Test
    fun rejectsInvalidPathsAndDestinations() {
        val tree = GroupHierarchy((1L..4L).map { id ->
            GroupRow(id, "组 $id", "组 $id", "COLLECTION", (id - 1).takeIf { it > 0 })
        } + GroupRow(5, "套装", "套装", "OUTFIT"))
        assertTrue(runCatching { tree.requirePlacement(null, 4) }.exceptionOrNull() is WardrobeError)
        assertTrue(runCatching { tree.requirePlacement(null, 5) }.exceptionOrNull() is WardrobeError)
        assertTrue(runCatching { tree.requirePlacement(1, 4) }.exceptionOrNull() is WardrobeError)
        val bad = GroupHierarchy(listOf(
            GroupRow(6, "循环", "循环", "COLLECTION", 6),
            GroupRow(7, "悬空", "悬空", "COLLECTION", 8),
        ))
        for (id in listOf(6L, 7L)) {
            assertTrue(runCatching { bad.path(id) }.exceptionOrNull() is WardrobeError)
        }
    }
}
