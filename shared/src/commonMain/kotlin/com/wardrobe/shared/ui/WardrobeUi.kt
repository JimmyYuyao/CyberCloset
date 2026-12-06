package com.wardrobe.shared.ui

import com.tencent.kuikly.core.base.Border
import com.tencent.kuikly.core.base.BorderStyle
import com.tencent.kuikly.core.base.BoxShadow
import com.tencent.kuikly.core.base.Color
import com.tencent.kuikly.core.base.ViewContainer
import com.tencent.kuikly.core.directives.vfor
import com.tencent.kuikly.core.directives.vif
import com.tencent.kuikly.core.nvi.serialization.json.JSONObject
import com.tencent.kuikly.core.reactive.collection.ObservableList
import com.tencent.kuikly.core.views.Image
import com.tencent.kuikly.core.views.Input
import com.tencent.kuikly.core.views.PageList
import com.tencent.kuikly.core.views.PageListView
import com.tencent.kuikly.core.views.Scroller
import com.tencent.kuikly.core.views.Text
import com.tencent.kuikly.core.views.View
import com.wardrobe.shared.catalog.*

/** 使用页面可用宽度及宿主字号比例绘制衣柜。 */
internal class WardrobeUi(
    private val state: WardrobeState,
    private val fontScale: Float,
    private val viewport: () -> Float,
) {
    /** 将当前页面、导航与弹层挂到同一个 Kuikly 容器。 */
    fun render(root: ViewContainer<*, *>) = with(root) {
        View {
            attr {
                flex(1f)
                flexDirectionColumn()
                autoDarkEnable(false)
                backgroundColor(Color(state.theme.background))
            }
            vif({ state.screen == Screen.STARTUP }) { startup() }
            vif({ state.screen == Screen.HOME }) { home() }
            vif({ state.screen == Screen.DETAIL }) { detail() }
            vif({ state.screen == Screen.EDIT }) { editor() }
            vif({ state.screen == Screen.PICK_CATEGORY }) { pickCategory() }
            vif({ state.screen == Screen.CATEGORIES }) { categories() }
            vif({ state.screen == Screen.NEW_CATEGORY }) { categoryEditor() }
            vif({ state.screen == Screen.EDIT_CATEGORY }) { categoryEditor() }
            vif({ state.screen == Screen.MOVE_CATEGORY }) { moveCategory() }
            vif({ state.screen == Screen.FILTER }) { filters() }
            vif({ state.screen == Screen.COLORS }) { colorsPage() }
            vif({ state.screen == Screen.SETTINGS }) { settings() }
            vif({ state.screen == Screen.THEMES }) { themes() }
            vif({ state.screen == Screen.PHOTO }) { photoViewer() }
            vif({ state.screen == Screen.ALBUM }) { album() }
            vif({ state.screen == Screen.WEAR_COUNT }) { wearEditor() }
            vif({ state.screen == Screen.BRANDS }) { brands() }
            vif({ state.screen == Screen.BRAND_EDIT }) { brandEditor() }
            vif({ state.screen in listOf(Screen.HOME, Screen.CATEGORIES, Screen.SETTINGS) }) { tabBar() }
            vif({ state.detailMenu }) { detailOptions() }
            vif({ state.confirmation != null }) { confirmation() }
            vif({ state.mediaMenu }) { mediaOptions() }
        }
    }

    private fun ViewContainer<*, *>.column(content: ViewContainer<*, *>.() -> Unit) = View {
        attr { flexDirectionColumn() }
        content()
    }

    private fun ViewContainer<*, *>.row(content: ViewContainer<*, *>.() -> Unit) = View {
        attr { flexDirectionRow(); alignItemsCenter(); flexWrapWrap() }
        content()
    }

    /** 启动时单独显示读取状态，避免把读取故障显示成空衣柜。 */
    private fun ViewContainer<*, *>.startup() {
        header({ "我的衣柜" }, back = false) {}
        scrolled {
            space()
            vif({ state.queryFailed }) {
                label({ "衣柜加载失败。请重试。" }, 18f, bold = true)
                action({ "重新读取衣柜" }) { state.start() }
            }
            vif({ !state.queryFailed }) { label({ "正在读取衣柜…" }, 16f) }
        }
    }

    /** 按系统字号绘制文字。标题和数字使用主题字族，截短时读屏仍可取得原文。 */
    private fun ViewContainer<*, *>.label(
        value: () -> String,
        size: Float? = 16f,
        bold: Boolean = false,
        muted: Boolean = false,
        centered: Boolean = false,
        heading: Boolean = false,
        number: Boolean = false,
        limit: Int = 0,
    ) = Text {
        attr {
            val content = value()
            val theme = state.theme
            val sizeDp = (size ?: theme.titleSize) * fontScale
            text(content)
            accessibility(content)
            fontSize(sizeDp, false); useDpFontSizeDim()
            lineHeight(sizeDp * 1.42f)
            if (heading) {
                fontFamily(theme.titleFont(content))
                letterSpacing(theme.titleTracking)
            }
            if (number) fontFamily(theme.numberFont)
            if (limit > 0) { lines(limit); textOverFlowTail() }
            if (centered) textAlignCenter()
            color(Color(if (muted) theme.muted else theme.text))
            if (bold) fontWeightBold()
        }
    }

    private fun ViewContainer<*, *>.space(size: Float = 12f) = View { attr { height(size) } }

    private fun <T> ViewContainer<*, *>.each(items: () -> List<T>, content: ViewContainer<*, *>.(T) -> Unit) {
        vfor({ ObservableList(items().toMutableList()) }) { item -> content(item) }
    }

    /** 按主题绘制按钮或种类标签，用行盒和内边距保证触控高度。 */
    private fun ViewContainer<*, *>.action(
        title: () -> String,
        primary: Boolean = false,
        active: () -> Boolean = { false },
        appearance: WardrobeTheme? = null,
        fullWidth: Boolean = false,
        description: (() -> String)? = null,
        tag: Boolean = false,
        action: () -> Unit,
    ) = View {
        val textSize = (if (primary) 16f else 14f) * fontScale
        val textLine = textSize * 1.45f
        val vertical = (((if (primary) 52f else 48f) - textLine) / 2f).coerceAtLeast(8f)
        attr {
            val theme = appearance ?: state.theme
            val filled = primary || active()
            flexDirectionColumn(); alignItemsCenter()
            minHeight(if (primary) 52f else 48f); minWidth(48f); maxWidth(viewport() - 32f)
            if (!fullWidth) { marginRight(8f); marginBottom(6f) }
            val inset = if (tag) 9f else 12f
            paddingLeft(inset); paddingRight(inset); paddingTop(vertical); paddingBottom(vertical)
            when {
                tag && theme == WardrobeTheme.CUTE -> borderRadius(24f)
                tag && theme == WardrobeTheme.EUROPE -> borderRadius(10f, 2f, 2f, 10f)
                tag && theme == WardrobeTheme.GOTHIC -> borderRadius(16f, 16f, 2f, 2f)
                else -> borderRadius(theme.radius)
            }
            val simpleTag = tag && theme == WardrobeTheme.SIMPLE && !filled
            backgroundColor(Color(if (filled) theme.accent else if (simpleTag) theme.background else theme.card))
            val lineStyle = if (theme == WardrobeTheme.CUTE && tag) BorderStyle.DASHED else BorderStyle.SOLID
            val lineWidth = if (simpleTag) 0f else if (theme == WardrobeTheme.ANIME || tag && theme == WardrobeTheme.EUROPE) 2f else 1f
            border(Border(lineWidth, lineStyle, Color(if (filled && theme != WardrobeTheme.CUTE) theme.accent else theme.edge)))
            if (tag && theme == WardrobeTheme.ANIME) boxShadow(BoxShadow(1.5f, 1.5f, 0.8f, Color(theme.edge)))
            accessibility((description ?: title)())
        }
        Text {
            attr {
                val theme = appearance ?: state.theme
                val caption = title()
                text(caption); fontSize(textSize, false); useDpFontSizeDim(); lineHeight(textLine); fontWeightMedium()
                textAlignCenter()
                if (tag && theme == WardrobeTheme.SIMPLE) textDecorationUnderLine()
                if (tag && theme in listOf(WardrobeTheme.EUROPE, WardrobeTheme.ANIME, WardrobeTheme.GOTHIC)) {
                    fontFamily(theme.titleFont(caption))
                }
                color(Color(if (primary || active()) 0xFFFFFFFF else theme.text))
            }
        }
        if (tag) vif({ (appearance ?: state.theme) == WardrobeTheme.EUROPE }) {
            View {
                attr {
                    absolutePosition(3f, 3f, 3f, 3f); borderRadius(7f, 1f, 1f, 7f)
                    border(Border(1f, BorderStyle.SOLID, Color(if (active()) 0xFFE4BD7D else WardrobeTheme.EUROPE.edge)))
                }
            }
        }
        event { click { action() } }
    }

    /** 输入值只在创建时回填，编辑中由原生输入框维护光标和选区。 */
    private fun ViewContainer<*, *>.input(
        title: String,
        value: () -> String,
        placeholder: String = "",
        showTitle: Boolean = true,
        clear: (() -> Unit)? = null,
        numeric: Boolean = false,
        change: (String) -> Unit,
    ) = View {
        val initial = value()
        attr { flexDirectionColumn(); if (showTitle) marginBottom(12f) }
        if (showTitle) label({ title }, 14f, bold = true)
        View {
            attr {
                if (showTitle) marginTop(5f)
                flexDirectionRow(); alignItemsCenter(); paddingLeft(12f); paddingRight(12f)
                backgroundColor(Color(state.theme.card)); borderRadius(state.theme.radius)
                border(Border(1f, BorderStyle.SOLID, Color(state.theme.edge)))
            }
            if (!showTitle) {
                icon("search", 20f) { state.theme.muted }
                View { attr { width(8f) } }
            }
            Input {
                attr {
                    flex(1f); height(maxOf(48f, 26f * fontScale + 16f))
                    text(initial); placeholder(placeholder); accessibility(title)
                    if (numeric) keyboardTypeNumber()
                    fontSize(16f * fontScale, false); useDpFontSizeDim()
                    color(Color(state.theme.text)); placeholderColor(Color(state.theme.muted))
                }
                event { textDidChange { change(it.text) } }
            }
            if (clear != null) vif({ value().isNotBlank() }) {
                View {
                    attr {
                        size(48f, maxOf(48f, 30f * fontScale)); allCenter()
                        accessibility("清除关键词")
                    }
                    label({ "×" }, 20f, muted = true)
                    event { click { clear() } }
                }
            }
        }
    }

    /** 将主题图案铺在标题后方，正文与操作仍可在窄屏下自然换行。 */
    private fun ViewContainer<*, *>.header(title: () -> String, back: Boolean = true, extra: ViewContainer<*, *>.() -> Unit = {}) = View {
        attr { flexDirectionColumn(); backgroundColor(Color(state.theme.card)) }
        ornament { state.theme }
        View {
            attr {
                flexDirectionRow(); alignItemsCenter(); flexWrapWrap(); justifyContentSpaceBetween()
                paddingLeft(16f); paddingRight(16f); paddingTop(10f); paddingBottom(8f); minHeight(66f)
            }
            if (back) action({ "‹ 返回" }, action = state::back)
            label(title, if (back) 26f else null, heading = true)
            extra()
        }
        View { attr { height(1f); backgroundColor(Color(state.theme.edge)) } }
    }

    /** 图案作为标题或主题预览的装饰层，尺寸交由所在容器决定。 */
    private fun ViewContainer<*, *>.ornament(theme: () -> WardrobeTheme) = Image {
        attr {
            absolutePosition(0f, 0f, 0f, 0f); src(theme().ornament); resizeStretch(); opacity(0.72f)
        }
    }

    private fun ViewContainer<*, *>.scrolled(restoreHome: Boolean = false, content: ViewContainer<*, *>.() -> Unit) = Scroller {
        val scroller = this
        val offset = if (restoreHome) state.homeOffset else 0f
        var restored = offset == 0f
        attr { flex(1f); width(viewport()); bouncesEnable(false) }
        if (restoreHome) event {
            contentSizeChanged { _, height ->
                if (!restored && height > offset) { restored = true; scroller.setContentOffset(0f, offset) }
            }
            scroll { if (restored) state.homeOffset = it.offsetY.coerceAtLeast(0f) }
        }
        View {
            attr { flexDirectionColumn(); paddingLeft(16f); paddingRight(16f); paddingBottom(20f); width(viewport()) }
            content()
        }
    }

    /** 加载内置线条图标并以当前主题文字色描绘。 */
    private fun ViewContainer<*, *>.icon(name: String, size: Float = 22f, tint: () -> Long) = Image {
        attr { size(size, size); src("wardrobe://$name"); tintColor(Color(tint())); resizeContain() }
    }

    /** 让三个导航目标等宽排列，并为选中图标提供可辨识的底形。 */
    private fun ViewContainer<*, *>.tabBar() = View {
        attr { flexDirectionRow(); paddingLeft(12f); paddingRight(12f); paddingTop(5f); paddingBottom(5f); backgroundColor(Color(state.theme.card)) }
        for ((tab, title, symbol) in listOf(
            Triple(Screen.HOME, "衣柜", "closet"),
            Triple(Screen.CATEGORIES, "分类", "categories"),
            Triple(Screen.SETTINGS, "设置", "settings"),
        )) View {
            attr {
                flex(1f); flexDirectionColumn(); alignItemsCenter(); minHeight(48f)
                paddingTop(3f); paddingBottom(3f); accessibility(title)
            }
            View {
                attr {
                    width(52f); height(29f); allCenter(); borderRadius(state.theme.radius)
                    backgroundColor(Color(if (state.screen == tab) state.theme.accent else state.theme.card))
                }
                icon(symbol, 20f) { if (state.screen == tab) 0xFFFFFFFF else state.theme.muted }
            }
            Text {
                attr {
                    text(title); fontSize(14f * fontScale, false); useDpFontSizeDim(); lineHeight(21f * fontScale)
                    color(Color(if (state.screen == tab) state.theme.text else state.theme.muted))
                }
            }
            event { click { state.tab(tab) } }
        }
    }

    /** 固定底部主要操作，主体滚动区在输入法出现时让出高度。 */
    private fun ViewContainer<*, *>.footer(title: () -> String, action: () -> Unit) = View {
        attr { flexDirectionColumn(); paddingLeft(16f); paddingRight(16f); paddingTop(8f); paddingBottom(8f); backgroundColor(Color(state.theme.card)) }
        action(title, primary = true, fullWidth = true, action = action)
    }

    private fun ViewContainer<*, *>.error() = vif({ state.error.isNotEmpty() }) {
        View {
            attr { padding(10f); marginBottom(8f); backgroundColor(Color(if (state.theme == WardrobeTheme.GOTHIC) 0xFF482736 else 0xFFFFECEC)) }
            label({ state.error }, 14f, bold = true)
        }
    }

    /** 空衣柜承担首次录入引导，筛选无结果时仍保留日常添加入口。 */
    private fun firstUse() = !state.loading && !state.queryFailed && state.garments.isEmpty() &&
        state.filter.activeFacets == 0 && state.filter.keyword.isBlank()

    /** 将搜索和筛选置于可滚动内容顶部，主要操作固定在底部导航上方。 */
    private fun ViewContainer<*, *>.home() {
        header({ "我的衣柜" }, back = false)
        scrolled(restoreHome = true) {
            space(8f)
            View {
                attr { flexDirectionRow(); alignItemsCenter(); marginBottom(8f) }
                View {
                    attr { flex(1f); marginRight(8f) }
                    each({ listOf(state.searchReset) }) { _ ->
                        input("搜索名称", { state.filter.keyword }, "搜索衣物名称", showTitle = false, clear = state::clearKeyword) {
                            state.keyword(it)
                        }
                    }
                }
                action({ "筛选${if (state.filter.activeFacets > 0) " ${state.filter.activeFacets}" else ""}" }, fullWidth = true) {
                    state.filterPage()
                }
            }
            row {
                each({ state.filter.categories.toList() }) { id ->
                    action({ state.categoryPath(id) + " ×" }, tag = true) { state.updateFilter(state.filter.copy(categories = state.filter.categories - id)) }
                }
                each({ state.filter.colors.toList() }) { color ->
                    action({ color.label + " ×" }, tag = true) { state.updateFilter(state.filter.copy(colors = state.filter.colors - color)) }
                }
                vif({ state.filter.dateFrom != null || state.filter.dateTo != null }) {
                    action({ "购入日期 ×" }, tag = true) { state.updateFilter(state.filter.copy(dateFrom = null, dateTo = null)) }
                }
                vif({ state.filter.priceFrom != null || state.filter.priceTo != null }) {
                    action({ "价格 ×" }, tag = true) { state.updateFilter(state.filter.copy(priceFrom = null, priceTo = null)) }
                }
            }
            error()
            vif({ state.updateReady }) {
                panel {
                    label({ "更新已完成，衣柜已就绪。" }, 16f, bold = true)
                    action({ "知道了" }) { state.updateReady = false }
                }
            }
            vif({ state.queryFailed }) {
                space()
                label({ "衣柜加载失败" }, 18f, bold = true)
                action({ "重试" }) { state.refresh() }
            }
            vif({ state.loading && state.garments.isEmpty() }) {
                space()
                label({ "正在加载衣柜…" }, 14f, muted = true)
            }
            vif({ firstUse() }) { emptyCloset() }
            vif({ !state.loading && !state.queryFailed && state.garments.isEmpty() && !firstUse() }) {
                space(24f)
                label({ "没有符合条件的衣物" }, 20f, bold = true)
                space(6f)
                label({ "试试缩短关键词，或清除筛选条件。" }, muted = true)
                space()
                action({ "清除筛选" }) { state.clearSearch() }
            }
            vif({ state.garments.isNotEmpty() }) {
                layoutControls()
                each({
                    val columns = WardrobeGrid.columns(viewport(), fontScale, state.preferredColumns)
                    val width = WardrobeGrid.cardWidth(viewport(), columns)
                    state.garments.chunked(columns).map { Triple(it, width, columns == 3) }
                }) { (items, width, compact) ->
                    View {
                        attr { flexDirectionRow(); alignItemsStretch(); marginBottom(12f) }
                        for ((index, item) in items.withIndex()) {
                            if (index > 0) View { attr { width(WardrobeGrid.GUTTER) } }
                            garmentCard(item, width, compact)
                        }
                    }
                }
                vif({ !state.loading && !state.queryFailed && state.garments.size < state.resultCount }) {
                    action({ "加载更多" }) { state.refresh(more = true) }
                }
            }
        }
        vif({ !firstUse() && (!state.loading || state.garments.isNotEmpty()) }) { footer({ "＋ 添加衣物" }) { state.editor() } }
    }

    /** 同时显示当前结果数量和用户的列数选择，空间不足时说明实际列数。 */
    private fun ViewContainer<*, *>.layoutControls() = View {
        attr { flexDirectionRow(); flexWrapWrap(); alignItemsCenter(); justifyContentSpaceBetween() }
        label({ "${state.resultCount} 件衣物" }, 14f, muted = true)
        row {
            action({ state.filter.sort.label + " ▾" }) { state.nextSort() }
            action({ "两列" }, active = { state.preferredColumns == 2 }, tag = true) { state.setGridColumns(2) }
            action({ "三列" }, active = { state.preferredColumns == 3 }, tag = true) { state.setGridColumns(3) }
        }
        vif({ WardrobeGrid.columns(viewport(), fontScale, state.preferredColumns) != state.preferredColumns }) {
            label({ "已适配为 ${WardrobeGrid.columns(viewport(), fontScale, state.preferredColumns)} 列" }, 12f, muted = true)
        }
    }

    /** 内置图片作为装饰，首次录入入口不依赖图片的加载结果。 */
    private fun ViewContainer<*, *>.emptyCloset() = View {
        attr {
            flexDirectionColumn(); marginTop(12f); paddingBottom(16f)
            borderRadius(state.theme.radius + 4f); backgroundColor(Color(state.theme.card))
            border(Border(1f, BorderStyle.SOLID, Color(state.theme.edge))); overflow(true)
        }
        Image {
            attr {
                val imageLimit = if (fontScale >= 1.3f) 132f else 260f
                width(viewport() - 32f); height(((viewport() - 32f) * 0.62f).coerceAtMost(imageLimit))
                src("wardrobe://empty"); resizeCover()
            }
        }
        View {
            attr { flexDirectionColumn(); padding(16f); alignItemsCenter() }
            label({ "衣柜还是空的" }, 24f, bold = true, centered = true)
            space(5f)
            label({ "拍照或从相册选择，收好你的第一件衣物。" }, 14f, muted = true, centered = true)
        }
        View {
            attr { paddingLeft(16f); paddingRight(16f) }
            action({ "添加第一件衣物" }, primary = true, fullWidth = true) { state.editor() }
        }
    }

    /** 紧凑卡片保留名称、种类和价格。打开后可查看完整档案及照片。 */
    private fun ViewContainer<*, *>.garmentCard(item: Garment, width: Float, compact: Boolean) = View {
        attr {
            val theme = state.theme
            width(width); flexDirectionColumn(); overflow(true)
            borderRadius(theme.radius)
            backgroundColor(Color(if (theme == WardrobeTheme.SIMPLE) theme.background else theme.card))
            when (theme) {
                WardrobeTheme.SIMPLE -> border(Border(0f, BorderStyle.SOLID, Color(theme.edge)))
                WardrobeTheme.CUTE -> border(Border(1f, BorderStyle.DASHED, Color(theme.edge)))
                WardrobeTheme.EUROPE -> {
                    border(Border(1f, BorderStyle.SOLID, Color(theme.edge)))
                    padding(3f)
                }
                WardrobeTheme.ANIME -> border(Border(2f, BorderStyle.SOLID, Color(theme.edge)))
                WardrobeTheme.GOTHIC -> border(Border(1f, BorderStyle.SOLID, Color(theme.edge)))
            }
        }
        photo({ item.photos.firstOrNull() }, (width * 1.25f).coerceAtMost(380f), true, { "${item.name}的封面" }, styledCover = true)
        View {
            attr { flexDirectionColumn(); padding(if (compact) 6f else 10f) }
            label({ item.name }, if (compact) 14f else 16f, bold = true, limit = if (compact) 2 else 0)
            label({
                if (compact) state.categories.find { it.id == item.categoryId }?.name ?: "未分类"
                else state.categoryPath(item.categoryId) + (item.rating?.let { " · ${it}星" } ?: "")
            }, if (compact) 12f else 14f, muted = true, limit = if (compact) 1 else 0)
            space(3f)
            label({
                item.price.total?.let(::moneyLabel) ?: if (item.price.mode == PriceMode.SPLIT) "总价待补录" else "价格未记录"
            }, if (compact) 13f else 14f, bold = true, number = item.price.total != null)
        }
        vif({ state.theme == WardrobeTheme.SIMPLE }) {
            View { attr { height(1f); backgroundColor(Color(state.theme.edge)) } }
        }
        event { click { state.detail(item.id) } }
    }

    /** 显示原图或缩略图。目录边饰独立于照片，打开详情时使用原始构图。 */
    private fun ViewContainer<*, *>.photo(
        get: () -> GarmentPhoto?,
        size: Float,
        thumb: Boolean,
        alt: () -> String,
        styledCover: Boolean = false,
    ) = View {
        attr { height(size); backgroundColor(Color(state.theme.background)); borderRadius(state.theme.radius); justifyContentCenter(); alignItemsCenter() }
        vif({ get() == null }) {
            column {
                attr { alignItemsCenter() }
                icon("closet", 28f) { state.theme.muted }
                space(4f)
                label({ "无照片" }, 14f, muted = true)
            }
        }
        vif({ get() != null }) {
            Image {
                attr {
                    absolutePosition(0f, 0f, 0f, 0f)
                    val image = get()
                    if (image != null) src(state.url(image, thumb))
                    accessibility(alt()); borderRadius(state.theme.radius)
                    if (styledCover && state.theme == WardrobeTheme.EUROPE) {
                        border(Border(1f, BorderStyle.SOLID, Color(state.theme.edge)))
                    }
                    if (thumb) resizeCover() else resizeContain()
                }
            }
        }
        if (styledCover) {
            vif({ state.theme == WardrobeTheme.GOTHIC && get() != null }) {
                Image {
                    attr {
                        absolutePosition(top = 0f, left = 0f, right = 0f); height(size * 0.48f)
                        src("wardrobe://gothic-arch"); resizeStretch()
                    }
                }
            }
        }
    }

    /** 详情把常用编辑与删除确认分开，保留照片查看与购入记录。 */
    private fun ViewContainer<*, *>.detail() {
        header({ "衣物详情" }) { action({ "更多" }) { state.detailMenu = true } }
        scrolled {
            val item = state.selected ?: return@scrolled
            savedPhotoPager(item.photos, 300f, state::photoPage)
            space()
            label({ item.name }, 28f, heading = true)
            label({ state.categoryPath(item.categoryId) }, muted = true)
            label({ "品牌 · ${state.brandName(item.brandId)}" }, 14f)
            label({ "系列 · ${state.brandName(item.seriesId)}" }, 14f)
            space(8f)
            action({ "相册 · ${item.photos.size} 张" }, fullWidth = true) { state.album() }
            space(16f)
            panel {
                field("尺码", item.size ?: "未填写")
                label({ "穿着次数" }, 14f, bold = true, muted = true)
                label({ "${state.selected?.wearCount ?: 0} 次" }, 23f, bold = true)
                label({ "单次穿着成本 · ${wearCostLabel(state.selected?.price?.total, state.selected?.wearCount ?: 0)}" }, 16f)
                space(6f)
                row {
                    action({ "＋1" }) { state.changeWearCount(WearCountChange.Increment) }
                    action({ "−1" }) { state.changeWearCount(WearCountChange.Decrement) }
                    action({ "输入次数" }) { state.openWearEditor() }
                }
            }
            panel {
                label({ "购入记录" }, 18f, heading = true)
                space(8f)
                field("购入日期", item.purchasedOn ?: "未记录")
                field("价格", item.price.description())
                if (item.price.mode == PriceMode.SPLIT) field("总价", item.price.total?.let(::moneyLabel) ?: "总价待补录")
            }
            panel {
                field("颜色", item.colors.joinToString("、") { it.color.label }.ifEmpty { "未记录" })
                field("喜爱程度", item.rating?.let { "${it} 星" } ?: "未评分")
                field("备注", item.notes.ifBlank { "未记录" })
            }
        }
        error()
        footer({ "编辑" }) { state.selected?.let { state.editor(it) } }
    }

    /** 让详情和大图共用原生照片分页，箭头操作与手势同步到同一选中页。 */
    private fun ViewContainer<*, *>.savedPhotoPager(
        photos: List<GarmentPhoto>,
        height: Float,
        open: ((Int) -> Unit)? = null,
    ) {
        if (photos.size <= 1) {
            View {
                photo({ photos.firstOrNull() }, height, false, { "衣物照片 1" })
                if (photos.isNotEmpty() && open != null) event { click { open(0) } }
            }
            return
        }

        val initialIndex = state.pictureIndex.coerceIn(photos.indices)
        var pages: PageListView<*, *>? = null
        PageList {
            pages = this
            attr {
                pageDirection(true)
                pageItemWidth(viewport() - 32f)
                pageItemHeight(height)
                bouncesEnable(false)
                defaultPageIndex(initialIndex)
            }
            event {
                pageIndexDidChanged { payload ->
                    val index = (payload as? JSONObject)?.optInt("index", initialIndex) ?: initialIndex
                    if (index in photos.indices) state.pictureIndex = index
                }
            }
            photos.forEachIndexed { index, item ->
                View {
                    photo({ item }, height, false, { "衣物照片 ${index + 1}" })
                    if (open != null) event { click { open(index) } }
                }
            }
        }
        fun move(step: Int) {
            val next = state.pictureIndex + step
            if (next in photos.indices && pages?.scrollToPageIndex(next) == true) state.pictureIndex = next
        }
        View {
            attr { flexDirectionRow(); alignItemsCenter(); justifyContentSpaceBetween(); minHeight(54f) }
            View {
                attr { width(56f) }
                vif({ state.pictureIndex > 0 }) { action({ "‹" }, description = { "上一张" }) { move(-1) } }
            }
            label({ "照片 ${state.pictureIndex + 1} / ${photos.size}" }, 14f, bold = true, muted = true, number = true)
            View {
                attr { width(56f) }
                vif({ state.pictureIndex < photos.lastIndex }) { action({ "›" }, description = { "下一张" }) { move(1) } }
            }
        }
    }

    /** 依序显示相册缩略图，操作仅作用于当前草稿中的选中照片。 */
    private fun ViewContainer<*, *>.album() {
        header({ "衣物相册" })
        scrolled {
            panel {
                val photos = { state.draft?.garment?.photos.orEmpty() }
                label({ "照片 ${photos().size}/$GARMENT_PHOTO_LIMIT" }, 18f, heading = true)
                vif({ photos().isEmpty() }) { label({ "还没有照片" }, 16f, muted = true) }
                vif({ photos().isNotEmpty() }) {
                    label({ "第 ${state.pictureIndex + 1} 张 · ${if (state.pictureIndex == 0) "封面" else "预览"}" }, 14f, bold = true)
                    space(8f)
                    photo({ photos().getOrNull(state.pictureIndex) }, 248f, false, { "相册预览第 ${state.pictureIndex + 1} 张" })
                    space(8f)
                    row {
                        each({ photos().indices.toList() }) { index ->
                            View {
                                attr {
                                    flex(1f); minWidth(0f); maxWidth(84f); height(66f); marginRight(5f)
                                    borderRadius(7f); overflow(true)
                                    accessibility(if (index == 0) "照片 1（封面）" else "照片 ${index + 1}")
                                    border(Border(2f, BorderStyle.SOLID, Color(if (state.pictureIndex == index) state.theme.accent else state.theme.edge)))
                                }
                                photo({ photos().getOrNull(index) }, 62f, true, { "" })
                                event { click { if (index in photos().indices) state.pictureIndex = index } }
                            }
                        }
                    }
                    row {
                        action({ "替换照片" }) { photos().getOrNull(state.pictureIndex)?.let { state.openPhotoMenu(it) } }
                        action({ "移除照片" }) { photos().getOrNull(state.pictureIndex)?.let { state.editPhoto(it, true) } }
                        vif({ state.pictureIndex > 0 }) {
                            action({ "设为封面" }) { photos().getOrNull(state.pictureIndex)?.let { state.editPhoto(it, false) } }
                        }
                    }
                }
                vif({ photos().size < GARMENT_PHOTO_LIMIT }) {
                    action({ "＋ 添加照片" }, fullWidth = true) { state.openPhotoMenu() }
                }
                vif({ state.colorStatus.isNotBlank() }) { label({ state.colorStatus }, 14f, muted = true) }
            }
        }
        error()
        footer({ if (state.busy) "处理中…" else "保存相册" }) { state.saveAlbum() }
    }

    /** 使用独立输入页设置次数，校验失败保留已输入的文本。 */
    private fun ViewContainer<*, *>.wearEditor() {
        header({ "编辑穿着次数" })
        scrolled {
            panel {
                input("穿着次数", { state.wearInput }, "0", numeric = true) { state.wearInput = it }
            }
        }
        error()
        footer({ if (state.busy) "保存中…" else "保存次数" }) { state.saveWearCount() }
    }

    /** 用同一主题卡面形成可辨识的内容分区。 */
    private fun ViewContainer<*, *>.panel(content: ViewContainer<*, *>.() -> Unit) = View {
        attr {
            flexDirectionColumn(); padding(14f); marginBottom(14f); borderRadius(state.theme.radius)
            backgroundColor(Color(state.theme.card))
            val theme = state.theme
            border(Border(
                if (theme == WardrobeTheme.ANIME) 2f else 1f,
                if (theme == WardrobeTheme.CUTE) BorderStyle.DASHED else BorderStyle.SOLID,
                Color(theme.edge),
            ))
        }
        content()
    }

    private fun ViewContainer<*, *>.field(title: String, value: String) = column {
        label({ title }, 14f, bold = true, muted = true)
        label({ value })
        space(8f)
    }

    /** 优先提供照片和必填项，其余字段随表单滚动，保存操作常驻。 */
    private fun ViewContainer<*, *>.editor() {
        header({ if (state.draft?.garment?.id == 0L) "添加衣物" else "编辑衣物" })
        scrolled {
            panel {
                label({ "照片 ${state.draft?.garment?.photos?.size ?: 0}/$GARMENT_PHOTO_LIMIT" }, 18f, bold = true)
                space(8f)
                vif({ (state.draft?.garment?.photos?.size ?: 0) < GARMENT_PHOTO_LIMIT }) {
                    action({ "＋ 添加照片" }, fullWidth = true) { state.openPhotoMenu() }
                }
                vif({ state.draft?.garment?.photos?.isNotEmpty() == true }) {
                    space(8f)
                    Scroller {
                        attr { flexDirectionRow(); height(80f); bouncesEnable(false) }
                        each({ state.draft?.garment?.photos.orEmpty() }) { item ->
                            View {
                                attr { width(72f); height(80f); marginRight(8f); accessibility("查看照片") }
                                photo({ item }, 80f, true, { "衣物草稿照片" })
                                event {
                                    click {
                                        val index = state.draft?.garment?.photos?.indexOf(item) ?: -1
                                        if (index >= 0) state.photoPage(index)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            input("衣物名称 *", { state.draft?.garment?.name.orEmpty() }, "例如 雾蓝长裙") { text -> state.updateGarment { it.copy(name = text) } }
            action({ "种类 · ${state.categoryPath(state.draft?.garment?.categoryId ?: 0)}" }, fullWidth = true) { state.go(Screen.PICK_CATEGORY) }
            panel {
                action({ "品牌 · ${state.brandName(state.draft?.garment?.brandId)}" }) { state.showBrands(BrandMode.PICK_BRAND) }
                vif({ state.draft?.garment?.brandId != null }) {
                    row {
                        attr { paddingLeft(12f) }
                        action({ "系列 · ${state.brandName(state.draft?.garment?.seriesId)}" }, tag = true) {
                            state.showBrands(BrandMode.PICK_SERIES, state.draft?.garment?.brandId)
                        }
                        action({ "清除品牌" }) { state.updateGarment { it.copy(brandId = null, seriesId = null) } }
                    }
                }
            }
            space(12f)
            input("尺码", { state.draft?.garment?.size.orEmpty() }, "例如 M、38、165/84A") { size -> state.updateGarment { it.copy(size = size) } }
            row {
                action({ "购入日期 · ${state.draft?.garment?.purchasedOn ?: "未填写"}" }) { state.draftDate() }
                vif({ state.draft?.garment?.purchasedOn != null }) { action({ "清除日期" }) { state.updateGarment { it.copy(purchasedOn = null) } } }
            }
            space(12f)
            label({ "价格" }, 18f, bold = true)
            space(6f)
            row {
                for (mode in PriceMode.entries) action({ mode.label }, active = { state.draft?.garment?.price?.mode == mode }) {
                    state.updateGarment { it.copy(price = Price(mode)) }
                }
            }
            vif({ state.draft?.garment?.price?.mode == PriceMode.FULL }) {
                input("全款金额（元）", { state.draft?.full.orEmpty() }, "0.00") { value -> state.updateDraft { it.copy(full = value) } }
            }
            vif({ state.draft?.garment?.price?.mode == PriceMode.SPLIT }) {
                input("定金（元）", { state.draft?.deposit.orEmpty() }, "0.00") { value -> state.updateDraft { it.copy(deposit = value) } }
                action({ "尾款待补录" }, active = { state.draft?.balanceUnknown == true }) { state.updateDraft { it.copy(balanceUnknown = !it.balanceUnknown) } }
                vif({ state.draft?.balanceUnknown == false }) {
                    input("尾款（元）", { state.draft?.balance.orEmpty() }, "0.00") { value -> state.updateDraft { it.copy(balance = value) } }
                }
                label({
                    val value = state.draft
                    val total = value?.let { runCatching { makePrice(PriceMode.SPLIT, "", it.deposit, it.balance, it.balanceUnknown).total }.getOrNull() }
                    total?.let { "总价 ${moneyLabel(it)}" } ?: "总价待补录"
                }, 14f, muted = true)
            }
            space(14f)
            label({ "颜色" }, 18f, bold = true)
            label({ state.draft?.garment?.colors.orEmpty().joinToString("、") { it.color.label }.ifEmpty { "未记录" } }, 14f)
            vif({ state.colorStatus.isNotBlank() }) { label({ state.colorStatus }, 14f, muted = true) }
            row { action({ "编辑颜色" }) { state.go(Screen.COLORS) } }
            label({ "喜爱程度 · ${state.draft?.garment?.rating?.let { "${it}星" } ?: "未评分"}" }, 16f, bold = true)
            row {
                for (star in 1..5) action({ "${star}星" }, active = { (state.draft?.garment?.rating ?: 0) >= star }) {
                    state.updateGarment { it.copy(rating = star) }
                }
            }
            vif({ state.draft?.garment?.rating != null }) { action({ "清除评分" }) { state.updateGarment { it.copy(rating = null) } } }
            input("备注", { state.draft?.garment?.notes.orEmpty() }, "可记录穿搭或保养信息") { text -> state.updateGarment { it.copy(notes = text) } }
        }
        error()
        footer({ if (state.busy) "处理中…" else "保存衣物" }) { state.save() }
    }

    private fun ViewContainer<*, *>.pickCategory() {
        header({ "选择种类" })
        scrolled {
            each({ state.categories.filter { it.parentId == null } }) { parent ->
                column {
                    label({ parent.name }, 18f, heading = true)
                    row {
                        each({ state.categories.filter { it.parentId == parent.id } }) { child ->
                            action({ child.name }, active = { state.draft?.garment?.categoryId == child.id }, tag = true) { state.selectCategory(child.id) }
                        }
                        action({ "新增${parent.name}种类" }) { state.categoryEditor(parent = parent.id, fromEditor = true) }
                    }
                    space(10f)
                }
            }
            vif({ state.categories.isEmpty() }) { label({ "请先从分类页添加一级分组和种类。" }) }
        }
    }

    /** 按分组显示单一名称标签，选择标签后打开相应种类的管理页。 */
    private fun ViewContainer<*, *>.categories() {
        header({ "分类" }, back = false) { action({ "＋ 新增分组" }, primary = true) { state.categoryEditor() } }
        error()
        scrolled {
            row {
                label({ "衣物种类" }, 20f, heading = true)
                action({ "品牌与系列" }) { state.showBrands(BrandMode.MANAGE) }
            }
            each({ state.categories.filter { it.parentId == null } }) { parent ->
                panel {
                    categoryGroupHeader(parent)
                    row {
                        action({ "添加种类" }, description = { "为${parent.name}添加种类" }) { state.categoryEditor(parent = parent.id) }
                        action({ "编辑分组" }, description = { "编辑${parent.name}分组" }) { state.categoryEditor(parent) }
                        action({ "删除分组" }, description = { "删除${parent.name}分组" }) { state.requestDeleteCategory(parent.id) }
                    }
                    vif({ parent.id !in state.collapsedGroups }) {
                        row {
                            each({ state.categories.filter { it.parentId == parent.id } }) { child ->
                                action({ child.name }, tag = true) { state.categoryEditor(child) }
                            }
                        }
                        vif({ state.categories.none { it.parentId == parent.id } }) {
                            label({ "暂无种类" }, 14f, muted = true)
                        }
                    }
                }
            }
        }
    }

    /** 分组标题标识当前分类卡，箭头展开或收起下属种类。 */
    private fun ViewContainer<*, *>.categoryGroupHeader(parent: Category) = View {
        attr { flexDirectionRow(); alignItemsCenter() }
        View {
            attr {
                flex(1f); minHeight(48f); paddingTop(12f); paddingBottom(12f); paddingRight(8f)
                accessibility(parent.name)
            }
            label({ parent.name }, 20f, heading = true)
        }
        action(
            { if (parent.id in state.collapsedGroups) "▸" else "▾" },
            description = { (if (parent.id in state.collapsedGroups) "展开" else "收起") + parent.name },
        ) { state.changeGroup(parent.id) }
    }

    /** 管理和筛选保留品牌两级结构，录入只列出当前需要选择的层级。 */
    private fun ViewContainer<*, *>.brands() {
        val mode = state.brandMode
        val parent = state.brandParent
        val managing = mode == BrandMode.MANAGE
        val grouped = managing || mode == BrandMode.FILTER
        header({
            when {
                parent != null -> "${state.brandName(parent)} · 系列"
                mode == BrandMode.FILTER -> "按品牌和系列筛选"
                mode == BrandMode.PICK_BRAND -> "选择品牌"
                else -> "品牌与系列"
            }
        })
        error()
        scrolled {
            val searchLabel = if (grouped) "搜索品牌或系列" else if (parent == null) "搜索品牌" else "搜索当前品牌的系列"
            input(searchLabel, { state.brandQuery }, "名称、拼音或首字母", change = state::searchBrands)
            if (managing) action({ "添加品牌" }) { state.editBrand() }
            if (mode == BrandMode.PICK_SERIES) action({ "清除系列" }) {
                state.updateGarment { it.copy(seriesId = null) }
                state.go(Screen.EDIT)
            }
            if (grouped) {
                vif({ state.visibleBrandGroups().isEmpty() }) { label({ "未找到条目" }, muted = true) }
                each({ state.visibleBrandGroups().map { it.brand.letter }.distinct() }) { letter ->
                    column {
                        label({ letter }, 20f, bold = true)
                        each({ state.visibleBrandGroups().filter { it.brand.letter == letter } }) { group ->
                            brandGroup(group, managing)
                        }
                    }
                }
            } else {
                vif({ state.visibleBrands().isEmpty() }) { label({ "未找到条目" }, muted = true) }
                each({ state.visibleBrands() }) { item ->
                    action({ item.name }, fullWidth = true) { state.actOnBrand(item) }
                }
            }
        }
        if (mode == BrandMode.FILTER) footer({ "完成" }) { state.backFromBrands() }
    }

    /** 每个品牌持有自己的子标签，展开动作独立于管理和勾选。 */
    private fun ViewContainer<*, *>.brandGroup(group: BrandGroup, managing: Boolean) = panel {
        val brand = group.brand
        val expanded = { brand.id in state.expandedBrands }
        row {
            attr { justifyContentSpaceBetween() }
            if (managing) {
                row {
                    label({ brand.name }, 18f, bold = true)
                    label({ " · ${brand.uses} 件衣物" }, 14f, muted = true)
                }
            } else {
                action({ "${brand.name} · ${state.brandSelectionLabel(brand.id)}" },
                    active = { brand.id in state.filterDraft.brandIds }) { state.actOnBrand(brand) }
            }
            action({ if (expanded()) "收起系列" else "展开系列" },
                description = { "${if (expanded()) "收起" else "展开"}${brand.name}系列" }) { state.toggleBrandGroup(brand.id) }
        }
        if (managing) row {
            action({ "添加系列" }, description = { "为${brand.name}添加系列" }) { state.editBrand(parent = brand.id) }
            action({ "编辑品牌" }, description = { "编辑品牌${brand.name}" }) { state.editBrand(brand) }
            action({ "删除品牌" }, description = { "删除品牌${brand.name}" }) { state.confirmDeleteBrand(brand) }
        }
        vif(expanded) {
            column {
                attr { paddingLeft(16f) }
                label({ if (group.series.isEmpty()) "暂无系列" else "自定义系列" }, 14f, muted = true)
                row {
                    each({ group.series }) { item ->
                        action({ item.name }, tag = true, description = { "${brand.name} · ${item.name}" },
                            active = { !managing && (brand.id in state.filterDraft.brandIds || item.id in state.filterDraft.seriesIds) }) {
                            state.actOnBrand(item)
                        }
                    }
                }
            }
        }
    }

    /** 编辑条目的显示名、别名及用于多音字纠正的拼音。 */
    private fun ViewContainer<*, *>.brandEditor() {
        header({ if (state.brandDraft.parentId == null) "编辑品牌资料" else "编辑系列资料" })
        error()
        scrolled {
            state.brandDraft.parentId?.let { label({ "所属品牌 · ${state.brandName(it)}" }, muted = true) }
            input("名称", { state.brandDraft.name }) { state.brandDraft = state.brandDraft.copy(name = it) }
            input("别名", { state.brandDraft.alias }) { state.brandDraft = state.brandDraft.copy(alias = it) }
            input("拼音校正", { state.brandDraft.spelling }, "按音节分开，留空自动生成") { state.brandDraft = state.brandDraft.copy(spelling = it) }
            vif({ state.brandDraft.id != null && state.brandDraft.parentId != null }) {
                action({ "删除系列" }) {
                    state.brands.firstOrNull { it.id == state.brandDraft.id }?.let(state::confirmDeleteBrand)
                }
            }
        }
        footer({ "保存" }) { state.saveBrand() }
    }

    /** 管理已有分类或新建分类。录入入口继续使用新增种类并返回原草稿。 */
    private fun ViewContainer<*, *>.categoryEditor() {
        val editing = state.categoryDraft.id != null
        val group = state.categoryDraft.parentId == null
        val type = if (group) "分组" else "种类"
        header({ if (editing) "管理$type" else "新增$type" })
        scrolled {
            error()
            panel {
                label({ state.categoryDraft.parentId?.let { "所属分组 · ${state.categoryPath(it)}" } ?: "一级分组" }, 14f, muted = true)
                if (editing && !group) {
                    label({ state.managedCategoryCount?.let { "$it 件衣物" } ?: "衣物件数 · 待读取" }, 14f, muted = true)
                }
                space(8f)
                input("分类名称", { state.categoryDraft.name }) { state.categoryDraft = state.categoryDraft.copy(name = it) }
                action({ "保存分类" }, primary = true, fullWidth = true) { state.saveCategory() }
            }
            if (editing) row {
                if (group) action({ "＋ 新增种类" }) { state.categoryEditor(parent = state.categoryDraft.id) }
                action({ "删除$type" }) { state.requestDeleteCategory() }
            }
        }
    }

    private fun ViewContainer<*, *>.moveCategory() {
        header({ "迁移衣物" })
        scrolled {
            error()
            label({ "「${state.moving?.name}」仍有关联衣物，请选择接收种类。" })
            space()
            each({ state.categories.filter { it.parentId != null && it.id != state.moving?.id } }) { category ->
                action({ state.categoryPath(category.id) }, active = { state.replacementId == category.id }) { state.replacementId = category.id }
            }
        }
        View {
            attr { padding(12f) }
            action({ "迁移并删除分类" }, primary = true) {
                val category = state.moving
                val target = state.replacementId
                if (category != null && target != null) state.deleteCategory(category, target)
            }
        }
    }

    /** 按种类、日期、价格和颜色排列筛选，底部保留重置和应用。 */
    private fun ViewContainer<*, *>.filters() {
        header({ "筛选" })
        error()
        scrolled {
            panel {
                label({ "衣物种类" }, 18f, bold = true)
                space(8f)
                each({ state.categories.filter { it.parentId == null } }) { parent ->
                    column {
                        val children = { state.categories.filter { it.parentId == parent.id } }
                        row {
                            action({
                                val chosen = state.filterDraft.categoryIds
                                val count = children().count { it.id in chosen }
                                val text = if (parent.id in chosen || count > 0 && count == children().size) "全部"
                                else if (count > 0) "部分已选" else "未选"
                                "大类 · ${parent.name} · $text"
                            }, active = { parent.id in state.filterDraft.categoryIds }) { state.toggleFilterCategory(parent) }
                            action({ if (parent.id in state.collapsedGroups) "展开小类" else "收起小类" }) { state.changeGroup(parent.id) }
                        }
                        vif({ parent.id !in state.collapsedGroups }) {
                            column {
                                attr { paddingLeft(16f) }
                                label({ "小类" }, 13f, muted = true)
                                row { each(children) { child ->
                                    action({ child.name }, active = { child.id in state.filterDraft.categoryIds || parent.id in state.filterDraft.categoryIds }, tag = true) {
                                    state.toggleFilterCategory(child)
                                    }
                                } }
                            }
                        }
                    }
                }
            }
            panel {
                action({ "品牌与系列 · 整选 ${state.filterDraft.brandIds.size} 个品牌 · 细选 ${state.filterDraft.seriesIds.size} 个系列" },
                    fullWidth = true) { state.showBrands(BrandMode.FILTER) }
            }
            space()
            label({ "购入日期范围" }, 18f, bold = true)
            row {
                action({ "起始 ${state.filterDraft.dateFrom ?: "不限"}" }) { state.filterDate(true) }
                action({ "结束 ${state.filterDraft.dateTo ?: "不限"}" }) { state.filterDate(false) }
                vif({ state.filterDraft.dateFrom != null || state.filterDraft.dateTo != null }) {
                    action({ "清除日期范围" }) { state.filterDraft = state.filterDraft.copy(dateFrom = null, dateTo = null) }
                }
            }
            label({ "总价范围（元）" }, 18f, bold = true)
            input("最低价", { state.filterDraft.priceFrom }, "不限") { state.filterDraft = state.filterDraft.copy(priceFrom = it) }
            input("最高价", { state.filterDraft.priceTo }, "不限") { state.filterDraft = state.filterDraft.copy(priceTo = it) }
            label({ "颜色" }, 18f, bold = true)
            palette({ it in state.filterDraft.colors }) { color ->
                val colors = state.filterDraft.colors
                state.filterDraft = state.filterDraft.copy(colors = if (color in colors) colors - color else colors + color)
            }
        }
        View {
            attr { padding(12f) }
            row {
                action({ "重置筛选" }) { state.filterDraft = FilterDraft(); state.applyFilter() }
                action({ "应用筛选" }, primary = true) { state.applyFilter() }
            }
        }
    }

    private fun ViewContainer<*, *>.colorsPage() {
        header({ "编辑颜色" })
        scrolled {
            label({ "先选主色，再选辅色。" }, muted = true)
            label({ state.draft?.garment?.colors.orEmpty().joinToString("、") { it.color.label }.ifEmpty { "未记录颜色" } })
            space(8f)
            palette({ color -> state.draft?.garment?.colors.orEmpty().any { it.color == color } }, state::toggleColor)
            row {
                action({ "清空颜色" }) { state.setManualColors(emptyList()) }
                vif({ state.draft?.garment?.photos?.isNotEmpty() == true }) { action({ "重新识别" }) { state.suggestColors(true); state.back() } }
                action({ "完成" }, primary = true) { state.back() }
            }
        }
    }

    private fun ViewContainer<*, *>.palette(selected: (ClothingColor) -> Boolean, pick: (ClothingColor) -> Unit) = row {
        for (color in ClothingColor.entries) View {
            attr { flexDirectionRow(); alignItemsCenter(); marginRight(8f) }
            View { attr { size(16f, 16f); marginRight(4f); borderRadius(8f); border(Border(1f, BorderStyle.SOLID, Color(state.theme.edge))); backgroundColor(Color(color.swatch)) } }
            action({ color.label }, active = { selected(color) }) { pick(color) }
        }
    }

    /** 在设置提供主题选择和 Android 应用更新。 */
    private fun ViewContainer<*, *>.settings() {
        header({ "设置" }, back = false)
        scrolled {
            error()
            panel { action({ "界面风格 · ${state.theme.title} ›" }, fullWidth = true) { state.themePage() } }
            panel { action({ "应用更新 ›" }, fullWidth = true, action = state::appUpdate) }
            panel { action({ "数据备份与恢复 ›" }, fullWidth = true, action = state::wardrobeBackup) }
            panel { action({ "使用教程 ›" }, fullWidth = true, action = state::wardrobeGuide) }
            label({ "衣物和照片存储在此设备。" }, 14f, muted = true)
        }
    }

    /** 同一组照片随候选主题切换，明确应用后才保存全局主题。 */
    private fun ViewContainer<*, *>.themes() {
        header({ "界面风格" })
        scrolled {
            space(8f)
            error()
            row {
                for (theme in WardrobeTheme.entries) {
                    action(
                        { theme.title + if (state.previewTheme == theme) " · 已选" else "" },
                        active = { state.previewTheme == theme },
                        appearance = theme,
                        tag = true,
                    ) { state.previewTheme = theme }
                }
            }
            space(8f)
            each({ listOf(state.previewTheme) }) { theme -> themePreview(theme) }
        }
        footer({ "应用风格" }) { state.applyTheme() }
    }

    /** 展示候选主题的字形和纹样，使用同一组可用封面或独立内置样图。 */
    private fun ViewContainer<*, *>.themePreview(theme: WardrobeTheme) = View {
        attr {
            flexDirectionColumn(); overflow(true); borderRadius(theme.radius)
            backgroundColor(Color(theme.background)); border(Border(1f, BorderStyle.SOLID, Color(theme.edge)))
        }
        View {
            attr { padding(14f); flexDirectionColumn() }
            ornament { theme }
            Text {
                attr {
                    text(theme.title); fontFamily(theme.titleFont(theme.title)); letterSpacing(theme.titleTracking)
                    fontSize(theme.titleSize * fontScale, false); useDpFontSizeDim()
                    lineHeight(theme.titleSize * fontScale * 1.4f); color(Color(theme.text))
                }
            }
        }
        View {
            attr { padding(10f); flexDirectionRow(); alignItemsStretch() }
            val items = state.garments.filter { it.photos.isNotEmpty() }.take(3)
            if (items.isEmpty()) Image {
                attr {
                    size(108f, 125f); borderRadius(theme.radius)
                    src("wardrobe://sample"); resizeCover()
                }
            }
            for (item in items) {
                View {
                    attr {
                        flex(1f); height(122f); marginRight(5f); overflow(true)
                        borderRadius(theme.radius); border(Border(1f, BorderStyle.SOLID, Color(theme.edge)))
                    }
                    Image {
                        attr {
                            absolutePosition(0f, 0f, 0f, 0f); src(state.url(item.photos.first(), true))
                            resizeCover(); accessibility(item.name)
                        }
                    }
                    if (theme == WardrobeTheme.GOTHIC) Image {
                        attr {
                            absolutePosition(top = 0f, left = 0f, right = 0f); height(52f)
                            src("wardrobe://gothic-arch"); resizeStretch()
                        }
                    }
                }
            }
        }
        Text {
            attr {
                text(theme.description); margin(10f); fontSize(14f * fontScale, false); useDpFontSizeDim()
                lineHeight(21f * fontScale); color(Color(theme.muted))
            }
        }
    }

    /** 预览照片，可从草稿入口对当前照片进行移除或设封面。 */
    private fun ViewContainer<*, *>.photoViewer() {
        val editing = state.editingPhoto()
        header({ if (editing) "照片 ${state.pictureIndex + 1} / ${state.photoList().size}" else "衣物照片" })
        scrolled {
            if (!editing) {
                savedPhotoPager(state.photoList(), 380f)
                return@scrolled
            }
            photo({ state.photoList().getOrNull(state.pictureIndex) }, 380f, false, { "衣物照片 ${state.pictureIndex + 1}" })
            space()
            row {
                action({ "上一张" }) { if (state.pictureIndex > 0) state.pictureIndex-- }
                action({ "下一张" }) { if (state.pictureIndex + 1 < state.photoList().size) state.pictureIndex++ }
            }
            row {
                action({ "替换照片" }) {
                    state.photoList().getOrNull(state.pictureIndex)?.let { state.openPhotoMenu(it) }
                }
                action({ "设为封面" }) {
                    state.photoList().getOrNull(state.pictureIndex)?.let { state.editPhoto(it, false) }
                    state.pictureIndex = 0
                }
                action({ "移除照片" }) {
                    state.photoList().getOrNull(state.pictureIndex)?.let { state.editPhoto(it, true) }
                    state.back()
                }
            }
        }
        error()
    }

    private fun ViewContainer<*, *>.confirmation() = overlay {
        label({ state.confirmation?.title.orEmpty() }, 21f, bold = true)
        space(8f)
        label({ state.confirmation?.message.orEmpty() })
        space()
        row {
            action({ "取消" }) { state.confirmation = null }
            action({ state.confirmation?.action.orEmpty() }, primary = true) {
                val accept = state.confirmation?.accept
                state.confirmation = null
                accept?.invoke()
            }
        }
    }

    private fun ViewContainer<*, *>.mediaOptions() = overlay {
        label({ if (state.replacementPhoto == null) "添加照片" else "替换照片" }, 21f, bold = true)
        space()
        row {
            action({ "拍照" }, primary = true) { state.photoAction(PhotoSource.CAMERA) }
            action({ "从相册选择" }) { state.photoAction(PhotoSource.GALLERY) }
            action({ "取消" }) { state.closePhotoMenu() }
        }
    }

    /** 关闭详情操作菜单后打开删除确认，避免两个弹层叠放。 */
    private fun ViewContainer<*, *>.detailOptions() = overlay {
        label({ "衣物操作" }, 21f, bold = true)
        space(8f)
        row {
            action({ "删除衣物" }) { state.detailMenu = false; state.deleteGarment() }
            action({ "取消" }) { state.detailMenu = false }
        }
    }

    private fun ViewContainer<*, *>.overlay(content: ViewContainer<*, *>.() -> Unit) = View {
        attr { absolutePosition(0f, 0f, 0f, 0f); backgroundColor(Color(0x99000000)); justifyContentFlexEnd(); padding(16f) }
        event { click {} }
        View {
            attr { padding(18f); borderRadius(state.theme.radius); backgroundColor(Color(state.theme.card)) }
            content()
        }
    }
}
