package com.typewriter.notes.app.studio

import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.preferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import com.typewriter.notes.app.data.local.StudioPreferences
import com.typewriter.notes.app.studio.garden.GardenMode
import com.typewriter.notes.app.studio.garden.TypeGardenEngine
import com.typewriter.notes.app.studio.garden.TypeGardenRenderer
import com.typewriter.notes.app.studio.paper.PaperStyleRegistry
import com.typewriter.notes.app.ui.theme.CinematicDarkPalette
import com.typewriter.notes.app.ui.theme.VintagePaperPalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TypeGardenTest {

    @Test
    fun `garden mode defaults to off and safely falls back for unknown ids`() {
        assertEquals("off", GardenMode.DEFAULT_MODE_ID)
        assertEquals(6, GardenMode.entries.size)
        assertEquals(GardenMode.OFF, GardenMode.fromId(null))
        assertEquals(GardenMode.OFF, GardenMode.fromId("nonexistent_mode"))
        assertEquals(GardenMode.MIDNIGHT_GARDEN, GardenMode.fromId("midnight_garden"))
    }

    @Test
    fun `off mode and blank text generate empty botanical scenes`() {
        val offScene = TypeGardenEngine.generateScene("Quiet roses bloom", GardenMode.OFF)
        assertTrue(offScene.blooms.isEmpty())
        assertTrue(offScene.clusters.isEmpty())

        val emptyScene = TypeGardenEngine.generateScene("", GardenMode.ROSE_GARDEN)
        assertEquals(0, emptyScene.blooms.size)
        assertEquals(0, emptyScene.clusters.size)
        assertEquals(0, emptyScene.rowCount)
    }

    @Test
    fun `same text produces deterministic botanical layout and colors across runs`() {
        val prose = "Petals unfold across quiet ivory paper!"
        val firstRun = TypeGardenEngine.generateScene(prose, GardenMode.WILDFLOWER)
        val secondRun = TypeGardenEngine.generateScene(prose, GardenMode.WILDFLOWER)

        assertEquals(firstRun, secondRun)
        assertEquals(prose.count { !it.isWhitespace() }, firstRun.blooms.size)

        val midnightRun = TypeGardenEngine.generateScene(prose, GardenMode.MIDNIGHT_GARDEN)
        assertTrue(midnightRun.blooms.all { it.glowColorArgb != null })
    }

    @Test
    fun `spaces create separate word clusters and enter starts fresh rows`() {
        val multiLine = "sun moon stars\nvine leaf"
        val scene = TypeGardenEngine.generateScene(multiLine, GardenMode.BOTANICAL)

        assertEquals(2, scene.rowCount)
        assertEquals(5, scene.clusters.size)
        assertEquals(scene.blooms.size, scene.clusters.sumOf { it.bloomCount })

        val row0Blooms = scene.blooms.filter { it.rowIndex == 0 }
        val row1Blooms = scene.blooms.filter { it.rowIndex == 1 }
        assertEquals("sunmoonstars".length, row0Blooms.size)
        assertEquals("vineleaf".length, row1Blooms.size)
        assertTrue(row0Blooms.map { it.clusterIndex }.distinct().size == 3)
        assertTrue(row1Blooms.map { it.clusterIndex }.distinct().size == 2)
    }

    @Test
    fun `backspace trims final bloom cleanly and detectRemovedBlooms reports it for wither`() {
        val before = TypeGardenEngine.generateScene("bloom", GardenMode.VINTAGE_GARDEN)
        val after = TypeGardenEngine.generateScene("bloo", GardenMode.VINTAGE_GARDEN)

        assertEquals(5, before.blooms.size)
        assertEquals(4, after.blooms.size)

        val removed = TypeGardenEngine.detectRemovedBlooms(before, after)
        assertEquals(1, removed.size)
        assertEquals('m'.code, removed.single().codePoint)
        assertEquals(4, removed.single().charIndex)
    }

    @Test
    fun `max blooms cap bounds large documents without corrupting clusters`() {
        val longProse = "petals ".repeat(40)
        val cappedScene = TypeGardenEngine.generateScene(longProse, GardenMode.ROSE_GARDEN, maxBlooms = 25)

        assertEquals(25, cappedScene.blooms.size)
        assertEquals(25, cappedScene.clusters.sumOf { it.bloomCount })
        assertTrue(cappedScene.clusters.isNotEmpty())
    }

    @Test
    fun `studio preferences maps garden mode id and renderer resolves dark midnight stock`() {
        val defaultMapped = StudioPreferences.mapPreferences(emptyPreferences())
        assertEquals(GardenMode.DEFAULT_MODE_ID, defaultMapped.gardenModeId)

        val validMapped = StudioPreferences.mapPreferences(
            preferencesOf(stringPreferencesKey("garden_mode_id") to GardenMode.WILDFLOWER.id)
        )
        assertEquals(GardenMode.WILDFLOWER.id, validMapped.gardenModeId)

        val fallbackMapped = StudioPreferences.mapPreferences(
            preferencesOf(stringPreferencesKey("garden_mode_id") to "unknown_garden")
        )
        assertEquals(GardenMode.DEFAULT_MODE_ID, fallbackMapped.gardenModeId)

        val midnightUnderLightTheme = TypeGardenRenderer.resolveGardenPaperStyle(
            mode = GardenMode.MIDNIGHT_GARDEN,
            paperStyleId = PaperStyleRegistry.ID_VINTAGE_CREAM,
            palette = VintagePaperPalette
        )
        assertEquals(PaperStyleRegistry.DEFAULT_DARK_STYLE_ID, midnightUnderLightTheme.id)

        val vintageDefaultPaper = TypeGardenRenderer.resolveGardenPaperStyle(
            mode = GardenMode.VINTAGE_GARDEN,
            paperStyleId = null,
            palette = CinematicDarkPalette
        )
        assertEquals(PaperStyleRegistry.ID_VINTAGE_CREAM, vintageDefaultPaper.id)

        val darkDefaultPaper = TypeGardenRenderer.resolveGardenPaperStyle(
            mode = GardenMode.ROSE_GARDEN,
            paperStyleId = null,
            palette = CinematicDarkPalette
        )
        assertEquals(PaperStyleRegistry.DEFAULT_DARK_STYLE_ID, darkDefaultPaper.id)
    }
}
