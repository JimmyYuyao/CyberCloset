package com.wardrobe.shared.ui

import com.tencent.kuikly.core.base.Border
import com.tencent.kuikly.core.base.BorderStyle
import com.tencent.kuikly.core.base.BoxShadow
import com.tencent.kuikly.core.base.Color
import com.tencent.kuikly.core.base.ViewContainer
import com.tencent.kuikly.core.base.event.layoutFrameDidChange
import com.tencent.kuikly.core.directives.vfor
import com.tencent.kuikly.core.directives.vif
import com.tencent.kuikly.core.nvi.serialization.json.JSONObject
import com.tencent.kuikly.core.reactive.collection.ObservableList
import com.tencent.kuikly.core.views.Canvas
import com.tencent.kuikly.core.views.Image
import com.tencent.kuikly.core.views.Input
import com.tencent.kuikly.core.views.PageList
import com.tencent.kuikly.core.views.PageListView
import com.tencent.kuikly.core.views.Scroller
import com.tencent.kuikly.core.views.Text
import com.tencent.kuikly.core.views.View
import com.wardrobe.shared.catalog.*
import kotlin.math.PI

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
            vif({ state.screen == Screen.FILTER_TYPES }) { filterTypeEditor() }
            vif({ state.screen == Screen.COLORS }) { colorsPage() }
            vif({ state.screen == Screen.SETTINGS }) { settings() }
            vif({ state.screen == Screen.THEMES }) { themes() }
            vif({ state.screen == Screen.PHOTO }) { photoViewer() }
            vif({ state.screen == Screen.ALBUM }) { album() }
            vif({ state.screen == Screen.WEAR_COUNT }) { wearEditor() }
            vif({ state.screen == Screen.WEAR_CALENDAR }) { wearCalendar() }
            vif({ state.screen == Screen.WEAR_EDIT }) { wearDraft() }
            vif({ state.screen == Screen.WEAR_RECORD }) { wearRecord() }
            vif({ state.screen == Screen.WEAR_HISTORY }) { wearHistory() }
            vif({ state.screen == Screen.WEAR_MATCHES }) { wearMatches() }
            vif({ state.screen == Screen.SUGGESTIONS }) { suggestions() }
            vif({ state.screen == Screen.SUGGESTION_REPLACE }) { suggestionReplacement() }
            vif({ state.screen == Screen.SUGGESTION_UNKNOWN }) { suggestionUnknown() }
            vif({ state.screen == Screen.SUGGESTION_POSITION }) { suggestionPosition() }
            vif({ state.screen == Screen.SUGGESTION_FINISH }) { suggestionFinish() }
            vif({ state.screen == Screen.BRANDS }) { brands() }
            vif({ state.screen == Screen.BRAND_DETAIL }) { brandDetail() }
            vif({ state.screen == Screen.BRAND_EDIT }) { brandEditor() }
            vif({ state.screen == Screen.GROUPS }) { groups() }
            vif({ state.screen == Screen.GROUP_DETAIL }) { groupDetail() }
            vif({ state.screen == Screen.GROUP_EDIT }) { groupEditor() }
            vif({ state.screen == Screen.GROUP_SLOT }) { outfitSlot() }
            vif({ state.screen == Screen.GARMENT_SELECTION }) { garmentSelection() }
            vif({ state.screen == Screen.SPENDING }) { spending() }
            vif({ state.screen == Screen.STATISTICS }) { statistics() }
            vif({ state.screen == Screen.STATISTICS_PICKER }) { statisticsPicker() }
            vif({ state.screen == Screen.STATISTICS_ITEMS }) { statisticsDetails() }
            vif({ state.screen == Screen.MAIN_STYLE }) { mainStyle() }
            vif({ state.screen == Screen.GROUP_PICKER }) { groupPicker() }
            vif({ state.screen == Screen.GROUP_SOURCES }) { groupSources() }
            vif({ state.screen == Screen.SORT }) { sortOptions() }
            vif({ state.screen in listOf(Screen.HOME, Screen.CATEGORIES, Screen.SETTINGS) }) { tabBar() }
            vif({ state.detailMenu }) { detailOptions() }
            vif({ state.collections.groupMenu }) { groupOptions() }
            vif({ state.collections.memberMenuItem != null }) { memberOptions() }
            vif({ state.collections.confirmGroupDelete }) { groupDeleteConfirmation() }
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
        widthLimit: Float? = null,
    ) = Text {
        attr {
            val content = value()
            val theme = state.theme
            val sizeDp = (size ?: theme.titleSize) * fontScale
            text(content)
            accessibility(content)
            widthLimit?.let { maxWidth(it) }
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

    /** 分组功能页使用左对齐标题和右侧分支纹理，保留主题颜色及系统字号。 */
    private fun ViewContainer<*, *>.groupHeader(title: () -> String, more: Boolean = false) = View {
        attr { flexDirectionColumn(); backgroundColor(Color(state.theme.card)) }
        Image {
            attr {
                absolutePosition(top = 0f, right = 0f, bottom = 0f, left = 0f)
                src("wardrobe://group-header"); resizeStretch(); opacity(0.64f)
            }
        }
        View {
            attr {
                flexDirectionRow(); alignItemsCenter(); justifyContentSpaceBetween()
                minHeight(58f); paddingLeft(16f); paddingRight(8f); paddingTop(4f)
            }
            action({ "‹ 返回" }, tag = true, action = state::back)
            if (more) action({ "更多" }, tag = true) { state.collections.showGroupMenu(true) }
        }
        View {
            attr { flexDirectionColumn(); paddingLeft(20f); paddingRight(20f); paddingBottom(20f) }
            label(title, 29f, heading = true, widthLimit = viewport() - 40f)
        }
        View { attr { height(1f); backgroundColor(Color(state.theme.edge)) } }
    }

    /** 行式控件用整行响应操作，副标题和选中标记各占独立位置。 */
    private fun ViewContainer<*, *>.wardrobeOption(
        title: () -> String,
        subtitle: (() -> String)? = null,
        selected: () -> Boolean = { false },
        description: () -> String = title,
        marker: () -> String = { if (selected()) "✓" else "›" },
        folder: Boolean = false,
        action: () -> Unit,
    ) = View {
        attr {
            flexDirectionRow(); alignItemsCenter(); minHeight(58f)
            paddingLeft(12f); paddingRight(12f); paddingTop(10f); paddingBottom(10f)
            marginBottom(6f); borderRadius(state.theme.radius)
            backgroundColor(Color(if (selected()) state.theme.card else state.theme.background))
            border(Border(if (selected()) 1f else 0f, BorderStyle.SOLID, Color(state.theme.edge)))
            accessibility(description())
        }
        if (folder) Image {
            attr { size(44f, 44f); marginRight(12f); src("wardrobe://group-folder"); resizeContain() }
        }
        View {
            attr { flex(1f); flexDirectionColumn() }
            label(title, 16f, bold = true)
            if (subtitle != null) {
                space(3f)
                label(subtitle, 13f, muted = true)
            }
        }
        View {
            attr { marginLeft(10f) }
            Text {
                attr {
                    text(marker()); fontSize(18f * fontScale, false); useDpFontSizeDim()
                    color(Color(if (selected()) state.theme.accent else state.theme.muted))
                }
            }
        }
        event { click { action() } }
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
        strongBorder: Boolean = false,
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
            val borderColor = when {
                filled && theme != WardrobeTheme.CUTE -> theme.accent
                strongBorder -> theme.muted
                else -> theme.edge
            }
            border(Border(lineWidth, lineStyle, Color(borderColor)))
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
        strongBorder: Boolean = false,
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
                border(Border(1f, BorderStyle.SOLID, Color(if (strongBorder) state.theme.muted else state.theme.edge)))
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
    private fun ViewContainer<*, *>.header(
        title: () -> String,
        back: Boolean = true,
        titleWidthLimit: Float? = null,
        extra: ViewContainer<*, *>.() -> Unit = {},
    ) = View {
        attr { flexDirectionColumn(); backgroundColor(Color(state.theme.card)) }
        ornament { state.theme }
        View {
            attr {
                flexDirectionRow(); alignItemsCenter(); flexWrapWrap(); justifyContentSpaceBetween()
                paddingLeft(16f); paddingRight(16f); paddingTop(10f); paddingBottom(8f); minHeight(66f)
            }
            if (back) action({ "‹ 返回" }, action = state::back)
            label(title, if (back) 26f else null, heading = true, widthLimit = titleWidthLimit)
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

    private fun ViewContainer<*, *>.scrolled(
        restoreHome: Boolean = false,
        initialOffset: Float = if (restoreHome) state.homeOffset else 0f,
        onOffset: ((Float) -> Unit)? = if (restoreHome) ({ state.homeOffset = it }) else null,
        content: ViewContainer<*, *>.() -> Unit,
    ) = Scroller {
        val scroller = this
        var restored = initialOffset == 0f
        attr { flex(1f); width(viewport()); bouncesEnable(false) }
        if (onOffset != null) event {
            contentSizeChanged { _, height ->
                if (!restored && height > 0f) { restored = true; scroller.setContentOffset(0f, initialOffset) }
            }
            scroll { if (restored) onOffset(it.offsetY.coerceAtLeast(0f)) }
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

    private fun ViewContainer<*, *>.error(problem: FormProblem? = null) = vif({ state.error.isNotEmpty() && state.inputProblem == problem }) {
        View {
            attr { padding(10f); marginBottom(8f); backgroundColor(Color(if (state.theme == WardrobeTheme.GOTHIC) 0xFF482736 else 0xFFFFECEC)) }
            label({ state.error }, 14f, bold = true)
        }
    }

    /** 在可滚动页面选择字段和方向，确认后一次应用。 */
    private fun ViewContainer<*, *>.sortOptions() {
        groupHeader({ "衣柜排序" })
        scrolled {
            space(20f)
            label({ "排序字段" }, 18f, bold = true)
            space(6f)
            for (sort in CatalogSort.entries) {
                wardrobeOption({ sort.label }, selected = { state.sortDraft == sort },
                    description = { if (state.sortDraft == sort) "${sort.label} · 已选" else sort.label },
                    marker = { if (state.sortDraft == sort) "✓" else "○" }) { state.selectSort(sort) }
            }
        }
        View {
            attr { flexDirectionColumn(); padding(16f); backgroundColor(Color(state.theme.card)) }
            label({ "排序方向" }, 14f, bold = true)
            space(6f)
            row {
                action({ state.sortDraft.ascending }, active = { !state.descendingDraft }, tag = true) { state.descendingDraft = false }
                action({ state.sortDraft.descending }, active = { state.descendingDraft }, tag = true) { state.descendingDraft = true }
            }
            space(6f)
            action({ "应用排序" }, primary = true, fullWidth = true) { state.applySort() }
        }
    }

    private fun ViewContainer<*, *>.groups() {
        groupHeader({ "衣物分组" })
        scrolled {
            error()
            space(18f)
            vif({ state.collections.groups.isEmpty() }) {
                Image { attr { size(96f, 96f); src("wardrobe://group-folder"); resizeContain() } }
                label({ "还没有分组" }, 20f, bold = true)
                label({ "可以按用途归集衣物，或把多件衣物搭成一套。" }, muted = true)
            }
            each({ state.collections.groups.filter { it.parentId == null } }) { group -> groupEntry(group) }
        }
        footer({ "新建分组" }) { state.collections.editGroup() }
    }

    /** 分组列表仅呈现类型、直属子组数和去重成员数。 */
    private fun ViewContainer<*, *>.groupEntry(group: WardrobeGroup) = wardrobeOption({ group.name },
        subtitle = { "${group.kind.label} · ${group.childCount} 个子分组 · ${group.memberCount} 件衣物" },
        folder = true) { state.collections.openGroup(group.id) }

    /** 编辑普通分组，或确认由搭配页预填的套装名称和成员。 */
    private fun ViewContainer<*, *>.groupEditor() {
        val collection = state.collections
        val fromSuggestion = collection.suggestedPieces.isNotEmpty()
        groupHeader({ if (fromSuggestion) "存为套装" else if (collection.draft.id == null) "新建分组" else "编辑分组" })
        scrolled {
            error()
            space(16f)
            vif({ collection.draft.parentId != null }) {
                label({ "上级分组 · ${collection.draft.parentId?.let(collection::groupPath).orEmpty()}" }, muted = true)
            }
            input(if (fromSuggestion) "套装名称" else "分组名称", { collection.draft.name }, "例如 周末搭配") {
                collection.draft = collection.draft.copy(name = it)
            }
            if (fromSuggestion) each({ collection.suggestedPieces }) { piece ->
                label({ "${piece.position.label} · ${piece.garment.name}" })
            }
            if (!fromSuggestion && collection.draft.id == null) row {
                for (kind in GroupKind.entries) action({ kind.label }, active = { collection.draft.kind == kind }) {
                    collection.draft = collection.draft.copy(kind = kind)
                }
            }
        }
        footer({ if (state.busy) "正在保存…" else if (fromSuggestion) "保存套装" else "保存分组" }) { collection.saveGroup() }
    }

    /** 下钻时用节点 ID 恢复相应滚动位置，显示直接和继承来源。 */
    private fun ViewContainer<*, *>.groupDetail() {
        val collection = state.collections
        groupHeader({ collection.currentGroup?.name.orEmpty() }, more = true)
        each({ listOf(collection.groupId) }) { displayId ->
            View {
                attr { flex(1f); flexDirectionColumn(); width(viewport()) }
                scrolled(initialOffset = collection.offset(displayId), onOffset = { collection.recordOffset(displayId, it) }) {
                    groupDetailContents(displayId)
                }
            }
        }
        vif({ collection.currentGroup?.kind == GroupKind.OUTFIT }) {
            View {
                attr { flexDirectionColumn(); padding(12f); backgroundColor(Color(state.theme.card)) }
                action({ "记穿" }, primary = true, fullWidth = true) {
                    collection.currentGroup?.let { state.wear.start(Screen.GROUP_DETAIL, outfit = it) }
                }
                space(6f)
                action({ "选择衣物" }, fullWidth = true) { collection.chooseItems(SelectFor.MEMBERS) }
            }
        }
        vif({ collection.currentGroup?.kind != GroupKind.OUTFIT }) {
            footer({ "选择衣物" }) { collection.chooseItems(SelectFor.MEMBERS) }
        }
    }

    /** 由固定的纵向容器承载分组滚动主体，避免同屏换组时复用旧列表高度。 */
    private fun ViewContainer<*, *>.groupDetailContents(displayId: Long?) {
        val collection = state.collections
        error()
        space(16f)
        vif({ (collection.currentGroup?.path?.size ?: 0) > 1 }) {
            column {
                label({ collection.currentGroup?.pathLabel.orEmpty() }, 14f, muted = true)
                row {
                    each({ collection.currentGroup?.path.orEmpty().dropLast(1) }) { node ->
                        action({ node.name }, tag = true, description = { "返回分组 ${node.name}" }) { collection.openGroup(node.id) }
                    }
                }
            }
        }
        label({ collection.currentGroup?.let { "第 ${it.path.size} 层 · ${it.kind.label}" }.orEmpty() }, 13f, muted = true)
        space(18f)
        vif({ (collection.currentGroup?.childCount ?: 0) > 0 }) {
            label({ "子分组" }, 20f, heading = true)
        }
        each({ collection.groups.filter { it.parentId == displayId } }) { child -> groupEntry(child) }
        vif({ collection.currentGroup?.let { it.kind == GroupKind.COLLECTION && it.path.size < GROUP_DEPTH_LIMIT } == true }) {
            action({ "新建子分组" }, tag = true) { collection.editGroup(parentId = collection.groupId) }
        }
        space(18f)
        label({ "衣物 · ${collection.memberTotal} 件" }, 20f, heading = true)
        space(8f)
        vif({ collection.currentGroup?.kind != GroupKind.OUTFIT }) {
            row {
                action({ "全部成员" }, active = { !collection.directOnly }) { collection.displayMembers(false) }
                action({ "仅直接成员" }, active = { collection.directOnly }) { collection.displayMembers(true) }
            }
        }
        vif({ collection.members.isEmpty() }) {
            label({ if (collection.directOnly) "本组还没有直接加入的衣物。" else "还没有衣物。点「选择衣物」开始添加。" }, muted = true)
        }
        each({ collection.members }) { item -> groupMemberCard(item, displayId) }
        vif({ collection.members.size < collection.memberTotal }) {
            action({ "加载更多成员" }, fullWidth = true) { collection.displayMembers(more = true) }
        }
    }

    /** 一张成员卡片只保留打开档案和更多操作两个独立触控区。 */
    private fun ViewContainer<*, *>.groupMemberCard(item: GroupMember, displayId: Long?) = View {
        val collection = state.collections
        val outfit = collection.currentGroup?.kind == GroupKind.OUTFIT
        val inherited = item.sources.filterNot { it == displayId }
        val summary = when {
            outfit && item.slot.isNotBlank() -> "搭配位置 · ${item.slot}"
            outfit -> "搭配位置未填写"
            item.direct && inherited.isEmpty() -> "直接加入"
            item.direct -> "直接加入 · 另有 ${inherited.size} 个来源"
            else -> inherited.firstOrNull()?.let { "来自 ${collection.groupPath(it)}" } ?: "来自子分组"
        }
        attr {
            flexDirectionRow(); alignItemsCenter()
            padding(14f); marginBottom(14f); borderRadius(state.theme.radius + 6f)
            backgroundColor(Color(state.theme.card))
            border(Border(1f, BorderStyle.SOLID, Color(state.theme.edge)))
        }
        View {
            attr {
                flex(1f); flexDirectionRow(); alignItemsCenter(); minHeight(70f)
                accessibility("${item.name} · $summary")
            }
            View {
                attr {
                    size(60f, 68f); marginRight(14f); overflow(true)
                    borderRadius(state.theme.radius); backgroundColor(Color(state.theme.background))
                }
                if (item.cover == null) {
                    Image {
                        attr {
                            absolutePosition(top = 0f, right = 0f, bottom = 0f, left = 0f)
                            resizeContain(); src("wardrobe://member-placeholder"); accessibility("无照片")
                        }
                    }
                } else {
                    photo({ item.cover }, 68f, true, { "${item.name}的封面" })
                }
            }
            View {
                attr { flex(1f); flexDirectionColumn() }
                label({ item.name }, 16f, bold = true)
                space(5f)
                View {
                    attr { flexDirectionRow(); alignItemsCenter() }
                    Image {
                        attr {
                            size(17f, 17f); marginRight(6f); resizeContain()
                            src("wardrobe://member-source"); tintColor(Color(state.theme.muted))
                        }
                    }
                    View {
                        attr { flex(1f); flexDirectionColumn() }
                        label({ summary }, 13f, muted = true, limit = 2)
                    }
                }
            }
            event { click { state.detail(item.garmentId) } }
        }
        View {
            attr {
                size(48f, 48f); marginLeft(12f); allCenter()
                borderRadius(state.theme.radius + 4f); backgroundColor(Color(state.theme.background))
                accessibility("更多衣物操作 · ${item.name}")
            }
            Text {
                attr {
                    text("⋯"); fontSize(22f * fontScale, false); useDpFontSizeDim()
                    color(Color(state.theme.text))
                }
            }
            event { click { collection.showMemberMenu(item) } }
        }
    }

    /** 从成员卡片打开按衣物限定的来源、搭配及移出操作。 */
    private fun ViewContainer<*, *>.memberOptions() = overlay {
        val collection = state.collections
        val item = collection.memberMenuItem ?: return@overlay
        label({ item.name }, 20f, heading = true)
        space(10f)
        wardrobeOption({ "查看成员来源" }) {
            collection.showMemberMenu(null)
            collection.showSources(item)
        }
        if (collection.currentGroup?.kind == GroupKind.OUTFIT) {
            wardrobeOption({ "设置搭配位置" }) {
                collection.showMemberMenu(null)
                collection.editSlot(item)
            }
        }
        if (item.direct) {
            wardrobeOption({ "从本组移出" }) {
                collection.showMemberMenu(null)
                state.confirmation = Confirmation(
                    "移出本组？", "其他来源和原衣物会保留。", "确认移出"
                ) { collection.removeDirect(item) }
            }
        }
        action({ "返回" }) { collection.showMemberMenu(null) }
    }

    /** 将编辑、移动和删除收在详情的更多菜单中。 */
    private fun ViewContainer<*, *>.groupOptions() = overlay {
        val collection = state.collections
        label({ "管理分组" }, 20f, heading = true)
        space(8f)
        wardrobeOption({ "编辑分组" }) {
            collection.showGroupMenu(false)
            collection.currentGroup?.let { collection.editGroup(it) }
        }
        wardrobeOption({ "移动分组" }) { collection.showGroupMenu(false); collection.editParent() }
        wardrobeOption({ "删除分组" }) { collection.showGroupMenu(false); collection.requestGroupDelete() }
        action({ "返回" }) { collection.showGroupMenu(false) }
    }

    /** 展开记录了该衣物的全部来源，每条路径可回到对应节点。 */
    private fun ViewContainer<*, *>.groupSources() {
        val collection = state.collections
        groupHeader({ "成员来源" })
        scrolled {
            error()
            label({ collection.sourceMember?.name.orEmpty() }, 20f, bold = true)
            each({ collection.sourceMember?.sources.orEmpty() }) { id ->
                action({ collection.groupPath(id) }, fullWidth = true) { collection.openGroup(id) }
            }
        }
    }

    /** 仅为叶节点提供实际删除操作，有子组时解释如何继续。 */
    private fun ViewContainer<*, *>.groupDeleteConfirmation() = overlay {
        if ((state.collections.currentGroup?.childCount ?: 0) > 0) {
            column {
                label({ "该分组还有子分组" }, 21f, bold = true)
                label({ "请先移动或删除子分组，再删除此分组。" })
                action({ "返回" }) { state.collections.cancelGroupDelete() }
            }
        } else {
            column {
                label({ "删除这个分组？" }, 21f, bold = true)
                label({ "衣物及照片仍保留在衣柜。" })
                row {
                    action({ "取消" }) { state.collections.cancelGroupDelete() }
                    action({ "确认删除分组" }, primary = true) { state.collections.deleteGroup() }
                }
            }
        }
    }

    private fun ViewContainer<*, *>.outfitSlot() {
        val collection = state.collections
        header({ "搭配位置" })
        scrolled {
            error()
            label({ collection.slotMember?.name.orEmpty() }, 18f, bold = true)
            input("搭配位置", { collection.slotText }, "例如 上衣、下装、鞋") { collection.slotText = it }
        }
        footer({ "保存位置" }) { collection.saveSlot() }
    }

    /** 展示可搜索的照片多选，并区分继承但尚未直接映射的衣物。 */
    private fun ViewContainer<*, *>.garmentSelection() {
        val collection = state.collections
        groupHeader({ "选择衣物" })
        scrolled {
            space(14f)
            input("搜索候选衣物", { collection.query }, "输入名称关键字", change = collection::searchChoices)
            error()
            vif({ collection.choicesLoading }) { label({ "正在读取衣物…" }, muted = true) }
            vif({ collection.choicesFailed }) { action({ "重新读取衣物" }) { collection.loadChoices() } }
            vif({ !collection.choicesLoading && !collection.choicesFailed && collection.choices.isEmpty() }) {
                label({ "没有匹配的衣物。" }, muted = true)
            }
            each({
                val columns = WardrobeGrid.columns(viewport(), fontScale, state.preferredColumns)
                val width = WardrobeGrid.cardWidth(viewport(), columns)
                collection.choices.chunked(columns).map { it to width }
            }) { (items, width) ->
                row {
                    for ((index, item) in items.withIndex()) View {
                        val chosen = { item.id in collection.selection }
                        attr {
                            width(width); minHeight(48f); marginBottom(8f)
                            if (index < items.lastIndex) marginRight(WardrobeGrid.GUTTER)
                            flexDirectionColumn(); borderRadius(state.theme.radius); overflow(true)
                            backgroundColor(Color(state.theme.card))
                            border(Border(if (chosen()) 2f else 1f, BorderStyle.SOLID,
                                Color(if (chosen()) state.theme.accent else state.theme.edge)))
                            accessibility("${item.name} · ${if (chosen()) "已选" else "未选"}")
                        }
                        photo({ item.photos.firstOrNull() }, width * 0.78f, true, { item.name })
                        View {
                            attr { flexDirectionColumn(); padding(10f) }
                            label({ item.name }, 14f, bold = true, limit = 2)
                            space(4f)
                            label({
                                if (chosen()) "✓ 已选"
                                else if (collection.inheritedSources[item.id].orEmpty().any { it != collection.groupId }) "来自子分组 · 未直接选"
                                else "未选"
                            }, 13f, muted = true)
                        }
                        event { click { collection.toggleChoice(item.id) } }
                    }
                }
            }
            vif({ !collection.choicesLoading && !collection.choicesFailed && collection.choices.size < collection.choiceCount }) {
                action({ "加载更多衣物" }) { collection.loadChoices(more = true) }
            }
        }
        footer({
            val verb = if (collection.purpose == SelectFor.STYLE) "设置主风格" else "确认"
            "$verb · 已选 ${collection.selection.size} 件"
        }) {
            if (collection.purpose == SelectFor.STYLE) state.editMainStyle(bulk = true) else collection.confirmSelection()
        }
    }

    /** 用单列选择项、图形和文字图例承载统计，避免窄屏的密集横排。 */
    private fun ViewContainer<*, *>.statistics() {
        val statistics = state.statistics
        groupHeader({ "衣柜统计" })
        scrolled(initialOffset = statistics.chartOffset, onOffset = { statistics.chartOffset = it }) {
            space(12f)
            wardrobeOption({ "统计范围" }, { statistics.scopeLabel() },
                description = { "统计范围 · ${statistics.scopeLabel()}" }) { statistics.choose(StatisticsPicker.SCOPE) }
            wardrobeOption({ "统计类别" }, { statistics.report?.brandName ?: statistics.query.dimension.label },
                description = { "统计类别 · ${statistics.report?.brandName ?: statistics.query.dimension.label}" }) {
                statistics.choose(StatisticsPicker.DIMENSION)
            }
            vif({ !statistics.query.dimension.countsOnly }) {
                wardrobeOption({ "统计指标" }, { statistics.query.measure.label },
                    description = { "统计指标 · ${statistics.query.measure.label}" }) { statistics.choose(StatisticsPicker.MEASURE) }
            }
            vif({ statistics.query.dimension == StatisticsDimension.STYLE }) {
                action({ "批量设置主风格" }, fullWidth = true) {
                    state.collections.chooseItems(SelectFor.STYLE, statistics.query.group)
                }
                space(8f)
            }
            vif({ statistics.loading }) {
                space(12f)
                label({ "正在读取统计…" }, muted = true)
            }
            vif({ statistics.problem.isNotEmpty() }) {
                label({ statistics.problem })
                action({ "重新读取统计" }) { statistics.load() }
            }
            each({ if (statistics.loading) emptyList() else listOfNotNull(statistics.report) }) { report ->
                View {
                    attr { flexDirectionColumn() }
                    val query = statistics.query
                    val comparison = query.dimension == StatisticsDimension.GROUP
                    space(8f)
                    if (report.items.isEmpty()) {
                        label({ "当前范围没有衣物。" }, 17f, bold = true)
                    } else if (comparison) {
                        label({ "分支成员包含后代，同件在每个分支内计一次。" }, 14f, muted = true)
                        space(10f)
                        if (report.buckets.isEmpty()) label({ "当前范围没有可对比的子分组。" }, muted = true)
                    } else {
                        if (report.hasValue) View {
                            attr { alignItemsCenter() }
                            statisticsDonut(report, query)
                        }
                        else {
                            label({ report.total }, 22f, bold = true)
                            label({
                                if (query.measure == StatisticsMeasure.AMOUNT) {
                                    if (report.total == "—") "当前范围没有金额记录。" else "已记录金额为零。"
                                } else "当前范围没有符合条件的记穿次数。"
                            }, muted = true)
                            space()
                        }
                    }
                    if (query.measure == StatisticsMeasure.AMOUNT && report.items.isNotEmpty()) {
                        label({ "尾款待补录 ${report.incompletePrice} 件 · 未填价格 ${report.missingPrice} 件" }, 14f, muted = true)
                        space()
                    }
                    report.buckets.forEachIndexed { index, bucket ->
                        statisticsLegend(bucket, index, comparison)
                    }
                }
            }
        }
    }

    /** 环形使用图例的同一比例，中心文本遵循应用字号。 */
    private fun ViewContainer<*, *>.statisticsDonut(report: StatisticsReport, query: StatisticsQuery) = View {
        val size = (viewport() - 48f).coerceIn(180f, 248f)
        val unit = if (query.dimension.countsOnly) StatisticsMeasure.COUNT.label else query.measure.label
        attr { size(size, size); marginBottom(14f); allCenter() }
        Canvas({
            attr { absolutePosition(0f, 0f, 0f, 0f) }
        }) { context, width, height ->
            val line = 24f
            val radius = minOf(width, height) / 2f - line / 2f - 3f
            if (radius <= 0f) return@Canvas
            val whole = (2 * PI).toFloat()
            context.lineWidth(line)
            var start = (-PI / 2).toFloat()
            report.buckets.forEachIndexed { index, bucket ->
                val sweep = bucket.fraction * whole
                if (sweep > 0f) {
                    val gap = if (sweep >= whole - 0.0001f) 0f else minOf(0.016f, sweep * 0.12f)
                    context.beginPath()
                    context.strokeStyle(Color(statisticsColor(index)))
                    context.arc(width / 2f, height / 2f, radius, start + gap, start + sweep - gap, false)
                    context.stroke()
                    start += sweep
                }
            }
        }
        Text {
            attr {
                val textSize = (26f * fontScale).coerceAtMost(size * 1.12f / report.total.length.coerceAtLeast(6))
                width(size - 58f)
                text(report.total); textAlignCenter(); fontSize(textSize, false); useDpFontSizeDim()
                lineHeight(textSize * 1.35f); fontWeightBold(); color(Color(state.theme.text))
            }
        }
        label({ unit }, 13f, muted = true)
    }

    /** 图例文字提供与图形相同的信息，并作为明细入口。 */
    private fun ViewContainer<*, *>.statisticsLegend(bucket: StatisticsBucket, index: Int, comparison: Boolean) {
        val statistics = state.statistics
        val amount = listOf(bucket.value, bucket.share).filter { it.isNotEmpty() }.joinToString(" · ")
        View {
            attr { flexDirectionColumn(); marginBottom(8f) }
            View {
                attr {
                    flexDirectionRow(); alignItemsCenter(); minHeight(48f); padding(10f)
                    borderRadius(state.theme.radius); backgroundColor(Color(state.theme.card))
                    border(Border(1f, BorderStyle.SOLID, Color(state.theme.edge)))
                    accessibility("${bucket.label} · $amount")
                }
                View {
                    attr {
                        size(12f, 12f); borderRadius(6f); marginRight(10f)
                        backgroundColor(Color(if (comparison) state.theme.accent else statisticsColor(index)))
                    }
                }
                View {
                    attr { flex(1f); flexDirectionColumn(); paddingRight(6f) }
                    label({ bucket.label }, 15f, bold = true)
                    label({ amount }, 13f, muted = true)
                }
                label({ "›" }, 19f, muted = true)
                event {
                    click {
                        if (comparison && bucket.target != null) statistics.openBranch(bucket.target)
                        else statistics.openDetails(bucket)
                    }
                }
            }
            if (comparison && bucket.fraction > 0f) View {
                attr {
                    height(5f); width((viewport() - 32f) * bucket.fraction); marginTop(3f)
                    backgroundColor(Color(state.theme.accent)); borderRadius(2f)
                }
            }
        }
    }

    /** 统计色板沿用主题主色，并补充可配合文字图例辨认的类别色。 */
    private fun statisticsColor(index: Int): Long {
        val colors = listOf(state.theme.accent, 0xFFAA6F36, 0xFF517A9A, 0xFF956984, 0xFF567C6C, 0xFF8D7843)
        return colors[index % colors.size]
    }

    /** 选择完整分组路径、分类和指标。单列在窄屏仍可显示长名称。 */
    private fun ViewContainer<*, *>.statisticsPicker() {
        val statistics = state.statistics
        groupHeader({ statistics.picker.label })
        scrolled {
            space(12f)
            when (statistics.picker) {
                StatisticsPicker.SCOPE -> {
                    wardrobeOption({ "全衣柜" }) { statistics.chooseGroup(null) }
                    each({ statistics.directory }) { group ->
                        wardrobeOption({ group.pathLabel }, { group.kind.label }, folder = true) { statistics.chooseGroup(group.id) }
                    }
                }
                StatisticsPicker.DIMENSION -> for (dimension in StatisticsDimension.entries) {
                    wardrobeOption({ dimension.label }) { statistics.chooseDimension(dimension) }
                }
                StatisticsPicker.MEASURE -> for (measure in StatisticsMeasure.entries) {
                    wardrobeOption({ measure.label }) { statistics.chooseMeasure(measure) }
                }
            }
        }
    }

    /** 用衣物快照读取统计明细，支持品牌细分、记穿排序及成本排序。 */
    private fun ViewContainer<*, *>.statisticsDetails() {
        val statistics = state.statistics
        groupHeader({ statistics.selected?.label ?: "衣物明细" })
        scrolled(initialOffset = statistics.detailOffset, onOffset = { statistics.detailOffset = it }) {
            space(12f)
            label({ "${statistics.selected?.items?.size ?: 0} 件衣物" }, 18f, bold = true)
            vif({ statistics.query.dimension == StatisticsDimension.BRAND && statistics.query.brand == null &&
                statistics.selected?.target != null }) {
                action({ "查看品牌分类" }, fullWidth = true) { statistics.selected?.target?.let(statistics::openBrand) }
                space()
            }
            error()
            vif({ statistics.loading }) { label({ "正在更新明细…" }, muted = true) }
            vif({ statistics.problem.isNotEmpty() }) {
                label({ statistics.problem })
                action({ "重新读取统计" }) { statistics.load() }
            }
            row {
                for (order in StatisticsOrder.entries) {
                    action({ order.label }, active = { statistics.order == order }) { statistics.orderBy(order) }
                }
            }
            each({ statistics.details().take(statistics.detailLimit) }) { item ->
                wearRow(item.name, item.cover, {
                    "${item.price.description()} · ${item.wear} 次 · ${wearCostLabel(item.price.total, item.wear)}"
                }, { "›" }) { state.detail(item.id) }
            }
            vif({ !statistics.loading && statistics.details().isEmpty() }) { label({ "这个类别暂无衣物。" }, muted = true) }
            vif({ statistics.detailLimit < (statistics.selected?.items?.size ?: 0) }) {
                action({ "加载更多衣物" }, fullWidth = true) { statistics.more() }
            }
        }
    }

    /** 主风格使用可随时清除的单行名称，批量写入前展示将更新的衣物件数。 */
    private fun ViewContainer<*, *>.mainStyle() {
        groupHeader({ if (state.bulkMainStyle) "批量设置主风格" else "主风格" })
        scrolled {
            space(14f)
            error()
            if (state.bulkMainStyle) {
                label({ "已选 ${state.collections.selection.size} 件衣物" }, 17f, bold = true)
                space()
            }
            each({ listOf(state.styleInputRevision) }) {
                input("风格名称", { state.mainStyleDraft }, "例如 通勤或复古") { state.mainStyleDraft = it }
            }
            action({ "清除主风格" }) { state.pickMainStyle("") }
            vif({ state.knownMainStyles.isNotEmpty() }) {
                space()
                label({ "已用风格" }, 16f, bold = true)
                space(6f)
                row {
                    each({ state.knownMainStyles }) { style -> action({ style }) { state.pickMainStyle(style) } }
                }
            }
        }
        footer({ if (state.bulkMainStyle) "应用到所选衣物" else "确认主风格" }) { state.confirmMainStyle() }
    }

    private fun ViewContainer<*, *>.spending() {
        val collection = state.collections
        groupHeader({ "购入统计" })
        scrolled {
            error()
            space(16f)
            label({ "统计范围 · ${collection.scopeTitle()}" }, 16f, bold = true)
            row {
                action({ "全衣柜" }, active = { collection.spendingScope == SpendingScope.All }) { collection.openSpending() }
                action({ "选择分组" }, active = { collection.spendingScope is SpendingScope.Groups }) { collection.editSpendingGroups() }
                action({ "手动选衣物" }, active = { collection.spendingScope is SpendingScope.Items }) { collection.chooseItems(SelectFor.SPENDING) }
            }
            panel {
                label({ collection.report?.let { "${it.lines.size} 件衣物" }.orEmpty() }, muted = true)
                label({
                    val report = collection.report
                    when {
                        report == null -> "正在读取金额…"
                        report.lines.isEmpty() -> "当前范围暂无衣物"
                        report.total == null -> "没有金额记录"
                        else -> "已记录金额 ${report.total}"
                    }
                }, 25f, heading = true)
                vif({ collection.report?.known != null }) {
                    label({ "已知购入总价 ${collection.report?.known.orEmpty()}" })
                }
                vif({ (collection.report?.pendingCount ?: 0) > 0 }) {
                    label({ "尾款待补录 ${collection.report?.pendingCount} 件 · 已登记定金 ${collection.report?.pendingDeposits}" })
                }
                vif({ (collection.report?.missingCount ?: 0) > 0 }) {
                    label({ "价格未填 ${collection.report?.missingCount} 件" })
                }
            }
            vif({ collection.report?.lines?.isNotEmpty() == true }) { label({ "购入明细" }, 18f, bold = true) }
            each({ collection.report?.lines.orEmpty() }) { item ->
                action({ "${item.name} · ${item.price.description()}" }, fullWidth = true) { state.detail(item.id) }
            }
        }
    }

    /** 复用路径搜索与勾选组件，选择分组、归属或移动目的地。 */
    private fun ViewContainer<*, *>.groupPicker() {
        val collection = state.collections
        groupHeader({
            when (collection.pickFor) {
                GroupPickFor.SPENDING -> "选择统计分组"
                GroupPickFor.FILTER -> "分组筛选"
                GroupPickFor.GARMENT -> "所属分组"
                GroupPickFor.MOVE -> "移动分组"
            }
        })
        scrolled {
            error()
            space(16f)
            label({
                when (collection.pickFor) {
                    GroupPickFor.GARMENT -> "可直接加入任意层级。上级会包含子分组的衣物。"
                    GroupPickFor.MOVE -> "节点及其子分组会一起移动。"
                    else -> "包含所有子分组，重复衣物只计一次。"
                }
            }, muted = true)
            input("搜索分组", { collection.groupQuery }, "输入名称或完整路径") { collection.groupQuery = it }
            space(12f)
            if (collection.pickFor == GroupPickFor.MOVE) {
                action({ "顶层" }, active = { collection.moveParent == null }, fullWidth = true) { collection.chooseParent(null) }
            }
            vif({ collection.matchingGroups().isEmpty() }) { label({ "没有匹配的分组。" }, muted = true) }
            each({ collection.matchingGroups() }) { group ->
                column {
                    val problem = if (collection.pickFor == GroupPickFor.MOVE) collection.moveProblem(group) else null
                    if (problem != null) label({ "${group.pathLabel} · $problem" }, muted = true)
                    else if (collection.pickFor == GroupPickFor.MOVE) {
                        action({ group.pathLabel }, active = { collection.moveParent == group.id }, fullWidth = true) {
                            collection.chooseParent(group.id)
                        }
                    } else {
                        wardrobeOption({ group.name },
                            subtitle = { if (group.parentId == null) group.kind.label else group.pathLabel },
                            selected = { group.id in collection.selectedGroups },
                            description = { "${group.pathLabel} · ${group.kind.label} · ${if (group.id in collection.selectedGroups) "已选" else "未选"}" },
                            marker = { if (group.id in collection.selectedGroups) "✓" else "○" },
                            folder = true) { collection.toggleGroup(group.id) }
                    }
                    space(6f)
                }
            }
        }
        footer({ if (collection.pickFor == GroupPickFor.MOVE) "确认移动" else "确认 · 已选 ${collection.selectedGroups.size} 组" }) {
            collection.confirmGroupPicker(state::setDraftGroups)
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
            row {
                action({ "分组" }) { state.collections.openGroups() }
                action({ "购入统计" }) { state.collections.openSpending() }
            }
            row {
                action({ "穿搭日历" }) { state.wear.open() }
                action({ "衣柜统计" }) { state.statistics.open() }
            }
            space(10f)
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
                each({ (state.filter.brands + state.filter.series).toList() }) { id ->
                    val brand = state.brands.firstOrNull { it.id == id }
                    action({
                        (brand?.parentId?.let { state.brandName(it) + " › " }.orEmpty()) + state.brandName(id) + " ×"
                    }, tag = true) { state.updateFilter(state.filter.copy(brands = state.filter.brands - id, series = state.filter.series - id)) }
                }
                each({ state.filter.groups.toList() }) { id ->
                    action({ state.collections.groupPath(id).ifBlank { "分组" } + " ×" }, tag = true) {
                        state.updateFilter(state.filter.copy(groups = state.filter.groups - id))
                    }
                }
                vif({ state.filter.activeFacets > 0 }) { action({ "清除筛选" }) { state.clearSearch() } }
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
                vif({ state.filter.activeFacets == 0 && state.filter.keyword.isNotBlank() }) {
                    action({ "清除搜索" }) { state.clearKeyword() }
                }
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
            action({ state.filter.sort.caption(state.filter.sortDescending) + " ▾" }) { state.openSort() }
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
            vif({ state.filter.sort == CatalogSort.GROUP }) {
                label({ state.garmentGroupPaths[item.id] ?: "未分组" }, 13f, muted = true)
            }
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
            action({ "帮我搭" }, primary = true, fullWidth = true) { state.suggestions.open(item) }
            action({ if (item.photos.isEmpty()) "添加照片" else "管理相册 · ${item.photos.size} 张" }, fullWidth = true) { state.album() }
            space()
            label({ item.name }, 28f, heading = true)
            label({ state.categoryPath(item.categoryId) }, muted = true)
            label({ "品牌 · ${state.brandName(item.brandId)}" }, 14f)
            label({ "品牌分类 · ${state.brandName(item.seriesId)}" }, 14f)
            label({ "主风格 · ${item.mainStyle ?: "未标注"}" }, 14f)
            action({ "所属分组" }, fullWidth = true) { state.collections.editGarmentGroups(item.id) }
            space(8f)
            panel {
                field("尺码", item.size ?: "未填写")
                label({ "穿着次数" }, 14f, bold = true, muted = true)
                label({ "${state.selected?.wearCount ?: 0} 次" }, 23f, bold = true)
                label({ "无日期累计 ${state.wear.history.undated} 次 · 已记日期 ${state.wear.history.dates.size} 天" }, 14f, muted = true)
                label({ "单次穿着成本 · ${wearCostLabel(state.selected?.price?.total, state.selected?.wearCount ?: 0)}" }, 16f)
                space(6f)
                row {
                    action({ "＋1" }) { state.changeWearCount(WearCountChange.Increment) }
                    action({ "−1" }) { state.changeWearCount(WearCountChange.Decrement) }
                    action({ "输入次数" }) { state.openWearEditor() }
                }
                row {
                    action({ "记穿" }) { state.selected?.let { state.wear.start(Screen.DETAIL, item = it) } }
                    action({ "穿着历史" }) { state.go(Screen.WEAR_HISTORY) }
                }
                action({ "搭过哪些" }, fullWidth = true) { state.openWearMatches() }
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
    /** 日历以可达日期为主，较窄窗口使用五日条和系统日期选择器。 */
    private fun ViewContainer<*, *>.wearCalendar() {
        val wear = state.wear
        groupHeader({ "穿搭日历" })
        scrolled {
            space(12f)
            error()
            row {
                action({ "上个月" }) { wear.month(-1) }
                action({ "今天" }) { wear.open() }
                action({ "下个月" }) { wear.month(1) }
            }
            label({ "${wear.day.take(4)}年${wear.day.substring(5, 7).toInt()}月" }, 22f, heading = true)
            space(8f)
            if (viewport() >= 418f && fontScale <= 1.3f) {
                View {
                    attr { flexDirectionRow() }
                    "一二三四五六日".forEach { weekday ->
                        View {
                            attr { width((viewport() - 32f) / 7f); alignItemsCenter() }
                            label({ weekday.toString() }, 12f, muted = true)
                        }
                    }
                }
                each({ wearMonthRows(wear.day) }) { dates -> wearDays(dates, 7) }
            } else {
                each({ listOf((-2..2).map { stepWearDay(wear.day, it) }.distinct()) }) { dates -> wearDays(dates, 5) }
            }
            space(16f)
            label({ wear.day + if (wear.day == wear.today()) " · 今天" else "" }, 20f, heading = true)
            space(7f)
            action({ "选择日期" }, fullWidth = true) { wear.chooseDay() }
            space(12f)
            vif({ wear.page.entries.isEmpty() }) { label({ "这一天还没有穿搭记录。" }, 15f, muted = true) }
            each({ wear.page.entries }) { entry ->
                wearRow(entry.title, entry.items.firstOrNull()?.cover,
                    { "${if (entry.status == WearStatus.WORN) "已穿" else "计划"} · ${entry.items.size} 件衣物" },
                    { "›" }) { wear.inspect(entry) }
            }
        }
        vif({ wear.notice.isNotEmpty() }) {
            View {
                attr { paddingLeft(16f); paddingRight(16f); paddingTop(8f); backgroundColor(Color(state.theme.card)) }
                row {
                    label({ wear.notice }, 14f, bold = true)
                    vif({ wear.receipt != null }) { action({ "撤销" }, strongBorder = true) { wear.undo() } }
                }
            }
        }
        footer({ if (wear.day < wear.today()) "补记穿着" else if (wear.day > wear.today()) "安排穿搭" else "记穿" }) {
            wear.start(Screen.WEAR_CALENDAR)
        }
    }

    /** 每个日期拥有独立触控区域，空格只用于对齐星期。 */
    private fun ViewContainer<*, *>.wearDays(dates: List<String>, columns: Int) = View {
        attr { flexDirectionRow(); marginBottom(7f) }
        val step = (viewport() - 32f) / columns
        for (date in dates) {
            View {
                attr { width(step); paddingLeft(3f); paddingRight(3f) }
                if (date.isNotEmpty()) View {
                    val wear = state.wear
                    val status = { wear.page.marks[date].orEmpty() }
                    attr {
                        minHeight(48f); allCenter(); flexDirectionColumn()
                        backgroundColor(Color(if (wear.day == date) state.theme.accent else state.theme.card))
                        borderRadius(state.theme.radius)
                        border(Border(1f, BorderStyle.SOLID, Color(state.theme.edge)))
                        accessibility(date + when {
                            WearStatus.WORN in status() -> " · 已穿"
                            WearStatus.PLANNED in status() -> " · 计划"
                            else -> ""
                        })
                    }
                    Text {
                        attr {
                            text(date.takeLast(2).toInt().toString()); fontSize(14f * fontScale, false)
                            useDpFontSizeDim(); color(Color(if (wear.day == date) 0xFFFFFFFF else state.theme.text))
                        }
                    }
                    vif({ status().isNotEmpty() }) {
                        Text {
                            attr {
                                text(if (WearStatus.WORN in status()) "已穿" else "计划")
                                fontSize(10f * fontScale, false); useDpFontSizeDim()
                                color(Color(if (wear.day == date) 0xFFFFFFFF else state.theme.muted))
                            }
                        }
                    }
                    event { click { wear.open(date) } }
                }
            }
        }
    }

    /** 卡片内共用原衣物封面，选择和打开操作均由整行承载。 */
    private fun ViewContainer<*, *>.wearRow(
        name: String, cover: GarmentPhoto?, subtitle: () -> String, marker: () -> String, open: (() -> Unit)?,
    ) = View {
        attr {
            flexDirectionRow(); alignItemsCenter(); padding(12f); marginBottom(10f)
            borderRadius(state.theme.radius + 4f); backgroundColor(Color(state.theme.card))
            border(Border(1f, BorderStyle.SOLID, Color(state.theme.edge)))
            accessibility("$name · ${subtitle()}" + if (marker() == "✓") " · 已选" else "")
        }
        View {
            attr { size(52f, 58f); marginRight(12f); overflow(true); borderRadius(state.theme.radius) }
            if (cover != null) photo({ cover }, 58f, true, { "$name 的封面" })
            else Image {
                attr { absolutePosition(0f, 0f, 0f, 0f); resizeContain(); src("wardrobe://member-placeholder") }
            }
        }
        View {
            attr { flex(1f); flexDirectionColumn() }
            label({ name }, 16f, bold = true)
            label(subtitle, 13f, muted = true)
        }
        View { attr { marginLeft(8f) }; label(marker, 18f, bold = true) }
        if (open != null) event { click { open() } }
    }

    /** 显示一次确认的日期和所选衣物以及逐件的计数影响。 */
    private fun ViewContainer<*, *>.wearDraft() {
        val wear = state.wear
        groupHeader({
            val draft = wear.draft
            when {
                draft?.status == WearStatus.PLANNED -> "安排穿搭"
                draft != null && draft.day < wear.today() -> "补记穿着"
                else -> "记穿"
            }
        })
        scrolled {
            space(12f)
            error()
            vif({ wear.title.isNotBlank() }) { label({ wear.title }, 22f, heading = true); space(10f) }
            action({ "穿搭日期 · ${wear.draft?.day.orEmpty()}" }, fullWidth = true) { wear.chooseDraftDay() }
            vif({ wear.unavailable.isNotEmpty() }) {
                space(10f)
                panel {
                    label({ "已移除的衣物" }, 16f, bold = true)
                    label({ wear.unavailable.joinToString("、") }, 14f)
                    label({ "可从下方另选衣物。" }, 13f, muted = true)
                }
            }
            vif({ wear.canTogglePlan() }) {
                space(8f)
                action({ if (wear.draft?.status == WearStatus.PLANNED) "切换为已穿" else "改为计划" }) { wear.togglePlan() }
            }
            space(14f)
            label({ "所选衣物 · ${wear.draft?.keys?.size ?: 0} 件" }, 19f, heading = true)
            space(5f)
            label({ if (wear.draft?.status == WearStatus.PLANNED) "确认已穿后才计次数。" else "同件衣物同一天只计一次。" }, 14f, muted = true)
            space(10f)
            input("搜索衣物", { wear.query }, "按名称查找", showTitle = false) { wear.search(it) }
            space(12f)
            vif({ wear.choices().isEmpty() }) { label({ "没有可选衣物。" }, muted = true) }
            each({ wear.choices() }) { item ->
                column {
                    val selected = { item.key in wear.draft?.keys.orEmpty() }
                    val credited = { item.key in wear.draft?.fromUndated.orEmpty() }
                    wearRow(item.name, item.cover, {
                        val effect = wear.effects[item.key]
                        when {
                            item.garmentId == null -> "档案已移除"
                            !selected() && effect?.delta == -1 -> "移除后减少 1 次"
                            !selected() -> "未选"
                            wear.draft?.status == WearStatus.PLANNED -> "计划不计次数"
                            credited() -> "沿用旧次数"
                            effect?.delta == 1 -> "增加 1 次"
                            effect?.delta == -1 -> "减少 1 次"
                            effect?.alreadyDated == true -> "同日已计"
                            else -> "总次数不变"
                        }
                    }, { if (selected()) "✓" else "＋" }) { wear.toggleItem(item.key) }
                    vif({ selected() && wear.effects[item.key]?.allowsUndated == true }) {
                        action({ "已计入旧次数" + if (credited()) " · 已选" else "" },
                            active = credited, fullWidth = true,
                            description = { "已计入旧次数 · ${item.name}" }) { wear.toggleCredit(item.key) }
                        space(10f)
                    }
                    vif({
                        selected() && item.garmentId != null && wear.draft?.let {
                            it.status == WearStatus.WORN && it.day < wear.today()
                        } == true && wear.effects[item.key]?.allowsUndated == false
                    }) {
                        label({
                            if (wear.effects[item.key]?.alreadyDated == true) "当天已有穿着记录，继续沿用该日期。"
                            else "没有可转入的无日期累计。"
                        }, 13f, muted = true)
                        space(8f)
                    }
                }
            }
            vif({ wear.more }) { action({ "加载更多衣物" }) { wear.search(wear.query, append = true) } }
        }
        vif({ wear.draft?.keys?.isNotEmpty() == true }) {
            footer({ if (wear.draft?.status == WearStatus.PLANNED) "保存计划" else "确认已穿" }) { wear.save() }
        }
    }

    /** 在来源详情内保留历史快照，支持计划转实穿及删除确认。 */
    private fun ViewContainer<*, *>.wearRecord() {
        val wear = state.wear
        val entry = wear.current ?: return
        groupHeader({ entry.title })
        scrolled {
            space(14f)
            error()
            label({ entry.day + if (entry.status == WearStatus.PLANNED) " · 计划" else " · 已穿" }, 18f, heading = true)
            space(12f)
            for (item in entry.items) {
                val id = item.garmentId
                wearRow(item.name, item.cover, { if (id == null) "档案已移除" else "衣物档案" },
                    { if (id == null) "" else "›" }, id?.let { { state.detail(it) } })
            }
            if (entry.status == WearStatus.PLANNED && entry.day > wear.today()) {
                label({ "到 ${entry.day} 后可确认已穿。" }, muted = true)
            }
            space(12f)
            row {
                action({ "编辑记录" }) { wear.edit() }
                action({ "删除记录" }) { state.confirmWearDelete() }
            }
        }
        if (entry.status == WearStatus.PLANNED && entry.day <= wear.today()) {
            footer({ "确认已穿" }) { wear.edit(confirm = true) }
        }
        if (entry.status == WearStatus.WORN) footer({ "再记一次" }) { wear.reuse() }
    }

    /** 将当前的套装和历史来源分成两个区段，保留页内滚动位置。 */
    private fun ViewContainer<*, *>.wearMatches() {
        val wear = state.wear
        groupHeader({ "搭过哪些" })
        scrolled(initialOffset = wear.matchOffset, onOffset = { wear.matchOffset = it }) {
            space(14f)
            label({ wear.matchSubject?.name.orEmpty() }, 24f, heading = true)
            space(10f)
            error()
            vif({ state.error.isNotEmpty() }) { action({ "刷新结果" }) { wear.retryMatches() } }
            vif({ wear.matchLoading }) { label({ "正在读取搭配…" }, muted = true) }
            space(12f)
            label({ "当前套装" }, 19f, heading = true)
            space(8f)
            vif({ !wear.matchLoading && state.error.isEmpty() && wear.matchOutfits.isEmpty() }) {
                label({ "这件衣物还没有加入套装。" }, muted = true)
            }
            each({ wear.matchOutfits }) { match ->
                wardrobeOption({ match.name }, { match.path }, folder = true,
                    description = { "${match.name} · ${match.path}" }) { state.collections.openMatch(match.id) }
            }
            vif({ wear.moreOutfits }) { action({ "加载更多套装" }) { wear.appendMatches(true) } }
            space(20f)
            label({ "穿过的搭配" }, 19f, heading = true)
            space(8f)
            vif({ !wear.matchLoading && state.error.isEmpty() && wear.matchHistory.isEmpty() }) {
                label({ "这件衣物还没有已穿记录。" }, muted = true)
            }
            each({ wear.matchHistory }) { match ->
                wardrobeOption({ match.title }, { "${match.position.day} · 已穿" },
                    description = { "${match.title} · ${match.position.day} · 已穿" }) { wear.inspectMatch(match) }
            }
            vif({ wear.moreWorn }) { action({ "加载更多已穿记录" }) { wear.appendMatches(false) } }
        }
    }

    /** 推荐页用拼搭照片、证据与独立的锁定／替换入口展示当前草稿。 */
    private fun ViewContainer<*, *>.suggestions() {
        val fitting = state.suggestions
        groupHeader({ "帮我搭" })
        scrolled {
            space(12f)
            label({ "本机推荐 · 已锁定 ${fitting.locked.size} 件" }, 14f, muted = true)
            space(8f)
            label({ "这套搭配" }, 24f, heading = true)
            space(10f)
            row {
                View {
                    attr { flex(1.25f); marginRight(6f) }
                    suggestionCover({ fitting.anchor }, 185f, fixed = true)
                }
                View {
                    attr { flex(1f); flexDirectionColumn() }
                    suggestionCover({ fitting.look.pieces.firstOrNull { it.garment.id != fitting.anchor?.id }?.garment }, 89f)
                    space(7f)
                    suggestionCover({ fitting.look.pieces.filterNot { it.garment.id == fitting.anchor?.id }.getOrNull(1)?.garment }, 89f)
                }
            }
            space(9f)
            vif({ fitting.loading }) { label({ "正在读取衣柜并整理搭配…" }, muted = true) }
            suggestionIssue()
            vif({ !fitting.loading && fitting.options.isNotEmpty() }) {
                panel { label({ fitting.reason }, 15f) }
                label({ "推荐搭配" }, 18f, heading = true)
                space(8f)
                row {
                    each({ fitting.options }) { option ->
                        action({ option.label }, active = { fitting.look == option.look },
                            description = { "${option.label}。${option.reason}" }, strongBorder = true) { fitting.select(option) }
                    }
                }
            }
            vif({ !fitting.loading && fitting.issue.isEmpty() && fitting.options.isEmpty() }) {
                panel {
                    label({ fitting.emptyHint }, 17f, bold = true)
                    space(8f)
                    vif({ fitting.look.pieces.isEmpty() && fitting.anchor != null }) {
                        action({ "选择起点位置" }) { fitting.anchor?.let { fitting.chooseRole(it, Screen.SUGGESTIONS) } }
                    }
                    action({ "查看衣柜" }) { fitting.leave(Screen.HOME) }
                }
            }
            vif({ fitting.unassigned.isNotEmpty() }) {
                action({ "位置待确认 · ${fitting.unassigned.size} 件" }) { fitting.openUnknown(Screen.SUGGESTIONS) }
            }
            space(12f)
            label({ "调整单品" }, 18f, heading = true)
            vif({ fitting.look.complete() && fitting.look.ids == fitting.locked }) {
                label({ "解锁后可换一件。" }, 14f, muted = true)
            }
            each({ fitting.look.pieces }) { item -> suggestionPiece(item) }
        }
        vif({ fitting.look.complete() && fitting.issue.isEmpty() && !fitting.loading }) {
            footer({ "完成搭配" }) { fitting.finish() }
        }
    }

    /** 照片从私有缩略图读取。空白或不可读时底层始终有单品占位。 */
    private fun ViewContainer<*, *>.suggestionCover(get: () -> Garment?, height: Float, fixed: Boolean = false) = View {
        attr {
            height(height); borderRadius(state.theme.radius); justifyContentCenter(); alignItemsCenter()
            backgroundColor(Color(state.theme.card)); accessibility(get()?.name ?: "预留位置")
        }
        column {
            attr { alignItemsCenter(); padding(7f) }
            icon("closet", 24f) { state.theme.muted }
            if (height > 60f) label({ get()?.name ?: "预留位置" }, 13f, muted = true)
        }
        vif({ get()?.photos?.isNotEmpty() == true }) {
            Image {
                attr {
                    absolutePosition(0f, 0f, 0f, 0f); borderRadius(state.theme.radius)
                    get()?.photos?.firstOrNull()?.let { src(state.url(it, true)) }
                    resizeCover()
                }
            }
        }
        if (fixed) View {
            attr {
                absolutePosition(bottom = 8f, left = 8f)
                paddingLeft(9f); paddingRight(9f); paddingTop(4f); paddingBottom(4f)
                borderRadius(state.theme.radius); backgroundColor(Color(state.theme.card))
            }
            label({ "固定起点" }, 13f, bold = true)
        }
    }

    /** 一行单品包含位置、名称与不重叠的操作，窄屏时操作可换行。 */
    private fun ViewContainer<*, *>.suggestionPiece(item: SuggestionPiece) = panel {
        val fitting = state.suggestions
        label({ item.position.label }, 13f, muted = true)
        label({ item.garment.name }, 16f, bold = true)
        if (item.garment.id == fitting.anchor?.id) label({ "固定起点" }, 14f, muted = true)
        else row {
            action({ if (item.garment.id in fitting.locked) "解锁" else "锁定" },
                active = { item.garment.id in fitting.locked },
                description = { "${if (item.garment.id in fitting.locked) "解锁" else "锁定"}${item.garment.name}" }) { fitting.toggleLock(item) }
            vif({ item.garment.id !in fitting.locked }) {
                action({ "换一件" }, strongBorder = true, description = { "替换${item.position.label}" }) { fitting.openReplacement(item) }
            }
            vif({ item.garment.id in fitting.locked }) { label({ "已锁定" }, 13f, muted = true) }
        }
    }

    /** 本地读取失败时可重试，不把错误误作没有衣物。 */
    private fun ViewContainer<*, *>.suggestionIssue() = vif({ state.suggestions.issue.isNotEmpty() }) {
        panel {
            label({ state.suggestions.issue }, 16f, bold = true)
            action({ "重新读取衣柜" }) { state.suggestions.reload() }
        }
    }

    /** 单件替换只列相容位置，预选后由底部动作明确确认。 */
    private fun ViewContainer<*, *>.suggestionReplacement() {
        val fitting = state.suggestions
        groupHeader({ "替换${fitting.replacement?.label.orEmpty()}" })
        scrolled {
            space(12f)
            label({ "给这套换一件" }, 23f, heading = true)
            label({ "当前${fitting.replacement?.label.orEmpty()} · ${fitting.look.pieces.firstOrNull { it.position == fitting.replacement }?.garment?.name.orEmpty()}" }, muted = true)
            label({ "已锁定 ${fitting.look.pieces.filter { it.garment.id in fitting.locked }.joinToString("、") { it.garment.name }}。" }, muted = true)
            space(14f)
            error()
            suggestionIssue()
            each({ listOf(fitting.queryRevision) }) {
                input("搜索${fitting.replacement?.label.orEmpty()}", { fitting.query }, "输入衣物名称", strongBorder = true,
                    clear = fitting::clearSearch, change = fitting::search)
            }
            vif({ fitting.loading }) { label({ "正在读取候选…" }, muted = true) }
            vif({ fitting.unassigned.isNotEmpty() }) {
                action({ "位置待确认 · ${fitting.unassigned.size} 件" }) { fitting.openUnknown(Screen.SUGGESTION_REPLACE) }
            }
            vif({ fitting.candidates.isEmpty() && !fitting.loading && fitting.issue.isEmpty() }) {
                label({ if (fitting.query.isBlank()) "没有可替换的单品。" else "没有匹配的单品。" }, muted = true)
            }
            each({ fitting.candidates.take(fitting.candidateLimit) }) { item ->
                View {
                    attr { flexDirectionRow(); alignItemsCenter(); marginBottom(8f) }
                    View {
                        attr { width(53f); marginRight(8f) }
                        suggestionCover({ item.garment }, 53f)
                    }
                    View {
                        attr { flex(1f) }
                        wardrobeOption({ item.garment.name },
                            { "${item.garment.mainStyle ?: "风格未标注"} · 穿着 ${item.garment.wearCount} 次" },
                            selected = { fitting.candidateId == item.garment.id },
                            description = { "${item.garment.name}${if (fitting.candidateId == item.garment.id) "，已选" else ""}" }) {
                            fitting.preview(item)
                        }
                    }
                }
            }
            vif({ fitting.candidates.size > fitting.candidateLimit }) {
                action({ "加载更多单品" }) { fitting.showMoreCandidates() }
            }
        }
        vif({ fitting.candidateId != null && !fitting.loading }) {
            footer({ "确认替换" }) { state.confirmSuggestionReplacement() }
        }
    }

    /** 不猜测未知种类的穿法，由用户单件确认。 */
    private fun ViewContainer<*, *>.suggestionUnknown() {
        val fitting = state.suggestions
        groupHeader({ "位置待确认" })
        scrolled {
            label({ "为本轮搭配选择位置。衣物档案的原种类会保留。" }, muted = true)
            each({ fitting.unassigned }) { item ->
                wardrobeOption({ item.name }, { state.categoryPath(item.categoryId) }) {
                    fitting.chooseRole(item, Screen.SUGGESTION_UNKNOWN)
                }
            }
            vif({ fitting.unassigned.isEmpty() }) { label({ "待确认的单品已选完。" }, muted = true) }
        }
    }

    /** 为当前样衣指定一个位置；返回即取消。 */
    private fun ViewContainer<*, *>.suggestionPosition() {
        val fitting = state.suggestions
        groupHeader({ "选择搭配位置" })
        scrolled {
            label({ fitting.roleTarget?.name.orEmpty() }, 22f, heading = true)
            for (position in OutfitPosition.entries) wardrobeOption({ position.label }) { fitting.assign(position) }
        }
    }

    /** 查看当前成员并选择原有套装或日历确认入口。 */
    private fun ViewContainer<*, *>.suggestionFinish() {
        val fitting = state.suggestions
        groupHeader({ "完成搭配" })
        scrolled {
            error()
            panel {
                label({ "当前搭配" }, 21f, heading = true)
                each({ fitting.look.pieces }) { item -> label({ "${item.position.label} · ${item.garment.name}" }) }
            }
            wardrobeOption({ "存为套装" }, { "保留每件衣物的位置" }) { state.collections.editSuggestedOutfit(fitting.look) }
            wardrobeOption({ "加入日历计划" }, { "安排想穿的日期" }) { state.wear.startSuggestion(fitting.look, WearStatus.PLANNED) }
            wardrobeOption({ "记一次穿着" }, { "确认成员和日期后记穿" }) { state.wear.startSuggestion(fitting.look, WearStatus.WORN) }
        }
    }

    /** 每个已穿自然日只列一次，入口跳回日历查看全部来源。 */
    private fun ViewContainer<*, *>.wearHistory() {
        val wear = state.wear
        groupHeader({ "穿着历史" })
        scrolled {
            space(14f)
            label({ state.selected?.name.orEmpty() }, 22f, heading = true)
            label({ "无日期累计 ${wear.history.undated} 次" }, muted = true)
            space(12f)
            vif({ wear.history.dates.isEmpty() }) { label({ "还没有带日期的穿着记录。" }, muted = true) }
            each({ wear.history.dates }) { date ->
                wardrobeOption({ date }, { "查看当日已穿来源" }) { wear.open(date) }
            }
        }
    }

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

    /** 单品表单先放必填项，按需展开其他记录，保存入口保持可访问。 */
    private fun ViewContainer<*, *>.editor() {
        header({ if (state.draft?.garment?.id == 0L) "添加衣物" else "编辑衣物" })
        scrolled {
            error()
            input("衣物名称 *", { state.draft?.garment?.name.orEmpty() }, "例如 雾蓝长裙") { text -> state.updateGarment { it.copy(name = text) } }
            error(FormProblem.NAME)
            action({ "种类 · ${state.categoryPath(state.draft?.garment?.categoryId ?: 0)}" }, fullWidth = true) { state.pickType() }
            error(FormProblem.TYPE)
            panel {
                label({ "照片 ${state.draft?.garment?.photos?.size ?: 0}/$GARMENT_PHOTO_LIMIT" }, 18f, bold = true)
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
            editorSection(EditorSection.PROFILE, "档案资料", {
                val item = state.draft?.garment
                listOfNotNull(item?.brandId?.let(state::brandName), item?.seriesId?.let(state::brandName), item?.size, item?.mainStyle).joinToString(" · ")
            }) {
                action({ "品牌 · ${state.brandName(state.draft?.garment?.brandId)}" }) { state.showBrands(BrandMode.PICK_BRAND) }
                vif({ state.draft?.garment?.brandId != null }) {
                    row {
                        action({ "品牌分类 · ${state.brandName(state.draft?.garment?.seriesId)}" }, tag = true) {
                            state.showBrands(BrandMode.PICK_SERIES, state.draft?.garment?.brandId)
                        }
                        action({ "清除品牌" }) { state.updateGarment { it.copy(brandId = null, seriesId = null) } }
                    }
                }
                action({ "主风格 · ${state.draft?.garment?.mainStyle ?: "未标注"}" }) { state.editMainStyle(bulk = false) }
                input("尺码", { state.draft?.garment?.size.orEmpty() }, "例如 M、38、165/84A") { size -> state.updateGarment { it.copy(size = size) } }
            }
            editorSection(EditorSection.PURCHASE, "购入记录", {
                val item = state.draft?.garment
                listOfNotNull(item?.purchasedOn, item?.price?.mode?.takeUnless { it == PriceMode.NONE }?.label).joinToString(" · ")
            }) {
                row {
                    action({ "购入日期 · ${state.draft?.garment?.purchasedOn ?: "未填写"}" }) { state.draftDate() }
                    vif({ state.draft?.garment?.purchasedOn != null }) { action({ "清除日期" }) { state.updateGarment { it.copy(purchasedOn = null) } } }
                }
                error(FormProblem.DATE)
                label({ "价格" }, 18f, bold = true)
                row {
                    for (mode in PriceMode.entries) action({ mode.label }, active = { state.draft?.garment?.price?.mode == mode }) {
                        state.updateGarment { it.copy(price = Price(mode)) }
                    }
                }
                error(FormProblem.PRICE)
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
            }
            editorSection(EditorSection.EXTRAS, "颜色、评分和备注", {
                val item = state.draft?.garment
                listOfNotNull(item?.colors?.takeIf { it.isNotEmpty() }?.joinToString("、") { it.color.label },
                    item?.rating?.let { "$it 星" }, item?.notes?.takeIf(String::isNotBlank)).joinToString(" · ")
            }) {
                label({ state.draft?.garment?.colors.orEmpty().joinToString("、") { it.color.label }.ifEmpty { "颜色未记录" } }, 14f)
                vif({ state.colorStatus.isNotBlank() }) { label({ state.colorStatus }, 14f, muted = true) }
                action({ "编辑颜色" }) { state.go(Screen.COLORS) }
                label({ "喜爱程度 · ${state.draft?.garment?.rating?.let { "${it}星" } ?: "未评分"}" }, 16f, bold = true)
                row {
                    for (star in 1..5) action({ "${star}星" }, active = { (state.draft?.garment?.rating ?: 0) >= star }) {
                        state.updateGarment { it.copy(rating = star) }
                    }
                }
                vif({ state.draft?.garment?.rating != null }) { action({ "清除评分" }) { state.updateGarment { it.copy(rating = null) } } }
                input("备注", { state.draft?.garment?.notes.orEmpty() }, "可记录穿搭或保养信息") { note ->
                    state.updateGarment { it.copy(notes = note) }
                }
            }
        }
        footer({ if (state.busy) "正在保存…" else "保存衣物" }) { state.save() }
    }

    private fun ViewContainer<*, *>.editorSection(
        section: EditorSection,
        title: String,
        summary: () -> String,
        content: ViewContainer<*, *>.() -> Unit,
    ) = panel {
        val expanded = { section in state.expandedEditor }
        action({ "$title · ${if (expanded()) "收起" else "展开"}" }, fullWidth = true) { state.toggleEditorSection(section) }
        vif({ !expanded() && summary().isNotBlank() }) { label(summary, 14f, muted = true, limit = 2) }
        vif(expanded) { column { space(8f); content() } }
    }

    private fun ViewContainer<*, *>.pickCategory() {
        header({ "选择种类" })
        scrolled {
            input("搜索种类", { state.pickerTypeQuery }, "输入种类名称") { state.pickerTypeQuery = it }
            row {
                each({ state.matchingTypes(state.pickerTypeQuery) }) { type ->
                    action({ type.name }, active = { state.draft?.garment?.categoryId == type.id }, tag = true) { state.selectCategory(type.id) }
                }
            }
            vif({ state.matchingTypes(state.pickerTypeQuery).isEmpty() }) { label({ "没有匹配的种类。" }, muted = true) }
        }
        footer({ "新增种类" }) { state.categoryEditor(fromEditor = true) }
    }

    /** 单层衣物种类和品牌分类可在同一顶层目录切换。 */
    private fun ViewContainer<*, *>.categories() {
        header({ "分类" }, back = false)
        error()
        row {
            attr { paddingLeft(16f); paddingRight(16f); paddingTop(8f) }
            action({ "衣物种类" }, active = { !state.brandDirectory }) { state.showDirectory(false) }
            action({ "品牌分类" }, active = { state.brandDirectory }) { state.showDirectory(true) }
        }
        vif({ !state.brandDirectory }) {
            scrolled {
                input("搜索种类", { state.managedTypeQuery }, "输入种类名称") { state.managedTypeQuery = it }
                row {
                    each({ state.matchingTypes(state.managedTypeQuery) }) { type ->
                        action({ type.name }, tag = true) { state.categoryEditor(type) }
                    }
                }
                vif({ state.matchingTypes(state.managedTypeQuery).isEmpty() }) { label({ "没有匹配的种类。" }, muted = true) }
            }
            footer({ "新增种类" }) { state.categoryEditor() }
        }
        vif({ state.brandDirectory }) {
            brandDirectory(managing = true)
            footer({ "添加品牌" }) { state.editBrand() }
        }
    }

    /** 筛选使用分组目录，衣物录入继续使用对应层级的单选页。 */
    private fun ViewContainer<*, *>.brands() {
        val mode = state.brandMode
        val parent = state.brandParent
        header({
            when (mode) {
                BrandMode.FILTER -> "按品牌和分类筛选"
                BrandMode.PICK_BRAND -> "选择品牌"
                else -> "${state.brandName(parent)} · 品牌分类"
            }
        })
        if (mode == BrandMode.FILTER) {
            brandDirectory(managing = false)
            footer({ "完成" }) { state.backFromBrands() }
        } else scrolled {
            space()
            brandSearch(if (parent == null) "搜索品牌" else "搜索当前品牌的分类")
            if (mode == BrandMode.PICK_SERIES) action({ "清除品牌分类" }) {
                state.updateGarment { it.copy(seriesId = null) }
                state.go(Screen.EDIT)
            }
            vif({ state.visibleBrands().isEmpty() }) { label({ "未找到条目" }, muted = true) }
            each({ state.visibleBrands() }) { item ->
                action({ item.name }, fullWidth = true) { state.selectGarmentBrand(item) }
            }
        }
    }

    private fun ViewContainer<*, *>.brandSearch(title: String) {
        each({ listOf(state.brandInputRevision) }) { _ ->
            input(title, { state.brandQuery }, "名称、拼音或首字母", clear = state::clearBrandSearch,
                strongBorder = true, change = state::searchBrands)
        }
    }

    /** 保留来源列表的滚动位置，改名重排时以品牌身份恢复锚点。 */
    private fun ViewContainer<*, *>.brandDirectory(managing: Boolean) = Scroller {
        val scroller = this
        val initialOffset = state.brandListOffset(managing)
        val anchor = state.brandListAnchor(managing)
        var offset = initialOffset
        var restored = false
        attr { flex(1f); width(viewport()); bouncesEnable(false) }
        event {
            contentSizeChanged { _, height ->
                if (!restored && height > 0f && (anchor == null || state.visibleBrandGroups().none { it.brand.id == anchor.id })) {
                    restored = true
                    scroller.setContentOffset(0f, initialOffset)
                }
            }
            scroll {
                if (restored) {
                    offset = it.offsetY.coerceAtLeast(0f)
                    state.rememberBrandListOffset(managing, offset)
                }
            }
        }
        View {
            attr { flexDirectionColumn(); paddingLeft(16f); paddingRight(16f); paddingBottom(20f); width(viewport()) }
            space()
            brandSearch("搜索品牌或分类")
            brandLoadStatus()
            vif({ state.brandLoad == BrandLoad.READY && state.visibleBrandGroups().isEmpty() }) {
                column {
                    label({ "未找到匹配的品牌或分类" }, muted = true)
                    vif({ state.brandQuery.isNotBlank() }) { action({ "清除搜索" }) { state.clearBrandSearch() } }
                }
            }
            each({
                val groups = state.visibleBrandGroups()
                groups.mapIndexed { index, group -> group to (groups.getOrNull(index - 1)?.brand?.letter != group.brand.letter) }
            }) { (group, firstInLetter) ->
                View {
                    var top = 0f
                    attr { flexDirectionColumn() }
                    event {
                        layoutFrameDidChange {
                            top = it.y
                            if (!restored && anchor?.id == group.brand.id) {
                                restored = true
                                scroller.setContentOffset(0f, (top - anchor.inset).coerceAtLeast(0f))
                            }
                        }
                    }
                    if (firstInLetter) {
                        space(20f)
                        label({ group.brand.letter }, 18f, bold = true, heading = true)
                        space(4f)
                    }
                    brandDirectoryRow(group, managing) { state.openBrand(group.brand, top - offset) }
                    View { attr { height(1f); backgroundColor(Color(state.theme.edge)) } }
                }
            }
        }
    }

    private fun ViewContainer<*, *>.brandLoadStatus() {
        vif({ state.brandLoad == BrandLoad.LOADING }) { label({ "正在读取品牌目录…" }, muted = true) }
        vif({ state.brandLoad == BrandLoad.FAILED }) {
            column {
                label({ "品牌目录读取失败" }, bold = true)
                action({ "重试" }) { state.reloadBrands() }
            }
        }
    }

    /** 右侧整选和名称区各有独立的交互节点。大字号时两者上下排列。 */
    private fun ViewContainer<*, *>.brandDirectoryRow(group: BrandGroup, managing: Boolean, open: () -> Unit) = View {
        val brand = group.brand
        val stack = !managing && viewport() < 400f && fontScale > 1.2f
        attr {
            if (stack) { flexDirectionColumn(); alignItemsStretch() }
            else { flexDirectionRow(); alignItemsCenter() }
            backgroundColor(Color(state.theme.card))
        }
        View {
            attr {
                if (!stack) flex(1f)
                minHeight(48f); flexDirectionRow(); alignItemsCenter(); padding(10f)
                accessibility("打开${brand.name}品牌专页")
            }
            View {
                attr {
                    size(34f, 34f); allCenter(); marginRight(10f); borderRadius(state.theme.radius)
                    backgroundColor(Color(state.theme.background))
                }
                label({ brand.letter }, 14f, bold = true, heading = true, centered = true)
            }
            View {
                attr { flex(1f); flexDirectionColumn() }
                label({ brand.name }, 17f, bold = true)
                label({ "${group.seriesCount} 个分类 · ${brand.uses} 件衣物" }, 13f, muted = true)
                if (group.matchedSeries.isNotEmpty()) {
                    label({ group.matchedSeries.joinToString("、", prefix = "匹配 · ") { it.name } }, 13f, muted = true)
                }
            }
            event { click { open() } }
        }
        if (!managing) View {
            attr { paddingLeft(8f); paddingRight(8f); paddingBottom(if (stack) 8f else 0f) }
            action({ state.brandSelectionLabel(brand.id) }, fullWidth = true, strongBorder = true,
                active = { brand.id in state.filterDraft.brandIds },
                description = { "${brand.name} · ${state.brandSelectionLabel(brand.id)}" }) {
                state.toggleBrandFilter(brand)
            }
        }
    }

    /** 品牌专页复用目录条目与引用件数，按来源提供细选或分类管理。 */
    private fun ViewContainer<*, *>.brandDetail() {
        val brand = state.brands.firstOrNull { it.id == state.detailBrandId }
        header({ brand?.name ?: "品牌专页" }, titleWidthLimit = viewport() - 32f)
        scrolled {
            error()
            brandLoadStatus()
            if (brand != null) {
                space()
                if (brand.alias.isNotBlank()) label({ brand.alias }, 15f, muted = true)
                label({ "${state.detailSeries().size} 个分类 · ${brand.uses} 件衣物" }, 14f, muted = true)
                space(8f)
                row {
                    action({ "编辑品牌" }) { state.editBrand(brand) }
                    if (state.brandMode == BrandMode.FILTER) {
                        action({ if (state.managingBrandSeries) "返回品牌筛选" else "管理分类" }) {
                            state.toggleBrandSeriesManagement()
                        }
                    }
                }
                space()
                vif({ state.managingBrandSeries }) {
                    column {
                        label({ "品牌分类" }, 18f, bold = true, heading = true)
                        action({ "添加分类" }) { state.editBrand(parent = brand.id) }
                    }
                }
                vif({ !state.managingBrandSeries }) {
                    column {
                        action({ if (brand.id in state.filterDraft.brandIds) "✓ 全部品牌衣物" else "整选品牌" },
                            active = { brand.id in state.filterDraft.brandIds }) { state.toggleBrandFilter(brand) }
                        label({
                            if (brand.id in state.filterDraft.brandIds) "当前包含未填写品牌分类的衣物。改为细选后，仅包含勾选的分类。"
                            else "可勾选指定分类。未填写分类的衣物只包含在整选范围内。"
                        }, 14f, muted = true)
                    }
                }
                vif({ state.detailSeries().isEmpty() }) { label({ "暂无分类" }, muted = true) }
                each({ state.detailSeries() }) { item ->
                    View {
                        attr { flexDirectionColumn(); paddingTop(8f); paddingBottom(8f) }
                        View { attr { height(1f); backgroundColor(Color(state.theme.edge)) } }
                        space(8f)
                        vif({ state.managingBrandSeries }) {
                            action({ "${item.name} · 编辑" }, fullWidth = true) { state.editBrand(item) }
                        }
                        vif({ !state.managingBrandSeries }) {
                            action({ if (state.isSeriesSelected(item)) "✓ ${item.name}" else item.name }, fullWidth = true,
                                active = { state.isSeriesSelected(item) }) { state.toggleBrandFilter(item) }
                        }
                        vif({ matchingBrandSeries(listOf(item), state.brandQuery).isNotEmpty() }) {
                            label({ "搜索匹配" }, 13f, muted = true)
                        }
                    }
                }
            }
        }
    }

    /** 编辑条目的显示名、别名及用于多音字纠正的拼音。 */
    private fun ViewContainer<*, *>.brandEditor() {
        header({ if (state.brandDraft.parentId == null) "品牌资料" else "品牌分类资料" })
        scrolled {
            space()
            state.brandDraft.parentId?.let { label({ "所属品牌 · ${state.brandName(it)}" }, muted = true) }
            input("名称", { state.brandDraft.name }) { state.brandDraft = state.brandDraft.copy(name = it) }
            error()
            action({ if (state.brandExtraFields) "收起别名与拼音" else "别名与拼音" }) { state.toggleBrandExtraFields() }
            vif({ state.brandExtraFields }) {
                column {
                    input("别名", { state.brandDraft.alias }) { state.brandDraft = state.brandDraft.copy(alias = it) }
                    input("拼音校正", { state.brandDraft.spelling }, "按音节分开，留空自动生成") {
                        state.brandDraft = state.brandDraft.copy(spelling = it)
                    }
                }
            }
            space()
            vif({ state.brandDraft.id != null }) {
                action({ if (state.brandDraft.parentId == null) "删除品牌" else "删除品牌分类" }) {
                    state.brands.firstOrNull { it.id == state.brandDraft.id }?.let(state::confirmDeleteBrand)
                }
            }
        }
        footer({ "保存" }) { state.saveBrand() }
    }

    /** 管理已有分类或新建分类。录入入口继续使用新增种类并返回原草稿。 */
    private fun ViewContainer<*, *>.categoryEditor() {
        val editing = state.categoryDraft.id != null
        header({ if (editing) "管理种类" else "新增种类" })
        scrolled {
            error()
            panel {
                if (editing) {
                    label({ state.managedCategoryCount?.let { "$it 件衣物" } ?: "衣物件数 · 待读取" }, 14f, muted = true)
                }
                space(8f)
                input("种类名称", { state.categoryDraft.name }) { state.categoryDraft = state.categoryDraft.copy(name = it) }
                action({ "保存种类" }, primary = true, fullWidth = true) { state.saveCategory() }
            }
            if (editing) row {
                action({ "删除种类" }) { state.requestDeleteCategory() }
            }
        }
    }

    private fun ViewContainer<*, *>.moveCategory() {
        header({ "迁移衣物" })
        scrolled {
            error()
            label({ "「${state.moving?.name}」仍有关联衣物，请选择接收种类。" })
            vif({ state.categoryRemovalNotice(state.moving?.id).isNotEmpty() }) {
                label({ state.categoryRemovalNotice(state.moving?.id) }, 14f, muted = true)
            }
            space()
            each({ state.categories.filter { it.id != state.moving?.id } }) { category ->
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

    /** 从筛选进入独立种类编辑列表，原筛选草稿由状态层保留。 */
    private fun ViewContainer<*, *>.filterTypeEditor() {
        header({ "编辑种类" })
        scrolled(initialOffset = state.filterTypeEditOffset, onOffset = { state.filterTypeEditOffset = it }) {
            space()
            input("搜索种类", { state.filterTypeEditQuery }, "输入种类名称") { state.filterTypeEditQuery = it }
            row {
                each({ state.matchingTypes(state.filterTypeEditQuery) }) { type ->
                    action({ type.name }, tag = true) { state.categoryEditor(type) }
                }
            }
            vif({ state.matchingTypes(state.filterTypeEditQuery).isEmpty() }) {
                label({ "没有匹配的种类。" }, muted = true)
            }
        }
    }

    /** 按种类、日期、价格和颜色排列筛选，底部保留重置和应用。 */
    private fun ViewContainer<*, *>.filters() {
        header({ "筛选" })
        error()
        scrolled(initialOffset = state.filterOffset, onOffset = { state.filterOffset = it }) {
            panel {
                row {
                    action({ "衣物种类 · 已选 ${state.filterDraft.categoryIds.size} 项 · ${if (state.filterTypesExpanded) "收起" else "展开"}" }) {
                        state.filterTypesExpanded = !state.filterTypesExpanded
                    }
                    action({ "编辑种类" }) { state.editFilterTypes() }
                }
                vif({ state.filterTypesExpanded }) {
                    vif({ state.filterDraft.categoryIds.isNotEmpty() }) {
                        column {
                            label({ "已选种类" }, 14f, bold = true)
                            row {
                                each({ state.categories.filter { it.id in state.filterDraft.categoryIds } }) { type ->
                                    action({ type.name }, active = { true }, tag = true,
                                        description = { "${type.name} · 已选" }) { state.toggleFilterCategory(type) }
                                }
                            }
                        }
                    }
                    each({ listOf(state.filterTypeInputRevision) }) { _ ->
                        input("查找种类", { state.filterTypeQuery }, "输入种类名称", clear = state::clearFilterTypeSearch) {
                            state.filterTypeQuery = it
                        }
                    }
                    row {
                        each({ state.matchingTypes(state.filterTypeQuery).filterNot { it.id in state.filterDraft.categoryIds } }) { type ->
                            action({ type.name }, tag = true, description = { "${type.name} · 未选" }) { state.toggleFilterCategory(type) }
                        }
                    }
                    vif({ state.matchingTypes(state.filterTypeQuery).isEmpty() }) { label({ "没有匹配的种类。" }, muted = true) }
                }
            }
            panel {
                action({ "品牌分类 · 整选 ${state.filterDraft.brandIds.size} 个品牌 · 细选 ${state.filterDraft.seriesIds.size} 个分类" },
                    fullWidth = true) { state.showBrands(BrandMode.FILTER) }
            }
            panel {
                action({ "分组 · 已选 ${state.filterDraft.groupIds.size} 组" }, fullWidth = true) {
                    state.collections.editFilterGroups(state.filterDraft.groupIds)
                }
            }
            space()
            label({ "购入日期范围" }, 18f, bold = true)
            error(FormProblem.DATE)
            row {
                action({ "起始 ${state.filterDraft.dateFrom ?: "不限"}" }) { state.filterDate(true) }
                action({ "结束 ${state.filterDraft.dateTo ?: "不限"}" }) { state.filterDate(false) }
                vif({ state.filterDraft.dateFrom != null || state.filterDraft.dateTo != null }) {
                    action({ "清除日期范围" }) { state.filterDraft = state.filterDraft.copy(dateFrom = null, dateTo = null) }
                }
            }
            label({ "总价范围（元）" }, 18f, bold = true)
            error(FormProblem.PRICE)
            each({ listOf(state.filterInputRevision) }) { _ ->
                column {
                    input("最低价", { state.filterDraft.priceFrom }, "不限") { state.filterDraft = state.filterDraft.copy(priceFrom = it) }
                    input("最高价", { state.filterDraft.priceTo }, "不限") { state.filterDraft = state.filterDraft.copy(priceTo = it) }
                }
            }
            label({ "颜色" }, 18f, bold = true)
            palette({ it in state.filterDraft.colors }) { color ->
                val colors = state.filterDraft.colors
                state.filterDraft = state.filterDraft.copy(colors = if (color in colors) colors - color else colors + color)
            }
        }
        View {
            attr { padding(12f) }
            row {
                action({ "重置筛选" }) { state.resetFilterDraft() }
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
