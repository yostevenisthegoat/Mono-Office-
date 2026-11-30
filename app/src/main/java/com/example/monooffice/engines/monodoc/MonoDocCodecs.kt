package com.example.monooffice.engines.monodoc

import java.io.OutputStream
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class DocumentDiffEntry(
    val changeType: String, // ADDED, REMOVED, MODIFIED, SAME
    val lineIndex: Int,
    val baseText: String,
    val otherText: String
)

object MonoDocCodecs {

    fun exportToDocx(doc: MonoDocDocument, output: OutputStream) {
        val contentTypes = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
              <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
              <Default Extension="xml" ContentType="application/xml"/>
              <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
              <Override PartName="/word/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.styles+xml"/>
            </Types>
        """.trimIndent()

        val rootRels = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
              <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
            </Relationships>
        """.trimIndent()

        val stylesXml = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <w:styles xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
              <w:style w:type="paragraph" w:default="1" w:styleId="Normal"><w:name w:val="Normal"/></w:style>
              <w:style w:type="paragraph" w:styleId="Heading1"><w:name w:val="heading 1"/><w:rPr><w:b/><w:sz w:val="40"/></w:rPr></w:style>
              <w:style w:type="paragraph" w:styleId="Heading2"><w:name w:val="heading 2"/><w:rPr><w:b/><w:sz w:val="32"/></w:rPr></w:style>
              <w:style w:type="paragraph" w:styleId="Heading3"><w:name w:val="heading 3"/><w:rPr><w:b/><w:sz w:val="26"/></w:rPr></w:style>
            </w:styles>
        """.trimIndent()

        val documentXml = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            append("""<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"><w:body>""")
            for (block in doc.blocks) {
                when (block.kind) {
                    DocBlockKind.PARAGRAPH, DocBlockKind.DROP_CAP -> {
                        append("<w:p><w:pPr>")
                        when (block.styleType) {
                            ParagraphStyleType.HEADING_1 -> append("""<w:pStyle w:val="Heading1"/>""")
                            ParagraphStyleType.HEADING_2 -> append("""<w:pStyle w:val="Heading2"/>""")
                            ParagraphStyleType.HEADING_3 -> append("""<w:pStyle w:val="Heading3"/>""")
                            else -> Unit
                        }
                        val jc = when (block.alignment) {
                            DocAlignment.CENTER -> "center"
                            DocAlignment.RIGHT -> "right"
                            DocAlignment.JUSTIFY -> "both"
                            DocAlignment.LEFT -> "left"
                        }
                        append("""<w:jc w:val="$jc"/>""")
                        if (block.indentLevel > 0) {
                            append("""<w:ind w:left="${block.indentLevel * 360}"/>""")
                        }
                        append("</w:pPr>")
                        if (block.runs.isEmpty() || block.text.isEmpty()) {
                            append("<w:r><w:t xml:space=\"preserve\">${escapeXml(block.text)}</w:t></w:r>")
                        } else {
                            var cursor = 0
                            for (run in block.runs.sortedBy { it.start }) {
                                val s = run.start.coerceIn(0, block.text.length)
                                val e = run.end.coerceIn(s, block.text.length)
                                if (s > cursor) {
                                    append("<w:r><w:t xml:space=\"preserve\">${escapeXml(block.text.substring(cursor, s))}</w:t></w:r>")
                                }
                                if (e > s) {
                                    append("<w:r><w:rPr>")
                                    if (run.bold) append("<w:b/>")
                                    if (run.italic) append("<w:i/>")
                                    if (run.underline) append("""<w:u w:val="single"/>""")
                                    if (run.strikethrough) append("<w:strike/>")
                                    run.textColorHex?.removePrefix("#")?.takeIf { it.length == 6 }?.let {
                                        append("""<w:color w:val="$it"/>""")
                                    }
                                    append("""<w:sz w:val="${(run.fontSizeSp * 2).toInt()}"/>""")
                                    append("</w:rPr><w:t xml:space=\"preserve\">${escapeXml(block.text.substring(s, e))}</w:t></w:r>")
                                }
                                cursor = maxOf(cursor, e)
                            }
                            if (cursor < block.text.length) {
                                append("<w:r><w:t xml:space=\"preserve\">${escapeXml(block.text.substring(cursor))}</w:t></w:r>")
                            }
                        }
                        append("</w:p>")
                    }
                    DocBlockKind.TABLE -> {
                        append("<w:tbl><w:tblPr><w:tblBorders><w:top w:val=\"single\" w:sz=\"4\"/><w:left w:val=\"single\" w:sz=\"4\"/><w:bottom w:val=\"single\" w:sz=\"4\"/><w:right w:val=\"single\" w:sz=\"4\"/><w:insideH w:val=\"single\" w:sz=\"4\"/><w:insideV w:val=\"single\" w:sz=\"4\"/></w:tblBorders></w:tblPr>")
                        block.tableRows.forEach { row ->
                            append("<w:tr>")
                            row.forEach { cell ->
                                append("<w:tc><w:p><w:r><w:t xml:space=\"preserve\">${escapeXml(cell)}</w:t></w:r></w:p></w:tc>")
                            }
                            append("</w:tr>")
                        }
                        append("</w:tbl>")
                    }
                    DocBlockKind.PAGE_BREAK -> append("""<w:p><w:r><w:br w:type="page"/></w:r></w:p>""")
                    DocBlockKind.SECTION_BREAK -> append("""<w:p><w:pPr><w:sectPr/></w:pPr></w:p>""")
                    DocBlockKind.DIVIDER -> append("""<w:p><w:r><w:t>---</w:t></w:r></w:p>""")
                    DocBlockKind.COVER_PAGE -> append("""<w:p><w:pPr><w:pStyle w:val="Heading1"/></w:pPr><w:r><w:t>${escapeXml(block.text.ifBlank { doc.title })}</w:t></w:r></w:p>""")
                    DocBlockKind.TEXT_BOX, DocBlockKind.WORDART, DocBlockKind.EQUATION,
                    DocBlockKind.DIAGRAM, DocBlockKind.SHAPE, DocBlockKind.CHART,
                    DocBlockKind.HYPERLINK, DocBlockKind.CONTENT_CONTROL, DocBlockKind.IMAGE -> {
                        val label = when (block.kind) {
                            DocBlockKind.IMAGE -> "[Image: ${block.imageCaption.ifBlank { "Embedded" }}]"
                            DocBlockKind.HYPERLINK -> "${block.text} (${block.hyperlinkUrl})"
                            DocBlockKind.CONTENT_CONTROL -> "[${block.controlType.label}: ${block.text} = ${block.controlValue}]"
                            DocBlockKind.EQUATION -> "Equation: ${block.text}"
                            DocBlockKind.CHART -> "Chart: ${block.text}"
                            else -> block.text
                        }
                        append("""<w:p><w:r><w:t xml:space="preserve">${escapeXml(label)}</w:t></w:r></w:p>""")
                    }
                }
            }
            if (doc.footnotes.isNotEmpty()) {
                append("""<w:p><w:r><w:t>Notes:</w:t></w:r></w:p>""")
                doc.footnotes.sortedBy { it.number }.forEach { fn ->
                    append("""<w:p><w:r><w:t>[${fn.number}] ${escapeXml(fn.text)}</w:t></w:r></w:p>""")
                }
            }
            val wTwips = doc.pageSettings.size.widthPt * 20
            val hTwips = doc.pageSettings.size.heightPt * 20
            val orient = if (doc.pageSettings.orientation == PageOrientation.LANDSCAPE) """ w:orient="landscape"""" else ""
            append("""<w:sectPr><w:pgSz w:w="$wTwips" w:h="$hTwips"$orient/></w:sectPr>""")
            append("</w:body></w:document>")
        }

        ZipOutputStream(output).use { zos ->
            zos.putNextEntry(ZipEntry("[Content_Types].xml"))
            zos.write(contentTypes.toByteArray(Charsets.UTF_8))
            zos.closeEntry()

            zos.putNextEntry(ZipEntry("_rels/.rels"))
            zos.write(rootRels.toByteArray(Charsets.UTF_8))
            zos.closeEntry()

            zos.putNextEntry(ZipEntry("word/styles.xml"))
            zos.write(stylesXml.toByteArray(Charsets.UTF_8))
            zos.closeEntry()

            zos.putNextEntry(ZipEntry("word/document.xml"))
            zos.write(documentXml.toByteArray(Charsets.UTF_8))
            zos.closeEntry()
        }
    }

    fun exportToRtf(doc: MonoDocDocument): String {
        val sb = StringBuilder()
        sb.append("{\\rtf1\\ansi\\deff0{\\fonttbl{\\f0 Inter;}{\\f1 Merriweather;}{\\f2 JetBrains Mono;}}\n")
        for (block in doc.blocks) {
            when (block.kind) {
                DocBlockKind.PARAGRAPH, DocBlockKind.DROP_CAP -> {
                    val fs = when (block.styleType) {
                        ParagraphStyleType.HEADING_1 -> 40
                        ParagraphStyleType.HEADING_2 -> 32
                        ParagraphStyleType.HEADING_3 -> 26
                        else -> 24
                    }
                    val boldPrefix = if (block.styleType.isBoldDefault) "\\b " else ""
                    val boldSuffix = if (block.styleType.isBoldDefault) "\\b0 " else ""
                    val alignTag = when (block.alignment) {
                        DocAlignment.CENTER -> "\\qc "
                        DocAlignment.RIGHT -> "\\qr "
                        DocAlignment.JUSTIFY -> "\\qj "
                        DocAlignment.LEFT -> "\\ql "
                    }
                    sb.append("\\pard$alignTag\\fs$fs $boldPrefix${escapeRtf(block.text)}$boldSuffix\\par\n")
                }
                DocBlockKind.PAGE_BREAK -> sb.append("\\page\n")
                DocBlockKind.DIVIDER -> sb.append("\\pard ---\\par\n")
                DocBlockKind.TABLE -> {
                    block.tableRows.forEach { row ->
                        sb.append("\\pard ${escapeRtf(row.joinToString("\t"))}\\par\n")
                    }
                }
                else -> {
                    if (block.text.isNotBlank()) {
                        sb.append("\\pard ${escapeRtf(block.text)}\\par\n")
                    }
                }
            }
        }
        sb.append("}")
        return sb.toString()
    }

    fun importFromRtf(title: String, bytes: ByteArray): MonoDocDocument {
        val raw = bytes.toString(Charsets.UTF_8)
        val out = StringBuilder()
        var i = 0
        var depth = 0
        var skipDepth = Int.MAX_VALUE
        val skipGroups = setOf("fonttbl", "colortbl", "stylesheet", "info", "pict", "header", "footer", "object")
        while (i < raw.length) {
            val ch = raw[i]
            when (ch) {
                '{' -> {
                    depth++
                    val lookahead = raw.substring(i + 1, minOf(raw.length, i + 20))
                    if (skipGroups.any { lookahead.startsWith("\\$it") || lookahead.startsWith("\\*\\$it") }) {
                        skipDepth = minOf(skipDepth, depth)
                    }
                    i++
                }
                '}' -> {
                    if (depth == skipDepth) skipDepth = Int.MAX_VALUE
                    depth = (depth - 1).coerceAtLeast(0)
                    i++
                }
                '\\' -> {
                    i++
                    if (i >= raw.length) break
                    val next = raw[i]
                    if (next == '\\' || next == '{' || next == '}') {
                        if (depth < skipDepth) out.append(next)
                        i++
                    } else if (next == '\'') {
                        val hex = raw.substring(i + 1, minOf(raw.length, i + 3))
                        val code = hex.toIntOrNull(16)
                        if (code != null && depth < skipDepth) out.append(code.toChar())
                        i += 3
                    } else {
                        val wordStart = i
                        while (i < raw.length && raw[i].isLetter()) i++
                        val word = raw.substring(wordStart, i)
                        val paramStart = i
                        if (i < raw.length && (raw[i] == '-' || raw[i].isDigit())) {
                            i++
                            while (i < raw.length && raw[i].isDigit()) i++
                        }
                        val param = raw.substring(paramStart, i).toIntOrNull()
                        if (i < raw.length && raw[i] == ' ') i++
                        if (depth < skipDepth) {
                            when (word) {
                                "par", "line" -> out.append('\n')
                                "tab" -> out.append('\t')
                                "u" -> if (param != null) {
                                    out.append(param.toChar())
                                    if (i < raw.length && raw[i] == '?') i++
                                }
                            }
                        }
                    }
                }
                '\r', '\n' -> i++
                else -> {
                    if (depth < skipDepth) out.append(ch)
                    i++
                }
            }
        }
        val lines = out.toString().split('\n')
        val blocks = lines.map { DocBlock(text = it) }.ifEmpty { listOf(DocBlock()) }
        return MonoDocDocument(id = UUID.randomUUID().toString(), title = title, blocks = blocks)
    }

    fun importFromLegacyDoc(title: String, bytes: ByteArray): MonoDocDocument {
        // Extract printable UTF-16LE or ASCII text runs from legacy binary .doc stream safely offline
        val asciiRuns = mutableListOf<String>()
        val sb = StringBuilder()
        for (b in bytes) {
            val c = b.toInt() and 0xFF
            when {
                c in 32..126 -> sb.append(c.toChar())
                c == 10 || c == 13 || c == 9 -> sb.append('\n')
                else -> {
                    if (sb.length >= 6) asciiRuns += sb.toString()
                    sb.clear()
                }
            }
        }
        if (sb.length >= 6) asciiRuns += sb.toString()
        val filtered = asciiRuns
            .flatMap { it.split('\n') }
            .map { it.trim() }
            .filter { line -> line.length >= 3 && line.count { ch -> ch.isLetterOrDigit() || ch == ' ' } > line.length / 2 }
            .distinct()
            .take(500)
        val blocks = if (filtered.isEmpty()) listOf(DocBlock()) else filtered.map { DocBlock(text = it) }
        return MonoDocDocument(
            id = UUID.randomUUID().toString(),
            title = title,
            blocks = blocks,
            importWarnings = listOf("Imported text from legacy binary .doc stream; complex binary formatting was converted to plain paragraphs.")
        )
    }

    fun compareDocuments(base: MonoDocDocument, other: MonoDocDocument): List<DocumentDiffEntry> {
        val baseLines = base.blocks.map { it.text }.filter { it.isNotBlank() }
        val otherLines = other.blocks.map { it.text }.filter { it.isNotBlank() }
        val maxLen = maxOf(baseLines.size, otherLines.size)
        val diffs = mutableListOf<DocumentDiffEntry>()
        for (i in 0 until maxLen) {
            val a = baseLines.getOrNull(i)
            val b = otherLines.getOrNull(i)
            when {
                a == null && b != null -> diffs += DocumentDiffEntry("ADDED", i + 1, "", b)
                a != null && b == null -> diffs += DocumentDiffEntry("REMOVED", i + 1, a, "")
                a != b -> diffs += DocumentDiffEntry("MODIFIED", i + 1, a.orEmpty(), b.orEmpty())
                else -> diffs += DocumentDiffEntry("SAME", i + 1, a.orEmpty(), b.orEmpty())
            }
        }
        return diffs
    }

    fun generateBibliographyBlocks(doc: MonoDocDocument): List<DocBlock> {
        val list = mutableListOf(DocBlock(text = "Bibliography & References", styleType = ParagraphStyleType.HEADING_2))
        if (doc.citations.isEmpty()) {
            list += DocBlock(text = "(No citations added yet)")
        } else {
            doc.citations.sortedBy { it.author }.forEach { c ->
                val formatted = when (c.style.uppercase()) {
                    "MLA" -> "${c.author}. \"${c.title}.\" ${c.publisher}, ${c.year}."
                    "CHICAGO" -> "${c.author}. ${c.year}. ${c.title}. ${c.publisher}."
                    else -> "${c.author} (${c.year}). ${c.title}. ${c.publisher}."
                }
                list += DocBlock(text = formatted, indentLevel = 1)
            }
        }
        list += DocBlock(kind = DocBlockKind.DIVIDER)
        return list
    }

    fun generateIndexBlocks(doc: MonoDocDocument): List<DocBlock> {
        val freq = mutableMapOf<String, MutableSet<Int>>()
        doc.blocks.forEachIndexed { idx, b ->
            if (b.kind == DocBlockKind.PARAGRAPH) {
                Regex("[A-Z][a-zA-Z]{3,}").findAll(b.text).forEach { m ->
                    freq.getOrPut(m.value) { linkedSetOf() }.add(idx + 1)
                }
            }
        }
        val list = mutableListOf(DocBlock(text = "Alphabetical Index", styleType = ParagraphStyleType.HEADING_2))
        if (freq.isEmpty()) {
            list += DocBlock(text = "(No capitalized index terms found)")
        } else {
            freq.toSortedMap().entries.take(40).forEach { (term, paras) ->
                list += DocBlock(text = "$term .......... ¶ ${paras.joinToString(", ")}")
            }
        }
        list += DocBlock(kind = DocBlockKind.DIVIDER)
        return list
    }

    private fun escapeXml(input: String): String = input
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")

    private fun escapeRtf(input: String): String = buildString {
        for (ch in input) {
            when (ch) {
                '\\' -> append("\\\\")
                '{' -> append("\\{")
                '}' -> append("\\}")
                else -> if (ch.code > 127) append("\\u${ch.code}?") else append(ch)
            }
        }
    }
}
