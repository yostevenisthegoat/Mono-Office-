package com.example.monooffice.engines.monosheet

import com.squareup.moshi.JsonClass
import java.util.UUID

enum class NumberFormatType(val label: String) {
    GENERAL("General"),
    INTEGER("Integer"),
    DECIMAL_2("0.00"),
    CURRENCY("Currency ($)"),
    CURRENCY_EUR("Euro (€)"),
    PERCENT("Percent (%)"),
    DATE("Date"),
    SCIENTIFIC("Scientific")
}

enum class CellAlignment {
    AUTO,
    LEFT,
    CENTER,
    RIGHT
}

enum class BorderStyle(val label: String) {
    NONE("None"),
    THIN("Thin"),
    MEDIUM("Thick"),
    DOUBLE("Double")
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

@JsonClass(generateAdapter = true)
data class MergedRange(
    val startRow: Int,
    val startCol: Int,
    val endRow: Int,
    val endCol: Int
)

@JsonClass(generateAdapter = true)
data class RowOutlineGroup(
    val id: String = UUID.randomUUID().toString(),
    val startRow: Int,
    val endRow: Int,
    val collapsed: Boolean = false
)

@JsonClass(generateAdapter = true)
data class SheetChangeRecord(
    val id: String = UUID.randomUUID().toString(),
    val cellRef: String,
    val oldValue: String,
    val newValue: String,
    val timestamp: Long = System.currentTimeMillis()
)

@JsonClass(generateAdapter = true)
data class SheetScenario(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val cellOverrides: Map<String, String> = emptyMap()
)

@JsonClass(generateAdapter = true)
data class SheetMacro(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val actions: List<String> = emptyList()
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
    val underline: Boolean = false,
    val strikethrough: Boolean = false,
    val fontName: String = "Default",
    val fontSizeSp: Float = 12.5f,
    val alignment: CellAlignment = CellAlignment.AUTO,
    val numberFormat: NumberFormatType = NumberFormatType.GENERAL,
    val decimalPlaces: Int? = null,
    val wrapText: Boolean = false,
    val rotationDeg: Int = 0,
    val borderStyle: BorderStyle = BorderStyle.NONE,
    val backgroundHex: String? = null,
    val textColorHex: String? = null,
    val stylePresetName: String? = null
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
    val sparklines: List<SparklineConfig> = emptyList(),
    val columnWidthsDp: Map<Int, Float> = emptyMap(),
    val rowHeightsDp: Map<Int, Float> = emptyMap(),
    val hiddenRows: List<Int> = emptyList(),
    val hiddenCols: List<Int> = emptyList(),
    val mergedRanges: List<MergedRange> = emptyList(),
    val outlineGroups: List<RowOutlineGroup> = emptyList(),
    val protectedLockHash: String? = null,
    val trackChangesEnabled: Boolean = false,
    val changeHistory: List<SheetChangeRecord> = emptyList()
)

@JsonClass(generateAdapter = true)
data class MonoWorkbook(
    val id: String,
    val title: String,
    val activeSheetIndex: Int = 0,
    val sheets: List<MonoWorksheet> = listOf(MonoWorksheet()),
    val namedRanges: Map<String, String> = emptyMap(),
    val customFunctions: Map<String, String> = emptyMap(),
    val scenarios: List<SheetScenario> = emptyList(),
    val macros: List<SheetMacro> = emptyList(),
    val passwordHash: String? = null
)

enum class SheetChartType(val label: String) {
    COLUMN("Column"),
    LINE("Line"),
    AREA("Area"),
    PIE("Pie"),
    SCATTER("Scatter"),
    COMBO("Combo")
}
