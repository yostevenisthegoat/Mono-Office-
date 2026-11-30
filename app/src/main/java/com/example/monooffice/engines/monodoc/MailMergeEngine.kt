package com.example.monooffice.engines.monodoc

import com.example.monooffice.core.database.ContactEntity
import com.example.monooffice.engines.monosheet.MonoWorksheet
import java.io.OutputStream
import java.util.UUID

object MailMergeEngine {

    private val placeholderRegex = Regex("\\{\\{\\s*([a-zA-Z0-9_ .-]+?)\\s*\\}\\}")

    fun extractMergeFields(doc: MonoDocDocument): List<String> {
        val fields = linkedSetOf<String>()
        fun scan(text: String) {
            placeholderRegex.findAll(text).forEach { m ->
                val key = m.groupValues[1].trim()
                if (key.isNotEmpty()) fields.add(key)
            }
        }
        scan(doc.headerText)
        scan(doc.footerText)
        doc.blocks.forEach { block ->
            scan(block.text)
            block.tableRows.forEach { row -> row.forEach { scan(it) } }
        }
        return fields.toList()
    }

    fun mergeDocument(template: MonoDocDocument, record: Map<String, String>): MonoDocDocument {
        val lookup = record.entries.associate { it.key.trim().lowercase() to it.value }
        fun substitute(input: String): String {
            if (!input.contains("{{")) return input
            return placeholderRegex.replace(input) { m ->
                val key = m.groupValues[1].trim().lowercase()
                lookup[key] ?: m.value
            }
        }

        return template.copy(
            id = UUID.randomUUID().toString(),
            headerText = substitute(template.headerText),
            footerText = substitute(template.footerText),
            blocks = template.blocks.map { block ->
                block.copy(
                    text = substitute(block.text),
                    imageCaption = substitute(block.imageCaption),
                    tableRows = block.tableRows.map { row -> row.map { substitute(it) } }
                )
            }
        )
    }

    fun mergeToPdf(
        template: MonoDocDocument,
        records: List<Map<String, String>>,
        output: OutputStream,
        engine: MonoDocEngine = MonoDocEngine()
    ) {
        if (records.isEmpty()) {
            engine.exportToPdf(template, output)
            return
        }
        val combinedBlocks = mutableListOf<DocBlock>()
        records.forEachIndexed { idx, row ->
            val merged = mergeDocument(template, row)
            combinedBlocks.addAll(merged.blocks)
            if (idx < records.lastIndex) {
                combinedBlocks.add(DocBlock(kind = DocBlockKind.PAGE_BREAK))
            }
        }
        val mergedDoc = template.copy(
            blocks = combinedBlocks,
            revisions = emptyList()
        )
        engine.exportToPdf(mergedDoc, output)
    }

    fun rowsFromWorksheet(sheet: MonoWorksheet): List<Map<String, String>> {
        val byRow = sheet.cells.groupBy { it.row }
        val headerRow = byRow[0] ?: return emptyList()
        val headers = headerRow
            .filter { it.cachedDisplay.isNotBlank() }
            .associate { it.col to it.cachedDisplay.trim() }
        if (headers.isEmpty()) return emptyList()

        val dataRows = byRow.keys.filter { it > 0 }.sorted()
        return dataRows.mapNotNull { r ->
            val rowCells = byRow[r].orEmpty().associateBy { it.col }
            val map = linkedMapOf<String, String>()
            headers.forEach { (col, name) ->
                map[name] = rowCells[col]?.cachedDisplay ?: ""
            }
            if (map.values.all { it.isBlank() }) null else map
        }
    }

    fun rowsFromContacts(contacts: List<ContactEntity>): List<Map<String, String>> =
        contacts.map { c ->
            mapOf(
                "Name" to c.fullName,
                "FullName" to c.fullName,
                "Email" to c.email,
                "Phone" to c.phone,
                "Organization" to c.organization,
                "Address" to c.address,
                "Group" to c.groupName
            )
        }
}
