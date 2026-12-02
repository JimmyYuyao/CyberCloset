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

internal class WardrobeUi(private val state: WardrobeState, private val viewport: () -> Float) {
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
            vif({ state.screen == Screen.EDIT_CATEGORY }) { categoryEditor() }
            vif({ state.screen == Screen.MOVE_CATEGORY }) { moveCategory() }
            vif({ state.screen == Screen.FILTER }) { filters() }
            vif({ state.screen == Screen.COLORS }) { colorsPage() }
            vif({ state.screen == Screen.SETTINGS }) { settings() }
            vif({ state.screen == Screen.THEMES }) { themes() }
            vif({ state.screen == Screen.PHOTO }) { photoViewer() }
            vif({ state.screen in listOf(Screen.HOME, Screen.CATEGORIES, Screen.SETTINGS) }) { tabBar() }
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

    private fun ViewContainer<*, *>.label(value: () -> String, size: Float = 16f, bold: Boolean = false, muted: Boolean = false) = Text {
        attr {
            text(value())
            accessibility(value())
            fontSize(size)
            color(Color(if (muted) state.theme.muted else state.theme.text))
            if (bold) fontWeightBold()
        }
    }

    private fun ViewContainer<*, *>.space(size: Float = 12f) = View { attr { height(size) } }

    private fun <T> ViewContainer<*, *>.each(items: () -> List<T>, content: ViewContainer<*, *>.(T) -> Unit) {
        vfor({ ObservableList(items().toMutableList()) }) { item -> content(item) }
    }

    private fun ViewContainer<*, *>.action(
        title: () -> String,
        primary: Boolean = false,
        active: () -> Boolean = { false },
        appearance: WardrobeTheme? = null,
        action: () -> Unit,
    ) = View {
        attr {
            val theme = appearance ?: state.theme
            val filled = primary || active()
            minHeight(48f); minWidth(48f); marginRight(6f); marginBottom(4f)
            padding(10f); justifyContentCenter(); alignItemsCenter()
            borderRadius(theme.radius)
            backgroundColor(Color(if (filled) theme.accent else theme.card))
            border(Border(1f, BorderStyle.SOLID, Color(if (filled) theme.accent else theme.edge)))
            accessibility(title())
        }
        Text {
            attr {
                val theme = appearance ?: state.theme
                text(title()); fontSize(14f); fontWeightMedium()
                color(Color(if (primary || active()) 0xFFFFFFFF else theme.text))
            }
        }
        event { click { action() } }
    }

    private fun ViewContainer<*, *>.input(
        title: String,
        value: () -> String,
        placeholder: String = "",
        change: (String) -> Unit,
    ) = View {
        val initial = value()
        attr { flexDirectionColumn(); marginBottom(12f) }
        label({ title }, 14f, bold = true)
        View {
            attr {
                marginTop(5f); paddingLeft(11f); paddingRight(11f)
                backgroundColor(Color(state.theme.card)); borderRadius(state.theme.radius)
                border(Border(1f, BorderStyle.SOLID, Color(state.theme.edge)))
            }
            Input {
                attr {
                    height(48f); text(initial); placeholder(placeholder); accessibility(title)
                    fontSize(16f); color(Color(state.theme.text)); placeholderColor(Color(state.theme.muted))
                }
                event { textDidChange { change(it.text) } }
            }
        }
    }

    private fun ViewContainer<*, *>.header(title: () -> String, back: Boolean = true, extra: ViewContainer<*, *>.() -> Unit = {}) = View {
        attr {
            flexDirectionRow(); alignItemsCenter(); justifyContentSpaceBetween()
            paddingLeft(16f); paddingRight(16f); paddingTop(10f); paddingBottom(8f)
        }
        if (back) action({ "‹ 返回" }, action = state::back)
        label(title, 23f, bold = true)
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

    private fun ViewContainer<*, *>.tabBar() = View {
        attr { flexDirectionRow(); justifyContentSpaceAround(); padding(7f); backgroundColor(Color(state.theme.card)) }
        for ((tab, title) in listOf(Screen.HOME to "衣柜", Screen.CATEGORIES to "分类", Screen.SETTINGS to "设置")) {
            action({ title }, active = { state.screen == tab }) { state.tab(tab) }
        }
    }

    private fun ViewContainer<*, *>.error() = vif({ state.error.isNotEmpty() }) {
        View {
            attr { padding(10f); marginBottom(8f); backgroundColor(Color(if (state.theme == WardrobeTheme.GOTHIC) 0xFF482736 else 0xFFFFECEC)) }
            label({ state.error }, 14f, bold = true)
        }
    }

    private fun ViewContainer<*, *>.home() {
        header({ "我的衣柜" }, back = false) { action({ "＋ 添加衣物" }, primary = true) { state.editor() } }
        View {
            attr { flexDirectionColumn(); paddingLeft(16f); paddingRight(16f) }
            each({ listOf(state.searchReset) }) { _ ->
                input("搜索名称", { state.filter.keyword }, "例如 衬衣") { state.keyword(it) }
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
        }
        scrolled(restoreHome = true) {
            error()
            label({ if (state.loading) "正在更新衣柜…" else "${state.resultCount} 件衣物" }, 14f, muted = true)
            space(8f)
            vif({ state.queryFailed }) { action({ "加载失败，重试" }) { state.start() } }
            vif({ !state.loading && !state.queryFailed && state.garments.isEmpty() }) {
                space(26f)
                label({ if (state.filter.activeFacets + state.filter.keyword.length == 0) "还没有衣物" else "没有符合条件的衣物" }, 19f, bold = true)
                space(10f)
                vif({ state.filter.activeFacets == 0 && state.filter.keyword.isBlank() }) {
                    action({ "添加第一件衣物" }, primary = true) { state.editor() }
                }
                vif({ state.filter.activeFacets > 0 }) {
                    action({ "重置筛选" }) { state.updateFilter(CatalogFilter(keyword = state.filter.keyword, sort = state.filter.sort)) }
                }
            }
            each({ state.garments.chunked(if (viewport() < 345f) 1 else if (viewport() > 650f) 3 else 2) }) { items ->
                row { for (item in items) garmentCard(item) }
            }
            vif({ !state.loading && !state.queryFailed && state.garments.size < state.resultCount }) {
                action({ "加载更多" }) { state.refresh(more = true) }
            }
        }
    }

    private fun ViewContainer<*, *>.garmentCard(item: Garment) = View {
        val columns = if (viewport() < 345f) 1 else if (viewport() > 650f) 3 else 2
        val width = (viewport() - 32f - 8f * columns) / columns
        attr {
            width(width); marginRight(8f); marginBottom(10f); padding(8f)
            borderRadius(state.theme.radius); backgroundColor(Color(state.theme.card))
            border(Border(if (state.theme in listOf(WardrobeTheme.EUROPE, WardrobeTheme.ANIME)) 2f else 1f, BorderStyle.SOLID, Color(state.theme.edge)))
        }
        photo({ item.photos.firstOrNull() }, (width - 16f) * 1.25f, true, { "${item.name}的封面" })
        space(6f)
        label({ item.name }, 16f, bold = true)
        label({ state.categoryPath(item.categoryId) + (item.rating?.let { " · ${it}星" } ?: "") }, 13f, muted = true)
        label({ item.price.total?.let(::moneyLabel) ?: if (item.price.mode == PriceMode.SPLIT) "总价待补录" else "价格未记录" }, 14f)
        event { click { state.detail(item.id) } }
    }

    private fun ViewContainer<*, *>.photo(get: () -> GarmentPhoto?, size: Float, thumb: Boolean, alt: () -> String) = View {
        attr { height(size); backgroundColor(Color(state.theme.background)); borderRadius(state.theme.radius); justifyContentCenter(); alignItemsCenter() }
        label({ "无照片" }, 14f, muted = true)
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

    private fun ViewContainer<*, *>.detail() {
        header({ "衣物详情" }) { action({ "编辑" }) { state.selected?.let { state.editor(it) } } }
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
            label({ item.name }, 26f, bold = true)
            label({ state.categoryPath(item.categoryId) }, muted = true)
            space()
            field("购入日期", item.purchasedOn ?: "未记录")
            field("价格", item.price.description())
            if (item.price.mode == PriceMode.SPLIT) field("总价", item.price.total?.let(::moneyLabel) ?: "总价待补录")
            field("颜色", item.colors.joinToString("、") { it.color.label }.ifEmpty { "未记录" })
            field("喜爱程度", item.rating?.let { "${it} 星" } ?: "未评分")
            field("备注", item.notes.ifBlank { "未记录" })
            space()
            action({ "删除衣物" }) { state.deleteGarment() }
        }
    }

    private fun ViewContainer<*, *>.field(title: String, value: String) = column {
        label({ title }, 14f, bold = true, muted = true)
        label({ value })
        space(8f)
    }

    private fun ViewContainer<*, *>.editor() {
        header({ if (state.draft?.garment?.id == 0L) "添加衣物" else "编辑衣物" })
        error()
        scrolled {
            label({ "照片 ${state.draft?.garment?.photos?.size ?: 0}/5" }, 18f, bold = true)
            row { action({ "＋ 添加照片" }) { if (!state.busy && (state.draft?.garment?.photos?.size ?: 0) < 5) state.mediaMenu = true } }
            each({ state.draft?.garment?.photos.orEmpty() }) { item ->
                row {
                    View {
                        attr { width(52f); height(52f); marginRight(8f) }
                        photo({ item }, 52f, true, { "衣物草稿照片" })
                    }
                    action({ if (state.draft?.garment?.photos?.firstOrNull() == item) "查看封面" else "查看照片" }) {
                        val index = state.draft?.garment?.photos?.indexOf(item) ?: -1
                        if (index >= 0) state.photoPage(index)
                    }
                    action({ "设为封面" }) { state.editPhoto(item, false) }
                    action({ "移除照片" }) { state.editPhoto(item, true) }
                }
            }
            space(8f)
            input("衣物名称 *", { state.draft?.garment?.name.orEmpty() }, "例如 雾蓝长裙") { text -> state.updateGarment { it.copy(name = text) } }
            row { action({ "种类 · ${state.categoryPath(state.draft?.garment?.categoryId ?: 0)}" }) { state.go(Screen.PICK_CATEGORY) } }
            row {
                action({ "购入日期 · ${state.draft?.garment?.purchasedOn ?: "未填写"}" }) { state.draftDate() }
                vif({ state.draft?.garment?.purchasedOn != null }) { action({ "清除日期" }) { state.updateGarment { it.copy(purchasedOn = null) } } }
            }
            label({ "价格" }, 18f, bold = true)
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
            space(8f)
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
        View { attr { padding(12f) }; action({ if (state.busy) "处理中…" else "保存衣物" }, primary = true) { state.save() } }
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

    private fun ViewContainer<*, *>.categories() {
        header({ "分类" }, back = false) { action({ "＋ 新增分组" }, primary = true) { state.categoryEditor() } }
        scrolled {
            error()
            each({ state.categories.filter { it.parentId == null } }) { parent ->
                column {
                    row {
                        action({ "${parent.name} · ${state.categoryCounts[parent.id] ?: 0} 件 ${if (parent.id in state.collapsedGroups) "▸" else "▾"}" }) { state.changeGroup(parent.id) }
                        action({ "改名 ${parent.name}" }) { state.categoryEditor(parent) }
                        action({ "删除 ${parent.name}" }) { state.requestDeleteCategory(parent) }
                    }
                    vif({ parent.id !in state.collapsedGroups }) {
                        each({ state.categories.filter { it.parentId == parent.id } }) { child ->
                            row {
                                action({ "${child.name} · ${state.categoryCounts[child.id] ?: 0} 件" }) { state.showCategory(child) }
                                action({ "改名 ${child.name}" }) { state.categoryEditor(child) }
                                action({ "删除 ${child.name}" }) { state.requestDeleteCategory(child) }
                            }
                        }
                        action({ "＋ 新增${parent.name}种类" }) { state.categoryEditor(parent = parent.id) }
                    }
                    space()
                }
            }
        }
    }

    private fun ViewContainer<*, *>.categoryEditor() {
        header({ if (state.categoryDraft.id == null) "新增分类" else "修改分类" })
        scrolled {
            error()
            label({ state.categoryDraft.parentId?.let(state::categoryPath) ?: "一级分组" }, muted = true)
            space(8f)
            input("分类名称", { state.categoryDraft.name }) { state.categoryDraft = state.categoryDraft.copy(name = it) }
            action({ "保存分类" }, primary = true) { state.saveCategory() }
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

    private fun ViewContainer<*, *>.filters() {
        header({ "筛选" })
        error()
        scrolled {
            label({ "种类" }, 18f, bold = true)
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

    private fun ViewContainer<*, *>.settings() {
        header({ "设置" }, back = false)
        scrolled {
            error()
            action({ "界面风格 · ${state.theme.title} ›" }) { state.themePage() }
            space()
            label({ "衣物和照片存储在此设备。" }, 14f, muted = true)
        }
    }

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
                Text { attr { text(theme.description); fontSize(14f); color(Color(theme.muted)) } }
                action({ theme.title + if (state.previewTheme == theme) " · 已选" else "" }, active = { state.previewTheme == theme }, appearance = theme) { state.previewTheme = theme }
                event { click { state.previewTheme = theme } }
            }
        }
        View { attr { padding(12f) }; action({ "应用风格" }, primary = true) { state.applyTheme() } }
    }

    private fun ViewContainer<*, *>.photoViewer() {
        header({ "照片 ${state.pictureIndex + 1} / ${state.photoList().size}" })
        scrolled {
            photo({ state.photoList().getOrNull(state.pictureIndex) }, 380f, false, { "衣物照片 ${state.pictureIndex + 1}" })
            space()
            row {
                action({ "上一张" }) { if (state.pictureIndex > 0) state.pictureIndex-- }
                action({ "下一张" }) { if (state.pictureIndex + 1 < state.photoList().size) state.pictureIndex++ }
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

    private fun ViewContainer<*, *>.overlay(content: ViewContainer<*, *>.() -> Unit) = View {
        attr { absolutePosition(0f, 0f, 0f, 0f); backgroundColor(Color(0x99000000)); justifyContentFlexEnd(); padding(16f) }
        event { click {} }
        View {
            attr { padding(18f); borderRadius(state.theme.radius); backgroundColor(Color(state.theme.card)) }
            content()
        }
    }
}
