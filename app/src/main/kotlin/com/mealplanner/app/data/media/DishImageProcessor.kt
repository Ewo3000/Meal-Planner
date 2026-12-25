package com.mealplanner.app.data.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.util.Base64
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

object DishImageProcessor {

    private const val MAX_DIMENSION_PX = 1024
    private const val MAX_BASE64_BYTES = 240_000 // Stay safely under 1 MB Firestore limit
    private val FALLBACK_DIMENSIONS_PX = intArrayOf(800, 640)
    private val PRIMARY_QUALITIES = intArrayOf(85, 75, 65)
    private val EMERGENCY_QUALITIES = intArrayOf(55, 45, 35)
    private const val CAMERA_DIR_NAME = "camera"
    private const val CAMERA_FILE_PREFIX = "dish_"
    private const val DRAFT_FILE_PREFIX = "draft_"
    const val DEFAULT_CAMERA_CLEANUP_MAX_AGE_MILLIS = 60L * 60L * 1_000L

    private val decodeCache = LruCache<String, ImageBitmap>(48)

    fun createTempCameraUri(context: Context): Uri {
        val cameraDir = File(context.cacheDir, CAMERA_DIR_NAME).apply { mkdirs() }
        val photoFile = File(cameraDir, "${CAMERA_FILE_PREFIX}${System.currentTimeMillis()}.jpg")
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            photoFile
        )
    }

    fun deleteTempCameraUri(context: Context, uri: Uri?) {
        val fileName = uri?.lastPathSegment
            ?.takeIf { it.startsWith(CAMERA_FILE_PREFIX) && !it.contains('/') && !it.contains("..") }
            ?: return
        runCatching {
            val file = File(File(context.cacheDir, CAMERA_DIR_NAME), fileName)
            if (file.exists()) file.delete()
        }
    }

    suspend fun saveDraftBase64(
        context: Context,
        base64: String,
        existingPath: String? = null
    ): String? = withContext(Dispatchers.IO) {
        runCatching {
            val cameraDir = File(context.cacheDir, CAMERA_DIR_NAME).apply { mkdirs() }
            val existingFile = existingPath
                ?.takeIf { it.isNotBlank() }
                ?.let { File(it) }
                ?.takeIf { it.parentFile?.absolutePath == cameraDir.absolutePath && it.name.startsWith(DRAFT_FILE_PREFIX) }
            val target = existingFile ?: File(cameraDir, "${DRAFT_FILE_PREFIX}${UUID.randomUUID()}.b64")
            target.writeText(base64, Charsets.UTF_8)
            target.absolutePath
        }.getOrNull()
    }

    suspend fun readDraftBase64(path: String?): String? = withContext(Dispatchers.IO) {
        if (path.isNullOrBlank()) return@withContext null
        runCatching {
            val file = File(path)
            if (file.exists() && file.length() > 0L) file.readText(Charsets.UTF_8) else null
        }.getOrNull()
    }

    fun deleteDraftImageFile(path: String?) {
        if (path.isNullOrBlank()) return
        runCatching {
            val file = File(path)
            if (file.exists() && file.name.startsWith(DRAFT_FILE_PREFIX)) {
                file.delete()
            }
        }
    }

    fun cleanupOldCameraFiles(
        context: Context,
        maxAgeMillis: Long = DEFAULT_CAMERA_CLEANUP_MAX_AGE_MILLIS,
        nowMillis: Long = System.currentTimeMillis()
    ): Int = cleanupOldCameraFilesInDir(
        cameraDir = File(context.cacheDir, CAMERA_DIR_NAME),
        maxAgeMillis = maxAgeMillis,
        nowMillis = nowMillis
    )

    internal fun cleanupOldCameraFilesInDir(
        cameraDir: File,
        maxAgeMillis: Long = DEFAULT_CAMERA_CLEANUP_MAX_AGE_MILLIS,
        nowMillis: Long = System.currentTimeMillis()
    ): Int {
        if (!cameraDir.exists() || !cameraDir.isDirectory) return 0
        val cutoff = nowMillis - maxAgeMillis
        var deleted = 0
        cameraDir.listFiles()?.forEach { file ->
            if (file.isFile && file.lastModified() < cutoff) {
                if (runCatching { file.delete() }.getOrDefault(false)) {
                    deleted++
                }
            }
        }
        return deleted
    }

    suspend fun compressUriToWebpBase64(context: Context, uri: Uri): String? =
        withContext(Dispatchers.IO) {
            runCatching {
                val bitmap = decodeScaledBitmap(context, uri) ?: return@runCatching null
                try {
                    compressBitmapToWebpBase64(bitmap)
                } finally {
                    bitmap.recycle()
                }
            }.getOrNull()
        }

    fun compressBitmapToWebpBase64(source: Bitmap): String {
        var currentBitmap = scaleDown(source, MAX_DIMENSION_PX)
        val createdScaled = currentBitmap !== source
        var recycleCurrent = createdScaled

        try {
            for (q in PRIMARY_QUALITIES) {
                val encoded = encodeWebpBase64(currentBitmap, q)
                if (encoded.length <= MAX_BASE64_BYTES) {
                    return encoded
                }
            }

            // Secondary fallback dimension passes if image has extreme high-frequency detail
            for (fallbackDim in FALLBACK_DIMENSIONS_PX) {
                val smaller = scaleDown(currentBitmap, fallbackDim)
                if (smaller !== currentBitmap) {
                    if (recycleCurrent) currentBitmap.recycle()
                    currentBitmap = smaller
                    recycleCurrent = true
                    for (q in PRIMARY_QUALITIES) {
                        val encoded = encodeWebpBase64(currentBitmap, q)
                        if (encoded.length <= MAX_BASE64_BYTES) {
                            return encoded
                        }
                    }
                }
            }

            for (q in EMERGENCY_QUALITIES) {
                val encoded = encodeWebpBase64(currentBitmap, q)
                if (encoded.length <= MAX_BASE64_BYTES) {
                    return encoded
                }
            }
            return encodeWebpBase64(currentBitmap, 25)
        } finally {
            if (recycleCurrent && !currentBitmap.isRecycled) {
                currentBitmap.recycle()
            }
        }
    }

    fun getCachedImageBitmap(base64: String?): ImageBitmap? {
        if (base64.isNullOrBlank()) return null
        val cacheKey = "${base64.length}_${base64.hashCode()}"
        return decodeCache.get(cacheKey)
    }

    suspend fun decodeBase64ToImageBitmapAsync(base64: String?): ImageBitmap? {
        getCachedImageBitmap(base64)?.let { return it }
        return withContext(Dispatchers.Default) {
            decodeBase64ToImageBitmap(base64)
        }
    }

    fun decodeBase64ToImageBitmap(base64: String?): ImageBitmap? {
        if (base64.isNullOrBlank()) return null
        val cacheKey = "${base64.length}_${base64.hashCode()}"
        decodeCache.get(cacheKey)?.let { return it }

        return runCatching {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
            val imageBitmap = bitmap.asImageBitmap()
            decodeCache.put(cacheKey, imageBitmap)
            imageBitmap
        }.getOrNull()
    }

    private fun decodeScaledBitmap(context: Context, uri: Uri): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val width = info.size.width
                val height = info.size.height
                val maxSide = max(width, height)
                if (maxSide > MAX_DIMENSION_PX) {
                    val scale = MAX_DIMENSION_PX.toFloat() / maxSide.toFloat()
                    decoder.setTargetSize(
                        (width * scale).roundToInt().coerceAtLeast(1),
                        (height * scale).roundToInt().coerceAtLeast(1)
                    )
                }
            }
        }

        val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOptions)
        }
        val maxSide = max(boundsOptions.outWidth, boundsOptions.outHeight)
        var inSampleSize = 1
        while (maxSide / inSampleSize > MAX_DIMENSION_PX * 2) {
            inSampleSize *= 2
        }
        val decodeOptions = BitmapFactory.Options().apply {
            this.inSampleSize = inSampleSize
        }
        return context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOptions)
        }
    }

    private fun scaleDown(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        val maxSide = max(width, height)
        if (maxSide <= maxDimension) return bitmap

        val ratio = maxDimension.toFloat() / maxSide.toFloat()
        val targetW = (width * ratio).roundToInt().coerceAtLeast(1)
        val targetH = (height * ratio).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    }

    private fun encodeWebpBase64(bitmap: Bitmap, quality: Int): String {
        val stream = ByteArrayOutputStream()
        val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Bitmap.CompressFormat.WEBP_LOSSY
        } else {
            @Suppress("DEPRECATION")
            Bitmap.CompressFormat.WEBP
        }
        bitmap.compress(format, quality, stream)
        return Base64.encodeToString(stream.toByteArray(), Base64.NO_WRAP)
    }
}
