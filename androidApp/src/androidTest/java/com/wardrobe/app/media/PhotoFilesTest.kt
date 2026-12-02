package com.wardrobe.app.media

import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.wardrobe.shared.catalog.ClothingColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class PhotoFilesTest {
    @Test
    fun importsRecognizesAndDeletesOnlyPrivateCopies() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val original = File.createTempFile("test-blue-", ".png", context.cacheDir)
        val files = PhotoFiles(context)
        val bitmap = Bitmap.createBitmap(80, 80, Bitmap.Config.ARGB_8888)
        try {
            bitmap.eraseColor(Color.rgb(40, 110, 200))
            original.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            val photo = files.import(Uri.fromFile(original))
            try {
                val result = files.analyze(photo)
                assertTrue(result.reliable)
                assertEquals(ClothingColor.BLUE, result.colors.first())
                assertTrue(File(requireNotNull(Uri.parse(files.url(photo, true)).path)).isFile)
            } finally {
                files.delete(photo)
            }
            assertTrue(original.isFile)
            assertFalse(File(requireNotNull(Uri.parse(files.url(photo, false)).path)).exists())
        } finally {
            bitmap.recycle()
            original.delete()
        }
    }
}
