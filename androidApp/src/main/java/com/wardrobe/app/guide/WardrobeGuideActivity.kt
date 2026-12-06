package com.wardrobe.app.guide

import android.os.Bundle
import android.webkit.WebView
import android.widget.Button
import android.widget.LinearLayout
import androidx.activity.ComponentActivity

/** 在设备本地打开与当前版本一同交付的图文教程。 */
internal class WardrobeGuideActivity : ComponentActivity() {
    private lateinit var guide: WebView

    /** 装载内置的静态教程，该页面只访问 APK 内的资源。 */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        guide = WebView(this)
        guide.settings.blockNetworkLoads = true
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(Button(context).apply {
                text = "返回设置"
                isAllCaps = false
                setOnClickListener { finish() }
            })
            addView(guide, LinearLayout.LayoutParams(-1, 0, 1f))
        }
        setContentView(layout)
        guide.loadUrl("file:///android_asset/user-guide/index.html")
    }

    /** 随页面释放 WebView。 */
    override fun onDestroy() {
        guide.destroy()
        super.onDestroy()
    }
}
