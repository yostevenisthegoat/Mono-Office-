package com.example.monooffice.features.home

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.monooffice.core.database.BackupRecordEntity
import com.example.monooffice.core.database.MonoRepository
import com.example.monooffice.core.model.DocumentMetadata
import com.example.monooffice.core.model.FolderMetadata
import com.example.monooffice.core.model.MonoDocumentType
import com.example.monooffice.core.model.SortOrder
import com.example.monooffice.core.model.StorageOverview
import com.example.monooffice.core.preferences.MonoPreferencesManager
import com.example.monooffice.core.preferences.MonoUserPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class DashboardFilter(val label: String) {
    HOME("Home"),
    RECENT("Recent"),
    STARRED("Starred"),
    TRASH("Trash")
}

data class DashboardUiState(
    val activeDocs: List<DocumentMetadata> = emptyList(),
    val starredDocs: List<DocumentMetadata> = emptyList(),
    val trashedDocs: List<DocumentMetadata> = emptyList(),
    val folders: List<FolderMetadata> = emptyList(),
    val searchQuery: String = "",
    val sortOrder: SortOrder = SortOrder.MODIFIED_DESC,
    val selectedFolderId: String? = null,
    val typeFilter: MonoDocumentType? = null,
    val storageOverview: StorageOverview = StorageOverview(0, 0, 0, 0, 0),
    val backups: List<BackupRecordEntity> = emptyList(),
    val statusBanner: String? = null
)

class DashboardViewModel(
    private val repository: MonoRepository,
    val preferencesManager: MonoPreferencesManager
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val sortOrder = MutableStateFlow(SortOrder.MODIFIED_DESC)
    private val selectedFolderId = MutableStateFlow<String?>(null)
    private val typeFilter = MutableStateFlow<MonoDocumentType?>(null)
    private val storageOverview = MutableStateFlow(StorageOverview(0, 0, 0, 0, 0))
    private val statusBanner = MutableStateFlow<String?>(null)

    val preferences: StateFlow<MonoUserPreferences> = preferencesManager.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), MonoUserPreferences())

    private val docsTupleFlow = combine(
        repository.activeDocuments,
        repository.starredDocuments,
        repository.trashedDocuments,
        repository.folders,
        repository.backups
    ) { active, starred, trashed, folders, backups ->
        DocsTuple(active, starred, trashed, folders, backups)
    }

    private val filterTupleFlow = combine(
        searchQuery,
        sortOrder,
        selectedFolderId,
        typeFilter,
        storageOverview
    ) { q, sort, folderId, tFilter, storage ->
        FilterTuple(q, sort, folderId, tFilter, storage)
    }

    val uiState: StateFlow<DashboardUiState> = combine(
        docsTupleFlow,
        filterTupleFlow,
        statusBanner
    ) { docs, filters, banner ->
        val filteredActive = applyFilterAndSort(
            docs = docs.active,
            query = filters.query,
            sort = filters.sort,
            folderId = filters.folderId,
            typeFilter = filters.typeFilter
        )
        val filteredStarred = applyFilterAndSort(
            docs = docs.starred,
            query = filters.query,
            sort = filters.sort,
            folderId = null,
            typeFilter = filters.typeFilter
        )
        DashboardUiState(
            activeDocs = filteredActive,
            starredDocs = filteredStarred,
            trashedDocs = docs.trashed,
            folders = docs.folders,
            searchQuery = filters.query,
            sortOrder = filters.sort,
            selectedFolderId = filters.folderId,
            typeFilter = filters.typeFilter,
            storageOverview = filters.storage,
            backups = docs.backups,
            statusBanner = banner
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardUiState())

    init {
        refreshStorageOverview()
    }

    fun refreshStorageOverview() {
        viewModelScope.launch {
            storageOverview.value = repository.getStorageOverview()
        }
    }

    fun setSearchQuery(q: String) {
        searchQuery.value = q
    }

    fun setSortOrder(order: SortOrder) {
        sortOrder.value = order
    }

    fun setSelectedFolder(folderId: String?) {
        selectedFolderId.value = folderId
    }

    fun setTypeFilter(type: MonoDocumentType?) {
        typeFilter.value = type
    }

    fun clearBanner() {
        statusBanner.value = null
    }

    fun toggleGridView() {
        viewModelScope.launch {
            preferencesManager.setShowGridView(!preferences.value.showGridView)
        }
    }

    fun createNewDocument(
        type: MonoDocumentType,
        title: String,
        onCreated: (DocumentMetadata) -> Unit
    ) {
        viewModelScope.launch {
            val cleanTitle = title.trim().ifEmpty { "Untitled ${type.displayName.removePrefix("Mono ")}" }
            val created = repository.createDocument(
                type = type,
                title = cleanTitle,
                folderId = selectedFolderId.value,
                defaultPageSize = preferences.value.defaultPageSize
            )
            refreshStorageOverview()
            onCreated(created)
        }
    }

    fun toggleStar(doc: DocumentMetadata) {
        viewModelScope.launch {
            repository.setStarred(doc.id, !doc.isStarred)
        }
    }

    fun renameDocument(docId: String, newTitle: String) {
        viewModelScope.launch {
            repository.renameDocument(docId, newTitle)
            statusBanner.value = "Renamed to \"$newTitle\""
        }
    }

    fun duplicateDocument(docId: String) {
        viewModelScope.launch {
            val copy = repository.duplicateDocument(docId)
            refreshStorageOverview()
            statusBanner.value = if (copy != null) "Created \"${copy.title}\"" else "Could not duplicate file"
        }
    }

    fun moveToTrash(docId: String) {
        viewModelScope.launch {
            repository.moveToTrash(docId)
            statusBanner.value = "Moved to Trash"
        }
    }

    fun restoreFromTrash(docId: String) {
        viewModelScope.launch {
            repository.restoreFromTrash(docId)
            statusBanner.value = "Restored from Trash"
        }
    }

    fun deletePermanently(docId: String) {
        viewModelScope.launch {
            repository.deletePermanently(docId)
            refreshStorageOverview()
            statusBanner.value = "Deleted permanently"
        }
    }

    fun createFolder(name: String) {
        viewModelScope.launch {
            repository.createFolder(name)
            statusBanner.value = "Created folder \"$name\""
        }
    }

    fun deleteFolder(folderId: String) {
        viewModelScope.launch {
            if (selectedFolderId.value == folderId) selectedFolderId.value = null
            repository.deleteFolder(folderId)
        }
    }

    fun moveDocumentToFolder(docId: String, folderId: String?) {
        viewModelScope.launch {
            repository.moveDocumentToFolder(docId, folderId)
            statusBanner.value = "Document moved"
        }
    }

    fun importFile(context: Context, uri: Uri, onImported: (DocumentMetadata) -> Unit) {
        viewModelScope.launch {
            repository.importFromUri(context, uri)
                .onSuccess { meta ->
                    refreshStorageOverview()
                    statusBanner.value = "Imported \"${meta.title}\""
                    onImported(meta)
                }
                .onFailure { err ->
                    statusBanner.value = "Import failed: ${err.message ?: "Unsupported file"}"
                }
        }
    }

    fun createBackup(context: Context, destinationUri: Uri? = null) {
        viewModelScope.launch {
            repository.createLocalBackup(context, destinationUri)
                .onSuccess { rec ->
                    refreshStorageOverview()
                    statusBanner.value = "Backup saved: ${rec.documentCount} document(s)"
                }
                .onFailure { err ->
                    statusBanner.value = "Backup failed: ${err.message ?: "Unknown error"}"
                }
        }
    }

    fun restoreBackup(context: Context, uri: Uri) {
        viewModelScope.launch {
            repository.restoreBackupFromUri(context, uri)
                .onSuccess { count ->
                    refreshStorageOverview()
                    statusBanner.value = "Restored $count document(s) from backup"
                }
                .onFailure { err ->
                    statusBanner.value = "Restore failed: ${err.message ?: "Invalid backup"}"
                }
        }
    }

    private fun applyFilterAndSort(
        docs: List<DocumentMetadata>,
        query: String,
        sort: SortOrder,
        folderId: String?,
        typeFilter: MonoDocumentType?
    ): List<DocumentMetadata> {
        val q = query.trim().lowercase()
        val filtered = docs.filter { doc ->
            val matchesQuery = q.isEmpty() ||
                doc.title.lowercase().contains(q) ||
                doc.previewSnippet.lowercase().contains(q) ||
                doc.type.extension.lowercase().contains(q)
            val matchesFolder = folderId == null || doc.folderId == folderId
            val matchesType = typeFilter == null || doc.type == typeFilter
            matchesQuery && matchesFolder && matchesType
        }
        return when (sort) {
            SortOrder.MODIFIED_DESC -> filtered.sortedByDescending { it.updatedAt }
            SortOrder.NAME_ASC -> filtered.sortedBy { it.title.lowercase() }
            SortOrder.SIZE_DESC -> filtered.sortedByDescending { it.sizeBytes }
            SortOrder.TYPE_ASC -> filtered.sortedBy { it.type.displayName }
        }
    }

    private data class DocsTuple(
        val active: List<DocumentMetadata>,
        val starred: List<DocumentMetadata>,
        val trashed: List<DocumentMetadata>,
        val folders: List<FolderMetadata>,
        val backups: List<BackupRecordEntity>
    )

    private data class FilterTuple(
        val query: String,
        val sort: SortOrder,
        val folderId: String?,
        val typeFilter: MonoDocumentType?,
        val storage: StorageOverview
    )

    class Factory(
        private val repository: MonoRepository,
        private val preferencesManager: MonoPreferencesManager
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return DashboardViewModel(repository, preferencesManager) as T
        }
    }
}
