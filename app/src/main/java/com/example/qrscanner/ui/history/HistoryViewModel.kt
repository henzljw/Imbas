package com.example.qrscanner.ui.history

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.qrscanner.QrScannerApp
import com.example.qrscanner.data.ScanEntity
import com.example.qrscanner.data.ViewMode
import com.example.qrscanner.scan.ContentType
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class HistoryViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as QrScannerApp
    private val repo = app.scanRepository

    val saveHistory = app.settingsRepository.settings.map { it.saveHistory }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    fun turnOnHistory() { viewModelScope.launch { app.settingsRepository.setSaveHistory(true) } }

    /** Layout chosen for the history list (remembered between visits). */
    val viewMode = app.settingsRepository.settings.map { it.historyView }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ViewMode.GRID)

    fun setViewMode(mode: ViewMode) { viewModelScope.launch { app.settingsRepository.setHistoryView(mode) } }

    fun setFavourite(ids: Set<Long>, favourite: Boolean) {
        viewModelScope.launch { repo.setFavourite(ids, favourite) }
    }

    val query = MutableStateFlow("")
    /** null = all types */
    val filter = MutableStateFlow<ContentType?>(null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val scans: StateFlow<List<ScanEntity>?> =
        combine(query, filter) { q, f -> q to f }
            .flatMapLatest { (q, f) -> repo.observe(q, f) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun delete(id: Long) { viewModelScope.launch { repo.delete(id) } }

    fun clearAll() { viewModelScope.launch { repo.clear() } }

    fun deleteMany(ids: Set<Long>) { viewModelScope.launch { repo.deleteMany(ids) } }
}
