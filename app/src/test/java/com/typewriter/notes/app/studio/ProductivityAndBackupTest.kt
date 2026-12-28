package com.typewriter.notes.app.studio

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.preferencesOf
import com.typewriter.notes.app.data.local.CategoryEntity
import com.typewriter.notes.app.data.local.LabelEntity
import com.typewriter.notes.app.data.local.NoteEntity
import com.typewriter.notes.app.data.local.NoteLabelCrossRef
import com.typewriter.notes.app.data.local.NoteWithRelations
import com.typewriter.notes.app.data.local.StudioPreferences
import com.typewriter.notes.app.data.repository.BackupSerializer
import com.typewriter.notes.app.data.repository.BackupZipExporter
import com.typewriter.notes.app.engine.editor.HeadingLevel
import com.typewriter.notes.app.engine.editor.RichDocumentData
import com.typewriter.notes.app.engine.editor.RichTextController
import com.typewriter.notes.app.studio.productivity.InNoteSearchEngine
import com.typewriter.notes.app.studio.productivity.NoteTemplates
import com.typewriter.notes.app.studio.productivity.OccasionDateCalculator
import com.typewriter.notes.app.studio.productivity.OccasionReminder
import com.typewriter.notes.app.studio.productivity.OccasionReminderCodec
import com.typewriter.notes.app.studio.productivity.OccasionType
import com.typewriter.notes.app.studio.productivity.SignaturePoint
import com.typewriter.notes.app.studio.productivity.SignatureStorage
import com.typewriter.notes.app.studio.productivity.SignatureStroke
import com.typewriter.notes.app.studio.productivity.WritingStats
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.zip.ZipInputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProductivityAndBackupTest {

    @Test
    fun `writing stats computes words, chars, paragraphs, reading time, and checklist counts`() {
        val empty = WritingStats.analyze(title = "", subtitle = "", body = "")
        assertEquals(0, empty.wordCount)
        assertEquals(0, empty.charCount)
        assertEquals(0, empty.paragraphCount)
        assertEquals("0 min", empty.readingTimeLabel)

        val stats = WritingStats.analyze(
            title = "Morning Dispatch",
            subtitle = "Field notes",
            body = "Paragraph one with ink.\n\n☐ Buy stamps\n☑ Mail letter"
        )
        assertEquals(14, stats.wordCount)
        assertEquals(3, stats.paragraphCount)
        assertEquals(4, stats.lineCount)
        assertEquals(2, stats.checklistTotal)
        assertEquals(1, stats.checklistCompleted)
        assertEquals("< 1 min", stats.readingTimeLabel)
        assertTrue(stats.charCount > stats.charCountNoSpaces)

        val longBody = List(250) { "word" }.joinToString(" ")
        val longStats = WritingStats.analyze(body = longBody)
        assertEquals(250, longStats.wordCount)
        assertEquals(2, longStats.readingTimeMinutes)
        assertEquals("2 min", longStats.readingTimeLabel)
    }

    @Test
    fun `library summary excludes trashed notes and aggregates active stats`() {
        val notes = listOf(
            NoteWithRelations(
                note = NoteEntity(id = 1L, title = "One", contentPlain = "Hello world", isFavourite = true, isPinnedInApp = true),
                category = null,
                labels = emptyList()
            ),
            NoteWithRelations(
                note = NoteEntity(id = 2L, title = "Two", contentPlain = "More ink words", isFavourite = false),
                category = null,
                labels = emptyList()
            ),
            NoteWithRelations(
                note = NoteEntity(id = 3L, title = "Trashed", contentPlain = "Should not count", isTrashed = true, isFavourite = true),
                category = null,
                labels = emptyList()
            )
        )
        val summary = WritingStats.summarizeLibrary(notes)
        assertEquals(2, summary.activeNoteCount)
        assertEquals(1, summary.favouriteCount)
        assertEquals(1, summary.pinnedCount)
        assertEquals(7, summary.totalWords)
    }

    @Test
    fun `in-note search finds case-insensitive matches and wraps navigation cleanly`() {
        val text = "Ink on paper. Quiet ink flows into inkwell."
        val matches = InNoteSearchEngine.findMatches(text, "INK")
        assertEquals(3, matches.size)
        assertEquals("Ink", text.substring(matches[0]))
        assertEquals("ink", text.substring(matches[1]))
        assertEquals("ink", text.substring(matches[2]))

        assertEquals(1, InNoteSearchEngine.nextMatchIndex(0, matches.size))
        assertEquals(0, InNoteSearchEngine.nextMatchIndex(2, matches.size))
        assertEquals(2, InNoteSearchEngine.previousMatchIndex(0, matches.size))
        assertTrue(InNoteSearchEngine.findMatches(text, "   ").isEmpty())
    }

    @Test
    fun `note templates cover all 7 vintage templates with valid rich content`() {
        assertEquals(7, NoteTemplates.all.size)
        assertEquals(7, NoteTemplates.all.map { it.id }.distinct().size)

        val checklist = NoteTemplates.byId("shopping_checklist")
        assertEquals("Shopping Checklist", checklist.name)
        val doc = checklist.toRichDocument()
        assertTrue(RichTextController.extractChecklistItems(doc.text).isNotEmpty())
        assertEquals(HeadingLevel.H2, doc.headingSpans.first().level)

        val blank = NoteTemplates.byId("blank_dispatch")
        assertTrue(blank.toRichDocument().text.isEmpty())
    }

    @Test
    fun `occasion date calculator handles upcoming dates, rollovers, and leap years`() {
        val today = LocalDate.of(2026, 6, 15)
        assertEquals(
            LocalDate.of(2026, 8, 20),
            OccasionDateCalculator.nextOccurrenceDate(8, 20, fromDate = today)
        )
        assertEquals(
            66,
            OccasionDateCalculator.daysUntilNext(8, 20, fromDate = today)
        )

        // Past date in current year rolls to next year
        assertEquals(
            LocalDate.of(2027, 3, 10),
            OccasionDateCalculator.nextOccurrenceDate(3, 10, fromDate = today)
        )

        // Feb 29 clamps to Feb 28 in non-leap year 2027, and stays Feb 29 in leap year 2028
        assertEquals(
            LocalDate.of(2027, 2, 28),
            OccasionDateCalculator.nextOccurrenceDate(2, 29, fromDate = today)
        )
        assertEquals(
            LocalDate.of(2028, 2, 29),
            OccasionDateCalculator.nextOccurrenceDate(2, 29, fromDate = LocalDate.of(2028, 1, 10))
        )

        // Already notified this year rolls to next year
        assertEquals(
            LocalDate.of(2027, 6, 15),
            OccasionDateCalculator.nextOccurrenceDate(6, 15, fromDate = today, lastNotifiedYear = 2026)
        )

        // Trigger time advances to next year if past 09:00 on the same day
        val sameDayPastNineMs = LocalDate.of(2026, 6, 15).atTime(10, 30).toInstant(ZoneOffset.UTC).toEpochMilli()
        val nextTriggerMs = OccasionDateCalculator.nextTriggerEpochMillis(
            month = 6,
            day = 15,
            nowEpochMs = sameDayPastNineMs,
            zoneId = ZoneOffset.UTC,
            hourOfDay = 9
        )
        val expectedNextMs = LocalDate.of(2027, 6, 15).atTime(9, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
        assertEquals(expectedNextMs, nextTriggerMs)
    }

    @Test
    fun `occasion reminder and signature stroke codecs roundtrip cleanly`() {
        val reminders = listOf(
            OccasionReminder(
                id = "rem-1",
                title = "Alice's Birthday",
                type = OccasionType.BIRTHDAY,
                month = 9,
                day = 14,
                noteHint = "Send crimson wax envelope",
                enabled = true,
                lastNotifiedYear = 2025
            ),
            OccasionReminder(
                id = "rem-2",
                title = "Studio Anniversary",
                type = OccasionType.ANNIVERSARY,
                month = 2,
                day = 29,
                enabled = false
            )
        )
        val encodedReminders = OccasionReminderCodec.serialize(reminders)
        val decodedReminders = OccasionReminderCodec.deserialize(encodedReminders)
        assertEquals(reminders, decodedReminders)

        val strokes = listOf(
            SignatureStroke(
                listOf(SignaturePoint(0.1f, 0.5f), SignaturePoint(0.4f, 0.3f), SignaturePoint(0.8f, 0.6f))
            )
        )
        val encodedSig = SignatureStorage.serializeStrokes(strokes)
        val decodedSig = SignatureStorage.deserializeStrokes(encodedSig)
        assertEquals(1, decodedSig.size)
        assertEquals(3, decodedSig[0].points.size)
        assertEquals(0.4f, decodedSig[0].points[1].x, 0.001f)
    }

    @Test
    fun `json validation rejects malformed payloads and zip backup roundtrips json plus markdown`() {
        val invalid = runCatching { BackupSerializer.deserialize("{\"hello\":\"world\"}") }
        assertTrue(invalid.isFailure)

        val cat = CategoryEntity(id = 1L, name = "Letters")
        val lbl = LabelEntity(id = 2L, name = "keepsake")
        val note1 = NoteEntity.fromRichContent(
            id = 10L,
            title = "Autumn Letter",
            subtitle = "Oct",
            body = RichDocumentData(text = "Warm tea."),
            categoryId = 1L,
            isFavourite = true
        )
        val note2 = NoteEntity.fromRichContent(
            id = 11L,
            title = "Autumn Letter",
            subtitle = "Duplicate name",
            body = RichDocumentData(text = "Second draft."),
            categoryId = 1L
        )
        val crossRef = NoteLabelCrossRef(noteId = 10L, labelId = 2L)

        val json = BackupSerializer.serialize(
            notes = listOf(note1, note2),
            categories = listOf(cat),
            labels = listOf(lbl),
            crossRefs = listOf(crossRef),
            exportedAtEpochMs = 4242L
        )
        val items = listOf(
            NoteWithRelations(note1, cat, listOf(lbl)),
            NoteWithRelations(note2, cat, emptyList())
        )

        val baos = ByteArrayOutputStream()
        BackupZipExporter.writeZipBackup(baos, json, items)
        val zipBytes = baos.toByteArray()
        assertTrue(zipBytes.isNotEmpty())

        val extractedJson = BackupZipExporter.extractBackupJsonFromZip(ByteArrayInputStream(zipBytes))
        assertNotNull(extractedJson)
        val parsed = BackupSerializer.deserialize(extractedJson!!)
        assertEquals(2, parsed.notes.size)
        assertEquals(listOf(cat), parsed.categories)
        assertEquals(listOf(lbl), parsed.labels)
        assertEquals(listOf(crossRef), parsed.crossRefs)

        val entries = mutableMapOf<String, String>()
        ZipInputStream(ByteArrayInputStream(zipBytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                entries[entry.name] = zis.readBytes().toString(Charsets.UTF_8)
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        assertTrue(entries.containsKey(BackupZipExporter.BACKUP_JSON_ENTRY))
        val mdEntries = entries.keys.filter { it.startsWith("notes/") && it.endsWith(".md") }
        assertEquals(2, mdEntries.size)
        assertTrue(mdEntries.any { entries[it]?.contains("Warm tea.") == true })
        assertTrue(mdEntries.any { entries[it]?.contains("Second draft.") == true })
    }

    @Test
    fun `reduced motion preference defaults false and maps cleanly`() {
        assertFalse(StudioPreferences.mapPreferences(emptyPreferences()).reducedMotion)
        val enabled = StudioPreferences.mapPreferences(
            preferencesOf(booleanPreferencesKey("reduced_motion") to true)
        )
        assertTrue(enabled.reducedMotion)
    }
}
