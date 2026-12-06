package com.wardrobe.app.storage

import com.ibm.icu.text.Transliterator

internal val presetBrands = listOf(
    Triple("优衣库", "UNIQLO", listOf("AIRism", "HEATTECH")),
    Triple("耐克", "Nike", listOf("Air Max")),
    Triple("阿迪达斯", "adidas", emptyList()),
    Triple("李宁", "Li-Ning", emptyList()),
    Triple("安踏", "ANTA", emptyList()),
    Triple("无印良品", "MUJI", emptyList()),
)

private val pinyin by lazy { Transliterator.getInstance("Han-Latin; Latin-ASCII") }

/** 得到无音调的排序键及首字母，允许用户提供分音节拼音。 */
internal fun brandSpelling(name: String, override: String): Pair<String, String> {
    val latin = override.trim().ifEmpty { synchronized(pinyin) { pinyin.transliterate(name) } }
    val tokens = latin.lowercase().split(Regex("[^a-z0-9]+")).filter(String::isNotEmpty)
    val full = tokens.joinToString("").ifBlank { name.lowercase() }
    return full to tokens.joinToString("") { it.first().toString() }
}
