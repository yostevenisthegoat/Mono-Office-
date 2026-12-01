package com.example.monooffice.core.database

import android.net.Uri
import com.example.monooffice.core.model.DocumentMetadata
import com.example.monooffice.core.model.FolderMetadata
import com.example.monooffice.core.model.MonoDocumentType
import com.example.monooffice.core.model.StorageOverview
import com.example.monooffice.core.model.VersionRecord
import com.example.monooffice.core.storage.BackupDocumentRecord
import com.example.monooffice.core.storage.LocalStorageManager
import com.example.monooffice.engines.monodoc.DocBlock
import com.example.monooffice.engines.monodoc.MonoDocDocument
import com.example.monooffice.engines.monodoc.MonoDocEngine
import com.example.monooffice.engines.monodoc.PageSettings
import com.example.monooffice.engines.monodoc.PageSizePreset
import com.example.monooffice.engines.mononote.MonoNotePage
import com.example.monooffice.engines.mononote.MonoNoteSection
import com.example.monooffice.engines.mononote.MonoNotebook
import com.example.monooffice.engines.monosheet.FormulaEngine
import com.example.monooffice.engines.monosheet.MonoWorkbook
import com.example.monooffice.engines.monoslide.MonoPresentation
import com.example.monooffice.engines.monoslide.MonoSlide
import com.example.monooffice.engines.monoslide.SlideLayoutPreset
import com.example.monooffice.engines.monoslide.defaultElementsForLayout
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

class MonoRepository(
    private val db: MonoDatabase,
    val storage: LocalStorageManager,
    val docEngine: MonoDocEngine = MonoDocEngine(),
    val formulaEngine: FormulaEngine = FormulaEngine()
) {
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    private val slideAdapter = moshi.adapter(MonoPresentation::class.java)
    private val noteAdapter = moshi.adapter(MonoNotebook::class.java)

    val activeDocuments: Flow<List<DocumentMetadata>> =
        db.documentDao().observeActiveDocuments().map { list -> list.mapNotNull { it.toModel() } }

    val starredDocuments: Flow<List<DocumentMetadata>> =
        db.documentDao().observeStarredDocuments().map { list -> list.mapNotNull { it.toModel() } }

    val trashedDocuments: Flow<List<DocumentMetadata>> =
        db.documentDao().observeTrashedDocuments().map { list -> list.mapNotNull { it.toModel() } }

    val folders: Flow<List<FolderMetadata>> =
        db.folderDao().observeFolders().map { list ->
            list.map { FolderMetadata(it.id, it.name, it.parentId, it.createdAt) }
        }

    val tasks: Flow<List<TaskEntity>> = db.taskDao().observeTasks()
    val backups: Flow<List<BackupRecordEntity>> = db.backupDao().observeBackups()

    fun searchDocuments(query: String): Flow<List<DocumentMetadata>> =
        db.documentDao().searchDocuments(query).map { list -> list.mapNotNull { it.toModel() } }

    fun observeVersions(docId: String): Flow<List<VersionRecord>> =
        db.versionDao().observeVersions(docId).map { list ->
            list.map { VersionRecord(it.id, it.documentId, it.label, it.createdAt, it.snapshotPath, it.sizeBytes) }
        }

    suspend fun createDocument(
        type: MonoDocumentType,
        title: String,
        folderId: String? = null,
        defaultPageSize: PageSizePreset = PageSizePreset.A4
    ): DocumentMetadata = withContext(Dispatchers.IO) {
        val id = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        val (json, snippet, words) = when (type) {
            MonoDocumentType.WRITER -> {
                val doc = MonoDocDocument(
                    id = id,
                    title = title,
                    pageSettings = PageSettings(size = defaultPageSize),
                    blocks = listOf(DocBlock(text = ""))
                )
                Triple(docEngine.toJson(doc), "Blank document", 0)
            }
            MonoDocumentType.SHEETS -> {
                val wb = MonoWorkbook(id = id, title = title)
                Triple(formulaEngine.toJson(wb), "Sheet1 • 0 formulas", 0)
            }
            MonoDocumentType.SLIDES -> {
                val deck = MonoPresentation(id = id, title = title)
                Triple(slideAdapter.toJson(deck), "1 slide", 0)
            }
            MonoDocumentType.NOTEBOOK -> {
                val nb = MonoNotebook(id = id, title = title)
                Triple(noteAdapter.toJson(nb), "General • 1 page", 0)
            }
        }
        val file = storage.documentFile(id, type)
        val (size, sha) = storage.writePackage(file, id, type, title, now, now, json)
        val entity = DocumentEntity(
            id = id,
            title = title,
            docType = type.name,
            folderId = folderId,
            filePath = file.absolutePath,
            sizeBytes = size,
            createdAt = now,
            updatedAt = now,
            previewSnippet = snippet,
            wordCount = words,
            checksumSha256 = sha
        )
        db.documentDao().upsert(entity)
        entity.toModel()!!
    }

    suspend fun getMetadata(id: String): DocumentMetadata? = withContext(Dispatchers.IO) {
        db.documentDao().getById(id)?.toModel()
    }

    suspend fun loadWriterDocument(id: String): Pair<MonoDocDocument, Boolean>? = withContext(Dispatchers.IO) {
        val meta = db.documentDao().getById(id) ?: return@withContext null
        val rec = storage.readRecoverySnapshot(id, MonoDocumentType.WRITER)
        if (rec != null) {
            val doc = docEngine.fromJson(rec.contentJson)
            if (doc != null) return@withContext doc to true
        }
        val loaded = storage.readPackage(File(meta.filePath)) ?: return@withContext null
        val doc = docEngine.fromJson(loaded.contentJson) ?: return@withContext null
        doc to false
    }

    suspend fun saveWriterDocument(
        doc: MonoDocDocument,
        createVersionLabel: String? = null
    ) = withContext(Dispatchers.IO) {
        val existing = db.documentDao().getById(doc.id) ?: return@withContext
        val now = System.currentTimeMillis()
        val json = docEngine.toJson(doc)
        val file = storage.documentFile(doc.id, MonoDocumentType.WRITER)
        val (size, sha) = storage.writePackage(file, doc.id, MonoDocumentType.WRITER, doc.title, existing.createdAt, now, json)
        val stats = docEngine.computeStats(doc)
        val snippet = docEngine.extractPlainText(doc).replace('\n', ' ').take(120).ifBlank { "Empty document" }
        db.documentDao().upsert(
            existing.copy(
                title = doc.title,
                filePath = file.absolutePath,
                sizeBytes = size,
                updatedAt = now,
                previewSnippet = snippet,
                wordCount = stats.words,
                isReadOnly = doc.readOnly,
                checksumSha256 = sha
            )
        )
        storage.clearRecoverySnapshot(doc.id, MonoDocumentType.WRITER)
        if (createVersionLabel != null) {
            val vId = UUID.randomUUID().toString()
            val (vFile, vSize) = storage.writeVersionSnapshot(
                doc.id, vId, MonoDocumentType.WRITER, doc.title, existing.createdAt, json
            )
            db.versionDao().insert(
                VersionEntity(vId, doc.id, createVersionLabel, now, vFile.absolutePath, vSize)
            )
        }
    }

    suspend fun saveWriterRecovery(doc: MonoDocDocument) = withContext(Dispatchers.IO) {
        val existing = db.documentDao().getById(doc.id) ?: return@withContext
        storage.writeRecoverySnapshot(
            docId = doc.id,
            type = MonoDocumentType.WRITER,
            title = doc.title,
            createdAt = existing.createdAt,
            contentJson = docEngine.toJson(doc)
        )
    }

    suspend fun restoreVersion(version: VersionRecord): Boolean = withContext(Dispatchers.IO) {
        val loaded = storage.readPackage(File(version.snapshotPath)) ?: return@withContext false
        val type = runCatching { MonoDocumentType.valueOf(loaded.manifest.docType) }.getOrNull() ?: return@withContext false
        val existing = db.documentDao().getById(version.documentId) ?: return@withContext false
        val now = System.currentTimeMillis()
        val file = storage.documentFile(version.documentId, type)
        val (size, sha) = storage.writePackage(
            file, version.documentId, type, existing.title, existing.createdAt, now, loaded.contentJson
        )
        db.documentDao().upsert(existing.copy(sizeBytes = size, updatedAt = now, checksumSha256 = sha))
        storage.clearRecoverySnapshot(version.documentId, type)
        true
    }

    suspend fun loadWorkbook(id: String): MonoWorkbook? = withContext(Dispatchers.IO) {
        val meta = db.documentDao().getById(id) ?: return@withContext null
        val rec = storage.readRecoverySnapshot(id, MonoDocumentType.SHEETS)
        val json = rec?.contentJson ?: storage.readPackage(File(meta.filePath))?.contentJson ?: return@withContext null
        val wb = formulaEngine.fromJson(json) ?: return@withContext null
        formulaEngine.recalculate(wb)
    }

    suspend fun saveWorkbook(wb: MonoWorkbook) = withContext(Dispatchers.IO) {
        val existing = db.documentDao().getById(wb.id) ?: return@withContext
        val now = System.currentTimeMillis()
        val json = formulaEngine.toJson(wb)
        val file = storage.documentFile(wb.id, MonoDocumentType.SHEETS)
        val (size, sha) = storage.writePackage(file, wb.id, MonoDocumentType.SHEETS, wb.title, existing.createdAt, now, json)
        val cellCount = wb.sheets.sumOf { s -> s.cells.count { it.rawInput.isNotBlank() } }
        val snippet = "${wb.sheets.size} sheet(s) • $cellCount populated cell(s)"
        db.documentDao().upsert(
            existing.copy(
                title = wb.title,
                filePath = file.absolutePath,
                sizeBytes = size,
                updatedAt = now,
                previewSnippet = snippet,
                checksumSha256 = sha
            )
        )
        storage.clearRecoverySnapshot(wb.id, MonoDocumentType.SHEETS)
    }

    suspend fun saveWorkbookRecovery(wb: MonoWorkbook) = withContext(Dispatchers.IO) {
        val existing = db.documentDao().getById(wb.id) ?: return@withContext
        storage.writeRecoverySnapshot(wb.id, MonoDocumentType.SHEETS, wb.title, existing.createdAt, formulaEngine.toJson(wb))
    }

    suspend fun loadPresentation(id: String): MonoPresentation? = withContext(Dispatchers.IO) {
        val meta = db.documentDao().getById(id) ?: return@withContext null
        val rec = storage.readRecoverySnapshot(id, MonoDocumentType.SLIDES)
        val recDeck = rec?.contentJson?.let { json -> runCatching { slideAdapter.fromJson(json) }.getOrNull() }
        if (recDeck != null) {
            return@withContext sanitizePresentation(recDeck)
        }
        if (rec != null) {
            storage.clearRecoverySnapshot(id, MonoDocumentType.SLIDES)
        }
        val pkgJson = storage.readPackage(File(meta.filePath))?.contentJson ?: return@withContext null
        val parsed = runCatching { slideAdapter.fromJson(pkgJson) }.getOrNull() ?: return@withContext null
        sanitizePresentation(parsed)
    }

    fun sanitizePresentation(deck: MonoPresentation): MonoPresentation {
        val seenSlideIds = HashSet<String>()
        val safeSlides = deck.slides.ifEmpty {
            listOf(
                MonoSlide(
                    title = "Title Slide",
                    layout = SlideLayoutPreset.TITLE,
                    elements = defaultElementsForLayout(SlideLayoutPreset.TITLE)
                )
            )
        }.map { slide ->
            val slideId = slide.id.takeIf { it.isNotBlank() && seenSlideIds.add(it) }
                ?: UUID.randomUUID().toString().also { seenSlideIds.add(it) }
            val seenElemIds = HashSet<String>()
            slide.copy(
                id = slideId,
                elements = slide.elements.map { el ->
                    val elId = el.id.takeIf { it.isNotBlank() && seenElemIds.add(it) }
                        ?: UUID.randomUUID().toString().also { seenElemIds.add(it) }
                    el.copy(
                        id = elId,
                        xRatio = if (el.xRatio.isFinite()) el.xRatio.coerceIn(0f, 0.96f) else 0.08f,
                        yRatio = if (el.yRatio.isFinite()) el.yRatio.coerceIn(0f, 0.96f) else 0.12f,
                        wRatio = if (el.wRatio.isFinite()) el.wRatio.coerceIn(0.05f, 1f) else 0.4f,
                        hRatio = if (el.hRatio.isFinite()) el.hRatio.coerceIn(0.03f, 1f) else 0.2f,
                        fontSizeSp = if (el.fontSizeSp.isFinite()) el.fontSizeSp.coerceIn(8f, 72f) else 18f,
                        opacity = if (el.opacity.isFinite()) el.opacity.coerceIn(0.1f, 1f) else 1f,
                        rotationDeg = if (el.rotationDeg.isFinite()) el.rotationDeg else 0f,
                        chartData = el.chartData.map { v -> if (v.isFinite()) v.coerceAtLeast(0f) else 0f },
                        tableRows = el.tableRows.filter { it.isNotEmpty() }
                    )
                }
            )
        }
        return deck.copy(slides = safeSlides)
    }

    suspend fun savePresentation(deck: MonoPresentation) = withContext(Dispatchers.IO + NonCancellable) {
        val safeDeck = sanitizePresentation(deck)
        val existing = db.documentDao().getById(safeDeck.id) ?: return@withContext
        val now = System.currentTimeMillis()
        val json = slideAdapter.toJson(safeDeck)
        val file = storage.documentFile(safeDeck.id, MonoDocumentType.SLIDES)
        val (size, sha) = storage.writePackage(file, safeDeck.id, MonoDocumentType.SLIDES, safeDeck.title, existing.createdAt, now, json)
        db.documentDao().upsert(
            existing.copy(
                title = safeDeck.title,
                filePath = file.absolutePath,
                sizeBytes = size,
                updatedAt = now,
                previewSnippet = "${safeDeck.slides.size} slide(s) • ${safeDeck.theme.label}",
                checksumSha256 = sha
            )
        )
        storage.clearRecoverySnapshot(safeDeck.id, MonoDocumentType.SLIDES)
    }

    suspend fun savePresentationRecovery(deck: MonoPresentation) = withContext(Dispatchers.IO) {
        val existing = db.documentDao().getById(deck.id) ?: return@withContext
        storage.writeRecoverySnapshot(
            docId = deck.id,
            type = MonoDocumentType.SLIDES,
            title = deck.title,
            createdAt = existing.createdAt,
            contentJson = slideAdapter.toJson(sanitizePresentation(deck))
        )
    }

    fun saveWriterDocumentAsync(doc: MonoDocDocument) { ioScope.launch { runCatching { saveWriterDocument(doc) } } }
    fun saveWorkbookAsync(wb: MonoWorkbook) { ioScope.launch { runCatching { saveWorkbook(wb) } } }
    fun savePresentationAsync(deck: MonoPresentation) { ioScope.launch { runCatching { savePresentation(deck) } } }
    fun saveNotebookAsync(nb: MonoNotebook) { ioScope.launch { runCatching { saveNotebook(nb) } } }

    suspend fun loadNotebook(id: String): MonoNotebook? = withContext(Dispatchers.IO) {
        val meta = db.documentDao().getById(id) ?: return@withContext null
        val json = storage.readPackage(File(meta.filePath))?.contentJson ?: return@withContext null
        val parsed = runCatching { noteAdapter.fromJson(json) }.getOrNull() ?: return@withContext null
        val safeSections = parsed.sections.ifEmpty {
            listOf(MonoNoteSection(name = "General", pages = listOf(MonoNotePage(title = "Untitled Page"))))
        }.map { sec ->
            sec.copy(pages = sec.pages.ifEmpty { listOf(MonoNotePage(title = "Untitled Page")) })
        }
        parsed.copy(sections = safeSections)
    }

    suspend fun saveNotebook(notebook: MonoNotebook) = withContext(Dispatchers.IO + NonCancellable) {
        val existing = db.documentDao().getById(notebook.id) ?: return@withContext
        val now = System.currentTimeMillis()
        val json = noteAdapter.toJson(notebook)
        val file = storage.documentFile(notebook.id, MonoDocumentType.NOTEBOOK)
        val (size, sha) = storage.writePackage(file, notebook.id, MonoDocumentType.NOTEBOOK, notebook.title, existing.createdAt, now, json)
        val pageCount = notebook.sections.sumOf { it.pages.size }
        db.documentDao().upsert(
            existing.copy(
                title = notebook.title,
                filePath = file.absolutePath,
                sizeBytes = size,
                updatedAt = now,
                previewSnippet = "${notebook.sections.size} section(s) • $pageCount page(s)",
                checksumSha256 = sha
            )
        )
    }

    suspend fun setStarred(id: String, starred: Boolean) = withContext(Dispatchers.IO) {
        db.documentDao().setStarred(id, starred)
    }

    suspend fun moveToTrash(id: String) = withContext(Dispatchers.IO) {
        db.documentDao().setTrashed(id, true, System.currentTimeMillis())
    }

    suspend fun restoreFromTrash(id: String) = withContext(Dispatchers.IO) {
        db.documentDao().setTrashed(id, false, null)
    }

    suspend fun deletePermanently(id: String) = withContext(Dispatchers.IO) {
        val meta = db.documentDao().getById(id) ?: return@withContext
        val type = runCatching { MonoDocumentType.valueOf(meta.docType) }.getOrNull()
        if (type != null) {
            storage.deleteDocumentFiles(id, type, emptyList())
        }
        db.versionDao().deleteForDocument(id)
        db.documentDao().deletePermanent(id)
    }

    suspend fun renameDocument(id: String, newTitle: String) = withContext(Dispatchers.IO) {
        val meta = db.documentDao().getById(id) ?: return@withContext
        val clean = newTitle.trim().ifEmpty { return@withContext }
        db.documentDao().rename(id, clean, System.currentTimeMillis())
        when (MonoDocumentType.valueOf(meta.docType)) {
            MonoDocumentType.WRITER -> loadWriterDocument(id)?.first?.let { saveWriterDocument(it.copy(title = clean)) }
            MonoDocumentType.SHEETS -> loadWorkbook(id)?.let { saveWorkbook(it.copy(title = clean)) }
            MonoDocumentType.SLIDES -> loadPresentation(id)?.let { savePresentation(it.copy(title = clean)) }
            MonoDocumentType.NOTEBOOK -> loadNotebook(id)?.let { saveNotebook(it.copy(title = clean)) }
        }
    }

    suspend fun duplicateDocument(id: String): DocumentMetadata? = withContext(Dispatchers.IO) {
        val meta = db.documentDao().getById(id) ?: return@withContext null
        val type = MonoDocumentType.valueOf(meta.docType)
        val loaded = storage.readPackage(File(meta.filePath)) ?: return@withContext null
        val newId = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        val newTitle = "${meta.title} (Copy)"
        val outFile = storage.documentFile(newId, type)
        val updatedContent = when (type) {
            MonoDocumentType.WRITER -> docEngine.fromJson(loaded.contentJson)?.copy(id = newId, title = newTitle)?.let { docEngine.toJson(it) }
            MonoDocumentType.SHEETS -> formulaEngine.fromJson(loaded.contentJson)?.copy(id = newId, title = newTitle)?.let { formulaEngine.toJson(it) }
            MonoDocumentType.SLIDES -> runCatching { slideAdapter.fromJson(loaded.contentJson)?.copy(id = newId, title = newTitle)?.let { slideAdapter.toJson(it) } }.getOrNull()
            MonoDocumentType.NOTEBOOK -> runCatching { noteAdapter.fromJson(loaded.contentJson)?.copy(id = newId, title = newTitle)?.let { noteAdapter.toJson(it) } }.getOrNull()
        } ?: loaded.contentJson
        val (size, sha) = storage.writePackage(outFile, newId, type, newTitle, now, now, updatedContent)
        val copyEntity = meta.copy(
            id = newId,
            title = newTitle,
            filePath = outFile.absolutePath,
            sizeBytes = size,
            createdAt = now,
            updatedAt = now,
            isStarred = false,
            isTrashed = false,
            trashedAt = null,
            checksumSha256 = sha
        )
        db.documentDao().upsert(copyEntity)
        copyEntity.toModel()
    }

    suspend fun createFolder(name: String, parentId: String? = null) = withContext(Dispatchers.IO) {
        val clean = name.trim().ifEmpty { return@withContext }
        db.folderDao().upsert(
            FolderEntity(UUID.randomUUID().toString(), clean, parentId, System.currentTimeMillis())
        )
    }

    suspend fun deleteFolder(folderId: String) = withContext(Dispatchers.IO) {
        val docs = db.documentDao().getAllSnapshot().filter { it.folderId == folderId }
        docs.forEach { db.documentDao().moveToFolder(it.id, null) }
        db.folderDao().deleteFolder(folderId)
    }

    suspend fun moveDocumentToFolder(docId: String, folderId: String?) = withContext(Dispatchers.IO) {
        db.documentDao().moveToFolder(docId, folderId)
    }

    suspend fun importFromUri(context: android.content.Context, uri: Uri): Result<DocumentMetadata> =
        withContext(Dispatchers.IO) {
            runCatching {
                val fileName = storage.queryDisplayName(uri)
                val baseTitle = fileName.substringBeforeLast('.').ifBlank { "Imported Document" }
                val ext = fileName.substringAfterLast('.', "").lowercase()
                val bytes = storage.readBytesFromUri(uri)
                    ?: error("Could not read selected file.")

                when (ext) {
                    "modoc", "mosheet", "moslide", "monote" -> {
                        val pkg = storage.readPackageBytes(bytes) ?: error("Invalid MonoOffice package.")
                        if (!pkg.integrityValid) error("File integrity checksum failed.")
                        val type = MonoDocumentType.valueOf(pkg.manifest.docType)
                        val newId = UUID.randomUUID().toString()
                        val now = System.currentTimeMillis()
                        val outFile = storage.documentFile(newId, type)
                        val (size, sha) = storage.writePackage(outFile, newId, type, pkg.manifest.title, now, now, pkg.contentJson)
                        val entity = DocumentEntity(
                            id = newId,
                            title = pkg.manifest.title,
                            docType = type.name,
                            filePath = outFile.absolutePath,
                            sizeBytes = size,
                            createdAt = now,
                            updatedAt = now,
                            previewSnippet = "Imported ${type.displayName}",
                            checksumSha256 = sha
                        )
                        db.documentDao().upsert(entity)
                        entity.toModel()!!
                    }
                    "csv", "tsv" -> {
                        val delim = if (ext == "tsv") '\t' else ','
                        val wb = formulaEngine.importCsv(baseTitle, bytes.toString(Charsets.UTF_8), delim)
                        val meta = createDocument(MonoDocumentType.SHEETS, baseTitle)
                        saveWorkbook(wb.copy(id = meta.id, title = baseTitle))
                        getMetadata(meta.id)!!
                    }
                    "odt" -> {
                        val imported = docEngine.importFromOdt(baseTitle, bytes)
                        val meta = createDocument(MonoDocumentType.WRITER, baseTitle)
                        saveWriterDocument(imported.copy(id = meta.id, title = baseTitle))
                        getMetadata(meta.id)!!
                    }
                    "docx" -> {
                        val imported = docEngine.importFromDocx(baseTitle, bytes)
                        val meta = createDocument(MonoDocumentType.WRITER, baseTitle)
                        saveWriterDocument(imported.copy(id = meta.id, title = baseTitle))
                        getMetadata(meta.id)!!
                    }
                    "rtf" -> {
                        val imported = docEngine.importFromRtf(baseTitle, bytes)
                        val meta = createDocument(MonoDocumentType.WRITER, baseTitle)
                        saveWriterDocument(imported.copy(id = meta.id, title = baseTitle))
                        getMetadata(meta.id)!!
                    }
                    "doc" -> {
                        val imported = docEngine.importFromLegacyDoc(baseTitle, bytes)
                        val meta = createDocument(MonoDocumentType.WRITER, baseTitle)
                        saveWriterDocument(imported.copy(id = meta.id, title = baseTitle))
                        getMetadata(meta.id)!!
                    }
                    else -> {
                        val imported = docEngine.importFromPlainText(baseTitle, bytes.toString(Charsets.UTF_8))
                        val meta = createDocument(MonoDocumentType.WRITER, baseTitle)
                        saveWriterDocument(imported.copy(id = meta.id, title = baseTitle))
                        getMetadata(meta.id)!!
                    }
                }
            }
        }

    suspend fun createLocalBackup(context: android.content.Context, destinationUri: Uri? = null): Result<BackupRecordEntity> =
        withContext(Dispatchers.IO) {
            runCatching {
                val allDocs = db.documentDao().getAllSnapshot().filter { !it.isTrashed }
                val records = allDocs.mapNotNull { e ->
                    val type = runCatching { MonoDocumentType.valueOf(e.docType) }.getOrNull() ?: return@mapNotNull null
                    BackupDocumentRecord(
                        id = e.id,
                        title = e.title,
                        docType = e.docType,
                        createdAt = e.createdAt,
                        updatedAt = e.updatedAt,
                        isStarred = e.isStarred,
                        previewSnippet = e.previewSnippet,
                        wordCount = e.wordCount,
                        entryFileName = "${e.id}.${type.extension}"
                    )
                }
                val fileName = "MonoOffice_Backup_${System.currentTimeMillis()}.mobackup.zip"
                val totalBytes: Long
                val destLabel: String
                if (destinationUri != null) {
                    context.contentResolver.openOutputStream(destinationUri)?.use { out ->
                        storage.exportBackupToStream(records, out)
                    } ?: error("Cannot open selected backup destination")
                    totalBytes = records.sumOf {
                        storage.documentFile(it.id, MonoDocumentType.valueOf(it.docType)).length()
                    }
                    destLabel = storage.queryDisplayName(destinationUri)
                } else {
                    val outFile = File(storage.backupsDir, fileName)
                    FileOutputStream(outFile).use { out ->
                        storage.exportBackupToStream(records, out)
                    }
                    totalBytes = outFile.length()
                    destLabel = "App Backups (${outFile.name})"
                }
                val record = BackupRecordEntity(
                    id = UUID.randomUUID().toString(),
                    fileName = fileName,
                    createdAt = System.currentTimeMillis(),
                    documentCount = records.size,
                    totalBytes = totalBytes,
                    destinationLabel = destLabel
                )
                db.backupDao().insert(record)
                record
            }
        }

    suspend fun restoreBackupFromUri(context: android.content.Context, uri: Uri): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                val stream = context.contentResolver.openInputStream(uri) ?: error("Unable to open backup file.")
                val (manifest, fileMap) = stream.use { storage.readBackupArchive(it) }
                    ?: error("Invalid or corrupted MonoOffice backup archive.")
                var restored = 0
                for (rec in manifest.documents) {
                    val bytes = fileMap[rec.entryFileName] ?: continue
                    val pkg = storage.readPackageBytes(bytes) ?: continue
                    if (!pkg.integrityValid) continue
                    val type = MonoDocumentType.valueOf(rec.docType)
                    val outFile = storage.documentFile(rec.id, type)
                    val (size, sha) = storage.writePackage(
                        outFile, rec.id, type, rec.title, rec.createdAt, rec.updatedAt, pkg.contentJson
                    )
                    db.documentDao().upsert(
                        DocumentEntity(
                            id = rec.id,
                            title = rec.title,
                            docType = rec.docType,
                            filePath = outFile.absolutePath,
                            sizeBytes = size,
                            createdAt = rec.createdAt,
                            updatedAt = rec.updatedAt,
                            isStarred = rec.isStarred,
                            previewSnippet = rec.previewSnippet,
                            wordCount = rec.wordCount,
                            checksumSha256 = sha
                        )
                    )
                    restored++
                }
                restored
            }
        }

    suspend fun getStorageOverview(): StorageOverview = withContext(Dispatchers.IO) {
        val count = db.documentDao().getAllSnapshot().count { !it.isTrashed }
        storage.computeStorageOverview(count)
    }

    suspend fun upsertTask(task: TaskEntity) = withContext(Dispatchers.IO) {
        db.taskDao().upsert(task)
    }

    suspend fun toggleTask(id: String, completed: Boolean) = withContext(Dispatchers.IO) {
        db.taskDao().setCompleted(id, completed)
    }

    suspend fun deleteTask(id: String) = withContext(Dispatchers.IO) {
        db.taskDao().delete(id)
    }

    private fun DocumentEntity.toModel(): DocumentMetadata? {
        val type = runCatching { MonoDocumentType.valueOf(docType) }.getOrNull() ?: return null
        return DocumentMetadata(
            id = id,
            title = title,
            type = type,
            folderId = folderId,
            filePath = filePath,
            sizeBytes = sizeBytes,
            createdAt = createdAt,
            updatedAt = updatedAt,
            isStarred = isStarred,
            isTrashed = isTrashed,
            trashedAt = trashedAt,
            previewSnippet = previewSnippet,
            wordCount = wordCount,
            isReadOnly = isReadOnly,
            checksumSha256 = checksumSha256
        )
    }
}
