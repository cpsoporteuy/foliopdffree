package com.example.ui

import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

class FolioViewModel(application: Application) : AndroidViewModel(application) {
    private val db = FolioDatabase.getInstance(application)
    private val repository = DocumentRepository(db.documentDao())
    private val prefsStore = PreferencesStore(application)
    val pdfEngine = PdfEngine(application)

    private val localPdfsDir: File
        get() = File(getApplication<Application>().filesDir, "folios").apply { mkdirs() }

    private val tempPdfsDir: File
        get() = File(getApplication<Application>().cacheDir, "temp_folios").apply { mkdirs() }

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

    private val _transientDoc = MutableStateFlow<PdfDocumentMeta?>(null)
    val transientDoc: StateFlow<PdfDocumentMeta?> = _transientDoc.asStateFlow()

    private val _activeMode = MutableStateFlow(ReadMode.LIQUID)
    val activeMode: StateFlow<ReadMode> = _activeMode.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _missingDocument = MutableStateFlow<PdfDocumentMeta?>(null)
    val missingDocument: StateFlow<PdfDocumentMeta?> = _missingDocument.asStateFlow()

    private val _recentlySavedDocId = MutableStateFlow<String?>(null)
    val recentlySavedDocId: StateFlow<String?> = _recentlySavedDocId.asStateFlow()

    private val _folderTargetDoc = MutableStateFlow<PdfDocumentMeta?>(null)
    val folderTargetDoc: StateFlow<PdfDocumentMeta?> = _folderTargetDoc.asStateFlow()

    private var pendingRelocateDocId: String? = null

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
        closeDocument()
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

    fun dismissMissingDocument() {
        _missingDocument.value = null
        pendingRelocateDocId = null
    }

    fun prepareRelocateDocument(doc: PdfDocumentMeta) {
        pendingRelocateDocId = doc.id
        _missingDocument.value = null
    }

    fun openFolderForDocument(doc: PdfDocumentMeta) {
        viewModelScope.launch {
            val app = getApplication<Application>()
            val resolvedUri = withContext(Dispatchers.IO) {
                ensureAccessibleLocalUri(app, doc)
            }
            if (resolvedUri == null) {
                _missingDocument.value = doc
                return@launch
            }
            val refreshed = documents.value.firstOrNull { it.id == doc.id } ?: doc.copy(uriString = resolvedUri.toString())
            _folderTargetDoc.value = refreshed
        }
    }

    fun dismissFolderSheet() {
        _folderTargetDoc.value = null
    }

    fun showMessage(message: String) {
        _snackbarMessage.value = message
    }

    fun openDocument(doc: PdfDocumentMeta) {
        viewModelScope.launch {
            val app = getApplication<Application>()
            val resolvedUri = withContext(Dispatchers.IO) {
                ensureAccessibleLocalUri(app, doc)
            }

            if (resolvedUri == null) {
                _missingDocument.value = doc
                return@launch
            }

            clearTransientFile()
            _recentlySavedDocId.value = null
            _activeMode.value = doc.lastMode
            _activeDocId.value = doc.id
            repository.updateProgress(
                doc.id,
                doc.lastPage.coerceAtLeast(1),
                doc.lastMode,
                System.currentTimeMillis()
            )
        }
    }

    fun closeDocument() {
        _activeDocId.value = null
        clearTransientFile()
    }

    fun setActiveMode(mode: ReadMode) {
        _activeMode.value = mode
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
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

    fun toggleProcessed(id: String) {
        val current = documents.value.firstOrNull { it.id == id } ?: return
        viewModelScope.launch {
            repository.setProcessed(id, !current.processed)
        }
    }

    fun moveDocumentUp(id: String) {
        val current = documents.value
        val index = current.indexOfFirst { it.id == id }
        if (index <= 0) return
        val reordered = current.toMutableList().apply {
            val item = removeAt(index)
            add(index - 1, item)
        }
        persistDocumentOrder(reordered.map { it.id })
    }

    fun moveDocumentDown(id: String) {
        val current = documents.value
        val index = current.indexOfFirst { it.id == id }
        if (index < 0 || index >= current.lastIndex) return
        val reordered = current.toMutableList().apply {
            val item = removeAt(index)
            add(index + 1, item)
        }
        persistDocumentOrder(reordered.map { it.id })
    }

    fun moveDocumentToTop(id: String) {
        val current = documents.value
        val index = current.indexOfFirst { it.id == id }
        if (index <= 0) return
        val reordered = current.toMutableList().apply {
            val item = removeAt(index)
            add(0, item)
        }
        persistDocumentOrder(reordered.map { it.id })
    }

    fun persistDocumentOrder(orderedIds: List<String>) {
        if (orderedIds.isEmpty()) return
        viewModelScope.launch {
            repository.updateSortOrders(orderedIds)
        }
    }

    fun updateProgress(docId: String, page: Int, mode: ReadMode) {
        val transient = _transientDoc.value
        if (transient != null && transient.id == docId) {
            _transientDoc.value = transient.copy(
                lastPage = page.coerceAtLeast(1),
                lastMode = mode,
                lastOpenedAt = System.currentTimeMillis()
            )
            return
        }
        viewModelScope.launch {
            repository.updateProgress(docId, page.coerceAtLeast(1), mode, System.currentTimeMillis())
        }
    }

    fun saveTransientDocument() {
        val transient = _transientDoc.value ?: return
        val app = getApplication<Application>()
        viewModelScope.launch {
            runCatching {
                val sourceUri = Uri.parse(transient.uriString)
                val destFile = makeReadableDestinationFile(transient.name, transient.id)
                val durableFile = withContext(Dispatchers.IO) {
                    copyUriToFile(app, sourceUri, destFile)
                } ?: error("Cannot persist transient PDF")

                val localUri = Uri.fromFile(durableFile)
                val now = System.currentTimeMillis()
                val topOrder = repository.getNextTopSortOrder()
                val entity = PdfDocumentEntity(
                    id = transient.id,
                    uriString = localUri.toString(),
                    name = transient.name,
                    sizeBytes = durableFile.length().coerceAtLeast(transient.sizeBytes),
                    pageCount = transient.pageCount,
                    downloadedAt = now,
                    lastOpenedAt = now,
                    pinned = false,
                    lastPage = transient.lastPage.coerceAtLeast(1),
                    lastMode = _activeMode.value.name,
                    folderName = durableFile.parentFile?.name ?: "folios",
                    processed = false,
                    sortOrder = topOrder
                )
                repository.upsert(entity)
                _recentlySavedDocId.value = entity.id
                _activeDocId.value = null
                clearTransientFile()
                _snackbarMessage.value = app.getString(R.string.saved_to_list_message)
                delay(1500)
                if (_recentlySavedDocId.value == entity.id) {
                    _recentlySavedDocId.value = null
                }
            }.onFailure {
                _snackbarMessage.value = app.getString(R.string.import_error_message)
            }
        }
    }

    fun deleteDocument(id: String) {
        if (_activeDocId.value == id) {
            _activeDocId.value = null
        }
        if (_missingDocument.value?.id == id) {
            _missingDocument.value = null
        }
        if (_folderTargetDoc.value?.id == id) {
            _folderTargetDoc.value = null
        }
        val targetDoc = documents.value.firstOrNull { it.id == id }
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                deleteLocalCopyIfOwned(targetDoc?.uriString, id)
            }
            repository.deleteById(id)
        }
    }

    fun importFromUri(uri: Uri, openImmediately: Boolean = true) {
        viewModelScope.launch {
            val app = getApplication<Application>()
            val relocateId = pendingRelocateDocId
            pendingRelocateDocId = null

            runCatching {
                val now = System.currentTimeMillis()
                val rawUriStr = uri.toString()

                if (relocateId != null) {
                    val existingRelocate = documents.value.firstOrNull { it.id == relocateId }
                    val docFile = DocumentFile.fromSingleUri(app, uri)
                    val fallbackName = app.getString(R.string.default_pdf_name)
                    val fileName = resolveDisplayName(app, uri, docFile) ?: fallbackName
                    val destFile = makeReadableDestinationFile(fileName, relocateId)
                    val durableFile = withContext(Dispatchers.IO) {
                        copyUriToFile(app, uri, destFile)
                    } ?: error("Cannot read source PDF")

                    val localUri = Uri.fromFile(durableFile)
                    val copiedSize = durableFile.length().coerceAtLeast(0L)
                    val pageCount = runCatching { pdfEngine.getPageCount(localUri) }.getOrDefault(0).coerceAtLeast(1)
                    val defaultMode = prefsStore.liquidPreferences.first().defaultMode

                    val updated = PdfDocumentEntity(
                        id = relocateId,
                        uriString = localUri.toString(),
                        name = fileName,
                        sizeBytes = copiedSize,
                        pageCount = pageCount,
                        downloadedAt = existingRelocate?.downloadedAt ?: now,
                        lastOpenedAt = now,
                        pinned = existingRelocate?.pinned ?: false,
                        lastPage = existingRelocate?.lastPage ?: 1,
                        lastMode = existingRelocate?.lastMode?.name ?: defaultMode.name,
                        folderName = durableFile.parentFile?.name ?: "folios",
                        processed = existingRelocate?.processed ?: false,
                        sortOrder = existingRelocate?.sortOrder ?: repository.getNextTopSortOrder()
                    )
                    repository.upsert(updated)
                    clearTransientFile()
                    if (openImmediately) {
                        _activeMode.value = existingRelocate?.lastMode ?: defaultMode
                        _activeDocId.value = updated.id
                    }
                    return@runCatching
                }

                val existingByUri = repository.findByUri(rawUriStr)
                if (existingByUri != null) {
                    val refreshed = existingByUri.copy(lastOpenedAt = now)
                    repository.upsert(refreshed)
                    clearTransientFile()
                    if (openImmediately) {
                        _activeMode.value = runCatching { ReadMode.valueOf(refreshed.lastMode) }
                            .getOrDefault(liquidPreferences.value.defaultMode)
                        _activeDocId.value = refreshed.id
                    }
                    return@runCatching
                }

                val docFile = DocumentFile.fromSingleUri(app, uri)
                val fallbackName = app.getString(R.string.default_pdf_name)
                val fileName = resolveDisplayName(app, uri, docFile) ?: fallbackName
                val folderHint = extractFolderHint(docFile)

                val tempId = "doc-${UUID.randomUUID()}"
                val tempFile = withContext(Dispatchers.IO) {
                    copyUriToFile(app, uri, File(tempPdfsDir, "$tempId.pdf"))
                } ?: error("Cannot read source PDF")

                val tempUri = Uri.fromFile(tempFile)
                val copiedSize = tempFile.length().coerceAtLeast(0L)
                val pageCount = runCatching { pdfEngine.getPageCount(tempUri) }.getOrDefault(0).coerceAtLeast(1)

                if (copiedSize > 0L) {
                    val duplicate = documents.value.firstOrNull {
                        it.name == fileName &&
                            it.sizeBytes == copiedSize &&
                            isUriReadable(app, Uri.parse(it.uriString))
                    }
                    if (duplicate != null) {
                        withContext(Dispatchers.IO) { tempFile.delete() }
                        val updated = PdfDocumentEntity(
                            id = duplicate.id,
                            uriString = duplicate.uriString,
                            name = duplicate.name,
                            sizeBytes = duplicate.sizeBytes,
                            pageCount = pageCount,
                            downloadedAt = duplicate.downloadedAt,
                            lastOpenedAt = now,
                            pinned = duplicate.pinned,
                            lastPage = duplicate.lastPage,
                            lastMode = duplicate.lastMode.name,
                            folderName = duplicate.folderName ?: folderHint,
                            processed = duplicate.processed,
                            sortOrder = duplicate.sortOrder
                        )
                        repository.upsert(updated)
                        clearTransientFile()
                        if (openImmediately) {
                            _activeMode.value = duplicate.lastMode
                            _activeDocId.value = duplicate.id
                        }
                        return@runCatching
                    }
                }

                val defaultMode = prefsStore.liquidPreferences.first().defaultMode
                clearTransientFile()
                val transient = PdfDocumentMeta(
                    id = tempId,
                    uriString = tempUri.toString(),
                    name = fileName,
                    sizeBytes = copiedSize,
                    pageCount = pageCount,
                    downloadedAt = now,
                    lastOpenedAt = now,
                    pinned = false,
                    lastPage = 1,
                    lastMode = defaultMode,
                    folderName = folderHint
                )
                _transientDoc.value = transient
                if (openImmediately) {
                    _activeMode.value = defaultMode
                    _activeDocId.value = transient.id
                }
            }.onFailure {
                _snackbarMessage.value = app.getString(R.string.import_error_message)
            }
        }
    }

    private fun makeReadableDestinationFile(displayName: String, docId: String): File {
        val base = displayName
            .removeSuffix(".pdf")
            .removeSuffix(".PDF")
            .replace(Regex("[\\\\/:*?\"<>|]"), "_")
            .trim()
            .ifEmpty { docId }
            .take(80)
        var candidate = File(localPdfsDir, "$base.pdf")
        var suffix = 2
        while (candidate.exists()) {
            candidate = File(localPdfsDir, "${base}_$suffix.pdf")
            suffix++
        }
        return candidate
    }

    private fun clearTransientFile() {
        val current = _transientDoc.value
        _transientDoc.value = null
        if (current != null) {
            val uri = Uri.parse(current.uriString)
            if (uri.scheme == "file" && uri.path != null) {
                val file = File(uri.path!!)
                if (file.parentFile?.absolutePath == tempPdfsDir.absolutePath) {
                    file.delete()
                }
            }
        }
    }

    private suspend fun ensureAccessibleLocalUri(
        app: Application,
        doc: PdfDocumentMeta
    ): Uri? {
        val currentUri = Uri.parse(doc.uriString)

        if (currentUri.scheme == "file") {
            val file = currentUri.path?.let { File(it) }
            if (file != null && file.exists() && file.canRead() && file.length() > 0L) {
                return currentUri
            }
        }

        if (isUriReadable(app, currentUri)) {
            val destFile = makeReadableDestinationFile(doc.name, doc.id)
            val migratedFile = copyUriToFile(app, currentUri, destFile)
            if (migratedFile != null && migratedFile.length() > 0L) {
                val localUri = Uri.fromFile(migratedFile)
                repository.upsert(
                    PdfDocumentEntity(
                        id = doc.id,
                        uriString = localUri.toString(),
                        name = doc.name,
                        sizeBytes = migratedFile.length(),
                        pageCount = doc.pageCount,
                        downloadedAt = doc.downloadedAt,
                        lastOpenedAt = System.currentTimeMillis(),
                        pinned = doc.pinned,
                        lastPage = doc.lastPage,
                        lastMode = doc.lastMode.name,
                        folderName = migratedFile.parentFile?.name ?: "folios",
                        processed = doc.processed,
                        sortOrder = doc.sortOrder
                    )
                )
                return localUri
            }
            return currentUri
        }

        val fallbackFile = File(localPdfsDir, "${doc.id}.pdf")
        if (fallbackFile.exists() && fallbackFile.canRead() && fallbackFile.length() > 0L) {
            val localUri = Uri.fromFile(fallbackFile)
            repository.upsert(
                PdfDocumentEntity(
                    id = doc.id,
                    uriString = localUri.toString(),
                    name = doc.name,
                    sizeBytes = fallbackFile.length(),
                    pageCount = doc.pageCount,
                    downloadedAt = doc.downloadedAt,
                    lastOpenedAt = System.currentTimeMillis(),
                    pinned = doc.pinned,
                    lastPage = doc.lastPage,
                    lastMode = doc.lastMode.name,
                    folderName = fallbackFile.parentFile?.name ?: "folios",
                    processed = doc.processed,
                    sortOrder = doc.sortOrder
                )
            )
            return localUri
        }

        return null
    }

    private fun isUriReadable(app: Application, uri: Uri): Boolean =
        runCatching {
            if (uri.scheme == "file") {
                val path = uri.path ?: return false
                val file = File(path)
                file.exists() && file.canRead() && file.length() > 0L
            } else {
                app.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                    pfd.statSize != 0L
                } ?: false
            }
        }.getOrDefault(false)

    private fun copyUriToFile(app: Application, uri: Uri, destFile: File): File? {
        destFile.parentFile?.mkdirs()
        val tmpFile = File(destFile.parentFile, "${destFile.name}.tmp")
        return runCatching {
            app.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(tmpFile).use { output ->
                    val copied = input.copyTo(output)
                    output.flush()
                    if (copied <= 0L) error("Empty stream")
                }
            } ?: return null

            if (destFile.exists()) destFile.delete()
            if (!tmpFile.renameTo(destFile)) {
                tmpFile.copyTo(destFile, overwrite = true)
                tmpFile.delete()
            }
            if (destFile.exists() && destFile.length() > 0L) destFile else null
        }.onFailure {
            tmpFile.delete()
        }.getOrNull()
    }

    private fun deleteLocalCopyIfOwned(uriString: String?, docId: String) {
        if (uriString != null) {
            val uri = Uri.parse(uriString)
            if (uri.scheme == "file" && uri.path != null) {
                val file = File(uri.path!!)
                if (file.parentFile?.absolutePath == localPdfsDir.absolutePath) {
                    file.delete()
                }
            }
        }
        File(localPdfsDir, "$docId.pdf").delete()
    }

    private fun resolveDisplayName(
        app: Application,
        uri: Uri,
        docFile: DocumentFile?
    ): String? {
        val queried = runCatching {
            app.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else null
            }
        }.getOrNull()

        return queried?.takeIf { it.isNotBlank() }
            ?: docFile?.name?.takeIf { it.isNotBlank() }
            ?: uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
    }

    private fun extractFolderHint(docFile: DocumentFile?): String? {
        val rawPath = docFile?.uri?.lastPathSegment ?: return null
        val cleaned = rawPath.substringAfter(':', missingDelimiterValue = "")
        val parent = cleaned.substringBeforeLast('/', missingDelimiterValue = "")
        return parent.substringAfterLast('/').takeIf { it.isNotBlank() }
    }

    override fun onCleared() {
        clearTransientFile()
        pdfEngine.clearCache()
        super.onCleared()
    }
}
