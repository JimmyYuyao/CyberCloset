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
import com.wardrobe.app.R
import java.io.File
import java.util.concurrent.Executors

internal class WardrobeImageAdapter(context: Context) : IKRImageAdapter {
    private val resources = context.applicationContext.resources
    private val photoRoot = File(context.filesDir, "wardrobe-photos").absoluteFile
    private val main = Handler(Looper.getMainLooper())
    private val workers = Executors.newFixedThreadPool(2)
    private val artwork = mapOf(
        "wardrobe://empty" to R.drawable.wardrobe_empty,
        "wardrobe://sample" to R.drawable.wardrobe_sample,
        "wardrobe://closet" to R.drawable.wardrobe_icon_closet,
        "wardrobe://categories" to R.drawable.wardrobe_icon_categories,
        "wardrobe://settings" to R.drawable.wardrobe_icon_settings,
        "wardrobe://search" to R.drawable.wardrobe_icon_search,
        "wardrobe://trim-simple" to R.drawable.wardrobe_trim_simple,
        "wardrobe://trim-cute" to R.drawable.wardrobe_trim_cute,
        "wardrobe://trim-europe" to R.drawable.wardrobe_trim_europe,
        "wardrobe://trim-anime" to R.drawable.wardrobe_trim_anime,
        "wardrobe://trim-gothic" to R.drawable.wardrobe_trim_gothic,
        "wardrobe://gothic-arch" to R.drawable.wardrobe_gothic_arch,
        "wardrobe://group-folder" to R.drawable.wardrobe_group_folder,
        "wardrobe://group-header" to R.drawable.wardrobe_group_header,
        "wardrobe://member-placeholder" to R.drawable.wardrobe_member_photo_placeholder,
        "wardrobe://member-source" to R.drawable.wardrobe_member_source,
    )
    private val images = object : LruCache<String, Bitmap>(16 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    override val shouldWaitViewDidLoad = false

    /** 读取固定的内置资源或衣柜私有照片，成功或失败均在主线程回调。 */
    override fun fetchDrawable(imageLoadOption: HRImageLoadOption, callback: (Drawable?) -> Unit) {
        val builtIn = artwork[imageLoadOption.src]
        if (builtIn != null) {
            workers.execute {
                val drawable = runCatching { resources.getDrawable(builtIn, null).mutate() }.getOrNull()
                main.post { callback(drawable) }
            }
            return
        }
        val uri = Uri.parse(imageLoadOption.src)
        val file = uri.path?.let(::File)
        if (uri.scheme != "file" || file?.parentFile != photoRoot) {
            main.post { callback(null) }
            return
        }
        workers.execute {
            val bitmap = if (!file.isFile) null else images.get(file.path) ?: BitmapFactory.decodeFile(file.path)?.also { images.put(file.path, it) }
            main.post { callback(bitmap?.let { BitmapDrawable(resources, it) }) }
        }
    }
}
