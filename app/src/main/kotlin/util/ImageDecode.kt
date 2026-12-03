package com.onlasdan.studio.util

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log

/**
 * Bounded decode for user-picked texture-import images.
 *
 * A texture import used to call `BitmapFactory.decodeFile(path)` with no
 * options, so a small crafted file declaring huge dimensions expanded to
 * `width * height * 4` bytes of decoded pixels plus the same again in the
 * `IntArray` copy before any check. Read the header first and reject anything
 * above the editor budget. Oversized images are rejected, never silently
 * downscaled, so imported texture dimensions stay exactly what the file says.
 */
object ImageDecode {
    private const val TAG = "ImageDecode"

    const val MAX_DIMENSION = 4096
    const val MAX_PIXELS = 16_777_216

    /** Returns a decoded [Bitmap], or null when the image is invalid/oversized. */
    fun decodeBounded(path: String): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        val width = bounds.outWidth
        val height = bounds.outHeight
        if (width <= 0 || height <= 0) {
            Log.w(TAG, "Rejecting image with unknown dimensions: $path")
            return null
        }
        if (width > MAX_DIMENSION || height > MAX_DIMENSION) {
            Log.w(TAG, "Rejecting image ${width}x$height over ${MAX_DIMENSION}px: $path")
            return null
        }
        if (width.toLong() * height.toLong() > MAX_PIXELS.toLong()) {
            Log.w(TAG, "Rejecting image ${width}x$height over $MAX_PIXELS px: $path")
            return null
        }
        val options = BitmapFactory.Options().apply { inSampleSize = 1 }
        return BitmapFactory.decodeFile(path, options)
    }
}
