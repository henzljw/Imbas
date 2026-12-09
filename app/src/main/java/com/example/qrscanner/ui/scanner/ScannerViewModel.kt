package com.example.qrscanner.ui.scanner

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.qrscanner.QrScannerApp
import com.example.qrscanner.scan.QrParser
import com.example.qrscanner.scan.ScanContent
import com.example.qrscanner.util.Actions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** [animate] = found by the live camera, so play the "detected" animation before the sheet. */
data class ScanResult(
    val content: ScanContent,
    val savedToHistory: Boolean,
    val animate: Boolean,
    /** History entry for this scan (null when history saving is off), for the favourite star. */
    val scanId: Long? = null,
    val favourite: Boolean = false,
)

class ScannerViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as QrScannerApp

    private val _result = MutableStateFlow<ScanResult?>(null)
    /** The code currently being shown (animation + result sheet), or null while scanning. */
    val result: StateFlow<ScanResult?> = _result.asStateFlow()

    /**
     * Called once per detected code. [onAutoOpened] fires instead of showing the sheet
     * when "open links automatically" is on, so the camera can resume.
     */
    fun onScanned(raw: String, fromCamera: Boolean, onAutoOpened: () -> Unit = {}) {
        if (_result.value != null) return // a result is already on screen
        viewModelScope.launch {
            val settings = app.settingsRepository.settings.first()
            if (settings.vibrate) Actions.vibrate(app)
            if (settings.beep) Actions.beep()

            val scanId = if (settings.saveHistory) app.scanRepository.save(raw) else null

            val content = QrParser.parse(raw)
            if (settings.autoOpenLinks && content is ScanContent.Link) {
                Actions.openLink(app, content.url)
                onAutoOpened()
            } else {
                _result.value = ScanResult(content, settings.saveHistory, animate = fromCamera, scanId = scanId)
            }
        }
    }

    /** Star or un-star the scan that's on screen. */
    fun toggleFavourite() {
        val r = _result.value ?: return
        val id = r.scanId ?: return
        val favourite = !r.favourite
        _result.value = r.copy(favourite = favourite)
        viewModelScope.launch { app.scanRepository.setFavourite(listOf(id), favourite) }
    }

    fun dismissResult() {
        _result.value = null
    }
}
