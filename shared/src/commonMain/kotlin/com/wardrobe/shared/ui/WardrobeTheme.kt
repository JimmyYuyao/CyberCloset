package com.wardrobe.shared.ui

internal enum class WardrobeTheme(
    val id: String, val title: String, val background: Long, val card: Long, val text: Long,
    val muted: Long, val accent: Long, val edge: Long, val radius: Float, val description: String,
) {
    SIMPLE("simple", "简洁", 0xFFF6F7F9, 0xFFFFFFFF, 0xFF18212C, 0xFF4A5565, 0xFF274659, 0xFFD8DDE3, 12f, "冷灰底色 · 细线分隔"),
    CUTE("cute", "可爱", 0xFFFFF2F6, 0xFFFFFBFC, 0xFF432337, 0xFF71445E, 0xFFA63066, 0xFFECC0D3, 22f, "柔粉底色 · 圆润卡片"),
    EUROPE("europe", "华丽欧式", 0xFFFBF4E5, 0xFFFFFAF0, 0xFF382617, 0xFF664E34, 0xFF754220, 0xFFB89459, 8f, "暖奶油底色 · 金棕边框"),
    ANIME("anime", "动漫", 0xFFF0F4FF, 0xFFFFFFFF, 0xFF19234C, 0xFF43517A, 0xFF394EAA, 0xFF5268C3, 14f, "蓝白底色 · 漫画轮廓"),
    GOTHIC("gothic", "哥特", 0xFF17131C, 0xFF241D2B, 0xFFF4ECF7, 0xFFCBB9D1, 0xFF71305E, 0xFF785B80, 6f, "暗紫底色 · 深色边框"),
}
