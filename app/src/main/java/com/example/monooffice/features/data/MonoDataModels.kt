package com.example.monooffice.features.data

import com.squareup.moshi.JsonClass
import java.util.UUID

enum class DbTemplateKind(val label: String, val description: String) {
    INVENTORY("Inventory & Stock", "Products, Suppliers, Stock Levels & Reorder Reports"),
    CRM_CONTACTS("CRM Contacts", "Accounts, Contacts, Interactions & Follow-up Form"),
    ORDERS_INVOICES("Orders & Invoices", "Customers, Orders, Line Items & Revenue Summary"),
    LIBRARY_CATALOG("Library Catalog", "Books, Members, Loans & Overdue Query"),
    PROJECT_TRACKER("Project Tracker", "Projects, Tasks, Milestones & Effort Summary")
}

enum class DataFieldType(val label: String, val sqlAffinity: String) {
    AUTOINCREMENT_PK("AutoNumber (PK)", "INTEGER PRIMARY KEY AUTOINCREMENT"),
    TEXT("Text", "TEXT"),
    INTEGER("Integer", "INTEGER"),
    REAL("Decimal", "REAL"),
    CURRENCY("Currency", "REAL"),
    DATE_TIME("Date / Time", "TEXT"),
    BOOLEAN("Yes / No", "INTEGER"),
    ATTACHMENT("Attachment Path", "TEXT"),
    CALCULATED("Calculated", "TEXT")
}

enum class DataUserRole(val label: String) {
    ADMIN("Admin (Full)"),
    EDITOR("Editor (Read/Write)"),
    VIEWER("Viewer (Read-Only)")
}

enum class QueryMode(val label: String) {
    SELECT("Select"),
    UPDATE("Update"),
    DELETE("Delete"),
    APPEND("Append"),
    MAKE_TABLE("Make Table")
}

@JsonClass(generateAdapter = true)
data class DataFieldDef(
    val name: String,
    val type: DataFieldType = DataFieldType.TEXT,
    val isPrimaryKey: Boolean = false,
    val isRequired: Boolean = false,
    val isUnique: Boolean = false,
    val defaultValue: String = "",
    val validationRule: String = "", // e.g., ">0", ">=0", "NOT_EMPTY"
    val inputMask: String = "", // NONE, PHONE, DATE, UPPER_CODE
    val calculatedExpr: String = "" // e.g., "qty * price"
)

@JsonClass(generateAdapter = true)
data class DataTableMeta(
    val tableName: String,
    val fields: List<DataFieldDef> = emptyList()
)

@JsonClass(generateAdapter = true)
data class RelationshipDef(
    val id: String = UUID.randomUUID().toString(),
    val fromTable: String,
    val fromColumn: String,
    val toTable: String,
    val toColumn: String,
    val cardinality: String = "1:N", // 1:1, 1:N, M:N
    val onDelete: String = "CASCADE", // CASCADE, RESTRICT
    val fromXRatio: Float = 0.08f,
    val fromYRatio: Float = 0.12f,
    val toXRatio: Float = 0.56f,
    val toYRatio: Float = 0.18f
)

@JsonClass(generateAdapter = true)
data class SavedQueryDef(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val mode: QueryMode = QueryMode.SELECT,
    val tableName: String,
    val columnsCsv: String = "*",
    val whereClause: String = "",
    val sortColumn: String = "",
    val sortDesc: Boolean = false,
    val updateSetClause: String = "",
    val targetTable: String = "",
    val customSql: String = ""
)

@JsonClass(generateAdapter = true)
data class FormDef(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val tableName: String,
    val layoutColumns: Int = 1,
    val visibleFields: List<String> = emptyList(),
    val subformTable: String? = null,
    val subformFkColumn: String? = null
)

@JsonClass(generateAdapter = true)
data class ReportDef(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val tableName: String,
    val groupByColumn: String = "",
    val summaryColumn: String = "",
    val summaryAgg: String = "SUM", // SUM, COUNT, AVG
    val columns: List<String> = emptyList()
)

@JsonClass(generateAdapter = true)
data class DataMacroDef(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val steps: List<String> = emptyList(),
    val lastRunSummary: String = "Never run"
)

@JsonClass(generateAdapter = true)
data class MonoDataMetadata(
    val dbName: String = "Workspace.db",
    val role: DataUserRole = DataUserRole.ADMIN,
    val passwordHash: String? = null,
    val tablesMeta: List<DataTableMeta> = emptyList(),
    val relationships: List<RelationshipDef> = emptyList(),
    val savedQueries: List<SavedQueryDef> = emptyList(),
    val forms: List<FormDef> = emptyList(),
    val reports: List<ReportDef> = emptyList(),
    val macros: List<DataMacroDef> = emptyList()
)
