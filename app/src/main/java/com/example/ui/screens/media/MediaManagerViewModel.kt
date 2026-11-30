package com.example.ui.screens.media

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.media.LocalMediaRecord
import com.example.data.media.MediaHelper
import com.example.data.repository.LocalStorageInspector
import com.example.data.repository.LocalStorageSnapshot
import com.example.data.telegram.TdLibEngine
import com.example.data.telegram.TelegramFileTransfer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class MediaManagerUiState(
    val activeTransfers: List<TelegramFileTransfer> = emptyList(),
    val localFiles: List<LocalMediaRecord> = emptyList(),
    val selectedCategory: String = "All",
    val searchQuery: String = "",
    val storage: LocalStorageSnapshot = LocalStorageSnapshot(),
    val isScanning: Boolean = false,
) {
    val visibleFiles: List<LocalMediaRecord>
        get() {
            val byCat = if (selectedCategory == "All") {
                localFiles
            } else {
                localFiles.filter { it.category == selectedCategory }
            }
            val q = searchQuery.trim()
            return if (q.isBlank()) byCat else byCat.filter { it.name.contains(q, ignoreCase = true) }
        }
}

class MediaManagerViewModel(
    private val appContext: Context,
    private val tdLibEngine: TdLibEngine,
    private val storageInspector: LocalStorageInspector,
) : ViewModel() {

    private val localFiles = MutableStateFlow<List<LocalMediaRecord>>(emptyList())
    private val selectedCategory = MutableStateFlow("All")
    private val searchQuery = MutableStateFlow("")
    private val storage = MutableStateFlow(LocalStorageSnapshot())
    private val isScanning = MutableStateFlow(false)

    val uiState: StateFlow<MediaManagerUiState> = combine(
        tdLibEngine.trackedFiles,
        localFiles,
        selectedCategory,
        searchQuery,
        storage,
        isScanning,
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val transfersMap = values[0] as Map<Int, TelegramFileTransfer>
        @Suppress("UNCHECKED_CAST")
        val files = values[1] as List<LocalMediaRecord>
        MediaManagerUiState(
            activeTransfers = transfersMap.values.sortedByDescending { it.isDownloadingActive },
            localFiles = files,
            selectedCategory = values[2] as String,
            searchQuery = values[3] as String,
            storage = values[4] as LocalStorageSnapshot,
            isScanning = values[5] as Boolean,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MediaManagerUiState(isScanning = true),
    )

    init {
        refreshAll()
    }

    fun refreshAll() {
        viewModelScope.launch {
            isScanning.value = true
            localFiles.value = MediaHelper.scanPermittedLocalMedia(appContext)
            storage.value = storageInspector.inspect()
            isScanning.value = false
        }
    }

    fun selectCategory(category: String) {
        selectedCategory.value = category
    }

    fun updateSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun cancelTransfer(fileId: Int) {
        viewModelScope.launch {
            tdLibEngine.cancelFileDownload(fileId)
        }
    }

    fun resumeTransfer(transfer: TelegramFileTransfer, onFeedback: (String) -> Unit) {
        viewModelScope.launch {
            when (
                val res = tdLibEngine.downloadMediaFile(
                    fileId = transfer.fileId,
                    label = transfer.label,
                    mediaKind = transfer.mediaKind,
                    chatId = null,
                    messageId = null,
                )
            ) {
                is com.example.data.telegram.TelegramActionResult.Success ->
                    onFeedback("Resuming ${transfer.label}…")
                is com.example.data.telegram.TelegramActionResult.Failure ->
                    onFeedback(res.friendlyMessage)
            }
        }
    }

    fun exportLocalFileToUri(
        localPath: String,
        destinationUri: android.net.Uri,
        onDone: (Boolean) -> Unit,
    ) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val ok = runCatching {
                val src = java.io.File(localPath)
                if (!src.exists() || !src.isFile) return@runCatching false
                appContext.contentResolver.openOutputStream(destinationUri)?.use { out ->
                    src.inputStream().use { input -> input.copyTo(out) }
                } != null
            }.getOrDefault(false)
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                onDone(ok)
            }
        }
    }

    fun deleteLocalFile(path: String, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            val deleted = MediaHelper.deleteLocalMediaFile(appContext, path)
            refreshAll()
            onDone(deleted)
        }
    }

    fun clearCache(onDone: () -> Unit) {
        viewModelScope.launch {
            storage.value = storageInspector.clearCache()
            localFiles.value = MediaHelper.scanPermittedLocalMedia(appContext)
            onDone()
        }
    }

    companion object {
        fun factory(
            appContext: Context,
            tdLibEngine: TdLibEngine,
            storageInspector: LocalStorageInspector,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                MediaManagerViewModel(appContext, tdLibEngine, storageInspector) as T
        }
    }
}
