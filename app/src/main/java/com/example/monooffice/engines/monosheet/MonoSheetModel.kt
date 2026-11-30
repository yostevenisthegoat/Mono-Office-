package com.example.monooffice.engines.monosheet

import com.squareup.moshi.JsonClass
import java.util.UUID

enum class NumberFormatType(val label: String) {
    GENERAL("General"),
    INTEGER("Integer"),
    DECIMAL_2("0.00"),
    CURRENCY("Currency ($)"),
    PERCENT("Percent (%)"),
    DATE("Date")
}

enum class CellAlignment {
    AUTO,
    LEFT,
    CENTER,
    RIGHT
}

enum class ConditionalCondition(val label: String) {
    GREATER_THAN("> Greater than"),
    LESS_THAN("< Less than"),
    EQUAL_TO("= Equal to"),
    CONTAINS("Contains text")
}

@JsonClass(generateAdapter = true)
data class ConditionalFormatRule(
    val id: String = UUID.randomUUID().toString(),
    val col: Int,
    val condition: ConditionalCondition = ConditionalCondition.GREATER_THAN,
    val threshold: String,
    val backgroundHex: String = "#1F45B884",
    val textHex: String = "#45B884"
)

@JsonClass(generateAdapter = true)
data class DataValidationRule(
    val col: Int,
    val allowedValues: List<String> = emptyList()
)

@JsonClass(generateAdapter = true)
data class SparklineConfig(
    val id: String = UUID.randomUUID().toString(),
    val label: String,
    val row: Int,
    val startCol: Int,
    val endCol: Int
)

enum class PivotAggregation(val label: String) {
    SUM("Sum"),
    COUNT("Count"),
    AVERAGE("Average"),
    MIN("Min"),
    MAX("Max")
}

@JsonClass(generateAdapter = true)
data class CellStyle(
    val bold: Boolean = false,
    val italic: Boolean = false,
    val alignment: CellAlignment = CellAlignment.AUTO,
    val numberFormat: NumberFormatType = NumberFormatType.GENERAL,
    val backgroundHex: String? = null,
    val textColorHex: String? = null
)

@JsonClass(generateAdapter = true)
data class CellEntry(
    val row: Int,
    val col: Int,
    val rawInput: String = "",
    val cachedDisplay: String = "",
    val errorCode: String? = null,
    val comment: String = "",
    val style: CellStyle = CellStyle()
)

@JsonClass(generateAdapter = true)
data class MonoWorksheet(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "Sheet1",
    val rowCount: Int = 120,
    val colCount: Int = 26,
    val frozenRows: Int = 1,
    val frozenCols: Int = 0,
    val showGridlines: Boolean = true,
    val cells: List<CellEntry> = emptyList(),
    val conditionalRules: List<ConditionalFormatRule> = emptyList(),
    val validations: List<DataValidationRule> = emptyList(),
    val activeFilters: Map<Int, String> = emptyMap(),
    val sparklines: List<SparklineConfig> = emptyList()
)

@JsonClass(generateAdapter = true)
data class MonoWorkbook(
    val id: String,
    val title: String,
    val activeSheetIndex: Int = 0,
    val sheets: List<MonoWorksheet> = listOf(MonoWorksheet())
)

enum class SheetChartType(val label: String) {
    COLUMN("Column"),
    LINE("Line"),
    PIE("Pie")
}
