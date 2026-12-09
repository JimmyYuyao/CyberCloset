package com.wardrobe.app.storage

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update

/** 日历中的一条计划或实穿来源。 */
@Entity(tableName = "wear_entry", foreignKeys = [
    ForeignKey(entity = GroupRow::class, parentColumns = ["id"], childColumns = ["outfitId"], onDelete = ForeignKey.SET_NULL),
], indices = [Index("day", "status"), Index("outfitId")])
internal data class WearEntryRow(
    @PrimaryKey val id: String, val day: String, val status: String, val source: String,
    val outfitId: Long?, val title: String, val createdAt: Long, val revision: Long,
)

/** 在记录删除前保留衣物名称，原档案删除时清除可跳转的引用。 */
@Entity(tableName = "wear_entry_item", primaryKeys = ["entryId", "garmentKey"], foreignKeys = [
    ForeignKey(entity = WearEntryRow::class, parentColumns = ["id"], childColumns = ["entryId"], onDelete = ForeignKey.CASCADE),
    ForeignKey(entity = GarmentRow::class, parentColumns = ["id"], childColumns = ["garmentId"], onDelete = ForeignKey.SET_NULL),
], indices = [Index("garmentId", "entryId")])
internal data class WearItemRow(
    val entryId: String, val garmentKey: Long, val garmentId: Long?, val name: String, val position: Int,
)

/** 衣物与自然日的唯一计数，标记该日是否占用了一次无日期累计。 */
@Entity(tableName = "wear_day", primaryKeys = ["garmentId", "day"], foreignKeys = [
    ForeignKey(entity = GarmentRow::class, parentColumns = ["id"], childColumns = ["garmentId"], onDelete = ForeignKey.CASCADE),
], indices = [Index("day")])
internal data class WearDayRow(val garmentId: Long, val day: String, val fromUndated: Boolean)

/** 日历月视图使用的轻量状态。 */
internal data class WearMark(val day: String, val status: String)

/** 一条实穿来源中的一个成员键，用于按来源重组推荐样本。 */
internal data class SuggestionWearRow(val entryId: String, val day: String, val garmentKey: Long)

/** 服务于日历的 Room 接口，多步读写由仓储提供事务边界。 */
@Dao
internal interface WearDao {
    /** 从唯一自然日行统计指定 30 日与 90 日区间，只纳入截止日本身及以前。 */
    @Query("""SELECT garmentId, SUM(CASE WHEN day>=:start30 THEN 1 ELSE 0 END) AS days30, COUNT(*) AS days90
        FROM wear_day WHERE day>=:start90 AND day<=:endDay GROUP BY garmentId""")
    suspend fun statisticsDates(start30: String, start90: String, endDay: String): List<StatisticsWearRow>

    /** 通过直接成员索引查找套装，沿 ID 倒序分页。 */
    @Query("""SELECT g.* FROM group_member m JOIN wardrobe_group g ON g.id=m.groupId
        WHERE m.garmentId=:garment AND g.kind='OUTFIT' AND (:before IS NULL OR g.id<:before)
        ORDER BY g.id DESC LIMIT :limit""")
    suspend fun outfitMatches(garment: Long, before: Long?, limit: Int): List<GroupRow>

    /** 从衣物引用索引读取实穿来源，稳定游标保留同日各来源。 */
    @Query("""SELECT e.* FROM wear_entry_item i JOIN wear_entry e ON e.id=i.entryId
        WHERE i.garmentId=:garment AND e.status='WORN' AND (
            :beforeDay IS NULL OR e.day<:beforeDay OR (e.day=:beforeDay AND (
                e.createdAt<:beforeTime OR (e.createdAt=:beforeTime AND e.id<:beforeId))))
        ORDER BY e.day DESC,e.createdAt DESC,e.id DESC LIMIT :limit""")
    suspend fun wornMatches(garment: Long, beforeDay: String?, beforeTime: Long?, beforeId: String?, limit: Int): List<WearEntryRow>

    /** 在日期窗口内读取包含起点的每个实穿来源的完整成员，保留已删除衣物的键。 */
    @Query("""SELECT e.id AS entryId, e.day, i.garmentKey FROM wear_entry_item seed
        JOIN wear_entry e ON e.id = seed.entryId JOIN wear_entry_item i ON i.entryId = e.id
        WHERE seed.garmentId=:garment AND e.status='WORN' AND e.day BETWEEN :firstDay AND :lastDay""")
    suspend fun suggestionWear(garment: Long, firstDay: String, lastDay: String): List<SuggestionWearRow>

    /** 读取指定自然日的来源，已穿优先，同状态按录入时间显示。 */
    @Query("SELECT * FROM wear_entry WHERE day=:day ORDER BY status DESC, createdAt, id")
    suspend fun entries(day: String): List<WearEntryRow>

    /** 在指定年月前缀内返回日期与状态，重复状态合并。 */
    @Query("SELECT DISTINCT day,status FROM wear_entry WHERE day LIKE :pattern")
    suspend fun marks(pattern: String): List<WearMark>

    /** 按稳定 ID 读取来源，不存在时为空。 */
    @Query("SELECT * FROM wear_entry WHERE id=:id")
    suspend fun entry(id: String): WearEntryRow?

    /** 返回保存时的成员顺序。 */
    @Query("SELECT * FROM wear_entry_item WHERE entryId=:id ORDER BY position")
    suspend fun items(id: String): List<WearItemRow>

    /** 插入新来源，冲突时终止事务。 */
    @Insert suspend fun insert(row: WearEntryRow)

    /** 更新已核对版本的来源。 */
    @Update suspend fun update(row: WearEntryRow)

    /** 删除来源，并由外键移除其成员。 */
    @Query("DELETE FROM wear_entry WHERE id=:id")
    suspend fun remove(id: String)

    /** 替换成员清单前清除旧项。 */
    @Query("DELETE FROM wear_entry_item WHERE entryId=:id")
    suspend fun clearItems(id: String)

    /** 保存逐件快照，重复键拒绝写入。 */
    @Insert suspend fun addItems(items: List<WearItemRow>)

    /** 检查另一条已穿来源是否支撑该衣物与日期。 */
    @Query("""SELECT EXISTS(SELECT 1 FROM wear_entry_item i JOIN wear_entry e ON e.id=i.entryId
        WHERE i.garmentId=:garment AND e.day=:day AND e.status='WORN' AND e.id<>:excluded)""")
    suspend fun hasSource(garment: Long, day: String, excluded: String): Boolean

    /** 读取衣物指定日期的去重行。 */
    @Query("SELECT * FROM wear_day WHERE garmentId=:garment AND day=:day")
    suspend fun dated(garment: Long, day: String): WearDayRow?

    /** 写入首次出现的已穿日期。 */
    @Insert suspend fun addDay(row: WearDayRow)

    /** 最后一条来源消失时清除该日期。 */
    @Query("DELETE FROM wear_day WHERE garmentId=:garment AND day=:day")
    suspend fun removeDay(garment: Long, day: String)

    /** 按自然日倒序读取日期历史。 */
    @Query("SELECT day FROM wear_day WHERE garmentId=:garment ORDER BY day DESC")
    suspend fun dates(garment: Long): List<String>

    /** 返回由唯一日期行汇总的穿着天数。 */
    @Query("SELECT count(*) FROM wear_day WHERE garmentId=:garment")
    suspend fun dateCount(garment: Long): Long
}
