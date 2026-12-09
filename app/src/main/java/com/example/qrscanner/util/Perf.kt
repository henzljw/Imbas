package com.example.qrscanner.util

import android.app.ActivityManager
import android.content.Context

/**
 * Tells the app how much it can ask of this phone, so budget phones (little memory)
 * get smaller working images and a smaller picture cache.
 */
object Perf {
    @Volatile private var lowEnd: Boolean? = null

    /** Android's "low RAM" flag, or an app memory limit of 192 MB or less (typical of 2–3 GB phones). */
    fun isLowEnd(context: Context): Boolean = lowEnd ?: run {
        val am = context.getSystemService(ActivityManager::class.java)
        (am == null || am.isLowRamDevice || am.memoryClass <= 192).also { lowEnd = it }
    }

    /** Longest side kept when importing a scanned page (still sharp for A4 printing). */
    fun importMaxSide(context: Context) = if (isLowEnd(context)) 2200 else 3000

    /** Longest side used to clean up and read a snapped note. */
    fun noteMaxSide(context: Context) = if (isLowEnd(context)) 1800 else 2400

    /** Memory for the thumbnail cache: an eighth of the app's limit, less on budget phones. */
    fun thumbnailCacheBytes(context: Context): Int {
        val am = context.getSystemService(ActivityManager::class.java)
        val mb = am?.memoryClass ?: 64
        return mb * 1024 * 1024 / (if (isLowEnd(context)) 12 else 8)
    }
}
