package com.example.monooffice.engines.monoslide

import com.squareup.moshi.JsonClass
import java.util.UUID

enum class SlideSizePreset(val label: String, val aspectRatio: Float) {
    WIDESCREEN_16_9("16:9 Widescreen", 16f / 9f),
    STANDARD_4_3("4:3 Standard", 4f / 3f),
    PORTRAIT_3_4("3:4 Tall", 3f / 4f)
}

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
    WARM_EDITORIAL("Warm Editorial", "#F6F3EE", "#EAE4DA", "#1E1B18", "#B36816"),
    CYBER_TEAL("Cyber Teal", "#0B1922", "#132938", "#E2F1F8", "#22D3EE"),
    FOREST_SAGE("Forest Sage", "#F2F7F4", "#E1EDE6", "#14291E", "#15803D")
}

enum class SlideLayoutPreset(val label: String) {
    TITLE("Title Slide"),
    TITLE_CONTENT("Title & Content"),
    TWO_COLUMN("Two Columns"),
    SECTION_HEADER("Section Header"),
    BLANK("Blank Canvas")
}

enum class SlideTransitionType(val label: String) {
    NONE("None"),
    FADE("Fade"),
    PUSH("Slide Push"),
    MORPH("Morph"),
    WIPE("Wipe"),
    SPLIT("Split")
}

enum class SlideAnimationType(val label: String) {
    NONE("None"),
    ENTRANCE_FADE("Appear Fade"),
    ENTRANCE_SLIDE("Fly In"),
    EMPHASIS_PULSE("Pulse"),
    EXIT_FADE("Fade Out"),
    MOTION_ARC("Motion Path")
}

enum class SlideElementKind(val label: String) {
    TEXT_BOX("Text Box"),
    WORDART("WordArt"),
    RECTANGLE("Rectangle"),
    CIRCLE("Circle"),
    ARROW("Arrow"),
    STAR("Star"),
    CALLOUT("Callout"),
    LINE("Line"),
    ICON("Icon Badge"),
    IMAGE("Image"),
    TABLE("Table"),
    CHART("Chart"),
    SMARTART("Diagram"),
    EQUATION("Equation"),
    HYPERLINK("Hyperlink"),
    MODEL_3D("3D Model"),
    AUDIO("Audio Clip"),
    VIDEO("Video Clip")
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
    val imagePath: String? = null,
    val rotationDeg: Float = 0f,
    val opacity: Float = 1f,
    val groupId: String? = null,
    val zOrder: Int = 0,
    val animation: SlideAnimationType = SlideAnimationType.NONE,
    val animDurationMs: Int = 450,
    val animDelayMs: Int = 0,
    val animOrder: Int = 1,
    val tableRows: List<List<String>> = emptyList(),
    val chartData: List<Float> = emptyList(),
    val mediaPath: String? = null,
    val hyperlinkTarget: String? = null
)

@JsonClass(generateAdapter = true)
data class SlideMasterConfig(
    val headerBadge: String = "",
    val footerText: String = "",
    val showSlideNumber: Boolean = true
)

@JsonClass(generateAdapter = true)
data class CustomSlideShow(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val slideIds: List<String> = emptyList()
)

@JsonClass(generateAdapter = true)
data class SlideMacro(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val actions: List<String> = emptyList()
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
    val elements: List<SlideElementModel> = defaultElementsForLayout(SlideLayoutPreset.TITLE_CONTENT),
    val backgroundColorHex: String? = null,
    val backgroundGradientHex: String? = null,
    val backgroundImagePath: String? = null,
    val transitionDurationMs: Int = 450,
    val transitionSound: Boolean = false,
    val autoAdvanceSec: Int = 0,
    val narrationAudioPath: String? = null,
    val comments: List<String> = emptyList()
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
    ),
    val slideSize: SlideSizePreset = SlideSizePreset.WIDESCREEN_16_9,
    val customShows: List<CustomSlideShow> = emptyList(),
    val macros: List<SlideMacro> = emptyList(),
    val passwordHash: String? = null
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
    SlideLayoutPreset.SECTION_HEADER -> listOf(
        SlideElementModel(
            xRatio = 0.10f, yRatio = 0.36f, wRatio = 0.80f, hRatio = 0.24f,
            text = "Section Title", fontSizeSp = 28f, bold = true
        ),
        SlideElementModel(
            kind = SlideElementKind.LINE,
            xRatio = 0.10f, yRatio = 0.62f, wRatio = 0.35f, hRatio = 0.04f,
            fillColorHex = "#6B8AFF"
        )
    )
    SlideLayoutPreset.BLANK -> emptyList()
}
