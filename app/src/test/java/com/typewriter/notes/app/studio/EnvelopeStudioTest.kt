package com.typewriter.notes.app.studio

import com.typewriter.notes.app.engine.audio.EnvelopeSoundType
import com.typewriter.notes.app.engine.audio.WavSampleSynthesizer
import com.typewriter.notes.app.studio.envelope.CustomStampSpec
import com.typewriter.notes.app.studio.envelope.EnvelopeCodec
import com.typewriter.notes.app.studio.envelope.EnvelopeConfig
import com.typewriter.notes.app.studio.envelope.EnvelopeStampStyle
import com.typewriter.notes.app.studio.envelope.EnvelopeStyle
import com.typewriter.notes.app.studio.envelope.EnvelopeTemplate
import com.typewriter.notes.app.studio.envelope.PostmarkStyle
import com.typewriter.notes.app.studio.envelope.SealEmblem
import com.typewriter.notes.app.studio.envelope.WaxSealStyle
import com.typewriter.notes.app.studio.paper.PaperStyleRegistry
import com.typewriter.notes.app.studio.typography.VintageTypographyCatalog
import java.util.Base64
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EnvelopeStudioTest {

    @Test
    fun `encode and decode round trip preserves all envelope fields emblems stamps and postmarks`() {
        val original = EnvelopeConfig(
            envelopeStyle = EnvelopeStyle.MIDNIGHT_NAVY,
            waxSealStyle = WaxSealStyle.PEARL_SAGE,
            sealEmblem = SealEmblem.ROYAL_CROWN,
            paperStyleId = PaperStyleRegistry.ID_FOLDED_LETTER,
            fontPresetId = VintageTypographyCatalog.ID_EDITORIAL_SERIF,
            inkColorId = VintageTypographyCatalog.INK_SEPIA_BROWN,
            senderName = "Aarav",
            receiverName = "Meera",
            title = "Midnight Dispatch",
            messageText = "Meet me by the old bookshop at five.\nBring your fountain pen.",
            sealInitial = "amk",
            stampStyle = EnvelopeStampStyle.CUSTOM,
            postmarkStyle = PostmarkStyle.POSTAL_WAVE,
            postmarkLabel = "DELHI · 1957",
            customStamp = CustomStampSpec(
                topText = "ROYAL MAIL",
                bottomText = "BOMBAY",
                valueText = "₹5",
                yearText = "1957",
                inkColorArgb = 0xFF8A2424L,
                vintageGrain = true
            )
        )

        val encoded = EnvelopeCodec.encode(original)
        val decoded = EnvelopeCodec.decode(encoded)

        assertNotNull(decoded)
        assertEquals(EnvelopeStyle.MIDNIGHT_NAVY, decoded?.envelopeStyle)
        assertEquals(WaxSealStyle.PEARL_SAGE, decoded?.waxSealStyle)
        assertEquals(SealEmblem.ROYAL_CROWN, decoded?.sealEmblem)
        assertEquals(PaperStyleRegistry.ID_FOLDED_LETTER, decoded?.paperStyleId)
        assertEquals(VintageTypographyCatalog.ID_EDITORIAL_SERIF, decoded?.fontPresetId)
        assertEquals(VintageTypographyCatalog.INK_SEPIA_BROWN, decoded?.inkColorId)
        assertEquals("Aarav", decoded?.senderName)
        assertEquals("Meera", decoded?.receiverName)
        assertEquals("Midnight Dispatch", decoded?.title)
        assertEquals("Meet me by the old bookshop at five.\nBring your fountain pen.", decoded?.messageText)
        assertEquals(EnvelopeStampStyle.CUSTOM, decoded?.stampStyle)
        assertEquals(PostmarkStyle.POSTAL_WAVE, decoded?.postmarkStyle)
        assertEquals("DELHI · 1957", decoded?.postmarkLabel)
        assertEquals("ROYAL MAIL", decoded?.customStamp?.topText)
        assertEquals("BOMBAY", decoded?.customStamp?.bottomText)
        assertEquals("₹5", decoded?.customStamp?.valueText)
        assertEquals("1957", decoded?.customStamp?.yearText)
        assertEquals(0xFF8A2424L, decoded?.customStamp?.inkColorArgb)
    }

    @Test
    fun `compressed v2 payload shrinks long letters and decodes legacy uncompressed v1 links`() {
        val longLetter = EnvelopeConfig(
            envelopeStyle = EnvelopeStyle.CREAM_LINEN,
            waxSealStyle = WaxSealStyle.ANTIQUE_GOLD,
            senderName = "Kabir",
            receiverName = "Riya",
            title = "Postcard From The Hills",
            messageText = "Greetings from the misty hills! ".repeat(8),
            sealInitial = "KRS"
        )

        val shareUrl = EnvelopeCodec.buildShareUrl(longLetter)
        assertTrue(shareUrl.startsWith("${EnvelopeCodec.ENVELOPE_BASE_URL}#data=z"))
        val decodedV2 = EnvelopeCodec.decode(shareUrl)
        assertNotNull(decodedV2)
        assertEquals("KRS", decodedV2?.sealInitial)
        assertEquals(longLetter.messageText, decodedV2?.messageText)

        // Legacy v1 uncompressed JSON base64url link
        val legacyJson = """{"v":1,"env":"crimson_velvet","seal":"rose_seal","from":"Ana","to":"Leo","title":"Hi","msg":"Legacy letter","init":"AL"}"""
        val legacyB64 = Base64.getUrlEncoder().withoutPadding().encodeToString(legacyJson.toByteArray(Charsets.UTF_8))
        val legacyUrl = "${EnvelopeCodec.ENVELOPE_BASE_URL}#data=$legacyB64"
        val decodedLegacy = EnvelopeCodec.decode(legacyUrl)
        assertNotNull(decodedLegacy)
        assertEquals(EnvelopeStyle.CRIMSON_VELVET, decodedLegacy?.envelopeStyle)
        assertEquals(WaxSealStyle.DUSTY_ROSE, decodedLegacy?.waxSealStyle)
        assertEquals("Ana", decodedLegacy?.senderName)
        assertEquals("Leo", decodedLegacy?.receiverName)
        assertEquals("Legacy letter", decodedLegacy?.messageText)
        assertEquals("AL", decodedLegacy?.sealInitial)
    }

    @Test
    fun `encode and decode preserve Hindi Devanagari emoji quotes and special characters`() {
        val message = "प्रिय दोस्त,\nजन्मदिन की हार्दिक शुभकामनाएँ! 🎂✨\n\"Keep writing\" \\ forever & ever."
        val config = EnvelopeConfig(
            envelopeStyle = EnvelopeStyle.CRIMSON_VELVET,
            waxSealStyle = WaxSealStyle.DUSTY_ROSE,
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
    fun `sanitizedSealInitial allows up to 3 chars and shouldUnfoldLetter classifies length`() {
        assertEquals("T", EnvelopeConfig(sealInitial = "   ").sanitizedSealInitial())
        assertEquals("A", EnvelopeConfig(sealInitial = " a ").sanitizedSealInitial())
        assertEquals("PMX", EnvelopeConfig(sealInitial = "pmxyz").sanitizedSealInitial())

        assertFalse(EnvelopeConfig(messageText = "Short wish!").shouldUnfoldLetter())
        assertTrue(EnvelopeConfig(messageText = "Line 1\nLine 2\nLine 3\nLine 4").shouldUnfoldLetter())
        assertTrue(EnvelopeConfig(messageText = "A".repeat(120)).shouldUnfoldLetter())
    }

    @Test
    fun `envelope templates royal emblems stamps postmarks and invalid decode fallbacks are consistent`() {
        assertEquals(4, EnvelopeTemplate.entries.size)
        assertEquals(5, EnvelopeStyle.entries.size)
        assertEquals(6, WaxSealStyle.entries.size)
        assertEquals(10, SealEmblem.royalEmblems.size)
        assertEquals(8, EnvelopeStampStyle.entries.size)
        assertEquals(6, PostmarkStyle.entries.size)

        val birthday = EnvelopeTemplate.BIRTHDAY_WISH
        assertEquals("Happy Birthday!", birthday.defaultTitle)
        assertTrue(birthday.defaultMessage.isNotBlank())
        assertEquals(EnvelopeStyle.CREAM_LINEN, birthday.recommendedEnvelope)
        assertEquals(WaxSealStyle.ANTIQUE_GOLD, birthday.recommendedSeal)

        assertEquals(EnvelopeStyle.KRAFT_VINTAGE, EnvelopeStyle.fromId("unknown_env"))
        assertEquals(WaxSealStyle.CRIMSON_WAX, WaxSealStyle.fromId("unknown_seal"))
        assertEquals(WaxSealStyle.DUSTY_ROSE, WaxSealStyle.fromId("rose_seal"))
        assertEquals(WaxSealStyle.MIDNIGHT_NAVY, WaxSealStyle.fromId("midnight_black"))

        assertNull(EnvelopeCodec.decode(null))
        assertNull(EnvelopeCodec.decode(""))
        assertNull(EnvelopeCodec.decode("https://modiprincekr-07.github.io/typewriter-Notes/envelope/#"))
        assertNull(EnvelopeCodec.decode("https://modiprincekr-07.github.io/typewriter-Notes/envelope/#data=!!!invalid!!!"))
    }

    @Test
    fun `envelope sound synthesizer generates valid audible WAV bytes for crack slide and unfold`() {
        for (type in EnvelopeSoundType.entries) {
            val wav = WavSampleSynthesizer.synthesizeEnvelopeWavBytes(type)
            assertTrue("WAV too short for $type", wav.size > 44)
            assertEquals("RIFF", String(wav.copyOfRange(0, 4), Charsets.US_ASCII))
            var peak = 0
            var idx = 44
            while (idx + 1 < wav.size) {
                val lo = wav[idx].toInt() and 0xFF
                val hi = wav[idx + 1].toInt() shl 8
                val amp = kotlin.math.abs((hi or lo).toShort().toInt())
                if (amp > peak) peak = amp
                idx += 2
            }
            assertTrue("Envelope sound $type is silent ($peak)", peak > 120)
        }
    }
}
