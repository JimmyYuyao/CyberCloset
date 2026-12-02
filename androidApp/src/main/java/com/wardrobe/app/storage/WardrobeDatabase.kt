package com.wardrobe.app.storage

import android.content.Context
import androidx.room.Dao
import androidx.room.ColumnInfo
import androidx.room.Database
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RawQuery
import androidx.room.Relation
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteQuery

@Entity(
    tableName = "category",
    foreignKeys = [ForeignKey(entity = CategoryRow::class, parentColumns = ["id"], childColumns = ["parentId"], onDelete = ForeignKey.RESTRICT)],
    indices = [Index(value = ["parentId", "nameKey"], unique = true)],
)
internal data class CategoryRow(@PrimaryKey(autoGenerate = true) val id: Long = 0, val parentId: Long?, val name: String, val nameKey: String)

@Entity(
    tableName = "garment",
    foreignKeys = [ForeignKey(entity = CategoryRow::class, parentColumns = ["id"], childColumns = ["categoryId"], onDelete = ForeignKey.RESTRICT)],
    indices = [Index("categoryId"), Index("purchasedOn"), Index("total"), Index("updatedAt")],
)
internal data class GarmentRow(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val categoryId: Long,
    val name: String,
    val nameKey: String,
    val purchasedOn: String?,
    val priceMode: String,
    val full: Long?,
    val deposit: Long?,
    val balance: Long?,
    val total: Long?,
    val rating: Int?,
    val notes: String,
    val createdAt: Long,
    val updatedAt: Long,
    val size: String?,
    @ColumnInfo(defaultValue = "0") val wearCount: Long,
    @ColumnInfo(defaultValue = "0") val manualColors: Boolean,
)

@Entity(
    tableName = "photo",
    foreignKeys = [ForeignKey(entity = GarmentRow::class, parentColumns = ["id"], childColumns = ["garmentId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index(value = ["garmentId", "position"], unique = true)],
)
internal data class PhotoRow(@PrimaryKey val photoKey: String, val garmentId: Long, val position: Int)

@Entity(
    tableName = "garment_color",
    primaryKeys = ["garmentId", "color"],
    foreignKeys = [ForeignKey(entity = GarmentRow::class, parentColumns = ["id"], childColumns = ["garmentId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("color")],
)
internal data class ColorRow(val garmentId: Long, val color: String, val position: Int, val manual: Boolean)

@Entity(tableName = "catalog_metadata")
internal data class CatalogMetadata(@PrimaryKey val key: String)

internal data class GarmentWithParts(
    @Embedded val garment: GarmentRow,
    @Relation(parentColumn = "id", entityColumn = "garmentId") val photos: List<PhotoRow>,
    @Relation(parentColumn = "id", entityColumn = "garmentId") val colors: List<ColorRow>,
)

/** 按 SQLite 约束读取和修改衣柜数据；组合写入由仓储包在事务中。 */
@Dao
internal interface WardrobeDao {
    /** 判断分类预置是否已执行，空库也须保留已初始化状态。 */
    @Query("SELECT EXISTS(SELECT 1 FROM catalog_metadata WHERE `key` = 'category-seed')") suspend fun seeded(): Boolean

    /** 记录分类预置完成。 */
    @Insert suspend fun markSeeded(marker: CatalogMetadata)

    /** 按创建顺序返回完整分类。 */
    @Query("SELECT * FROM category ORDER BY id") suspend fun categories(): List<CategoryRow>

    /** 读取分类，未找到时返回空。 */
    @Query("SELECT * FROM category WHERE id = :id") suspend fun category(id: Long): CategoryRow?

    /** 查找同级的规范化名称，空父级匹配一级分组。 */
    @Query("SELECT * FROM category WHERE parentId IS :parentId AND nameKey = :key LIMIT 1")
    suspend fun sameName(parentId: Long?, key: String): CategoryRow?

    /** 插入分类并返回分配的 ID。 */
    @Insert suspend fun addCategory(row: CategoryRow): Long

    /** 通过已有 ID 更新分类。 */
    @Update suspend fun updateCategory(row: CategoryRow)

    /** 检查分组是否有二级种类。 */
    @Query("SELECT EXISTS(SELECT 1 FROM category WHERE parentId = :id)") suspend fun hasChildren(id: Long): Boolean

    /** 统计当前类别和直属子类中的衣物。 */
    @Query("SELECT count(*) FROM garment WHERE categoryId = :id OR categoryId IN (SELECT id FROM category WHERE parentId = :id)")
    suspend fun categoryCount(id: Long): Int

    /** 将原类别下的衣物关联到目标类别。 */
    @Query("UPDATE garment SET categoryId = :target WHERE categoryId = :source") suspend fun moveCategory(source: Long, target: Long)

    /** 删空类别，数据库外键阻止删除仍被引用的类别。 */
    @Query("DELETE FROM category WHERE id = :id") suspend fun deleteCategory(id: Long)

    /** 读取当前条件的衣物列表，按仓储生成的安全排序查询。 */
    @Transaction @RawQuery suspend fun search(query: SupportSQLiteQuery): List<GarmentWithParts>

    /** 对查询使用的同一筛选条件计数。 */
    @RawQuery suspend fun count(query: SupportSQLiteQuery): Int

    /** 读档案及其图片和颜色，找不到时返回空。 */
    @Transaction @Query("SELECT * FROM garment WHERE id = :id") suspend fun garment(id: Long): GarmentWithParts?

    /** 新增档案并返回分配的 ID。 */
    @Insert suspend fun addGarment(row: GarmentRow): Long

    /** 更新已有档案并返回受影响行数。 */
    @Update suspend fun updateGarment(row: GarmentRow): Int

    /** 读取当前已保存的穿着次数，档案不存在时返回空。 */
    @Query("SELECT wearCount FROM garment WHERE id = :id") suspend fun wearCount(id: Long): Long?

    /** 仅更新穿着次数，保持衣物的查询排序和其他字段。 */
    @Query("UPDATE garment SET wearCount = :count WHERE id = :id") suspend fun updateWearCount(id: Long, count: Long)

    /** 记录颜色是否经过人工调整及相册修改时间，保持衣物正文和穿着次数。 */
    @Query("UPDATE garment SET updatedAt = :time, manualColors = :manualColors WHERE id = :id")
    suspend fun updateAlbumMetadata(id: Long, time: Long, manualColors: Boolean)

    /** 删除档案，关联的数据库记录由外键清除。 */
    @Query("DELETE FROM garment WHERE id = :id") suspend fun deleteGarment(id: Long)

    /** 清除档案的旧照片引用，供同一事务替换。 */
    @Query("DELETE FROM photo WHERE garmentId = :id") suspend fun clearPhotos(id: Long)

    /** 清除档案的旧颜色，供同一事务替换。 */
    @Query("DELETE FROM garment_color WHERE garmentId = :id") suspend fun clearColors(id: Long)

    /** 写入已定位的照片引用。 */
    @Insert suspend fun addPhotos(rows: List<PhotoRow>)

    /** 写入有效颜色及其排序。 */
    @Insert suspend fun addColors(rows: List<ColorRow>)

    /** 判断图片键是否仍被已保存档案引用。 */
    @Query("SELECT EXISTS(SELECT 1 FROM photo WHERE photoKey = :key)") suspend fun photoReferenced(key: String): Boolean

    /** 返回全部引用键，供启动时检查孤立文件。 */
    @Query("SELECT photoKey FROM photo") suspend fun photoKeys(): List<String>
}

@Database(entities = [CategoryRow::class, GarmentRow::class, PhotoRow::class, ColorRow::class, CatalogMetadata::class], version = 2)
internal abstract class WardrobeDatabase : RoomDatabase() {
    abstract fun wardrobe(): WardrobeDao

    companion object {
        @Volatile private var instance: WardrobeDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            /** 增加尺码、计数和颜色确认标记，按照原关联颜色还原手调状态。 */
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE garment ADD COLUMN size TEXT")
                db.execSQL("ALTER TABLE garment ADD COLUMN wearCount INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE garment ADD COLUMN manualColors INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE garment SET manualColors = 1 WHERE EXISTS (SELECT 1 FROM garment_color WHERE garmentId = garment.id AND manual = 1)")
            }
        }

        fun open(context: Context): WardrobeDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, WardrobeDatabase::class.java, "wardrobe.db")
                .addMigrations(MIGRATION_1_2)
                .build().also { instance = it }
        }
    }
}
