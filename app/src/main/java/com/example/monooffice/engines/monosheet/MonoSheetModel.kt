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
    val cells: List<CellEntry> = emptyList()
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
