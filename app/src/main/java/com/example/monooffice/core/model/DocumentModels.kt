package com.example.monooffice.core.model

import com.squareup.moshi.JsonClass

enum class MonoDocumentType(
    val extension: String,
    val mimeType: String,
    val displayName: String,
    val shortBadge: String
) {
    WRITER(
        extension = "modoc",
        mimeType = "application/vnd.monooffice.doc",
        displayName = "Mono Writer",
        shortBadge = "DOC"
    ),
    SHEETS(
        extension = "mosheet",
        mimeType = "application/vnd.monooffice.sheet",
        displayName = "Mono Sheets",
        shortBadge = "SHEET"
    ),
    SLIDES(
        extension = "moslide",
        mimeType = "application/vnd.monooffice.slide",
        displayName = "Mono Slides",
        shortBadge = "SLIDE"
    ),
    NOTEBOOK(
        extension = "monote",
        mimeType = "application/vnd.monooffice.note",
        displayName = "Mono Notebook",
        shortBadge = "NOTE"
    );

    companion object {
        fun fromExtension(ext: String): MonoDocumentType? =
            entries.firstOrNull { it.extension.equals(ext.trimStart('.'), ignoreCase = true) }
    }
}

@JsonClass(generateAdapter = true)
data class PackageManifest(
    val formatVersion: String = "1.0",
    val documentId: String,
    val docType: String,
    val title: String,
    val createdAt: Long,
    val updatedAt: Long,
    val contentSha256: String,
    val appVersion: String = "1.0.0"
)

data class DocumentMetadata(
    val id: String,
    val title: String,
    val type: MonoDocumentType,
    val folderId: String? = null,
    val filePath: String,
    val sizeBytes: Long,
    val createdAt: Long,
    val updatedAt: Long,
    val isStarred: Boolean = false,
    val isTrashed: Boolean = false,
    val trashedAt: Long? = null,
    val previewSnippet: String = "",
    val wordCount: Int = 0,
    val isReadOnly: Boolean = false,
    val checksumSha256: String = ""
)

data class FolderMetadata(
    val id: String,
    val name: String,
    val parentId: String? = null,
    val createdAt: Long
)

data class VersionRecord(
    val id: String,
    val documentId: String,
    val label: String,
    val createdAt: Long,
    val snapshotPath: String,
    val sizeBytes: Long
)

data class StorageOverview(
    val documentsBytes: Long,
    val versionsBytes: Long,
    val recoveryBytes: Long,
    val backupsBytes: Long,
    val documentCount: Int
) {
    val totalBytes: Long
        get() = documentsBytes + versionsBytes + recoveryBytes + backupsBytes
}

enum class SortOrder(val label: String) {
    MODIFIED_DESC("Last modified"),
    NAME_ASC("Name (A-Z)"),
    SIZE_DESC("Size (largest)"),
    TYPE_ASC("File type")
}
