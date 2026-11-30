package com.example.monooffice.features.math

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.monooffice.core.designsystem.LocalMonoColors
import com.example.monooffice.core.designsystem.MonoCodeFont
import com.example.monooffice.core.designsystem.MonoSurfaceCard
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

private enum class MathTab(val label: String) {
    CALC("Scientific"),
    GRAPH("Graph y=f(x)"),
    UNITS("Unit Converter")
}

@Composable
fun MathScreen(
    onNavigateBack: () -> Unit
) {
    val colors = LocalMonoColors.current
    BackHandler(onBack = onNavigateBack)

    var tab by remember { mutableStateOf(MathTab.CALC) }
    var expr by remember { mutableStateOf("sin(pi/4) * sqrt(2) + 2^3") }
    var result by remember { mutableStateOf("9") }
    val history = remember { mutableStateListOf<Pair<String, String>>() }

    var graphExpr by remember { mutableStateOf("sin(x) * 2 + 0.2 * x") }
    var unitInput by remember { mutableStateOf("100") }
    var unitCategory by remember { mutableStateOf("Length (km ↔ mi)") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        Surface(color = colors.secondaryBackground, border = BorderStroke(1.dp, colors.border)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onNavigateBack, modifier = Modifier.testTag("math_back_button")) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back", tint = colors.primaryText)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Mono Math", style = MaterialTheme.typography.titleSmall, color = colors.primaryText)
                    Text("Local scientific evaluator & function plotter", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MathTab.entries.forEach { t ->
                FilterChip(selected = tab == t, onClick = { tab = t }, label = { Text(t.label) })
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (tab) {
                MathTab.CALC -> {
                    OutlinedTextField(
                        value = expr,
                        onValueChange = { expr = it },
                        label = { Text("Expression (supports +, -, *, /, ^, sin, cos, tan, sqrt, ln, log, abs, pi, e)") },
                        textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = MonoCodeFont),
                        modifier = Modifier.fillMaxWidth().testTag("math_expr_input")
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Button(
                            onClick = {
                                val v = evalMathExpression(expr, 0.0)
                                result = v?.let { formatMathResult(it) } ?: "Syntax Error"
                                if (v != null) history.add(0, expr to result)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
                            modifier = Modifier.testTag("math_eval_button")
                        ) { Text("Evaluate =") }

                        listOf("sin(", "cos(", "sqrt(", "^", "pi").forEach { sym ->
                            FilterChip(selected = false, onClick = { expr += sym }, label = { Text(sym) })
                        }
                    }

                    MonoSurfaceCard(elevated = true, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text("RESULT", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = result,
                                style = MaterialTheme.typography.headlineMedium.copy(fontFamily = MonoCodeFont),
                                color = colors.primaryText,
                                modifier = Modifier.testTag("math_result_text")
                            )
                        }
                    }

                    if (history.isNotEmpty()) {
                        Text("HISTORY", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                        history.take(10).forEach { (e, r) ->
                            MonoSurfaceCard(onClick = { expr = e; result = r }, modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(e, style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoCodeFont), color = colors.secondaryText)
                                    Text("= $r", style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoCodeFont), color = colors.primaryText)
                                }
                            }
                        }
                    }
                }

                MathTab.GRAPH -> {
                    OutlinedTextField(
                        value = graphExpr,
                        onValueChange = { graphExpr = it },
                        label = { Text("f(x) =") },
                        textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = MonoCodeFont),
                        modifier = Modifier.fillMaxWidth()
                    )
                    MonoSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                        Canvas(modifier = Modifier.fillMaxWidth().height(260.dp).padding(12.dp)) {
                            val w = size.width
                            val h = size.height
                            drawLine(colors.border, Offset(0f, h / 2f), Offset(w, h / 2f), 2f)
                            drawLine(colors.border, Offset(w / 2f, 0f), Offset(w / 2f, h), 2f)

                            val path = Path()
                            var started = false
                            val samples = 160
                            val xRange = 10.0
                            val yRange = 6.0
                            for (i in 0..samples) {
                                val x = -xRange + (2 * xRange * i / samples)
                                val y = evalMathExpression(graphExpr, x)
                                if (y == null || y.isNaN() || y.isInfinite() || abs(y) > 50.0) {
                                    started = false
                                    continue
                                }
                                val px = ((x + xRange) / (2 * xRange)).toFloat() * w
                                val py = (0.5 - y / (2 * yRange)).toFloat() * h
                                if (!started) {
                                    path.moveTo(px, py)
                                    started = true
                                } else {
                                    path.lineTo(px, py)
                                }
                            }
                            drawPath(path, color = colors.accent, style = Stroke(width = 3.dp.toPx()))
                        }
                    }
                }

                MathTab.UNITS -> {
                    val cats = listOf("Length (km ↔ mi)", "Mass (kg ↔ lb)", "Temp (°C ↔ °F)", "Data (MB ↔ MiB)")
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        cats.take(2).forEach { c ->
                            FilterChip(selected = unitCategory == c, onClick = { unitCategory = c }, label = { Text(c) })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        cats.drop(2).forEach { c ->
                            FilterChip(selected = unitCategory == c, onClick = { unitCategory = c }, label = { Text(c) })
                        }
                    }
                    OutlinedTextField(
                        value = unitInput,
                        onValueChange = { unitInput = it },
                        label = { Text("Input Value") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    val v = unitInput.toDoubleOrNull() ?: 0.0
                    val summary = when (unitCategory) {
                        "Length (km ↔ mi)" -> "${formatMathResult(v)} km = ${formatMathResult(v * 0.621371)} mi\n${formatMathResult(v)} mi = ${formatMathResult(v / 0.621371)} km"
                        "Mass (kg ↔ lb)" -> "${formatMathResult(v)} kg = ${formatMathResult(v * 2.20462)} lb\n${formatMathResult(v)} lb = ${formatMathResult(v / 2.20462)} kg"
                        "Temp (°C ↔ °F)" -> "${formatMathResult(v)} °C = ${formatMathResult(v * 9.0 / 5.0 + 32.0)} °F\n${formatMathResult(v)} °F = ${formatMathResult((v - 32.0) * 5.0 / 9.0)} °C"
                        else -> "${formatMathResult(v)} MB = ${formatMathResult(v * 1_000_000.0 / 1_048_576.0)} MiB\n${formatMathResult(v)} MiB = ${formatMathResult(v * 1_048_576.0 / 1_000_000.0)} MB"
                    }
                    MonoSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = summary,
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoCodeFont),
                            color = colors.primaryText,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

private fun formatMathResult(v: Double): String {
    if (v.isNaN() || v.isInfinite()) return "Undefined"
    val rounded = kotlin.math.round(v)
    return if (abs(v - rounded) < 1e-9 && abs(v) < 1e14) rounded.toLong().toString()
    else String.format(Locale.US, "%.6f", v).trimEnd('0').trimEnd('.')
}

fun evalMathExpression(raw: String, xValue: Double): Double? {
    val s = raw.trim()
    if (s.isEmpty()) return null
    var pos = 0

    fun skipWs() { while (pos < s.length && s[pos].isWhitespace()) pos++ }

    lateinit var parseExpr: () -> Double?

    fun parsePrimary(): Double? {
        skipWs()
        if (pos >= s.length) return null
        val c = s[pos]
        if (c == '(') {
            pos++
            val v = parseExpr() ?: return null
            skipWs()
            if (pos >= s.length || s[pos] != ')') return null
            pos++
            return v
        }
        if (c.isDigit() || c == '.') {
            val start = pos
            while (pos < s.length && (s[pos].isDigit() || s[pos] == '.')) pos++
            return s.substring(start, pos).toDoubleOrNull()
        }
        if (c.isLetter()) {
            val start = pos
            while (pos < s.length && s[pos].isLetter()) pos++
            val ident = s.substring(start, pos).lowercase(Locale.US)
            skipWs()
            if (pos < s.length && s[pos] == '(') {
                pos++
                val arg = parseExpr() ?: return null
                skipWs()
                if (pos >= s.length || s[pos] != ')') return null
                pos++
                return when (ident) {
                    "sin" -> sin(arg)
                    "cos" -> cos(arg)
                    "tan" -> tan(arg)
                    "sqrt" -> if (arg < 0) Double.NaN else sqrt(arg)
                    "abs" -> abs(arg)
                    "ln" -> ln(arg)
                    "log" -> log10(arg)
                    else -> null
                }
            }
            return when (ident) {
                "x" -> xValue
                "pi" -> PI
                "e" -> Math.E
                else -> null
            }
        }
        return null
    }

    fun parseUnary(): Double? {
        skipWs()
        if (pos < s.length && (s[pos] == '+' || s[pos] == '-')) {
            val op = s[pos++]
            val v = parseUnary() ?: return null
            return if (op == '-') -v else v
        }
        return parsePrimary()
    }

    fun parsePower(): Double? {
        var left = parseUnary() ?: return null
        skipWs()
        while (pos < s.length && s[pos] == '^') {
            pos++
            val right = parseUnary() ?: return null
            left = left.pow(right)
            skipWs()
        }
        return left
    }

    fun parseMul(): Double? {
        var left = parsePower() ?: return null
        skipWs()
        while (pos < s.length && (s[pos] == '*' || s[pos] == '/')) {
            val op = s[pos++]
            val right = parsePower() ?: return null
            left = if (op == '*') left * right else left / right
            skipWs()
        }
        return left
    }

    parseExpr = {
        var left = parseMul()
        var failed = left == null
        if (!failed) {
            skipWs()
            while (pos < s.length && (s[pos] == '+' || s[pos] == '-')) {
                val op = s[pos++]
                val right = parseMul()
                if (right == null) {
                    failed = true
                    break
                }
                val cur = left!!
                left = if (op == '+') cur + right else cur - right
                skipWs()
            }
        }
        if (failed) null else left
    }

    val out = parseExpr() ?: return null
    skipWs()
    return if (pos == s.length) out else null
}
