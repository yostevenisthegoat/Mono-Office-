package com.example.monooffice.features.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import com.example.monooffice.engines.monosheet.MonoWorkbook
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.Locale
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class SqlResult(
    val columns: List<String>,
    val rows: List<List<String>>,
    val message: String
)

object MonoDataEngine {

    private val moshi: Moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    private val metaAdapter = moshi.adapter(MonoDataMetadata::class.java)

    const val DEFAULT_DB_NAME = "Workspace.db"

    fun databasesDir(context: Context): File =
        File(context.filesDir, "mono_databases").apply { mkdirs() }

    fun listDatabaseNames(context: Context): List<String> {
        val extra = databasesDir(context).listFiles()
            ?.filter { it.isFile && it.name.endsWith(".db") }
            ?.map { it.name }
            .orEmpty()
        return (listOf(DEFAULT_DB_NAME) + extra).distinct().sorted()
    }

    fun resolveDbFile(context: Context, dbName: String): File {
        return if (dbName == DEFAULT_DB_NAME) {
            context.getDatabasePath("mono_user_sandbox.db").apply { parentFile?.mkdirs() }
        } else {
            val clean = sanitizeIdentifier(dbName.removeSuffix(".db")).ifBlank { "Custom" } + ".db"
            File(databasesDir(context), clean)
        }
    }

    private fun metaFileFor(context: Context, dbName: String): File {
        val clean = dbName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        return File(databasesDir(context), "$clean.meta.json")
    }

    fun loadMetadata(context: Context, dbName: String): MonoDataMetadata {
        val file = metaFileFor(context, dbName)
        if (!file.exists()) return MonoDataMetadata(dbName = dbName)
        return runCatching { metaAdapter.fromJson(file.readText()) }.getOrNull() ?: MonoDataMetadata(dbName = dbName)
    }

    fun saveMetadata(context: Context, metadata: MonoDataMetadata) {
        val file = metaFileFor(context, metadata.dbName)
        file.writeText(metaAdapter.toJson(metadata))
    }

    fun createNewDatabase(context: Context, rawName: String): String {
        val clean = sanitizeIdentifier(rawName.removeSuffix(".db")).ifBlank { "DB_${System.currentTimeMillis() % 10000}" }
        val dbName = "$clean.db"
        val file = resolveDbFile(context, dbName)
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            db.execSQL("PRAGMA foreign_keys = ON;")
        }
        saveMetadata(context, MonoDataMetadata(dbName = dbName))
        return dbName
    }

    fun deleteDatabase(context: Context, dbName: String): Boolean {
        if (dbName == DEFAULT_DB_NAME) return false
        metaFileFor(context, dbName).delete()
        return resolveDbFile(context, dbName).delete()
    }

    private fun openDb(dbFile: File, readOnly: Boolean = false): SQLiteDatabase {
        dbFile.parentFile?.mkdirs()
        val db = if (readOnly && dbFile.exists()) {
            SQLiteDatabase.openDatabase(dbFile.absolutePath, null, SQLiteDatabase.OPEN_READONLY)
        } else {
            SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        }
        runCatching { db.execSQL("PRAGMA foreign_keys = ON;") }
        return db
    }

    fun listTables(dbFile: File): List<String> {
        if (!dbFile.exists()) return emptyList()
        val list = mutableListOf<String>()
        openDb(dbFile, readOnly = true).use { db ->
            db.rawQuery(
                "SELECT name FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%' AND name NOT LIKE 'android_%' ORDER BY name",
                null
            ).use { c ->
                while (c.moveToNext()) list += c.getString(0)
            }
        }
        return list
    }

    fun getTableColumns(dbFile: File, tableName: String): List<DataFieldDef> {
        val safe = sanitizeIdentifier(tableName)
        val result = mutableListOf<DataFieldDef>()
        openDb(dbFile, readOnly = true).use { db ->
            db.rawQuery("PRAGMA table_info(\"$safe\")", null).use { c ->
                while (c.moveToNext()) {
                    val name = c.getString(1) ?: continue
                    val rawType = (c.getString(2) ?: "TEXT").uppercase()
                    val notNull = c.getInt(3) == 1
                    val dflt = c.getString(4) ?: ""
                    val isPk = c.getInt(5) >= 1
                    val mappedType = when {
                        isPk && rawType.contains("INT") -> DataFieldType.AUTOINCREMENT_PK
                        rawType.contains("INT") -> DataFieldType.INTEGER
                        rawType.contains("REAL") || rawType.contains("FLOAT") || rawType.contains("DOUBLE") -> DataFieldType.REAL
                        else -> DataFieldType.TEXT
                    }
                    result += DataFieldDef(
                        name = name,
                        type = mappedType,
                        isPrimaryKey = isPk,
                        isRequired = notNull,
                        defaultValue = dflt.trim('\'', '"')
                    )
                }
            }
        }
        return result
    }

    fun executeSql(
        dbFile: File,
        sql: String,
        params: Map<String, String> = emptyMap()
    ): Result<SqlResult> = runCatching {
        val trimmed = sql.trim()
        require(trimmed.isNotEmpty()) { "SQL statement is empty." }

        // Resolve :param placeholders safely with bind args
        val paramRegex = Regex(":([A-Za-z_][A-Za-z0-9_]*)")
        val bindArgs = mutableListOf<String>()
        val boundSql = paramRegex.replace(trimmed) { m ->
            val key = m.groupValues[1]
            bindArgs += params[key] ?: ""
            "?"
        }

        val upper = boundSql.uppercase(Locale.US)
        val isQuery = upper.startsWith("SELECT") || upper.startsWith("PRAGMA") || upper.startsWith("WITH") || upper.startsWith("EXPLAIN")
        openDb(dbFile, readOnly = false).use { db ->
            if (isQuery) {
                val cols = mutableListOf<String>()
                val rows = mutableListOf<List<String>>()
                db.rawQuery(boundSql, bindArgs.toTypedArray()).use { c ->
                    cols.addAll(c.columnNames)
                    while (c.moveToNext()) {
                        rows += (0 until c.columnCount).map { idx -> c.getString(idx) ?: "" }
                    }
                }
                SqlResult(cols, rows, "${rows.size} row(s) returned")
            } else {
                if (bindArgs.isEmpty()) {
                    db.execSQL(boundSql)
                } else {
                    db.execSQL(boundSql, bindArgs.toTypedArray())
                }
                SqlResult(emptyList(), emptyList(), "Statement executed successfully")
            }
        }
    }

    fun createTable(
        dbFile: File,
        tableName: String,
        fields: List<DataFieldDef>,
        foreignKeys: List<RelationshipDef> = emptyList()
    ): Result<Unit> = runCatching {
        val cleanTable = sanitizeIdentifier(tableName)
        require(cleanTable.isNotBlank()) { "Table name cannot be empty." }
        val validFields = fields.filter { it.name.isNotBlank() }
        require(validFields.isNotEmpty()) { "At least one column is required." }

        val defs = validFields.map { f ->
            val col = sanitizeIdentifier(f.name)
            buildString {
                append("\"$col\" ")
                if (f.type == DataFieldType.AUTOINCREMENT_PK) {
                    append(f.type.sqlAffinity)
                } else {
                    append(f.type.sqlAffinity)
                    if (f.isPrimaryKey) append(" PRIMARY KEY")
                    if (f.isRequired && !f.isPrimaryKey) append(" NOT NULL")
                    if (f.isUnique && !f.isPrimaryKey) append(" UNIQUE")
                    if (f.defaultValue.isNotBlank()) {
                        val esc = f.defaultValue.replace("'", "''")
                        append(" DEFAULT '$esc'")
                    }
                }
            }
        }.toMutableList()

        foreignKeys.filter { it.fromTable == cleanTable }.forEach { fk ->
            val fromCol = sanitizeIdentifier(fk.fromColumn)
            val toTab = sanitizeIdentifier(fk.toTable)
            val toCol = sanitizeIdentifier(fk.toColumn)
            defs += "FOREIGN KEY(\"$fromCol\") REFERENCES \"$toTab\"(\"$toCol\") ON DELETE ${fk.onDelete}"
        }

        val ddl = "CREATE TABLE IF NOT EXISTS \"$cleanTable\" (${defs.joinToString(", ")});"
        openDb(dbFile).use { it.execSQL(ddl) }
    }

    fun validateAndComputeFields(
        fields: List<DataFieldDef>,
        inputValues: Map<String, String>
    ): Result<Map<String, String>> = runCatching {
        val out = inputValues.toMutableMap()
        // Apply defaults & masks
        fields.forEach { f ->
            if (f.type == DataFieldType.AUTOINCREMENT_PK) return@forEach
            var valStr = out[f.name]?.trim().orEmpty()
            if (valStr.isEmpty() && f.defaultValue.isNotBlank()) {
                valStr = f.defaultValue
            }
            when (f.inputMask.uppercase()) {
                "UPPER_CODE" -> valStr = valStr.uppercase(Locale.US)
                "PHONE" -> {
                    val digits = valStr.filter(Char::isDigit)
                    if (digits.length == 10) {
                        valStr = "(${digits.substring(0, 3)}) ${digits.substring(3, 6)}-${digits.substring(6)}"
                    }
                }
            }
            out[f.name] = valStr
        }

        // Compute calculated expressions
        fields.filter { it.type == DataFieldType.CALCULATED && it.calculatedExpr.isNotBlank() }.forEach { f ->
            out[f.name] = evaluateCalculatedExpr(f.calculatedExpr, out)
        }

        // Validate rules & types
        fields.forEach { f ->
            if (f.type == DataFieldType.AUTOINCREMENT_PK) return@forEach
            val v = out[f.name].orEmpty()
            if (f.isRequired && v.isBlank()) {
                error("Field \"${f.name}\" is required.")
            }
            if (v.isNotBlank()) {
                when (f.type) {
                    DataFieldType.INTEGER -> require(v.toLongOrNull() != null) { "\"${f.name}\" must be an integer." }
                    DataFieldType.REAL, DataFieldType.CURRENCY -> require(v.toDoubleOrNull() != null) { "\"${f.name}\" must be numeric." }
                    else -> Unit
                }
                val rule = f.validationRule.trim()
                if (rule.isNotEmpty()) {
                    val num = v.toDoubleOrNull()
                    when {
                        rule == "NOT_EMPTY" -> require(v.isNotBlank()) { "\"${f.name}\" cannot be blank." }
                        rule.startsWith(">=") && num != null -> {
                            val thresh = rule.removePrefix(">=").trim().toDoubleOrNull() ?: 0.0
                            require(num >= thresh) { "\"${f.name}\" must be >= $thresh." }
                        }
                        rule.startsWith(">") && num != null -> {
                            val thresh = rule.removePrefix(">").trim().toDoubleOrNull() ?: 0.0
                            require(num > thresh) { "\"${f.name}\" must be > $thresh." }
                        }
                        rule.startsWith("<=") && num != null -> {
                            val thresh = rule.removePrefix("<=").trim().toDoubleOrNull() ?: 0.0
                            require(num <= thresh) { "\"${f.name}\" must be <= $thresh." }
                        }
                        rule.startsWith("<") && num != null -> {
                            val thresh = rule.removePrefix("<").trim().toDoubleOrNull() ?: 0.0
                            require(num < thresh) { "\"${f.name}\" must be < $thresh." }
                        }
                    }
                }
            }
        }
        out
    }

    fun evaluateCalculatedExpr(expr: String, rowMap: Map<String, String>): String {
        val clean = expr.trim()
        // Substitute identifiers with numeric values if available
        val tokens = clean.split(Regex("\\s+"))
        if (tokens.size == 3) {
            val a = rowMap[tokens[0]]?.toDoubleOrNull() ?: tokens[0].toDoubleOrNull()
            val op = tokens[1]
            val b = rowMap[tokens[2]]?.toDoubleOrNull() ?: tokens[2].toDoubleOrNull()
            if (a != null && b != null) {
                val res = when (op) {
                    "+" -> a + b
                    "-" -> a - b
                    "*" -> a * b
                    "/" -> if (b != 0.0) a / b else 0.0
                    else -> null
                }
                if (res != null) {
                    return if (res == res.toLong().toDouble()) res.toLong().toString() else String.format(Locale.US, "%.2f", res)
                }
            }
        }
        // Fallback string concat with +
        if (clean.contains("+")) {
            return clean.split("+").joinToString(" ") { part ->
                val p = part.trim()
                rowMap[p] ?: p.trim('"', '\'')
            }.trim()
        }
        return rowMap[clean] ?: ""
    }

    fun buildSqlFromQuery(q: SavedQueryDef): String {
        if (q.customSql.isNotBlank()) return q.customSql
        val tbl = sanitizeIdentifier(q.tableName)
        val where = if (q.whereClause.isNotBlank()) " WHERE ${q.whereClause}" else ""
        val order = if (q.sortColumn.isNotBlank()) {
            " ORDER BY \"${sanitizeIdentifier(q.sortColumn)}\" ${if (q.sortDesc) "DESC" else "ASC"}"
        } else ""
        return when (q.mode) {
            QueryMode.SELECT -> {
                val cols = q.columnsCsv.trim().ifBlank { "*" }
                "SELECT $cols FROM \"$tbl\"$where$order;"
            }
            QueryMode.UPDATE -> {
                val setPart = q.updateSetClause.trim().ifBlank { "id = id" }
                "UPDATE \"$tbl\" SET $setPart$where;"
            }
            QueryMode.DELETE -> {
                "DELETE FROM \"$tbl\"$where;"
            }
            QueryMode.APPEND -> {
                val dest = sanitizeIdentifier(q.targetTable.ifBlank { tbl })
                val cols = q.columnsCsv.trim().ifBlank { "*" }
                "INSERT INTO \"$dest\" SELECT $cols FROM \"$tbl\"$where;"
            }
            QueryMode.MAKE_TABLE -> {
                val dest = sanitizeIdentifier(q.targetTable.ifBlank { "${tbl}_copy" })
                val cols = q.columnsCsv.trim().ifBlank { "*" }
                "CREATE TABLE \"$dest\" AS SELECT $cols FROM \"$tbl\"$where$order;"
            }
        }
    }

    fun applyDatabaseTemplate(
        context: Context,
        dbName: String,
        template: DbTemplateKind
    ): MonoDataMetadata {
        val dbFile = resolveDbFile(context, dbName)
        var meta = loadMetadata(context, dbName)

        when (template) {
            DbTemplateKind.INVENTORY -> {
                val supFields = listOf(
                    DataFieldDef("id", DataFieldType.AUTOINCREMENT_PK, isPrimaryKey = true),
                    DataFieldDef("name", DataFieldType.TEXT, isRequired = true),
                    DataFieldDef("city", DataFieldType.TEXT)
                )
                val prodFields = listOf(
                    DataFieldDef("id", DataFieldType.AUTOINCREMENT_PK, isPrimaryKey = true),
                    DataFieldDef("sku", DataFieldType.TEXT, isRequired = true, isUnique = true, inputMask = "UPPER_CODE"),
                    DataFieldDef("item_name", DataFieldType.TEXT, isRequired = true),
                    DataFieldDef("supplier_id", DataFieldType.INTEGER),
                    DataFieldDef("qty", DataFieldType.INTEGER, defaultValue = "1", validationRule = ">=0"),
                    DataFieldDef("unit_price", DataFieldType.CURRENCY, defaultValue = "0", validationRule = ">=0"),
                    DataFieldDef("stock_value", DataFieldType.CALCULATED, calculatedExpr = "qty * unit_price")
                )
                val rel = RelationshipDef(fromTable = "products", fromColumn = "supplier_id", toTable = "suppliers", toColumn = "id", cardinality = "1:N")
                createTable(dbFile, "suppliers", supFields)
                createTable(dbFile, "products", prodFields, listOf(rel))
                executeSql(dbFile, "INSERT OR IGNORE INTO suppliers (id, name, city) VALUES (1, 'Mono Paper Co', 'Portland'), (2, 'Summit Ink Ltd', 'Seattle');")
                executeSql(dbFile, "INSERT OR IGNORE INTO products (sku, item_name, supplier_id, qty, unit_price, stock_value) VALUES ('PPR-100', 'A4 Matte Ream', 1, 24, 14.50, '348.00'), ('INK-204', 'Cyan Toner', 2, 8, 62.00, '496.00');")
                meta = meta.copy(
                    tablesMeta = (meta.tablesMeta.filterNot { it.tableName in listOf("suppliers", "products") }) +
                        listOf(DataTableMeta("suppliers", supFields), DataTableMeta("products", prodFields)),
                    relationships = meta.relationships + rel,
                    savedQueries = meta.savedQueries + SavedQueryDef(name = "Low Stock (<10)", tableName = "products", whereClause = "qty < 10", sortColumn = "qty"),
                    forms = meta.forms + FormDef(name = "Supplier & Products", tableName = "suppliers", visibleFields = listOf("name", "city"), subformTable = "products", subformFkColumn = "supplier_id"),
                    reports = meta.reports + ReportDef(name = "Inventory Valuation", tableName = "products", groupByColumn = "supplier_id", summaryColumn = "stock_value", summaryAgg = "SUM")
                )
            }
            DbTemplateKind.CRM_CONTACTS -> {
                val acctFields = listOf(
                    DataFieldDef("id", DataFieldType.AUTOINCREMENT_PK, isPrimaryKey = true),
                    DataFieldDef("company", DataFieldType.TEXT, isRequired = true),
                    DataFieldDef("tier", DataFieldType.TEXT, defaultValue = "Standard")
                )
                val contactFields = listOf(
                    DataFieldDef("id", DataFieldType.AUTOINCREMENT_PK, isPrimaryKey = true),
                    DataFieldDef("account_id", DataFieldType.INTEGER),
                    DataFieldDef("full_name", DataFieldType.TEXT, isRequired = true),
                    DataFieldDef("phone", DataFieldType.TEXT, inputMask = "PHONE"),
                    DataFieldDef("email", DataFieldType.TEXT)
                )
                val rel = RelationshipDef(fromTable = "contacts", fromColumn = "account_id", toTable = "accounts", toColumn = "id")
                createTable(dbFile, "accounts", acctFields)
                createTable(dbFile, "contacts", contactFields, listOf(rel))
                executeSql(dbFile, "INSERT OR IGNORE INTO accounts (id, company, tier) VALUES (1, 'Northwind Studio', 'VIP');")
                executeSql(dbFile, "INSERT OR IGNORE INTO contacts (account_id, full_name, phone, email) VALUES (1, 'Avery Lin', '(503) 555-0142', 'avery@northwind.local');")
                meta = meta.copy(
                    tablesMeta = meta.tablesMeta + listOf(DataTableMeta("accounts", acctFields), DataTableMeta("contacts", contactFields)),
                    relationships = meta.relationships + rel,
                    forms = meta.forms + FormDef(name = "Account Directory", tableName = "accounts", visibleFields = listOf("company", "tier"), subformTable = "contacts", subformFkColumn = "account_id"),
                    reports = meta.reports + ReportDef(name = "Contacts by Account", tableName = "contacts", groupByColumn = "account_id", summaryColumn = "id", summaryAgg = "COUNT")
                )
            }
            DbTemplateKind.ORDERS_INVOICES -> {
                val custFields = listOf(
                    DataFieldDef("id", DataFieldType.AUTOINCREMENT_PK, isPrimaryKey = true),
                    DataFieldDef("customer_name", DataFieldType.TEXT, isRequired = true),
                    DataFieldDef("region", DataFieldType.TEXT, defaultValue = "West")
                )
                val ordFields = listOf(
                    DataFieldDef("id", DataFieldType.AUTOINCREMENT_PK, isPrimaryKey = true),
                    DataFieldDef("customer_id", DataFieldType.INTEGER),
                    DataFieldDef("order_date", DataFieldType.DATE_TIME, defaultValue = "2026-11-01"),
                    DataFieldDef("amount", DataFieldType.CURRENCY, validationRule = ">0")
                )
                val rel = RelationshipDef(fromTable = "orders", fromColumn = "customer_id", toTable = "customers", toColumn = "id")
                createTable(dbFile, "customers", custFields)
                createTable(dbFile, "orders", ordFields, listOf(rel))
                executeSql(dbFile, "INSERT OR IGNORE INTO customers (id, customer_name, region) VALUES (1, 'Cascade Print', 'West');")
                executeSql(dbFile, "INSERT OR IGNORE INTO orders (customer_id, order_date, amount) VALUES (1, '2026-11-15', 420.00);")
                meta = meta.copy(
                    tablesMeta = meta.tablesMeta + listOf(DataTableMeta("customers", custFields), DataTableMeta("orders", ordFields)),
                    relationships = meta.relationships + rel,
                    reports = meta.reports + ReportDef(name = "Revenue by Customer", tableName = "orders", groupByColumn = "customer_id", summaryColumn = "amount", summaryAgg = "SUM")
                )
            }
            DbTemplateKind.LIBRARY_CATALOG -> {
                val bookFields = listOf(
                    DataFieldDef("id", DataFieldType.AUTOINCREMENT_PK, isPrimaryKey = true),
                    DataFieldDef("title", DataFieldType.TEXT, isRequired = true),
                    DataFieldDef("author", DataFieldType.TEXT, isRequired = true),
                    DataFieldDef("genre", DataFieldType.TEXT, defaultValue = "Reference"),
                    DataFieldDef("copies", DataFieldType.INTEGER, defaultValue = "1", validationRule = ">=0")
                )
                createTable(dbFile, "books", bookFields)
                executeSql(dbFile, "INSERT OR IGNORE INTO books (title, author, genre, copies) VALUES ('Local-First Systems', 'M. Kleppmann', 'Engineering', 3);")
                meta = meta.copy(
                    tablesMeta = meta.tablesMeta + DataTableMeta("books", bookFields),
                    reports = meta.reports + ReportDef(name = "Books by Genre", tableName = "books", groupByColumn = "genre", summaryColumn = "copies", summaryAgg = "SUM")
                )
            }
            DbTemplateKind.PROJECT_TRACKER -> {
                val projFields = listOf(
                    DataFieldDef("id", DataFieldType.AUTOINCREMENT_PK, isPrimaryKey = true),
                    DataFieldDef("title", DataFieldType.TEXT, isRequired = true),
                    DataFieldDef("status", DataFieldType.TEXT, defaultValue = "Active")
                )
                val taskFields = listOf(
                    DataFieldDef("id", DataFieldType.AUTOINCREMENT_PK, isPrimaryKey = true),
                    DataFieldDef("project_id", DataFieldType.INTEGER),
                    DataFieldDef("task_name", DataFieldType.TEXT, isRequired = true),
                    DataFieldDef("hours", DataFieldType.REAL, defaultValue = "2", validationRule = ">=0")
                )
                val rel = RelationshipDef(fromTable = "project_tasks", fromColumn = "project_id", toTable = "projects", toColumn = "id")
                createTable(dbFile, "projects", projFields)
                createTable(dbFile, "project_tasks", taskFields, listOf(rel))
                executeSql(dbFile, "INSERT OR IGNORE INTO projects (id, title, status) VALUES (1, 'Mono Office V1.0', 'Active');")
                executeSql(dbFile, "INSERT OR IGNORE INTO project_tasks (project_id, task_name, hours) VALUES (1, 'Offline Engine QA', 6.5);")
                meta = meta.copy(
                    tablesMeta = meta.tablesMeta + listOf(DataTableMeta("projects", projFields), DataTableMeta("project_tasks", taskFields)),
                    relationships = meta.relationships + rel,
                    forms = meta.forms + FormDef(name = "Project & Tasks", tableName = "projects", visibleFields = listOf("title", "status"), subformTable = "project_tasks", subformFkColumn = "project_id"),
                    reports = meta.reports + ReportDef(name = "Hours by Project", tableName = "project_tasks", groupByColumn = "project_id", summaryColumn = "hours", summaryAgg = "SUM")
                )
            }
        }
        saveMetadata(context, meta)
        return meta
    }

    fun importCsvIntoTable(
        dbFile: File,
        tableName: String,
        csvText: String
    ): Result<Int> = runCatching {
        val cleanTable = sanitizeIdentifier(tableName).ifBlank { "imported_table" }
        val lines = csvText.replace("\r\n", "\n").split('\n').filter { it.isNotBlank() }
        require(lines.isNotEmpty()) { "CSV is empty." }
        val headers = parseCsvRow(lines.first()).mapIndexed { idx, h ->
            sanitizeIdentifier(h).ifBlank { "col_${idx + 1}" }
        }
        val fields = listOf(DataFieldDef("id", DataFieldType.AUTOINCREMENT_PK, isPrimaryKey = true)) +
            headers.map { DataFieldDef(it, DataFieldType.TEXT) }
        createTable(dbFile, cleanTable, fields).getOrThrow()

        var inserted = 0
        openDb(dbFile).use { db ->
            db.beginTransaction()
            try {
                val colsSql = headers.joinToString(", ") { "\"$it\"" }
                val placeholders = headers.joinToString(", ") { "?" }
                val sql = "INSERT INTO \"$cleanTable\" ($colsSql) VALUES ($placeholders)"
                val stmt = db.compileStatement(sql)
                lines.drop(1).forEach { line ->
                    val vals = parseCsvRow(line)
                    stmt.clearBindings()
                    headers.forEachIndexed { idx, _ ->
                        stmt.bindString(idx + 1, vals.getOrElse(idx) { "" })
                    }
                    stmt.executeInsert()
                    inserted++
                }
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
        }
        inserted
    }

    fun importWorkbookIntoTable(
        dbFile: File,
        tableName: String,
        wb: MonoWorkbook
    ): Result<Int> {
        val sheet = wb.sheets.getOrNull(wb.activeSheetIndex) ?: wb.sheets.firstOrNull()
            ?: return Result.failure(IllegalStateException("Workbook has no sheets"))
        val maxRow = sheet.cells.maxOfOrNull { it.row } ?: -1
        val maxCol = sheet.cells.maxOfOrNull { it.col } ?: -1
        if (maxRow < 0 || maxCol < 0) return Result.failure(IllegalStateException("Sheet is empty"))
        val map = sheet.cells.associateBy { it.row to it.col }
        val csv = buildString {
            for (r in 0..maxRow) {
                val rowVals = (0..maxCol).map { c ->
                    escapeCsv(map[r to c]?.cachedDisplay?.ifBlank { map[r to c]?.rawInput } ?: "")
                }
                appendLine(rowVals.joinToString(","))
            }
        }
        return importCsvIntoTable(dbFile, tableName, csv)
    }

    fun compactAndRepair(dbFile: File): String {
        return runCatching {
            openDb(dbFile).use { db ->
                val check = db.rawQuery("PRAGMA integrity_check;", null).use { c ->
                    if (c.moveToFirst()) c.getString(0) else "unknown"
                }
                db.execSQL("REINDEX;")
                db.execSQL("VACUUM;")
                "Integrity: $check • Reindexed & Vacuumed"
            }
        }.getOrElse { "Repair failed: ${it.message}" }
    }

    fun exportSplitZip(context: Context, dbName: String, outStream: OutputStream): Boolean = runCatching {
        val dbFile = resolveDbFile(context, dbName)
        val meta = loadMetadata(context, dbName)
        ZipOutputStream(outStream).use { zip ->
            zip.putNextEntry(ZipEntry("frontend_ui_forms_reports.json"))
            zip.write(metaAdapter.toJson(meta).toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            if (dbFile.exists()) {
                zip.putNextEntry(ZipEntry("backend_data_$dbName"))
                dbFile.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
        true
    }.getOrDefault(false)

    fun exportRawDb(dbFile: File, outStream: OutputStream): Boolean = runCatching {
        if (!dbFile.exists()) return false
        dbFile.inputStream().use { it.copyTo(outStream) }
        true
    }.getOrDefault(false)

    fun restoreRawDb(dbFile: File, inStream: InputStream): Boolean = runCatching {
        val bytes = inStream.readBytes()
        require(bytes.size >= 16 && String(bytes.copyOfRange(0, 15), Charsets.US_ASCII) == "SQLite format 3") {
            "Not a valid SQLite 3 database file."
        }
        dbFile.parentFile?.mkdirs()
        dbFile.writeBytes(bytes)
        true
    }.getOrDefault(false)

    fun exportReportPdf(
        report: ReportDef,
        sqlResult: SqlResult,
        outStream: OutputStream
    ): Boolean = runCatching {
        val doc = PdfDocument()
        val pageW = 595
        val pageH = 842
        val titleP = Paint().apply { color = 0xFF111111.toInt(); textSize = 18f; isFakeBoldText = true; isAntiAlias = true }
        val headP = Paint().apply { color = 0xFF2D55E5.toInt(); textSize = 12f; isFakeBoldText = true; isAntiAlias = true }
        val bodyP = Paint().apply { color = 0xFF333333.toInt(); textSize = 10f; isAntiAlias = true }

        val grouped = computeGroupedReport(report, sqlResult)
        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create())
        var c = page.canvas
        var y = 48f
        c.drawText("MonoData Report: ${report.name}", 36f, y, titleP)
        y += 18f
        c.drawText("Table: ${report.tableName} • Group: ${report.groupByColumn.ifBlank { "All" }} • ${report.summaryAgg}(${report.summaryColumn.ifBlank { "*" }})", 36f, y, bodyP)
        y += 24f

        grouped.forEach { grp ->
            if (y > 760f) {
                doc.finishPage(page)
                pageNum++
                page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create())
                c = page.canvas
                y = 48f
            }
            c.drawText("${grp.groupValue}  (${grp.summaryLabel})", 36f, y, headP)
            y += 15f
            grp.rows.take(40).forEach { row ->
                if (y > 780f) {
                    doc.finishPage(page)
                    pageNum++
                    page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create())
                    c = page.canvas
                    y = 48f
                }
                c.drawText(row.joinToString(" | ").take(90), 44f, y, bodyP)
                y += 13f
            }
            y += 10f
        }
        doc.finishPage(page)
        doc.writeTo(outStream)
        doc.close()
        true
    }.getOrDefault(false)

    data class ReportGroup(
        val groupValue: String,
        val summaryLabel: String,
        val rows: List<List<String>>
    )

    fun computeGroupedReport(report: ReportDef, sqlResult: SqlResult): List<ReportGroup> {
        val groupIdx = if (report.groupByColumn.isNotBlank()) sqlResult.columns.indexOf(report.groupByColumn) else -1
        val sumIdx = if (report.summaryColumn.isNotBlank()) sqlResult.columns.indexOf(report.summaryColumn) else -1
        val groups = if (groupIdx >= 0) {
            sqlResult.rows.groupBy { it.getOrElse(groupIdx) { "Other" }.ifBlank { "(Blank)" } }
        } else {
            mapOf("All Records" to sqlResult.rows)
        }
        return groups.map { (key, rows) ->
            val summary = when (report.summaryAgg.uppercase()) {
                "COUNT" -> "Count: ${rows.size}"
                "AVG" -> {
                    val nums = if (sumIdx >= 0) rows.mapNotNull { it.getOrElse(sumIdx) { "" }.toDoubleOrNull() } else emptyList()
                    if (nums.isEmpty()) "Count: ${rows.size}" else String.format(Locale.US, "Avg: %.2f", nums.average())
                }
                else -> {
                    val nums = if (sumIdx >= 0) rows.mapNotNull { it.getOrElse(sumIdx) { "" }.toDoubleOrNull() } else emptyList()
                    if (nums.isEmpty()) "Count: ${rows.size}" else String.format(Locale.US, "Sum: %.2f", nums.sum())
                }
            }
            ReportGroup(key, summary, rows)
        }
    }

    fun sanitizeIdentifier(raw: String): String =
        raw.trim().replace(Regex("[^A-Za-z0-9_]"), "_")

    fun escapeCsv(raw: String): String {
        val needs = raw.contains(',') || raw.contains('"') || raw.contains('\n') || raw.contains('\r')
        val esc = raw.replace("\"", "\"\"")
        return if (needs) "\"$esc\"" else esc
    }

    private fun parseCsvRow(line: String): List<String> {
        val out = mutableListOf<String>()
        val cur = StringBuilder()
        var inQ = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' -> {
                    if (inQ && i + 1 < line.length && line[i + 1] == '"') {
                        cur.append('"')
                        i++
                    } else {
                        inQ = !inQ
                    }
                }
                ch == ',' && !inQ -> {
                    out += cur.toString()
                    cur.clear()
                }
                else -> cur.append(ch)
            }
            i++
        }
        out += cur.toString()
        return out
    }
}
