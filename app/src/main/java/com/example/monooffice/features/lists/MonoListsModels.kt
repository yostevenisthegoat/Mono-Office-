package com.example.monooffice.features.lists

import com.example.monooffice.core.database.MonoListEntity
import com.example.monooffice.core.database.MonoListRowEntity
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import java.util.UUID

enum class ListColumnType(val label: String) {
    TEXT("Text"),
    CHOICE("Choice"),
    STATUS("Status"),
    DATE("Date"),
    CURRENCY("Currency"),
    PERSON("Person")
}

@JsonClass(generateAdapter = true)
data class MonoListColumn(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val type: ListColumnType = ListColumnType.TEXT,
    val options: List<String> = emptyList()
)

enum class ListTemplatePreset(val label: String) {
    ISSUE_TRACKER("Issue Tracker"),
    ASSET_INVENTORY("Asset Inventory"),
    EXPENSE_LOG("Expense Log"),
    BLANK("Blank List")
}

object MonoListsCodec {

    fun encodeColumns(moshi: Moshi, cols: List<MonoListColumn>): String {
        val type = Types.newParameterizedType(List::class.java, MonoListColumn::class.java)
        return moshi.adapter<List<MonoListColumn>>(type).toJson(cols)
    }

    fun decodeColumns(moshi: Moshi, json: String): List<MonoListColumn> {
        val type = Types.newParameterizedType(List::class.java, MonoListColumn::class.java)
        return runCatching { moshi.adapter<List<MonoListColumn>>(type).fromJson(json) }.getOrNull().orEmpty()
    }

    fun encodeCells(moshi: Moshi, cells: Map<String, String>): String {
        val type = Types.newParameterizedType(Map::class.java, String::class.java, String::class.java)
        return moshi.adapter<Map<String, String>>(type).toJson(cells)
    }

    fun decodeCells(moshi: Moshi, json: String): Map<String, String> {
        val type = Types.newParameterizedType(Map::class.java, String::class.java, String::class.java)
        return runCatching { moshi.adapter<Map<String, String>>(type).fromJson(json) }.getOrNull().orEmpty()
    }

    fun buildTemplateList(moshi: Moshi, preset: ListTemplatePreset, title: String): Pair<MonoListEntity, List<MonoListRowEntity>> {
        val listId = UUID.randomUUID().toString()
        val columns = when (preset) {
            ListTemplatePreset.ISSUE_TRACKER -> listOf(
                MonoListColumn(id = "col_title", name = "Issue", type = ListColumnType.TEXT),
                MonoListColumn(id = "col_status", name = "Status", type = ListColumnType.STATUS, options = listOf("New", "In Progress", "Blocked", "Resolved")),
                MonoListColumn(id = "col_prio", name = "Priority", type = ListColumnType.CHOICE, options = listOf("Low", "Normal", "High", "Critical")),
                MonoListColumn(id = "col_owner", name = "Assigned To", type = ListColumnType.PERSON)
            )
            ListTemplatePreset.ASSET_INVENTORY -> listOf(
                MonoListColumn(id = "col_item", name = "Asset Name", type = ListColumnType.TEXT),
                MonoListColumn(id = "col_cat", name = "Category", type = ListColumnType.CHOICE, options = listOf("Hardware", "Furniture", "Audio", "License")),
                MonoListColumn(id = "col_stat", name = "Condition", type = ListColumnType.STATUS, options = listOf("Available", "Assigned", "Repair")),
                MonoListColumn(id = "col_val", name = "Value", type = ListColumnType.CURRENCY)
            )
            ListTemplatePreset.EXPENSE_LOG -> listOf(
                MonoListColumn(id = "col_item", name = "Expense", type = ListColumnType.TEXT),
                MonoListColumn(id = "col_cat", name = "Category", type = ListColumnType.CHOICE, options = listOf("Travel", "Supplies", "Software", "Meals")),
                MonoListColumn(id = "col_amt", name = "Amount", type = ListColumnType.CURRENCY),
                MonoListColumn(id = "col_date", name = "Date", type = ListColumnType.DATE)
            )
            ListTemplatePreset.BLANK -> listOf(
                MonoListColumn(id = "col_title", name = "Title", type = ListColumnType.TEXT),
                MonoListColumn(id = "col_status", name = "Status", type = ListColumnType.STATUS, options = listOf("Open", "Done"))
            )
        }
        val entity = MonoListEntity(
            id = listId,
            name = title.ifBlank { preset.label },
            description = "${preset.label} local list",
            columnsJson = encodeColumns(moshi, columns)
        )
        return entity to emptyList()
    }

    fun exportListToCsv(cols: List<MonoListColumn>, rows: List<Map<String, String>>): String {
        fun esc(v: String) = "\"" + v.replace("\"", "\"\"") + "\""
        val sb = StringBuilder()
        sb.appendLine(cols.joinToString(",") { esc(it.name) })
        rows.forEach { rowMap ->
            sb.appendLine(cols.joinToString(",") { c -> esc(rowMap[c.id].orEmpty()) })
        }
        return sb.toString()
    }
}
