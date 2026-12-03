package com.onlasdan.studio.txd

import android.graphics.Bitmap
import android.util.LruCache
import com.onlasdan.studio.core.NativeCore

/** Longest side (px) of the preview the TXD list rows and large grid ask for. */
const val TXD_THUMB_LIST = 128
const val TXD_THUMB_LARGE = 256

/**
 * Shared thumbnail pool, capped at 16 MiB of Bitmap bytes. A 1024x1024
 * texture becomes 128x128 for list rows, so one card drops from 4 MiB to
 * 64 KiB; the cap keeps a 12k-entry dictionary from pinning every preview
 * it has scrolled.
 */
private val txdThumbPool = object : LruCache<String, Bitmap>(16 * 1024) {
    // Round up: a sub-KiB bitmap must still consume a slot, or tiny textures
    // would never be counted and the cap would not bound the pool.
    override fun sizeOf(key: String, value: Bitmap): Int = ((value.byteCount + 1023) / 1024).coerceAtLeast(1)
}

/**
 * UI-side model of one texture inside a RenderWare .txd.
 *
 * Since the full-Rust migration (2026-10-23) this class carries metadata
 * only: the encoded pixel data lives in the file on disk and the Rust
 * engine (`rust-core/src/txd.rs`) is the source of truth. [sourcePath] +
 * [sourceIndex] identify the texture inside its file; [bitmap] decodes
 * through the engine on demand and caches, exactly like the old lazy
 * decoder — but with zero format logic in Kotlin.
 */
class TxdEntry(
    var name: String,
    var maskName: String = "",
    var width: Int,
    var height: Int,
    var depth: Int,
    var rasterFormat: Int = RwChunk.FORMAT_8888,
    var d3dFormat: Int = 0,
    var filterFlags: Int = 0x1102, // Linear filtering, wrap U/V
    var platformId: Int = RwChunk.PLATFORM_D3D9,
    var mipmapCount: Int = 1,
    /** Index of this texture inside [sourcePath]'s dictionary; -1 when detached. */
    var sourceIndex: Int = -1,
    /** The .txd file this entry was listed from. */
    var sourcePath: String? = null,
    /** Format label computed by the Rust engine (port of RwChunk.getFormatName). */
    var formatLabelText: String = ""
) {
    private var bitmapCache: Bitmap? = null

    /**
     * Decoded bitmap, loaded via the Rust engine on first access and cached.
     * Assigning a bitmap primes the cache (used right after an import whose
     * dimensions still match).
     */
    var bitmap: Bitmap?
        get() {
            if (bitmapCache == null) {
                val path = sourcePath
                if (path != null && sourceIndex >= 0 && width > 0 && height > 0) {
                    bitmapCache = try {
                        NativeCore.txdTexturePixels(path, sourceIndex)?.let { px ->
                            if (px.size == width * height) {
                                Bitmap.createBitmap(px, width, height, Bitmap.Config.ARGB_8888)
                            } else {
                                null
                            }
                        }
                    } catch (_: Throwable) {
                        null
                    }
                }
            }
            return bitmapCache
        }
        set(value) {
            bitmapCache = value
        }

    /**
     * Preview for list/grid cards, decoded and box-reduced inside the Rust
     * core (see [NativeCore.txdTextureThumb]) and cached in the shared pool.
     * The detail sheet and export paths read [bitmap] instead.
     */
    fun thumb(maxDim: Int = TXD_THUMB_LIST): Bitmap? {
        val path = sourcePath ?: return null
        if (sourceIndex < 0 || width <= 0 || height <= 0) return null
        val key = "$path#$sourceIndex@$maxDim"
        txdThumbPool.get(key)?.let { return it }
        val decoded = try {
            val arr = NativeCore.txdTextureThumb(path, sourceIndex, maxDim)
            if (arr != null && arr.size >= 3) {
                val w = arr[0]
                val h = arr[1]
                if (w > 0 && h > 0 && arr.size >= 2 + w * h) {
                    Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also {
                        it.setPixels(arr, 2, w, 0, 0, w, h)
                    }
                } else {
                    null
                }
            } else {
                null
            }
        } catch (_: Throwable) {
            null
        }
        // No native thumbnail (older .so, or a texture it cannot decode):
        // show the full bitmap, unpooled so it cannot evict real previews.
        if (decoded == null) return bitmap
        txdThumbPool.put(key, decoded)
        return decoded
    }

    val formatLabel: String
        get() = formatLabelText

    val dimensionsLabel: String
        get() = "${width}x${height}"

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is TxdEntry) return false
        return name == other.name && width == other.width && height == other.height && d3dFormat == other.d3dFormat
    }

    override fun hashCode(): Int {
        var result = name.hashCode()
        result = 31 * result + width
        result = 31 * result + height
        result = 31 * result + d3dFormat
        return result
    }

    override fun toString(): String = "TxdEntry(name='$name', size=${width}x${height}, format=$formatLabel)"
}

/** Resampling filters for texture import (labels for the UI; ordinals map to the Rust engine). */
enum class MipFilter(val label: String) {
    NEAREST("Nearest"),
    BOX("Box (Area)"),
    BILINEAR("Linear")
}

/** Options of the TXD Tool-style Import Wizard. */
data class TextureImportOptions(
    val generateMipmaps: Boolean = false,
    val mipFilter: MipFilter = MipFilter.BOX,
    val maxDimension: Int? = null
)

/** Name-conflict policies for texture import (TXD Tool's Import Wizard). */
object TextureNames {
    enum class ConflictPolicy(val label: String) {
        JUST_ADD("Add Only"),
        OVERWRITE("Timpa")
    }
}
