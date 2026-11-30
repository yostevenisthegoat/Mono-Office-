package com.example.monooffice.engines.monosheet

import java.util.Locale
import kotlin.math.abs

object SheetProEngine {

    fun parseNumericValue(display: String): Double? {
        val cleaned = display.trim()
            .removePrefix("$")
            .removePrefix("€")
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
            if (v != null) groups.getOrPut(groupKey) { mutableListOf() }.add(v)
            else groups.putIfAbsent(groupKey, mutableListOf())
        }

        val outCells = mutableListOf<CellEntry>()
        val headerStyle = CellStyle(bold = true, stylePresetName = "Header")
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
            x0 = x1; f0 = f1; x1 = x2
        }
        return x1.takeIf { it.isFinite() }
    }

    fun oneVariableDataTable(
        workbook: MonoWorkbook,
        engine: FormulaEngine,
        formulaRow: Int,
        formulaCol: Int,
        inputRow: Int,
        inputCol: Int,
        inputValues: List<Double>
    ): List<Pair<Double, Double?>> {
        val sheetIdx = workbook.activeSheetIndex
        val sheet = workbook.sheets.getOrNull(sheetIdx) ?: return emptyList()
        return inputValues.map { x ->
            val cells = sheet.cells.toMutableList()
            val idx = cells.indexOfFirst { it.row == inputRow && it.col == inputCol }
            val inputStr = formatRawNumber(x)
            if (idx >= 0) cells[idx] = cells[idx].copy(rawInput = inputStr)
            else cells.add(CellEntry(inputRow, inputCol, rawInput = inputStr))
            val updatedSheets = workbook.sheets.toMutableList().apply { set(sheetIdx, sheet.copy(cells = cells)) }
            val recalced = engine.recalculate(workbook.copy(sheets = updatedSheets))
            val out = recalced.sheets[sheetIdx].cells.firstOrNull { it.row == formulaRow && it.col == formulaCol }
            x to out?.let { parseNumericValue(it.cachedDisplay) }
        }
    }

    fun fillSeries(
        sheet: MonoWorksheet,
        startRow: Int,
        startCol: Int,
        endRow: Int,
        endCol: Int,
        engine: FormulaEngine
    ): MonoWorksheet {
        val r1 = minOf(startRow, endRow)
        val r2 = maxOf(startRow, endRow)
        val c1 = minOf(startCol, endCol)
        val c2 = maxOf(startCol, endCol)
        val map = sheet.cells.associateBy { it.row to it.col }.toMutableMap()

        for (c in c1..c2) {
            val first = map[r1 to c]?.rawInput.orEmpty()
            val second = if (r2 > r1) map[(r1 + 1) to c]?.rawInput.orEmpty() else ""
            if (first.startsWith("=")) {
                for (r in (r1 + 1)..r2) {
                    val shifted = engine.shiftFormulaReferences(first, r - r1, 0)
                    map[r to c] = (map[r to c] ?: CellEntry(r, c)).copy(rawInput = shifted)
                }
            } else {
                val n1 = first.toDoubleOrNull()
                val n2 = second.toDoubleOrNull()
                if (n1 != null) {
                    val step = if (n2 != null && r2 > r1 + 1) n2 - n1 else 1.0
                    for (r in r1..r2) {
                        val v = formatRawNumber(n1 + (r - r1) * step)
                        map[r to c] = (map[r to c] ?: CellEntry(r, c)).copy(rawInput = v)
                    }
                } else if (first.isNotBlank()) {
                    for (r in (r1 + 1)..r2) {
                        map[r to c] = (map[r to c] ?: CellEntry(r, c)).copy(rawInput = first)
                    }
                }
            }
        }
        return sheet.copy(cells = map.values.toList())
    }

    fun flashFillColumn(sheet: MonoWorksheet, exampleRow: Int, targetCol: Int): MonoWorksheet {
        val map = sheet.cells.associateBy { it.row to it.col }.toMutableMap()
        val sample = map[exampleRow to targetCol]?.cachedDisplay.orEmpty().trim()
        if (sample.isEmpty() || targetCol == 0) return sheet

        val leftSample = map[exampleRow to (targetCol - 1)]?.cachedDisplay.orEmpty().trim()
        val prevSample = if (targetCol >= 2) map[exampleRow to (targetCol - 2)]?.cachedDisplay.orEmpty().trim() else ""
        val maxRow = sheet.cells.maxOfOrNull { it.row } ?: exampleRow

        val mode = when {
            leftSample.isNotEmpty() && sample == leftSample.uppercase(Locale.US) -> "UPPER"
            leftSample.isNotEmpty() && sample == leftSample.lowercase(Locale.US) -> "LOWER"
            leftSample.isNotEmpty() && sample == leftSample.substringBefore(' ') -> "FIRST_WORD"
            prevSample.isNotEmpty() && sample == "$prevSample $leftSample" -> "JOIN_SPACE"
            leftSample.contains('@') && sample == leftSample.substringAfter('@') -> "EMAIL_DOMAIN"
            else -> "COPY_LEFT"
        }

        for (r in (exampleRow + 1)..maxRow) {
            val l = map[r to (targetCol - 1)]?.cachedDisplay.orEmpty().trim()
            if (l.isEmpty()) continue
            val p = if (targetCol >= 2) map[r to (targetCol - 2)]?.cachedDisplay.orEmpty().trim() else ""
            val filled = when (mode) {
                "UPPER" -> l.uppercase(Locale.US)
                "LOWER" -> l.lowercase(Locale.US)
                "FIRST_WORD" -> l.substringBefore(' ')
                "JOIN_SPACE" -> "$p $l".trim()
                "EMAIL_DOMAIN" -> l.substringAfter('@', "")
                else -> l
            }
            map[r to targetCol] = (map[r to targetCol] ?: CellEntry(r, targetCol)).copy(rawInput = filled, cachedDisplay = filled)
        }
        return sheet.copy(cells = map.values.toList())
    }

    fun textToColumns(sheet: MonoWorksheet, col: Int, delimiter: String): MonoWorksheet {
        val delim = delimiter.ifEmpty { "," }
        val map = sheet.cells.associateBy { it.row to it.col }.toMutableMap()
        val targetCells = sheet.cells.filter { it.col == col && it.cachedDisplay.contains(delim) }
        var maxColNeeded = sheet.colCount
        targetCells.forEach { cell ->
            val parts = cell.cachedDisplay.split(delim)
            parts.forEachIndexed { offset, part ->
                val c = col + offset
                maxColNeeded = maxOf(maxColNeeded, c + 1)
                val clean = part.trim()
                map[cell.row to c] = (map[cell.row to c] ?: CellEntry(cell.row, c)).copy(rawInput = clean, cachedDisplay = clean)
            }
        }
        return sheet.copy(cells = map.values.toList(), colCount = maxColNeeded)
    }

    fun removeDuplicates(sheet: MonoWorksheet, keyCol: Int): Pair<MonoWorksheet, Int> {
        val byRow = sheet.cells.groupBy { it.row }
        val seen = mutableSetOf<String>()
        val keptRows = mutableListOf<Int>()
        var removed = 0
        byRow.keys.sorted().forEach { r ->
            if (r == 0) {
                keptRows.add(r)
            } else {
                val key = byRow[r]?.firstOrNull { it.col == keyCol }?.cachedDisplay.orEmpty().trim().lowercase(Locale.US)
                if (key.isEmpty() || seen.add(key)) {
                    keptRows.add(r)
                } else {
                    removed++
                }
            }
        }
        val remapped = mutableListOf<CellEntry>()
        keptRows.forEachIndexed { newRow, oldRow ->
            byRow[oldRow]?.forEach { remapped.add(it.copy(row = newRow)) }
        }
        return sheet.copy(cells = remapped) to removed
    }

    fun insertSubtotalRows(sheet: MonoWorksheet, groupCol: Int, sumCol: Int): MonoWorksheet {
        val byRow = sheet.cells.groupBy { it.row }
        val rows = byRow.keys.sorted()
        if (rows.size <= 1) return sheet

        val out = mutableListOf<CellEntry>()
        byRow[0]?.forEach { out.add(it) }

        val dataRows = rows.filter { it > 0 }
        var curRow = 1
        var currentGroup: String? = null
        var runningSum = 0.0
        var grandSum = 0.0

        dataRows.forEach { oldRow ->
            val rowCells = byRow[oldRow].orEmpty()
            val grp = rowCells.firstOrNull { it.col == groupCol }?.cachedDisplay.orEmpty().trim()
            if (currentGroup != null && grp != currentGroup) {
                val sumFmt = formatRawNumber(runningSum)
                out.add(CellEntry(curRow, groupCol, "$currentGroup Subtotal", "$currentGroup Subtotal", style = CellStyle(bold = true)))
                out.add(CellEntry(curRow, sumCol, sumFmt, sumFmt, style = CellStyle(bold = true)))
                curRow++
                runningSum = 0.0
            }
            currentGroup = grp
            runningSum += rowCells.firstOrNull { it.col == sumCol }?.let { parseNumericValue(it.cachedDisplay) } ?: 0.0
            grandSum += rowCells.firstOrNull { it.col == sumCol }?.let { parseNumericValue(it.cachedDisplay) } ?: 0.0
            rowCells.forEach { out.add(it.copy(row = curRow)) }
            curRow++
        }
        if (currentGroup != null) {
            val sumFmt = formatRawNumber(runningSum)
            out.add(CellEntry(curRow, groupCol, "$currentGroup Subtotal", "$currentGroup Subtotal", style = CellStyle(bold = true)))
            out.add(CellEntry(curRow, sumCol, sumFmt, sumFmt, style = CellStyle(bold = true)))
            curRow++
        }
        val grandFmt = formatRawNumber(grandSum)
        out.add(CellEntry(curRow, groupCol, "Grand Total", "Grand Total", style = CellStyle(bold = true)))
        out.add(CellEntry(curRow, sumCol, grandFmt, grandFmt, style = CellStyle(bold = true)))

        return sheet.copy(cells = out, rowCount = maxOf(sheet.rowCount, curRow + 20))
    }

    fun findAndReplace(
        sheet: MonoWorksheet,
        query: String,
        replacement: String,
        replaceAll: Boolean
    ): Pair<MonoWorksheet, Int> {
        if (query.isEmpty()) return sheet to 0
        var hits = 0
        val updatedCells = sheet.cells.map { cell ->
            if (!replaceAll && hits > 0) cell
            else if (cell.rawInput.contains(query, ignoreCase = true)) {
                hits++
                val nextRaw = cell.rawInput.replace(query, replacement, ignoreCase = true)
                cell.copy(rawInput = nextRaw)
            } else cell
        }
        return sheet.copy(cells = updatedCells) to hits
    }

    fun shiftRowInsert(sheet: MonoWorksheet, atRow: Int): MonoWorksheet {
        val next = sheet.cells.map { c -> if (c.row >= atRow) c.copy(row = c.row + 1) else c }
        return sheet.copy(cells = next, rowCount = sheet.rowCount + 1)
    }

    fun shiftRowDelete(sheet: MonoWorksheet, atRow: Int): MonoWorksheet {
        val next = sheet.cells.filterNot { it.row == atRow }.map { c -> if (c.row > atRow) c.copy(row = c.row - 1) else c }
        return sheet.copy(cells = next)
    }

    fun shiftColInsert(sheet: MonoWorksheet, atCol: Int): MonoWorksheet {
        val next = sheet.cells.map { c -> if (c.col >= atCol) c.copy(col = c.col + 1) else c }
        return sheet.copy(cells = next, colCount = sheet.colCount + 1)
    }

    fun shiftColDelete(sheet: MonoWorksheet, atCol: Int): MonoWorksheet {
        val next = sheet.cells.filterNot { it.col == atCol }.map { c -> if (c.col > atCol) c.copy(col = c.col - 1) else c }
        return sheet.copy(cells = next)
    }

    fun presetStyle(name: String): CellStyle = when (name) {
        "Header" -> CellStyle(bold = true, backgroundHex = "#1E293B", textColorHex = "#F8FAFC", borderStyle = BorderStyle.THIN, stylePresetName = "Header")
        "Accent" -> CellStyle(bold = true, backgroundHex = "#DBEAFE", textColorHex = "#1E40AF", stylePresetName = "Accent")
        "Total" -> CellStyle(bold = true, borderStyle = BorderStyle.DOUBLE, backgroundHex = "#F1F5F9", textColorHex = "#0F172A", stylePresetName = "Total")
        "Good" -> CellStyle(backgroundHex = "#DCFCE7", textColorHex = "#166534", stylePresetName = "Good")
        "Warning" -> CellStyle(backgroundHex = "#FEF3C7", textColorHex = "#92400E", stylePresetName = "Warning")
        else -> CellStyle()
    }

    fun sheetFromSqliteRows(tableName: String, rows: List<List<String>>): MonoWorksheet {
        val cells = mutableListOf<CellEntry>()
        rows.forEachIndexed { r, row ->
            row.forEachIndexed { c, value ->
                val style = if (r == 0) presetStyle("Header") else CellStyle()
                cells.add(CellEntry(r, c, value, value, style = style))
            }
        }
        return MonoWorksheet(
            name = tableName.take(24),
            rowCount = maxOf(120, rows.size + 30),
            colCount = maxOf(26, (rows.maxOfOrNull { it.size } ?: 5) + 5),
            frozenRows = 1,
            cells = cells
        )
    }
}
