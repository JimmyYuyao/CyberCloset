package com.wardrobe.app.update

import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ApkUpdatesTest {
    private val installed = UpdateIdentity("com.wardrobe.app", 2, setOf("certificate"))

    @Test
    fun acceptsAnIdenticallySignedNewerPackage() {
        checkUpdate(installed, installed.copy(versionCode = 3))
    }

    @Test
    fun rejectsOtherPackagesAndDifferentOrMissingSignatures() {
        val newer = installed.copy(versionCode = 3)
        val wrongPackage = assertThrows(UpdateRejected::class.java) {
            checkUpdate(installed, newer.copy(packageName = "other.app"))
        }
        assertTrue(wrongPackage.message.orEmpty().contains("CyberCloset"))
        for (signers in listOf(emptySet(), setOf("other"), setOf("certificate", "extra"))) {
            val problem = assertThrows(UpdateRejected::class.java) { checkUpdate(installed, newer.copy(signers = signers)) }
            assertTrue(problem.message.orEmpty().contains("签名"))
        }
    }

    @Test
    fun rejectsSameVersionAndDowngrade() {
        for (version in listOf(1L, 2L)) {
            val problem = assertThrows(UpdateRejected::class.java) { checkUpdate(installed, installed.copy(versionCode = version)) }
            assertTrue(problem.message.orEmpty().contains("版本"))
        }
    }
}
