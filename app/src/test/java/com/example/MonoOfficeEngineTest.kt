package com.example

import com.example.monooffice.engines.monodoc.DocBlock
import com.example.monooffice.engines.monodoc.MonoDocDocument
import com.example.monooffice.engines.monodoc.MonoDocEngine
import com.example.monooffice.engines.monosheet.CellEntry
import com.example.monooffice.engines.monosheet.CellStyle
import com.example.monooffice.engines.monosheet.MonoWorkbook
import com.example.monooffice.engines.monosheet.MonoWorksheet
import com.example.monooffice.engines.monosheet.NumberFormatType
import com.example.monooffice.engines.monosheet.FormulaEngine
import com.example.monooffice.core.database.CalendarEventEntity
import com.example.monooffice.core.database.ContactEntity
import com.example.monooffice.features.math.evalMathExpression
import com.example.monooffice.features.suite.IcsCodec
import com.example.monooffice.features.suite.VcfCodec
import com.example.monooffice.features.suite.escapeCsvCell
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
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
    fun `doc engine undo redo and regex find replace work accurately`() {
        val engine = MonoDocEngine()
        val initial = MonoDocDocument(
            id = "doc-1",
            title = "Test",
            blocks = listOf(DocBlock(text = "Item 101 and Item 202"))
        )
        val (replaced, count) = engine.replaceAll(initial, "Item \\d+", "SKU", useRegex = true)
        assertEquals(2, count)
        assertEquals("SKU and SKU", replaced.blocks.first().text)

        engine.recordUndo(initial)
        assertTrue(engine.canUndo())
        val undone = engine.undo(replaced)
        assertNotNull(undone)
        assertEquals("Item 101 and Item 202", undone!!.blocks.first().text)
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
