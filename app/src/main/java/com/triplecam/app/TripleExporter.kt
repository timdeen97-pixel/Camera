package com.triplecam.app

import android.content.ContentValues
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.media3.transformer.Effects
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import java.io.File
import java.io.FileInputStream

@UnstableApi
class TripleExporter(private val context: Context) {
    private data class Output(val ratio: String, val aspect: Float)

    private val outputs = listOf(
        Output("9x16", 9f / 16f),
        Output("16x9", 16f / 9f),
        Output("1x1", 1f)
    )

    fun export(source: File, onProgress: (String, Boolean) -> Unit) {
        exportAt(source, 0, onProgress)
    }

    private fun exportAt(source: File, index: Int, onProgress: (String, Boolean) -> Unit) {
        if (index >= outputs.size) {
            source.delete()
            onProgress("All 3 videos saved to Gallery", true)
            return
        }
        val output = outputs[index]
        onProgress("Exporting ${output.ratio}… (${index + 1}/3)", false)

        val presentation = Presentation.createForAspectRatio(
            output.aspect,
            Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP
        )
        val edited = EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(source)))
            .setEffects(Effects(emptyList(), listOf(presentation)))
            .build()
        val temp = File(context.cacheDir, "triplecam_${output.ratio}_${System.currentTimeMillis()}.mp4")

        val transformer = Transformer.Builder(context)
            .setVideoMimeType(MimeTypes.VIDEO_H264)
            .addListener(object : Transformer.Listener {
                override fun onCompleted(composition: androidx.media3.transformer.Composition, exportResult: ExportResult) {
                    val saved = saveToGallery(temp, output.ratio)
                    temp.delete()
                    if (saved) {
                        exportAt(source, index + 1, onProgress)
                    } else {
                        onProgress("Could not save ${output.ratio} video to Gallery", true)
                    }
                }

                override fun onError(
                    composition: androidx.media3.transformer.Composition,
                    exportResult: ExportResult,
                    exportException: ExportException
                ) {
                    temp.delete()
                    onProgress("Export failed for ${output.ratio}: ${exportException.message ?: "unknown error"}", true)
                }
            })
            .build()
        transformer.start(edited, temp.absolutePath)
    }

    private fun saveToGallery(file: File, ratio: String): Boolean {
        if (!file.exists() || file.length() == 0L) return false
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, "TRIPLE_CAM_${ratio}_${System.currentTimeMillis()}.mp4")
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/TRIPLE CAM")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
        }
        val uri = context.contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return false
        return try {
            context.contentResolver.openOutputStream(uri)?.use { output ->
                FileInputStream(file).use { input -> input.copyTo(output) }
            } ?: throw IllegalStateException("Unable to open Gallery output")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val complete = ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }
                context.contentResolver.update(uri, complete, null, null)
            }
            true
        } catch (_: Exception) {
            context.contentResolver.delete(uri, null, null)
            false
        }
    }
}
