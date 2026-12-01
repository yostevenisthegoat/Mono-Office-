package com.example.monooffice.features.writer

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatAlignLeft
import androidx.compose.material.icons.automirrored.outlined.FormatAlignRight
import androidx.compose.material.icons.automirrored.outlined.FormatIndentDecrease
import androidx.compose.material.icons.automirrored.outlined.FormatIndentIncrease
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Comment
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FormatAlignCenter
import androidx.compose.material.icons.outlined.FormatAlignJustify
import androidx.compose.material.icons.outlined.FormatBold
import androidx.compose.material.icons.outlined.FormatClear
import androidx.compose.material.icons.outlined.FormatItalic
import androidx.compose.material.icons.outlined.FormatListNumbered
import androidx.compose.material.icons.outlined.FormatPaint
import androidx.compose.material.icons.outlined.FormatStrikethrough
import androidx.compose.material.icons.outlined.FormatUnderlined
import androidx.compose.material.icons.outlined.HorizontalRule
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.InsertPageBreak
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Spellcheck
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.monooffice.core.designsystem.LocalMonoColors
import com.example.monooffice.core.designsystem.MonoBodyFont
import com.example.monooffice.core.designsystem.MonoCodeFont
import com.example.monooffice.core.designsystem.MonoCollapsibleRibbon
import com.example.monooffice.core.designsystem.MonoDisplayFont
import com.example.monooffice.core.designsystem.MonoSerifFont
import com.example.monooffice.core.designsystem.MonoToolbarToggle
import com.example.monooffice.engines.monodoc.ContentControlType
import com.example.monooffice.engines.monodoc.DocAlignment
import com.example.monooffice.engines.monodoc.DocBlock
import com.example.monooffice.engines.monodoc.DocBlockKind
import com.example.monooffice.engines.monodoc.DocFontFamily
import com.example.monooffice.engines.monodoc.ListStyleType
import com.example.monooffice.engines.monodoc.PageMargins
import com.example.monooffice.engines.monodoc.PageOrientation
import com.example.monooffice.engines.monodoc.PageSizePreset
import com.example.monooffice.engines.monodoc.ParagraphStyleType
import com.example.monooffice.engines.monodoc.RevisionStatus
import com.example.monooffice.engines.monodoc.TextEffectType
import com.example.monooffice.engines.monodoc.TextSpanRun
import com.example.monooffice.engines.monodoc.WriterViewMode

@Composable
fun WriterRibbon(
    state: WriterUiState,
    viewModel: WriterViewModel,
    onOpenHeaderFooter: () -> Unit,
    onInsertImage: () -> Unit,
    onInsertScreenshot: () -> Unit,
    onOpenSpecialInsert: () -> Unit,
    onOpenFootnotes: () -> Unit,
    onOpenWatermark: () -> Unit,
    onOpenMailMerge: () -> Unit,
    onOpenCitations: () -> Unit,
    onOpenTemplatesCompare: () -> Unit,
    onOpenRevisions: () -> Unit,
    onAddComment: () -> Unit,
    onViewComments: () -> Unit,
    onOpenSecurityProps: () -> Unit
) {
    val colors = LocalMonoColors.current
    val context = LocalContext.current
    val doc = state.doc ?: return
    val activeBlock = doc.blocks.firstOrNull { it.id == state.activeBlockId }

    MonoCollapsibleRibbon(
        tabs = WriterRibbonTab.entries,
        activeTab = state.activeTab,
        tabLabel = { it.label },
        accentColor = colors.accent,
        expanded = state.ribbonExpanded,
        onToggleExpanded = { viewModel.toggleRibbonExpanded() },
        onSelectTab = { viewModel.selectTab(it) }
    ) { tab ->
        when (tab) {
            WriterRibbonTab.HOME -> {
                MonoToolbarToggle(Icons.Outlined.ContentCopy, "Copy", false, onClick = { viewModel.copyActiveBlock(cut = false) })
                MonoToolbarToggle(Icons.Outlined.ContentCut, "Cut", false, onClick = { viewModel.copyActiveBlock(cut = true) })
                MonoToolbarToggle(Icons.Outlined.ContentPaste, "Paste", false, onClick = { viewModel.pasteIntoActiveBlock() })
                MonoToolbarToggle(
                    icon = Icons.Outlined.FormatPaint,
                    label = if (state.copiedFormat != null) "Apply Format" else "Format Painter",
                    selected = state.copiedFormat != null,
                    onClick = { if (state.copiedFormat != null) viewModel.applyFormatPainter() else viewModel.captureFormatPainter() }
                )
                MonoToolbarToggle(
                    Icons.Outlined.FormatBold, "Bold", state.activeFormat.bold, testTag = "writer_bold_toggle",
                    onClick = { val t = !state.activeFormat.bold; viewModel.toggleInlineFormat({ it.copy(bold = t) }, { it.copy(bold = t) }) }
                )
                MonoToolbarToggle(
                    Icons.Outlined.FormatItalic, "Italic", state.activeFormat.italic, testTag = "writer_italic_toggle",
                    onClick = { val t = !state.activeFormat.italic; viewModel.toggleInlineFormat({ it.copy(italic = t) }, { it.copy(italic = t) }) }
                )
                MonoToolbarToggle(
                    Icons.Outlined.FormatUnderlined, "Underline", state.activeFormat.underline,
                    onClick = { val t = !state.activeFormat.underline; viewModel.toggleInlineFormat({ it.copy(underline = t) }, { it.copy(underline = t) }) }
                )
                MonoToolbarToggle(
                    Icons.Outlined.FormatStrikethrough, "Strike", state.activeFormat.strikethrough,
                    onClick = { val t = !state.activeFormat.strikethrough; viewModel.toggleInlineFormat({ it.copy(strikethrough = t) }, { it.copy(strikethrough = t) }) }
                )
                FilterChip(
                    selected = state.activeFormat.superscript,
                    onClick = { val t = !state.activeFormat.superscript; viewModel.toggleInlineFormat({ it.copy(superscript = t, subscript = false) }, { it.copy(superscript = t, subscript = false) }) },
                    label = { Text("x²") }
                )
                FilterChip(
                    selected = state.activeFormat.subscript,
                    onClick = { val t = !state.activeFormat.subscript; viewModel.toggleInlineFormat({ it.copy(subscript = t, superscript = false) }, { it.copy(subscript = t, superscript = false) }) },
                    label = { Text("x₂") }
                )
                FilterChip(
                    selected = false,
                    onClick = {
                        val list = DocFontFamily.entries
                        val next = list[(list.indexOf(state.activeFormat.fontFamily) + 1) % list.size]
                        viewModel.toggleInlineFormat({ it.copy(fontFamily = next) }, { it.copy(fontFamily = next) })
                    },
                    label = { Text(state.activeFormat.fontFamily.label.substringBefore(' ')) }
                )
                FilterChip(
                    selected = false,
                    onClick = {
                        val sizes = listOf(11f, 13f, 15f, 18f, 22f, 26f)
                        val curIdx = sizes.indexOfFirst { it >= state.activeFormat.fontSizeSp }
                        val next = sizes[(curIdx + 1) % sizes.size]
                        viewModel.toggleInlineFormat({ it.copy(fontSizeSp = next) }, { it.copy(fontSizeSp = next) })
                    },
                    label = { Text("${state.activeFormat.fontSizeSp.toInt()}pt") }
                )
                FilterChip(
                    selected = state.activeFormat.letterSpacingSp > 0f,
                    onClick = {
                        val next = if (state.activeFormat.letterSpacingSp >= 2f) 0f else state.activeFormat.letterSpacingSp + 1f
                        viewModel.toggleInlineFormat({ it.copy(letterSpacingSp = next) }, { it.copy(letterSpacingSp = next) })
                    },
                    label = { Text("Track:${state.activeFormat.letterSpacingSp.toInt()}") }
                )
                FilterChip(
                    selected = state.activeFormat.effect != TextEffectType.NONE,
                    onClick = {
                        val list = TextEffectType.entries
                        val next = list[(list.indexOf(state.activeFormat.effect) + 1) % list.size]
                        viewModel.toggleInlineFormat({ it.copy(effect = next) }, { it.copy(effect = next) })
                    },
                    label = { Text("Fx:${state.activeFormat.effect.label.substringBefore(' ')}") }
                )
                FilterChip(
                    selected = false,
                    onClick = {
                        val modes = listOf("UPPER", "LOWER", "TITLE", "SENTENCE")
                        val next = modes.first()
                        viewModel.convertActiveCase(next)
                    },
                    label = { Text("UPPER") }
                )
                FilterChip(selected = false, onClick = { viewModel.convertActiveCase("LOWER") }, label = { Text("lower") })
                FilterChip(selected = false, onClick = { viewModel.convertActiveCase("TITLE") }, label = { Text("Title") })
                FilterChip(
                    selected = state.activeFormat.textColorHex != null,
                    onClick = {
                        val palette = listOf(null, "#2D55E5", "#1E8458", "#B36816", "#B83A44", "#7C3AED")
                        val next = palette[(palette.indexOf(state.activeFormat.textColorHex) + 1) % palette.size]
                        viewModel.toggleInlineFormat({ it.copy(textColorHex = next) }, { it.copy(textColorHex = next) })
                    },
                    label = { Text("Color") }
                )
                FilterChip(
                    selected = state.activeFormat.highlightHex != null,
                    onClick = {
                        val hl = listOf(null, "#FEF08A", "#BBF7D0", "#BFDBFE", "#FECACA")
                        val next = hl[(hl.indexOf(state.activeFormat.highlightHex) + 1) % hl.size]
                        viewModel.toggleInlineFormat({ it.copy(highlightHex = next) }, { it.copy(highlightHex = next) })
                    },
                    label = { Text("Highlight") }
                )
                FilterChip(
                    selected = activeBlock?.styleType != ParagraphStyleType.BODY,
                    onClick = {
                        val list = ParagraphStyleType.entries
                        val cur = activeBlock?.styleType ?: ParagraphStyleType.BODY
                        val next = list[(list.indexOf(cur) + 1) % list.size]
                        viewModel.updateActiveParagraph { it.copy(styleType = next) }
                    },
                    label = { Text(activeBlock?.styleType?.label ?: "Normal") }
                )
                MonoToolbarToggle(Icons.AutoMirrored.Outlined.FormatAlignLeft, "Left", activeBlock?.alignment == DocAlignment.LEFT, onClick = { viewModel.updateActiveParagraph { it.copy(alignment = DocAlignment.LEFT) } })
                MonoToolbarToggle(Icons.Outlined.FormatAlignCenter, "Center", activeBlock?.alignment == DocAlignment.CENTER, onClick = { viewModel.updateActiveParagraph { it.copy(alignment = DocAlignment.CENTER) } })
                MonoToolbarToggle(Icons.AutoMirrored.Outlined.FormatAlignRight, "Right", activeBlock?.alignment == DocAlignment.RIGHT, onClick = { viewModel.updateActiveParagraph { it.copy(alignment = DocAlignment.RIGHT) } })
                MonoToolbarToggle(Icons.Outlined.FormatAlignJustify, "Justify", activeBlock?.alignment == DocAlignment.JUSTIFY, onClick = { viewModel.updateActiveParagraph { it.copy(alignment = DocAlignment.JUSTIFY) } })
                FilterChip(
                    selected = false,
                    onClick = {
                        val steps = listOf(1.0f, 1.15f, 1.35f, 1.75f, 2.0f)
                        val cur = activeBlock?.lineSpacing ?: 1.35f
                        val next = steps[(steps.indexOfFirst { it >= cur } + 1) % steps.size]
                        viewModel.updateActiveParagraph { it.copy(lineSpacing = next) }
                    },
                    label = { Text("Line ${activeBlock?.lineSpacing ?: 1.35f}×") }
                )
                MonoToolbarToggle(Icons.AutoMirrored.Outlined.FormatListBulleted, "Bullets", activeBlock?.listStyle == ListStyleType.BULLET, onClick = {
                    val next = if (activeBlock?.listStyle == ListStyleType.BULLET) ListStyleType.NONE else ListStyleType.BULLET
                    viewModel.updateActiveParagraph { it.copy(listStyle = next) }
                })
                MonoToolbarToggle(Icons.Outlined.FormatListNumbered, "Numbered", activeBlock?.listStyle == ListStyleType.NUMBERED, onClick = {
                    val next = if (activeBlock?.listStyle == ListStyleType.NUMBERED) ListStyleType.NONE else ListStyleType.NUMBERED
                    viewModel.updateActiveParagraph { it.copy(listStyle = next) }
                })
                FilterChip(
                    selected = activeBlock?.listStyle == ListStyleType.MULTILEVEL,
                    onClick = {
                        val next = if (activeBlock?.listStyle == ListStyleType.MULTILEVEL) ListStyleType.NONE else ListStyleType.MULTILEVEL
                        viewModel.updateActiveParagraph { it.copy(listStyle = next) }
                    },
                    label = { Text("Multilevel") }
                )
                MonoToolbarToggle(Icons.AutoMirrored.Outlined.FormatIndentIncrease, "Indent+", false, onClick = { viewModel.updateActiveParagraph { it.copy(indentLevel = (it.indentLevel + 1).coerceAtMost(4)) } })
                MonoToolbarToggle(Icons.AutoMirrored.Outlined.FormatIndentDecrease, "Indent-", false, onClick = { viewModel.updateActiveParagraph { it.copy(indentLevel = (it.indentLevel - 1).coerceAtLeast(0)) } })
                FilterChip(
                    selected = activeBlock?.borderEnabled == true,
                    onClick = { viewModel.updateActiveParagraph { it.copy(borderEnabled = !it.borderEnabled) } },
                    label = { Text("¶ Border") }
                )
                FilterChip(
                    selected = activeBlock?.shadingHex != null,
                    onClick = { viewModel.updateActiveParagraph { it.copy(shadingHex = if (it.shadingHex == null) "#EFF6FF" else null) } },
                    label = { Text("¶ Shade") }
                )
                MonoToolbarToggle(Icons.Outlined.FormatClear, "Clear", false, onClick = { viewModel.clearFormatting() })
            }

            WriterRibbonTab.INSERT -> {
                FilterChip(selected = false, onClick = onInsertImage, leadingIcon = { Icon(Icons.Outlined.Image, null, Modifier.size(16.dp)) }, label = { Text("Picture") })
                FilterChip(selected = false, onClick = onInsertScreenshot, leadingIcon = { Icon(Icons.Outlined.CameraAlt, null, Modifier.size(16.dp)) }, label = { Text("Screenshot") })
                FilterChip(
                    selected = false,
                    onClick = {
                        viewModel.insertBlockAfterCurrent(
                            DocBlock(
                                kind = DocBlockKind.TABLE,
                                tableRows = listOf(listOf("Header 1", "Header 2", "Header 3"), listOf("Cell 1", "Cell 2", "Cell 3"), listOf("Cell 4", "Cell 5", "Cell 6"))
                            )
                        )
                    },
                    leadingIcon = { Icon(Icons.Outlined.TableChart, null, Modifier.size(16.dp)) },
                    label = { Text("Table 3×3") }
                )
                FilterChip(selected = false, onClick = onOpenSpecialInsert, label = { Text("Shapes/WordArt/Eq/Chart") })
                FilterChip(selected = false, onClick = { viewModel.insertBlockAfterCurrent(DocBlock(kind = DocBlockKind.COVER_PAGE, text = doc.title)) }, label = { Text("Cover Page") })
                FilterChip(selected = false, onClick = { viewModel.insertBlockAfterCurrent(DocBlock(kind = DocBlockKind.DROP_CAP, text = "Once upon a time in local publishing, drop caps highlight opening paragraphs.")) }, label = { Text("Drop Cap") })
                FilterChip(
                    selected = false,
                    onClick = {
                        viewModel.insertBlockAfterCurrent(
                            DocBlock(kind = DocBlockKind.CONTENT_CONTROL, text = "Approval Checkbox", controlType = ContentControlType.CHECKBOX, controlValue = "false")
                        )
                    },
                    label = { Text("Form CheckBox") }
                )
                FilterChip(
                    selected = false,
                    onClick = {
                        viewModel.insertBlockAfterCurrent(
                            DocBlock(kind = DocBlockKind.CONTENT_CONTROL, text = "Status", controlType = ContentControlType.DROPDOWN, controlOptions = listOf("Draft", "Review", "Approved"), controlValue = "Draft")
                        )
                    },
                    label = { Text("Form Dropdown") }
                )
                FilterChip(selected = false, onClick = { viewModel.insertDateTimeStamp() }, label = { Text("Date & Time") })
                FilterChip(selected = false, onClick = onOpenHeaderFooter, label = { Text("Header / Footer") })
                FilterChip(selected = false, onClick = { viewModel.insertBlockAfterCurrent(DocBlock(kind = DocBlockKind.PAGE_BREAK)) }, leadingIcon = { Icon(Icons.Outlined.InsertPageBreak, null, Modifier.size(16.dp)) }, label = { Text("Page Break") })
                FilterChip(selected = false, onClick = { viewModel.insertBlockAfterCurrent(DocBlock(kind = DocBlockKind.SECTION_BREAK)) }, label = { Text("Section Break") })
                FilterChip(selected = false, onClick = { viewModel.insertBlockAfterCurrent(DocBlock(kind = DocBlockKind.DIVIDER)) }, leadingIcon = { Icon(Icons.Outlined.HorizontalRule, null, Modifier.size(16.dp)) }, label = { Text("Divider") })
            }

            WriterRibbonTab.DESIGN -> {
                listOf("Mono Classic" to "#2D55E5", "Emerald Ink" to "#1E8458", "Amber Editorial" to "#B36816").forEach { (name, hex) ->
                    FilterChip(selected = doc.documentThemeName == name, onClick = { viewModel.applyDocumentTheme(name, hex) }, label = { Text(name) })
                }
                FilterChip(selected = doc.pageBorderEnabled, onClick = { viewModel.togglePageBorder() }, label = { Text("Page Border") })
                FilterChip(
                    selected = false,
                    onClick = {
                        val pages = listOf("#FFFFFF", "#FDF8EE", "#1A1A1A")
                        val next = pages[(pages.indexOf(doc.pageSettings.pageColorHex) + 1) % pages.size]
                        viewModel.updatePageColor(next)
                    },
                    label = { Text("Page Color") }
                )
                FilterChip(selected = doc.watermarkText.isNotBlank(), onClick = onOpenWatermark, label = { Text("Watermark") })
                FilterChip(selected = false, onClick = onOpenTemplatesCompare, label = { Text("Templates") })
            }

            WriterRibbonTab.LAYOUT -> {
                FilterChip(
                    selected = false,
                    onClick = {
                        val list = PageSizePreset.entries
                        viewModel.updatePageSize(list[(list.indexOf(doc.pageSettings.size) + 1) % list.size])
                    },
                    label = { Text(doc.pageSettings.size.name) }
                )
                FilterChip(
                    selected = false,
                    onClick = {
                        val next = if (doc.pageSettings.orientation == PageOrientation.PORTRAIT) PageOrientation.LANDSCAPE else PageOrientation.PORTRAIT
                        viewModel.updateOrientation(next)
                    },
                    label = { Text(doc.pageSettings.orientation.label) }
                )
                FilterChip(
                    selected = false,
                    onClick = {
                        val list = PageMargins.entries
                        viewModel.updateMargins(list[(list.indexOf(doc.pageSettings.margins) + 1) % list.size])
                    },
                    label = { Text("Margins: ${doc.pageSettings.margins.name}") }
                )
                FilterChip(
                    selected = doc.pageSettings.columns > 1,
                    onClick = { viewModel.updateColumns((doc.pageSettings.columns % 3) + 1) },
                    label = { Text("Cols: ${doc.pageSettings.columns}") }
                )
                FilterChip(
                    selected = false,
                    onClick = { viewModel.updateActiveParagraph { it.copy(spaceAfterPt = if (it.spaceAfterPt >= 16f) 4f else it.spaceAfterPt + 4f) } },
                    label = { Text("¶ Spacing +") }
                )
            }

            WriterRibbonTab.REFERENCES -> {
                FilterChip(selected = false, onClick = { viewModel.insertTableOfContents() }, label = { Text("Table of Contents") })
                FilterChip(selected = false, onClick = onOpenFootnotes, label = { Text("Footnotes (${doc.footnotes.size})") })
                FilterChip(selected = false, onClick = onOpenCitations, label = { Text("Citations & Bib (${doc.citations.size})") })
                FilterChip(selected = false, onClick = { viewModel.insertBlockAfterCurrent(DocBlock(text = "Figure ${doc.blocks.count { it.captionLabel.isNotBlank() } + 1}: Caption", captionLabel = "Figure")) }, label = { Text("Caption") })
                FilterChip(selected = false, onClick = { viewModel.insertBlockAfterCurrent(DocBlock(text = "See Section 1 (Cross-Reference)")) }, label = { Text("Cross-Ref") })
                FilterChip(selected = false, onClick = { viewModel.insertIndex() }, label = { Text("Insert Index") })
                FilterChip(selected = false, onClick = onOpenMailMerge, label = { Text("Mail Merge") })
                FilterChip(selected = false, onClick = onOpenTemplatesCompare, label = { Text("Labels / Env") })
            }

            WriterRibbonTab.REVIEW -> {
                val pendingRevs = doc.revisions.count { it.status == RevisionStatus.PENDING }
                FilterChip(selected = false, onClick = { viewModel.runProofing() }, leadingIcon = { Icon(Icons.Outlined.Spellcheck, null, Modifier.size(16.dp)) }, label = { Text("Spelling & Grammar") })
                FilterChip(selected = state.isSpeaking, onClick = { viewModel.toggleReadAloud(context) }, leadingIcon = { Icon(Icons.Outlined.RecordVoiceOver, null, Modifier.size(16.dp)) }, label = { Text(if (state.isSpeaking) "Stop Voice" else "Read Aloud") })
                FilterChip(selected = doc.trackChangesEnabled, onClick = { viewModel.toggleTrackChanges() }, label = { Text(if (doc.trackChangesEnabled) "Track: ON" else "Track Changes") })
                FilterChip(selected = pendingRevs > 0, onClick = onOpenRevisions, label = { Text("Changes ($pendingRevs)") })
                FilterChip(selected = false, onClick = onAddComment, leadingIcon = { Icon(Icons.Outlined.Comment, null, Modifier.size(16.dp)) }, label = { Text("Comment") })
                FilterChip(selected = doc.comments.isNotEmpty(), onClick = onViewComments, label = { Text("Notes (${doc.comments.size})") })
                FilterChip(selected = false, onClick = onOpenTemplatesCompare, label = { Text("Compare") })
                FilterChip(selected = doc.readOnly, onClick = { viewModel.toggleReadOnly() }, label = { Text(if (doc.readOnly) "Read-Only" else "Editable") })
                FilterChip(selected = doc.passwordHash != null, onClick = onOpenSecurityProps, label = { Text("Lock & Sign") })
                FilterChip(
                    selected = state.isRecordingMacro,
                    onClick = {
                        if (state.isRecordingMacro) viewModel.saveRecordedMacro("QuickMacro")
                        else viewModel.toggleMacroRecording()
                    },
                    label = { Text(if (state.isRecordingMacro) "Save Macro (${state.recordedMacroActions.size})" else "Record Macro") }
                )
                doc.macros.lastOrNull()?.let { m ->
                    FilterChip(selected = false, onClick = { viewModel.runMacro(m) }, label = { Text("Run: ${m.name}") })
                }
            }

            WriterRibbonTab.VIEW -> {
                WriterViewMode.entries.forEach { vm ->
                    FilterChip(selected = state.viewMode == vm, onClick = { viewModel.setViewMode(vm) }, label = { Text(vm.label) })
                }
                FilterChip(selected = state.showNavigationPane, onClick = { viewModel.toggleNavigationPane() }, label = { Text("Nav Pane") })
                FilterChip(selected = state.showRuler, onClick = { viewModel.toggleRuler() }, label = { Text("Ruler") })
                FilterChip(selected = state.showGridlines, onClick = { viewModel.toggleGridlines() }, label = { Text("Gridlines") })
                FilterChip(selected = state.focusMode, onClick = { viewModel.setFocusMode(!state.focusMode) }, label = { Text("Focus") })
                FilterChip(selected = false, onClick = { viewModel.setZoom(state.zoom - 0.15f) }, label = { Text("Zoom -") })
                FilterChip(selected = false, onClick = { viewModel.setZoom(state.zoom + 0.15f) }, label = { Text("Zoom +") })
            }
        }
    }
}

@Composable
fun WriterHorizontalRuler(paperSubtle: Color) {
    Canvas(modifier = Modifier.fillMaxWidth().height(18.dp)) {
        val steps = 40
        val dx = size.width / steps
        for (i in 0..steps) {
            val h = if (i % 5 == 0) size.height * 0.75f else size.height * 0.38f
            drawLine(color = paperSubtle.copy(alpha = 0.45f), start = Offset(i * dx, size.height), end = Offset(i * dx, size.height - h), strokeWidth = 1.2f)
        }
        drawLine(color = paperSubtle.copy(alpha = 0.35f), start = Offset(0f, size.height - 1f), end = Offset(size.width, size.height - 1f), strokeWidth = 1f)
    }
}

@Composable
fun WriterSpecialBlockCard(
    block: DocBlock,
    readOnly: Boolean,
    paperFg: Color,
    paperSubtle: Color,
    accentColor: Color,
    onUpdateControlValue: (String) -> Unit,
    onDelete: () -> Unit
) {
    val blockAccent = runCatching { Color(android.graphics.Color.parseColor(block.accentHex)) }.getOrDefault(accentColor)
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (block.kind == DocBlockKind.COVER_PAGE) blockAccent else blockAccent.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, blockAccent.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = block.kind.name.replace('_', ' '),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (block.kind == DocBlockKind.COVER_PAGE) Color.White.copy(alpha = 0.8f) else blockAccent
                )
                if (!readOnly) {
                    IconButton(onClick = onDelete, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.Outlined.Delete, contentDescription = "Remove block", tint = if (block.kind == DocBlockKind.COVER_PAGE) Color.White else paperSubtle, modifier = Modifier.size(18.dp))
                    }
                }
            }
            when (block.kind) {
                DocBlockKind.COVER_PAGE -> {
                    Text(block.text.ifBlank { "Document Title" }, style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), color = Color.White)
                    Text("MonoDocs Cover Page", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.85f))
                }
                DocBlockKind.WORDART -> {
                    Text(
                        text = block.text,
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.ExtraBold,
                            shadow = Shadow(color = blockAccent.copy(alpha = 0.45f), offset = Offset(3f, 3f), blurRadius = 6f)
                        ),
                        color = blockAccent,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                DocBlockKind.EQUATION -> {
                    Text("f(x): ${block.text}", style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoCodeFont), color = paperFg)
                }
                DocBlockKind.HYPERLINK -> {
                    Text("${block.text} → ${block.hyperlinkUrl}", style = MaterialTheme.typography.bodyMedium.copy(textDecoration = TextDecoration.Underline), color = blockAccent)
                }
                DocBlockKind.CHART -> {
                    Text(block.text, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = paperFg)
                    val maxV = (block.chartValues.maxOrNull() ?: 1f).coerceAtLeast(1f)
                    Canvas(modifier = Modifier.fillMaxWidth().height(84.dp)) {
                        val count = block.chartValues.size.coerceAtLeast(1)
                        val barW = size.width / (count * 1.6f)
                        block.chartValues.forEachIndexed { idx, v ->
                            val h = (v / maxV) * size.height * 0.85f
                            val x = idx * (barW * 1.5f) + barW * 0.3f
                            drawRect(color = blockAccent, topLeft = Offset(x, size.height - h), size = Size(barW, h))
                        }
                    }
                    Text(block.chartLabels.joinToString("   •   "), style = MaterialTheme.typography.labelSmall, color = paperSubtle)
                }
                DocBlockKind.CONTENT_CONTROL -> {
                    when (block.controlType) {
                        ContentControlType.CHECKBOX -> {
                            val checked = block.controlValue == "true"
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable(enabled = !readOnly) { onUpdateControlValue((!checked).toString()) }) {
                                Checkbox(checked = checked, onCheckedChange = { if (!readOnly) onUpdateControlValue(it.toString()) })
                                Text(block.text, style = MaterialTheme.typography.bodyMedium, color = paperFg)
                            }
                        }
                        ContentControlType.DROPDOWN -> {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("${block.text}: ", style = MaterialTheme.typography.bodySmall, color = paperFg)
                                block.controlOptions.forEach { opt ->
                                    FilterChip(selected = block.controlValue == opt, onClick = { if (!readOnly) onUpdateControlValue(opt) }, label = { Text(opt) })
                                }
                            }
                        }
                        else -> Text("${block.text}: ${block.controlValue}", style = MaterialTheme.typography.bodyMedium, color = paperFg)
                    }
                }
                else -> Text(block.text, style = MaterialTheme.typography.bodyMedium, color = paperFg)
            }
        }
    }
}

@Composable
fun EditableParagraphBlock(
    block: DocBlock,
    listNumber: Int,
    isFocused: Boolean,
    readOnly: Boolean,
    paperFg: Color,
    paperSubtle: Color,
    accentColor: Color,
    zoom: Float,
    onFocus: (TextRange) -> Unit,
    onChange: (String, TextRange) -> Unit,
    onInsertNext: () -> Unit
) {
    var tfv by remember(block.id) { mutableStateOf(TextFieldValue(block.text)) }
    LaunchedEffect(block.text) {
        if (tfv.text != block.text) {
            tfv = tfv.copy(
                text = block.text,
                selection = TextRange(tfv.selection.start.coerceIn(0, block.text.length), tfv.selection.end.coerceIn(0, block.text.length))
            )
        }
    }

    val baseFontFamily = when (block.styleType) {
        ParagraphStyleType.CODE -> MonoCodeFont
        ParagraphStyleType.HEADING_1, ParagraphStyleType.HEADING_2 -> MonoDisplayFont
        else -> MonoBodyFont
    }
    val baseStyle = TextStyle(
        fontFamily = baseFontFamily,
        fontSize = (block.styleType.defaultSizeSp * zoom).sp,
        fontWeight = if (block.styleType.isBoldDefault) FontWeight.Bold else FontWeight.Normal,
        fontStyle = if (block.styleType == ParagraphStyleType.QUOTE) FontStyle.Italic else FontStyle.Normal,
        color = paperFg,
        lineHeight = (block.styleType.defaultSizeSp * block.lineSpacing * zoom).sp,
        textAlign = when (block.alignment) {
            DocAlignment.LEFT -> TextAlign.Start
            DocAlignment.CENTER -> TextAlign.Center
            DocAlignment.RIGHT -> TextAlign.End
            DocAlignment.JUSTIFY -> TextAlign.Justify
        }
    )

    val visualTransformation = remember(block.runs, zoom) { SpanRunsVisualTransformation(block.runs, zoom) }
    val shadingBg = block.shadingHex?.let { parseHexColor(it) } ?: Color.Transparent

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = (block.indentLevel * 18).dp, top = (block.spaceBeforePt * 0.5f).dp, bottom = (block.spaceAfterPt * 0.4f).dp)
            .background(shadingBg, RoundedCornerShape(4.dp))
            .then(if (block.borderEnabled) Modifier.border(1.dp, paperSubtle.copy(alpha = 0.5f), RoundedCornerShape(4.dp)).padding(8.dp) else Modifier)
            .then(if (block.styleType == ParagraphStyleType.QUOTE) Modifier.border(1.dp, paperSubtle.copy(alpha = 0.25f), RoundedCornerShape(4.dp)).padding(8.dp)
            else if (block.styleType == ParagraphStyleType.CODE) Modifier.background(paperSubtle.copy(alpha = 0.1f), RoundedCornerShape(4.dp)).padding(8.dp) else Modifier),
        verticalAlignment = Alignment.Top
    ) {
        if (block.listStyle != ListStyleType.NONE) {
            val bulletText = when (block.listStyle) {
                ListStyleType.BULLET -> "•  "
                ListStyleType.NUMBERED -> "$listNumber.  "
                ListStyleType.MULTILEVEL -> when (block.indentLevel) {
                    0 -> "$listNumber.  "
                    1 -> "a.  "
                    else -> "i.  "
                }
                ListStyleType.NONE -> ""
            }
            Text(text = bulletText, style = baseStyle, color = paperFg)
        }
        if (block.kind == DocBlockKind.DROP_CAP && block.text.isNotEmpty()) {
            Text(
                text = block.text.take(1),
                style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
                color = accentColor,
                modifier = Modifier.padding(end = 6.dp)
            )
        }

        Box(modifier = Modifier.weight(1f)) {
            if (tfv.text.isEmpty() && isFocused) {
                Text(text = "Start writing...", style = baseStyle, color = paperSubtle.copy(alpha = 0.6f))
            }
            BasicTextField(
                value = tfv,
                onValueChange = { updated ->
                    tfv = updated
                    onChange(updated.text, updated.selection)
                },
                readOnly = readOnly,
                textStyle = baseStyle,
                cursorBrush = SolidColor(accentColor),
                visualTransformation = visualTransformation,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("writer_paragraph_${block.id}")
                    .onFocusChanged { if (it.isFocused) onFocus(tfv.selection) }
            )
        }
    }
}

private class SpanRunsVisualTransformation(
    private val runs: List<TextSpanRun>,
    private val zoom: Float
) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val annotated = buildAnnotatedString {
            append(text.text)
            for (r in runs) {
                val s = r.start.coerceIn(0, text.length)
                val e = r.end.coerceIn(s, text.length)
                if (e <= s) continue
                val decorations = buildList {
                    if (r.underline) add(TextDecoration.Underline)
                    if (r.strikethrough) add(TextDecoration.LineThrough)
                }
                val ff = when (r.fontFamily) {
                    DocFontFamily.INTER -> MonoBodyFont
                    DocFontFamily.PLUS_JAKARTA -> MonoDisplayFont
                    DocFontFamily.MERRIWEATHER -> MonoSerifFont
                    DocFontFamily.JETBRAINS_MONO -> MonoCodeFont
                }
                val shadow = when (r.effect) {
                    TextEffectType.SHADOW -> Shadow(color = Color.Black.copy(alpha = 0.35f), offset = Offset(2f, 2f), blurRadius = 3f)
                    TextEffectType.GLOW -> Shadow(color = Color(0xFF6B8AFF).copy(alpha = 0.5f), offset = Offset.Zero, blurRadius = 8f)
                    else -> null
                }
                addStyle(
                    SpanStyle(
                        fontWeight = if (r.bold) FontWeight.Bold else null,
                        fontStyle = if (r.italic) FontStyle.Italic else null,
                        textDecoration = if (decorations.isNotEmpty()) TextDecoration.combine(decorations) else null,
                        fontFamily = ff,
                        fontSize = (r.fontSizeSp * zoom).sp,
                        letterSpacing = r.letterSpacingSp.sp,
                        color = r.textColorHex?.let { parseHexColor(it) } ?: Color.Unspecified,
                        background = r.highlightHex?.let { parseHexColor(it) } ?: Color.Unspecified,
                        shadow = shadow,
                        baselineShift = when {
                            r.superscript -> BaselineShift.Superscript
                            r.subscript -> BaselineShift.Subscript
                            else -> null
                        }
                    ),
                    start = s,
                    end = e
                )
            }
        }
        return TransformedText(annotated, OffsetMapping.Identity)
    }
}

@Composable
fun EditableTableBlock(
    block: DocBlock,
    readOnly: Boolean,
    paperFg: Color,
    borderColor: Color,
    accentColor: Color,
    onCellEdit: (Int, Int, String) -> Unit,
    onDelete: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        block.tableRows.forEachIndexed { rIdx, row ->
            Row(modifier = Modifier.fillMaxWidth()) {
                row.forEachIndexed { cIdx, cellText ->
                    val isHeader = rIdx == 0 && block.tableHasHeader
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .border(0.8.dp, borderColor)
                            .background(if (isHeader) borderColor.copy(alpha = 0.16f) else Color.Transparent)
                            .padding(6.dp)
                    ) {
                        BasicTextField(
                            value = cellText,
                            onValueChange = { onCellEdit(rIdx, cIdx, it) },
                            readOnly = readOnly,
                            textStyle = TextStyle(color = paperFg, fontWeight = if (isHeader) FontWeight.Bold else FontWeight.Normal, fontSize = 13.sp),
                            cursorBrush = SolidColor(accentColor),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
        if (!readOnly) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                IconButton(onClick = onDelete, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Icon(Icons.Outlined.Delete, contentDescription = "Remove table", tint = paperFg.copy(alpha = 0.6f), modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

private fun parseHexColor(hex: String): Color =
    runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(Color.Unspecified)
