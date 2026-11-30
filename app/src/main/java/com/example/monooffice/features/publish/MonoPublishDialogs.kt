package com.example.monooffice.features.publish

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.monooffice.core.database.MonoRepository
import com.example.monooffice.core.database.SuiteRepository
import com.example.monooffice.core.designsystem.LocalMonoColors
import com.example.monooffice.core.designsystem.MonoSurfaceCard
import com.example.monooffice.core.designsystem.MonoTagChip
import com.example.monooffice.core.model.DocumentMetadata
import com.example.monooffice.core.model.MonoDocumentType
import com.example.monooffice.core.security.MonoSecurityHelper
import kotlinx.coroutines.flow.first
import kotlin.math.roundToInt

private val SWATCHES = listOf("#171717", "#FFFFFF", "#2D55E5", "#1E8458", "#B36816", "#B83A44", "#5D42D6", "#F8FAFC", "#EEF2FF", "#ECFDF5", "#FFFBEB")

private fun colorFromHex(hex: String, fallback: Color): Color {
    val clean = hex.trim().removePrefix("#")
    val parsed = when (clean.length) {
        6 -> runCatching { (0xFF000000L or clean.toLong(16)).toInt() }.getOrNull()
        8 -> runCatching { clean.toLong(16).toInt() }.getOrNull()
        else -> null
    }
    return parsed?.let { Color(it) } ?: fallback
}

@Composable
fun PublishTemplateGalleryDialog(
    currentTitle: String,
    onDismiss: () -> Unit,
    onApplyTemplate: (PublishDocument, String) -> Unit
) {
    val colors = LocalMonoColors.current
    val allTemplates = remember { PublishTemplateCatalog.templates() }
    var selectedCategory by remember { mutableStateOf("All") }
    val categories = remember(allTemplates) { listOf("All") + allTemplates.map { it.category }.distinct() }
    val filtered = remember(selectedCategory, allTemplates) {
        if (selectedCategory == "All") allTemplates else allTemplates.filter { it.category == selectedCategory }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Templates Gallery (${allTemplates.size})") },
        text = {
            Column(modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    categories.forEach { cat ->
                        FilterChip(selected = selectedCategory == cat, onClick = { selectedCategory = cat }, label = { Text(cat) })
                    }
                }
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(filtered) { tpl ->
                        val scheme = PublishColorSchemes.find(tpl.schemeId)
                        MonoSurfaceCard(
                            onClick = {
                                onApplyTemplate(tpl.builder(currentTitle.ifBlank { tpl.name }), tpl.name)
                                onDismiss()
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(tpl.name, style = MaterialTheme.typography.titleSmall, color = colors.primaryText)
                                    MonoTagChip(label = tpl.category, accent = colorFromHex(scheme.primaryHex, colors.accent))
                                }
                                Text(tpl.description, style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                                Text(tpl.pageSize.label, style = MaterialTheme.typography.labelSmall, color = colors.accent)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
fun PublishElementInspectorDialog(
    element: PublishElement,
    samePageLinkCandidates: List<PublishElement>,
    onPickImage: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (PublishElement) -> Unit
) {
    val colors = LocalMonoColors.current
    var title by remember { mutableStateOf(element.title) }
    var text by remember { mutableStateOf(element.text) }
    var fontFamily by remember { mutableStateOf(element.fontFamily) }
    var fontSize by remember { mutableFloatStateOf(element.fontSizePt) }
    var bold by remember { mutableStateOf(element.bold) }
    var italic by remember { mutableStateOf(element.italic) }
    var textColor by remember { mutableStateOf(element.textColorHex) }
    var fillColor by remember { mutableStateOf(element.fillHex) }
    var accentColor by remember { mutableStateOf(element.accentHex) }
    var rotation by remember { mutableFloatStateOf(element.rotationDeg) }
    var opacity by remember { mutableFloatStateOf(element.opacity) }
    var cropZoom by remember { mutableFloatStateOf(element.cropZoom) }
    var linkedNextId by remember { mutableStateOf(element.linkedNextId) }
    var tableRaw by remember {
        mutableStateOf(
            element.tableRows.ifEmpty { listOf(listOf("Item", "Price"), listOf("Print", "$24")) }
                .joinToString("\n") { it.joinToString(" | ") }
        )
    }
    var chartLabelsRaw by remember {
        mutableStateOf(element.chartLabels.ifEmpty { listOf("Q1", "Q2", "Q3", "Q4") }.joinToString(", "))
    }
    var chartValuesRaw by remember {
        mutableStateOf(element.chartValues.ifEmpty { listOf(30f, 55f, 70f, 90f) }.joinToString(", ") { it.roundToInt().toString() })
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit ${element.kind.label}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()).imePadding(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Frame Label") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (element.kind == PublishBoxKind.IMAGE) {
                    OutlinedButton(onClick = onPickImage, modifier = Modifier.fillMaxWidth()) {
                        Text(if (element.imagePath.isNullOrBlank()) "Choose Photo from Device" else "Replace Photo")
                    }
                    Text("Crop Zoom: ${"%.1fx".format(cropZoom)}", style = MaterialTheme.typography.labelSmall)
                    Slider(value = cropZoom, onValueChange = { cropZoom = it }, valueRange = 1f..2.5f)
                }

                if (element.kind == PublishBoxKind.TABLE) {
                    OutlinedTextField(
                        value = tableRaw,
                        onValueChange = { tableRaw = it },
                        label = { Text("Rows (columns separated by |)") },
                        minLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else if (element.kind == PublishBoxKind.CHART) {
                    OutlinedTextField(value = text, onValueChange = { text = it }, label = { Text("Chart Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = chartLabelsRaw, onValueChange = { chartLabelsRaw = it }, label = { Text("Labels (comma-separated)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = chartValuesRaw, onValueChange = { chartValuesRaw = it }, label = { Text("Values (comma-separated)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                } else if (element.kind != PublishBoxKind.IMAGE) {
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it },
                        label = { Text("Frame Text (supports {{MergeField}})") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (element.kind == PublishBoxKind.TEXT_BOX || element.kind == PublishBoxKind.LINKED_TEXT_BOX) {
                    Text("Overflow Link Target (Text Flow)", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = linkedNextId == null, onClick = { linkedNextId = null }, label = { Text("None") })
                        samePageLinkCandidates.forEach { cand ->
                            FilterChip(
                                selected = linkedNextId == cand.id,
                                onClick = { linkedNextId = cand.id },
                                label = { Text(cand.title.take(14)) }
                            )
                        }
                    }
                }

                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Sans", "Serif", "Mono").forEach { fam ->
                        FilterChip(selected = fontFamily == fam, onClick = { fontFamily = fam }, label = { Text(fam) })
                    }
                    FilterChip(selected = bold, onClick = { bold = !bold }, label = { Text("B", fontWeight = FontWeight.Bold) })
                    FilterChip(selected = italic, onClick = { italic = !italic }, label = { Text("I") })
                }

                Text("Font Size: ${fontSize.roundToInt()} pt", style = MaterialTheme.typography.labelSmall)
                Slider(value = fontSize, onValueChange = { fontSize = it }, valueRange = 8f..42f)

                Text("Rotation: ${rotation.roundToInt()}°  •  Opacity: ${(opacity * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall)
                Slider(value = rotation, onValueChange = { rotation = it }, valueRange = -45f..45f)
                Slider(value = opacity, onValueChange = { opacity = it }, valueRange = 0.2f..1f)

                Text("Fill Color", style = MaterialTheme.typography.labelSmall)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SWATCHES.forEach { hex ->
                        Surface(
                            onClick = { fillColor = hex },
                            shape = CircleShape,
                            color = colorFromHex(hex, colors.surface),
                            border = BorderStroke(if (fillColor == hex) 2.5.dp else 1.dp, if (fillColor == hex) colors.accent else colors.borderStrong),
                            modifier = Modifier.size(26.dp)
                        ) {}
                    }
                }

                Text("Text Color", style = MaterialTheme.typography.labelSmall)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SWATCHES.take(7).forEach { hex ->
                        Surface(
                            onClick = { textColor = hex },
                            shape = CircleShape,
                            color = colorFromHex(hex, colors.primaryText),
                            border = BorderStroke(if (textColor == hex) 2.5.dp else 1.dp, if (textColor == hex) colors.accent else colors.borderStrong),
                            modifier = Modifier.size(26.dp)
                        ) {}
                    }
                }

                Text("Accent Color", style = MaterialTheme.typography.labelSmall)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SWATCHES.slice(2..6).forEach { hex ->
                        Surface(
                            onClick = { accentColor = hex },
                            shape = CircleShape,
                            color = colorFromHex(hex, colors.accent),
                            border = BorderStroke(if (accentColor == hex) 2.5.dp else 1.dp, if (accentColor == hex) colors.primaryText else colors.borderStrong),
                            modifier = Modifier.size(26.dp)
                        ) {}
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsedRows = if (element.kind == PublishBoxKind.TABLE) {
                        tableRaw.lines().filter { it.isNotBlank() }.map { line -> line.split("|").map { it.trim() } }
                    } else element.tableRows
                    val parsedLabels = if (element.kind == PublishBoxKind.CHART) {
                        chartLabelsRaw.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                    } else element.chartLabels
                    val parsedVals = if (element.kind == PublishBoxKind.CHART) {
                        chartValuesRaw.split(",").mapNotNull { it.trim().toFloatOrNull() }
                    } else element.chartValues
                    onSave(
                        element.copy(
                            title = title.trim().ifEmpty { element.kind.label },
                            text = text,
                            fontFamily = fontFamily,
                            fontSizePt = fontSize,
                            bold = bold,
                            italic = italic,
                            textColorHex = textColor,
                            fillHex = fillColor,
                            accentHex = accentColor,
                            rotationDeg = rotation,
                            opacity = opacity,
                            cropZoom = cropZoom,
                            linkedNextId = linkedNextId,
                            tableRows = parsedRows,
                            chartLabels = parsedLabels,
                            chartValues = parsedVals
                        )
                    )
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
            ) { Text("Apply") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun PublishPageSetupDialog(
    doc: PublishDocument,
    onDismiss: () -> Unit,
    onSave: (PublishDocument) -> Unit
) {
    val colors = LocalMonoColors.current
    var sizePreset by remember { mutableStateOf(doc.pageSize) }
    var customW by remember { mutableStateOf(doc.customWidthPt.roundToInt().toString()) }
    var customH by remember { mutableStateOf(doc.customHeightPt.roundToInt().toString()) }
    var marginPt by remember { mutableFloatStateOf(doc.marginPt) }
    var bleedPt by remember { mutableFloatStateOf(doc.bleedPt) }
    var schemeId by remember { mutableStateOf(doc.colorSchemeId) }
    var fontScheme by remember { mutableStateOf(doc.fontScheme) }
    var headerText by remember { mutableStateOf(doc.masterPage.headerText) }
    var footerText by remember { mutableStateOf(doc.masterPage.footerText) }
    var showPageNumbers by remember { mutableStateOf(doc.masterPage.showPageNumbers) }
    var borderStyle by remember { mutableStateOf(doc.masterPage.borderStyle) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Page Design & Master Page") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()).imePadding(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Page Size", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PublishPageSize.entries.forEach { p ->
                        FilterChip(selected = sizePreset == p, onClick = { sizePreset = p }, label = { Text(p.label) })
                    }
                }
                if (sizePreset == PublishPageSize.CUSTOM) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = customW, onValueChange = { customW = it.filter(Char::isDigit) }, label = { Text("Width (pt)") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = customH, onValueChange = { customH = it.filter(Char::isDigit) }, label = { Text("Height (pt)") }, modifier = Modifier.weight(1f))
                    }
                }

                Text("Margin: ${marginPt.roundToInt()} pt  •  Bleed: ${bleedPt.roundToInt()} pt", style = MaterialTheme.typography.labelSmall)
                Slider(value = marginPt, onValueChange = { marginPt = it }, valueRange = 12f..72f)
                Slider(value = bleedPt, onValueChange = { bleedPt = it }, valueRange = 0f..24f)

                Text("Color Scheme", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PublishColorSchemes.ALL.forEach { sc ->
                        FilterChip(selected = schemeId == sc.id, onClick = { schemeId = sc.id }, label = { Text(sc.name) })
                    }
                }

                Text("Default Font Scheme", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Sans", "Serif", "Mono").forEach { fs ->
                        FilterChip(selected = fontScheme == fs, onClick = { fontScheme = fs }, label = { Text(fs) })
                    }
                }

                HorizontalDivider()
                Text("Master Page & Print Border", style = MaterialTheme.typography.labelMedium, color = colors.primaryText)
                OutlinedTextField(value = headerText, onValueChange = { headerText = it }, label = { Text("Master Header") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = footerText, onValueChange = { footerText = it }, label = { Text("Master Footer") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = showPageNumbers, onCheckedChange = { showPageNumbers = it })
                    Text("Show Page Numbers")
                }
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("NONE", "THIN", "DOUBLE", "ACCENT").forEach { b ->
                        FilterChip(selected = borderStyle == b, onClick = { borderStyle = b }, label = { Text(b) })
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val scheme = PublishColorSchemes.find(schemeId)
                    val updatedElements = if (schemeId != doc.colorSchemeId || fontScheme != doc.fontScheme) {
                        doc.elements.map { el ->
                            el.copy(
                                fontFamily = if (fontScheme != doc.fontScheme) fontScheme else el.fontFamily,
                                accentHex = if (schemeId != doc.colorSchemeId) scheme.primaryHex else el.accentHex
                            )
                        }
                    } else doc.elements
                    onSave(
                        doc.copy(
                            pageSize = sizePreset,
                            customWidthPt = customW.toFloatOrNull() ?: doc.customWidthPt,
                            customHeightPt = customH.toFloatOrNull() ?: doc.customHeightPt,
                            marginPt = marginPt,
                            bleedPt = bleedPt,
                            colorSchemeId = schemeId,
                            fontScheme = fontScheme,
                            elements = updatedElements,
                            masterPage = doc.masterPage.copy(
                                headerText = headerText,
                                footerText = footerText,
                                showPageNumbers = showPageNumbers,
                                borderStyle = borderStyle
                            )
                        )
                    )
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
            ) { Text("Apply") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun PublishPreflightAndSpellDialog(
    doc: PublishDocument,
    onSelectElement: (PublishElement) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalMonoColors.current
    val warnings = remember(doc) { MonoPublishRenderer.runPreflight(doc) }
    val spellIssues = remember(doc) { MonoPublishRenderer.runSpellcheck(doc) }
    var tab by remember { mutableIntStateOf(0) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Design Checker & Proofing") },
        text = {
            Column(modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TabRow(selectedTabIndex = tab) {
                    Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Preflight (${warnings.size})") })
                    Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Spelling (${spellIssues.size})") })
                }
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (tab == 0) {
                        if (warnings.isEmpty()) {
                            item { Text("All frames pass preflight checks (no overflow, contrast, or empty image slots).", color = colors.success, style = MaterialTheme.typography.bodySmall) }
                        } else {
                            items(warnings) { w ->
                                MonoSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                            Text(w.title, style = MaterialTheme.typography.labelMedium, color = if (w.severity == "ERROR") colors.danger else colors.warning)
                                            Text(w.pageLabel, style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                                        }
                                        Text(w.detail, style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                                    }
                                }
                            }
                        }
                    } else {
                        if (spellIssues.isEmpty()) {
                            item { Text("No spelling or grammar issues found.", color = colors.success, style = MaterialTheme.typography.bodySmall) }
                        } else {
                            items(spellIssues) { (el, report) ->
                                MonoSurfaceCard(onClick = { onSelectElement(el); onDismiss() }, modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(el.title, style = MaterialTheme.typography.labelMedium, color = colors.primaryText)
                                        report.spellingIssues.take(4).forEach { sp ->
                                            Text("• \"${sp.word}\" → ${sp.suggestions.joinToString(", ").ifEmpty { "No suggestions" }}", style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                                        }
                                        report.grammarIssues.take(2).forEach { gr ->
                                            Text("• Grammar: ${gr.message}", style = MaterialTheme.typography.bodySmall, color = colors.warning)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
fun PublishMailMergeDialog(
    doc: PublishDocument,
    monoRepository: MonoRepository,
    suiteRepository: SuiteRepository,
    onApplyMerged: (PublishDocument, Int) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalMonoColors.current
    var sourceTab by remember { mutableIntStateOf(0) } // 0=CSV, 1=MonoSheet, 2=MonoData
    var csvText by remember { mutableStateOf("Name,Role,Email,Phone\nAvery Lin,Lead Designer,avery@local.test,555-0101\nJordan Kim,Print Ops,jordan@local.test,555-0102") }
    var sheetDocs by remember { mutableStateOf<List<DocumentMetadata>>(emptyList()) }
    var selectedSheetId by remember { mutableStateOf<String?>(null) }
    var sqliteTables by remember { mutableStateOf<List<String>>(emptyList()) }
    var selectedTable by remember { mutableStateOf<String?>(null) }
    var loadedRecords by remember { mutableStateOf<List<Map<String, String>>>(emptyList()) }

    LaunchedEffect(Unit) {
        val allDocs = monoRepository.activeDocuments.first()
        sheetDocs = allDocs.filter { it.type == MonoDocumentType.SHEETS }
        selectedSheetId = sheetDocs.firstOrNull()?.id
        val tables = suiteRepository.getUserSandboxDb().listTables()
        sqliteTables = tables
        selectedTable = tables.firstOrNull()
    }

    LaunchedEffect(sourceTab, csvText, selectedSheetId, selectedTable) {
        loadedRecords = when (sourceTab) {
            0 -> MonoPublishRenderer.parseCsvRecords(csvText)
            1 -> {
                val wb = selectedSheetId?.let { monoRepository.loadWorkbook(it) }
                if (wb != null) MonoPublishRenderer.extractSheetMailMergeRecords(wb) else emptyList()
            }
            else -> {
                val t = selectedTable
                if (t != null) MonoPublishRenderer.extractSqliteMailMergeRecords(suiteRepository.getUserSandboxDb(), t) else emptyList()
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Local Mail Merge ({{Field}})") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()).imePadding(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TabRow(selectedTabIndex = sourceTab) {
                    Tab(selected = sourceTab == 0, onClick = { sourceTab = 0 }, text = { Text("CSV") })
                    Tab(selected = sourceTab == 1, onClick = { sourceTab = 1 }, text = { Text("MonoSheet") })
                    Tab(selected = sourceTab == 2, onClick = { sourceTab = 2 }, text = { Text("MonoData") })
                }
                when (sourceTab) {
                    0 -> {
                        OutlinedTextField(
                            value = csvText,
                            onValueChange = { csvText = it },
                            label = { Text("CSV Data (First line = headers)") },
                            minLines = 4,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    1 -> {
                        if (sheetDocs.isEmpty()) {
                            Text("No MonoSheet workbooks found.", style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                        } else {
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                sheetDocs.forEach { s ->
                                    FilterChip(selected = selectedSheetId == s.id, onClick = { selectedSheetId = s.id }, label = { Text(s.title) })
                                }
                            }
                        }
                    }
                    2 -> {
                        if (sqliteTables.isEmpty()) {
                            Text("No MonoData SQLite tables found.", style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                        } else {
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                sqliteTables.forEach { t ->
                                    FilterChip(selected = selectedTable == t, onClick = { selectedTable = t }, label = { Text(t) })
                                }
                            }
                        }
                    }
                }

                Text("Ready: ${loadedRecords.size} record(s)", style = MaterialTheme.typography.labelMedium, color = colors.accent)
                loadedRecords.firstOrNull()?.let { first ->
                    Text("Placeholders available: ${first.keys.joinToString(", ") { "{{$it}}" }}", style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = loadedRecords.isNotEmpty(),
                onClick = {
                    val merged = MonoPublishRenderer.applyMailMerge(doc, loadedRecords)
                    onApplyMerged(merged, loadedRecords.size)
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
            ) { Text("Merge ${loadedRecords.size} Copies") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun PublishExportAndSecurityDialog(
    doc: PublishDocument,
    onExportPdf: (includePrintMarks: Boolean) -> Unit,
    onExportPngZip: (includePrintMarks: Boolean) -> Unit,
    onExportMopub: () -> Unit,
    onImportMopub: () -> Unit,
    onPrint: (includePrintMarks: Boolean) -> Unit,
    onUpdatePasswordHash: (String?) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalMonoColors.current
    var includePrintMarks by remember { mutableStateOf(true) }
    var passwordInput by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Publish, Print & Security") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()).imePadding(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = includePrintMarks, onCheckedChange = { includePrintMarks = it })
                    Text("Include Crop Marks, Bleed & Registration Targets", style = MaterialTheme.typography.bodySmall)
                }
                Button(
                    onClick = { onExportPdf(includePrintMarks); onDismiss() },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
                ) { Text("Export Vector PDF") }
                OutlinedButton(onClick = { onExportPngZip(includePrintMarks); onDismiss() }, modifier = Modifier.fillMaxWidth()) {
                    Text("Export High-Res PNG Archive (.zip)")
                }
                OutlinedButton(onClick = { onPrint(includePrintMarks); onDismiss() }, modifier = Modifier.fillMaxWidth()) {
                    Text("Print Publication (Android Print)")
                }
                HorizontalDivider()
                OutlinedButton(onClick = { onExportMopub(); onDismiss() }, modifier = Modifier.fillMaxWidth()) {
                    Text("Save .mopub.zip Project Package")
                }
                OutlinedButton(onClick = { onImportMopub(); onDismiss() }, modifier = Modifier.fillMaxWidth()) {
                    Text("Import .mopub.zip Package")
                }
                HorizontalDivider()
                Text(
                    text = if (doc.passwordHash != null) "Publication Password: Protected" else "Publication Password: None",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (doc.passwordHash != null) colors.success else colors.secondaryText
                )
                OutlinedTextField(
                    value = passwordInput,
                    onValueChange = { passwordInput = it },
                    label = { Text("Set or Clear Password") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        enabled = passwordInput.isNotBlank(),
                        onClick = {
                            onUpdatePasswordHash(MonoSecurityHelper.hashPassword(passwordInput))
                            passwordInput = ""
                        }
                    ) { Text("Lock") }
                    if (doc.passwordHash != null) {
                        OutlinedButton(onClick = { onUpdatePasswordHash(null) }) { Text("Remove Lock") }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}
