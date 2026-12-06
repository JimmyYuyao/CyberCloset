package com.wardrobe.shared.ui

import com.tencent.kuikly.core.base.PagerScope
import com.tencent.kuikly.core.reactive.handler.observable
import com.wardrobe.shared.catalog.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.coroutines.CoroutineContext

internal enum class Screen {
    STARTUP, HOME, CATEGORIES, SETTINGS, THEMES, DETAIL, EDIT, PICK_CATEGORY, NEW_CATEGORY, EDIT_CATEGORY, MOVE_CATEGORY,
    FILTER, COLORS, PHOTO, ALBUM, WEAR_COUNT, BRANDS, BRAND_EDIT, GROUPS, GROUP_DETAIL, GROUP_EDIT, GROUP_SLOT,
    GARMENT_SELECTION, SPENDING, SPENDING_GROUPS,
}

internal enum class BrandMode { MANAGE, PICK_BRAND, PICK_SERIES, FILTER }
internal enum class EditorSection { PROFILE, PURCHASE, EXTRAS }
internal enum class FormProblem { NAME, TYPE, PRICE, DATE }
internal data class BrandDraft(val id: Long?, val parentId: Long?, val name: String, val alias: String, val spelling: String = "")

internal data class GarmentDraft(
    val garment: Garment,
    val full: String = garment.price.full?.let(::moneyInput).orEmpty(),
    val deposit: String = garment.price.deposit?.let(::moneyInput).orEmpty(),
    val balance: String = garment.price.balance?.let(::moneyInput).orEmpty(),
    val balanceUnknown: Boolean = garment.price.mode == PriceMode.SPLIT && garment.price.balance == null,
)

internal data class FilterDraft(
    val categoryIds: Set<Long> = emptySet(),
    val colors: Set<ClothingColor> = emptySet(),
    val dateFrom: String? = null,
    val dateTo: String? = null,
    val priceFrom: String = "",
    val priceTo: String = "",
    val brandIds: Set<Long> = emptySet(),
    val seriesIds: Set<Long> = emptySet(),
)

internal data class CategoryDraft(val id: Long? = null, val name: String = "", val fromEditor: Boolean = false)
internal data class Confirmation(val title: String, val message: String, val action: String, val accept: () -> Unit)

internal class WardrobeState(private val backend: WardrobeBackend, pager: PagerScope) {
    private val scope = CoroutineScope(SupervisorJob() + object : CoroutineDispatcher() {
        override fun dispatch(context: CoroutineContext, block: Runnable) = backend.dispatchToPage(block::run)
    })
    private var queryJob: Job? = null
    private var analysisJob: Job? = null
    private var originalDraft: GarmentDraft? = null
    private val recentImports = mutableListOf<GarmentPhoto>()
    private val wearLock = Mutex()
    private var openedFrom = Screen.HOME
    private var returnFromEdit = Screen.HOME
    private var returnFromPhoto = Screen.DETAIL
    private var detailPhotoAnchor: Pair<GarmentPhoto?, Int>? = null
    val collections = WardrobeCollections(backend, pager, scope, ::go, ::execute)

    var screen by pager.observable(Screen.STARTUP)
        private set
    var theme by pager.observable(WardrobeTheme.SIMPLE)
        private set
    var previewTheme by pager.observable(WardrobeTheme.SIMPLE)
    /** 用户选择的目录列数，不受当前窗口宽度或系统字号影响。 */
    var preferredColumns by pager.observable(WardrobeGrid.DEFAULT_COLUMNS)
        private set
    var categories by pager.observable(emptyList<Category>())
        private set
    var brands by pager.observable(emptyList<BrandEntry>())
        private set
    var brandParent by pager.observable<Long?>(null)
        private set
    var brandMode by pager.observable(BrandMode.MANAGE)
        private set
    var brandQuery by pager.observable("")
        private set
    var expandedBrands by pager.observable(emptySet<Long>())
        private set
    var brandDirectory by pager.observable(false)
        private set
    private var directoryQuery = ""
    private var directoryExpanded = emptySet<Long>()
    var brandNotice by pager.observable("")
        private set
    var brandInputRevision by pager.observable(0)
        private set
    var brandDraft by pager.observable(BrandDraft(null, null, "", ""))
    /** 当前管理种类的引用件数，空值表示还未读取。 */
    var managedCategoryCount by pager.observable<Int?>(null)
        private set
    var managedTypeQuery by pager.observable("")
    var pickerTypeQuery by pager.observable("")
    var filterTypeQuery by pager.observable("")
    var filterTypesExpanded by pager.observable(false)
    var filter by pager.observable(CatalogFilter())
        private set
    var searchReset by pager.observable(0)
        private set
    var filterDraft by pager.observable(FilterDraft())
    var filterInputRevision by pager.observable(0)
        private set
    var sortMenu by pager.observable(false)
    var inputProblem by pager.observable<FormProblem?>(null)
        private set
    var expandedEditor by pager.observable(emptySet<EditorSection>())
        private set
    var garments by pager.observable(emptyList<Garment>())
        private set
    var resultCount by pager.observable(0)
        private set
    var loading by pager.observable(true)
        private set
    var busy by pager.observable(false)
        private set
    var error by pager.observable("")
        private set
    var queryFailed by pager.observable(false)
        private set
    var updateReady by pager.observable(false)
    var draft by pager.observable<GarmentDraft?>(null)
        private set
    var selected by pager.observable<Garment?>(null)
        private set
    var categoryDraft by pager.observable(CategoryDraft())
    var moving by pager.observable<Category?>(null)
        private set
    var replacementId by pager.observable<Long?>(null)
    var confirmation by pager.observable<Confirmation?>(null)
    var pictureIndex by pager.observable(0)
    var mediaMenu by pager.observable(false)
        private set
    var replacementPhoto by pager.observable<GarmentPhoto?>(null)
        private set
    var wearInput by pager.observable("")
    /** 详情页的删除等次要操作菜单是否打开。 */
    var detailMenu by pager.observable(false)
    var colorStatus by pager.observable("")
        private set
    var homeOffset = 0f

    /** 读完整个启动状态后开放衣柜入口，失败时留在可重试的启动页。 */
    fun start() = execute(blocking = true) {
        queryFailed = false
        try {
            categories = backend.categories()
            brands = backend.brands()
            val persisted = backend.loadTheme()
            theme = WardrobeTheme.entries.firstOrNull { it.id == persisted } ?: WardrobeTheme.SIMPLE
            preferredColumns = WardrobeGrid.preference(backend.loadGridColumns())
            readPage(filter, more = false)
            updateReady = backend.completeStartup()
            go(Screen.HOME)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            queryFailed = true
        } finally {
            loading = false
        }
    }

    fun stop() = scope.cancel()

    fun categoryPath(id: Long): String = categories.firstOrNull { it.id == id }?.name ?: "请选择种类"

    fun matchingTypes(query: String): List<Category> {
        val tokens = keywords(query)
        return categories.filter { type -> tokens.all { it in normalizedName(type.name) } }
    }

    fun pickType() {
        pickerTypeQuery = ""
        go(Screen.PICK_CATEGORY)
    }

    fun themePage() {
        previewTheme = theme
        go(Screen.THEMES)
    }

    /** 从设置打开系统宿主提供的 APK 更新界面。 */
    fun appUpdate() = backend.openAppUpdate()

    /** 打开 Android 本地备份交互。 */
    fun wardrobeBackup() = backend.openWardrobeBackup()

    /** 打开离线教程。 */
    fun wardrobeGuide() = backend.openWardrobeGuide()

    fun brandName(id: Long?) = brands.firstOrNull { it.id == id }?.name ?: "未填写"

    /** 在管理、选取及筛选模式间打开同一品牌列表。 */
    fun showBrands(mode: BrandMode, parent: Long? = null) {
        brandMode = mode
        brandParent = parent
        brandQuery = ""
        expandedBrands = if (mode == BrandMode.FILTER) {
            brands.filter { it.id in filterDraft.seriesIds }.mapNotNull { it.parentId }.toSet()
        } else emptySet()
        go(Screen.BRANDS)
    }

    /** 分类页两个目录独立保留搜索与展开状态。 */
    fun showDirectory(showBrands: Boolean) {
        brandDirectory = showBrands
        if (showBrands) {
            brandMode = BrandMode.MANAGE
            brandParent = null
            brandQuery = directoryQuery
            expandedBrands = directoryExpanded
            execute { brands = backend.brands() }
        }
    }

    fun clearBrandSearch() {
        searchBrands("")
        brandInputRevision++
    }

    fun visibleBrandGroups() = matchingBrandGroups(brands, brandQuery)

    fun visibleBrands() = matchingBrands(brands.filter { it.parentId == brandParent }, brandQuery)

    /** 新的搜索命中系列时自动打开其父组，之后仍可手动折叠。 */
    fun searchBrands(query: String) {
        brandQuery = query
        if (query.isNotBlank() && (brandMode == BrandMode.MANAGE || brandMode == BrandMode.FILTER)) {
            val parents = matchingBrands(brands.filter { it.parentId != null }, query).mapNotNull { it.parentId }
            expandedBrands = expandedBrands + parents
        }
        if (brandMode == BrandMode.MANAGE) {
            directoryQuery = brandQuery
            directoryExpanded = expandedBrands
        }
    }

    fun toggleBrandGroup(id: Long) {
        expandedBrands = if (id in expandedBrands) expandedBrands - id else expandedBrands + id
        if (brandMode == BrandMode.MANAGE) directoryExpanded = expandedBrands
    }

    fun actOnBrand(item: BrandEntry) {
        when (brandMode) {
            BrandMode.MANAGE -> editBrand(item)
            BrandMode.PICK_BRAND -> {
                updateGarment { it.copy(brandId = item.id, seriesId = it.seriesId.takeIf { _ -> it.brandId == item.id }) }
                go(Screen.EDIT)
            }
            BrandMode.PICK_SERIES -> {
                updateGarment { it.copy(seriesId = item.id) }
                go(Screen.EDIT)
            }
            BrandMode.FILTER -> toggleBrandFilter(item)
        }
    }

    private fun seriesIdsFor(parent: Long) = brands.filter { it.parentId == parent }.map { it.id }.toSet()

    fun brandSelectionLabel(id: Long): String = when {
        id in filterDraft.brandIds -> "全部"
        seriesIdsFor(id).any { it in filterDraft.seriesIds } -> "部分已选"
        else -> "未选"
    }

    private fun toggleBrandFilter(item: BrandEntry) {
        val whole = filterDraft.brandIds
        val series = filterDraft.seriesIds
        val parent = item.parentId
        filterDraft = when {
            parent == null -> filterDraft.copy(
                brandIds = if (item.id in whole) whole - item.id else whole + item.id,
                seriesIds = series - seriesIdsFor(item.id),
            )
            parent in whole -> filterDraft.copy(
                brandIds = whole - parent,
                seriesIds = series + (seriesIdsFor(parent) - item.id),
            )
            else -> filterDraft.copy(seriesIds = if (item.id in series) series - item.id else series + item.id)
        }
    }

    fun editBrand(item: BrandEntry? = null, parent: Long? = item?.parentId) {
        brandDraft = BrandDraft(item?.id, parent,
            item?.name.orEmpty(), item?.alias.orEmpty(), item?.spelling.orEmpty())
        go(Screen.BRAND_EDIT)
    }

    fun saveBrand() = execute(blocking = true) {
        val item = brandDraft
        backend.saveBrand(item.id, item.parentId, item.name, item.alias, item.spelling)
        brands = backend.brands()
        item.parentId?.let { expandedBrands = expandedBrands + it }
        directoryExpanded = expandedBrands
        brandNotice = "已保存「${item.name.trim()}」。"
        go(Screen.CATEGORIES)
    }

    fun confirmDeleteBrand(item: BrandEntry) {
        confirmation = Confirmation("删除条目？", "确认删除「${item.name}」？", "确认删除条目") {
            execute(blocking = true) {
                backend.deleteBrand(item.id)
                brands = backend.brands()
                filter = filter.copy(brands = filter.brands - item.id, series = filter.series - item.id)
                expandedBrands = expandedBrands - item.id
                directoryExpanded = expandedBrands
                brandNotice = "已删除「${item.name}」。"
                go(Screen.CATEGORIES)
                refresh()
            }
        }
    }

    fun backFromBrands() {
        when (brandMode) {
            BrandMode.MANAGE -> go(Screen.CATEGORIES)
            BrandMode.PICK_BRAND, BrandMode.PICK_SERIES -> go(Screen.EDIT)
            BrandMode.FILTER -> go(Screen.FILTER)
        }
    }

    fun applyTheme() = execute(blocking = true) {
        backend.storeTheme(previewTheme.id)
        theme = previewTheme
        go(Screen.SETTINGS)
    }

    /** 保存目录列数并更新布局，现有搜索结果和顺序继续使用。 */
    fun setGridColumns(columns: Int) = execute(blocking = true) {
        val next = WardrobeGrid.preference(columns)
        if (next == preferredColumns) return@execute
        backend.storeGridColumns(next)
        preferredColumns = next
    }

    /** 切换底栏页面，分类列表使用已载入的分类树。 */
    fun tab(target: Screen) {
        if (target == Screen.CATEGORIES && brandDirectory) showDirectory(true)
        go(target)
    }

    fun keyword(value: String) {
        if (filter.keyword == value) return
        filter = filter.copy(keyword = value)
        homeOffset = 0f
        refresh(debounce = true)
    }

    fun clearKeyword() {
        keyword("")
        searchReset++
    }

    /** 只清除已应用筛选，保留名称输入和排序。 */
    fun clearSearch() {
        updateFilter(CatalogFilter(keyword = filter.keyword, sort = filter.sort))
    }

    fun selectSort(sort: CatalogSort) {
        sortMenu = false
        if (filter.sort != sort) updateFilter(filter.copy(sort = sort))
    }

    fun filterPage() {
        filterDraft = FilterDraft(filter.categories, filter.colors, filter.dateFrom, filter.dateTo,
            filter.priceFrom?.let(::moneyInput).orEmpty(), filter.priceTo?.let(::moneyInput).orEmpty(), filter.brands, filter.series)
        filterTypeQuery = ""
        filterTypesExpanded = false
        go(Screen.FILTER)
    }

    fun resetFilterDraft() {
        filterDraft = FilterDraft()
        filterInputRevision++
        filterTypeQuery = ""
        error = ""
        inputProblem = null
    }

    fun filterDate(from: Boolean) = execute {
        val current = if (from) filterDraft.dateFrom else filterDraft.dateTo
        val date = backend.chooseDate(current) ?: return@execute
        filterDraft = if (from) filterDraft.copy(dateFrom = date) else filterDraft.copy(dateTo = date)
    }

    fun toggleFilterCategory(category: Category) {
        val current = filterDraft.categoryIds
        val next = if (category.id in current) current - category.id else current + category.id
        filterDraft = filterDraft.copy(categoryIds = next)
    }

    fun applyFilter() = execute(blocking = true) {
        inputProblem = FormProblem.PRICE
        val from = parseMoney(filterDraft.priceFrom)
        val to = parseMoney(filterDraft.priceTo)
        checkRange(from, to, "价格区间")
        inputProblem = FormProblem.DATE
        checkRange(filterDraft.dateFrom, filterDraft.dateTo, "日期区间")
        inputProblem = null
        filter = filter.copy(categories = filterDraft.categoryIds, dateFrom = filterDraft.dateFrom, dateTo = filterDraft.dateTo,
            priceFrom = from, priceTo = to, colors = filterDraft.colors, brands = filterDraft.brandIds, series = filterDraft.seriesIds)
        homeOffset = 0f
        go(Screen.HOME)
        refresh()
    }

    fun updateFilter(value: CatalogFilter) {
        filter = value
        homeOffset = 0f
        refresh()
    }

    fun refresh(debounce: Boolean = false, more: Boolean = false, keepLoaded: Boolean = false) {
        queryJob?.cancel()
        val current = filter
        queryJob = scope.launch {
            loading = true
            queryFailed = false
            try {
                if (debounce) delay(180)
                readPage(current, more, keepLoaded)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                queryFailed = true
            } finally {
                if (current == filter) loading = false
            }
        }
    }

    private suspend fun readPage(current: CatalogFilter, more: Boolean, keepLoaded: Boolean = false) {
        val page = backend.search(current, if (more) garments.size else 0, if (keepLoaded) maxOf(40, garments.size) else 40)
        garments = if (more) (garments + page.items).distinctBy { it.id } else page.items
        resultCount = page.total
    }

    fun detail(id: Long) = execute(blocking = true) {
        openedFrom = screen
        selected = backend.read(id) ?: throw WardrobeError("这件衣物已删除。")
        pictureIndex = 0
        go(Screen.DETAIL)
    }

    fun editor(item: Garment? = null) {
        returnFromEdit = screen
        if (screen == Screen.DETAIL) rememberDetailPhoto() else detailPhotoAnchor = null
        expandedEditor = emptySet()
        beginDraft(item ?: Garment(), Screen.EDIT)
    }

    fun toggleEditorSection(section: EditorSection) {
        expandedEditor = if (section in expandedEditor) expandedEditor - section else expandedEditor + section
    }

    /** 从已保存的档案建立独立的相册草稿。 */
    fun album() {
        val item = selected ?: return
        rememberDetailPhoto()
        beginDraft(item, Screen.ALBUM)
        pictureIndex = detailPhotoAnchor?.second ?: 0
    }

    private fun rememberDetailPhoto() {
        detailPhotoAnchor = selected?.photos?.getOrNull(pictureIndex) to pictureIndex
    }

    private fun beginDraft(item: Garment, target: Screen) {
        val next = GarmentDraft(item)
        originalDraft = next
        draft = next
        pictureIndex = 0
        colorStatus = ""
        closePhotoMenu()
        go(target)
    }

    fun updateDraft(update: (GarmentDraft) -> GarmentDraft) {
        val current = draft ?: return
        val next = update(current)
        if (next != current) draft = next
    }

    fun updateGarment(update: (Garment) -> Garment) = updateDraft { it.copy(garment = update(it.garment)) }

    fun draftDate() = execute {
        val date = backend.chooseDate(draft?.garment?.purchasedOn) ?: return@execute
        updateGarment { it.copy(purchasedOn = date) }
    }

    fun selectCategory(id: Long) {
        updateGarment { it.copy(categoryId = id) }
        go(Screen.EDIT)
    }

    fun setManualColors(colors: List<GarmentColor>) {
        analysisJob?.cancel()
        colorStatus = ""
        updateGarment { it.copy(manualColors = true, colors = colors.map { color -> color.copy(manual = true) }) }
    }

    fun toggleColor(color: ClothingColor) {
        val current = draft?.garment?.colors.orEmpty()
        val next = if (current.any { it.color == color }) current.filterNot { it.color == color } else current + GarmentColor(color, true)
        setManualColors(next)
    }

    /** 打开添加或定点替换的媒体来源选择。 */
    fun openPhotoMenu(replace: GarmentPhoto? = null) {
        if (busy) return
        replacementPhoto = replace
        mediaMenu = true
    }

    fun closePhotoMenu() {
        mediaMenu = false
        replacementPhoto = null
    }

    fun photoAction(source: PhotoSource) = execute(blocking = true) {
        val replacement = replacementPhoto
        closePhotoMenu()
        val existing = draft?.garment?.photos ?: return@execute
        if (replacement != null && replacement !in existing) return@execute
        val remaining = if (replacement == null) GARMENT_PHOTO_LIMIT - existing.size else 1
        if (remaining <= 0) throw WardrobeError("每件衣物最多保存五张照片。")
        val imported = backend.choosePhotos(source, remaining)
        if (imported.isEmpty()) return@execute
        recentImports += imported
        val updated = if (replacement == null) existing + imported else existing.map { photo ->
            if (photo == replacement) imported.first() else photo
        }
        updatePhotos(existing, updated)
    }

    /** 从草稿移除指定照片，或将它移至第一张作为封面。 */
    fun editPhoto(photo: GarmentPhoto, remove: Boolean) {
        if (busy) return
        val current = draft?.garment?.photos ?: return
        if (photo !in current) return
        val remaining = current - photo
        val updated = if (remove) remaining else listOf(photo) + remaining
        pictureIndex = if (remove) pictureIndex.coerceAtMost(updated.lastIndex.coerceAtLeast(0)) else 0
        updatePhotos(current, updated)
    }

    private fun updatePhotos(current: List<GarmentPhoto>, updated: List<GarmentPhoto>) {
        updateGarment { it.copy(photos = updated) }
        if (current.firstOrNull() != updated.firstOrNull()) suggestColors()
    }

    fun suggestColors(force: Boolean = false) {
        analysisJob?.cancel()
        val initial = draft ?: return
        if (initial.garment.manualColors && !force) return
        val cover = initial.garment.photos.firstOrNull()
        updateGarment { it.copy(manualColors = false, colors = emptyList()) }
        if (cover == null) { colorStatus = ""; return }
        colorStatus = "正在识别颜色"
        analysisJob = scope.launch {
            val result = try {
                backend.analyze(cover)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                ColorSuggestion(emptyList(), false)
            }
            if (draft?.garment?.photos?.firstOrNull() != cover || draft?.garment?.manualColors == true) return@launch
            colorStatus = if (result.reliable) "已从封面识别" else "识别不确定，请选择颜色"
            if (result.reliable) updateGarment { it.copy(colors = result.colors.map { color -> GarmentColor(color, false) }) }
        }
    }

    fun save() = execute(blocking = true) {
        analysisJob?.join()
        val current = draft ?: return@execute
        val item = current.garment
        inputProblem = FormProblem.NAME
        if (item.name.isBlank()) throw WardrobeError("请填写衣物名称。")
        inputProblem = FormProblem.TYPE
        if (categories.none { it.id == item.categoryId }) throw WardrobeError("请选择衣物种类。")
        val (date, price) = try {
            inputProblem = FormProblem.DATE
            val date = validateDate(item.purchasedOn.orEmpty())
            inputProblem = FormProblem.PRICE
            date to makePrice(item.price.mode, current.full, current.deposit, current.balance, current.balanceUnknown)
        } catch (invalid: WardrobeError) {
            expandedEditor = expandedEditor + EditorSection.PURCHASE
            throw invalid
        }
        inputProblem = null
        val validated = item.copy(name = item.name.trim(), size = item.size?.trim()?.ifEmpty { null }, purchasedOn = date, price = price)
        val id = backend.save(validated)
        val wearCount = selected?.takeIf { it.id == id }?.wearCount ?: validated.wearCount
        selected = validated.copy(id = id, wearCount = wearCount)
        if (item.id == 0L) openedFrom = returnFromEdit
        finishDraft(Screen.DETAIL)
        collections.refreshAfterGarment(openedFrom)
        refresh(keepLoaded = true)
    }

    /** 等待封面识别结束后保存相册，并更新详情和衣柜列表。 */
    fun saveAlbum() = execute(blocking = true) {
        analysisJob?.join()
        val item = draft?.garment ?: return@execute
        if (draft != originalDraft) wearLock.withLock {
            selected = backend.saveAlbum(item.id, item.photos, item.colors, item.manualColors)
        }
        finishDraft(Screen.DETAIL)
        collections.refreshAfterGarment(openedFrom)
        refresh(keepLoaded = true)
    }

    fun openWearEditor() {
        wearInput = (selected?.wearCount ?: return).toString()
        go(Screen.WEAR_COUNT)
    }

    fun changeWearCount(change: WearCountChange) {
        val id = selected?.id ?: return
        execute { updateWearCount(id, change) }
    }

    fun saveWearCount() = execute(blocking = true) {
        val id = selected?.id ?: return@execute
        updateWearCount(id, WearCountChange.Set(parseWearCount(wearInput)))
        go(Screen.DETAIL)
    }

    private suspend fun updateWearCount(id: Long, change: WearCountChange) = wearLock.withLock {
        val value = backend.updateWearCount(id, change)
        selected?.takeIf { it.id == id }?.let { selected = it.copy(wearCount = value) }
    }

    fun photoPage(index: Int) {
        returnFromPhoto = screen
        pictureIndex = index
        go(Screen.PHOTO)
    }

    fun photoList(): List<GarmentPhoto> = if (returnFromPhoto == Screen.EDIT) draft?.garment?.photos.orEmpty() else selected?.photos.orEmpty()

    /** 返回当前照片预览是否由可修改的草稿进入。 */
    fun editingPhoto() = returnFromPhoto == Screen.EDIT

    fun deleteGarment() {
        val item = selected ?: return
        confirmation = Confirmation("删除衣物？", "删除「${item.name}」及其档案照片，此操作无法撤销。", "确认删除") {
            execute(blocking = true) {
                backend.delete(item.id)
                selected = null
                collections.refreshAfterGarment(openedFrom)
                go(openedFrom)
                refresh(keepLoaded = true)
            }
        }
    }

    /** 打开分类草稿。已有种类按需读取件数，录入来源在保存后选中新项。 */
    fun categoryEditor(value: Category? = null, fromEditor: Boolean = false) {
        categoryDraft = CategoryDraft(value?.id, value?.name.orEmpty(), fromEditor)
        managedCategoryCount = null
        go(if (value == null) Screen.NEW_CATEGORY else Screen.EDIT_CATEGORY)
        if (value != null) execute {
            val count = backend.categoryCount(value.id)
            if (screen == Screen.EDIT_CATEGORY && categoryDraft.id == value.id) managedCategoryCount = count
        }
    }

    /** 保存种类身份和名称，从录入新建时回填到衣物草稿。 */
    fun saveCategory() = execute(blocking = true) {
        val value = categoryDraft
        val id = backend.saveCategory(value.id, value.name)
        categories = backend.categories()
        if (value.fromEditor) selectCategory(id) else go(Screen.CATEGORIES)
    }

    /** 核查正在编辑的种类是否被引用，再提供确认或迁移入口。 */
    fun requestDeleteCategory(id: Long? = categoryDraft.id) = execute(blocking = true) {
        val category = categories.find { it.id == id } ?: return@execute
        val count = backend.categoryCount(category.id)
        managedCategoryCount = count
        if (count > 0) {
            moving = category
            replacementId = null
            go(Screen.MOVE_CATEGORY)
        } else {
            confirmation = Confirmation("删除分类？", "确定删除「${category.name}」？", "确认删除分类") { deleteCategory(category, null) }
        }
    }

    /** 委托存储原子迁移和删除，成功后刷新分类及衣柜。 */
    fun deleteCategory(category: Category, replacement: Long?) = execute(blocking = true) {
        backend.deleteCategory(category.id, replacement)
        categories = backend.categories()
        moving = null
        replacementId = null
        filter = filter.copy(categories = filter.categories - category.id)
        go(Screen.CATEGORIES)
        refresh()
    }

    /** 切换页面前关闭仅在当前详情页有效的操作菜单。 */
    fun go(target: Screen) { error = ""; inputProblem = null; detailMenu = false; screen = target }

    /** 优先关闭当前弹层，再按页面来源回退或处理未保存草稿。 */
    fun back() {
        if (busy) return
        if (confirmation != null) { confirmation = null; return }
        if (collections.confirmGroupDelete) { collections.cancelGroupDelete(); return }
        if (sortMenu) { sortMenu = false; return }
        if (mediaMenu) { closePhotoMenu(); return }
        if (detailMenu) { detailMenu = false; return }
        when (screen) {
            Screen.STARTUP, Screen.HOME -> backend.close()
            Screen.DETAIL -> go(openedFrom)
            Screen.WEAR_COUNT -> go(Screen.DETAIL)
            Screen.CATEGORIES, Screen.SETTINGS, Screen.FILTER -> go(Screen.HOME)
            Screen.THEMES -> go(Screen.SETTINGS)
            Screen.BRANDS -> backFromBrands()
            Screen.BRAND_EDIT -> go(Screen.CATEGORIES)
            Screen.PHOTO -> go(returnFromPhoto)
            Screen.PICK_CATEGORY, Screen.COLORS -> go(Screen.EDIT)
            Screen.NEW_CATEGORY, Screen.EDIT_CATEGORY -> go(if (categoryDraft.fromEditor) Screen.PICK_CATEGORY else Screen.CATEGORIES)
            Screen.GROUPS, Screen.SPENDING -> go(Screen.HOME)
            Screen.GROUP_DETAIL -> go(Screen.GROUPS)
            Screen.GROUP_EDIT -> collections.backFromGroupEdit()
            Screen.GROUP_SLOT -> go(Screen.GROUP_DETAIL)
            Screen.GARMENT_SELECTION -> collections.leaveSelection()
            Screen.SPENDING_GROUPS -> go(Screen.SPENDING)
            Screen.MOVE_CATEGORY -> {
                moving = null
                replacementId = null
                go(Screen.EDIT_CATEGORY)
            }
            Screen.EDIT, Screen.ALBUM -> {
                val target = if (screen == Screen.ALBUM) Screen.DETAIL else returnFromEdit
                if (draft == originalDraft) discard(target) else {
                    confirmation = Confirmation("放弃更改？", "尚未保存的修改和新照片将被放弃。", "放弃更改") { discard(target) }
                }
            }
        }
    }

    private fun discard(target: Screen) = execute(blocking = true) { finishDraft(target) }

    private suspend fun finishDraft(target: Screen) {
        analysisJob?.cancel()
        draft = null
        originalDraft = null
        val cleanup = recentImports.toList()
        recentImports.clear()
        val photos = selected?.photos.orEmpty()
        pictureIndex = if (target == Screen.DETAIL) detailPhotoAnchor?.let { (photo, index) ->
            photos.indexOf(photo).takeIf { it >= 0 } ?: index.coerceIn(0, photos.lastIndex.coerceAtLeast(0))
        } ?: 0 else 0
        detailPhotoAnchor = null
        go(target)
        if (cleanup.isNotEmpty()) backend.releaseDraft(cleanup)
    }

    fun url(photo: GarmentPhoto, thumbnail: Boolean) = backend.imageUrl(photo, thumbnail)

    private fun execute(blocking: Boolean = false, action: suspend () -> Unit) {
        if (blocking && busy) return
        if (blocking) busy = true
        error = ""
        scope.launch {
            try {
                action()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (expected: WardrobeError) {
                error = expected.message.orEmpty()
            } catch (_: Exception) {
                error = "操作未完成，请重试。"
            } finally {
                if (blocking) busy = false
            }
        }
    }
}
