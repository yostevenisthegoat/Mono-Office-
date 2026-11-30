package com.example

import com.example.monooffice.core.proof.MonoProofingEngine
import com.example.monooffice.core.security.MonoSecurityHelper
import com.example.monooffice.engines.monodoc.DocBlock
import com.example.monooffice.engines.monodoc.MailMergeEngine
import com.example.monooffice.engines.monodoc.MonoDocDocument
import com.example.monooffice.engines.monodoc.MonoDocEngine
import com.example.monooffice.engines.monodoc.ParagraphStyleType
import com.example.monooffice.engines.monodoc.RevisionStatus
import com.example.monooffice.engines.mononote.InkPoint
import com.example.monooffice.engines.mononote.InkStroke
import com.example.monooffice.engines.mononote.MonoNotePage
import com.example.monooffice.engines.monosheet.CellEntry
import com.example.monooffice.engines.monosheet.CellStyle
import com.example.monooffice.engines.monosheet.ConditionalCondition
import com.example.monooffice.engines.monosheet.ConditionalFormatRule
import com.example.monooffice.engines.monosheet.FormulaEngine
import com.example.monooffice.engines.monosheet.MonoWorkbook
import com.example.monooffice.engines.monosheet.MonoWorksheet
import com.example.monooffice.engines.monosheet.NumberFormatType
import com.example.monooffice.engines.monosheet.PivotAggregation
import com.example.monooffice.engines.monosheet.SheetProEngine
import com.example.monooffice.features.data.DataFieldDef
import com.example.monooffice.features.data.DataFieldType
import com.example.monooffice.features.data.MonoDataEngine
import com.example.monooffice.features.data.QueryMode
import com.example.monooffice.features.data.SavedQueryDef
import com.example.monooffice.features.notebook.NotebookProHelper
import com.example.monooffice.features.publish.MonoPublishRenderer
import com.example.monooffice.features.publish.PublishBoxKind
import com.example.monooffice.features.publish.PublishDocument
import com.example.monooffice.features.publish.PublishElement
import com.example.monooffice.features.publish.PublishPage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MonoOfficeEngineTest {

    @Test
    fun `monosheet formula engine evaluates v3 formulas, named ranges, and cross-sheet refs`() {
        val engine = FormulaEngine()
        val wb = MonoWorkbook(
            id = "wb-1",
            title = "Engine Test",
            namedRanges = mapOf("TAX_RATE" to "0.1"),
            sheets = listOf(
                MonoWorksheet(
                    name = "Data",
                    cells = listOf(
                        CellEntry(0, 0, "10"),
                        CellEntry(1, 0, "20"),
                        CellEntry(2, 0, "30"),
                        CellEntry(3, 0, "=SUM(A1:A3)"),
                        CellEntry(4, 0, "=AVERAGE(A1:A3)"),
                        CellEntry(5, 0, "=IF(A4>50, \"HIGH\", \"LOW\")"),
                        CellEntry(6, 0, "=A1/0"),
                        CellEntry(7, 0, "=A9"),
                        CellEntry(8, 0, "=A8"),
                        CellEntry(9, 0, "=ROUND(12.3456, 2)", style = CellStyle(numberFormat = NumberFormatType.DECIMAL_2)),
                        CellEntry(0, 1, "=Sheet2!A1 + 5"),
                        CellEntry(1, 1, "=IFS(A1>20, \"BIG\", A1=10, \"TEN\", 1=1, \"OTHER\")"),
                        CellEntry(2, 1, "=SUMIF(A1:A3, \">15\")"),
                        CellEntry(3, 1, "=A4 * TAX_RATE")
                    )
                ),
                MonoWorksheet(
                    name = "Sheet2",
                    cells = listOf(CellEntry(0, 0, "100"))
                )
            )
        )
        val out = engine.recalculate(wb)
        val sheet = out.sheets[0].cells.associateBy { it.row to it.col }
        assertEquals("60", sheet[3 to 0]?.cachedDisplay)
        assertEquals("20", sheet[4 to 0]?.cachedDisplay)
        assertEquals("HIGH", sheet[5 to 0]?.cachedDisplay)
        assertEquals("#DIV/0!", sheet[6 to 0]?.cachedDisplay)
        assertEquals("#CIRC!", sheet[7 to 0]?.cachedDisplay)
        assertEquals("12.35", sheet[9 to 0]?.cachedDisplay)
        assertEquals("105", sheet[0 to 1]?.cachedDisplay)
        assertEquals("TEN", sheet[1 to 1]?.cachedDisplay)
        assertEquals("50", sheet[2 to 1]?.cachedDisplay)
        assertEquals("6", sheet[3 to 1]?.cachedDisplay)
    }

    @Test
    fun `sheet pro engine handles pivot, fill series, flash fill, text to columns, duplicates, and goal seek`() {
        val salesSheet = MonoWorksheet(
            name = "Sales",
            cells = listOf(
                CellEntry(0, 0, "Region", "Region"),
                CellEntry(0, 1, "Revenue", "Revenue"),
                CellEntry(1, 0, "North", "North"),
                CellEntry(1, 1, "100", "100"),
                CellEntry(2, 0, "South", "South"),
                CellEntry(2, 1, "250", "250"),
                CellEntry(3, 0, "North", "North"),
                CellEntry(3, 1, "150", "150")
            )
        )
        val pivot = SheetProEngine.generatePivotSheet(salesSheet, rowGroupCol = 0, valueCol = 1, agg = PivotAggregation.SUM)
        val pivotMap = pivot.cells.associateBy { it.row to it.col }
        assertEquals("North", pivotMap[1 to 0]?.cachedDisplay)
        assertEquals("250", pivotMap[1 to 1]?.cachedDisplay)
        assertEquals("500", pivotMap[3 to 1]?.cachedDisplay)

        val (deduped, removed) = SheetProEngine.removeDuplicates(salesSheet, keyCol = 0)
        assertEquals(1, removed)
        assertEquals(3, deduped.cells.map { it.row }.distinct().size)

        val rules = listOf(ConditionalFormatRule(col = 1, condition = ConditionalCondition.GREATER_THAN, threshold = "200"))
        assertNull(SheetProEngine.evaluateConditionalRule(CellEntry(1, 1, "100", "100"), rules))
        assertNotNull(SheetProEngine.evaluateConditionalRule(CellEntry(2, 1, "250", "250"), rules))

        // Fill Series & Text to Columns
        val engine = FormulaEngine()
        val baseSeries = MonoWorksheet(cells = listOf(CellEntry(0, 0, "2"), CellEntry(1, 0, "4")))
        val filled = SheetProEngine.fillSeries(baseSeries, 0, 0, 4, 0, engine)
        val filledMap = filled.cells.associateBy { it.row to it.col }
        assertEquals("10", filledMap[4 to 0]?.rawInput)

        val splitBase = MonoWorksheet(cells = listOf(CellEntry(0, 0, "Alpha,Beta,Gamma", "Alpha,Beta,Gamma")))
        val splitOut = SheetProEngine.textToColumns(splitBase, 0, ",").cells.associateBy { it.row to it.col }
        assertEquals("Alpha", splitOut[0 to 0]?.cachedDisplay)
        assertEquals("Beta", splitOut[0 to 1]?.cachedDisplay)
        assertEquals("Gamma", splitOut[0 to 2]?.cachedDisplay)

        // Goal Seek
        val wb = engine.recalculate(
            MonoWorkbook(
                id = "gs-1",
                title = "GoalSeek",
                sheets = listOf(MonoWorksheet(cells = listOf(CellEntry(0, 0, "2"), CellEntry(0, 1, "=A1*4+10"))))
            )
        )
        val solved = SheetProEngine.goalSeek(wb, engine, targetRow = 0, targetCol = 1, targetValue = 50.0, changingRow = 0, changingCol = 0)
        assertNotNull(solved)
        assertEquals(10.0, solved!!, 1e-3)
    }

    @Test
    fun `monodoc engine handles undo redo, regex find replace, toc, track changes, mail merge, and proofing`() {
        val engine = MonoDocEngine()
        val initial = MonoDocDocument(
            id = "doc-1",
            title = "Test",
            trackChangesEnabled = true,
            blocks = listOf(
                DocBlock(id = "h1", text = "Overview", styleType = ParagraphStyleType.HEADING_1),
                DocBlock(id = "h2", text = "Budget", styleType = ParagraphStyleType.HEADING_2),
                DocBlock(id = "p1", text = "Item 101 and Item 202 for {{Name}}")
            )
        )
        val (replaced, count) = engine.replaceAll(initial, "Item \\d+", "SKU", useRegex = true)
        assertEquals(2, count)
        assertEquals("SKU and SKU for {{Name}}", replaced.blocks[2].text)

        engine.recordUndo(initial)
        assertTrue(engine.canUndo())
        val undone = engine.undo(replaced)
        assertNotNull(undone)
        assertEquals("Item 101 and Item 202 for {{Name}}", undone!!.blocks[2].text)

        val toc = engine.generateTocBlocks(initial)
        assertTrue(toc.any { it.text.contains("1. Overview") })
        assertTrue(toc.any { it.text.contains("1.1 Budget") })

        val revDoc = engine.recordRevision(initial, "p1", "Item 101 and Item 202 for {{Name}}", "Updated body")
            .let { d -> d.copy(blocks = d.blocks.map { if (it.id == "p1") it.copy(text = "Updated body") else it }) }
        val revId = revDoc.revisions.first().id
        val rejected = engine.rejectRevision(revDoc, revId)
        assertEquals(RevisionStatus.REJECTED, rejected.revisions.first().status)
        assertEquals("Item 101 and Item 202 for {{Name}}", rejected.blocks[2].text)

        assertEquals(listOf("Name"), MailMergeEngine.extractMergeFields(initial))
        val merged = MailMergeEngine.mergeDocument(initial, mapOf("Name" to "Ada Lovelace"))
        assertEquals("Item 101 and Item 202 for Ada Lovelace", merged.blocks[2].text)

        val report = MonoProofingEngine.checkText("This document has  repeated repeated words.")
        assertTrue(report.grammarIssues.isNotEmpty())
        assertTrue(MonoProofingEngine.synonymsFor("fast").contains("quick"))
    }

    @Test
    fun `mononotes math solver, wiki links, shape recognition, and monodoc conversion work`() {
        val math = NotebookProHelper.solveMathLine("sqrt(16) + 2^3")
        assertNotNull(math)
        assertEquals(12.0, math!!, 1e-6)

        val links = NotebookProHelper.extractWikiLinks("See [[Architecture]] and [[Sprint Plan]] plus [[Architecture]].")
        assertEquals(listOf("Architecture", "Sprint Plan"), links)

        val lineStroke = InkStroke(points = listOf(InkPoint(0.1f, 0.1f), InkPoint(0.2f, 0.12f), InkPoint(0.4f, 0.14f), InkPoint(0.8f, 0.15f)))
        val snapped = NotebookProHelper.recognizeShapeFromStroke(lineStroke)
        assertNotNull(snapped)
        assertEquals(2, snapped!!.points.size)

        val converted = NotebookProHelper.convertPageToMonoDoc(MonoNotePage(title = "Spec", bodyText = "Offline spec line"), "Design")
        assertEquals("Spec", converted.title)
        assertTrue(converted.blocks.any { it.text == "Offline spec line" })
    }

    @Test
    fun `monopublish resolves linked text overflow and applies mail merge`() {
        val page = PublishPage(id = "pg1", label = "Front")
        val longStory = (1..40).joinToString(" ") { "word$it" }
        val box2 = PublishElement(id = "b2", pageId = "pg1", kind = PublishBoxKind.LINKED_TEXT_BOX, title = "Col 2", text = "", wRatio = 0.4f, hRatio = 0.14f)
        val box1 = PublishElement(id = "b1", pageId = "pg1", kind = PublishBoxKind.LINKED_TEXT_BOX, title = "Col 1", text = longStory, linkedNextId = "b2", wRatio = 0.4f, hRatio = 0.14f)
        val mergeBox = PublishElement(id = "m1", pageId = "pg1", kind = PublishBoxKind.TEXT_BOX, title = "Greeting", text = "Hello {{Name}}!")
        val doc = PublishDocument(pages = listOf(page), elements = listOf(box1, box2, mergeBox))

        val flow = MonoPublishRenderer.resolveLinkedTextFlow(doc)
        assertTrue(flow.assignedText["b1"].orEmpty().isNotEmpty())
        assertTrue(flow.assignedText["b2"].orEmpty().isNotEmpty())

        val records = MonoPublishRenderer.parseCsvRecords("Name,Role\nAda,Engineer\nGrace,Admiral")
        val merged = MonoPublishRenderer.applyMailMerge(doc, records)
        assertEquals(2, merged.pages.size)
        assertTrue(merged.elements.any { it.text == "Hello Ada!" })
        assertTrue(merged.elements.any { it.text == "Hello Grace!" })
    }

    @Test
    fun `monodata validation, calculated fields, query builder, and security hashing work`() {
        val fields = listOf(
            DataFieldDef("sku", DataFieldType.TEXT, isRequired = true, inputMask = "UPPER_CODE"),
            DataFieldDef("qty", DataFieldType.INTEGER, validationRule = ">0"),
            DataFieldDef("price", DataFieldType.CURRENCY, validationRule = ">=0"),
            DataFieldDef("total", DataFieldType.CALCULATED, calculatedExpr = "qty * price")
        )
        val ok = MonoDataEngine.validateAndComputeFields(fields, mapOf("sku" to "abc-1", "qty" to "3", "price" to "12.5"))
        assertTrue(ok.isSuccess)
        assertEquals("ABC-1", ok.getOrThrow()["sku"])
        assertEquals("37.50", ok.getOrThrow()["total"])

        val bad = MonoDataEngine.validateAndComputeFields(fields, mapOf("sku" to "abc-1", "qty" to "0", "price" to "12.5"))
        assertTrue(bad.isFailure)

        val sql = MonoDataEngine.buildSqlFromQuery(
            SavedQueryDef(name = "HighQty", mode = QueryMode.SELECT, tableName = "products", whereClause = "qty > :minQty", sortColumn = "qty", sortDesc = true)
        )
        assertEquals("SELECT * FROM \"products\" WHERE qty > :minQty ORDER BY \"qty\" DESC;", sql)

        val hash = MonoSecurityHelper.hashPassword("mono-secret")
        assertTrue(MonoSecurityHelper.verifyPassword("mono-secret", hash))
        assertFalse(MonoSecurityHelper.verifyPassword("wrong", hash))
    }
}
