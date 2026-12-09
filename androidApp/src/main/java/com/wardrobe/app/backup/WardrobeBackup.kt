package com.wardrobe.app.backup

import android.content.Context
import android.content.ContentValues
import android.database.Cursor
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.room.Room
import androidx.room.withTransaction
import androidx.sqlite.db.SupportSQLiteDatabase
import com.wardrobe.app.mediaLock
import com.wardrobe.app.storage.CategoryRow
import com.wardrobe.app.storage.GroupHierarchy
import com.wardrobe.app.storage.GroupRow
import com.wardrobe.app.storage.WardrobeDatabase
import com.wardrobe.app.storage.WardrobeStore
import com.wardrobe.app.storage.flattenLegacyCategories
import com.wardrobe.shared.catalog.normalizedName
import com.wardrobe.shared.catalog.GROUP_DEPTH_LIMIT
import com.wardrobe.shared.catalog.WardrobeError
import com.wardrobe.shared.catalog.validWearDay
import com.wardrobe.shared.catalog.validatedMainStyle
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.security.MessageDigest
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** 用于在确认恢复前展示备份的来源和内容。 */
internal data class BackupSummary(
    val timestamp: Long,
    val sourceVersion: String,
    val garments: Int,
    val photos: Int,
    val brands: Int,
    val series: Int,
    val groups: Int,
)
/** 表示可向用户直接说明的备份校验失败。 */
internal class BackupRejected(message: String) : IllegalArgumentException(message)
/** 持有通过校验的备份记录与本次导入的私有暂存目录。 */
internal data class PreparedWardrobe(val folder: File, val rows: JSONObject, val summary: BackupSummary)

/** 将设备备份处理限制在专用暂存目录及固定的本地衣柜表。 */
internal class WardrobeBackup(private val context: Context, private val store: WardrobeStore) {
    private val media = File(context.filesDir, "wardrobe-photos")
    private val stageRoot = File(context.filesDir, "wardrobe-restore")

    /** 获取能与备份文件一并展示的目标数据状态。 */
    suspend fun hasUserData(): Boolean {
        store.categories()
        store.brands()
        val legacy = context.getSharedPreferences("wardrobe-appearance", Context.MODE_PRIVATE)
        store.migrateAppearance(legacy.getString("theme", null),
            legacy.getInt("grid-columns", 3).takeIf { legacy.contains("grid-columns") })
        val present = snapshot(store.db)
        if (listOf("garment", "appearance_preference", "wardrobe_group", "wear_entry").any { present.rows(it).length() > 0 }) return true
        val fresh = Room.inMemoryDatabaseBuilder(context, WardrobeDatabase::class.java).build()
        return try {
            val empty = WardrobeStore(fresh)
            empty.categories()
            empty.brands()
            val initial = snapshot(fresh)
            listOf("category", "brand_entry").any { present.rows(it).toString() != initial.rows(it).toString() }
        } finally {
            fresh.close()
        }
    }

    /** 写完并关闭整个 ZIP 后返回导出摘要，媒体在写入期间与快照保持一致。 */
    suspend fun export(uri: Uri): BackupSummary = mediaLock.withLock {
        store.categories()
        store.brands()
        val rows = snapshot(store.db)
        val exportedAt = System.currentTimeMillis()
        val sourceVersion = context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
        val files = mediaNames(rows)
        val json = rows.toString().toByteArray(Charsets.UTF_8)
        val manifest = JSONObject().put("format", "CyberCloset").put("version", 5)
            .put("exportedAt", exportedAt).put("applicationVersion", sourceVersion)
            .put("records", sha256(json.inputStream()))
        val digests = JSONObject()
        val output = context.contentResolver.openOutputStream(uri, "wt") ?: throw BackupRejected("无法打开导出位置。")
        ZipOutputStream(output.buffered()).use { zip ->
            zip.putNextEntry(ZipEntry("wardrobe.json"))
            zip.write(json)
            zip.closeEntry()
            for (name in files) {
                val file = File(media, name)
                if (!file.isFile) throw BackupRejected("当前衣柜有照片文件无法读取。")
                digests.put(name, file.inputStream().use(::sha256))
                zip.putNextEntry(ZipEntry("photos/$name"))
                file.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
            manifest.put("photos", digests)
            zip.putNextEntry(ZipEntry("manifest.json"))
            zip.write(manifest.toString().toByteArray(Charsets.UTF_8))
            zip.closeEntry()
        }
        summary(rows, exportedAt, sourceVersion)
    }

    /** 解包并核对备份格式、记录约束及图片后返回可预览的暂存对象。 */
    suspend fun prepare(uri: Uri): PreparedWardrobe {
        if (!stageRoot.exists() && !stageRoot.mkdirs()) throw BackupRejected("无法创建恢复暂存目录。")
        val cutoff = System.currentTimeMillis() - 24 * 60 * 60 * 1000L
        stageRoot.listFiles()?.filter { it.lastModified() < cutoff }?.forEach { it.deleteRecursively() }
        val stage = File(stageRoot, UUID.randomUUID().toString())
        if (!stage.mkdir()) throw BackupRejected("无法保存恢复暂存文件。")
        try {
            val input = context.contentResolver.openInputStream(uri) ?: throw BackupRejected("无法打开备份文件。")
            var uncompressed = 0L
            val seen = mutableSetOf<String>()
            ZipInputStream(input.buffered()).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    val path = entry.name
                    val filename = path.removePrefix("photos/")
                    val photo = path.startsWith("photos/") && photoName.matches(filename)
                    if (entry.isDirectory || !seen.add(path) || (!photo && path !in recordFiles)) {
                        throw BackupRejected("备份包含未知或重复的文件。")
                    }
                    val max = if (photo) 32L * 1024 * 1024 else 64L * 1024 * 1024
                    val written = File(stage, filename).outputStream().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        var count = 0L
                        while (true) {
                            val n = zip.read(buffer)
                            if (n < 0) break
                            count += n
                            uncompressed += n
                            if (count > max || uncompressed > 4L * 1024 * 1024 * 1024) throw BackupRejected("备份解包超过支持的大小。")
                            output.write(buffer, 0, n)
                        }
                        count
                    }
                    if (written == 0L) throw BackupRejected("备份包含空文件。")
                    zip.closeEntry()
                }
            }
            if (!seen.containsAll(recordFiles)) throw BackupRejected("此文件缺少衣柜备份清单。")
            val manifest = JSONObject(File(stage, "manifest.json").readText())
            val version = manifest.getInt("version")
            if (manifest.getString("format") != "CyberCloset" || version !in 1..5) {
                throw BackupRejected("此备份格式或版本不受支持。")
            }
            val records = File(stage, "wardrobe.json")
            if (records.inputStream().use(::sha256) != manifest.getString("records")) throw BackupRejected("衣柜记录的校验失败。")
            val rows = JSONObject(records.readText())
            if (version == 1) upgradeLegacyRecords(rows)
            if (version == 2) upgradeFlatGroups(rows)
            if (version < 4) upgradeWearRecords(rows)
            if (version < 5) upgradeMainStyles(rows)
            val files = mediaNames(rows)
            val checks = manifest.getJSONObject("photos")
            if (files.toSet() != checks.keys().asSequence().toSet() ||
                files.map { "photos/$it" }.toSet() != seen - recordFiles) throw BackupRejected("备份中的照片不完整。")
            for (name in files) {
                val file = File(stage, name)
                if (file.inputStream().use(::sha256) != checks.getString(name)) throw BackupRejected("照片校验失败。")
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.absolutePath, bounds)
                if (bounds.outWidth !in 1..8192 || bounds.outHeight !in 1..8192) throw BackupRejected("备份含不可读取的照片。")
            }
            val verification = Room.inMemoryDatabaseBuilder(context, WardrobeDatabase::class.java).build()
            try {
                replaceRows(verification, rows)
            } finally {
                verification.close()
            }
            val sourceVersion = manifest.getString("applicationVersion")
            return PreparedWardrobe(stage, rows, summary(rows, manifest.getLong("exportedAt"), sourceVersion))
        } catch (failure: Throwable) {
            stage.deleteRecursively()
            throw failure
        }
    }

    /** 在校验原始摘要后升级旧备份的表集合和种类，不改写用户的 ZIP。 */
    private fun upgradeLegacyRecords(rows: JSONObject) {
        if (rows.keys().asSequence().toSet() != tables.map { it.first }.toSet() - groupTables - wearTables) {
            throw BackupRejected("旧版备份记录类型不完整。")
        }
        val categoryRows = rows.rows("category")
        val categoryFields = setOf("id", "name", "nameKey", "parentId")
        val old = (0 until categoryRows.length()).map { index ->
            val row = categoryRows.getJSONObject(index)
            val parent = row.get("parentId")
            val id = row.get("id")
            if (row.keys().asSequence().toSet() != categoryFields || (id !is Int && id !is Long) ||
                (parent != JSONObject.NULL && parent !is Int && parent !is Long) ||
                row.get("name") !is String || row.get("nameKey") !is String
            ) throw BackupRejected("旧版备份的种类字段有误。")
            CategoryRow((id as Number).toLong(), (parent as? Number)?.toLong(), row.getString("name"), row.getString("nameKey"))
        }
        val garments = rows.rows("garment")
        val used = (0 until garments.length()).mapTo(mutableSetOf()) { garments.getJSONObject(it).getLong("categoryId") }
        val flattened = try {
            flattenLegacyCategories(old, used)
        } catch (_: IllegalArgumentException) {
            throw BackupRejected("旧版备份的种类关联有误。")
        }
        rows.put("category", JSONArray().apply {
            for (row in flattened) put(JSONObject().put("id", row.id).put("parentId", JSONObject.NULL)
                .put("name", row.name).put("nameKey", row.nameKey))
        })
        for (table in groupTables) rows.put(table, JSONArray())
    }

    /** 保留旧格式的累计，给尚未提供日期的备份补齐空日历。 */
    private fun upgradeWearRecords(rows: JSONObject) {
        if (wearTables.any(rows::has)) throw BackupRejected("旧版备份包含未知的穿搭记录。")
        val garments = rows.rows("garment")
        for (index in 0 until garments.length()) {
            val item = garments.getJSONObject(index)
            if (item.has("undatedWearCount")) throw BackupRejected("旧版备份包含未知的穿着字段。")
            item.put("undatedWearCount", item.get("wearCount"))
        }
        for (table in wearTables) rows.put(table, JSONArray())
    }

    /** 旧备份在摘要通过后补入空主风格，保留原始文件。 */
    private fun upgradeMainStyles(rows: JSONObject) {
        val garments = rows.rows("garment")
        for (index in 0 until garments.length()) {
            val garment = garments.getJSONObject(index)
            if (garment.has("mainStyle")) throw BackupRejected("旧版备份包含未知的主风格字段。")
            garment.put("mainStyle", JSONObject.NULL)
        }
    }

    /** 校验过摘要的平面组原样迁移到顶层。 */
    private fun upgradeFlatGroups(rows: JSONObject) {
        val groups = rows.rows("wardrobe_group")
        for (index in 0 until groups.length()) {
            val group = groups.getJSONObject(index)
            if (group.has("parentId")) throw BackupRejected("旧版备份包含不支持的分组层级。")
            group.put("parentId", JSONObject.NULL)
        }
    }

    /** 先验证每条父链及重名约束，再返回父级优先的恢复顺序。 */
    private fun orderedGroupRecords(records: List<JSONObject>): List<JSONObject> {
        val parsed = records.map { row ->
            val id = row.get("id")
            val parent = row.get("parentId")
            if ((id !is Int && id !is Long) || (parent != JSONObject.NULL && parent !is Int && parent !is Long)) {
                throw BackupRejected("备份的分组编号无效。")
            }
            GroupRow((id as Number).toLong(), row.getString("name"), row.getString("nameKey"), row.getString("kind"),
                (parent as? Number)?.toLong())
        }
        if (parsed.any { it.id <= 0 } || parsed.map { it.id }.toSet().size != parsed.size ||
            parsed.map { Triple(it.parentId, it.kind, it.nameKey) }.toSet().size != parsed.size) {
            throw BackupRejected("备份包含重复或无效的分组。")
        }
        val tree = GroupHierarchy(parsed)
        val depths = try {
            parsed.associate { it.id to tree.path(it.id).size }
        } catch (failure: WardrobeError) {
            throw BackupRejected(failure.message ?: "备份分组层级无效。")
        }
        return records.sortedBy { depths.getValue(it.getLong("id")) }
    }

    /** 先完成新照片，再用一个数据库事务切换记录与偏好，旧照片随后清理。 */
    suspend fun restore(prepared: PreparedWardrobe) = mediaLock.withLock {
        val originalKeys = store.photoKeys()
        if (!media.exists() && !media.mkdirs()) throw BackupRejected("无法创建照片存储目录。")
        val created = mutableListOf<File>()
        val rows = JSONObject(prepared.rows.toString())
        val photos = rows.rows("photo")
        var committed = false
        try {
            for (i in 0 until photos.length()) {
                val record = photos.getJSONObject(i)
                val old = record.getString("photoKey")
                val new = UUID.randomUUID().toString()
                for (suffix in photoSuffixes) {
                    val file = File(media, new + suffix)
                    created += file
                    File(prepared.folder, old + suffix).inputStream().use { input ->
                        file.outputStream().use { output ->
                            input.copyTo(output)
                            output.fd.sync()
                        }
                    }
                }
                record.put("photoKey", new)
            }
            replaceRows(store.db, rows)
            committed = true
        } finally {
            if (!committed) {
                // 若协程在事务结束边缘取消，以数据库中的引用为准。
                val existing = kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) { store.photoKeys() }
                created.filterNot { it.name.substringBefore('.') in existing }.forEach(File::delete)
            }
        }
        for (key in originalKeys) for (suffix in photoSuffixes) File(media, key + suffix).delete()
        prepared.folder.deleteRecursively()
        Unit
    }

    private suspend fun snapshot(db: WardrobeDatabase): JSONObject = db.withTransaction {
        val sql = db.openHelper.writableDatabase
        JSONObject().apply {
            for ((name, _) in tables) {
                put(name, JSONArray().apply {
                    sql.query("SELECT * FROM $name ORDER BY rowid").use { cursor ->
                        while (cursor.moveToNext()) put(JSONObject().apply {
                            for (i in 0 until cursor.columnCount) {
                                val value = when (cursor.getType(i)) {
                                    Cursor.FIELD_TYPE_INTEGER -> cursor.getLong(i)
                                    Cursor.FIELD_TYPE_NULL -> JSONObject.NULL
                                    else -> cursor.getString(i)
                                }
                                put(cursor.getColumnName(i), value)
                            }
                        })
                    }
                })
            }
        }
    }

    private suspend fun replaceRows(db: WardrobeDatabase, rows: JSONObject) = db.withTransaction {
        val sql = db.openHelper.writableDatabase
        for ((name, hierarchical) in tables.reversed()) {
            if (name == "wardrobe_group") repeat(GROUP_DEPTH_LIMIT - 1) {
                sql.execSQL("DELETE FROM wardrobe_group WHERE id NOT IN (SELECT parentId FROM wardrobe_group WHERE parentId IS NOT NULL)")
            }
            if (hierarchical) sql.execSQL("DELETE FROM $name WHERE parentId IS NOT NULL")
            sql.execSQL("DELETE FROM $name")
        }
        if (rows.keys().asSequence().toSet() != tables.map { it.first }.toSet()) throw BackupRejected("备份记录类型不完整。")
        for ((name, hierarchical) in tables) {
            val schema = sql.query("PRAGMA table_info($name)").use { cursor ->
                buildMap {
                    while (cursor.moveToNext()) put(cursor.getString(1), cursor.getString(2))
                }
            }
            val data = rows.rows(name)
            val records = (0 until data.length()).map(data::getJSONObject)
            val ordered = when {
                name == "wardrobe_group" -> orderedGroupRecords(records)
                hierarchical -> records.sortedBy { !it.isNull("parentId") }
                else -> records
            }
            for (row in ordered) {
                if (row.keys().asSequence().toSet() != schema.keys) throw BackupRejected("备份记录字段不完整。")
                val values = ContentValues(schema.size)
                for ((column, type) in schema) {
                    val value = row.get(column)
                    when {
                        value == JSONObject.NULL -> values.putNull(column)
                        type == "INTEGER" && (value is Int || value is Long) -> values.put(column, (value as Number).toLong())
                        type == "TEXT" && value is String -> values.put(column, value)
                        else -> throw BackupRejected("备份记录字段类型有误。")
                    }
                }
                sql.insert(name, android.database.sqlite.SQLiteDatabase.CONFLICT_ABORT, values)
            }
        }
        validateRelations(sql)
        validateWear(sql)
        for (marker in listOf("category-seed", "brand-seed", "appearance-migrated")) {
            sql.execSQL("INSERT OR IGNORE INTO catalog_metadata (`key`) VALUES (?)", arrayOf(marker))
        }
    }

    /** 验证自然日、来源、旧次数凭据和总次数，再从实际来源重建日期。 */
    private fun validateWear(sql: SupportSQLiteDatabase) {
        sql.query("SELECT DISTINCT day FROM wear_entry UNION SELECT day FROM wear_day").use { cursor ->
            while (cursor.moveToNext()) if (!validWearDay(cursor.getString(0))) {
                throw BackupRejected("备份包含无效的穿搭日期。")
            }
        }
        sql.query("SELECT id FROM wear_entry").use { cursor ->
            while (cursor.moveToNext()) {
                val id = cursor.getString(0)
                if (runCatching { UUID.fromString(id).toString() }.getOrNull() != id) {
                    throw BackupRejected("备份包含无效的穿搭标识。")
                }
            }
        }
        val live = "SELECT DISTINCT i.garmentId,e.day FROM wear_entry_item i JOIN wear_entry e ON e.id=i.entryId WHERE e.status='WORN' AND i.garmentId IS NOT NULL"
        val checks = listOf(
            "SELECT 1 FROM wear_entry e LEFT JOIN wardrobe_group w ON w.id=e.outfitId WHERE e.status NOT IN ('PLANNED','WORN') OR e.source NOT IN ('MANUAL','GARMENT','OUTFIT') OR e.revision<1 OR trim(e.title)='' OR (e.outfitId IS NOT NULL AND (e.source<>'OUTFIT' OR w.kind<>'OUTFIT')) OR NOT EXISTS(SELECT 1 FROM wear_entry_item i WHERE i.entryId=e.id)",
            "SELECT 1 FROM wear_entry_item WHERE garmentKey<=0 OR position<0 OR trim(name)='' OR (garmentId IS NOT NULL AND garmentKey<>garmentId)",
            "SELECT 1 FROM wear_entry_item GROUP BY entryId HAVING min(position)<>0 OR max(position)<>count(*)-1 OR count(DISTINCT position)<>count(*)",
            "SELECT 1 FROM wear_day WHERE fromUndated NOT IN (0,1)",
            "SELECT garmentId,day FROM wear_day EXCEPT $live",
            "$live EXCEPT SELECT garmentId,day FROM wear_day",
            "SELECT 1 FROM garment g WHERE undatedWearCount<0 OR wearCount-undatedWearCount <> (SELECT count(*) FROM wear_day d WHERE d.garmentId=g.id)",
        )
        for (query in checks) if (sql.query("$query LIMIT 1").use { it.moveToFirst() }) {
            throw BackupRejected("备份中的穿搭记录和穿着次数不一致。")
        }
        sql.execSQL("DELETE FROM wear_day WHERE fromUndated=0")
        sql.execSQL("INSERT OR IGNORE INTO wear_day(garmentId,day,fromUndated) SELECT garmentId,day,0 FROM ($live)")
    }

    private fun validateRelations(sql: SupportSQLiteDatabase) {
        val checks = listOf(
            "SELECT 1 FROM garment WHERE wearCount < 0 OR trim(name)=''",
            "SELECT 1 FROM garment g LEFT JOIN brand_entry b ON g.brandId=b.id LEFT JOIN brand_entry s ON g.seriesId=s.id WHERE b.parentId IS NOT NULL OR (g.seriesId IS NOT NULL AND (g.brandId IS NULL OR s.parentId IS NOT g.brandId))",
            "SELECT 1 FROM brand_entry s JOIN brand_entry b ON s.parentId=b.id WHERE b.parentId IS NOT NULL",
            "SELECT 1 FROM category WHERE parentId IS NOT NULL OR trim(name)=''",
            "SELECT 1 FROM wardrobe_group WHERE kind NOT IN ('COLLECTION','OUTFIT') OR trim(name)=''",
            "SELECT 1 FROM group_member m JOIN wardrobe_group w ON m.groupId=w.id WHERE w.kind='COLLECTION' AND m.slot<>''",
            "SELECT 1 FROM photo GROUP BY garmentId HAVING count(*) > 5 OR min(position) <> 0 OR max(position) <> count(*)-1",
            "SELECT 1 FROM garment WHERE (priceMode NOT IN ('NONE','FULL','SPLIT')) OR (priceMode = 'FULL' AND full IS NULL) OR (priceMode = 'SPLIT' AND deposit IS NULL) OR full < 0 OR deposit < 0 OR balance < 0",
            "SELECT 1 FROM garment_color WHERE color NOT IN ('BLACK','WHITE','GRAY','RED','PINK','ORANGE','YELLOW','GREEN','BLUE','PURPLE','BROWN','BEIGE')",
        )
        for (query in checks) if (sql.query("$query LIMIT 1").use { it.moveToFirst() }) throw BackupRejected("备份包含无效的衣柜记录。")
        sql.query("SELECT DISTINCT mainStyle FROM garment WHERE mainStyle IS NOT NULL").use { cursor ->
            while (cursor.moveToNext()) {
                val style = cursor.getString(0)
                if (runCatching { validatedMainStyle(style) }.getOrNull() != style) {
                    throw BackupRejected("备份包含无效的主风格。")
                }
            }
        }
        for (table in listOf("category", "wardrobe_group")) {
            sql.query("SELECT name,nameKey FROM $table").use { cursor ->
                while (cursor.moveToNext()) if (normalizedName(cursor.getString(0)) != cursor.getString(1)) {
                    throw BackupRejected("备份含不一致的种类或分组名称。")
                }
            }
        }
    }

    private fun summary(rows: JSONObject, time: Long, sourceVersion: String): BackupSummary {
        val brandRows = rows.rows("brand_entry")
        val brands = (0 until brandRows.length()).count { brandRows.getJSONObject(it).isNull("parentId") }
        return BackupSummary(time, sourceVersion, rows.rows("garment").length(), rows.rows("photo").length(),
            brands, brandRows.length() - brands, rows.rows("wardrobe_group").length())
    }

    private fun mediaNames(rows: JSONObject): List<String> {
        val photos = rows.rows("photo")
        val keys = (0 until photos.length()).map { photos.getJSONObject(it).getString("photoKey") }
        if (keys.distinct().size != keys.size || keys.any { !photoKey.matches(it) }) throw BackupRejected("备份照片编号无效。")
        return keys.flatMap { id -> photoSuffixes.map { id + it } }
    }

    private fun JSONObject.rows(name: String) = getJSONArray(name)

    private fun sha256(input: InputStream): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(64 * 1024)
        while (true) {
            val n = input.read(buffer)
            if (n < 0) break
            digest.update(buffer, 0, n)
        }
        return digest.digest().joinToString("") { (it.toInt() and 0xff).toString(16).padStart(2, '0') }
    }

    private companion object {
        val photoKey = Regex("[a-f0-9]{8}(?:-[a-f0-9]{4}){3}-[a-f0-9]{12}")
        val photoName = Regex("${photoKey.pattern}(?:\\.thumb)?\\.jpg")
        val photoSuffixes = listOf(".jpg", ".thumb.jpg")
        val recordFiles = setOf("wardrobe.json", "manifest.json")
        val groupTables = listOf("wardrobe_group", "group_member")
        val wearTables = listOf("wear_entry", "wear_entry_item", "wear_day")
        val tables = listOf("category" to false, "brand_entry" to true, "garment" to false,
            "photo" to false, "garment_color" to false, "catalog_metadata" to false, "appearance_preference" to false) +
            (groupTables + wearTables).map { it to false }
    }
}
