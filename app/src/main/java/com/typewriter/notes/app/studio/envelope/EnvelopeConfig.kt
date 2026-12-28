package com.typewriter.notes.app.studio.envelope

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.typewriter.notes.app.data.repository.BackupSerializer
import com.typewriter.notes.app.studio.typography.VintageTypographyCatalog
import java.util.Base64

/**
 * Vintage envelope cardstock presets for both in-app Canvas preview and interactive web postcard.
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
 * Embossed wax seal presets paired with the envelope flap.
 */
enum class WaxSealStyle(
    val id: String,
    val label: String,
    val waxColor: Color,
    val rimColor: Color,
    val emblemColor: Color
) {
    CRIMSON_WAX(
        id = "crimson_wax",
        label = "Crimson Wax",
        waxColor = Color(0xFF9E2124),
        rimColor = Color(0xFF6B1214),
        emblemColor = Color(0xFFF3D4C8)
    ),
    ANTIQUE_GOLD(
        id = "antique_gold",
        label = "Antique Gold",
        waxColor = Color(0xFFC49844),
        rimColor = Color(0xFF8C6722),
        emblemColor = Color(0xFF3E2B0A)
    ),
    FOREST_GREEN(
        id = "forest_green",
        label = "Forest Green",
        waxColor = Color(0xFF26543B),
        rimColor = Color(0xFF163625),
        emblemColor = Color(0xFFD8E8D8)
    ),
    MIDNIGHT_BLACK(
        id = "midnight_black",
        label = "Midnight Black",
        waxColor = Color(0xFF222328),
        rimColor = Color(0xFF0E0F12),
        emblemColor = Color(0xFFD8C6A2)
    ),
    ROSE_SEAL(
        id = "rose_seal",
        label = "Rose Seal",
        waxColor = Color(0xFFB35D6B),
        rimColor = Color(0xFF7D3A45),
        emblemColor = Color(0xFFFAE8EB)
    );

    companion object {
        fun fromId(id: String?): WaxSealStyle =
            entries.firstOrNull { it.id == id } ?: CRIMSON_WAX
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
        recommendedSeal = WaxSealStyle.ROSE_SEAL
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
    val paperStyleId: String? = null,
    val fontPresetId: String = VintageTypographyCatalog.ID_CLASSIC_MONO,
    val inkColorId: String = VintageTypographyCatalog.DEFAULT_INK_ID,
    val senderName: String = "",
    val receiverName: String = "",
    val title: String = "",
    val messageText: String = "",
    val sealInitial: String = "T",
    val includeSignature: Boolean = false
) {
    fun sanitizedSealInitial(): String {
        val clean = sealInitial.trim()
        if (clean.isEmpty()) return "T"
        return clean.take(2).uppercase()
    }
}

/**
 * Offline URL-safe Base64 JSON codec for encoding interactive letters directly inside URL hash fragments.
 */
object EnvelopeCodec {

    const val ENVELOPE_BASE_URL = "https://modiprincekr-07.github.io/typewriter-Notes/envelope/"

    fun encode(config: EnvelopeConfig): String {
        val sb = StringBuilder(256)
        sb.append("{\"v\":1")
        sb.append(",\"env\":"); appendJsonString(sb, config.envelopeStyle.id)
        sb.append(",\"seal\":"); appendJsonString(sb, config.waxSealStyle.id)
        if (!config.paperStyleId.isNullOrBlank()) {
            sb.append(",\"paper\":"); appendJsonString(sb, config.paperStyleId)
        }
        sb.append(",\"font\":"); appendJsonString(sb, config.fontPresetId)
        sb.append(",\"ink\":"); appendJsonString(sb, config.inkColorId)
        sb.append(",\"from\":"); appendJsonString(sb, config.senderName.trim())
        sb.append(",\"to\":"); appendJsonString(sb, config.receiverName.trim())
        sb.append(",\"title\":"); appendJsonString(sb, config.title.trim())
        sb.append(",\"msg\":"); appendJsonString(sb, config.messageText)
        sb.append(",\"init\":"); appendJsonString(sb, config.sanitizedSealInitial())
        sb.append('}')

        val utf8Bytes = sb.toString().toByteArray(Charsets.UTF_8)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(utf8Bytes)
    }

    fun decode(rawInput: String?): EnvelopeConfig? {
        if (rawInput.isNullOrBlank()) return null
        val normalized = rawInput
            .trim()
            .substringAfter('#')
            .removePrefix("data=")
            .trim()
        if (normalized.isEmpty()) return null

        return runCatching {
            val bytes = Base64.getUrlDecoder().decode(normalized)
            val json = String(bytes, Charsets.UTF_8)
            val obj = BackupSerializer.parseJsonObject(json)
            EnvelopeConfig(
                envelopeStyle = EnvelopeStyle.fromId(obj["env"] as? String),
                waxSealStyle = WaxSealStyle.fromId(obj["seal"] as? String),
                paperStyleId = (obj["paper"] as? String)?.takeIf { it.isNotBlank() },
                fontPresetId = (obj["font"] as? String)?.takeIf { it.isNotBlank() }
                    ?: VintageTypographyCatalog.ID_CLASSIC_MONO,
                inkColorId = (obj["ink"] as? String)?.takeIf { it.isNotBlank() }
                    ?: VintageTypographyCatalog.DEFAULT_INK_ID,
                senderName = obj["from"] as? String ?: "",
                receiverName = obj["to"] as? String ?: "",
                title = obj["title"] as? String ?: "",
                messageText = obj["msg"] as? String ?: "",
                sealInitial = (obj["init"] as? String)?.takeIf { it.isNotBlank() } ?: "T"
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
