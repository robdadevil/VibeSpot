package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

object PhotoBitmapUtils {
    private const val MAX_DIMENSION_PX = 768

    suspend fun loadScaledBitmap(context: Context, uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val appCtx = context.applicationContext
            val raw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(appCtx.contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val w = info.size.width
                    val h = info.size.height
                    val longest = max(w, h)
                    if (longest > MAX_DIMENSION_PX) {
                        val scale = MAX_DIMENSION_PX.toFloat() / longest.toFloat()
                        decoder.setTargetSize(
                            (w * scale).roundToInt().coerceAtLeast(1),
                            (h * scale).roundToInt().coerceAtLeast(1)
                        )
                    }
                }
            } else {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                appCtx.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, bounds)
                }
                var sampleSize = 1
                while (max(bounds.outWidth / sampleSize, bounds.outHeight / sampleSize) > MAX_DIMENSION_PX) {
                    sampleSize *= 2
                }
                val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                appCtx.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, opts)
                }
            }
            raw?.let { ensureMaxDimension(it, MAX_DIMENSION_PX) }
        } catch (_: Exception) {
            null
        }
    }

    fun ensureMaxDimension(bitmap: Bitmap, maxPx: Int = MAX_DIMENSION_PX): Bitmap {
        val longest = max(bitmap.width, bitmap.height)
        if (longest <= maxPx) return bitmap
        val scale = maxPx.toFloat() / longest.toFloat()
        val newW = (bitmap.width * scale).roundToInt().coerceAtLeast(1)
        val newH = (bitmap.height * scale).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    }

    private fun avatarFileForUser(context: Context, userId: String): File {
        val dir = File(context.applicationContext.filesDir, "avatars")
        if (!dir.exists()) dir.mkdirs()
        val safeId = userId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        return File(dir, "photo_avatar_$safeId.png")
    }

    suspend fun saveGeneratedAvatar(context: Context, userId: String, bitmap: Bitmap): File? =
        withContext(Dispatchers.IO) {
            try {
                val file = avatarFileForUser(context, userId)
                FileOutputStream(file).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
                }
                file
            } catch (_: Exception) {
                null
            }
        }

    suspend fun loadSavedGeneratedAvatar(context: Context, userId: String): Bitmap? =
        withContext(Dispatchers.IO) {
            try {
                val file = avatarFileForUser(context, userId)
                if (!file.exists()) return@withContext null
                BitmapFactory.decodeFile(file.absolutePath)
            } catch (_: Exception) {
                null
            }
        }

    suspend fun deleteSavedGeneratedAvatar(context: Context, userId: String): Boolean =
        withContext(Dispatchers.IO) {
            try {
                val file = avatarFileForUser(context, userId)
                if (file.exists()) file.delete() else false
            } catch (_: Exception) {
                false
            }
        }
}
