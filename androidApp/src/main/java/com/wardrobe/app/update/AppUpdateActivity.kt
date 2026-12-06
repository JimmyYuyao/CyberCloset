package com.wardrobe.app.update

import android.app.Activity
import android.content.ClipData
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 从设置打开，负责用户选包、来源授权以及系统安装确认。 */
internal class AppUpdateActivity : ComponentActivity() {
    private val updates by lazy { ApkUpdates(applicationContext) }
    private var candidate: StagedApk? = null
    private lateinit var status: TextView
    private lateinit var choose: Button
    private lateinit var install: Button

    // 部分文件管理器把 APK 标为通用二进制，因此由应用解析后判断。
    private val files = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) stage(uri)
    }
    private val sourceSettings = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (canInstall()) launchInstaller()
        else status.text = "尚未允许 CyberCloset 发起安装。可以稍后再试。"
    }
    private val installer = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        clearCandidate()
        status.text = if (result.resultCode == Activity.RESULT_OK) "安装已完成。打开新版即可读取衣柜。"
        else "更新未完成。你可以重新选择安装包。"
    }

    /** 恢复可用的已校验候选，并显示当前已安装版本。 */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        candidate = savedInstanceState?.getString("apk")?.let { name ->
            savedInstanceState.getString("version")?.let { updates.restore(name, it) }
        }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val padding = (resources.displayMetrics.density * 24).toInt()
            setPadding(padding, padding, padding, padding)
        }
        fun addLabel(value: String, size: Float) = TextView(this).apply {
            text = value
            textSize = size
            content.addView(this)
        }
        fun addButton(title: String, onTap: () -> Unit) = Button(this).apply {
            text = title
            isAllCaps = false
            setOnClickListener { onTap() }
            content.addView(this)
        }
        addLabel("应用更新", 27f)
        addLabel("当前版本 ${updates.installedVersion()}", 18f)
        addLabel("选择收到的 CyberCloset APK，并在 Android 安装器确认覆盖更新。已保存的衣物和照片会保留。", 16f)
        status = addLabel(candidate?.let { "可更新到 ${it.version}" }.orEmpty(), 16f)
        status.accessibilityLiveRegion = TextView.ACCESSIBILITY_LIVE_REGION_POLITE
        choose = addButton("从文件选择 APK") { files.launch(arrayOf("*/*")) }
        install = addButton("安装更新") { requestInstall() }
        install.isEnabled = candidate != null
        addButton("返回设置") { finish() }
        setContentView(ScrollView(this).apply { addView(content) })
        val keep = candidate?.file
        lifecycleScope.launch(Dispatchers.IO) { updates.cleanStale(keep) }
    }

    /** 保存私有缓存文件名和版本，供系统在切换界面后重建恢复。 */
    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        candidate?.let {
            outState.putString("apk", it.file.name)
            outState.putString("version", it.version)
        }
    }

    /** 主动离开更新页时释放没有交付给安装器的候选。 */
    override fun onDestroy() {
        if (isFinishing) candidate?.file?.delete()
        super.onDestroy()
    }

    private fun stage(uri: Uri) {
        clearCandidate()
        choose.isEnabled = false
        status.text = "正在检查更新包…"
        lifecycleScope.launch {
            try {
                candidate = withContext(Dispatchers.IO) { updates.stage(uri) }
                status.text = "可更新到 ${candidate?.version}"
                install.isEnabled = true
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (problem: UpdateRejected) {
                status.text = problem.message
            } catch (_: Exception) {
                status.text = "读取安装包失败，请检查文件和剩余空间后重试。"
            } finally {
                choose.isEnabled = true
            }
        }
    }

    private fun clearCandidate() {
        candidate?.file?.delete()
        candidate = null
        install.isEnabled = false
    }

    private fun canInstall() = Build.VERSION.SDK_INT < 26 || packageManager.canRequestPackageInstalls()

    private fun requestInstall() {
        if (canInstall()) {
            launchInstaller()
        } else {
            try {
                sourceSettings.launch(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.fromParts("package", packageName, null)))
            } catch (_: android.content.ActivityNotFoundException) {
                status.text = "此设备无法打开安装授权。可以从文件管理器打开已下载的 APK。"
            }
        }
    }

    /** 通过临时只读 URI 进入系统确认页，由系统最终校验和覆盖当前应用。 */
    @Suppress("DEPRECATION")
    private fun launchInstaller() {
        val apk = candidate ?: return
        try {
            val uri = FileProvider.getUriForFile(this, "$packageName.updates", apk.file)
            installer.launch(Intent(Intent.ACTION_INSTALL_PACKAGE, uri).apply {
                clipData = ClipData.newRawUri("CyberCloset APK", uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                putExtra(Intent.EXTRA_RETURN_RESULT, true)
            })
        } catch (_: RuntimeException) {
            status.text = "无法打开安装器，请从文件管理器打开 APK 或重新选择。"
        }
    }
}
