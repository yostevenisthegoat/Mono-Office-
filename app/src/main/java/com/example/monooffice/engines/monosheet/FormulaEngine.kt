package com.example.monooffice.engines.monosheet

import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.round
import kotlin.math.sqrt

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
                evaluateFormula(raw.substring(1), sheetName, sheetMaps, ::evalCell)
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
                val display = formatCellValue(value, cell.style.numberFormat)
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
        trimmed.removePrefix("$").replace(",", "").toDoubleOrNull()?.let {
            return EvalValue.Num(it)
        }
        return EvalValue.Str(raw)
    }

    fun formatCellValue(value: EvalValue, format: NumberFormatType): String {
        if (value is EvalValue.Err) return value.code
        if (value is EvalValue.Empty) return ""
        if (value !is EvalValue.Num) return value.asString()
        val n = value.value
        return when (format) {
            NumberFormatType.GENERAL -> formatRawNumber(n)
            NumberFormatType.INTEGER -> round(n).toLong().toString()
            NumberFormatType.DECIMAL_2 -> String.format(Locale.US, "%.2f", n)
            NumberFormatType.CURRENCY -> NumberFormat.getCurrencyInstance(Locale.US).format(n)
            NumberFormatType.PERCENT -> String.format(Locale.US, "%.1f%%", n * 100.0)
            NumberFormatType.DATE -> {
                val millis = (n.toLong()) * 86_400_000L
                SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(millis))
            }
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
                c in listOf('+', '-', '*', '/', '^', '=') -> {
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

    private fun evaluateFormula(
        expr: String,
        currentSheet: String,
        sheets: Map<String, Map<Pair<Int, Int>, CellEntry>>,
        evalCell: (String, Int, Int) -> EvalValue
    ): EvalValue {
        val tokens = tokenize(expr) ?: return EvalValue.Err("#SYNTAX!")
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

        lateinit var parseComparison: () -> EvalValue

        fun parseArgValues(): List<EvalValue> {
            val values = mutableListOf<EvalValue>()
            if (peek() == Token.RParen) return values
            while (true) {
                val t1 = peek()
                val t2 = tokens.getOrNull(pos + 1)
                val t3 = tokens.getOrNull(pos + 2)
                if (t1 is Token.Ident && t2 == Token.Colon && t3 is Token.Ident) {
                    pos += 3
                    val rangeVals = expandRange(t1.v, t3.v)
                    if (rangeVals == null) {
                        values.add(EvalValue.Err("#REF!"))
                    } else {
                        values.addAll(rangeVals)
                    }
                } else {
                    values.add(parseComparison())
                }
                if (peek() == Token.Comma) {
                    next()
                } else {
                    break
                }
            }
            return values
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

        fun callFunction(name: String, rawArgStartPos: Int): EvalValue {
            val fn = name.uppercase(Locale.US)
            if (fn == "VLOOKUP") {
                val lookup = parseComparison()
                if (next() != Token.Comma) return EvalValue.Err("#VALUE!")
                val t1 = next() as? Token.Ident ?: return EvalValue.Err("#REF!")
                if (next() != Token.Colon) return EvalValue.Err("#REF!")
                val t2 = next() as? Token.Ident ?: return EvalValue.Err("#REF!")
                if (next() != Token.Comma) return EvalValue.Err("#VALUE!")
                val colIdxVal = parseComparison().asDouble()?.toInt() ?: return EvalValue.Err("#VALUE!")
                if (peek() == Token.Comma) {
                    next()
                    parseComparison()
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

            val args = parseArgValues()
            if (next() != Token.RParen) return EvalValue.Err("#SYNTAX!")
            return evaluateFunction(fn, args)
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
                        callFunction(tok.v, pos)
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

        fun parseAddSub(): EvalValue {
            var left = parseMulDiv()
            while (peek() is Token.Op && (peek() as Token.Op).v in listOf("+", "-")) {
                val op = (next() as Token.Op).v
                val right = parseMulDiv()
                if (left is EvalValue.Err) return left
                if (right is EvalValue.Err) return right
                val l = left.asDouble() ?: return EvalValue.Err("#VALUE!")
                val r = right.asDouble() ?: return EvalValue.Err("#VALUE!")
                left = EvalValue.Num(if (op == "+") l + r else l - r)
            }
            return left
        }

        parseComparison = {
            var left = parseAddSub()
            while (peek() is Token.Op && (peek() as Token.Op).v in listOf("=", "<>", "<", "<=", ">", ">=") && left !is EvalValue.Err) {
                val op = (next() as Token.Op).v
                val right = parseAddSub()
                if (right is EvalValue.Err) {
                    left = right
                    break
                }
                val ln = left.asDouble()
                val rn = right.asDouble()
                val res = if (ln != null && rn != null) {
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

    private fun evaluateFunction(fn: String, args: List<EvalValue>): EvalValue {
        if (fn != "IFERROR" && fn != "IF") {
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
            "COUNT" -> EvalValue.Num(nums.size.toDouble())
            "COUNTA" -> EvalValue.Num(args.count { it !is EvalValue.Empty && it.asString().isNotEmpty() }.toDouble())
            "COUNTIF" -> {
                if (args.size < 2) EvalValue.Err("#VALUE!")
                else {
                    val criteria = args.last().asString()
                    val range = args.dropLast(1)
                    val matched = range.count { v -> matchesCriteria(v, criteria) }
                    EvalValue.Num(matched.toDouble())
                }
            }
            "ABS" -> {
                val v = args.firstOrNull()?.asDouble() ?: return EvalValue.Err("#VALUE!")
                EvalValue.Num(abs(v))
            }
            "ROUND" -> {
                val v = args.getOrNull(0)?.asDouble() ?: return EvalValue.Err("#VALUE!")
                val digits = args.getOrNull(1)?.asDouble()?.toInt() ?: 0
                val factor = 10.0.pow(digits)
                EvalValue.Num(round(v * factor) / factor)
            }
            "ROUNDUP" -> {
                val v = args.getOrNull(0)?.asDouble() ?: return EvalValue.Err("#VALUE!")
                val digits = args.getOrNull(1)?.asDouble()?.toInt() ?: 0
                val factor = 10.0.pow(digits)
                EvalValue.Num(ceil(v * factor) / factor)
            }
            "ROUNDDOWN", "INT" -> {
                val v = args.getOrNull(0)?.asDouble() ?: return EvalValue.Err("#VALUE!")
                val digits = args.getOrNull(1)?.asDouble()?.toInt() ?: 0
                val factor = 10.0.pow(digits)
                EvalValue.Num(floor(v * factor) / factor)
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
            "IF" -> {
                if (args.size < 2) return EvalValue.Err("#VALUE!")
                val condVal = args[0]
                if (condVal is EvalValue.Err) return condVal
                val cond = condVal.asBoolean() ?: return EvalValue.Err("#VALUE!")
                if (cond) args[1] else args.getOrNull(2) ?: EvalValue.Bool(false)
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
            "NOT" -> {
                val b = args.firstOrNull()?.asBoolean() ?: return EvalValue.Err("#VALUE!")
                EvalValue.Bool(!b)
            }
            "XOR" -> {
                val bools = args.mapNotNull { it.asBoolean() }
                if (bools.isEmpty()) EvalValue.Err("#VALUE!") else EvalValue.Bool(bools.count { it } % 2 == 1)
            }
            "LEN" -> EvalValue.Num((args.firstOrNull()?.asString()?.length ?: 0).toDouble())
            "TRIM" -> EvalValue.Str(args.firstOrNull()?.asString()?.trim()?.replace(Regex("\\s+"), " ") ?: "")
            "UPPER" -> EvalValue.Str(args.firstOrNull()?.asString()?.uppercase(Locale.US) ?: "")
            "LOWER" -> EvalValue.Str(args.firstOrNull()?.asString()?.lowercase(Locale.US) ?: "")
            "CONCAT" -> EvalValue.Str(args.joinToString("") { it.asString() })
            "LEFT" -> {
                val s = args.getOrNull(0)?.asString() ?: ""
                val n = args.getOrNull(1)?.asDouble()?.toInt() ?: 1
                EvalValue.Str(s.take(n.coerceAtLeast(0)))
            }
            "RIGHT" -> {
                val s = args.getOrNull(0)?.asString() ?: ""
                val n = args.getOrNull(1)?.asDouble()?.toInt() ?: 1
                EvalValue.Str(s.takeLast(n.coerceAtLeast(0)))
            }
            "MID" -> {
                val s = args.getOrNull(0)?.asString() ?: ""
                val start = (args.getOrNull(1)?.asDouble()?.toInt() ?: 1) - 1
                val len = args.getOrNull(2)?.asDouble()?.toInt() ?: 0
                if (start < 0 || start >= s.length) EvalValue.Str("")
                else EvalValue.Str(s.substring(start, (start + len).coerceAtMost(s.length)))
            }
            "TODAY", "NOW" -> EvalValue.Num((System.currentTimeMillis() / 86_400_000L).toDouble())
            "PMT" -> {
                val rate = args.getOrNull(0)?.asDouble() ?: return EvalValue.Err("#VALUE!")
                val nper = args.getOrNull(1)?.asDouble() ?: return EvalValue.Err("#VALUE!")
                val pv = args.getOrNull(2)?.asDouble() ?: return EvalValue.Err("#VALUE!")
                if (nper == 0.0) EvalValue.Err("#DIV/0!")
                else if (rate == 0.0) EvalValue.Num(-pv / nper)
                else {
                    val pmt = -pv * (rate * (1 + rate).pow(nper)) / ((1 + rate).pow(nper) - 1)
                    EvalValue.Num(pmt)
                }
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
