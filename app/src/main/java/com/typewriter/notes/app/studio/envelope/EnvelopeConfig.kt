package com.typewriter.notes.app.studio.envelope

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.typewriter.notes.app.data.repository.BackupSerializer
import com.typewriter.notes.app.studio.paper.PaperStyleRegistry
import com.typewriter.notes.app.studio.typography.VintageTypographyCatalog
import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.zip.Deflater
import java.util.zip.Inflater

/**
 * Vintage envelope cardstock presets for both in-app 3D preview and interactive web postcard.
 */
enum class EnvelopeStyle(
    val id: String,
    val label: String,
    val bodyColor: Color,
    val flapColor: Color,
    val liningColor: Color,
    val textColor: Color,
    val accentColor: Color,
    val isAirmail: Boolean = false
) {
    KRAFT_VINTAGE(
        id = "kraft_vintage",
        label = "Kraft Vintage",
        bodyColor = Color(0xFFC8A97E),
        flapColor = Color(0xFFB79568),
        liningColor = Color(0xFF9F7D52),
        textColor = Color(0xFF2B2014),
        accentColor = Color(0xFF704B28)
    ),
    CREAM_LINEN(
        id = "cream_linen",
        label = "Cream Linen",
        bodyColor = Color(0xFFF3ECE0),
        flapColor = Color(0xFFE7DEC9),
        liningColor = Color(0xFFD8CCB4),
        textColor = Color(0xFF211C16),
        accentColor = Color(0xFF8C5327)
    ),
    CRIMSON_VELVET(
        id = "crimson_velvet",
        label = "Crimson Velvet",
        bodyColor = Color(0xFF7B2427),
        flapColor = Color(0xFF671C1F),
        liningColor = Color(0xFF4B1214),
        textColor = Color(0xFFF6EBD9),
        accentColor = Color(0xFFD9AE6A)
    ),
    MIDNIGHT_NAVY(
        id = "midnight_navy",
        label = "Midnight Navy",
        bodyColor = Color(0xFF1F2B42),
        flapColor = Color(0xFF172134),
        liningColor = Color(0xFF0E1522),
        textColor = Color(0xFFEDE6D8),
        accentColor = Color(0xFFD4A257)
    ),
    AIRMAIL_CLASSIC(
        id = "airmail_classic",
        label = "Air Mail",
        bodyColor = Color(0xFFF6F2E9),
        flapColor = Color(0xFFEAE3D5),
        liningColor = Color(0xFFD8D0C0),
        textColor = Color(0xFF1C2838),
        accentColor = Color(0xFF28558A),
        isAirmail = true
    );

    companion object {
        fun fromId(id: String?): EnvelopeStyle =
            entries.firstOrNull { it.id == id } ?: KRAFT_VINTAGE
    }
}

/**
 * Realistic melted wax finishes paired with subsurface warm edge tint and metallic/emblem sheen.
 */
enum class WaxSealStyle(
    val id: String,
    val label: String,
    val waxColor: Color,
    val rimColor: Color,
    val emblemColor: Color,
    val subsurfaceGlow: Color
) {
    CRIMSON_WAX(
        id = "crimson_wax",
        label = "Crimson Wax",
        waxColor = Color(0xFF9E2124),
        rimColor = Color(0xFF651013),
        emblemColor = Color(0xFFF6D9CE),
        subsurfaceGlow = Color(0xFFD94C3F)
    ),
    ANTIQUE_GOLD(
        id = "antique_gold",
        label = "Antique Gold",
        waxColor = Color(0xFFC49844),
        rimColor = Color(0xFF835E1C),
        emblemColor = Color(0xFF402C09),
        subsurfaceGlow = Color(0xFFFFD885)
    ),
    FOREST_GREEN(
        id = "forest_green",
        label = "Forest Green",
        waxColor = Color(0xFF26543B),
        rimColor = Color(0xFF153423),
        emblemColor = Color(0xFFDCECDD),
        subsurfaceGlow = Color(0xFF5FA67D)
    ),
    MIDNIGHT_NAVY(
        id = "midnight_navy",
        label = "Midnight Navy",
        waxColor = Color(0xFF1E2D4F),
        rimColor = Color(0xFF0F182D),
        emblemColor = Color(0xFFE2E8F8),
        subsurfaceGlow = Color(0xFF6386CC)
    ),
    DUSTY_ROSE(
        id = "dusty_rose",
        label = "Dusty Rose",
        waxColor = Color(0xFFB35D6B),
        rimColor = Color(0xFF7B3844),
        emblemColor = Color(0xFFFAEAEF),
        subsurfaceGlow = Color(0xFFE88F9D)
    ),
    PEARL_SAGE(
        id = "pearl_sage",
        label = "Pearl Sage",
        waxColor = Color(0xFF8DA394),
        rimColor = Color(0xFF586E5F),
        emblemColor = Color(0xFFF3F7F2),
        subsurfaceGlow = Color(0xFFCDE0D2)
    );

    companion object {
        fun fromId(id: String?): WaxSealStyle = when (id) {
            "rose_seal" -> DUSTY_ROSE
            "midnight_black" -> MIDNIGHT_NAVY
            else -> entries.firstOrNull { it.id == id } ?: CRIMSON_WAX
        }
    }
}

/**
 * Text monogram mode ([NONE]) plus 10 procedural 3D Royal Wax Seal Emblems.
 */
enum class SealEmblem(
    val id: String,
    val label: String
) {
    NONE("none", "Letters"),
    HEART("heart", "Heart"),
    ROSE("rose", "Rose"),
    ROYAL_BEE("bee", "Royal Bee"),
    SUN_MOON("sun_moon", "Sun & Moon"),
    OLIVE_WREATH("wreath", "Olive Wreath"),
    SATURN("saturn", "Saturn"),
    BUTTERFLY("butterfly", "Butterfly"),
    LILY("lily", "Lily"),
    ROYAL_CROWN("crown", "Royal Crown"),
    COMPASS_STAR("star", "Compass Star");

    companion object {
        val royalEmblems: List<SealEmblem> = entries.filter { it != NONE }

        fun fromId(id: String?): SealEmblem =
            entries.firstOrNull { it.id == id } ?: NONE
    }
}

/**
 * Procedural perforated postage stamps rendered cleanly in code on the envelope corner.
 */
enum class EnvelopeStampStyle(
    val id: String,
    val label: String,
    val paperTint: Color,
    val accentTint: Color,
    val inkTint: Color
) {
    NONE("none", "No Stamp", Color.Transparent, Color.Transparent, Color.Transparent),
    BLANK_CREAM("blank_cream", "Vintage Cream", Color(0xFFF4ECDA), Color(0xFF9C8462), Color(0xFF3F3020)),
    BOTANICAL_CRIMSON("botanical_crimson", "Botanical Rose", Color(0xFFF5ECE0), Color(0xFF9F3333), Color(0xFF4B2121)),
    BUTTERFLY_SAGE("butterfly_sage", "Butterfly Sage", Color(0xFFEAF0E6), Color(0xFF4B6D55), Color(0xFF283C2E)),
    KRAFT_POSTAGE("kraft_postage", "Kraft Postage", Color(0xFFD6B98D), Color(0xFF7B5028), Color(0xFF3B2410)),
    MIDNIGHT_AIRMAIL("midnight_airmail", "Air-Mail", Color(0xFF1F2D49), Color(0xFFB8433E), Color(0xFFECE6D8)),
    CITY_VINTAGE("city_vintage", "City Motif", Color(0xFFEDE2CC), Color(0xFF8C492B), Color(0xFF2C2017)),
    CUSTOM("custom", "Custom", Color(0xFFF4ECDA), Color(0xFF7B5028), Color(0xFF2C2017));

    companion object {
        fun fromId(id: String?): EnvelopeStampStyle =
            entries.firstOrNull { it.id == id } ?: NONE
    }
}

/**
 * Distressed dry-ink postal cancellation postmarks overlaid across the stamp corner.
 */
enum class PostmarkStyle(
    val id: String,
    val label: String
) {
    NONE("none", "None"),
    CIRCULAR_RING("ring", "Double Ring"),
    OVAL_CANCEL("oval", "Oval Cancel"),
    TILTED_SQUARE("square", "Tilted Square"),
    RECTANGULAR_STAMP("rect", "Box Stamp"),
    POSTAL_WAVE("wave", "Postal Wave");

    companion object {
        fun fromId(id: String?): PostmarkStyle =
            entries.firstOrNull { it.id == id } ?: NONE
    }
}

/**
 * User-authored Custom Stamp configuration created in the dedicated Custom Stamp Maker sheet.
 * Gallery image bitmap/URI remains strictly local; metadata encodes cleanly for sharing.
 */
@Immutable
data class CustomStampSpec(
    val topText: String = "TYPECRAFT POST",
    val bottomText: String = "INDIA",
    val valueText: String = "₹5",
    val yearText: String = "1957",
    val inkColorArgb: Long = 0xFF3E2718L,
    val vintageGrain: Boolean = true,
    val photoUri: String? = null
) {
    fun encodeCompact(): String {
        val t = topText.trim().replace("|", " ").take(20)
        val b = bottomText.trim().replace("|", " ").take(20)
        val v = valueText.trim().replace("|", " ").take(6)
        val y = yearText.trim().replace("|", " ").take(8)
        val c = java.lang.Long.toHexString(inkColorArgb and 0xFFFFFFFFL)
        val g = if (vintageGrain) "1" else "0"
        return "$t|$b|$v|$y|$c|$g"
    }

    companion object {
        fun decodeCompact(raw: String?): CustomStampSpec {
            if (raw.isNullOrBlank()) return CustomStampSpec()
            val parts = raw.split('|')
            val hex = parts.getOrNull(4)?.toLongOrNull(16)
            return CustomStampSpec(
                topText = parts.getOrNull(0)?.ifBlank { "TYPECRAFT POST" } ?: "TYPECRAFT POST",
                bottomText = parts.getOrNull(1) ?: "INDIA",
                valueText = parts.getOrNull(2) ?: "₹5",
                yearText = parts.getOrNull(3) ?: "1957",
                inkColorArgb = if (hex != null) (hex or 0xFF000000L) else 0xFF3E2718L,
                vintageGrain = parts.getOrNull(5) != "0",
                photoUri = null
            )
        }
    }
}

/**
 * Quick starter letter templates for special occasions and dispatches.
 */
enum class EnvelopeTemplate(
    val id: String,
    val label: String,
    val defaultTitle: String,
    val defaultMessage: String,
    val defaultSealInitial: String,
    val recommendedEnvelope: EnvelopeStyle,
    val recommendedSeal: WaxSealStyle
) {
    BLANK_LETTER(
        id = "blank_letter",
        label = "Blank Letter",
        defaultTitle = "",
        defaultMessage = "",
        defaultSealInitial = "T",
        recommendedEnvelope = EnvelopeStyle.KRAFT_VINTAGE,
        recommendedSeal = WaxSealStyle.CRIMSON_WAX
    ),
    BIRTHDAY_WISH(
        id = "birthday_wish",
        label = "Birthday Wish",
        defaultTitle = "Happy Birthday!",
        defaultMessage = "Wishing you a year filled with warm mornings, quiet joy, and stories worth keeping forever.",
        defaultSealInitial = "HB",
        recommendedEnvelope = EnvelopeStyle.CREAM_LINEN,
        recommendedSeal = WaxSealStyle.ANTIQUE_GOLD
    ),
    LOVE_NOTE(
        id = "love_note",
        label = "Love Note",
        defaultTitle = "A Note For You",
        defaultMessage = "Every ordinary day feels gentler with you in it. Keep this little page tucked close.",
        defaultSealInitial = "♥",
        recommendedEnvelope = EnvelopeStyle.CRIMSON_VELVET,
        recommendedSeal = WaxSealStyle.DUSTY_ROSE
    ),
    THANK_YOU(
        id = "thank_you",
        label = "Thank You",
        defaultTitle = "With Gratitude",
        defaultMessage = "Thank you for your kindness and thoughtfulness—it meant far more than words on paper can hold.",
        defaultSealInitial = "TY",
        recommendedEnvelope = EnvelopeStyle.AIRMAIL_CLASSIC,
        recommendedSeal = WaxSealStyle.FOREST_GREEN
    )
}

/**
 * Immutable envelope letter payload shared between the in-app studio and static GitHub Pages postcard.
 */
@Immutable
data class EnvelopeConfig(
    val envelopeStyle: EnvelopeStyle = EnvelopeStyle.KRAFT_VINTAGE,
    val waxSealStyle: WaxSealStyle = WaxSealStyle.CRIMSON_WAX,
    val sealEmblem: SealEmblem = SealEmblem.NONE,
    val paperStyleId: String? = null,
    val fontPresetId: String = VintageTypographyCatalog.ID_CLASSIC_MONO,
    val inkColorId: String = VintageTypographyCatalog.DEFAULT_INK_ID,
    val senderName: String = "",
    val receiverName: String = "",
    val title: String = "",
    val messageText: String = "",
    val sealInitial: String = "T",
    val includeSignature: Boolean = false,
    val stampStyle: EnvelopeStampStyle = EnvelopeStampStyle.BOTANICAL_CRIMSON,
    val postmarkStyle: PostmarkStyle = PostmarkStyle.CIRCULAR_RING,
    val postmarkLabel: String = "MUMBAI · 1957",
    val customStamp: CustomStampSpec = CustomStampSpec()
) {
    fun sanitizedSealInitial(): String {
        val clean = sealInitial.trim()
        if (clean.isEmpty()) return "T"
        return clean.take(3).uppercase()
    }

    fun shouldUnfoldLetter(): Boolean {
        val lines = messageText.count { it == '\n' } + 1
        return messageText.trim().length > 110 || lines >= 4
    }
}

/**
 * Compact URL-safe codec combining ultra-short single-letter keys, default-field omission,
 * and raw-DEFLATE compression + paddingless URL-safe Base64.
 * Fully backwards compatible with legacy uncompressed v1 `#data=` links.
 */
object EnvelopeCodec {

    const val ENVELOPE_BASE_URL = "https://modiprincekr-07.github.io/typewriter-Notes/envelope/"

    fun encode(config: EnvelopeConfig): String {
        val sb = StringBuilder(192)
        sb.append("{\"v\":2")
        if (config.envelopeStyle != EnvelopeStyle.KRAFT_VINTAGE) {
            sb.append(",\"e\":"); appendJsonString(sb, config.envelopeStyle.id)
        }
        if (config.waxSealStyle != WaxSealStyle.CRIMSON_WAX) {
            sb.append(",\"s\":"); appendJsonString(sb, config.waxSealStyle.id)
        }
        if (config.sealEmblem != SealEmblem.NONE) {
            sb.append(",\"g\":"); appendJsonString(sb, config.sealEmblem.id)
        }
        val paper = config.paperStyleId?.takeIf { it.isNotBlank() && it != PaperStyleRegistry.DEFAULT_STYLE_ID }
        if (paper != null) {
            sb.append(",\"p\":"); appendJsonString(sb, paper)
        }
        if (config.fontPresetId != VintageTypographyCatalog.ID_CLASSIC_MONO) {
            sb.append(",\"f\":"); appendJsonString(sb, config.fontPresetId)
        }
        if (config.inkColorId != VintageTypographyCatalog.DEFAULT_INK_ID) {
            sb.append(",\"k\":"); appendJsonString(sb, config.inkColorId)
        }
        val from = config.senderName.trim()
        if (from.isNotEmpty()) {
            sb.append(",\"m\":"); appendJsonString(sb, from)
        }
        val to = config.receiverName.trim()
        if (to.isNotEmpty()) {
            sb.append(",\"t\":"); appendJsonString(sb, to)
        }
        val title = config.title.trim()
        if (title.isNotEmpty()) {
            sb.append(",\"h\":"); appendJsonString(sb, title)
        }
        if (config.messageText.isNotEmpty()) {
            sb.append(",\"b\":"); appendJsonString(sb, config.messageText)
        }
        val init = config.sanitizedSealInitial()
        if (config.sealEmblem == SealEmblem.NONE && init != "T") {
            sb.append(",\"i\":"); appendJsonString(sb, init)
        }
        if (config.stampStyle != EnvelopeStampStyle.NONE) {
            sb.append(",\"a\":"); appendJsonString(sb, config.stampStyle.id)
        }
        if (config.postmarkStyle != PostmarkStyle.NONE) {
            sb.append(",\"c\":"); appendJsonString(sb, config.postmarkStyle.id)
        }
        val pmLabel = config.postmarkLabel.trim()
        if (config.postmarkStyle != PostmarkStyle.NONE && pmLabel.isNotEmpty()) {
            sb.append(",\"d\":"); appendJsonString(sb, pmLabel.take(24))
        }
        if (config.stampStyle == EnvelopeStampStyle.CUSTOM) {
            sb.append(",\"u\":"); appendJsonString(sb, config.customStamp.encodeCompact())
        }
        sb.append('}')

        val utf8Bytes = sb.toString().toByteArray(Charsets.UTF_8)
        val compressed = deflateRaw(utf8Bytes)
        val b64 = Base64.getUrlEncoder().withoutPadding()
        return if (compressed.size + 1 < utf8Bytes.size) {
            "z" + b64.encodeToString(compressed)
        } else {
            b64.encodeToString(utf8Bytes)
        }
    }

    fun decode(rawInput: String?): EnvelopeConfig? {
        if (rawInput.isNullOrBlank()) return null
        val normalized = rawInput
            .trim()
            .substringAfter('#')
            .removePrefix("data=")
            .removePrefix("d=")
            .trim()
        if (normalized.isEmpty()) return null

        return runCatching {
            val bytes = if (normalized.startsWith("z")) {
                val compressed = Base64.getUrlDecoder().decode(normalized.substring(1))
                inflateRaw(compressed)
            } else {
                Base64.getUrlDecoder().decode(normalized)
            }
            val json = String(bytes, Charsets.UTF_8)
            val obj = BackupSerializer.parseJsonObject(json)

            // Support both v2 compact single-letter keys and legacy v1 keys
            val envId = (obj["e"] ?: obj["env"]) as? String
            val sealId = (obj["s"] ?: obj["seal"]) as? String
            val emblemId = obj["g"] as? String
            val paperId = ((obj["p"] ?: obj["paper"]) as? String)?.takeIf { it.isNotBlank() }
            val fontId = ((obj["f"] ?: obj["font"]) as? String)?.takeIf { it.isNotBlank() }
                ?: VintageTypographyCatalog.ID_CLASSIC_MONO
            val inkId = ((obj["k"] ?: obj["ink"]) as? String)?.takeIf { it.isNotBlank() }
                ?: VintageTypographyCatalog.DEFAULT_INK_ID
            val from = ((obj["m"] ?: obj["from"]) as? String) ?: ""
            val to = ((obj["t"] ?: obj["to"]) as? String) ?: ""
            val title = ((obj["h"] ?: obj["title"]) as? String) ?: ""
            val msg = ((obj["b"] ?: obj["msg"]) as? String) ?: ""
            val init = ((obj["i"] ?: obj["init"]) as? String)?.takeIf { it.isNotBlank() } ?: "T"
            val stampId = obj["a"] as? String
            val postmarkId = obj["c"] as? String
            val postmarkLabel = (obj["d"] as? String) ?: ""
            val customCompact = obj["u"] as? String

            EnvelopeConfig(
                envelopeStyle = EnvelopeStyle.fromId(envId),
                waxSealStyle = WaxSealStyle.fromId(sealId),
                sealEmblem = SealEmblem.fromId(emblemId),
                paperStyleId = paperId,
                fontPresetId = fontId,
                inkColorId = inkId,
                senderName = from,
                receiverName = to,
                title = title,
                messageText = msg,
                sealInitial = init,
                stampStyle = if (stampId != null) EnvelopeStampStyle.fromId(stampId) else EnvelopeStampStyle.NONE,
                postmarkStyle = if (postmarkId != null) PostmarkStyle.fromId(postmarkId) else PostmarkStyle.NONE,
                postmarkLabel = postmarkLabel,
                customStamp = CustomStampSpec.decodeCompact(customCompact)
            )
        }.getOrNull()
    }

    fun buildShareUrl(config: EnvelopeConfig): String =
        "$ENVELOPE_BASE_URL#data=${encode(config)}"

    fun buildShareMessage(config: EnvelopeConfig): String {
        val url = buildShareUrl(config)
        val recipient = config.receiverName.trim()
        val greeting = if (recipient.isNotEmpty()) {
            "A vintage letter for $recipient — tap the wax seal to open:"
        } else {
            "I typed a vintage letter for you — tap the wax seal to open:"
        }
        return "$greeting\n$url"
    }

    private fun deflateRaw(input: ByteArray): ByteArray {
        val deflater = Deflater(Deflater.BEST_COMPRESSION, true)
        return try {
            deflater.setInput(input)
            deflater.finish()
            val out = ByteArrayOutputStream(input.size)
            val buffer = ByteArray(256)
            while (!deflater.finished()) {
                val count = deflater.deflate(buffer)
                if (count <= 0) break
                out.write(buffer, 0, count)
            }
            out.toByteArray()
        } finally {
            deflater.end()
        }
    }

    private fun inflateRaw(input: ByteArray): ByteArray {
        val inflater = Inflater(true)
        return try {
            inflater.setInput(input)
            val out = ByteArrayOutputStream(input.size * 2)
            val buffer = ByteArray(256)
            while (!inflater.finished() && !inflater.needsInput()) {
                val count = inflater.inflate(buffer)
                if (count <= 0) break
                out.write(buffer, 0, count)
            }
            out.toByteArray()
        } finally {
            inflater.end()
        }
    }

    private fun appendJsonString(sb: StringBuilder, value: String) {
        sb.append('"')
        for (ch in value) {
            when (ch) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> {
                    if (ch < ' ') {
                        sb.append(String.format("\\u%04x", ch.code))
                    } else {
                        sb.append(ch)
                    }
                }
            }
        }
        sb.append('"')
    }
}
