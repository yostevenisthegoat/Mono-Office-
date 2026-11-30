package com.example.monooffice.engines.monoslide

import com.squareup.moshi.JsonClass
import java.util.UUID

enum class SlideDeckTheme(
    val label: String,
    val bgHex: String,
    val surfaceHex: String,
    val textHex: String,
    val accentHex: String
) {
    MONO_DARK("Mono Dark", "#141414", "#222222", "#F5F5F5", "#6B8AFF"),
    MONO_PAPER("Mono Paper", "#FFFFFF", "#F1F3F5", "#171717", "#2D55E5"),
    SLATE_EXEC("Slate Executive", "#1C2430", "#293445", "#F8FAFC", "#45B884"),
    WARM_EDITORIAL("Warm Editorial", "#F6F3EE", "#EAE4DA", "#1E1B18", "#B36816")
}

enum class SlideLayoutPreset(val label: String) {
    TITLE("Title Slide"),
    TITLE_CONTENT("Title & Content"),
    TWO_COLUMN("Two Columns"),
    BLANK("Blank Canvas")
}

enum class SlideTransitionType(val label: String) {
    NONE("None"),
    FADE("Fade"),
    PUSH("Slide Push")
}

enum class SlideElementKind {
    TEXT_BOX,
    RECTANGLE,
    CIRCLE,
    LINE,
    IMAGE
}

@JsonClass(generateAdapter = true)
data class SlideElementModel(
    val id: String = UUID.randomUUID().toString(),
    val kind: SlideElementKind = SlideElementKind.TEXT_BOX,
    val xRatio: Float = 0.08f,
    val yRatio: Float = 0.12f,
    val wRatio: Float = 0.84f,
    val hRatio: Float = 0.2f,
    val text: String = "",
    val fontSizeSp: Float = 20f,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val textColorHex: String? = null,
    val fillColorHex: String? = null,
    val imagePath: String? = null
)

@JsonClass(generateAdapter = true)
data class SlideMasterConfig(
    val headerBadge: String = "",
    val footerText: String = "",
    val showSlideNumber: Boolean = true
)

@JsonClass(generateAdapter = true)
data class MonoSlide(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "Untitled Slide",
    val layout: SlideLayoutPreset = SlideLayoutPreset.TITLE_CONTENT,
    val transition: SlideTransitionType = SlideTransitionType.FADE,
    val speakerNotes: String = "",
    val isHidden: Boolean = false,
    val durationSeconds: Int = 0,
    val elements: List<SlideElementModel> = defaultElementsForLayout(SlideLayoutPreset.TITLE_CONTENT)
)

@JsonClass(generateAdapter = true)
data class MonoPresentation(
    val id: String,
    val title: String,
    val theme: SlideDeckTheme = SlideDeckTheme.MONO_DARK,
    val master: SlideMasterConfig = SlideMasterConfig(),
    val slides: List<MonoSlide> = listOf(
        MonoSlide(
            title = "Title Slide",
            layout = SlideLayoutPreset.TITLE,
            elements = defaultElementsForLayout(SlideLayoutPreset.TITLE)
        )
    )
)

fun defaultElementsForLayout(layout: SlideLayoutPreset): List<SlideElementModel> = when (layout) {
    SlideLayoutPreset.TITLE -> listOf(
        SlideElementModel(
            xRatio = 0.1f, yRatio = 0.30f, wRatio = 0.8f, hRatio = 0.22f,
            text = "Presentation Title", fontSizeSp = 30f, bold = true
        ),
        SlideElementModel(
            xRatio = 0.15f, yRatio = 0.56f, wRatio = 0.7f, hRatio = 0.14f,
            text = "Subtitle or Author", fontSizeSp = 17f
        )
    )
    SlideLayoutPreset.TITLE_CONTENT -> listOf(
        SlideElementModel(
            xRatio = 0.08f, yRatio = 0.10f, wRatio = 0.84f, hRatio = 0.16f,
            text = "Slide Heading", fontSizeSp = 24f, bold = true
        ),
        SlideElementModel(
            xRatio = 0.08f, yRatio = 0.30f, wRatio = 0.84f, hRatio = 0.58f,
            text = "• Key point one\n• Key point two\n• Key point three", fontSizeSp = 17f
        )
    )
    SlideLayoutPreset.TWO_COLUMN -> listOf(
        SlideElementModel(
            xRatio = 0.08f, yRatio = 0.10f, wRatio = 0.84f, hRatio = 0.16f,
            text = "Comparison", fontSizeSp = 24f, bold = true
        ),
        SlideElementModel(
            xRatio = 0.08f, yRatio = 0.30f, wRatio = 0.40f, hRatio = 0.58f,
            text = "Column A\n• Detail", fontSizeSp = 16f
        ),
        SlideElementModel(
            xRatio = 0.52f, yRatio = 0.30f, wRatio = 0.40f, hRatio = 0.58f,
            text = "Column B\n• Detail", fontSizeSp = 16f
        )
    )
    SlideLayoutPreset.BLANK -> emptyList()
}
