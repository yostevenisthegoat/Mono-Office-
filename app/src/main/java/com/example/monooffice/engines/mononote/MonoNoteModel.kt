package com.example.monooffice.engines.mononote

import com.squareup.moshi.JsonClass
import java.util.UUID

@JsonClass(generateAdapter = true)
data class InkPoint(
    val xRatio: Float,
    val yRatio: Float,
    val pressure: Float = 1.0f
)

@JsonClass(generateAdapter = true)
data class InkStroke(
    val id: String = UUID.randomUUID().toString(),
    val colorHex: String = "#F5F5F5",
    val strokeWidthDp: Float = 3f,
    val isHighlighter: Boolean = false,
    val points: List<InkPoint> = emptyList()
)

@JsonClass(generateAdapter = true)
data class NoteChecklistItem(
    val id: String = UUID.randomUUID().toString(),
    val text: String = "",
    val checked: Boolean = false
)

enum class NotePageBackground(val label: String) {
    BLANK("Blank"),
    RULED("Ruled"),
    GRID("Grid"),
    DOTS("Dot Grid")
}

@JsonClass(generateAdapter = true)
data class NoteAudioMemo(
    val id: String = UUID.randomUUID().toString(),
    val label: String = "Voice Memo",
    val filePath: String,
    val durationMs: Long = 0L,
    val createdAt: Long = System.currentTimeMillis()
)

@JsonClass(generateAdapter = true)
data class MonoNotePage(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "Untitled Page",
    val bodyText: String = "",
    val background: NotePageBackground = NotePageBackground.RULED,
    val tags: List<String> = emptyList(),
    val checklist: List<NoteChecklistItem> = emptyList(),
    val strokes: List<InkStroke> = emptyList(),
    val audioMemos: List<NoteAudioMemo> = emptyList(),
    val updatedAt: Long = System.currentTimeMillis()
)

@JsonClass(generateAdapter = true)
data class MonoNoteSection(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "General",
    val pages: List<MonoNotePage> = listOf(MonoNotePage())
)

@JsonClass(generateAdapter = true)
data class MonoNotebook(
    val id: String,
    val title: String,
    val sections: List<MonoNoteSection> = listOf(MonoNoteSection())
)
