package com.wardrobe.app.media

import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import java.io.File

internal class WardrobeCameraActivity : ComponentActivity() {
    private var captured: File? = null
    private var delivered = false
    private var capturing = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = FrameLayout(this)
        val preview = PreviewView(this)
        val result = ImageView(this).apply { scaleType = ImageView.ScaleType.FIT_CENTER }
        val buttons = LinearLayout(this).apply { gravity = Gravity.CENTER }
        val message = TextView(this).apply { text = "将衣物放在画面中央"; setTextColor(android.graphics.Color.WHITE) }
        val capture = Button(this).apply { text = "拍照"; isEnabled = false }
        val retry = Button(this).apply { text = "重拍" }
        val use = Button(this).apply { text = "使用照片" }
        val cancel = Button(this).apply { text = "取消"; setOnClickListener { finish() } }
        root.setBackgroundColor(android.graphics.Color.BLACK)
        root.addView(preview, FrameLayout.LayoutParams(-1, -1))
        root.addView(result, FrameLayout.LayoutParams(-1, -1))
        root.addView(message, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.CENTER_HORIZONTAL))
        root.addView(buttons, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))
        for (button in listOf(cancel, capture, retry, use)) buttons.addView(button, ViewGroup.LayoutParams(-2, -2))
        setContentView(root)

        fun showResult(show: Boolean) {
            result.visibility = if (show) android.view.View.VISIBLE else android.view.View.GONE
            preview.visibility = if (show) android.view.View.INVISIBLE else android.view.View.VISIBLE
            retry.visibility = if (show) android.view.View.VISIBLE else android.view.View.GONE
            use.visibility = retry.visibility
            capture.visibility = if (show) android.view.View.GONE else android.view.View.VISIBLE
        }
        showResult(false)
        val captureUseCase = ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY).build()
        val executor = ContextCompat.getMainExecutor(this)
        val provider = ProcessCameraProvider.getInstance(this)
        provider.addListener({
            if (isDestroyed || isFinishing) return@addListener
            try {
                val cameraPreview = Preview.Builder().build().also { it.setSurfaceProvider(preview.surfaceProvider) }
                provider.get().bindToLifecycle(this, CameraSelector.DEFAULT_BACK_CAMERA, cameraPreview, captureUseCase)
                capture.isEnabled = true
            } catch (_: Exception) {
                message.text = "相机无法启动，可以返回后从相册选择。"
            }
        }, executor)
        capture.setOnClickListener {
            if (capturing) return@setOnClickListener
            val file = try { File.createTempFile("wardrobe-camera-", ".jpg", cacheDir) } catch (_: java.io.IOException) {
                message.text = "无法创建照片，请检查设备剩余空间。"
                return@setOnClickListener
            }
            capturing = true
            capture.isEnabled = false
            captured = file
            captureUseCase.targetRotation = preview.display?.rotation ?: android.view.Surface.ROTATION_0
            captureUseCase.takePicture(ImageCapture.OutputFileOptions.Builder(file).build(), executor, object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                    if (isFinishing || isDestroyed) { file.delete(); return }
                    capturing = false
                    capture.isEnabled = true
                    val options = android.graphics.BitmapFactory.Options().apply { inSampleSize = 4 }
                    result.setImageBitmap(android.graphics.BitmapFactory.decodeFile(file.path, options))
                    showResult(true)
                    message.text = "确认照片或重拍"
                }

                override fun onError(exception: ImageCaptureException) {
                    file.delete()
                    captured = null
                    capturing = false
                    capture.isEnabled = true
                    message.text = "拍照失败，请重试。"
                }
            })
        }
        retry.setOnClickListener { captured?.delete(); captured = null; result.setImageDrawable(null); showResult(false) }
        use.setOnClickListener {
            val file = captured ?: return@setOnClickListener
            delivered = true
            setResult(RESULT_OK, Intent().putExtra(CAPTURE_NAME, file.name))
            finish()
        }
    }

    override fun onDestroy() {
        if (!delivered) captured?.delete()
        super.onDestroy()
    }

    companion object { const val CAPTURE_NAME = "wardrobeCaptureName" }
}
