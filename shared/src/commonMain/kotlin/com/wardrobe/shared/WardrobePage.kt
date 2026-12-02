package com.wardrobe.shared

import com.tencent.kuikly.core.annotations.Page
import com.tencent.kuikly.core.base.Color
import com.tencent.kuikly.core.base.ViewBuilder
import com.tencent.kuikly.core.pager.Pager
import com.tencent.kuikly.core.views.Text

const val WARDROBE_ROUTE = "wardrobe"
private const val WARDROBE_TITLE = "我的衣柜"

@Page(WARDROBE_ROUTE)
internal class WardrobePage : Pager() {
    override fun body(): ViewBuilder = {
        attr {
            backgroundColor(Color.WHITE)
            justifyContentCenter()
            alignItemsCenter()
        }
        Text {
            attr {
                text(WARDROBE_TITLE)
                accessibility(WARDROBE_TITLE)
                fontSize(28f)
                color(Color.BLACK)
            }
        }
    }
}
