package com.triplecam.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.util.Range
import android.util.Size
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.VideoCapture
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.VideoRecordEvent
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicLong

class CameraController(
    private val context: Context,
    private val lifecycleOwner: LifecycleOwner
) {
    private var videoCapture: VideoCapture<Recorder>? = null
    private var activeRecording: androidx.camera.video.Recording? = null
    private val analysisExecutor = Executors.newSingleThreadExecutor()
    private val mainExecutor by lazy { ContextCompat.getMainExecutor(context) }
    private val lastFrameTime = AtomicLong(0L)

    fun bind(
        frontCamera: Boolean,
        qualityName: String,
        fps: Int,
        onFrame: (Bitmap) -> Unit,
        onStatus: (String) -> Unit
    ) {
        val providerFuture = ProcessCameraProvider.getInstance(context)
        providerFuture.addListener({
            try {
                val provider = providerFuture.get()
                val requestedQuality = when (qualityName) {
                    "720p" -> Quality.HD
                    "4K" -> Quality.UHD
                    else -> Quality.FHD
                }
                val selector = QualitySelector.from(
                    requestedQuality,
                    FallbackStrategy.lowerQualityOrHigherThan(Quality.SD)
                )
                val recorder = Recorder.Builder().setQualitySelector(selector).build()
                val capture = VideoCapture.Builder(recorder)
                    .setTargetFrameRate(Range(fps, fps))
                    .build()
                videoCapture = capture

                val preview = Preview.Builder().build()
                val analysis = ImageAnalysis.Builder()
                    .setTargetResolution(Size(1280, 720))
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()

                analysis.setAnalyzer(analysisExecutor) { image ->
                    analyzeFrame(image, onFrame)
                }

                val cameraSelector = if (frontCamera) {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                } else {
                    CameraSelector.DEFAULT_BACK_CAMERA
                }

                provider.unbindAll()
                provider.bindToLifecycle(
                    lifecycleOwner,
                    cameraSelector,
                    preview,
                    capture,
                    analysis
                )
                onStatus("Ready to capture")
            } catch (error: Exception) {
                onStatus("Camera unavailable: " + (error.localizedMessage ?: "unknown error"))
            }
        }, mainExecutor)
    }

    private fun analyzeFrame(image: ImageProxy, onFrame: (Bitmap) -> Unit) {
        try {
            val now = System.currentTimeMillis()
            if (now - lastFrameTime.get() < 66L) return
            lastFrameTime.set(now)

            val raw = image.toBitmap()
            val rotation = image.imageInfo.rotationDegrees
            val bitmap = if (rotation == 0) {
                raw
            } else {
                val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
                Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true).also {
                    if (it !== raw) raw.recycle()
                }
            }
            mainExecutor.execute { onFrame(bitmap) }
        } catch (_: Exception) {
            // Keep the analyzer alive if a single frame cannot be converted.
        } finally {
            image.close()
        }
    }

    fun startRecording(withAudio: Boolean, onFinalized: (File) -> Unit) {
        val capture = videoCapture ?: return
        val file = File(context.cacheDir, "triplecam_master_" + System.currentTimeMillis() + ".mp4")
        var pending = capture.output.prepareRecording(
            context,
            FileOutputOptions.Builder(file).build()
        )
        if (withAudio) pending = pending.withAudioEnabled()
        activeRecording = pending.start(mainExecutor) { event ->
            if (event is VideoRecordEvent.Finalize) {
                activeRecording = null
                if (!event.hasError() && file.exists() && file.length() > 0L) {
                    onFinalized(file)
                }
            }
        }
    }

    fun stopRecording() {
        activeRecording?.stop()
    }
}
