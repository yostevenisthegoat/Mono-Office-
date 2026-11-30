package com.example.monooffice.features.publish

import com.squareup.moshi.JsonClass
import java.util.UUID

enum class PublishPageSize(
    val label: String,
    val widthPt: Float,
    val heightPt: Float
) {
    LETTER("US Letter (8.5×11\")", 612f, 792f),
    A4("A4 (210×297mm)", 595f, 842f),
    POSTER("Poster (18×24\")", 720f, 960f),
    BROCHURE_TRIFOLD("Tri-Fold Brochure", 792f, 612f),
    BUSINESS_CARD("Business Card (3.5×2\")", 504f, 288f),
    CUSTOM("Custom Size", 612f, 792f)
}

enum class PublishBoxKind(val label: String) {
    TEXT_BOX("Text Box"),
    LINKED_TEXT_BOX("Linked Text"),
    IMAGE("Picture"),
    SHAPE_RECT("Rectangle"),
    SHAPE_CIRCLE("Circle / Badge"),
    WORDART("WordArt"),
    TABLE("Table"),
    CHART("Bar Chart"),
    HEADER("Header Frame"),
    FOOTER("Footer Frame")
}

@JsonClass(generateAdapter = true)
data class PublishColorScheme(
    val id: String,
    val name: String,
    val primaryHex: String,
    val secondaryHex: String,
    val accentHex: String,
    val surfaceHex: String,
    val textHex: String
)

object PublishColorSchemes {
    val ALL: List<PublishColorScheme> = listOf(
        PublishColorScheme("cobalt", "Cobalt Press", "#2D55E5", "#1E263D", "#38BDF8", "#FFFFFF", "#141824"),
        PublishColorScheme("emerald", "Emerald Studio", "#1E8458", "#133326", "#45B884", "#FAFDFB", "#12211A"),
        PublishColorScheme("amber", "Warm Amber", "#B36816", "#3D250D", "#E39B4B", "#FFFBF5", "#26190D"),
        PublishColorScheme("crimson", "Crimson Editorial", "#B83A44", "#2E1518", "#E06C75", "#FFFFFF", "#1D1415"),
        PublishColorScheme("graphite", "Graphite Mono", "#171717", "#475569", "#94A3B8", "#FAFAFA", "#171717"),
        PublishColorScheme("iris", "Iris Minimal", "#5D42D6", "#231942", "#9D85FF", "#FDFCFF", "#18132B")
    )

    fun find(id: String): PublishColorScheme = ALL.firstOrNull { it.id == id } ?: ALL.first()
}

@JsonClass(generateAdapter = true)
data class PublishElement(
    val id: String = UUID.randomUUID().toString(),
    val pageId: String,
    val kind: PublishBoxKind = PublishBoxKind.TEXT_BOX,
    val title: String = "Frame",
    val text: String = "",
    val xRatio: Float = 0.08f,
    val yRatio: Float = 0.12f,
    val wRatio: Float = 0.42f,
    val hRatio: Float = 0.20f,
    val rotationDeg: Float = 0f,
    val opacity: Float = 1f,
    val zOrder: Int = 1,
    val groupId: String? = null,
    val linkedNextId: String? = null,
    val fontFamily: String = "Sans", // Sans, Serif, Mono
    val fontSizePt: Float = 13f,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val textColorHex: String = "#171717",
    val fillHex: String = "#F4F6FA",
    val accentHex: String = "#2D55E5",
    val borderHex: String = "#CBD5E1",
    val borderWidthPt: Float = 1f,
    val imagePath: String? = null,
    val cropZoom: Float = 1f,
    val tableRows: List<List<String>> = emptyList(),
    val chartLabels: List<String> = emptyList(),
    val chartValues: List<Float> = emptyList()
)

@JsonClass(generateAdapter = true)
data class PublishMasterPage(
    val headerText: String = "",
    val footerText: String = "MonoOffice Press • Local Print",
    val showPageNumbers: Boolean = true,
    val pageNumberPrefix: String = "Page ",
    val borderStyle: String = "THIN" // NONE, THIN, DOUBLE, ACCENT
)

@JsonClass(generateAdapter = true)
data class PublishPage(
    val id: String = UUID.randomUUID().toString(),
    val label: String = "Page 1",
    val backgroundHex: String = "#FFFFFF"
)

@JsonClass(generateAdapter = true)
data class PublishDocument(
    val templateName: String = "Newsletter",
    val subtitle: String = "Local Print Edition",
    val pageSize: PublishPageSize = PublishPageSize.A4,
    val customWidthPt: Float = 595f,
    val customHeightPt: Float = 842f,
    val marginPt: Float = 36f,
    val bleedPt: Float = 14f,
    val colorSchemeId: String = "cobalt",
    val fontScheme: String = "Sans",
    val showBleed: Boolean = true,
    val showRulers: Boolean = true,
    val showGuides: Boolean = true,
    val showGridlines: Boolean = false,
    val snapToGrid: Boolean = true,
    val cmykPreview: Boolean = false,
    val passwordHash: String? = null,
    val masterPage: PublishMasterPage = PublishMasterPage(),
    val pages: List<PublishPage> = listOf(PublishPage()),
    val elements: List<PublishElement> = emptyList()
) {
    fun resolvedWidthPt(): Float = if (pageSize == PublishPageSize.CUSTOM) customWidthPt.coerceIn(200f, 2000f) else pageSize.widthPt
    fun resolvedHeightPt(): Float = if (pageSize == PublishPageSize.CUSTOM) customHeightPt.coerceIn(200f, 2000f) else pageSize.heightPt
}

data class PublishTemplateSpec(
    val name: String,
    val category: String,
    val pageSize: PublishPageSize,
    val schemeId: String,
    val description: String,
    val builder: (title: String) -> PublishDocument
)

object PublishTemplateCatalog {
    fun templates(): List<PublishTemplateSpec> = listOf(
        spec("Monthly Newsletter", "Editorial", PublishPageSize.A4, "cobalt", "Two-column print newsletter with linked overflow story") { title ->
            val p1 = PublishPage(label = "Front Page")
            val b2 = UUID.randomUUID().toString()
            PublishDocument(
                templateName = "Monthly Newsletter",
                subtitle = "Issue 01 • Offline Press",
                pageSize = PublishPageSize.A4,
                colorSchemeId = "cobalt",
                pages = listOf(p1),
                elements = listOf(
                    PublishElement(pageId = p1.id, kind = PublishBoxKind.WORDART, title = "Masthead", text = title.uppercase(), xRatio = 0.07f, yRatio = 0.07f, wRatio = 0.86f, hRatio = 0.11f, fontSizePt = 26f, bold = true, textColorHex = "#FFFFFF", fillHex = "#2D55E5", borderHex = "#1E263D", zOrder = 1),
                    PublishElement(pageId = p1.id, kind = PublishBoxKind.LINKED_TEXT_BOX, title = "Lead Column 1", text = "Welcome {{Name}} to our fully local editorial bulletin. Stories written in MonoPublish flow smoothly from Column 1 directly into Column 2 when copy exceeds the frame boundary. Edit this text or run Mail Merge from any MonoSheet or MonoData table.", xRatio = 0.07f, yRatio = 0.21f, wRatio = 0.41f, hRatio = 0.44f, linkedNextId = b2, fontSizePt = 11.5f, fillHex = "#F8FAFC", zOrder = 2),
                    PublishElement(id = b2, pageId = p1.id, kind = PublishBoxKind.LINKED_TEXT_BOX, title = "Lead Column 2", text = "", xRatio = 0.52f, yRatio = 0.21f, wRatio = 0.41f, hRatio = 0.44f, fontSizePt = 11.5f, fillHex = "#F8FAFC", zOrder = 3),
                    PublishElement(pageId = p1.id, kind = PublishBoxKind.CHART, title = "Quarterly Highlights", text = "Readership Growth", xRatio = 0.07f, yRatio = 0.68f, wRatio = 0.86f, hRatio = 0.23f, chartLabels = listOf("Q1", "Q2", "Q3", "Q4"), chartValues = listOf(42f, 58f, 74f, 96f), fillHex = "#EEF2FF", zOrder = 4)
                )
            )
        },
        spec("Tri-Fold Brochure", "Marketing", PublishPageSize.BROCHURE_TRIFOLD, "emerald", "Three balanced fold panels ready for double-sided print") { title ->
            val p1 = PublishPage(label = "Outer Fold")
            PublishDocument(
                templateName = "Tri-Fold Brochure",
                subtitle = "3-Panel Fold Guide",
                pageSize = PublishPageSize.BROCHURE_TRIFOLD,
                colorSchemeId = "emerald",
                pages = listOf(p1),
                elements = listOf(
                    PublishElement(pageId = p1.id, kind = PublishBoxKind.TEXT_BOX, title = "Panel 1 — Intro", text = "ABOUT US\nCrafted locally on device with zero cloud dependency.", xRatio = 0.04f, yRatio = 0.12f, wRatio = 0.28f, hRatio = 0.74f, fillHex = "#ECFDF5", accentHex = "#1E8458", zOrder = 1),
                    PublishElement(pageId = p1.id, kind = PublishBoxKind.TEXT_BOX, title = "Panel 2 — Specs", text = "KEY FEATURES\n• Vector PDF output\n• Bleed & crop marks\n• Linked text columns", xRatio = 0.36f, yRatio = 0.12f, wRatio = 0.28f, hRatio = 0.74f, fillHex = "#FFFFFF", accentHex = "#1E8458", zOrder = 2),
                    PublishElement(pageId = p1.id, kind = PublishBoxKind.WORDART, title = "Panel 3 — Cover", text = title, xRatio = 0.68f, yRatio = 0.12f, wRatio = 0.28f, hRatio = 0.74f, fontSizePt = 20f, bold = true, textColorHex = "#FFFFFF", fillHex = "#1E8458", zOrder = 3)
                )
            )
        },
        spec("Event Flyer", "Flyers", PublishPageSize.LETTER, "amber", "Bold poster-style flyer with callout badge and schedule table") { title ->
            val p1 = PublishPage(label = "Flyer Front")
            PublishDocument(
                templateName = "Event Flyer",
                subtitle = "Community Print Flyer",
                pageSize = PublishPageSize.LETTER,
                colorSchemeId = "amber",
                pages = listOf(p1),
                elements = listOf(
                    PublishElement(pageId = p1.id, kind = PublishBoxKind.WORDART, title = "Banner", text = title.uppercase(), xRatio = 0.08f, yRatio = 0.08f, wRatio = 0.84f, hRatio = 0.14f, fontSizePt = 24f, bold = true, textColorHex = "#FFFFFF", fillHex = "#B36816", zOrder = 1),
                    PublishElement(pageId = p1.id, kind = PublishBoxKind.SHAPE_CIRCLE, title = "Promo Badge", text = "FREE\nENTRY", xRatio = 0.68f, yRatio = 0.24f, wRatio = 0.22f, hRatio = 0.16f, fontSizePt = 13f, bold = true, textColorHex = "#FFFFFF", fillHex = "#E39B4B", zOrder = 2),
                    PublishElement(pageId = p1.id, kind = PublishBoxKind.TEXT_BOX, title = "Details", text = "Join us for an open workshop showcasing offline creative publishing, local data, and vector design.", xRatio = 0.08f, yRatio = 0.25f, wRatio = 0.56f, hRatio = 0.22f, fillHex = "#FFFBEB", zOrder = 3),
                    PublishElement(pageId = p1.id, kind = PublishBoxKind.TABLE, title = "Schedule", text = "Event Agenda", xRatio = 0.08f, yRatio = 0.52f, wRatio = 0.84f, hRatio = 0.32f, tableRows = listOf(listOf("Time", "Session", "Hall"), listOf("09:30", "Opening Keynote", "Main"), listOf("11:00", "Design Lab", "Studio B"), listOf("14:00", "Print Export Clinic", "Press Room")), fillHex = "#FFFFFF", zOrder = 4)
                )
            )
        },
        spec("Business Card", "Cards", PublishPageSize.BUSINESS_CARD, "graphite", "Crisp 3.5×2\" commercial card with bleed margin") { title ->
            val p1 = PublishPage(label = "Front")
            val p2 = PublishPage(label = "Back", backgroundHex = "#171717")
            PublishDocument(
                templateName = "Business Card",
                subtitle = "3.5×2\" Commercial Print",
                pageSize = PublishPageSize.BUSINESS_CARD,
                colorSchemeId = "graphite",
                pages = listOf(p1, p2),
                elements = listOf(
                    PublishElement(pageId = p1.id, kind = PublishBoxKind.WORDART, title = "Name", text = title, xRatio = 0.08f, yRatio = 0.18f, wRatio = 0.62f, hRatio = 0.26f, fontSizePt = 20f, bold = true, fillHex = "#FFFFFF", borderWidthPt = 0f, zOrder = 1),
                    PublishElement(pageId = p1.id, kind = PublishBoxKind.TEXT_BOX, title = "Contact", text = "{{Role}}\n{{Email}} • {{Phone}}", xRatio = 0.08f, yRatio = 0.50f, wRatio = 0.72f, hRatio = 0.34f, fillHex = "#F4F4F5", zOrder = 2),
                    PublishElement(pageId = p2.id, kind = PublishBoxKind.WORDART, title = "Monogram", text = title.take(2).uppercase(), xRatio = 0.30f, yRatio = 0.26f, wRatio = 0.40f, hRatio = 0.48f, fontSizePt = 28f, bold = true, textColorHex = "#FFFFFF", fillHex = "#27272A", zOrder = 1)
                )
            )
        },
        spec("Event Poster", "Posters", PublishPageSize.POSTER, "crimson", "Large format 18×24\" print poster"),
        spec("Quarterly Magazine", "Editorial", PublishPageSize.A4, "iris", "Feature spread with serif headlines"),
        spec("Product Catalog", "Commerce", PublishPageSize.LETTER, "cobalt", "Structured product grid & pricing table"),
        spec("Restaurant Menu", "Hospitality", PublishPageSize.A4, "amber", "Three-course print menu layout"),
        spec("Workshop Certificate", "Awards", PublishPageSize.LETTER, "emerald", "Mail-merge ready achievement certificate"),
        spec("Conference Badge", "Events", PublishPageSize.BUSINESS_CARD, "cobalt", "Attendee lanyard badge with {{Name}} merge"),
        spec("Real Estate Sheet", "Listings", PublishPageSize.LETTER, "graphite", "Property photo slot & specs summary"),
        spec("Book Cover Wrap", "Publishing", PublishPageSize.POSTER, "iris", "Front, spine & back cover print wrap"),
        spec("Resume One-Pager", "Career", PublishPageSize.A4, "graphite", "Clean typographic CV sheet"),
        spec("Science Fair Board", "Education", PublishPageSize.POSTER, "emerald", "Hypothesis, data chart & conclusion panes"),
        spec("Wedding Invitation", "Cards", PublishPageSize.BUSINESS_CARD, "amber", "Formal serif invite card"),
        spec("Greeting Card", "Cards", PublishPageSize.A4, "crimson", "Foldable celebration greeting layout"),
        spec("Holiday Postcard", "Cards", PublishPageSize.BUSINESS_CARD, "crimson", "Double-sided mailer postcard"),
        spec("Corporate Report Cover", "Business", PublishPageSize.A4, "cobalt", "Executive annual report cover"),
        spec("Press Release", "Editorial", PublishPageSize.LETTER, "graphite", "Standard media release header & copy")
    )

    private fun spec(
        name: String,
        category: String,
        pageSize: PublishPageSize,
        schemeId: String,
        description: String,
        customBuilder: ((String) -> PublishDocument)? = null
    ): PublishTemplateSpec {
        val scheme = PublishColorSchemes.find(schemeId)
        val builder = customBuilder ?: { title ->
            val p1 = PublishPage(label = "Page 1", backgroundHex = scheme.surfaceHex)
            PublishDocument(
                templateName = name,
                subtitle = "$category • ${pageSize.label}",
                pageSize = pageSize,
                colorSchemeId = schemeId,
                pages = listOf(p1),
                elements = listOf(
                    PublishElement(
                        pageId = p1.id,
                        kind = PublishBoxKind.WORDART,
                        title = "Title Banner",
                        text = title.ifBlank { name },
                        xRatio = 0.08f,
                        yRatio = 0.09f,
                        wRatio = 0.84f,
                        hRatio = 0.14f,
                        fontSizePt = 22f,
                        bold = true,
                        textColorHex = "#FFFFFF",
                        fillHex = scheme.primaryHex,
                        accentHex = scheme.accentHex,
                        zOrder = 1
                    ),
                    PublishElement(
                        pageId = p1.id,
                        kind = PublishBoxKind.TEXT_BOX,
                        title = "Primary Copy",
                        text = "$name layout ready for local customization, image placement, mail merge ({{Name}}), and print-ready PDF export.",
                        xRatio = 0.08f,
                        yRatio = 0.27f,
                        wRatio = 0.84f,
                        hRatio = 0.34f,
                        fontSizePt = 13f,
                        textColorHex = scheme.textHex,
                        fillHex = scheme.surfaceHex,
                        accentHex = scheme.accentHex,
                        zOrder = 2
                    ),
                    PublishElement(
                        pageId = p1.id,
                        kind = PublishBoxKind.SHAPE_RECT,
                        title = "Accent Footer Strip",
                        text = "$category Edition • Local Print",
                        xRatio = 0.08f,
                        yRatio = 0.72f,
                        wRatio = 0.84f,
                        hRatio = 0.14f,
                        fontSizePt = 11f,
                        bold = true,
                        textColorHex = "#FFFFFF",
                        fillHex = scheme.secondaryHex,
                        accentHex = scheme.accentHex,
                        zOrder = 3
                    )
                )
            )
        }
        return PublishTemplateSpec(name, category, pageSize, schemeId, description, builder)
    }
}
