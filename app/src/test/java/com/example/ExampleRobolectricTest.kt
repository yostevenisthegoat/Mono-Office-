package com.example

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.monooffice.core.database.MonoDatabase
import com.example.monooffice.core.database.MonoRepository
import com.example.monooffice.core.model.MonoDocumentType
import com.example.monooffice.core.storage.LocalStorageManager
import com.example.monooffice.engines.monodoc.DocBlock
import com.example.monooffice.engines.monodoc.MonoDocDocument
import com.example.monooffice.engines.monodoc.TextSpanRun
import com.example.monooffice.engines.monosheet.CellEntry
import com.example.monooffice.engines.monosheet.MonoWorkbook
import com.example.monooffice.engines.monosheet.MonoWorksheet
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    private lateinit var context: Context
    private lateinit var db: MonoDatabase
    private lateinit var repository: MonoRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, MonoDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = MonoRepository(db, LocalStorageManager(context))
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `app name is MonoOffice and no INTERNET permission is declared`() {
        val appName = context.getString(R.string.app_name)
        assertEquals("MonoOffice", appName)

        val pkgInfo = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_PERMISSIONS
        )
        val perms = pkgInfo.requestedPermissions?.toList().orEmpty()
        assertFalse("Core MonoOffice build must not declare INTERNET permission", perms.contains(Manifest.permission.INTERNET))
    }

    @Test
    fun `first milestone acceptance test - create format save reopen Writer document offline`() = runBlocking {
        val created = repository.createDocument(MonoDocumentType.WRITER, "Offline Acceptance Note")
        val loaded = repository.loadWriterDocument(created.id)
        assertNotNull(loaded)

        val formattedDoc = loaded!!.first.copy(
            blocks = listOf(
                DocBlock(
                    text = "MonoOffice runs 100% locally on Android.",
                    runs = listOf(TextSpanRun(start = 0, end = 10, bold = true, italic = true))
                )
            )
        )
        repository.saveWriterDocument(formattedDoc, createVersionLabel = "v1")

        val reopened = repository.loadWriterDocument(created.id)
        assertNotNull(reopened)
        assertFalse(reopened!!.second)
        assertEquals("Offline Acceptance Note", reopened.first.title)
        assertEquals("MonoOffice runs 100% locally on Android.", reopened.first.blocks.first().text)
        assertTrue(reopened.first.blocks.first().runs.first().bold)
        assertTrue(reopened.first.blocks.first().runs.first().italic)

        val pkgFile = File(repository.getMetadata(created.id)!!.filePath)
        val pkg = repository.storage.readPackage(pkgFile)
        assertNotNull(pkg)
        assertTrue(pkg!!.integrityValid)
    }

    @Test
    fun `writer ODT export and re-import round trip and PDF generation work offline`() {
        val doc = MonoDocDocument(
            id = "odt-test",
            title = "Odt Roundtrip",
            blocks = listOf(
                DocBlock(text = "Heading Text"),
                DocBlock(text = "Second paragraph content")
            )
        )
        val odtStream = ByteArrayOutputStream()
        repository.docEngine.exportToOdt(doc, odtStream)
        val imported = repository.docEngine.importFromOdt("Odt Roundtrip", odtStream.toByteArray())
        assertEquals(2, imported.blocks.size)
        assertEquals("Heading Text", imported.blocks[0].text)
        assertEquals("Second paragraph content", imported.blocks[1].text)

        val pdfStream = ByteArrayOutputStream()
        repository.docEngine.exportToPdf(doc, pdfStream)
        val pdfBytes = pdfStream.toByteArray()
        assertTrue(pdfBytes.size > 100)
        assertEquals("%PDF", String(pdfBytes.copyOfRange(0, 4)))
    }

    @Test
    fun `sheets save reopen and formula recalculation work offline`() = runBlocking {
        val created = repository.createDocument(MonoDocumentType.SHEETS, "Budget Sheet")
        val wb = MonoWorkbook(
            id = created.id,
            title = "Budget Sheet",
            sheets = listOf(
                MonoWorksheet(
                    name = "Sheet1",
                    cells = listOf(
                        CellEntry(row = 0, col = 0, rawInput = "10"),
                        CellEntry(row = 1, col = 0, rawInput = "25"),
                        CellEntry(row = 2, col = 0, rawInput = "=SUM(A1:A2)*2")
                    )
                )
            )
        )
        val recalced = repository.formulaEngine.recalculate(wb)
        repository.saveWorkbook(recalced)

        val reopened = repository.loadWorkbook(created.id)
        assertNotNull(reopened)
        val formulaCell = reopened!!.sheets.first().cells.first { it.row == 2 && it.col == 0 }
        assertEquals("70", formulaCell.cachedDisplay)
    }
}
