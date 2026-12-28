package com.typewriter.notes.app.studio

import com.typewriter.notes.app.studio.envelope.EnvelopeCodec
import com.typewriter.notes.app.studio.envelope.EnvelopeConfig
import com.typewriter.notes.app.studio.envelope.EnvelopeStyle
import com.typewriter.notes.app.studio.envelope.EnvelopeTemplate
import com.typewriter.notes.app.studio.envelope.WaxSealStyle
import com.typewriter.notes.app.studio.paper.PaperStyleRegistry
import com.typewriter.notes.app.studio.typography.VintageTypographyCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EnvelopeStudioTest {

    @Test
    fun `encode and decode round trip preserves all envelope fields`() {
        val original = EnvelopeConfig(
            envelopeStyle = EnvelopeStyle.MIDNIGHT_NAVY,
            waxSealStyle = WaxSealStyle.ANTIQUE_GOLD,
            paperStyleId = PaperStyleRegistry.ID_AGED_PARCHMENT,
            fontPresetId = VintageTypographyCatalog.ID_EDITORIAL_SERIF,
            inkColorId = VintageTypographyCatalog.INK_SEPIA_BROWN,
            senderName = "Aarav",
            receiverName = "Meera",
            title = "Midnight Dispatch",
            messageText = "Meet me by the old bookshop at five.\nBring your fountain pen.",
            sealInitial = "am"
        )

        val encoded = EnvelopeCodec.encode(original)
        val decoded = EnvelopeCodec.decode(encoded)

        assertNotNull(decoded)
        assertEquals(EnvelopeStyle.MIDNIGHT_NAVY, decoded?.envelopeStyle)
        assertEquals(WaxSealStyle.ANTIQUE_GOLD, decoded?.waxSealStyle)
        assertEquals(PaperStyleRegistry.ID_AGED_PARCHMENT, decoded?.paperStyleId)
        assertEquals(VintageTypographyCatalog.ID_EDITORIAL_SERIF, decoded?.fontPresetId)
        assertEquals(VintageTypographyCatalog.INK_SEPIA_BROWN, decoded?.inkColorId)
        assertEquals("Aarav", decoded?.senderName)
        assertEquals("Meera", decoded?.receiverName)
        assertEquals("Midnight Dispatch", decoded?.title)
        assertEquals("Meet me by the old bookshop at five.\nBring your fountain pen.", decoded?.messageText)
        assertEquals("AM", decoded?.sealInitial)
    }

    @Test
    fun `buildShareUrl formats github pages hash and decodes bare or data prefixed hashes`() {
        val config = EnvelopeConfig(
            envelopeStyle = EnvelopeStyle.AIRMAIL_CLASSIC,
            waxSealStyle = WaxSealStyle.FOREST_GREEN,
            senderName = "Kabir",
            receiverName = "Riya",
            title = "Postcard",
            messageText = "Greetings from the hills.",
            sealInitial = "k"
        )

        val fullUrl = EnvelopeCodec.buildShareUrl(config)
        assertTrue(fullUrl.startsWith("${EnvelopeCodec.ENVELOPE_BASE_URL}#data="))

        val fromFullUrl = EnvelopeCodec.decode(fullUrl)
        assertNotNull(fromFullUrl)
        assertEquals("Kabir", fromFullUrl?.senderName)
        assertEquals("Riya", fromFullUrl?.receiverName)
        assertEquals("Greetings from the hills.", fromFullUrl?.messageText)
        assertEquals("K", fromFullUrl?.sealInitial)

        val encodedPayload = EnvelopeCodec.encode(config)
        val fromBareHash = EnvelopeCodec.decode("${EnvelopeCodec.ENVELOPE_BASE_URL}#$encodedPayload")
        assertEquals(fromFullUrl, fromBareHash)
    }

    @Test
    fun `encode and decode preserve Hindi Devanagari emoji quotes and special characters`() {
        val message = "प्रिय दोस्त,\nजन्मदिन की हार्दिक शुभकामनाएँ! 🎂✨\n\"Keep writing\" \\ forever & ever."
        val config = EnvelopeConfig(
            envelopeStyle = EnvelopeStyle.CRIMSON_VELVET,
            waxSealStyle = WaxSealStyle.ROSE_SEAL,
            senderName = "प्रिंस",
            receiverName = "अंजलि",
            title = "शुभकामनाएँ 🌸",
            messageText = message,
            sealInitial = "♥"
        )

        val shareUrl = EnvelopeCodec.buildShareUrl(config)
        val decoded = EnvelopeCodec.decode(shareUrl)

        assertNotNull(decoded)
        assertEquals("प्रिंस", decoded?.senderName)
        assertEquals("अंजलि", decoded?.receiverName)
        assertEquals("शुभकामनाएँ 🌸", decoded?.title)
        assertEquals(message, decoded?.messageText)
        assertEquals("♥", decoded?.sealInitial)
    }

    @Test
    fun `sanitizedSealInitial handles blank lowercase and long strings`() {
        assertEquals("T", EnvelopeConfig(sealInitial = "   ").sanitizedSealInitial())
        assertEquals("A", EnvelopeConfig(sealInitial = " a ").sanitizedSealInitial())
        assertEquals("PM", EnvelopeConfig(sealInitial = "pmxyz").sanitizedSealInitial())
    }

    @Test
    fun `envelope templates style enums and invalid decode fallbacks are consistent`() {
        assertEquals(4, EnvelopeTemplate.entries.size)
        assertEquals(5, EnvelopeStyle.entries.size)
        assertEquals(5, WaxSealStyle.entries.size)

        val birthday = EnvelopeTemplate.BIRTHDAY_WISH
        assertEquals("Happy Birthday!", birthday.defaultTitle)
        assertTrue(birthday.defaultMessage.isNotBlank())
        assertEquals(EnvelopeStyle.CREAM_LINEN, birthday.recommendedEnvelope)
        assertEquals(WaxSealStyle.ANTIQUE_GOLD, birthday.recommendedSeal)

        assertEquals(EnvelopeStyle.KRAFT_VINTAGE, EnvelopeStyle.fromId("unknown_env"))
        assertEquals(WaxSealStyle.CRIMSON_WAX, WaxSealStyle.fromId("unknown_seal"))

        assertNull(EnvelopeCodec.decode(null))
        assertNull(EnvelopeCodec.decode(""))
        assertNull(EnvelopeCodec.decode("https://modiprincekr-07.github.io/typewriter-Notes/envelope/#"))
        assertNull(EnvelopeCodec.decode("https://modiprincekr-07.github.io/typewriter-Notes/envelope/#data=!!!invalid!!!"))
    }
}
