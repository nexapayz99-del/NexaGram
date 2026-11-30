package com.example.ui.screens.vault

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.VaultCategory
import com.example.data.local.VaultMessageEntity
import com.example.data.local.VaultSourceType
import com.example.data.repository.VaultRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class VaultUiState(
    val entries: List<VaultMessageEntity> = emptyList(),
    val totalCount: Int = 0,
    val evidenceFlagCount: Int = 0,
    val searchQuery: String = "",
    val selectedCategory: VaultCategory? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
class VaultViewModel(
    private val repository: VaultRepository,
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val selectedCategory = MutableStateFlow<VaultCategory?>(null)

    private val filteredEntriesFlow = combine(searchQuery, selectedCategory) { query, category ->
        query to category
    }.flatMapLatest { (query, category) ->
        repository.searchEntries(query = query, category = category)
    }

    val uiState: StateFlow<VaultUiState> = combine(
        filteredEntriesFlow,
        repository.allEntries,
        searchQuery,
        selectedCategory,
    ) { filtered, all, query, category ->
        val scamCount = all.count {
            val cat = it.categoryEnum()
            cat == VaultCategory.SCAM_EVIDENCE || cat == VaultCategory.IMPERSONATION
        }
        VaultUiState(
            entries = filtered,
            totalCount = all.size,
            evidenceFlagCount = scamCount,
            searchQuery = query,
            selectedCategory = category,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = VaultUiState(),
    )

    fun updateSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun selectCategory(category: VaultCategory?) {
        selectedCategory.value = category
    }

    fun archiveMessage(
        senderName: String,
        senderHandle: String,
        senderTelegramId: String,
        chatTitle: String,
        messageBody: String,
        category: VaultCategory,
        sourceType: VaultSourceType,
        evidenceNotes: String,
    ) {
        if (senderName.isBlank() || messageBody.isBlank()) return
        viewModelScope.launch {
            repository.archiveMessage(
                senderName = senderName,
                senderHandle = senderHandle,
                senderTelegramId = senderTelegramId,
                chatTitle = chatTitle,
                messageBody = messageBody,
                category = category,
                sourceType = sourceType,
                evidenceNotes = evidenceNotes,
            )
        }
    }

    fun updateEntry(entry: VaultMessageEntity, category: VaultCategory, notes: String) {
        viewModelScope.launch {
            repository.updateCategoryAndNotes(entry, category, notes)
        }
    }

    fun deleteEntry(id: Long) {
        viewModelScope.launch {
            repository.deleteEntry(id)
        }
    }

    companion object {
        fun factory(repository: VaultRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    VaultViewModel(repository) as T
            }
    }
}
