package com.typewriter.notes.app.engine.editor

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.typewriter.notes.app.data.local.EditorControlParam
import com.typewriter.notes.app.data.local.EditorControlSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CaretTrackerAndControlsTest {

    @Test
    fun `classifyTransition detects insert delete and newline return`() {
        val base = TextFieldValue("hello", TextRange(5))
        val typed = TextFieldValue("hello!", TextRange(6))
        val deleted = TextFieldValue("hell", TextRange(4))
        val returned = TextFieldValue("hello\n", TextRange(6))

        val insertTransition = CaretTracker.classifyTransition(base, typed, 0, 0)
        assertTrue(insertTransition.didTextChange)
        assertFalse(insertTransition.isDelete)
        assertFalse(insertTransition.isLineReturnOrWrap)

        val deleteTransition = CaretTracker.classifyTransition(base, deleted, 0, 0)
        assertTrue(deleteTransition.didTextChange)
        assertTrue(deleteTransition.isDelete)
        assertFalse(deleteTransition.isLineReturnOrWrap)

        val returnTransition = CaretTracker.classifyTransition(base, returned, 0, 1)
        assertTrue(returnTransition.didTextChange)
        assertFalse(returnTransition.isDelete)
        assertTrue(returnTransition.isLineReturnOrWrap)
    }

    @Test
    fun `editor control settings clamp ranges and track defaults accurately`() {
        var settings = EditorControlSettings()
        assertTrue(settings.isDefault(EditorControlParam.LIGHT))
        assertTrue(settings.isDefault(EditorControlParam.SIZE))

        settings = settings.withValue(EditorControlParam.LIGHT, 5.0f)
        assertEquals(EditorControlParam.LIGHT.max, settings.light, 0.001f)
        assertFalse(settings.isDefault(EditorControlParam.LIGHT))

        settings = settings.withValue(EditorControlParam.SPREAD, -1.0f)
        assertEquals(EditorControlParam.SPREAD.min, settings.spread, 0.001f)

        settings = settings.withValue(EditorControlParam.REACH, 9.0f)
        assertEquals(EditorControlParam.REACH.max, settings.reach, 0.001f)

        settings = settings.withValue(EditorControlParam.SIZE, 0.1f)
        assertEquals(EditorControlParam.SIZE.min, settings.size, 0.001f)
    }
}
