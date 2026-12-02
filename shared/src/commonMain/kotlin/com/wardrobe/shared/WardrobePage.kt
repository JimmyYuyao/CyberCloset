package com.wardrobe.shared

import com.tencent.kuikly.core.annotations.Page
import com.tencent.kuikly.core.base.ViewBuilder
import com.tencent.kuikly.core.nvi.serialization.json.JSONObject
import com.tencent.kuikly.core.pager.Pager
import com.wardrobe.shared.catalog.wardrobeBackend
import com.wardrobe.shared.ui.WardrobeState
import com.wardrobe.shared.ui.WardrobeUi

const val WARDROBE_ROUTE = "wardrobe"
@Page(WARDROBE_ROUTE)
internal class WardrobePage : Pager() {
    private lateinit var state: WardrobeState

    /** 读取宿主会话和系统字号比，创建本页的共享状态与界面。 */
    override fun body(): ViewBuilder {
        state = WardrobeState(wardrobeBackend(pageData.params.optString("session")), this)
        val fontScale = pageData.params.optString("fontScale").toFloatOrNull()?.takeIf { it.isFinite() && it > 0f } ?: 1f
        val ui = WardrobeUi(state, fontScale) { pageData.pageViewWidth }
        state.start()
        return { ui.render(this) }
    }

    override fun onReceivePagerEvent(pagerEvent: String, eventData: JSONObject) {
        if (pagerEvent == "wardrobe-back" && ::state.isInitialized) state.back()
        else super.onReceivePagerEvent(pagerEvent, eventData)
    }

    override fun pageWillDestroy() {
        if (::state.isInitialized) state.stop()
        super.pageWillDestroy()
    }
}
