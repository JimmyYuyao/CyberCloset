package com.wardrobe.shared.ui

/** 五套外观共用语义与既有标识，各有标题、纹样、字形及组件边缘。 */
internal enum class WardrobeTheme(
    val id: String, val title: String, val background: Long, val card: Long, val text: Long,
    val muted: Long, val accent: Long, val edge: Long, val radius: Float, val description: String,
    private val headingFont: String, val titleSize: Float, val titleTracking: Float = 0f,
    private val latinFont: String? = null, val numberFont: String = "sans-serif",
) {
    SIMPLE(
        "simple", "简洁", 0xFFF4F0E6, 0xFFFBF8F0, 0xFF25231E, 0xFF635A4D, 0xFF3E5039, 0xFFCFC5B3,
        4f, "暖纸、宋体与细排线", "wardrobe-serif", 30f, numberFont = "monospace",
    ),
    CUTE(
        "cute", "可爱", 0xFFF8E2E7, 0xFFFFF7FA, 0xFF3E2933, 0xFF694657, 0xFF963D58, 0xFFA96C89,
        18f, "手写标题、贴纸和缝边", "wardrobe-playful", 33f, titleTracking = 0.3f,
    ),
    EUROPE(
        "europe", "华丽欧式", 0xFFF6E8CF, 0xFFFFF4DE, 0xFF372617, 0xFF644B32, 0xFF69451E, 0xFF9E763C,
        7f, "卷草纹、宋体与双线铭牌", "wardrobe-ornate", 32f, 1.1f,
        latinFont = "wardrobe-cormorant", numberFont = "wardrobe-cormorant",
    ),
    ANIME(
        "anime", "动漫", 0xFFE6EFF8, 0xFFF8FBFF, 0xFF162138, 0xFF42536D, 0xFF234D87, 0xFF53637D,
        0f, "粗黑标题、网点与分镜框", "wardrobe-display", 34f,
        latinFont = "wardrobe-barlow", numberFont = "wardrobe-barlow",
    ),
    GOTHIC(
        "gothic", "哥特", 0xFF19151E, 0xFF27202B, 0xFFF5EDF4, 0xFFD1C0D3, 0xFF703952, 0xFF9B7F9F,
        3f, "蕾丝、暗紫与尖拱照片框", "wardrobe-ornate", 32f, 0.7f,
        latinFont = "wardrobe-gothic",
    ),
    ;

    /** 主题页眉的内置图案地址。 */
    val ornament get() = "wardrobe://trim-$id"

    /** 拉丁标题可用各自的展示字体，中文和混排标题使用中文展示字族。 */
    fun titleFont(value: String): String = if (latinFont != null && value.all { it.code < 0x3000 }) latinFont else headingFont
}
