package com.massbim.core.network.report

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

public class BugReportAttachmentProcessor(
    cacheDir: File,
) {
    private val uploadTempDir: File = File(cacheDir, UPLOAD_FOLDER).apply { mkdirs() }

    public suspend fun compressUriAttachment(
        context: Context,
        uri: Uri,
        displayNameHint: String = "lampiran.jpg",
    ): CompressedBugAttachment? =
        withContext(Dispatchers.IO) {
            try {
                if (!uploadTempDir.exists()) uploadTempDir.mkdirs()

                val decoded = decodeSampledBitmap(context, uri) ?: return@withContext null
                val exifRotationDeg = readExifRotationDegrees(context, uri)
                val workingBitmap = scaleAndOrientBitmap(decoded, exifRotationDeg)
                if (workingBitmap !== decoded && !decoded.isRecycled) {
                    decoded.recycle()
                }

                try {
                    writeCompressedAttachment(workingBitmap, displayNameHint)
                } finally {
                    if (!workingBitmap.isRecycled) workingBitmap.recycle()
                }
            } catch (_: IOException) {
                null
            } catch (_: SecurityException) {
                null
            } catch (_: IllegalArgumentException) {
                null
            }
        }

    public fun cleanupAttachments(attachments: List<CompressedBugAttachment>) {
        attachments.forEach { att ->
            try {
                if (att.file.exists()) att.file.delete()
            } catch (_: IOException) {
                // Abaikan kegagalan hapus file sementara
            } catch (_: SecurityException) {
                // Abaikan kegagalan hapus file sementara
            }
        }
    }

    public fun clearAllUploadTemp() {
        try {
            if (uploadTempDir.exists()) {
                uploadTempDir.listFiles()?.forEach { it.delete() }
            }
        } catch (_: IOException) {
            // Abaikan kegagalan bersih-bersih folder sementara
        } catch (_: SecurityException) {
            // Abaikan kegagalan bersih-bersih folder sementara
        }
    }

    private fun decodeSampledBitmap(
        context: Context,
        uri: Uri,
    ): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { input ->
            BitmapFactory.decodeStream(input, null, bounds)
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        val decodeOpts =
            BitmapFactory.Options().apply {
                inSampleSize = calculateSampleSize(bounds.outWidth, bounds.outHeight)
                inPreferredConfig = Bitmap.Config.RGB_565
            }
        return context.contentResolver.openInputStream(uri)?.use { input ->
            BitmapFactory.decodeStream(input, null, decodeOpts)
        }
    }

    private fun readExifRotationDegrees(
        context: Context,
        uri: Uri,
    ): Float =
        try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                val exif = ExifInterface(input)
                when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> EXIF_ROTATE_90
                    ExifInterface.ORIENTATION_ROTATE_180 -> EXIF_ROTATE_180
                    ExifInterface.ORIENTATION_ROTATE_270 -> EXIF_ROTATE_270
                    else -> 0f
                }
            } ?: 0f
        } catch (_: IOException) {
            0f
        } catch (_: SecurityException) {
            0f
        } catch (_: IllegalArgumentException) {
            0f
        }

    private fun writeCompressedAttachment(
        workingBitmap: Bitmap,
        displayNameHint: String,
    ): CompressedBugAttachment {
        val compressedBytes = compressToMaxBytes(workingBitmap, MAX_IMAGE_BYTES)
        val outFile = File(uploadTempDir, "bug_${UUID.randomUUID().toString().take(UUID_PREFIX_LENGTH)}.jpg")
        FileOutputStream(outFile).use { fos ->
            fos.write(compressedBytes)
            fos.flush()
        }
        val displayName =
            displayNameHint.ifBlank { outFile.name }.let {
                if (it.endsWith(".jpg", true) || it.endsWith(".jpeg", true)) it else "$it.jpg"
            }
        return CompressedBugAttachment(
            id = outFile.name,
            file = outFile,
            displayName = displayName,
            sizeBytes = outFile.length(),
            widthPx = workingBitmap.width,
            heightPx = workingBitmap.height,
        )
    }

    public companion object {
        public const val MAX_IMAGES: Int = 3
        public const val MAX_DIMENSION_PX: Int = 1080
        public const val MAX_IMAGE_BYTES: Int = 500 * 1024
        private const val UPLOAD_FOLDER = "bug_report_uploads"
        private const val UUID_PREFIX_LENGTH = 8
        private const val EXIF_ROTATE_90 = 90f
        private const val EXIF_ROTATE_180 = 180f
        private const val EXIF_ROTATE_270 = 270f
        private const val MIN_JPEG_QUALITY = 45
        private const val JPEG_QUALITY_STEP = 12
        private const val MIN_DOWNSCALE_EDGE_PX = 640
        private const val RESCALED_JPEG_QUALITY = 75
        private const val DEFAULT_JPEG_QUALITY = 88
        private const val DOWNSCALE_FACTOR = 0.78f
        private const val MIN_SCALED_EDGE_PX = 320

        internal fun calculateSampleSize(
            width: Int,
            height: Int,
        ): Int {
            var sampleSize = 1
            while ((width / sampleSize) > MAX_DIMENSION_PX * 2 ||
                (height / sampleSize) > MAX_DIMENSION_PX * 2
            ) {
                sampleSize *= 2
            }
            return sampleSize
        }

        private fun scaleAndOrientBitmap(
            source: Bitmap,
            rotationDeg: Float,
        ): Bitmap {
            val matrix = Matrix()
            val maxEdge = max(source.width, source.height)
            val scale =
                if (maxEdge > MAX_DIMENSION_PX) {
                    MAX_DIMENSION_PX.toFloat() / maxEdge.toFloat()
                } else {
                    1f
                }
            if (scale < 1f) {
                matrix.postScale(scale, scale)
            }
            if (rotationDeg != 0f) {
                matrix.postRotate(rotationDeg)
            }
            return if (scale < 1f || rotationDeg != 0f) {
                Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
            } else {
                source
            }
        }

        private fun compressToMaxBytes(
            bitmap: Bitmap,
            maxBytes: Int,
        ): ByteArray {
            var working = bitmap
            var quality = DEFAULT_JPEG_QUALITY
            val baos = ByteArrayOutputStream()
            while (true) {
                baos.reset()
                working.compress(Bitmap.CompressFormat.JPEG, quality, baos)
                if (baos.size() <= maxBytes) {
                    if (working !== bitmap && !working.isRecycled) working.recycle()
                    return baos.toByteArray()
                }
                if (quality > MIN_JPEG_QUALITY) {
                    quality -= JPEG_QUALITY_STEP
                } else if (max(working.width, working.height) > MIN_DOWNSCALE_EDGE_PX) {
                    val newW = (working.width * DOWNSCALE_FACTOR).roundToInt().coerceAtLeast(MIN_SCALED_EDGE_PX)
                    val newH = (working.height * DOWNSCALE_FACTOR).roundToInt().coerceAtLeast(MIN_SCALED_EDGE_PX)
                    val scaled = Bitmap.createScaledBitmap(working, newW, newH, true)
                    if (working !== bitmap && !working.isRecycled) working.recycle()
                    working = scaled
                    quality = RESCALED_JPEG_QUALITY
                } else {
                    if (working !== bitmap && !working.isRecycled) working.recycle()
                    return baos.toByteArray()
                }
            }
        }
    }
}
