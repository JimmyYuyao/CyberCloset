package com.wardrobe.shared.ui

import com.tencent.kuikly.core.base.Border
import com.tencent.kuikly.core.base.BorderStyle
import com.tencent.kuikly.core.base.Color
import com.tencent.kuikly.core.base.ViewContainer
import com.tencent.kuikly.core.directives.vfor
import com.tencent.kuikly.core.directives.vif
import com.tencent.kuikly.core.reactive.collection.ObservableList
import com.tencent.kuikly.core.views.Image
import com.tencent.kuikly.core.views.Input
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

    /** 使用可换行的系统字号，必要时居中显示说明文字。 */
    private fun ViewContainer<*, *>.label(
        value: () -> String,
        size: Float = 16f,
        bold: Boolean = false,
        muted: Boolean = false,
        centered: Boolean = false,
    ) = Text {
        attr {
            text(value())
            accessibility(value())
            fontSize(size * fontScale, false); useDpFontSizeDim()
            lineHeight(size * fontScale * 1.45f)
            if (centered) textAlignCenter()
            color(Color(if (muted) state.theme.muted else state.theme.text))
            if (bold) fontWeightBold()
        }
    }

    private fun ViewContainer<*, *>.space(size: Float = 12f) = View { attr { height(size) } }

    private fun <T> ViewContainer<*, *>.each(items: () -> List<T>, content: ViewContainer<*, *>.(T) -> Unit) {
        vfor({ ObservableList(items().toMutableList()) }) { item -> content(item) }
    }

    /** 用行盒和内边距保证触控高度。图形按钮可传入独立的无障碍说明。 */
    private fun ViewContainer<*, *>.action(
        title: () -> String,
        primary: Boolean = false,
        active: () -> Boolean = { false },
        appearance: WardrobeTheme? = null,
        fullWidth: Boolean = false,
        description: (() -> String)? = null,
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
            paddingLeft(12f); paddingRight(12f); paddingTop(vertical); paddingBottom(vertical)
            borderRadius(theme.radius)
            backgroundColor(Color(if (filled) theme.accent else theme.card))
            border(Border(1f, BorderStyle.SOLID, Color(if (filled) theme.accent else theme.edge)))
            accessibility((description ?: title)())
        }
        Text {
            attr {
                val theme = appearance ?: state.theme
                text(title()); fontSize(textSize, false); useDpFontSizeDim(); lineHeight(textLine); fontWeightMedium()
                textAlignCenter()
                color(Color(if (primary || active()) 0xFFFFFFFF else theme.text))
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
        change: (String) -> Unit,
    ) = View {
        val initial = value()
        attr { flexDirectionColumn(); marginBottom(12f) }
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
                    fontSize(16f * fontScale, false); useDpFontSizeDim()
                    color(Color(state.theme.text)); placeholderColor(Color(state.theme.muted))
                }
                event { textDidChange { change(it.text) } }
            }
        }
    }

    /** 页标题与操作在窄屏或大字下可自然换行。 */
    private fun ViewContainer<*, *>.header(title: () -> String, back: Boolean = true, extra: ViewContainer<*, *>.() -> Unit = {}) = View {
        attr {
            flexDirectionRow(); alignItemsCenter(); flexWrapWrap(); justifyContentSpaceBetween()
            paddingLeft(16f); paddingRight(16f); paddingTop(12f); paddingBottom(8f)
        }
        if (back) action({ "‹ 返回" }, action = state::back)
        label(title, 25f, bold = true)
        extra()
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
                    width(52f); height(29f); allCenter(); borderRadius(16f)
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
            each({ listOf(state.searchReset) }) { _ ->
                input("搜索名称", { state.filter.keyword }, "搜索衣物名称", showTitle = false) { state.keyword(it) }
            }
            row {
                action({ "筛选${if (state.filter.activeFacets > 0) " ${state.filter.activeFacets}" else ""}" }) { state.filterPage() }
                action({ state.filter.sort.label + " ▾" }) { state.nextSort() }
                vif({ state.filter.keyword.isNotBlank() }) { action({ "清除关键词" }) { state.clearKeyword() } }
            }
            row {
                each({ state.filter.categories.toList() }) { id ->
                    action({ state.categoryPath(id) + " ×" }) { state.updateFilter(state.filter.copy(categories = state.filter.categories - id)) }
                }
                each({ state.filter.colors.toList() }) { color ->
                    action({ color.label + " ×" }) { state.updateFilter(state.filter.copy(colors = state.filter.colors - color)) }
                }
                vif({ state.filter.dateFrom != null || state.filter.dateTo != null }) {
                    action({ "购入日期 ×" }) { state.updateFilter(state.filter.copy(dateFrom = null, dateTo = null)) }
                }
                vif({ state.filter.priceFrom != null || state.filter.priceTo != null }) {
                    action({ "价格 ×" }) { state.updateFilter(state.filter.copy(priceFrom = null, priceTo = null)) }
                }
            }
            error()
            vif({ state.queryFailed }) {
                space()
                label({ "衣柜加载失败" }, 18f, bold = true)
                action({ "重试" }) { state.start() }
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
                space(8f)
                label({ "${state.resultCount} 件衣物" }, 14f, muted = true)
                space(10f)
                val columns = if (viewport() < 345f || fontScale >= 1.3f) 1 else if (viewport() > 650f) 3 else 2
                val cardWidth = (viewport() - 32f - 12f * (columns - 1)) / columns
                each({ state.garments.chunked(columns) }) { items ->
                    View {
                        attr { flexDirectionRow(); alignItemsStretch(); marginBottom(12f) }
                        for ((index, item) in items.withIndex()) {
                            if (index > 0) View { attr { width(12f) } }
                            garmentCard(item, cardWidth)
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

    /** 为实际档案显示封面和基础信息，点击进入对应存储记录。 */
    private fun ViewContainer<*, *>.garmentCard(item: Garment, width: Float) = View {
        attr {
            width(width); flexDirectionColumn(); overflow(true)
            borderRadius(state.theme.radius); backgroundColor(Color(state.theme.card))
            border(Border(if (state.theme in listOf(WardrobeTheme.EUROPE, WardrobeTheme.ANIME)) 2f else 1f, BorderStyle.SOLID, Color(state.theme.edge)))
        }
        photo({ item.photos.firstOrNull() }, (width * 1.25f).coerceAtMost(380f), true, { "${item.name}的封面" })
        View {
            attr { flexDirectionColumn(); padding(10f) }
            label({ item.name }, 16f, bold = true)
            label({ state.categoryPath(item.categoryId) + (item.rating?.let { " · ${it}星" } ?: "") }, 14f, muted = true)
            space(4f)
            label({ item.price.total?.let(::moneyLabel) ?: if (item.price.mode == PriceMode.SPLIT) "总价待补录" else "价格未记录" }, 14f, bold = true)
        }
        event { click { state.detail(item.id) } }
    }

    /** 显示衣物原图或缩略图，保留同尺寸的无图占位。 */
    private fun ViewContainer<*, *>.photo(get: () -> GarmentPhoto?, size: Float, thumb: Boolean, alt: () -> String) = View {
        attr { height(size); backgroundColor(Color(state.theme.background)); borderRadius(state.theme.radius); justifyContentCenter(); alignItemsCenter() }
        column {
            attr { alignItemsCenter() }
            icon("closet", 28f) { state.theme.muted }
            space(4f)
            label({ "无照片" }, 14f, muted = true)
        }
        vif({ get() != null }) {
            Image {
                attr {
                    absolutePosition(0f, 0f, 0f, 0f)
                    val image = get()
                    if (image != null) src(state.url(image, thumb))
                    accessibility(alt()); borderRadius(state.theme.radius)
                    if (thumb) resizeCover() else resizeContain()
                }
            }
        }
    }

    /** 详情把常用编辑与删除确认分开，保留照片查看与购入记录。 */
    private fun ViewContainer<*, *>.detail() {
        header({ "衣物详情" }) { action({ "更多" }) { state.detailMenu = true } }
        scrolled {
            error()
            val item = state.selected ?: return@scrolled
            View {
                photo({ item.photos.getOrNull(state.pictureIndex) }, 300f, false, { "${item.name}，第 ${state.pictureIndex + 1} 张照片" })
                event { click { if (item.photos.isNotEmpty()) state.photoPage(state.pictureIndex) } }
            }
            if (item.photos.size > 1) row {
                for (index in item.photos.indices) action({ "照片 ${index + 1}" }, active = { state.pictureIndex == index }) { state.pictureIndex = index }
            }
            space()
            label({ item.name }, 28f, bold = true)
            label({ state.categoryPath(item.categoryId) }, muted = true)
            space(16f)
            panel {
                label({ "购入记录" }, 18f, bold = true)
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
        footer({ "编辑" }) { state.selected?.let { state.editor(it) } }
    }

    /** 用同一主题卡面形成可辨识的内容分区。 */
    private fun ViewContainer<*, *>.panel(content: ViewContainer<*, *>.() -> Unit) = View {
        attr {
            flexDirectionColumn(); padding(14f); marginBottom(14f); borderRadius(state.theme.radius)
            backgroundColor(Color(state.theme.card))
            border(Border(if (state.theme in listOf(WardrobeTheme.EUROPE, WardrobeTheme.ANIME)) 2f else 1f, BorderStyle.SOLID, Color(state.theme.edge)))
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
                label({ "照片 ${state.draft?.garment?.photos?.size ?: 0}/5" }, 18f, bold = true)
                space(8f)
                vif({ (state.draft?.garment?.photos?.size ?: 0) < 5 }) {
                    action({ "＋ 添加照片" }, fullWidth = true) { if (!state.busy) state.mediaMenu = true }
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
            space(12f)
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
                    label({ parent.name }, 18f, bold = true)
                    row {
                        each({ state.categories.filter { it.parentId == parent.id } }) { child ->
                            action({ child.name }, active = { state.draft?.garment?.categoryId == child.id }) { state.selectCategory(child.id) }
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
        scrolled {
            error()
            each({ state.categories.filter { it.parentId == null } }) { parent ->
                panel {
                    categoryGroupHeader(parent)
                    vif({ parent.id !in state.collapsedGroups }) {
                        row {
                            each({ state.categories.filter { it.parentId == parent.id } }) { child ->
                                action({ child.name }) { state.categoryEditor(child) }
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

    /** 分组标题用于管理分组，旁边的箭头只控制此组标签的展开状态。 */
    private fun ViewContainer<*, *>.categoryGroupHeader(parent: Category) = View {
        attr { flexDirectionRow(); alignItemsCenter() }
        View {
            attr {
                flex(1f); minHeight(48f); paddingTop(12f); paddingBottom(12f); paddingRight(8f)
                accessibility(parent.name)
            }
            label({ parent.name }, 18f, bold = true)
            event { click { state.categoryEditor(parent) } }
        }
        action(
            { if (parent.id in state.collapsedGroups) "▸" else "▾" },
            description = { (if (parent.id in state.collapsedGroups) "展开" else "收起") + parent.name },
        ) { state.changeGroup(parent.id) }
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
                action({ "删除$type" }, action = state::requestDeleteCategory)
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
                label({ "种类" }, 18f, bold = true)
                space(8f)
                each({ state.categories.filter { it.parentId == null } }) { parent ->
                    column {
                        row {
                            action({ parent.name }, active = { parent.id in state.filterDraft.categoryIds }) { state.toggleFilterCategory(parent) }
                            each({ state.categories.filter { it.parentId == parent.id } }) { child ->
                                action({ child.name }, active = { child.id in state.filterDraft.categoryIds || parent.id in state.filterDraft.categoryIds }) {
                                    state.toggleFilterCategory(child)
                                }
                            }
                        }
                    }
                }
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

    /** 从设置页打开持久化主题选择。 */
    private fun ViewContainer<*, *>.settings() {
        header({ "设置" }, back = false)
        scrolled {
            error()
            panel { action({ "界面风格 · ${state.theme.title} ›" }, fullWidth = true) { state.themePage() } }
            label({ "衣物和照片存储在此设备。" }, 14f, muted = true)
        }
    }

    /** 五套主题使用同一张内置照片及文字预览。 */
    private fun ViewContainer<*, *>.themes() {
        header({ "界面风格" })
        scrolled {
            error()
            for (theme in WardrobeTheme.entries) View {
                attr {
                    padding(14f); marginBottom(10f); borderRadius(theme.radius)
                    backgroundColor(Color(theme.background))
                    border(Border(if (state.previewTheme == theme) 3f else 1f, BorderStyle.SOLID, Color(theme.edge)))
                }
                row {
                    Image {
                        attr { size(68f, 78f); marginRight(12f); borderRadius(theme.radius); src("wardrobe://sample"); resizeCover() }
                    }
                    View {
                        attr { flexDirectionColumn(); flex(1f) }
                        Text {
                            attr {
                                text(theme.description); fontSize(14f * fontScale, false); useDpFontSizeDim()
                                lineHeight(21f * fontScale); color(Color(theme.muted))
                            }
                        }
                        space(5f)
                        action({ theme.title + if (state.previewTheme == theme) " · 已选" else "" }, active = { state.previewTheme == theme }, appearance = theme) { state.previewTheme = theme }
                    }
                }
                event { click { state.previewTheme = theme } }
            }
        }
        footer({ "应用风格" }) { state.applyTheme() }
    }

    /** 预览照片，可从草稿入口对当前照片进行移除或设封面。 */
    private fun ViewContainer<*, *>.photoViewer() {
        header({ "照片 ${state.pictureIndex + 1} / ${state.photoList().size}" })
        scrolled {
            photo({ state.photoList().getOrNull(state.pictureIndex) }, 380f, false, { "衣物照片 ${state.pictureIndex + 1}" })
            space()
            row {
                action({ "上一张" }) { if (state.pictureIndex > 0) state.pictureIndex-- }
                action({ "下一张" }) { if (state.pictureIndex + 1 < state.photoList().size) state.pictureIndex++ }
            }
            if (state.editingPhoto()) row {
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
        label({ "添加照片" }, 21f, bold = true)
        space()
        row {
            action({ "拍照" }, primary = true) { state.photoAction(PhotoSource.CAMERA) }
            action({ "从相册选择" }) { state.photoAction(PhotoSource.GALLERY) }
            action({ "取消" }) { state.mediaMenu = false }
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
