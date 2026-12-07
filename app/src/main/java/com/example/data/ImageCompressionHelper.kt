package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Downscales and JPEG-compresses photos picked via the zero-permission Android Photo Picker so
 * families can share address photos cleanly inside Firestore without exceeding document size caps.
 */
object ImageCompressionHelper {
  private const val MAX_DIMENSION_PX = 880
  private const val MAX_BYTES = 210_000

  suspend fun compressUriToBase64(context: Context, uri: Uri): String? =
    withContext(Dispatchers.IO) {
      var bitmap: Bitmap? = null
      var scaled: Bitmap? = null
      try {
        val resolver = context.applicationContext.contentResolver
        bitmap =
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(resolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
              decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
              val w = info.size.width
              val h = info.size.height
              val maxDim = max(w, h)
              if (maxDim > MAX_DIMENSION_PX) {
                val ratio = MAX_DIMENSION_PX.toFloat() / maxDim.toFloat()
                decoder.setTargetSize(
                  max(1, (w * ratio).roundToInt()),
                  max(1, (h * ratio).roundToInt()),
                )
              }
            }
          } else {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { input ->
              BitmapFactory.decodeStream(input, null, boundsOpts)
            }
            var sampleSize = 1
            val maxDim = max(boundsOpts.outWidth, boundsOpts.outHeight)
            while (maxDim / sampleSize > MAX_DIMENSION_PX * 2) {
              sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            resolver.openInputStream(uri)?.use { input ->
              BitmapFactory.decodeStream(input, null, decodeOpts)
            }
          } ?: return@withContext null

        val maxDim = max(bitmap.width, bitmap.height)
        val working =
          if (maxDim > MAX_DIMENSION_PX) {
            val ratio = MAX_DIMENSION_PX.toFloat() / maxDim.toFloat()
            Bitmap.createScaledBitmap(
                bitmap,
                max(1, (bitmap.width * ratio).roundToInt()),
                max(1, (bitmap.height * ratio).roundToInt()),
                true,
              )
              .also { scaled = it }
          } else {
            bitmap
          }

        val out = ByteArrayOutputStream()
        var quality = 78
        working.compress(Bitmap.CompressFormat.JPEG, quality, out)
        while (out.size() > MAX_BYTES && quality > 42) {
          out.reset()
          quality -= 12
          working.compress(Bitmap.CompressFormat.JPEG, quality, out)
        }
        Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
      } catch (_: Exception) {
        null
      } finally {
        if (scaled != null && scaled !== bitmap) {
          scaled?.recycle()
        }
        bitmap?.recycle()
      }
    }
}
