package com.example.monooffice.core.storage

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.monooffice.core.model.MonoDocumentType
import com.example.monooffice.core.model.PackageManifest
import com.example.monooffice.core.model.StorageOverview
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class LoadedPackage(
    val manifest: PackageManifest,
    val contentJson: String,
    val integrityValid: Boolean,
    val recoveredFromCrashSnapshot: Boolean = false
)

@JsonClass(generateAdapter = true)
data class BackupDocumentRecord(
    val id: String,
    val title: String,
    val docType: String,
    val createdAt: Long,
    val updatedAt: Long,
    val isStarred: Boolean,
    val previewSnippet: String,
    val wordCount: Int,
    val entryFileName: String
)

@JsonClass(generateAdapter = true)
data class BackupManifest(
    val formatVersion: String = "1.0",
    val createdAt: Long,
    val documentCount: Int,
    val documents: List<BackupDocumentRecord>
)

class LocalStorageManager(private val context: Context) {

    private val writeLock = Any()
    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    private val manifestAdapter = moshi.adapter(PackageManifest::class.java)
    private val backupManifestAdapter = moshi.adapter(BackupManifest::class.java)

    val documentsDir: File = File(context.filesDir, "mono_documents").apply { mkdirs() }
    val recoveryDir: File = File(context.filesDir, "mono_recovery").apply { mkdirs() }
    val versionsDir: File = File(context.filesDir, "mono_versions").apply { mkdirs() }
    val backupsDir: File = File(context.filesDir, "mono_backups").apply { mkdirs() }
    val exportsDir: File = File(context.filesDir, "mono_exports").apply { mkdirs() }

    fun documentFile(id: String, type: MonoDocumentType): File =
        File(documentsDir, "$id.${type.extension}")

    fun recoveryFile(id: String, type: MonoDocumentType): File =
        File(recoveryDir, "$id.${type.extension}.rec")

    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun writePackage(
        targetFile: File,
        docId: String,
        type: MonoDocumentType,
        title: String,
        createdAt: Long,
        updatedAt: Long,
        contentJson: String
    ): Pair<Long, String> = synchronized(writeLock) {
        val contentBytes = contentJson.toByteArray(Charsets.UTF_8)
        val sha = sha256Hex(contentBytes)
        val manifest = PackageManifest(
            documentId = docId,
            docType = type.name,
            title = title,
            createdAt = createdAt,
            updatedAt = updatedAt,
            contentSha256 = sha
        )
        val manifestBytes = manifestAdapter.toJson(manifest).toByteArray(Charsets.UTF_8)
        val mimeBytes = type.mimeType.toByteArray(Charsets.UTF_8)

        targetFile.parentFile?.mkdirs()
        val tmpFile = File(targetFile.parentFile, "${targetFile.name}.${UUID.randomUUID()}.tmp")
        try {
            ZipOutputStream(FileOutputStream(tmpFile)).use { zos ->
                zos.putNextEntry(ZipEntry("mimetype"))
                zos.write(mimeBytes)
                zos.closeEntry()

                zos.putNextEntry(ZipEntry("manifest.json"))
                zos.write(manifestBytes)
                zos.closeEntry()

                zos.putNextEntry(ZipEntry("content.json"))
                zos.write(contentBytes)
                zos.closeEntry()
            }
            if (targetFile.exists()) targetFile.delete()
            if (!tmpFile.renameTo(targetFile)) {
                tmpFile.copyTo(targetFile, overwrite = true)
            }
        } finally {
            runCatching { if (tmpFile.exists()) tmpFile.delete() }
        }
        targetFile.length() to sha
    }

    fun readPackage(file: File): LoadedPackage? {
        if (!file.exists()) return null
        return runCatching {
            var manifestJson: String? = null
            var contentBytes: ByteArray? = null
            ZipInputStream(FileInputStream(file)).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    when (entry.name) {
                        "manifest.json" -> manifestJson = zis.readBytes().toString(Charsets.UTF_8)
                        "content.json" -> contentBytes = zis.readBytes()
                    }
                    entry = zis.nextEntry
                }
            }
            val manifest = manifestJson?.let { manifestAdapter.fromJson(it) } ?: return null
            val bytes = contentBytes ?: return null
            val actualSha = sha256Hex(bytes)
            val valid = actualSha == manifest.contentSha256
            LoadedPackage(
                manifest = manifest,
                contentJson = bytes.toString(Charsets.UTF_8),
                integrityValid = valid
            )
        }.getOrNull()
    }

    fun writeRecoverySnapshot(
        docId: String,
        type: MonoDocumentType,
        title: String,
        createdAt: Long,
        contentJson: String
    ) {
        val file = recoveryFile(docId, type)
        writePackage(
            targetFile = file,
            docId = docId,
            type = type,
            title = title,
            createdAt = createdAt,
            updatedAt = System.currentTimeMillis(),
            contentJson = contentJson
        )
    }

    fun readRecoverySnapshot(docId: String, type: MonoDocumentType): LoadedPackage? {
        val file = recoveryFile(docId, type)
        return readPackage(file)?.copy(recoveredFromCrashSnapshot = true)
    }

    fun clearRecoverySnapshot(docId: String, type: MonoDocumentType) {
        recoveryFile(docId, type).delete()
    }

    fun writeVersionSnapshot(
        docId: String,
        versionId: String,
        type: MonoDocumentType,
        title: String,
        createdAt: Long,
        contentJson: String
    ): Pair<File, Long> {
        val out = File(versionsDir, "${docId}_${versionId}.${type.extension}")
        val (size, _) = writePackage(out, docId, type, title, createdAt, System.currentTimeMillis(), contentJson)
        return out to size
    }

    fun deleteDocumentFiles(docId: String, type: MonoDocumentType, versionPaths: List<String>) {
        documentFile(docId, type).delete()
        recoveryFile(docId, type).delete()
        versionPaths.forEach { File(it).delete() }
    }

    fun computeStorageOverview(activeDocCount: Int): StorageOverview {
        fun folderBytes(dir: File): Long =
            dir.listFiles()?.sumOf { if (it.isFile) it.length() else 0L } ?: 0L
        return StorageOverview(
            documentsBytes = folderBytes(documentsDir),
            versionsBytes = folderBytes(versionsDir),
            recoveryBytes = folderBytes(recoveryDir),
            backupsBytes = folderBytes(backupsDir),
            documentCount = activeDocCount
        )
    }

    fun exportBackupToStream(
        records: List<BackupDocumentRecord>,
        output: OutputStream
    ): Int {
        val manifest = BackupManifest(
            createdAt = System.currentTimeMillis(),
            documentCount = records.size,
            documents = records
        )
        ZipOutputStream(output).use { zos ->
            zos.putNextEntry(ZipEntry("backup_manifest.json"))
            zos.write(backupManifestAdapter.toJson(manifest).toByteArray(Charsets.UTF_8))
            zos.closeEntry()

            for (rec in records) {
                val type = runCatching { MonoDocumentType.valueOf(rec.docType) }.getOrNull() ?: continue
                val file = documentFile(rec.id, type)
                if (file.exists()) {
                    zos.putNextEntry(ZipEntry("documents/${rec.entryFileName}"))
                    file.inputStream().use { it.copyTo(zos) }
                    zos.closeEntry()
                }
            }
        }
        return records.size
    }

    fun readBackupArchive(input: InputStream): Pair<BackupManifest, Map<String, ByteArray>>? {
        return runCatching {
            var manifest: BackupManifest? = null
            val docs = mutableMapOf<String, ByteArray>()
            ZipInputStream(input).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    if (entry.name == "backup_manifest.json") {
                        val json = zis.readBytes().toString(Charsets.UTF_8)
                        manifest = backupManifestAdapter.fromJson(json)
                    } else if (entry.name.startsWith("documents/")) {
                        val name = entry.name.removePrefix("documents/")
                        docs[name] = zis.readBytes()
                    }
                    entry = zis.nextEntry
                }
            }
            val parsed = manifest ?: return null
            parsed to docs
        }.getOrNull()
    }

    fun queryDisplayName(uri: Uri): String {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) return cursor.getString(idx) ?: "Imported File"
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "Imported File"
    }

    fun readBytesFromUri(uri: Uri): ByteArray? = runCatching {
        context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
    }.getOrNull()

    fun writeBytesToUri(uri: Uri, bytes: ByteArray): Boolean = runCatching {
        context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) } ?: return false
        true
    }.getOrDefault(false)

    fun readPackageBytes(bytes: ByteArray): LoadedPackage? = runCatching {
        var manifestJson: String? = null
        var contentBytes: ByteArray? = null
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                when (entry.name) {
                    "manifest.json" -> manifestJson = zis.readBytes().toString(Charsets.UTF_8)
                    "content.json" -> contentBytes = zis.readBytes()
                }
                entry = zis.nextEntry
            }
        }
        val manifest = manifestJson?.let { manifestAdapter.fromJson(it) } ?: return null
        val cBytes = contentBytes ?: return null
        LoadedPackage(
            manifest = manifest,
            contentJson = cBytes.toString(Charsets.UTF_8),
            integrityValid = sha256Hex(cBytes) == manifest.contentSha256
        )
    }.getOrNull()
}
