package com.example.monooffice.engines.monodoc

import com.squareup.moshi.JsonClass
import java.util.UUID

enum class PageSizePreset(val label: String, val widthPt: Int, val heightPt: Int) {
    A4("A4 (210 × 297 mm)", 595, 842),
    LETTER("US Letter (8.5 × 11 in)", 612, 792),
    LEGAL("US Legal (8.5 × 14 in)", 612, 1008)
}

enum class PageOrientation(val label: String) {
    PORTRAIT("Portrait"),
    LANDSCAPE("Landscape")
}

enum class PageMargins(val label: String, val marginPt: Int) {
    NORMAL("Normal (1 in)", 54),
    NARROW("Narrow (0.5 in)", 28),
    WIDE("Wide (1.25 in)", 72)
}

@JsonClass(generateAdapter = true)
data class PageSettings(
    val size: PageSizePreset = PageSizePreset.A4,
    val orientation: PageOrientation = PageOrientation.PORTRAIT,
    val margins: PageMargins = PageMargins.NORMAL,
    val pageColorHex: String = "#FFFFFF",
    val columns: Int = 1
)

enum class DocAlignment(val label: String) {
    LEFT("Left"),
    CENTER("Center"),
    RIGHT("Right"),
    JUSTIFY("Justify")
}

enum class ParagraphStyleType(val label: String, val defaultSizeSp: Float, val isBoldDefault: Boolean) {
    BODY("Normal", 15f, false),
    HEADING_1("Heading 1", 24f, true),
    HEADING_2("Heading 2", 19f, true),
    HEADING_3("Heading 3", 16.5f, true),
    QUOTE("Quote", 15f, false),
    CODE("Code", 13.5f, false)
}

enum class ListStyleType(val label: String) {
    NONE("None"),
    BULLET("Bulleted"),
    NUMBERED("Numbered")
}

enum class DocFontFamily(val label: String) {
    INTER("Inter Sans"),
    PLUS_JAKARTA("Jakarta Display"),
    MERRIWEATHER("Merriweather Serif"),
    JETBRAINS_MONO("JetBrains Mono")
}

@JsonClass(generateAdapter = true)
data class TextSpanRun(
    val start: Int,
    val end: Int,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val strikethrough: Boolean = false,
    val superscript: Boolean = false,
    val subscript: Boolean = false,
    val fontFamily: DocFontFamily = DocFontFamily.INTER,
    val fontSizeSp: Float = 15f,
    val textColorHex: String? = null,
    val highlightHex: String? = null
)

enum class DocBlockKind {
    PARAGRAPH,
    TABLE,
    IMAGE,
    PAGE_BREAK,
    DIVIDER
}

@JsonClass(generateAdapter = true)
data class DocBlock(
    val id: String = UUID.randomUUID().toString(),
    val kind: DocBlockKind = DocBlockKind.PARAGRAPH,
    val text: String = "",
    val styleType: ParagraphStyleType = ParagraphStyleType.BODY,
    val alignment: DocAlignment = DocAlignment.LEFT,
    val lineSpacing: Float = 1.35f,
    val indentLevel: Int = 0,
    val listStyle: ListStyleType = ListStyleType.NONE,
    val runs: List<TextSpanRun> = emptyList(),
    val tableRows: List<List<String>> = emptyList(),
    val tableHasHeader: Boolean = true,
    val imagePath: String? = null,
    val imageCaption: String = "",
    val imageWidthPercent: Float = 0.85f
)

@JsonClass(generateAdapter = true)
data class DocComment(
    val id: String = UUID.randomUUID().toString(),
    val blockId: String,
    val text: String,
    val createdAt: Long = System.currentTimeMillis(),
    val resolved: Boolean = false
)

enum class RevisionKind { EDIT, INSERT, DELETE }
enum class RevisionStatus { PENDING, ACCEPTED, REJECTED }

@JsonClass(generateAdapter = true)
data class DocRevision(
    val id: String = UUID.randomUUID().toString(),
    val blockId: String,
    val kind: RevisionKind = RevisionKind.EDIT,
    val originalText: String = "",
    val proposedText: String = "",
    val author: String = "Local Author",
    val timestamp: Long = System.currentTimeMillis(),
    val status: RevisionStatus = RevisionStatus.PENDING
)

@JsonClass(generateAdapter = true)
data class DocFootnote(
    val id: String = UUID.randomUUID().toString(),
    val number: Int,
    val blockId: String,
    val text: String,
    val isEndnote: Boolean = false
)

@JsonClass(generateAdapter = true)
data class MonoDocDocument(
    val id: String,
    val title: String,
    val pageSettings: PageSettings = PageSettings(),
    val headerText: String = "",
    val footerText: String = "",
    val showPageNumbers: Boolean = true,
    val watermarkText: String = "",
    val readOnly: Boolean = false,
    val trackChangesEnabled: Boolean = false,
    val blocks: List<DocBlock> = listOf(DocBlock()),
    val comments: List<DocComment> = emptyList(),
    val revisions: List<DocRevision> = emptyList(),
    val footnotes: List<DocFootnote> = emptyList(),
    val importWarnings: List<String> = emptyList()
)
