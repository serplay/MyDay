package com.losingsanity.serplay.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.UUID

/** Photos live in the app's private storage as downscaled JPEG copies. */
class PhotoStore(private val context: Context) {
    val dir: File = File(context.filesDir, "photos").apply { mkdirs() }

    fun file(name: String): File = File(dir, name)

    fun newName(): String = "${UUID.randomUUID()}.jpg"

    /** Copies a picked image into private storage and returns its file name. */
    suspend fun import(uri: Uri): String = withContext(Dispatchers.IO) {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        open(uri).use { BitmapFactory.decodeStream(it, null, bounds) }
        val longest = maxOf(bounds.outWidth, bounds.outHeight)
        if (longest <= 0) throw IOException("Not an image")

        var sample = 1
        while (longest / (sample * 2) >= MAX_SIZE) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = open(uri).use { BitmapFactory.decodeStream(it, null, options) }
            ?: throw IOException("Cannot decode image")

        // Not every format carries EXIF; a missing orientation just means "upright".
        val exif = runCatching { open(uri).use { ExifInterface(it) } }.getOrNull()
        val scale = minOf(1f, MAX_SIZE.toFloat() / maxOf(decoded.width, decoded.height))
        val matrix = Matrix().apply {
            postScale(scale, scale)
            if (exif?.isFlipped == true) postScale(-1f, 1f)
            postRotate((exif?.rotationDegrees ?: 0).toFloat())
        }
        val bitmap = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)

        val name = newName()
        val target = file(name)
        try {
            target.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 88, it) }
        } catch (e: IOException) {
            target.delete()
            throw e
        }
        name
    }

    fun delete(names: Collection<String>) = names.forEach { file(it).delete() }

    /** Removes files left behind by an interrupted edit. Recent files may still be in use. */
    fun deleteOrphans(used: Set<String>) {
        val cutoff = System.currentTimeMillis() - 24 * 60 * 60 * 1000L
        dir.listFiles()?.filter { it.name !in used && it.lastModified() < cutoff }?.forEach { it.delete() }
    }

    private fun open(uri: Uri) =
        context.contentResolver.openInputStream(uri) ?: throw IOException("Cannot open $uri")

    private companion object {
        const val MAX_SIZE = 2048
    }
}
