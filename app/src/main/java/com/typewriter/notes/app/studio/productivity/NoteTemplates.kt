package com.typewriter.notes.app.studio.productivity

import androidx.compose.runtime.Immutable
import com.typewriter.notes.app.engine.editor.HeadingLevel
import com.typewriter.notes.app.engine.editor.RichDocumentData
import com.typewriter.notes.app.engine.editor.RichHeadingSpan

/**
 * Reusable, offline-first vintage note starter templates for rapid dispatches and creative writing.
 */
@Immutable
data class NoteTemplate(
    val id: String,
    val name: String,
    val description: String,
    val noteTitle: String,
    val noteSubtitle: String,
    val bodyText: String,
    val headingFirstLine: Boolean = true
) {
    fun toRichDocument(): RichDocumentData {
        if (bodyText.isEmpty()) return RichDocumentData()
        val firstNewline = bodyText.indexOf('\n')
        val firstLineEnd = if (firstNewline == -1) bodyText.length else firstNewline
        val headings = if (headingFirstLine && firstLineEnd > 0) {
            listOf(RichHeadingSpan(start = 0, end = firstLineEnd, level = HeadingLevel.H2))
        } else {
            emptyList()
        }
        return RichDocumentData(
            text = bodyText,
            headingSpans = headings
        )
    }
}

object NoteTemplates {

    val all: List<NoteTemplate> = listOf(
        NoteTemplate(
            id = "blank_dispatch",
            name = "Blank Dispatch",
            description = "Clean crisp typewriter sheet ready for freeform typing",
            noteTitle = "",
            noteSubtitle = "",
            bodyText = "",
            headingFirstLine = false
        ),
        NoteTemplate(
            id = "daily_journal",
            name = "Daily Journal",
            description = "Morning intention, field observations, and evening reflection",
            noteTitle = "Daily Dispatch",
            noteSubtitle = "Field Notes & Quiet Reflections",
            bodyText = "Morning Intention\nWhat deserves my calm attention today?\n\nObservations\n• \n\nEvening Gratitude\n• "
        ),
        NoteTemplate(
            id = "birthday_letter",
            name = "Birthday Letter",
            description = "Warm commemorative note ready for wax-seal envelope or print",
            noteTitle = "Happy Birthday",
            noteSubtitle = "A Keepsake Letter",
            bodyText = "Dear Friend,\n\nWishing you a year of unhurried mornings, bright pages, and stories worth keeping close.\n\nWarmly,\n"
        ),
        NoteTemplate(
            id = "thank_you_note",
            name = "Thank You Note",
            description = "Thoughtful vintage gratitude card for kindness and gifts",
            noteTitle = "With Gratitude",
            noteSubtitle = "A Note of Thanks",
            bodyText = "Dear ,\n\nThank you so much for your thoughtfulness and generosity. It meant far more than ink on paper can hold.\n\nWith appreciation,\n"
        ),
        NoteTemplate(
            id = "meeting_minutes",
            name = "Meeting Minutes",
            description = "Structured agenda, key decisions, and checklist action items",
            noteTitle = "Meeting Minutes",
            noteSubtitle = "Attendees & Action Dispatch",
            bodyText = "Agenda\n• \n\nDecisions\n• \n\nAction Items\n☐ \n☐ "
        ),
        NoteTemplate(
            id = "poetry_verse",
            name = "Poetry / Verse",
            description = "Centered-feel stanza layout tailored for verse and lyric lines",
            noteTitle = "Untitled Verse",
            noteSubtitle = "Draft in Ink",
            bodyText = "Stanza I\nThe carriage settles in the quiet light,\nEach letter pressed into the linen grain.\n\nStanza II\n",
            headingFirstLine = false
        ),
        NoteTemplate(
            id = "shopping_checklist",
            name = "Shopping Checklist",
            description = "Interactive checkboxes synced cleanly with sticky shade tray",
            noteTitle = "Errands & Provisions",
            noteSubtitle = "Market Checklist",
            bodyText = "Provisions\n☐ Fresh coffee beans\n☐ Cream stationery pad\n☐ Ink ribbon\n☐ "
        )
    )

    fun byId(id: String?): NoteTemplate =
        all.firstOrNull { it.id == id } ?: all.first()
}
