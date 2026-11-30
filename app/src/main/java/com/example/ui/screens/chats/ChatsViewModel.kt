package com.example.ui.screens.chats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.ChatFolderEntity
import com.example.data.repository.ChatFolderRepository
import com.example.data.repository.VaultRepository
import com.example.data.telegram.TdLibGateway
import com.example.data.telegram.TdLibReadinessSnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ChatsUiState(
    val folders: List<ChatFolderEntity> = emptyList(),
    val selectedFolderId: Long? = null,
    val searchQuery: String = "",
    val isSearchActive: Boolean = false,
    val vaultCount: Int = 0,
    val tdLibReadiness: TdLibReadinessSnapshot,
) {
    val activeFolder: ChatFolderEntity?
        get() = folders.firstOrNull { it.id == selectedFolderId } ?: folders.firstOrNull()

    val filteredFolders: List<ChatFolderEntity>
        get() = if (searchQuery.isBlank()) {
            folders
        } else {
            folders.filter { it.name.contains(searchQuery.trim(), ignoreCase = true) }
        }
}

class ChatsViewModel(
    private val chatFolderRepository: ChatFolderRepository,
    vaultRepository: VaultRepository,
    private val tdLibGateway: TdLibGateway,
) : ViewModel() {

    private val selectedFolderId = MutableStateFlow<Long?>(null)
    private val searchQuery = MutableStateFlow("")
    private val isSearchActive = MutableStateFlow(false)

    val uiState: StateFlow<ChatsUiState> = combine(
        chatFolderRepository.folders,
        selectedFolderId,
        searchQuery,
        isSearchActive,
        vaultRepository.totalCount,
        tdLibGateway.readiness,
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val folders = values[0] as List<ChatFolderEntity>
        val selectedId = values[1] as Long?
        val query = values[2] as String
        val searchOpen = values[3] as Boolean
        val vaultTotal = values[4] as Int
        val readiness = values[5] as TdLibReadinessSnapshot

        ChatsUiState(
            folders = folders,
            selectedFolderId = selectedId ?: folders.firstOrNull()?.id,
            searchQuery = query,
            isSearchActive = searchOpen,
            vaultCount = vaultTotal,
            tdLibReadiness = readiness,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ChatsUiState(tdLibReadiness = tdLibGateway.readiness.value),
    )

    init {
        viewModelScope.launch {
            chatFolderRepository.ensureDefaultFolders()
        }
    }

    fun selectFolder(folderId: Long) {
        selectedFolderId.value = folderId
    }

    fun toggleSearch(active: Boolean) {
        isSearchActive.value = active
        if (!active) searchQuery.value = ""
    }

    fun updateSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun createFolder(name: String, includeMuted: Boolean) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val newId = chatFolderRepository.createCustomFolder(name, includeMuted)
            selectedFolderId.value = newId
        }
    }

    fun deleteCustomFolder(folderId: Long) {
        viewModelScope.launch {
            chatFolderRepository.deleteCustomFolder(folderId)
            if (selectedFolderId.value == folderId) {
                selectedFolderId.value = null
            }
        }
    }

    fun refreshDiagnostics() {
        tdLibGateway.refreshDiagnostics()
    }

    companion object {
        fun factory(
            chatFolderRepository: ChatFolderRepository,
            vaultRepository: VaultRepository,
            tdLibGateway: TdLibGateway,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                ChatsViewModel(chatFolderRepository, vaultRepository, tdLibGateway) as T
        }
    }
}
