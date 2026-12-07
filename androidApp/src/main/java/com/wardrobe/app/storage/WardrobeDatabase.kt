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
    indices = [Index(value = ["parentId", "nameKey"], unique = true), Index(value = ["nameKey"], unique = true)],
)
internal data class CategoryRow(@PrimaryKey(autoGenerate = true) val id: Long = 0, val parentId: Long?, val name: String, val nameKey: String)

@Entity(tableName = "brand_entry",
    foreignKeys = [ForeignKey(entity = BrandRow::class, parentColumns = ["id"], childColumns = ["parentId"], onDelete = ForeignKey.RESTRICT)],
    indices = [Index(value = ["parentId", "nameKey"], unique = true)])
internal data class BrandRow(@PrimaryKey(autoGenerate = true) val id: Long = 0, val parentId: Long?,
    val name: String, val nameKey: String, val alias: String, val pronunciation: String, val initials: String, val spelling: String)

@Entity(tableName = "appearance_preference")
internal data class AppearancePreference(@PrimaryKey val key: String, val value: String)

@Entity(
    tableName = "garment",
    foreignKeys = [
        ForeignKey(entity = CategoryRow::class, parentColumns = ["id"], childColumns = ["categoryId"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(entity = BrandRow::class, parentColumns = ["id"], childColumns = ["brandId"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(entity = BrandRow::class, parentColumns = ["id"], childColumns = ["seriesId"], onDelete = ForeignKey.RESTRICT),
    ],
    indices = [Index("categoryId"), Index("purchasedOn"), Index("total"), Index("updatedAt"), Index("brandId"), Index("seriesId")],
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
    val brandId: Long? = null,
    val seriesId: Long? = null,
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

@Entity(tableName = "wardrobe_group", indices = [Index(value = ["kind", "nameKey"], unique = true)])
internal data class GroupRow(@PrimaryKey(autoGenerate = true) val id: Long = 0, val name: String, val nameKey: String, val kind: String)

@Entity(
    tableName = "group_member", primaryKeys = ["groupId", "garmentId"],
    foreignKeys = [
        ForeignKey(entity = GroupRow::class, parentColumns = ["id"], childColumns = ["groupId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = GarmentRow::class, parentColumns = ["id"], childColumns = ["garmentId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("garmentId")],
)
internal data class GroupMemberRow(val groupId: Long, val garmentId: Long, val slot: String)

internal data class GroupMemberCover(val groupId: Long, val garmentId: Long, val slot: String, val name: String, val photoKey: String?)
internal data class GarmentAmount(val id: Long, val name: String, val priceMode: String, val full: Long?, val deposit: Long?, val balance: Long?)

/** 按 SQLite 约束读取和修改衣柜数据；组合写入由仓储包在事务中。 */
@Dao
internal interface WardrobeDao {
    /** 读取全部分组及套装，按创建次序倒排。 */
    @Query("SELECT * FROM wardrobe_group ORDER BY id DESC") suspend fun groups(): List<GroupRow>

    /** 按稳定 ID 读取分组，已删除时返回空。 */
    @Query("SELECT * FROM wardrobe_group WHERE id = :id") suspend fun group(id: Long): GroupRow?

    /** 查找同类型且规范化名称相同的分组。 */
    @Query("SELECT id FROM wardrobe_group WHERE kind = :kind AND nameKey = :key") suspend fun sameGroup(kind: String, key: String): Long?

    /** 新建分组并返回 ID。重复的同类名称由调用方提示。 */
    @Insert suspend fun addGroup(row: GroupRow): Long

    /** 按原 ID 更新分组的名称。 */
    @Update suspend fun updateGroup(row: GroupRow)

    /** 删除组与关联成员，原衣物和照片保留。 */
    @Query("DELETE FROM wardrobe_group WHERE id = :id") suspend fun deleteGroup(id: Long)

    /** 读取成员和第一张照片的键，未录入照片时封面为空。 */
    @Query("SELECT m.groupId, m.garmentId, m.slot, g.name, p.photoKey FROM group_member m JOIN garment g ON g.id=m.garmentId LEFT JOIN photo p ON p.garmentId=g.id AND p.position=0 ORDER BY m.rowid")
    suspend fun memberCovers(): List<GroupMemberCover>

    /** 读取组与衣物关系，用于计算多个组的成员并集。 */
    @Query("SELECT * FROM group_member") suspend fun memberships(): List<GroupMemberRow>

    /** 添加成员，已有成员不重复写入且保留位置。 */
    @Insert(onConflict = androidx.room.OnConflictStrategy.IGNORE) suspend fun addMembers(members: List<GroupMemberRow>)

    /** 移除一个成员引用。重复移除同一个引用可安全执行。 */
    @Query("DELETE FROM group_member WHERE groupId=:group AND garmentId=:garment") suspend fun removeMember(group: Long, garment: Long)

    /** 修改成员位置，返回修改行数。 */
    @Query("UPDATE group_member SET slot=:slot WHERE groupId=:group AND garmentId=:garment")
    suspend fun updateSlot(group: Long, garment: Long, slot: String): Int

    /** 读取统计所需的单品价格，不加载照片及其他详情。 */
    @Query("SELECT id, name, priceMode, full, deposit, balance FROM garment ORDER BY updatedAt DESC, id DESC")
    suspend fun garmentAmounts(): List<GarmentAmount>

    /** 返回品牌和系列原始记录，调用方负责按选定排序键排序。 */
    @Query("SELECT * FROM brand_entry ORDER BY id") suspend fun brands(): List<BrandRow>

    /** 读取稳定品牌或系列 ID。 */
    @Query("SELECT * FROM brand_entry WHERE id = :id") suspend fun brand(id: Long): BrandRow?

    /** 在同级检查规范化名称是否已存在。 */
    @Query("SELECT * FROM brand_entry WHERE parentId IS :parent AND nameKey = :key LIMIT 1")
    suspend fun sameBrand(parent: Long?, key: String): BrandRow?

    /** 插入品牌或系列，返回生成的 ID。 */
    @Insert suspend fun addBrand(row: BrandRow): Long

    /** 更新同一 ID 的品牌或系列。 */
    @Update suspend fun updateBrand(row: BrandRow)

    /** 统计品牌或系列直接引用的衣物。 */
    @Query("SELECT count(*) FROM garment WHERE brandId = :id OR seriesId = :id") suspend fun brandUses(id: Long): Int

    /** 删除通过外键校验的品牌或系列。 */
    @Query("DELETE FROM brand_entry WHERE id = :id") suspend fun deleteBrand(id: Long)

    /** 读取已存在的初始化标记。 */
    @Query("SELECT EXISTS(SELECT 1 FROM catalog_metadata WHERE `key` = :key)") suspend fun hasMarker(key: String): Boolean

    /** 读取当前外观偏好。 */
    @Query("SELECT value FROM appearance_preference WHERE `key` = :key") suspend fun preference(key: String): String?

    /** 在事务中记录单个外观偏好。 */
    @Insert(onConflict = androidx.room.OnConflictStrategy.REPLACE) suspend fun putPreference(record: AppearancePreference)
    /** 判断分类预置是否已执行，空库也须保留已初始化状态。 */
    @Query("SELECT EXISTS(SELECT 1 FROM catalog_metadata WHERE `key` = 'category-seed')") suspend fun seeded(): Boolean

    /** 记录分类预置完成。 */
    @Insert suspend fun markSeeded(marker: CatalogMetadata)

    /** 按创建顺序返回完整分类。 */
    @Query("SELECT * FROM category ORDER BY id") suspend fun categories(): List<CategoryRow>

    /** 读取分类，未找到时返回空。 */
    @Query("SELECT * FROM category WHERE id = :id") suspend fun category(id: Long): CategoryRow?

    /** 按规范化名称查找单层种类。 */
    @Query("SELECT * FROM category WHERE nameKey = :key LIMIT 1")
    suspend fun sameName(key: String): CategoryRow?

    /** 插入分类并返回分配的 ID。 */
    @Insert suspend fun addCategory(row: CategoryRow): Long

    /** 通过已有 ID 更新分类。 */
    @Update suspend fun updateCategory(row: CategoryRow)

    /** 统计直接引用指定种类的衣物。 */
    @Query("SELECT count(*) FROM garment WHERE categoryId = :id")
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

@Database(entities = [CategoryRow::class, BrandRow::class, GarmentRow::class, PhotoRow::class, ColorRow::class,
    CatalogMetadata::class, AppearancePreference::class, GroupRow::class, GroupMemberRow::class], version = 4)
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

        val MIGRATION_2_3 = object : Migration(2, 3) {
            /** 添加品牌层级及偏好表，旧衣物通过可空外键保留原有字段。 */
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE brand_entry (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, parentId INTEGER, name TEXT NOT NULL, nameKey TEXT NOT NULL, alias TEXT NOT NULL, pronunciation TEXT NOT NULL, initials TEXT NOT NULL, spelling TEXT NOT NULL, FOREIGN KEY(parentId) REFERENCES brand_entry(id) ON UPDATE NO ACTION ON DELETE RESTRICT)")
                db.execSQL("CREATE UNIQUE INDEX index_brand_entry_parentId_nameKey ON brand_entry (parentId, nameKey)")
                db.execSQL("CREATE TABLE appearance_preference (`key` TEXT NOT NULL PRIMARY KEY, value TEXT NOT NULL)")
                db.execSQL("ALTER TABLE garment ADD COLUMN brandId INTEGER REFERENCES brand_entry(id) ON DELETE RESTRICT")
                db.execSQL("ALTER TABLE garment ADD COLUMN seriesId INTEGER REFERENCES brand_entry(id) ON DELETE RESTRICT")
                db.execSQL("CREATE INDEX index_garment_brandId ON garment (brandId)")
                db.execSQL("CREATE INDEX index_garment_seriesId ON garment (seriesId)")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            /** 保留具体种类及档案关联，创建独立分组和成员表。 */
            override fun migrate(db: SupportSQLiteDatabase) {
                val old = db.query("SELECT id,parentId,name,nameKey FROM category").use { cursor ->
                    buildList {
                        while (cursor.moveToNext()) add(CategoryRow(cursor.getLong(0),
                            if (cursor.isNull(1)) null else cursor.getLong(1), cursor.getString(2), cursor.getString(3)))
                    }
                }
                val used = db.query("SELECT DISTINCT categoryId FROM garment").use { cursor ->
                    buildSet { while (cursor.moveToNext()) add(cursor.getLong(0)) }
                }
                val flat = flattenLegacyCategories(old, used)
                for (row in flat) {
                    db.execSQL("UPDATE category SET parentId=NULL,name=?,nameKey=? WHERE id=?", arrayOf<Any>(row.name, row.nameKey, row.id))
                }
                val keep = flat.mapTo(mutableSetOf()) { it.id }
                for (row in old) if (row.id !in keep) db.execSQL("DELETE FROM category WHERE id=?", arrayOf(row.id))
                if (flat.isNotEmpty()) db.execSQL("INSERT OR IGNORE INTO catalog_metadata (`key`) VALUES ('category-seed')")
                db.execSQL("CREATE UNIQUE INDEX index_category_nameKey ON category (nameKey)")
                db.execSQL("CREATE TABLE wardrobe_group (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, nameKey TEXT NOT NULL, kind TEXT NOT NULL)")
                db.execSQL("CREATE UNIQUE INDEX index_wardrobe_group_kind_nameKey ON wardrobe_group (kind, nameKey)")
                db.execSQL("CREATE TABLE group_member (groupId INTEGER NOT NULL, garmentId INTEGER NOT NULL, slot TEXT NOT NULL, PRIMARY KEY(groupId,garmentId), FOREIGN KEY(groupId) REFERENCES wardrobe_group(id) ON DELETE CASCADE, FOREIGN KEY(garmentId) REFERENCES garment(id) ON DELETE CASCADE)")
                db.execSQL("CREATE INDEX index_group_member_garmentId ON group_member (garmentId)")
            }
        }

        fun open(context: Context): WardrobeDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, WardrobeDatabase::class.java, "wardrobe.db")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                .build().also { instance = it }
        }
    }
}
