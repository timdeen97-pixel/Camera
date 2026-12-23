package com.triplecam.app

import android.content.Context
import android.util.Range
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.VideoCapture
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import java.io.File

class CameraController(private val context: Context, private val lifecycleOwner: LifecycleOwner) {
    private var videoCapture: VideoCapture<Recorder>? = null
    private var activeRecording: androidx.camera.video.Recording? = null

    fun bind(previewView: PreviewView, frontCamera: Boolean, qualityName: String, fps: Int, onStatus: (String) -> Unit) {
        val providerFuture = ProcessCameraProvider.getInstance(context)
        providerFuture.addListener({
            try {
                val provider = providerFuture.get()
                val preview = Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
                val requestedQuality = when (qualityName) {
                    "720p" -> Quality.HD
                    "4K" -> Quality.UHD
                    else -> Quality.FHD
                }
                val selector = QualitySelector.from(requestedQuality, FallbackStrategy.lowerQualityOrHigherThan(Quality.SD))
                val recorder = Recorder.Builder().setQualitySelector(selector).build()
                val capture = VideoCapture.Builder(recorder)
                    .setTargetFrameRate(Range(fps, fps))
                    .build()
                videoCapture = capture
                val cameraSelector = if (frontCamera) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
                provider.unbindAll()
                provider.bindToLifecycle(lifecycleOwner, cameraSelector, preview, capture)
                onStatus("Ready to capture")
            } catch (error: Exception) {
                onStatus("Camera unavailable: " + (error.localizedMessage ?: "unknown error"))
            }
        }, ContextCompat.getMainExecutor(context))
    }

    fun startRecording(withAudio: Boolean, onFinalized: (File) -> Unit) {
        val capture = videoCapture ?: return
        val file = File(context.cacheDir, "triplecam_master_" + System.currentTimeMillis() + ".mp4")
        var pending = capture.output.prepareRecording(context, FileOutputOptions.Builder(file).build())
        if (withAudio) pending = pending.withAudioEnabled()
        activeRecording = pending.start(ContextCompat.getMainExecutor(context)) { event ->
            if (event is VideoRecordEvent.Finalize) {
                activeRecording = null
                if (!event.hasError() && file.exists() && file.length() > 0L) onFinalized(file)
            }
        }
    }

    fun stopRecording() { activeRecording?.stop() }
}
