package com.example.monooffice.engines.monosheet

import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.io.OutputStream
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.round
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

sealed class EvalValue {
    data class Num(val value: Double) : EvalValue()
    data class Str(val value: String) : EvalValue()
    data class Bool(val value: Boolean) : EvalValue()
    data class Err(val code: String) : EvalValue()
    data object Empty : EvalValue()

    fun asDouble(): Double? = when (this) {
        is Num -> value
        is Bool -> if (value) 1.0 else 0.0
        is Str -> value.trim().toDoubleOrNull()
        is Empty -> 0.0
        is Err -> null
    }

    fun asString(): String = when (this) {
        is Num -> formatRawNumber(value)
        is Str -> value
        is Bool -> if (value) "TRUE" else "FALSE"
        is Err -> code
        is Empty -> ""
    }

    fun asBoolean(): Boolean? = when (this) {
        is Bool -> value
        is Num -> value != 0.0
        is Str -> when {
            value.equals("TRUE", true) -> true
            value.equals("FALSE", true) -> false
            else -> null
        }
        is Empty -> false
        is Err -> null
    }
}

fun formatRawNumber(n: Double): String {
    if (n.isNaN() || n.isInfinite()) return "#NUM!"
    val rounded = round(n)
    return if (abs(n - rounded) < 1e-10 && abs(n) < 1e15) {
        rounded.toLong().toString()
    } else {
        String.format(Locale.US, "%.6f", n).trimEnd('0').trimEnd('.')
    }
}

data class FormulaAuditIssue(
    val cellRef: String,
    val formula: String,
    val issue: String
)

class FormulaEngine {

    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    private val adapter = moshi.adapter(MonoWorkbook::class.java)

    fun toJson(workbook: MonoWorkbook): String = adapter.toJson(workbook)
    fun fromJson(json: String): MonoWorkbook? = runCatching { adapter.fromJson(json) }.getOrNull()

    fun colIndexToLetter(col: Int): String {
        var n = col
        val sb = StringBuilder()
        while (n >= 0) {
            sb.append(('A' + (n % 26)))
            n = (n / 26) - 1
        }
        return sb.reverse().toString()
    }

    fun cellRefLabel(row: Int, col: Int): String = "${colIndexToLetter(col)}${row + 1}"

    fun parseCellRef(ref: String): Pair<Int, Int>? {
        val cleaned = ref.replace("$", "").trim().uppercase(Locale.US)
        val match = Regex("^([A-Z]+)([1-9][0-9]*)$").matchEntire(cleaned) ?: return null
        val colStr = match.groupValues[1]
        val rowNum = match.groupValues[2].toIntOrNull() ?: return null
        var col = 0
        for (ch in colStr) {
            col = col * 26 + (ch - 'A' + 1)
        }
        return (rowNum - 1) to (col - 1)
    }

    fun shiftFormulaReferences(formula: String, rowDelta: Int, colDelta: Int): String {
        if (!formula.startsWith("=")) return formula
        val regex = Regex("(\\\$?)([A-Z]+)(\\\$?)([1-9][0-9]*)")
        return regex.replace(formula) { m ->
            val colAbs = m.groupValues[1] == "$"
            val colStr = m.groupValues[2]
            val rowAbs = m.groupValues[3] == "$"
            val rowNum = m.groupValues[4].toIntOrNull() ?: return@replace m.value
            val coord = parseCellRef("$colStr$rowNum") ?: return@replace m.value
            val nextRow = if (rowAbs) coord.first else (coord.first + rowDelta).coerceAtLeast(0)
            val nextCol = if (colAbs) coord.second else (coord.second + colDelta).coerceAtLeast(0)
            "${if (colAbs) "$" else ""}${colIndexToLetter(nextCol)}${if (rowAbs) "$" else ""}${nextRow + 1}"
        }
    }

    fun auditFormulas(sheet: MonoWorksheet): List<FormulaAuditIssue> {
        val issues = mutableListOf<FormulaAuditIssue>()
        sheet.cells.forEach { cell ->
            if (cell.errorCode != null) {
                issues.add(
                    FormulaAuditIssue(
                        cellRef = cellRefLabel(cell.row, cell.col),
                        formula = cell.rawInput,
                        issue = "Formula evaluated to ${cell.errorCode}"
                    )
                )
            } else if (cell.rawInput.startsWith("=") && cell.rawInput.contains("/0")) {
                issues.add(
                    FormulaAuditIssue(
                        cellRef = cellRefLabel(cell.row, cell.col),
                        formula = cell.rawInput,
                        issue = "Potential division by zero pattern"
                    )
                )
            }
        }
        return issues
    }

    fun recalculate(workbook: MonoWorkbook): MonoWorkbook {
        val sheetMaps = workbook.sheets.associate { sheet ->
            sheet.name.uppercase(Locale.US) to sheet.cells.associateBy { it.row to it.col }.toMutableMap()
        }
        val cache = mutableMapOf<Triple<String, Int, Int>, EvalValue>()
        val visiting = mutableSetOf<Triple<String, Int, Int>>()

        fun evalCell(sheetName: String, row: Int, col: Int): EvalValue {
            val key = Triple(sheetName.uppercase(Locale.US), row, col)
            cache[key]?.let { return it }
            if (key in visiting) return EvalValue.Err("#CIRC!")

            val cell = sheetMaps[key.first]?.get(row to col) ?: return EvalValue.Empty
            val raw = cell.rawInput
            if (raw.isEmpty()) return EvalValue.Empty

            visiting.add(key)
            val result = if (raw.startsWith("=")) {
                evaluateFormula(
                    raw.substring(1),
                    sheetName,
                    sheetMaps,
                    workbook.namedRanges,
                    workbook.customFunctions,
                    ::evalCell
                )
            } else {
                parseLiteral(raw)
            }
            visiting.remove(key)
            cache[key] = result
            return result
        }

        val updatedSheets = workbook.sheets.map { sheet ->
            val updatedCells = sheet.cells.map { cell ->
                val value = evalCell(sheet.name, cell.row, cell.col)
                val display = formatCellValue(value, cell.style.numberFormat, cell.style.decimalPlaces)
                val err = (value as? EvalValue.Err)?.code
                cell.copy(cachedDisplay = display, errorCode = err)
            }
            sheet.copy(cells = updatedCells)
        }
        return workbook.copy(sheets = updatedSheets)
    }

    private fun parseLiteral(raw: String): EvalValue {
        val trimmed = raw.trim()
        if (trimmed.equals("TRUE", ignoreCase = true)) return EvalValue.Bool(true)
        if (trimmed.equals("FALSE", ignoreCase = true)) return EvalValue.Bool(false)
        if (trimmed.endsWith("%")) {
            trimmed.dropLast(1).toDoubleOrNull()?.let { return EvalValue.Num(it / 100.0) }
        }
        trimmed.removePrefix("$").removePrefix("€").replace(",", "").toDoubleOrNull()?.let {
            return EvalValue.Num(it)
        }
        return EvalValue.Str(raw)
    }

    fun formatCellValue(
        value: EvalValue,
        format: NumberFormatType,
        decimalPlaces: Int? = null
    ): String {
        if (value is EvalValue.Err) return value.code
        if (value is EvalValue.Empty) return ""
        if (value !is EvalValue.Num) return value.asString()
        val n = value.value
        if (decimalPlaces != null && format != NumberFormatType.PERCENT && format != NumberFormatType.DATE) {
            val d = decimalPlaces.coerceIn(0, 8)
            val formatted = String.format(Locale.US, "%.${d}f", n)
            return when (format) {
                NumberFormatType.CURRENCY -> "$$formatted"
                NumberFormatType.CURRENCY_EUR -> "€$formatted"
                NumberFormatType.SCIENTIFIC -> String.format(Locale.US, "%.${d}E", n)
                else -> formatted
            }
        }
        return when (format) {
            NumberFormatType.GENERAL -> formatRawNumber(n)
            NumberFormatType.INTEGER -> round(n).toLong().toString()
            NumberFormatType.DECIMAL_2 -> String.format(Locale.US, "%.2f", n)
            NumberFormatType.CURRENCY -> NumberFormat.getCurrencyInstance(Locale.US).format(n)
            NumberFormatType.CURRENCY_EUR -> "€" + String.format(Locale.US, "%.2f", n)
            NumberFormatType.PERCENT -> String.format(Locale.US, "%.${decimalPlaces?.coerceIn(0, 6) ?: 1}f%%", n * 100.0)
            NumberFormatType.DATE -> {
                val millis = (n.toLong()) * 86_400_000L
                SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(millis))
            }
            NumberFormatType.SCIENTIFIC -> String.format(Locale.US, "%.3E", n)
        }
    }

    private sealed class Token {
        data class Number(val v: Double) : Token()
        data class Text(val v: String) : Token()
        data class Ident(val v: String) : Token()
        data class Op(val v: String) : Token()
        data object LParen : Token()
        data object RParen : Token()
        data object Comma : Token()
        data object Colon : Token()
    }

    private fun tokenize(expr: String): List<Token>? {
        val tokens = mutableListOf<Token>()
        var i = 0
        while (i < expr.length) {
            val c = expr[i]
            when {
                c.isWhitespace() -> i++
                c == '(' -> { tokens.add(Token.LParen); i++ }
                c == ')' -> { tokens.add(Token.RParen); i++ }
                c == ',' -> { tokens.add(Token.Comma); i++ }
                c == ':' -> { tokens.add(Token.Colon); i++ }
                c == '"' -> {
                    i++
                    val sb = StringBuilder()
                    while (i < expr.length && expr[i] != '"') {
                        sb.append(expr[i])
                        i++
                    }
                    if (i >= expr.length) return null
                    i++
                    tokens.add(Token.Text(sb.toString()))
                }
                c in listOf('+', '-', '*', '/', '^', '=', '&') -> {
                    tokens.add(Token.Op(c.toString()))
                    i++
                }
                c == '<' -> {
                    if (i + 1 < expr.length && expr[i + 1] in listOf('=', '>')) {
                        tokens.add(Token.Op(expr.substring(i, i + 2)))
                        i += 2
                    } else {
                        tokens.add(Token.Op("<"))
                        i++
                    }
                }
                c == '>' -> {
                    if (i + 1 < expr.length && expr[i + 1] == '=') {
                        tokens.add(Token.Op(">="))
                        i += 2
                    } else {
                        tokens.add(Token.Op(">"))
                        i++
                    }
                }
                c.isDigit() || c == '.' -> {
                    val start = i
                    while (i < expr.length && (expr[i].isDigit() || expr[i] == '.')) i++
                    val num = expr.substring(start, i).toDoubleOrNull() ?: return null
                    tokens.add(Token.Number(num))
                }
                c.isLetter() || c == '$' || c == '_' -> {
                    val start = i
                    while (i < expr.length && (expr[i].isLetterOrDigit() || expr[i] in listOf('$', '_', '!'))) i++
                    tokens.add(Token.Ident(expr.substring(start, i)))
                }
                else -> return null
            }
        }
        return tokens
    }

    private fun expandNamedRanges(
        expr: String,
        namedRanges: Map<String, String>
    ): String {
        if (namedRanges.isEmpty()) return expr
        var out = expr
        namedRanges.entries.sortedByDescending { it.key.length }.forEach { (name, target) ->
            if (name.isNotBlank()) {
                out = out.replace(Regex("(?i)\\b${Regex.escape(name.trim())}\\b"), target.trim())
            }
        }
        return out
    }

    private fun evaluateFormula(
        expr: String,
        currentSheet: String,
        sheets: Map<String, Map<Pair<Int, Int>, CellEntry>>,
        namedRanges: Map<String, String>,
        customFunctions: Map<String, String>,
        evalCell: (String, Int, Int) -> EvalValue
    ): EvalValue {
        val resolvedExpr = expandNamedRanges(expr, namedRanges)
        val tokens = tokenize(resolvedExpr) ?: return EvalValue.Err("#SYNTAX!")
        if (tokens.isEmpty()) return EvalValue.Err("#SYNTAX!")
        var pos = 0

        fun peek(): Token? = tokens.getOrNull(pos)
        fun next(): Token? = tokens.getOrNull(pos++)

        fun resolveRef(ident: String): Pair<String, Pair<Int, Int>>? {
            val parts = ident.split('!')
            return if (parts.size == 2) {
                val coord = parseCellRef(parts[1]) ?: return null
                parts[0] to coord
            } else {
                val coord = parseCellRef(ident) ?: return null
                currentSheet to coord
            }
        }

        fun expandRange(startIdent: String, endIdent: String): List<EvalValue>? {
            val a = resolveRef(startIdent) ?: return null
            val b = resolveRef(endIdent) ?: return null
            val sheet = a.first
            val r1 = minOf(a.second.first, b.second.first)
            val r2 = maxOf(a.second.first, b.second.first)
            val c1 = minOf(a.second.second, b.second.second)
            val c2 = maxOf(a.second.second, b.second.second)
            val list = mutableListOf<EvalValue>()
            for (r in r1..r2) {
                for (c in c1..c2) {
                    list.add(evalCell(sheet, r, c))
                }
            }
            return list
        }

        fun parseRangeMatrix(startIdent: String, endIdent: String): List<List<EvalValue>>? {
            val a = resolveRef(startIdent) ?: return null
            val b = resolveRef(endIdent) ?: return null
            val sheet = a.first
            val r1 = minOf(a.second.first, b.second.first)
            val r2 = maxOf(a.second.first, b.second.first)
            val c1 = minOf(a.second.second, b.second.second)
            val c2 = maxOf(a.second.second, b.second.second)
            return (r1..r2).map { r -> (c1..c2).map { c -> evalCell(sheet, r, c) } }
        }

        lateinit var parseComparison: () -> EvalValue

        fun consumeRangeTokenOrExpr(): List<EvalValue> {
            val t1 = peek()
            val t2 = tokens.getOrNull(pos + 1)
            val t3 = tokens.getOrNull(pos + 2)
            return if (t1 is Token.Ident && t2 == Token.Colon && t3 is Token.Ident) {
                pos += 3
                expandRange(t1.v, t3.v) ?: listOf(EvalValue.Err("#REF!"))
            } else {
                listOf(parseComparison())
            }
        }

        fun parseRawArgsGroups(): List<List<EvalValue>> {
            val groups = mutableListOf<List<EvalValue>>()
            if (peek() == Token.RParen) return groups
            while (true) {
                groups.add(consumeRangeTokenOrExpr())
                if (peek() == Token.Comma) next() else break
            }
            return groups
        }

        fun callFunction(name: String): EvalValue {
            val fn = name.uppercase(Locale.US)
            // Custom workbook formula functions (substitute X / ARG1 with 1st arg)
            customFunctions.entries.firstOrNull { it.key.equals(fn, ignoreCase = true) }?.let { (_, body) ->
                val args = parseRawArgsGroups().flatten()
                if (next() != Token.RParen) return EvalValue.Err("#SYNTAX!")
                var replaced = body.trim().removePrefix("=")
                val xStr = args.firstOrNull()?.asString() ?: "0"
                replaced = replaced.replace(Regex("(?i)\\b(X|ARG1)\\b"), xStr)
                args.forEachIndexed { idx, v ->
                    replaced = replaced.replace(Regex("(?i)\\bARG${idx + 1}\\b"), v.asString())
                }
                return evaluateFormula(replaced, currentSheet, sheets, namedRanges, emptyMap(), evalCell)
            }

            if (fn == "VLOOKUP") {
                val lookup = parseComparison()
                if (next() != Token.Comma) return EvalValue.Err("#VALUE!")
                val t1 = next() as? Token.Ident ?: return EvalValue.Err("#REF!")
                if (next() != Token.Colon) return EvalValue.Err("#REF!")
                val t2 = next() as? Token.Ident ?: return EvalValue.Err("#REF!")
                if (next() != Token.Comma) return EvalValue.Err("#VALUE!")
                val colIdxVal = parseComparison().asDouble()?.toInt() ?: return EvalValue.Err("#VALUE!")
                if (peek() == Token.Comma) {
                    next(); parseComparison()
                }
                if (next() != Token.RParen) return EvalValue.Err("#SYNTAX!")
                val matrix = parseRangeMatrix(t1.v, t2.v) ?: return EvalValue.Err("#REF!")
                if (colIdxVal < 1 || matrix.isEmpty() || colIdxVal > matrix[0].size) return EvalValue.Err("#REF!")
                val target = lookup.asString()
                for (row in matrix) {
                    if (row[0].asString().equals(target, ignoreCase = true)) {
                        return row[colIdxVal - 1]
                    }
                }
                return EvalValue.Err("#N/A")
            }

            if (fn == "HLOOKUP") {
                val lookup = parseComparison()
                if (next() != Token.Comma) return EvalValue.Err("#VALUE!")
                val t1 = next() as? Token.Ident ?: return EvalValue.Err("#REF!")
                if (next() != Token.Colon) return EvalValue.Err("#REF!")
                val t2 = next() as? Token.Ident ?: return EvalValue.Err("#REF!")
                if (next() != Token.Comma) return EvalValue.Err("#VALUE!")
                val rowIdxVal = parseComparison().asDouble()?.toInt() ?: return EvalValue.Err("#VALUE!")
                if (peek() == Token.Comma) {
                    next(); parseComparison()
                }
                if (next() != Token.RParen) return EvalValue.Err("#SYNTAX!")
                val matrix = parseRangeMatrix(t1.v, t2.v) ?: return EvalValue.Err("#REF!")
                if (rowIdxVal < 1 || rowIdxVal > matrix.size || matrix.isEmpty()) return EvalValue.Err("#REF!")
                val target = lookup.asString()
                val colIdx = matrix[0].indexOfFirst { it.asString().equals(target, ignoreCase = true) }
                return if (colIdx >= 0) matrix[rowIdxVal - 1][colIdx] else EvalValue.Err("#N/A")
            }

            if (fn == "INDEX") {
                val t1 = next() as? Token.Ident ?: return EvalValue.Err("#REF!")
                if (next() != Token.Colon) return EvalValue.Err("#REF!")
                val t2 = next() as? Token.Ident ?: return EvalValue.Err("#REF!")
                if (next() != Token.Comma) return EvalValue.Err("#VALUE!")
                val rowIdx = parseComparison().asDouble()?.toInt() ?: return EvalValue.Err("#VALUE!")
                val colIdx = if (peek() == Token.Comma) {
                    next()
                    parseComparison().asDouble()?.toInt() ?: 1
                } else 1
                if (next() != Token.RParen) return EvalValue.Err("#SYNTAX!")
                val matrix = parseRangeMatrix(t1.v, t2.v) ?: return EvalValue.Err("#REF!")
                if (rowIdx !in 1..matrix.size || colIdx !in 1..matrix[0].size) return EvalValue.Err("#REF!")
                return matrix[rowIdx - 1][colIdx - 1]
            }

            val groups = parseRawArgsGroups()
            if (next() != Token.RParen) return EvalValue.Err("#SYNTAX!")
            return evaluateGroupedFunction(fn, groups)
        }

        fun parsePrimary(): EvalValue {
            val tok = next() ?: return EvalValue.Err("#SYNTAX!")
            return when (tok) {
                is Token.Number -> EvalValue.Num(tok.v)
                is Token.Text -> EvalValue.Str(tok.v)
                is Token.LParen -> {
                    val v = parseComparison()
                    if (next() != Token.RParen) EvalValue.Err("#SYNTAX!") else v
                }
                is Token.Ident -> {
                    if (peek() == Token.LParen) {
                        next()
                        callFunction(tok.v)
                    } else if (tok.v.equals("TRUE", true)) {
                        EvalValue.Bool(true)
                    } else if (tok.v.equals("FALSE", true)) {
                        EvalValue.Bool(false)
                    } else {
                        val ref = resolveRef(tok.v) ?: return EvalValue.Err("#NAME?")
                        if (ref.first.uppercase(Locale.US) !in sheets) return EvalValue.Err("#REF!")
                        evalCell(ref.first, ref.second.first, ref.second.second)
                    }
                }
                else -> EvalValue.Err("#SYNTAX!")
            }
        }

        fun parseUnary(): EvalValue {
            val tok = peek()
            if (tok is Token.Op && (tok.v == "-" || tok.v == "+")) {
                next()
                val v = parseUnary()
                if (v is EvalValue.Err) return v
                val d = v.asDouble() ?: return EvalValue.Err("#VALUE!")
                return EvalValue.Num(if (tok.v == "-") -d else d)
            }
            return parsePrimary()
        }

        fun parsePower(): EvalValue {
            var left = parseUnary()
            while (peek() == Token.Op("^")) {
                next()
                val right = parseUnary()
                if (left is EvalValue.Err) return left
                if (right is EvalValue.Err) return right
                val l = left.asDouble() ?: return EvalValue.Err("#VALUE!")
                val r = right.asDouble() ?: return EvalValue.Err("#VALUE!")
                left = EvalValue.Num(l.pow(r))
            }
            return left
        }

        fun parseMulDiv(): EvalValue {
            var left = parsePower()
            while (peek() is Token.Op && (peek() as Token.Op).v in listOf("*", "/")) {
                val op = (next() as Token.Op).v
                val right = parsePower()
                if (left is EvalValue.Err) return left
                if (right is EvalValue.Err) return right
                val l = left.asDouble() ?: return EvalValue.Err("#VALUE!")
                val r = right.asDouble() ?: return EvalValue.Err("#VALUE!")
                left = if (op == "*") EvalValue.Num(l * r)
                else if (r == 0.0) EvalValue.Err("#DIV/0!")
                else EvalValue.Num(l / r)
            }
            return left
        }

        fun parseAddSubConcat(): EvalValue {
            var left = parseMulDiv()
            while (peek() is Token.Op && (peek() as Token.Op).v in listOf("+", "-", "&")) {
                val op = (next() as Token.Op).v
                val right = parseMulDiv()
                if (left is EvalValue.Err) return left
                if (right is EvalValue.Err) return right
                if (op == "&") {
                    left = EvalValue.Str(left.asString() + right.asString())
                } else {
                    val l = left.asDouble() ?: return EvalValue.Err("#VALUE!")
                    val r = right.asDouble() ?: return EvalValue.Err("#VALUE!")
                    left = EvalValue.Num(if (op == "+") l + r else l - r)
                }
            }
            return left
        }

        parseComparison = {
            var left = parseAddSubConcat()
            while (peek() is Token.Op && (peek() as Token.Op).v in listOf("=", "<>", "<", "<=", ">", ">=") && left !is EvalValue.Err) {
                val op = (next() as Token.Op).v
                val right = parseAddSubConcat()
                if (right is EvalValue.Err) {
                    left = right
                    break
                }
                val ln = left.asDouble()
                val rn = right.asDouble()
                val res = if (ln != null && rn != null && left !is EvalValue.Str && right !is EvalValue.Str) {
                    when (op) {
                        "=" -> ln == rn
                        "<>" -> ln != rn
                        "<" -> ln < rn
                        "<=" -> ln <= rn
                        ">" -> ln > rn
                        ">=" -> ln >= rn
                        else -> false
                    }
                } else {
                    val cmp = left.asString().compareTo(right.asString(), ignoreCase = true)
                    when (op) {
                        "=" -> cmp == 0
                        "<>" -> cmp != 0
                        "<" -> cmp < 0
                        "<=" -> cmp <= 0
                        ">" -> cmp > 0
                        ">=" -> cmp >= 0
                        else -> false
                    }
                }
                left = EvalValue.Bool(res)
            }
            left
        }

        val out = parseComparison()
        return if (pos < tokens.size && out !is EvalValue.Err) EvalValue.Err("#SYNTAX!") else out
    }

    private fun evaluateGroupedFunction(fn: String, groups: List<List<EvalValue>>): EvalValue {
        val args = groups.flatten()
        if (fn !in setOf("IFERROR", "IF", "IFS", "XLOOKUP", "ISBLANK", "ISNUMBER")) {
            args.firstOrNull { it is EvalValue.Err }?.let { return it }
        }
        val nums = args.mapNotNull {
            when (it) {
                is EvalValue.Num -> it.value
                is EvalValue.Bool -> if (it.value) 1.0 else 0.0
                else -> null
            }
        }
        return when (fn) {
            "SUM" -> EvalValue.Num(nums.sum())
            "PRODUCT" -> EvalValue.Num(if (nums.isEmpty()) 0.0 else nums.reduce { a, b -> a * b })
            "AVERAGE" -> if (nums.isEmpty()) EvalValue.Err("#DIV/0!") else EvalValue.Num(nums.average())
            "MIN" -> EvalValue.Num(nums.minOrNull() ?: 0.0)
            "MAX" -> EvalValue.Num(nums.maxOrNull() ?: 0.0)
            "MEDIAN" -> {
                if (nums.isEmpty()) EvalValue.Err("#NUM!")
                else {
                    val s = nums.sorted()
                    val m = s.size / 2
                    EvalValue.Num(if (s.size % 2 == 0) (s[m - 1] + s[m]) / 2.0 else s[m])
                }
            }
            "STDEV" -> {
                if (nums.size < 2) EvalValue.Err("#DIV/0!")
                else {
                    val mean = nums.average()
                    val variance = nums.sumOf { (it - mean).pow(2) } / (nums.size - 1)
                    EvalValue.Num(sqrt(variance))
                }
            }
            "VAR" -> {
                if (nums.size < 2) EvalValue.Err("#DIV/0!")
                else {
                    val mean = nums.average()
                    EvalValue.Num(nums.sumOf { (it - mean).pow(2) } / (nums.size - 1))
                }
            }
            "LARGE" -> {
                val range = groups.getOrNull(0)?.mapNotNull { it.asDouble() }?.sortedDescending() ?: return EvalValue.Err("#VALUE!")
                val k = groups.getOrNull(1)?.firstOrNull()?.asDouble()?.toInt() ?: return EvalValue.Err("#VALUE!")
                if (k !in 1..range.size) EvalValue.Err("#NUM!") else EvalValue.Num(range[k - 1])
            }
            "SMALL" -> {
                val range = groups.getOrNull(0)?.mapNotNull { it.asDouble() }?.sorted() ?: return EvalValue.Err("#VALUE!")
                val k = groups.getOrNull(1)?.firstOrNull()?.asDouble()?.toInt() ?: return EvalValue.Err("#VALUE!")
                if (k !in 1..range.size) EvalValue.Err("#NUM!") else EvalValue.Num(range[k - 1])
            }
            "COUNT" -> EvalValue.Num(nums.size.toDouble())
            "COUNTA" -> EvalValue.Num(args.count { it !is EvalValue.Empty && it.asString().isNotEmpty() }.toDouble())
            "COUNTIF" -> {
                if (groups.size < 2) EvalValue.Err("#VALUE!")
                else {
                    val range = groups[0]
                    val criteria = groups[1].firstOrNull()?.asString().orEmpty()
                    EvalValue.Num(range.count { matchesCriteria(it, criteria) }.toDouble())
                }
            }
            "COUNTIFS" -> {
                if (groups.size < 2 || groups.size % 2 != 0) return EvalValue.Err("#VALUE!")
                val len = groups[0].size
                var count = 0
                for (i in 0 until len) {
                    var ok = true
                    var p = 0
                    while (p < groups.size) {
                        val r = groups[p]
                        val c = groups[p + 1].firstOrNull()?.asString().orEmpty()
                        if (i >= r.size || !matchesCriteria(r[i], c)) { ok = false; break }
                        p += 2
                    }
                    if (ok) count++
                }
                EvalValue.Num(count.toDouble())
            }
            "SUMIF" -> {
                if (groups.size < 2) return EvalValue.Err("#VALUE!")
                val condRange = groups[0]
                val criteria = groups[1].firstOrNull()?.asString().orEmpty()
                val sumRange = groups.getOrNull(2) ?: condRange
                var total = 0.0
                condRange.forEachIndexed { idx, v ->
                    if (matchesCriteria(v, criteria)) {
                        total += sumRange.getOrNull(idx)?.asDouble() ?: 0.0
                    }
                }
                EvalValue.Num(total)
            }
            "AVERAGEIF" -> {
                if (groups.size < 2) return EvalValue.Err("#VALUE!")
                val condRange = groups[0]
                val criteria = groups[1].firstOrNull()?.asString().orEmpty()
                val sumRange = groups.getOrNull(2) ?: condRange
                val matched = mutableListOf<Double>()
                condRange.forEachIndexed { idx, v ->
                    if (matchesCriteria(v, criteria)) {
                        sumRange.getOrNull(idx)?.asDouble()?.let { matched.add(it) }
                    }
                }
                if (matched.isEmpty()) EvalValue.Err("#DIV/0!") else EvalValue.Num(matched.average())
            }
            "SUMIFS" -> {
                if (groups.size < 3 || (groups.size - 1) % 2 != 0) return EvalValue.Err("#VALUE!")
                val sumRange = groups[0]
                var total = 0.0
                sumRange.forEachIndexed { i, sv ->
                    var ok = true
                    var p = 1
                    while (p < groups.size) {
                        val cr = groups[p]
                        val crit = groups[p + 1].firstOrNull()?.asString().orEmpty()
                        if (i >= cr.size || !matchesCriteria(cr[i], crit)) { ok = false; break }
                        p += 2
                    }
                    if (ok) total += sv.asDouble() ?: 0.0
                }
                EvalValue.Num(total)
            }
            "MATCH" -> {
                if (groups.size < 2) return EvalValue.Err("#VALUE!")
                val lookup = groups[0].firstOrNull()?.asString().orEmpty()
                val array = groups[1]
                val idx = array.indexOfFirst { it.asString().equals(lookup, ignoreCase = true) }
                if (idx >= 0) EvalValue.Num((idx + 1).toDouble()) else EvalValue.Err("#N/A")
            }
            "XLOOKUP" -> {
                if (groups.size < 3) return EvalValue.Err("#VALUE!")
                val lookup = groups[0].firstOrNull()?.asString().orEmpty()
                val lookupArr = groups[1]
                val returnArr = groups[2]
                val notFound = groups.getOrNull(3)?.firstOrNull() ?: EvalValue.Err("#N/A")
                val idx = lookupArr.indexOfFirst { it.asString().equals(lookup, ignoreCase = true) }
                if (idx in returnArr.indices) returnArr[idx] else notFound
            }
            "ABS" -> EvalValue.Num(abs(args.firstOrNull()?.asDouble() ?: return EvalValue.Err("#VALUE!")))
            "ROUND" -> {
                val v = args.getOrNull(0)?.asDouble() ?: return EvalValue.Err("#VALUE!")
                val d = args.getOrNull(1)?.asDouble()?.toInt() ?: 0
                val f = 10.0.pow(d)
                EvalValue.Num(round(v * f) / f)
            }
            "ROUNDUP" -> {
                val v = args.getOrNull(0)?.asDouble() ?: return EvalValue.Err("#VALUE!")
                val d = args.getOrNull(1)?.asDouble()?.toInt() ?: 0
                val f = 10.0.pow(d)
                EvalValue.Num(ceil(v * f) / f)
            }
            "ROUNDDOWN", "INT" -> {
                val v = args.getOrNull(0)?.asDouble() ?: return EvalValue.Err("#VALUE!")
                val d = args.getOrNull(1)?.asDouble()?.toInt() ?: 0
                val f = 10.0.pow(d)
                EvalValue.Num(floor(v * f) / f)
            }
            "MOD" -> {
                val a = args.getOrNull(0)?.asDouble() ?: return EvalValue.Err("#VALUE!")
                val b = args.getOrNull(1)?.asDouble() ?: return EvalValue.Err("#VALUE!")
                if (b == 0.0) EvalValue.Err("#DIV/0!") else EvalValue.Num(a % b)
            }
            "POWER" -> {
                val a = args.getOrNull(0)?.asDouble() ?: return EvalValue.Err("#VALUE!")
                val b = args.getOrNull(1)?.asDouble() ?: return EvalValue.Err("#VALUE!")
                EvalValue.Num(a.pow(b))
            }
            "SQRT" -> {
                val a = args.getOrNull(0)?.asDouble() ?: return EvalValue.Err("#VALUE!")
                if (a < 0) EvalValue.Err("#NUM!") else EvalValue.Num(sqrt(a))
            }
            "PI" -> EvalValue.Num(Math.PI)
            "SIN" -> EvalValue.Num(sin(args.firstOrNull()?.asDouble() ?: return EvalValue.Err("#VALUE!")))
            "COS" -> EvalValue.Num(cos(args.firstOrNull()?.asDouble() ?: return EvalValue.Err("#VALUE!")))
            "TAN" -> EvalValue.Num(tan(args.firstOrNull()?.asDouble() ?: return EvalValue.Err("#VALUE!")))
            "LOG" -> {
                val a = args.getOrNull(0)?.asDouble() ?: return EvalValue.Err("#VALUE!")
                if (a <= 0) EvalValue.Err("#NUM!") else EvalValue.Num(log10(a))
            }
            "LN" -> {
                val a = args.getOrNull(0)?.asDouble() ?: return EvalValue.Err("#VALUE!")
                if (a <= 0) EvalValue.Err("#NUM!") else EvalValue.Num(ln(a))
            }
            "EXP" -> EvalValue.Num(exp(args.firstOrNull()?.asDouble() ?: return EvalValue.Err("#VALUE!")))
            "ISBLANK" -> EvalValue.Bool(args.firstOrNull() is EvalValue.Empty || args.firstOrNull()?.asString().isNullOrEmpty())
            "ISNUMBER" -> EvalValue.Bool(args.firstOrNull() is EvalValue.Num)
            "IF" -> {
                if (args.size < 2) return EvalValue.Err("#VALUE!")
                val condVal = args[0]
                if (condVal is EvalValue.Err) return condVal
                val cond = condVal.asBoolean() ?: return EvalValue.Err("#VALUE!")
                if (cond) args[1] else args.getOrNull(2) ?: EvalValue.Bool(false)
            }
            "IFS" -> {
                var i = 0
                while (i + 1 < args.size) {
                    val cond = args[i].asBoolean() ?: return EvalValue.Err("#VALUE!")
                    if (cond) return args[i + 1]
                    i += 2
                }
                EvalValue.Err("#N/A")
            }
            "IFERROR" -> {
                val first = args.getOrNull(0) ?: return EvalValue.Err("#VALUE!")
                if (first is EvalValue.Err) args.getOrNull(1) ?: EvalValue.Str("") else first
            }
            "AND" -> {
                val bools = args.mapNotNull { it.asBoolean() }
                if (bools.isEmpty()) EvalValue.Err("#VALUE!") else EvalValue.Bool(bools.all { it })
            }
            "OR" -> {
                val bools = args.mapNotNull { it.asBoolean() }
                if (bools.isEmpty()) EvalValue.Err("#VALUE!") else EvalValue.Bool(bools.any { it })
            }
            "NOT" -> EvalValue.Bool(!(args.firstOrNull()?.asBoolean() ?: return EvalValue.Err("#VALUE!")))
            "XOR" -> {
                val bools = args.mapNotNull { it.asBoolean() }
                if (bools.isEmpty()) EvalValue.Err("#VALUE!") else EvalValue.Bool(bools.count { it } % 2 == 1)
            }
            "LEN" -> EvalValue.Num((args.firstOrNull()?.asString()?.length ?: 0).toDouble())
            "TRIM" -> EvalValue.Str(args.firstOrNull()?.asString()?.trim()?.replace(Regex("\\s+"), " ") ?: "")
            "UPPER" -> EvalValue.Str(args.firstOrNull()?.asString()?.uppercase(Locale.US) ?: "")
            "LOWER" -> EvalValue.Str(args.firstOrNull()?.asString()?.lowercase(Locale.US) ?: "")
            "PROPER" -> EvalValue.Str(
                (args.firstOrNull()?.asString() ?: "").split(Regex("\\s+"))
                    .joinToString(" ") { w -> w.lowercase(Locale.US).replaceFirstChar { it.titlecase(Locale.US) } }
            )
            "CONCAT" -> EvalValue.Str(args.joinToString("") { it.asString() })
            "TEXTJOIN" -> {
                val delim = groups.getOrNull(0)?.firstOrNull()?.asString() ?: ""
                val ignoreEmpty = groups.getOrNull(1)?.firstOrNull()?.asBoolean() ?: true
                val items = groups.drop(2).flatten().map { it.asString() }
                EvalValue.Str(items.filter { !ignoreEmpty || it.isNotEmpty() }.joinToString(delim))
            }
            "SUBSTITUTE" -> {
                val text = args.getOrNull(0)?.asString() ?: ""
                val old = args.getOrNull(1)?.asString() ?: ""
                val newStr = args.getOrNull(2)?.asString() ?: ""
                EvalValue.Str(if (old.isEmpty()) text else text.replace(old, newStr))
            }
            "FIND" -> {
                val needle = args.getOrNull(0)?.asString() ?: ""
                val haystack = args.getOrNull(1)?.asString() ?: ""
                val start = ((args.getOrNull(2)?.asDouble()?.toInt() ?: 1) - 1).coerceAtLeast(0)
                val idx = haystack.indexOf(needle, startIndex = start)
                if (idx >= 0) EvalValue.Num((idx + 1).toDouble()) else EvalValue.Err("#VALUE!")
            }
            "LEFT" -> EvalValue.Str((args.getOrNull(0)?.asString() ?: "").take((args.getOrNull(1)?.asDouble()?.toInt() ?: 1).coerceAtLeast(0)))
            "RIGHT" -> EvalValue.Str((args.getOrNull(0)?.asString() ?: "").takeLast((args.getOrNull(1)?.asDouble()?.toInt() ?: 1).coerceAtLeast(0)))
            "MID" -> {
                val s = args.getOrNull(0)?.asString() ?: ""
                val start = (args.getOrNull(1)?.asDouble()?.toInt() ?: 1) - 1
                val len = args.getOrNull(2)?.asDouble()?.toInt() ?: 0
                if (start < 0 || start >= s.length) EvalValue.Str("")
                else EvalValue.Str(s.substring(start, (start + len).coerceAtMost(s.length)))
            }
            "TODAY", "NOW" -> EvalValue.Num((System.currentTimeMillis() / 86_400_000L).toDouble())
            "DATE" -> {
                val y = args.getOrNull(0)?.asDouble()?.toInt() ?: 1970
                val m = (args.getOrNull(1)?.asDouble()?.toInt() ?: 1) - 1
                val d = args.getOrNull(2)?.asDouble()?.toInt() ?: 1
                val cal = Calendar.getInstance().apply { set(y, m, d, 0, 0, 0) }
                EvalValue.Num((cal.timeInMillis / 86_400_000L).toDouble())
            }
            "TIME" -> {
                val h = args.getOrNull(0)?.asDouble()?.toInt() ?: 0
                val m = args.getOrNull(1)?.asDouble()?.toInt() ?: 0
                val s = args.getOrNull(2)?.asDouble()?.toInt() ?: 0
                EvalValue.Num((h * 3600 + m * 60 + s) / 86400.0)
            }
            "YEAR" -> {
                val days = args.firstOrNull()?.asDouble()?.toLong() ?: return EvalValue.Err("#VALUE!")
                val cal = Calendar.getInstance().apply { timeInMillis = days * 86_400_000L }
                EvalValue.Num(cal.get(Calendar.YEAR).toDouble())
            }
            "MONTH" -> {
                val days = args.firstOrNull()?.asDouble()?.toLong() ?: return EvalValue.Err("#VALUE!")
                val cal = Calendar.getInstance().apply { timeInMillis = days * 86_400_000L }
                EvalValue.Num((cal.get(Calendar.MONTH) + 1).toDouble())
            }
            "DAY" -> {
                val days = args.firstOrNull()?.asDouble()?.toLong() ?: return EvalValue.Err("#VALUE!")
                val cal = Calendar.getInstance().apply { timeInMillis = days * 86_400_000L }
                EvalValue.Num(cal.get(Calendar.DAY_OF_MONTH).toDouble())
            }
            "DATEDIF" -> {
                val d1 = args.getOrNull(0)?.asDouble() ?: return EvalValue.Err("#VALUE!")
                val d2 = args.getOrNull(1)?.asDouble() ?: return EvalValue.Err("#VALUE!")
                val unit = args.getOrNull(2)?.asString()?.uppercase(Locale.US) ?: "D"
                val diffDays = d2 - d1
                when (unit) {
                    "M" -> EvalValue.Num(floor(diffDays / 30.4375))
                    "Y" -> EvalValue.Num(floor(diffDays / 365.25))
                    else -> EvalValue.Num(diffDays)
                }
            }
            "PMT" -> {
                val rate = args.getOrNull(0)?.asDouble() ?: return EvalValue.Err("#VALUE!")
                val nper = args.getOrNull(1)?.asDouble() ?: return EvalValue.Err("#VALUE!")
                val pv = args.getOrNull(2)?.asDouble() ?: return EvalValue.Err("#VALUE!")
                if (nper == 0.0) EvalValue.Err("#DIV/0!")
                else if (rate == 0.0) EvalValue.Num(-pv / nper)
                else EvalValue.Num(-pv * (rate * (1 + rate).pow(nper)) / ((1 + rate).pow(nper) - 1))
            }
            "FV" -> {
                val rate = args.getOrNull(0)?.asDouble() ?: return EvalValue.Err("#VALUE!")
                val nper = args.getOrNull(1)?.asDouble() ?: return EvalValue.Err("#VALUE!")
                val pmt = args.getOrNull(2)?.asDouble() ?: return EvalValue.Err("#VALUE!")
                val pv = args.getOrNull(3)?.asDouble() ?: 0.0
                if (rate == 0.0) EvalValue.Num(-(pv + pmt * nper))
                else EvalValue.Num(-pv * (1 + rate).pow(nper) - pmt * (((1 + rate).pow(nper) - 1) / rate))
            }
            "PV" -> {
                val rate = args.getOrNull(0)?.asDouble() ?: return EvalValue.Err("#VALUE!")
                val nper = args.getOrNull(1)?.asDouble() ?: return EvalValue.Err("#VALUE!")
                val pmt = args.getOrNull(2)?.asDouble() ?: return EvalValue.Err("#VALUE!")
                if (rate == 0.0) EvalValue.Num(-pmt * nper)
                else EvalValue.Num(-pmt * (1 - (1 + rate).pow(-nper)) / rate)
            }
            "NPV" -> {
                val rate = args.getOrNull(0)?.asDouble() ?: return EvalValue.Err("#VALUE!")
                val flows = args.drop(1).mapNotNull { it.asDouble() }
                var sum = 0.0
                flows.forEachIndexed { idx, cf -> sum += cf / (1.0 + rate).pow(idx + 1) }
                EvalValue.Num(sum)
            }
            "RATE" -> {
                val nper = args.getOrNull(0)?.asDouble() ?: return EvalValue.Err("#VALUE!")
                val pmt = args.getOrNull(1)?.asDouble() ?: return EvalValue.Err("#VALUE!")
                val pv = args.getOrNull(2)?.asDouble() ?: return EvalValue.Err("#VALUE!")
                if (nper <= 0 || pv == 0.0) return EvalValue.Err("#NUM!")
                var r = 0.05
                repeat(20) {
                    val f = pv * r + pmt * (1 - (1 + r).pow(-nper))
                    val df = pv + pmt * nper * (1 + r).pow(-nper - 1)
                    if (abs(df) > 1e-9) r -= f / df
                }
                EvalValue.Num(r)
            }
            else -> EvalValue.Err("#NAME?")
        }
    }

    private fun matchesCriteria(value: EvalValue, criteria: String): Boolean {
        val c = criteria.trim()
        val num = value.asDouble()
        if (num != null) {
            return when {
                c.startsWith(">=") -> c.drop(2).toDoubleOrNull()?.let { num >= it } ?: false
                c.startsWith("<=") -> c.drop(2).toDoubleOrNull()?.let { num <= it } ?: false
                c.startsWith("<>") -> c.drop(2).toDoubleOrNull()?.let { num != it } ?: false
                c.startsWith(">") -> c.drop(1).toDoubleOrNull()?.let { num > it } ?: false
                c.startsWith("<") -> c.drop(1).toDoubleOrNull()?.let { num < it } ?: false
                c.startsWith("=") -> c.drop(1).toDoubleOrNull()?.let { num == it } ?: false
                else -> c.toDoubleOrNull()?.let { num == it } ?: value.asString().equals(c, true)
            }
        }
        return value.asString().equals(c, ignoreCase = true)
    }

    fun exportCsv(sheet: MonoWorksheet, delimiter: Char = ','): String {
        val map = sheet.cells.associateBy { it.row to it.col }
        val maxRow = sheet.cells.maxOfOrNull { it.row } ?: 0
        val maxCol = sheet.cells.maxOfOrNull { it.col } ?: 0
        val sb = StringBuilder()
        for (r in 0..maxRow) {
            val rowVals = (0..maxCol).map { c ->
                val v = map[r to c]?.cachedDisplay ?: ""
                if (v.contains(delimiter) || v.contains('"') || v.contains('\n')) {
                    "\"${v.replace("\"", "\"\"")}\""
                } else v
            }
            sb.append(rowVals.joinToString(delimiter.toString())).append('\n')
        }
        return sb.toString()
    }

    fun importCsv(title: String, csv: String, delimiter: Char = ','): MonoWorkbook {
        val lines = csv.replace("\r\n", "\n").split('\n').filter { it.isNotEmpty() }
        val entries = mutableListOf<CellEntry>()
        lines.forEachIndexed { r, line ->
            val cols = parseCsvLine(line, delimiter)
            cols.forEachIndexed { c, value ->
                if (value.isNotEmpty()) {
                    entries.add(CellEntry(row = r, col = c, rawInput = value, cachedDisplay = value))
                }
            }
        }
        val wb = MonoWorkbook(
            id = java.util.UUID.randomUUID().toString(),
            title = title,
            sheets = listOf(
                MonoWorksheet(
                    name = "Sheet1",
                    rowCount = maxOf(120, lines.size + 30),
                    colCount = maxOf(26, (entries.maxOfOrNull { it.col } ?: 0) + 10),
                    cells = entries
                )
            )
        )
        return recalculate(wb)
    }

    fun exportToPdf(workbook: MonoWorkbook, outputStream: OutputStream) {
        val sheet = workbook.sheets.getOrNull(workbook.activeSheetIndex) ?: return
        val pdf = PdfDocument()
        val pageWidth = 792 // Landscape Letter
        val pageHeight = 612
        val margin = 32f
        val maxRow = (sheet.cells.maxOfOrNull { it.row } ?: 5).coerceAtMost(sheet.rowCount - 1)
        val maxCol = (sheet.cells.maxOfOrNull { it.col } ?: 5).coerceIn(3, 8)
        val colW = (pageWidth - margin * 2) / (maxCol + 1)
        val rowH = 22f
        val rowsPerPage = ((pageHeight - margin * 2 - 36f) / rowH).toInt().coerceAtLeast(10)
        val map = sheet.cells.associateBy { it.row to it.col }

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 14f; isFakeBoldText = true; color = AndroidColor.BLACK
        }
        val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 10f; color = AndroidColor.BLACK
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 0.8f; color = AndroidColor.GRAY
        }
        val headerBg = Paint().apply {
            style = Paint.Style.FILL; color = AndroidColor.rgb(236, 240, 245)
        }

        var rowStart = 0
        var pageNum = 1
        while (rowStart <= maxRow || pageNum == 1) {
            val page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
            val c = page.canvas
            c.drawText("${workbook.title} — ${sheet.name} (Page $pageNum)", margin, margin + 12f, titlePaint)
            var y = margin + 28f

            val rowEnd = minOf(maxRow, rowStart + rowsPerPage - 1)
            for (r in rowStart..rowEnd) {
                for (col in 0..maxCol) {
                    val x = margin + col * colW
                    if (r == 0) c.drawRect(x, y, x + colW, y + rowH, headerBg)
                    c.drawRect(x, y, x + colW, y + rowH, borderPaint)
                    val entry = map[r to col]
                    val txt = entry?.cachedDisplay.orEmpty().take(18)
                    cellPaint.isFakeBoldText = (r == 0 || entry?.style?.bold == true)
                    c.drawText(txt, x + 4f, y + 15f, cellPaint)
                }
                y += rowH
            }
            pdf.finishPage(page)
            rowStart += rowsPerPage
            pageNum++
            if (rowStart > maxRow) break
        }
        pdf.writeTo(outputStream)
        pdf.close()
    }

    private fun parseCsvLine(line: String, delimiter: Char): List<String> {
        val out = mutableListOf<String>()
        val cur = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            if (ch == '"') {
                if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                    cur.append('"')
                    i++
                } else {
                    inQuotes = !inQuotes
                }
            } else if (ch == delimiter && !inQuotes) {
                out.add(cur.toString())
                cur.clear()
            } else {
                cur.append(ch)
            }
            i++
        }
        out.add(cur.toString())
        return out
    }
}
