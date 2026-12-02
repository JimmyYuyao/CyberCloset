package com.wardrobe.app.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import com.tencent.kuikly.core.render.android.adapter.HRImageLoadOption
import com.tencent.kuikly.core.render.android.adapter.IKRImageAdapter
import java.io.File
import java.util.concurrent.Executors

internal class WardrobeImageAdapter(context: Context) : IKRImageAdapter {
    private val resources = context.applicationContext.resources
    private val photoRoot = File(context.filesDir, "wardrobe-photos").absoluteFile
    private val main = Handler(Looper.getMainLooper())
    private val workers = Executors.newFixedThreadPool(2)
    private val images = object : LruCache<String, Bitmap>(16 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    override val shouldWaitViewDidLoad = false

    /** 只读取衣柜私有目录的图片副本，完成后在主线程交付原生绘制资源。 */
    override fun fetchDrawable(imageLoadOption: HRImageLoadOption, callback: (Drawable?) -> Unit) {
        val uri = Uri.parse(imageLoadOption.src)
        val file = uri.path?.let(::File)
        if (uri.scheme != "file" || file?.parentFile != photoRoot) {
            callback(null)
            return
        }
        workers.execute {
            val bitmap = if (!file.isFile) null else images.get(file.path) ?: BitmapFactory.decodeFile(file.path)?.also { images.put(file.path, it) }
            main.post { callback(bitmap?.let { BitmapDrawable(resources, it) }) }
        }
    }
}
