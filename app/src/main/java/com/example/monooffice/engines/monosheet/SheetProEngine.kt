package com.example.monooffice.engines.monosheet

import kotlin.math.abs

object SheetProEngine {

    fun parseNumericValue(display: String): Double? {
        val cleaned = display.trim()
            .removePrefix("$")
            .removeSuffix("%")
            .replace(",", "")
        val num = cleaned.toDoubleOrNull() ?: return null
        return if (display.trim().endsWith("%")) num / 100.0 else num
    }

    fun evaluateConditionalRule(cell: CellEntry, rules: List<ConditionalFormatRule>): ConditionalFormatRule? {
        if (cell.cachedDisplay.isBlank()) return null
        val matchingRules = rules.filter { it.col == cell.col }
        for (rule in matchingRules) {
            val matched = when (rule.condition) {
                ConditionalCondition.GREATER_THAN -> {
                    val v = parseNumericValue(cell.cachedDisplay)
                    val t = rule.threshold.toDoubleOrNull()
                    v != null && t != null && v > t
                }
                ConditionalCondition.LESS_THAN -> {
                    val v = parseNumericValue(cell.cachedDisplay)
                    val t = rule.threshold.toDoubleOrNull()
                    v != null && t != null && v < t
                }
                ConditionalCondition.EQUAL_TO -> {
                    val v = parseNumericValue(cell.cachedDisplay)
                    val t = rule.threshold.toDoubleOrNull()
                    if (v != null && t != null) abs(v - t) < 1e-9
                    else cell.cachedDisplay.equals(rule.threshold, ignoreCase = true)
                }
                ConditionalCondition.CONTAINS -> {
                    cell.cachedDisplay.contains(rule.threshold, ignoreCase = true)
                }
            }
            if (matched) return rule
        }
        return null
    }

    fun generatePivotSheet(
        sourceSheet: MonoWorksheet,
        rowGroupCol: Int,
        valueCol: Int,
        agg: PivotAggregation,
        pivotName: String = "Pivot Summary"
    ): MonoWorksheet {
        val byRow = sourceSheet.cells.groupBy { it.row }
        val rowHeader = byRow[0]?.firstOrNull { it.col == rowGroupCol }?.cachedDisplay?.ifBlank { null }
            ?: "Group (Col ${rowGroupCol + 1})"
        val valHeader = byRow[0]?.firstOrNull { it.col == valueCol }?.cachedDisplay?.ifBlank { null }
            ?: "Value (Col ${valueCol + 1})"

        val groups = linkedMapOf<String, MutableList<Double>>()
        val counts = linkedMapOf<String, Int>()
        val dataRows = byRow.keys.filter { it > 0 }.sorted()

        for (r in dataRows) {
            val rowCells = byRow[r].orEmpty().associateBy { it.col }
            val groupKey = rowCells[rowGroupCol]?.cachedDisplay?.trim().orEmpty()
            if (groupKey.isEmpty()) continue
            counts[groupKey] = (counts[groupKey] ?: 0) + 1
            val v = rowCells[valueCol]?.let { parseNumericValue(it.cachedDisplay) }
            if (v != null) {
                groups.getOrPut(groupKey) { mutableListOf() }.add(v)
            } else {
                groups.putIfAbsent(groupKey, mutableListOf())
            }
        }

        val outCells = mutableListOf<CellEntry>()
        val headerStyle = CellStyle(bold = true)
        outCells.add(CellEntry(0, 0, rowHeader, rowHeader, style = headerStyle))
        outCells.add(CellEntry(0, 1, "${agg.label} of $valHeader", "${agg.label} of $valHeader", style = headerStyle))
        outCells.add(CellEntry(0, 2, "Count", "Count", style = headerStyle))

        var rowIdx = 1
        var grandTotal = 0.0
        var totalCount = 0
        groups.forEach { (key, values) ->
            val aggVal = when (agg) {
                PivotAggregation.SUM -> values.sum()
                PivotAggregation.COUNT -> (counts[key] ?: 0).toDouble()
                PivotAggregation.AVERAGE -> if (values.isEmpty()) 0.0 else values.average()
                PivotAggregation.MIN -> values.minOrNull() ?: 0.0
                PivotAggregation.MAX -> values.maxOrNull() ?: 0.0
            }
            val cnt = counts[key] ?: 0
            grandTotal += aggVal
            totalCount += cnt

            outCells.add(CellEntry(rowIdx, 0, key, key))
            val formatted = formatRawNumber(aggVal)
            outCells.add(CellEntry(rowIdx, 1, formatted, formatted, style = CellStyle(numberFormat = NumberFormatType.DECIMAL_2)))
            outCells.add(CellEntry(rowIdx, 2, cnt.toString(), cnt.toString()))
            rowIdx++
        }

        val totalFormatted = when (agg) {
            PivotAggregation.AVERAGE -> formatRawNumber(if (groups.isEmpty()) 0.0 else grandTotal / groups.size)
            else -> formatRawNumber(grandTotal)
        }
        outCells.add(CellEntry(rowIdx, 0, "Grand Total", "Grand Total", style = headerStyle))
        outCells.add(CellEntry(rowIdx, 1, totalFormatted, totalFormatted, style = headerStyle.copy(numberFormat = NumberFormatType.DECIMAL_2)))
        outCells.add(CellEntry(rowIdx, 2, totalCount.toString(), totalCount.toString(), style = headerStyle))

        return MonoWorksheet(
            name = pivotName,
            rowCount = maxOf(60, rowIdx + 20),
            colCount = 12,
            frozenRows = 1,
            cells = outCells
        )
    }

    /**
     * Numeric Goal Seek using secant/bisection steps on [FormulaEngine].
     * Solves for input at ([changingRow], [changingCol]) so ([targetRow], [targetCol]) approaches [targetValue].
     */
    fun goalSeek(
        workbook: MonoWorkbook,
        engine: FormulaEngine,
        targetRow: Int,
        targetCol: Int,
        targetValue: Double,
        changingRow: Int,
        changingCol: Int
    ): Double? {
        val sheetIdx = workbook.activeSheetIndex
        val sheet = workbook.sheets.getOrNull(sheetIdx) ?: return null

        fun evalAt(x: Double): Double? {
            val cells = sheet.cells.toMutableList()
            val idx = cells.indexOfFirst { it.row == changingRow && it.col == changingCol }
            val inputStr = formatRawNumber(x)
            if (idx >= 0) cells[idx] = cells[idx].copy(rawInput = inputStr)
            else cells.add(CellEntry(changingRow, changingCol, rawInput = inputStr))
            val updatedSheets = workbook.sheets.toMutableList().apply { set(sheetIdx, sheet.copy(cells = cells)) }
            val recalced = engine.recalculate(workbook.copy(sheets = updatedSheets))
            val outCell = recalced.sheets[sheetIdx].cells.firstOrNull { it.row == targetRow && it.col == targetCol } ?: return null
            return parseNumericValue(outCell.cachedDisplay)
        }

        val initialGuess = sheet.cells
            .firstOrNull { it.row == changingRow && it.col == changingCol }
            ?.let { parseNumericValue(it.cachedDisplay) } ?: 0.0

        var x0 = initialGuess
        var x1 = if (abs(initialGuess) < 1e-6) 1.0 else initialGuess * 1.1 + 1.0
        var f0 = (evalAt(x0) ?: return null) - targetValue
        if (abs(f0) < 1e-4) return x0

        for (step in 0 until 40) {
            val f1 = (evalAt(x1) ?: break) - targetValue
            if (abs(f1) < 1e-4) return x1
            val denom = f1 - f0
            if (abs(denom) < 1e-12) break
            val x2 = x1 - f1 * (x1 - x0) / denom
            if (!x2.isFinite()) break
            x0 = x1
            f0 = f1
            x1 = x2
        }
        return x1.takeIf { it.isFinite() }
    }
}
