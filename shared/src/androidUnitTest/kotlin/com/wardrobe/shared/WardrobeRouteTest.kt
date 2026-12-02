package com.wardrobe.shared

import com.tencent.kuikly.core.IKuiklyCoreEntry
import com.tencent.kuikly.core.manager.BridgeManager
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class WardrobeRouteTest {
    @Test
    fun registersOnlyKnownRoutes() {
        val entryClass = Class.forName("com.tencent.kuikly.core.android.KuiklyCoreEntry")
        val entry = entryClass.getDeclaredConstructor().newInstance() as IKuiklyCoreEntry
        entry.triggerRegisterPages()

        assertTrue(BridgeManager.isPageExist(WARDROBE_ROUTE))
        assertFalse(BridgeManager.isPageExist("unknown-route"))
    }
}
