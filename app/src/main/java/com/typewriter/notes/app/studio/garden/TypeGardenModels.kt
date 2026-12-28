package com.typewriter.notes.app.studio.garden

import androidx.compose.runtime.Immutable

/**
 * Creative botanical writing modes transforming keystrokes into procedural flora on paper.
 */
enum class GardenMode(
    val id: String,
    val displayName: String,
    val description: String,
    val recommendedPaperStyleId: String? = null
) {
    OFF(
        id = "off",
        displayName = "Off",
        description = "Standard typewriter sheet without botanical accents"
    ),
    ROSE_GARDEN(
        id = "rose_garden",
        displayName = "Rose Garden",
        description = "Crimson and blush roses sprouting gently from typed words"
    ),
    WILDFLOWER(
        id = "wildflower",
        displayName = "Wildflower",
        description = "Daisies, tulips, and lavender blooms seeded deterministically per letter"
    ),
    BOTANICAL(
        id = "botanical",
        displayName = "Botanical",
        description = "Trailing olive leaves, vines, and crisp ink stems framing paragraphs"
    ),
    MIDNIGHT_GARDEN(
        id = "midnight_garden",
        displayName = "Midnight Garden",
        description = "Luminous moonlit petals glowing softly against dark paper"
    ),
    VINTAGE_GARDEN(
        id = "vintage_garden",
        displayName = "Vintage Garden",
        description = "Muted archival watercolor stems and sepia-blush petals on cream stock"
    );

    companion object {
        const val DEFAULT_MODE_ID = "off"

        fun fromId(id: String?): GardenMode =
            entries.firstOrNull { it.id == id } ?: OFF
    }
}

/**
 * Botanical motif variants drawn procedurally on Compose [Canvas] or Android [Canvas].
 */
enum class FlowerSpecies {
    ROSE,
    DAISY,
    TULIP,
    LAVENDER,
    FERN_LEAF,
    BOTANICAL_BUD
}

/**
 * Pre-computed immutable botanical bloom generated deterministically from one typed character.
 * Keeping geometry angles, scales, and colors pre-resolved avoids allocations during Canvas draw passes.
 */
@Immutable
data class BotanicalBloom(
    val charIndex: Int,
    val codePoint: Int,
    val rowIndex: Int,
    val clusterIndex: Int,
    val slotInRow: Int,
    val normalizedX: Float,
    val normalizedY: Float,
    val stemHeightFactor: Float,
    val stemLeanRad: Float,
    val petalScale: Float,
    val petalRotationDeg: Float,
    val leafSide: Int,
    val species: FlowerSpecies,
    val petalCount: Int,
    val petalColorArgb: Long,
    val petalHighlightArgb: Long,
    val centerColorArgb: Long,
    val stemColorArgb: Long,
    val glowColorArgb: Long? = null
)

/**
 * Contiguous word-level botanical cluster separated by whitespace/spaces.
 */
@Immutable
data class GardenCluster(
    val clusterIndex: Int,
    val rowIndex: Int,
    val startNormX: Float,
    val endNormX: Float,
    val bloomCount: Int
)

/**
 * Snapshot of all deterministic flora generated from a document string in a [GardenMode].
 */
@Immutable
data class TypeGardenScene(
    val mode: GardenMode,
    val sourceLength: Int,
    val rowCount: Int,
    val clusters: List<GardenCluster>,
    val blooms: List<BotanicalBloom>
)
