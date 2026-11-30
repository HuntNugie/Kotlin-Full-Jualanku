package com.example.jualanku.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import com.example.jualanku.model.InventoryException
import com.example.jualanku.model.UncertainStorageWrite
import java.io.File
import java.io.IOException
import java.util.UUID

class ProfilePhotos(private val context: Context) {
    private val directory = File(context.filesDir, "profile_photos")

    fun load(fileName: String?): Bitmap? = photoFile(fileName)?.let { BitmapFactory.decodeFile(it.path) }

    fun preview(uri: Uri): Bitmap? = try {
        decode(uri)
    } catch (_: IOException) {
        null
    } catch (_: SecurityException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }

    fun <T> saveSelection(uri: Uri?, commit: (String?) -> T): T {
        if (uri == null) return commit(null)
        val bitmap = preview(uri) ?: throw InventoryException("Foto tidak dapat dibaca. Pilih foto kembali.")
        val fileName = "${UUID.randomUUID()}.jpg"
        val file = File(directory, fileName)
        var committed = false
        try {
            try {
                directory.mkdirs()
                file.outputStream().use {
                    if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it)) throw IOException("JPEG")
                }
            } catch (_: IOException) {
                throw InventoryException("Foto profil tidak dapat disimpan.")
            } finally {
                bitmap.recycle()
            }
            return commit(fileName).also { committed = true }
        } catch (error: UncertainStorageWrite) {
            // The saved snapshot may already reference this file.
            committed = true
            throw error
        } finally {
            if (!committed) file.delete()
        }
    }

    fun delete(fileName: String?) {
        photoFile(fileName)?.delete()
    }

    private fun photoFile(fileName: String?): File? =
        fileName?.takeIf { FILE_NAME.matches(it) }?.let { File(directory, it) }

    private fun decode(uri: Uri): Bitmap? {
        if (Build.VERSION.SDK_INT >= 28) {
            return ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
                val longest = maxOf(info.size.width, info.size.height)
                if (longest > MAX_SIZE) {
                    decoder.setTargetSize(
                        (info.size.width.toLong() * MAX_SIZE / longest).coerceAtLeast(1).toInt(),
                        (info.size.height.toLong() * MAX_SIZE / longest).coerceAtLeast(1).toInt(),
                    )
                }
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        }

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val longest = maxOf(bounds.outWidth, bounds.outHeight)
        if (longest <= 0) return null
        var sample = 1
        while (longest / sample > MAX_SIZE) sample *= 2
        val bitmap = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: return null
        val orientation = try {
            context.contentResolver.openInputStream(uri)?.use {
                ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            }
        } catch (_: IOException) {
            null
        }
        val transform = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> transform.setScale(-1f, 1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> transform.setRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> transform.setScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> { transform.setRotate(90f); transform.postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_ROTATE_90 -> transform.setRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE -> { transform.setRotate(-90f); transform.postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_ROTATE_270 -> transform.setRotate(-90f)
        }
        if (transform.isIdentity) return bitmap
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, transform, true).also {
            if (it !== bitmap) bitmap.recycle()
        }
    }

    private companion object {
        const val MAX_SIZE = 512
        val FILE_NAME = Regex("[0-9a-f-]{36}\\.jpg")
    }
}
