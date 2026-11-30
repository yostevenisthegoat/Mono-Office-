package com.example

import com.example.monooffice.core.database.CalendarEventEntity
import com.example.monooffice.core.database.ContactEntity
import com.example.monooffice.core.database.MailMessageEntity
import com.example.monooffice.core.database.MailRuleEntity
import com.example.monooffice.core.database.ProjectTaskItem
import com.example.monooffice.engines.monodoc.DocBlock
import com.example.monooffice.engines.monodoc.MailMergeEngine
import com.example.monooffice.engines.monodoc.MonoDocDocument
import com.example.monooffice.engines.monodoc.MonoDocEngine
import com.example.monooffice.engines.monodoc.ParagraphStyleType
import com.example.monooffice.engines.monodoc.RevisionStatus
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
import com.example.monooffice.features.math.evalMathExpression
import com.example.monooffice.features.suite.ContactMergeHelper
import com.example.monooffice.features.suite.IcsCodec
import com.example.monooffice.features.suite.MailRuleEngine
import com.example.monooffice.features.suite.ProjectScheduleEngine
import com.example.monooffice.features.suite.VcfCodec
import com.example.monooffice.features.suite.escapeCsvCell
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MonoOfficeEngineTest {

    @Test
    fun `formula engine evaluates arithmetic, functions, cross-sheet refs, and circular detection`() {
        val engine = FormulaEngine()
        val wb = MonoWorkbook(
            id = "wb-1",
            title = "Engine Test",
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
                        CellEntry(0, 1, "=Sheet2!A1 + 5")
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
    }

    @Test
    fun `sheet pro engine handles pivot summary, conditional rules, and goal seek`() {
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
        assertEquals("2", pivotMap[1 to 2]?.cachedDisplay)
        assertEquals("Grand Total", pivotMap[3 to 0]?.cachedDisplay)
        assertEquals("500", pivotMap[3 to 1]?.cachedDisplay)

        val rules = listOf(
            ConditionalFormatRule(col = 1, condition = ConditionalCondition.GREATER_THAN, threshold = "200")
        )
        assertNull(SheetProEngine.evaluateConditionalRule(CellEntry(1, 1, "100", "100"), rules))
        assertNotNull(SheetProEngine.evaluateConditionalRule(CellEntry(2, 1, "250", "250"), rules))

        // Goal Seek: A1 = input x, B1 = A1 * 4 + 10 -> solve B1 = 50 => x = 10
        val engine = FormulaEngine()
        val wb = engine.recalculate(
            MonoWorkbook(
                id = "gs-1",
                title = "GoalSeek",
                sheets = listOf(
                    MonoWorksheet(
                        cells = listOf(
                            CellEntry(0, 0, "2"),
                            CellEntry(0, 1, "=A1*4+10")
                        )
                    )
                )
            )
        )
        val solved = SheetProEngine.goalSeek(wb, engine, targetRow = 0, targetCol = 1, targetValue = 50.0, changingRow = 0, changingCol = 0)
        assertNotNull(solved)
        assertEquals(10.0, solved!!, 1e-3)
    }

    @Test
    fun `doc engine undo redo, regex find replace, toc, track changes, and mail merge work accurately`() {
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

        // TOC generation
        val toc = engine.generateTocBlocks(initial)
        assertTrue(toc.any { it.text.contains("1. Overview") })
        assertTrue(toc.any { it.text.contains("1.1 Budget") })

        // Track changes record + reject restores original text
        val revDoc = engine.recordRevision(initial, "p1", "Item 101 and Item 202 for {{Name}}", "Updated body")
            .let { d ->
                d.copy(blocks = d.blocks.map { if (it.id == "p1") it.copy(text = "Updated body") else it })
            }
        assertEquals(1, revDoc.revisions.size)
        val revId = revDoc.revisions.first().id
        val rejected = engine.rejectRevision(revDoc, revId)
        assertEquals(RevisionStatus.REJECTED, rejected.revisions.first().status)
        assertEquals("Item 101 and Item 202 for {{Name}}", rejected.blocks[2].text)

        // Mail merge
        val fields = MailMergeEngine.extractMergeFields(initial)
        assertEquals(listOf("Name"), fields)
        val merged = MailMergeEngine.mergeDocument(initial, mapOf("Name" to "Ada Lovelace"))
        assertEquals("Item 101 and Item 202 for Ada Lovelace", merged.blocks[2].text)
    }

    @Test
    fun `suite pro helpers execute mail rules, duplicate contact merge, and project critical path`() {
        val msg = MailMessageEntity(
            id = "m-1",
            folder = "INBOX",
            fromAddress = "billing@vendor.local",
            toAddress = "me@monooffice.local",
            subject = "Monthly Invoice #42",
            body = "Please review.",
            timestamp = 1000L,
            isRead = false,
            isStarred = false
        )
        val rules = listOf(
            MailRuleEntity(id = "r1", name = "Archive Invoices", matchField = "SUBJECT", matchValue = "invoice", actionType = "MOVE_FOLDER", targetFolder = "ARCHIVE"),
            MailRuleEntity(id = "r2", name = "Star Billing", matchField = "FROM", matchValue = "billing@", actionType = "STAR")
        )
        val processed = MailRuleEngine.applyRulesToMessage(msg, rules)
        assertEquals("ARCHIVE", processed.folder)
        assertTrue(processed.isStarred)
        assertFalse(processed.isRead)

        val contacts = listOf(
            ContactEntity(id = "c1", fullName = "Grace Hopper", email = "grace@navy.mil", phone = ""),
            ContactEntity(id = "c2", fullName = "Grace Hopper", email = "", phone = "+1-555-0199", organization = "COBOL Lab")
        )
        val clusters = ContactMergeHelper.findDuplicateClusters(contacts)
        assertEquals(1, clusters.size)
        val mergedContact = ContactMergeHelper.mergeCluster(clusters.first())
        assertEquals("grace@navy.mil", mergedContact.email)
        assertEquals("+1-555-0199", mergedContact.phone)
        assertEquals("COBOL Lab", mergedContact.organization)

        val tasks = listOf(
            ProjectTaskItem(id = "t1", name = "Design", startDay = 1, durationDays = 3),
            ProjectTaskItem(id = "t2", name = "Build", startDay = 4, durationDays = 5, dependsOnId = "t1"),
            ProjectTaskItem(id = "t3", name = "Docs", startDay = 1, durationDays = 2)
        )
        val crit = ProjectScheduleEngine.computeCriticalPathIds(tasks)
        assertEquals(setOf("t1", "t2"), crit)
        val csv = ProjectScheduleEngine.exportScheduleToCsv(tasks, crit)
        assertTrue(csv.contains("\"Build\",4,5,0"))
        assertTrue(csv.contains(",YES"))
    }

    @Test
    fun `math expression evaluator handles scientific expressions`() {
        val res = evalMathExpression("sqrt(16) + 2^3 - cos(0)", 0.0)
        assertNotNull(res)
        assertEquals(11.0, res!!, 1e-6)
    }

    @Test
    fun `ics and vcf codecs round trip events and contacts cleanly`() {
        val events = listOf(
            CalendarEventEntity(
                id = "ev-1",
                title = "Design Review",
                description = "Check layout",
                location = "Room A",
                dateIso = "2026-12-01",
                startTime = "10:30",
                endTime = "11:15",
                calendarName = "Work",
                recurrence = "WEEKLY"
            )
        )
        val ics = IcsCodec.exportEvents(events)
        val parsedEvents = IcsCodec.parseEvents(ics)
        assertEquals(1, parsedEvents.size)
        assertEquals("Design Review", parsedEvents.first().title)
        assertEquals("2026-12-01", parsedEvents.first().dateIso)
        assertEquals("10:30", parsedEvents.first().startTime)
        assertEquals("WEEKLY", parsedEvents.first().recurrence)

        val contacts = listOf(
            ContactEntity(
                id = "c-1",
                fullName = "Ada Lovelace",
                phone = "+15550101",
                email = "ada@example.org",
                organization = "Analytical Engines",
                groupName = "Work"
            )
        )
        val vcf = VcfCodec.exportContacts(contacts)
        val parsedContacts = VcfCodec.parseContacts(vcf)
        assertEquals(1, parsedContacts.size)
        assertEquals("Ada Lovelace", parsedContacts.first().fullName)
        assertEquals("ada@example.org", parsedContacts.first().email)
        assertEquals("Work", parsedContacts.first().groupName)

        assertEquals("\"hello, \"\"world\"\"\"", escapeCsvCell("hello, \"world\""))
    }
}
