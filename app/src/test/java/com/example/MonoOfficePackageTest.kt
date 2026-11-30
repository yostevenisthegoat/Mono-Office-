package com.example

import com.example.monooffice.core.model.MonoDocumentType
import com.example.monooffice.core.model.PackageManifest
import com.example.monooffice.engines.monodoc.DocBlock
import com.example.monooffice.engines.monodoc.MonoDocDocument
import com.example.monooffice.engines.monodoc.MonoDocEngine
import com.example.monooffice.engines.monosheet.FormulaEngine
import com.example.monooffice.features.data.DbTemplateKind
import com.example.monooffice.features.publish.PublishTemplateCatalog
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class MonoOfficePackageTest {

    @Test
    fun `manifest declares zero internet permission and app_name is MonoOffice`() {
        val manifestFile = listOf(
            File("src/main/AndroidManifest.xml"),
            File("app/src/main/AndroidManifest.xml")
        ).first { it.exists() }
        val manifestText = manifestFile.readText()
        assertFalse("Manifest must not request INTERNET", manifestText.contains("android.permission.INTERNET"))

        val stringsFile = listOf(
            File("src/main/res/values/strings.xml"),
            File("app/src/main/res/values/strings.xml")
        ).first { it.exists() }
        assertTrue(stringsFile.readText().contains(">MonoOffice<"))
    }

    @Test
    fun `suite strictly exposes the 6 core MonoOffice apps and catalogs`() {
        assertEquals(listOf(MonoDocumentType.WRITER, MonoDocumentType.SHEETS, MonoDocumentType.SLIDES, MonoDocumentType.NOTEBOOK), MonoDocumentType.entries)
        assertEquals(19, PublishTemplateCatalog.templates().size)
        assertEquals(5, DbTemplateKind.entries.size)
    }

    @Test
    fun `native modoc ZIP package preserves content and SHA-256 checksum`() {
        val docEngine = MonoDocEngine()
        val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
        val manifestAdapter = moshi.adapter(PackageManifest::class.java)

        val doc = MonoDocDocument(
            id = "doc-pkg-1",
            title = "Quarterly Report",
            blocks = listOf(DocBlock(text = "100% local offline document."))
        )
        val contentBytes = docEngine.toJson(doc).toByteArray(Charsets.UTF_8)
        val sha = MessageDigest.getInstance("SHA-256").digest(contentBytes).joinToString("") { "%02x".format(it) }
        val manifest = PackageManifest(
            documentId = doc.id,
            docType = MonoDocumentType.WRITER.name,
            title = doc.title,
            createdAt = 1000L,
            updatedAt = 2000L,
            contentSha256 = sha
        )

        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zos ->
            zos.putNextEntry(ZipEntry("mimetype"))
            zos.write(MonoDocumentType.WRITER.mimeType.toByteArray(Charsets.UTF_8))
            zos.closeEntry()
            zos.putNextEntry(ZipEntry("manifest.json"))
            zos.write(manifestAdapter.toJson(manifest).toByteArray(Charsets.UTF_8))
            zos.closeEntry()
            zos.putNextEntry(ZipEntry("content.json"))
            zos.write(contentBytes)
            zos.closeEntry()
        }

        var readManifest: PackageManifest? = null
        var readContent: ByteArray? = null
        ZipInputStream(ByteArrayInputStream(out.toByteArray())).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                when (entry.name) {
                    "manifest.json" -> readManifest = manifestAdapter.fromJson(zis.readBytes().toString(Charsets.UTF_8))
                    "content.json" -> readContent = zis.readBytes()
                }
                entry = zis.nextEntry
            }
        }

        assertNotNull(readManifest)
        assertNotNull(readContent)
        val actualSha = MessageDigest.getInstance("SHA-256").digest(readContent!!).joinToString("") { "%02x".format(it) }
        assertEquals(readManifest!!.contentSha256, actualSha)
        val parsed = docEngine.fromJson(readContent!!.toString(Charsets.UTF_8))
        assertEquals("Quarterly Report", parsed?.title)
        assertEquals("100% local offline document.", parsed?.blocks?.first()?.text)
    }

    @Test
    fun `sheets CSV import and export round trip works offline`() {
        val engine = FormulaEngine()
        val csv = "Item,Qty,Price,Total\nNotebook,3,12.5,=B2*C2\nPen,10,1.5,=B3*C3\n"
        val wb = engine.importCsv("Supplies", csv)
        val outCsv = engine.exportCsv(wb.sheets.first())
        assertTrue(outCsv.contains("Notebook,3,12.5,37.5"))
        assertTrue(outCsv.contains("Pen,10,1.5,15"))
    }
}
