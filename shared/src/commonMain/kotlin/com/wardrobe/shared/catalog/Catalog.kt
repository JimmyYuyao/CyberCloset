package com.wardrobe.shared.catalog

data class Category(val id: Long, val name: String)

enum class PriceMode(val label: String) {
    NONE("未记录"), FULL("全款"), SPLIT("定金＋尾款"),
}

data class Price(val mode: PriceMode, val full: Long? = null, val deposit: Long? = null, val balance: Long? = null) {
    val total: Long?
        get() = when (mode) {
            PriceMode.NONE -> null
            PriceMode.FULL -> full
            PriceMode.SPLIT -> if (deposit != null && balance != null) deposit + balance else null
        }

    fun description(): String = when (mode) {
        PriceMode.NONE -> "未记录"
        PriceMode.FULL -> "全款 ${moneyLabel(requireNotNull(full))}"
        PriceMode.SPLIT -> "定金 ${moneyLabel(requireNotNull(deposit))} + ${balance?.let { "尾款 ${moneyLabel(it)}" } ?: "尾款待补录"}"
    }
}

enum class ClothingColor(val label: String, val swatch: Long) {
    BLACK("黑色", 0xFF26242A), WHITE("白色", 0xFFFAFAF6), GRAY("灰色", 0xFF8B8D91),
    RED("红色", 0xFFC53343), PINK("粉色", 0xFFE88EAE), ORANGE("橙色", 0xFFDD7B39),
    YELLOW("黄色", 0xFFE0BA43), GREEN("绿色", 0xFF549966), BLUE("蓝色", 0xFF4E7CBB),
    PURPLE("紫色", 0xFF8461A4), BROWN("棕色", 0xFF79543A), BEIGE("米色", 0xFFE5D3AF),
}

data class GarmentPhoto(val key: String)
data class GarmentColor(val color: ClothingColor, val manual: Boolean)

const val GARMENT_PHOTO_LIMIT = 5

data class Garment(
    val id: Long = 0,
    val name: String = "",
    val categoryId: Long = 0,
    val purchasedOn: String? = null,
    val price: Price = Price(PriceMode.NONE),
    val rating: Int? = null,
    val notes: String = "",
    val photos: List<GarmentPhoto> = emptyList(),
    val colors: List<GarmentColor> = emptyList(),
    val size: String? = null,
    val wearCount: Long = 0,
    val manualColors: Boolean = colors.any { it.manual },
    val brandId: Long? = null,
    val seriesId: Long? = null,
)

/** 穿着次数的写入命令，在存储事务内应用到最新值。 */
sealed class WearCountChange {
    data object Increment : WearCountChange()
    data object Decrement : WearCountChange()
    data class Set(val count: Long) : WearCountChange()

    /** 返回持久化的新值。零次减一仍为零，无效输入或溢出时抛出衣柜错误。 */
    fun applyTo(current: Long): Long = when (this) {
        Increment -> if (current == Long.MAX_VALUE) throw WardrobeError("穿着次数已达上限。") else current + 1
        Decrement -> (current - 1).coerceAtLeast(0)
        is Set -> count.takeIf { it >= 0 } ?: throw WardrobeError("穿着次数请填写非负整数。")
    }
}

/** 解析数字输入。拒绝空值、非整数、负数和超范围数字。 */
fun parseWearCount(input: String): Long {
    val value = input.trim()
    if (value.isEmpty() || value.any { it !in '0'..'9' }) throw WardrobeError("穿着次数请填写非负整数。")
    return value.trimStart('0').ifEmpty { "0" }.toLongOrNull() ?: throw WardrobeError("穿着次数过大。")
}

enum class CatalogSort(val label: String) {
    RECENT("最近更新"), PURCHASE("购入日期"), PRICE("价格从低到高"),
}

data class CatalogFilter(
    val keyword: String = "",
    val categories: Set<Long> = emptySet(),
    val dateFrom: String? = null,
    val dateTo: String? = null,
    val priceFrom: Long? = null,
    val priceTo: Long? = null,
    val colors: Set<ClothingColor> = emptySet(),
    val sort: CatalogSort = CatalogSort.RECENT,
    /** 整组纳入的品牌 ID，包括未填系列的衣物。 */
    val brands: Set<Long> = emptySet(),
    /** 单独纳入的系列 ID，与整组品牌取并集。 */
    val series: Set<Long> = emptySet(),
) {
    val activeFacets: Int get() = listOf(
        brands.isNotEmpty() || series.isNotEmpty(),
        categories.isNotEmpty(), dateFrom != null || dateTo != null,
        priceFrom != null || priceTo != null, colors.isNotEmpty(),
    ).count { it }
}

data class CatalogPage(val items: List<Garment>, val total: Int)

data class ColorSuggestion(val colors: List<ClothingColor>, val reliable: Boolean)

enum class PhotoSource { CAMERA, GALLERY }

/** 提供衣柜页面需要的持久化与 Android 媒体能力，不在共享页面中暴露平台对象。 */
interface WardrobeBackend {
    /** 获取当前单层衣物种类。失败时抛出可向用户展示的衣柜错误。 */
    suspend fun categories(): List<Category>

    /** 读取组合筛选后的一页数据。偏移从零开始，返回同一数据库快照中的总数。 */
    suspend fun search(filter: CatalogFilter, offset: Int, limit: Int): CatalogPage

    /** 按稳定 ID 读取档案。记录已删除时返回空。 */
    suspend fun read(id: Long): Garment?

    /** 原子保存档案和媒体引用。成功后返回已持久化的 ID。 */
    suspend fun save(garment: Garment): Long

    /** 原子保存有序相册和对应颜色，并返回保存后的完整档案。第一个照片引用为封面。 */
    suspend fun saveAlbum(id: Long, photos: List<GarmentPhoto>, colors: List<GarmentColor>, manualColors: Boolean): Garment

    /** 以持久化的最新次数执行一条命令，成功时返回新次数。 */
    suspend fun updateWearCount(id: Long, change: WearCountChange): Long

    /** 删除应用内档案及其媒体引用，不删除相册中的源文件。 */
    suspend fun delete(id: Long)

    /** 新增或改名。空 ID 表示新增，成功返回稳定种类 ID。 */
    suspend fun saveCategory(id: Long?, name: String): Long

    /** 删除未使用的分类，或将衣物迁移到另一个有效种类再删除。 */
    suspend fun deleteCategory(id: Long, replacementId: Long?)

    /** 读取直接使用指定种类的衣物数量。 */
    suspend fun categoryCount(id: Long): Int

    /** 读取分组、套装、当前成员和封面；不读取图片内容。 */
    suspend fun groups(): List<WardrobeGroup>

    /** 新建分组或改名，返回稳定 ID；已有 ID 的类型不变。 */
    suspend fun saveGroup(id: Long?, name: String, kind: GroupKind): Long

    /** 删除分组及成员关系，保留原有衣物和照片。 */
    suspend fun deleteGroup(id: Long)

    /** 原子加入或移除成员。已有成员保留搭配位置。 */
    suspend fun changeGroupMembers(id: Long, added: Set<Long>, removed: Set<Long>)

    /** 更新套装成员的搭配位置；空字符串清除位置。 */
    suspend fun updateOutfitSlot(id: Long, garmentId: Long, slot: String)

    /** 读取选定范围的精确金额和明细，重叠分组按衣物去重。 */
    suspend fun spending(scope: SpendingScope): SpendingSummary

    /** 启动拍照或系统选图并导入私有副本。用户取消返回空列表，权限不足时抛出可展示的错误。 */
    suspend fun choosePhotos(source: PhotoSource, remaining: Int): List<GarmentPhoto>

    /** 识别应用内图片的主辅色。低置信度建议不能直接写入已选颜色。 */
    suspend fun analyze(photo: GarmentPhoto): ColorSuggestion

    /** 释放尚未被已保存档案引用的照片；已保存照片不受影响。 */
    suspend fun releaseDraft(photos: List<GarmentPhoto>)

    /** 返回渲染器可读取的私有图片地址。请求缩略图时选取经缩放的副本。 */
    fun imageUrl(photo: GarmentPhoto, thumbnail: Boolean): String

    /** 打开日期选择器。初值采用年月日格式，取消返回空值。 */
    suspend fun chooseDate(initial: String?): String?

    /** 取已保存的主题标识。未知标识由共享层回退到简洁。 */
    suspend fun loadTheme(): String

    /** 保存主题标识。持久化失败时抛出可展示的错误。 */
    suspend fun storeTheme(id: String)

    /** 读取上次选择的网格列数，首次使用时返回三列。 */
    suspend fun loadGridColumns(): Int

    /** 持久化两列或三列偏好，保存失败时抛出可展示的衣柜错误。 */
    suspend fun storeGridColumns(columns: Int)

    /** 打开本机的应用版本和 APK 更新页面，由宿主调度到平台界面线程。 */
    fun openAppUpdate()

    /** 首次读完衣柜与偏好后调用。宿主完成更新收尾，返回是否应提示本次覆盖更新已就绪。 */
    suspend fun completeStartup(): Boolean

    /** 读取品牌和系列及现有衣物的引用件数。 */
    suspend fun brands(): List<BrandEntry>

    /** 新建或更新指定品牌或系列，返回持久化 ID。 */
    suspend fun saveBrand(id: Long?, parentId: Long?, name: String, alias: String, spelling: String): Long

    /** 删除无子项且未被衣物引用的品牌或系列。 */
    suspend fun deleteBrand(id: Long)

    /** 打开 Android 备份与恢复页。 */
    fun openWardrobeBackup()

    /** 打开 Android 离线图文教程。 */
    fun openWardrobeGuide()

    /** 将页面状态更新排入 Kuikly 线程。调用可来自任意线程。 */
    fun dispatchToPage(task: () -> Unit)

    /** 关闭衣柜 UI，宿主在 Android 主线程执行。 */
    fun close()
}

class WardrobeError(message: String) : IllegalArgumentException(message)

fun normalizedName(value: String): String = value.trim().lowercase().split(Regex("\\s+")).joinToString(" ")

fun keywords(value: String): List<String> = normalizedName(value).split(' ').filter(String::isNotEmpty).distinct()

fun escapeSearchToken(value: String): String = value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")

fun moneyInput(cents: Long): String = "${cents / 100}.${(cents % 100).toString().padStart(2, '0')}"

fun moneyLabel(cents: Long): String = "¥${moneyInput(cents)}"

fun parseMoney(value: String): Long? {
    val text = value.trim()
    if (text.isEmpty()) return null
    if (!Regex("[0-9]+(?:\\.[0-9]{1,2})?").matches(text)) throw WardrobeError("金额请填写非负数字，最多两位小数。")
    val cents = text.substringBefore('.') + text.substringAfter('.', "").padEnd(2, '0')
    return cents.trimStart('0').ifEmpty { "0" }.toLongOrNull() ?: throw WardrobeError("金额过大。")
}

fun validateDate(value: String): String? {
    val text = value.trim()
    if (text.isEmpty()) return null
    val parts = text.split('-')
    if (!Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}").matches(text)) throw WardrobeError("日期请使用年-月-日格式。")
    val (year, month, day) = parts.map(String::toInt)
    val leap = year % 4 == 0 && (year % 100 != 0 || year % 400 == 0)
    val lengths = listOf(31, if (leap) 29 else 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31)
    if (year == 0 || month !in 1..12 || day !in 1..lengths[month - 1]) throw WardrobeError("日期不存在，请重新选择。")
    return text
}

fun makePrice(mode: PriceMode, full: String, deposit: String, balance: String, balanceUnknown: Boolean): Price = when (mode) {
    PriceMode.NONE -> Price(mode)
    PriceMode.FULL -> Price(mode, full = parseMoney(full) ?: throw WardrobeError("请填写全款金额。"))
    PriceMode.SPLIT -> {
        val first = parseMoney(deposit) ?: throw WardrobeError("请填写定金金额。")
        val second = if (balanceUnknown) null else parseMoney(balance) ?: throw WardrobeError("请填写尾款或选择尾款待补录。")
        if (second != null && first > Long.MAX_VALUE - second) throw WardrobeError("总价过大。")
        Price(mode, deposit = first, balance = second)
    }
}

fun <T : Comparable<T>> checkRange(start: T?, end: T?, label: String) {
    if (start != null && end != null && start > end) throw WardrobeError("${label}的起点不能大于终点。")
}

val defaultCategories: List<String> = listOf(
    "衬衣", "T 恤", "背心", "针织衫", "卫衣", "长袖打底衫",
    "西装外套", "夹克", "牛仔外套", "风衣", "大衣", "羽绒服",
    "短裤", "牛仔裤", "西装裤", "运动裤", "阔腿裤", "打底裤",
    "短裙", "及膝裙", "长裙", "百褶裙", "牛仔裙",
    "连衣裙", "洛丽塔", "连体裤", "礼服",
    "运动鞋", "跑鞋", "帆布鞋", "板鞋", "皮鞋", "高跟鞋", "凉鞋", "短靴", "长靴",
    "帽子", "棒球帽", "贝雷帽", "渔夫帽", "针织帽", "礼帽",
    "围巾", "披肩", "手套", "腰带", "袜子", "包袋", "发饰",
    "家居服", "泳装", "其他衣物",
)

internal expect fun wardrobeBackend(key: String): WardrobeBackend
