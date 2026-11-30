package com.example.monooffice.core.database

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "documents")
data class DocumentEntity(
    @PrimaryKey val id: String,
    val title: String,
    val docType: String,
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

@Entity(tableName = "folders")
data class FolderEntity(
    @PrimaryKey val id: String,
    val name: String,
    val parentId: String? = null,
    val createdAt: Long
)

@Entity(tableName = "versions")
data class VersionEntity(
    @PrimaryKey val id: String,
    val documentId: String,
    val label: String,
    val createdAt: Long,
    val snapshotPath: String,
    val sizeBytes: Long
)

enum class TaskPriority(val label: String) {
    LOW("Low"),
    MEDIUM("Medium"),
    HIGH("High")
}

@Entity(tableName = "tasks")
data class TaskEntity(
    @PrimaryKey val id: String,
    val title: String,
    val notes: String = "",
    val category: String = "General",
    val priority: String = TaskPriority.MEDIUM.name,
    val dueDateLabel: String = "",
    val isCompleted: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "backup_records")
data class BackupRecordEntity(
    @PrimaryKey val id: String,
    val fileName: String,
    val createdAt: Long,
    val documentCount: Int,
    val totalBytes: Long,
    val destinationLabel: String
)

@Entity(tableName = "mail_messages")
data class MailMessageEntity(
    @PrimaryKey val id: String,
    val folder: String, // INBOX, DRAFTS, OUTBOX, SENT, ARCHIVE, TRASH
    val fromAddress: String,
    val toAddress: String,
    val ccAddress: String = "",
    val bccAddress: String = "",
    val subject: String,
    val body: String,
    val timestamp: Long,
    val isRead: Boolean = true,
    val isStarred: Boolean = false
)

@Entity(tableName = "calendar_events")
data class CalendarEventEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String = "",
    val location: String = "",
    val dateIso: String, // YYYY-MM-DD
    val startTime: String = "09:00",
    val endTime: String = "10:00",
    val calendarName: String = "Personal",
    val colorHex: String = "#6B8AFF",
    val recurrence: String = "NONE", // NONE, DAILY, WEEKLY, MONTHLY
    val reminderMinutes: Int = 15
)

@Entity(tableName = "contacts")
data class ContactEntity(
    @PrimaryKey val id: String,
    val fullName: String,
    val phone: String = "",
    val email: String = "",
    val organization: String = "",
    val address: String = "",
    val groupName: String = "General",
    val notes: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "suite_workspaces")
data class SuiteWorkspaceEntity(
    @PrimaryKey val id: String,
    val appType: String, // PLANNER, PROJECT, FORMS, DRAW, WHITEBOARD, PUBLISHER, AUTOMATE, LOOP
    val title: String,
    val updatedAt: Long,
    val payloadJson: String
)

@Entity(tableName = "mail_rules")
data class MailRuleEntity(
    @PrimaryKey val id: String,
    val name: String,
    val matchField: String, // FROM, SUBJECT, BODY
    val matchValue: String,
    val actionType: String, // MOVE_FOLDER, STAR, MARK_READ
    val targetFolder: String = "ARCHIVE",
    val enabled: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "mail_signatures")
data class MailSignatureEntity(
    @PrimaryKey val id: String,
    val name: String,
    val signatureText: String,
    val isDefault: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "pdf_signatures")
data class PdfSignatureEntity(
    @PrimaryKey val id: String,
    val name: String,
    val strokesJson: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "mono_lists")
data class MonoListEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String = "",
    val columnsJson: String,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "mono_list_rows")
data class MonoListRowEntity(
    @PrimaryKey val id: String,
    val listId: String,
    val cellsJson: String,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Dao
interface DocumentDao {
    @Query("SELECT * FROM documents WHERE isTrashed = 0 ORDER BY updatedAt DESC")
    fun observeActiveDocuments(): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documents WHERE isTrashed = 0 AND isStarred = 1 ORDER BY updatedAt DESC")
    fun observeStarredDocuments(): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documents WHERE isTrashed = 1 ORDER BY trashedAt DESC")
    fun observeTrashedDocuments(): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documents WHERE isTrashed = 0 AND (title LIKE '%' || :query || '%' OR previewSnippet LIKE '%' || :query || '%') ORDER BY updatedAt DESC")
    fun searchDocuments(query: String): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documents WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): DocumentEntity?

    @Query("SELECT * FROM documents")
    suspend fun getAllSnapshot(): List<DocumentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: DocumentEntity)

    @Query("UPDATE documents SET isStarred = :starred WHERE id = :id")
    suspend fun setStarred(id: String, starred: Boolean)

    @Query("UPDATE documents SET isTrashed = :trashed, trashedAt = :trashedAt WHERE id = :id")
    suspend fun setTrashed(id: String, trashed: Boolean, trashedAt: Long?)

    @Query("UPDATE documents SET folderId = :folderId WHERE id = :id")
    suspend fun moveToFolder(id: String, folderId: String?)

    @Query("UPDATE documents SET title = :title, updatedAt = :updatedAt WHERE id = :id")
    suspend fun rename(id: String, title: String, updatedAt: Long)

    @Query("DELETE FROM documents WHERE id = :id")
    suspend fun deletePermanent(id: String)
}

@Dao
interface FolderDao {
    @Query("SELECT * FROM folders ORDER BY name ASC")
    fun observeFolders(): Flow<List<FolderEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(folder: FolderEntity)

    @Query("DELETE FROM folders WHERE id = :id")
    suspend fun deleteFolder(id: String)
}

@Dao
interface VersionDao {
    @Query("SELECT * FROM versions WHERE documentId = :docId ORDER BY createdAt DESC")
    fun observeVersions(docId: String): Flow<List<VersionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(version: VersionEntity)

    @Query("DELETE FROM versions WHERE documentId = :docId")
    suspend fun deleteForDocument(docId: String)
}

@Dao
interface TaskDao {
    @Query("SELECT * FROM tasks ORDER BY isCompleted ASC, createdAt DESC")
    fun observeTasks(): Flow<List<TaskEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(task: TaskEntity)

    @Query("UPDATE tasks SET isCompleted = :completed WHERE id = :id")
    suspend fun setCompleted(id: String, completed: Boolean)

    @Query("DELETE FROM tasks WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface BackupDao {
    @Query("SELECT * FROM backup_records ORDER BY createdAt DESC")
    fun observeBackups(): Flow<List<BackupRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(record: BackupRecordEntity)
}

@Dao
interface MailDao {
    @Query("SELECT * FROM mail_messages ORDER BY timestamp DESC")
    fun observeAllMail(): Flow<List<MailMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(msg: MailMessageEntity)

    @Query("DELETE FROM mail_messages WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface CalendarDao {
    @Query("SELECT * FROM calendar_events ORDER BY dateIso ASC, startTime ASC")
    fun observeEvents(): Flow<List<CalendarEventEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(event: CalendarEventEntity)

    @Query("DELETE FROM calendar_events WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface ContactDao {
    @Query("SELECT * FROM contacts ORDER BY fullName ASC")
    fun observeContacts(): Flow<List<ContactEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(contact: ContactEntity)

    @Query("DELETE FROM contacts WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface SuiteWorkspaceDao {
    @Query("SELECT * FROM suite_workspaces WHERE appType = :appType ORDER BY updatedAt DESC")
    fun observeByType(appType: String): Flow<List<SuiteWorkspaceEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(workspace: SuiteWorkspaceEntity)

    @Query("DELETE FROM suite_workspaces WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface MailRuleDao {
    @Query("SELECT * FROM mail_rules ORDER BY createdAt DESC")
    fun observeRules(): Flow<List<MailRuleEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(rule: MailRuleEntity)

    @Query("DELETE FROM mail_rules WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface MailSignatureDao {
    @Query("SELECT * FROM mail_signatures ORDER BY isDefault DESC, updatedAt DESC")
    fun observeSignatures(): Flow<List<MailSignatureEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(signature: MailSignatureEntity)

    @Query("DELETE FROM mail_signatures WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface PdfSignatureDao {
    @Query("SELECT * FROM pdf_signatures ORDER BY createdAt DESC")
    fun observeSignatures(): Flow<List<PdfSignatureEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(sig: PdfSignatureEntity)

    @Query("DELETE FROM pdf_signatures WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface MonoListDao {
    @Query("SELECT * FROM mono_lists ORDER BY updatedAt DESC")
    fun observeLists(): Flow<List<MonoListEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertList(list: MonoListEntity)

    @Query("DELETE FROM mono_lists WHERE id = :id")
    suspend fun deleteList(id: String)

    @Query("SELECT * FROM mono_list_rows WHERE listId = :listId ORDER BY createdAt DESC")
    fun observeRows(listId: String): Flow<List<MonoListRowEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRow(row: MonoListRowEntity)

    @Query("DELETE FROM mono_list_rows WHERE id = :id")
    suspend fun deleteRow(id: String)

    @Query("DELETE FROM mono_list_rows WHERE listId = :listId")
    suspend fun deleteRowsForList(listId: String)
}

@Database(
    entities = [
        DocumentEntity::class,
        FolderEntity::class,
        VersionEntity::class,
        TaskEntity::class,
        BackupRecordEntity::class,
        MailMessageEntity::class,
        CalendarEventEntity::class,
        ContactEntity::class,
        SuiteWorkspaceEntity::class,
        MailRuleEntity::class,
        MailSignatureEntity::class,
        PdfSignatureEntity::class,
        MonoListEntity::class,
        MonoListRowEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class MonoDatabase : RoomDatabase() {
    abstract fun documentDao(): DocumentDao
    abstract fun folderDao(): FolderDao
    abstract fun versionDao(): VersionDao
    abstract fun taskDao(): TaskDao
    abstract fun backupDao(): BackupDao
    abstract fun mailDao(): MailDao
    abstract fun calendarDao(): CalendarDao
    abstract fun contactDao(): ContactDao
    abstract fun suiteWorkspaceDao(): SuiteWorkspaceDao
    abstract fun mailRuleDao(): MailRuleDao
    abstract fun mailSignatureDao(): MailSignatureDao
    abstract fun pdfSignatureDao(): PdfSignatureDao
    abstract fun monoListDao(): MonoListDao

    companion object {
        @Volatile
        private var INSTANCE: MonoDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS mail_messages (
                        id TEXT NOT NULL PRIMARY KEY,
                        folder TEXT NOT NULL,
                        fromAddress TEXT NOT NULL,
                        toAddress TEXT NOT NULL,
                        ccAddress TEXT NOT NULL,
                        bccAddress TEXT NOT NULL,
                        subject TEXT NOT NULL,
                        body TEXT NOT NULL,
                        timestamp INTEGER NOT NULL,
                        isRead INTEGER NOT NULL,
                        isStarred INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS calendar_events (
                        id TEXT NOT NULL PRIMARY KEY,
                        title TEXT NOT NULL,
                        description TEXT NOT NULL,
                        location TEXT NOT NULL,
                        dateIso TEXT NOT NULL,
                        startTime TEXT NOT NULL,
                        endTime TEXT NOT NULL,
                        calendarName TEXT NOT NULL,
                        colorHex TEXT NOT NULL,
                        recurrence TEXT NOT NULL,
                        reminderMinutes INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS contacts (
                        id TEXT NOT NULL PRIMARY KEY,
                        fullName TEXT NOT NULL,
                        phone TEXT NOT NULL,
                        email TEXT NOT NULL,
                        organization TEXT NOT NULL,
                        address TEXT NOT NULL,
                        groupName TEXT NOT NULL,
                        notes TEXT NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS suite_workspaces (
                        id TEXT NOT NULL PRIMARY KEY,
                        appType TEXT NOT NULL,
                        title TEXT NOT NULL,
                        updatedAt INTEGER NOT NULL,
                        payloadJson TEXT NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS mail_rules (
                        id TEXT NOT NULL PRIMARY KEY,
                        name TEXT NOT NULL,
                        matchField TEXT NOT NULL,
                        matchValue TEXT NOT NULL,
                        actionType TEXT NOT NULL,
                        targetFolder TEXT NOT NULL,
                        enabled INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS mail_signatures (
                        id TEXT NOT NULL PRIMARY KEY,
                        name TEXT NOT NULL,
                        signatureText TEXT NOT NULL,
                        isDefault INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS pdf_signatures (
                        id TEXT NOT NULL PRIMARY KEY,
                        name TEXT NOT NULL,
                        strokesJson TEXT NOT NULL,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS mono_lists (
                        id TEXT NOT NULL PRIMARY KEY,
                        name TEXT NOT NULL,
                        description TEXT NOT NULL,
                        columnsJson TEXT NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS mono_list_rows (
                        id TEXT NOT NULL PRIMARY KEY,
                        listId TEXT NOT NULL,
                        cellsJson TEXT NOT NULL,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): MonoDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    MonoDatabase::class.java,
                    "mono_office.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
