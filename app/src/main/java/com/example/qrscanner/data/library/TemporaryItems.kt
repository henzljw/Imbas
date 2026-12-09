package com.example.qrscanner.data.library

import android.content.Context

/**
 * Remembers documents and notes made while saving was switched off, so they can be
 * deleted once the user leaves them. Kept in SharedPreferences so it survives the app
 * being closed (anything left over is cleaned up the next time the app starts).
 */
class TemporaryItems(context: Context) {

    enum class Kind(val key: String) { DOC("temp_docs"), NOTE("temp_notes") }

    private val prefs = context.getSharedPreferences("temporary_items", Context.MODE_PRIVATE)

    @Synchronized
    fun add(kind: Kind, id: Long) {
        val ids = prefs.getStringSet(kind.key, emptySet()).orEmpty() + id.toString()
        prefs.edit().putStringSet(kind.key, ids).apply()
    }

    /** Returns every temporary id of [kind] and forgets them. */
    @Synchronized
    fun takeAll(kind: Kind): List<Long> {
        val ids = prefs.getStringSet(kind.key, emptySet()).orEmpty().mapNotNull { it.toLongOrNull() }
        prefs.edit().remove(kind.key).apply()
        return ids
    }

    /** Saving switched back on: keep whatever is open right now. */
    @Synchronized
    fun forget(kind: Kind) {
        prefs.edit().remove(kind.key).apply()
    }
}
