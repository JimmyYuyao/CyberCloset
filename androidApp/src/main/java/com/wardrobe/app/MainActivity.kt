package com.wardrobe.app

import android.app.Activity
import android.os.Bundle
import com.tencent.kuikly.core.render.android.context.KuiklyRenderCoreExecuteModeBase
import com.tencent.kuikly.core.render.android.expand.KuiklyBaseView
import com.tencent.kuikly.core.render.android.expand.KuiklyRenderViewBaseDelegatorDelegate
import com.wardrobe.shared.WARDROBE_ROUTE

class MainActivity : Activity() {
    private lateinit var wardrobeView: KuiklyBaseView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        wardrobeView = KuiklyBaseView(this, object : KuiklyRenderViewBaseDelegatorDelegate {
            override fun coreExecuteModeX() = KuiklyRenderCoreExecuteModeBase.JVM
        })
        setContentView(wardrobeView)
        wardrobeView.onAttach("", WARDROBE_ROUTE, emptyMap())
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
        super.onDestroy()
    }
}
