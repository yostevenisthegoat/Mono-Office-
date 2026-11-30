package com.example.monooffice.core.database

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.util.UUID

// --- Suite Models ---

@JsonClass(generateAdapter = true)
data class PlannerChecklistItem(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val done: Boolean = false
)

@JsonClass(generateAdapter = true)
data class PlannerCard(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val description: String = "",
    val column: String = "TODO", // TODO, IN_PROGRESS, REVIEW, DONE
    val priority: String = "Medium",
    val dueDate: String = "",
    val label: String = "General",
    val checklist: List<PlannerChecklistItem> = emptyList()
)

@JsonClass(generateAdapter = true)
data class PlannerBoardData(
    val cards: List<PlannerCard> = emptyList(),
    val columnWipLimits: Map<String, Int> = emptyMap()
)

@JsonClass(generateAdapter = true)
data class ProjectTaskItem(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val startDay: Int = 1,
    val durationDays: Int = 3,
    val progressPercent: Int = 0,
    val assignee: String = "Me",
    val isMilestone: Boolean = false,
    val dependsOnId: String? = null
)

@JsonClass(generateAdapter = true)
data class ProjectScheduleData(
    val tasks: List<ProjectTaskItem> = emptyList()
)

@JsonClass(generateAdapter = true)
data class FormQuestion(
    val id: String = UUID.randomUUID().toString(),
    val prompt: String,
    val kind: String = "SHORT_TEXT", // SHORT_TEXT, LONG_TEXT, CHOICE, RATING, CHECKBOX
    val options: List<String> = listOf("Option 1", "Option 2"),
    val required: Boolean = false
)

@JsonClass(generateAdapter = true)
data class FormSubmission(
    val id: String = UUID.randomUUID().toString(),
    val submittedAt: Long = System.currentTimeMillis(),
    val answers: Map<String, String> = emptyMap()
)

@JsonClass(generateAdapter = true)
data class FormDocumentData(
    val description: String = "",
    val questions: List<FormQuestion> = emptyList(),
    val responses: List<FormSubmission> = emptyList()
)

@JsonClass(generateAdapter = true)
data class DrawNode(
    val id: String = UUID.randomUUID().toString(),
    val label: String,
    val shape: String = "RECT", // RECT, DIAMOND, CIRCLE, PILL
    val xRatio: Float = 0.2f,
    val yRatio: Float = 0.2f,
    val colorHex: String = "#6B8AFF",
    val layer: String = "Default"
)

@JsonClass(generateAdapter = true)
data class DrawConnector(
    val id: String = UUID.randomUUID().toString(),
    val fromNodeId: String,
    val toNodeId: String,
    val label: String = ""
)

@JsonClass(generateAdapter = true)
data class DrawDiagramData(
    val diagramType: String = "Flowchart",
    val nodes: List<DrawNode> = emptyList(),
    val connectors: List<DrawConnector> = emptyList(),
    val snapToGrid: Boolean = true,
    val showSwimlanes: Boolean = false,
    val swimlanes: List<String> = listOf("Phase 1", "Phase 2", "Phase 3"),
    val hiddenLayers: List<String> = emptyList()
)

@JsonClass(generateAdapter = true)
data class StickyNoteItem(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val xRatio: Float = 0.15f,
    val yRatio: Float = 0.15f,
    val colorHex: String = "#FACC15"
)

@JsonClass(generateAdapter = true)
data class WhiteboardStroke(
    val colorHex: String = "#6B8AFF",
    val points: List<List<Float>> = emptyList()
)

@JsonClass(generateAdapter = true)
data class WhiteboardData(
    val notes: List<StickyNoteItem> = emptyList(),
    val strokes: List<WhiteboardStroke> = emptyList()
)

@JsonClass(generateAdapter = true)
data class PublisherFrame(
    val id: String = UUID.randomUUID().toString(),
    val heading: String,
    val body: String,
    val accentHex: String = "#6B8AFF",
    val spanFullWidth: Boolean = true,
    val pageNumber: Int = 1
)

@JsonClass(generateAdapter = true)
data class PublisherDocData(
    val template: String = "Newsletter", // Flyer, Brochure, Newsletter, Card
    val subtitle: String = "",
    val pageCount: Int = 1,
    val frames: List<PublisherFrame> = emptyList()
)

@JsonClass(generateAdapter = true)
data class AutomationWorkflow(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val trigger: String, // MANUAL, ON_APP_BACKUP, ON_TASK_COMPLETE
    val action: String, // EXPORT_TASKS_MD, ARCHIVE_DONE_TASKS, SNAPSHOT_BACKUP, EXPORT_CALENDAR_ICS
    val enabled: Boolean = true,
    val lastRunAt: Long? = null,
    val lastStatus: String = "Ready"
)

@JsonClass(generateAdapter = true)
data class AutomateData(
    val workflows: List<AutomationWorkflow> = emptyList(),
    val logs: List<String> = emptyList()
)

@JsonClass(generateAdapter = true)
data class LoopBlock(
    val id: String = UUID.randomUUID().toString(),
    val kind: String = "TEXT", // HEADING, TEXT, CHECKLIST, CALLOUT
    val content: String = "",
    val checked: Boolean = false
)

@JsonClass(generateAdapter = true)
data class LoopPageData(
    val blocks: List<LoopBlock> = emptyList()
)

// --- Suite Repository ---

class SuiteRepository(
    private val db: MonoDatabase,
    private val appContext: Context
) {
    val moshi: Moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()

    val allMail: Flow<List<MailMessageEntity>> = db.mailDao().observeAllMail()
    val allEvents: Flow<List<CalendarEventEntity>> = db.calendarDao().observeEvents()
    val allContacts: Flow<List<ContactEntity>> = db.contactDao().observeContacts()
    val allMailRules: Flow<List<MailRuleEntity>> = db.mailRuleDao().observeRules()
    val allMailSignatures: Flow<List<MailSignatureEntity>> = db.mailSignatureDao().observeSignatures()
    val allPdfSignatures: Flow<List<PdfSignatureEntity>> = db.pdfSignatureDao().observeSignatures()
    val allMonoLists: Flow<List<MonoListEntity>> = db.monoListDao().observeLists()

    fun observeWorkspaces(appType: String): Flow<List<SuiteWorkspaceEntity>> =
        db.suiteWorkspaceDao().observeByType(appType)

    suspend fun upsertMail(msg: MailMessageEntity) = withContext(Dispatchers.IO) {
        db.mailDao().upsert(msg)
    }

    suspend fun deleteMail(id: String) = withContext(Dispatchers.IO) {
        db.mailDao().delete(id)
    }

    suspend fun upsertEvent(event: CalendarEventEntity) = withContext(Dispatchers.IO) {
        db.calendarDao().upsert(event)
    }

    suspend fun deleteEvent(id: String) = withContext(Dispatchers.IO) {
        db.calendarDao().delete(id)
    }

    suspend fun upsertContact(contact: ContactEntity) = withContext(Dispatchers.IO) {
        db.contactDao().upsert(contact)
    }

    suspend fun deleteContact(id: String) = withContext(Dispatchers.IO) {
        db.contactDao().delete(id)
    }

    suspend fun upsertWorkspace(entity: SuiteWorkspaceEntity) = withContext(Dispatchers.IO) {
        db.suiteWorkspaceDao().upsert(entity)
    }

    suspend fun deleteWorkspace(id: String) = withContext(Dispatchers.IO) {
        db.suiteWorkspaceDao().delete(id)
    }

    suspend fun upsertMailRule(rule: MailRuleEntity) = withContext(Dispatchers.IO) {
        db.mailRuleDao().upsert(rule)
    }

    suspend fun deleteMailRule(id: String) = withContext(Dispatchers.IO) {
        db.mailRuleDao().delete(id)
    }

    suspend fun upsertMailSignature(sig: MailSignatureEntity) = withContext(Dispatchers.IO) {
        db.mailSignatureDao().upsert(sig)
    }

    suspend fun deleteMailSignature(id: String) = withContext(Dispatchers.IO) {
        db.mailSignatureDao().delete(id)
    }

    suspend fun upsertPdfSignature(sig: PdfSignatureEntity) = withContext(Dispatchers.IO) {
        db.pdfSignatureDao().upsert(sig)
    }

    suspend fun deletePdfSignature(id: String) = withContext(Dispatchers.IO) {
        db.pdfSignatureDao().delete(id)
    }

    fun observeListRows(listId: String): Flow<List<MonoListRowEntity>> =
        db.monoListDao().observeRows(listId)

    suspend fun upsertMonoList(list: MonoListEntity) = withContext(Dispatchers.IO) {
        db.monoListDao().upsertList(list)
    }

    suspend fun deleteMonoList(id: String) = withContext(Dispatchers.IO) {
        db.monoListDao().deleteRowsForList(id)
        db.monoListDao().deleteList(id)
    }

    suspend fun upsertMonoListRow(row: MonoListRowEntity) = withContext(Dispatchers.IO) {
        db.monoListDao().upsertRow(row)
    }

    suspend fun deleteMonoListRow(id: String) = withContext(Dispatchers.IO) {
        db.monoListDao().deleteRow(id)
    }

    fun getUserSandboxDb(): UserSqlSandbox = UserSqlSandbox(appContext)
}

class UserSqlSandbox(context: Context) : SQLiteOpenHelper(context, "mono_user_sandbox.db", null, 1) {
    override fun onCreate(db: SQLiteDatabase) {
        // Starts empty — user creates their own tables and records locally
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    fun listTables(): List<String> {
        val list = mutableListOf<String>()
        readableDatabase.rawQuery(
            "SELECT name FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%' AND name NOT LIKE 'android_%' ORDER BY name",
            null
        ).use { cursor ->
            while (cursor.moveToNext()) {
                list.add(cursor.getString(0))
            }
        }
        return list
    }

    data class SqlQueryResult(
        val columns: List<String>,
        val rows: List<List<String>>,
        val message: String
    )

    fun executeSql(sql: String): Result<SqlQueryResult> = runCatching {
        val trimmed = sql.trim()
        require(trimmed.isNotEmpty()) { "SQL statement is empty." }
        val upper = trimmed.uppercase()
        if (upper.startsWith("SELECT") || upper.startsWith("PRAGMA")) {
            val cols = mutableListOf<String>()
            val rows = mutableListOf<List<String>>()
            readableDatabase.rawQuery(trimmed, null).use { c ->
                cols.addAll(c.columnNames)
                while (c.moveToNext()) {
                    rows.add((0 until c.columnCount).map { idx -> c.getString(idx) ?: "NULL" })
                }
            }
            SqlQueryResult(cols, rows, "${rows.size} row(s) returned")
        } else {
            writableDatabase.execSQL(trimmed)
            SqlQueryResult(emptyList(), emptyList(), "Statement executed successfully")
        }
    }
}
