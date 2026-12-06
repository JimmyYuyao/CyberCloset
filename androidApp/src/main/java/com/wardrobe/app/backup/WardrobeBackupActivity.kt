package com.wardrobe.app.backup

import android.app.AlertDialog
import android.os.Bundle
import android.provider.OpenableColumns
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import com.wardrobe.app.storage.WardrobeDatabase
import com.wardrobe.app.storage.WardrobeStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date

/** Android 备份入口通过系统选择器读写用户明确选择的文件。 */
internal class WardrobeBackupActivity : ComponentActivity() {
    private val backup by lazy { WardrobeBackup(applicationContext, WardrobeStore(WardrobeDatabase.open(this))) }
    private var prepared: PreparedWardrobe? = null
    private var needsSafetyCopy = false
    private var savedSafetyCopy = false
    private lateinit var status: TextView
    private lateinit var preview: TextView
    private lateinit var exportButton: Button
    private lateinit var importButton: Button
    private lateinit var restoreButton: Button
    private lateinit var closeButton: Button
    private val saveFile = registerForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) work("正在写入备份…") {
            val (result, name) = withContext(Dispatchers.IO) {
                val summary = backup.export(uri)
                val displayName = runCatching {
                    contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                        if (it.moveToFirst()) it.getString(0) else null
                    }
                }.getOrNull()
                summary to displayName
            }
            if (prepared != null && needsSafetyCopy) savedSafetyCopy = true
            val date = DateFormat.getDateTimeInstance().format(Date(result.timestamp))
            status.text = listOfNotNull("备份已保存 · ${result.garments} 件衣物 · ${result.photos} 张照片", name, date)
                .joinToString("\n")
        }
    }
    private val pickFile = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            clearStaged()
            work("正在核对备份…") {
                val candidate = withContext(Dispatchers.IO) {
                    needsSafetyCopy = backup.hasUserData()
                    backup.prepare(uri)
                }
                prepared = candidate
                val info = candidate.summary
                val date = DateFormat.getDateTimeInstance().format(Date(info.timestamp))
                val action = if (needsSafetyCopy) "目标设备已有衣柜数据。请先导出恢复前备份，再确认替换。"
                    else "可以将备份恢复到此设备。"
                preview.text = "备份时间 $date · 来源版本 ${info.sourceVersion}\n" +
                    "${info.garments} 件衣物 · ${info.photos} 张照片\n${info.brands} 个品牌 · ${info.series} 个品牌分类\n" +
                    "${info.groups} 个分组和套装\n$action"
                status.text = "备份已验证。"
            }
        }
    }

    /** 初始化读写入口，尚未选包时关闭恢复按钮。 */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val inset = (resources.displayMetrics.density * 22).toInt()
            setPadding(inset, inset, inset, inset)
        }
        fun label(value: String, size: Float) = TextView(this).apply {
            text = value
            textSize = size
            content.addView(this)
        }
        fun button(title: String, action: () -> Unit) = Button(this).apply {
            text = title
            isAllCaps = false
            setOnClickListener { action() }
            content.addView(this)
        }
        label("数据备份与恢复", 26f)
        label("备份包含衣物、种类、品牌分类、分组和套装、照片与界面设置。", 16f)
        exportButton = button("导出完整备份") { saveFile.launch("CyberCloset-${System.currentTimeMillis()}.zip") }
        importButton = button("导入备份") { pickFile.launch(arrayOf("*/*")) }
        preview = label("", 17f)
        status = label("", 15f).apply { accessibilityLiveRegion = TextView.ACCESSIBILITY_LIVE_REGION_POLITE }
        restoreButton = button("确认恢复") { confirmRestore() }.apply { isEnabled = false }
        closeButton = button("返回") { finish() }
        setContentView(ScrollView(this).apply { addView(content) })
    }

    private fun confirmRestore() {
        val candidate = prepared ?: return
        if (needsSafetyCopy && !savedSafetyCopy) {
            status.text = "请先导出恢复前备份。"
            return
        }
        val dialog = AlertDialog.Builder(this)
            .setTitle("恢复备份")
            .setMessage(if (needsSafetyCopy) "将用备份替换当前衣柜。恢复前备份已保存。" else "将把备份中的衣物、照片和设置恢复到此设备。")
            .setNegativeButton("取消", null)
            .setPositiveButton("恢复") { _, _ ->
                work("正在恢复衣柜…") {
                    withContext(Dispatchers.IO) { backup.restore(candidate) }
                    prepared = null
                    setResult(RESULT_OK)
                    status.text = "恢复完成。"
                    closeButton.text = "查看衣柜"
                    exportButton.isEnabled = false
                    importButton.isEnabled = false
                }
            }
        dialog.show()
    }

    private fun work(message: String, action: suspend () -> Unit) {
        status.text = message
        exportButton.isEnabled = false
        importButton.isEnabled = false
        restoreButton.isEnabled = false
        closeButton.isEnabled = false
        lifecycleScope.launch {
            try {
                action()
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (invalid: BackupRejected) {
                status.text = invalid.message
            } catch (_: Exception) {
                status.text = "操作失败。请检查文件、格式和可用空间后重试。"
            } finally {
                val finished = closeButton.text == "查看衣柜"
                exportButton.isEnabled = !finished
                importButton.isEnabled = !finished
                restoreButton.isEnabled = prepared != null
                closeButton.isEnabled = true
            }
        }
    }

    private fun clearStaged() {
        prepared?.folder?.deleteRecursively()
        prepared = null
        preview.text = ""
        savedSafetyCopy = false
    }

    /** 退出预览时释放未提交的暂存文件。 */
    override fun onDestroy() {
        prepared?.folder?.deleteRecursively()
        super.onDestroy()
    }
}
