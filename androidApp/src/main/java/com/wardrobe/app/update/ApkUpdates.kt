package com.wardrobe.app.update

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.content.pm.PackageInfoCompat
import java.io.File

internal data class UpdateIdentity(val packageName: String, val versionCode: Long, val signers: Set<String>)
internal data class StagedApk(val file: File, val version: String)
internal class UpdateRejected(message: String) : IllegalArgumentException(message)

/** 判定候选包能否进入安装确认，必须使用当前应用身份和更高的内部版本号。 */
internal fun checkUpdate(installed: UpdateIdentity, incoming: UpdateIdentity) {
    if (incoming.packageName != installed.packageName) throw UpdateRejected("请选择 CyberCloset 的更新包。")
    if (incoming.signers.isEmpty() || incoming.signers != installed.signers) {
        throw UpdateRejected("安装包签名与当前应用不一致。请使用与当前版本同一来源的更新包。")
    }
    if (incoming.versionCode <= installed.versionCode) {
        throw UpdateRejected("此安装包的版本没有高于当前版本。")
    }
}

/** 将 APK 限定在更新专用私有缓存，校验结果只引用该份副本。 */
internal class ApkUpdates(private val context: Context) {
    private val manager = context.packageManager
    private val directory = File(context.cacheDir, "app-updates")
    private val stagedName = Regex("update-[0-9-]+\\.apk")

    @Suppress("DEPRECATION")
    private fun installed(): PackageInfo = manager.getPackageInfo(context.packageName, signingFlags())

    /** 返回当前安装版本的显示名和内部版本号。 */
    fun installedVersion(): String = installed().displayVersion()

    /** 衣柜读取成功后清理完成的私有安装包，并返回是否首次确认本版覆盖更新。须在 IO 线程运行。 */
    @Suppress("DEPRECATION")
    fun completeStartup(): Boolean {
        val current = installed()
        val version = PackageInfoCompat.getLongVersionCode(current)
        directory.listFiles().orEmpty().filter { it.isFile && stagedName.matches(it.name) }.forEach { file ->
            val archive = manager.getPackageArchiveInfo(file.absolutePath, 0)
            if (archive?.packageName == current.packageName && PackageInfoCompat.getLongVersionCode(archive) <= version) {
                file.delete()
            }
        }
        val preferences = context.getSharedPreferences("app-updates", Context.MODE_PRIVATE)
        val previous = preferences.getLong("ready-version", 0)
        if (previous == version) return false
        preferences.edit().putLong("ready-version", version).apply()
        return if (previous > 0) version > previous else current.firstInstallTime != current.lastUpdateTime
    }

    /** 从用户授权的 URI 读取一次并校验同一份文件，失败时清理副本。须在 IO 线程运行。 */
    @Suppress("DEPRECATION")
    fun stage(uri: Uri): StagedApk {
        if (!directory.isDirectory && !directory.mkdirs()) throw UpdateRejected("无法创建更新缓存。")
        val copy = File.createTempFile("update-", ".apk", directory)
        var keep = false
        try {
            val stream = context.contentResolver.openInputStream(uri)
                ?: throw UpdateRejected("无法读取所选文件。")
            stream.use { input -> copy.outputStream().use { input.copyTo(it) } }
            val archive = manager.getPackageArchiveInfo(copy.absolutePath, signingFlags())
                ?: throw UpdateRejected("无法读取此 APK，请重新获取安装包。")
            checkUpdate(installed().identity(), archive.identity())
            keep = true
            return StagedApk(copy, archive.displayVersion())
        } finally {
            if (!keep) copy.delete()
        }
    }

    /** 恢复页面重建前由本页保存的文件名，限制在私有目录。 */
    fun restore(name: String, version: String): StagedApk? =
        File(directory, name).takeIf { stagedName.matches(name) && it.isFile }?.let { StagedApk(it, version) }

    /** 清理从上次安装遗留的过期临时包，保留当前已选文件。 */
    fun cleanStale(except: File?) {
        val cutoff = System.currentTimeMillis() - 24 * 60 * 60 * 1000L
        directory.listFiles()?.filter { it != except && stagedName.matches(it.name) && it.lastModified() < cutoff }
            ?.forEach { it.delete() }
    }

    @Suppress("DEPRECATION")
    // 部分 Android 版本解析 APK 时依赖旧标志来触发证书读取。
    private fun signingFlags() = if (Build.VERSION.SDK_INT >= 28) {
        PackageManager.GET_SIGNING_CERTIFICATES or PackageManager.GET_SIGNATURES
    } else PackageManager.GET_SIGNATURES

    @Suppress("DEPRECATION")
    private fun PackageInfo.identity(): UpdateIdentity {
        val current = if (Build.VERSION.SDK_INT >= 28) signingInfo?.let {
            if (it.hasMultipleSigners()) it.apkContentsSigners?.asList().orEmpty()
            else it.signingCertificateHistory?.takeLast(1).orEmpty()
        }.orEmpty() else emptyList()
        val active = current.ifEmpty { signatures?.asList().orEmpty() }
        return UpdateIdentity(packageName, PackageInfoCompat.getLongVersionCode(this), active.map { it.toCharsString() }.toSet())
    }

    private fun PackageInfo.displayVersion() = "${versionName ?: "未知版本"}（${PackageInfoCompat.getLongVersionCode(this)}）"
}
