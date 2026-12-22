package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.DocumentRepository
import com.example.data.FolioDatabase
import com.example.data.PdfDocumentEntity
import com.example.data.PreferencesStore
import com.example.model.LiquidPreferences
import com.example.model.PdfDocumentMeta
import com.example.model.ReadMode
import com.example.model.ThemeMode
import com.example.pdf.PdfEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

class FolioViewModel(application: Application) : AndroidViewModel(application) {
    private val db = FolioDatabase.getInstance(application)
    private val repository = DocumentRepository(db.documentDao())
    private val prefsStore = PreferencesStore(application)
    val pdfEngine = PdfEngine(application)

    val documents: StateFlow<List<PdfDocumentMeta>> = repository.allDocuments
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val themeMode: StateFlow<ThemeMode> = prefsStore.themeMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ThemeMode.DARK)

    val liquidPreferences: StateFlow<LiquidPreferences> = prefsStore.liquidPreferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), LiquidPreferences())

    val onboardingDone: StateFlow<Boolean> = prefsStore.onboardingDone
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    private val _showWelcome = MutableStateFlow(true)
    val showWelcome: StateFlow<Boolean> = _showWelcome.asStateFlow()

    private val _showTour = MutableStateFlow(false)
    val showTour: StateFlow<Boolean> = _showTour.asStateFlow()

    private val _showOptions = MutableStateFlow(false)
    val showOptions: StateFlow<Boolean> = _showOptions.asStateFlow()

    private val _activeDocId = MutableStateFlow<String?>(null)
    val activeDocId: StateFlow<String?> = _activeDocId.asStateFlow()

    private val _activeMode = MutableStateFlow(ReadMode.LIQUID)
    val activeMode: StateFlow<ReadMode> = _activeMode.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    fun dismissWelcome() {
        _showWelcome.value = false
        viewModelScope.launch {
            val done = prefsStore.onboardingDone.first()
            if (!done && _activeDocId.value == null) {
                _showTour.value = true
            }
        }
    }

    fun startTour() {
        _activeDocId.value = null
        _showTour.value = true
    }

    fun completeOnboarding() {
        _showTour.value = false
        viewModelScope.launch {
            prefsStore.setOnboardingDone(true)
        }
    }

    fun openOptions() {
        _showOptions.value = true
    }

    fun dismissOptions() {
        _showOptions.value = false
    }

    fun openDocument(doc: PdfDocumentMeta) {
        _activeMode.value = doc.lastMode
        _activeDocId.value = doc.id
        viewModelScope.launch {
            repository.updateProgress(doc.id, doc.lastPage.coerceAtLeast(1), doc.lastMode, System.currentTimeMillis())
        }
    }

    fun closeDocument() {
        _activeDocId.value = null
    }

    fun setActiveMode(mode: ReadMode) {
        _activeMode.value = mode
    }

    fun clearError() {
        _errorMessage.value = null
    }

    fun cycleTheme() {
        val next = when (themeMode.value) {
            ThemeMode.DARK -> ThemeMode.LIGHT
            ThemeMode.LIGHT -> ThemeMode.PEACH
            ThemeMode.PEACH -> ThemeMode.DARK
        }
        setTheme(next)
    }

    fun setTheme(mode: ThemeMode) {
        viewModelScope.launch {
            prefsStore.setThemeMode(mode)
        }
    }

    fun updateLiquidPreferences(prefs: LiquidPreferences) {
        viewModelScope.launch {
            prefsStore.updateLiquidPreferences(prefs)
        }
    }

    fun togglePin(id: String) {
        val current = documents.value.firstOrNull { it.id == id } ?: return
        viewModelScope.launch {
            repository.setPinned(id, !current.pinned)
        }
    }

    fun updateProgress(docId: String, page: Int, mode: ReadMode) {
        viewModelScope.launch {
            repository.updateProgress(docId, page.coerceAtLeast(1), mode, System.currentTimeMillis())
        }
    }

    fun deleteDocument(id: String) {
        if (_activeDocId.value == id) {
            _activeDocId.value = null
        }
        viewModelScope.launch {
            repository.deleteById(id)
        }
    }

    fun importFromUri(uri: Uri, openImmediately: Boolean = true) {
        viewModelScope.launch {
            val app = getApplication<Application>()
            runCatching {
                val uriStr = uri.toString()
                val existing = repository.findByUri(uriStr)
                val now = System.currentTimeMillis()
                if (existing != null) {
                    val refreshed = existing.copy(lastOpenedAt = now)
                    repository.upsert(refreshed)
                    if (openImmediately) {
                        _activeMode.value = runCatching { ReadMode.valueOf(refreshed.lastMode) }
                            .getOrDefault(liquidPreferences.value.defaultMode)
                        _activeDocId.value = refreshed.id
                    }
                    return@runCatching
                }

                val docFile = DocumentFile.fromSingleUri(app, uri)
                val pageCount = runCatching { pdfEngine.getPageCount(uri) }.getOrDefault(0).coerceAtLeast(1)
                val defaultMode = prefsStore.liquidPreferences.first().defaultMode
                val fallbackName = app.getString(R.string.default_pdf_name)
                val fileName = docFile?.name?.takeIf { it.isNotBlank() } ?: fallbackName
                val newEntity = PdfDocumentEntity(
                    id = "doc-${UUID.randomUUID()}",
                    uriString = uriStr,
                    name = fileName,
                    sizeBytes = (docFile?.length() ?: 0L).coerceAtLeast(0L),
                    pageCount = pageCount,
                    downloadedAt = now,
                    lastOpenedAt = now,
                    pinned = false,
                    lastPage = 1,
                    lastMode = defaultMode.name,
                    folderName = extractFolderHint(docFile)
                )
                repository.upsert(newEntity)
                if (openImmediately) {
                    _activeMode.value = defaultMode
                    _activeDocId.value = newEntity.id
                }
            }.onFailure {
                _errorMessage.value = app.getString(R.string.import_error_message)
            }
        }
    }

    private fun extractFolderHint(docFile: DocumentFile?): String? {
        val rawPath = docFile?.uri?.lastPathSegment ?: return null
        val cleaned = rawPath.substringAfter(':', missingDelimiterValue = "")
        val parent = cleaned.substringBeforeLast('/', missingDelimiterValue = "")
        return parent.substringAfterLast('/').takeIf { it.isNotBlank() }
    }

    override fun onCleared() {
        pdfEngine.clearCache()
        super.onCleared()
    }
}
