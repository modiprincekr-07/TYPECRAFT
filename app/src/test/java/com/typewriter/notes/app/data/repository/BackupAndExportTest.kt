package com.typewriter.notes.app.data.repository

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.typewriter.notes.app.data.local.CategoryEntity
import com.typewriter.notes.app.data.local.LabelEntity
import com.typewriter.notes.app.data.local.NoteEntity
import com.typewriter.notes.app.data.local.NoteLabelCrossRef
import com.typewriter.notes.app.data.local.NoteWithRelations
import com.typewriter.notes.app.data.local.PhysicsFeelPreset
import com.typewriter.notes.app.data.local.TypecraftFontVariant
import com.typewriter.notes.app.engine.editor.HeadingLevel
import com.typewriter.notes.app.engine.editor.InlineStyleType
import com.typewriter.notes.app.engine.editor.RichDocumentData
import com.typewriter.notes.app.engine.editor.RichHeadingSpan
import com.typewriter.notes.app.engine.editor.RichInlineSpan
import com.typewriter.notes.app.ui.theme.TypecraftFonts
import com.typewriter.notes.app.ui.theme.buildTypecraftTypography
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupAndExportTest {

    @Test
    fun `backup serializer roundtrips notes categories labels and cross refs`() {
        val categories = listOf(
            CategoryEntity(id = 2L, name = "Essays", monochromeIcon = "book", subtleColorHex = "#FFB74D", sortOrder = 1)
        )
        val labels = listOf(
            LabelEntity(id = 5L, name = "draft", sortOrder = 0),
            LabelEntity(id = 6L, name = "pinned", sortOrder = 1)
        )
        val doc = RichDocumentData(
            text = "Line \"one\"\n[ ] Task",
            inlineSpans = listOf(RichInlineSpan(0, 4, InlineStyleType.BOLD)),
            headingSpans = listOf(RichHeadingSpan(0, 10, HeadingLevel.H1))
        )
        val note = NoteEntity.fromRichContent(
            id = 11L,
            title = "Studio Log",
            subtitle = "Late night",
            body = doc,
            categoryId = 2L,
            isPinnedInApp = true,
            isNotificationPinned = true,
            cursorPosition = 9,
            createdAt = 1000L,
            updatedAt = 2000L
        )
        val crossRefs = listOf(
            NoteLabelCrossRef(noteId = 11L, labelId = 5L),
            NoteLabelCrossRef(noteId = 11L, labelId = 6L)
        )

        val json = BackupSerializer.serialize(
            notes = listOf(note),
            categories = categories,
            labels = labels,
            crossRefs = crossRefs,
            exportedAtEpochMs = 3000L
        )
        val parsed = BackupSerializer.deserialize(json)

        assertEquals(1, parsed.version)
        assertEquals(3000L, parsed.exportedAtEpochMs)
        assertEquals(categories, parsed.categories)
        assertEquals(labels, parsed.labels)
        assertEquals(listOf(note), parsed.notes)
        assertEquals(crossRefs, parsed.crossRefs)
    }

    @Test
    fun `note exporter renders clean plain text and markdown`() {
        val doc = RichDocumentData(
            text = "Intro Heading\n• Bullet bold\n[ ] Open task\n[x] Done task",
            inlineSpans = listOf(
                RichInlineSpan(23, 27, InlineStyleType.BOLD)
            ),
            headingSpans = listOf(
                RichHeadingSpan(0, 13, HeadingLevel.H2)
            )
        )
        val item = NoteWithRelations(
            note = NoteEntity.fromRichContent(
                id = 1L,
                title = "Typecraft Spec",
                subtitle = "Calibration notes",
                body = doc
            ),
            category = CategoryEntity(id = 1L, name = "Hardware"),
            labels = listOf(LabelEntity(id = 1L, name = "optics"))
        )

        val txt = NoteExporter.toPlainText(item)
        assertTrue(txt.contains("Typecraft Spec"))
        assertTrue(txt.contains("Calibration notes"))
        assertTrue(txt.contains("Category: Hardware"))
        assertTrue(txt.contains("Labels: #optics"))

        val md = NoteExporter.toMarkdown(item)
        assertTrue(md.contains("# Typecraft Spec"))
        assertTrue(md.contains("_Calibration notes_"))
        assertTrue(md.contains("## Intro Heading"))
        assertTrue(md.contains("- Bullet **bold**"))
        assertTrue(md.contains("- [ ] Open task"))
        assertTrue(md.contains("- [x] Done task"))
        assertEquals("Typecraft-Spec.md", NoteExporter.suggestedFileName("Typecraft Spec", "md"))
    }

    @Test
    fun `typography builder applies font variant scale and clamps bounds`() {
        val serifLarge = buildTypecraftTypography(
            variant = TypecraftFontVariant.EDITORIAL_SERIF,
            fontScale = 1.25f
        )
        assertEquals(FontFamily.Serif, serifLarge.body.fontFamily)
        assertEquals(15f * 1.25f, serifLarge.body.fontSize.value, 0.05f)

        val techClamped = buildTypecraftTypography(
            variant = TypecraftFontVariant.CRISP_TECHNICAL,
            fontScale = 5.0f
        )
        assertEquals(TypecraftFonts.IbmPlexMono, techClamped.body.fontFamily)
        assertEquals(FontWeight.Medium, techClamped.body.fontWeight)
        assertEquals(15f * 1.35f, techClamped.body.fontSize.value, 0.05f)

        assertEquals(PhysicsFeelPreset.HEAVY_VINTAGE, PhysicsFeelPreset.fromStorageKey("heavy_vintage"))
        assertEquals(PhysicsFeelPreset.CRISP_ESCAPEMENT, PhysicsFeelPreset.fromStorageKey("unknown"))
        assertEquals(TypecraftFontVariant.EDITORIAL_SERIF, TypecraftFontVariant.fromStorageKey("editorial_serif"))
    }
}
