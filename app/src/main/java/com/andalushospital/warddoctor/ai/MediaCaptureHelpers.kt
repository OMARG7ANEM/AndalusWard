package com.andalushospital.warddoctor.ai

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.io.File

/**
 * Records crisp AAC/M4A voice notes (optimized for Egyptian Arabic + English medical dictation)
 * into app cache and exposes normalized microphone amplitude for live visual waveform feedback.
 */
class VoiceRecorderHelper(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null

    fun startRecording(): Result<File> = runCatching {
        stopAndReleaseInternal()
        val dir = File(context.cacheDir, "ai_audio").apply { mkdirs() }
        val file = File(dir, "voice_${System.currentTimeMillis()}.m4a")
        val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        mr.apply {
            setAudioSource(MediaRecorder.AudioSource.MIC)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            setAudioSamplingRate(44100)
            setAudioEncodingBitRate(128000)
            setOutputFile(file.absolutePath)
            prepare()
            start()
        }
        recorder = mr
        outputFile = file
        file
    }

    fun getNormalizedAmplitude(): Float {
        val raw = runCatching { recorder?.maxAmplitude ?: 0 }.getOrDefault(0)
        return (raw / 22000f).coerceIn(0.05f, 1f)
    }

    fun stopRecordingAndReadBytes(): Result<ByteArray> = runCatching {
        val file = outputFile ?: error("No active recording.")
        recorder?.apply {
            runCatching { stop() }
            release()
        }
        recorder = null
        val bytes = if (file.exists()) file.readBytes() else ByteArray(0)
        runCatching { file.delete() }
        outputFile = null
        bytes
    }

    fun cancelRecording() {
        stopAndReleaseInternal()
        outputFile?.let { runCatching { it.delete() } }
        outputFile = null
    }

    private fun stopAndReleaseInternal() {
        recorder?.let { mr ->
            runCatching { mr.stop() }
            runCatching { mr.release() }
        }
        recorder = null
    }
}

/**
 * OEM-safe TakePicture contract (prevents Xiaomi/MIUI/HyperOS & Android 11+ URI permission crashes):
 * attaches ClipData + explicit READ/WRITE URI grant flags so every camera app can write to our FileProvider URI.
 */
class SafeTakePictureContract : ActivityResultContracts.TakePicture() {
    override fun createIntent(context: Context, input: Uri): Intent {
        return super.createIntent(context, input).apply {
            clipData = ClipData.newRawUri("scan", input)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        }
    }
}

/**
 * Prepares high-clarity upright JPEG images from Camera or Gallery URIs for handwritten paper sheet OCR.
 * Applies EXIF rotation (so rotated hospital sheets arrive upright) while keeping upload fast & OOM-safe.
 */
object ImagePrepHelper {

    fun createCameraCaptureUri(context: Context): Uri {
        val dir = File(context.cacheDir, "ai_scans").apply { mkdirs() }
        val file = File(dir, "sheet_${System.currentTimeMillis()}.jpg")
        runCatching { if (!file.exists()) file.createNewFile() }
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
    }

    fun uriToHighClarityJpeg(context: Context, uri: Uri, maxEdgePx: Int = 1600): ByteArray? {
        return runCatching {
            val exifRotation = readExifRotationDegrees(context, uri)

            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, boundsOpts)
            }
            val srcW = boundsOpts.outWidth
            val srcH = boundsOpts.outHeight
            if (srcW <= 0 || srcH <= 0) return null

            var sampleSize = 1
            while (maxOf(srcW / sampleSize, srcH / sampleSize) > maxEdgePx * 2) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, decodeOpts)
            } ?: return null

            val maxDim = maxOf(decoded.width, decoded.height)
            val scaled = if (maxDim > maxEdgePx) {
                val scale = maxEdgePx.toFloat() / maxDim.toFloat()
                Bitmap.createScaledBitmap(
                    decoded,
                    (decoded.width * scale).toInt().coerceAtLeast(1),
                    (decoded.height * scale).toInt().coerceAtLeast(1),
                    true
                ).also { if (it !== decoded) decoded.recycle() }
            } else {
                decoded
            }

            val finalBitmap = if (exifRotation != 0f) {
                val matrix = Matrix().apply { postRotate(exifRotation) }
                Bitmap.createBitmap(scaled, 0, 0, scaled.width, scaled.height, matrix, true)
                    .also { if (it !== scaled) scaled.recycle() }
            } else {
                scaled
            }

            val out = ByteArrayOutputStream()
            finalBitmap.compress(Bitmap.CompressFormat.JPEG, 85, out)
            finalBitmap.recycle()
            out.toByteArray()
        }.getOrNull()
    }

    private fun readExifRotationDegrees(context: Context, uri: Uri): Float {
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val exif = ExifInterface(stream)
                when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } ?: 0f
        }.getOrDefault(0f)
    }
}
