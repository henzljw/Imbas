package com.example.qrscanner.imaging

import android.content.Context
import android.graphics.Bitmap
import android.util.LruCache
import com.example.qrscanner.util.Perf
import kotlinx.coroutines.Dispatchers
import java.io.File

/**
 * Keeps recently shown thumbnails in memory, so scrolling back through a list or switching
 * views doesn't decode, turn and crop the same photos again.
 */
object ImageCache {
    private class Entry(val bitmap: Bitmap, val modified: Long)

    @Volatile private var cache: LruCache<String, Entry>? = null

    /** At most two pictures are decoded at once, so loading a list never starves the UI. */
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val loader = Dispatchers.IO.limitedParallelism(2)

    fun init(context: Context) {
        if (cache != null) return
        cache = object : LruCache<String, Entry>(Perf.thumbnailCacheBytes(context)) {
            override fun sizeOf(key: String, value: Entry) = value.bitmap.allocationByteCount
        }
    }

    fun key(path: String, maxSide: Int, rotation: Int = 0, quad: String = "") = "$path|$maxSide|$rotation|$quad"

    /** Instant lookup for the first frame (may be stale; [get] checks the file). */
    fun peek(key: String): Bitmap? = cache?.get(key)?.bitmap

    /** Cached picture if the file hasn't changed since, else loads it with [load] and keeps it. Call off the main thread. */
    fun get(key: String, path: String, load: () -> Bitmap?): Bitmap? {
        val modified = File(path).lastModified()
        cache?.get(key)?.let { if (it.modified == modified) return it.bitmap }
        val bitmap = load() ?: return null
        cache?.put(key, Entry(bitmap, modified))
        return bitmap
    }

    /** Frees everything, e.g. when Android is short of memory. */
    fun clear() = cache?.evictAll()

    fun trim(fraction: Float) = cache?.let { it.trimToSize((it.maxSize() * fraction).toInt()) }
}
