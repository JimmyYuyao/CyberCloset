package com.wardrobe.app.storage

import com.ibm.icu.text.Transliterator

internal val presetBrands = listOf(
    "优衣库" to "UNIQLO",
    "耐克" to "Nike",
    "阿迪达斯" to "adidas",
    "李宁" to "Li-Ning",
    "安踏" to "ANTA",
    "无印良品" to "MUJI",
)

private val pinyin by lazy { Transliterator.getInstance("Han-Latin; Latin-ASCII") }

/** 得到无音调的排序键及首字母，允许用户提供分音节拼音。 */
internal fun brandSpelling(name: String, override: String): Pair<String, String> {
    val latin = override.trim().ifEmpty { synchronized(pinyin) { pinyin.transliterate(name) } }
    val tokens = latin.lowercase().split(Regex("[^a-z0-9]+")).filter(String::isNotEmpty)
    val full = tokens.joinToString("").ifBlank { name.lowercase() }
    return full to tokens.joinToString("") { it.first().toString() }
}
