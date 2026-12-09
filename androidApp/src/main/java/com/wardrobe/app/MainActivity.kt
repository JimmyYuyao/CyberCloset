package com.wardrobe.app

import android.Manifest
import android.app.DatePickerDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.tencent.kuikly.core.render.android.adapter.KuiklyRenderAdapterManager
import com.tencent.kuikly.core.render.android.context.KuiklyRenderCoreExecuteModeBase
import com.tencent.kuikly.core.render.android.expand.KuiklyBaseView
import com.tencent.kuikly.core.render.android.expand.KuiklyRenderViewBaseDelegatorDelegate
import com.tencent.kuikly.core.render.android.scheduler.KuiklyRenderCoreContextScheduler
import com.wardrobe.app.media.PhotoFiles
import com.wardrobe.app.media.WardrobeCameraActivity
import com.wardrobe.app.media.WardrobeImageAdapter
import com.wardrobe.app.media.WardrobeFontAdapter
import com.wardrobe.app.storage.WardrobeDatabase
import com.wardrobe.app.storage.WardrobeStore
import com.wardrobe.app.storage.WardrobeStatisticsStore
import com.wardrobe.app.storage.WearStore
import com.wardrobe.app.storage.localWearToday
import com.wardrobe.app.update.AppUpdateActivity
import com.wardrobe.app.update.ApkUpdates
import com.wardrobe.app.backup.WardrobeBackupActivity
import com.wardrobe.app.guide.WardrobeGuideActivity
import com.wardrobe.shared.WARDROBE_ROUTE
import com.wardrobe.shared.catalog.CatalogFilter
import com.wardrobe.shared.catalog.Garment
import com.wardrobe.shared.catalog.GarmentColor
import com.wardrobe.shared.catalog.GarmentPhoto
import com.wardrobe.shared.catalog.GroupKind
import com.wardrobe.shared.catalog.PhotoSource
import com.wardrobe.shared.catalog.SpendingScope
import com.wardrobe.shared.catalog.StatisticsQuery
import com.wardrobe.shared.catalog.WardrobeBackend
import com.wardrobe.shared.catalog.WardrobeError
import com.wardrobe.shared.catalog.WardrobeRegistry
import com.wardrobe.shared.catalog.WearCountChange
import com.wardrobe.shared.catalog.WearDraft
import com.wardrobe.shared.catalog.WearEntry
import com.wardrobe.shared.catalog.WearReceipt
import com.wardrobe.shared.catalog.WornCursor
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Calendar
import java.util.Locale
import java.util.UUID

/** Android 宿主，将系统选择器和存储适配到共享 Kuikly 界面。 */
class MainActivity : ComponentActivity() {
    private val session = UUID.randomUUID().toString()
    private lateinit var wardrobeView: KuiklyBaseView
    private var cameraResult: CompletableDeferred<List<Uri>>? = null
    private var galleryResult: CompletableDeferred<List<Uri>>? = null
    private var permissionResult: CompletableDeferred<Boolean>? = null
    private val requestCamera = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val name = result.data?.getStringExtra(WardrobeCameraActivity.CAPTURE_NAME).takeIf { result.resultCode == RESULT_OK }
        val image = name?.takeIf { it.startsWith("wardrobe-camera-") && File(it).name == it }?.let { Uri.fromFile(File(cacheDir, it)) }
        val pending = cameraResult
        if (pending == null || !pending.complete(listOfNotNull(image))) image?.path?.let { File(it).delete() }
    }
    private val requestOnePhoto = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        galleryResult?.complete(listOfNotNull(uri))
    }
    private val requestPhotos = registerForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(5)) { uris ->
        galleryResult?.complete(uris)
    }
    private val requestPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        permissionResult?.complete(granted)
    }
    private val backupResult = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == RESULT_OK) recreate()
    }

    /** 建立页面与资源适配器，将系统字号比例传到 Kuikly 布局。 */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val photos = PhotoFiles(applicationContext)
        val store = WardrobeStore(WardrobeDatabase.open(this))
        val backend = AndroidWardrobeBackend(store, photos)
        WardrobeRegistry.attach(session, backend)
        if (KuiklyRenderAdapterManager.krImageAdapter == null) {
            KuiklyRenderAdapterManager.krImageAdapter = WardrobeImageAdapter(applicationContext)
        }
        if (KuiklyRenderAdapterManager.krFontAdapter == null) {
            KuiklyRenderAdapterManager.krFontAdapter = WardrobeFontAdapter(applicationContext)
        }
        wardrobeView = KuiklyBaseView(this, object : KuiklyRenderViewBaseDelegatorDelegate {
            override fun coreExecuteModeX() = KuiklyRenderCoreExecuteModeBase.JVM
        })
        setContentView(wardrobeView)
        wardrobeView.onAttach("", WARDROBE_ROUTE, mapOf(
            "session" to session,
            "fontScale" to resources.configuration.fontScale.toString(),
        ))
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = wardrobeView.sendEvent("wardrobe-back", emptyMap())
        })
    }

    override fun onResume() {
        super.onResume()
        wardrobeView.onResume()
    }

    override fun onPause() {
        wardrobeView.onPause()
        super.onPause()
    }

    override fun onDestroy() {
        wardrobeView.onDetach()
        WardrobeRegistry.detach(session)
        cameraResult?.cancel()
        galleryResult?.cancel()
        permissionResult?.cancel()
        super.onDestroy()
    }

    private suspend fun awaitPhotos(source: PhotoSource, remaining: Int): List<Uri> = withContext(Dispatchers.Main.immediate) {
        when (source) {
            PhotoSource.CAMERA -> {
                if (ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
                    val pending = CompletableDeferred<Boolean>()
                    permissionResult = pending
                    val granted = try { requestPermission.launch(Manifest.permission.CAMERA); pending.await() } finally { permissionResult = null }
                    if (!granted) throw WardrobeError("相机权限未开启，可以从相册选择照片。")
                }
                val pending = CompletableDeferred<List<Uri>>()
                cameraResult = pending
                try { requestCamera.launch(Intent(this@MainActivity, WardrobeCameraActivity::class.java)); pending.await() } finally { cameraResult = null }
            }
            PhotoSource.GALLERY -> {
                val pending = CompletableDeferred<List<Uri>>()
                galleryResult = pending
                val input = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                try {
                    if (remaining == 1) requestOnePhoto.launch(input) else requestPhotos.launch(input)
                    pending.await().take(remaining)
                } finally { galleryResult = null }
            }
        }
    }

    private inner class AndroidWardrobeBackend(private val store: WardrobeStore, private val files: PhotoFiles) : WardrobeBackend {
        private val wear = WearStore(store.db)
        private val statistics = WardrobeStatisticsStore(store.db)

        /** 将选定的图表范围及指标转发给本机存储。 */
        override suspend fun statistics(query: StatisticsQuery) = statistics.report(query)

        /** 读取当前衣物保存过的风格，供选择器复用。 */
        override suspend fun mainStyles() = store.mainStyles()

        /** 一次提交全部已选档案的风格，失败时仍保留原值。 */
        override suspend fun saveMainStyle(ids: Set<Long>, style: String?) = store.saveMainStyle(ids, style)

        /** 读取 Android 当前本地自然日。 */
        override fun wearToday() = localWearToday()

        /** 生成可重试的新建标识。 */
        override fun newWearId() = UUID.randomUUID().toString()

        /** 将月历和所选日查询转到 Room。 */
        override suspend fun wearCalendar(day: String) = wear.calendar(day)

        /** 读取指定衣物的真实日期。 */
        override suspend fun wearHistory(id: Long) = wear.history(id)

        /** 读取按衣物反查的当前套装与路径。 */
        override suspend fun outfitMatches(id: Long, before: Long?, limit: Int) = wear.outfitMatches(id, before, limit)

        /** 读取按衣物反查的已穿来源摘要。 */
        override suspend fun wornMatches(id: Long, before: WornCursor?, limit: Int) = wear.wornMatches(id, before, limit)

        /** 读取本地搭配需要的实穿日期与完整成员，日期按设备日历传入。 */
        override suspend fun suggestionWear(id: Long, firstDay: String, lastDay: String) =
            wear.suggestionWear(id, firstDay, lastDay)

        /** 读取记录详情及失效成员快照。 */
        override suspend fun wearRecord(id: String) = wear.record(id)

        /** 读取当前快照的计数预览。 */
        override suspend fun previewWear(draft: WearDraft) = wear.preview(draft)

        /** 由 Room 原子保存一条来源。 */
        override suspend fun saveWear(draft: WearDraft) = wear.save(draft)

        /** 删除匹配版本的来源。 */
        override suspend fun deleteWear(entry: WearEntry) = wear.delete(entry)

        /** 撤销当前保存回执。 */
        override suspend fun undoWear(receipt: WearReceipt) = wear.undo(receipt)
        private val preferences = getSharedPreferences("wardrobe-appearance", MODE_PRIVATE)

        override suspend fun categories() = store.categories()
        override suspend fun search(filter: CatalogFilter, offset: Int, limit: Int) = store.search(filter, offset, limit)
        override suspend fun read(id: Long) = store.read(id)

        override suspend fun save(garment: Garment): Long = mediaLock.withLock {
            val (id, removed) = store.save(garment)
            eraseFiles(removed)
            id
        }

        /** 保存相册后清理被移除的私有副本，应用外的原图由系统相册保管。 */
        override suspend fun saveAlbum(id: Long, photos: List<GarmentPhoto>, colors: List<GarmentColor>, manualColors: Boolean): Garment =
            mediaLock.withLock {
                val (item, removed) = store.saveAlbum(id, photos, colors, manualColors)
                eraseFiles(removed)
                item
            }

        /** 在 Room 事务中更新最新次数，返回实际持久化的值。 */
        override suspend fun updateWearCount(id: Long, change: WearCountChange) = store.updateWearCount(id, change)

        override suspend fun delete(id: Long) = mediaLock.withLock { eraseFiles(store.delete(id)) }
        /** 按稳定 ID 维护单层衣物种类，空 ID 表示新增。 */
        override suspend fun saveCategory(id: Long?, name: String) = store.saveCategory(id, name)
        override suspend fun deleteCategory(id: Long, replacementId: Long?) = store.deleteCategory(id, replacementId)
        override suspend fun categoryCount(id: Long) = store.categoryCount(id)

        /** 加载分组与套装快照，成员封面用私有媒体键表示。 */
        override suspend fun groups() = store.groups()

        /** 在 Room 中原子创建新套装及成员，或维护现有分组，返回持久 ID。 */
        override suspend fun saveGroup(id: Long?, name: String, kind: GroupKind, parentId: Long?, initialSlots: Map<Long, String>) =
            store.saveGroup(id, name, kind, parentId, initialSlots)

        /** 事务移动指定分支，失败时把可读提示交回共享层。 */
        override suspend fun moveGroup(id: Long, parentId: Long?) = store.moveGroup(id, parentId)

        /** 只载入指定成员页及该范围的总件数。 */
        override suspend fun groupMembers(id: Long, directOnly: Boolean, offset: Int, limit: Int) =
            store.groupMembers(id, directOnly, offset, limit)

        /** 向直接成员选择器提供分支来源。 */
        override suspend fun groupSources(id: Long) = store.groupSources(id)

        /** 为档案选择器读取该衣物的直接归属。 */
        override suspend fun garmentGroups(id: Long) = store.garmentGroups(id)

        /** 一次提交衣物跨分组的直接边变化。 */
        override suspend fun changeGarmentGroups(id: Long, added: Set<Long>, removed: Set<Long>) =
            store.changeGarmentGroups(id, added, removed)

        /** 移除组和成员引用，保留衣物及私有媒体。 */
        override suspend fun deleteGroup(id: Long) = store.deleteGroup(id)

        /** 委托单个事务应用新增和移除成员的差量。 */
        override suspend fun changeGroupMembers(id: Long, added: Set<Long>, removed: Set<Long>) =
            store.changeGroupMembers(id, added, removed)

        /** 保存套装成员位置，由仓储确认分组类型和引用。 */
        override suspend fun updateOutfitSlot(id: Long, garmentId: Long, slot: String) = store.updateOutfitSlot(id, garmentId, slot)

        /** 在读取快照内汇总所选范围及对应衣物明细。 */
        override suspend fun spending(scope: SpendingScope) = store.spending(scope)

        /** 读取完整品牌树及引用件数。 */
        override suspend fun brands() = store.brands()

        /** 交给存储层校验并保存品牌或所属系列。 */
        override suspend fun saveBrand(id: Long?, parentId: Long?, name: String, alias: String, spelling: String) =
            store.saveBrand(id, parentId, name, alias, spelling)

        /** 仅删除存储层确认无引用的品牌或系列。 */
        override suspend fun deleteBrand(id: Long) = store.deleteBrand(id)

        override suspend fun choosePhotos(source: PhotoSource, remaining: Int): List<GarmentPhoto> {
            val selected = awaitPhotos(source, remaining)
            return withContext(Dispatchers.IO) {
                val imported = mutableListOf<GarmentPhoto>()
                try {
                    for (uri in selected) imported += files.import(uri)
                    imported.toList()
                } catch (error: Exception) {
                    imported.forEach(files::delete)
                    throw error
                } finally {
                    if (source == PhotoSource.CAMERA) selected.mapNotNull { it.path }.forEach { File(it).delete() }
                }
            }
        }

        override suspend fun analyze(photo: GarmentPhoto) = withContext(Dispatchers.IO) { files.analyze(photo) }

        override suspend fun releaseDraft(photos: List<GarmentPhoto>) = mediaLock.withLock {
            val unused = photos.filterNot { store.photoReferenced(it.key) }
            eraseFiles(unused)
        }

        override fun imageUrl(photo: GarmentPhoto, thumbnail: Boolean) = files.url(photo, thumbnail)

        override suspend fun chooseDate(initial: String?): String? = withContext(Dispatchers.Main.immediate) {
            val calendar = Calendar.getInstance()
            val parts = initial?.split('-')?.mapNotNull { it.toIntOrNull() }.orEmpty()
            val result = CompletableDeferred<String?>()
            val dialog = DatePickerDialog(this@MainActivity, { _, year, month, day ->
                result.complete(String.format(Locale.ROOT, "%04d-%02d-%02d", year, month + 1, day))
            }, parts.getOrNull(0) ?: calendar.get(Calendar.YEAR),
                parts.getOrNull(1)?.minus(1) ?: calendar.get(Calendar.MONTH),
                parts.getOrNull(2) ?: calendar.get(Calendar.DAY_OF_MONTH))
            dialog.setOnDismissListener { result.complete(null) }
            dialog.show()
            try { result.await() } finally { dialog.dismiss() }
        }

        private suspend fun migrateAppearance() = store.migrateAppearance(
            preferences.getString("theme", null), preferences.getInt("grid-columns", 3).takeIf { preferences.contains("grid-columns") },
        )

        /** 迁移旧版外观偏好并从 Room 读取主题，供启动和恢复后加载。 */
        override suspend fun loadTheme(): String {
            migrateAppearance()
            return store.preference("theme") ?: "simple"
        }

        /** 保存主题 ID，后续备份从同一张偏好表读取。 */
        override suspend fun storeTheme(id: String) = store.setPreference("theme", id)

        /** 从外观偏好读取列数，旧安装默认为三列。 */
        override suspend fun loadGridColumns(): Int = store.preference("grid-columns")?.toIntOrNull() ?: 3

        /** 在 IO 线程保存列数，失败时由共享页面提示重试。 */
        override suspend fun storeGridColumns(columns: Int) = store.setPreference("grid-columns", columns.toString())

        override fun dispatchToPage(task: () -> Unit) = KuiklyRenderCoreContextScheduler.scheduleTask(0, task)
        override fun close() = runOnUiThread { finish() }

        /** 在主线程打开应用私有的更新页，衣柜页面保留在返回栈中。 */
        override fun openAppUpdate() = runOnUiThread {
            startActivity(Intent(this@MainActivity, AppUpdateActivity::class.java))
        }

        /** 在 IO 线程收尾已可读的衣柜，缓存维护失败时仍允许正常使用。 */
        override suspend fun completeStartup(): Boolean = withContext(Dispatchers.IO) {
            lifecycleScope.launch(Dispatchers.IO) {
                try {
                    cleanOrphans()
                } catch (error: android.database.sqlite.SQLiteException) {
                    android.util.Log.w("Wardrobe", "跳过本次照片清理，数据库暂不可用。", error)
                }
            }
            try {
                ApkUpdates(applicationContext).completeStartup()
            } catch (error: RuntimeException) {
                android.util.Log.w("Wardrobe", "跳过本次更新缓存清理。", error)
                false
            }
        }

        /** 打开备份页，恢复成功返回时重新构建 Kuikly 状态。 */
        override fun openWardrobeBackup() = runOnUiThread {
            backupResult.launch(Intent(this@MainActivity, WardrobeBackupActivity::class.java))
        }

        /** 打开系统宿主的离线图文教程。 */
        override fun openWardrobeGuide() = runOnUiThread {
            startActivity(Intent(this@MainActivity, WardrobeGuideActivity::class.java))
        }

        private suspend fun cleanOrphans() = mediaLock.withLock {
            val keys = store.photoKeys()
            withContext(Dispatchers.IO) { files.collectUnreferenced(keys) }
        }

        private suspend fun eraseFiles(photos: List<GarmentPhoto>) = withContext(Dispatchers.IO) { photos.forEach(files::delete) }
    }

}

/** 串行处理保存照片及备份交换，保护相册文件与数据库引用的一致性。 */
internal val mediaLock = Mutex()
