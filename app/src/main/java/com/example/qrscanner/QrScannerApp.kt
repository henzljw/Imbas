package com.example.qrscanner

import com.example.qrscanner.imaging.ImageCache
import android.app.Application
import com.example.qrscanner.data.AppDatabase
import com.example.qrscanner.data.ScanRepository
import com.example.qrscanner.data.SettingsRepository
import com.example.qrscanner.data.library.DocRepository
import com.example.qrscanner.data.library.LibraryDatabase
import com.example.qrscanner.data.library.NoteRepository
import com.example.qrscanner.data.library.TemporaryItems
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Simple manual dependency container — no DI framework needed for an app this size. */
class QrScannerApp : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val temporaryItems by lazy { TemporaryItems(this) }

    override fun onCreate() {
        super.onCreate()
        ImageCache.init(this)
        // Documents/notes left over from a session where saving was off (e.g. the app was closed mid-way)
        appScope.launch {
            docRepository.deleteTemporary()
            noteRepository.deleteTemporary()
        }
    }

    /** Android is short of memory: give back cached thumbnails (they're quick to load again). */
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        @Suppress("DEPRECATION")
        when {
            level >= TRIM_MEMORY_BACKGROUND -> ImageCache.clear()
            level >= TRIM_MEMORY_RUNNING_LOW -> ImageCache.trim(0.5f)
        }
    }

    val scanRepository: ScanRepository by lazy {
        ScanRepository(AppDatabase.get(this).scanDao())
    }

    val settingsRepository: SettingsRepository by lazy {
        SettingsRepository(this)
    }

    val docRepository: DocRepository by lazy {
        DocRepository(this, LibraryDatabase.get(this).documentDao(), temporaryItems)
    }

    val noteRepository: NoteRepository by lazy {
        NoteRepository(this, LibraryDatabase.get(this).noteDao(), temporaryItems)
    }
}
