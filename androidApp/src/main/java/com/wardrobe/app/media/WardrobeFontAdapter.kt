package com.wardrobe.app.media

import android.content.Context
import android.graphics.Typeface
import com.tencent.kuikly.core.render.android.adapter.IKRFontAdapter
import java.util.concurrent.ConcurrentHashMap

/** 将共享主题的字体名映射到本地字体，并让 Kuikly 取得同步度量结果。 */
internal class WardrobeFontAdapter(context: Context) : IKRFontAdapter {
    private val assets = context.applicationContext.assets
    private val files = mapOf(
        "wardrobe-serif" to "serif-medium.ttf",
        "wardrobe-ornate" to "serif-heavy.ttf",
        "wardrobe-display" to "sans-heavy.ttf",
        "wardrobe-playful" to "playful.ttf",
        "wardrobe-cormorant" to "cormorant.ttf",
        "wardrobe-barlow" to "barlow.ttf",
        "wardrobe-gothic" to "gothic.ttf",
    )
    private val cache = ConcurrentHashMap<String, Typeface>()

    /** 同步返回缓存或本地字体，读取失败时交付可用的系统字族。 */
    override fun getTypeface(fontFamily: String, result: (Typeface?) -> Unit) {
        result(cache.getOrPut(fontFamily) {
            files[fontFamily]?.let { file ->
                runCatching { Typeface.createFromAsset(assets, "typography/$file") }.getOrNull()
            } ?: Typeface.create(
                if (fontFamily == "wardrobe-serif" || fontFamily == "wardrobe-ornate") "serif" else fontFamily,
                Typeface.NORMAL,
            )
        })
    }
}
