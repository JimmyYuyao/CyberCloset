package com.wardrobe.shared.ui

/** 五套外观共用颜色语义与既有持久化标识。 */
internal enum class WardrobeTheme(
    val id: String, val title: String, val background: Long, val card: Long, val text: Long,
    val muted: Long, val accent: Long, val edge: Long, val radius: Float, val description: String,
) {
    SIMPLE("simple", "简洁", 0xFFF7F4EE, 0xFFFFFCF7, 0xFF24251F, 0xFF5B5D52, 0xFF344634, 0xFFDCD8CC, 14f, "暖白与深橄榄"),
    CUTE("cute", "可爱", 0xFFFFF1F5, 0xFFFFF9FB, 0xFF35232B, 0xFF6A4958, 0xFF8B365A, 0xFFECC0D3, 22f, "草莓色与圆润卡片"),
    EUROPE("europe", "华丽欧式", 0xFFF5EEDF, 0xFFFFFAEF, 0xFF33251E, 0xFF66523E, 0xFF654722, 0xFFB89459, 8f, "羊皮纸色与金棕细线"),
    ANIME("anime", "动漫", 0xFFEEF2FC, 0xFFFDFEFF, 0xFF1F2544, 0xFF475373, 0xFF364987, 0xFF798BC3, 14f, "钴蓝描边与漫画轮廓"),
    GOTHIC("gothic", "哥特", 0xFF19161C, 0xFF25212B, 0xFFF5EDF3, 0xFFD3C3D2, 0xFF713C59, 0xFF785B80, 6f, "暗紫与酒红"),
}
